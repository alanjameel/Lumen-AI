package com.lumenchat.app.data.remote

import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.CoroutineStart
import java.io.IOException
import android.graphics.Bitmap
import android.util.Base64
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.content
import com.lumenchat.app.BuildConfig
import com.lumenchat.app.data.model.AttachmentType
import com.lumenchat.app.data.model.ChatMessage
import com.lumenchat.app.data.model.MessageRole
import com.lumenchat.app.data.model.PendingAttachment
import com.lumenchat.app.data.model.ReplyMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.isActive
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

class GeminiChatService {

    /**
     * Streams AI responses using:
     * 1. The Server URL from Settings (/api/chat/stream), or the one built into the APK, OR
     * 2. Firebase AI Logic (gemini-2.5-flash) if google-services.json was bundled into the APK.
     */
    fun streamResponse(
        history: List<ChatMessage>,
        currentText: String,
        currentAttachments: List<PendingAttachment>,
        systemInstruction: String,
        serverUrl: String = "",
        replyMode: ReplyMode = ReplyMode.FAST
    ): Flow<String> {
        val cleanedUrl = serverUrl.trim().trimEnd('/').ifEmpty { BuildConfig.DEFAULT_SERVER_URL }
        if (cleanedUrl.isNotEmpty()) {
            return streamViaBackendServer(
                baseUrl = cleanedUrl,
                history = history,
                currentText = currentText,
                currentAttachments = currentAttachments,
                systemInstruction = systemInstruction,
                replyMode = replyMode
            )
        }

        val firebaseReady = runCatching { FirebaseApp.getInstance() }.isSuccess
        if (!firebaseReady) {
            throw IllegalStateException(
                "AI backend is not connected yet. Open Menu → Settings and paste your published Lumen AI server URL, or add GOOGLE_SERVICES_JSON in GitHub Secrets."
            )
        }

        return streamViaFirebaseAi(
            history = history,
            currentText = currentText,
            currentAttachments = currentAttachments,
            systemInstruction = systemInstruction
        )
    }

    private fun streamViaBackendServer(
        baseUrl: String,
        history: List<ChatMessage>,
        currentText: String,
        currentAttachments: List<PendingAttachment>,
        systemInstruction: String,
        replyMode: ReplyMode
    ): Flow<String> = channelFlow {
        val normalizedBase = if (baseUrl.startsWith("https://", ignoreCase = true)) {
            baseUrl
        } else {
            throw IllegalStateException("Server URL must start with https:// (for example https://your-app.run.app).")
        }

        val endpoint = URL("$normalizedBase/api/chat/stream")
        val payload = buildBackendPayload(
            history = history,
            currentText = currentText,
            currentAttachments = currentAttachments,
            systemInstruction = systemInstruction,
            replyMode = replyMode
        )

        val conn = (endpoint.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            doInput = true
            useCaches = false
            connectTimeout = 20_000
            readTimeout = 90_000
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "text/event-stream")
        }

