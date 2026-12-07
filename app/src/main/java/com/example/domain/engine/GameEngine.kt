package com.example.domain.engine

import com.example.domain.model.ConnectionState
import com.example.domain.model.FreeActionType
import com.example.domain.model.GameEvent
import com.example.domain.model.GameEventType
import com.example.domain.model.GameMode
import com.example.domain.model.GameState
import com.example.domain.model.PlayerState
import com.example.domain.model.PlayerStatus
import com.example.domain.model.PokerActionType
import com.example.domain.model.PotSegment
import com.example.domain.model.RebuyRequest
import com.example.domain.model.RebuyStatus
import com.example.domain.model.TableConfig
import java.util.UUID

/**
 * Pure, immutable state reducer governing both Mode A (Poker Engine with Blinds, Rounds,
 * Dealer Rotation, Side-Pots) and Mode B (Free Chip & Pot Tracker), plus Rebuys and Host controls.
 */
object GameEngine {

    private const val MAX_EVENT_LOG_SIZE = 150

    fun createInitialState(
        tableId: String = UUID.randomUUID().toString(),
        config: TableConfig,
        initialPlayers: List<PlayerState> = emptyList(),
        now: Long = System.currentTimeMillis()
    ): GameState {
        val seated = initialPlayers.mapIndexed { idx, p -> p.copy(seatIndex = idx) }
        return GameState(
            stateVersion = 1L,
            tableId = tableId,
            config = config,
            activeMode = config.defaultMode,
            handNumber = 0,
            roundIndex = 0,
            dealerSeatIndex = seated.firstOrNull()?.seatIndex ?: 0,
            activeSeatIndex = -1,
            currentHighestBet = 0L,
            minRaiseIncrement = config.bigBlind.coerceAtLeast(1L),
            players = seated,
            pots = emptyList(),
            freePotAmount = 0L,
            pendingRebuys = emptyList(),
            eventLog = listOf(
                event(
                    type = GameEventType.MODE_SWITCH,
                    actorName = "Tisch",
                    message = "Tisch \"${config.tableName}\" eröffnet (${modeLabel(config.defaultMode)})",
                    now = now
                )
            ),
            isHandActive = false,
            awaitingPayout = false,
            lastUpdatedAt = now
        )
    }

    fun addPlayer(
        state: GameState,
        id: String = UUID.randomUUID().toString(),
        name: String,
        isHost: Boolean = false,
        connectionState: ConnectionState = ConnectionState.LOCAL,
        customStack: Long? = null,
        now: Long = System.currentTimeMillis()
    ): GameState {
        val existing = state.players.firstOrNull { it.id == id }
        if (existing != null) {
            return updatePlayerConnection(state, id, connectionState, now)
        }

        val usedSeats = state.players.map { it.seatIndex }.toSet()
        var nextSeat = 0
        while (nextSeat in usedSeats) nextSeat++

        val startChips = (customStack ?: state.config.startStack).coerceAtLeast(0L)
        val initialStatus = if (state.isHandActive && state.activeMode == GameMode.POKER_ENGINE) {
            PlayerStatus.SITTING_OUT
        } else {
            PlayerStatus.ACTIVE
        }

        val newPlayer = PlayerState(
            id = id,
            name = name.trim().ifEmpty { "Spieler ${nextSeat + 1}" },
            seatIndex = nextSeat,
            stack = startChips,
            totalBuyIn = startChips,
            status = initialStatus,
            isHost = isHost,
            connectionState = connectionState
        )
        val updatedPlayers = (state.players + newPlayer).sortedBy { it.seatIndex }
        return state.bump(
            now = now,
            players = updatedPlayers,
            newEvent = event(
                type = GameEventType.PLAYER_JOIN,
                actorName = newPlayer.name,
                amount = startChips,
                message = "${newPlayer.name} nimmt Platz (Stack: $startChips)",
                now = now
            )
        )
    }

    fun removePlayer(
        state: GameState,
        playerId: String,
        now: Long = System.currentTimeMillis()
    ): GameState {
        val target = state.players.firstOrNull { it.id == playerId } ?: return state
        val remaining = state.players.filterNot { it.id == playerId }
        val nextActive = if (state.activeSeatIndex == target.seatIndex) {
            findNextActorSeat(remaining, target.seatIndex)
        } else {
            state.activeSeatIndex
        }
        return state.bump(
            now = now,
            players = remaining,
            activeSeatIndex = nextActive,
            newEvent = event(
                type = GameEventType.PLAYER_LEAVE,
                actorName = target.name,
                message = "${target.name} hat den Tisch verlassen",
                now = now
            )
        )
    }

