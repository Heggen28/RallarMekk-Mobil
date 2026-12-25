package no.trm.mobil.lyrion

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

class PocketCastsDel1Test {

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

    @Before
    fun setUp() {
        LyrionRpcClient.clearSharedPocketAccountState()
    }

    @After
    fun tearDown() {
        LyrionRpcClient.clearSharedPocketAccountState()
    }

    // 1. Capability detection

    @Test
    fun fetchPocketCastsExploreSupportReturnsTrueWhenCanIsOne() {
        val recorded = CopyOnWriteArrayList<RecordedRpc>()
        MiniJsonRpcServer { body ->
            recorded.add(parseRpc(body))
            """{"result":{"_can":1}}"""
        }.use { srv ->
            val client = LyrionRpcClient("http://127.0.0.1:${srv.port}/jsonrpc.js")
            assertEquals(true, client.fetchPocketCastsExploreSupport())
            assertEquals(1, recorded.size)
            assertEquals("", recorded[0].playerMac)
            assertEquals(listOf("can", "trm", "pc_search", "?"), recorded[0].cmd)
        }
    }

    @Test
    fun fetchPocketCastsExploreSupportReturnsFalseWhenCanIsZero() {
        MiniJsonRpcServer {
            """{"result":{"_can":0}}"""
        }.use { srv ->
            val client = LyrionRpcClient("http://127.0.0.1:${srv.port}/jsonrpc.js")
            assertEquals(false, client.fetchPocketCastsExploreSupport())
        }
    }

    @Test
    fun fetchPocketCastsExploreSupportReturnsNullOnIoError() {
        MiniJsonRpcServer { null }.use { srv ->
            val client = LyrionRpcClient("http://127.0.0.1:${srv.port}/jsonrpc.js")
            assertNull(client.fetchPocketCastsExploreSupport())
        }
    }

    // 2. Rights gating

    @Test
    fun fetchPocketRightsAllowedRespectsZeroOneOmittedAndErrors() {
        val recorded = CopyOnWriteArrayList<RecordedRpc>()
        val mac = "aa:bb:cc:dd:ee:01"

        MiniJsonRpcServer { body ->
            recorded.add(parseRpc(body))
            """{"result":{"app_pocketcasts":0}}"""
        }.use { srv ->
            val client = LyrionRpcClient("http://127.0.0.1:${srv.port}/jsonrpc.js")
            assertFalse(client.fetchPocketRightsAllowed(mac))
            assertEquals(1, recorded.size)
            assertEquals(mac, recorded[0].playerMac)
            assertEquals(listOf("trm", "rights"), recorded[0].cmd)
            assertTrue(client.fetchPocketRightsAllowed(""))
        }

        MiniJsonRpcServer {
            """{"result":{"app_pocketcasts":1}}"""
        }.use { srv ->
            val client = LyrionRpcClient("http://127.0.0.1:${srv.port}/jsonrpc.js")
            assertTrue(client.fetchPocketRightsAllowed(mac))
        }

        MiniJsonRpcServer {
            """{"result":{}}"""
        }.use { srv ->
            val client = LyrionRpcClient("http://127.0.0.1:${srv.port}/jsonrpc.js")
            assertTrue(client.fetchPocketRightsAllowed(mac))
        }

        MiniJsonRpcServer { null }.use { srv ->
            val client = LyrionRpcClient("http://127.0.0.1:${srv.port}/jsonrpc.js")
            assertTrue(client.fetchPocketRightsAllowed(mac))
        }
    }

    // 3. Podcast detail pagination, sorting & in-podcast search

