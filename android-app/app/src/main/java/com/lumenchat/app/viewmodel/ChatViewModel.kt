package com.lumenchat.app.viewmodel

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.lumenchat.app.BuildConfig
import com.lumenchat.app.data.local.LumenDatabase
import com.lumenchat.app.data.local.SettingsDataStore
import com.lumenchat.app.data.model.AppSettings
import com.lumenchat.app.data.model.AttachmentMeta
import com.lumenchat.app.data.model.AttachmentType
import com.lumenchat.app.data.model.ChatMessage
import com.lumenchat.app.data.model.ChatThread
import com.lumenchat.app.data.model.MessageRole
import com.lumenchat.app.data.model.PendingAttachment
import com.lumenchat.app.data.model.ReplyMode
import com.lumenchat.app.data.model.ThemeMode
import com.lumenchat.app.data.model.UserAccount
import com.lumenchat.app.data.remote.CloudApp
import com.lumenchat.app.data.remote.GeminiChatService
import com.lumenchat.app.data.remote.GoogleAccountService
import com.lumenchat.app.data.remote.SignInResult
import com.lumenchat.app.data.repository.ChatRepository
import com.lumenchat.app.util.AppReleaseInfo
import com.lumenchat.app.util.AppUpdateManager
import com.lumenchat.app.util.MediaProcessor
import com.lumenchat.app.util.TtsManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.withContext
import java.io.File
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

enum class UpdateStatus {
    IDLE,
    CHECKING,
    UP_TO_DATE,
    AVAILABLE,
    DOWNLOADING,
    READY_TO_INSTALL,
    ERROR
}

data class UpdateUiState(
    val currentVersionName: String = BuildConfig.VERSION_NAME,
    val status: UpdateStatus = UpdateStatus.IDLE,
    val availableRelease: AppReleaseInfo? = null,
    val downloadProgress: Float = 0f,
    val downloadedApk: File? = null,
    val statusMessage: String? = null,
    val bannerDismissed: Boolean = false,
    val dialogOpen: Boolean = false
)

