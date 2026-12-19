package no.trm.mobil.player

import android.media.AudioManager
import no.trm.mobil.lyrion.LyrionResumePlan
import no.trm.mobil.lyrion.LyrionResumePlanner
import no.trm.mobil.lyrion.NowPlayingState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BluetoothDisconnectAndResumeTest {

    @Test
    fun `live paused player uses pause 0 unpause`() {
        val plan = LyrionResumePlanner.plan(
            liveMode = "pause",
            playlistTracks = 1,
            sessActive = true,
            sessSource = "storytel",
            sessChannel = "",
            sessLagSec = 0,
            sessBookId = "123",
            sessEpUuid = "",
            sessTitle = "Bok",
            sessSubtitle = "",
            sessStreamUrl = "",
            sessPosSec = 400,
            sessDurationSec = 1000,
            statusTimeSec = 400,
            fallbackSnapshot = null
        )
        assertEquals(LyrionResumePlan.Unpause, plan)
    }

    @Test
    fun `stopped player with active storytel session resumes book instead of no-op unpause`() {
        val plan = LyrionResumePlanner.plan(
            liveMode = "stop",
            playlistTracks = 0,
            sessActive = true,
            sessSource = "storytel",
            sessChannel = "",
            sessLagSec = 0,
            sessBookId = "98765",
            sessEpUuid = "",
            sessTitle = "Lydbok",
            sessSubtitle = "Forfatter",
            sessStreamUrl = "",
            sessPosSec = 1234,
            sessDurationSec = 36000,
            statusTimeSec = 0,
            fallbackSnapshot = NowPlayingState(mode = "pause", posSec = 1234)
        )
        assertEquals(LyrionResumePlan.ResumeStorytel("98765"), plan)
    }

    @Test
    fun `stopped player with stale storytel queue restarts the book instead of replaying old stream`() {
        val plan = LyrionResumePlanner.plan(
            liveMode = "stop",
            playlistTracks = 1,
            sessActive = false,
            sessSource = "",
            sessChannel = "",
            sessLagSec = 0,
            sessBookId = "",
            sessEpUuid = "",
            sessTitle = "",
            sessSubtitle = "",
            sessStreamUrl = "",
            sessPosSec = 0,
            sessDurationSec = 0,
            statusTimeSec = 0,
            fallbackSnapshot = null,
            persistedPosSec = 900,
            persistedSource = "storytel",
            persistedStorytelBookId = "555"
        )
        assertEquals(LyrionResumePlan.ResumeStorytel("555"), plan)
    }

    @Test
    fun `stopped player with active nrk live session resumes live channel with lag`() {
        val plan = LyrionResumePlanner.plan(
            liveMode = "stop",
            playlistTracks = 1,
            sessActive = true,
            sessSource = "nrk_live",
            sessChannel = "p2",
            sessLagSec = 120,
            sessBookId = "",
            sessEpUuid = "",
            sessTitle = "Dagsnytt",
            sessSubtitle = "NRK P2",
            sessStreamUrl = "",
            sessPosSec = 0,
            sessDurationSec = 0,
            statusTimeSec = 0,
            fallbackSnapshot = null
        )
        assertEquals(LyrionResumePlan.ResumeNrkLive("p2", 120), plan)
    }

    @Test
    fun `stopped music queue plays queue and restores saved position`() {
        val plan = LyrionResumePlanner.plan(
            liveMode = "stop",
            playlistTracks = 12,
            sessActive = false,
            sessSource = "music",
            sessChannel = "",
            sessLagSec = 0,
            sessBookId = "",
            sessEpUuid = "",
            sessTitle = "Spor",
            sessSubtitle = "Artist",
            sessStreamUrl = "",
            sessPosSec = 0,
            sessDurationSec = 240,
            statusTimeSec = 0,
            fallbackSnapshot = NowPlayingState(mode = "pause", source = "music", isLive = false, posSec = 95)
        )
        assertEquals(LyrionResumePlan.PlayQueue(restorePosSec = 95), plan)
    }

    @Test
    fun `permanent focus loss or bluetooth disconnect clears transient flag while transient loss keeps it`() {
        val policy = AudioFocusPolicyState()
        val rTransient = policy.onFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT, isInCall = false)
        assertTrue(rTransient is AudioFocusPolicyState.Reaction.PauseImmediate)
        assertTrue(policy.pausedByTransientLoss)
        assertFalse(policy.blockedByCall)

        val rPermanent = policy.onFocusChange(AudioManager.AUDIOFOCUS_LOSS, isInCall = false)
        assertTrue(rPermanent is AudioFocusPolicyState.Reaction.PauseImmediate)
        assertFalse(policy.pausedByTransientLoss)
    }
}
