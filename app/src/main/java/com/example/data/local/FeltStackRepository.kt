package com.example.data.local

import android.content.Context
import com.example.domain.model.GameMode
import com.example.domain.model.GameState
import com.example.domain.model.TableConfig
import java.util.UUID
import kotlinx.coroutines.flow.Flow

data class LastSessionTarget(
    val hostIp: String,
    val port: Int,
    val pin: String,
    val playerName: String
)

class DeviceIdentityStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        "feltstack_identity",
        Context.MODE_PRIVATE
    )

    fun getOrCreateClientId(): String {
        val existing = prefs.getString(KEY_CLIENT_ID, null)
        if (!existing.isNullOrBlank()) return existing
        val created = "player_${UUID.randomUUID().toString().take(8)}"
        prefs.edit().putString(KEY_CLIENT_ID, created).apply()
        return created
    }

    fun getSavedPlayerName(): String = prefs.getString(KEY_PLAYER_NAME, "Gastgeber") ?: "Gastgeber"

    fun savePlayerName(name: String) {
        if (name.isNotBlank()) {
            prefs.edit().putString(KEY_PLAYER_NAME, name.trim()).apply()
        }
    }

    fun saveLastJoinedTarget(hostIp: String, port: Int, pin: String, playerName: String) {
        prefs.edit()
            .putString(KEY_LAST_IP, hostIp)
            .putInt(KEY_LAST_PORT, port)
            .putString(KEY_LAST_PIN, pin)
            .putString(KEY_PLAYER_NAME, playerName)
            .apply()
    }

    fun getLastJoinedTarget(): LastSessionTarget? {
        val ip = prefs.getString(KEY_LAST_IP, null)?.takeIf { it.isNotBlank() } ?: return null
        val port = prefs.getInt(KEY_LAST_PORT, 0).takeIf { it > 0 } ?: return null
        val pin = prefs.getString(KEY_LAST_PIN, "") ?: ""
        val name = getSavedPlayerName()
        return LastSessionTarget(ip, port, pin, name)
    }

    fun clearLastJoinedTarget() {
        prefs.edit().remove(KEY_LAST_IP).remove(KEY_LAST_PORT).remove(KEY_LAST_PIN).apply()
    }

    companion object {
        private const val KEY_CLIENT_ID = "client_id"
        private const val KEY_PLAYER_NAME = "player_name"
        private const val KEY_LAST_IP = "last_host_ip"
        private const val KEY_LAST_PORT = "last_host_port"
        private const val KEY_LAST_PIN = "last_host_pin"
    }
}

class FeltStackRepository(
    private val presetDao: TablePresetDao,
    private val historyDao: SessionHistoryDao
) {
    val presets: Flow<List<TablePresetEntity>> = presetDao.observeAll()
    val sessionHistory: Flow<List<SessionHistoryEntity>> = historyDao.observeAll()

    suspend fun seedDefaultPresetsIfEmpty() {
        if (presetDao.count() > 0) return
        val defaults = listOf(
            TablePresetEntity(
                name = "Homegame Hold'em",
                defaultMode = GameMode.POKER_ENGINE.name,
                startStack = 2_000L,
                smallBlind = 25L,
                bigBlind = 50L,
                ante = 0L,
                chipDenominationsCsv = "5,25,100,500",
                bettingRoundsCsv = "Pre-Flop,Flop,Turn,River",
                createdAt = System.currentTimeMillis() - 3_000L
            ),
            TablePresetEntity(
                name = "Deepstack Turnier",
                defaultMode = GameMode.POKER_ENGINE.name,
                startStack = 10_000L,
                smallBlind = 50L,
                bigBlind = 100L,
                ante = 25L,
                chipDenominationsCsv = "25,100,500,1000",
                bettingRoundsCsv = "Pre-Flop,Flop,Turn,River",
                createdAt = System.currentTimeMillis() - 2_000L
            ),
            TablePresetEntity(
                name = "Offene Hausrunde",
                defaultMode = GameMode.FREE_TRACKER.name,
                startStack = 1_000L,
                smallBlind = 10L,
                bigBlind = 20L,
                ante = 0L,
                chipDenominationsCsv = "5,10,25,100",
                bettingRoundsCsv = "Runde 1,Runde 2,Showdown",
                createdAt = System.currentTimeMillis() - 1_000L
            )
        )
        defaults.forEach { presetDao.insert(it) }
    }

    suspend fun savePreset(config: TableConfig) {
        presetDao.insert(
            TablePresetEntity(
                name = config.tableName.trim().ifEmpty { "Eigenes Preset" },
                defaultMode = config.defaultMode.name,
                startStack = config.startStack,
                smallBlind = config.smallBlind,
                bigBlind = config.bigBlind,
                ante = config.ante,
                chipDenominationsCsv = config.chipDenominations.joinToString(","),
                bettingRoundsCsv = config.bettingRounds.joinToString(",")
            )
        )
    }

    suspend fun deletePreset(id: Long) = presetDao.deleteById(id)

    suspend fun archiveSession(state: GameState) {
        if (state.players.isEmpty()) return
        val modeLabel = if (state.activeMode == GameMode.POKER_ENGINE) {
            "Poker-Engine"
        } else {
            "Freier Tracker"
        }
        val standings = state.players
            .sortedByDescending { it.stack }
            .joinToString(" • ") { p ->
                val net = p.netProfit
                val sign = if (net >= 0) "+" else ""
                "${p.name}: ${p.stack} ($sign$net)"
            }
        val totalChips = state.players.sumOf { it.stack } + state.totalPotAmount
        historyDao.insert(
            SessionHistoryEntity(
                tableName = state.config.tableName,
                modeLabel = modeLabel,
                handsPlayed = state.handNumber,
                playerCount = state.players.size,
                totalChipsInPlay = totalChips,
                standingsSummary = standings
            )
        )
    }

    suspend fun deleteHistoryEntry(id: Long) = historyDao.deleteById(id)
}
