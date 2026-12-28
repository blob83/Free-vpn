package com.example

import com.example.data.vpn.InAppVpnController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VpnConfigPreparationTest {

    @Test
    fun prepareConfigForOpenVpn3_preservesExistingDataCiphersAndStripsWindowsDirectives() {
        val sample = """
            dev tun
            proto tcp
            remote 219.100.37.162 443
            ;http-proxy-retry
            cipher AES-128-CBC
            data-ciphers AES-128-CBC
            auth SHA1
            route-method exe
            block-outside-dns
            client
            <ca>
            -----BEGIN CERTIFICATE-----
            TEST
            -----END CERTIFICATE-----
            </ca>
        """.trimIndent()

        val prepared = InAppVpnController.prepareConfigForOpenVpn3(sample)
        val dataCiphersCount = prepared.lines().count { it.startsWith("data-ciphers ") }

        assertEquals(1, dataCiphersCount)
        assertTrue(prepared.contains("data-ciphers AES-128-CBC"))
        assertFalse(prepared.contains("route-method"))
        assertFalse(prepared.contains("block-outside-dns"))
        assertTrue(prepared.contains("<ca>\n-----BEGIN CERTIFICATE-----\nTEST\n-----END CERTIFICATE-----\n</ca>"))
    }

    @Test
    fun prepareConfigForOpenVpn3_addsDataCiphersWhenMissing() {
        val legacySample = """
            dev tun
            proto udp
            remote 198.51.100.10 1194
            cipher AES-128-CBC
            auth SHA1
            client
        """.trimIndent()

        val prepared = InAppVpnController.prepareConfigForOpenVpn3(legacySample)
        assertTrue(prepared.contains("data-ciphers AES-256-GCM:AES-128-GCM:CHACHA20-POLY1305:AES-128-CBC"))
    }
}
