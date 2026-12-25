package no.trm.mobil.lyrion

import no.trm.mobil.ui.RoonController
import no.trm.mobil.ui.RoonUiState
import org.json.JSONException
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.io.BufferedInputStream
import java.io.Closeable
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.nio.charset.StandardCharsets
import java.util.concurrent.CopyOnWriteArrayList

class PocketCastsDel3Test {

    private data class RecordedRpc(
        val playerMac: String,
        val cmd: List<String>
    )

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

    private fun parseRpc(body: String): RecordedRpc {
        val req = JSONObject(body)
        val params = req.getJSONArray("params")
        val mac = params.optString(0, "")
        val cmdArr = params.getJSONArray(1)
        val cmd = mutableListOf<String>()
        for (i in 0 until cmdArr.length()) {
            cmd.add(cmdArr.opt(i)?.toString().orEmpty())
        }
        return RecordedRpc(playerMac = mac, cmd = cmd)
    }

    private fun assertThrowsResultError(expectedMessage: String, block: () -> Unit) {
        try {
            block()
            fail("Expected IOException with message '$expectedMessage'")
        } catch (e: IOException) {
            assertEquals(expectedMessage, e.message)
        }
    }

    @Before
    fun setUp() {
        LyrionRpcClient.clearSharedPocketAccountState()
    }

    @After
    fun tearDown() {
        LyrionRpcClient.clearSharedPocketAccountState()
    }

    // 1. PocketCastsLibrarySupport & fetchPocketCastsLibrarySupport()

    @Test
    fun fetchPocketCastsLibrarySupportChecksCanPcPlaylistsAndReturnsTrueFalseNull() {
        val recorded = CopyOnWriteArrayList<RecordedRpc>()

        assertEquals("har_pocket_bibliotek", PocketCastsLibrarySupport.KEY_AVAILABLE)
        assertTrue(StorytelSupport.nextValue(saved = true, answer = null))
        assertFalse(StorytelSupport.nextValue(saved = false, answer = null))
        assertTrue(StorytelSupport.nextValue(saved = false, answer = true))
        assertFalse(StorytelSupport.nextValue(saved = true, answer = false))

        MiniJsonRpcServer { body ->
            recorded.add(parseRpc(body))
            """{"result":{"_can":1}}"""
        }.use { srv ->
            val client = LyrionRpcClient("http://127.0.0.1:${srv.port}/jsonrpc.js")
            assertEquals(true, client.fetchPocketCastsLibrarySupport())
            assertEquals(1, recorded.size)
            assertEquals("", recorded[0].playerMac)
            assertEquals(listOf("can", "trm", "pc_playlists", "?"), recorded[0].cmd)
        }

        MiniJsonRpcServer {
            """{"result":{"_can":0}}"""
        }.use { srv ->
            val client = LyrionRpcClient("http://127.0.0.1:${srv.port}/jsonrpc.js")
            assertEquals(false, client.fetchPocketCastsLibrarySupport())
        }

        MiniJsonRpcServer {
            """{"result":{"error":"Server unavailable"}}"""
        }.use { srv ->
            val client = LyrionRpcClient("http://127.0.0.1:${srv.port}/jsonrpc.js")
            assertNull(client.fetchPocketCastsLibrarySupport())
        }

        MiniJsonRpcServer { null }.use { srv ->
            val client = LyrionRpcClient("http://127.0.0.1:${srv.port}/jsonrpc.js")
            assertNull(client.fetchPocketCastsLibrarySupport())
        }
    }

    @Test
    fun roonUiStateDel3DefaultsAndCanUsePocketLibraryGating() {
        val defaults = RoonUiState()
        assertFalse(defaults.pocketLibrarySupported)
        assertFalse(defaults.pocketHasPlus)
        assertTrue(defaults.pocketFolders.isEmpty())
        assertTrue(defaults.pocketRootPodcasts.isEmpty())
        assertNull(defaults.pocketActiveFolder)
        assertFalse(defaults.pocketFolderLoading)
        assertNull(defaults.pocketFolderError)
        assertTrue(defaults.pocketPlaylists.isEmpty())
        assertFalse(defaults.pocketPlaylistsLoading)
        assertNull(defaults.pocketPlaylistsError)
        assertNull(defaults.pocketActivePlaylist)
        assertFalse(defaults.pocketPlaylistLoading)
        assertNull(defaults.pocketPlaylistError)
        assertFalse(defaults.pocketListHasMore)
        assertFalse(defaults.pocketListLoadingMore)
        assertFalse(defaults.canUsePocketLibrary)

        val enabled = defaults.copy(
            pocketLibrarySupported = true,
            pocketRightsAllowed = true,
            needsPocketAccountSelection = false,
            activePocketAccountId = "alice"
        )
        assertTrue(enabled.canUsePocketLibrary)
        assertFalse(enabled.copy(pocketLibrarySupported = false).canUsePocketLibrary)
        assertFalse(enabled.copy(pocketRightsAllowed = false).canUsePocketLibrary)
        assertFalse(enabled.copy(needsPocketAccountSelection = true).canUsePocketLibrary)
        assertFalse(enabled.copy(activePocketAccountId = "").canUsePocketLibrary)
        assertFalse(enabled.copy(activePocketAccountId = "   ").canUsePocketLibrary)
    }

    // 2. fetchPocketEpisodeDetails nullable vs present fields

    @Test
    fun fetchPocketEpisodeDetailsParsesFullMetadataWhenFieldsArePresent() {
        val mac = "aa:bb:cc:dd:ee:31"
        val podUuid = "pod-syntax-1"
        val epUuid = "ep-syntax-101"

        MiniJsonRpcServer { body ->
            val rpc = parseRpc(body)
            when (rpc.cmd.getOrNull(1)) {
                "board" -> """{"result":{"pocket_acc":"alice","tiles_loop":[]}}"""
                "pc_episode_info" ->
                    """{
                        "result": {
                            "uuid": "$epUuid",
                            "podcast_uuid": "$podUuid",
                            "title": "TypeScript Deep Dive",
                            "podcast_title": "Syntax",
                            "published": "2026-12-20T12:00:00Z",
                            "duration": 1800,
                            "pos": 300,
                            "status": 2,
                            "starred": 1,
                            "archived": 0,
                            "show_notes": "Deep dive into TypeScript.",
                            "has_show_notes": 1
                        }
                    }"""
                else -> """{"result":{}}"""
            }
        }.use { srv ->
            val client = LyrionRpcClient("http://127.0.0.1:${srv.port}/jsonrpc.js")
            val details = client.fetchPocketEpisodeDetails(mac, podUuid, epUuid)

            assertEquals(epUuid, details.uuid)
            assertEquals(podUuid, details.podcastUuid)
            assertEquals("TypeScript Deep Dive", details.title)
            assertEquals("Syntax", details.podcastTitle)
            assertEquals("2026-12-20T12:00:00Z", details.published)
            assertEquals(1800, details.durationSec)
            assertEquals(300, details.posSec)
            assertEquals(2, details.status)
            assertEquals(true, details.starred)
            assertEquals(false, details.archived)
            assertEquals("Deep dive into TypeScript.", details.showNotes)
            assertTrue(details.hasShowNotes)
        }
    }

