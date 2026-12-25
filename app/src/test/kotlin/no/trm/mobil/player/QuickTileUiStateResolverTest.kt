package no.trm.mobil.player

import android.service.quicksettings.Tile
import no.trm.mobil.TestStringResources
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuickTileUiStateResolverTest {

    private val nbStrings = TestStringResources.nbQuickTileStrings()
    private val enStrings = TestStringResources.enQuickTileStrings()

    @Test
    fun missingProfileShowsSetupHintAndOpensApp() {
        val modelNb = QuickTileUiStateResolver.resolve(
            hasProfile = false,
            slimPortBlocked = false,
            phase = PhonePlayerPhase.OFF,
            isPlayingAudio = false,
            currentTitle = "",
            strings = nbStrings
        )
        assertEquals(Tile.STATE_INACTIVE, modelNb.tileState)
        assertEquals("Oppsett kreves", modelNb.subtitle)
        assertTrue(modelNb.opensAppOnTap)

        val modelEn = QuickTileUiStateResolver.resolve(
            hasProfile = false,
            slimPortBlocked = false,
            phase = PhonePlayerPhase.OFF,
            isPlayingAudio = false,
            currentTitle = "",
            strings = enStrings
        )
        assertEquals(Tile.STATE_INACTIVE, modelEn.tileState)
        assertEquals("Setup required", modelEn.subtitle)
        assertTrue(modelEn.opensAppOnTap)
    }

    @Test
    fun blockedSlimPortShowsRemoteOnlyAndOpensApp() {
        val modelNb = QuickTileUiStateResolver.resolve(
            hasProfile = true,
            slimPortBlocked = true,
            phase = PhonePlayerPhase.BLOCKED_SLIM_PORT,
            isPlayingAudio = false,
            currentTitle = "Dagsnytt 18",
            strings = nbStrings
        )
        assertEquals(Tile.STATE_INACTIVE, modelNb.tileState)
        assertEquals("Kun fjernkontroll", modelNb.subtitle)
        assertTrue(modelNb.opensAppOnTap)

        val modelEn = QuickTileUiStateResolver.resolve(
            hasProfile = true,
            slimPortBlocked = true,
            phase = PhonePlayerPhase.BLOCKED_SLIM_PORT,
            isPlayingAudio = false,
            currentTitle = "Dagsnytt 18",
            strings = enStrings
        )
        assertEquals(Tile.STATE_INACTIVE, modelEn.tileState)
        assertEquals("Remote control only", modelEn.subtitle)
        assertTrue(modelEn.opensAppOnTap)
    }

    @Test
    fun playingStateIsActiveAndShowsTrackTitle() {
        for (strings in listOf(nbStrings, enStrings)) {
            val model = QuickTileUiStateResolver.resolve(
                hasProfile = true,
                slimPortBlocked = false,
                phase = PhonePlayerPhase.PLAYING,
                isPlayingAudio = true,
                currentTitle = "NRK P2",
                strings = strings
            )
            assertEquals(Tile.STATE_ACTIVE, model.tileState)
            assertEquals("NRK P2", model.subtitle)
            assertFalse(model.opensAppOnTap)
        }
    }

    @Test
    fun startingStateIsActiveAndShowsConnecting() {
        val modelNb = QuickTileUiStateResolver.resolve(
            hasProfile = true,
            slimPortBlocked = false,
            phase = PhonePlayerPhase.STARTING,
            isPlayingAudio = false,
            currentTitle = "Ingenting spilles",
            strings = nbStrings
        )
        assertEquals(Tile.STATE_ACTIVE, modelNb.tileState)
        assertEquals("Kobler til…", modelNb.subtitle)
        assertFalse(modelNb.opensAppOnTap)

        val modelEn = QuickTileUiStateResolver.resolve(
            hasProfile = true,
            slimPortBlocked = false,
            phase = PhonePlayerPhase.STARTING,
            isPlayingAudio = false,
            currentTitle = "Ingenting spilles",
            strings = enStrings
        )
        assertEquals(Tile.STATE_ACTIVE, modelEn.tileState)
        assertEquals("Connecting…", modelEn.subtitle)
        assertFalse(modelEn.opensAppOnTap)
    }

    @Test
    fun connectedPausedStateShowsPausedWithTitle() {
        val modelNb = QuickTileUiStateResolver.resolve(
            hasProfile = true,
            slimPortBlocked = false,
            phase = PhonePlayerPhase.CONNECTED,
            isPlayingAudio = false,
            currentTitle = "Boktittel",
            strings = nbStrings
        )
        assertEquals(Tile.STATE_INACTIVE, modelNb.tileState)
        assertEquals("Pauset · Boktittel", modelNb.subtitle)
        assertFalse(modelNb.opensAppOnTap)

        val modelEn = QuickTileUiStateResolver.resolve(
            hasProfile = true,
            slimPortBlocked = false,
            phase = PhonePlayerPhase.CONNECTED,
            isPlayingAudio = false,
            currentTitle = "Book title",
            strings = enStrings
        )
        assertEquals(Tile.STATE_INACTIVE, modelEn.tileState)
        assertEquals("Paused · Book title", modelEn.subtitle)
        assertFalse(modelEn.opensAppOnTap)
    }

    @Test
    fun errorStateShowsTapToRetryInBothLocales() {
        val modelNb = QuickTileUiStateResolver.resolve(
            hasProfile = true,
            slimPortBlocked = false,
            phase = PhonePlayerPhase.ERROR,
            isPlayingAudio = false,
            currentTitle = "",
            strings = nbStrings
        )
        assertEquals(Tile.STATE_INACTIVE, modelNb.tileState)
        assertEquals("Trykk for nytt forsøk", modelNb.subtitle)
        assertFalse(modelNb.opensAppOnTap)

        val modelEn = QuickTileUiStateResolver.resolve(
            hasProfile = true,
            slimPortBlocked = false,
            phase = PhonePlayerPhase.ERROR,
            isPlayingAudio = false,
            currentTitle = "",
            strings = enStrings
        )
        assertEquals(Tile.STATE_INACTIVE, modelEn.tileState)
        assertEquals("Tap to retry", modelEn.subtitle)
        assertFalse(modelEn.opensAppOnTap)
    }

    @Test
    fun offStateShowsIdleTitleOrDefaultPrompt() {
        for (strings in listOf(nbStrings, enStrings)) {
            val withTitle = QuickTileUiStateResolver.resolve(
                hasProfile = true,
                slimPortBlocked = false,
                phase = PhonePlayerPhase.OFF,
                isPlayingAudio = false,
                currentTitle = "Radio Paradise",
                strings = strings
            )
            assertEquals(Tile.STATE_INACTIVE, withTitle.tileState)
            assertEquals("Radio Paradise", withTitle.subtitle)
            assertFalse(withTitle.opensAppOnTap)
        }

        val emptyNb = QuickTileUiStateResolver.resolve(
            hasProfile = true,
            slimPortBlocked = false,
            phase = PhonePlayerPhase.OFF,
            isPlayingAudio = false,
            currentTitle = "Ingenting spilles",
            strings = nbStrings
        )
        assertEquals("Trykk for avspilling", emptyNb.subtitle)

        val emptyEn = QuickTileUiStateResolver.resolve(
            hasProfile = true,
            slimPortBlocked = false,
            phase = PhonePlayerPhase.OFF,
            isPlayingAudio = false,
            currentTitle = "Ingenting spilles",
            strings = enStrings
        )
        assertEquals("Tap to play", emptyEn.subtitle)
    }

    @Test
    fun lockedDeviceHidesPlaybackTitleFromQuickTile() {
        val lockedPlayingNb = QuickTileUiStateResolver.resolve(
            hasProfile = true,
            slimPortBlocked = false,
            phase = PhonePlayerPhase.PLAYING,
            isPlayingAudio = true,
            currentTitle = "Hemmelig podkast",
            isDeviceLocked = true,
            strings = nbStrings
        )
        assertEquals("Spiller på telefon", lockedPlayingNb.subtitle)

        val lockedPlayingEn = QuickTileUiStateResolver.resolve(
            hasProfile = true,
            slimPortBlocked = false,
            phase = PhonePlayerPhase.PLAYING,
            isPlayingAudio = true,
            currentTitle = "Secret podcast",
            isDeviceLocked = true,
            strings = enStrings
        )
        assertEquals("Playing on phone", lockedPlayingEn.subtitle)

        val lockedPausedNb = QuickTileUiStateResolver.resolve(
            hasProfile = true,
            slimPortBlocked = false,
            phase = PhonePlayerPhase.CONNECTED,
            isPlayingAudio = false,
            currentTitle = "Hemmelig bok",
            isDeviceLocked = true,
            strings = nbStrings
        )
        assertEquals("Pauset", lockedPausedNb.subtitle)

        val lockedPausedEn = QuickTileUiStateResolver.resolve(
            hasProfile = true,
            slimPortBlocked = false,
            phase = PhonePlayerPhase.CONNECTED,
            isPlayingAudio = false,
            currentTitle = "Secret book",
            isDeviceLocked = true,
            strings = enStrings
        )
        assertEquals("Paused", lockedPausedEn.subtitle)

        val unlockedPlaying = QuickTileUiStateResolver.resolve(
            hasProfile = true,
            slimPortBlocked = false,
            phase = PhonePlayerPhase.PLAYING,
            isPlayingAudio = true,
            currentTitle = "Hemmelig podkast",
            isDeviceLocked = false,
            strings = nbStrings
        )
        assertEquals("Hemmelig podkast", unlockedPlaying.subtitle)
    }
}
