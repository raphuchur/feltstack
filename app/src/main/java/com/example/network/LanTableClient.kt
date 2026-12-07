package com.example.network

import com.example.domain.model.ConnectionState
import com.example.domain.model.GameState
import com.example.domain.model.LanMessage
import com.example.domain.model.LanMessageType
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.InetSocketAddress
import java.net.Socket
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

interface LanClientListener {
    fun onConnectionStateChanged(state: ConnectionState, statusDetail: String = "")
    fun onStateSynced(state: GameState)
    fun onJoinRejected(reason: String)
}

/**
 * Local LAN TCP Client with automatic reconnect and full-state resynchronization.
 * Reuses the same stable [clientId] across disconnects so the Host re-attaches the player's
 * seat, stack, pot state, hand history, and pending rebuy requests seamlessly.
 */
class LanTableClient(
    private val scope: CoroutineScope,
    private val listener: LanClientListener
) {
    private var connectionJob: Job? = null
    private var heartbeatJob: Job? = null
    private var activeSocket: Socket? = null
    private var activeWriter: BufferedWriter? = null
    private val writeMutex = Mutex()

    @Volatile
    private var shouldStayConnected: Boolean = false

    fun connect(
        hostIp: String,
        port: Int,
        clientId: String,
        playerName: String,
        pin: String
    ) {
        disconnect()
        shouldStayConnected = true

        connectionJob = scope.launch(Dispatchers.IO) {
            var backoffMs = 1_500L
            while (isActive && shouldStayConnected) {
                listener.onConnectionStateChanged(
                    ConnectionState.RECONNECTING,
                    "Verbinde mit $hostIp:$port …"
                )
                var rejected = false
                var socket: Socket? = null
                try {
                    socket = Socket()
                    socket.connect(InetSocketAddress(hostIp, port), 4_000)
                    socket.tcpNoDelay = true
                    socket.soTimeout = 0

                    val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
                    val writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8))
                    activeSocket = socket
                    activeWriter = writer

                    sendRaw(
                        LanJsonCodec.encodeMessage(
                            LanMessage(
                                type = LanMessageType.JOIN_REQUEST,
                                clientId = clientId,
                                playerName = playerName,
                                pin = pin
                            )
                        )
                    )

                    backoffMs = 1_500L
                    startHeartbeat(clientId)

                    while (isActive && shouldStayConnected && !socket.isClosed) {
                        val line = reader.readLine() ?: break
                        if (line.isBlank()) continue
                        val message = LanJsonCodec.decodeMessage(line) ?: continue
                        when (message.type) {
                            LanMessageType.JOIN_ACCEPTED -> {
                                listener.onConnectionStateChanged(
                                    ConnectionState.CONNECTED,
                                    "Verbunden mit $hostIp"
                                )
                                message.state?.let { listener.onStateSynced(it) }
                            }
                            LanMessageType.FULL_STATE_SYNC -> {
                                listener.onConnectionStateChanged(
                                    ConnectionState.CONNECTED,
                                    "Synchronisiert ($hostIp)"
                                )
                                message.state?.let { listener.onStateSynced(it) }
                            }
                            LanMessageType.JOIN_REJECTED -> {
                                rejected = true
                                shouldStayConnected = false
                                listener.onJoinRejected(message.errorMessage ?: "Falscher Tisch-PIN")
                                break
                            }
                            else -> Unit
                        }
                    }
                } catch (_: Exception) {
                    // Handled by auto-reconnect loop below
                } finally {
                    heartbeatJob?.cancel()
                    heartbeatJob = null
                    runCatching { socket?.close() }
                    activeSocket = null
                    activeWriter = null
                }

                if (rejected || !shouldStayConnected) break

                listener.onConnectionStateChanged(
                    ConnectionState.RECONNECTING,
                    "Verbindung unterbrochen – Auto-Reconnect…"
                )
                delay(backoffMs)
                backoffMs = (backoffMs * 2).coerceAtMost(5_000L)
            }

            if (!shouldStayConnected) {
                listener.onConnectionStateChanged(ConnectionState.DISCONNECTED, "Getrennt")
            }
        }
    }

    fun send(message: LanMessage) {
        val encoded = LanJsonCodec.encodeMessage(message)
        scope.launch(Dispatchers.IO) {
            sendRaw(encoded)
        }
    }

    fun disconnect() {
        shouldStayConnected = false
        heartbeatJob?.cancel()
        heartbeatJob = null
        connectionJob?.cancel()
        connectionJob = null
        runCatching { activeSocket?.close() }
        activeSocket = null
        activeWriter = null
    }

    private fun startHeartbeat(clientId: String) {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch(Dispatchers.IO) {
            while (isActive && shouldStayConnected) {
                delay(5_000L)
                sendRaw(
                    LanJsonCodec.encodeMessage(
                        LanMessage(
                            type = LanMessageType.HEARTBEAT,
                            clientId = clientId
                        )
                    )
                )
            }
        }
    }

    private suspend fun sendRaw(jsonLine: String) {
        writeMutex.withLock {
            val writer = activeWriter ?: return
            runCatching {
                writer.write(jsonLine)
                writer.newLine()
                writer.flush()
            }
        }
    }
}