    @Test
    fun fetchPocketEpisodeDetailsParsesOmittedAndNullStateFieldsAsNullNotZeroOrFalse() {
        val mac = "aa:bb:cc:dd:ee:32"
        val podUuid = "pod-syntax-2"
        val epOmitted = "ep-omitted"
        val epExplicitNull = "ep-explicit-null"

        MiniJsonRpcServer { body ->
            val rpc = parseRpc(body)
            when (rpc.cmd.getOrNull(1)) {
                "board" -> """{"result":{"pocket_acc":"alice","tiles_loop":[]}}"""
                "pc_episode_info" ->
                    if (rpc.cmd.contains("uuid:$epOmitted")) {
                        """{
                            "result": {
                                "uuid": "$epOmitted",
                                "podcast_uuid": "$podUuid",
                                "title": "Omitted State Episode",
                                "podcast_title": "Syntax",
                                "published": "2026-12-21T10:00:00Z",
                                "show_notes": "Only show notes returned.",
                                "has_show_notes": 1
                            }
                        }"""
                    } else {
                        """{
                            "result": {
                                "uuid": "$epExplicitNull",
                                "podcast_uuid": "$podUuid",
                                "title": "Explicit Null State Episode",
                                "podcast_title": "Syntax",
                                "published": "2026-12-21T11:00:00Z",
                                "duration": null,
                                "pos": null,
                                "status": null,
                                "starred": null,
                                "archived": null
                            }
                        }"""
                    }
                else -> """{"result":{}}"""
            }
        }.use { srv ->
            val client = LyrionRpcClient("http://127.0.0.1:${srv.port}/jsonrpc.js")

            val omitted = client.fetchPocketEpisodeDetails(mac, podUuid, epOmitted)
            assertEquals(epOmitted, omitted.uuid)
            assertEquals("Omitted State Episode", omitted.title)
            assertNull(omitted.durationSec)
            assertNull(omitted.posSec)
            assertNull(omitted.status)
            assertNull(omitted.starred)
            assertNull(omitted.archived)
            assertTrue(omitted.hasShowNotes)

            val explicitNull = client.fetchPocketEpisodeDetails(mac, podUuid, epExplicitNull)
            assertEquals(epExplicitNull, explicitNull.uuid)
            assertNull(explicitNull.durationSec)
            assertNull(explicitNull.posSec)
            assertNull(explicitNull.status)
            assertNull(explicitNull.starred)
            assertNull(explicitNull.archived)
            assertFalse(explicitNull.hasShowNotes)
        }
    }

    // 3. PocketDiscoverLocalizer & PocketFolderColors

    @Test
    fun pocketDiscoverLocalizerFixesLovedByGrammarAndDetectsIncompleteRecommendationHeadings() {
        assertEquals(
            "Likt av lyttere av Syntax",
            PocketDiscoverLocalizer.localizeHeading("Loved by listeners of Syntax", true)
        )
        assertEquals(
            "Loved by listeners of Syntax",
            PocketDiscoverLocalizer.localizeHeading("Loved by listeners of Syntax", false)
        )
        assertEquals(
            "Fordi du liker Syntax",
            PocketDiscoverLocalizer.localizeHeading("Because you like Syntax", true)
        )
        assertEquals(
            "Because you like Syntax",
            PocketDiscoverLocalizer.localizeHeading("Because you like Syntax", false)
        )

        assertTrue(PocketDiscoverLocalizer.isIncompleteRecommendationHeading("Loved by listeners of"))
        assertTrue(PocketDiscoverLocalizer.isIncompleteRecommendationHeading("  loved by listeners of  "))
        assertTrue(PocketDiscoverLocalizer.isIncompleteRecommendationHeading("Because you like"))
        assertTrue(PocketDiscoverLocalizer.isIncompleteRecommendationHeading("BECAUSE YOU LIKE"))
        assertTrue(PocketDiscoverLocalizer.isIncompleteRecommendationHeading("Likt av lyttere på"))
        assertTrue(PocketDiscoverLocalizer.isIncompleteRecommendationHeading("Fordi du liker"))
        assertFalse(PocketDiscoverLocalizer.isIncompleteRecommendationHeading("Fordi du liker Syntax"))

        assertFalse(PocketDiscoverLocalizer.isIncompleteRecommendationHeading("Loved by listeners of Syntax"))
        assertFalse(PocketDiscoverLocalizer.isIncompleteRecommendationHeading("Because you like Syntax"))
        assertFalse(PocketDiscoverLocalizer.isIncompleteRecommendationHeading("Featured"))
        assertFalse(PocketDiscoverLocalizer.isIncompleteRecommendationHeading(""))
        assertFalse(PocketDiscoverLocalizer.isIncompleteRecommendationHeading("   "))
    }

    @Test
    fun pocketFolderColorsWrapsSafelyForDarkAndLightPalettes() {
        assertEquals(PocketFolderColors.argb(0, dark = true), PocketFolderColors.argb(12, dark = true))
        assertEquals(PocketFolderColors.argb(11, dark = true), PocketFolderColors.argb(-1, dark = true))
        assertEquals(PocketFolderColors.argb(0, dark = false), PocketFolderColors.argb(12, dark = false))
        assertEquals(PocketFolderColors.argb(11, dark = false), PocketFolderColors.argb(-1, dark = false))
        assertTrue(PocketFolderColors.argb(0, dark = true) != PocketFolderColors.argb(0, dark = false))
    }

    // 4. fetchPocketListPage for "starred" and "history"

