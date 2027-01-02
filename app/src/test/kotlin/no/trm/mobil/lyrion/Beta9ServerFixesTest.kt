package no.trm.mobil.lyrion

import org.json.JSONArray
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

/** JVM tests for the beta 9 corrections in the server client: NRK programme data, favourites, resume cards and search. */
class Beta9ServerFixesTest {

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

    private val mac = "aa:bb:cc:dd:ee:01"

    private fun commandOf(body: String): List<String> {
        val cmd = JSONObject(body).getJSONArray("params").getJSONArray(1)
        return (0 until cmd.length()).map { cmd.opt(it)?.toString().orEmpty() }
    }

    /** Runs [block] against a server that answers each command with [answer], and returns the commands it got. */
    private fun withServer(answer: (List<String>) -> String?, block: (LyrionRpcClient) -> Unit): List<List<String>> {
        val commands = CopyOnWriteArrayList<List<String>>()
        MiniJsonRpcServer { body ->
            val cmd = commandOf(body)
            commands.add(cmd)
            answer(cmd)?.let { """{"result":$it}""" }
        }.use { srv -> block(LyrionRpcClient("http://127.0.0.1:${srv.port}/jsonrpc.js")) }
        return commands
    }

    @Before
    fun setUp() = LyrionRpcClient.clearSharedPocketAccountState()

    @After
    fun tearDown() = LyrionRpcClient.clearSharedPocketAccountState()

    // NRK programme data

    /** 2027-01-04 12:00 in Oslo. */
    private val noon = 1_799_060_400_000L
    private val minute = 60_000L

    private fun day(id: String, vararg titles: String): JSONObject {
        val entries = JSONArray()
        titles.forEachIndexed { i, title ->
            entries.put(
                JSONObject()
                    .put("title", title)
                    .put("plannedStart", "/Date(${noon + (i - 1) * 60 * minute}+0100)/")
                    .put("duration", "PT1H")
            )
        }
        return JSONObject().put("channel", JSONObject().put("id", id)).put("entries", entries)
    }

    private fun idsIn(url: String): List<String> =
        url.substringAfter("/epg/").substringBefore("?").split(",")

    /** Answers like NRK: 404 for the whole call when one id is unknown, and the channels in another order. */
    private fun nrkAnswer(url: String, known: Set<String>): PublicHttpResponse {
        val ids = idsIn(url)
        if (!known.containsAll(ids)) return PublicHttpResponse(404, "")
        val arr = JSONArray()
        ids.reversed().forEach { arr.put(day(it, "Before $it", "Now $it", "After $it")) }
        return PublicHttpResponse(200, arr.toString())
    }

    @Test
    fun nrkChannelIdsFollowTheNamesThatNrkUses() {
        assertEquals("radio_super", LyrionRpcClient.canonicalNrkEpgChannelId("radio_super"))
        assertEquals("radio_super", LyrionRpcClient.canonicalNrkEpgChannelId("super"))
        assertEquals("p1_rogaland", LyrionRpcClient.canonicalNrkEpgChannelId("P1_Rogaland"))
        assertEquals("p1_vestfold", LyrionRpcClient.canonicalNrkEpgChannelId("p1_vestfold_telemark"))
        assertEquals("p1", LyrionRpcClient.canonicalNrkEpgChannelId("p1_ostlandssendingen"))
    }

    @Test
    fun oneUnknownNrkChannelDoesNotHideTheOthers() {
        val urls = mutableListOf<String>()
        val store = NrkEpgStore { url ->
            urls.add(url)
            nrkAnswer(url, known = setOf("p1", "p2", "p1_rogaland"))
        }
        store.load(listOf("p1", "ukjent", "p2", "p1_rogaland"), noon)

        assertEquals("Now p1", store.liveAt("p1", noon)?.currentProgram)
        assertEquals("Now p2", store.liveAt("p2", noon)?.currentProgram)
        assertEquals("Now p1_rogaland", store.liveAt("p1_rogaland", noon)?.currentProgram)
        assertEquals("After p2", store.liveAt("p2", noon)?.nextProgram)
        assertNull(store.liveAt("ukjent", noon))
        assertEquals(5, urls.size)
        assertTrue(urls.all { it.endsWith("?date=2027-01-04") })

        // Nothing is asked for again while the schedules are fresh, and the unknown channel is remembered.
        store.load(listOf("p1", "ukjent", "p2"), noon + 10 * minute)
        assertEquals(5, urls.size)
        assertTrue(store.isSettled("ukjent", noon + 10 * minute))
        assertFalse(store.isSettled("p1", noon + 21 * minute))
    }

    @Test
    fun nrkProgrammeIsPickedForTheTimeThatIsHeard() {
        val store = NrkEpgStore { url -> nrkAnswer(url, known = setOf("p1")) }
        store.load(listOf("p1"), noon + 5 * minute)
        assertEquals("Now p1", store.liveAt("p1", noon + 5 * minute)?.currentProgram)
        assertEquals("Before p1", store.liveAt("p1", noon - 5 * minute)?.currentProgram)
        assertEquals(1, store.scheduleFor("p1", noon - 5 * minute).count { it.isCurrent })
        assertEquals("Before p1", store.scheduleFor("p1", noon - 5 * minute).first { it.isCurrent }.title)
    }

