package com.lumenchat.app.data.remote

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import android.util.Log
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.lumenchat.app.BuildConfig
import com.lumenchat.app.data.model.UserAccount
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject

sealed interface SignInResult {
    data object Success : SignInResult
    /** Continues in the browser, which opens the app again afterwards */
    data object InBrowser : SignInResult
    data class Failed(val message: String) : SignInResult
}

/**
 * Google sign-in through the website, because its free Firebase project does not accept
 * Android apps. Signing in for the first time also creates the account.
 *
 * The app makes a one-time key pair for each sign-in. The website encrypts Google's answer
 * for it (see src/services/appSignIn.ts), so the returning link is useless to anyone else.
 */
class GoogleAccountService(private val context: Context) {

    private val pending = context.getSharedPreferences("pending_sign_in", Context.MODE_PRIVATE)

    /** The signed-in account, or null for a guest. */
    val account: Flow<UserAccount?> = if (!CloudApp.isConfigured) {
        flowOf(null)
    } else {
        callbackFlow {
            val listener = FirebaseAuth.AuthStateListener { trySend(it.currentAccount()) }
            CloudApp.auth.addAuthStateListener(listener)
            awaitClose { CloudApp.auth.removeAuthStateListener(listener) }
        }.distinctUntilChanged()
    }

    suspend fun openSignInPage(): SignInResult = try {
        if (!websiteSupportsSignIn()) {
            SignInResult.Failed("Sign-in isn't ready yet. The Lumen AI website needs an update first.")
        } else {
            val keys = KeyPairGenerator.getInstance("EC")
                .apply { initialize(ECGenParameterSpec("secp256r1")) }
                .generateKeyPair()
            pending.edit()
                .putString(KEY_PRIVATE, keys.private.encoded.toBase64Url())
                .putLong(KEY_STARTED, System.currentTimeMillis())
                .commit()
            val page = "${BuildConfig.DEFAULT_SERVER_URL}/api/app-sign-in#k=${keys.public.encoded.toBase64Url()}"
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(page)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            SignInResult.InBrowser
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: ActivityNotFoundException) {
        SignInResult.Failed("A web browser is needed to sign in.")
    } catch (e: IOException) {
        Log.w(TAG, "Could not reach the website", e)
        SignInResult.Failed(OFFLINE_ERROR)
    } catch (e: Exception) {
        Log.w(TAG, "Could not open sign-in", e)
        SignInResult.Failed(GENERIC_ERROR)
    }

    suspend fun finishSignIn(link: Uri): SignInResult {
        val savedKey = pending.getString(KEY_PRIVATE, null)
        val age = System.currentTimeMillis() - pending.getLong(KEY_STARTED, 0L)
        // Each key works once, and only for a sign-in that started in this app
        pending.edit().clear().commit()
        if (savedKey == null || age !in 0..MAX_AGE_MS) {
            return SignInResult.Failed("That sign-in expired. Please try again.")
        }
        return try {
            val idToken = decrypt(savedKey, link.getQueryParameter("d").orEmpty())
            CloudApp.auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
            SignInResult.Success
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseNetworkException) {
            SignInResult.Failed(OFFLINE_ERROR)
        } catch (e: Exception) {
            Log.w(TAG, "Google sign-in failed", e)
            SignInResult.Failed(GENERIC_ERROR)
        }
    }

    fun signOut() {
        if (CloudApp.isConfigured) CloudApp.auth.signOut()
    }

    /** An older website would show the chat page instead of the sign-in page. */
    private suspend fun websiteSupportsSignIn(): Boolean = withContext(Dispatchers.IO) {
        val connection = URL("${BuildConfig.DEFAULT_SERVER_URL}/api/health").openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 15_000
            connection.readTimeout = 15_000
            if (connection.responseCode != 200) throw IOException("HTTP ${connection.responseCode}")
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            runCatching { JSONObject(body).optBoolean("appSignIn") }.getOrDefault(false)
        } finally {
            connection.disconnect()
        }
    }

    private fun decrypt(savedKey: String, data: String): String {
        val (pageKey, iv, encrypted) = data.split('.').also { require(it.size == 3) { "Incomplete link" } }
            .map { Base64.decode(it, BASE64_FLAGS) }
        val factory = KeyFactory.getInstance("EC")
        val privateKey: PrivateKey =
            factory.generatePrivate(PKCS8EncodedKeySpec(Base64.decode(savedKey, BASE64_FLAGS)))
        val shared = KeyAgreement.getInstance("ECDH").run {
            init(privateKey)
            doPhase(factory.generatePublic(X509EncodedKeySpec(pageKey)), true)
            generateSecret()
        }
        val secret = SecretKeySpec(MessageDigest.getInstance("SHA-256").digest(shared), "AES")
        return Cipher.getInstance("AES/GCM/NoPadding").run {
            init(Cipher.DECRYPT_MODE, secret, GCMParameterSpec(128, iv))
            String(doFinal(encrypted), Charsets.UTF_8)
        }
    }

    private fun ByteArray.toBase64Url(): String = Base64.encodeToString(this, BASE64_FLAGS)

    private fun FirebaseAuth.currentAccount(): UserAccount? = currentUser?.let { user ->
        UserAccount(
            uid = user.uid,
            name = user.displayName.orEmpty(),
            email = user.email.orEmpty()
        )
    }

    private companion object {
        const val TAG = "GoogleAccount"
        const val KEY_PRIVATE = "private_key"
        const val KEY_STARTED = "started_at"
        const val MAX_AGE_MS = 15 * 60_000L
        const val BASE64_FLAGS = Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        const val GENERIC_ERROR = "Couldn't sign in with Google. Please try again."
        const val OFFLINE_ERROR = "Couldn't connect. Check your internet and try again."
    }
}