    @Test
    fun fetchPocketListPageSupportsStarredAndHistoryPaginationAndEpisodeFields() {
        val recorded = CopyOnWriteArrayList<RecordedRpc>()
        val mac = "aa:bb:cc:dd:ee:33"

        MiniJsonRpcServer { body ->
            val rpc = parseRpc(body)
            recorded.add(rpc)
            when (rpc.cmd.getOrNull(1)) {
                "board" -> """{"result":{"pocket_acc":"alice","tiles_loop":[]}}"""
                "pc_list" -> {
                    val tab = rpc.cmd.firstOrNull { it.startsWith("tab:") }?.substringAfter(":")
                    val offset = rpc.cmd.firstOrNull { it.startsWith("offset:") }?.substringAfter(":")?.toIntOrNull() ?: 0
                    when {
                        tab == "starred" && offset == 0 ->
                            """{
                                "result": {
                                    "total": 3,
                                    "offset": 0,
                                    "has_more": 1,
                                    "items_loop": [
                                        {
                                            "uuid": "star-ep-1",
                                            "podcast_uuid": "pod-1",
                                            "title": "Starred One",
                                            "podcast_title": "Syntax",
                                            "url": "https://cdn.example.com/star-1.mp3",
                                            "pos": 120,
                                            "duration": 1800,
                                            "status": 2,
                                            "starred": 1,
                                            "archived": 0,
                                            "published": "2026-12-18T08:00:00Z"
                                        },
                                        {
                                            "uuid": "star-ep-2",
                                            "podcast_uuid": "pod-2",
                                            "title": "Starred Two",
                                            "podcast_title": "The Changelog",
                                            "url": "https://cdn.example.com/star-2.mp3",
                                            "pos": 0,
                                            "duration": 3600,
                                            "status": 1,
                                            "starred": 1,
                                            "archived": 0,
                                            "published": "2026-12-17T08:00:00Z"
                                        }
                                    ]
                                }
                            }"""
                        tab == "starred" && offset == 2 ->
                            """{
                                "result": {
                                    "total": 3,
                                    "offset": 2,
                                    "has_more": 0,
                                    "items_loop": [
                                        {
                                            "uuid": "star-ep-3",
                                            "podcast_uuid": "pod-3",
                                            "title": "Starred Three",
                                            "podcast_title": "LINUX Unplugged",
                                            "url": "https://cdn.example.com/star-3.mp3",
                                            "pos": 4200,
                                            "duration": 4200,
                                            "status": 3,
                                            "starred": 1,
                                            "archived": 1,
                                            "published": "2026-12-16T08:00:00Z"
                                        }
                                    ]
                                }
                            }"""
                        tab == "history" ->
                            """{
                                "result": {
                                    "total": 1,
                                    "offset": 0,
                                    "has_more": 0,
                                    "items_loop": [
                                        {
                                            "uuid": "hist-ep-1",
                                            "podcast_uuid": "pod-1",
                                            "title": "Recently Played",
                                            "podcast_title": "Syntax",
                                            "url": "https://cdn.example.com/hist-1.mp3",
                                            "pos": 1500,
                                            "duration": 1500,
                                            "status": 3,
                                            "starred": 0,
                                            "archived": 0,
                                            "published": "2026-12-15T08:00:00Z"
                                        }
                                    ]
                                }
                            }"""
                        else -> """{"result":{"total":0,"offset":0,"has_more":0,"items_loop":[]}}"""
                    }
                }
                else -> """{"result":{}}"""
            }
        }.use { srv ->
            val client = LyrionRpcClient("http://127.0.0.1:${srv.port}/jsonrpc.js")

            val starPage1 = client.fetchPocketListPage(mac, tab = "starred", offset = 0, limit = 2)
            assertEquals(3, starPage1.total)
            assertEquals(0, starPage1.offset)
            assertTrue(starPage1.hasMore)
            assertEquals(2, starPage1.items.size)
            assertEquals("star-ep-1", starPage1.items[0].uuid)
            assertEquals("Syntax", starPage1.items[0].podcastTitle)
            assertEquals(120, starPage1.items[0].posSec)
            assertEquals(1800, starPage1.items[0].durationSec)
            assertEquals(2, starPage1.items[0].status)
            assertTrue(starPage1.items[0].starred)
            assertFalse(starPage1.items[0].archived)

            val starPage2 = client.fetchPocketListPage(mac, tab = "starred", offset = 2, limit = 2)
            assertEquals(3, starPage2.total)
            assertEquals(2, starPage2.offset)
            assertFalse(starPage2.hasMore)
            assertEquals(1, starPage2.items.size)
            assertEquals("star-ep-3", starPage2.items[0].uuid)
            assertEquals(3, starPage2.items[0].status)
            assertTrue(starPage2.items[0].starred)
            assertTrue(starPage2.items[0].archived)

            val historyPage = client.fetchPocketListPage(mac, tab = "history", offset = 0, limit = 40)
            assertEquals(1, historyPage.total)
            assertEquals(0, historyPage.offset)
            assertFalse(historyPage.hasMore)
            assertEquals(1, historyPage.items.size)
            assertEquals("hist-ep-1", historyPage.items[0].uuid)
            assertEquals("Recently Played", historyPage.items[0].title)
            assertEquals(3, historyPage.items[0].status)
            assertFalse(historyPage.items[0].starred)

            val listRpcs = recorded.filter { it.cmd.getOrNull(1) == "pc_list" }
            assertEquals(3, listRpcs.size)
            assertEquals(listOf("trm", "pc_list", "tab:starred", "offset:0", "limit:2", "acc:alice"), listRpcs[0].cmd)
            assertEquals(listOf("trm", "pc_list", "tab:starred", "offset:2", "limit:2", "acc:alice"), listRpcs[1].cmd)
            assertEquals(listOf("trm", "pc_list", "tab:history", "offset:0", "limit:40", "acc:alice"), listRpcs[2].cmd)
        }
    }

    // 5. fetchPocketFolders & fetchPocketFolderPodcasts

