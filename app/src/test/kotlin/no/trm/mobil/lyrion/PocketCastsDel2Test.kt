package no.trm.mobil.lyrion

import no.trm.mobil.ui.RoonUiState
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

class PocketCastsDel2Test {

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

    // 1. "Gjør først" #2 — result.error handling & RoonUiState gating

    @Test
    fun resultErrorThrowsIoExceptionWithExactMessageAcrossAllPocketCastsRpcMethods() {
        val mac = "aa:bb:cc:dd:ee:10"
        val errMsg = "Pocket Casts: Authentication expired for account"

        MiniJsonRpcServer { body ->
            val rpc = parseRpc(body)
            when (rpc.cmd.getOrNull(1)) {
                "board" -> """{"result":{"pocket_acc":"alice","tiles_loop":[]}}"""
                else -> """{"result":{"error":"$errMsg"}}"""
            }
        }.use { srv ->
            val client = LyrionRpcClient("http://127.0.0.1:${srv.port}/jsonrpc.js")
            val sampleEp = PocketEpisode(
                uuid = "23829870-57b7-458e-9974-589bd0a1150e",
                podcastUuid = "70d13d50-9efe-0130-1b90-723c91aeae46",
                title = "Cooking for other cooks (Interview)",
                podcastTitle = "The Changelog",
                url = "https://cdn.changelog.com/uploads/podcast/696/the-changelog-696.mp3",
                posSec = 0,
                durationSec = 6200,
                imagePath = null
            )

            assertThrowsResultError(errMsg) {
                client.fetchPocketEpisodes(mac, "upnext")
            }
            assertThrowsResultError(errMsg) {
                client.fetchPocketEpisodesPage(mac, "new")
            }
            assertThrowsResultError(errMsg) {
                client.fetchPocketSubscriptions(mac)
            }
            assertThrowsResultError(errMsg) {
                client.fetchPocketPodcastDetail(mac, sampleEp.podcastUuid)
            }
            assertThrowsResultError(errMsg) {
                client.searchPocketCasts(mac, "changelog")
            }
            assertThrowsResultError(errMsg) {
                client.fetchPocketDiscover(mac, region = "no")
            }
            assertThrowsResultError(errMsg) {
                client.fetchPocketDiscoverList(mac, sourceId = "trending_no")
            }
            assertThrowsResultError(errMsg) {
                client.fetchPocketEpisodeDetails(mac, sampleEp.podcastUuid, sampleEp.uuid)
            }
            assertThrowsResultError(errMsg) {
                client.mutatePocketUpNext(mac, PocketUpNextOp.PLAY_NEXT, ep = sampleEp)
            }
            assertThrowsResultError(errMsg) {
                client.setPocketEpisodeState(mac, sampleEp.podcastUuid, sampleEp.uuid, played = true)
            }
            assertThrowsResultError(errMsg) {
                client.setPocketSubscription(mac, sampleEp.podcastUuid, subscribe = true)
            }
        }
    }

    @Test
    fun capabilityChecksReturnNullAndRightsReturnsTrueOnResultErrorAndNetworkFailure() {
        val mac = "aa:bb:cc:dd:ee:11"

        MiniJsonRpcServer {
            """{"result":{"error":"Pocket Casts: Upstream unavailable"}}"""
        }.use { srv ->
            val client = LyrionRpcClient("http://127.0.0.1:${srv.port}/jsonrpc.js")
            assertNull(client.fetchPocketCastsExploreSupport())
            assertNull(client.fetchPocketCastsActionsSupport())
            assertNull(client.fetchStorytelSupport())
            assertTrue(client.fetchPocketRightsAllowed(mac))
        }

        MiniJsonRpcServer { null }.use { srv ->
            val client = LyrionRpcClient("http://127.0.0.1:${srv.port}/jsonrpc.js")
            assertNull(client.fetchPocketCastsExploreSupport())
            assertNull(client.fetchPocketCastsActionsSupport())
            assertNull(client.fetchStorytelSupport())
            assertTrue(client.fetchPocketRightsAllowed(mac))
        }
    }

