package no.trm.mobil.ui

import no.trm.mobil.core.TunnelState
import no.trm.mobil.lyrion.BoardTile
import no.trm.mobil.lyrion.ChapterItem
import no.trm.mobil.lyrion.NowPlayingState
import no.trm.mobil.lyrion.NrkChannel
import no.trm.mobil.player.AutoCustomAction
import no.trm.mobil.player.AutoCustomLayoutResolver
import no.trm.mobil.player.AutoMenuCodec
import no.trm.mobil.player.SessionFavoriteChecker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.Executor

/** JVM tests for the beta 9 corrections in the screens, the media session and Android Auto. */
class Beta9FixesTest {

    private val mac = "aa:bb:cc:dd:ee:01"
    private val song = NowPlayingState(mode = "play", source = "music", title = "Song", trackUrl = "https://example.org/1.mp3")

    // Heart in Android Auto

    /** Keeps the work until [runAll], so that a test decides when an answer arrives. */
    private class ManualExecutor : Executor {
        private val waiting = ArrayDeque<Runnable>()
        override fun execute(command: Runnable) {
            waiting.add(command)
        }
        fun runAll() {
            while (waiting.isNotEmpty()) waiting.removeFirst().run()
        }
    }

    @Test
    fun heartIsReadOncePerTrack() {
        val executor = ManualExecutor()
        val lookups = mutableListOf<String>()
        val answers = mutableListOf<Boolean>()
        val checker = SessionFavoriteChecker(
            lookup = { _, snap -> lookups.add(snap.trackUrl); snap.trackUrl.endsWith("1.mp3") },
            executor = executor,
            nowMs = { 0L }
        )
        repeat(3) { checker.check(mac, song) { _, favorite -> answers.add(favorite) } }
        assertNull(checker.knownState(mac, song))
        executor.runAll()
        checker.check(mac, song) { _, favorite -> answers.add(favorite) }
        executor.runAll()
        assertEquals(listOf(song.trackUrl), lookups)
        assertEquals(listOf(true), answers)
        assertEquals(true, checker.knownState(mac, song))

        val next = song.copy(trackUrl = "https://example.org/2.mp3")
        assertNull(checker.knownState(mac, next))
        checker.check(mac, next) { _, favorite -> answers.add(favorite) }
        executor.runAll()
        assertEquals(listOf(true, false), answers)
    }

    @Test
    fun lateAnswerDoesNotOverwriteAPressOnTheHeart() {
        val executor = ManualExecutor()
        val answers = mutableListOf<Boolean>()
        val checker = SessionFavoriteChecker({ _, _ -> false }, executor) { 0L }
        checker.check(mac, song) { _, favorite -> answers.add(favorite) }
        checker.markKnown(mac, song.copy(isFavorite = true))
        executor.runAll()
        assertTrue(answers.isEmpty())
        assertEquals(true, checker.knownState(mac, song))
    }

    @Test
    fun failedHeartLookupIsTriedAgainLater() {
        var now = 1_000L
        var lookups = 0
        val checker = SessionFavoriteChecker({ _, _ -> lookups++; null }, { it.run() }) { now }
        checker.check(mac, song) { _, _ -> }
        now += 5_000L
        checker.check(mac, song) { _, _ -> }
        assertEquals(1, lookups)
        now += 11_000L
        checker.check(mac, song) { _, _ -> }
        assertEquals(2, lookups)
        assertNull(checker.knownState(mac, song))
    }

    @Test
    fun filledAndEmptyHeartAreDifferentButtons() {
        assertTrue(AutoCustomAction.FAVORITE in AutoCustomLayoutResolver.resolveActions(song))
        val favorite = AutoCustomLayoutResolver.resolveActions(song.copy(isFavorite = true))
        assertTrue(AutoCustomAction.FAVORITE_ON in favorite)
        assertFalse(AutoCustomAction.FAVORITE in favorite)
        assertEquals(AutoCustomAction.FAVORITE.actionId, AutoCustomAction.FAVORITE_ON.actionId)
        // Chapters take the place of the star, filled or not.
        val withChapters = NowPlayingState(
            source = "pocket",
            title = "Episode",
            isFavorite = true,
            chapters = listOf(
                ChapterItem(title = "One", startSec = 0),
                ChapterItem(title = "Two", startSec = 10)
            )
        )
        assertFalse(AutoCustomAction.FAVORITE_ON in AutoCustomLayoutResolver.resolveActions(withChapters))
    }

