package com.lumenchat.app.ui

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.net.Uri
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.lumenchat.app.data.model.AttachmentMeta
import com.lumenchat.app.data.model.AttachmentType
import com.lumenchat.app.data.model.ChatThread
import com.lumenchat.app.data.model.PendingAttachment
import com.lumenchat.app.data.model.ReplyMode
import com.lumenchat.app.ui.components.MessageBubble
import com.lumenchat.app.ui.components.SettingsSheet
import com.lumenchat.app.ui.components.UpdateDialog
import com.lumenchat.app.ui.theme.AmbientGlassBackdrop
import com.lumenchat.app.ui.theme.GlassContainer
import com.lumenchat.app.ui.theme.LocalGlassPalette
import com.lumenchat.app.util.AppUpdateManager
import com.lumenchat.app.util.MediaProcessor
import com.lumenchat.app.util.SpeechInputManager
import com.lumenchat.app.viewmodel.ChatViewModel
import com.lumenchat.app.viewmodel.UpdateStatus
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    viewModel: ChatViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val glass = LocalGlassPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val listState = rememberLazyListState()

    var showAttachmentSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var fullScreenImage by remember { mutableStateOf<AttachmentMeta?>(null) }
    var threadToRename by remember { mutableStateOf<ChatThread?>(null) }
    var threadToDelete by remember { mutableStateOf<ChatThread?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var canInstallPackages by remember { mutableStateOf(AppUpdateManager.canInstallPackages(context)) }
    var waitingForInstallPermission by remember { mutableStateOf(false) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val allowed = AppUpdateManager.canInstallPackages(context)
                canInstallPackages = allowed
                if (waitingForInstallPermission && allowed &&
                    uiState.update.status == UpdateStatus.READY_TO_INSTALL
                ) {
                    waitingForInstallPermission = false
                    viewModel.installDownloadedUpdate()
                } else {
                    viewModel.checkForUpdatesOnResume()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val speechInputManager = remember(context) { SpeechInputManager(context) }

    DisposableEffect(speechInputManager) {
        onDispose { speechInputManager.stopListening() }
    }

    // Collect one-shot snackbar notifications
    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    // Smooth auto-scroll as tokens stream in
    LaunchedEffect(uiState.messages.size, uiState.messages.lastOrNull()?.content?.length) {
        if (uiState.messages.isNotEmpty()) {
            listState.animateScrollToItem(uiState.messages.lastIndex)
        }
    }

    // Activity Result Launchers (Photo Picker, Camera, PDF OpenDocument, Permissions, Speech Fallback)
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 5)
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.addImageUris(uris)
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            viewModel.addImageUris(listOf(uri))
        }
        pendingCameraUri = null
    }

    val launchCamera: () -> Unit = {
        val outputUri = MediaProcessor.createCameraOutputUri(context)
        pendingCameraUri = outputUri
        takePictureLauncher.launch(outputUri)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCamera()
        } else {
            viewModel.emitSnackbar("Camera permission is needed to take photos.")
        }
    }

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.addPdfUri(uri)
        }
    }

    val speechIntentFallbackLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                .orEmpty()
            if (spoken.isNotBlank()) {
                val combined = if (uiState.draftText.isBlank()) spoken
                else "${uiState.draftText.trimEnd()} $spoken"
                viewModel.onDraftChanged(combined)
            }
        }
    }

    val startVoiceInput: () -> Unit = {
        viewModel.stopSpeaking()
        if (speechInputManager.isDirectRecognitionAvailable()) {
            speechInputManager.startListening(
                existingDraft = uiState.draftText,
                onListeningChanged = { viewModel.onListeningChanged(it) },
                onTranscriptUpdate = { viewModel.onDraftChanged(it) },
                onError = { viewModel.emitSnackbar(it) }
            )
        } else {
            runCatching {
                speechIntentFallbackLauncher.launch(speechInputManager.buildFallbackRecognizerIntent())
            }.onFailure {
                viewModel.emitSnackbar("Speech recognition is not available on this device.")
            }
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startVoiceInput()
        } else {
            viewModel.emitSnackbar("Microphone permission denied. Enable it in Settings to use voice input.")
        }
    }

    val handleMicToggle: () -> Unit = {
        viewModel.stopSpeaking()
        if (uiState.isListening) {
            speechInputManager.stopListening()
            viewModel.onListeningChanged(false)
        } else {
            val hasPermission = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (hasPermission) {
                startVoiceInput()
            } else {
                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    val drawerItemColors = NavigationDrawerItemDefaults.colors(
        selectedContainerColor = MaterialTheme.colorScheme.primary.copy(
            alpha = if (glass.isDark) 0.24f else 0.14f
        ),
        unselectedContainerColor = Color.Transparent,
        selectedTextColor = MaterialTheme.colorScheme.primary,
        unselectedTextColor = MaterialTheme.colorScheme.onSurface,
        selectedIconColor = MaterialTheme.colorScheme.primary,
        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant
    )

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = glass.drawerFill,
                drawerShape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Lumen Chat",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold)
                        )
                        IconButton(
                            onClick = { viewModel.toggleDayNight(glass.isDark) },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = if (glass.isDark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                                contentDescription = if (glass.isDark) "Switch to Light Mode" else "Switch to Night Mode",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Button(
                        onClick = {
                            viewModel.startNewChat()
                            scope.launch { drawerState.close() }
                        },
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("New Chat", fontWeight = FontWeight.Medium)
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = glass.glassBorderEnd)
                    Spacer(modifier = Modifier.height(8.dp))

                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(uiState.threads, key = { it.id }) { thread ->
                            NavigationDrawerItem(
                                label = {
                                    Text(
                                        text = thread.title,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                selected = thread.id == uiState.activeChatId,
                                colors = drawerItemColors,
                                shape = RoundedCornerShape(16.dp),
                                onClick = {
                                    viewModel.selectChat(thread.id)
                                    scope.launch { drawerState.close() }
                                },
                                badge = {
                                    Row {
                                        IconButton(
                                            onClick = { threadToRename = thread },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                Icons.Outlined.Edit,
                                                contentDescription = "Rename chat",
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { threadToDelete = thread },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                Icons.Outlined.Delete,
                                                contentDescription = "Delete chat",
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            )
                        }
                    }

                    HorizontalDivider(color = glass.glassBorderEnd)
                    Spacer(modifier = Modifier.height(6.dp))

                    NavigationDrawerItem(
                        label = { Text(if (glass.isDark) "Light Mode" else "Night Mode") },
                        selected = false,
                        colors = drawerItemColors,
                        shape = RoundedCornerShape(16.dp),
                        icon = {
                            Icon(
                                imageVector = if (glass.isDark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                                contentDescription = null
                            )
                        },
                        onClick = { viewModel.toggleDayNight(glass.isDark) }
                    )

                    val hasPendingUpdate = uiState.update.availableRelease != null &&
                        (uiState.update.status == UpdateStatus.AVAILABLE ||
                            uiState.update.status == UpdateStatus.READY_TO_INSTALL)

                    NavigationDrawerItem(
                        label = {
                            Text(
                                text = when {
                                    uiState.update.status == UpdateStatus.CHECKING -> "Checking updates…"
                                    hasPendingUpdate -> "Update ${uiState.update.availableRelease?.tagName ?: ""}"
                                    else -> "Check for Updates"
                                }
                            )
                        },
                        selected = hasPendingUpdate,
                        colors = drawerItemColors,
                        shape = RoundedCornerShape(16.dp),
                        icon = {
                            Icon(
                                imageVector = Icons.Outlined.SystemUpdate,
                                contentDescription = null
                            )
                        },
                        onClick = {
                            scope.launch { drawerState.close() }
                            if (hasPendingUpdate) {
                                viewModel.openUpdateDialog()
                            } else {
                                viewModel.checkForUpdates(silent = false)
                            }
                        }
                    )

                    NavigationDrawerItem(
                        label = { Text("Settings") },
                        selected = false,
                        colors = drawerItemColors,
                        shape = RoundedCornerShape(16.dp),
                        icon = { Icon(Icons.Outlined.Settings, contentDescription = null) },
                        onClick = {
                            scope.launch { drawerState.close() }
                            showSettingsSheet = true
                        }
                    )
                }
            }
        }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AmbientGlassBackdrop()

            Scaffold(
                containerColor = Color.Transparent,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        GlassContainer(
                            shape = RoundedCornerShape(24.dp),
                            fillColor = glass.glassFillStrong,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = { scope.launch { drawerState.open() } },
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Menu,
                                        contentDescription = "Open chat history",
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                }

                                Text(
                                    text = uiState.activeThread?.title ?: "Lumen Chat",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 6.dp)
                                )

                                if (uiState.update.availableRelease != null &&
                                    (uiState.update.status == UpdateStatus.AVAILABLE ||
                                        uiState.update.status == UpdateStatus.READY_TO_INSTALL)
                                ) {
                                    IconButton(
                                        onClick = { viewModel.openUpdateDialog() },
                                        modifier = Modifier.size(44.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.SystemUpdate,
                                            contentDescription = "Install app update",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }

                                IconButton(
                                    onClick = { viewModel.toggleDayNight(glass.isDark) },
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Icon(
                                        imageVector = if (glass.isDark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                                        contentDescription = if (glass.isDark) "Switch to Light Mode" else "Switch to Night Mode",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }

                                IconButton(
                                    onClick = { viewModel.startNewChat() },
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.AddComment,
                                        contentDescription = "New Chat",
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .imePadding()
                        .navigationBarsPadding()
                ) {
                    val showUpdateBanner =
                        uiState.update.availableRelease != null &&
                            !uiState.update.bannerDismissed &&
                            (uiState.update.status == UpdateStatus.AVAILABLE ||
                                uiState.update.status == UpdateStatus.READY_TO_INSTALL)

                    AnimatedVisibility(visible = showUpdateBanner) {
                        GlassContainer(
                            shape = RoundedCornerShape(20.dp),
                            fillColor = glass.glassFillStrong,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.SystemUpdate,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = if (uiState.update.status == UpdateStatus.READY_TO_INSTALL) {
                                        "Update ${uiState.update.availableRelease?.tagName ?: ""} ready"
                                    } else {
                                        "Update ${uiState.update.availableRelease?.tagName ?: ""} available"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = { viewModel.openUpdateDialog() },
                                    shape = RoundedCornerShape(14.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        if (uiState.update.status == UpdateStatus.READY_TO_INSTALL) "Install"
                                        else "Update"
                                    )
                                }
                                IconButton(
                                    onClick = { viewModel.dismissUpdateBanner() },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Dismiss update banner",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (uiState.messages.isEmpty()) {
                        EmptyChatState(
                            onSelectPrompt = { viewModel.sendMessage(it) },
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(uiState.messages, key = { it.id }) { message ->
                                MessageBubble(
                                    message = message,
                                    isSpeaking = uiState.speakingMessageId == message.id,
                                    onToggleSpeak = { id, content ->
                                        viewModel.toggleSpeakMessage(id, content)
                                    },
                                    onRetry = { viewModel.retryFailedMessage(it) },
                                    onOpenImage = { fullScreenImage = it },
                                    onCopied = { viewModel.emitSnackbar("Copied to clipboard") }
                                )
                            }
                        }
                    }

                    // Stop Generating Button
                    AnimatedVisibility(visible = uiState.isStreaming) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            GlassContainer(
                                shape = RoundedCornerShape(20.dp),
                                fillColor = glass.glassFillStrong,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .clickable { viewModel.stopGenerating() }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Stop,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Stop generating",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    // Voice Listening Banner
                    AnimatedVisibility(visible = uiState.isListening) {
                        ListeningIndicatorBanner(onStop = handleMicToggle)
                    }

                    // Horizontal Attachment Preview Row
                    if (uiState.pendingAttachments.isNotEmpty()) {
                        AttachmentPreviewRow(
                            attachments = uiState.pendingAttachments,
                            onRemove = { viewModel.removePendingAttachment(it) }
                        )
                    }

                    // Fast / Smart reply mode
                    ReplyModeSwitch(
                        selected = uiState.settings.replyMode,
                        onSelect = { viewModel.updateReplyMode(it) }
                    )

                    // Bottom Frosted Glass Composer Capsule
                    BottomComposerBar(
                        draft = uiState.draftText,
                        onDraftChange = { viewModel.onDraftChanged(it) },
                        isListening = uiState.isListening,
                        canSend = uiState.canSend,
                        onOpenAttachSheet = { showAttachmentSheet = true },
                        onMicClick = handleMicToggle,
                        onSendClick = {
                            if (uiState.isListening) {
                                speechInputManager.stopListening()
                                viewModel.onListeningChanged(false)
                            }
                            viewModel.sendMessage()
                        }
                    )
                }
            }
        }
    }

    // Modal Bottom Sheet for Camera / Gallery / PDF
    if (showAttachmentSheet) {
        val transparentListColors = ListItemDefaults.colors(containerColor = Color.Transparent)
        ModalBottomSheet(
            onDismissRequest = { showAttachmentSheet = false },
            containerColor = glass.sheetFill
        ) {
            Column(modifier = Modifier.padding(bottom = 24.dp)) {
                ListItem(
                    colors = transparentListColors,
                    headlineContent = { Text("Take Photo") },
                    supportingContent = { Text("Capture a photo with your camera") },
                    leadingContent = {
                        Icon(
                            Icons.Outlined.CameraAlt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    modifier = Modifier.clickable {
                        showAttachmentSheet = false
                        val hasCam = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.CAMERA
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasCam) launchCamera()
                        else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                    }
                )
                ListItem(
                    colors = transparentListColors,
                    headlineContent = { Text("Choose from Gallery") },
                    supportingContent = { Text("Pick photos with Android Photo Picker") },
                    leadingContent = {
                        Icon(
                            Icons.Outlined.PhotoLibrary,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    modifier = Modifier.clickable {
                        showAttachmentSheet = false
                        galleryLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                )
                ListItem(
                    colors = transparentListColors,
                    headlineContent = { Text("Attach PDF") },
                    supportingContent = { Text("Ask questions about PDF documents (max 15 MB)") },
                    leadingContent = {
                        Icon(
                            Icons.Outlined.Description,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    modifier = Modifier.clickable {
                        showAttachmentSheet = false
                        pdfPickerLauncher.launch(arrayOf("application/pdf"))
                    }
                )
            }
        }
    }

    // Settings Modal Sheet
    if (showSettingsSheet) {
        SettingsSheet(
            settings = uiState.settings,
            updateState = uiState.update,
            onCheckForUpdates = { viewModel.checkForUpdates(silent = false) },
            onOpenUpdateDialog = { viewModel.openUpdateDialog() },
            onThemeModeChanged = { viewModel.updateThemeMode(it) },
            onDismiss = { showSettingsSheet = false },
            onSaveServerUrl = { viewModel.updateServerUrl(it) },
            onSaveSystemInstruction = { viewModel.updateSystemInstruction(it) },
            onToggleAutoRead = { viewModel.updateAutoRead(it) },
            onSpeechRateChanged = { viewModel.updateSpeechRate(it) },
            onClearAllHistory = { viewModel.clearAllHistory() }
        )
    }

    // In-App Update Dialog
    if (uiState.update.dialogOpen) {
        UpdateDialog(
            state = uiState.update,
            needsInstallPermission = !canInstallPackages,
            onDismiss = { viewModel.dismissUpdateDialog() },
            onStartDownload = { release -> viewModel.startUpdateDownload(release) },
            onInstallNow = { viewModel.installDownloadedUpdate() },
            onOpenInstallPermission = {
                waitingForInstallPermission = true
                AppUpdateManager.openUnknownSourcesSettings(context)
            }
        )
    }

    // Full-Screen Photo Lightbox Dialog
    fullScreenImage?.let { img ->
        Dialog(
            onDismissRequest = { fullScreenImage = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .clickable { fullScreenImage = null }
            ) {
                AsyncImage(
                    model = img.localFilePath?.let { File(it) },
                    contentDescription = img.displayName,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
                IconButton(
                    onClick = { fullScreenImage = null },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp)
                        .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                }
            }
        }
    }

    // Rename Chat Dialog
    threadToRename?.let { thread ->
        var newTitle by remember(thread.id) { mutableStateOf(thread.title) }
        AlertDialog(
            onDismissRequest = { threadToRename = null },
            containerColor = glass.sheetFill,
            title = { Text("Rename chat") },
            text = {
                OutlinedTextField(
                    value = newTitle,
                    onValueChange = { newTitle = it },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    label = { Text("Title") }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.renameChat(thread.id, newTitle)
                        threadToRename = null
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { threadToRename = null }) { Text("Cancel") }
            }
        )
    }

    // Delete Chat Confirmation Dialog
    threadToDelete?.let { thread ->
        AlertDialog(
            onDismissRequest = { threadToDelete = null },
            containerColor = glass.sheetFill,
            title = { Text("Delete chat?") },
            text = { Text("\"${thread.title}\" and all its messages will be deleted.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteChat(thread.id)
                        threadToDelete = null
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { threadToDelete = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun EmptyChatState(
    onSelectPrompt: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassPalette.current
    val starterPrompts = listOf(
        "Explain Kotlin Flow vs StateFlow with a Compose example",
        "Summarize the key takeaways from a PDF I'm about to attach",
        "Help me plan a productive 3-day weekend trip"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 22.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        GlassContainer(
            shape = RoundedCornerShape(22.dp),
            fillColor = glass.glassFillStrong,
            modifier = Modifier.size(62.dp)
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = "What would you like to explore?",
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Ask by text or voice, attach photos, or drop in a PDF for Q&A.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(24.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            starterPrompts.forEach { prompt ->
                GlassContainer(
                    shape = RoundedCornerShape(20.dp),
                    fillColor = glass.glassFill,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { onSelectPrompt(prompt) }
                ) {
                    Text(
                        text = prompt,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ListeningIndicatorBanner(onStop: () -> Unit) {
    val pulse by rememberInfiniteTransition(label = "micPulse").animateFloat(
        initialValue = 0.9f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 600),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scale"
    )

    GlassContainer(
        shape = RoundedCornerShape(20.dp),
        fillColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.88f),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Mic,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier
                        .size(20.dp)
                        .scale(pulse)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Listening… speak naturally",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
            TextButton(onClick = onStop) {
                Text("Stop", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun AttachmentPreviewRow(
    attachments: List<PendingAttachment>,
    onRemove: (String) -> Unit
) {
    val glass = LocalGlassPalette.current
    LazyRow(
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(attachments, key = { it.id }) { item ->
            if (item.type == AttachmentType.IMAGE) {
                Box(modifier = Modifier.size(68.dp)) {
                    AsyncImage(
                        model = item.localFilePath?.let { File(it) } ?: item.sourceUri,
                        contentDescription = item.displayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(16.dp))
                    )
                    IconButton(
                        onClick = { onRemove(item.id) },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(2.dp)
                            .size(22.dp)
                            .background(Color.Black.copy(alpha = 0.65f), CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Remove image",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            } else {
                GlassContainer(
                    shape = RoundedCornerShape(16.dp),
                    fillColor = glass.glassFillStrong
                ) {
                    Row(
                        modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Description,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${item.displayName} • ${MediaProcessor.formatFileSize(item.sizeBytes)}",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 180.dp)
                        )
                        IconButton(
                            onClick = { onRemove(item.id) },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Remove PDF",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReplyModeSwitch(
    selected: ReplyMode,
    onSelect: (ReplyMode) -> Unit
) {
    val glass = LocalGlassPalette.current
    val options = listOf(
        Triple(ReplyMode.FAST, "Fast", Icons.Outlined.Bolt),
        Triple(ReplyMode.SMART, "Smart", Icons.Outlined.AutoAwesome)
    )

    GlassContainer(
        shape = RoundedCornerShape(22.dp),
        fillColor = glass.glassFillStrong,
        modifier = Modifier.padding(start = 12.dp, top = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .padding(4.dp)
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            options.forEach { (mode, label, icon) ->
                val isSelected = mode == selected
                val contentColor = if (isSelected) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent
                        )
                        .selectable(
                            selected = isSelected,
                            role = Role.RadioButton,
                            onClick = { onSelect(mode) }
                        )
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = contentColor
                    )
                }
            }
        }
    }
}

@Composable
private fun BottomComposerBar(
    draft: String,
    onDraftChange: (String) -> Unit,
    isListening: Boolean,
    canSend: Boolean,
    onOpenAttachSheet: () -> Unit,
    onMicClick: () -> Unit,
    onSendClick: () -> Unit
) {
    val glass = LocalGlassPalette.current

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        GlassContainer(
            shape = RoundedCornerShape(28.dp),
            fillColor = glass.glassFillStrong,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(
                    onClick = onOpenAttachSheet,
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Add attachment",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                TextField(
                    value = draft,
                    onValueChange = onDraftChange,
                    placeholder = {
                        Text(
                            text = "Message Lumen…",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    maxLines = 4,
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        disabledContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        disabledIndicatorColor = Color.Transparent
                    ),
                    modifier = Modifier.weight(1f)
                )

                IconButton(
                    onClick = onMicClick,
                    modifier = Modifier.size(44.dp),
                    colors = if (isListening) {
                        IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        )
                    } else {
                        IconButtonDefaults.iconButtonColors(
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                ) {
                    Icon(
                        imageVector = if (isListening) Icons.Default.MicOff else Icons.Default.Mic,
                        contentDescription = if (isListening) "Stop voice input" else "Voice input"
                    )
                }

                FilledIconButton(
                    onClick = onSendClick,
                    enabled = canSend,
                    shape = CircleShape,
                    modifier = Modifier
                        .padding(end = 2.dp, bottom = 2.dp)
                        .size(42.dp),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        disabledContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                        disabledContentColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.65f)
                    )
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send message",
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}
