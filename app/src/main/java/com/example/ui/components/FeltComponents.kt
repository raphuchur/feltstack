package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.ConnectionState
import com.example.domain.model.GameMode
import com.example.domain.model.GameState
import com.example.domain.model.PlayerStatus
import com.example.domain.model.PotSegment
import com.example.ui.theme.ChipNumberLarge
import com.example.ui.theme.ChipNumberSmall
import com.example.ui.theme.ClubAmber
import com.example.ui.theme.ClubAmberDark
import com.example.ui.theme.ClubBackgroundDeep
import com.example.ui.theme.ClubCrimson
import com.example.ui.theme.ClubCrimsonDark
import com.example.ui.theme.ClubEmerald
import com.example.ui.theme.ClubEmeraldDark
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
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatChips(amount: Long): String {
    return NumberFormat.getIntegerInstance(Locale.GERMANY).format(amount)
}

fun formatTimeShort(timestamp: Long): String {
    return SimpleDateFormat("HH:mm:ss", Locale.GERMANY).format(Date(timestamp))
}

fun formatDateTime(timestamp: Long): String {
    return SimpleDateFormat("dd.MM.yyyy • HH:mm", Locale.GERMANY).format(Date(timestamp))
}

@Composable
fun ClubFeltBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ClubBackgroundDeep)
            .drawBehind {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            ClubFeltHighlight.copy(alpha = 0.45f),
                            ClubFeltMid.copy(alpha = 0.25f),
                            ClubFeltDark.copy(alpha = 0.65f),
                            ClubBackgroundDeep
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.28f),
                        radius = maxOf(size.width, size.height) * 0.82f
                    )
                )
            }
    ) {
        content()
    }
}

@Composable
fun DealerButtonBadge(
    modifier: Modifier = Modifier,
    size: Dp = 26.dp
) {
    Surface(
        modifier = modifier.size(size),
        shape = CircleShape,
        color = ClubGold,
        border = BorderStroke(1.5.dp, ClubGoldBright),
        shadowElevation = 4.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = "D",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.ExtraBold,
                color = ClubGoldOnPrimary
            )
        }
    }
}

@Composable
fun PlayerStatusBadge(
    status: PlayerStatus,
    isActiveTurn: Boolean,
    connectionState: ConnectionState,
    modifier: Modifier = Modifier
) {
    val (label, bg, fg) = when {
        connectionState == ConnectionState.RECONNECTING ->
            Triple("Reconnect…", ClubAmberDark, ClubAmber)
        connectionState == ConnectionState.DISCONNECTED ->
            Triple("Offline", ClubCrimsonDark, ClubCrimson)
        isActiveTurn ->
            Triple("Am Zug", ClubGold, ClubGoldOnPrimary)
        status == PlayerStatus.ALL_IN ->
            Triple("ALL-IN", ClubAmberDark, ClubAmber)
        status == PlayerStatus.FOLDED ->
            Triple("Fold", ClubCrimsonDark, ClubCrimson)
        status == PlayerStatus.SITTING_OUT ->
            Triple("Pausiert", ClubSurfaceVariant, ClubIvoryMuted)
        else ->
            Triple("Aktiv", ClubEmeraldDark.copy(alpha = 0.7f), ClubEmerald)
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = bg
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = fg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PotSummaryCard(
    gameState: GameState,
    isHost: Boolean,
    onStartNewHand: () -> Unit,
    onAdvanceRound: () -> Unit,
    onOpenAwardPot: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = ClubSurface.copy(alpha = 0.92f)),
        border = BorderStroke(
            width = 1.dp,
            color = if (gameState.awaitingPayout) ClubGold else ClubOutline
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = ClubFeltMid,
                    border = BorderStroke(1.dp, ClubOutline)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Casino,
                            contentDescription = null,
                            tint = ClubGold,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (gameState.activeMode == GameMode.POKER_ENGINE) {
                                "Hand #${gameState.handNumber} • ${gameState.currentRoundName}"
                            } else {
                                "Freier Chip-Tracker"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = ClubGoldBright,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (gameState.activeMode == GameMode.POKER_ENGINE) {
                    Text(
                        text = "Blinds ${formatChips(gameState.config.smallBlind)}/${formatChips(gameState.config.bigBlind)}" +
                            if (gameState.config.ante > 0L) " (A ${formatChips(gameState.config.ante)})" else "",
                        style = ChipNumberSmall,
                        color = ClubIvoryMuted
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            Text(
                text = "GESAMTPOT",
                style = MaterialTheme.typography.labelSmall,
                color = ClubIvoryMuted
            )
            Text(
                text = formatChips(gameState.totalPotAmount),
                style = ChipNumberLarge,
                color = ClubGoldBright
            )

            if (gameState.activeMode == GameMode.POKER_ENGINE && gameState.pots.size > 1) {
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    gameState.pots.forEach { pot ->
                        PotSegmentChip(pot = pot)
                    }
                }
            }

            if (isHost) {
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (gameState.activeMode == GameMode.POKER_ENGINE) {
                        if (!gameState.isHandActive && gameState.pots.isEmpty()) {
                            Button(
                                onClick = onStartNewHand,
                                enabled = gameState.players.count { it.stack > 0L } >= 2,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("start_new_hand_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ClubGold,
                                    contentColor = ClubGoldOnPrimary
                                )
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.action_new_hand))
                            }
                        } else {
                            if (!gameState.awaitingPayout) {
                                OutlinedButton(
                                    onClick = onAdvanceRound,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("advance_round_button"),
                                    border = BorderStroke(1.dp, ClubOutline)
                                ) {
                                    Icon(Icons.Default.SkipNext, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(stringResource(R.string.action_next_round), maxLines = 1)
                                }
                            }
                            Button(
                                onClick = onOpenAwardPot,
                                enabled = gameState.pots.isNotEmpty(),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("award_pot_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (gameState.awaitingPayout) ClubGold else ClubEmeraldDark,
                                    contentColor = if (gameState.awaitingPayout) ClubGoldOnPrimary else ClubIvory
                                )
                            ) {
                                Icon(Icons.Default.EmojiEvents, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.action_award_pot), maxLines = 1)
                            }
                        }
                    } else {
                        Button(
                            onClick = onOpenAwardPot,
                            enabled = gameState.freePotAmount > 0L,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("award_free_pot_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ClubGold,
                                contentColor = ClubGoldOnPrimary
                            )
                        ) {
                            Icon(Icons.Default.EmojiEvents, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Pot an Gewinner auszahlen")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PotSegmentChip(pot: PotSegment, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = ClubAmberDark.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, ClubAmber.copy(alpha = 0.6f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = pot.name,
                style = MaterialTheme.typography.labelSmall,
                color = ClubIvory
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = formatChips(pot.amount),
                style = ChipNumberSmall,
                fontWeight = FontWeight.Bold,
                color = ClubAmber
            )
        }
    }
}

@Composable
fun ConnectionDot(
    state: ConnectionState,
    modifier: Modifier = Modifier
) {
    val color = when (state) {
        ConnectionState.CONNECTED, ConnectionState.LOCAL -> ClubEmerald
        ConnectionState.RECONNECTING -> ClubAmber
        ConnectionState.DISCONNECTED -> ClubCrimson
    }
    Box(
        modifier = modifier
            .size(10.dp)
            .clip(CircleShape)
            .background(color)
            .border(1.dp, ClubIvory.copy(alpha = 0.4f), CircleShape)
    )
}
