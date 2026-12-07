package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.AppUpdateManager
import com.example.core.ReleaseInfo
import com.example.core.UpdateCheckFrequency
import com.example.core.UpdateStatus
import com.example.ui.theme.ChipNumberSmall
import com.example.ui.theme.ClubCrimson
import com.example.ui.theme.ClubEmerald
import com.example.ui.theme.ClubFeltMid
import com.example.ui.theme.ClubGold
import com.example.ui.theme.ClubGoldBright
import com.example.ui.theme.ClubGoldOnPrimary
import com.example.ui.theme.ClubIvory
import com.example.ui.theme.ClubIvoryMuted
import com.example.ui.theme.ClubOutline
import com.example.ui.theme.ClubSurfaceVariant
import com.example.ui.viewmodel.UpdateUiState
import java.io.File
import java.util.Locale

private fun formatFileSizeMb(bytes: Long): String {
    if (bytes <= 0L) return ""
    val mb = bytes / (1024.0 * 1024.0)
    return String.format(Locale.GERMANY, "%.1f MB", mb)
}

@Composable
fun UpdatePromptDialog(
    status: UpdateStatus,
    onDownloadAndInstall: (ReleaseInfo) -> Unit,
    onRetryInstall: (ReleaseInfo, File) -> Unit,
    onOpenPermissionSettings: () -> Unit,
    onOpenInBrowser: (String) -> Unit,
    onDismiss: () -> Unit
) {
    when (status) {
        is UpdateStatus.UpdateAvailable -> {
            val release = status.release
            AlertDialog(
                onDismissRequest = onDismiss,
                icon = { Icon(Icons.Default.SystemUpdate, contentDescription = null, tint = ClubGoldBright) },
                title = { Text("Neues Update: v${release.version}") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Installiert: v${AppUpdateManager.currentVersionName} → Neu: v${release.version}" +
                                if (release.apkSizeBytes > 0L) " (${formatFileSizeMb(release.apkSizeBytes)})" else "",
                            style = ChipNumberSmall,
                            color = ClubGoldBright
                        )
                        if (release.releaseNotes.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ClubSurfaceVariant
                            ) {
                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 200.dp)
                                        .padding(12.dp)
                                ) {
                                    item {
                                        Text(
                                            text = release.releaseNotes,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = ClubIvory
                                        )
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    if (release.apkDownloadUrl != null) {
                        Button(
                            onClick = { onDownloadAndInstall(release) },
                            modifier = Modifier.testTag("update_download_install_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = ClubGold, contentColor = ClubGoldOnPrimary)
                        ) {
                            Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Laden & Installieren")
                        }
                    } else {
                        Button(
                            onClick = { onOpenInBrowser(release.htmlUrl) },
                            colors = ButtonDefaults.buttonColors(containerColor = ClubGold, contentColor = ClubGoldOnPrimary)
                        ) {
                            Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Release öffnen")
                        }
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismiss) { Text("Später") }
                }
            )
        }

        is UpdateStatus.Downloading -> {
            AlertDialog(
                onDismissRequest = {},
                icon = { Icon(Icons.Default.CloudDownload, contentDescription = null, tint = ClubGoldBright) },
                title = { Text("Update v${status.release.version} wird geladen") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        LinearProgressIndicator(
                            progress = { (status.progressPercent / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                            color = ClubGold,
                            trackColor = ClubFeltMid
                        )
                        val sizeInfo = if (status.totalBytes > 0L) {
                            "${formatFileSizeMb(status.downloadedBytes)} / ${formatFileSizeMb(status.totalBytes)}"
                        } else {
                            formatFileSizeMb(status.downloadedBytes)
                        }
                        Text(
                            text = "${status.progressPercent} % • $sizeInfo",
                            style = ChipNumberSmall,
                            color = ClubIvoryMuted
                        )
                    }
                },
                confirmButton = {}
            )
        }

        is UpdateStatus.NeedsInstallPermission -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                icon = { Icon(Icons.Default.Security, contentDescription = null, tint = ClubGoldBright) },
                title = { Text("Installations-Freigabe erforderlich") },
                text = {
                    Text(
                        text = "Die APK für v${status.release.version} wurde heruntergeladen. Bitte erlaube einmalig die Installation von Updates durch FeltStack in den Android-Einstellungen und tippe danach auf „Jetzt installieren“.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ClubIvory
                    )
                },
                confirmButton = {
                    Button(
                        onClick = onOpenPermissionSettings,
                        modifier = Modifier.testTag("update_open_permission_settings_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = ClubGold, contentColor = ClubGoldOnPrimary)
                    ) {
                        Text("Einstellungen öffnen")
                    }
                },
                dismissButton = {
                    OutlinedButton(
                        onClick = { onRetryInstall(status.release, status.apkFile) },
                        modifier = Modifier.testTag("update_retry_install_button")
                    ) {
                        Text("Jetzt installieren")
                    }
                }
            )
        }

        is UpdateStatus.ReadyToInstall -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                icon = { Icon(Icons.Default.CheckCircle, contentDescription = null, tint = ClubEmerald) },
                title = { Text("Update bereit") },
                text = {
                    Text(
                        text = "FeltStack v${status.release.version} wurde heruntergeladen. Falls sich der Android-Installer nicht automatisch geöffnet hat, kannst du ihn hier erneut starten.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ClubIvory
                    )
                },
                confirmButton = {
                    Button(
                        onClick = { onRetryInstall(status.release, status.apkFile) },
                        colors = ButtonDefaults.buttonColors(containerColor = ClubGold, contentColor = ClubGoldOnPrimary)
                    ) {
                        Text("Jetzt installieren")
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismiss) { Text("Schließen") }
                }
            )
        }

        else -> Unit
    }
}