data class ChatUiState(
    val threads: List<ChatThread> = emptyList(),
    val activeChatId: String? = null,
    val messages: List<ChatMessage> = emptyList(),
    val pendingAttachments: List<PendingAttachment> = emptyList(),
    val isStreaming: Boolean = false,
    val isListening: Boolean = false,
    val speakingMessageId: String? = null,
    val settings: AppSettings = AppSettings(),
    val canSignIn: Boolean = CloudApp.isConfigured,
    val account: UserAccount? = null,
    val isSigningIn: Boolean = false,
    val update: UpdateUiState = UpdateUiState()
) {
    val activeThread: ChatThread?
        get() = threads.firstOrNull { it.id == activeChatId }
}

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val database = LumenDatabase.getInstance(application)
    private val repository = ChatRepository(database.chatDao())
    private val settingsStore = SettingsDataStore(application)
    private val geminiService = GeminiChatService()
    private val accountService = GoogleAccountService(application)
    private val ttsManager = TtsManager(application)

    private val activeChatIdFlow = MutableStateFlow<String?>(null)
    private val streamingOverlayFlow = MutableStateFlow<ChatMessage?>(null)

    private val _uiState = MutableStateFlow(ChatUiState())
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    /**
     * What is in the message box. Kept out of [uiState], which arrives a frame later and
     * redraws the whole screen, so that fast typing stays smooth and loses no letters.
     */
    var draft by mutableStateOf("")
        private set

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    // Keeps recent binary attachments in memory for instant Retry on failed turns
    private val retryAttachmentsCache = mutableMapOf<String, List<PendingAttachment>>()
    private var activeStreamingJob: Job? = null
    private var lastSilentUpdateCheckMs: Long = 0L

    init {
        viewModelScope.launch {
            repository.observeChats().collect { threads ->
                val open = _uiState.value.activeThread
                _uiState.update { it.copy(threads = threads) }
                // The open chat was deleted on the website, or its account signed out
                if (open != null && threads.none { it.id == open.id } &&
                    activeChatIdFlow.value == open.id
                ) {
                    val unsentDraft = draft
                    startNewChat()
                    draft = unsentDraft
                }
            }
        }

        viewModelScope.launch {
            accountService.account.collectLatest { account ->
                _uiState.update { it.copy(account = account) }
                repository.followAccount(account?.uid)
            }
        }

        viewModelScope.launch {
            settingsStore.settingsFlow.collect { settings ->
                ttsManager.setSpeechRate(settings.speechRate)
                _uiState.update { it.copy(settings = settings) }
            }
        }

        viewModelScope.launch {
            ttsManager.speakingMessageId.collect { speakingId ->
                _uiState.update { it.copy(speakingMessageId = speakingId) }
            }
        }

        viewModelScope.launch {
            activeChatIdFlow
                .flatMapLatest { chatId ->
                    if (chatId == null) flowOf(emptyList())
                    else repository.observeMessages(chatId)
                }
                .collect { persistedMessages ->
                    val overlay = streamingOverlayFlow.value
                    val merged = if (overlay != null && overlay.chatId == activeChatIdFlow.value) {
                        val exists = persistedMessages.any { it.id == overlay.id }
                        if (exists) persistedMessages.map { if (it.id == overlay.id) overlay else it }
                        else persistedMessages + overlay
                    } else {
                        persistedMessages
                    }
                    _uiState.update { it.copy(messages = merged) }
                }
        }

        // Silently check GitHub Releases for a newer APK on launch
        checkForUpdates(silent = true)
    }

    fun checkForUpdatesOnResume() {
        val current = _uiState.value.update.status
        if (current == UpdateStatus.CHECKING ||
            current == UpdateStatus.DOWNLOADING ||
            current == UpdateStatus.READY_TO_INSTALL
        ) {
            return
        }
        val now = System.currentTimeMillis()
        if (now - lastSilentUpdateCheckMs < 45_000L) {
            return
        }
        checkForUpdates(silent = true)
    }

    fun checkForUpdates(silent: Boolean = false) {
        if (_uiState.value.update.status == UpdateStatus.CHECKING ||
            _uiState.value.update.status == UpdateStatus.DOWNLOADING
        ) {
            return
        }
        lastSilentUpdateCheckMs = System.currentTimeMillis()

        _uiState.update { state ->
            state.copy(
                update = state.update.copy(
                    status = UpdateStatus.CHECKING,
                    statusMessage = if (silent) null else "Checking for updates…"
                )
            )
        }

        viewModelScope.launch {
            AppUpdateManager.fetchAvailableUpdate()
                .onSuccess { release ->
                    if (release != null) {
                        _uiState.update { state ->
                            state.copy(
                                update = state.update.copy(
                                    status = UpdateStatus.AVAILABLE,
                                    availableRelease = release,
                                    downloadedApk = null,
                                    downloadProgress = 0f,
                                    bannerDismissed = false,
                                    statusMessage = "New version ${release.tagName} is ready."
                                )
                            )
                        }
                        if (!silent) {
                            _uiState.update { state ->
                                state.copy(update = state.update.copy(dialogOpen = true))
                            }
                        }
                    } else {
                        _uiState.update { state ->
                            state.copy(
                                update = state.update.copy(
                                    status = UpdateStatus.UP_TO_DATE,
                                    availableRelease = null,
                                    statusMessage = "You're on the latest version (v${BuildConfig.VERSION_NAME})."
                                )
                            )
                        }
                        if (!silent) {
                            emitSnackbar("You're up to date (v${BuildConfig.VERSION_NAME})")
                        }
                    }
                }
                .onFailure { err ->
                    _uiState.update { state ->
                        state.copy(
                            update = state.update.copy(
                                status = if (silent) UpdateStatus.IDLE else UpdateStatus.ERROR,
                                statusMessage = if (silent) null else (err.localizedMessage ?: "Couldn't check for updates.")
                            )
                        )
                    }
                    if (!silent) {
                        emitSnackbar("Could not check for updates right now.")
                    }
                }
        }
    }

    fun openUpdateDialog() {
        _uiState.update { state ->
            state.copy(update = state.update.copy(dialogOpen = true))
        }
    }

    fun dismissUpdateDialog() {
        _uiState.update { state ->
            state.copy(update = state.update.copy(dialogOpen = false))
        }
    }

    fun dismissUpdateBanner() {
        _uiState.update { state ->
            state.copy(update = state.update.copy(bannerDismissed = true))
        }
    }

    fun startUpdateDownload(release: AppReleaseInfo) {
        if (_uiState.value.update.status == UpdateStatus.DOWNLOADING) return

        _uiState.update { state ->
            state.copy(
                update = state.update.copy(
                    status = UpdateStatus.DOWNLOADING,
                    downloadProgress = 0f,
                    statusMessage = "Downloading ${release.tagName}…",
                    dialogOpen = true
                )
            )
        }

        viewModelScope.launch {
            AppUpdateManager.downloadApk(
                context = appContext,
                release = release,
                onProgress = { progress ->
                    _uiState.update { state ->
                        state.copy(update = state.update.copy(downloadProgress = progress))
                    }
                }
            )
                .onSuccess { apkFile ->
                    _uiState.update { state ->
                        state.copy(
                            update = state.update.copy(
                                status = UpdateStatus.READY_TO_INSTALL,
                                downloadedApk = apkFile,
                                downloadProgress = 1f,
                                statusMessage = "Ready to install ${release.tagName}."
                            )
                        )
                    }
                    if (AppUpdateManager.canInstallPackages(appContext)) {
                        installDownloadedUpdate()
                    }
                }
                .onFailure { err ->
                    _uiState.update { state ->
                        state.copy(
                            update = state.update.copy(
                                status = UpdateStatus.ERROR,
                                statusMessage = err.localizedMessage ?: "Failed to download update."
                            )
                        )
                    }
                    emitSnackbar("Update download failed. Please try again.")
                }
        }
    }

    fun installDownloadedUpdate() {
        val apk = _uiState.value.update.downloadedApk ?: return
        if (!apk.exists()) {
            val release = _uiState.value.update.availableRelease ?: return
            startUpdateDownload(release)
            return
        }
        AppUpdateManager.launchApkInstaller(appContext, apk)
            .onFailure { err ->
                emitSnackbar(err.localizedMessage ?: "Could not open Android installer.")
            }
    }

    fun onDraftChanged(text: String) {
        draft = text
    }

    fun onListeningChanged(listening: Boolean) {
        if (listening) {
            ttsManager.stop()
        }
        _uiState.update { it.copy(isListening = listening) }
    }

    fun emitSnackbar(message: String) {
        _snackbarEvents.tryEmit(message)
    }

    /** Opens the website's Google sign-in, which comes back through [finishGoogleSignIn]. */
    fun signInWithGoogle() = runSignIn { accountService.openSignInPage() }

    fun finishGoogleSignIn(link: Uri) = runSignIn { accountService.finishSignIn(link) }

    private fun runSignIn(step: suspend () -> SignInResult) {
        if (_uiState.value.isSigningIn || _uiState.value.account != null) return
        _uiState.update { it.copy(isSigningIn = true) }
        viewModelScope.launch {
            try {
                when (val result = step()) {
                    SignInResult.Success ->
                        emitSnackbar("Signed in. Your chats are now saved to your account.")
                    is SignInResult.Failed -> emitSnackbar(result.message)
                    SignInResult.InBrowser -> Unit
                }
            } finally {
                _uiState.update { it.copy(isSigningIn = false) }
            }
        }
    }

    fun signOut() {
        ttsManager.stop()
        viewModelScope.launch {
            // Let a stopped reply be saved to the account first
            activeStreamingJob?.cancelAndJoin()
            startNewChat()
            accountService.signOut()
            emitSnackbar("Signed out")
        }
    }

    fun startNewChat() {
        ttsManager.stop()
        stopGenerating()
        activeChatIdFlow.value = null
        streamingOverlayFlow.value = null
        draft = ""
        _uiState.update {
            it.copy(
                activeChatId = null,
                messages = emptyList(),
                pendingAttachments = emptyList()
            )
        }
    }

    fun selectChat(chatId: String) {
        if (chatId == activeChatIdFlow.value) return
        ttsManager.stop()
        stopGenerating()
        activeChatIdFlow.value = chatId
        streamingOverlayFlow.value = null
        _uiState.update {
            it.copy(
                activeChatId = chatId,
                pendingAttachments = emptyList()
            )
        }
    }

    fun renameChat(chatId: String, newTitle: String) {
        val trimmed = newTitle.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            repository.renameChat(chatId, trimmed.take(120))
        }
    }

    fun deleteChat(chatId: String) {
        ttsManager.stop()
        if (activeChatIdFlow.value == chatId) {
            startNewChat()
        }
        viewModelScope.launch {
            repository.deleteChat(chatId)
            emitSnackbar("Conversation deleted")
        }
    }

    fun clearAllHistory() {
        ttsManager.stop()
        startNewChat()
        retryAttachmentsCache.clear()
        viewModelScope.launch {
            repository.clearAllChats()
            emitSnackbar("All chat history cleared")
        }
    }

    fun addImageUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val currentCount = _uiState.value.pendingAttachments.size
            val slotsLeft = (MAX_ATTACHMENTS - currentCount).coerceAtLeast(0)
            if (slotsLeft == 0) {
                emitSnackbar("You can attach up to $MAX_ATTACHMENTS items per message.")
                return@launch
            }

            uris.take(slotsLeft).forEach { uri ->
                MediaProcessor.processImageUri(appContext, uri)
                    .onSuccess { attachment ->
                        _uiState.update { state ->
                            state.copy(pendingAttachments = state.pendingAttachments + attachment)
                        }
                    }
                    .onFailure { err ->
                        emitSnackbar(err.message ?: "Failed to process selected photo.")
                    }
            }
        }
    }

    fun addPdfUri(uri: Uri) {
        viewModelScope.launch {
            if (_uiState.value.pendingAttachments.size >= MAX_ATTACHMENTS) {
                emitSnackbar("You can attach up to $MAX_ATTACHMENTS items per message.")
                return@launch
            }
            MediaProcessor.processPdfUri(appContext, uri)
                .onSuccess { attachment ->
                    _uiState.update { state ->
                        state.copy(pendingAttachments = state.pendingAttachments + attachment)
                    }
                }
                .onFailure { err ->
                    emitSnackbar(err.message ?: "Could not attach PDF document.")
                }
        }
    }

    fun removePendingAttachment(attachmentId: String) {
        _uiState.update { state ->
            state.copy(
                pendingAttachments = state.pendingAttachments.filterNot { it.id == attachmentId }
            )
        }
    }

    fun toggleSpeakMessage(messageId: String, markdownContent: String) {
        val rate = _uiState.value.settings.speechRate
        val started = ttsManager.toggleSpeak(messageId, markdownContent, rate)
        if (!started) {
            emitSnackbar("Text-to-speech engine is not ready yet.")
        }
    }

    fun stopSpeaking() {
        ttsManager.stop()
    }

    fun updateSystemInstruction(instruction: String) {
        viewModelScope.launch {
            settingsStore.updateSystemInstruction(instruction)
        }
    }

    fun updateAutoRead(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.updateAutoReadResponses(enabled)
        }
    }

    fun updateSpeechRate(rate: Float) {
        ttsManager.setSpeechRate(rate)
        viewModelScope.launch {
            settingsStore.updateSpeechRate(rate)
        }
    }

    fun updateThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            settingsStore.updateThemeMode(mode)
        }
    }

    fun toggleDayNight(currentlyDark: Boolean) {
        val next = if (currentlyDark) ThemeMode.LIGHT else ThemeMode.DARK
        updateThemeMode(next)
    }

    fun updateReplyMode(mode: ReplyMode) {
        viewModelScope.launch {
            settingsStore.updateReplyMode(mode)
        }
    }

    fun updateServerUrl(url: String) {
        val cleaned = url.trim().trimEnd('/')
        val previous = _uiState.value.settings.serverUrl
        viewModelScope.launch {
            settingsStore.updateServerUrl(cleaned)
            if (cleaned != previous && cleaned.isNotEmpty()) {
                emitSnackbar("AI Server URL saved")
            }
        }
    }

    fun stopGenerating() {
        activeStreamingJob?.cancel()
        activeStreamingJob = null
    }

    fun sendMessage(overridePrompt: String? = null) {
        val currentState = _uiState.value
        if (currentState.isStreaming) return

        val promptText = (overridePrompt ?: draft).trim()
        val attachmentsToSend =
            if (overridePrompt != null) emptyList() else currentState.pendingAttachments

        if (promptText.isBlank() && attachmentsToSend.isEmpty()) return

        // Stop TTS immediately when sending a new message
        ttsManager.stop()

        if (overridePrompt == null) {
            draft = ""
            _uiState.update { it.copy(pendingAttachments = emptyList()) }
        }

        activeStreamingJob = viewModelScope.launch {
            val now = System.currentTimeMillis()
            val chatId = activeChatIdFlow.value ?: "chat_${UUID.randomUUID()}".also { newId ->
                val title = deriveTitle(promptText, attachmentsToSend)
                repository.createChat(
                    ChatThread(
                        id = newId,
                        title = title,
                        createdAt = now,
                        updatedAt = now
                    )
                )
                activeChatIdFlow.value = newId
                _uiState.update { it.copy(activeChatId = newId) }
            }

            val historyBeforeUser = repository.getMessagesOnce(chatId)

            val userMsg = ChatMessage(
                id = "msg_${UUID.randomUUID()}",
                chatId = chatId,
                role = MessageRole.USER,
                content = promptText,
                attachments = attachmentsToSend.map { pending ->
                    AttachmentMeta(
                        id = pending.id,
                        type = pending.type,
                        displayName = pending.displayName,
                        sizeBytes = pending.sizeBytes,
                        mimeType = pending.mimeType,
                        localFilePath = pending.localFilePath
                    )
                },
                createdAt = now
            )
            repository.saveMessage(userMsg)

            val assistantMsgId = "msg_${UUID.randomUUID()}"
            retryAttachmentsCache[assistantMsgId] = attachmentsToSend

            streamIntoAssistantMessage(
                chatId = chatId,
                assistantMsgId = assistantMsgId,
                historyBeforeCurrentTurn = historyBeforeUser,
                currentUserPrompt = promptText,
                currentAttachments = attachmentsToSend,
                isRetry = false
            )
        }
    }

    fun retryFailedMessage(failedMessageId: String) {
        val state = _uiState.value
        if (state.isStreaming) return
        val chatId = state.activeChatId ?: return
        ttsManager.stop()

        activeStreamingJob = viewModelScope.launch {
            val allMessages = repository.getMessagesOnce(chatId)
            val failedIndex = allMessages.indexOfFirst { it.id == failedMessageId }
            if (failedIndex <= 0) return@launch

            val precedingUserMsg = allMessages.subList(0, failedIndex)
                .lastOrNull { it.role == MessageRole.USER } ?: return@launch
            val userIndex = allMessages.indexOf(precedingUserMsg)
            val priorHistory = allMessages.subList(0, userIndex)
            val cachedAttachments = retryAttachmentsCache[failedMessageId].orEmpty()

            streamIntoAssistantMessage(
                chatId = chatId,
                assistantMsgId = failedMessageId,
                historyBeforeCurrentTurn = priorHistory,
                currentUserPrompt = precedingUserMsg.content,
                currentAttachments = cachedAttachments,
                isRetry = true
            )
        }
    }

    private suspend fun streamIntoAssistantMessage(
        chatId: String,
        assistantMsgId: String,
        historyBeforeCurrentTurn: List<ChatMessage>,
        currentUserPrompt: String,
        currentAttachments: List<PendingAttachment>,
        isRetry: Boolean
    ) {
        val accumulated = StringBuilder()
        var isError = false
        var wasCancelled = false

        val initialOverlay = ChatMessage(
            id = assistantMsgId,
            chatId = chatId,
            role = MessageRole.ASSISTANT,
            content = "",
            isError = false,
            isStreaming = true,
            createdAt = System.currentTimeMillis()
        )
        streamingOverlayFlow.value = initialOverlay
        _uiState.update { state ->
            val exists = state.messages.any { it.id == assistantMsgId }
            val updatedList = if (exists) {
                state.messages.map { if (it.id == assistantMsgId) initialOverlay else it }
            } else {
                state.messages + initialOverlay
            }
            state.copy(isStreaming = true, messages = updatedList)
        }

        try {
            val currentSettings = _uiState.value.settings
            geminiService.streamResponse(
                history = historyBeforeCurrentTurn,
                currentText = currentUserPrompt,
                currentAttachments = currentAttachments,
                systemInstruction = currentSettings.systemInstruction,
                serverUrl = currentSettings.serverUrl,
                replyMode = currentSettings.replyMode
            ).collect { delta ->
                accumulated.append(delta)
                val updated = initialOverlay.copy(content = accumulated.toString())
                streamingOverlayFlow.value = updated
                _uiState.update { state ->
                    state.copy(
                        messages = state.messages.map {
                            if (it.id == assistantMsgId) updated else it
                        }
                    )
                }
            }
        } catch (ce: CancellationException) {
            wasCancelled = true
            throw ce
        } catch (e: Exception) {
            isError = true
            val errorText = e.localizedMessage
                ?: "Network error while generating response. Please retry."
            if (accumulated.isNotEmpty()) {
                accumulated.append("\n\n_Error: ").append(errorText).append("_")
            } else {
                accumulated.append(errorText)
            }
            emitSnackbar("Generation failed. Tap Retry to try again.")
        } finally {
            val finalContent = when {
                accumulated.isNotBlank() -> accumulated.toString()
                wasCancelled -> "_Generation stopped._"
                else -> "No response received. Please retry."
            }
            val finalIsError = isError || (!wasCancelled && accumulated.isBlank())

            streamingOverlayFlow.value = null
            _uiState.update { it.copy(isStreaming = false) }

            withContext(NonCancellable) {
                if (isRetry) {
                    repository.updateMessage(assistantMsgId, chatId, finalContent, finalIsError)
                } else {
                    repository.saveMessage(
                        ChatMessage(
                            id = assistantMsgId,
                            chatId = chatId,
                            role = MessageRole.ASSISTANT,
                            content = finalContent,
                            isError = finalIsError,
                            isStreaming = false,
                            createdAt = System.currentTimeMillis()
                        )
                    )
                }
            }

            if (_uiState.value.settings.autoReadResponses && !finalIsError && !wasCancelled) {
                ttsManager.toggleSpeak(
                    messageId = assistantMsgId,
                    rawMarkdown = finalContent,
                    speechRate = _uiState.value.settings.speechRate
                )
            }
        }
    }

    private fun deriveTitle(text: String, attachments: List<PendingAttachment>): String {
        val cleaned = text.replace(Regex("\\s+"), " ").trim()
        if (cleaned.isNotEmpty()) {
            return if (cleaned.length > 48) "${cleaned.take(48).trimEnd()}…" else cleaned
        }
        val first = attachments.firstOrNull()
        if (first != null) {
            val prefix = if (first.type == AttachmentType.PDF) "PDF: " else "Photo: "
            return (prefix + first.displayName).take(48)
        }
        return "New chat"
    }

    override fun onCleared() {
        super.onCleared()
        activeStreamingJob?.cancel()
        ttsManager.shutdown()
    }

    companion object {
        private const val MAX_ATTACHMENTS = 6
    }
}
