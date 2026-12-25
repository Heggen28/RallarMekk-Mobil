package no.trm.mobil.lyrion

import no.trm.mobil.TestStringResources
import no.trm.mobil.player.AutoMenuCodec
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.BufferedInputStream
import java.io.Closeable
import java.net.InetAddress
import java.net.ServerSocket
import java.nio.charset.StandardCharsets
import java.util.concurrent.atomic.AtomicInteger

class Beta2FixesTest {

    private class MiniJsonRpcServer(
        private val handler: (String) -> String
    ) : Closeable {
        private val server = ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"))
        val port: Int get() = server.localPort
        @Volatile
        private var running = true
        private val thread = Thread {
            while (running) {
                val sock = try {
                    server.accept()
                } catch (_: Exception) {
                    break
                }
                try {
                    sock.use { s ->
                        s.soTimeout = 5_000
                        val inp = BufferedInputStream(s.getInputStream())
                        val headerBuf = StringBuilder()
                        var contentLength = 0
                        while (true) {
                            val line = readHeaderLine(inp) ?: break
                            if (line.isEmpty()) break
                            headerBuf.append(line).append('\n')
                            if (line.lowercase().startsWith("content-length:")) {
                                contentLength = line.substringAfter(":").trim().toIntOrNull() ?: 0
                            }
                        }
                        val bodyBytes = ByteArray(contentLength)
                        var readTotal = 0
                        while (readTotal < contentLength) {
                            val n = inp.read(bodyBytes, readTotal, contentLength - readTotal)
                            if (n <= 0) break
                            readTotal += n
                        }
                        val bodyStr = String(bodyBytes, 0, readTotal, StandardCharsets.UTF_8)
                        val respJson = handler(bodyStr)
                        val respBytes = respJson.toByteArray(StandardCharsets.UTF_8)
                        val out = s.getOutputStream()
                        val hdr = "HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: ${respBytes.size}\r\nConnection: close\r\n\r\n"
                        out.write(hdr.toByteArray(StandardCharsets.US_ASCII))
                        out.write(respBytes)
                        out.flush()
                    }
                } catch (_: Exception) {
                }
            }
        }.apply {
            isDaemon = true
            start()
        }

        private fun readHeaderLine(inp: BufferedInputStream): String? {
            val sb = StringBuilder()
            while (true) {
                val b = inp.read()
                if (b == -1) return if (sb.isEmpty()) null else sb.toString()
                if (b == '\n'.code) {
                    if (sb.isNotEmpty() && sb[sb.length - 1] == '\r') sb.setLength(sb.length - 1)
                    return sb.toString()
                }
                sb.append(b.toChar())
            }
        }

        override fun close() {
            running = false
            runCatching { server.close() }
            runCatching { thread.join(1_000) }
        }
    }

    @Test
    fun resolvePocketAccountNeverBorrowsAnotherPlayersAccountAndRespectsUserChoice() {
        MiniJsonRpcServer { body ->
            val req = JSONObject(body)
            val params = req.getJSONArray("params")
            val mac = params.getString(0)
            val cmd = params.getJSONArray(1)
            val c0 = cmd.optString(0)
            val c1 = cmd.optString(1)
            when {
                c0 == "trm" && c1 == "board" && mac == "02:00:00:00:00:01" ->
                    "{\"result\":{\"profile\":\"standard\",\"max_vol\":100,\"pocket_acc\":\"alice\",\"tiles_loop\":[]}}"
                c0 == "trm" && c1 == "board" ->
                    "{\"result\":{\"profile\":\"standard\",\"max_vol\":100,\"pocket_acc\":\"\",\"tiles_loop\":[]}}"
                c0 == "trm" && c1 == "pc_accounts" ->
                    "{\"result\":{\"accounts_loop\":[{\"id\":\"alice\",\"label\":\"Alice\"},{\"id\":\"bob\",\"label\":\"Bob\"}]}}"
                c0 == "serverstatus" ->
                    "{\"result\":{\"players_loop\":[{\"playerid\":\"02:00:00:00:00:01\",\"name\":\"Stue\"}]}}"
                else -> "{\"result\":{}}"
            }
        }.use { srv ->
            val client = LyrionRpcClient("http://127.0.0.1:${srv.port}/jsonrpc.js")
            client.fetchBoard("02:00:00:00:00:01", includeListenLater = false)
            assertEquals("alice", client.resolvePocketAccount("02:00:00:00:00:01"))
            assertTrue(client.hasBoardLockedPocketAccount("02:00:00:00:00:01"))

            assertEquals("", client.resolvePocketAccount("02:4c:11:22:33:44"))
            assertFalse(client.hasBoardLockedPocketAccount("02:4c:11:22:33:44"))

            client.setPreferredPocketAccountForMac("02:4c:11:22:33:44", "bob")
            assertEquals("bob", client.resolvePocketAccount("02:4c:11:22:33:44"))
            assertEquals("alice", client.resolvePocketAccount("02:00:00:00:00:01"))
        }
    }

