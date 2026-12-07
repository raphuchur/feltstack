package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.DeviceIdentityStore
import com.example.data.local.FeltStackDatabase
import com.example.data.local.FeltStackRepository
import com.example.data.local.LastSessionTarget
import com.example.data.local.SessionHistoryEntity
import com.example.data.local.TablePresetEntity
import com.example.domain.engine.GameEngine
import com.example.domain.model.ConnectionState
import com.example.domain.model.DiscoveredTable
import com.example.domain.model.FreeActionType
import com.example.domain.model.GameMode
import com.example.domain.model.GameState
import com.example.domain.model.LanMessage
import com.example.domain.model.LanMessageType
import com.example.domain.model.PokerActionType
import com.example.domain.model.TableConfig
import com.example.domain.model.TabletViewMode
import com.example.network.HostServerListener
import com.example.network.HostTcpServer
import com.example.network.LanClientListener
import com.example.network.LanTableClient
import com.example.network.NetworkUtils
import com.example.network.TableDiscoveryService
import java.util.ArrayDeque
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class SessionRole {
    NONE,
    HOST_LAN,
    CLIENT_LAN,
    SINGLE_TABLET
}

data class TableSessionUiState(
    val role: SessionRole = SessionRole.NONE,
    val viewMode: TabletViewMode = TabletViewMode.PHONE_STANDARD,
    val gameState: GameState? = null,
    val localPlayerId: String = "",
    val savedPlayerName: String = "Gastgeber",
    val selectedPassAndPlayPlayerId: String? = null,
    val hostIpAddress: String = "127.0.0.1",
    val hostPort: Int = NetworkUtils.DEFAULT_TCP_PORT,
    val connectionState: ConnectionState = ConnectionState.LOCAL,
    val connectionStatusText: String = "Offline bereit",
    val canUndo: Boolean = false,
    val lastJoinedTarget: LastSessionTarget? = null,
    val bannerMessage: String? = null
) {
    val isHost: Boolean
        get() = role == SessionRole.HOST_LAN || role == SessionRole.SINGLE_TABLET

    val effectiveControlledPlayerId: String?
        get() = when {
            viewMode == TabletViewMode.TABLET_PASS_AND_PLAY -> {
                val gs = gameState
                if (gs != null && gs.activeMode == GameMode.POKER_ENGINE && gs.activePlayer != null) {
                    gs.activePlayer?.id
                } else {
                    selectedPassAndPlayPlayerId ?: gs?.players?.firstOrNull()?.id
                }
            }
            role == SessionRole.SINGLE_TABLET -> {
                val gs = gameState
                if (gs != null && gs.activeMode == GameMode.POKER_ENGINE && gs.activePlayer != null) {
                    gs.activePlayer?.id
                } else {
                    selectedPassAndPlayPlayerId ?: gs?.players?.firstOrNull()?.id
                }
            }
            else -> localPlayerId
        }
}

class TableSessionViewModel(application: Application) : AndroidViewModel(application) {

    private val database = FeltStackDatabase.getInstance(application)
    private val repository = FeltStackRepository(
        presetDao = database.tablePresetDao(),
        historyDao = database.sessionHistoryDao()
    )
    private val identityStore = DeviceIdentityStore(application)
    private val discoveryService = TableDiscoveryService(application, viewModelScope)

    private val undoStack = ArrayDeque<GameState>()
    private val maxUndoDepth = 25

    private val _uiState = MutableStateFlow(
        TableSessionUiState(
            localPlayerId = identityStore.getOrCreateClientId(),
            savedPlayerName = identityStore.getSavedPlayerName(),
            hostIpAddress = NetworkUtils.getLocalIpAddress(),
            lastJoinedTarget = identityStore.getLastJoinedTarget()
        )
    )
    val uiState: StateFlow<TableSessionUiState> = _uiState.asStateFlow()

