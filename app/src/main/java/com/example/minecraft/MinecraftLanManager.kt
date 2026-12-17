package com.example.minecraft

import android.content.Context
import android.net.wifi.WifiManager
import com.example.data.remote.MinecraftSessionDto
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.MulticastSocket
import java.nio.charset.StandardCharsets

data class LocalMinecraftDiscovery(
    val worldName: String,
    val edition: String,
    val port: Int,
)

class MinecraftLanManager(private val context: Context) {
    private val javaMulticastIp = "224.0.2.60"
    private val javaMulticastPort = 4445
    private val bedrockPort = 19132
    private val motdRegex = Regex("""\[MOTD\](.*?)\[/MOTD\]\[AD\](\d+)\[/AD\]""")

    private var bridgeJob: Job? = null
    private var multicastLock: WifiManager.MulticastLock? = null

    private val _localDetected = MutableStateFlow<LocalMinecraftDiscovery?>(null)
    val localDetected: StateFlow<LocalMinecraftDiscovery?> = _localDetected.asStateFlow()

    fun startLanDiscoveryAndBridge(
        scope: CoroutineScope,
        remoteSessionsProvider: () -> List<MinecraftSessionDto>,
        onLocalWorldDetected: (LocalMinecraftDiscovery) -> Unit,
    ) {
        stop()
        acquireMulticastLock()

        bridgeJob = scope.launch(Dispatchers.IO) {
            // 1. Listen for local Minecraft Java LAN multicast (224.0.2.60:4445)
            launch {
                var socket: MulticastSocket? = null
                try {
                    socket = MulticastSocket(javaMulticastPort).apply {
                        reuseAddress = true
                        soTimeout = 3000
                        joinGroup(InetAddress.getByName(javaMulticastIp))
                    }
                    val buf = ByteArray(1024)
                    while (isActive) {
                        try {
                            val packet = DatagramPacket(buf, buf.size)
                            socket.receive(packet)
                            val payload = String(packet.data, 0, packet.length, StandardCharsets.UTF_8)
                            val match = motdRegex.find(payload)
                            if (match != null) {
                                val world = match.groupValues[1]
                                val port = match.groupValues[2].toIntOrNull() ?: continue
                                val found = LocalMinecraftDiscovery(world, "java", port)
                                _localDetected.value = found
                                onLocalWorldDetected(found)
                            }
                        } catch (_: Exception) {
                        }
                    }
                } catch (_: Exception) {
                } finally {
                    runCatching { socket?.leaveGroup(InetAddress.getByName(javaMulticastIp)) }
                    runCatching { socket?.close() }
                }
            }

            // 2. Re-broadcast remote room Java worlds on local multicast so local Minecraft discovers them
            launch {
                try {
                    DatagramSocket().use { sender ->
                        val group = InetAddress.getByName(javaMulticastIp)
                        while (isActive) {
                            for (world in remoteSessionsProvider().filter { it.edition == "java" }) {
                                val motd = "[MOTD]${world.hostUsername} - ${world.worldName} (${world.hostVirtualIp})[/MOTD][AD]${world.port}[/AD]"
                                val bytes = motd.toByteArray(StandardCharsets.UTF_8)
                                sender.send(DatagramPacket(bytes, bytes.size, group, javaMulticastPort))
                            }
                            delay(1500)
                        }
                    }
                } catch (_: Exception) {
                }
            }

            // 3. Probe local & peer Bedrock RakNet Unconnected Ping (UDP 19132)
            launch {
                val raknetPing = byteArrayOf(
                    0x01, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x01,
                    0x00, 0xff.toByte(), 0xff.toByte(), 0x00, 0xfe.toByte(), 0xfe.toByte(),
                    0xfe.toByte(), 0xfe.toByte(), 0xfd.toByte(), 0xfd.toByte(), 0xfd.toByte(),
                    0xfd.toByte(), 0x12, 0x34, 0x56, 0x78, 0, 0, 0, 0, 0, 0, 0, 0,
                )
                try {
                    DatagramSocket().use { udp ->
                        udp.soTimeout = 1500
                        while (isActive) {
                            try {
                                udp.send(DatagramPacket(raknetPing, raknetPing.size, InetSocketAddress("127.0.0.1", bedrockPort)))
                                val buf = ByteArray(1024)
                                val resp = DatagramPacket(buf, buf.size)
                                udp.receive(resp)
                                if (resp.length > 35 && resp.data[0] == 0x1C.toByte()) {
                                    val motdStr = String(resp.data, 35, resp.length - 35, StandardCharsets.UTF_8)
                                    val worldName = motdStr.split(";").getOrNull(1)?.ifBlank { "Bedrock World" } ?: "Bedrock World"
                                    val found = LocalMinecraftDiscovery(worldName, "bedrock", bedrockPort)
                                    _localDetected.value = found
                                    onLocalWorldDetected(found)
                                }
                            } catch (_: Exception) {
                            }
                            delay(3500)
                        }
                    }
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun acquireMulticastLock() {
        try {
            val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            multicastLock = wifi?.createMulticastLock("KabootarMinecraftLan")?.apply {
                setReferenceCounted(false)
                acquire()
            }
        } catch (_: Exception) {
        }
    }

    fun stop() {
        bridgeJob?.cancel()
        bridgeJob = null
        runCatching {
            if (multicastLock?.isHeld == true) multicastLock?.release()
        }
        multicastLock = null
    }
}