@Composable
fun UpdateSettingsDialog(
    uiState: UpdateUiState,
    onSelectFrequency: (UpdateCheckFrequency) -> Unit,
    onSaveGithubRepo: (String) -> Unit,
    onCheckNow: () -> Unit,
    onDownloadAndInstall: (ReleaseInfo) -> Unit,
    onOpenInBrowser: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var repoText by remember(uiState.githubRepo) { mutableStateOf(uiState.githubRepo) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.SystemUpdate, contentDescription = null, tint = ClubGold)
                Spacer(Modifier.width(8.dp))
                Text("Updates & Version")
            }
        },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = 480.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ClubFeltMid,
                        border = BorderStroke(1.dp, ClubOutline)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Installierte Version: v${AppUpdateManager.currentVersionName}",
                                style = ChipNumberSmall,
                                color = ClubGoldBright
                            )
                            val lastCheckLabel = if (uiState.lastCheckTimestamp > 0L) {
                                "Letzte Prüfung: ${formatDateTime(uiState.lastCheckTimestamp)}"
                            } else {
                                "Noch nicht geprüft"
                            }
                            Text(
                                text = lastCheckLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = ClubIvoryMuted
                            )

                            when (val st = uiState.status) {
                                is UpdateStatus.Checking -> {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = ClubGold
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text("Suche nach neuem GitHub-Release…", style = MaterialTheme.typography.bodyMedium, color = ClubIvory)
                                    }
                                }
                                is UpdateStatus.UpToDate -> {
                                    Text("Du nutzt bereits die aktuellste Version.", style = MaterialTheme.typography.bodyMedium, color = ClubEmerald)
                                }
                                is UpdateStatus.UpdateAvailable -> {
                                    Text("Neu verfügbar: v${st.release.version}", style = MaterialTheme.typography.titleMedium, color = ClubGoldBright)
                                    Spacer(Modifier.height(4.dp))
                                    Button(
                                        onClick = { onDownloadAndInstall(st.release) },
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = ButtonDefaults.buttonColors(containerColor = ClubGold, contentColor = ClubGoldOnPrimary)
                                    ) {
                                        Text("v${st.release.version} herunterladen & installieren")
                                    }
                                }
                                is UpdateStatus.Error -> {
                                    Text(st.message, style = MaterialTheme.typography.bodyMedium, color = ClubCrimson)
                                }
                                else -> Unit
                            }
                        }
                    }
                }

                item {
                    Button(
                        onClick = {
                            if (repoText.trim() != uiState.githubRepo) {
                                onSaveGithubRepo(repoText)
                            }
                            onCheckNow()
                        },
                        enabled = uiState.status !is UpdateStatus.Checking,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("update_check_now_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = ClubGold, contentColor = ClubGoldOnPrimary)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Jetzt nach Updates suchen")
                    }
                }

                item {
                    HorizontalDivider(color = ClubOutline)
                    Spacer(Modifier.height(6.dp))
                    Text("Automatische Update-Prüfung", style = MaterialTheme.typography.titleMedium, color = ClubGoldBright)
                }

                items(UpdateCheckFrequency.entries) { freq ->
                    val selected = uiState.frequency == freq
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectFrequency(freq) }
                            .testTag("update_freq_${freq.name.lowercase()}"),
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) ClubFeltMid else ClubSurfaceVariant,
                        border = BorderStroke(1.dp, if (selected) ClubGold else ClubOutline)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = { onSelectFrequency(freq) }
                            )
                            Spacer(Modifier.width(6.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(freq.label, style = MaterialTheme.typography.titleMedium, color = ClubIvory)
                                Text(freq.subtitle, style = MaterialTheme.typography.labelSmall, color = ClubIvoryMuted)
                            }
                        }
                    }
                }

                item {
                    HorizontalDivider(color = ClubOutline)
                    Spacer(Modifier.height(6.dp))
                    Text("GitHub-Quelle", style = MaterialTheme.typography.titleMedium, color = ClubGoldBright)
                    Spacer(Modifier.height(4.dp))
                    OutlinedTextField(
                        value = repoText,
                        onValueChange = { repoText = it },
                        label = { Text("Repository (Benutzer/Repository)") },
                        placeholder = { Text("z. B. meinname/FeltStack") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("update_repo_input")
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onSaveGithubRepo(repoText) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("update_save_repo_button"),
                            border = BorderStroke(1.dp, ClubOutline)
                        ) {
                            Text("Quelle speichern")
                        }
                        if (AppUpdateManager.isValidRepoSlug(repoText)) {
                            OutlinedButton(
                                onClick = {
                                    val clean = repoText.trim()
                                    onOpenInBrowser("https://github.com/$clean/releases")
                                },
                                modifier = Modifier.weight(1f),
                                border = BorderStroke(1.dp, ClubOutline)
                            ) {
                                Text("Releases öffnen")
                            }
                        }
                    }
                }

                item {
                    HorizontalDivider(color = ClubOutline)
                    Spacer(Modifier.height(6.dp))
                    Text("Änderungsverlauf", style = MaterialTheme.typography.titleMedium, color = ClubGoldBright)
                }

                items(AppUpdateManager.LOCAL_FALLBACK_CHANGELOG, key = { it.version }) { entry ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ClubSurfaceVariant
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "v${entry.version} • ${entry.date}",
                                style = ChipNumberSmall,
                                color = ClubGoldBright
                            )
                            entry.notes.forEach { note ->
                                Text("• $note", style = MaterialTheme.typography.bodyMedium, color = ClubIvory)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Schließen") }
        }
    )
}
