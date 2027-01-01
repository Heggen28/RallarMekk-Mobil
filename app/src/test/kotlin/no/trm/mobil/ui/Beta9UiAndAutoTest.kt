package no.trm.mobil.ui

import no.trm.mobil.lyrion.ChapterItem
import no.trm.mobil.lyrion.LyrionAppEntry
import no.trm.mobil.lyrion.LyrionRpcClient
import no.trm.mobil.lyrion.NowPlayingState
import no.trm.mobil.lyrion.NrkChannel
import no.trm.mobil.lyrion.PocketEpisode
import no.trm.mobil.lyrion.PreferredStreamingService
import no.trm.mobil.lyrion.StorytelBook
import no.trm.mobil.player.AutoCustomAction
import no.trm.mobil.player.AutoCustomLayoutResolver
import no.trm.mobil.player.AutoLayoutMode
import no.trm.mobil.player.AutoMenuCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * JVM unit tests covering Beta 9 responsive layouts, preferred streaming service serialization,
 * source-aware Android Auto Media3 custom layouts, AutoLibraryTree Beta 9 enhancements, and NRK EPG parsing.
 */
class Beta9UiAndAutoTest {

    @Test
    fun responsiveLayoutResolvesPhoneAndTabletOrientations() {
        val phonePortrait = ResponsiveLayout.resolveDeviceLayout(widthDp = 412, heightDp = 915)
        assertEquals(TrmDeviceLayout.PHONE_PORTRAIT, phonePortrait)
        assertFalse(phonePortrait.isTablet)
        assertFalse(phonePortrait.isLandscape)
        assertFalse(phonePortrait.useNavigationRail)
        assertFalse(phonePortrait.useDockedTabletTransportBar)
        assertEquals(2, phonePortrait.overviewColumns)

        val phoneLandscape = ResponsiveLayout.resolveDeviceLayout(widthDp = 915, heightDp = 412)
        assertEquals(TrmDeviceLayout.PHONE_LANDSCAPE, phoneLandscape)
        assertFalse(phoneLandscape.isTablet)
        assertTrue(phoneLandscape.isLandscape)
        assertTrue(phoneLandscape.useNavigationRail)
        assertTrue(phoneLandscape.useTwoColumnNowPlaying)
        assertFalse(phoneLandscape.useDockedTabletTransportBar)
        assertEquals(3, phoneLandscape.overviewColumns)

        val tabletPortrait = ResponsiveLayout.resolveDeviceLayout(widthDp = 768, heightDp = 1024)
        assertEquals(TrmDeviceLayout.TABLET_PORTRAIT, tabletPortrait)
        assertTrue(tabletPortrait.isTablet)
        assertFalse(tabletPortrait.isLandscape)
        assertTrue(tabletPortrait.useNavigationRail)
        assertTrue(tabletPortrait.useDockedTabletTransportBar)
        assertFalse(tabletPortrait.useMasterDetailLists)
        assertEquals(2, tabletPortrait.overviewColumns)

        val tabletLandscape = ResponsiveLayout.resolveDeviceLayout(widthDp = 1280, heightDp = 800)
        assertEquals(TrmDeviceLayout.TABLET_LANDSCAPE, tabletLandscape)
        assertTrue(tabletLandscape.isTablet)
        assertTrue(tabletLandscape.isLandscape)
        assertTrue(tabletLandscape.useNavigationRail)
        assertTrue(tabletLandscape.showWideRailLabels)
        assertTrue(tabletLandscape.useDockedTabletTransportBar)
        assertTrue(tabletLandscape.useTwoColumnNowPlaying)
        assertTrue(tabletLandscape.useMasterDetailLists)
        assertEquals(3, tabletLandscape.overviewColumns)
    }

    @Test
    fun preferredStreamingServiceFromWireHandlesDefaultsAndRoundTrips() {
        assertEquals(PreferredStreamingService.TIDAL, PreferredStreamingService.fromWire(null))
        assertEquals(PreferredStreamingService.TIDAL, PreferredStreamingService.fromWire(""))
        assertEquals(PreferredStreamingService.TIDAL, PreferredStreamingService.fromWire("unknown_service"))

        for (service in PreferredStreamingService.entries) {
            assertEquals(service, PreferredStreamingService.fromWire(service.wireValue))
            assertEquals(service, PreferredStreamingService.fromWire(service.wireValue.uppercase()))
            assertEquals(service, PreferredStreamingService.fromWire(service.lyrionCmd))
        }

        assertEquals(PreferredStreamingService.SPOTIFY, PreferredStreamingService.fromWire("spotify"))
        assertEquals(PreferredStreamingService.SPOTIFY, PreferredStreamingService.fromWire("spotty"))
        assertEquals(PreferredStreamingService.YOUTUBE_MUSIC, PreferredStreamingService.fromWire("youtubemusic"))
        assertEquals(PreferredStreamingService.YOUTUBE_MUSIC, PreferredStreamingService.fromWire("ytmusic"))
    }

