package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.TabletMac
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.FreeActionType
import com.example.domain.model.GameMode
import com.example.domain.model.GameState
import com.example.domain.model.PlayerState
import com.example.domain.model.PlayerStatus
import com.example.domain.model.PokerActionType
import com.example.domain.model.TabletViewMode
import com.example.ui.components.AwardPotDialog
import com.example.ui.components.ClubFeltBackground
import com.example.ui.components.ConnectionDot
import com.example.ui.components.DealerButtonBadge
import com.example.ui.components.EventLogDialog
import com.example.ui.components.HostManagementDialog
import com.example.ui.components.HostRebuyApprovalDialog
import com.example.ui.components.PlayerStatusBadge
import com.example.ui.components.PokerActionDock
import com.example.ui.components.PotSummaryCard
import com.example.ui.components.RebuyRequestDialog
import com.example.ui.components.formatChips
import com.example.ui.theme.ChipNumberMedium
import com.example.ui.theme.ChipNumberSmall
import com.example.ui.theme.ClubAmber
import com.example.ui.theme.ClubAmberDark
import com.example.ui.theme.ClubCrimson
import com.example.ui.theme.ClubEmerald
import com.example.ui.theme.ClubFeltMid
import com.example.ui.theme.ClubGold
import com.example.ui.theme.ClubGoldBright
import com.example.ui.theme.ClubGoldOnPrimary
import com.example.ui.theme.ClubIvory
import com.example.ui.theme.ClubIvoryMuted
import com.example.ui.theme.ClubOutline
import com.example.ui.theme.ClubSurface
import com.example.ui.theme.ClubSurfaceVariant
import com.example.ui.viewmodel.SessionRole
import com.example.ui.viewmodel.TableSessionUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TableSessionScreen(
    uiState: TableSessionUiState,
    onSetViewMode: (TabletViewMode) -> Unit,
    onSelectPassAndPlayPlayer: (String) -> Unit,
    onPokerAction: (PokerActionType, Long) -> Unit,
    onFreeAction: (FreeActionType, Long, String?) -> Unit,
    onRequestRebuy: (Long) -> Unit,
    onResolveRebuy: (String, Boolean) -> Unit,
    onStartNewHand: () -> Unit,
    onAdvanceRound: () -> Unit,
    onAwardPot: (String, List<String>) -> Unit,
    onSwitchGameMode: (GameMode) -> Unit,
    onAddLocalPlayer: (String, Long?) -> Unit,
    onRemovePlayer: (String) -> Unit,
    onAdjustStack: (String, Long, String) -> Unit,
    onUpdateBlinds: (Long, Long, Long) -> Unit,
    onUndo: () -> Unit,
    onLeaveOrFinish: () -> Unit
) {
    var showRebuyRequestDialog by remember { mutableStateOf(false) }
    var showHostRebuyDialog by remember { mutableStateOf(false) }
    var showAwardPotDialog by remember { mutableStateOf(false) }
    var showEventLogDialog by remember { mutableStateOf(false) }
    var showHostMenuDialog by remember { mutableStateOf(false) }
    var showViewModeDropdown by remember { mutableStateOf(false) }

    val gameState = uiState.gameState

    ClubFeltBackground {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = gameState?.config?.tableName ?: "Verbinde…",
                                style = MaterialTheme.typography.titleMedium,
                                color = ClubGoldBright,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ConnectionDot(state = uiState.connectionState)
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = uiState.connectionStatusText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ClubIvoryMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = onLeaveOrFinish,
                            modifier = Modifier.testTag("table_leave_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back),
                                tint = ClubIvory
                            )
                        }
                    },
                    actions = {
                        // View mode selector (Phone / Tablet Mode 1 Board / Tablet Mode 2 Pass-and-Play)
                        Box {
                            IconButton(
                                onClick = { showViewModeDropdown = true },
                                modifier = Modifier.testTag("switch_view_mode_button")
                            ) {
                                val icon = when (uiState.viewMode) {
                                    TabletViewMode.PHONE_STANDARD -> Icons.Default.PhoneAndroid
                                    TabletViewMode.TABLET_BOARD -> Icons.Default.Tv
                                    TabletViewMode.TABLET_PASS_AND_PLAY -> Icons.Default.TabletMac
                                }
                                Icon(
                                    icon,
                                    contentDescription = stringResource(R.string.cd_switch_view),
                                    tint = ClubGold
                                )
                            }
                            DropdownMenu(
                                expanded = showViewModeDropdown,
                                onDismissRequest = { showViewModeDropdown = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Smartphone-Ansicht") },
                                    leadingIcon = { Icon(Icons.Default.PhoneAndroid, null) },
                                    onClick = {
                                        onSetViewMode(TabletViewMode.PHONE_STANDARD)
                                        showViewModeDropdown = false
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Tablet Mode 1: Tisch-Board") },
                                    leadingIcon = { Icon(Icons.Default.Tv, null) },
                                    onClick = {
                                        onSetViewMode(TabletViewMode.TABLET_BOARD)
                                        showViewModeDropdown = false
                                    }
                                )
                                if (uiState.isHost) {
                                    DropdownMenuItem(
                                        text = { Text("Tablet Mode 2: Pass-and-Play") },
                                        leadingIcon = { Icon(Icons.Default.TabletMac, null) },
                                        onClick = {
                                            onSetViewMode(TabletViewMode.TABLET_PASS_AND_PLAY)
                                            showViewModeDropdown = false
                                        }
                                    )
                                }
                            }
                        }

                        if (uiState.isHost && gameState != null) {
                            IconButton(
                                onClick = onUndo,
                                enabled = uiState.canUndo,
                                modifier = Modifier.testTag("host_undo_button")
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.Undo,
                                    contentDescription = stringResource(R.string.action_undo),
                                    tint = if (uiState.canUndo) ClubGoldBright else ClubIvoryMuted.copy(alpha = 0.35f)
                                )
                            }

                            IconButton(
                                onClick = { showHostRebuyDialog = true },
                                modifier = Modifier.testTag("host_rebuy_badge_button")
                            ) {
                                BadgedBox(
                                    badge = {
                                        if (gameState.openRebuyCount > 0) {
                                            Badge(
                                                containerColor = ClubGold,
                                                contentColor = ClubGoldOnPrimary
                                            ) {
                                                Text(gameState.openRebuyCount.toString())
                                            }
                                        }
                                    }
                                ) {
                                    Icon(
                                        Icons.Default.Notifications,
                                        contentDescription = stringResource(R.string.cd_rebuy_badge),
                                        tint = if (gameState.openRebuyCount > 0) ClubGoldBright else ClubIvory
                                    )
                                }
                            }
                        }

                        if (gameState != null) {
                            IconButton(
                                onClick = { showEventLogDialog = true },
                                modifier = Modifier.testTag("event_log_button")
                            ) {
                                Icon(
                                    Icons.Default.History,
                                    contentDescription = stringResource(R.string.cd_event_log),
                                    tint = ClubIvory
                                )
                            }
                        }

                        if (uiState.isHost && gameState != null) {
                            IconButton(
                                onClick = { showHostMenuDialog = true },
                                modifier = Modifier.testTag("host_controls_button")
                            ) {
                                Icon(
                                    Icons.Default.Tune,
                                    contentDescription = stringResource(R.string.cd_host_controls),
                                    tint = ClubGold
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
                )
            }
        ) { innerPadding ->
            if (gameState == null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        CircularProgressIndicator(color = ClubGold)
                        Text(
                            text = uiState.connectionStatusText,
                            style = MaterialTheme.typography.titleMedium,
                            color = ClubIvory
                        )
                        Text(
                            text = "Sobald der Host antwortet, wird dein Spielstand synchronisiert.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ClubIvoryMuted
                        )
                    }
                }
            } else {
                val hostLabel = if (uiState.role == SessionRole.HOST_LAN) {
                    "LAN ${uiState.hostIpAddress}:${uiState.hostPort}" +
                        if (gameState.config.pin.isNotBlank()) " • PIN ${gameState.config.pin}" else ""
                } else {
                    uiState.connectionStatusText
                }

                when (uiState.viewMode) {
                    TabletViewMode.TABLET_BOARD -> {
                        TabletBoardModeContent(
                            gameState = gameState,
                            isHost = uiState.isHost,
                            hostAddressLabel = hostLabel,
                            onStartNewHand = onStartNewHand,
                            onAdvanceRound = onAdvanceRound,
                            onOpenAwardPot = { showAwardPotDialog = true },
                            onOpenRebuys = { showHostRebuyDialog = true },
                            modifier = Modifier.padding(innerPadding)
                        )
                    }
                    TabletViewMode.TABLET_PASS_AND_PLAY -> {
                        TabletPassAndPlayContent(
                            gameState = gameState,
                            controlledPlayerId = uiState.effectiveControlledPlayerId,
                            onSelectPlayer = onSelectPassAndPlayPlayer,
                            onPokerAction = onPokerAction,
                            onFreeAction = onFreeAction,
                            onStartNewHand = onStartNewHand,
                            onAdvanceRound = onAdvanceRound,
                            onOpenAwardPot = { showAwardPotDialog = true },
                            onOpenRebuyDialog = { showRebuyRequestDialog = true },
                            modifier = Modifier.padding(innerPadding)
                        )
                    }
                    TabletViewMode.PHONE_STANDARD -> {
                        PhoneTableContent(
                            uiState = uiState,
                            gameState = gameState,
                            onPokerAction = onPokerAction,
                            onFreeAction = onFreeAction,
                            onStartNewHand = onStartNewHand,
                            onAdvanceRound = onAdvanceRound,
                            onOpenAwardPot = { showAwardPotDialog = true },
                            onOpenRebuyDialog = { showRebuyRequestDialog = true },
                            onResolveRebuy = onResolveRebuy,
                            modifier = Modifier.padding(innerPadding)
                        )
                    }
                }
            }
        }
    }

    if (gameState != null) {
        if (showRebuyRequestDialog) {
            RebuyRequestDialog(
                defaultAmount = gameState.config.startStack,
                onDismiss = { showRebuyRequestDialog = false },
                onSubmit = { amount ->
                    onRequestRebuy(amount)
                    showRebuyRequestDialog = false
                }
            )
        }
        if (showHostRebuyDialog) {
            HostRebuyApprovalDialog(
                requests = gameState.openRebuys,
                onResolve = onResolveRebuy,
                onDismiss = { showHostRebuyDialog = false }
            )
        }
        if (showAwardPotDialog) {
            AwardPotDialog(
                gameState = gameState,
                onAwardPot = onAwardPot,
                onDismiss = { showAwardPotDialog = false }
            )
        }
        if (showEventLogDialog) {
            EventLogDialog(
                events = gameState.eventLog,
                onDismiss = { showEventLogDialog = false }
            )
        }
        if (showHostMenuDialog) {
            HostManagementDialog(
                gameState = gameState,
                hostIp = uiState.hostIpAddress,
                hostPort = uiState.hostPort,
                onSwitchMode = onSwitchGameMode,
                onAddPlayer = onAddLocalPlayer,
                onAdjustStack = onAdjustStack,
                onRemovePlayer = onRemovePlayer,
                onUpdateBlinds = onUpdateBlinds,
                onFinishSession = onLeaveOrFinish,
                onDismiss = { showHostMenuDialog = false }
            )
        }
    }
}