    @Test
    fun fetchPocketFoldersHandlesFreeAndPlusTiersWithFoldersAndRootPodcasts() {
        val recorded = CopyOnWriteArrayList<RecordedRpc>()
        val macFree = "aa:bb:cc:dd:ee:34"
        val macPlus = "aa:bb:cc:dd:ee:35"

        MiniJsonRpcServer { body ->
            val rpc = parseRpc(body)
            recorded.add(rpc)
            when (rpc.cmd.getOrNull(1)) {
                "board" -> """{"result":{"pocket_acc":"alice","tiles_loop":[]}}"""
                "pc_folders" ->
                    if (rpc.playerMac == macFree) {
                        """{
                            "result": {
                                "has_plus": 0,
                                "tier": "free",
                                "folders_loop": [],
                                "root_podcasts_loop": [
                                    {
                                        "uuid": "pod-root-1",
                                        "title": "Syntax",
                                        "author": "Wes Bos & Scott Tolinski",
                                        "image": "https://static.pocketcasts.com/discover/images/200/pod-root-1.jpg"
                                    }
                                ]
                            }
                        }"""
                    } else {
                        """{
                            "result": {
                                "has_plus": 1,
                                "tier": "plus",
                                "folders_loop": [
                                    {
                                        "uuid": "folder-tech",
                                        "name": "Teknologi",
                                        "color": 5,
                                        "podcast_count": 4,
                                        "sort_position": 0,
                                        "podcasts_sort_type": 2,
                                        "image": "https://static.pocketcasts.com/discover/images/200/folder-tech.jpg"
                                    },
                                    {
                                        "uuid": "folder-news",
                                        "name": "Nyheter",
                                        "color": 1,
                                        "count": 2,
                                        "sort_position": 1,
                                        "podcasts_sort_type": 1
                                    }
                                ],
                                "root_podcasts_loop": [
                                    {
                                        "uuid": "pod-root-2",
                                        "title": "The Changelog",
                                        "author": "Changelog Media"
                                    }
                                ]
                            }
                        }"""
                    }
                else -> """{"result":{}}"""
            }
        }.use { srv ->
            val client = LyrionRpcClient("http://127.0.0.1:${srv.port}/jsonrpc.js")

            val freeOverview = client.fetchPocketFolders(macFree)
            assertFalse(freeOverview.hasPlus)
            assertEquals("free", freeOverview.tier)
            assertTrue(freeOverview.folders.isEmpty())
            assertEquals(1, freeOverview.rootPodcasts.size)
            assertEquals("pod-root-1", freeOverview.rootPodcasts[0].uuid)
            assertEquals("Syntax", freeOverview.rootPodcasts[0].title)
            assertEquals("Wes Bos & Scott Tolinski", freeOverview.rootPodcasts[0].author)

            val plusOverview = client.fetchPocketFolders(macPlus)
            assertTrue(plusOverview.hasPlus)
            assertEquals("plus", plusOverview.tier)
            assertEquals(2, plusOverview.folders.size)
            assertEquals("folder-tech", plusOverview.folders[0].uuid)
            assertEquals("Teknologi", plusOverview.folders[0].name)
            assertEquals(5, plusOverview.folders[0].color)
            assertEquals(4, plusOverview.folders[0].podcastCount)
            assertEquals(0, plusOverview.folders[0].sortPosition)
            assertEquals(2, plusOverview.folders[0].podcastsSortType)
            assertEquals(
                "https://static.pocketcasts.com/discover/images/200/folder-tech.jpg",
                plusOverview.folders[0].imageUrl
            )
            assertEquals("folder-news", plusOverview.folders[1].uuid)
            assertEquals(2, plusOverview.folders[1].podcastCount)
            assertEquals(1, plusOverview.rootPodcasts.size)
            assertEquals("pod-root-2", plusOverview.rootPodcasts[0].uuid)

            val folderRpcs = recorded.filter { it.cmd.getOrNull(1) == "pc_folders" }
            assertEquals(2, folderRpcs.size)
            assertEquals(listOf("trm", "pc_folders", "acc:alice"), folderRpcs[0].cmd)
            assertEquals(listOf("trm", "pc_folders", "acc:alice"), folderRpcs[1].cmd)
        }
    }

    @Test
    fun fetchPocketFolderPodcastsSupportsPagination() {
        val recorded = CopyOnWriteArrayList<RecordedRpc>()
        val mac = "aa:bb:cc:dd:ee:36"
        val folderUuid = "folder-tech"

        MiniJsonRpcServer { body ->
            val rpc = parseRpc(body)
            recorded.add(rpc)
            when (rpc.cmd.getOrNull(1)) {
                "board" -> """{"result":{"pocket_acc":"alice","tiles_loop":[]}}"""
                "pc_folders" -> {
                    val offset = rpc.cmd.firstOrNull { it.startsWith("offset:") }?.substringAfter(":")?.toIntOrNull() ?: 0
                    if (offset == 0) {
                        """{
                            "result": {
                                "folder_uuid": "$folderUuid",
                                "folder_name": "Teknologi",
                                "color": 5,
                                "total": 3,
                                "has_more": 1,
                                "podcasts_loop": [
                                    {"uuid": "pod-1", "title": "Syntax", "author": "Wes & Scott"},
                                    {"uuid": "pod-2", "title": "The Changelog", "author": "Changelog"}
                                ]
                            }
                        }"""
                    } else {
                        """{
                            "result": {
                                "folder_uuid": "$folderUuid",
                                "folder_name": "Teknologi",
                                "color": 5,
                                "total": 3,
                                "has_more": 0,
                                "podcasts_loop": [
                                    {"uuid": "pod-3", "title": "LINUX Unplugged", "author": "Jupiter Broadcasting"}
                                ]
                            }
                        }"""
                    }
                }
                else -> """{"result":{}}"""
            }
        }.use { srv ->
            val client = LyrionRpcClient("http://127.0.0.1:${srv.port}/jsonrpc.js")

            val page1 = client.fetchPocketFolderPodcasts(mac, folderUuid, offset = 0, limit = 2)
            assertEquals(folderUuid, page1.folderUuid)
            assertEquals("Teknologi", page1.folderName)
            assertEquals(5, page1.color)
            assertEquals(3, page1.total)
            assertTrue(page1.hasMore)
            assertEquals(listOf("pod-1", "pod-2"), page1.podcasts.map { it.uuid })

            val page2 = client.fetchPocketFolderPodcasts(mac, folderUuid, offset = 2, limit = 2)
            assertEquals(3, page2.total)
            assertFalse(page2.hasMore)
            assertEquals(listOf("pod-3"), page2.podcasts.map { it.uuid })

            val rpcs = recorded.filter { it.cmd.getOrNull(1) == "pc_folders" }
            assertEquals(2, rpcs.size)
            assertEquals(
                listOf("trm", "pc_folders", "folder_uuid:$folderUuid", "offset:0", "limit:2", "acc:alice"),
                rpcs[0].cmd
            )
            assertEquals(
                listOf("trm", "pc_folders", "folder_uuid:$folderUuid", "offset:2", "limit:2", "acc:alice"),
                rpcs[1].cmd
            )
        }
    }

    // 6. Folder CRUD mutations: create, rename, delete (confirm:1), move (folder & Home/null)