    @Test
    fun nrkStoreWaitsAfterANetworkErrorAndThenTriesAgain() {
        var calls = 0
        var online = false
        val store = NrkEpgStore { url ->
            calls++
            if (!online) throw IOException("offline")
            nrkAnswer(url, known = setOf("p1"))
        }
        store.load(listOf("p1"), noon)
        store.load(listOf("p1"), noon + 10_000L)
        assertEquals(1, calls)
        online = true
        store.load(listOf("p1"), noon + 31_000L)
        assertEquals(2, calls)
        assertEquals("Now p1", store.liveAt("p1", noon + 31_000L)?.currentProgram)
    }

    @Test
    fun nrkSongAndProgrammeAreToldApart() {
        assertTrue(LyrionRpcClient.isNrkLiveSong("NRK P13", "Song", "Singer", "NRK P13"))
        // A song without an artist has the channel name in both fields.
        assertTrue(LyrionRpcClient.isNrkLiveSong("NRK P13", "Song", "NRK P13", "NRK P13"))
        assertFalse(LyrionRpcClient.isNrkLiveSong("NRK P13", "Programme", "NRK P13", "Direkte"))
        assertFalse(LyrionRpcClient.isNrkLiveSong("NRK P13", "NRK P13", "NRK P13", "NRK P13"))
        assertFalse(LyrionRpcClient.isNrkLiveSong("NRK P13", "", "", ""))
    }

    // Favourites

    private val track = NowPlayingState(
        mode = "play",
        source = "music",
        title = "Song",
        trackUrl = "https://example.org/song.mp3"
    )

    @Test
    fun emptyHeartNeverRemovesAFavourite() {
        val commands = withServer({ cmd -> if (cmd[1] == "exists") """{"exists":1,"index":"3"}""" else "{}" }) { client ->
            assertTrue(client.toggleSnapshotFavoriteOnServer(mac, track.copy(isFavorite = false)))
        }
        assertEquals(listOf("exists"), commands.map { it[1] })
    }

    @Test
    fun filledHeartRemovesAndEmptyHeartAdds() {
        val removed = withServer({ cmd -> if (cmd[1] == "exists") """{"exists":1,"index":"3"}""" else "{}" }) { client ->
            assertFalse(client.toggleSnapshotFavoriteOnServer(mac, track.copy(isFavorite = true)))
        }
        assertEquals(listOf("favorites", "delete", "item_id:3"), removed.last())

        val added = withServer({ cmd -> if (cmd[1] == "exists") """{"exists":0}""" else "{}" }) { client ->
            assertTrue(client.toggleSnapshotFavoriteOnServer(mac, track.copy(isFavorite = false)))
        }
        assertEquals("add", added.last()[1])
    }

    @Test
    fun favouriteIsNotChangedWhenTheServerDoesNotAnswer() {
        val commands = withServer({ null }) { client ->
            assertNull(client.favoriteState(mac, track.trackUrl))
            try {
                client.toggleSnapshotFavoriteOnServer(mac, track)
                fail("Expected an IOException")
            } catch (_: IOException) {
            }
        }
        assertTrue(commands.none { it[1] == "add" || it[1] == "delete" })
    }

    // Resume card

    private fun pocketAnswer(cmd: List<String>, upNext: String, inProgress: String): String? = when {
        cmd.contains("pc_resume_info") -> """{"title":"Episode B","podcast_title":"Podcast"}"""
        cmd.contains("pc_list") && cmd.contains("tab:up_next") -> """{"items_loop":[$upNext]}"""
        cmd.contains("pc_list") -> """{"items_loop":[$inProgress]}"""
        cmd.contains("pc_accounts") -> """{"accounts_loop":[{"id":"acc1","name":"One"}]}"""
        cmd.contains("board") -> """{"pocket_acc":"acc1"}"""
        else -> """{"_can":1}"""
    }

    private fun episode(uuid: String, title: String, pos: Int) =
        """{"uuid":"$uuid","podcast_uuid":"pod","title":"$title","podcast_title":"Podcast","pos":$pos,"duration":1000}"""

    @Test
    fun pocketCardKnowsTheEpisodeItShows() {
        withServer({ cmd -> pocketAnswer(cmd, episode("a", "Episode A", 10), episode("b", "Episode B", 400)) }) { client ->
            val preview = client.fetchPocketResumePreview(mac)
            assertEquals("Episode B", preview?.title)
            assertEquals("b", preview?.episode?.uuid)
            assertEquals(400, preview?.posSec)
        }
    }

    @Test
    fun pocketCardTellsANetworkErrorFromNothingToResume() {
        withServer({ cmd -> if (cmd.contains("pc_resume_info")) "{}" else pocketAnswer(cmd, "", "") }) { client ->
            assertNull(client.fetchPocketResumePreview(mac))
        }
        withServer({ cmd -> if (cmd.contains("pc_resume_info")) null else pocketAnswer(cmd, "", "") }) { client ->
            try {
                client.fetchPocketResumePreview(mac)
                fail("Expected an IOException")
            } catch (_: IOException) {
            }
        }
    }

