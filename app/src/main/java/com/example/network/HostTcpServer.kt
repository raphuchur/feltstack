package com.example.network

import com.example.domain.model.GameState
import com.example.domain.model.LanMessage
import com.example.domain.model.LanMessageType
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

interface HostServerListener {
    fun getCurrentState(): GameState?
    fun onClientJoinRequested(clientId: String, playerName: String, pin: String): Result<GameState>
    fun onClientActionReceived(message: LanMessage)
    fun onClientDisconnected(clientId: String)
}

/**
 * Authoritative local LAN TCP Server running on the Host device.
 * Uses newline-delimited JSON frames so any Android device on the same Wi-Fi or Hotspot
 * can connect, send typed intents, and receive instant full-state snapshots.
 */
class HostTcpServer(
    private val scope: CoroutineScope,
    private val listener: HostServerListener
) {
    private class ClientSession(
        val socket: Socket,
        val writer: BufferedWriter,
        val writeMutex: Mutex = Mutex(),
        @Volatile var clientId: String? = null
    )

    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null
    private val sessions = ConcurrentHashMap<String, ClientSession>()
    private val activeSockets = ConcurrentHashMap.newKeySet<Socket>()

    var boundPort: Int = NetworkUtils.DEFAULT_TCP_PORT
        private set

    fun start(preferredPort: Int = NetworkUtils.DEFAULT_TCP_PORT): Int {
        stop()
        val socket = ServerSocket().apply {
            reuseAddress = true
            try {
                bind(InetSocketAddress(preferredPort))
            } catch (_: Exception) {
                bind(InetSocketAddress(0))
            }
        }
        serverSocket = socket
        boundPort = socket.localPort

        acceptJob = scope.launch(Dispatchers.IO) {
            while (isActive && !socket.isClosed) {
                val clientSocket = runCatching { socket.accept() }.getOrNull() ?: break
                activeSockets.add(clientSocket)
                launch(Dispatchers.IO) { handleClient(clientSocket) }
            }
        }
        return boundPort
    }

    fun broadcastState(state: GameState) {
        val payload = LanJsonCodec.encodeMessage(
            LanMessage(
                type = LanMessageType.FULL_STATE_SYNC,
                state = state
            )
        )
        sessions.values.forEach { session ->
            scope.launch(Dispatchers.IO) {
                sendRaw(session, payload)
            }
        }
    }

    fun connectedClientCount(): Int = sessions.size

    fun stop() {
        acceptJob?.cancel()
        acceptJob = null
        sessions.values.forEach { runCatching { it.socket.close() } }
        sessions.clear()
        activeSockets.forEach { runCatching { it.close() } }
        activeSockets.clear()
        runCatching { serverSocket?.close() }
        serverSocket = null
    }

    private suspend fun handleClient(socket: Socket) {
        socket.tcpNoDelay = true
        val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
        val writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8))
        val session = ClientSession(socket = socket, writer = writer)

        try {
            while (!socket.isClosed) {
                val line = reader.readLine() ?: break
                if (line.isBlank()) continue
                val message = LanJsonCodec.decodeMessage(line) ?: continue

                when (message.type) {
                    LanMessageType.JOIN_REQUEST -> {
                        val clientId = message.clientId.ifBlank { socket.inetAddress.hostAddress ?: "client" }
                        val joinResult = listener.onClientJoinRequested(
                            clientId = clientId,
                            playerName = message.playerName,
                            pin = message.pin
                        )
                        if (joinResult.isSuccess) {
                            session.clientId = clientId
                            sessions[clientId]?.let { previous ->
                                if (previous !== session) runCatching { previous.socket.close() }
                            }
                            sessions[clientId] = session
                            val state = joinResult.getOrThrow()
                            sendRaw(
                                session,
                                LanJsonCodec.encodeMessage(
                                    LanMessage(
                                        type = LanMessageType.JOIN_ACCEPTED,
                                        assignedPlayerId = clientId,
                                        state = state
                                    )
                                )
                            )
                        } else {
                            sendRaw(
                                session,
                                LanJsonCodec.encodeMessage(
                                    LanMessage(
                                        type = LanMessageType.JOIN_REJECTED,
                                        errorMessage = joinResult.exceptionOrNull()?.message ?: "Beitritt abgelehnt"
                                    )
                                )
                            )
                            break
                        }
                    }
                    LanMessageType.HEARTBEAT -> {
                        // Keep-alive acknowledged silently
                    }
                    LanMessageType.POKER_ACTION,
                    LanMessageType.FREE_ACTION,
                    LanMessageType.REBUY_REQUEST,
                    LanMessageType.LEAVE_TABLE -> {
                        listener.onClientActionReceived(message)
                    }
                    else -> Unit
                }
            }
        } catch (_: Exception) {
            // Client dropped or timed out
        } finally {
            activeSockets.remove(socket)
            val cid = session.clientId
            if (cid != null) {
                if (sessions[cid] === session) {
                    sessions.remove(cid)
                    listener.onClientDisconnected(cid)
                }
            }
            runCatching { socket.close() }
        }
    }

    private suspend fun sendRaw(session: ClientSession, jsonLine: String) {
        session.writeMutex.withLock {
            runCatching {
                session.writer.write(jsonLine)
                session.writer.newLine()
                session.writer.flush()
            }
        }
    }
}