    @Test
    fun folderMutationsSendExactWireCommandsIncludingConfirmOnDeleteAndNullForHome() {
        val recorded = CopyOnWriteArrayList<RecordedRpc>()
        val mac = "aa:bb:cc:dd:ee:37"

        MiniJsonRpcServer { body ->
            val rpc = parseRpc(body)
            recorded.add(rpc)
            when (rpc.cmd.getOrNull(1)) {
                "board" -> """{"result":{"pocket_acc":"alice","tiles_loop":[]}}"""
                "pc_folder" -> {
                    when (rpc.cmd.getOrNull(2)) {
                        "create" ->
                            """{
                                "result": {
                                    "folder_uuid": "folder-new-1",
                                    "name": "Dev",
                                    "color": 3,
                                    "podcast_count": 2,
                                    "sort_position": 4
                                }
                            }"""
                        "rename" ->
                            if (rpc.cmd.contains("folder_uuid:folder-fail")) """{"result":{"ok":0}}"""
                            else """{"result":{"ok":1}}"""
                        "delete" ->
                            if (rpc.cmd.contains("confirm:1")) """{"result":{"ok":1}}"""
                            else """{"result":{"ok":0}}"""
                        "move" -> """{"result":{"ok":1}}"""
                        else -> """{"result":{"ok":0}}"""
                    }
                }
                else -> """{"result":{}}"""
            }
        }.use { srv ->
            val client = LyrionRpcClient("http://127.0.0.1:${srv.port}/jsonrpc.js")

            val created = client.createPocketFolder(
                mac = mac,
                name = "  Dev  ",
                color = 3,
                podcastUuids = listOf("pod-1", "pod-2", "pod-1")
            )
            assertEquals("folder-new-1", created.uuid)
            assertEquals("Dev", created.name)
            assertEquals(3, created.color)
            assertEquals(2, created.podcastCount)
            assertEquals(4, created.sortPosition)

            val createdEmpty = client.createPocketFolder(mac = mac, name = "Empty", color = 0)
            assertEquals("folder-new-1", createdEmpty.uuid)

            assertTrue(client.renamePocketFolder(mac, "folder-new-1", "Development", color = 7))
            assertTrue(client.renamePocketFolder(mac, "folder-new-1", "Dev Only", color = null))
            assertFalse(client.renamePocketFolder(mac, "folder-fail", "Nope"))

            assertTrue(client.deletePocketFolder(mac, "folder-new-1"))

            assertTrue(client.movePocketPodcastsToFolder(mac, listOf("pod-1", "pod-2"), "folder-tech"))
            assertTrue(client.movePocketPodcastsToFolder(mac, listOf("pod-1"), null))
            assertFalse(client.movePocketPodcastsToFolder(mac, emptyList(), "folder-tech"))

            val folderRpcs = recorded.filter { it.cmd.getOrNull(1) == "pc_folder" }
            assertEquals(8, folderRpcs.size)

            assertEquals(
                listOf("trm", "pc_folder", "create", "name:Dev", "color:3", "podcasts:pod-1,pod-2", "acc:alice"),
                folderRpcs[0].cmd
            )
            assertEquals(
                listOf("trm", "pc_folder", "create", "name:Empty", "color:0", "acc:alice"),
                folderRpcs[1].cmd
            )
            assertEquals(
                listOf("trm", "pc_folder", "rename", "folder_uuid:folder-new-1", "name:Development", "color:7", "acc:alice"),
                folderRpcs[2].cmd
            )
            assertEquals(
                listOf("trm", "pc_folder", "rename", "folder_uuid:folder-new-1", "name:Dev Only", "acc:alice"),
                folderRpcs[3].cmd
            )
            assertEquals(
                listOf("trm", "pc_folder", "rename", "folder_uuid:folder-fail", "name:Nope", "acc:alice"),
                folderRpcs[4].cmd
            )
            // Explicitly assert confirm:1 is sent on delete
            assertEquals(
                listOf("trm", "pc_folder", "delete", "folder_uuid:folder-new-1", "confirm:1", "acc:alice"),
                folderRpcs[5].cmd
            )
            assertTrue(folderRpcs[5].cmd.contains("confirm:1"))

            // Move to folder UUID
            assertEquals(
                listOf("trm", "pc_folder", "move", "podcasts:pod-1,pod-2", "folder_uuid:folder-tech", "acc:alice"),
                folderRpcs[6].cmd
            )
            // Move to Home (null -> empty folder_uuid)
            assertEquals(
                listOf("trm", "pc_folder", "move", "podcasts:pod-1", "folder_uuid:", "acc:alice"),
                folderRpcs[7].cmd
            )
        }
    }

    // 7. fetchPocketPlaylists & fetchPocketPlaylistEpisodes

