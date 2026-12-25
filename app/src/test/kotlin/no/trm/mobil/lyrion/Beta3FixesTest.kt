package no.trm.mobil.lyrion

import no.trm.mobil.TestStringResources
import no.trm.mobil.player.ArtworkTokenRegistry
import no.trm.mobil.player.AutoMenuCodec
import no.trm.mobil.ui.ArtworkCache
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.BufferedInputStream
import java.io.Closeable
import java.net.InetAddress
import java.net.ServerSocket
import java.nio.charset.StandardCharsets
import java.util.concurrent.atomic.AtomicBoolean

class Beta3FixesTest {

    private class MiniJsonRpcServer(
        private val handler: (String) -> String?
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
                        var contentLength = 0
                        while (true) {
                            val line = readHeaderLine(inp) ?: break
                            if (line.isEmpty()) break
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
                        val out = s.getOutputStream()
                        if (respJson == null) {
                            val hdr = "HTTP/1.1 503 Service Unavailable\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
                            out.write(hdr.toByteArray(StandardCharsets.US_ASCII))
                        } else {
                            val respBytes = respJson.toByteArray(StandardCharsets.UTF_8)
                            val hdr = "HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: ${respBytes.size}\r\nConnection: close\r\n\r\n"
                            out.write(hdr.toByteArray(StandardCharsets.US_ASCII))
                            out.write(respBytes)
                        }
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
    fun resolvePocketAccountPreservesChoiceDuringTransientOutageAndBlocksUnselectedMultiAccount() {
        val pcAccountsDown = AtomicBoolean(false)
        MiniJsonRpcServer { body ->
            val req = JSONObject(body)
            val cmd = req.getJSONArray("params").getJSONArray(1)
            val c0 = cmd.optString(0)
            val c1 = cmd.optString(1)
            when {
                c0 == "trm" && c1 == "board" ->
                    "{\"result\":{\"profile\":\"standard\",\"max_vol\":100,\"pocket_acc\":\"\",\"tiles_loop\":[]}}"
                c0 == "trm" && c1 == "pc_accounts" ->
                    if (pcAccountsDown.get()) null
                    else "{\"result\":{\"accounts_loop\":[{\"id\":\"alice\",\"label\":\"Alice\"},{\"id\":\"bob\",\"label\":\"Bob\"}]}}"
                else -> "{\"result\":{}}"
            }
        }.use { srv ->
            val client = LyrionRpcClient("http://127.0.0.1:${srv.port}/jsonrpc.js")
            val phoneMac = "02:00:00:00:00:01"

            assertTrue(client.needsPocketAccountSelection(phoneMac))
            assertTrue(client.fetchPocketEpisodes(phoneMac, "up_next").isEmpty())

            client.setPreferredPocketAccountForMac(phoneMac, "bob")
            assertEquals("bob", client.resolvePocketAccount(phoneMac))
            assertFalse(client.needsPocketAccountSelection(phoneMac))

            pcAccountsDown.set(true)
            assertEquals("bob", client.resolvePocketAccount(phoneMac))
        }
    }

    @Test
    fun artworkSsrfGuardsBlockPrivateRawHttpAndImageProxyTargets() {
        assertNull(LyrionFormatters.normalizeArtworkUrl("http://10.0.0.5/secret.png"))
        assertNull(LyrionFormatters.normalizeArtworkUrl("http://169.254.169.254/latest/meta-data/"))
        assertNull(LyrionFormatters.normalizeArtworkUrl("http://127.0.0.1:8080/admin"))
        val rfc1918C = listOf("192", "168", "50", "10").joinToString(".")
        assertNull(LyrionFormatters.normalizeArtworkUrl("http://$rfc1918C/cover.jpg"))
        assertNull(LyrionFormatters.normalizeArtworkUrl("http://172.16.0.5/cover.jpg"))
        assertNull(LyrionFormatters.imageProxyFallbackUrl("https://10.0.0.5/cover.jpg"))

        assertFalse(
            ArtworkTokenRegistry.isAllowedLoopbackArtworkPath(
                "/imageproxy/http%3A%2F%2F10.0.0.5%2Fadmin/image.png",
                null
            )
        )
        assertTrue(
            ArtworkTokenRegistry.isAllowedLoopbackArtworkPath(
                "/imageproxy/https%3A%2F%2Fstatic.pocketcasts.com%2Fdiscover%2Fimages%2F200%2Fabc.jpg/image.png",
                null
            )
        )
        assertTrue(ArtworkTokenRegistry.isAllowedLoopbackArtworkPath("/music/123/cover.jpg", null))
    }

    @Test
    fun verifySocketAddressRejectsPrivateOrUnpinnedAddresses() {
        val pinned = listOf(InetAddress.getByName("93.184.216.34"))
        assertTrue(ArtworkCache.verifySocketAddress(InetAddress.getByName("93.184.216.34"), "example.com", "example.com", pinned))
        assertFalse(ArtworkCache.verifySocketAddress(InetAddress.getByName("127.0.0.1"), "example.com", "example.com", pinned))
        assertFalse(ArtworkCache.verifySocketAddress(InetAddress.getByName("10.0.0.1"), "example.com", "example.com", pinned))
        assertFalse(ArtworkCache.verifySocketAddress(InetAddress.getByName("1.1.1.1"), "example.com", "example.com", pinned))
        assertFalse(ArtworkCache.verifySocketAddress(null, "example.com", "example.com", pinned))
    }

    @Test
    fun fetchTidalLibrarySupportReturnsNullOnNetworkFailure() {
        MiniJsonRpcServer { null }.use { srv ->
            val client = LyrionRpcClient("http://127.0.0.1:${srv.port}/jsonrpc.js")
            assertNull(client.fetchTidalLibrarySupport())
        }
    }

    @Test
    fun autoMenuUsesLocalListenLaterTileAndDynamicRootSubtitle() {
        val nbStrings = TestStringResources.nbAutoMenuStrings()
        val enStrings = TestStringResources.enAutoMenuStrings()

        for (strings in listOf(nbStrings, enStrings)) {
            val tiles = AutoMenuCodec.buildHomeTileSpecs(
                persisted = null,
                hasStorytel = false,
                hasListenLater = true,
                hasTidal = true,
                strings = strings
            )
            val ll = tiles.first { it.mediaId == AutoMenuCodec.FOLDER_ROON_LISTEN_LATER }
            assertEquals("local://tile/listen_later", ll.imageUrl)
        }

        val rootsNoTidalNoLlNb = AutoMenuCodec.buildRootFolderSpecs(
            hasStorytel = false,
            hasListenLater = false,
            hasTidal = false,
            strings = nbStrings
        )
        val subNb = rootsNoTidalNoLlNb.first { it.mediaId == AutoMenuCodec.FOLDER_HOME_TILES }.subtitle
        assertFalse(subNb.contains("TIDAL"))
        assertFalse(subNb.contains("Listen Later"))
        assertTrue(subNb.contains("Bibliotek"))

        val rootsNoTidalNoLlEn = AutoMenuCodec.buildRootFolderSpecs(
            hasStorytel = false,
            hasListenLater = false,
            hasTidal = false,
            strings = enStrings
        )
        val subEn = rootsNoTidalNoLlEn.first { it.mediaId == AutoMenuCodec.FOLDER_HOME_TILES }.subtitle
        assertFalse(subEn.contains("TIDAL"))
        assertFalse(subEn.contains("Listen Later"))
        assertTrue(subEn.contains("Library"))
    }
}