    fun updatePlayerConnection(
        state: GameState,
        playerId: String,
        connectionState: ConnectionState,
        now: Long = System.currentTimeMillis()
    ): GameState {
        if (state.players.none { it.id == playerId }) return state
        val updated = state.players.map { p ->
            if (p.id == playerId) p.copy(connectionState = connectionState) else p
        }
        return state.copy(
            stateVersion = state.stateVersion + 1L,
            players = updated,
            lastUpdatedAt = now
        )
    }

    /**
     * Starts a new Poker hand: rotates Dealer button, posts Antes, Small Blind, and Big Blind
     * (following standard Heads-Up rule when exactly 2 players have chips), computes initial pots,
     * and sets the first player to act pre-flop.
     */
    fun startNewHand(
        state: GameState,
        now: Long = System.currentTimeMillis()
    ): GameState {
        val eligiblePlayers = state.players.filter { it.stack > 0L }.sortedBy { it.seatIndex }
        if (eligiblePlayers.size < 2) return state

        val nextHandNumber = state.handNumber + 1
        val nextDealerSeat = if (state.handNumber == 0) {
            eligiblePlayers.first().seatIndex
        } else {
            nextSeatClockwise(eligiblePlayers.map { it.seatIndex }, state.dealerSeatIndex)
        }

        val seats = eligiblePlayers.map { it.seatIndex }
        val isHeadsUp = seats.size == 2
        val sbSeat = if (isHeadsUp) nextDealerSeat else nextSeatClockwise(seats, nextDealerSeat)
        val bbSeat = nextSeatClockwise(seats, sbSeat)

        val ante = state.config.ante.coerceAtLeast(0L)
        val sb = state.config.smallBlind.coerceAtLeast(0L)
        val bb = state.config.bigBlind.coerceAtLeast(0L)

        val updatedPlayers = state.players.map { player ->
            if (player.stack <= 0L) {
                player.copy(
                    currentRoundBet = 0L,
                    totalHandContribution = 0L,
                    status = PlayerStatus.SITTING_OUT,
                    hasActedThisRound = false,
                    lastActionLabel = "Kein Stack"
                )
            } else {
                var remainingStack = player.stack
                val antePaid = minOf(remainingStack, ante)
                remainingStack -= antePaid

                val blindTarget = when (player.seatIndex) {
                    sbSeat -> sb
                    bbSeat -> bb
                    else -> 0L
                }
                val blindPaid = minOf(remainingStack, blindTarget)
                remainingStack -= blindPaid

                val totalContrib = antePaid + blindPaid
                val newStatus = if (remainingStack == 0L) PlayerStatus.ALL_IN else PlayerStatus.ACTIVE
                val label = when {
                    player.seatIndex == sbSeat && blindPaid > 0L -> "SB $blindPaid"
                    player.seatIndex == bbSeat && blindPaid > 0L -> "BB $blindPaid"
                    antePaid > 0L -> "Ante $antePaid"
                    else -> ""
                }

                player.copy(
                    stack = remainingStack,
                    currentRoundBet = blindPaid,
                    totalHandContribution = totalContrib,
                    status = newStatus,
                    hasActedThisRound = false,
                    lastActionLabel = label
                )
            }
        }

        val highestBet = updatedPlayers.maxOfOrNull { it.currentRoundBet } ?: 0L
        val pots = SidePotCalculator.calculate(updatedPlayers)
        val firstActor = findNextActorSeat(updatedPlayers, bbSeat)
        val canActCount = updatedPlayers.count { it.status == PlayerStatus.ACTIVE }
        val autoPayout = canActCount <= 1

        val dealerName = updatedPlayers.firstOrNull { it.seatIndex == nextDealerSeat }?.name ?: "Dealer"

        return state.bump(
            now = now,
            activeMode = GameMode.POKER_ENGINE,
            handNumber = nextHandNumber,
            roundIndex = 0,
            dealerSeatIndex = nextDealerSeat,
            activeSeatIndex = if (autoPayout) -1 else firstActor,
            currentHighestBet = highestBet,
            minRaiseIncrement = bb.coerceAtLeast(1L),
            players = updatedPlayers,
            pots = pots,
            isHandActive = true,
            awaitingPayout = autoPayout,
            newEvent = event(
                type = GameEventType.HAND_START,
                actorName = dealerName,
                amount = pots.sumOf { it.amount },
                message = "Hand #$nextHandNumber gestartet • Dealer: $dealerName (Blinds $sb/$bb${if (ante > 0) " Ante $ante" else ""})",
                now = now
            )
        )
    }

