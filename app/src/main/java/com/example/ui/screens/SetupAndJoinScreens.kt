package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.SessionHistoryEntity
import com.example.data.local.TablePresetEntity
import com.example.domain.model.DiscoveredTable
import com.example.domain.model.GameMode
import com.example.domain.model.TableConfig
import com.example.domain.model.TabletViewMode
import com.example.network.NetworkUtils
import com.example.ui.components.ClubFeltBackground
import com.example.ui.components.formatChips
import com.example.ui.components.formatDateTime
import com.example.ui.theme.ChipNumberSmall
import com.example.ui.theme.ClubEmerald
import com.example.ui.theme.ClubGold
import com.example.ui.theme.ClubGoldBright
import com.example.ui.theme.ClubGoldOnPrimary
import com.example.ui.theme.ClubIvory
import com.example.ui.theme.ClubIvoryMuted
import com.example.ui.theme.ClubOutline
import com.example.ui.theme.ClubSurface
import com.example.ui.theme.ClubSurfaceVariant

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HostSetupScreen(
    initialPreset: TablePresetEntity?,
    defaultHostName: String,
    isPassAndPlayOnly: Boolean,
    onBack: () -> Unit,
    onStartHostTable: (TableConfig, String, Boolean, TabletViewMode, Boolean) -> Unit,
    onStartSingleTablet: (TableConfig, List<String>, Boolean) -> Unit
) {
    val presetConfig = initialPreset?.toTableConfig() ?: TableConfig()

    var tableName by remember { mutableStateOf(presetConfig.tableName) }
    var hostName by remember { mutableStateOf(defaultHostName) }
    var pin by remember { mutableStateOf("") }
    var selectedMode by remember { mutableStateOf(presetConfig.defaultMode) }
    var startStackText by remember { mutableStateOf(presetConfig.startStack.toString()) }
    var smallBlindText by remember { mutableStateOf(presetConfig.smallBlind.toString()) }
    var bigBlindText by remember { mutableStateOf(presetConfig.bigBlind.toString()) }
    var anteText by remember { mutableStateOf(presetConfig.ante.toString()) }
    var denomsText by remember { mutableStateOf(presetConfig.chipDenominations.joinToString(", ")) }
    var roundsText by remember { mutableStateOf(presetConfig.bettingRounds.joinToString(", ")) }
    var hostParticipates by remember { mutableStateOf(true) }
    var saveAsPreset by remember { mutableStateOf(false) }
    var hostViewMode by remember { mutableStateOf(TabletViewMode.PHONE_STANDARD) }

    val passAndPlayPlayers = remember {
        mutableStateListOf("Alex", "Mia", "Jonas", "Lena")
    }
    var newSeatName by remember { mutableStateOf("") }

    ClubFeltBackground {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            if (isPassAndPlayOnly) "Single-Tablet einrichten" else "LAN-Tisch eröffnen",
                            color = ClubGoldBright
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("setup_back_button")) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back),
                                tint = ClubIvory
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
                )
            }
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
                        .widthIn(max = 680.dp),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        OutlinedTextField(
                            value = tableName,
                            onValueChange = { tableName = it },
                            label = { Text("Tischname") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("setup_table_name_input")
                        )
                    }

                    if (!isPassAndPlayOnly) {
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = hostName,
                                    onValueChange = { hostName = it },
                                    label = { Text("Dein Name (Host)") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1.4f)
                                        .testTag("setup_host_name_input")
                                )
                                OutlinedTextField(
                                    value = pin,
                                    onValueChange = { pin = it.filter(Char::isDigit).take(4) },
                                    label = { Text("PIN (opt.)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("setup_pin_input")
                                )
                            }
                        }
                    }

                    item {
                        Text("Spielmodus (auch live umschaltbar)", style = MaterialTheme.typography.titleMedium, color = ClubGoldBright)
                        Spacer(Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = selectedMode == GameMode.POKER_ENGINE,
                                onClick = { selectedMode = GameMode.POKER_ENGINE },
                                label = { Text("Poker-Engine (Blinds & Side-Pots)") },
                                modifier = Modifier.testTag("setup_mode_poker")
                            )
                            FilterChip(
                                selected = selectedMode == GameMode.FREE_TRACKER,
                                onClick = { selectedMode = GameMode.FREE_TRACKER },
                                label = { Text("Freier Chip-Tracker") },
                                modifier = Modifier.testTag("setup_mode_free")
                            )
                        }
                    }

                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = startStackText,
                                onValueChange = { startStackText = it.filter(Char::isDigit) },
                                label = { Text("Start-Stack") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("setup_start_stack_input")
                            )
                            OutlinedTextField(
                                value = smallBlindText,
                                onValueChange = { smallBlindText = it.filter(Char::isDigit) },
                                label = { Text("Small Blind") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = bigBlindText,
                                onValueChange = { bigBlindText = it.filter(Char::isDigit) },
                                label = { Text("Big Blind") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = anteText,
                                onValueChange = { anteText = it.filter(Char::isDigit) },
                                label = { Text("Ante") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    item {
                        OutlinedTextField(
                            value = denomsText,
                            onValueChange = { denomsText = it },
                            label = { Text("Chip-Stückelungen (kommagetrennt)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = roundsText,
                            onValueChange = { roundsText = it },
                            label = { Text("Setzrunden (Poker-Modus)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (isPassAndPlayOnly) {
                        item {
                            Text("Sitzplätze am Tablet (${passAndPlayPlayers.size})", style = MaterialTheme.typography.titleMedium, color = ClubGoldBright)
                            Spacer(Modifier.height(6.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = newSeatName,
                                    onValueChange = { newSeatName = it },
                                    label = { Text("Spieler hinzufügen") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("pass_play_add_player_input")
                                )
                                Button(
                                    onClick = {
                                        if (newSeatName.isNotBlank() && passAndPlayPlayers.size < 9) {
                                            passAndPlayPlayers.add(newSeatName.trim())
                                            newSeatName = ""
                                        }
                                    },
                                    modifier = Modifier.testTag("pass_play_add_player_button")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = "Hinzufügen")
                                }
                            }
                        }

                        itemsIndexed(passAndPlayPlayers) { index, name ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ClubSurface,
                                border = BorderStroke(1.dp, ClubOutline)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Platz ${index + 1}: $name", color = ClubIvory)
                                    if (passAndPlayPlayers.size > 2) {
                                        IconButton(onClick = { passAndPlayPlayers.removeAt(index) }) {
                                            Icon(Icons.Default.Close, contentDescription = "Entfernen", tint = ClubIvoryMuted)
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = ClubSurface,
                                border = BorderStroke(1.dp, ClubOutline)
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Host spielt selbst mit", style = MaterialTheme.typography.titleMedium, color = ClubIvory)
                                            Text("Deaktivieren, wenn dieses Gerät nur als Tisch-Board dient", style = MaterialTheme.typography.bodyMedium, color = ClubIvoryMuted)
                                        }
                                        Switch(
                                            checked = hostParticipates,
                                            onCheckedChange = { hostParticipates = it },
                                            modifier = Modifier.testTag("host_participates_switch")
                                        )
                                    }

                                    Text("Start-Ansicht dieses Geräts", style = MaterialTheme.typography.labelMedium, color = ClubGoldBright)
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        FilterChip(
                                            selected = hostViewMode == TabletViewMode.PHONE_STANDARD,
                                            onClick = { hostViewMode = TabletViewMode.PHONE_STANDARD },
                                            label = { Text("Standard (Smartphone)") }
                                        )
                                        FilterChip(
                                            selected = hostViewMode == TabletViewMode.TABLET_BOARD,
                                            onClick = { hostViewMode = TabletViewMode.TABLET_BOARD },
                                            label = { Text("Tablet Mode 1: Tisch-Board") }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = ClubSurface
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Konfiguration als lokales Preset speichern", color = ClubIvory)
                                Switch(
                                    checked = saveAsPreset,
                                    onCheckedChange = { saveAsPreset = it },
                                    modifier = Modifier.testTag("save_preset_switch")
                                )
                            }
                        }
                    }

                    item {
                        Button(
                            onClick = {
                                val parsedDenoms = denomsText.split(",")
                                    .mapNotNull { it.trim().toLongOrNull() }
                                    .filter { it > 0L }
                                    .ifEmpty { listOf(5L, 25L, 100L, 500L) }
                                val parsedRounds = roundsText.split(",")
                                    .map { it.trim() }
                                    .filter { it.isNotEmpty() }
                                    .ifEmpty { listOf("Pre-Flop", "Flop", "Turn", "River") }
                                val cfg = TableConfig(
                                    tableName = tableName.trim().ifEmpty { "Club-Tisch" },
                                    pin = pin.trim(),
                                    defaultMode = selectedMode,
                                    startStack = startStackText.toLongOrNull()?.coerceAtLeast(10L) ?: 2_000L,
                                    smallBlind = smallBlindText.toLongOrNull() ?: 25L,
                                    bigBlind = bigBlindText.toLongOrNull() ?: 50L,
                                    ante = anteText.toLongOrNull() ?: 0L,
                                    chipDenominations = parsedDenoms,
                                    bettingRounds = parsedRounds
                                )
                                if (isPassAndPlayOnly) {
                                    onStartSingleTablet(cfg, passAndPlayPlayers.toList(), saveAsPreset)
                                } else {
                                    onStartHostTable(cfg, hostName, hostParticipates, hostViewMode, saveAsPreset)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 54.dp)
                                .testTag("confirm_create_table_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ClubGold,
                                contentColor = ClubGoldOnPrimary
                            )
                        ) {
                            Text(
                                if (isPassAndPlayOnly) "Single-Tablet-Runde starten" else "LAN-Tisch jetzt eröffnen",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun JoinLanScreen(
    discoveredTables: List<DiscoveredTable>,
    defaultPlayerName: String,
    onStartDiscovery: () -> Unit,
    onStopDiscovery: () -> Unit,
    onBack: () -> Unit,
    onJoinTable: (hostIp: String, port: Int, pin: String, playerName: String, viewMode: TabletViewMode) -> Unit
) {
    DisposableEffect(Unit) {
        onStartDiscovery()
        onDispose { onStopDiscovery() }
    }

    var playerName by remember { mutableStateOf(defaultPlayerName) }
    var manualIp by remember { mutableStateOf("") }
    var manualPort by remember { mutableStateOf(NetworkUtils.DEFAULT_TCP_PORT.toString()) }
    var pin by remember { mutableStateOf("") }
    var joinViewMode by remember { mutableStateOf(TabletViewMode.PHONE_STANDARD) }

    ClubFeltBackground {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    title = { Text("LAN-Tisch beitreten", color = ClubGoldBright) },
                    navigationIcon = {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("join_back_button")) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back),
                                tint = ClubIvory
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
                )
            }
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
                        .widthIn(max = 680.dp),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        OutlinedTextField(
                            value = playerName,
                            onValueChange = { playerName = it },
                            label = { Text("Dein Spielername") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("join_player_name_input")
                        )
                    }

                    item {
                        Text("Ansicht auf diesem Gerät", style = MaterialTheme.typography.labelMedium, color = ClubGoldBright)
                        Spacer(Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = joinViewMode == TabletViewMode.PHONE_STANDARD,
                                onClick = { joinViewMode = TabletViewMode.PHONE_STANDARD },
                                label = { Text("Spieler-Smartphone") }
                            )
                            FilterChip(
                                selected = joinViewMode == TabletViewMode.TABLET_BOARD,
                                onClick = { joinViewMode = TabletViewMode.TABLET_BOARD },
                                label = { Text("Tablet Mode 1: Tisch-Board") }
                            )
                        }
                    }

                    item {
                        Text(
                            text = "GEFUNDENE TISCHE IM LOKALEN NETZ",
                            style = MaterialTheme.typography.labelMedium,
                            color = ClubGoldBright
                        )
                    }

                    if (discoveredTables.isEmpty()) {
                        item {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                color = ClubSurface,
                                border = BorderStroke(1.dp, ClubOutline)
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Wifi, contentDescription = null, tint = ClubGold, modifier = Modifier.size(24.dp))
                                    Spacer(Modifier.width(12.dp))
                                    Text(
                                        text = "Suche nach Tischen im selben WLAN oder mobilen Hotspot… Du kannst auch unten direkt per IP verbinden.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = ClubIvoryMuted
                                    )
                                }
                            }
                        }
                    } else {
                        items(discoveredTables, key = { "${it.hostIp}:${it.port}" }) { table ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onJoinTable(
                                            table.hostIp,
                                            table.port,
                                            pin,
                                            playerName,
                                            joinViewMode
                                        )
                                    }
                                    .testTag("discovered_table_${table.hostIp}"),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = ClubSurface),
                                border = BorderStroke(1.dp, ClubEmerald.copy(alpha = 0.6f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(table.tableName, style = MaterialTheme.typography.titleMedium, color = ClubIvory)
                                            if (table.requiresPin) {
                                                Spacer(Modifier.width(6.dp))
                                                Icon(Icons.Default.Lock, contentDescription = "PIN erforderlich", tint = ClubGold, modifier = Modifier.size(15.dp))
                                            }
                                        }
                                        Text(
                                            text = "${table.hostIp}:${table.port} • ${table.playerCount} Spieler • Blinds ${table.smallBlind}/${table.bigBlind}",
                                            style = ChipNumberSmall,
                                            color = ClubIvoryMuted
                                        )
                                    }
                                    Text("Beitreten", style = MaterialTheme.typography.labelLarge, color = ClubEmerald)
                                }
                            }
                        }
                    }

                    item {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "DIREKT PER IP-ADRESSE & PIN VERBINDEN",
                            style = MaterialTheme.typography.labelMedium,
                            color = ClubGoldBright
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = manualIp,
                                onValueChange = { manualIp = it },
                                label = { Text("Host-IP (z. B. 192.168.43.1)") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1.7f)
                                    .testTag("join_manual_ip_input")
                            )
                            OutlinedTextField(
                                value = manualPort,
                                onValueChange = { manualPort = it.filter(Char::isDigit) },
                                label = { Text("Port") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(0.9f)
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = pin,
                            onValueChange = { pin = it.filter(Char::isDigit).take(4) },
                            label = { Text("Tisch-PIN (falls gesetzt)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("join_pin_input")
                        )
                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = {
                                val parsedPort = manualPort.toIntOrNull() ?: NetworkUtils.DEFAULT_TCP_PORT
                                if (manualIp.isNotBlank()) {
                                    onJoinTable(manualIp.trim(), parsedPort, pin.trim(), playerName, joinViewMode)
                                }
                            },
                            enabled = manualIp.isNotBlank(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("join_manual_connect_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ClubGold,
                                contentColor = ClubGoldOnPrimary
                            )
                        ) {
                            Text("Mit Tisch verbinden", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionHistoryScreen(
    history: List<SessionHistoryEntity>,
    onDeleteEntry: (Long) -> Unit,
    onBack: () -> Unit
) {
    ClubFeltBackground {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    title = { Text("Session-Historie", color = ClubGoldBright) },
                    navigationIcon = {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("history_back_button")) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back),
                                tint = ClubIvory
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.TopCenter
            ) {
                if (history.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text("Noch keine abgeschlossenen Sessions", style = MaterialTheme.typography.titleLarge, color = ClubIvory)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Beendete Runden werden automatisch lokal mit Endständen und Bilanzen archiviert.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ClubIvoryMuted
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 720.dp),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(history, key = { it.id }) { item ->
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = ClubSurface),
                                border = BorderStroke(1.dp, ClubOutline)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(item.tableName, style = MaterialTheme.typography.titleMedium, color = ClubGoldBright)
                                            Text(
                                                "${formatDateTime(item.finishedAt)} • ${item.modeLabel}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = ClubIvoryMuted
                                            )
                                        }
                                        IconButton(onClick = { onDeleteEntry(item.id) }) {
                                            Icon(Icons.Default.DeleteOutline, contentDescription = "Eintrag löschen", tint = ClubIvoryMuted)
                                        }
                                    }
                                    Text(
                                        text = "${item.playerCount} Spieler • ${item.handsPlayed} Hände • Chips im Spiel: ${formatChips(item.totalChipsInPlay)}",
                                        style = ChipNumberSmall,
                                        color = ClubIvory
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = ClubSurfaceVariant
                                    ) {
                                        Text(
                                            text = item.standingsSummary,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = ClubIvoryMuted,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