    @Test
    fun fetchPocketPodcastDetailParsesMetadataPaginationAndSendsExactRpcParams() {
        val recorded = CopyOnWriteArrayList<RecordedRpc>()
        val mac = "aa:bb:cc:dd:ee:02"
        val podUuid = "pod-uuid-2959"

        MiniJsonRpcServer { body ->
            val rpc = parseRpc(body)
            recorded.add(rpc)
            val c0 = rpc.cmd.getOrNull(0)
            val c1 = rpc.cmd.getOrNull(1)
            when {
                c0 == "trm" && c1 == "board" ->
                    """{"result":{"pocket_acc":"alice","tiles_loop":[]}}"""
                c0 == "trm" && c1 == "pc_pod" ->
                    """{
                        "result": {
                            "uuid": "$podUuid",
                            "title": "Sleep With Me",
                            "author": "Dearest Scooter",
                            "description": "A bedtime story podcast.",
                            "category": "Comedy",
                            "episode_frequency": "Twice weekly",
                            "image": "https://static.pocketcasts.com/discover/images/400/$podUuid.jpg",
                            "subscribed": 1,
                            "default_sort": "newest",
                            "total_episodes": 2959,
                            "unfiltered_total": 2959,
                            "offset": 50,
                            "limit": 50,
                            "sort": "oldest",
                            "has_more": 1,
                            "episodes_loop": [
                                {
                                    "uuid": "ep-100",
                                    "podcast_uuid": "$podUuid",
                                    "title": "Episode 51: Sleepy Train",
                                    "podcast_title": "Sleep With Me",
                                    "url": "https://cdn.example.com/ep100.mp3",
                                    "pos": 120,
                                    "duration": 3600,
                                    "published": "2014-05-01T00:00:00Z",
                                    "season": 2,
                                    "number": 51,
                                    "episode_type": "full",
                                    "starred": 1,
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
                fallbackPodcastTitle = "Fallback",
                offset = 50,
                limit = 50,
                sort = PocketSortOrder.OLDEST,
                query = "sleep"
            )

            assertEquals(podUuid, detail.uuid)
            assertEquals("Sleep With Me", detail.title)
            assertEquals("Dearest Scooter", detail.author)
            assertEquals("A bedtime story podcast.", detail.description)
            assertEquals("Comedy", detail.category)
            assertEquals("Twice weekly", detail.episodeFrequency)
            assertEquals("https://static.pocketcasts.com/discover/images/400/$podUuid.jpg", detail.imagePath)
            assertTrue(detail.subscribed)
            assertEquals(PocketSortOrder.NEWEST, detail.defaultSort)
            assertEquals(2959, detail.totalEpisodes)
            assertEquals(2959, detail.unfilteredTotal)
            assertEquals(50, detail.offset)
            assertEquals(50, detail.limit)
            assertEquals(PocketSortOrder.OLDEST, detail.sort)
            assertTrue(detail.hasMore)

            assertEquals(1, detail.episodes.size)
            val ep = detail.episodes[0]
            assertEquals("ep-100", ep.uuid)
            assertEquals(podUuid, ep.podcastUuid)
            assertEquals("Episode 51: Sleepy Train", ep.title)
            assertEquals("Sleep With Me", ep.podcastTitle)
            assertEquals("https://cdn.example.com/ep100.mp3", ep.url)
            assertEquals(120, ep.posSec)
            assertEquals(3600, ep.durationSec)
            assertEquals("2014-05-01T00:00:00Z", ep.published)
            assertEquals(2, ep.season)
            assertEquals(51, ep.episodeNumber)
            assertEquals("full", ep.episodeType)
            assertTrue(ep.starred)
            assertTrue(ep.archived)

            val podRpc = recorded.first { it.cmd.getOrNull(1) == "pc_pod" }
            assertEquals(mac, podRpc.playerMac)
            assertEquals(
                listOf(
                    "trm",
                    "pc_pod",
                    "uuid:$podUuid",
                    "offset:50",
                    "limit:50",
                    "sort:oldest",
                    "q:sleep",
                    "acc:alice"
                ),
                podRpc.cmd
            )
        }
    }

    @Test
    fun pocketSortOrderFromRpcValueHandlesAllValuesAndDefaultsToNewest() {
        assertEquals(PocketSortOrder.NEWEST, PocketSortOrder.fromRpcValue("newest"))
        assertEquals(PocketSortOrder.OLDEST, PocketSortOrder.fromRpcValue("OLDEST"))
        assertEquals(PocketSortOrder.SHORTEST, PocketSortOrder.fromRpcValue("shortest"))
        assertEquals(PocketSortOrder.LONGEST, PocketSortOrder.fromRpcValue("longest"))
        assertEquals(PocketSortOrder.TITLE, PocketSortOrder.fromRpcValue("title"))
        assertEquals(PocketSortOrder.NEWEST, PocketSortOrder.fromRpcValue("unknown"))
        assertEquals(PocketSortOrder.NEWEST, PocketSortOrder.fromRpcValue(null))
    }

    // 4. Direct playback of uncached/older episode

    @Test
    fun playPocketEpisodeOmitsUrlParamWhenEmptyAndIncludesUuidAndPodcast() {
        val recorded = CopyOnWriteArrayList<RecordedRpc>()
        val mac = "aa:bb:cc:dd:ee:03"

        MiniJsonRpcServer { body ->
            val rpc = parseRpc(body)
            recorded.add(rpc)
            val c1 = rpc.cmd.getOrNull(1)
            when (c1) {
                "board" -> """{"result":{"pocket_acc":"alice","tiles_loop":[]}}"""
                else -> """{"result":{"ok":1}}"""
            }
        }.use { srv ->
            val client = LyrionRpcClient("http://127.0.0.1:${srv.port}/jsonrpc.js")
            val uncachedEp = PocketEpisode(
                uuid = "ep-old-42",
                podcastUuid = "pod-archive-7",
                title = "Old Episode 42",
                podcastTitle = "History Pod",
                url = "",
                posSec = 0,
                durationSec = 1800,
                imagePath = null
            )

            client.playPocketEpisode(mac, uncachedEp)

            val playRpc = recorded.first { it.cmd.getOrNull(1) == "pc_play" }
            assertEquals(mac, playRpc.playerMac)
            assertTrue(playRpc.cmd.contains("uuid:ep-old-42"))
            assertTrue(playRpc.cmd.contains("podcast:pod-archive-7"))
            assertTrue(playRpc.cmd.contains("title:Old Episode 42"))
            assertTrue(playRpc.cmd.contains("pod_title:History Pod"))
            assertTrue(playRpc.cmd.contains("duration:1800"))
            assertTrue(playRpc.cmd.contains("pos:0"))
            assertTrue(playRpc.cmd.contains("acc:alice"))
            assertFalse(playRpc.cmd.any { it.startsWith("url:") })

            val cachedEp = uncachedEp.copy(url = "https://cdn.example.com/ep42.mp3")
            client.playPocketEpisode(mac, cachedEp)

            val playRpcWithUrl = recorded.last { it.cmd.getOrNull(1) == "pc_play" }
            assertTrue(playRpcWithUrl.cmd.contains("url:https://cdn.example.com/ep42.mp3"))
        }
    }

    // 5. Global search

    @Test
    fun searchPocketCastsParsesPodcastsAndEpisodesIncludingEmptyUrl() {
        val recorded = CopyOnWriteArrayList<RecordedRpc>()
        val mac = "aa:bb:cc:dd:ee:04"

        MiniJsonRpcServer { body ->
            val rpc = parseRpc(body)
            recorded.add(rpc)
            when (rpc.cmd.getOrNull(1)) {
                "board" -> """{"result":{"pocket_acc":"alice","tiles_loop":[]}}"""
                "pc_search" ->
                    """{
                        "result": {
                            "query": "science",
                            "podcasts_loop": [
                                {
                                    "uuid": "pod-sci-1",
                                    "title": "Science Vs",
                                    "author": "Spotify Studios",
                                    "image": "https://static.pocketcasts.com/discover/images/200/pod-sci-1.jpg",
                                    "subscribed": 1
                                },
                                {
                                    "uuid": "pod-sci-2",
                                    "title": "Ologies",
                                    "author": "Alie Ward",
                                    "subscribed": 0
                                }
                            ],
                            "episodes_loop": [
                                {
                                    "uuid": "ep-sci-99",
                                    "podcast_uuid": "pod-sci-1",
                                    "title": "Black Holes Explained",
                                    "podcast_title": "Science Vs",
                                    "url": "",
                                    "pos": 0,
                                    "duration": 2400,
                                    "published": "2026-01-15T10:00:00Z"
                                }
                            ]
                        }
                    }"""
                else -> """{"result":{}}"""
            }
        }.use { srv ->
            val client = LyrionRpcClient("http://127.0.0.1:${srv.port}/jsonrpc.js")
            val res = client.searchPocketCasts(mac, "science", type = "all", offset = 0, limit = 25)

            assertEquals("science", res.query)
            assertEquals(2, res.podcasts.size)
            assertEquals("pod-sci-1", res.podcasts[0].uuid)
            assertEquals("Science Vs", res.podcasts[0].title)
            assertEquals("Spotify Studios", res.podcasts[0].author)
            assertTrue(res.podcasts[0].subscribed)
            assertEquals("pod-sci-2", res.podcasts[1].uuid)
            assertFalse(res.podcasts[1].subscribed)
            assertEquals("https://static.pocketcasts.com/discover/images/200/pod-sci-2.jpg", res.podcasts[1].imagePath)

            assertEquals(1, res.episodes.size)
            val ep = res.episodes[0]
            assertEquals("ep-sci-99", ep.uuid)
            assertEquals("pod-sci-1", ep.podcastUuid)
            assertEquals("Black Holes Explained", ep.title)
            assertEquals("Science Vs", ep.podcastTitle)
            assertEquals("", ep.url)
            assertEquals(2400, ep.durationSec)
            assertEquals("2026-01-15T10:00:00Z", ep.published)

            val searchRpc = recorded.first { it.cmd.getOrNull(1) == "pc_search" }
            assertEquals(
                listOf("trm", "pc_search", "q:science", "type:all", "offset:0", "limit:25", "acc:alice"),
                searchRpc.cmd
            )

            val blankRes = client.searchPocketCasts(mac, "   ")
            assertEquals("", blankRes.query)
            assertTrue(blankRes.podcasts.isEmpty())
            assertTrue(blankRes.episodes.isEmpty())
            assertEquals(1, recorded.count { it.cmd.getOrNull(1) == "pc_search" })
        }
    }

    // 6. Discover & Discover List

    @Test
    fun fetchPocketDiscoverAndDiscoverListParseRegionsSectionsCategoriesAndItems() {
        val recorded = CopyOnWriteArrayList<RecordedRpc>()
        val mac = "aa:bb:cc:dd:ee:05"

        MiniJsonRpcServer { body ->
            val rpc = parseRpc(body)
            recorded.add(rpc)
            when (rpc.cmd.getOrNull(1)) {
                "board" -> """{"result":{"pocket_acc":"alice","tiles_loop":[]}}"""
                "pc_discover" ->
                    """{
                        "result": {
                            "region": "no",
                            "region_name": "Norway",
                            "regions_loop": [
                                {"code": "no", "name": "Norway"},
                                {"code": "us", "name": "United States"}
                            ],
                            "sections_loop": [
                                {
                                    "id": "trending",
                                    "title": "Trending",
                                    "kind": "podcast_list",
                                    "style": "carousel",
                                    "source_id": "trending_no"
                                }
                            ],
                            "categories_loop": [
                                {
                                    "id": 1310,
                                    "name": "Music",
                                    "source_id": "cat_1310"
                                }
                            ]
                        }
                    }"""
                "pc_discover_list" ->
                    """{
                        "result": {
                            "title": "Trending in Norway",
                            "subtitle": "Updated daily",
                            "description": "Most popular podcasts right now",
                            "total": 100,
                            "offset": 20,
                            "has_more": 1,
                            "items_loop": [
                                {
                                    "item_type": "podcast",
                                    "uuid": "pod-trend-1",
                                    "title": "Aftenpodden",
                                    "author": "Aftenposten",
                                    "description": "Norwegian politics.",
                                    "subscribed": 1
                                },
                                {
                                    "item_type": "episode",
                                    "uuid": "ep-trend-2",
                                    "podcast_uuid": "pod-trend-1",
                                    "podcast_title": "Aftenpodden",
                                    "title": "Ukens oppsummering",
                                    "author": "Aftenposten",
                                    "url": "",
                                    "duration": 2700,
                                    "published": "2026-03-10T06:00:00Z",
                                    "subscribed": 0
                                }
                            ]
                        }
                    }"""
                else -> """{"result":{}}"""
            }
        }.use { srv ->
            val client = LyrionRpcClient("http://127.0.0.1:${srv.port}/jsonrpc.js")
            val index = client.fetchPocketDiscover(mac, region = "NO", saveRegion = true)

            assertEquals("no", index.region)
            assertEquals("Norway", index.regionName)
            assertEquals(2, index.regions.size)
            assertEquals(PocketDiscoverRegion("no", "Norway"), index.regions[0])
            assertEquals(PocketDiscoverRegion("us", "United States"), index.regions[1])
            assertEquals(1, index.sections.size)
            assertEquals(
                PocketDiscoverSection("trending", "Trending", "podcast_list", "carousel", "trending_no"),
                index.sections[0]
            )
            assertEquals(1, index.categories.size)
            assertEquals(PocketDiscoverCategory(1310, "Music", "cat_1310"), index.categories[0])

            val expectedLang = "lang:${client.defaultPocketDiscoverLang()}"
            val discoverRpc = recorded.first { it.cmd.getOrNull(1) == "pc_discover" }
            assertEquals(
                listOf("trm", "pc_discover", "region:no", "save_region:1", expectedLang, "acc:alice"),
                discoverRpc.cmd
            )

            val page = client.fetchPocketDiscoverList(
                mac = mac,
                sourceId = "trending_no",
                region = "no",
                offset = 20,
                limit = 20
            )
            assertEquals("Trending in Norway", page.title)
            assertEquals("Updated daily", page.subtitle)
            assertEquals("Most popular podcasts right now", page.description)
            assertEquals(100, page.total)
            assertEquals(20, page.offset)
            assertTrue(page.hasMore)
            assertEquals(2, page.items.size)

            val podItem = page.items[0]
            assertEquals("podcast", podItem.itemType)
            assertEquals("pod-trend-1", podItem.uuid)
            assertEquals("Aftenpodden", podItem.title)
            assertEquals("Aftenposten", podItem.author)
            assertTrue(podItem.subscribed)
            assertEquals("https://static.pocketcasts.com/discover/images/200/pod-trend-1.jpg", podItem.imagePath)

            val epItem = page.items[1]
            assertEquals("episode", epItem.itemType)
            assertEquals("ep-trend-2", epItem.uuid)
            assertEquals("pod-trend-1", epItem.podcastUuid)
            assertEquals("Aftenpodden", epItem.podcastTitle)
            assertEquals("Ukens oppsummering", epItem.title)
            assertEquals("", epItem.url)
            assertEquals(2700, epItem.durationSec)
            assertEquals("2026-03-10T06:00:00Z", epItem.published)
            assertFalse(epItem.subscribed)

            val listRpc = recorded.first { it.cmd.getOrNull(1) == "pc_discover_list" }
            assertEquals(
                listOf("trm", "pc_discover_list", "source_id:trending_no", "offset:20", "limit:20", "region:no", expectedLang, "acc:alice"),
                listRpc.cmd
            )
        }
    }

    // 7. Subscribe & Unsubscribe

    @Test
    fun setPocketSubscriptionSendsSubscribeAndUnsubscribeAndReturnsOk() {
        val recorded = CopyOnWriteArrayList<RecordedRpc>()
        val mac = "aa:bb:cc:dd:ee:06"

        MiniJsonRpcServer { body ->
            val rpc = parseRpc(body)
            recorded.add(rpc)
            when (rpc.cmd.getOrNull(1)) {
                "board" -> """{"result":{"pocket_acc":"alice","tiles_loop":[]}}"""
                "pc_subscribe" -> """{"result":{"ok":1}}"""
                "pc_unsubscribe" ->
                    if (rpc.cmd.contains("uuid:pod-fail")) """{"result":{"ok":0}}"""
                    else """{"result":{"ok":1}}"""
                else -> """{"result":{}}"""
            }
        }.use { srv ->
            val client = LyrionRpcClient("http://127.0.0.1:${srv.port}/jsonrpc.js")
            assertTrue(client.setPocketSubscription(mac, "pod-123", subscribe = true))
            assertTrue(client.setPocketSubscription(mac, "pod-123", subscribe = false))
            assertFalse(client.setPocketSubscription(mac, "pod-fail", subscribe = false))

            val subRpc = recorded.first { it.cmd.getOrNull(1) == "pc_subscribe" }
            assertEquals(listOf("trm", "pc_subscribe", "uuid:pod-123", "acc:alice"), subRpc.cmd)

            val unsubRpc = recorded.first { it.cmd.getOrNull(1) == "pc_unsubscribe" }
            assertEquals(listOf("trm", "pc_unsubscribe", "uuid:pod-123", "acc:alice"), unsubRpc.cmd)
        }
    }

    // 8. Error & edge cases

    @Test
    fun emptyJsonResponsesReturnSafeDefaultsWithoutCrashing() {
        val mac = "aa:bb:cc:dd:ee:07"
        MiniJsonRpcServer { body ->
            val rpc = parseRpc(body)
            when (rpc.cmd.getOrNull(1)) {
                "board" -> """{"result":{"pocket_acc":"alice","tiles_loop":[]}}"""
                else -> """{"result":{}}"""
            }
        }.use { srv ->
            val client = LyrionRpcClient("http://127.0.0.1:${srv.port}/jsonrpc.js")

            val detail = client.fetchPocketPodcastDetail(mac, "pod-empty", fallbackPodcastTitle = "My Fallback")
            assertEquals("pod-empty", detail.uuid)
            assertEquals("My Fallback", detail.title)
            assertEquals(0, detail.totalEpisodes)
            assertEquals(0, detail.unfilteredTotal)
            assertFalse(detail.hasMore)
            assertFalse(detail.subscribed)
            assertTrue(detail.episodes.isEmpty())

            val search = client.searchPocketCasts(mac, "anything")
            assertEquals("anything", search.query)
            assertTrue(search.podcasts.isEmpty())
            assertTrue(search.episodes.isEmpty())

            val discover = client.fetchPocketDiscover(mac)
            assertEquals("", discover.region)
            assertTrue(discover.regions.isEmpty())
            assertTrue(discover.sections.isEmpty())
            assertTrue(discover.categories.isEmpty())

            val discoverList = client.fetchPocketDiscoverList(mac, "src-1")
            assertEquals("", discoverList.title)
            assertEquals(0, discoverList.total)
            assertFalse(discoverList.hasMore)
            assertTrue(discoverList.items.isEmpty())

            assertFalse(client.setPocketSubscription(mac, "pod-empty", subscribe = true))
        }
    }

    @Test
    fun malformedOrErrorPayloadThrowsIoExceptionForDataCalls() {
        val mac = "aa:bb:cc:dd:ee:08"

        MiniJsonRpcServer { body ->
            val rpc = parseRpc(body)
            when (rpc.cmd.getOrNull(1)) {
                "board" -> """{"result":{"pocket_acc":"alice","tiles_loop":[]}}"""
                "pc_pod" -> """{"error":{"code":-32000,"message":"upstream timeout"}}"""
                "pc_search" -> "not valid json {"
                else -> """{"result":{}}"""
            }
        }.use { srv ->
            val client = LyrionRpcClient("http://127.0.0.1:${srv.port}/jsonrpc.js")

            try {
                client.fetchPocketPodcastDetail(mac, "pod-err")
                fail("Expected IOException on JSON-RPC error payload")
            } catch (e: IOException) {
                assertTrue(e.message.orEmpty().contains("upstream timeout"))
            }

            try {
                client.searchPocketCasts(mac, "broken")
                fail("Expected exception on malformed JSON payload")
            } catch (_: Exception) {
                // JSONException or IOException expected
            }
        }
    }

    @Test
    fun personalAccountIsolationBlocksUnselectedMultiAccountAcrossDel1Methods() {
        val recorded = CopyOnWriteArrayList<RecordedRpc>()
        val mac = "aa:bb:cc:dd:ee:09"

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

            val detail = client.fetchPocketPodcastDetail(mac, "pod-1", fallbackPodcastTitle = "Show")
            assertTrue(detail.episodes.isEmpty())
            assertEquals(0, detail.totalEpisodes)
            assertFalse(detail.hasMore)

            val search = client.searchPocketCasts(mac, "news")
            assertTrue(search.podcasts.isEmpty())
            assertTrue(search.episodes.isEmpty())

            val discover = client.fetchPocketDiscover(mac)
            assertTrue(discover.regions.isEmpty())
            assertTrue(discover.sections.isEmpty())
            assertTrue(discover.categories.isEmpty())

            val discoverList = client.fetchPocketDiscoverList(mac, "trending")
            assertTrue(discoverList.items.isEmpty())
            assertEquals(0, discoverList.total)

            try {
                client.setPocketSubscription(mac, "pod-1", subscribe = true)
                fail("Expected IOException when no Pocket Casts account is selected for multi-account server")
            } catch (_: IOException) {
                // Expected
            }

            try {
                client.playPocketEpisode(
                    mac,
                    PocketEpisode(
                        uuid = "ep-1",
                        podcastUuid = "pod-1",
                        title = "Ep 1",
                        podcastTitle = "Show",
                        url = "",
                        posSec = 0,
                        durationSec = 600,
                        imagePath = null
                    )
                )
                fail("Expected IOException when playing without selected account on multi-account server")
            } catch (_: IOException) {
                // Expected
            }

            val forbidden = setOf(
                "pc_pod",
                "pc_search",
                "pc_discover",
                "pc_discover_list",
                "pc_subscribe",
                "pc_unsubscribe",
                "pc_play"
            )
            assertTrue(
                "No Pocket Casts RPC should be sent when account is unresolved",
                recorded.none { it.cmd.getOrNull(1) in forbidden }
            )
        }
    }

    // 9. Explicit chapter start_pos vs normal/transfer/resume playback

    @Test
    fun playPocketEpisodeNormalPlayOmitsStartPos() {
        val recorded = CopyOnWriteArrayList<RecordedRpc>()
        val mac = "aa:bb:cc:dd:ee:10"

        MiniJsonRpcServer { body ->
            val rpc = parseRpc(body)
            recorded.add(rpc)
            when (rpc.cmd.getOrNull(1)) {
                "board" -> """{"result":{"pocket_acc":"alice","tiles_loop":[]}}"""
                else -> """{"result":{"ok":1}}"""
            }
        }.use { srv ->
            val client = LyrionRpcClient("http://127.0.0.1:${srv.port}/jsonrpc.js")
            val ep = PocketEpisode(
                uuid = "ep-norm-1",
                podcastUuid = "pod-1",
                title = "Normal Episode",
                podcastTitle = "Show",
                url = "https://cdn.example.com/norm.mp3",
                posSec = 320,
                durationSec = 1800,
                imagePath = null
            )

            client.playPocketEpisode(mac, ep)

            val playRpc = recorded.first { it.cmd.getOrNull(1) == "pc_play" }
            assertTrue(playRpc.cmd.contains("pos:320"))
            assertFalse(playRpc.cmd.any { it.startsWith("start_pos:") })
        }
    }

    @Test
    fun playPocketEpisodeExplicitChapterSendsBothPosAndStartPosAndCoercesNegative() {
        val recorded = CopyOnWriteArrayList<RecordedRpc>()
        val mac = "aa:bb:cc:dd:ee:11"

        MiniJsonRpcServer { body ->
            val rpc = parseRpc(body)
            recorded.add(rpc)
            when (rpc.cmd.getOrNull(1)) {
                "board" -> """{"result":{"pocket_acc":"alice","tiles_loop":[]}}"""
                else -> """{"result":{"ok":1}}"""
            }
        }.use { srv ->
            val client = LyrionRpcClient("http://127.0.0.1:${srv.port}/jsonrpc.js")
            val savedEp = PocketEpisode(
                uuid = "ep-ch-1",
                podcastUuid = "pod-1",
                title = "Chapter Episode",
                podcastTitle = "Show",
                url = "https://cdn.example.com/ch.mp3",
                posSec = 500,
                durationSec = 3600,
                imagePath = null
            )

            // Selected chapter at 240s
            client.playPocketEpisode(mac, savedEp, startPosSec = 240)
            val rpc240 = recorded.last { it.cmd.getOrNull(1) == "pc_play" }
            assertTrue(rpc240.cmd.contains("pos:240"))
            assertTrue(rpc240.cmd.contains("start_pos:240"))

            // First chapter at 0s on episode saved at 500s
            client.playPocketEpisode(mac, savedEp, startPosSec = 0)
            val rpcZero = recorded.last { it.cmd.getOrNull(1) == "pc_play" }
            assertTrue(rpcZero.cmd.contains("pos:0"))
            assertTrue(rpcZero.cmd.contains("start_pos:0"))

            // Negative startPosSec is coerced to 0
            client.playPocketEpisode(mac, savedEp, startPosSec = -45)
            val rpcNeg = recorded.last { it.cmd.getOrNull(1) == "pc_play" }
            assertTrue(rpcNeg.cmd.contains("pos:0"))
            assertTrue(rpcNeg.cmd.contains("start_pos:0"))
            assertFalse(rpcNeg.cmd.any { it.startsWith("pos:-") || it.startsWith("start_pos:-") })
        }
    }

    @Test
    fun transferPlaybackAndResumeNeverSendStartPos() {
        val recorded = CopyOnWriteArrayList<RecordedRpc>()
        val fromMac = "aa:bb:cc:dd:ee:12"
        val toMac = "aa:bb:cc:dd:ee:13"

        MiniJsonRpcServer { body ->
            val rpc = parseRpc(body)
            recorded.add(rpc)
            val c0 = rpc.cmd.getOrNull(0)
            val c1 = rpc.cmd.getOrNull(1)
            when {
                c0 == "trm" && c1 == "board" ->
                    """{"result":{"pocket_acc":"alice","tiles_loop":[]}}"""
                c0 == "trm" && c1 == "session" ->
                    """{"result":{"active":1,"source":"pocket","ep_uuid":"ep-xfer-1","title":"Xfer Ep","subtitle":"Show","pos":410,"duration":1800}}"""
                c0 == "status" ->
                    """{"result":{"mode":"stop","time":410,"playlist_tracks":0,"playlist_cur_index":0,"playlist_loop":[{"url":"https://cdn.example.com/xfer.mp3"}]}}"""
                else -> """{"result":{"ok":1}}"""
            }
        }.use { srv ->
            val client = LyrionRpcClient("http://127.0.0.1:${srv.port}/jsonrpc.js")

            // Transfer zone playback
            client.transferPlayback(fromMac, toMac)
            assertEquals(1, recorded.count { it.cmd.getOrNull(1) == "pc_play" })
            val xferPlay = recorded.last { it.cmd.getOrNull(1) == "pc_play" }
            assertEquals(toMac, xferPlay.playerMac)
            assertTrue(xferPlay.cmd.contains("pos:410"))
            assertFalse(xferPlay.cmd.any { it.startsWith("start_pos:") })

            // Resume via resumeOrPlay (LyrionResumePlan.ResumePocketEpisode)
            client.resumeOrPlay(fromMac)
            assertEquals(2, recorded.count { it.cmd.getOrNull(1) == "pc_play" })
            val resumePlay = recorded.last { it.cmd.getOrNull(1) == "pc_play" }
            assertEquals(fromMac, resumePlay.playerMac)
            assertTrue(resumePlay.cmd.contains("pos:410"))
            assertFalse(resumePlay.cmd.any { it.startsWith("start_pos:") })

            // Resume tile (resume_pc)
            client.playTile(
                fromMac,
                BoardTile(
                    kind = "resume_pc",
                    acc = "alice",
                    name = "Resume Pocket Casts"
                )
            )
            assertEquals(3, recorded.count { it.cmd.getOrNull(1) == "pc_play" })
            val tileResumePlay = recorded.last { it.cmd.getOrNull(1) == "pc_play" }
            assertTrue(tileResumePlay.cmd.contains("resume:1"))
            assertFalse(tileResumePlay.cmd.any { it.startsWith("start_pos:") })
        }
    }
}