    // Search in streaming services

    private fun item(id: String, name: String, folder: Boolean) =
        BrowserItem(id = id, name = name, hasItems = folder, isAudio = !folder)

    @Test
    fun searchResultsFollowTheSearchFieldWhenItMoves() {
        val items = listOf(item("0_query.0", "Artists", true), item("7", "Other", true))
        val moved = LyrionRpcClient.moveSearchResultIds(items, fromId = "0", toId = "0.0")
        assertEquals(listOf("0.0_query.0", "7"), moved.map { it.id })
        assertEquals(items, LyrionRpcClient.moveSearchResultIds(items, fromId = "0", toId = "0"))
    }

    @Test
    fun artistFolderIsFoundInAMixedAnswer() {
        val items = listOf(
            item("1", "Artists of the year", folder = false),
            item("2", "Albums", folder = true),
            item("3", "Artists", folder = true)
        )
        assertEquals("3", LyrionRpcClient.findNamedCategory(items, "artist")?.id)
        assertEquals("2", LyrionRpcClient.findNamedCategory(items, "album")?.id)
        assertNull(LyrionRpcClient.findNamedCategory(items, "track"))
    }

    @Test
    fun firstSpotifySearchOpensTheArtistFolderAtItsNewPlace() {
        var searched = false
        val commands = withServer({ cmd ->
            val itemId = cmd.firstOrNull { it.startsWith("item_id:") }
            when {
                cmd.any { it.startsWith("search:") } -> {
                    searched = true
                    """{"loop_loop":[{"id":"0_query.0","name":"Artists","hasitems":1},{"id":"0_query.1","name":"Song","isaudio":1}]}"""
                }
                itemId == "item_id:0.0_query.0" -> """{"loop_loop":[{"id":"x","name":"Singer","hasitems":1}]}"""
                itemId == "item_id:0" -> """{"loop_loop":[{"id":"0.0","name":"New Search","type":"search"}]}"""
                searched -> """{"loop_loop":[{"id":"0","name":"Search","hasitems":1}]}"""
                else -> """{"loop_loop":[{"id":"0","name":"Search","type":"search"}]}"""
            }
        }) { client ->
            val found = client.findStreamingCategoryResults("spotty", "Singer", "artist", mac)
            assertEquals(listOf("Singer"), found.map { it.name })
        }
        assertTrue(commands.last().contains("item_id:0.0_query.0"))
    }

    // Sleep timer and music information

    private fun snapshot(status: String, session: String): NowPlayingState {
        var state = NowPlayingState()
        withServer({ cmd ->
            when {
                cmd.first() == "status" -> status
                cmd.contains("session") -> session
                else -> "{}"
            }
        }) { client -> state = client.fetchPlayerSnapshot(mac, maxVol = 100) }
        return state
    }

    @Test
    fun sleepTimerIsReadInSeconds() {
        assertEquals(900, snapshot("""{"mode":"play","sleep":900}""", "{}").sleepRemainingSec)
        assertEquals(850, snapshot("""{"mode":"play","sleep":900,"will_sleep_in":850.4}""", "{}").sleepRemainingSec)
    }

    @Test
    fun nrkPodcastKnowsItsSeries() {
        val state = snapshot(
            """{"mode":"play","playlist_loop":[{"playlist index":0,"title":"Episode",
                "url":"https://podkast.nrk.no/fil/eksempel_serie/file.mp3"}]}""",
            """{"active":1,"source":"nrk_prog","title":"Episode","subtitle":"Eksempelserien","channel":""}"""
        )
        assertEquals("Eksempelserien", state.podcastTitle)
        assertEquals("eksempel_serie", state.channel)
    }

    @Test
    fun nrkSongWithoutAnArtistDoesNotRepeatItsTitle() {
        val state = snapshot(
            """{"mode":"play","playlist_loop":[{"playlist index":0,"title":"Song","artist":"NRK P13","album":"NRK P13"}]}""",
            """{"active":1,"source":"nrk_live","is_live":1,"title":"NRK P13","subtitle":"Song","channel":"p13"}"""
        )
        assertTrue(state.isLiveRadioSong)
        assertEquals("Song", state.liveSongTitle)
        assertEquals("", state.liveSongArtist)
        assertEquals("", state.artist)
    }

    @Test
    fun musicInformationArrivesInParts() {
        val start = MusicInfoBundle(artistName = "Singer", pendingParts = MusicInfoPart.entries.toSet())
        val withBio = start.withPart(MusicInfoPart.BIOGRAPHY, MusicInfoBundle(biography = "Bio"))
        val withBoth = withBio.withPart(MusicInfoPart.LYRICS, MusicInfoBundle(lyrics = "Words"))
        assertEquals("Singer", withBoth.artistName)
        assertEquals("Bio", withBoth.biography)
        assertEquals("Words", withBoth.lyrics)
        assertEquals(setOf(MusicInfoPart.ALBUM_REVIEW, MusicInfoPart.TRACK_INFO), withBoth.pendingParts)
    }
}