    @Test
    fun autoCustomLayoutResolverSelectsSourceAwareActions() {
        // Music (Library / TIDAL / Spotify / YouTube Music)
        val musicState = NowPlayingState(source = "music", isLive = false)
        assertEquals(AutoLayoutMode.MUSIC, AutoCustomLayoutResolver.resolveMode(musicState))
        assertEquals(
            listOf(AutoCustomAction.SHUFFLE, AutoCustomAction.FAVORITE),
            AutoCustomLayoutResolver.resolveActions(musicState)
        )

        // NRK Live Radio
        val nrkLiveState = NowPlayingState(source = "nrk_live", isLive = true)
        assertEquals(AutoLayoutMode.NRK_LIVE, AutoCustomLayoutResolver.resolveMode(nrkLiveState))
        assertEquals(
            listOf(AutoCustomAction.SEEK_BACK_30, AutoCustomAction.JUMP_LIVE),
            AutoCustomLayoutResolver.resolveActions(nrkLiveState)
        )

        // Spoken Word without chapters (Pocket Casts / Storytel)
        val podcastState = NowPlayingState(source = "pocket", isLive = false)
        assertEquals(AutoLayoutMode.SPOKEN_WORD, AutoCustomLayoutResolver.resolveMode(podcastState))
        assertEquals(
            listOf(AutoCustomAction.SEEK_BACK_15, AutoCustomAction.SEEK_FWD_30, AutoCustomAction.FAVORITE),
            AutoCustomLayoutResolver.resolveActions(podcastState)
        )

        // Spoken Word with chapters (Storytel / chaptered podcast)
        val audiobookWithChapters = NowPlayingState(
            source = "storytel",
            isLive = false,
            chapters = listOf(
                ChapterItem("Chapter 1", 0),
                ChapterItem("Chapter 2", 1200)
            )
        )
        assertEquals(AutoLayoutMode.SPOKEN_WORD, AutoCustomLayoutResolver.resolveMode(audiobookWithChapters))
        assertEquals(
            listOf(AutoCustomAction.SEEK_BACK_15, AutoCustomAction.SEEK_FWD_30, AutoCustomAction.NEXT_CHAPTER),
            AutoCustomLayoutResolver.resolveActions(audiobookWithChapters)
        )
    }

