package com.lumenchat.app.data.model

import android.graphics.Bitmap
import android.net.Uri
import java.util.UUID

enum class AttachmentType {
    IMAGE,
    PDF
}

enum class MessageRole {
    USER,
    ASSISTANT
}

data class AttachmentMeta(
    val id: String = UUID.randomUUID().toString(),
    val type: AttachmentType,
    val displayName: String,
    val sizeBytes: Long,
    val mimeType: String,
    val localFilePath: String? = null
)

data class PendingAttachment(
    val id: String = UUID.randomUUID().toString(),
    val type: AttachmentType,
    val displayName: String,
    val sizeBytes: Long,
    val mimeType: String,
    val sourceUri: Uri,
    val localFilePath: String? = null,
    val compressedBitmap: Bitmap? = null,
    val pdfBytes: ByteArray? = null
)

/** A person signed in with Google */
data class UserAccount(
    val uid: String,
    val name: String,
    val email: String
)

data class ChatThread(
    val id: String,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long
)

data class ChatMessage(
    val id: String,
    val chatId: String,
    val role: MessageRole,
    val content: String,
    val attachments: List<AttachmentMeta> = emptyList(),
    val isError: Boolean = false,
    val isStreaming: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

/** FAST = quick everyday chat, SMART = stronger model for hard questions */
enum class ReplyMode(val apiValue: String) {
    FAST("fast"),
    SMART("smart")
}

data class AppSettings(
    val systemInstruction: String = DEFAULT_SYSTEM_INSTRUCTION,
    val autoReadResponses: Boolean = false,
    val speechRate: Float = 1.0f,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val serverUrl: String = "",
    val replyMode: ReplyMode = ReplyMode.FAST
) {
    companion object {
        const val DEFAULT_SYSTEM_INSTRUCTION =
            "You are Lumen AI, a helpful, concise, and clear AI assistant. Use clean Markdown formatting when useful, include language tags on code blocks, and answer questions about attached images and PDF documents thoroughly."
    }
}