    @Test
    fun fetchPocketPlaylistsAndEpisodesParseSmartAndManualFlagsWithPagination() {
        val recorded = CopyOnWriteArrayList<RecordedRpc>()
        val mac = "aa:bb:cc:dd:ee:38"

        MiniJsonRpcServer { body ->
            val rpc = parseRpc(body)
            recorded.add(rpc)
            when (rpc.cmd.getOrNull(1)) {
                "board" -> """{"result":{"pocket_acc":"alice","tiles_loop":[]}}"""
                "pc_playlists" -> {
                    val plUuid = rpc.cmd.firstOrNull { it.startsWith("uuid:") }?.substringAfter(":")
                    val offset = rpc.cmd.firstOrNull { it.startsWith("offset:") }?.substringAfter(":")?.toIntOrNull() ?: 0
                    when {
                        plUuid == null ->
                            """{
                                "result": {
                                    "playlists_loop": [
                                        {
                                            "uuid": "pl-smart-1",
                                            "title": "Korte episoder",
                                            "manual": 0,
                                            "icon_id": 4,
                                            "sort_type": 1,
                                            "all_podcasts": 1,
                                            "starred": 0,
                                            "filter_hours": 168,
                                            "filter_duration": 1,
                                            "longer_than": 5,
                                            "shorter_than": 25
                                        },
                                        {
                                            "uuid": "pl-manual-1",
                                            "title": "Helgeliste",
                                            "manual": 1,
                                            "icon_id": 9,
                                            "sort_type": 3,
                                            "all_podcasts": 0,
                                            "starred": 1
                                        }
                                    ]
                                }
                            }"""
                        plUuid == "pl-smart-1" && offset == 0 ->
                            """{
                                "result": {
                                    "uuid": "pl-smart-1",
                                    "title": "Korte episoder",
                                    "manual": 0,
                                    "total": 2,
                                    "has_more": 1,
                                    "episodes_loop": [
                                        {
                                            "uuid": "ep-short-1",
                                            "podcast_uuid": "pod-1",
                                            "title": "Quick Tip #1",
                                            "podcast_title": "Syntax",
                                            "url": "https://cdn.example.com/short-1.mp3",
                                            "pos": 0,
                                            "duration": 900,
                                            "status": 1,
                                            "starred": 0,
                                            "archived": 0
                                        }
                                    ]
                                }
                            }"""
                        plUuid == "pl-smart-1" && offset == 1 ->
                            """{
                                "result": {
                                    "uuid": "pl-smart-1",
                                    "title": "Korte episoder",
                                    "manual": 0,
                                    "total": 2,
                                    "has_more": 0,
                                    "episodes_loop": [
                                        {
                                            "uuid": "ep-short-2",
                                            "podcast_uuid": "pod-1",
                                            "title": "Quick Tip #2",
                                            "podcast_title": "Syntax",
                                            "url": "https://cdn.example.com/short-2.mp3",
                                            "pos": 300,
                                            "duration": 1200,
                                            "status": 2,
                                            "starred": 1,
                                            "archived": 0
                                        }
                                    ]
                                }
                            }"""
                        plUuid == "pl-manual-1" ->
                            """{
                                "result": {
                                    "uuid": "pl-manual-1",
                                    "title": "Helgeliste",
                                    "manual": 1,
                                    "total": 1,
                                    "has_more": 0,
                                    "episodes_loop": [
                                        {
                                            "uuid": "ep-man-1",
                                            "podcast_uuid": "pod-2",
                                            "title": "Long Interview",
                                            "podcast_title": "The Changelog",
                                            "url": "https://cdn.example.com/man-1.mp3",
                                            "pos": 0,
                                            "duration": 5400,
                                            "status": 1,
                                            "starred": 1,
                                            "archived": 0
                                        }
                                    ]
                                }
                            }"""
                        else -> """{"result":{"episodes_loop":[]}}"""
                    }
                }
                else -> """{"result":{}}"""
            }
        }.use { srv ->
            val client = LyrionRpcClient("http://127.0.0.1:${srv.port}/jsonrpc.js")

            val playlists = client.fetchPocketPlaylists(mac)
            assertEquals(2, playlists.size)

            val smart = playlists[0]
            assertEquals("pl-smart-1", smart.uuid)
            assertEquals("Korte episoder", smart.title)
            assertFalse(smart.manual)
            assertEquals(4, smart.iconId)
            assertEquals(1, smart.sortType)
            assertTrue(smart.allPodcasts)
            assertFalse(smart.starred)
            assertEquals(168, smart.filterHours)
            assertTrue(smart.filterDuration)
            assertEquals(5, smart.longerThan)
            assertEquals(25, smart.shorterThan)

            val manual = playlists[1]
            assertEquals("pl-manual-1", manual.uuid)
            assertEquals("Helgeliste", manual.title)
            assertTrue(manual.manual)
            assertEquals(9, manual.iconId)
            assertEquals(3, manual.sortType)
            assertFalse(manual.allPodcasts)
            assertTrue(manual.starred)

            val smartPage1 = client.fetchPocketPlaylistEpisodes(mac, "pl-smart-1", offset = 0, limit = 1)
            assertEquals("pl-smart-1", smartPage1.uuid)
            assertEquals("Korte episoder", smartPage1.title)
            assertFalse(smartPage1.manual)
            assertEquals(2, smartPage1.total)
            assertTrue(smartPage1.hasMore)
            assertEquals(1, smartPage1.episodes.size)
            assertEquals("ep-short-1", smartPage1.episodes[0].uuid)

            val smartPage2 = client.fetchPocketPlaylistEpisodes(mac, "pl-smart-1", offset = 1, limit = 1)
            assertEquals(2, smartPage2.total)
            assertFalse(smartPage2.hasMore)
            assertEquals(1, smartPage2.episodes.size)
            assertEquals("ep-short-2", smartPage2.episodes[0].uuid)
            assertTrue(smartPage2.episodes[0].starred)

            val manualDetail = client.fetchPocketPlaylistEpisodes(mac, "pl-manual-1", offset = 0, limit = 40)
            assertEquals("pl-manual-1", manualDetail.uuid)
            assertEquals("Helgeliste", manualDetail.title)
            assertTrue(manualDetail.manual)
            assertEquals(1, manualDetail.total)
            assertFalse(manualDetail.hasMore)
            assertEquals("ep-man-1", manualDetail.episodes[0].uuid)

            val plRpcs = recorded.filter { it.cmd.getOrNull(1) == "pc_playlists" }
            assertEquals(4, plRpcs.size)
            assertEquals(listOf("trm", "pc_playlists", "acc:alice"), plRpcs[0].cmd)
            assertEquals(listOf("trm", "pc_playlists", "uuid:pl-smart-1", "offset:0", "limit:1", "acc:alice"), plRpcs[1].cmd)
            assertEquals(listOf("trm", "pc_playlists", "uuid:pl-smart-1", "offset:1", "limit:1", "acc:alice"), plRpcs[2].cmd)
            assertEquals(listOf("trm", "pc_playlists", "uuid:pl-manual-1", "offset:0", "limit:40", "acc:alice"), plRpcs[3].cmd)
        }
    }

    // 8. result.error -> IOException across all Del 3 RPCs

    @Test
    fun resultErrorThrowsIoExceptionAcrossAllDel3RpcMethods() {
        val mac = "aa:bb:cc:dd:ee:39"
        val errMsg = "Pocket Casts: Plus subscription required"

        MiniJsonRpcServer { body ->
            val rpc = parseRpc(body)
            when (rpc.cmd.getOrNull(1)) {
                "board" -> """{"result":{"pocket_acc":"alice","tiles_loop":[]}}"""
                else -> """{"result":{"error":"$errMsg"}}"""
            }
        }.use { srv ->
            val client = LyrionRpcClient("http://127.0.0.1:${srv.port}/jsonrpc.js")

            assertThrowsResultError(errMsg) {
                client.fetchPocketListPage(mac, "starred")
            }
            assertThrowsResultError(errMsg) {
                client.fetchPocketListPage(mac, "history")
            }
            assertThrowsResultError(errMsg) {
                client.fetchPocketFolders(mac)
            }
            assertThrowsResultError(errMsg) {
                client.fetchPocketFolderPodcasts(mac, "folder-1")
            }
            assertThrowsResultError(errMsg) {
                client.createPocketFolder(mac, "New Folder", color = 2)
            }
            assertThrowsResultError(errMsg) {
                client.renamePocketFolder(mac, "folder-1", "Renamed")
            }
            assertThrowsResultError(errMsg) {
                client.deletePocketFolder(mac, "folder-1")
            }
            assertThrowsResultError(errMsg) {
                client.movePocketPodcastsToFolder(mac, listOf("pod-1"), "folder-1")
            }
            assertThrowsResultError(errMsg) {
                client.fetchPocketPlaylists(mac)
            }
            assertThrowsResultError(errMsg) {
                client.fetchPocketPlaylistEpisodes(mac, "pl-1")
            }
        }
    }

    // 9. Personal account isolation for Del 3 RPCs