    /**
     * Applies a Poker betting action (Fold, Check, Call, Bet, Raise, All-in) for [playerId].
     * For [PokerActionType.BET] and [PokerActionType.RAISE], [targetTotalBet] is the player's
     * desired TOTAL bet in the current betting round (e.g., raising from 50 to 150 passes 150).
     */
    fun applyPokerAction(
        state: GameState,
        playerId: String,
        actionType: PokerActionType,
        targetTotalBet: Long = 0L,
        now: Long = System.currentTimeMillis()
    ): GameState {
        if (state.activeMode != GameMode.POKER_ENGINE || !state.isHandActive || state.awaitingPayout) {
            return state
        }
        val actor = state.players.firstOrNull { it.id == playerId } ?: return state
        if (actor.seatIndex != state.activeSeatIndex || actor.status != PlayerStatus.ACTIVE) {
            return state
        }

        val toCall = (state.currentHighestBet - actor.currentRoundBet).coerceAtLeast(0L)
        var newHighestBet = state.currentHighestBet
        var newMinRaise = state.minRaiseIncrement
        var resetOtherActors = false

        var addedChips = 0L
        var newStatus = actor.status
        var actionLabel = ""
        var eventMsg = ""

        when (actionType) {
            PokerActionType.FOLD -> {
                newStatus = PlayerStatus.FOLDED
                actionLabel = "Fold"
                eventMsg = "${actor.name} passt (Fold)"
            }
            PokerActionType.CHECK -> {
                if (toCall > 0L) return state
                actionLabel = "Check"
                eventMsg = "${actor.name} checkt"
            }
            PokerActionType.CALL -> {
                addedChips = minOf(toCall, actor.stack)
                if (actor.stack - addedChips == 0L) {
                    newStatus = PlayerStatus.ALL_IN
                    actionLabel = "All-in (${actor.currentRoundBet + addedChips})"
                    eventMsg = "${actor.name} geht All-in (Call $addedChips)"
                } else {
                    actionLabel = if (addedChips == 0L) "Check" else "Call $addedChips"
                    eventMsg = if (addedChips == 0L) "${actor.name} checkt" else "${actor.name} callt $addedChips"
                }
            }
            PokerActionType.BET, PokerActionType.RAISE -> {
                val maxPossibleTotal = actor.currentRoundBet + actor.stack
                val minValidTotal = if (state.currentHighestBet == 0L) {
                    state.config.bigBlind.coerceAtLeast(1L)
                } else {
                    state.currentHighestBet + state.minRaiseIncrement
                }
                val desiredTotal = targetTotalBet.coerceAtMost(maxPossibleTotal)
                val finalTotal = if (desiredTotal < maxPossibleTotal) {
                    desiredTotal.coerceAtLeast(minValidTotal).coerceAtMost(maxPossibleTotal)
                } else {
                    maxPossibleTotal
                }
                addedChips = (finalTotal - actor.currentRoundBet).coerceAtLeast(0L)
                if (addedChips <= 0L && toCall > 0L) return state

                val resultingBet = actor.currentRoundBet + addedChips
                if (resultingBet > newHighestBet) {
                    val raiseDiff = resultingBet - newHighestBet
                    if (raiseDiff >= newMinRaise || newHighestBet == 0L) {
                        newMinRaise = raiseDiff.coerceAtLeast(state.config.bigBlind.coerceAtLeast(1L))
                    }
                    newHighestBet = resultingBet
                    resetOtherActors = true
                }

                if (actor.stack - addedChips == 0L) {
                    newStatus = PlayerStatus.ALL_IN
                    actionLabel = "All-in ($resultingBet)"
                    eventMsg = "${actor.name} geht All-in auf $resultingBet"
                } else {
                    val verb = if (state.currentHighestBet == 0L) "Bet" else "Raise"
                    actionLabel = "$verb $resultingBet"
                    eventMsg = "${actor.name}: $verb auf $resultingBet"
                }
            }
            PokerActionType.ALL_IN -> {
                addedChips = actor.stack
                val resultingBet = actor.currentRoundBet + addedChips
                if (resultingBet > newHighestBet) {
                    val raiseDiff = resultingBet - newHighestBet
                    if (raiseDiff >= newMinRaise || newHighestBet == 0L) {
                        newMinRaise = raiseDiff.coerceAtLeast(state.config.bigBlind.coerceAtLeast(1L))
                    }
                    newHighestBet = resultingBet
                    resetOtherActors = true
                }
                newStatus = PlayerStatus.ALL_IN
                actionLabel = "All-in ($resultingBet)"
                eventMsg = "${actor.name} geht All-in ($resultingBet)"
            }
        }

        val updatedPlayers = state.players.map { p ->
            when {
                p.id == actor.id -> p.copy(
                    stack = p.stack - addedChips,
                    currentRoundBet = p.currentRoundBet + addedChips,
                    totalHandContribution = p.totalHandContribution + addedChips,
                    status = newStatus,
                    hasActedThisRound = true,
                    lastActionLabel = actionLabel
                )
                resetOtherActors && p.status == PlayerStatus.ACTIVE -> p.copy(hasActedThisRound = false)
                else -> p
            }
        }

        val updatedPots = SidePotCalculator.calculate(updatedPlayers)
        val contenders = updatedPlayers.filter {
            it.status == PlayerStatus.ACTIVE || it.status == PlayerStatus.ALL_IN
        }
        val events = mutableListOf(
            event(
                type = GameEventType.BET_ACTION,
                actorName = actor.name,
                amount = addedChips,
                message = eventMsg,
                now = now
            )
        )

        // Case 1: Only 1 contender left (everyone else folded) -> ready to award immediately
        if (contenders.size <= 1) {
            return state.bump(
                now = now,
                players = updatedPlayers,
                pots = updatedPots,
                currentHighestBet = newHighestBet,
                minRaiseIncrement = newMinRaise,
                activeSeatIndex = -1,
                awaitingPayout = true,
                newEvents = events
            )
        }

        // Check if current betting round is finished
        val activePlayers = updatedPlayers.filter { it.status == PlayerStatus.ACTIVE }
        val roundComplete = activePlayers.all {
            it.hasActedThisRound && it.currentRoundBet == newHighestBet
        }

        if (!roundComplete) {
            val nextActor = findNextActorSeat(updatedPlayers, actor.seatIndex)
            return state.bump(
                now = now,
                players = updatedPlayers,
                pots = updatedPots,
                currentHighestBet = newHighestBet,
                minRaiseIncrement = newMinRaise,
                activeSeatIndex = nextActor,
                newEvents = events
            )
        }

        // Betting round finished! Check if another betting round is possible.
        val nextRoundIndex = state.roundIndex + 1
        val hasMoreRounds = nextRoundIndex < state.config.bettingRounds.size
        val canContinueBetting = activePlayers.size >= 2

        return if (hasMoreRounds && canContinueBetting) {
            val nextRoundName = state.config.bettingRounds[nextRoundIndex]
            val resetForRound = updatedPlayers.map { p ->
                p.copy(
                    currentRoundBet = 0L,
                    hasActedThisRound = false,
                    lastActionLabel = if (p.status == PlayerStatus.ACTIVE) "" else p.lastActionLabel
                )
            }
            val firstPostFlopActor = findNextActorSeat(resetForRound, state.dealerSeatIndex)
            events.add(
                event(
                    type = GameEventType.ROUND_ADVANCE,
                    actorName = "Tisch",
                    amount = updatedPots.sumOf { it.amount },
                    message = "Runde: $nextRoundName (Pot: ${updatedPots.sumOf { it.amount }})",
                    now = now + 1L
                )
            )
            state.bump(
                now = now,
                roundIndex = nextRoundIndex,
                activeSeatIndex = firstPostFlopActor,
                currentHighestBet = 0L,
                minRaiseIncrement = state.config.bigBlind.coerceAtLeast(1L),
                players = resetForRound,
                pots = updatedPots,
                awaitingPayout = false,
                newEvents = events
            )
        } else {
            val clearedRoundBets = updatedPlayers.map { it.copy(currentRoundBet = 0L, hasActedThisRound = false) }
            events.add(
                event(
                    type = GameEventType.ROUND_ADVANCE,
                    actorName = "Tisch",
                    amount = updatedPots.sumOf { it.amount },
                    message = "Showdown – bereit zur Pot-Auszahlung (${updatedPots.sumOf { it.amount }})",
                    now = now + 1L
                )
            )
            state.bump(
                now = now,
                roundIndex = state.config.bettingRounds.lastIndex.coerceAtLeast(0),
                activeSeatIndex = -1,
                currentHighestBet = 0L,
                players = clearedRoundBets,
                pots = updatedPots,
                awaitingPayout = true,
                newEvents = events
            )
        }
    }

