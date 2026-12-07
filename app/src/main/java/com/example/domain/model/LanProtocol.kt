package com.example.domain.model

import com.squareup.moshi.JsonClass

enum class LanMessageType {
    JOIN_REQUEST,
    JOIN_ACCEPTED,
    JOIN_REJECTED,
    FULL_STATE_SYNC,
    POKER_ACTION,
    FREE_ACTION,
    REBUY_REQUEST,
    LEAVE_TABLE,
    HEARTBEAT,
    ERROR
}

@JsonClass(generateAdapter = true)
data class LanMessage(
    val type: LanMessageType,
    val clientId: String = "",
    val playerName: String = "",
    val pin: String = "",
    val pokerAction: PokerActionType? = null,
    val freeAction: FreeActionType? = null,
    val amount: Long = 0L,
    val targetPlayerId: String? = null,
    val assignedPlayerId: String? = null,
    val errorMessage: String? = null,
    val state: GameState? = null
)

@JsonClass(generateAdapter = true)
data class DiscoveredTable(
    val tableId: String,
    val tableName: String,
    val hostIp: String,
    val port: Int,
    val playerCount: Int,
    val mode: GameMode,
    val requiresPin: Boolean,
    val smallBlind: Long,
    val bigBlind: Long,
    val lastSeenAt: Long = System.currentTimeMillis()
)