@Composable
private fun PhoneTableContent(
    uiState: TableSessionUiState,
    gameState: GameState,
    onPokerAction: (PokerActionType, Long) -> Unit,
    onFreeAction: (FreeActionType, Long, String?) -> Unit,
    onStartNewHand: () -> Unit,
    onAdvanceRound: () -> Unit,
    onOpenAwardPot: () -> Unit,
    onOpenRebuyDialog: () -> Unit,
    onResolveRebuy: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val controlledPlayer = gameState.players.firstOrNull { it.id == uiState.effectiveControlledPlayerId }

    Column(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    PotSummaryCard(
                        gameState = gameState,
                        isHost = uiState.isHost,
                        onStartNewHand = onStartNewHand,
                        onAdvanceRound = onAdvanceRound,
                        onOpenAwardPot = onOpenAwardPot
                    )
                }

                // Inline 1-tap Host Rebuy approval cards so Host never misses a request
                if (uiState.isHost && gameState.openRebuys.isNotEmpty()) {
                    items(gameState.openRebuys, key = { "inline_rebuy_${it.id}" }) { req ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = ClubAmberDark.copy(alpha = 0.72f),
                            border = BorderStroke(1.dp, ClubGold)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Rebuy-Anfrage: ${req.playerName}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = ClubIvory
                                    )
                                    Text(
                                        text = "+${formatChips(req.amount)} Chips",
                                        style = ChipNumberSmall,
                                        color = ClubGoldBright
                                    )
                                }
                                Row {
                                    IconButton(onClick = { onResolveRebuy(req.id, false) }) {
                                        Icon(Icons.Default.Close, contentDescription = "Ablehnen", tint = ClubCrimson)
                                    }
                                    IconButton(onClick = { onResolveRebuy(req.id, true) }) {
                                        Icon(Icons.Default.Check, contentDescription = "Bestätigen", tint = ClubEmerald)
                                    }
                                }
                            }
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
                            text = "SPIELER AM TISCH (${gameState.players.size})",
                            style = MaterialTheme.typography.labelMedium,
                            color = ClubGoldBright
                        )
                        if (uiState.role == SessionRole.HOST_LAN) {
                            Text(
                                text = "${uiState.hostIpAddress}:${uiState.hostPort}" +
                                    if (gameState.config.pin.isNotBlank()) " • PIN ${gameState.config.pin}" else "",
                                style = ChipNumberSmall,
                                color = ClubIvoryMuted
                            )
                        }
                    }
                }

                if (gameState.players.isEmpty()) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = ClubSurface
                        ) {
                            Text(
                                text = "Warte auf Mitspieler im lokalen Netzwerk – oder füge Spieler über die Host-Steuerung oben rechts hinzu.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ClubIvoryMuted,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    items(gameState.players, key = { it.id }) { player ->
                        val isActiveTurn = gameState.activeMode == GameMode.POKER_ENGINE &&
                            gameState.isHandActive &&
                            gameState.activeSeatIndex == player.seatIndex
                        val isDealer = gameState.activeMode == GameMode.POKER_ENGINE &&
                            gameState.dealerSeatIndex == player.seatIndex
                        val isMe = player.id == uiState.localPlayerId

                        PlayerRowCard(
                            player = player,
                            isDealer = isDealer,
                            isActiveTurn = isActiveTurn,
                            isLocalPlayer = isMe
                        )
                    }
                }
                item { Spacer(Modifier.height(6.dp)) }
            }
        }

        PokerActionDock(
            gameState = gameState,
            actor = controlledPlayer,
            onPokerAction = onPokerAction,
            onFreeAction = onFreeAction,
            onOpenRebuyDialog = onOpenRebuyDialog
        )
    }
}