    @Test
    fun roonUiStateErrorDefaultsAndCanManagePocketEpisodesGating() {
        val defaults = RoonUiState()
        assertNull(defaults.pocketError)
        assertNull(defaults.pocketSearchError)
        assertNull(defaults.pocketDiscoverError)
        assertNull(defaults.pocketDiscoverListError)
        assertNull(defaults.pocketPodcastError)
        assertNull(defaults.pocketEpisodeDetailError)
        assertFalse(defaults.pocketPodcastIncludeArchived)
        assertNull(defaults.selectedPocketEpisode)
        assertNull(defaults.pocketEpisodeDetails)
        assertFalse(defaults.isPocketEpisodeDetailLoading)
        assertFalse(defaults.isPocketActionBusy)
        assertFalse(defaults.canManagePocketEpisodes)

        val enabled = defaults.copy(
            pocketActionsSupported = true,
            pocketRightsAllowed = true,
            needsPocketAccountSelection = false,
            activePocketAccountId = "alice"
        )
        assertTrue(enabled.canManagePocketEpisodes)

        assertFalse(enabled.copy(pocketActionsSupported = false).canManagePocketEpisodes)
        assertFalse(enabled.copy(pocketRightsAllowed = false).canManagePocketEpisodes)
        assertFalse(enabled.copy(needsPocketAccountSelection = true).canManagePocketEpisodes)
        assertFalse(enabled.copy(activePocketAccountId = "").canManagePocketEpisodes)
        assertFalse(enabled.copy(activePocketAccountId = "   ").canManagePocketEpisodes)
    }

    // 2. Del 2 Capability & Episode Details

    @Test
    fun fetchPocketCastsActionsSupportChecksCanPcEpStateAndHandlesZeroOneAndError() {
        val recorded = CopyOnWriteArrayList<RecordedRpc>()

        MiniJsonRpcServer { body ->
            recorded.add(parseRpc(body))
            """{"result":{"_can":1}}"""
        }.use { srv ->
            val client = LyrionRpcClient("http://127.0.0.1:${srv.port}/jsonrpc.js")
            assertEquals(true, client.fetchPocketCastsActionsSupport())
            assertEquals(1, recorded.size)
            assertEquals("", recorded[0].playerMac)
            assertEquals(listOf("can", "trm", "pc_ep_state", "?"), recorded[0].cmd)
        }

        MiniJsonRpcServer {
            """{"result":{"_can":0}}"""
        }.use { srv ->
            val client = LyrionRpcClient("http://127.0.0.1:${srv.port}/jsonrpc.js")
            assertEquals(false, client.fetchPocketCastsActionsSupport())
        }

        MiniJsonRpcServer { null }.use { srv ->
            val client = LyrionRpcClient("http://127.0.0.1:${srv.port}/jsonrpc.js")
            assertNull(client.fetchPocketCastsActionsSupport())
        }
    }

    @Test
    fun fetchPocketEpisodeDetailsParsesRecordedChangelogShowNotesAndChapters() {
        val recorded = CopyOnWriteArrayList<RecordedRpc>()
        val mac = "aa:bb:cc:dd:ee:12"
        val podUuid = "70d13d50-9efe-0130-1b90-723c91aeae46"
        val epUuid = "23829870-57b7-458e-9974-589bd0a1150e"
        val showNotesSnippet = "Building dev tools is like cooking for other cooks. It better be good."

        MiniJsonRpcServer { body ->
            val rpc = parseRpc(body)
            recorded.add(rpc)
            when (rpc.cmd.getOrNull(1)) {
                "board" -> """{"result":{"pocket_acc":"alice","tiles_loop":[]}}"""
                "pc_episode_info" ->
                    """{
                        "result": {
                            "uuid": "$epUuid",
                            "podcast_uuid": "$podUuid",
                            "title": "Cooking for other cooks (Interview)",
                            "podcast_title": "The Changelog",
                            "published": "2026-12-17T20:00:00Z",
                            "duration": 6200,
                            "pos": 1221,
                            "status": 2,
                            "starred": 1,
                            "archived": 0,
                            "show_notes": "$showNotesSnippet",
                            "has_show_notes": 1,
                            "chapters_loop": [
                                {"title": "Welcome to The Changelog", "start": 0},
                                {"title": "Sponsor: Parallel", "start": 63},
                                {"title": "Lucas is back!", "start": 175},
                                {"title": "Cooking for other cooks", "start": 1221},
                                {"title": "Closing thoughts and stuff", "start": 6139}
                            ]
                        }
                    }"""
                else -> """{"result":{}}"""
            }
        }.use { srv ->
            val client = LyrionRpcClient("http://127.0.0.1:${srv.port}/jsonrpc.js")
            val details = client.fetchPocketEpisodeDetails(mac, podUuid, epUuid)

            assertEquals(epUuid, details.uuid)
            assertEquals(podUuid, details.podcastUuid)
            assertEquals("Cooking for other cooks (Interview)", details.title)
            assertEquals("The Changelog", details.podcastTitle)
            assertEquals("2026-12-17T20:00:00Z", details.published)
            assertEquals(6200, details.durationSec)
            assertEquals(1221, details.posSec)
            assertEquals(2, details.status)
            assertEquals(true, details.starred)
            assertEquals(false, details.archived)
            assertEquals("https://static.pocketcasts.com/discover/images/200/$podUuid.jpg", details.imagePath)
            assertEquals(showNotesSnippet, details.showNotes)
            assertTrue(details.hasShowNotes)
            assertEquals(
                listOf(
                    ChapterItem("Welcome to The Changelog", 0),
                    ChapterItem("Sponsor: Parallel", 63),
                    ChapterItem("Lucas is back!", 175),
                    ChapterItem("Cooking for other cooks", 1221),
                    ChapterItem("Closing thoughts and stuff", 6139)
                ),
                details.chapters
            )

            val infoRpc = recorded.first { it.cmd.getOrNull(1) == "pc_episode_info" }
            assertEquals(mac, infoRpc.playerMac)
            assertEquals(
                listOf("trm", "pc_episode_info", "uuid:$epUuid", "podcast:$podUuid", "acc:alice"),
                infoRpc.cmd
            )
        }
    }