    @Test
    fun fetchTidalLibrarySupportUsesBoundedLightweightProbeWithoutYearOrBatchStorm() {
        val callCount = AtomicInteger(0)
        MiniJsonRpcServer { body ->
            callCount.incrementAndGet()
            val req = JSONObject(body)
            val cmd = req.getJSONArray("params").getJSONArray(1)
            when (cmd.optString(0)) {
                "libraries" -> "{\"result\":{\"count\":0,\"libraries_loop\":[]}}"
                "albums" -> "{\"result\":{\"count\":2,\"albums_loop\":[{\"id\":\"1\",\"album\":\"Local\",\"artist\":\"Local Artist\",\"extid\":\"\"}]}}"
                else -> "{\"result\":{}}"
            }
        }.use { srv ->
            val client = LyrionRpcClient("http://127.0.0.1:${srv.port}/jsonrpc.js")
            assertEquals(false, client.fetchTidalLibrarySupport())
            assertTrue("Forventet maks 2 RPC-kall, fikk ${callCount.get()}", callCount.get() <= 2)
        }
    }

    @Test
    fun fetchBoardOnlyAppendsListenLaterTileWhenIncludeListenLaterIsTrue() {
        MiniJsonRpcServer {
            "{\"result\":{\"profile\":\"standard\",\"max_vol\":100,\"tiles_loop\":[{\"kind\":\"nrk_live\",\"ref\":\"p2\",\"name\":\"NRK P2\"}]}}"
        }.use { srv ->
            val client = LyrionRpcClient("http://127.0.0.1:${srv.port}/jsonrpc.js")
            val (_, withoutLl) = client.fetchBoard("02:00:00:00:00:01", includeListenLater = false)
            assertFalse(withoutLl.any { it.kind == "roon_listen_later" })

            val (_, withLl) = client.fetchBoard("02:00:00:00:00:01", includeListenLater = true)
            assertTrue(withLl.any { it.kind == "roon_listen_later" })
        }
    }

    @Test
    fun autoHomeTilesMaintainNineDistinctIdsAcrossAllFeatureCombinations() {
        for (strings in listOf(TestStringResources.nbAutoMenuStrings(), TestStringResources.enAutoMenuStrings())) {
            for (st in listOf(false, true)) {
                for (ll in listOf(false, true)) {
                    for (td in listOf(false, true)) {
                        val tiles = AutoMenuCodec.buildHomeTileSpecs(
                            persisted = null,
                            hasStorytel = st,
                            hasListenLater = ll,
                            hasTidal = td,
                            strings = strings
                        )
                        assertEquals(AutoMenuCodec.HOME_TILE_COUNT, tiles.size)
                        assertEquals(9, tiles.map { it.mediaId }.distinct().size)
                        assertEquals(ll, tiles.any { it.mediaId == AutoMenuCodec.FOLDER_ROON_LISTEN_LATER })
                        assertEquals(td, tiles.any { it.mediaId == AutoMenuCodec.FOLDER_TIDAL_LATEST })
                    }
                }
            }
        }
    }

    @Test
    fun stickyNextValuePreservesConfirmedTrueOnOfflineNullResponse() {
        assertTrue(StorytelSupport.nextValue(saved = true, answer = null))
        assertFalse(StorytelSupport.nextValue(saved = false, answer = null))
        assertTrue(StorytelSupport.nextValue(saved = false, answer = true))
        assertFalse(StorytelSupport.nextValue(saved = true, answer = false))
    }
}
