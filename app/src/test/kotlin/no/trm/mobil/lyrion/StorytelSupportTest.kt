package no.trm.mobil.lyrion

import java.io.IOException
import java.net.SocketTimeoutException
import no.trm.mobil.ui.RoonTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class StorytelSupportTest {

    @Test
    fun canAnswerIsParsedFromNumbersAndText() {
        assertEquals(true, StorytelSupport.parseCan(1))
        assertEquals(true, StorytelSupport.parseCan("1"))
        assertEquals(false, StorytelSupport.parseCan(0))
        assertEquals(false, StorytelSupport.parseCan("0"))
        assertNull(StorytelSupport.parseCan(null))
        assertNull(StorytelSupport.parseCan(""))
    }

    @Test
    fun savedValueOnlyChangesWhenServerAnswers() {
        assertTrue(StorytelSupport.nextValue(saved = true, answer = null))
        assertFalse(StorytelSupport.nextValue(saved = false, answer = null))
        assertFalse(StorytelSupport.nextValue(saved = true, answer = false))
        assertTrue(StorytelSupport.nextValue(saved = false, answer = true))
    }

    @Test
    fun storytelTabIsVisibleOnlyWhenServerHasIt() {
        assertEquals(RoonTab.entries.toList(), RoonTab.visible(hasStorytel = true))
        assertEquals(
            listOf(RoonTab.OVERSIKT, RoonTab.MUSIKK_TIDAL, RoonTab.NRK, RoonTab.PODKASTER),
            RoonTab.visible(hasStorytel = false)
        )
    }

    @Test
    fun seekFallsBackToTimeOnPlainLyrion() {
        val calls = mutableListOf<String>()
        LyrionRpcClient.runSeekWithFallback(
            allowFallback = true,
            trmSeek = { calls += "trm"; throw IOException("unexpected end of stream") },
            plainSeek = { calls += "time" }
        )
        assertEquals(listOf("trm", "time"), calls)
    }

    @Test
    fun seekDoesNotFallBackWhenItWorksOrWhenLagIsUsedOrOnTimeout() {
        val calls = mutableListOf<String>()
        LyrionRpcClient.runSeekWithFallback(true, { calls += "trm" }, { calls += "time" })
        assertThrows(IOException::class.java) {
            LyrionRpcClient.runSeekWithFallback(false, { throw IOException("x") }, { calls += "time" })
        }
        assertThrows(SocketTimeoutException::class.java) {
            LyrionRpcClient.runSeekWithFallback(true, { throw SocketTimeoutException() }, { calls += "time" })
        }
        assertThrows(LyrionServerErrorException::class.java) {
            LyrionRpcClient.runSeekWithFallback(true, { throw LyrionServerErrorException("refused") }, { calls += "time" })
        }
        assertEquals(listOf("trm"), calls)
    }
}