    @Test
    fun fetchPocketEpisodeDetailsParsesRecordedLinuxUnpluggedExternalChaptersAndDerivedHasShowNotes() {
        val mac = "aa:bb:cc:dd:ee:13"
        val podUuid = "e4ada7c0-e6ed-0130-499d-723c91aeae46"
        val epUuid = "8f40745a-5b9a-4f8d-a262-4e2051b64159"

        MiniJsonRpcServer { body ->
            val rpc = parseRpc(body)
            when (rpc.cmd.getOrNull(1)) {
                "board" -> """{"result":{"pocket_acc":"alice","tiles_loop":[]}}"""
                "pc_episode_info" ->
                    """{
                        "result": {
                            "uuid": "$epUuid",
                            "podcast_uuid": "$podUuid",
                            "title": "698: It Was The Best of Times",
                            "podcast_title": "LINUX Unplugged",
                            "published": "2026-12-20T18:00:00Z",
                            "duration": 4400,
                            "pos": 0,
                            "status": 1,
                            "starred": 0,
                            "archived": 1,
                            "image": "https://static.pocketcasts.com/discover/images/400/$podUuid.jpg",
                            "show_notes": "Episode notes for LINUX Unplugged 698.",
                            "chapters_loop": [
                                {"title": "Intro", "start": 0},
                                {"title": "Housekeeping", "start": 71},
                                {"title": "Best Of", "start": 233},
                                {"title": "Shout-Outs", "start": 3688},
                                {"title": "Outro", "start": 4261}
                            ]
                        }
                    }"""
                else -> """{"result":{}}"""
            }
        }.use { srv ->
            val client = LyrionRpcClient("http://127.0.0.1:${srv.port}/jsonrpc.js")
            val details = client.fetchPocketEpisodeDetails(mac, podUuid, epUuid)

            assertEquals("698: It Was The Best of Times", details.title)
            assertEquals("LINUX Unplugged", details.podcastTitle)
            assertEquals(1, details.status)
            assertEquals(false, details.starred)
            assertEquals(true, details.archived)
            assertTrue(details.hasShowNotes)
            assertEquals("https://static.pocketcasts.com/discover/images/400/$podUuid.jpg", details.imagePath)
            assertEquals(
                listOf(
                    ChapterItem("Intro", 0),
                    ChapterItem("Housekeeping", 71),
                    ChapterItem("Best Of", 233),
                    ChapterItem("Shout-Outs", 3688),
                    ChapterItem("Outro", 4261)
                ),
                details.chapters
            )
        }
    }

    // 3. Del 2 Up Next (mutatePocketUpNext)

