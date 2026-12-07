package com.example.domain.model

import com.squareup.moshi.JsonClass

enum class GameMode {
    POKER_ENGINE,
    FREE_TRACKER
}

enum class PlayerStatus {
    ACTIVE,
    FOLDED,
    ALL_IN,
    SITTING_OUT
}

enum class ConnectionState {
    LOCAL,
    CONNECTED,
    RECONNECTING,
    DISCONNECTED
}

enum class TabletViewMode {
    PHONE_STANDARD,
    TABLET_BOARD,
    TABLET_PASS_AND_PLAY
}

enum class PokerActionType {
    FOLD,
    CHECK,
    CALL,
    BET,
    RAISE,
    ALL_IN
}

enum class FreeActionType {
    PUSH_TO_POT,
    PULL_FROM_POT,
    TRANSFER_TO_PLAYER
}

enum class RebuyStatus {
    PENDING,
    APPROVED,
    REJECTED
}

enum class GameEventType {
    HAND_START,
    BET_ACTION,
    ROUND_ADVANCE,
    POT_AWARD,
    REBUY_REQUEST,
    REBUY_APPROVED,
    REBUY_REJECTED,
    STACK_ADJUST,
    MODE_SWITCH,
    PLAYER_JOIN,
    PLAYER_LEAVE,
    UNDO,
    FREE_ACTION,
    BLINDS_UPDATE
}

@JsonClass(generateAdapter = true)
data class TableConfig(
    val tableName: String = "Club-Tisch",
    val pin: String = "",
    val defaultMode: GameMode = GameMode.POKER_ENGINE,
    val startStack: Long = 2_000L,
    val smallBlind: Long = 25L,
    val bigBlind: Long = 50L,
    val ante: Long = 0L,
    val chipDenominations: List<Long> = listOf(5L, 25L, 100L, 500L),
    val bettingRounds: List<String> = listOf("Pre-Flop", "Flop", "Turn", "River")
)

@JsonClass(generateAdapter = true)
data class PlayerState(
    val id: String,
    val name: String,
    val seatIndex: Int,
    val stack: Long,
    val currentRoundBet: Long = 0L,
    val totalHandContribution: Long = 0L,
    val status: PlayerStatus = PlayerStatus.ACTIVE,
    val hasActedThisRound: Boolean = false,
    val totalBuyIn: Long = stack,
    val isHost: Boolean = false,
    val connectionState: ConnectionState = ConnectionState.LOCAL,
    val lastActionLabel: String = ""
) {
    val netProfit: Long
        get() = stack - totalBuyIn
}

@JsonClass(generateAdapter = true)
data class PotSegment(
    val id: String,
    val name: String,
    val amount: Long,
    val eligiblePlayerIds: List<String>
)

@JsonClass(generateAdapter = true)
data class RebuyRequest(
    val id: String,
    val playerId: String,
    val playerName: String,
    val amount: Long,
    val timestamp: Long,
    val status: RebuyStatus = RebuyStatus.PENDING
)

@JsonClass(generateAdapter = true)
data class GameEvent(
    val id: String,
    val timestamp: Long,
    val type: GameEventType,
    val actorName: String,
    val amount: Long = 0L,
    val message: String
)

@JsonClass(generateAdapter = true)
data class GameState(
    val stateVersion: Long = 1L,
    val tableId: String,
    val config: TableConfig,
    val activeMode: GameMode = config.defaultMode,
    val handNumber: Int = 0,
    val roundIndex: Int = 0,
    val dealerSeatIndex: Int = 0,
    val activeSeatIndex: Int = -1,
    val currentHighestBet: Long = 0L,
    val minRaiseIncrement: Long = config.bigBlind.coerceAtLeast(1L),
    val players: List<PlayerState> = emptyList(),
    val pots: List<PotSegment> = emptyList(),
    val freePotAmount: Long = 0L,
    val pendingRebuys: List<RebuyRequest> = emptyList(),
    val eventLog: List<GameEvent> = emptyList(),
    val isHandActive: Boolean = false,
    val awaitingPayout: Boolean = false,
    val lastUpdatedAt: Long = System.currentTimeMillis()
) {
    val totalPotAmount: Long
        get() = when (activeMode) {
            GameMode.POKER_ENGINE -> pots.sumOf { it.amount }
            GameMode.FREE_TRACKER -> freePotAmount
        }

    val currentRoundName: String
        get() = when (activeMode) {
            GameMode.FREE_TRACKER -> "Freier Tisch"
            GameMode.POKER_ENGINE -> {
                if (!isHandActive && !awaitingPayout) "Bereit für Hand"
                else config.bettingRounds.getOrElse(roundIndex) { "Showdown" }
            }
        }

    val activePlayer: PlayerState?
        get() = players.firstOrNull { it.seatIndex == activeSeatIndex }

    val openRebuys: List<RebuyRequest>
        get() = pendingRebuys.filter { it.status == RebuyStatus.PENDING }

    val openRebuyCount: Int
        get() = openRebuys.size
}
