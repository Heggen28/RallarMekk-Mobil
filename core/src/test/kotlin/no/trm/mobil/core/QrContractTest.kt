package no.trm.mobil.core

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.util.Base64

class QrContractTest {

    private fun sampleServerKey(): String {
        val fakeWireBlob = byteArrayOf(0, 0, 0, 11) +
            "ssh-ed25519".toByteArray() +
            byteArrayOf(0, 0, 0, 32) +
            ByteArray(32) { (it + 1).toByte() }
        return "ssh-ed25519 " + Base64.getEncoder().encodeToString(fakeWireBlob)
    }

    @Test
    fun parsesValidQrPayload() {
        val key = sampleServerKey()
        // Syntetiske testporter
        val json = """
            {
              "v": 1,
              "lanHost": "10.0.0.10",
              "lanHttpPort": 9000,
              "lanSlimPort": 3483,
              "lanSshPort": 2222,
              "ute": ["example.invalid:10022", "example.invalid:10443"],
              "serverKey": "$key",
              "serverUuid": "11111111-2222-3333-4444-555555555555",
              "token": "abc123456789xyz"
            }
        """.trimIndent()

        val payload = QrContract.parseQrJson(json)
        assertEquals(1, payload.version)
        assertEquals("10.0.0.10", payload.lanHost)
        assertEquals(9000, payload.lanHttpPort)
        assertEquals(3483, payload.lanSlimPort)
        assertEquals(2222, payload.lanSshPort)
        assertEquals(
            listOf(SshEndpoint("example.invalid", 10022), SshEndpoint("example.invalid", 10443)),
            payload.ute
        )
        assertEquals(key, payload.serverKey)
        assertEquals("11111111-2222-3333-4444-555555555555", payload.serverUuid)
        assertEquals("abc123456789xyz", payload.token)
    }

    @Test
    fun rejectsUnsupportedVersionOrEmptyUteOrBadServerKey() {
        val base = """
            {
              "v": 2,
              "lanHost": "10.0.0.10",
              "lanHttpPort": 9000,
              "lanSlimPort": 3483,
              "lanSshPort": 2222,
              "ute": ["example.invalid:10022"],
              "serverKey": "${sampleServerKey()}",
              "serverUuid": "uuid-1",
              "token": "token12345"
            }
        """.trimIndent()
        try {
            QrContract.parseQrJson(base)
            fail("Skulle avvist versjon 2")
        } catch (_: IllegalArgumentException) {
        }

        val badKey = base.replace("\"v\": 2", "\"v\": 1").replace(sampleServerKey(), "ssh-rsa AAAA1234")
        try {
            QrContract.parseQrJson(badKey)
            fail("Skulle avvist ikke-ed25519 serverKey")
        } catch (_: IllegalArgumentException) {
        }

        val emptyUte = base.replace("\"v\": 2", "\"v\": 1").replace("[\"example.invalid:10022\"]", "[]")
        try {
            QrContract.parseQrJson(emptyUte)
            fail("Skulle avvist tom ute-liste")
        } catch (_: IllegalArgumentException) {
        }
    }

    @Test
    fun buildsAndParsesRegisterAndUuidJsonRpc() {
        val rpc = QrContract.buildRegisterJsonRpc("tok12345", "ssh-ed25519 AAAA", "02:4c:11:22:33:44", "Pixel")
        val root = JSONObject(rpc)
        assertEquals("slim.request", root.getString("method"))

        val okResp = QrContract.parseRegisterResponse("""{"id":1,"result":{"ok":1,"sshUser":"trmmob1","grantedMode":"3483+9000"}}""")
        assertTrue(okResp.ok)
        assertEquals("trmmob1", okResp.sshUser)
        assertEquals(GrantedMode.MODE_3483_9000, okResp.grantedMode)

        val errResp = QrContract.parseRegisterResponse("""{"id":1,"result":{"ok":0,"error":"Kun LAN"}}""")
        assertFalse(errResp.ok)
        assertEquals("Kun LAN", errResp.error)

        val uuid = QrContract.parseServerUuidResponse("""{"id":1,"result":{"_p2":"server-uuid-42"}}""")
        assertEquals("server-uuid-42", uuid)
    }

    @Test
    fun serializesAndDeserializesServerProfile() {
        val profile = ServerProfile(
            lanHost = "10.0.0.10",
            lanHttpPort = 9000,
            lanSlimPort = 3483,
            lanSshPort = 2222,
            ute = listOf(SshEndpoint("example.invalid", 10022)),
            serverKey = sampleServerKey(),
            serverUuid = "uuid-abc",
            sshUser = "trmmob1",
            grantedMode = GrantedMode.MODE_9000,
            isManualLanOnly = false
        )
        val roundtrip = ServerProfile.fromJson(profile.toJson())
        assertEquals(profile, roundtrip)
    }

    @Test
    fun acceptsBracketedIpv6EndpointsAndRejectsUnbracketedIpv6() {
        val json = """
            {
              "v": 1,
              "lanHost": "10.0.0.10",
              "lanHttpPort": 9000,
              "lanSlimPort": 3483,
              "lanSshPort": 2222,
              "ute": ["[2001:db8::1]:10022", "example.invalid:10443"],
              "serverKey": "${sampleServerKey()}",
              "serverUuid": "uuid-ipv6",
              "token": "token12345"
            }
        """.trimIndent()
        val payload = QrContract.parseQrJson(json)
        assertEquals("2001:db8::1", payload.ute[0].host)
        assertEquals("[2001:db8::1]:10022", payload.ute[0].toString())

        val profile = ServerProfile(
            lanHost = payload.lanHost,
            ute = payload.ute,
            serverKey = payload.serverKey,
            serverUuid = payload.serverUuid,
            sshUser = "trmmob1",
            grantedMode = GrantedMode.MODE_3483_9000
        )
        assertEquals(profile, ServerProfile.fromJson(profile.toJson()))

        try {
            QrContract.parseEndpoint("2001:db8::1:10022")
            fail("Skulle avvist IPv6 uten hakeparenteser")
        } catch (_: IllegalArgumentException) {
        }
    }
}