    // Resume cards

    @Test
    fun pressOnAResumeCardActsOnWhatItShows() {
        val playing = NowPlayingState(mode = "play", source = "pocket", title = "Episode")
        fun action(np: NowPlayingState, sameZone: Boolean = true) =
            RoonController.resumeCardAction(np, isSameZone = sameZone, source = "pocket")
        assertEquals(ResumeCardAction.OPEN_NOW_PLAYING, action(playing))
        assertEquals(ResumeCardAction.RESUME_CURRENT, action(playing.copy(mode = "pause")))
        assertEquals(ResumeCardAction.START_SHOWN, action(playing.copy(mode = "stop")))
        assertEquals(ResumeCardAction.START_SHOWN, action(playing, sameZone = false))
        assertEquals(ResumeCardAction.START_SHOWN, action(playing.copy(source = "storytel")))
    }

    @Test
    fun resumeCardsAreReadAgainOnlyWhenSpeechChanges() {
        val episode = NowPlayingState(mode = "play", source = "pocket", title = "Episode", pocketEpisodeUuid = "e1")
        val key = RoonController.spokenPlaybackKey(mac, episode)
        assertEquals(key, RoonController.spokenPlaybackKey(mac, episode.copy(mode = "pause", posSec = 90)))
        assertNotEquals(key, RoonController.spokenPlaybackKey(mac, episode.copy(pocketEpisodeUuid = "e2")))
        assertNotEquals(key, RoonController.spokenPlaybackKey(mac, episode.copy(mode = "stop")))
        assertEquals(
            RoonController.spokenPlaybackKey(mac, song),
            RoonController.spokenPlaybackKey(mac, song.copy(title = "Another song"))
        )
    }

    // NRK programme data only for channels on the screen

    @Test
    fun programmesAreReadOnlyForVisibleChannels() {
        val channels = listOf(NrkChannel(id = "p1", name = "NRK P1"), NrkChannel(id = "p2", name = "NRK P2"))
        fun visible(state: RoonUiState) = RoonController.visibleNrkEpgChannelIds(state, switcherChannelIds = listOf("p3"))
        val state = RoonUiState(nrkChannels = channels)
        assertEquals(emptySet<String>(), visible(state.copy(activeTab = RoonTab.OVERSIKT)))
        assertEquals(setOf("p1", "p2"), visible(state.copy(activeTab = RoonTab.NRK, nrkSubTab = NrkSubTab.LIVE)))
        assertEquals(
            setOf("p13"),
            visible(state.copy(activeTab = RoonTab.OVERSIKT, nowPlaying = NowPlayingState(source = "nrk_live", channelId = "p13")))
        )
        assertEquals(
            setOf("p1", "p3"),
            visible(
                state.copy(
                    activeTab = RoonTab.OVERSIKT,
                    nrkChannelDetailOpen = true,
                    nrkChannelDetailChannel = channels.first()
                )
            )
        )
    }

    @Test
    fun androidAutoAsksOnlyForTheChannelsItShows() {
        val channels = listOf("p1", "p1_rogaland", "p2").map { NrkChannel(id = it, name = it) }
        val tiles = listOf(
            BoardTile(kind = "nrk_live", ref = "p1_rogaland", name = "P1"),
            BoardTile(kind = "nrk_prog", ref = "serie", name = "Podcast")
        )
        assertEquals(listOf("p1_rogaland", "p2"), AutoMenuCodec.shownNrkLiveChannelIds(tiles, channels))
    }

    // Long texts in the music information

    @Test
    fun longTextIsSplitWithoutLosingWords() {
        assertEquals(emptyList<String>(), splitTextIntoBlocks("  "))
        assertEquals(listOf("Short text"), splitTextIntoBlocks("Short text"))
        val text = (1..900).joinToString(" ") { "word$it" }
        val blocks = splitTextIntoBlocks(text, maxChars = 200)
        assertTrue(blocks.all { it.length <= 200 })
        assertEquals(text, blocks.joinToString(" "))
        assertEquals(listOf("First line", "Second line"), splitTextIntoBlocks("First line\nSecond line", maxChars = 15))
        assertEquals("x".repeat(50), splitTextIntoBlocks("x".repeat(50), maxChars = 20).joinToString(""))
    }

