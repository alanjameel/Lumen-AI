package com.lumenchat.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.lumenchat.app.ui.theme.LocalGlassPalette
import com.lumenchat.app.util.AppReleaseInfo
import com.lumenchat.app.util.MediaProcessor
import com.lumenchat.app.viewmodel.UpdateStatus
import com.lumenchat.app.viewmodel.UpdateUiState
import kotlin.math.roundToInt

@Composable
fun UpdateDialog(
    state: UpdateUiState,
    needsInstallPermission: Boolean,
    onDismiss: () -> Unit,
    onStartDownload: (AppReleaseInfo) -> Unit,
    onInstallNow: () -> Unit,
    onOpenInstallPermission: () -> Unit
) {
    val release = state.availableRelease ?: return
    val glass = LocalGlassPalette.current

    AlertDialog(
        containerColor = glass.sheetFill,
        onDismissRequest = {
            if (state.status != UpdateStatus.DOWNLOADING) {
                onDismiss()
            }
        },
        title = {
            Text(text = "Update available (${release.tagName})")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Installed: v${state.currentVersionName}  →  New: v${release.versionName}" +
                        if (release.apkSizeBytes > 0L) {
                            " (${MediaProcessor.formatFileSize(release.apkSizeBytes)})"
                        } else "",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )

                Text(
                    text = release.releaseNotes.replace("### ", "").replace("**", ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                when (state.status) {
                    UpdateStatus.DOWNLOADING -> {
                        val pct = (state.downloadProgress * 100f).roundToInt().coerceIn(0, 100)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            LinearProgressIndicator(
                                progress = { state.downloadProgress.coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                text = "Downloading update… $pct%",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    UpdateStatus.READY_TO_INSTALL -> {
                        Text(
                            text = if (needsInstallPermission) {
                                "Download complete. Allow Lumen Chat to install updates, then return here to finish installing."
                            } else {
                                "Download complete. Tap Install now to update in place."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    UpdateStatus.ERROR -> {
                        if (!state.statusMessage.isNullOrBlank()) {
                            Text(
                                text = state.statusMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }

                    else -> Unit
                }
            }
        },
        confirmButton = {
            when (state.status) {
                UpdateStatus.DOWNLOADING -> {
                    Button(onClick = {}, enabled = false) {
                        Text("Downloading…")
                    }
                }

                UpdateStatus.READY_TO_INSTALL -> {
                    if (needsInstallPermission) {
                        Button(onClick = onOpenInstallPermission) {
                            Text("Allow installs")
                        }
                    } else {
                        Button(onClick = onInstallNow) {
                            Text("Install now")
                        }
                    }
                }

                else -> {
                    Button(onClick = { onStartDownload(release) }) {
                        Text("Update now")
                    }
                }
            }
        },
        dismissButton = {
            if (state.status != UpdateStatus.DOWNLOADING) {
                TextButton(onClick = onDismiss) {
                    Text("Later")
                }
            }
        }
    )
}
