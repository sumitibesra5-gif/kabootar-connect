package com.example

import com.example.data.remote.KabootarNetworkClient
import com.example.data.remote.MinecraftSessionDto
import com.example.data.remote.RoomDto
import com.wireguard.crypto.KeyPair
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun wireguard_keypair_generation_produces_unique_curve25519_keys() {
        val kp1 = KeyPair()
        val kp2 = KeyPair()
        assertTrue(kp1.publicKey.toBase64().length >= 40)
        assertTrue(kp1.privateKey.toBase64().length >= 40)
        assertNotEquals(kp1.publicKey.toBase64(), kp2.publicKey.toBase64())
    }

    @Test
    fun network_client_updates_base_url_and_token_cleanly() {
        val client = KabootarNetworkClient()
        client.baseUrl = "https://vpn.kabootarkonect.example"
        client.authToken = "jwt-token-sample"
        assertEquals("https://vpn.kabootarkonect.example", client.baseUrl)
        assertEquals("jwt-token-sample", client.authToken)
    }

    @Test
    fun minecraft_and_room_dtos_hold_expected_virtual_lan_fields() {
        val room = RoomDto(id = "r1", code = "KBT123", name = "Survival LAN", subnetCidr = "10.88.10.0/24")
        val mc = MinecraftSessionDto(
            id = "m1",
            hostUsername = "Player1",
            worldName = "Kabootar SMP",
            edition = "java",
            hostVirtualIp = "10.88.10.2",
            port = 25565,
        )
        assertEquals("10.88.10.0/24", room.subnetCidr)
        assertEquals("10.88.10.2", mc.hostVirtualIp)
        assertEquals("java", mc.edition)
    }
}