    @Test
    fun mutatePocketUpNextSendsExactRpcParamsForAllOperationsAndReturnsOk() {
        val recorded = CopyOnWriteArrayList<RecordedRpc>()
        val mac = "aa:bb:cc:dd:ee:14"
        val podUuid = "70d13d50-9efe-0130-1b90-723c91aeae46"
        val ep = PocketEpisode(
            uuid = "23829870-57b7-458e-9974-589bd0a1150e",
            podcastUuid = podUuid,
            title = "Cooking for other cooks (Interview)",
            podcastTitle = "The Changelog",
            url = "https://cdn.changelog.com/uploads/podcast/696/the-changelog-696.mp3",
            posSec = 0,
            durationSec = 6200,
            imagePath = null,
            published = "2026-12-17T20:00:00Z"
        )

        MiniJsonRpcServer { body ->
            val rpc = parseRpc(body)
            recorded.add(rpc)
            when (rpc.cmd.getOrNull(1)) {
                "board" -> """{"result":{"pocket_acc":"alice","tiles_loop":[]}}"""
                "pc_upnext" ->
                    if (rpc.cmd.contains("uuid:ep-fail")) """{"result":{"ok":0}}"""
                    else """{"result":{"ok":1}}"""
                else -> """{"result":{}}"""
            }
        }.use { srv ->
            val client = LyrionRpcClient("http://127.0.0.1:${srv.port}/jsonrpc.js")

            assertTrue(client.mutatePocketUpNext(mac, PocketUpNextOp.PLAY_NEXT, ep = ep))
            assertTrue(client.mutatePocketUpNext(mac, PocketUpNextOp.PLAY_LAST, ep = ep.copy(url = "")))
            assertTrue(client.mutatePocketUpNext(mac, PocketUpNextOp.REMOVE, episodeUuid = "ep-1"))
            assertTrue(client.mutatePocketUpNext(mac, PocketUpNextOp.MOVE, episodeUuid = "ep-2", dir = "UP", toIndex = 0))
            assertTrue(client.mutatePocketUpNext(mac, PocketUpNextOp.REORDER, uuids = listOf("ep1", "ep2", "ep3")))
            assertTrue(client.mutatePocketUpNext(mac, PocketUpNextOp.CLEAR, confirm = true))
            assertFalse(client.mutatePocketUpNext(mac, PocketUpNextOp.REMOVE, episodeUuid = "ep-fail"))

            val upNextRpcs = recorded.filter { it.cmd.getOrNull(1) == "pc_upnext" }
            assertEquals(7, upNextRpcs.size)

            assertEquals(
                listOf(
                    "trm", "pc_upnext", "op:play_next",
                    "uuid:${ep.uuid}",
                    "podcast:$podUuid",
                    "title:${ep.title}",
                    "url:${ep.url}",
                    "published:${ep.published}",
                    "acc:alice"
                ),
                upNextRpcs[0].cmd
            )
            assertEquals(
                listOf(
                    "trm", "pc_upnext", "op:play_last",
                    "uuid:${ep.uuid}",
                    "podcast:$podUuid",
                    "title:${ep.title}",
                    "published:${ep.published}",
                    "acc:alice"
                ),
                upNextRpcs[1].cmd
            )
            assertEquals(
                listOf("trm", "pc_upnext", "op:remove", "uuid:ep-1", "acc:alice"),
                upNextRpcs[2].cmd
            )
            assertEquals(
                listOf("trm", "pc_upnext", "op:move", "uuid:ep-2", "to_index:0", "dir:up", "acc:alice"),
                upNextRpcs[3].cmd
            )
            assertEquals(
                listOf("trm", "pc_upnext", "op:reorder", "uuids:ep1,ep2,ep3", "acc:alice"),
                upNextRpcs[4].cmd
            )
            assertEquals(
                listOf("trm", "pc_upnext", "op:clear", "confirm:1", "acc:alice"),
                upNextRpcs[5].cmd
            )
        }
    }

    // 4. Del 2 Episode State (setPocketEpisodeState) & includeArchived / status parsing

