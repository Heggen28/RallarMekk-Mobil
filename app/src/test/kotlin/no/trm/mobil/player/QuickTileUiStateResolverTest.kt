package no.trm.mobil.player

import android.service.quicksettings.Tile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuickTileUiStateResolverTest {

    @Test
    fun missingProfileShowsSetupHintAndOpensApp() {
        val model = QuickTileUiStateResolver.resolve(
            hasProfile = false,
            slimPortBlocked = false,
            phase = PhonePlayerPhase.OFF,
            isPlayingAudio = false,
            currentTitle = ""
        )
        assertEquals(Tile.STATE_INACTIVE, model.tileState)
        assertEquals("Oppsett kreves", model.subtitle)
        assertTrue(model.opensAppOnTap)
    }

    @Test
    fun blockedSlimPortShowsRemoteOnlyAndOpensApp() {
        val model = QuickTileUiStateResolver.resolve(
            hasProfile = true,
            slimPortBlocked = true,
            phase = PhonePlayerPhase.BLOCKED_SLIM_PORT,
            isPlayingAudio = false,
            currentTitle = "Dagsnytt 18"
        )
        assertEquals(Tile.STATE_INACTIVE, model.tileState)
        assertEquals("Kun fjernkontroll", model.subtitle)
        assertTrue(model.opensAppOnTap)
    }

    @Test
    fun playingStateIsActiveAndShowsTrackTitle() {
        val model = QuickTileUiStateResolver.resolve(
            hasProfile = true,
            slimPortBlocked = false,
            phase = PhonePlayerPhase.PLAYING,
            isPlayingAudio = true,
            currentTitle = "NRK P2"
        )
        assertEquals(Tile.STATE_ACTIVE, model.tileState)
        assertEquals("NRK P2", model.subtitle)
        assertFalse(model.opensAppOnTap)
    }

    @Test
    fun startingStateIsActiveAndShowsConnecting() {
        val model = QuickTileUiStateResolver.resolve(
            hasProfile = true,
            slimPortBlocked = false,
            phase = PhonePlayerPhase.STARTING,
            isPlayingAudio = false,
            currentTitle = "Ingenting spilles"
        )
        assertEquals(Tile.STATE_ACTIVE, model.tileState)
        assertEquals("Kobler til…", model.subtitle)
        assertFalse(model.opensAppOnTap)
    }

    @Test
    fun connectedPausedStateShowsPausedWithTitle() {
        val model = QuickTileUiStateResolver.resolve(
            hasProfile = true,
            slimPortBlocked = false,
            phase = PhonePlayerPhase.CONNECTED,
            isPlayingAudio = false,
            currentTitle = "Boktittel"
        )
        assertEquals(Tile.STATE_INACTIVE, model.tileState)
        assertEquals("Pauset · Boktittel", model.subtitle)
        assertFalse(model.opensAppOnTap)
    }

    @Test
    fun offStateShowsIdleTitleOrDefaultPrompt() {
        val withTitle = QuickTileUiStateResolver.resolve(
            hasProfile = true,
            slimPortBlocked = false,
            phase = PhonePlayerPhase.OFF,
            isPlayingAudio = false,
            currentTitle = "Radio Paradise"
        )
        assertEquals(Tile.STATE_INACTIVE, withTitle.tileState)
        assertEquals("Radio Paradise", withTitle.subtitle)
        assertFalse(withTitle.opensAppOnTap)

        val empty = QuickTileUiStateResolver.resolve(
            hasProfile = true,
            slimPortBlocked = false,
            phase = PhonePlayerPhase.OFF,
            isPlayingAudio = false,
            currentTitle = "Ingenting spilles"
        )
        assertEquals("Trykk for avspilling", empty.subtitle)
    }

    @Test
    fun lockedDeviceHidesPlaybackTitleFromQuickTile() {
        val lockedPlaying = QuickTileUiStateResolver.resolve(
            hasProfile = true,
            slimPortBlocked = false,
            phase = PhonePlayerPhase.PLAYING,
            isPlayingAudio = true,
            currentTitle = "Hemmelig podkast",
            isDeviceLocked = true
        )
        assertEquals("Spiller på telefon", lockedPlaying.subtitle)

        val lockedPaused = QuickTileUiStateResolver.resolve(
            hasProfile = true,
            slimPortBlocked = false,
            phase = PhonePlayerPhase.CONNECTED,
            isPlayingAudio = false,
            currentTitle = "Hemmelig bok",
            isDeviceLocked = true
        )
        assertEquals("Pauset", lockedPaused.subtitle)

        val unlockedPlaying = QuickTileUiStateResolver.resolve(
            hasProfile = true,
            slimPortBlocked = false,
            phase = PhonePlayerPhase.PLAYING,
            isPlayingAudio = true,
            currentTitle = "Hemmelig podkast",
            isDeviceLocked = false
        )
        assertEquals("Hemmelig podkast", unlockedPlaying.subtitle)
    }
}