    // Podcast tab

    @Test
    fun emptyPodcastTabShowsProgressUntilTheServerHasAnswered() {
        val empty = RoonUiState(selectedMac = mac, pocketError = "Old error")
        for (tab in listOf("up_next", "subs")) {
            val shown = RoonController.withPocketLoadingIfEmpty(empty.copy(pocketTab = tab))
            assertTrue(tab, shown.isPocketLoading)
            assertNull(tab, shown.pocketError)
        }
        // These two have their own progress state.
        for (tab in listOf("discover", "playlists")) {
            assertFalse(tab, RoonController.withPocketLoadingIfEmpty(empty.copy(pocketTab = tab)).isPocketLoading)
        }
        // Without a selected player nothing is asked, so nothing may hang in progress.
        assertFalse(RoonController.withPocketLoadingIfEmpty(empty.copy(selectedMac = "")).isPocketLoading)
    }

    @Test
    fun podcastTabShowsProgressWhileTheConnectionComesUp() {
        val open = RoonUiState(selectedMac = mac, activeTab = RoonTab.PODKASTER, pocketTab = "subs")
        val underway = listOf(
            TunnelState.ProbingLan,
            TunnelState.ConnectingSsh("example.org:22", 1),
            TunnelState.BackingOff(5, 2, "timeout"),
            TunnelState.ConnectedLan(null),
            TunnelState.ConnectedSsh("example.org:22")
        )
        for (tunnel in underway) {
            assertTrue("$tunnel", RoonController.withPocketLoadingForTunnel(open, tunnel).isPocketLoading)
            // The other tabs are left alone.
            val home = open.copy(activeTab = RoonTab.OVERSIKT)
            assertEquals(home, RoonController.withPocketLoadingForTunnel(home, tunnel))
        }
        // Nothing more will come, so the progress circle must not stay.
        val stopped = listOf(
            TunnelState.Disconnected,
            TunnelState.AuthFailed("no"),
            TunnelState.HostKeyMismatch("example.org:22", "no"),
            TunnelState.PortConflict(9000, "no"),
            TunnelState.Error("no")
        )
        for (tunnel in stopped) {
            val waiting = open.copy(isPocketLoading = true)
            assertFalse("$tunnel", RoonController.withPocketLoadingForTunnel(waiting, tunnel).isPocketLoading)
        }
    }

    // Side menu and library buttons on tablets with large text

    @Test
    fun sideMenuKeepsEveryItemOnScreen() {
        // A wide tablet with normal text has room for the emblem and the air.
        assertEquals(SideMenuFit(true, 4f), SideMenuLayout.resolve(420f, 16f, itemCount = 5, wantsEmblem = true))
        // Text at 1.5 on the same tablet: the emblem gives way first, then the air, never the items.
        assertEquals(SideMenuFit(false, 4f), SideMenuLayout.resolve(420f, 23f, itemCount = 5, wantsEmblem = true))
        for (available in listOf(330f, 350f, 400f, 420f, 500f)) {
            val fit = SideMenuLayout.resolve(available, 23f, itemCount = 5, wantsEmblem = true)
            val item = SideMenuLayout.itemHeightDp(23f) + 2 * fit.itemPaddingDp + SideMenuLayout.ITEM_GAP_DP
            val emblem = if (fit.showEmblem) 62f else 0f
            assertTrue("$available", SideMenuLayout.TOP_SPACE_DP + 5 * item + emblem <= available + 0.01f)
        }
        // Without labels, as in phone landscape, nothing is added.
        assertEquals(SideMenuFit(false, 0f), SideMenuLayout.resolve(300f, null, itemCount = 5, wantsEmblem = false))
    }

    @Test
    fun largeTextGetsWiderLibraryButtonsOnTablets() {
        assertEquals(4, libraryButtonColumns(TrmDeviceLayout.TABLET_LANDSCAPE, 1f))
        assertEquals(3, libraryButtonColumns(TrmDeviceLayout.TABLET_LANDSCAPE, 1.5f))
        assertEquals(3, libraryButtonColumns(TrmDeviceLayout.TABLET_PORTRAIT, 1.5f))
        assertEquals(3, libraryButtonColumns(TrmDeviceLayout.PHONE_PORTRAIT, 1f))
    }
}