    @Test
    fun setPocketEpisodeStateSendsExactFlagsAndParsesResult() {
        val recorded = CopyOnWriteArrayList<RecordedRpc>()
        val mac = "aa:bb:cc:dd:ee:15"
        val podUuid = "70d13d50-9efe-0130-1b90-723c91aeae46"
        val epUuid = "23829870-57b7-458e-9974-589bd0a1150e"

        MiniJsonRpcServer { body ->
            val rpc = parseRpc(body)
            recorded.add(rpc)
            when (rpc.cmd.getOrNull(1)) {
                "board" -> """{"result":{"pocket_acc":"alice","tiles_loop":[]}}"""
                "pc_ep_state" -> {
                    val isPlayed = rpc.cmd.contains("played:1")
                    val isStarred = rpc.cmd.contains("starred:1")
                    val isArchived = rpc.cmd.contains("archived:1")
                    val statusVal = if (isPlayed) 3 else 1
                    """{
                        "result": {
                            "ok": 1,
                            "uuid": "$epUuid",
                            "podcast_uuid": "$podUuid",
                            "status": $statusVal,
                            "pos": ${if (isPlayed) 6200 else 0},
                            "starred": ${if (isStarred) 1 else 0},
                            "archived": ${if (isArchived) 1 else 0}
                        }
                    }"""
                }
                else -> """{"result":{}}"""
            }
        }.use { srv ->
            val client = LyrionRpcClient("http://127.0.0.1:${srv.port}/jsonrpc.js")

            val playedRes = client.setPocketEpisodeState(mac, podUuid, epUuid, played = true, durationSec = 6200)
            assertTrue(playedRes.ok)
            assertEquals(epUuid, playedRes.uuid)
            assertEquals(podUuid, playedRes.podcastUuid)
            assertEquals(3, playedRes.status)
            assertEquals(6200, playedRes.posSec)
            assertFalse(playedRes.starred)
            assertFalse(playedRes.archived)

            val unplayedRes = client.setPocketEpisodeState(mac, podUuid, epUuid, played = false)
            assertTrue(unplayedRes.ok)
            assertEquals(1, unplayedRes.status)
            assertEquals(0, unplayedRes.posSec)

            val starRes = client.setPocketEpisodeState(mac, podUuid, epUuid, starred = true)
            assertTrue(starRes.starred)

            val unstarRes = client.setPocketEpisodeState(mac, podUuid, epUuid, starred = false)
            assertFalse(unstarRes.starred)

            val archiveRes = client.setPocketEpisodeState(mac, podUuid, epUuid, archived = true)
            assertTrue(archiveRes.archived)

            val unarchiveRes = client.setPocketEpisodeState(mac, podUuid, epUuid, archived = false)
            assertFalse(unarchiveRes.archived)

            val stateRpcs = recorded.filter { it.cmd.getOrNull(1) == "pc_ep_state" }
            assertEquals(6, stateRpcs.size)
            assertEquals(
                listOf("trm", "pc_ep_state", "uuid:$epUuid", "podcast:$podUuid", "played:1", "duration:6200", "acc:alice"),
                stateRpcs[0].cmd
            )
            assertEquals(
                listOf("trm", "pc_ep_state", "uuid:$epUuid", "podcast:$podUuid", "played:0", "acc:alice"),
                stateRpcs[1].cmd
            )
            assertEquals(
                listOf("trm", "pc_ep_state", "uuid:$epUuid", "podcast:$podUuid", "starred:1", "acc:alice"),
                stateRpcs[2].cmd
            )
            assertEquals(
                listOf("trm", "pc_ep_state", "uuid:$epUuid", "podcast:$podUuid", "starred:0", "acc:alice"),
                stateRpcs[3].cmd
            )
            assertEquals(
                listOf("trm", "pc_ep_state", "uuid:$epUuid", "podcast:$podUuid", "archived:1", "acc:alice"),
                stateRpcs[4].cmd
            )
            assertEquals(
                listOf("trm", "pc_ep_state", "uuid:$epUuid", "podcast:$podUuid", "archived:0", "acc:alice"),
                stateRpcs[5].cmd
            )
        }
    }

    @Test
    fun fetchPocketPodcastDetailSendsIncludeArchivedAndParsesEpisodeStatusStarredArchived() {
        val recorded = CopyOnWriteArrayList<RecordedRpc>()
        val mac = "aa:bb:cc:dd:ee:16"
        val podUuid = "70d13d50-9efe-0130-1b90-723c91aeae46"

        MiniJsonRpcServer { body ->
            val rpc = parseRpc(body)
            recorded.add(rpc)
            when (rpc.cmd.getOrNull(1)) {
                "board" -> """{"result":{"pocket_acc":"alice","tiles_loop":[]}}"""
                "pc_pod" ->
                    """{
                        "result": {
                            "uuid": "$podUuid",
                            "title": "The Changelog",
                            "subscribed": 1,
                            "total_episodes": 2,
                            "unfiltered_total": 2,
                            "offset": 0,
                            "limit": 50,
                            "sort": "newest",
                            "has_more": 0,
                            "episodes_loop": [
                                {
                                    "uuid": "ep-in-progress",
                                    "podcast_uuid": "$podUuid",
                                    "title": "Cooking for other cooks (Interview)",
                                    "pos": 600,
                                    "duration": 6200,
                                    "status": 2,
                                    "starred": 1,
                                    "archived": 0
                                },
                                {
                                    "uuid": "ep-archived",
                                    "podcast_uuid": "$podUuid",
                                    "title": "Older Archived Episode",
                                    "pos": 3600,
                                    "duration": 3600,
                                    "status": 3,
                                    "starred": 0,
                                    "archived": 1
                                }
                            ]
                        }
                    }"""
                else -> """{"result":{}}"""
            }
        }.use { srv ->
            val client = LyrionRpcClient("http://127.0.0.1:${srv.port}/jsonrpc.js")

            val detail = client.fetchPocketPodcastDetail(
                mac = mac,
                podcastUuid = podUuid,
                includeArchived = true
            )
            assertEquals(2, detail.episodes.size)
            assertEquals(2, detail.episodes[0].status)
            assertTrue(detail.episodes[0].starred)
            assertFalse(detail.episodes[0].archived)
            assertEquals(3, detail.episodes[1].status)
            assertFalse(detail.episodes[1].starred)
            assertTrue(detail.episodes[1].archived)

            client.fetchPocketPodcastDetail(
                mac = mac,
                podcastUuid = podUuid,
                includeArchived = false
            )

            val podRpcs = recorded.filter { it.cmd.getOrNull(1) == "pc_pod" }
            assertEquals(2, podRpcs.size)
            assertTrue(podRpcs[0].cmd.contains("include_archived:1"))
            assertFalse(podRpcs[1].cmd.contains("include_archived:1"))
        }
    }

