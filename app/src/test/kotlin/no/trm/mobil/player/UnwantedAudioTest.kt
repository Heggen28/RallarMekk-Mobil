package no.trm.mobil.player

import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UnwantedAudioTest {

    private fun auto(
        key: Int = KeyEvent.KEYCODE_MEDIA_PLAY,
        fromBt: Boolean = true,
        hasOutput: Boolean = true,
        since: Long? = null
    ) = BluetoothAutoPlayPolicy.isLikelyAutomaticPlay(key, fromBt, hasOutput, since)

    @Test
    fun `play right after bluetooth connects is ignored`() {
        assertTrue(auto(since = 0L))
        assertTrue(auto(since = 9_999L))
        assertTrue("før lydutgangen er klar", auto(hasOutput = false, since = null))
    }

    @Test
    fun `play pressed later or without bluetooth connect works`() {
        assertFalse(auto(since = 10_000L))
        assertFalse(auto(since = null))
        assertFalse(auto(fromBt = false, hasOutput = false, since = null))
    }

    @Test
    fun `wired headset button and pause are never blocked`() {
        for (key in listOf(
            KeyEvent.KEYCODE_HEADSETHOOK,
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
            KeyEvent.KEYCODE_MEDIA_PAUSE
        )) {
            assertFalse(auto(key = key, hasOutput = false, since = 100L))
            assertFalse(BluetoothAutoPlayPolicy.isLikelyAutomaticPlayOnColdStart(key, 100L))
        }
    }

    @Test
    fun `bluetooth connect in the background does not start the engine outside a car`() {
        assertFalse(BluetoothAutoPlayPolicy.shouldPrewarmEngine(appInForeground = false, carMode = false))
        assertTrue(BluetoothAutoPlayPolicy.shouldPrewarmEngine(appInForeground = true, carMode = false))
        assertTrue(BluetoothAutoPlayPolicy.shouldPrewarmEngine(appInForeground = false, carMode = true))
    }

    @Test
    fun `play that wakes a dead app is ignored only the first seconds`() {
        assertTrue(BluetoothAutoPlayPolicy.isLikelyAutomaticPlayOnColdStart(KeyEvent.KEYCODE_MEDIA_PLAY, 300L))
        assertFalse(BluetoothAutoPlayPolicy.isLikelyAutomaticPlayOnColdStart(KeyEvent.KEYCODE_MEDIA_PLAY, 4_000L))
    }

    @Test
    fun `pause is remembered until lyrion confirms the same pause`() {
        val p = UnconfirmedPause()
        assertFalse(p.isPending)
        val first = p.request()
        assertTrue(p.isPending)
        p.clear() // spill
        assertFalse(p.isPending)
        val second = p.request()
        p.confirm(first)
        assertTrue("en eldre pause bekrefter ikke en nyere", p.isPending)
        p.confirm(second)
        assertFalse(p.isPending)
    }

    @Test
    fun `volume echo from lyrion never changes the phone step`() {
        for (max in listOf(15, 25, 30, 100)) {
            for (step in 0..max) {
                val pct = PhoneVolumeMapper.stepToPercent(step, max)
                assertEquals("max=$max", step, PhoneVolumeMapper.percentToStep(pct, max))
            }
        }
    }

    @Test
    fun `low volume is not muted and never above the requested percent`() {
        assertEquals(0, PhoneVolumeMapper.percentToStep(0, 15))
        assertEquals(1, PhoneVolumeMapper.percentToStep(3, 15))
        assertEquals(7, PhoneVolumeMapper.percentToStep(50, 15))
        assertEquals(15, PhoneVolumeMapper.percentToStep(100, 15))
    }

    @Test
    fun `one step down from the real zone volume is always lower`() {
        assertEquals(17, RemoteVolumeLogic.computeSteppedVolume(20, -3, 100))
        assertEquals(0, RemoteVolumeLogic.computeSteppedVolume(2, -3, 100))
    }
}