        // Reading blocks until the server sends something, so Stop closes the connection itself
        val closeOnStop = launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                awaitCancellation()
            } finally {
                conn.disconnect()
            }
        }

        try {
            conn.outputStream.use { out ->
                out.write(payload.toString().toByteArray(Charsets.UTF_8))
                out.flush()
            }

            val code = conn.responseCode
            if (code !in 200..299) {
                val errBody = runCatching {
                    conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                }.getOrDefault("")
                val serverErr = runCatching {
                    JSONObject(errBody).optString("error")
                }.getOrDefault("")
                throw IllegalStateException(
                    serverErr.ifBlank {
                        if (code == 404 || code == 401 || code == 403) {
                            "Could not reach AI server (HTTP $code). Make sure you pasted your Published app URL in Settings."
                        } else {
                            "Server returned HTTP $code. Please retry."
                        }
                    }
                )
            }

            conn.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                while (currentCoroutineContext().isActive) {
                    val line = reader.readLine() ?: break
                    if (!line.startsWith("data:")) continue
                    val dataStr = line.removePrefix("data:").trim()
                    if (dataStr.isEmpty()) continue

                    val event = runCatching { JSONObject(dataStr) }.getOrNull() ?: continue
                    when (event.optString("type")) {
                        "delta" -> {
                            val deltaText = event.optString("text")
                            if (deltaText.isNotEmpty()) {
                                send(deltaText)
                            }
                        }
                        "error" -> {
                            val errMsg = event.optString("message")
                                .ifBlank { "AI server failed to generate a response." }
                            throw IllegalStateException(errMsg)
                        }
                        "done" -> break
                    }
                }
            }
        } catch (e: IOException) {
            ensureActive() // Closed by Stop: report a cancellation, not a network error
            throw e
        } finally {
            closeOnStop.cancel()
            conn.disconnect()
        }
    }.flowOn(Dispatchers.IO)

    private fun buildBackendPayload(
        history: List<ChatMessage>,
        currentText: String,
        currentAttachments: List<PendingAttachment>,
        systemInstruction: String,
        replyMode: ReplyMode
    ): JSONObject {
        val messagesArray = JSONArray()

        history.filter { !it.isError }.takeLast(20).forEach { msg ->
            val obj = JSONObject().apply {
                put("role", if (msg.role == MessageRole.USER) "user" else "assistant")
                put("text", msg.content)
                if (msg.attachments.isNotEmpty() && msg.role == MessageRole.USER) {
                    val attArr = JSONArray()
                    msg.attachments.forEach { att ->
                        attArr.put(
                            JSONObject().apply {
                                put("type", if (att.type == AttachmentType.PDF) "pdf" else "image")
                                put("name", att.displayName)
                                put("mimeType", att.mimeType)
                                put("sizeBytes", att.sizeBytes)
                            }
                        )
                    }
                    put("attachments", attArr)
                }
            }
            messagesArray.put(obj)
        }

        val currentAttArr = JSONArray()
        currentAttachments.forEach { att ->
            val encodedData: String? = when (att.type) {
                AttachmentType.IMAGE -> {
                    att.compressedBitmap?.let { bmp ->
                        val baos = ByteArrayOutputStream()
                        bmp.compress(Bitmap.CompressFormat.JPEG, 82, baos)
                        Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                    }
                }
                AttachmentType.PDF -> {
                    att.pdfBytes?.takeIf { it.isNotEmpty() }?.let { bytes ->
                        Base64.encodeToString(bytes, Base64.NO_WRAP)
                    }
                }
            }

            currentAttArr.put(
                JSONObject().apply {
                    put("type", if (att.type == AttachmentType.PDF) "pdf" else "image")
                    put("name", att.displayName)
                    put("mimeType", if (att.type == AttachmentType.IMAGE) "image/jpeg" else att.mimeType)
                    put("sizeBytes", att.sizeBytes)
                    if (!encodedData.isNullOrEmpty()) {
                        put("data", encodedData)
                    }
                }
            )
        }

        messagesArray.put(
            JSONObject().apply {
                put("role", "user")
                put("text", currentText.trim())
                if (currentAttArr.length() > 0) {
                    put("attachments", currentAttArr)
                }
            }
        )

        return JSONObject().apply {
            put("messages", messagesArray)
            put("systemInstruction", systemInstruction.ifBlank { DEFAULT_PROMPT })
            put("mode", replyMode.apiValue)
        }
    }

    private fun streamViaFirebaseAi(
        history: List<ChatMessage>,
        currentText: String,
        currentAttachments: List<PendingAttachment>,
        systemInstruction: String
    ): Flow<String> {
        val model = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = FIREBASE_MODEL_NAME,
            systemInstruction = content {
                text(systemInstruction.ifBlank { DEFAULT_PROMPT })
            }
        )

        val requestContents = buildList<Content> {
            history.filter { !it.isError }.forEach { msg ->
                val role = if (msg.role == MessageRole.USER) "user" else "model"
                add(
                    content(role = role) {
                        if (msg.attachments.isNotEmpty() && msg.role == MessageRole.USER) {
                            msg.attachments.forEach { att ->
                                val kind = if (att.type == AttachmentType.PDF) "PDF" else "photo"
                                text("[Previously attached $kind: ${att.displayName}]")
                            }
                        }
                        if (msg.content.isNotBlank()) {
                            text(msg.content)
                        }
                    }
                )
            }

            add(
                content(role = "user") {
                    currentAttachments.forEach { attachment ->
                        when (attachment.type) {
                            AttachmentType.IMAGE -> {
                                val bmp: Bitmap? = attachment.compressedBitmap
                                if (bmp != null) {
                                    image(bmp)
                                }
                            }
                            AttachmentType.PDF -> {
                                val bytes: ByteArray? = attachment.pdfBytes
                                if (bytes != null && bytes.isNotEmpty()) {
                                    inlineData(bytes, "application/pdf")
                                }
                            }
                        }
                    }

                    val trimmed = currentText.trim()
                    if (trimmed.isNotEmpty()) {
                        text(trimmed)
                    } else if (currentAttachments.isNotEmpty()) {
                        text("Please analyze the attached file(s) and summarize the key details.")
                    }
                }
            )
        }

        return model.generateContentStream(requestContents)
            .mapNotNull { chunk -> chunk.text }
    }

    companion object {
        const val FIREBASE_MODEL_NAME = "gemini-2.5-flash"
        private const val DEFAULT_PROMPT =
            "You are Lumen AI, a helpful, concise, and clear AI assistant."
    }
}
