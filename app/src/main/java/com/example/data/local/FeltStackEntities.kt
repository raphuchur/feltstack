package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.model.GameMode
import com.example.domain.model.TableConfig

@Entity(tableName = "table_presets")
data class TablePresetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val defaultMode: String,
    val startStack: Long,
    val smallBlind: Long,
    val bigBlind: Long,
    val ante: Long,
    val chipDenominationsCsv: String,
    val bettingRoundsCsv: String,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toTableConfig(tableNameOverride: String? = null, pin: String = ""): TableConfig {
        val parsedMode = runCatching { GameMode.valueOf(defaultMode) }
            .getOrDefault(GameMode.POKER_ENGINE)
        val denoms = chipDenominationsCsv.split(",")
            .mapNotNull { it.trim().toLongOrNull() }
            .filter { it > 0L }
            .ifEmpty { listOf(5L, 25L, 100L, 500L) }
        val rounds = bettingRoundsCsv.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .ifEmpty { listOf("Pre-Flop", "Flop", "Turn", "River") }

        return TableConfig(
            tableName = tableNameOverride?.takeIf { it.isNotBlank() } ?: name,
            pin = pin,
            defaultMode = parsedMode,
            startStack = startStack,
            smallBlind = smallBlind,
            bigBlind = bigBlind,
            ante = ante,
            chipDenominations = denoms,
            bettingRounds = rounds
        )
    }
}

@Entity(tableName = "session_history")
data class SessionHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val tableName: String,
    val modeLabel: String,
    val handsPlayed: Int,
    val playerCount: Int,
    val totalChipsInPlay: Long,
    val standingsSummary: String,
    val finishedAt: Long = System.currentTimeMillis()
)