    /**
     * Allows the Host to manually step to the next betting round or showdown.
     */
    fun advanceRoundManually(
        state: GameState,
        now: Long = System.currentTimeMillis()
    ): GameState {
        if (state.activeMode != GameMode.POKER_ENGINE || !state.isHandActive) return state
        val nextRoundIndex = state.roundIndex + 1
        val updatedPots = SidePotCalculator.calculate(state.players)
        val cleared = state.players.map {
            it.copy(
                currentRoundBet = 0L,
                hasActedThisRound = false,
                lastActionLabel = if (it.status == PlayerStatus.ACTIVE) "" else it.lastActionLabel
            )
        }
        return if (nextRoundIndex < state.config.bettingRounds.size) {
            val roundName = state.config.bettingRounds[nextRoundIndex]
            state.bump(
                now = now,
                roundIndex = nextRoundIndex,
                activeSeatIndex = findNextActorSeat(cleared, state.dealerSeatIndex),
                currentHighestBet = 0L,
                minRaiseIncrement = state.config.bigBlind.coerceAtLeast(1L),
                players = cleared,
                pots = updatedPots,
                awaitingPayout = false,
                newEvent = event(
                    type = GameEventType.ROUND_ADVANCE,
                    actorName = "Host",
                    message = "Host wechselt zu $roundName",
                    now = now
                )
            )
        } else {
            state.bump(
                now = now,
                activeSeatIndex = -1,
                currentHighestBet = 0L,
                players = cleared,
                pots = updatedPots,
                awaitingPayout = true,
                newEvent = event(
                    type = GameEventType.ROUND_ADVANCE,
                    actorName = "Host",
                    message = "Showdown – Pot bereit zur Auszahlung",
                    now = now
                )
            )
        }
    }

