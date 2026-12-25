package no.trm.mobil.player

import androidx.media3.common.C
import androidx.media3.common.Player
import no.trm.mobil.TestStringResources
import no.trm.mobil.lyrion.NowPlayingState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Media3SeekRoutingTest {

    @Test
    fun `music skips tracks on next and previous`() {
        val next = Media3SeekRouter.resolveSeek(
            currentIndex = 1,
            requestedIndex = 2,
            positionMs = C.TIME_UNSET,
            seekCommand = Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
            source = "music",
            isLive = false,
            posSec = 42,
            durationSec = 240,
            lagSec = 0
        )
        assertEquals(Media3SeekRouter.Action.SkipTrack(1), next)

        val prev = Media3SeekRouter.resolveSeek(
            currentIndex = 1,
            requestedIndex = 0,
            positionMs = C.TIME_UNSET,
            seekCommand = Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
            source = "music",
            isLive = false,
            posSec = 42,
            durationSec = 240,
            lagSec = 0
        )
        assertEquals(Media3SeekRouter.Action.SkipTrack(-1), prev)
    }

    @Test
    fun `spoken word seeks plus 30s and minus 15s on next and previous`() {
        val fwd = Media3SeekRouter.resolveSeek(
            currentIndex = 1,
            requestedIndex = 2,
            positionMs = C.TIME_UNSET,
            seekCommand = Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
            source = "storytel",
            isLive = false,
            posSec = 100,
            durationSec = 3600,
            lagSec = 0
        )
        assertEquals(Media3SeekRouter.Action.SeekPosSec(130), fwd)

        val back = Media3SeekRouter.resolveSeek(
            currentIndex = 1,
            requestedIndex = 0,
            positionMs = C.TIME_UNSET,
            seekCommand = Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
            source = "pocket",
            isLive = false,
            posSec = 10,
            durationSec = 1200,
            lagSec = 0
        )
        assertEquals(Media3SeekRouter.Action.SeekPosSec(0), back)
    }

    @Test
    fun `nrk live shifts lag window minus 30s and plus 30s`() {
        val backLive = Media3SeekRouter.resolveSeek(
            currentIndex = 1,
            requestedIndex = 0,
            positionMs = C.TIME_UNSET,
            seekCommand = Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
            source = "nrk_live",
            isLive = true,
            posSec = 0,
            durationSec = 0,
            lagSec = 60
        )
        assertEquals(Media3SeekRouter.Action.SeekLiveLagSec(90), backLive)

        val fwdLive = Media3SeekRouter.resolveSeek(
            currentIndex = 1,
            requestedIndex = 2,
            positionMs = C.TIME_UNSET,
            seekCommand = Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
            source = "nrk_live",
            isLive = true,
            posSec = 0,
            durationSec = 0,
            lagSec = 60
        )
        assertEquals(Media3SeekRouter.Action.SeekLiveLagSec(30), fwdLive)
    }

    @Test
    fun `scrubbing in current item converts ms to clamped seconds`() {
        val scrub = Media3SeekRouter.resolveSeek(
            currentIndex = 1,
            requestedIndex = 1,
            positionMs = 95_000L,
            seekCommand = Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
            source = "music",
            isLive = false,
            posSec = 10,
            durationSec = 180,
            lagSec = 0
        )
        assertEquals(Media3SeekRouter.Action.SeekPosSec(95), scrub)
    }

    @Test
    fun `native playback marks active media item before first snapshot poll`() {
        val emptySnap = NowPlayingState(mode = "stop", title = "Ingenting spilles", queueTotal = 0)
        assertTrue(
            Media3SeekRouter.hasActiveMediaItem(
                engineActive = true,
                enginePlaying = true,
                np = emptySnap
            )
        )
        assertFalse(
            Media3SeekRouter.hasActiveMediaItem(
                engineActive = false,
                enginePlaying = true,
                np = emptySnap
            )
        )
        val nbFallback = TestStringResources.getString("nb", "playersvc_playing_fallback")
        val enFallback = TestStringResources.getString("en", "playersvc_playing_fallback")

        assertEquals("Spiller…", Media3SeekRouter.resolveNotificationTitle("Ingenting spilles", nbFallback))
        assertEquals("Spiller…", Media3SeekRouter.resolveNotificationTitle("", nbFallback))
        assertEquals("Spor 1", Media3SeekRouter.resolveNotificationTitle("Spor 1", nbFallback))

        assertEquals("Playing…", Media3SeekRouter.resolveNotificationTitle("Ingenting spilles", enFallback))
        assertEquals("Playing…", Media3SeekRouter.resolveNotificationTitle("", enFallback))
        assertEquals("Playing…", Media3SeekRouter.resolveNotificationTitle("Ingenting spilles"))
        assertEquals("Track 1", Media3SeekRouter.resolveNotificationTitle("Track 1", enFallback))
    }

    @Test
    fun `seek back and seek forward commands map to minus 15s and plus 30s`() {
        val backMusic = Media3SeekRouter.resolveSeek(
            currentIndex = 1,
            requestedIndex = 1,
            positionMs = C.TIME_UNSET,
            seekCommand = Player.COMMAND_SEEK_BACK,
            source = "music",
            isLive = false,
            posSec = 10,
            durationSec = 240,
            lagSec = 0
        )
        assertEquals(Media3SeekRouter.Action.SeekPosSec(0), backMusic)

        val fwdSpoken = Media3SeekRouter.resolveSeek(
            currentIndex = 1,
            requestedIndex = 1,
            positionMs = C.TIME_UNSET,
            seekCommand = Player.COMMAND_SEEK_FORWARD,
            source = "storytel",
            isLive = false,
            posSec = 100,
            durationSec = 120,
            lagSec = 0
        )
        assertEquals(Media3SeekRouter.Action.SeekPosSec(120), fwdSpoken)

        val backLive = Media3SeekRouter.resolveSeek(
            currentIndex = 1,
            requestedIndex = 1,
            positionMs = C.TIME_UNSET,
            seekCommand = Player.COMMAND_SEEK_BACK,
            source = "nrk_live",
            isLive = true,
            posSec = 0,
            durationSec = 0,
            lagSec = 60
        )
        assertEquals(Media3SeekRouter.Action.SeekLiveLagSec(75), backLive)

        val fwdLive = Media3SeekRouter.resolveSeek(
            currentIndex = 1,
            requestedIndex = 1,
            positionMs = C.TIME_UNSET,
            seekCommand = Player.COMMAND_SEEK_FORWARD,
            source = "nrk_live",
            isLive = true,
            posSec = 0,
            durationSec = 0,
            lagSec = 20
        )
        assertEquals(Media3SeekRouter.Action.SeekLiveLagSec(0), fwdLive)

        assertEquals(
            Media3SeekRouter.Action.SeekPosSec(85),
            Media3SeekRouter.resolveRelativeSeek(-15, isLive = false, posSec = 100, durationSec = 300, lagSec = 0)
        )
    }
}
