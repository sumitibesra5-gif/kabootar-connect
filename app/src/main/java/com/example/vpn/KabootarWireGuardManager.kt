package com.example.vpn

import android.content.Context
import android.content.Intent
import android.net.VpnService
import com.example.data.remote.VpnMeshResponse
import com.wireguard.android.backend.GoBackend
import com.wireguard.android.backend.Statistics
import com.wireguard.android.backend.Tunnel
import com.wireguard.config.Config
import com.wireguard.config.InetEndpoint
import com.wireguard.config.InetNetwork
import com.wireguard.config.Interface
import com.wireguard.config.Peer
import com.wireguard.crypto.Key
import com.wireguard.crypto.KeyPair
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket

data class VpnTunnelStatus(
    val isConnected: Boolean = false,
    val isConnecting: Boolean = false,
    val activeRoomId: String? = null,
    val activeRoomName: String? = null,
    val virtualIp: String = "",
    val subnetCidr: String = "",
    val publicEndpoint: String? = null,
    val usingRelay: Boolean = false,
    val rxBytes: Long = 0L,
    val txBytes: Long = 0L,
    val latencyMs: Int? = null,
    val errorMessage: String? = null,
)

class KabootarWireGuardManager(private val context: Context) {
    private val keyPair: KeyPair by lazy { KeyPair() }
    private var goBackend: GoBackend? = null
    private var activeTunnel: Tunnel? = null

    private val _status = MutableStateFlow(VpnTunnelStatus())
    val status: StateFlow<VpnTunnelStatus> = _status.asStateFlow()

    val publicKeyBase64: String
        get() = keyPair.publicKey.toBase64()

    fun prepareVpnIntent(): Intent? = VpnService.prepare(context)

    private fun ensureBackend(): GoBackend {
        return goBackend ?: GoBackend(context.applicationContext).also { goBackend = it }
    }

    suspend fun discoverPublicEndpoint(relayEndpoint: String): String? = withContext(Dispatchers.IO) {
        try {
            val parts = relayEndpoint.split(":")
            val host = parts.getOrNull(0) ?: return@withContext null
            val port = parts.getOrNull(1)?.toIntOrNull() ?: 51820
            DatagramSocket().use { socket ->
                socket.soTimeout = 2500
                val payload = byteArrayOf('K'.code.toByte(), 'B'.code.toByte(), 'T'.code.toByte(), '1'.code.toByte(), 0x01)
                val packet = DatagramPacket(payload, payload.size, InetAddress.getByName(host), port)
                socket.send(packet)

                val buf = ByteArray(512)
                val resp = DatagramPacket(buf, buf.size)
                socket.receive(resp)
                val json = JSONObject(String(resp.data, 0, resp.length))
                val addr = json.optString("address")
                val observedPort = json.optInt("port", 0)
                if (addr.isNotBlank() && observedPort > 0) "$addr:$observedPort" else null
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun measureEndpointLatency(hostPort: String): Int? = withContext(Dispatchers.IO) {
        try {
            val parts = hostPort.split(":")
            val host = parts.getOrNull(0) ?: return@withContext null
            val port = parts.getOrNull(1)?.toIntOrNull() ?: 4000
            val start = System.currentTimeMillis()
            Socket().use { sock ->
                sock.connect(InetSocketAddress(host, port), 2000)
            }
            (System.currentTimeMillis() - start).toInt()
        } catch (_: Exception) {
            null
        }
    }

    suspend fun connectToMesh(
        mesh: VpnMeshResponse,
        preferRelay: Boolean,
        discoveredEndpoint: String?,
        measuredLatencyMs: Int?,
    ): Result<VpnTunnelStatus> = withContext(Dispatchers.IO) {
        if (VpnService.prepare(context) != null) {
            val msg = "Android VPN permission is required before activating Kabootar Virtual LAN."
            _status.value = _status.value.copy(isConnected = false, isConnecting = false, errorMessage = msg)
            return@withContext Result.failure(IllegalStateException(msg))
        }

        _status.value = _status.value.copy(
            isConnecting = true,
            activeRoomId = mesh.roomId,
            activeRoomName = mesh.roomName,
            errorMessage = null,
        )

        return@withContext try {
            val interfaceBuilder = Interface.Builder()
                .parsePrivateKey(keyPair.privateKey.toBase64())
                .addAddress(InetNetwork.parse("${mesh.self.virtualIp}/24"))
                .setMtu(1280)

            val peers = mesh.peers.mapNotNull { peer ->
                val rawKey = peer.wgPublicKey ?: return@mapNotNull null
                val builder = Peer.Builder()
                    .setPublicKey(Key.fromBase64(rawKey))
                    .addAllowedIp(InetNetwork.parse("${peer.virtualIp}/32"))
                    .setPersistentKeepalive(20)

                val chosenEndpoint = if (!preferRelay && !peer.relayOnly && !peer.publicEndpoint.isNullOrBlank()) {
                    peer.publicEndpoint
                } else {
                    mesh.relayEndpoint
                }
                if (chosenEndpoint.isNotBlank()) {
                    runCatching { builder.setEndpoint(InetEndpoint.parse(chosenEndpoint)) }
                }
                builder.build()
            }

            val wgConfig = Config.Builder()
                .setInterface(interfaceBuilder.build())
                .addPeers(peers)
                .build()

            val tunnel = activeTunnel ?: object : Tunnel {
                override fun getName(): String = "kabootar_lan"
                override fun onStateChange(newState: Tunnel.State) {
                    val up = newState == Tunnel.State.UP
                    _status.value = _status.value.copy(isConnected = up, isConnecting = false)
                }
            }.also { activeTunnel = it }

            val backend = ensureBackend()
            backend.setState(tunnel, Tunnel.State.UP, wgConfig)

            val next = VpnTunnelStatus(
                isConnected = true,
                isConnecting = false,
                activeRoomId = mesh.roomId,
                activeRoomName = mesh.roomName,
                virtualIp = mesh.self.virtualIp,
                subnetCidr = mesh.subnetCidr,
                publicEndpoint = discoveredEndpoint,
                usingRelay = preferRelay || discoveredEndpoint == null,
                latencyMs = measuredLatencyMs,
                errorMessage = null,
            )
            _status.value = next
            Result.success(next)
        } catch (e: Exception) {
            val msg = "WireGuard tunnel failed: ${e.message ?: e.javaClass.simpleName}"
            _status.value = VpnTunnelStatus(
                isConnected = false,
                isConnecting = false,
                activeRoomId = mesh.roomId,
                activeRoomName = mesh.roomName,
                errorMessage = msg,
            )
            Result.failure(e)
        }
    }

    suspend fun refreshTrafficStats() = withContext(Dispatchers.IO) {
        val tunnel = activeTunnel ?: return@withContext
        val backend = goBackend ?: return@withContext
        try {
            val stats: Statistics = backend.getStatistics(tunnel)
            _status.value = _status.value.copy(
                rxBytes = stats.totalRx(),
                txBytes = stats.totalTx(),
            )
        } catch (_: Exception) {
        }
    }

    suspend fun disconnect() = withContext(Dispatchers.IO) {
        try {
            val tunnel = activeTunnel
            val backend = goBackend
            if (tunnel != null && backend != null) {
                backend.setState(tunnel, Tunnel.State.DOWN, null)
            }
        } catch (_: Exception) {
        } finally {
            _status.value = VpnTunnelStatus(isConnected = false)
        }
    }
}