    /**
     * Pays out a specific [PotSegment] (or the central free pot when in FREE_TRACKER mode)
     * to one or more [winnerIds] (supporting split pots with odd-chip remainder rules).
     */
    fun awardPot(
        state: GameState,
        potId: String,
        winnerIds: List<String>,
        now: Long = System.currentTimeMillis()
    ): GameState {
        if (winnerIds.isEmpty()) return state

        if (state.activeMode == GameMode.FREE_TRACKER) {
            if (state.freePotAmount <= 0L) return state
            val payouts = SidePotCalculator.calculateSplitPayout(
                potAmount = state.freePotAmount,
                winnerIds = winnerIds,
                players = state.players,
                dealerSeatIndex = state.dealerSeatIndex
            )
            val updatedPlayers = state.players.map { p ->
                val won = payouts[p.id] ?: 0L
                if (won > 0L) p.copy(stack = p.stack + won, lastActionLabel = "+$won") else p
            }
            val winnerNames = winnerIds.mapNotNull { id -> state.players.firstOrNull { it.id == id }?.name }
            return state.bump(
                now = now,
                players = updatedPlayers,
                freePotAmount = 0L,
                newEvent = event(
                    type = GameEventType.POT_AWARD,
                    actorName = winnerNames.joinToString(", "),
                    amount = state.freePotAmount,
                    message = "Pot (${state.freePotAmount}) ausgezahlt an ${winnerNames.joinToString(" & ")}",
                    now = now
                )
            )
        }

        val targetPot = state.pots.firstOrNull { it.id == potId } ?: return state
        val validWinners = winnerIds.filter { id ->
            targetPot.eligiblePlayerIds.isEmpty() || id in targetPot.eligiblePlayerIds
        }.ifEmpty { winnerIds }

        val payouts = SidePotCalculator.calculateSplitPayout(
            potAmount = targetPot.amount,
            winnerIds = validWinners,
            players = state.players,
            dealerSeatIndex = state.dealerSeatIndex
        )

        val remainingPots = state.pots.filterNot { it.id == potId }
        val handFinished = remainingPots.isEmpty()

        val updatedPlayers = state.players.map { p ->
            val won = payouts[p.id] ?: 0L
            val newStack = p.stack + won
            if (handFinished) {
                p.copy(
                    stack = newStack,
                    currentRoundBet = 0L,
                    totalHandContribution = 0L,
                    hasActedThisRound = false,
                    status = if (newStack > 0L) PlayerStatus.ACTIVE else PlayerStatus.SITTING_OUT,
                    lastActionLabel = if (won > 0L) "Gewinnt +$won" else ""
                )
            } else {
                p.copy(
                    stack = newStack,
                    lastActionLabel = if (won > 0L) "+$won (${targetPot.name})" else p.lastActionLabel
                )
            }
        }

        val winnerNames = validWinners.mapNotNull { id -> state.players.firstOrNull { it.id == id }?.name }
        val splitSuffix = if (validWinners.size > 1) " (Split)" else ""

        return state.bump(
            now = now,
            players = updatedPlayers,
            pots = remainingPots,
            isHandActive = !handFinished,
            awaitingPayout = !handFinished && state.awaitingPayout,
            activeSeatIndex = if (handFinished) -1 else state.activeSeatIndex,
            currentHighestBet = if (handFinished) 0L else state.currentHighestBet,
            newEvent = event(
                type = GameEventType.POT_AWARD,
                actorName = winnerNames.joinToString(", "),
                amount = targetPot.amount,
                message = "${targetPot.name} (${targetPot.amount}) an ${winnerNames.joinToString(" & ")}$splitSuffix",
                now = now
            )
        )
    }