    @Test
    fun autoLibraryTreeSurfacesNrkEpgProgressAndYouTubeMusic() {
        // NRK live EPG programme subtitle appears on channel items
        val channels = listOf(
            NrkChannel(
                id = "p1",
                name = "NRK P1",
                tag = "Riks",
                currentProgram = "Morgensendingen",
                currentTimeRange = "09:00–11:00"
            ),
            NrkChannel(
                id = "p2",
                name = "NRK P2",
                tag = "Kultur",
                currentProgram = "Studio 2"
            )
        )
        val nrkNodes = AutoMenuCodec.buildNrkRootNodes(
            favorites = emptyList(),
            boardTiles = emptyList(),
            channels = channels
        )
        assertEquals(
            "Morgensendingen · 09:00–11:00",
            nrkNodes.first { it.mediaId == "${AutoMenuCodec.PLAY_NRK_LIVE}p1" }.subtitle
        )
        assertEquals(
            "Studio 2",
            nrkNodes.first { it.mediaId == "${AutoMenuCodec.PLAY_NRK_LIVE}p2" }.subtitle
        )

        // Completion progress on Storytel books and Pocket Casts episodes
        val books = listOf(
            StorytelBook("b1", "Started Book", "Author", posSec = 500, durationSec = 1000, imagePath = null),
            StorytelBook("b2", "Unplayed Book", "Author", posSec = 0, durationSec = 1000, imagePath = null),
            StorytelBook("b3", "Finished Book", "Author", posSec = 990, durationSec = 1000, imagePath = null)
        )
        val stNodes = AutoMenuCodec.buildStorytelNodes(books).filter { it.isPlayable }
        assertEquals(AutoMenuCodec.COMPLETION_PARTIAL, stNodes[0].completionStatus)
        assertEquals(0.5, stNodes[0].completionFraction, 0.01)
        assertEquals(AutoMenuCodec.COMPLETION_UNPLAYED, stNodes[1].completionStatus)
        assertEquals(AutoMenuCodec.COMPLETION_FINISHED, stNodes[2].completionStatus)

        val unplayedEp = PocketEpisode("u1", "p1", "New Ep", "Pod", "https://ex.no/1.mp3", posSec = 0, durationSec = 1800, imagePath = null, status = 1)
        val unplayedSpec = AutoMenuCodec.buildPocketEpisodeSpec(unplayedEp)
        assertEquals(AutoMenuCodec.COMPLETION_UNPLAYED, unplayedSpec.completionStatus)

        // YouTube Music surfaced alongside TIDAL and Spotify
        val apps = listOf(
            LyrionAppEntry(cmd = "spotty", name = "Spotify", iconPath = null),
            LyrionAppEntry(cmd = "tidal", name = "TIDAL", iconPath = null),
            LyrionAppEntry(cmd = "youtubemusic", name = "YouTube Music", iconPath = null)
        )
        val musicNodes = AutoMenuCodec.buildFavoritesAndMusicNodes(emptyList(), apps)
        val ytNode = musicNodes.firstOrNull { it.title == "YouTube Music" }
        assertTrue("YouTube Music should be surfaced in streaming services", ytNode != null)
        assertEquals(AutoMenuCodec.FOLDER_SVC_YTMUSIC, ytNode?.mediaId)
        assertTrue(ytNode?.isBrowsable == true && ytNode.isPlayable == false)
    }

    @Test
    fun parseNrkEpgJsonAndScheduleJsonParseValidAndMalformedPayloads() {
        val liveJson = """
            [
              {
                "id": "p2",
                "current": {
                  "title": "Dagsnytt 18",
                  "description": "Aktuelt debattprogram",
                  "actualStart": "2026-04-17T18:00:00+02:00",
                  "actualEnd": "2026-04-17T19:00:00+02:00"
                },
                "next": {
                  "title": "Kulturnytt"
                }
              }
            ]
        """.trimIndent()
        val liveMap = LyrionRpcClient.parseNrkEpgJson(liveJson)
        val p2 = liveMap["p2"]
        assertTrue(p2 != null)
        assertEquals("Dagsnytt 18", p2?.currentProgram)
        assertEquals("Kulturnytt", p2?.nextProgram)
        assertEquals("Aktuelt debattprogram", p2?.currentDescription)
        assertEquals("18:00–19:00", p2?.currentTimeRange)

        val scheduleJson = """
            {
              "entries": [
                {
                  "title": "Nyhetsmorgen",
                  "description": "Morgennyheter",
                  "plannedStart": "2026-04-17T06:30:00+02:00",
                  "plannedEnd": "2026-04-17T09:00:00+02:00",
                  "isCurrent": false
                },
                {
                  "title": "Ekko",
                  "description": "Samfunnsprogram",
                  "plannedStart": "2026-04-17T09:00:00+02:00",
                  "plannedEnd": "2026-04-17T11:00:00+02:00",
                  "isCurrent": true
                }
              ]
            }
        """.trimIndent()
        val schedule = LyrionRpcClient.parseNrkEpgScheduleJson(scheduleJson)
        assertEquals(2, schedule.size)
        assertEquals("Nyhetsmorgen", schedule[0].title)
        assertFalse(schedule[0].isCurrent)
        assertEquals("Ekko", schedule[1].title)
        assertTrue(schedule[1].isCurrent)
        assertEquals("09:00", schedule[1].startLabel)
        assertEquals("11:00", schedule[1].endLabel)

        // Graceful fallback on empty/malformed JSON
        assertTrue(LyrionRpcClient.parseNrkEpgJson("").isEmpty())
        assertTrue(LyrionRpcClient.parseNrkEpgJson("{not-json").isEmpty())
        assertTrue(LyrionRpcClient.parseNrkEpgScheduleJson("").isEmpty())
        assertTrue(LyrionRpcClient.parseNrkEpgScheduleJson("invalid").isEmpty())
    }
}
