package no.trm.mobil.lyrion

import no.trm.mobil.ui.PocketPodcastOrder
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ExtraPodcastsTest {

    private val answer = JSONObject(
        """{"items_loop":[
            {"id":"svca:abc","source_name":"Service A","title":"One","author":"A","image":"/imageproxy/https%3A%2F%2Fimg.example.com%2Fx/image.jpg"},
            {"id":"svcb:7","source_name":"Service B","title":"Two","author":""},
            {"id":"","source_name":"Service B","title":"No id"}],
            "sources_loop":[{"source_name":"Service A","ok":1},{"source_name":"Service C","ok":0,"error":"No answer"}]}"""
    )

    @Test
    fun readsPodcastsAndTellsWhichServiceFailed() {
        val extra = LyrionRpcClient.parseExtraPodcasts(answer)
        assertEquals(listOf("ext:svca:abc", "ext:svcb:7"), extra.podcasts.map { it.uuid })
        assertEquals("https://img.example.com/x", extra.podcasts[0].imagePath)
        assertEquals(listOf("Service C: No answer"), extra.problems)
        assertEquals(listOf("Service A", "Service B"), extra.podcasts.map { it.serviceName })
        assertEquals("svca:abc", ExtraPodcasts.serverIdOf("ext:svca:abc"))
        assertFalse(ExtraPodcasts.isExtra("8d78db50-0deb-0138-9f77-0acc26574db2"))
    }

    @Test
    fun readsEpisodes() {
        val podcast = LyrionRpcClient.parseExtraPodcasts(answer).podcasts[0]
        val page = LyrionRpcClient.parseExtraEpisodes(
            JSONObject(
                """{"has_more":1,"items_loop":[{"id":"svca:e1","title":"E","pos":30,"duration":600,"done":0},
                    {"id":"svca:e2","title":"F","pos":0,"duration":600,"done":1}]}"""
            ),
            podcast,
            offset = 50
        )
        assertTrue(page.hasMore)
        assertEquals(listOf(30, 0), page.items.map { it.posSec })
        assertEquals(listOf(0, 3), page.items.map { it.status })
        assertEquals("ext:svca:abc", page.items[0].podcastUuid)
        assertEquals(podcast.imagePath, page.items[0].imagePath)
    }

    @Test
    fun extraPodcastsCanBePlacedAmongTheOthers() {
        val pocket = PocketSubscription("p1", "P", "", null, sortPosition = 1)
        val pocket2 = PocketSubscription("p2", "Q", "", null, sortPosition = 0)
        val extra = LyrionRpcClient.parseExtraPodcasts(answer).podcasts
        val all = listOf(pocket, pocket2) + extra
        assertEquals(
            listOf("p2", "p1", "ext:svca:abc", "ext:svcb:7"),
            PocketPodcastOrder.apply(all, emptyList()).map { it.uuid }
        )
        assertEquals(
            listOf("ext:svcb:7", "p1", "p2", "ext:svca:abc"),
            PocketPodcastOrder.apply(all, listOf("ext:svcb:7", "p1", "p2")).map { it.uuid }
        )
    }

    @Test
    fun extraPodcastsGetTheSpokenWordControls() {
        assertTrue(LyrionFormatters.isSpokenWordSource("podcast"))
    }
}