    /**
     * Mode B (Free Chip & Pot Tracker): Push chips into pot, pull back from pot,
     * or transfer directly to another player without rigid round enforcement.
     */
    fun applyFreeAction(
        state: GameState,
        playerId: String,
        actionType: FreeActionType,
        amount: Long,
        targetPlayerId: String? = null,
        now: Long = System.currentTimeMillis()
    ): GameState {
        if (state.activeMode != GameMode.FREE_TRACKER || amount <= 0L) return state
        val actor = state.players.firstOrNull { it.id == playerId } ?: return state

        return when (actionType) {
            FreeActionType.PUSH_TO_POT -> {
                val moved = minOf(amount, actor.stack)
                if (moved <= 0L) return state
                val updatedPlayers = state.players.map { p ->
                    if (p.id == actor.id) p.copy(
                        stack = p.stack - moved,
                        lastActionLabel = "In Pot -$moved"
                    ) else p
                }
                state.bump(
                    now = now,
                    players = updatedPlayers,
                    freePotAmount = state.freePotAmount + moved,
                    newEvent = event(
                        type = GameEventType.FREE_ACTION,
                        actorName = actor.name,
                        amount = moved,
                        message = "${actor.name} schiebt $moved in den Pot",
                        now = now
                    )
                )
            }
            FreeActionType.PULL_FROM_POT -> {
                val moved = minOf(amount, state.freePotAmount)
                if (moved <= 0L) return state
                val updatedPlayers = state.players.map { p ->
                    if (p.id == actor.id) p.copy(
                        stack = p.stack + moved,
                        lastActionLabel = "Zurück +$moved"
                    ) else p
                }
                state.bump(
                    now = now,
                    players = updatedPlayers,
                    freePotAmount = state.freePotAmount - moved,
                    newEvent = event(
                        type = GameEventType.FREE_ACTION,
                        actorName = actor.name,
                        amount = moved,
                        message = "${actor.name} zieht $moved aus dem Pot zurück",
                        now = now
                    )
                )
            }
            FreeActionType.TRANSFER_TO_PLAYER -> {
                val target = state.players.firstOrNull { it.id == targetPlayerId && it.id != actor.id }
                    ?: return state
                val moved = minOf(amount, actor.stack)
                if (moved <= 0L) return state
                val updatedPlayers = state.players.map { p ->
                    when (p.id) {
                        actor.id -> p.copy(stack = p.stack - moved, lastActionLabel = "→ ${target.name} -$moved")
                        target.id -> p.copy(stack = p.stack + moved, lastActionLabel = "← ${actor.name} +$moved")
                        else -> p
                    }
                }
                state.bump(
                    now = now,
                    players = updatedPlayers,
                    newEvent = event(
                        type = GameEventType.FREE_ACTION,
                        actorName = actor.name,
                        amount = moved,
                        message = "${actor.name} sendet $moved an ${target.name}",
                        now = now
                    )
                )
            }
        }
    }

    fun requestRebuy(
        state: GameState,
        playerId: String,
        amount: Long,
        now: Long = System.currentTimeMillis()
    ): GameState {
        if (amount <= 0L) return state
        val player = state.players.firstOrNull { it.id == playerId } ?: return state
        val req = RebuyRequest(
            id = UUID.randomUUID().toString(),
            playerId = player.id,
            playerName = player.name,
            amount = amount,
            timestamp = now,
            status = RebuyStatus.PENDING
        )
        return state.bump(
            now = now,
            pendingRebuys = state.pendingRebuys + req,
            newEvent = event(
                type = GameEventType.REBUY_REQUEST,
                actorName = player.name,
                amount = amount,
                message = "${player.name} fragt Rebuy über $amount an",
                now = now
            )
        )
    }

