package com.lumenchat.app.data.repository

import android.database.sqlite.SQLiteConstraintException
import android.util.Log
import com.lumenchat.app.data.local.ChatDao
import com.lumenchat.app.data.local.ChatEntity
import com.lumenchat.app.data.local.MessageEntity
import com.lumenchat.app.data.model.ChatMessage
import com.lumenchat.app.data.model.ChatThread
import com.lumenchat.app.data.model.MessageRole
import com.lumenchat.app.data.remote.CloudChatStore
import com.lumenchat.app.data.remote.CloudChats
import com.lumenchat.app.data.remote.CloudMessage
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The phone's database is what the app shows. For a signed-in person it is kept the same
 * as their account, so chats also appear on the website and on other phones.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ChatRepository(
    private val chatDao: ChatDao,
    private val cloud: CloudChatStore = CloudChatStore()
) {
    /** Account whose chats are shown, or "" for a guest */
    private val owner = MutableStateFlow(GUEST)

    // Each database change and its matching account change happen together
    private val writeLock = Mutex()

    // Chats being deleted from the account, so a late update does not bring them back
    private val deletedIds: MutableSet<String> = ConcurrentHashMap.newKeySet()
    private val background = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun observeChats(): Flow<List<ChatThread>> = owner
        .flatMapLatest { chatDao.observeChats(it) }
        .map { list ->
            list.map {
                ChatThread(
                    id = it.id,
                    title = it.title,
                    createdAt = it.createdAt,
                    updatedAt = it.updatedAt
                )
            }
        }

    /** Messages on the phone, kept up to date with the account while the chat is open. */
    fun observeMessages(chatId: String): Flow<List<ChatMessage>> = channelFlow {
        launch {
            combine(owner, chatDao.observeChat(chatId)) { uid, chat ->
                // The account only lets messages be read after it has received their chat
                uid.takeIf { it != GUEST && chat?.ownerId == it && chat.inCloud }
            }.distinctUntilChanged().collectLatest { uid ->
                if (uid != null) {
                    cloud.observeMessages(uid, chatId)
                        .retrying("messages")
                        .collect { mergeMessages(chatId, it) }
                }
            }
        }
        chatDao.observeMessages(chatId).collect { list -> send(list.map { it.toMessage() }) }
    }

    suspend fun getMessagesOnce(chatId: String): List<ChatMessage> {
        val saved = chatDao.getMessagesOnce(chatId)
        if (saved.isEmpty()) {
            val chat = chatDao.getChat(chatId)
            if (chat != null && chat.inCloud && cloud.isSignedInAs(chat.ownerId)) {
                // Opened for the first time on this phone: its messages may still be on the way
                try {
                    withTimeoutOrNull(6_000) { cloud.fetchMessages(chat.ownerId, chatId) }
                        ?.let { mergeMessages(chatId, it) }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Could not load earlier messages", e)
                }
                return chatDao.getMessagesOnce(chatId).map { it.toMessage() }
            }
        }
        return saved.map { it.toMessage() }
    }

    suspend fun createChat(thread: ChatThread) = writeLock.withLock {
        val uid = owner.value.takeIf { cloud.isSignedInAs(it) } ?: GUEST
        chatDao.upsertChat(
            ChatEntity(
                id = thread.id,
                title = thread.title,
                createdAt = thread.createdAt,
                updatedAt = thread.updatedAt,
                ownerId = uid
            )
        )
        if (uid != GUEST) cloud.createChat(uid, thread.id, thread.title, messageCount = 0)
    }

    suspend fun renameChat(chatId: String, title: String) = writeLock.withLock {
        chatDao.renameChat(chatId, title, System.currentTimeMillis())
        accountOf(chatId)?.let { cloud.renameChat(it, chatId, title) }
        Unit
    }

    suspend fun saveMessage(message: ChatMessage) = writeLock.withLock {
        // Keeps the order right when the phone's clock differs from the account's
        val last = chatDao.lastMessageTime(message.chatId) ?: 0L
        val ordered = message.copy(createdAt = maxOf(message.createdAt, last + 1))
        try {
            chatDao.upsertMessages(listOf(ordered.toEntity()))
        } catch (e: SQLiteConstraintException) {
            // The chat was deleted while its reply was still arriving
            return@withLock
        }
        chatDao.touchChat(ordered.chatId, ordered.createdAt)
        accountOf(ordered.chatId)?.let { uid ->
            cloud.createMessage(uid, ordered)
            cloud.touchChat(uid, ordered.chatId, chatDao.countMessages(ordered.chatId))
        }
        Unit
    }

    suspend fun updateMessage(messageId: String, chatId: String, content: String, isError: Boolean) =
        writeLock.withLock {
            chatDao.updateMessageContent(messageId, content, isError)
            accountOf(chatId)?.let { cloud.updateMessage(it, chatId, messageId, content, isError) }
            Unit
        }

    suspend fun deleteChat(chatId: String) = deleteChats(listOf(chatId))

    suspend fun clearAllChats() = deleteChats(chatDao.getChats(owner.value).map { it.id })

    private suspend fun deleteChats(ids: List<String>) {
        val inAccount = writeLock.withLock {
            ids.mapNotNull { id ->
                val uid = accountOf(id)
                deletedIds += id
                chatDao.deleteChat(id)
                uid?.let { it to id }
            }
        }
        // Continues even if the screen is closed
        background.launch { inAccount.forEach { (uid, id) -> cloud.deleteChat(uid, id) } }
    }

    /**
     * Shows the chats of [uid] (null for a guest) and keeps them in step with the account
     * until cancelled.
     */
    suspend fun followAccount(uid: String?) {
        // Chats of an account that is no longer signed in stay in that account, not on the phone.
        // Any that the account has not received yet are kept, hidden, until that person returns.
        writeLock.withLock { chatDao.deleteSyncedChatsOfOthers(uid ?: GUEST) }
        owner.value = uid ?: GUEST
        if (uid == null) return

        moveGuestChatsToAccount(uid)

        val knownAtStart = chatDao.getChats(uid).filter { it.inCloud }.map { it.id }
        var checkedAtStart = false
        cloud.observeChats(uid).retrying("chats").collect { update ->
            mergeChats(uid, update)
            if (update.fromServer && !checkedAtStart) {
                // Deleted on the website while this app was closed
                checkedAtStart = true
                removeFromPhone(uid, knownAtStart - update.chats.map { it.id }.toSet())
            }
        }
    }

    private suspend fun moveGuestChatsToAccount(uid: String) {
        // Oldest first: the account puts its own time on them, and this keeps their order
        chatDao.getChats(GUEST).sortedBy { it.updatedAt }.forEach { listed ->
            writeLock.withLock {
                val chat = chatDao.getChat(listed.id) ?: return@withLock
                val messages = chatDao.getMessagesOnce(chat.id)
                cloud.createChat(uid, chat.id, chat.title, messages.size)
                messages.forEach { cloud.createMessage(uid, it.toMessage()) }
                chatDao.setOwner(chat.id, uid)
            }
        }
    }

    private suspend fun mergeChats(uid: String, update: CloudChats) {
        removeFromPhone(uid, update.removedIds)
        writeLock.withLock {
            val saved = chatDao.getChats(uid).associateBy { it.id }
            update.chats.forEach { chat ->
                val current = saved[chat.id]
                // A change that is still being sent is already on the phone
                if (chat.id in deletedIds || (current != null && !chat.confirmed)) return@forEach
                val merged = ChatEntity(
                    id = chat.id,
                    title = chat.title,
                    createdAt = chat.createdAt,
                    updatedAt = chat.updatedAt,
                    ownerId = uid,
                    inCloud = chat.confirmed
                )
                if (merged != current) chatDao.upsertChat(merged)
            }
        }
    }

    /** Only removes chats the account had received, never one that could not be sent. */
    private suspend fun removeFromPhone(uid: String, ids: List<String>) {
        if (ids.isEmpty()) return
        writeLock.withLock {
            ids.forEach { id ->
                val chat = chatDao.getChat(id)
                if (chat != null && chat.ownerId == uid && chat.inCloud) chatDao.deleteChat(id)
            }
        }
    }

    private suspend fun mergeMessages(chatId: String, incoming: List<CloudMessage>) = writeLock.withLock {
        val saved = chatDao.getMessagesOnce(chatId).associateBy { it.id }
        val changed = incoming.mapNotNull { (message, confirmed) ->
            val current = saved[message.id]
            if (current != null && !confirmed) return@mapNotNull null
            // Photos stay on the phone they were sent from
            val files = current?.attachments.orEmpty().associate { it.id to it.localFilePath }
            message.copy(
                attachments = message.attachments.map { it.copy(localFilePath = files[it.id]) }
            ).toEntity().takeIf { it != current }
        }
        if (changed.isNotEmpty()) {
            try {
                chatDao.upsertMessages(changed)
            } catch (e: SQLiteConstraintException) {
                Log.i(TAG, "Chat was deleted while its messages arrived")
            }
        }
    }

    /** The signed-in account this chat belongs to, or null if it is only on this phone. */
    private suspend fun accountOf(chatId: String): String? =
        chatDao.getChat(chatId)?.ownerId?.takeIf { cloud.isSignedInAs(it) }

    private fun <T> Flow<T>.retrying(what: String): Flow<T> = retryWhen { cause, attempt ->
        Log.w(TAG, "Account $what stopped updating", cause)
        delay(minOf(60_000L, 3_000L * (attempt + 1)))
        attempt < 20
    }.catch { Log.w(TAG, "Account $what gave up", it) }

    private fun MessageEntity.toMessage() = ChatMessage(
        id = id,
        chatId = chatId,
        role = runCatching { MessageRole.valueOf(role) }.getOrDefault(MessageRole.USER),
        content = content,
        attachments = attachments,
        isError = isError,
        createdAt = createdAt
    )

    private fun ChatMessage.toEntity() = MessageEntity(
        id = id,
        chatId = chatId,
        role = role.name,
        content = content,
        attachments = attachments,
        isError = isError,
        createdAt = createdAt
    )

    private companion object {
        const val TAG = "ChatRepository"
        const val GUEST = ""
    }
}
