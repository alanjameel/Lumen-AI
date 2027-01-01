package com.lumenchat.app.data.remote

import android.graphics.Bitmap
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.content
import com.lumenchat.app.data.model.ChatMessage
import com.lumenchat.app.data.model.MessageRole
import com.lumenchat.app.data.model.PendingAttachment
import com.lumenchat.app.data.model.AttachmentType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.mapNotNull

class GeminiChatService {

    /**
     * Streams tokens from Firebase AI Logic using gemini-4-hydrogen
     * with full multi-turn history and multimodal image + PDF inline data support.
     */
    fun streamResponse(
        history: List<ChatMessage>,
        currentText: String,
        currentAttachments: List<PendingAttachment>,
        systemInstruction: String
    ): Flow<String> {
        runCatching { FirebaseApp.getInstance() }.getOrElse {
            throw IllegalStateException(
                "Firebase is not configured yet. Add your Firebase google-services.json as the GOOGLE_SERVICES_JSON secret in GitHub and re-run the Build Android APK action."
            )
        }

        val model = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = MODEL_NAME,
            systemInstruction = content {
                text(systemInstruction.ifBlank { DEFAULT_PROMPT })
            }
        )

        val requestContents = buildList<Content> {
            // Replay prior successful conversation turns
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

            // Current multimodal user turn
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

        return model.generateContentStream(*requestContents.toTypedArray())
            .mapNotNull { chunk -> chunk.text }
    }

    companion object {
        const val MODEL_NAME = "gemini-4-hydrogen"
        private const val DEFAULT_PROMPT =
            "You are Lumen, a helpful, concise, and clear AI assistant."
    }
}
