package no.trm.mobil.ui

import no.trm.mobil.lyrion.PocketSubscription
import org.junit.Assert.assertEquals
import org.junit.Test

class PocketPodcastOrderTest {
    private fun pod(uuid: String, pos: Int? = null) =
        PocketSubscription(uuid = uuid, title = uuid, author = "", imagePath = null, sortPosition = pos)

    private fun ids(list: List<PocketSubscription>) = list.map { it.uuid }

    @Test
    fun keepsServerOrderUntilTheFirstDrag() {
        assertEquals(listOf("b", "a"), ids(PocketPodcastOrder.apply(listOf(pod("b"), pod("a")), emptyList())))
        // Nobody has dragged anything in the Pocket Casts app: all positions are equal.
        assertEquals(listOf("b", "a"), ids(PocketPodcastOrder.apply(listOf(pod("b", 0), pod("a", 0)), emptyList())))
    }

    @Test
    fun startsWithTheOrderFromThePocketCastsApp() {
        val pods = listOf(pod("a", 3), pod("new"), pod("b", 1), pod("c", 2))
        assertEquals(listOf("b", "c", "a", "new"), ids(PocketPodcastOrder.apply(pods, emptyList())))
        assertEquals(listOf("c", "a", "b", "new"), ids(PocketPodcastOrder.apply(pods, listOf("c", "a", "b"))))
    }

    @Test
    fun newPodcastsComeLastAndRemovedOnesAreIgnored() {
        val pods = listOf(pod("a"), pod("new1"), pod("b"), pod("new2"))
        assertEquals(listOf("b", "a", "new1", "new2"), ids(PocketPodcastOrder.apply(pods, listOf("gone", "b", "a"))))
    }

    @Test
    fun movesForwardsAndBackwards() {
        val order = listOf("a", "b", "c", "d")
        assertEquals(listOf("b", "c", "a", "d"), PocketPodcastOrder.move(order, "a", "c"))
        assertEquals(listOf("d", "a", "b", "c"), PocketPodcastOrder.move(order, "d", "a"))
        assertEquals(order, PocketPodcastOrder.move(order, "a", "a"))
        assertEquals(order, PocketPodcastOrder.move(order, "a", "missing"))
    }
}
