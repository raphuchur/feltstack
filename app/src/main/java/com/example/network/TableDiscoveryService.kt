package com.example.network

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import com.example.domain.model.DiscoveredTable
import com.example.domain.model.GameMode
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetSocketAddress
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Dual-mechanism 100% local LAN Table Discovery:
 * 1) UDP Broadcast Beacons (fast, works across both Wi-Fi routers and Android Mobile Hotspots)
 * 2) Android NsdManager (mDNS `_feltstack._tcp.`)
 */
class TableDiscoveryService(
    context: Context,
    private val scope: CoroutineScope
) {
    private val appContext = context.applicationContext
    private val nsdManager: NsdManager? =
        appContext.getSystemService(Context.NSD_SERVICE) as? NsdManager
    private val wifiManager: WifiManager? =
        appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager

    private val _discoveredTables = MutableStateFlow<List<DiscoveredTable>>(emptyList())
    val discoveredTables: StateFlow<List<DiscoveredTable>> = _discoveredTables.asStateFlow()

    private var advertiseJob: Job? = null
    private var scanJob: Job? = null
    private var pruneJob: Job? = null
    private var udpListenSocket: DatagramSocket? = null
    private var multicastLock: WifiManager.MulticastLock? = null

    private var registrationListener: NsdManager.RegistrationListener? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null

    fun startAdvertising(beaconProvider: () -> DiscoveredTable?) {
        stopAdvertising()

        // 1. Register NSD (mDNS) service
        beaconProvider()?.let { initial ->
            runCatching {
                val info = NsdServiceInfo().apply {
                    serviceName = "FeltStack-${initial.tableName.take(18)}"
                    serviceType = NetworkUtils.NSD_SERVICE_TYPE
                    port = initial.port
                }
                val regListener = object : NsdManager.RegistrationListener {
                    override fun onServiceRegistered(serviceInfo: NsdServiceInfo?) = Unit
                    override fun onRegistrationFailed(serviceInfo: NsdServiceInfo?, errorCode: Int) = Unit
                    override fun onServiceUnregistered(serviceInfo: NsdServiceInfo?) = Unit
                    override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo?, errorCode: Int) = Unit
                }
                registrationListener = regListener
                nsdManager?.registerService(info, NsdManager.PROTOCOL_DNS_SD, regListener)
            }
        }

        // 2. Periodically emit UDP LAN Broadcast Beacons
        advertiseJob = scope.launch(Dispatchers.IO) {
            val socket = runCatching {
                DatagramSocket().apply { broadcast = true }
            }.getOrNull() ?: return@launch

            try {
                while (isActive) {
                    val beacon = beaconProvider()
                    if (beacon != null) {
                        val payload = LanJsonCodec.encodeBeacon(beacon).toByteArray(Charsets.UTF_8)
                        for (addr in NetworkUtils.getBroadcastAddresses()) {
                            runCatching {
                                val packet = DatagramPacket(
                                    payload,
                                    payload.size,
                                    addr,
                                    NetworkUtils.DISCOVERY_UDP_PORT
                                )
                                socket.send(packet)
                            }
                        }
                    }
                    delay(1_500L)
                }
            } finally {
                runCatching { socket.close() }
            }
        }
    }

    fun stopAdvertising() {
        advertiseJob?.cancel()
        advertiseJob = null
        registrationListener?.let { listener ->
            runCatching { nsdManager?.unregisterService(listener) }
        }
        registrationListener = null
    }

    fun startScanning() {
        stopScanning()

        runCatching {
            multicastLock = wifiManager?.createMulticastLock("feltstack_discovery")?.apply {
                setReferenceCounted(false)
                acquire()
            }
        }

        // 1. Start NSD discovery
        runCatching {
            val listener = object : NsdManager.DiscoveryListener {
                override fun onDiscoveryStarted(regType: String?) = Unit
                override fun onServiceFound(service: NsdServiceInfo?) {
                    if (service == null) return
                    @Suppress("DEPRECATION")
                    nsdManager?.resolveService(service, object : NsdManager.ResolveListener {
                        override fun onResolveFailed(serviceInfo: NsdServiceInfo?, errorCode: Int) = Unit
                        override fun onServiceResolved(serviceInfo: NsdServiceInfo?) {
                            val host = serviceInfo?.host?.hostAddress ?: return
                            val resolvedPort = serviceInfo.port
                            val cleanName = serviceInfo.serviceName.removePrefix("FeltStack-").ifBlank { "LAN-Tisch" }
                            upsertDiscovered(
                                DiscoveredTable(
                                    tableId = "nsd-$host-$resolvedPort",
                                    tableName = cleanName,
                                    hostIp = host,
                                    port = resolvedPort,
                                    playerCount = 1,
                                    mode = GameMode.POKER_ENGINE,
                                    requiresPin = false,
                                    smallBlind = 25L,
                                    bigBlind = 50L,
                                    lastSeenAt = System.currentTimeMillis()
                                ),
                                preferExistingMetadata = true
                            )
                        }
                    })
                }
                override fun onServiceLost(service: NsdServiceInfo?) = Unit
                override fun onDiscoveryStopped(serviceType: String?) = Unit
                override fun onStartDiscoveryFailed(serviceType: String?, errorCode: Int) = Unit
                override fun onStopDiscoveryFailed(serviceType: String?, errorCode: Int) = Unit
            }
            discoveryListener = listener
            nsdManager?.discoverServices(
                NetworkUtils.NSD_SERVICE_TYPE,
                NsdManager.PROTOCOL_DNS_SD,
                listener
            )
        }

        // 2. Listen for UDP Broadcast Beacons
        scanJob = scope.launch(Dispatchers.IO) {
            val socket = runCatching {
                DatagramSocket(null).apply {
                    reuseAddress = true
                    broadcast = true
                    bind(InetSocketAddress(NetworkUtils.DISCOVERY_UDP_PORT))
                }
            }.getOrNull() ?: return@launch
            udpListenSocket = socket

            val buffer = ByteArray(4096)
            try {
                while (isActive && !socket.isClosed) {
                    val packet = DatagramPacket(buffer, buffer.size)
                    runCatching { socket.receive(packet) }.onFailure { break }
                    val json = String(packet.data, 0, packet.length, Charsets.UTF_8)
                    val decoded = LanJsonCodec.decodeBeacon(json) ?: continue
                    val senderIp = packet.address?.hostAddress ?: decoded.hostIp
                    upsertDiscovered(
                        decoded.copy(
                            hostIp = senderIp,
                            lastSeenAt = System.currentTimeMillis()
                        ),
                        preferExistingMetadata = false
                    )
                }
            } finally {
                runCatching { socket.close() }
                udpListenSocket = null
            }
        }

        // 3. Prune stale tables every 3 seconds
        pruneJob = scope.launch(Dispatchers.Default) {
            while (isActive) {
                delay(3_000L)
                val cutoff = System.currentTimeMillis() - 7_500L
                _discoveredTables.value = _discoveredTables.value.filter { it.lastSeenAt >= cutoff }
            }
        }
    }

    fun stopScanning() {
        scanJob?.cancel()
        scanJob = null
        pruneJob?.cancel()
        pruneJob = null
        runCatching { udpListenSocket?.close() }
        udpListenSocket = null
        discoveryListener?.let { listener ->
            runCatching { nsdManager?.stopServiceDiscovery(listener) }
        }
        discoveryListener = null
        runCatching {
            if (multicastLock?.isHeld == true) multicastLock?.release()
        }
        multicastLock = null
    }

    private fun upsertDiscovered(table: DiscoveredTable, preferExistingMetadata: Boolean) {
        val current = _discoveredTables.value.toMutableList()
        val existingIdx = current.indexOfFirst { it.hostIp == table.hostIp && it.port == table.port }
        if (existingIdx >= 0) {
            val existing = current[existingIdx]
            current[existingIdx] = if (preferExistingMetadata) {
                existing.copy(lastSeenAt = table.lastSeenAt)
            } else {
                table
            }
        } else {
            current.add(table)
        }
        _discoveredTables.value = current.sortedByDescending { it.lastSeenAt }
    }
}
