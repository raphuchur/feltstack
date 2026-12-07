package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.TabletMac
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.AppUpdateManager
import com.example.core.ReleaseInfo
import com.example.core.UpdateStatus
import com.example.data.local.LastSessionTarget
import com.example.data.local.TablePresetEntity
import com.example.domain.model.GameMode
import com.example.ui.components.ClubFeltBackground
import com.example.ui.components.formatChips
import com.example.ui.theme.ChipNumberSmall
import com.example.ui.theme.ClubBackgroundDeep
import com.example.ui.theme.ClubEmerald
import com.example.ui.theme.ClubEmeraldDark
import com.example.ui.theme.ClubFeltMid
import com.example.ui.theme.ClubGold
import com.example.ui.theme.ClubGoldBright
import com.example.ui.theme.ClubGoldOnPrimary
import com.example.ui.theme.ClubIvory
import com.example.ui.theme.ClubIvoryMuted
import com.example.ui.theme.ClubOutline
import com.example.ui.theme.ClubSurface
import com.example.ui.theme.ClubSurfaceVariant

@Composable
fun LobbyScreen(
    presets: List<TablePresetEntity>,
    historyCount: Int,
    lastJoinedTarget: LastSessionTarget?,
    updateStatus: UpdateStatus,
    onOpenUpdateSettings: () -> Unit,
    onDownloadUpdate: (ReleaseInfo) -> Unit,
    onOpenHostSetup: (TablePresetEntity?) -> Unit,
    onOpenJoinLan: () -> Unit,
    onOpenPassAndPlaySetup: (TablePresetEntity?) -> Unit,
    onOpenHistory: () -> Unit,
    onReconnectLast: () -> Unit,
    onDeletePreset: (Long) -> Unit
) {
    ClubFeltBackground {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 720.dp),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        ClubHeroCard(
                            hasUpdateAvailable = updateStatus is UpdateStatus.UpdateAvailable,
                            onOpenUpdateSettings = onOpenUpdateSettings
                        )
                    }

                    if (updateStatus is UpdateStatus.UpdateAvailable) {
                        item {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = ClubFeltMid),
                                border = BorderStroke(1.2.dp, ClubGold)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Update verfügbar: v${updateStatus.release.version}",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = ClubGoldBright
                                        )
                                        Text(
                                            text = "Neues GitHub-Release bereit zum Download",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = ClubIvoryMuted
                                        )
                                    }
                                    Button(
                                        onClick = { onDownloadUpdate(updateStatus.release) },
                                        modifier = Modifier.testTag("lobby_install_update_button"),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = ClubGold,
                                            contentColor = ClubGoldOnPrimary
                                        )
                                    ) {
                                        Icon(Icons.Default.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Update")
                                    }
                                }
                            }
                        }
                    }

                    if (lastJoinedTarget != null) {
                        item {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = ClubEmeraldDark.copy(alpha = 0.45f)),
                                border = BorderStroke(1.dp, ClubEmerald.copy(alpha = 0.7f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Letzte LAN-Runde fortsetzen",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = ClubIvory
                                        )
                                        Text(
                                            text = "${lastJoinedTarget.playerName} @ ${lastJoinedTarget.hostIp}:${lastJoinedTarget.port}",
                                            style = ChipNumberSmall,
                                            color = ClubEmerald
                                        )
                                    }
                                    Button(
                                        onClick = onReconnectLast,
                                        modifier = Modifier.testTag("reconnect_last_button"),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = ClubEmerald,
                                            contentColor = ClubBackgroundDeep
                                        )
                                    ) {
                                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Reconnect")
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Text(
                            text = "SPIEL STARTEN",
                            style = MaterialTheme.typography.labelMedium,
                            color = ClubGoldBright
                        )
                        Spacer(Modifier.height(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            PrimaryLaunchCard(
                                title = stringResource(R.string.lobby_host_table),
                                subtitle = "Eigenen LAN-Tisch hosten (WLAN/Hotspot), optional selbst mitspielen oder als Tisch-Board nutzen",
                                icon = Icons.Default.AddCircle,
                                accentColor = ClubGold,
                                testTag = "lobby_host_table_card",
                                onClick = { onOpenHostSetup(null) }
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                SecondaryLaunchCard(
                                    title = stringResource(R.string.lobby_join_table),
                                    subtitle = "LAN-Scanner & IP/PIN",
                                    icon = Icons.Default.Wifi,
                                    testTag = "lobby_join_table_card",
                                    modifier = Modifier.weight(1f),
                                    onClick = onOpenJoinLan
                                )
                                SecondaryLaunchCard(
                                    title = stringResource(R.string.lobby_pass_and_play),
                                    subtitle = "1 Tablet • alle Spieler",
                                    icon = Icons.Default.TabletMac,
                                    testTag = "lobby_pass_and_play_card",
                                    modifier = Modifier.weight(1f),
                                    onClick = { onOpenPassAndPlaySetup(null) }
                                )
                            }
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "GESPEICHERTE TISCH-PRESETS",
                                style = MaterialTheme.typography.labelMedium,
                                color = ClubGoldBright
                            )
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { onOpenHistory() }
                                    .testTag("lobby_history_button"),
                                color = ClubSurfaceVariant,
                                border = BorderStroke(1.dp, ClubOutline)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.History,
                                        contentDescription = null,
                                        tint = ClubGold,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Historie ($historyCount)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ClubIvory
                                    )
                                }
                            }
                        }
                    }

                    if (presets.isEmpty()) {
                        item {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                color = ClubSurface
                            ) {
                                Text(
                                    text = "Noch keine Tisch-Presets gespeichert. Erstelle einen Tisch und aktiviere \"Als Preset speichern\".",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ClubIvoryMuted,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    } else {
                        items(presets, key = { it.id }) { preset ->
                            PresetItemCard(
                                preset = preset,
                                onStartHost = { onOpenHostSetup(preset) },
                                onStartPassAndPlay = { onOpenPassAndPlaySetup(preset) },
                                onDelete = { onDeletePreset(preset.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ClubHeroCard(
    hasUpdateAvailable: Boolean,
    onOpenUpdateSettings: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(186.dp)
            .clip(RoundedCornerShape(24.dp))
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_club_felt_hero_1796650825375),
            contentDescription = stringResource(R.string.cd_hero_felt),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            ClubBackgroundDeep.copy(alpha = 0.25f),
                            ClubBackgroundDeep.copy(alpha = 0.88f)
                        )
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = ClubBackgroundDeep.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, ClubGold.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.WifiOff,
                            contentDescription = null,
                            tint = ClubGold,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "100 % Lokal • Ohne Internet",
                            style = MaterialTheme.typography.labelSmall,
                            color = ClubGoldBright
                        )
                    }
                }
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(onClick = onOpenUpdateSettings)
                        .testTag("lobby_version_updates_button"),
                    color = if (hasUpdateAvailable) ClubGold else ClubBackgroundDeep.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, ClubGold.copy(alpha = 0.7f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.SystemUpdate,
                            contentDescription = "Update-Einstellungen öffnen",
                            tint = if (hasUpdateAvailable) ClubGoldOnPrimary else ClubGoldBright,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "v${AppUpdateManager.currentVersionName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (hasUpdateAvailable) ClubGoldOnPrimary else ClubIvory
                        )
                    }
                }
            }

            Column {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.displayLarge,
                    color = ClubGoldBright
                )
                Text(
                    text = stringResource(R.string.tagline),
                    style = MaterialTheme.typography.bodyLarge,
                    color = ClubIvory
                )
            }
        }
    }
}

