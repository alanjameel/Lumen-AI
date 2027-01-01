package com.lumenchat.app.ui

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.net.Uri
import android.speech.RecognizerIntent
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowUpward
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
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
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
import com.lumenchat.app.R
import com.lumenchat.app.data.model.AttachmentMeta
import com.lumenchat.app.data.model.AttachmentType
import com.lumenchat.app.data.model.ChatThread
import com.lumenchat.app.data.model.PendingAttachment
import com.lumenchat.app.data.model.ReplyMode
import com.lumenchat.app.ui.components.MessageBubble
import com.lumenchat.app.ui.components.AccountDialog
import com.lumenchat.app.ui.components.AccountDrawerItem
import com.lumenchat.app.ui.components.SettingsSheet
import com.lumenchat.app.ui.components.UpdateDialog
import com.lumenchat.app.ui.theme.AmbientGlassBackdrop
import com.lumenchat.app.ui.theme.GlassContainer
import com.lumenchat.app.ui.theme.GlassIconButton
import com.lumenchat.app.ui.theme.LocalGlassBlurSource
import com.lumenchat.app.ui.theme.LocalGlassPalette
import com.lumenchat.app.ui.theme.frostedGlass
import com.lumenchat.app.util.AppUpdateManager
import com.lumenchat.app.util.MediaProcessor
import com.lumenchat.app.util.SpeechInputManager
import com.lumenchat.app.viewmodel.ChatViewModel
import com.lumenchat.app.viewmodel.UpdateStatus
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import java.io.File
import kotlinx.coroutines.launch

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
    var showAccountDialog by remember { mutableStateOf(false) }
    val activity = LocalActivity.current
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

    // Follow the newest text while it streams in, unless the person scrolled up to read
    var followNewest by remember { mutableStateOf(true) }
    val isDragging by listState.interactionSource.collectIsDraggedAsState()
    LaunchedEffect(isDragging, listState.isScrollInProgress) {
        if (isDragging) {
            followNewest = false
        } else if (!listState.isScrollInProgress && !listState.canScrollForward) {
            followNewest = true
        }
    }
    LaunchedEffect(uiState.activeChatId, uiState.messages.size) {
        followNewest = true
        if (uiState.messages.isNotEmpty()) listState.scrollToEnd(uiState.messages.lastIndex)
    }
    LaunchedEffect(uiState.messages.lastOrNull()?.content?.length) {
        if (followNewest && uiState.messages.isNotEmpty()) {
            listState.scrollToEnd(uiState.messages.lastIndex)
        }
    }

    // Messages fade out under the status bar and message box; the empty screen needs no fade
    val fade by animateFloatAsState(
        targetValue = if (uiState.messages.isEmpty()) 0f else 1f,
        label = "barFade"
    )

    // What the glass surfaces blur: the chat for the bars, the whole screen for the drawer
    val chatBlurSource = rememberHazeState()
    val screenBlurSource = rememberHazeState()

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
                val combined = if (viewModel.draft.isBlank()) spoken
                else "${viewModel.draft.trimEnd()} $spoken"
                viewModel.onDraftChanged(combined)
            }
        }
    }

    val startVoiceInput: () -> Unit = {
        viewModel.stopSpeaking()
        if (speechInputManager.isDirectRecognitionAvailable()) {
            speechInputManager.startListening(
                existingDraft = viewModel.draft,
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
            val drawerShape = RoundedCornerShape(topEnd = 32.dp, bottomEnd = 32.dp)
            ModalDrawerSheet(
                drawerContainerColor = Color.Transparent,
                drawerShape = drawerShape,
                modifier = Modifier
                    .frostedGlass(
                        source = screenBlurSource,
                        shape = drawerShape,
                        fill = glass.drawerFill,
                        blurRadius = 18.dp
                    )
                    .border(0.8.dp, glass.glassBorderEnd, drawerShape)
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
                            text = "Lumen AI",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold)
                        )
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

                    if (uiState.canSignIn) {
                        AccountDrawerItem(
                            account = uiState.account,
                            isSigningIn = uiState.isSigningIn,
                            colors = drawerItemColors,
                            onClick = {
                                if (uiState.account != null) {
                                    showAccountDialog = true
                                } else if (activity != null) {
                                    // The result message shows behind an open menu
                                    scope.launch { drawerState.close() }
                                    viewModel.signInWithGoogle(activity)
                                }
                            }
                        )
                    }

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
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            modifier = Modifier.hazeSource(screenBlurSource),
            topBar = {
                CompositionLocalProvider(LocalGlassBlurSource provides chatBlurSource) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    0f to glass.backdropBase.copy(alpha = 0.97f * fade),
                                    0.35f to glass.backdropBase.copy(alpha = 0.92f * fade),
                                    0.65f to glass.backdropBase.copy(alpha = 0.6f * fade),
                                    1f to Color.Transparent
                                )
                            )
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            GlassIconButton(
                                icon = Icons.Default.Menu,
                                contentDescription = "Open chat history",
                                onClick = { scope.launch { drawerState.open() } }
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                GlassContainer(
                                    shape = CircleShape,
                                    fillColor = glass.glassFillStrong,
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text(
                                        text = uiState.activeThread?.title ?: "Lumen AI",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 20.dp)
                                    )
                                }
                            }
                            GlassIconButton(
                                icon = Icons.Outlined.AddComment,
                                contentDescription = "New Chat",
                                onClick = { viewModel.startNewChat() }
                            )
                        }

                        val showUpdateBanner =
                            uiState.update.availableRelease != null &&
                                !uiState.update.bannerDismissed &&
                                (uiState.update.status == UpdateStatus.AVAILABLE ||
                                    uiState.update.status == UpdateStatus.READY_TO_INSTALL)

                        AnimatedVisibility(visible = showUpdateBanner) {
                            GlassContainer(
                                shape = RoundedCornerShape(22.dp),
                                fillColor = glass.glassFillStrong,
                                modifier = Modifier.fillMaxWidth()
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
                    }
                }
            },
            bottomBar = {
                CompositionLocalProvider(LocalGlassBlurSource provides chatBlurSource) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    0f to Color.Transparent,
                                    0.45f to glass.backdropBase.copy(alpha = 0.78f * fade),
                                    1f to glass.backdropBase.copy(alpha = 0.96f * fade)
                                )
                            )
                            .navigationBarsPadding()
                            .imePadding()
                            .padding(horizontal = 16.dp)
                            .padding(top = 6.dp, bottom = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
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

                        ReplyModeSwitch(
                            selected = uiState.settings.replyMode,
                            onSelect = { viewModel.updateReplyMode(it) }
                        )

                        BottomComposerBar(
                            draft = viewModel.draft,
                            onDraftChange = { viewModel.onDraftChanged(it) },
                            isListening = uiState.isListening,
                            isStreaming = uiState.isStreaming,
                            canSend = viewModel.draft.isNotBlank() || uiState.pendingAttachments.isNotEmpty(),
                            onOpenAttachSheet = { showAttachmentSheet = true },
                            onMicClick = handleMicToggle,
                            onStopClick = { viewModel.stopGenerating() },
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
        ) { barPadding ->
            // Fills the whole screen, so the chat scrolls behind the glass bars
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .hazeSource(chatBlurSource)
            ) {
                AmbientGlassBackdrop()

                // Keep the newest message visible when the keyboard or an attachment row opens
                val bottomBarHeight = barPadding.calculateBottomPadding()
                LaunchedEffect(bottomBarHeight) {
                    if (followNewest && uiState.messages.isNotEmpty()) {
                        listState.scrollToEnd(uiState.messages.lastIndex)
                    }
                }

                if (uiState.messages.isEmpty()) {
                    EmptyChatState(
                        onSelectPrompt = { viewModel.sendMessage(it) },
                        barPadding = barPadding
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = barPadding.calculateTopPadding() + 8.dp,
                            bottom = bottomBarHeight + 8.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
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

    uiState.account?.takeIf { showAccountDialog }?.let { account ->
        AccountDialog(
            account = account,
            onDismiss = { showAccountDialog = false },
            onSignOut = {
                showAccountDialog = false
                scope.launch { drawerState.close() }
                viewModel.signOut()
            }
        )
    }

    // Settings Modal Sheet
    if (showSettingsSheet) {
        SettingsSheet(
            settings = uiState.settings,
            isSignedIn = uiState.account != null,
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

/** Scrolls to the very end of the last message, even when it is taller than the screen. */
private suspend fun LazyListState.scrollToEnd(lastIndex: Int) {
    scrollToItem(lastIndex)
    scrollBy(100_000f)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EmptyChatState(
    onSelectPrompt: (String) -> Unit,
    barPadding: PaddingValues
) {
    val glass = LocalGlassPalette.current
    val starterPrompts = listOf(
        Icons.Outlined.Lightbulb to "Explain how airplanes fly",
        Icons.Outlined.Edit to "Write a birthday message",
        Icons.Outlined.Map to "Plan a 3-day weekend trip"
    )
    val cardShape = RoundedCornerShape(22.dp)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(barPadding)
            .padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(
            painter = painterResource(R.drawable.app_logo),
            contentDescription = null,
            modifier = Modifier.size(76.dp)
        )

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = "How can I help you?",
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Type, talk, or add a photo or PDF",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        // No room for suggestions while the keyboard is open
        if (WindowInsets.isImeVisible) return@Column

        Spacer(modifier = Modifier.height(28.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            starterPrompts.forEach { (icon, prompt) ->
                GlassContainer(
                    shape = cardShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .clickable { onSelectPrompt(prompt) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = prompt,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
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
        fillColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f),
        modifier = Modifier.fillMaxWidth()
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
        modifier = Modifier.fillMaxWidth(),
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
        shape = CircleShape,
        fillColor = glass.glassFillStrong
    ) {
        Row(
            modifier = Modifier
                .padding(3.dp)
                .selectableGroup()
        ) {
            options.forEach { (mode, label, icon) ->
                val isSelected = mode == selected
                val selectedFill = if (glass.isDark) Color.White.copy(alpha = 0.2f) else Color.White
                val contentColor = if (isSelected) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
                Row(
                    modifier = Modifier
                        .height(38.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) selectedFill else Color.Transparent)
                        .selectable(
                            selected = isSelected,
                            role = Role.RadioButton,
                            onClick = { onSelect(mode) }
                        )
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (isSelected) MaterialTheme.colorScheme.primary else contentColor,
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
    isStreaming: Boolean,
    canSend: Boolean,
    onOpenAttachSheet: () -> Unit,
    onMicClick: () -> Unit,
    onStopClick: () -> Unit,
    onSendClick: () -> Unit
) {
    val glass = LocalGlassPalette.current

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        GlassIconButton(
            icon = Icons.Default.Add,
            contentDescription = "Add attachment",
            onClick = onOpenAttachSheet
        )

        GlassContainer(
            shape = RoundedCornerShape(24.dp),
            fillColor = glass.glassFillStrong,
            modifier = Modifier.weight(1f)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                BasicTextField(
                    value = draft,
                    onValueChange = onDraftChange,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences
                    ),
                    maxLines = 5,
                    modifier = Modifier
                        .weight(1f)
                        .align(Alignment.CenterVertically),
                    decorationBox = { textField ->
                        Box(modifier = Modifier.padding(start = 18.dp, top = 12.dp, bottom = 12.dp)) {
                            if (draft.isEmpty()) {
                                Text(
                                    text = "Ask Lumen AI",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            textField()
                        }
                    }
                )

                // One button in the corner: stop while replying, send when there is text, else voice
                when {
                    isStreaming -> ComposerActionButton(
                        icon = Icons.Default.Stop,
                        contentDescription = "Stop generating",
                        onClick = onStopClick
                    )

                    canSend -> ComposerActionButton(
                        icon = Icons.Default.ArrowUpward,
                        contentDescription = "Send message",
                        onClick = onSendClick
                    )

                    else -> IconButton(
                        onClick = onMicClick,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = if (isListening) Icons.Default.MicOff else Icons.Default.Mic,
                            contentDescription = if (isListening) "Stop voice input" else "Voice input",
                            tint = if (isListening) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ComposerActionButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    IconButton(onClick = onClick, modifier = Modifier.size(48.dp)) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .background(MaterialTheme.colorScheme.primary, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
