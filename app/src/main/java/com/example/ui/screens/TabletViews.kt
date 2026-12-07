package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.FreeActionType
import com.example.domain.model.GameMode
import com.example.domain.model.GameState
import com.example.domain.model.PlayerState
import com.example.domain.model.PlayerStatus
import com.example.domain.model.PokerActionType
import com.example.ui.components.DealerButtonBadge
import com.example.ui.components.PlayerStatusBadge
import com.example.ui.components.PokerActionDock
import com.example.ui.components.PotSegmentChip
import com.example.ui.components.formatChips
import com.example.ui.theme.ChipNumberLarge
import com.example.ui.theme.ChipNumberMedium
import com.example.ui.theme.ChipNumberSmall
import com.example.ui.theme.ClubAmber
import com.example.ui.theme.ClubAmberDark
import com.example.ui.theme.ClubCrimson
import com.example.ui.theme.ClubFeltDark
import com.example.ui.theme.ClubFeltHighlight
import com.example.ui.theme.ClubFeltMid
import com.example.ui.theme.ClubGold
import com.example.ui.theme.ClubGoldBright
import com.example.ui.theme.ClubGoldOnPrimary
import com.example.ui.theme.ClubIvory
import com.example.ui.theme.ClubIvoryMuted
import com.example.ui.theme.ClubOutline
import com.example.ui.theme.ClubSurface
import com.example.ui.theme.ClubSurfaceVariant
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Tablet Mode 1 – Central Table Board / Live Overview.
 * Designed to lie flat or angled in the center of the table so every player can read
 * stacks, active turn, dealer button, pots, side-pots, and pending rebuy alerts from seating distance
 * while placing bets on their individual smartphones.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TabletBoardModeContent(
    gameState: GameState,
    isHost: Boolean,
    hostAddressLabel: String,
    onStartNewHand: () -> Unit,
    onAdvanceRound: () -> Unit,
    onOpenAwardPot: () -> Unit,
    onOpenRebuys: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (gameState.openRebuyCount > 0) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = isHost, onClick = onOpenRebuys)
                    .testTag("board_rebuy_alert_banner"),
                shape = RoundedCornerShape(14.dp),
                color = ClubAmberDark.copy(alpha = 0.85f),
                border = BorderStroke(1.5.dp, ClubGold)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = ClubGoldBright)
                        Spacer(Modifier.width(10.dp))
                        val names = gameState.openRebuys.joinToString(", ") { "${it.playerName} (+${formatChips(it.amount)})" }
                        Text(
                            text = "Offene Rebuy-Anfrage: $names",
                            style = MaterialTheme.typography.titleMedium,
                            color = ClubIvory
                        )
                    }
                    if (isHost) {
                        Text("Tippen zum Prüfen", style = MaterialTheme.typography.labelMedium, color = ClubGoldBright)
                    }
                }
            }
        }

        // Virtual Felt Ring Table taking main space
        FeltRingTableCanvas(
            gameState = gameState,
            selectedPlayerId = null,
            isDistanceBoard = true,
            hostAddressLabel = hostAddressLabel,
            onSeatClick = {},
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        )

        // Optional compact host strip at bottom of Board Mode
        if (isHost) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (gameState.activeMode == GameMode.POKER_ENGINE) {
                    if (!gameState.isHandActive && gameState.pots.isEmpty()) {
                        Button(
                            onClick = onStartNewHand,
                            enabled = gameState.players.count { it.stack > 0L } >= 2,
                            modifier = Modifier.testTag("board_start_hand_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = ClubGold, contentColor = ClubGoldOnPrimary)
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Neue Hand starten")
                        }
                    } else {
                        if (!gameState.awaitingPayout) {
                            OutlinedButton(
                                onClick = onAdvanceRound,
                                border = BorderStroke(1.dp, ClubOutline)
                            ) {
                                Icon(Icons.Default.SkipNext, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("Nächste Runde")
                            }
                        }
                        Button(
                            onClick = onOpenAwardPot,
                            enabled = gameState.pots.isNotEmpty(),
                            modifier = Modifier.testTag("board_award_pot_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = ClubGold, contentColor = ClubGoldOnPrimary)
                        ) {
                            Icon(Icons.Default.EmojiEvents, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Pot auszahlen")
                        }
                    }
                } else {
                    Button(
                        onClick = onOpenAwardPot,
                        enabled = gameState.freePotAmount > 0L,
                        colors = ButtonDefaults.buttonColors(containerColor = ClubGold, contentColor = ClubGoldOnPrimary)
                    ) {
                        Icon(Icons.Default.EmojiEvents, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Pot an Gewinner auszahlen")
                    }
                }
            }
        }
    }
}

/**
 * Tablet Mode 2 – Single-Tablet / Pass-and-Play (no individual phones needed).
 * User-confirmed layout: Seated Ring around the virtual emerald felt table on top,
 * paired with a dedicated, unmistakable Active Control Dock anchored at the bottom.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TabletPassAndPlayContent(
    gameState: GameState,
    controlledPlayerId: String?,
    onSelectPlayer: (String) -> Unit,
    onPokerAction: (PokerActionType, Long) -> Unit,
    onFreeAction: (FreeActionType, Long, String?) -> Unit,
    onStartNewHand: () -> Unit,
    onAdvanceRound: () -> Unit,
    onOpenAwardPot: () -> Unit,
    onOpenRebuyDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    val controlledPlayer = gameState.players.firstOrNull { it.id == controlledPlayerId }
        ?: gameState.activePlayer
        ?: gameState.players.firstOrNull()

    Column(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Upper interactive seat ring around the felt table
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            FeltRingTableCanvas(
                gameState = gameState,
                selectedPlayerId = controlledPlayer?.id,
                isDistanceBoard = false,
                hostAddressLabel = "Pass-and-Play • Tippe auf einen Platz",
                onSeatClick = { player -> onSelectPlayer(player.id) },
                modifier = Modifier.fillMaxSize()
            )
        }

        // Quick host round/hand bar right above the active player dock
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (gameState.activeMode == GameMode.FREE_TRACKER) {
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    gameState.players.forEach { p ->
                        FilterChip(
                            selected = p.id == controlledPlayer?.id,
                            onClick = { onSelectPlayer(p.id) },
                            label = { Text(p.name, maxLines = 1) }
                        )
                    }
                }
                Button(
                    onClick = onOpenAwardPot,
                    enabled = gameState.freePotAmount > 0L,
                    colors = ButtonDefaults.buttonColors(containerColor = ClubGold, contentColor = ClubGoldOnPrimary)
                ) {
                    Text("Pot auszahlen")
                }
            } else {
                if (!gameState.isHandActive && gameState.pots.isEmpty()) {
                    Button(
                        onClick = onStartNewHand,
                        enabled = gameState.players.count { it.stack > 0L } >= 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pass_play_start_hand_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = ClubGold, contentColor = ClubGoldOnPrimary)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Neue Hand austeilen")
                    }
                } else {
                    if (!gameState.awaitingPayout) {
                        OutlinedButton(
                            onClick = onAdvanceRound,
                            modifier = Modifier.weight(1f),
                            border = BorderStroke(1.dp, ClubOutline)
                        ) {
                            Text("Runde weiter")
                        }
                    }
                    Button(
                        onClick = onOpenAwardPot,
                        enabled = gameState.pots.isNotEmpty(),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("pass_play_award_pot_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (gameState.awaitingPayout) ClubGold else ClubSurfaceVariant,
                            contentColor = if (gameState.awaitingPayout) ClubGoldOnPrimary else ClubIvory
                        )
                    ) {
                        Icon(Icons.Default.EmojiEvents, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Pot auszahlen")
                    }
                }
            }
        }

        // Dedicated Active Control Dock for current player (Pass-and-Play)
        PokerActionDock(
            gameState = gameState,
            actor = controlledPlayer,
            onPokerAction = onPokerAction,
            onFreeAction = onFreeAction,
            onOpenRebuyDialog = onOpenRebuyDialog
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FeltRingTableCanvas(
    gameState: GameState,
    selectedPlayerId: String?,
    isDistanceBoard: Boolean,
    hostAddressLabel: String,
    onSeatClick: (PlayerState) -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier = modifier) {
        val containerW = constraints.maxWidth.toFloat()
        val containerH = constraints.maxHeight.toFloat()

        // Felt oval drawing layer
        Canvas(modifier = Modifier.fillMaxSize()) {
            val insetX = size.width * 0.13f
            val insetY = size.height * 0.16f
            val ovalWidth = (size.width - insetX * 2f).coerceAtLeast(80f)
            val ovalHeight = (size.height - insetY * 2f).coerceAtLeast(80f)
            val corner = minOf(ovalWidth, ovalHeight) * 0.48f

            // Outer rail shadow / border
            drawRoundRect(
                color = ClubFeltDark,
                topLeft = Offset(insetX - 10f, insetY - 10f),
                size = Size(ovalWidth + 20f, ovalHeight + 20f),
                cornerRadius = CornerRadius(corner + 10f, corner + 10f)
            )
            // Main emerald felt surface
            drawRoundRect(
                brush = Brush.radialGradient(
                    colors = listOf(ClubFeltHighlight, ClubFeltMid, ClubFeltDark),
                    center = Offset(size.width / 2f, size.height / 2f),
                    radius = maxOf(ovalWidth, ovalHeight) * 0.6f
                ),
                topLeft = Offset(insetX, insetY),
                size = Size(ovalWidth, ovalHeight),
                cornerRadius = CornerRadius(corner, corner)
            )
            // Gold racetrack inlay lines
            drawRoundRect(
                color = ClubGold.copy(alpha = 0.55f),
                topLeft = Offset(insetX, insetY),
                size = Size(ovalWidth, ovalHeight),
                cornerRadius = CornerRadius(corner, corner),
                style = Stroke(width = 3f)
            )
            val innerPad = 18f
            if (ovalWidth > innerPad * 2 && ovalHeight > innerPad * 2) {
                drawRoundRect(
                    color = ClubGold.copy(alpha = 0.28f),
                    topLeft = Offset(insetX + innerPad, insetY + innerPad),
                    size = Size(ovalWidth - innerPad * 2, ovalHeight - innerPad * 2),
                    cornerRadius = CornerRadius((corner - innerPad).coerceAtLeast(8f)),
                    style = Stroke(width = 1.5f)
                )
            }
        }

        // Center Pot & Round Hub
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = if (gameState.activeMode == GameMode.POKER_ENGINE) {
                    "HAND #${gameState.handNumber} • ${gameState.currentRoundName.uppercase()}"
                } else {
                    "FREIER CHIP-TRACKER"
                },
                style = MaterialTheme.typography.labelMedium,
                color = ClubGoldBright
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = formatChips(gameState.totalPotAmount),
                style = if (isDistanceBoard) ChipNumberLarge.copy(fontSize = 44.sp, lineHeight = 48.sp) else ChipNumberLarge,
                color = ClubGoldBright
            )
            if (gameState.activeMode == GameMode.POKER_ENGINE && gameState.pots.size > 1) {
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    gameState.pots.forEach { PotSegmentChip(it) }
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = hostAddressLabel,
                style = MaterialTheme.typography.labelSmall,
                color = ClubIvoryMuted
            )
        }

        // Seated players positioned symmetrically around the perimeter oval
        val players = gameState.players
        val count = players.size
        val cardWidthDp = if (isDistanceBoard) 142.dp else 124.dp
        val cardHeightDp = if (isDistanceBoard) 88.dp else 76.dp
        val cardWpx = with(androidx.compose.ui.platform.LocalDensity.current) { cardWidthDp.toPx() }
        val cardHpx = with(androidx.compose.ui.platform.LocalDensity.current) { cardHeightDp.toPx() }

        val rx = (containerW / 2f - cardWpx / 2f - 8f).coerceAtLeast(30f)
        val ry = (containerH / 2f - cardHpx / 2f - 8f).coerceAtLeast(30f)
        val cx = containerW / 2f
        val cy = containerH / 2f

        players.forEachIndexed { idx, player ->
            val angle = (2.0 * PI * idx / count.coerceAtLeast(1)) + PI / 2.0
            val px = (cx + rx * cos(angle) - cardWpx / 2f).roundToInt()
            val py = (cy + ry * sin(angle) - cardHpx / 2f).roundToInt()

            val isActiveTurn = gameState.activeMode == GameMode.POKER_ENGINE &&
                gameState.isHandActive &&
                gameState.activeSeatIndex == player.seatIndex
            val isSelected = player.id == selectedPlayerId
            val isDealer = gameState.activeMode == GameMode.POKER_ENGINE &&
                gameState.dealerSeatIndex == player.seatIndex

            SeatRingCard(
                player = player,
                isDealer = isDealer,
                isActiveTurn = isActiveTurn,
                isSelected = isSelected,
                isDistanceBoard = isDistanceBoard,
                onClick = { onSeatClick(player) },
                modifier = Modifier
                    .offset { IntOffset(px, py) }
                    .width(cardWidthDp)
                    .testTag("seat_ring_card_${player.id}")
            )
        }
    }
}

@Composable
private fun SeatRingCard(
    player: PlayerState,
    isDealer: Boolean,
    isActiveTurn: Boolean,
    isSelected: Boolean,
    isDistanceBoard: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor = when {
        isActiveTurn || isSelected -> ClubGold
        player.status == PlayerStatus.ALL_IN -> ClubAmber
        player.status == PlayerStatus.FOLDED -> ClubCrimson.copy(alpha = 0.5f)
        else -> ClubOutline
    }
    val containerColor = when {
        isActiveTurn || isSelected -> ClubFeltMid
        player.status == PlayerStatus.FOLDED -> ClubSurface.copy(alpha = 0.65f)
        else -> ClubSurface.copy(alpha = 0.94f)
    }

    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(if (isActiveTurn || isSelected) 2.dp else 1.dp, borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isActiveTurn) 8.dp else 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = player.name,
                    style = if (isDistanceBoard) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelLarge,
                    color = if (player.status == PlayerStatus.FOLDED) ClubIvoryMuted else ClubIvory,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (isDealer) {
                    Spacer(Modifier.width(4.dp))
                    DealerButtonBadge(size = 20.dp)
                }
            }

            Text(
                text = formatChips(player.stack),
                style = if (isDistanceBoard) ChipNumberMedium else ChipNumberSmall,
                fontWeight = FontWeight.Bold,
                color = ClubGoldBright
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PlayerStatusBadge(
                    status = player.status,
                    isActiveTurn = isActiveTurn,
                    connectionState = player.connectionState
                )
                if (player.currentRoundBet > 0L) {
                    Text(
                        text = formatChips(player.currentRoundBet),
                        style = ChipNumberSmall,
                        color = ClubAmber
                    )
                }
            }
        }
    }
}
