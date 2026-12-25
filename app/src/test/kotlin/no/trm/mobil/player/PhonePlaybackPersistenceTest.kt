package no.trm.mobil.player

import androidx.media3.common.Player
import no.trm.mobil.TestStringResources
import no.trm.mobil.lyrion.LyrionResumePlan
import no.trm.mobil.lyrion.LyrionResumePlanner
import no.trm.mobil.lyrion.NowPlayingState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhonePlaybackPersistenceTest {

    @Test
    fun mergeSnapshotPreservesPosAcrossLyrionStopResetForSameTrack() {
        val playingSnap = NowPlayingState(
            mode = "play",
            title = "Dagsnytt 18",
            artist = "NRK Radio",
            source = "nrk_prog",
            isLive = false,
            channel = "dagsnytt_atten",
            posSec = 1122,
            durationSec = 3540,
            trackUrl = "https://podkast.nrk.no/fil/dagsnytt_atten/123.mp3"
        )
        val first = PhonePlaybackStateCodec.mergeSnapshotPreservingProgress(
            previous = null,
            incoming = playingSnap,
            nowMs = 1000L
        )
        assertNotNull(first)
        assertEquals(1122, first!!.posSec)

        // Lyrion sender ofte mode="stop" med posSec=0 når motoren/strømmen stopper
        val stoppedResetSnap = playingSnap.copy(mode = "stop", posSec = 0)
        val merged = PhonePlaybackStateCodec.mergeSnapshotPreservingProgress(
            previous = first,
            incoming = stoppedResetSnap,
            nowMs = 2000L
        )!!
        assertEquals(1122, merged.posSec)

        val fixedSnapshot = PhonePlaybackStateCodec.applyPreservedPosToSnapshot(stoppedResetSnap, merged)
        assertEquals(1122, fixedSnapshot.posSec)
    }

    @Test
    fun finishedTrackOrNewTrackResetsToZeroNormally() {
        val nearEndSnap = NowPlayingState(
            mode = "play",
            title = "Episode A",
            source = "pocket",
            posSec = 1796,
            durationSec = 1800,
            trackUrl = "https://cdn.example/a.mp3"
        )
        val savedNearEnd = PhonePlaybackStateCodec.mergeSnapshotPreservingProgress(null, nearEndSnap, nowMs = 1L)!!
        val stoppedAtEnd = PhonePlaybackStateCodec.mergeSnapshotPreservingProgress(
            previous = savedNearEnd,
            incoming = nearEndSnap.copy(mode = "stop", posSec = 0),
            nowMs = 2L
        )!!
        assertEquals(0, stoppedAtEnd.posSec)

        val nextTrack = NowPlayingState(
            mode = "play",
            title = "Episode B",
            source = "pocket",
            posSec = 0,
            durationSec = 1500,
            trackUrl = "https://cdn.example/b.mp3"
        )
        val switched = PhonePlaybackStateCodec.mergeSnapshotPreservingProgress(
            previous = PhonePlaybackStateCodec.mergeSnapshotPreservingProgress(null, nearEndSnap.copy(posSec = 400), nowMs = 1L),
            incoming = nextTrack,
            nowMs = 3L
        )!!
        assertEquals(0, switched.posSec)
    }

    @Test
    fun serializeAndHistoryUpsertDeduplicateAndCapAtThirty() {
        val snap = NowPlayingState(
            mode = "pause",
            title = "In Time",
            artist = "FKA twigs",
            album = "M3LL155X",
            badge = "TIDAL",
            source = "music",
            posSec = 84,
            durationSec = 245,
            trackId = "9911",
            queueIndex = 3,
            queueTotal = 12
        )
        val persisted = PhonePlaybackStateCodec.mergeSnapshotPreservingProgress(
            previous = null,
            incoming = snap,
            activeMediaIdHint = "trm_play:track:9911",
            nowMs = 5000L
        )!!
        val roundTrip = PhonePlaybackStateCodec.deserializePlayback(
            PhonePlaybackStateCodec.serializePlayback(persisted)
        )
        assertEquals(persisted, roundTrip)

        var history = emptyList<ListeningHistoryEntry>()
        for (i in 1..35) {
            val s = snap.copy(trackId = "$i", title = "Spor $i", posSec = i * 10)
            val p = PhonePlaybackStateCodec.mergeSnapshotPreservingProgress(null, s, nowMs = i.toLong())!!
            val e = PhonePlaybackStateCodec.buildHistoryEntry(p)!!
            history = PhonePlaybackStateCodec.upsertHistory(history, e, maxEntries = 30)
        }
        assertEquals(30, history.size)
        assertEquals("Spor 35", history.first().title)

        // Oppdatering av eksisterende innslag løfter den til toppen uten duplikat
        val replayed = PhonePlaybackStateCodec.mergeSnapshotPreservingProgress(
            null,
            snap.copy(trackId = "10", title = "Spor 10", posSec = 200),
            nowMs = 999L
        )!!
        history = PhonePlaybackStateCodec.upsertHistory(history, PhonePlaybackStateCodec.buildHistoryEntry(replayed)!!, maxEntries = 30)
        assertEquals(30, history.size)
        assertEquals("Spor 10", history.first().title)

        val histRoundTrip = PhonePlaybackStateCodec.deserializeHistory(
            PhonePlaybackStateCodec.serializeHistory(history)
        )
        assertEquals(history, histRoundTrip)
    }

    @Test
    fun media3StateDiffSuppressesRoutinePollingAndTriggersOnSeekOrTrackChange() {
        val sig = Media3StateDiff.StructuralSignature(
            hasTrack = true,
            isPlaying = true,
            pbState = Player.STATE_READY,
            title = "Dagsnytt 18",
            artist = "NRK Radio",
            album = "NRK Podkast",
            artworkUriStr = "content://no.trm.mobil.artwork/art/abc.jpg",
            durationSec = 3600,
            isLive = false,
            mediaId = "trm_cur_1"
        )
        assertTrue(Media3StateDiff.shouldInvalidate(null, sig, expectedPosSec = 100, incomingPosSec = 100))
        assertFalse(Media3StateDiff.shouldInvalidate(sig, sig, expectedPosSec = 104, incomingPosSec = 105))
        assertTrue(Media3StateDiff.shouldInvalidate(sig, sig, expectedPosSec = 104, incomingPosSec = 140))
        assertTrue(Media3StateDiff.shouldInvalidate(sig, sig.copy(title = "Ny episode"), expectedPosSec = 104, incomingPosSec = 104))
    }

    @Test
    fun resumePlannerUsesPersistedQueueIndexPosAndPocketUuidFallback() {
        val queuePlan = LyrionResumePlanner.plan(
            liveMode = "stop",
            playlistTracks = 10,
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
            currentQueueIndexZeroBased = 0,
            persistedQueueIndexZeroBased = 4,
            persistedPosSec = 132
        )
        assertEquals(LyrionResumePlan.PlayQueue(restorePosSec = 132, targetQueueIndexZeroBased = 4), queuePlan)

        val pocketFallback = LyrionResumePlanner.plan(
            liveMode = "stop",
            playlistTracks = 0,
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
            persistedPosSec = 745,
            persistedSource = "pocket",
            persistedPocketUuid = "pc-ep-99",
            persistedTrackUrl = "https://cdn.example/pod.mp3",
            persistedTitle = "Lang podkast",
            persistedSubtitle = "Aftenposten",
            persistedDurationSec = 2400
        )
        assertTrue(pocketFallback is LyrionResumePlan.ResumePocketEpisode)
        val ep = (pocketFallback as LyrionResumePlan.ResumePocketEpisode).ep
        assertEquals("pc-ep-99", ep.uuid)
        assertEquals(745, ep.posSec)
    }

    @Test
    fun deriveServiceTagAndHistoryEntrySupportNorwegianAndEnglishLibraryLabels() {
        val localMusic = NowPlayingState(
            mode = "play",
            title = "Abbey Road",
            artist = "The Beatles",
            source = "music",
            posSec = 42,
            durationSec = 240,
            trackId = "501"
        )
        val nbLibrary = TestStringResources.getString("nb", "playersvc_tag_library")
        val enLibrary = TestStringResources.getString("en", "playersvc_tag_library")

        assertEquals("Bibliotek", PhonePlaybackStateCodec.deriveServiceTag(localMusic, libraryLabel = nbLibrary))
        assertEquals("Library", PhonePlaybackStateCodec.deriveServiceTag(localMusic, libraryLabel = enLibrary))

        val persisted = PhonePlaybackStateCodec.mergeSnapshotPreservingProgress(null, localMusic, nowMs = 100L)!!
        val nbEntry = PhonePlaybackStateCodec.buildHistoryEntry(persisted, libraryLabel = nbLibrary)!!
        val enEntry = PhonePlaybackStateCodec.buildHistoryEntry(persisted, libraryLabel = enLibrary)!!
        assertEquals("Bibliotek", nbEntry.serviceTag)
        assertEquals("Library", enEntry.serviceTag)
    }
}
