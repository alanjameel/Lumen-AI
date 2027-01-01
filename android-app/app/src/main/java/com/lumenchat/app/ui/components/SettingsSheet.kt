package com.lumenchat.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.lumenchat.app.BuildConfig
import com.lumenchat.app.data.model.AppSettings
import com.lumenchat.app.data.model.ThemeMode
import com.lumenchat.app.ui.theme.LocalGlassPalette
import com.lumenchat.app.viewmodel.UpdateStatus
import com.lumenchat.app.viewmodel.UpdateUiState
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    settings: AppSettings,
    isSignedIn: Boolean,
    updateState: UpdateUiState,
    onCheckForUpdates: () -> Unit,
    onOpenUpdateDialog: () -> Unit,
    onThemeModeChanged: (ThemeMode) -> Unit,
    onDismiss: () -> Unit,
    onSaveServerUrl: (String) -> Unit,
    onSaveSystemInstruction: (String) -> Unit,
    onToggleAutoRead: (Boolean) -> Unit,
    onSpeechRateChanged: (Float) -> Unit,
    onClearAllHistory: () -> Unit
) {
    val glass = LocalGlassPalette.current
    var serverUrlDraft by remember {
        mutableStateOf(settings.serverUrl)
    }
    var instructionDraft by remember(settings.systemInstruction) {
        mutableStateOf(settings.systemInstruction)
    }
    var showClearConfirm by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = {
            onSaveServerUrl(serverUrlDraft)
            onSaveSystemInstruction(instructionDraft)
            onDismiss()
        },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = glass.sheetFill
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.titleLarge
            )

            // Appearance: System / Light / Night Mode Segmented Selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Appearance",
                    style = MaterialTheme.typography.titleSmall
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(glass.glassFillSubtle)
                        .border(1.dp, glass.glassBorderEnd, RoundedCornerShape(18.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val modes = listOf(
                        Triple(ThemeMode.SYSTEM, "System", Icons.Outlined.Smartphone),
                        Triple(ThemeMode.LIGHT, "Light", Icons.Outlined.LightMode),
                        Triple(ThemeMode.DARK, "Night", Icons.Outlined.DarkMode)
                    )
                    modes.forEach { (mode, label, icon) ->
                        val selected = settings.themeMode == mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primary
                                    else Color.Transparent
                                )
                                .clickable { onThemeModeChanged(mode) }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = if (selected) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = glass.glassBorderEnd)

            // Only needed when the app has no server address built in
            if (BuildConfig.DEFAULT_SERVER_URL.isBlank() || settings.serverUrl.isNotBlank()) {
                // AI Server URL (Published Lumen AI backend)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "AI Server URL",
                            style = MaterialTheme.typography.titleSmall
                        )
                        TextButton(onClick = { onSaveServerUrl(serverUrlDraft) }) {
                            Text("Save")
                        }
                    }
                    Text(
                        text = "Paste your published Lumen AI web link so AI chat works immediately (no Firebase setup needed).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = serverUrlDraft,
                        onValueChange = { serverUrlDraft = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        placeholder = { Text("https://your-app.run.app") }
                    )
                }

                HorizontalDivider(color = glass.glassBorderEnd)
            }

            // Custom AI System Instructions
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "How Lumen AI should behave",
                        style = MaterialTheme.typography.titleSmall
                    )
                    TextButton(
                        onClick = {
                            instructionDraft = AppSettings.DEFAULT_SYSTEM_INSTRUCTION
                            onSaveSystemInstruction(AppSettings.DEFAULT_SYSTEM_INSTRUCTION)
                        }
                    ) {
                        Text("Reset default")
                    }
                }
                OutlinedTextField(
                    value = instructionDraft,
                    onValueChange = { instructionDraft = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    maxLines = 5,
                    shape = RoundedCornerShape(18.dp),
                    placeholder = { Text("For example: answer in simple words") }
                )
            }

            HorizontalDivider(color = glass.glassBorderEnd)

            // Auto-read toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = "Auto-read AI responses",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "Read each response aloud automatically once streaming finishes",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = settings.autoReadResponses,
                    onCheckedChange = onToggleAutoRead
                )
            }

            // Speech rate slider (0.75x to 1.5x)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Speech rate",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = String.format(Locale.US, "%.2fx", settings.speechRate),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = settings.speechRate,
                    onValueChange = onSpeechRateChanged,
                    valueRange = 0.75f..1.5f,
                    steps = 14
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("0.75x", style = MaterialTheme.typography.labelSmall)
                    Text("1.00x", style = MaterialTheme.typography.labelSmall)
                    Text("1.25x", style = MaterialTheme.typography.labelSmall)
                    Text("1.50x", style = MaterialTheme.typography.labelSmall)
                }
            }

            HorizontalDivider(color = glass.glassBorderEnd)

            // App Updates
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = "App updates",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = when (updateState.status) {
                            UpdateStatus.AVAILABLE ->
                                "New version ${updateState.availableRelease?.tagName ?: ""} available"
                            UpdateStatus.READY_TO_INSTALL ->
                                "Update downloaded — tap to install"
                            UpdateStatus.DOWNLOADING ->
                                "Downloading update…"
                            UpdateStatus.CHECKING ->
                                "Checking for updates…"
                            UpdateStatus.UP_TO_DATE ->
                                "Up to date • v${updateState.currentVersionName}"
                            UpdateStatus.ERROR ->
                                updateState.statusMessage ?: "Check failed"
                            UpdateStatus.IDLE ->
                                "Installed version v${updateState.currentVersionName}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (updateState.status == UpdateStatus.AVAILABLE ||
                            updateState.status == UpdateStatus.READY_TO_INSTALL
                        ) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
                when (updateState.status) {
                    UpdateStatus.AVAILABLE,
                    UpdateStatus.READY_TO_INSTALL,
                    UpdateStatus.DOWNLOADING -> {
                        Button(
                            onClick = {
                                onDismiss()
                                onOpenUpdateDialog()
                            }
                        ) {
                            Text(
                                if (updateState.status == UpdateStatus.READY_TO_INSTALL) "Install"
                                else "Update"
                            )
                        }
                    }

                    UpdateStatus.CHECKING -> {
                        OutlinedButton(onClick = {}, enabled = false) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp
                            )
                        }
                    }

                    else -> {
                        OutlinedButton(onClick = onCheckForUpdates) {
                            Text("Check")
                        }
                    }
                }
            }

            HorizontalDivider(color = glass.glassBorderEnd)

            // Clear All History
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = "Clear all chat history",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "Permanently delete all saved conversations",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(
                    onClick = { showClearConfirm = true },
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("Clear all")
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Clear all chat history?") },
            text = {
                Text(
                    if (isSignedIn) {
                        "All conversations will be permanently removed from your account, on this phone and on the website."
                    } else {
                        "All saved conversations and messages will be permanently removed."
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearConfirm = false
                        onClearAllHistory()
                        onDismiss()
                    }
                ) {
                    Text("Clear all", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
