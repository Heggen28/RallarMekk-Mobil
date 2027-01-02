package no.trm.mobil.ui

import no.trm.mobil.lyrion.BoardTile
import no.trm.mobil.lyrion.ChapterItem
import no.trm.mobil.lyrion.DirectResumePreview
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
import no.trm.mobil.player.AutoTileArtworkGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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

    @Test
    fun parseNrkPsapiEpgArrayFormatResolvesCurrentNextProgressAndSchedule() {
        val psapiEpgArrayJson = """
            [
              {
                "channel": {
                  "id": "p2",
                  "title": "NRK P2"
                },
                "entries": [
                  {
                    "title": "NRK Nyheter 00:00",
                    "description": "Siste nytt fra NRK",
                    "plannedStart": "/Date(1798758000000+0100)/",
                    "duration": "PT3M"
                  },
                  {
                    "title": "Gamle greier",
                    "description": "Arkivgull og kulturhistorie",
                    "plannedStart": "/Date(1798758180000+0100)/",
                    "duration": "PT57M"
                  }
                ]
              }
            ]
        """.trimIndent()

        // Midpoint of first 3-minute programme (1798758000000 + 90_000 ms)
        val firstSlotMidMs = 1798758090000L
        val liveFirst = LyrionRpcClient.parseNrkEpgJson(psapiEpgArrayJson, nowEpochMs = firstSlotMidMs)["p2"]
        assertNotNull("Expected p2 live EPG entry", liveFirst)
        assertEquals("NRK Nyheter 00:00", liveFirst?.currentProgram)
        assertEquals("Gamle greier", liveFirst?.nextProgram)
        assertEquals("Siste nytt fra NRK", liveFirst?.currentDescription)
        assertEquals("00:00–00:03", liveFirst?.currentTimeRange)
        val firstProgress = liveFirst?.programProgress ?: 0f
        assertTrue("Expected programProgress strictly inside (0f..1f), was $firstProgress", firstProgress > 0f && firstProgress < 1f)
        assertEquals(0.5f, firstProgress, 0.01f)

        val scheduleFirst = LyrionRpcClient.parseNrkEpgScheduleJson(psapiEpgArrayJson, nowEpochMs = firstSlotMidMs)
        assertEquals(2, scheduleFirst.size)
        assertEquals("NRK Nyheter 00:00", scheduleFirst[0].title)
        assertTrue(scheduleFirst[0].isCurrent)
        assertEquals("00:00", scheduleFirst[0].startLabel)
        assertEquals("00:03", scheduleFirst[0].endLabel)
        assertEquals("Gamle greier", scheduleFirst[1].title)
        assertFalse(scheduleFirst[1].isCurrent)
        assertEquals("00:03", scheduleFirst[1].startLabel)
        assertEquals("01:00", scheduleFirst[1].endLabel)

        // Midpoint of second 57-minute programme (1798758180000 + 1_710_000 ms)
        val secondSlotMidMs = 1798759890000L
        val liveSecond = LyrionRpcClient.parseNrkEpgJson(psapiEpgArrayJson, nowEpochMs = secondSlotMidMs)["p2"]
        assertNotNull("Expected p2 live EPG entry in second slot", liveSecond)
        assertEquals("Gamle greier", liveSecond?.currentProgram)
        assertEquals("", liveSecond?.nextProgram)
        assertEquals("00:03–01:00", liveSecond?.currentTimeRange)
        val secondProgress = liveSecond?.programProgress ?: 0f
        assertTrue("Expected second slot programProgress strictly inside (0f..1f), was $secondProgress", secondProgress > 0f && secondProgress < 1f)
        assertEquals(0.5f, secondProgress, 0.01f)

        val scheduleSecond = LyrionRpcClient.parseNrkEpgScheduleJson(psapiEpgArrayJson, nowEpochMs = secondSlotMidMs)
        assertEquals(2, scheduleSecond.size)
        assertFalse(scheduleSecond[0].isCurrent)
        assertTrue(scheduleSecond[1].isCurrent)
        assertEquals("00:03", scheduleSecond[1].startLabel)
        assertEquals("01:00", scheduleSecond[1].endLabel)

        // Canonical NRK EPG channel mapping and Android Auto tile slug resolution
        assertEquals("p1", LyrionRpcClient.canonicalNrkEpgChannelId("p1_ostlandssendingen"))
        assertEquals("radio_super", LyrionRpcClient.canonicalNrkEpgChannelId("radio_super"))
        assertEquals("folkemusikk", LyrionRpcClient.canonicalNrkEpgChannelId("folk"))
        assertEquals("nrk_p2", AutoTileArtworkGenerator.slugForNrkChannel("p2"))
        assertEquals("nrk_alltid_nyheter", AutoTileArtworkGenerator.slugForNrkChannel("alltid_nyheter"))
        assertEquals("nrk_folk", AutoTileArtworkGenerator.slugForNrkChannel("folkemusikk"))
        assertEquals("nrk_super", AutoTileArtworkGenerator.slugForNrkChannel("radio_super"))
    }

    @Test
    fun overviewRedundantTileFilterRemovesDuplicatesIncludingListenLaterAndKeepsUserTiles() {
        assertTrue(
            RoonController.isOverviewRedundantTile(
                BoardTile(kind = "roon_listen_later", ref = "roon_listen_later", name = "Listen Later", sub = "Roon · TIDAL")
            )
        )
        assertTrue(RoonController.isOverviewRedundantTile(BoardTile(kind = "app", ref = "roon", name = "Roon")))
        assertTrue(RoonController.isOverviewRedundantTile(BoardTile(kind = "lms_app", ref = "tidal", name = "TIDAL")))
        assertTrue(RoonController.isOverviewRedundantTile(BoardTile(kind = "app", ref = "nrk", name = "NRK Radio")))
        assertTrue(RoonController.isOverviewRedundantTile(BoardTile(kind = "resume_st", name = "Fortsett lydbok")))
        assertTrue(RoonController.isOverviewRedundantTile(BoardTile(kind = "resume_pc", name = "Fortsett podkast")))
        assertTrue(RoonController.isOverviewRedundantTile(BoardTile(kind = "lms_app", ref = "spotty", name = "Spotify")))
        assertTrue(RoonController.isOverviewRedundantTile(BoardTile(kind = "lms_app", ref = "youtubemusic", name = "YouTube Music")))

        assertFalse(RoonController.isOverviewRedundantTile(BoardTile(kind = "lms_app", ref = "radioparadise", name = "Radio Paradise")))
        assertFalse(RoonController.isOverviewRedundantTile(BoardTile(kind = "lms_fav", url = "radioparadise://4.flac", name = "Radio Paradise Main Mix")))
        assertFalse(RoonController.isOverviewRedundantTile(BoardTile(kind = "nrk_live", ref = "p2", name = "NRK P2")))
        assertFalse(RoonController.isOverviewRedundantTile(BoardTile(kind = "nrk_pod", ref = "dagsnytt_atten", name = "Dagsnytt 18")))
        assertFalse(RoonController.isOverviewRedundantTile(BoardTile(kind = "st_book", ref = "12345", name = "Doppler")))
    }

    @Test
    fun resolveEffectiveDirectResumePreviewsPrioritizeActiveZoneAndEnrichMetadata() {
        val books = listOf(
            StorytelBook(
                id = "b42",
                title = "Kniv",
                author = "Jo Nesbø",
                posSec = 1800,
                durationSec = 3600,
                imagePath = "/img/kniv.jpg"
            )
        )
        val idleNp = NowPlayingState(mode = "stop")
        val enrichedSt = RoonController.resolveEffectiveStorytelPreview(
            np = idleNp,
            isSameZone = true,
            preview = DirectResumePreview(id = "b42", title = "Kniv"),
            books = books
        )
        assertNotNull(enrichedSt)
        assertEquals("Kniv", enrichedSt?.title)
        assertEquals("Jo Nesbø", enrichedSt?.subtitle)
        assertEquals("/img/kniv.jpg", enrichedSt?.imagePath)
        assertEquals(0.5f, enrichedSt?.progressFraction ?: 0f, 0.01f)

        val activeStNp = NowPlayingState(
            mode = "play",
            source = "storytel",
            title = "Kongeriket",
            artist = "Jo Nesbø",
            posSec = 900,
            durationSec = 3600,
            artworkPath = "/img/kongeriket.jpg"
        )
        val activeStSameZone = RoonController.resolveEffectiveStorytelPreview(
            np = activeStNp,
            isSameZone = true,
            preview = DirectResumePreview(id = "b42", title = "Kniv"),
            books = books
        )
        assertEquals("Kongeriket", activeStSameZone?.title)
        assertEquals("Jo Nesbø", activeStSameZone?.subtitle)
        assertEquals(0.25f, activeStSameZone?.progressFraction ?: 0f, 0.01f)

        val activeStOtherZone = RoonController.resolveEffectiveStorytelPreview(
            np = activeStNp,
            isSameZone = false,
            preview = DirectResumePreview(id = "b42", title = "Kniv"),
            books = books
        )
        assertEquals("Kniv", activeStOtherZone?.title)

        val needsAccountPc = RoonController.resolveEffectivePocketPreview(
            np = idleNp,
            isSameZone = true,
            preview = DirectResumePreview(needsAccountSelection = true)
        )
        assertTrue(needsAccountPc?.needsAccountSelection == true)

        val idlePc = RoonController.resolveEffectivePocketPreview(
            np = idleNp,
            isSameZone = true,
            preview = DirectResumePreview(
                title = "Fredagspanelet",
                subtitle = "Aftenpodden",
                posSec = 600,
                durationSec = 2400
            )
        )
        assertEquals("Fredagspanelet", idlePc?.title)
        assertEquals("Aftenpodden", idlePc?.subtitle)
        assertEquals(0.25f, idlePc?.progressFraction ?: 0f, 0.01f)

        val pausedPcNp = NowPlayingState(
            mode = "pause",
            source = "pocket",
            title = "Ny episode",
            podcastTitle = "Oppdatert",
            posSec = 300,
            durationSec = 1200,
            artworkPath = "/img/oppdatert.jpg"
        )
        val activePc = RoonController.resolveEffectivePocketPreview(
            np = pausedPcNp,
            isSameZone = true,
            preview = DirectResumePreview(title = "Fredagspanelet", subtitle = "Aftenpodden")
        )
        assertEquals("Ny episode", activePc?.title)
        assertEquals("Oppdatert", activePc?.subtitle)
        assertEquals("/img/oppdatert.jpg", activePc?.imagePath)
        assertEquals(0.25f, activePc?.progressFraction ?: 0f, 0.01f)
    }
}
