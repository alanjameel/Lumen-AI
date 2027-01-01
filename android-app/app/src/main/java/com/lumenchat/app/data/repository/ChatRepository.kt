package com.lumenchat.app.data.repository

import android.database.sqlite.SQLiteConstraintException
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.lumenchat.app.data.local.ChatDao
import com.lumenchat.app.data.local.ChatEntity
import com.lumenchat.app.data.local.MessageEntity
import com.lumenchat.app.data.model.ChatMessage
import com.lumenchat.app.data.model.ChatThread
import com.lumenchat.app.data.model.MessageRole
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/**
 * Offline-first repository backed by Room with best-effort Cloud Firestore sync
 * when Firebase is configured and a user is authenticated.
 */
class ChatRepository(
    private val chatDao: ChatDao
) {
    private val firestoreOrNull: FirebaseFirestore?
        get() = runCatching {
            if (FirebaseApp.getApps(FirebaseApp.getInstance().applicationContext).isNotEmpty()) {
                FirebaseFirestore.getInstance()
            } else null
        }.getOrNull()

    private val authOrNull: FirebaseAuth?
        get() = runCatching { FirebaseAuth.getInstance() }.getOrNull()
    fun observeChats(): Flow<List<ChatThread>> = chatDao.observeChats().map { list ->
        list.map {
            ChatThread(
                id = it.id,
                title = it.title,
                createdAt = it.createdAt,
                updatedAt = it.updatedAt
            )
        }
    }

    fun observeMessages(chatId: String): Flow<List<ChatMessage>> =
        chatDao.observeMessages(chatId).map { list ->
            list.map { entity ->
                ChatMessage(
                    id = entity.id,
                    chatId = entity.chatId,
                    role = runCatching { MessageRole.valueOf(entity.role) }
                        .getOrDefault(MessageRole.USER),
                    content = entity.content,
                    attachments = entity.attachments,
                    isError = entity.isError,
                    createdAt = entity.createdAt
                )
            }
        }

    suspend fun getMessagesOnce(chatId: String): List<ChatMessage> =
        chatDao.getMessagesOnce(chatId).map { entity ->
            ChatMessage(
                id = entity.id,
                chatId = entity.chatId,
                role = runCatching { MessageRole.valueOf(entity.role) }
                    .getOrDefault(MessageRole.USER),
                content = entity.content,
                attachments = entity.attachments,
                isError = entity.isError,
                createdAt = entity.createdAt
            )
        }

    suspend fun createChat(thread: ChatThread) {
        chatDao.upsertChat(
            ChatEntity(
                id = thread.id,
                title = thread.title,
                createdAt = thread.createdAt,
                updatedAt = thread.updatedAt
            )
        )
        syncChatToFirestore(thread)
    }

    suspend fun renameChat(chatId: String, title: String) {
        val now = System.currentTimeMillis()
        chatDao.renameChat(chatId, title, now)
        val firestore = firestoreOrNull ?: return
        val uid = authOrNull?.currentUser?.uid ?: return
        runCatching {
            firestore.collection("users").document(uid)
                .collection("chats").document(chatId)
                .update(
                    mapOf(
                        "title" to title.take(120),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
        }
    }

    suspend fun saveMessage(message: ChatMessage) {
        try {
            chatDao.upsertMessage(
                MessageEntity(
                    id = message.id,
                    chatId = message.chatId,
                    role = message.role.name,
                    content = message.content,
                    attachments = message.attachments,
                    isError = message.isError,
                    createdAt = message.createdAt
                )
            )
        } catch (e: SQLiteConstraintException) {
            // The chat was deleted while its reply was still arriving
            return
        }
        chatDao.touchChat(message.chatId, message.createdAt)
        syncMessageToFirestore(message)
    }

    suspend fun updateMessage(messageId: String, chatId: String, content: String, isError: Boolean) {
        chatDao.updateMessageContent(messageId, content, isError)
        val firestore = firestoreOrNull ?: return
        val uid = authOrNull?.currentUser?.uid ?: return
        runCatching {
            firestore.collection("users").document(uid)
                .collection("chats").document(chatId)
                .collection("messages").document(messageId)
                .update(
                    mapOf(
                        "content" to content.take(100_000),
                        "isError" to isError
                    )
                )
                .await()
        }
    }

    suspend fun deleteChat(chatId: String) {
        chatDao.deleteChat(chatId)
        val firestore = firestoreOrNull ?: return
        val uid = authOrNull?.currentUser?.uid ?: return
        runCatching {
            val chatRef = firestore.collection("users").document(uid)
                .collection("chats").document(chatId)
            val msgs = chatRef.collection("messages").get().await()
            val batch = firestore.batch()
            msgs.documents.forEach { batch.delete(it.reference) }
            batch.delete(chatRef)
            batch.commit().await()
        }
    }

    suspend fun clearAllChats() {
        chatDao.clearAllChats()
        val firestore = firestoreOrNull ?: return
        val uid = authOrNull?.currentUser?.uid ?: return
        runCatching {
            val chatsSnap = firestore.collection("users").document(uid)
                .collection("chats").get().await()
            for (chatDoc in chatsSnap.documents) {
                deleteChat(chatDoc.id)
            }
        }
    }

    private suspend fun syncChatToFirestore(thread: ChatThread) {
        val firestore = firestoreOrNull ?: return
        val uid = authOrNull?.currentUser?.uid ?: return
        runCatching {
            firestore.collection("users").document(uid)
                .collection("chats").document(thread.id)
                .set(
                    mapOf(
                        "ownerId" to uid,
                        "title" to thread.title.take(120),
                        "messageCount" to 0,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
        }
    }

    private suspend fun syncMessageToFirestore(message: ChatMessage) {
        val firestore = firestoreOrNull ?: return
        val uid = authOrNull?.currentUser?.uid ?: return
        runCatching {
            val attachmentMaps = message.attachments.take(6).map { att ->
                mapOf(
                    "id" to att.id,
                    "type" to att.type.name.lowercase(),
                    "name" to att.displayName.take(255),
                    "sizeBytes" to att.sizeBytes,
                    "mimeType" to att.mimeType.take(100)
                )
            }
            firestore.collection("users").document(uid)
                .collection("chats").document(message.chatId)
                .collection("messages").document(message.id)
                .set(
                    mapOf(
                        "ownerId" to uid,
                        "chatId" to message.chatId,
                        "role" to if (message.role == MessageRole.USER) "user" else "assistant",
                        "content" to message.content.take(100_000),
                        "attachments" to attachmentMaps,
                        "isError" to message.isError,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
        }
    }
}