    fun resolveRebuy(
        state: GameState,
        requestId: String,
        approve: Boolean,
        now: Long = System.currentTimeMillis()
    ): GameState {
        val request = state.pendingRebuys.firstOrNull {
            it.id == requestId && it.status == RebuyStatus.PENDING
        } ?: return state

        val updatedRebuys = state.pendingRebuys.map { r ->
            if (r.id == requestId) {
                r.copy(status = if (approve) RebuyStatus.APPROVED else RebuyStatus.REJECTED)
            } else r
        }

        val updatedPlayers = if (approve) {
            state.players.map { p ->
                if (p.id == request.playerId) {
                    val revivedStatus = if (!state.isHandActive && p.status == PlayerStatus.SITTING_OUT) {
                        PlayerStatus.ACTIVE
                    } else {
                        p.status
                    }
                    p.copy(
                        stack = p.stack + request.amount,
                        totalBuyIn = p.totalBuyIn + request.amount,
                        status = revivedStatus,
                        lastActionLabel = "Rebuy +${request.amount}"
                    )
                } else p
            }
        } else {
            state.players
        }

        return state.bump(
            now = now,
            players = updatedPlayers,
            pendingRebuys = updatedRebuys,
            newEvent = event(
                type = if (approve) GameEventType.REBUY_APPROVED else GameEventType.REBUY_REJECTED,
                actorName = request.playerName,
                amount = request.amount,
                message = if (approve) {
                    "Rebuy +${request.amount} für ${request.playerName} bestätigt"
                } else {
                    "Rebuy (${request.amount}) für ${request.playerName} abgelehnt"
                },
                now = now
            )
        )
    }

    fun adjustPlayerStack(
        state: GameState,
        playerId: String,
        newStack: Long,
        reason: String = "Host-Korrektur",
        now: Long = System.currentTimeMillis()
    ): GameState {
        val clamped = newStack.coerceAtLeast(0L)
        val player = state.players.firstOrNull { it.id == playerId } ?: return state
        val delta = clamped - player.stack
        val updatedPlayers = state.players.map { p ->
            if (p.id == playerId) {
                val status = if (!state.isHandActive && clamped > 0L && p.status == PlayerStatus.SITTING_OUT) {
                    PlayerStatus.ACTIVE
                } else p.status
                p.copy(
                    stack = clamped,
                    status = status,
                    lastActionLabel = "Korrektur (${if (delta >= 0) "+$delta" else "$delta"})"
                )
            } else p
        }
        return state.bump(
            now = now,
            players = updatedPlayers,
            newEvent = event(
                type = GameEventType.STACK_ADJUST,
                actorName = player.name,
                amount = delta,
                message = "Stack von ${player.name}: ${player.stack} → $clamped ($reason)",
                now = now
            )
        )
    }

    /**
     * Seamlessly switches between Mode A (Poker Engine) and Mode B (Free Tracker) at runtime
     * without losing any player stacks or chips currently in the pot.
     */
    fun switchGameMode(
        state: GameState,
        newMode: GameMode,
        now: Long = System.currentTimeMillis()
    ): GameState {
        if (state.activeMode == newMode) return state

        return when (newMode) {
            GameMode.FREE_TRACKER -> {
                val carriedPot = state.pots.sumOf { it.amount } + state.freePotAmount
                val cleanedPlayers = state.players.map { p ->
                    p.copy(
                        currentRoundBet = 0L,
                        totalHandContribution = 0L,
                        hasActedThisRound = false,
                        status = if (p.stack > 0L) PlayerStatus.ACTIVE else PlayerStatus.SITTING_OUT,
                        lastActionLabel = ""
                    )
                }
                state.bump(
                    now = now,
                    activeMode = GameMode.FREE_TRACKER,
                    players = cleanedPlayers,
                    pots = emptyList(),
                    freePotAmount = carriedPot,
                    isHandActive = false,
                    awaitingPayout = false,
                    activeSeatIndex = -1,
                    currentHighestBet = 0L,
                    newEvent = event(
                        type = GameEventType.MODE_SWITCH,
                        actorName = "Host",
                        amount = carriedPot,
                        message = "Modus gewechselt zu Freier Chip-Tracker${if (carriedPot > 0) " (Pot $carriedPot übernommen)" else ""}",
                        now = now
                    )
                )
            }
            GameMode.POKER_ENGINE -> {
                val carriedPot = state.freePotAmount
                val carriedSegments = if (carriedPot > 0L) {
                    listOf(
                        PotSegment(
                            id = "main_pot",
                            name = "Hauptpot",
                            amount = carriedPot,
                            eligiblePlayerIds = state.players.map { it.id }
                        )
                    )
                } else emptyList()
                val cleanedPlayers = state.players.map { p ->
                    p.copy(
                        currentRoundBet = 0L,
                        totalHandContribution = 0L,
                        hasActedThisRound = false,
                        status = if (p.stack > 0L) PlayerStatus.ACTIVE else PlayerStatus.SITTING_OUT,
                        lastActionLabel = ""
                    )
                }
                state.bump(
                    now = now,
                    activeMode = GameMode.POKER_ENGINE,
                    players = cleanedPlayers,
                    pots = carriedSegments,
                    freePotAmount = 0L,
                    isHandActive = false,
                    awaitingPayout = carriedPot > 0L,
                    activeSeatIndex = -1,
                    currentHighestBet = 0L,
                    newEvent = event(
                        type = GameEventType.MODE_SWITCH,
                        actorName = "Host",
                        amount = carriedPot,
                        message = "Modus gewechselt zu Poker-Engine",
                        now = now
                    )
                )
            }
        }
    }

