package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.model.FreeActionType
import com.example.domain.model.GameEvent
import com.example.domain.model.GameMode
import com.example.domain.model.GameState
import com.example.domain.model.PlayerState
import com.example.domain.model.PlayerStatus
import com.example.domain.model.PokerActionType
import com.example.domain.model.RebuyRequest
import com.example.ui.theme.ChipNumberMedium
import com.example.ui.theme.ChipNumberSmall
import com.example.ui.theme.ClubAmber
import com.example.ui.theme.ClubAmberDark
import com.example.ui.theme.ClubCrimson
import com.example.ui.theme.ClubCrimsonDark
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
import kotlin.math.roundToLong

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PokerActionDock(
    gameState: GameState,
    actor: PlayerState?,
    onPokerAction: (PokerActionType, Long) -> Unit,
    onFreeAction: (FreeActionType, Long, String?) -> Unit,
    onOpenRebuyDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = ClubSurface.copy(alpha = 0.97f),
        border = BorderStroke(1.dp, ClubOutline),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        tonalElevation = 6.dp
    ) {
        if (actor == null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Zuschauer- / Tischleiter-Ansicht",
                    style = MaterialTheme.typography.titleMedium,
                    color = ClubGoldBright
                )
                Text(
                    text = "Verwalte Einsätze, Rebuys und Auszahlungen über die Host-Steuerung.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ClubIvoryMuted
                )
            }
            return@Surface
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Actor Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = actor.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = ClubIvory
                    )
                    Text(
                        text = "Stack: ${formatChips(actor.stack)}" +
                            if (actor.currentRoundBet > 0L) " • Einsatz: ${formatChips(actor.currentRoundBet)}" else "",
                        style = ChipNumberSmall,
                        color = ClubGoldBright
                    )
                }

                OutlinedButton(
                    onClick = onOpenRebuyDialog,
                    modifier = Modifier.testTag("request_rebuy_button"),
                    border = BorderStroke(1.dp, ClubGold.copy(alpha = 0.6f))
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Rebuy")
                }
            }

            if (gameState.activeMode == GameMode.POKER_ENGINE) {
                PokerModeControls(
                    gameState = gameState,
                    actor = actor,
                    onPokerAction = onPokerAction
                )
            } else {
                FreeModeControls(
                    gameState = gameState,
                    actor = actor,
                    onFreeAction = onFreeAction
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PokerModeControls(
    gameState: GameState,
    actor: PlayerState,
    onPokerAction: (PokerActionType, Long) -> Unit
) {
    val isMyTurn = gameState.isHandActive &&
        !gameState.awaitingPayout &&
        gameState.activeSeatIndex == actor.seatIndex &&
        actor.status == PlayerStatus.ACTIVE

    if (!isMyTurn) {
        val statusText = when {
            gameState.awaitingPayout -> "Showdown – Host zahlt den Pot aus"
            !gameState.isHandActive -> "Warte auf Start der nächsten Hand"
            actor.status == PlayerStatus.FOLDED -> "Du hast diese Hand gepasst (Fold)"
            actor.status == PlayerStatus.ALL_IN -> "Du bist All-in – warte auf Showdown"
            else -> "Am Zug: ${gameState.activePlayer?.name ?: "—"}"
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = ClubSurfaceVariant
        ) {
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodyMedium,
                color = ClubIvoryMuted,
                modifier = Modifier.padding(12.dp)
            )
        }
        return
    }

    val toCall = (gameState.currentHighestBet - actor.currentRoundBet).coerceAtLeast(0L)
    val maxTotalBet = actor.currentRoundBet + actor.stack
    val minRaiseTotal = if (gameState.currentHighestBet == 0L) {
        gameState.config.bigBlind.coerceAtLeast(1L).coerceAtMost(maxTotalBet)
    } else {
        (gameState.currentHighestBet + gameState.minRaiseIncrement).coerceAtMost(maxTotalBet)
    }

    var selectedTargetBet by remember(gameState.stateVersion, actor.id) {
        mutableLongStateOf(minRaiseTotal)
    }
    val canRaise = maxTotalBet > gameState.currentHighestBet

    if (canRaise) {
        val pot = gameState.totalPotAmount.coerceAtLeast(gameState.config.bigBlind)
        val presets = listOf(
            "Min" to minRaiseTotal,
            "½ Pot" to (gameState.currentHighestBet + pot / 2).coerceIn(minRaiseTotal, maxTotalBet),
            "¾ Pot" to (gameState.currentHighestBet + (pot * 3) / 4).coerceIn(minRaiseTotal, maxTotalBet),
            "Pot" to (gameState.currentHighestBet + pot).coerceIn(minRaiseTotal, maxTotalBet),
            "All-in" to maxTotalBet
        )

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            presets.forEach { (label, value) ->
                FilterChip(
                    selected = selectedTargetBet == value,
                    onClick = { selectedTargetBet = value },
                    label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("preset_${label.lowercase()}")
                )
            }
        }

        if (maxTotalBet > minRaiseTotal) {
            val step = gameState.config.chipDenominations.minOrNull()?.coerceAtLeast(1L) ?: 5L
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Slider(
                    value = selectedTargetBet.toFloat(),
                    onValueChange = { raw ->
                        val snapped = ((raw / step).roundToLong() * step).coerceIn(minRaiseTotal, maxTotalBet)
                        selectedTargetBet = snapped
                    },
                    valueRange = minRaiseTotal.toFloat()..maxTotalBet.toFloat(),
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(
                        thumbColor = ClubGold,
                        activeTrackColor = ClubGold,
                        inactiveTrackColor = ClubFeltMid
                    )
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = formatChips(selectedTargetBet),
                    style = ChipNumberMedium,
                    color = ClubGoldBright
                )
            }
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Button(
            onClick = { onPokerAction(PokerActionType.FOLD, 0L) },
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 50.dp)
                .testTag("action_fold_button"),
            colors = ButtonDefaults.buttonColors(
                containerColor = ClubCrimsonDark,
                contentColor = ClubIvory
            )
        ) {
            Text("Fold")
        }

        Button(
            onClick = {
                if (toCall == 0L) onPokerAction(PokerActionType.CHECK, 0L)
                else onPokerAction(PokerActionType.CALL, 0L)
            },
            modifier = Modifier
                .weight(1.15f)
                .heightIn(min = 50.dp)
                .testTag("action_check_call_button"),
            colors = ButtonDefaults.buttonColors(
                containerColor = ClubEmeraldDark,
                contentColor = ClubIvory
            )
        ) {
            val callAmount = minOf(toCall, actor.stack)
            Text(
                text = if (toCall == 0L) "Check" else "Call ${formatChips(callAmount)}",
                maxLines = 1
            )
        }

        if (canRaise) {
            val isAllInChoice = selectedTargetBet >= maxTotalBet
            Button(
                onClick = {
                    if (isAllInChoice) {
                        onPokerAction(PokerActionType.ALL_IN, maxTotalBet)
                    } else {
                        val action = if (gameState.currentHighestBet == 0L) PokerActionType.BET else PokerActionType.RAISE
                        onPokerAction(action, selectedTargetBet)
                    }
                },
                modifier = Modifier
                    .weight(1.3f)
                    .heightIn(min = 50.dp)
                    .testTag("action_bet_raise_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isAllInChoice) ClubAmber else ClubGold,
                    contentColor = ClubGoldOnPrimary
                )
            ) {
                val verb = when {
                    isAllInChoice -> "All-in"
                    gameState.currentHighestBet == 0L -> "Bet"
                    else -> "Raise"
                }
                Text("$verb ${formatChips(selectedTargetBet)}", maxLines = 1)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FreeModeControls(
    gameState: GameState,
    actor: PlayerState,
    onFreeAction: (FreeActionType, Long, String?) -> Unit
) {
    val defaultChip = gameState.config.chipDenominations.firstOrNull() ?: 25L
    var amountText by remember(gameState.config.chipDenominations) {
        mutableStateOf(defaultChip.toString())
    }
    var showTransferPicker by remember { mutableStateOf(false) }

    val parsedAmount = amountText.toLongOrNull()?.coerceAtLeast(0L) ?: 0L

    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        gameState.config.chipDenominations.forEach { denom ->
            FilterChip(
                selected = parsedAmount == denom,
                onClick = { amountText = denom.toString() },
                label = { Text("+${formatChips(denom)}", style = ChipNumberSmall) },
                modifier = Modifier.testTag("chip_denom_$denom")
            )
        }
        if (actor.stack > 0L) {
            FilterChip(
                selected = parsedAmount == actor.stack,
                onClick = { amountText = actor.stack.toString() },
                label = { Text("All-in", style = MaterialTheme.typography.labelSmall) }
            )
        }
    }

    OutlinedTextField(
        value = amountText,
        onValueChange = { amountText = it.filter { ch -> ch.isDigit() } },
        label = { Text("Betrag") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("free_amount_input")
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Button(
            onClick = { if (parsedAmount > 0L) onFreeAction(FreeActionType.PUSH_TO_POT, parsedAmount, null) },
            enabled = parsedAmount > 0L && actor.stack > 0L,
            modifier = Modifier
                .weight(1.2f)
                .heightIn(min = 48.dp)
                .testTag("free_push_pot_button"),
            colors = ButtonDefaults.buttonColors(containerColor = ClubGold, contentColor = ClubGoldOnPrimary)
        ) {
            Text("In Pot", maxLines = 1)
        }

        OutlinedButton(
            onClick = { if (parsedAmount > 0L) onFreeAction(FreeActionType.PULL_FROM_POT, parsedAmount, null) },
            enabled = parsedAmount > 0L && gameState.freePotAmount > 0L,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("free_pull_pot_button"),
            border = BorderStroke(1.dp, ClubOutline)
        ) {
            Text("Zurück", maxLines = 1)
        }

        OutlinedButton(
            onClick = { showTransferPicker = true },
            enabled = parsedAmount > 0L && actor.stack > 0L && gameState.players.size > 1,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("free_transfer_button"),
            border = BorderStroke(1.dp, ClubOutline)
        ) {
            Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Senden", maxLines = 1)
        }
    }

    if (showTransferPicker) {
        val others = gameState.players.filter { it.id != actor.id }
        AlertDialog(
            onDismissRequest = { showTransferPicker = false },
            title = { Text("${formatChips(parsedAmount)} Chips senden an") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    others.forEach { target ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onFreeAction(FreeActionType.TRANSFER_TO_PLAYER, parsedAmount, target.id)
                                    showTransferPicker = false
                                },
                            shape = RoundedCornerShape(12.dp),
                            color = ClubSurfaceVariant
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(target.name, color = ClubIvory)
                                Text(formatChips(target.stack), style = ChipNumberSmall, color = ClubGold)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTransferPicker = false }) { Text("Abbrechen") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RebuyRequestDialog(
    defaultAmount: Long,
    onDismiss: () -> Unit,
    onSubmit: (Long) -> Unit
) {
    var amountText by remember { mutableStateOf(defaultAmount.toString()) }
    val presets = listOf(
        (defaultAmount / 2).coerceAtLeast(100L),
        defaultAmount,
        defaultAmount * 2
    ).distinct()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rebuy anfragen") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Die Anfrage wird an den Host gesendet und erst nach Bestätigung gutgeschrieben.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ClubIvoryMuted
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    presets.forEach { amt ->
                        FilterChip(
                            selected = amountText == amt.toString(),
                            onClick = { amountText = amt.toString() },
                            label = { Text(formatChips(amt), style = ChipNumberSmall) }
                        )
                    }
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { c -> c.isDigit() } },
                    label = { Text("Rebuy-Betrag") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rebuy_amount_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val value = amountText.toLongOrNull() ?: 0L
                    if (value > 0L) onSubmit(value)
                },
                modifier = Modifier.testTag("confirm_rebuy_request_button")
            ) {
                Text("Anfragen")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Abbrechen") }
        }
    )
}

@Composable
fun HostRebuyApprovalDialog(
    requests: List<RebuyRequest>,
    onResolve: (String, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Offene Rebuy-Anfragen (${requests.size})") },
        text = {
            if (requests.isEmpty()) {
                Text("Derzeit liegen keine offenen Rebuy-Anfragen vor.", color = ClubIvoryMuted)
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(requests, key = { it.id }) { req ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = ClubSurfaceVariant,
                            border = BorderStroke(1.dp, ClubGold.copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(req.playerName, style = MaterialTheme.typography.titleMedium, color = ClubIvory)
                                    Text("+${formatChips(req.amount)} Chips", style = ChipNumberSmall, color = ClubGoldBright)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    IconButton(
                                        onClick = { onResolve(req.id, false) },
                                        modifier = Modifier.testTag("reject_rebuy_${req.id}")
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = "Ablehnen", tint = ClubCrimson)
                                    }
                                    IconButton(
                                        onClick = { onResolve(req.id, true) },
                                        modifier = Modifier.testTag("approve_rebuy_${req.id}")
                                    ) {
                                        Icon(Icons.Default.Check, contentDescription = "Bestätigen", tint = ClubEmerald)
                                    }
                                }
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

@Composable
fun AwardPotDialog(
    gameState: GameState,
    onAwardPot: (potId: String, winnerIds: List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val activePot = if (gameState.activeMode == GameMode.FREE_TRACKER) {
        null
    } else {
        gameState.pots.firstOrNull()
    }
    val potLabel = activePot?.name ?: "Zentraler Pot"
    val potAmount = activePot?.amount ?: gameState.freePotAmount
    val eligiblePlayers = if (activePot != null && activePot.eligiblePlayerIds.isNotEmpty()) {
        gameState.players.filter { it.id in activePot.eligiblePlayerIds }
    } else {
        gameState.players
    }

    val selectedWinnerIds = remember(activePot?.id, gameState.stateVersion) {
        mutableStateListOf<String>().apply {
            if (eligiblePlayers.size == 1) add(eligiblePlayers.first().id)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("$potLabel auszahlen (${formatChips(potAmount)})") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Wähle einen Gewinner oder mehrere Spieler für einen Split-Pot:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ClubIvoryMuted
                )
                eligiblePlayers.forEach { player ->
                    val checked = player.id in selectedWinnerIds
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (checked) selectedWinnerIds.remove(player.id)
                                else selectedWinnerIds.add(player.id)
                            }
                            .testTag("winner_option_${player.id}"),
                        shape = RoundedCornerShape(12.dp),
                        color = if (checked) ClubFeltMid else ClubSurfaceVariant,
                        border = BorderStroke(1.dp, if (checked) ClubGold else ClubOutline)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { isChecked ->
                                    if (isChecked) {
                                        if (player.id !in selectedWinnerIds) selectedWinnerIds.add(player.id)
                                    } else {
                                        selectedWinnerIds.remove(player.id)
                                    }
                                }
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(player.name, style = MaterialTheme.typography.titleMedium, color = ClubIvory)
                                Text("Stack: ${formatChips(player.stack)}", style = ChipNumberSmall, color = ClubIvoryMuted)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val potId = activePot?.id ?: "free_pot"
                    onAwardPot(potId, selectedWinnerIds.toList())
                    if (gameState.pots.size <= 1) onDismiss()
                },
                enabled = selectedWinnerIds.isNotEmpty() && potAmount > 0L,
                modifier = Modifier.testTag("confirm_award_pot_button")
            ) {
                Text(if (selectedWinnerIds.size > 1) "Split-Pot auszahlen" else "Auszahlen")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Abbrechen") }
        }
    )
}

@Composable
fun EventLogDialog(
    events: List<GameEvent>,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.History, contentDescription = null, tint = ClubGold)
                Spacer(Modifier.width(8.dp))
                Text("Aktions-Verlauf")
            }
        },
        text = {
            if (events.isEmpty()) {
                Text("Noch keine Aktionen protokolliert.", color = ClubIvoryMuted)
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(events, key = { it.id }) { event ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ClubSurfaceVariant
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = event.actorName,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ClubGoldBright
                                    )
                                    Text(
                                        text = formatTimeShort(event.timestamp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ClubIvoryMuted
                                    )
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = event.message,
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
            TextButton(onClick = onDismiss) { Text("Schließen") }
        }
    )
}

@Composable
fun HostManagementDialog(
    gameState: GameState,
    hostIp: String,
    hostPort: Int,
    onSwitchMode: (GameMode) -> Unit,
    onAddPlayer: (String, Long?) -> Unit,
    onAdjustStack: (String, Long, String) -> Unit,
    onRemovePlayer: (String) -> Unit,
    onUpdateBlinds: (Long, Long, Long) -> Unit,
    onFinishSession: () -> Unit,
    onDismiss: () -> Unit
) {
    var newPlayerName by remember { mutableStateOf("") }
    var editingPlayer by remember { mutableStateOf<PlayerState?>(null) }
    var editingStackText by remember { mutableStateOf("") }
    var editingReason by remember { mutableStateOf("Korrektur am Tisch") }

    var sbText by remember(gameState.config.smallBlind) { mutableStateOf(gameState.config.smallBlind.toString()) }
    var bbText by remember(gameState.config.bigBlind) { mutableStateOf(gameState.config.bigBlind.toString()) }
    var anteText by remember(gameState.config.ante) { mutableStateOf(gameState.config.ante.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Tune, contentDescription = null, tint = ClubGold)
                Spacer(Modifier.width(8.dp))
                Text("Host-Steuerung")
            }
        },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = 460.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ClubFeltMid,
                        border = BorderStroke(1.dp, ClubOutline)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("LAN-Zugangsdaten", style = MaterialTheme.typography.labelMedium, color = ClubGoldBright)
                            Text("IP: $hostIp:$hostPort", style = ChipNumberSmall, color = ClubIvory)
                            if (gameState.config.pin.isNotBlank()) {
                                Text("Tisch-PIN: ${gameState.config.pin}", style = ChipNumberSmall, color = ClubGold)
                            }
                        }
                    }
                }

                item {
                    Text("Spielmodus live umschalten", style = MaterialTheme.typography.titleMedium, color = ClubIvory)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = gameState.activeMode == GameMode.POKER_ENGINE,
                            onClick = { onSwitchMode(GameMode.POKER_ENGINE) },
                            label = { Text("Poker-Engine") },
                            modifier = Modifier.testTag("switch_mode_poker")
                        )
                        FilterChip(
                            selected = gameState.activeMode == GameMode.FREE_TRACKER,
                            onClick = { onSwitchMode(GameMode.FREE_TRACKER) },
                            label = { Text("Freier Tracker") },
                            modifier = Modifier.testTag("switch_mode_free")
                        )
                    }
                }

                item {
                    HorizontalDivider(color = ClubOutline)
                    Spacer(Modifier.height(6.dp))
                    Text("Blinds & Ante anpassen", style = MaterialTheme.typography.titleMedium, color = ClubIvory)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = sbText,
                            onValueChange = { sbText = it.filter(Char::isDigit) },
                            label = { Text("SB") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = bbText,
                            onValueChange = { bbText = it.filter(Char::isDigit) },
                            label = { Text("BB") },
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
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = {
                            onUpdateBlinds(
                                sbText.toLongOrNull() ?: gameState.config.smallBlind,
                                bbText.toLongOrNull() ?: gameState.config.bigBlind,
                                anteText.toLongOrNull() ?: gameState.config.ante
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Blinds übernehmen")
                    }
                }

                item {
                    HorizontalDivider(color = ClubOutline)
                    Spacer(Modifier.height(6.dp))
                    Text("Spieler hinzufügen", style = MaterialTheme.typography.titleMedium, color = ClubIvory)
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = newPlayerName,
                            onValueChange = { newPlayerName = it },
                            label = { Text("Name") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("host_add_player_input")
                        )
                        IconButton(
                            onClick = {
                                if (newPlayerName.isNotBlank()) {
                                    onAddPlayer(newPlayerName.trim(), null)
                                    newPlayerName = ""
                                }
                            },
                            modifier = Modifier.testTag("host_add_player_button")
                        ) {
                            Icon(Icons.Default.PersonAdd, contentDescription = "Spieler hinzufügen", tint = ClubGold)
                        }
                    }
                }

                item {
                    Text("Stacks korrigieren / Spieler entfernen", style = MaterialTheme.typography.titleMedium, color = ClubIvory)
                }

                items(gameState.players, key = { it.id }) { player ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ClubSurfaceVariant
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(player.name, style = MaterialTheme.typography.bodyLarge, color = ClubIvory)
                                Text("Stack: ${formatChips(player.stack)}", style = ChipNumberSmall, color = ClubGold)
                            }
                            IconButton(
                                onClick = {
                                    editingPlayer = player
                                    editingStackText = player.stack.toString()
                                },
                                modifier = Modifier.testTag("edit_stack_${player.id}")
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = "Stack korrigieren", tint = ClubGoldBright)
                            }
                            if (!player.isHost) {
                                IconButton(
                                    onClick = { onRemovePlayer(player.id) },
                                    modifier = Modifier.testTag("remove_player_${player.id}")
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Spieler entfernen", tint = ClubCrimson)
                                }
                            }
                        }
                    }
                }

                item {
                    HorizontalDivider(color = ClubOutline)
                    Spacer(Modifier.height(6.dp))
                    Button(
                        onClick = {
                            onDismiss()
                            onFinishSession()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("finish_session_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = ClubCrimsonDark, contentColor = ClubIvory)
                    ) {
                        Text("Session beenden & in Historie speichern")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Fertig") }
        }
    )

    editingPlayer?.let { target ->
        AlertDialog(
            onDismissRequest = { editingPlayer = null },
            title = { Text("Stack korrigieren: ${target.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = editingStackText,
                        onValueChange = { editingStackText = it.filter(Char::isDigit) },
                        label = { Text("Neuer Stack") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editingReason,
                        onValueChange = { editingReason = it },
                        label = { Text("Grund (für Event-Log)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val updated = editingStackText.toLongOrNull() ?: target.stack
                        onAdjustStack(target.id, updated, editingReason)
                        editingPlayer = null
                    }
                ) {
                    Text("Speichern")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingPlayer = null }) { Text("Abbrechen") }
            }
        )
    }
}
