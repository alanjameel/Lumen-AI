package com.lumenchat.app.data.remote

import android.util.Log
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import com.lumenchat.app.data.model.AttachmentMeta
import com.lumenchat.app.data.model.AttachmentType
import com.lumenchat.app.data.model.ChatMessage
import com.lumenchat.app.data.model.MessageRole
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

data class CloudChat(
    val id: String,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long,
    /** True once the server has it, false while the change still waits on this phone */
    val confirmed: Boolean
)

data class CloudChats(
    val chats: List<CloudChat>,
    val removedIds: List<String>,
    /** False when this is only the copy saved on this phone */
    val fromServer: Boolean
)

data class CloudMessage(val message: ChatMessage, val confirmed: Boolean)

/**
 * Chats in the signed-in person's account, in the same format the website uses.
 *
 * Writes are never awaited: Firestore keeps them on the phone and sends them in order,
 * also after a restart, so chatting works the same without internet.
 * The fields must match firestore.rules exactly.
 */
class CloudChatStore {

    private fun chats(uid: String): CollectionReference =
        CloudApp.firestore.collection("users").document(uid).collection("chats")

    private fun messages(uid: String, chatId: String): CollectionReference =
        chats(uid).document(chatId).collection("messages")

    private fun chat(uid: String, chatId: String): DocumentReference = chats(uid).document(chatId)

    fun isSignedInAs(uid: String): Boolean =
        uid.isNotEmpty() && CloudApp.isConfigured && CloudApp.auth.currentUser?.uid == uid

    fun createChat(uid: String, chatId: String, title: String, messageCount: Int) {
        chat(uid, chatId).set(
            mapOf(
                "ownerId" to uid,
                "title" to cleanTitle(title),
                "messageCount" to messageCount.coerceIn(0, 10_000),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).logFailure("create chat")
    }

    fun renameChat(uid: String, chatId: String, title: String) {
        chat(uid, chatId).update(
            mapOf("title" to cleanTitle(title), "updatedAt" to FieldValue.serverTimestamp())
        ).logFailure("rename chat")
    }

    fun touchChat(uid: String, chatId: String, messageCount: Int) {
        chat(uid, chatId).update(
            mapOf(
                "messageCount" to messageCount.coerceIn(0, 10_000),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).logFailure("touch chat")
    }

    fun createMessage(uid: String, message: ChatMessage) {
        messages(uid, message.chatId).document(message.id).set(
            mapOf(
                "ownerId" to uid,
                "chatId" to message.chatId,
                "role" to if (message.role == MessageRole.USER) "user" else "assistant",
                "content" to message.content.take(MAX_CONTENT),
                "attachments" to message.attachments.take(6).map { att ->
                    mapOf(
                        "id" to att.id.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(128).ifEmpty { "file" },
                        "type" to att.type.name.lowercase(),
                        "name" to att.displayName.take(255).ifEmpty { "file" },
                        "sizeBytes" to att.sizeBytes.coerceIn(0L, 15_728_640L),
                        "mimeType" to att.mimeType.take(100).ifEmpty { "application/octet-stream" }
                    )
                },
                "isError" to message.isError,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).logFailure("create message")
    }

    fun updateMessage(uid: String, chatId: String, messageId: String, content: String, isError: Boolean) {
        messages(uid, chatId).document(messageId)
            .update(mapOf("content" to content.take(MAX_CONTENT), "isError" to isError))
            .logFailure("update message")
    }

    /** Messages go first: the rules only let them be listed while their chat still exists. */
    suspend fun deleteChat(uid: String, chatId: String) {
        try {
            val saved = withTimeoutOrNull(8_000) { ownedBy(uid, messages(uid, chatId)).get().await() }
            saved?.documents.orEmpty().chunked(400).forEach { part ->
                val batch = CloudApp.firestore.batch()
                part.forEach { batch.delete(it.reference) }
                batch.commit().logFailure("delete messages")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Could not list messages to delete", e)
        }
        chat(uid, chatId).delete().logFailure("delete chat")
    }

    fun observeChats(uid: String): Flow<CloudChats> = ownedBy(uid, chats(uid)).snapshots().map { snapshot ->
        CloudChats(
            chats = snapshot.documents.map { doc ->
                CloudChat(
                    id = doc.id,
                    title = doc.getString("title") ?: "New chat",
                    createdAt = doc.millis("createdAt"),
                    updatedAt = doc.millis("updatedAt"),
                    confirmed = !doc.metadata.hasPendingWrites()
                )
            },
            removedIds = snapshot.documentChanges
                .filter { it.type == DocumentChange.Type.REMOVED }
                .map { it.document.id },
            fromServer = !snapshot.metadata.isFromCache
        )
    }

    fun observeMessages(uid: String, chatId: String): Flow<List<CloudMessage>> =
        ownedBy(uid, messages(uid, chatId)).snapshots().map { it.toMessages(chatId) }

    suspend fun fetchMessages(uid: String, chatId: String): List<CloudMessage> =
        ownedBy(uid, messages(uid, chatId)).get().await().toMessages(chatId)

    private fun ownedBy(uid: String, collection: CollectionReference): Query =
        collection.whereEqualTo("ownerId", uid)

    private fun Query.snapshots(): Flow<QuerySnapshot> = callbackFlow {
        val registration = addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
            if (error != null) close(error) else if (snapshot != null) trySend(snapshot)
        }
        awaitClose { registration.remove() }
    }.buffer(Channel.UNLIMITED)

    private fun QuerySnapshot.toMessages(chatId: String): List<CloudMessage> = documents.map { doc ->
        CloudMessage(
            message = ChatMessage(
                id = doc.id,
                chatId = chatId,
                role = if (doc.getString("role") == "assistant") MessageRole.ASSISTANT else MessageRole.USER,
                content = doc.getString("content").orEmpty(),
                attachments = (doc.get("attachments") as? List<*>).orEmpty()
                    .filterIsInstance<Map<*, *>>()
                    .map { att ->
                        AttachmentMeta(
                            id = att["id"] as? String ?: "file",
                            type = if (att["type"] == "pdf") AttachmentType.PDF else AttachmentType.IMAGE,
                            displayName = att["name"] as? String ?: "Attachment",
                            sizeBytes = (att["sizeBytes"] as? Number)?.toLong() ?: 0L,
                            mimeType = att["mimeType"] as? String ?: "application/octet-stream"
                        )
                    },
                isError = doc.getBoolean("isError") ?: false,
                createdAt = doc.millis("createdAt")
            ),
            confirmed = !doc.metadata.hasPendingWrites()
        )
    }

    private fun DocumentSnapshot.millis(field: String): Long =
        getTimestamp(field, ServerTimestampBehavior.ESTIMATE)?.toDate()?.time ?: System.currentTimeMillis()

    private fun cleanTitle(title: String): String =
        title.replace(Regex("\\s+"), " ").trim().take(120).ifEmpty { "New chat" }

    private fun Task<*>.logFailure(action: String) {
        addOnFailureListener { Log.w(TAG, "Could not $action in the account", it) }
    }

    private companion object {
        const val TAG = "CloudChatStore"
        const val MAX_CONTENT = 100_000
    }
}