@Composable
private fun PrimaryLaunchCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = ClubFeltMid.copy(alpha = 0.88f)),
        border = BorderStroke(1.2.dp, accentColor.copy(alpha = 0.75f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = accentColor,
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = ClubGoldOnPrimary, modifier = Modifier.size(26.dp))
                }
            }
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleLarge, color = ClubGoldBright)
                Spacer(Modifier.height(2.dp))
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = ClubIvory.copy(alpha = 0.88f))
            }
        }
    }
}

@Composable
private fun SecondaryLaunchCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = ClubSurface),
        border = BorderStroke(1.dp, ClubOutline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = null, tint = ClubGold, modifier = Modifier.size(26.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, color = ClubIvory)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = ClubIvoryMuted)
        }
    }
}

@Composable
private fun PresetItemCard(
    preset: TablePresetEntity,
    onStartHost: () -> Unit,
    onStartPassAndPlay: () -> Unit,
    onDelete: () -> Unit
) {
    val isPoker = preset.defaultMode == GameMode.POKER_ENGINE.name
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = ClubSurface),
        border = BorderStroke(1.dp, ClubOutline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(preset.name, style = MaterialTheme.typography.titleMedium, color = ClubIvory)
                    Text(
                        text = "${if (isPoker) "Poker-Engine" else "Freier Tracker"} • Stack ${formatChips(preset.startStack)} • Blinds ${formatChips(preset.smallBlind)}/${formatChips(preset.bigBlind)}",
                        style = ChipNumberSmall,
                        color = ClubIvoryMuted
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_preset_${preset.id}")
                ) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Preset löschen", tint = ClubIvoryMuted)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onStartHost,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("preset_host_${preset.id}"),
                    colors = ButtonDefaults.buttonColors(containerColor = ClubGold, contentColor = ClubGoldOnPrimary)
                ) {
                    Text("Als LAN-Host")
                }
                Button(
                    onClick = onStartPassAndPlay,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("preset_tablet_${preset.id}"),
                    colors = ButtonDefaults.buttonColors(containerColor = ClubSurfaceVariant, contentColor = ClubIvory)
                ) {
                    Text("Single-Tablet")
                }
            }
        }
    }
}