@Composable
private fun PlayerRowCard(
    player: PlayerState,
    isDealer: Boolean,
    isActiveTurn: Boolean,
    isLocalPlayer: Boolean
) {
    val borderColor = when {
        isActiveTurn -> ClubGold
        player.status == PlayerStatus.ALL_IN -> ClubAmber
        isLocalPlayer -> ClubEmerald.copy(alpha = 0.55f)
        else -> ClubOutline
    }
    val container = when {
        isActiveTurn -> ClubFeltMid.copy(alpha = 0.95f)
        player.status == PlayerStatus.FOLDED -> ClubSurface.copy(alpha = 0.6f)
        else -> ClubSurface
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("player_card_${player.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = container),
        border = BorderStroke(if (isActiveTurn) 1.8.dp else 1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (isDealer) {
                        DealerButtonBadge(size = 22.dp)
                    }
                    Text(
                        text = player.name + if (isLocalPlayer) " (Du)" else "",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (player.status == PlayerStatus.FOLDED) ClubIvoryMuted else ClubIvory,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (player.isHost) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = ClubSurfaceVariant
                        ) {
                            Text(
                                text = "HOST",
                                style = MaterialTheme.typography.labelSmall,
                                color = ClubGold,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PlayerStatusBadge(
                        status = player.status,
                        isActiveTurn = isActiveTurn,
                        connectionState = player.connectionState
                    )
                    if (player.lastActionLabel.isNotBlank()) {
                        Text(
                            text = player.lastActionLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = ClubIvoryMuted
                        )
                    }
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = formatChips(player.stack),
                    style = ChipNumberMedium,
                    fontWeight = FontWeight.Bold,
                    color = ClubGoldBright
                )
                if (player.currentRoundBet > 0L) {
                    Text(
                        text = "Einsatz: ${formatChips(player.currentRoundBet)}",
                        style = ChipNumberSmall,
                        color = ClubAmber
                    )
                }
            }
        }
    }
}