    @Test
    fun fetchPocketEpisodesAndPageParseStatusStarredAndArchived() {
        val mac = "aa:bb:cc:dd:ee:17"
        val podUuid = "e4ada7c0-e6ed-0130-499d-723c91aeae46"

        MiniJsonRpcServer { body ->
            val rpc = parseRpc(body)
            when (rpc.cmd.getOrNull(1)) {
                "board" -> """{"result":{"pocket_acc":"alice","tiles_loop":[]}}"""
                "pc_list" ->
                    """{
                        "result": {
                            "total": 2,
                            "offset": 0,
                            "has_more": 0,
                            "items_loop": [
                                {
                                    "uuid": "8f40745a-5b9a-4f8d-a262-4e2051b64159",
                                    "podcast_uuid": "$podUuid",
                                    "title": "698: It Was The Best of Times",
                                    "podcast_title": "LINUX Unplugged",
                                    "pos": 233,
                                    "duration": 4400,
                                    "status": 2,
                                    "starred": 1,
                                    "archived": 0
                                },
                                {
                                    "uuid": "ep-played-archived",
                                    "podcast_uuid": "$podUuid",
                                    "title": "697: Previous Episode",
                                    "podcast_title": "LINUX Unplugged",
                                    "pos": 4000,
                                    "duration": 4000,
                                    "status": 3,
                                    "starred": 0,
                                    "archived": 1
                                }
                            ]
                        }
                    }"""
                else -> """{"result":{}}"""
            }
        }.use { srv ->
            val client = LyrionRpcClient("http://127.0.0.1:${srv.port}/jsonrpc.js")

            val list = client.fetchPocketEpisodes(mac, "upnext")
            assertEquals(2, list.size)
            assertEquals(2, list[0].status)
            assertTrue(list[0].starred)
            assertFalse(list[0].archived)
            assertEquals(3, list[1].status)
            assertFalse(list[1].starred)
            assertTrue(list[1].archived)

            val page = client.fetchPocketEpisodesPage(mac, "inprogress", offset = 0, limit = 50)
            assertEquals(2, page.total)
            assertEquals(2, page.items.size)
            assertEquals(2, page.items[0].status)
            assertTrue(page.items[0].starred)
            assertFalse(page.items[0].archived)
            assertEquals(3, page.items[1].status)
            assertFalse(page.items[1].starred)
            assertTrue(page.items[1].archived)
        }
    }

    // 5. Personal Account Isolation