    @Test
    fun personalAccountIsolationBlocksUnselectedMultiAccountForDel3ReadsAndMutations() {
        val recorded = CopyOnWriteArrayList<RecordedRpc>()
        val mac = "aa:bb:cc:dd:ee:40"

        MiniJsonRpcServer { body ->
            val rpc = parseRpc(body)
            recorded.add(rpc)
            when (rpc.cmd.getOrNull(1)) {
                "board" -> """{"result":{"profile":"standard","pocket_acc":"","tiles_loop":[]}}"""
                "pc_accounts" ->
                    """{"result":{"accounts_loop":[{"id":"alice","label":"Alice"},{"id":"bob","label":"Bob"}]}}"""
                else -> """{"result":{"ok":1}}"""
            }
        }.use { srv ->
            val client = LyrionRpcClient("http://127.0.0.1:${srv.port}/jsonrpc.js")

            val starredPage = client.fetchPocketListPage(mac, "starred")
            assertTrue(starredPage.items.isEmpty())
            assertFalse(starredPage.hasMore)

            val foldersOverview = client.fetchPocketFolders(mac)
            assertFalse(foldersOverview.hasPlus)
            assertTrue(foldersOverview.folders.isEmpty())
            assertTrue(foldersOverview.rootPodcasts.isEmpty())

            val folderDetail = client.fetchPocketFolderPodcasts(mac, "folder-1")
            assertTrue(folderDetail.podcasts.isEmpty())
            assertFalse(folderDetail.hasMore)

            assertTrue(client.fetchPocketPlaylists(mac).isEmpty())

            val playlistDetail = client.fetchPocketPlaylistEpisodes(mac, "pl-1")
            assertTrue(playlistDetail.episodes.isEmpty())
            assertFalse(playlistDetail.hasMore)

            try {
                client.createPocketFolder(mac, "Blocked")
                fail("Expected IOException on createPocketFolder when account is unresolved")
            } catch (_: IOException) {
            }
            try {
                client.renamePocketFolder(mac, "folder-1", "Blocked")
                fail("Expected IOException on renamePocketFolder when account is unresolved")
            } catch (_: IOException) {
            }
            try {
                client.deletePocketFolder(mac, "folder-1")
                fail("Expected IOException on deletePocketFolder when account is unresolved")
            } catch (_: IOException) {
            }
            try {
                client.movePocketPodcastsToFolder(mac, listOf("pod-1"), "folder-1")
                fail("Expected IOException on movePocketPodcastsToFolder when account is unresolved")
            } catch (_: IOException) {
            }

            val forbidden = setOf("pc_list", "pc_folders", "pc_folder", "pc_playlists")
            assertTrue(
                "No Del 3 Pocket Casts RPC should be sent when account is unresolved",
                recorded.none { it.cmd.getOrNull(1) in forbidden }
            )
        }
    }

    // 10. Smart Filter notices: download_only & limited (scanned_podcasts / total_podcasts)

    @Test
    fun fetchPocketPlaylistsAndDetailParseDownloadOnlyAndLimitedNoticeFields() {
        val mac = "aa:bb:cc:dd:ee:41"

        MiniJsonRpcServer { body ->
            val rpc = parseRpc(body)
            when (rpc.cmd.getOrNull(1)) {
                "board" -> """{"result":{"pocket_acc":"alice","tiles_loop":[]}}"""
                "pc_playlists" -> {
                    val plUuid = rpc.cmd.firstOrNull { it.startsWith("uuid:") }?.substringAfter(":")
                    when (plUuid) {
                        null ->
                            """{
                                "result": {
                                    "playlists_loop": [
                                        {
                                            "uuid": "pl-dl-only",
                                            "title": "Downloaded",
                                            "manual": 0,
                                            "download_only": 1
                                        },
                                        {
                                            "uuid": "pl-limited",
                                            "title": "All Unplayed",
                                            "manual": 0,
                                            "download_only": 0
                                        }
                                    ]
                                }
                            }"""
                        "pl-dl-only" ->
                            """{
                                "result": {
                                    "uuid": "pl-dl-only",
                                    "title": "Downloaded",
                                    "manual": 0,
                                    "download_only": 1,
                                    "total": 0,
                                    "has_more": 0,
                                    "episodes_loop": []
                                }
                            }"""
                        "pl-limited" ->
                            """{
                                "result": {
                                    "uuid": "pl-limited",
                                    "title": "All Unplayed",
                                    "manual": 0,
                                    "download_only": 0,
                                    "limited": 1,
                                    "scanned_podcasts": 25,
                                    "total_podcasts": 82,
                                    "total": 1,
                                    "has_more": 0,
                                    "episodes_loop": [
                                        {
                                            "uuid": "ep-lim-1",
                                            "podcast_uuid": "pod-1",
                                            "title": "Episode One",
                                            "podcast_title": "Syntax",
                                            "url": "https://cdn.example.com/lim-1.mp3",
                                            "pos": 0,
                                            "duration": 1200,
                                            "status": 1,
                                            "starred": 0,
                                            "archived": 0
                                        }
                                    ]
                                }
                            }"""
                        else -> """{"result":{"episodes_loop":[]}}"""
                    }
                }
                else -> """{"result":{}}"""
            }
        }.use { srv ->
            val client = LyrionRpcClient("http://127.0.0.1:${srv.port}/jsonrpc.js")

            val summaries = client.fetchPocketPlaylists(mac)
            assertEquals(2, summaries.size)
            assertTrue(summaries[0].downloadOnly)
            assertFalse(summaries[1].downloadOnly)

            val dlDetail = client.fetchPocketPlaylistEpisodes(mac, "pl-dl-only")
            assertTrue(dlDetail.downloadOnly)
            assertFalse(dlDetail.limited)
            assertEquals(0, dlDetail.scannedPodcasts)
            assertEquals(0, dlDetail.totalPodcasts)
            assertTrue(dlDetail.episodes.isEmpty())

            val limitedDetail = client.fetchPocketPlaylistEpisodes(mac, "pl-limited")
            assertFalse(limitedDetail.downloadOnly)
            assertTrue(limitedDetail.limited)
            assertEquals(25, limitedDetail.scannedPodcasts)
            assertEquals(82, limitedDetail.totalPodcasts)
            assertEquals(1, limitedDetail.episodes.size)
            assertEquals("ep-lim-1", limitedDetail.episodes[0].uuid)
        }
    }

    // 11. Partial / truncated JSON and HTTP errors surface explicit errors rather than empty lists