    fun updateBlinds(
        state: GameState,
        smallBlind: Long,
        bigBlind: Long,
        ante: Long,
        now: Long = System.currentTimeMillis()
    ): GameState {
        val sb = smallBlind.coerceAtLeast(0L)
        val bb = bigBlind.coerceAtLeast(sb)
        val ant = ante.coerceAtLeast(0L)
        val newConfig = state.config.copy(smallBlind = sb, bigBlind = bb, ante = ant)
        return state.bump(
            now = now,
            config = newConfig,
            newEvent = event(
                type = GameEventType.BLINDS_UPDATE,
                actorName = "Host",
                message = "Blinds aktualisiert auf $sb / $bb${if (ant > 0) " (Ante $ant)" else ""}",
                now = now
            )
        )
    }

    private fun nextSeatClockwise(sortedSeats: List<Int>, fromSeat: Int): Int {
        if (sortedSeats.isEmpty()) return -1
        return sortedSeats.firstOrNull { it > fromSeat } ?: sortedSeats.first()
    }

    private fun findNextActorSeat(players: List<PlayerState>, afterSeat: Int): Int {
        val activeSeats = players
            .filter { it.status == PlayerStatus.ACTIVE }
            .map { it.seatIndex }
            .sorted()
        return nextSeatClockwise(activeSeats, afterSeat)
    }

    private fun modeLabel(mode: GameMode): String = when (mode) {
        GameMode.POKER_ENGINE -> "Poker-Engine"
        GameMode.FREE_TRACKER -> "Freier Tracker"
    }

    private fun event(
        type: GameEventType,
        actorName: String,
        amount: Long = 0L,
        message: String,
        now: Long
    ): GameEvent = GameEvent(
        id = UUID.randomUUID().toString(),
        timestamp = now,
        type = type,
        actorName = actorName,
        amount = amount,
        message = message
    )

    private fun GameState.bump(
        now: Long,
        config: TableConfig = this.config,
        activeMode: GameMode = this.activeMode,
        handNumber: Int = this.handNumber,
        roundIndex: Int = this.roundIndex,
        dealerSeatIndex: Int = this.dealerSeatIndex,
        activeSeatIndex: Int = this.activeSeatIndex,
        currentHighestBet: Long = this.currentHighestBet,
        minRaiseIncrement: Long = this.minRaiseIncrement,
        players: List<PlayerState> = this.players,
        pots: List<PotSegment> = this.pots,
        freePotAmount: Long = this.freePotAmount,
        pendingRebuys: List<RebuyRequest> = this.pendingRebuys,
        isHandActive: Boolean = this.isHandActive,
        awaitingPayout: Boolean = this.awaitingPayout,
        newEvent: GameEvent? = null,
        newEvents: List<GameEvent> = emptyList()
    ): GameState {
        val appended = buildList {
            if (newEvent != null) add(newEvent)
            addAll(newEvents)
        }
        val combinedLog = (appended.reversed() + this.eventLog).take(MAX_EVENT_LOG_SIZE)
        return copy(
            stateVersion = this.stateVersion + 1L,
            config = config,
            activeMode = activeMode,
            handNumber = handNumber,
            roundIndex = roundIndex,
            dealerSeatIndex = dealerSeatIndex,
            activeSeatIndex = activeSeatIndex,
            currentHighestBet = currentHighestBet,
            minRaiseIncrement = minRaiseIncrement,
            players = players,
            pots = pots,
            freePotAmount = freePotAmount,
            pendingRebuys = pendingRebuys,
            eventLog = combinedLog,
            isHandActive = isHandActive,
            awaitingPayout = awaitingPayout,
            lastUpdatedAt = now
        )
    }
}