    @Test
    fun personalAccountIsolationBlocksUnselectedMultiAccountForDel2MutationsAndDetails() {
        val recorded = CopyOnWriteArrayList<RecordedRpc>()
        val mac = "aa:bb:cc:dd:ee:18"
        val podUuid = "70d13d50-9efe-0130-1b90-723c91aeae46"
        val epUuid = "23829870-57b7-458e-9974-589bd0a1150e"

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

            try {
                client.mutatePocketUpNext(mac, PocketUpNextOp.PLAY_NEXT, episodeUuid = epUuid)
                fail("Expected IOException on mutatePocketUpNext when account is unresolved")
            } catch (_: IOException) {
                // Expected
            }

            try {
                client.setPocketEpisodeState(mac, podUuid, epUuid, played = true)
                fail("Expected IOException on setPocketEpisodeState when account is unresolved")
            } catch (_: IOException) {
                // Expected
            }

            val details = client.fetchPocketEpisodeDetails(mac, podUuid, epUuid)
            assertEquals(epUuid, details.uuid)
            assertEquals(podUuid, details.podcastUuid)
            assertEquals("", details.showNotes)
            assertFalse(details.hasShowNotes)
            assertTrue(details.chapters.isEmpty())

            val forbidden = setOf("pc_upnext", "pc_ep_state", "pc_episode_info")
            assertTrue(
                "No Del 2 Pocket Casts RPC should be sent when account is unresolved",
                recorded.none { it.cmd.getOrNull(1) in forbidden }
            )
        }
    }

    // 6. Discover Norwegian localization & lang: RPC parameter

    @Test
    fun pocketDiscoverLocalizerTranslatesHeadingsPatternsCategoriesAndRegionsInNorwegian() {
        // Fixed headings
        assertEquals("Utvalgte", PocketDiscoverLocalizer.localizeHeading("Featured", true))
        assertEquals("Trender", PocketDiscoverLocalizer.localizeHeading("Trending", true))
        assertEquals("Populært", PocketDiscoverLocalizer.localizeHeading("Popular", true))
        assertEquals("Redaksjonens utvalgte", PocketDiscoverLocalizer.localizeHeading("Staff Picks", true))
        assertEquals("Du vil kanskje like", PocketDiscoverLocalizer.localizeHeading("You Might Like", true))
        assertEquals("Loved by listeners of", PocketDiscoverLocalizer.localizeHeading("Loved by listeners of", true))
        assertEquals("Because you like", PocketDiscoverLocalizer.localizeHeading("Because you like", true))
        assertEquals("Kategorier", PocketDiscoverLocalizer.localizeHeading("Browse By Category", true))
        assertEquals("Kategorier", PocketDiscoverLocalizer.localizeHeading("Categories", true))
        assertEquals("Podkastnettverk", PocketDiscoverLocalizer.localizeHeading("Networks", true))
        assertEquals("Podkastnettverk", PocketDiscoverLocalizer.localizeHeading("Podcast Networks", true))
        assertEquals("Nytt og verdt å høre", PocketDiscoverLocalizer.localizeHeading("New & Noteworthy", true))
        assertEquals("Utvalgte episoder", PocketDiscoverLocalizer.localizeHeading("Featured Episodes", true))
        assertEquals("Utvalgte episoder", PocketDiscoverLocalizer.localizeHeading("Fresh Episodes", true))

        // Parameterized patterns
        assertEquals("Topp 100 i 2026", PocketDiscoverLocalizer.localizeHeading("Top 100 of 2026", true))
        assertEquals("Topp 50", PocketDiscoverLocalizer.localizeHeading("Top 50", true))
        assertEquals("Det beste fra 2026", PocketDiscoverLocalizer.localizeHeading("Best of 2026", true))
        assertEquals("Populært i Norge", PocketDiscoverLocalizer.localizeHeading("Popular in Norway", true))
        assertEquals("Populært i USA", PocketDiscoverLocalizer.localizeHeading("Popular in United States", true))
        assertEquals("Mest populært i Krim", PocketDiscoverLocalizer.localizeHeading("Most Popular in True Crime", true))
        assertEquals(
            "Likt av lyttere av The Changelog",
            PocketDiscoverLocalizer.localizeHeading("Loved by listeners of The Changelog", true)
        )
        assertEquals(
            "Fordi du liker LINUX Unplugged",
            PocketDiscoverLocalizer.localizeHeading("Because you like LINUX Unplugged", true)
        )

        // Unknown headings must remain untouched
        assertEquals("Now Boarding", PocketDiscoverLocalizer.localizeHeading("Now Boarding", true))
        assertEquals("PBS", PocketDiscoverLocalizer.localizeHeading("PBS", true))
        assertEquals("At the Dining Table", PocketDiscoverLocalizer.localizeHeading("At the Dining Table", true))

        // English mode leaves headings, categories, and regions untouched
        assertEquals("Top 100 of 2026", PocketDiscoverLocalizer.localizeHeading("Top 100 of 2026", false))
        assertEquals("Featured", PocketDiscoverLocalizer.localizeHeading("Featured", false))
        assertEquals("Arts", PocketDiscoverLocalizer.localizeCategory("Arts", false))
        assertEquals("Norway", PocketDiscoverLocalizer.localizeRegion("no", "Norway", false))

        // All 19 categories + short aliases
        val expectedCategories = mapOf(
            "Arts" to "Kunst",
            "Business" to "Næringsliv",
            "Comedy" to "Humor",
            "Education" to "Utdanning",
            "Leisure" to "Fritid",
            "Government" to "Myndigheter",
            "Health & Fitness" to "Helse og trening",
            "Health" to "Helse og trening",
            "Kids & Family" to "Barn og familie",
            "Family" to "Barn og familie",
            "Music" to "Musikk",
            "News" to "Nyheter",
            "Religion & Spirituality" to "Religion og livssyn",
            "Spirituality" to "Religion og livssyn",
            "Science" to "Vitenskap",
            "Society & Culture" to "Samfunn og kultur",
            "Culture" to "Samfunn og kultur",
            "Sports" to "Sport",
            "Technology" to "Teknologi",
            "TV & Film" to "TV og film",
            "Fiction" to "Fiksjon",
            "History" to "Historie",
            "True Crime" to "Krim"
        )
        for ((en, no) in expectedCategories) {
            assertEquals(no, PocketDiscoverLocalizer.localizeCategory(en, true))
        }
        assertEquals("Custom Category", PocketDiscoverLocalizer.localizeCategory("Custom Category", true))

        // Regions by code and by English name
        assertEquals("Norge", PocketDiscoverLocalizer.localizeRegion("no", "Norway", true))
        assertEquals("USA", PocketDiscoverLocalizer.localizeRegion("us", "United States", true))
        assertEquals("Storbritannia", PocketDiscoverLocalizer.localizeRegion("gb", "United Kingdom", true))
        assertEquals("Hele verden", PocketDiscoverLocalizer.localizeRegion("global", "Worldwide", true))
        assertEquals("Østerrike", PocketDiscoverLocalizer.localizeRegion("at", "Austria", true))
        assertEquals("Sør-Korea", PocketDiscoverLocalizer.localizeRegion("kr", "South Korea", true))
        assertEquals("Sør-Afrika", PocketDiscoverLocalizer.localizeRegion("za", "South Africa", true))
        assertEquals("USA", PocketDiscoverLocalizer.localizeRegion("", "United States", true))
        assertEquals("Norge", PocketDiscoverLocalizer.localizeRegion("", "Norway", true))
        assertEquals("Unknownland", PocketDiscoverLocalizer.localizeRegion("xx", "Unknownland", true))
    }

    @Test
    fun fetchPocketDiscoverAndDiscoverListSendNormalizedLangParam() {
        val recorded = CopyOnWriteArrayList<RecordedRpc>()
        val mac = "aa:bb:cc:dd:ee:19"

        MiniJsonRpcServer { body ->
            val rpc = parseRpc(body)
            recorded.add(rpc)
            when (rpc.cmd.getOrNull(1)) {
                "board" -> """{"result":{"pocket_acc":"alice","tiles_loop":[]}}"""
                else -> """{"result":{}}"""
            }
        }.use { srv ->
            val client = LyrionRpcClient("http://127.0.0.1:${srv.port}/jsonrpc.js")
            client.fetchPocketDiscover(mac, region = "no", lang = "nb")
            client.fetchPocketDiscover(mac, region = "us", lang = "EN")
            client.fetchPocketDiscoverList(mac, sourceId = "trending_no", region = "no", lang = "no")
            client.fetchPocketDiscoverList(mac, sourceId = "trending_us", region = "us", lang = "de")

            val discRpcs = recorded.filter { it.cmd.getOrNull(1) == "pc_discover" }
            assertEquals(2, discRpcs.size)
            assertEquals(listOf("trm", "pc_discover", "region:no", "lang:NO", "acc:alice"), discRpcs[0].cmd)
            assertEquals(listOf("trm", "pc_discover", "region:us", "lang:EN", "acc:alice"), discRpcs[1].cmd)

            val listRpcs = recorded.filter { it.cmd.getOrNull(1) == "pc_discover_list" }
            assertEquals(2, listRpcs.size)
            assertEquals(
                listOf("trm", "pc_discover_list", "source_id:trending_no", "offset:0", "limit:40", "region:no", "lang:NO", "acc:alice"),
                listRpcs[0].cmd
            )
            assertEquals(
                listOf("trm", "pc_discover_list", "source_id:trending_us", "offset:0", "limit:40", "region:us", "lang:EN", "acc:alice"),
                listRpcs[1].cmd
            )
        }
    }
}