    @Test
    fun partialJsonAndHttpErrorsSurfaceExplicitExceptionsInsteadOfEmptyLists() {
        val mac = "aa:bb:cc:dd:ee:42"

        MiniJsonRpcServer { body ->
            val rpc = parseRpc(body)
            when (rpc.cmd.getOrNull(1)) {
                "board" -> """{"result":{"pocket_acc":"alice","tiles_loop":[]}}"""
                "pc_playlists" ->
                    if (rpc.cmd.any { it.startsWith("uuid:") }) """{"result":{"uuid":"pl-1","episodes_loop":[{"uuid":"ep"""
                    else """{"result":{"playlists_loop":["""
                "pc_folders" -> null // HTTP 503
                else -> """{"result":{}}"""
            }
        }.use { srv ->
            val client = LyrionRpcClient("http://127.0.0.1:${srv.port}/jsonrpc.js")

            try {
                client.fetchPocketPlaylists(mac)
                fail("Expected exception on truncated pc_playlists JSON")
            } catch (e: Throwable) {
                assertTrue("Expected JSONException or IOException, got ${e.javaClass.name}", e is JSONException || e is IOException)
            }

            try {
                client.fetchPocketPlaylistEpisodes(mac, "pl-1")
                fail("Expected exception on truncated pc_playlists detail JSON")
            } catch (e: Throwable) {
                assertTrue("Expected JSONException or IOException, got ${e.javaClass.name}", e is JSONException || e is IOException)
            }

            try {
                client.fetchPocketFolders(mac)
                fail("Expected IOException on HTTP 503 from pc_folders")
            } catch (e: IOException) {
                assertTrue(e.message.orEmpty().contains("503"))
            }
        }
    }

    // 12. e2b1e21 regression: keep posSec when unarchiving an in-progress episode on playNext / playLast

    @Test
    fun queuingArchivedInProgressEpisodeKeepsPositionWhileFinishedEpisodeResets() {
        val archivedInProgress = PocketEpisode(
            uuid = "ep-in-prog",
            podcastUuid = "pod-1",
            title = "Halfway Done",
            podcastTitle = "Syntax",
            url = "https://cdn.example.com/in-prog.mp3",
            posSec = 642,
            durationSec = 1800,
            imagePath = null,
            status = 2,
            archived = true
        )
        val finishedEp = archivedInProgress.copy(
            uuid = "ep-finished",
            title = "All Done",
            posSec = 1800,
            status = 3,
            archived = true
        )
        val otherEp = archivedInProgress.copy(
            uuid = "ep-other",
            title = "Untouched",
            posSec = 300,
            status = 2,
            archived = true
        )

        for (op in listOf(PocketUpNextOp.PLAY_NEXT, PocketUpNextOp.PLAY_LAST)) {
            val patchedInProg = RoonController.patchQueuedPocketEpisode(op, archivedInProgress, archivedInProgress)
            assertFalse("Archived in-progress episode should be unarchived on $op", patchedInProg.archived)
            assertEquals("Status must stay in-progress (2) on $op", 2, patchedInProg.status)
            assertEquals("posSec must be preserved on $op", 642, patchedInProg.posSec)

            val patchedFinished = RoonController.patchQueuedPocketEpisode(op, finishedEp, finishedEp)
            assertFalse("Finished episode should be unarchived on $op", patchedFinished.archived)
            assertEquals("Finished episode should reset to unplayed (1) on $op", 1, patchedFinished.status)
            assertEquals("Finished episode posSec should reset to 0 on $op", 0, patchedFinished.posSec)

            val untouchedOther = RoonController.patchQueuedPocketEpisode(op, archivedInProgress, otherEp)
            assertEquals(otherEp, untouchedOther)

            val detailsInProg = PocketEpisodeDetails(
                uuid = archivedInProgress.uuid,
                podcastUuid = archivedInProgress.podcastUuid,
                title = archivedInProgress.title,
                podcastTitle = archivedInProgress.podcastTitle,
                published = "",
                durationSec = 1800,
                posSec = 642,
                status = 2,
                starred = false,
                archived = true
            )
            val patchedDetailsInProg = RoonController.patchQueuedPocketEpisodeDetails(op, archivedInProgress, detailsInProg)
            assertEquals(false, patchedDetailsInProg.archived)
            assertEquals(2, patchedDetailsInProg.status)
            assertEquals(642, patchedDetailsInProg.posSec)

            val detailsFinished = detailsInProg.copy(uuid = finishedEp.uuid, posSec = 1800, status = 3, archived = true)
            val patchedDetailsFinished = RoonController.patchQueuedPocketEpisodeDetails(op, finishedEp, detailsFinished)
            assertEquals(false, patchedDetailsFinished.archived)
            assertEquals(1, patchedDetailsFinished.status)
            assertEquals(0, patchedDetailsFinished.posSec)
        }

        // Non-queue operations (e.g., REMOVE) must never mutate episode state
        val afterRemove = RoonController.patchQueuedPocketEpisode(PocketUpNextOp.REMOVE, archivedInProgress, archivedInProgress)
        assertEquals(archivedInProgress, afterRemove)
    }

    @Test
    fun repeatedRowsFromTheServerAreShownOnce() {
        val ep = """{"uuid":"e1","podcast_uuid":"p1","title":"One"}"""
        val other = """{"uuid":"e2","podcast_uuid":"p1","title":"Two"}"""
        val pod = """{"uuid":"p1","title":"Pod"}"""
        val item = """{"item_type":"podcast","uuid":"p1","title":"Pod"}"""
        MiniJsonRpcServer { body ->
            val result = when {
                body.contains("pc_accounts") -> """{"accounts_loop":[{"id":"a1","label":"A"}]}"""
                body.contains("pc_discover_list") -> """{"items_loop":[$item,$item]}"""
                body.contains("pc_playlists") -> """{"uuid":"pl1","episodes_loop":[$ep,$ep,$other]}"""
                body.contains("pc_pod") -> """{"uuid":"p1","title":"Pod","episodes_loop":[$ep,$other,$ep]}"""
                body.contains("pc_search") -> """{"podcasts_loop":[$pod,$pod],"episodes_loop":[$ep,$ep]}"""
                body.contains("tab:subs") -> """{"items_loop":[$pod,$pod]}"""
                body.contains("pc_list") -> """{"items_loop":[$ep,$other,$ep]}"""
                else -> "{}"
            }
            """{"id":1,"result":$result}"""
        }.use { server ->
            val rpc = LyrionRpcClient("http://127.0.0.1:${server.port}/jsonrpc.js")
            val mac = "00:11:22:33:44:55"
            val both = listOf("e1", "e2")
            assertEquals(both, rpc.fetchPocketListPage(mac, "history").items.map { it.uuid })
            assertEquals(both, rpc.fetchPocketPlaylistEpisodes(mac, "pl1").episodes.map { it.uuid })
            assertEquals(both, rpc.fetchPocketPodcastDetail(mac, "p1").episodes.map { it.uuid })
            assertEquals(1, rpc.fetchPocketSubscriptions(mac).size)
            assertEquals(1, rpc.fetchPocketDiscoverList(mac, "s1").items.size)
            val search = rpc.searchPocketCasts(mac, "one")
            assertEquals(1, search.podcasts.size)
            assertEquals(1, search.episodes.size)
        }
    }
}
