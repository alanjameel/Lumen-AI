package com.lumenchat.app.data.remote

import android.app.Activity
import android.util.Log
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.lumenchat.app.BuildConfig
import com.lumenchat.app.data.model.UserAccount
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.tasks.await

sealed interface SignInResult {
    data class Success(val account: UserAccount) : SignInResult
    data object Cancelled : SignInResult
    data class Failed(val message: String) : SignInResult
}

/** Google sign-in. Signing in for the first time also creates the account. */
class GoogleAccountService {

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

    suspend fun signIn(activity: Activity): SignInResult = try {
        val idToken = requestGoogleIdToken(activity)
        CloudApp.auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
        CloudApp.auth.currentAccount()?.let { SignInResult.Success(it) }
            ?: SignInResult.Failed(GENERIC_ERROR)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "Google sign-in failed", e)
        val details = e.message.orEmpty()
        when {
            // Google reports a missing app registration in two ways, one of them as a "cancel"
            "28444" in details || "[16]" in details ->
                SignInResult.Failed("Google sign-in isn't set up for this app yet.")
            e is GetCredentialCancellationException -> SignInResult.Cancelled
            e is NoCredentialException ->
                SignInResult.Failed("Add a Google account in your phone's settings, then try again.")
            e is GetCredentialProviderConfigurationException ->
                SignInResult.Failed("Google Play services is needed to sign in on this phone.")
            e is FirebaseNetworkException ->
                SignInResult.Failed("No internet connection. Please try again.")
            else -> SignInResult.Failed(GENERIC_ERROR)
        }
    }

    fun signOut() {
        if (CloudApp.isConfigured) CloudApp.auth.signOut()
    }

    /** Shows Google's own account picker. */
    @Throws(GetCredentialException::class)
    private suspend fun requestGoogleIdToken(activity: Activity): String {
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(GetSignInWithGoogleOption.Builder(BuildConfig.GOOGLE_CLIENT_ID).build())
            .build()
        val credential = CredentialManager.create(activity).getCredential(activity, request).credential
        check(
            credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) { "Unexpected credential type" }
        return GoogleIdTokenCredential.createFrom(credential.data).idToken
    }

    private fun FirebaseAuth.currentAccount(): UserAccount? = currentUser?.let { user ->
        UserAccount(
            uid = user.uid,
            name = user.displayName.orEmpty(),
            email = user.email.orEmpty()
        )
    }

    private companion object {
        const val TAG = "GoogleAccount"
        const val GENERIC_ERROR = "Couldn't sign in with Google. Please try again."
    }
}