    val presets: StateFlow<List<TablePresetEntity>> = repository.presets.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptyList()
    )

    val sessionHistory: StateFlow<List<SessionHistoryEntity>> = repository.sessionHistory.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptyList()
    )

    val discoveredTables: StateFlow<List<DiscoveredTable>> = discoveryService.discoveredTables

    private val hostServer = HostTcpServer(
        scope = viewModelScope,
        listener = object : HostServerListener {
            override fun getCurrentState(): GameState? = _uiState.value.gameState

            override fun onClientJoinRequested(
                clientId: String,
                playerName: String,
                pin: String
            ): Result<GameState> {
                val current = _uiState.value.gameState
                    ?: return Result.failure(IllegalStateException("Kein aktiver Tisch"))
                if (current.config.pin.isNotBlank() && current.config.pin != pin.trim()) {
                    return Result.failure(IllegalArgumentException("Ungültiger Tisch-PIN"))
                }
                val isReconnecting = current.players.any { it.id == clientId }
                val updated = if (isReconnecting) {
                    GameEngine.updatePlayerConnection(current, clientId, ConnectionState.CONNECTED)
                } else {
                    GameEngine.addPlayer(
                        state = current,
                        id = clientId,
                        name = playerName,
                        isHost = false,
                        connectionState = ConnectionState.CONNECTED
                    )
                }
                commitHostState(updated, pushUndo = !isReconnecting)
                showMessage(
                    if (isReconnecting) "$playerName wieder verbunden"
                    else "$playerName ist beigetreten"
                )
                return Result.success(updated)
            }

            override fun onClientActionReceived(message: LanMessage) {
                val current = _uiState.value.gameState ?: return
                val updated = when (message.type) {
                    LanMessageType.POKER_ACTION -> {
                        val action = message.pokerAction ?: return
                        GameEngine.applyPokerAction(
                            state = current,
                            playerId = message.clientId,
                            actionType = action,
                            targetTotalBet = message.amount
                        )
                    }
                    LanMessageType.FREE_ACTION -> {
                        val action = message.freeAction ?: return
                        GameEngine.applyFreeAction(
                            state = current,
                            playerId = message.clientId,
                            actionType = action,
                            amount = message.amount,
                            targetPlayerId = message.targetPlayerId
                        )
                    }
                    LanMessageType.REBUY_REQUEST -> {
                        showMessage("Neue Rebuy-Anfrage eingegangen")
                        GameEngine.requestRebuy(
                            state = current,
                            playerId = message.clientId,
                            amount = message.amount
                        )
                    }
                    LanMessageType.LEAVE_TABLE -> {
                        GameEngine.updatePlayerConnection(
                            state = current,
                            playerId = message.clientId,
                            connectionState = ConnectionState.DISCONNECTED
                        )
                    }
                    else -> current
                }
                if (updated !== current && updated.stateVersion != current.stateVersion) {
                    commitHostState(updated, pushUndo = message.type != LanMessageType.LEAVE_TABLE)
                }
            }

            override fun onClientDisconnected(clientId: String) {
                val current = _uiState.value.gameState ?: return
                val updated = GameEngine.updatePlayerConnection(
                    state = current,
                    playerId = clientId,
                    connectionState = ConnectionState.RECONNECTING
                )
                commitHostState(updated, pushUndo = false)
            }
        }
    )

    private val lanClient = LanTableClient(
        scope = viewModelScope,
        listener = object : LanClientListener {
            override fun onConnectionStateChanged(state: ConnectionState, statusDetail: String) {
                _uiState.update {
                    it.copy(
                        connectionState = state,
                        connectionStatusText = statusDetail
                    )
                }
            }

            override fun onStateSynced(state: GameState) {
                _uiState.update {
                    it.copy(
                        gameState = state,
                        connectionState = ConnectionState.CONNECTED
                    )
                }
            }

            override fun onJoinRejected(reason: String) {
                _uiState.update {
                    it.copy(
                        connectionState = ConnectionState.DISCONNECTED,
                        connectionStatusText = reason,
                        bannerMessage = reason
                    )
                }
            }
        }
    )

    init {
        viewModelScope.launch {
            repository.seedDefaultPresetsIfEmpty()
        }
    }

    fun startLanDiscovery() {
        discoveryService.startScanning()
    }

    fun stopLanDiscovery() {
        discoveryService.stopScanning()
    }

    fun createLanHostedTable(
        config: TableConfig,
        hostName: String,
        hostParticipates: Boolean,
        initialViewMode: TabletViewMode,
        saveAsPreset: Boolean
    ) {
        stopAllNetworking()
        undoStack.clear()

        val cleanHostName = hostName.trim().ifEmpty { "Gastgeber" }
        identityStore.savePlayerName(cleanHostName)

        var state = GameEngine.createInitialState(config = config)
        if (hostParticipates) {
            state = GameEngine.addPlayer(
                state = state,
                id = _uiState.value.localPlayerId,
                name = cleanHostName,
                isHost = true,
                connectionState = ConnectionState.LOCAL
            )
        }

        val port = hostServer.start(NetworkUtils.DEFAULT_TCP_PORT)
        val ip = NetworkUtils.getLocalIpAddress()

        _uiState.update {
            it.copy(
                role = SessionRole.HOST_LAN,
                viewMode = initialViewMode,
                gameState = state,
                savedPlayerName = cleanHostName,
                hostIpAddress = ip,
                hostPort = port,
                connectionState = ConnectionState.CONNECTED,
                connectionStatusText = "Host aktiv: $ip:$port",
                canUndo = false,
                bannerMessage = "Tisch \"${config.tableName}\" im LAN eröffnet"
            )
        }

        discoveryService.startAdvertising {
            val gs = _uiState.value.gameState ?: return@startAdvertising null
            DiscoveredTable(
                tableId = gs.tableId,
                tableName = gs.config.tableName,
                hostIp = _uiState.value.hostIpAddress,
                port = _uiState.value.hostPort,
                playerCount = gs.players.size,
                mode = gs.activeMode,
                requiresPin = gs.config.pin.isNotBlank(),
                smallBlind = gs.config.smallBlind,
                bigBlind = gs.config.bigBlind
            )
        }

        if (saveAsPreset) {
            viewModelScope.launch { repository.savePreset(config) }
        }
    }

    fun createSingleTabletSession(
        config: TableConfig,
        playerNames: List<String>,
        saveAsPreset: Boolean
    ) {
        stopAllNetworking()
        undoStack.clear()

        var state = GameEngine.createInitialState(config = config)
        val validNames = playerNames
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .ifEmpty { listOf("Spieler 1", "Spieler 2", "Spieler 3", "Spieler 4") }

        validNames.forEachIndexed { index, name ->
            state = GameEngine.addPlayer(
                state = state,
                id = "seat_${index + 1}",
                name = name,
                isHost = index == 0,
                connectionState = ConnectionState.LOCAL
            )
        }

        if (config.defaultMode == GameMode.POKER_ENGINE && state.players.size >= 2) {
            state = GameEngine.startNewHand(state)
        }

        _uiState.update {
            it.copy(
                role = SessionRole.SINGLE_TABLET,
                viewMode = TabletViewMode.TABLET_PASS_AND_PLAY,
                gameState = state,
                selectedPassAndPlayPlayerId = state.activePlayer?.id ?: state.players.firstOrNull()?.id,
                connectionState = ConnectionState.LOCAL,
                connectionStatusText = "Single-Tablet • Pass-and-Play",
                canUndo = false,
                bannerMessage = "Pass-and-Play mit ${validNames.size} Spielern gestartet"
            )
        }

        if (saveAsPreset) {
            viewModelScope.launch { repository.savePreset(config) }
        }
    }

    fun joinLanTable(
        hostIp: String,
        port: Int,
        pin: String,
        playerName: String,
        viewMode: TabletViewMode = TabletViewMode.PHONE_STANDARD
    ) {
        stopAllNetworking()
        undoStack.clear()

        val cleanName = playerName.trim().ifEmpty { "Spieler" }
        val cleanIp = hostIp.trim()
        identityStore.savePlayerName(cleanName)
        identityStore.saveLastJoinedTarget(cleanIp, port, pin.trim(), cleanName)

        _uiState.update {
            it.copy(
                role = SessionRole.CLIENT_LAN,
                viewMode = viewMode,
                gameState = null,
                savedPlayerName = cleanName,
                hostIpAddress = cleanIp,
                hostPort = port,
                connectionState = ConnectionState.RECONNECTING,
                connectionStatusText = "Verbinde mit $cleanIp:$port …",
                canUndo = false,
                lastJoinedTarget = LastSessionTarget(cleanIp, port, pin.trim(), cleanName)
            )
        }

        lanClient.connect(
            hostIp = cleanIp,
            port = port,
            clientId = _uiState.value.localPlayerId,
            playerName = cleanName,
            pin = pin.trim()
        )
    }

    fun reconnectLastSession() {
        val last = _uiState.value.lastJoinedTarget ?: return
        joinLanTable(
            hostIp = last.hostIp,
            port = last.port,
            pin = last.pin,
            playerName = last.playerName
        )
    }

    fun setViewMode(mode: TabletViewMode) {
        _uiState.update { state ->
            val selected = if (mode == TabletViewMode.TABLET_PASS_AND_PLAY) {
                state.gameState?.activePlayer?.id
                    ?: state.selectedPassAndPlayPlayerId
                    ?: state.gameState?.players?.firstOrNull()?.id
            } else {
                state.selectedPassAndPlayPlayerId
            }
            state.copy(viewMode = mode, selectedPassAndPlayPlayerId = selected)
        }
    }

    fun selectPassAndPlayPlayer(playerId: String) {
        _uiState.update { it.copy(selectedPassAndPlayPlayerId = playerId) }
    }

    fun submitPokerAction(
        actionType: PokerActionType,
        targetTotalBet: Long = 0L,
        actingPlayerIdOverride: String? = null
    ) {
        val currentUi = _uiState.value
        val playerId = actingPlayerIdOverride
            ?: currentUi.effectiveControlledPlayerId
            ?: return

        if (currentUi.isHost) {
            val current = currentUi.gameState ?: return
            val updated = GameEngine.applyPokerAction(
                state = current,
                playerId = playerId,
                actionType = actionType,
                targetTotalBet = targetTotalBet
            )
            if (updated.stateVersion != current.stateVersion) {
                commitHostState(updated, pushUndo = true)
            }
        } else {
            lanClient.send(
                LanMessage(
                    type = LanMessageType.POKER_ACTION,
                    clientId = playerId,
                    pokerAction = actionType,
                    amount = targetTotalBet
                )
            )
        }
    }

    fun submitFreeAction(
        actionType: FreeActionType,
        amount: Long,
        targetPlayerId: String? = null,
        actingPlayerIdOverride: String? = null
    ) {
        val currentUi = _uiState.value
        val playerId = actingPlayerIdOverride
            ?: currentUi.effectiveControlledPlayerId
            ?: return

        if (currentUi.isHost) {
            val current = currentUi.gameState ?: return
            val updated = GameEngine.applyFreeAction(
                state = current,
                playerId = playerId,
                actionType = actionType,
                amount = amount,
                targetPlayerId = targetPlayerId
            )
            if (updated.stateVersion != current.stateVersion) {
                commitHostState(updated, pushUndo = true)
            }
        } else {
            lanClient.send(
                LanMessage(
                    type = LanMessageType.FREE_ACTION,
                    clientId = playerId,
                    freeAction = actionType,
                    amount = amount,
                    targetPlayerId = targetPlayerId
                )
            )
        }
    }

    fun requestRebuy(amount: Long, playerIdOverride: String? = null) {
        val currentUi = _uiState.value
        val playerId = playerIdOverride ?: currentUi.effectiveControlledPlayerId ?: return
        if (amount <= 0L) return

        if (currentUi.isHost) {
            val current = currentUi.gameState ?: return
            val updated = GameEngine.requestRebuy(current, playerId, amount)
            commitHostState(updated, pushUndo = true)
            showMessage("Rebuy-Anfrage über $amount erstellt")
        } else {
            lanClient.send(
                LanMessage(
                    type = LanMessageType.REBUY_REQUEST,
                    clientId = playerId,
                    amount = amount
                )
            )
            showMessage("Rebuy-Anfrage über $amount an Host gesendet")
        }
    }

    fun resolveRebuy(requestId: String, approve: Boolean) {
        if (!_uiState.value.isHost) return
        val current = _uiState.value.gameState ?: return
        val updated = GameEngine.resolveRebuy(current, requestId, approve)
        commitHostState(updated, pushUndo = true)
        showMessage(if (approve) "Rebuy bestätigt & gutgeschrieben" else "Rebuy abgelehnt")
    }

    fun startNewHand() {
        if (!_uiState.value.isHost) return
        val current = _uiState.value.gameState ?: return
        if (current.players.count { it.stack > 0L } < 2) {
            showMessage("Mindestens 2 Spieler mit Chips benötigt")
            return
        }
        val updated = GameEngine.startNewHand(current)
        commitHostState(updated, pushUndo = true)
    }

    fun advanceRoundManually() {
        if (!_uiState.value.isHost) return
        val current = _uiState.value.gameState ?: return
        val updated = GameEngine.advanceRoundManually(current)
        commitHostState(updated, pushUndo = true)
    }

    fun awardPot(potId: String, winnerIds: List<String>) {
        if (!_uiState.value.isHost) return
        val current = _uiState.value.gameState ?: return
        val updated = GameEngine.awardPot(current, potId, winnerIds)
        commitHostState(updated, pushUndo = true)
        showMessage("Pot ausgezahlt")
    }

    fun switchGameMode(mode: GameMode) {
        if (!_uiState.value.isHost) return
        val current = _uiState.value.gameState ?: return
        val updated = GameEngine.switchGameMode(current, mode)
        commitHostState(updated, pushUndo = true)
        val label = if (mode == GameMode.POKER_ENGINE) "Poker-Engine" else "Freier Chip-Tracker"
        showMessage("Spielmodus umgeschaltet: $label")
    }

    fun addLocalPlayer(name: String, customStack: Long? = null) {
        if (!_uiState.value.isHost) return
        val current = _uiState.value.gameState ?: return
        val updated = GameEngine.addPlayer(
            state = current,
            name = name,
            isHost = false,
            connectionState = ConnectionState.LOCAL,
            customStack = customStack
        )
        commitHostState(updated, pushUndo = true)
    }

    fun removePlayer(playerId: String) {
        if (!_uiState.value.isHost) return
        val current = _uiState.value.gameState ?: return
        val updated = GameEngine.removePlayer(current, playerId)
        commitHostState(updated, pushUndo = true)
    }

    fun adjustPlayerStack(playerId: String, newStack: Long, reason: String) {
        if (!_uiState.value.isHost) return
        val current = _uiState.value.gameState ?: return
        val updated = GameEngine.adjustPlayerStack(
            state = current,
            playerId = playerId,
            newStack = newStack,
            reason = reason.ifBlank { "Host-Korrektur" }
        )
        commitHostState(updated, pushUndo = true)
        showMessage("Stack korrigiert")
    }

    fun updateBlinds(smallBlind: Long, bigBlind: Long, ante: Long) {
        if (!_uiState.value.isHost) return
        val current = _uiState.value.gameState ?: return
        val updated = GameEngine.updateBlinds(current, smallBlind, bigBlind, ante)
        commitHostState(updated, pushUndo = true)
        showMessage("Blinds auf $smallBlind/$bigBlind aktualisiert")
    }

    fun undoLastAction() {
        if (!_uiState.value.isHost) return
        val previous = undoStack.pollFirst() ?: return
        val currentVersion = _uiState.value.gameState?.stateVersion ?: previous.stateVersion
        val restored = previous.copy(
            stateVersion = currentVersion + 1L,
            lastUpdatedAt = System.currentTimeMillis()
        )
        _uiState.update {
            it.copy(
                gameState = restored,
                canUndo = undoStack.isNotEmpty(),
                selectedPassAndPlayPlayerId = restored.activePlayer?.id ?: it.selectedPassAndPlayPlayerId,
                bannerMessage = "Letzte Aktion rückgängig gemacht"
            )
        }
        if (_uiState.value.role == SessionRole.HOST_LAN) {
            hostServer.broadcastState(restored)
        }
    }

    fun finishAndArchiveSession() {
        val current = _uiState.value.gameState
        if (current != null && _uiState.value.isHost && current.players.isNotEmpty()) {
            viewModelScope.launch {
                repository.archiveSession(current)
            }
        }
        if (_uiState.value.role == SessionRole.CLIENT_LAN) {
            lanClient.send(
                LanMessage(
                    type = LanMessageType.LEAVE_TABLE,
                    clientId = _uiState.value.localPlayerId
                )
            )
            identityStore.clearLastJoinedTarget()
        }
        stopAllNetworking()
        undoStack.clear()
        _uiState.update {
            it.copy(
                role = SessionRole.NONE,
                gameState = null,
                canUndo = false,
                connectionState = ConnectionState.LOCAL,
                connectionStatusText = "Offline bereit",
                lastJoinedTarget = identityStore.getLastJoinedTarget(),
                bannerMessage = if (current != null && it.isHost) "Session gespeichert" else null
            )
        }
    }

    fun savePreset(config: TableConfig) {
        viewModelScope.launch {
            repository.savePreset(config)
            showMessage("Preset \"${config.tableName}\" gespeichert")
        }
    }

    fun deletePreset(id: Long) {
        viewModelScope.launch { repository.deletePreset(id) }
    }

    fun deleteHistoryEntry(id: Long) {
        viewModelScope.launch { repository.deleteHistoryEntry(id) }
    }

    fun consumeBannerMessage() {
        _uiState.update { it.copy(bannerMessage = null) }
    }

    private fun commitHostState(updated: GameState, pushUndo: Boolean) {
        val prior = _uiState.value.gameState
        if (pushUndo && prior != null) {
            undoStack.addFirst(prior)
            while (undoStack.size > maxUndoDepth) {
                undoStack.removeLast()
            }
        }
        _uiState.update { current ->
            current.copy(
                gameState = updated,
                canUndo = undoStack.isNotEmpty(),
                selectedPassAndPlayPlayerId = if (
                    updated.activeMode == GameMode.POKER_ENGINE && updated.activePlayer != null
                ) {
                    updated.activePlayer?.id
                } else {
                    current.selectedPassAndPlayPlayerId ?: updated.players.firstOrNull()?.id
                }
            )
        }
        if (_uiState.value.role == SessionRole.HOST_LAN) {
            hostServer.broadcastState(updated)
        }
    }

    private fun showMessage(message: String) {
        _uiState.update { it.copy(bannerMessage = message) }
    }

    private fun stopAllNetworking() {
        discoveryService.stopAdvertising()
        discoveryService.stopScanning()
        hostServer.stop()
        lanClient.disconnect()
    }

    override fun onCleared() {
        stopAllNetworking()
        super.onCleared()
    }
}
