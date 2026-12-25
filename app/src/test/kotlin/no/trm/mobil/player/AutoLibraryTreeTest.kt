package no.trm.mobil.player

import androidx.media3.common.MediaMetadata
import no.trm.mobil.TestStringResources
import no.trm.mobil.lyrion.AlbumSummary
import no.trm.mobil.lyrion.BoardTile
import no.trm.mobil.lyrion.BrowserItem
import no.trm.mobil.lyrion.LibraryArtistItem
import no.trm.mobil.lyrion.LibrarySourceScope
import no.trm.mobil.lyrion.LyrionAppEntry
import no.trm.mobil.lyrion.LyrionFormatters
import no.trm.mobil.lyrion.NrkCategoryPage
import no.trm.mobil.lyrion.NrkChannel
import no.trm.mobil.lyrion.PocketEpisode
import no.trm.mobil.lyrion.PocketSubscription
import no.trm.mobil.lyrion.RoonListenLaterItem
import no.trm.mobil.lyrion.RoonListenLaterMatcher
import no.trm.mobil.lyrion.StorytelBook
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoLibraryTreeTest {

    private val nbStrings = TestStringResources.nbAutoMenuStrings()
    private val enStrings = TestStringResources.enAutoMenuStrings()

    @Test
    fun artworkTokenRegistryEnforcesDynamicAuthorityLocalTilesAndSsrfProtection() {
        assertEquals("no.trm.mobil.artwork", ArtworkTokenRegistry.buildAuthority("no.trm.mobil"))
        assertEquals("no.trm.mobil.debug.artwork", ArtworkTokenRegistry.buildAuthority("no.trm.mobil.debug"))

        assertFalse(ArtworkTokenRegistry.isAllowedArtworkSourceUrl(null))
        assertFalse(ArtworkTokenRegistry.isAllowedArtworkSourceUrl(""))
        assertFalse(ArtworkTokenRegistry.isAllowedArtworkSourceUrl("http://127.0.0.1:9000/jsonrpc.js"))
        assertFalse(ArtworkTokenRegistry.isAllowedArtworkSourceUrl("http://localhost:9000/plugins/TrmMobilServer/register"))
        assertFalse(ArtworkTokenRegistry.isAllowedArtworkSourceUrl("http://192.0.2.10:9000/music/1/cover.jpg"))
        assertFalse(ArtworkTokenRegistry.isAllowedArtworkSourceUrl("https://example.com/../secret.jpg"))
        assertFalse(ArtworkTokenRegistry.isAllowedArtworkSourceUrl("http://127.0.0.1:9000/a\nb"))
        assertFalse(ArtworkTokenRegistry.isAllowedArtworkSourceUrl("local://tile/../secret"))

        val localCover = "http://127.0.0.1:9000/music/123/cover_300x300_o"
        val remoteCover = "https://resources.tidal.com/images/abc/750x750.jpg"
        val localTile = "local://tile/tidal"
        assertTrue(ArtworkTokenRegistry.isAllowedArtworkSourceUrl(localCover))
        assertTrue(ArtworkTokenRegistry.isAllowedArtworkSourceUrl(remoteCover))
        assertTrue(ArtworkTokenRegistry.isAllowedArtworkSourceUrl(localTile))

        val token1 = ArtworkTokenRegistry.computeToken(localCover)
        val token2 = ArtworkTokenRegistry.computeToken(localCover)
        val altSecretToken = ArtworkTokenRegistry.computeToken(localCover, ByteArray(32) { 0x5A.toByte() })
        assertEquals(32, token1.length)
        assertEquals(token1, token2)
        assertNotEquals(token1, altSecretToken)

        assertEquals(token1, ArtworkTokenRegistry.parseValidTokenFromPathSegments(listOf("art", "$token1.jpg")))
        assertNull(ArtworkTokenRegistry.parseValidTokenFromPathSegments(listOf("art", "$token1.png")))
        assertNull(ArtworkTokenRegistry.parseValidTokenFromPathSegments(listOf("other", "$token1.jpg")))
        assertNull(ArtworkTokenRegistry.parseValidTokenFromPathSegments(listOf("art", "short.jpg")))

        val entries = mapOf(
            token1 to localCover,
            ArtworkTokenRegistry.computeToken(remoteCover) to remoteCover,
            ArtworkTokenRegistry.computeToken(localTile) to localTile
        )
        val roundTrip = ArtworkTokenRegistry.deserializeIndex(ArtworkTokenRegistry.serializeIndex(entries))
        assertEquals(entries, roundTrip)
    }

    @Test
    fun autoMenuCodecHasFourTopTabsSixGridTilesAndSafeTupleRoundTrip() {
        val roots = AutoMenuCodec.buildRootFolderSpecs(hasStorytel = true, strings = nbStrings)
        assertEquals(4, roots.size)
        assertEquals(
            listOf(
                AutoMenuCodec.FOLDER_HOME_TILES,
                AutoMenuCodec.FOLDER_STORYTEL,
                AutoMenuCodec.FOLDER_POCKET,
                AutoMenuCodec.FOLDER_SVC_RADIOPARADISE
            ),
            roots.map { it.mediaId }
        )
        assertEquals("Fliser", roots.first().title)
        assertTrue(roots.all { it.imageUrl?.startsWith("android.resource://no.trm.mobil/drawable/ic_auto_tab_") == true })
        assertTrue(roots.all { it.isBrowsable && !it.isPlayable })
        assertEquals(AutoMenuCodec.STYLE_GRID, roots.first().childrenPlayableStyle)

        val homeTiles = AutoMenuCodec.buildHomeTileSpecs(hasStorytel = true, strings = nbStrings)
        assertEquals(9, homeTiles.size)
        assertEquals(
            listOf(
                "NRK", "Storytel", "Pocket Casts",
                "NRK Podkast", "Storytel Neste", "Pocket Casts Neste",
                "Listen Later", "TIDAL-bibliotek", "Nylig spilt"
            ),
            homeTiles.map { it.title }
        )
        assertEquals(
            listOf(
                AutoMenuCodec.FOLDER_NRK_LIVE, AutoMenuCodec.FOLDER_STORYTEL, AutoMenuCodec.FOLDER_POCKET_SUBS,
                AutoMenuCodec.FOLDER_NRK_PODS, AutoMenuCodec.FOLDER_ST_NEXT, AutoMenuCodec.FOLDER_POCKET,
                AutoMenuCodec.FOLDER_ROON_LISTEN_LATER, AutoMenuCodec.FOLDER_TIDAL_LATEST, AutoMenuCodec.FOLDER_HISTORY
            ),
            homeTiles.map { it.mediaId }
        )
        assertTrue(homeTiles.all { it.styleHint == AutoMenuCodec.STYLE_GRID && it.isBrowsable && !it.isPlayable })

        val parts = listOf("pc_ep", "uuid:1/2", "Dagsnytt 18 · Østfold & Ålesund", "Pod\nlinje", "https://ex.no/a?b=1&c=2", "1800", "45")
        val encoded = AutoMenuCodec.encodeTuple(*parts.toTypedArray())
        assertFalse(encoded.contains('/'))
        assertFalse(encoded.contains(':'))
        assertEquals(parts, AutoMenuCodec.decodeTuple(encoded, expectedMinParts = 7))
    }

    @Test
    fun withoutStorytelTabsAndTilesKeepTheirCountAndNeverMentionStorytel() {
        for (strings in listOf(nbStrings, enStrings)) {
            val roots = AutoMenuCodec.buildRootFolderSpecs(hasStorytel = false, strings = strings)
            assertEquals(AutoMenuCodec.ROOT_FOLDER_COUNT, roots.size)
            assertEquals(
                listOf(
                    AutoMenuCodec.FOLDER_HOME_TILES,
                    AutoMenuCodec.FOLDER_NRK,
                    AutoMenuCodec.FOLDER_POCKET,
                    AutoMenuCodec.FOLDER_SVC_RADIOPARADISE
                ),
                roots.map { it.mediaId }
            )
            val tiles = AutoMenuCodec.buildHomeTileSpecs(hasStorytel = false, strings = strings)
            assertEquals(AutoMenuCodec.HOME_TILE_COUNT, tiles.size)
            assertEquals(tiles.size, tiles.map { it.mediaId }.distinct().size)
            assertEquals(AutoMenuCodec.FOLDER_LIBRARY, tiles[1].mediaId)
            assertEquals(AutoMenuCodec.FOLDER_LOCAL_LIBRARY, tiles[4].mediaId)
            assertTrue((roots + tiles).none { "${it.title} ${it.subtitle} ${it.imageUrl}".contains("storytel", ignoreCase = true) })
        }
    }

    @Test
    fun autoMenuCodecCacheV2SerializationRoundTripPreservesStyleGroupAndCompletion() {
        val folder = AutoMenuCodec.CachedAutoFolder(
            savedAtEpochMs = 1765800000000L,
            items = listOf(
                AutoMenuCodec.AutoNodeSpec(
                    mediaId = "trm_play:nrk_live:p2",
                    title = "NRK P2",
                    subtitle = "NRK Direkte",
                    imageUrl = "local://tile/nrk_p2",
                    isBrowsable = false,
                    isPlayable = true,
                    mediaType = MediaMetadata.MEDIA_TYPE_RADIO_STATION,
                    styleHint = AutoMenuCodec.STYLE_GRID,
                    groupTitle = "Direktekanaler"
                ),
                AutoMenuCodec.AutoNodeSpec(
                    mediaId = "trm_play:st_book:42",
                    title = "Prosjekt Hail Mary",
                    subtitle = "Andy Weir · 4t 12m igjen",
                    imageUrl = "https://storytel.example/cover.jpg",
                    isBrowsable = false,
                    isPlayable = true,
                    mediaType = MediaMetadata.MEDIA_TYPE_AUDIO_BOOK,
                    styleHint = AutoMenuCodec.STYLE_GRID,
                    groupTitle = "Bokhylle",
                    completionStatus = AutoMenuCodec.COMPLETION_PARTIAL,
                    completionFraction = 0.625
                )
            )
        )
        val raw = AutoMenuCodec.serializeCache(mapOf(AutoMenuCodec.FOLDER_NRK to folder))
        val parsed = AutoMenuCodec.deserializeCache(raw)
        assertEquals(folder, parsed[AutoMenuCodec.FOLDER_NRK])
    }

    @Test
    fun autoMenuCodecCacheInvalidatesWhenLanguageTagChanges() {
        val folder = AutoMenuCodec.CachedAutoFolder(
            savedAtEpochMs = 1765800000000L,
            items = listOf(
                AutoMenuCodec.AutoNodeSpec(
                    mediaId = "trm_play:nrk_live:p2",
                    title = "NRK P2",
                    subtitle = "NRK Direkte",
                    imageUrl = "local://tile/nrk_p2",
                    isBrowsable = false,
                    isPlayable = true,
                    mediaType = MediaMetadata.MEDIA_TYPE_RADIO_STATION,
                    styleHint = AutoMenuCodec.STYLE_GRID,
                    groupTitle = "Direktekanaler"
                )
            )
        )
        val folders = mapOf(AutoMenuCodec.FOLDER_NRK to folder)

        // Matching language tag round-trips cleanly.
        val rawNb = AutoMenuCodec.serializeCache(folders, languageTag = "nb-NO")
        assertEquals(folders, AutoMenuCodec.deserializeCache(rawNb, expectedLanguageTag = "nb-NO"))

        // Mismatched language tag invalidates the cache.
        assertEquals(emptyMap<String, AutoMenuCodec.CachedAutoFolder>(), AutoMenuCodec.deserializeCache(rawNb, expectedLanguageTag = "en-US"))

        // Cache without language tag is invalidated when an explicit tag is expected.
        val rawLegacy = AutoMenuCodec.serializeCache(folders, languageTag = "")
        assertEquals(emptyMap<String, AutoMenuCodec.CachedAutoFolder>(), AutoMenuCodec.deserializeCache(rawLegacy, expectedLanguageTag = "en-US"))
        assertEquals(folders, AutoMenuCodec.deserializeCache(rawLegacy, expectedLanguageTag = null))
    }

    @Test
    fun pocketAndStorytelAndNrkBuildNativeGroupedLayoutsWithProgress() {
        val upNextEp = PocketEpisode(
            uuid = "ep-q1",
            podcastUuid = "pod-1",
            title = "Episode i køen",
            podcastTitle = "Forklart",
            url = "https://ex.no/q1.mp3",
            posSec = 120,
            durationSec = 1200,
            imagePath = "https://ex.no/pod1.jpg"
        )
        val inProg = PocketEpisode(
            uuid = "ep-1",
            podcastUuid = "pod-1",
            title = "Påbegynt episode",
            podcastTitle = "Forklart",
            url = "https://ex.no/ep1.mp3",
            posSec = 600,
            durationSec = 1200,
            imagePath = "https://ex.no/pod1.jpg"
        )
        val newEp = PocketEpisode(
            uuid = "ep-2",
            podcastUuid = "pod-1",
            title = "Ny episode",
            podcastTitle = "Forklart",
            url = "https://ex.no/ep2.mp3",
            posSec = 0,
            durationSec = 1800,
            imagePath = "https://ex.no/pod1.jpg"
        )
        val sub = PocketSubscription("pod-1", "Forklart", "Aftenposten", "https://ex.no/pod1.jpg")
        val pocketNodes = AutoMenuCodec.buildPocketRootNodes(
            newEpisodes = listOf(newEp),
            subs = listOf(sub),
            inProgressEpisodes = listOf(inProg),
            upNextEpisodes = listOf(upNextEp),
            strings = nbStrings
        )
        val queueNode = pocketNodes.first { it.title == "Episode i køen" }
        assertEquals("Køen i Pocket Casts", queueNode.groupTitle)
        assertEquals(AutoMenuCodec.STYLE_LIST, queueNode.styleHint)
        val inProgNode = pocketNodes.first { it.title == "Påbegynt episode" }
        assertEquals("Påbegynt", inProgNode.groupTitle)
        assertEquals(0.5, inProgNode.completionFraction, 0.01)
        val subsFolderNode = pocketNodes.last()
        assertEquals(AutoMenuCodec.FOLDER_POCKET_SUBS, subsFolderNode.mediaId)
        assertTrue(subsFolderNode.isBrowsable && !subsFolderNode.isPlayable)
        assertTrue(pocketNodes.all { it.isBrowsable xor it.isPlayable })

        val subNodes = AutoMenuCodec.buildPocketSubscriptionNodes(listOf(sub), strings = nbStrings)
        assertEquals(1, subNodes.size)
        assertEquals("Forklart", subNodes.first().title)
        assertEquals(AutoMenuCodec.STYLE_GRID, subNodes.first().styleHint)

        val books14 = (1..14).map { idx ->
            StorytelBook(
                id = "b$idx",
                title = "Bok $idx",
                author = "Forfatter $idx",
                posSec = if (idx == 1) 300 else 0,
                durationSec = 1000,
                imagePath = null
            )
        }
        val stNodes = AutoMenuCodec.buildStorytelNodes(books14, strings = nbStrings)
        assertEquals(13, stNodes.size)
        val playableBooks = stNodes.filter { it.isPlayable }
        assertEquals(10, playableBooks.size)
        assertTrue(playableBooks.all { it.groupTitle == "De 10 siste bøkene" && it.styleHint == AutoMenuCodec.STYLE_LIST })
        assertEquals(0.3, playableBooks[0].completionFraction, 0.01)
        val forYouFolders = stNodes.filter { it.isBrowsable }
        assertEquals(
            listOf("For deg – Voksen", "For deg – Ungdom", "For deg – Barn"),
            forYouFolders.map { it.title }
        )
        assertEquals(
            listOf(
                AutoMenuCodec.FOLDER_ST_FOR_YOU_ADULT,
                AutoMenuCodec.FOLDER_ST_FOR_YOU_YOUTH,
                AutoMenuCodec.FOLDER_ST_FOR_YOU_KIDS
            ),
            forYouFolders.map { it.mediaId }
        )
        assertTrue(stNodes.all { it.isBrowsable xor it.isPlayable })

        val nrkNodes = AutoMenuCodec.buildNrkRootNodes(
            favorites = listOf(BoardTile(kind = "nrk_pod", ref = "serie:dagsnytt_atten", name = "Dagsnytt 18")),
            boardTiles = emptyList(),
            channels = listOf(NrkChannel("p2", "NRK P2", "Kultur")),
            categoryPages = listOf(NrkCategoryPage("dokumentar", "Dokumentar")),
            strings = nbStrings
        )
        assertEquals("Direktekanaler", nrkNodes.first { it.title == "NRK P2" }.groupTitle)
        assertEquals("Favoritter & Serier", nrkNodes.first { it.title == "Dagsnytt 18" }.groupTitle)
        assertEquals("Utforsk kategorier", nrkNodes.first { it.title == "Dokumentar" }.groupTitle)
    }

    @Test
    fun buildBoardNodesFiltersUnsupportedAndRespectsOrder() {
        val t1 = BoardTile(kind = "nrk_live", ref = "p2", name = "NRK P2")
        val t2 = BoardTile(kind = "resume_st", name = "Lydbok")
        val tArchived = BoardTile(kind = "nrk_live", ref = "p1", name = "NRK P1")
        val tAlarm = BoardTile(kind = "lms_fav", url = "file:///mnt/mmcblk0p2/Vekkerklokkelyder/01.mp3", name = "Alarm")
        val tAppLauncher = BoardTile(kind = "lms_app", ref = "tidal", name = "TIDAL")

        val nodes = AutoMenuCodec.buildBoardNodes(
            tiles = listOf(t1, t2, tArchived, tAlarm, tAppLauncher),
            orderedKeys = listOf(t2.stableKey(), t1.stableKey()),
            archivedKeys = setOf(tArchived.stableKey())
        )
        assertEquals(listOf("Lydbok", "NRK P2"), nodes.map { it.title })
        assertTrue(nodes.all { it.isPlayable && !it.isBrowsable })
        assertTrue(nodes.all { it.styleHint == AutoMenuCodec.STYLE_GRID })
    }

    @Test
    fun radioParadiseLibraryAndFavoritesKeepSpottyOutOfTilesAndNeverDualFlagNodes() {
        assertTrue(AutoMenuCodec.buildHomeTileSpecs(hasStorytel = true, strings = nbStrings).none { it.title.contains("Spot", ignoreCase = true) })

        val rpNodes = AutoMenuCodec.buildRadioParadiseNodes(strings = nbStrings)
        assertEquals(10, rpNodes.size)
        assertEquals(listOf("Main Mix", "Mellow Mix", "Rock Mix (RockIt!)", "Global Mix"), rpNodes.take(4).map { it.title })
        assertTrue(rpNodes.all { it.isPlayable && !it.isBrowsable })
        val mainPlayTuple = AutoMenuCodec.decodeTuple(rpNodes.first().mediaId.removePrefix(AutoMenuCodec.PLAY_DIRECT_URL), 2)
        assertEquals("radioparadise://4.flac", mainPlayTuple?.firstOrNull())

        val apps = listOf(
            LyrionAppEntry(cmd = "spotty", name = "Spotty", iconPath = null),
            LyrionAppEntry(cmd = "tidal", name = "TIDAL", iconPath = null),
            LyrionAppEntry(cmd = "radioparadise", name = "Radio Paradise", iconPath = null)
        )
        val favs = listOf(
            BrowserItem(id = "1", name = "Favorittlåt", isAudio = true, hasItems = false),
            BrowserItem(id = "2", name = "Favorittmappe", isAudio = true, hasItems = true),
            BrowserItem(id = "3", name = "Spotty Miks", isAudio = true, hasItems = false)
        )
        val nodes = AutoMenuCodec.buildFavoritesAndMusicNodes(favs, apps, strings = nbStrings)
        assertEquals(
            listOf("Lokalt bibliotek", "TIDAL", "Radio Paradise", "Spotty", "Nylig lagt til i biblioteket", "Favorittlåt", "Favorittmappe", "Spotty Miks"),
            nodes.map { it.title }
        )
        assertTrue(nodes.all { it.isBrowsable xor it.isPlayable })

        val libNodes = AutoMenuCodec.buildLibraryNodes(
            albums = listOf(AlbumSummary("alb1", "Test Album", "Artist", null, 2024)),
            favorites = favs,
            strings = nbStrings
        )
        assertEquals(listOf("Test Album", "Favorittlåt", "Favorittmappe", "Spotty Miks"), libNodes.map { it.title })
        assertTrue(libNodes.all { it.isBrowsable xor it.isPlayable })

        val tidalNodes = AutoMenuCodec.buildStreamingServiceNodes(
            serviceTitle = "TIDAL",
            cmd = "tidal",
            items = listOf(
                BrowserItem(id = "mixes", name = "My Mixes", isAudio = true, hasItems = true),
                BrowserItem(id = "track1", name = "Spor 1", isAudio = true, hasItems = false)
            ),
            recentAlbums = listOf(AlbumSummary("alb1", "Test Album", "Artist", null, 2024)),
            fallbackIconUrl = "local://tile/tidal",
            strings = nbStrings
        )
        assertTrue(tidalNodes.all { it.isBrowsable xor it.isPlayable })
        assertEquals(AutoMenuCodec.FOLDER_LOCAL_LIBRARY, tidalNodes.first().mediaId)
        assertEquals("Lokalt bibliotek", tidalNodes.first().title)
        assertEquals("TIDAL", tidalNodes.first { it.title == "My Mixes" }.groupTitle)
        assertEquals(AutoMenuCodec.STYLE_GRID, tidalNodes.first { it.title == "My Mixes" }.styleHint)
        assertEquals(AutoMenuCodec.STYLE_LIST, tidalNodes.first { it.title == "Spor 1" }.styleHint)
        assertEquals("Lokalt bibliotek", tidalNodes.first { it.title == "Test Album" }.groupTitle)

        val histNodes = AutoMenuCodec.buildHistoryNodes(
            persisted = null,
            history = emptyList(),
            fallbackAlbums = listOf(AlbumSummary("alb1", "Test Album", "Artist", null, 2024)),
            strings = nbStrings
        )
        assertEquals(1, histNodes.size)
        assertEquals("Test Album", histNodes.first().title)
    }

    @Test
    fun localLibraryAutoNodesAndFormattersSupportBucketsAndSourceFiltering() {
        assertTrue(LyrionFormatters.isOnlineServiceExtId("tidal://album/123"))
        assertTrue(LyrionFormatters.isOnlineServiceExtId("spotify:album:abc"))
        assertFalse(LyrionFormatters.isOnlineServiceExtId(""))
        assertTrue(LyrionFormatters.isTidalExtId("tidal://album/123"))
        assertTrue(LyrionFormatters.isTidalExtId("tidal:album:456"))
        assertFalse(LyrionFormatters.isTidalExtId("spotify:album:abc"))
        assertFalse(LyrionFormatters.isTidalExtId(""))

        assertTrue(LyrionFormatters.matchesLibraryScope("tidal://album/9", LibrarySourceScope.TIDAL_ONLY))
        assertFalse(LyrionFormatters.matchesLibraryScope("spotify:album:abc", LibrarySourceScope.TIDAL_ONLY))
        assertFalse(LyrionFormatters.matchesLibraryScope("", LibrarySourceScope.TIDAL_ONLY))

        assertTrue(LyrionFormatters.matchesLibraryScope("", LibrarySourceScope.LOCAL_ONLY))
        assertFalse(LyrionFormatters.matchesLibraryScope("tidal:album:1", LibrarySourceScope.LOCAL_ONLY))
        assertFalse(LyrionFormatters.matchesLibraryScope("spotify:album:abc", LibrarySourceScope.LOCAL_ONLY))

        assertTrue(LyrionFormatters.matchesLibraryScope("tidal://album/9", LibrarySourceScope.ALL))
        assertTrue(LyrionFormatters.matchesLibraryScope("spotify:album:abc", LibrarySourceScope.ALL))
        assertTrue(LyrionFormatters.matchesLibraryScope("", LibrarySourceScope.ALL))
        assertEquals("TIDAL", LyrionFormatters.sourceBadgeFromExtId("tidal://track/1"))
        assertEquals("FLAC 24/96", LyrionFormatters.shortTrackFormatBadge("flc", 24, 96_000.0))
        assertEquals("MP3", LyrionFormatters.shortTrackFormatBadge("mp3", 16, 44_100.0))
        assertEquals("Å", LyrionFormatters.normalizeIndexLetter("Åge Aleksandersen"))
        assertEquals("#", LyrionFormatters.normalizeIndexLetter("10cc"))

        val localAlb1 = AlbumSummary("10", "Abbey Road", "The Beatles", null, 1969, extId = "")
        val localAlb2 = AlbumSummary("11", "1989", "Artist A", null, 2014, extId = "")
        val tidalAlb = AlbumSummary("12", "Tidal Wave", "Artist B", null, 2022, extId = "tidal://album/9", sourceBadge = "TIDAL")
        assertFalse(localAlb1.isOnlineStream)
        assertTrue(tidalAlb.isOnlineStream)

        val localRoot = AutoMenuCodec.buildLocalLibraryRootNodes(listOf(localAlb1, localAlb2), strings = nbStrings)
        assertEquals(
            listOf(
                AutoMenuCodec.FOLDER_LOCAL_RECENT,
                AutoMenuCodec.FOLDER_LOCAL_ARTISTS_AZ,
                AutoMenuCodec.FOLDER_LOCAL_ALBUMS_AZ,
                "${AutoMenuCodec.PLAY_ALBUM}10",
                "${AutoMenuCodec.PLAY_ALBUM}11"
            ),
            localRoot.map { it.mediaId }
        )
        assertEquals(
            listOf("Nylig lagt til (lokalt)", "Artister (A–Å)", "Album (A–Å)"),
            localRoot.take(3).map { it.title }
        )

        val artists = listOf(
            LibraryArtistItem(id = "a1", name = "Åge Aleksandersen", textKey = "Å"),
            LibraryArtistItem(id = "a2", name = "3 Doors Down", textKey = "3"),
            LibraryArtistItem(id = "a3", name = "Miles Davis", textKey = "M")
        )
        val buckets = AutoMenuCodec.buildLetterBucketNodes(
            prefix = AutoMenuCodec.PREFIX_LOCAL_ARTIST_BUCKET,
            countsByLetter = mapOf("M" to 1, "Å" to 2, "#" to 1),
            formatCount = nbStrings.formatArtistCount
        )
        assertEquals(listOf("M", "Å", "#"), buckets.map { it.title })
        assertEquals(listOf("1 artist", "2 artister", "1 artist"), buckets.map { it.subtitle })

        val åNodes = AutoMenuCodec.buildLocalArtistsForLetterNodes(artists, "Å", strings = nbStrings)
        assertEquals(listOf("Åge Aleksandersen"), åNodes.map { it.title })
        assertEquals("Lokal albumartist", åNodes.first().subtitle)
        assertTrue(åNodes.all { it.isBrowsable && !it.isPlayable })

        val numAlbNodes = AutoMenuCodec.buildLocalAlbumsForLetterNodes(listOf(localAlb1, localAlb2), "#", strings = nbStrings)
        assertEquals(listOf("1989"), numAlbNodes.map { it.title })
        assertTrue(numAlbNodes.all { it.isPlayable && !it.isBrowsable })
    }

    @Test
    fun roonListenLaterMatcherAndAutoNodesResolveTidalCandidatesDeterministically() {
        assertEquals(
            "Kind of Blue",
            RoonListenLaterMatcher.cleanSearchTitle("Kind of Blue (Remastered Deluxe Edition)")
        )
        assertTrue(
            ArtworkTokenRegistry.isAllowedArtworkSourceUrl(
                "http://127.0.0.1:9000/plugins/TrmTouchBoard/html/ll_covers/doicaaaa.jpg"
            )
        )

        val item = RoonListenLaterItem(
            kind = "album",
            title = "Kind of Blue (Legacy Edition)",
            artist = "Miles Davis",
            source = "TIDAL",
            imagePath = "http://127.0.0.1:9000/plugins/TrmTouchBoard/html/ll_covers/doicaaaa.jpg"
        )
        val candidates = listOf(
            BrowserItem(id = "a1", name = "Kind of Blue", subtitle = "Someone Else", hasItems = true, isAudio = true),
            BrowserItem(id = "a2", name = "Kind of Blue (Remastered)", subtitle = "Miles Davis", hasItems = true, isAudio = true),
            BrowserItem(id = "a3", name = "Alle album →", subtitle = "Vis alle", hasItems = true, isAudio = false)
        )
        val best = RoonListenLaterMatcher.pickBestTidalCandidate(item, candidates)
        assertEquals("a2", best?.id)

        val autoNodes = AutoMenuCodec.buildListenLaterNodes(listOf(item))
        assertEquals(1, autoNodes.size)
        assertTrue(autoNodes.first().mediaId.startsWith(AutoMenuCodec.PLAY_LISTEN_LATER))
        assertTrue(autoNodes.first().isPlayable && !autoNodes.first().isBrowsable)

        val tidalNodes = AutoMenuCodec.buildStreamingServiceNodes(
            serviceTitle = "TIDAL",
            cmd = "tidal",
            items = emptyList(),
            recentAlbums = emptyList(),
            fallbackIconUrl = "local://tile/tidal"
        )
        assertFalse(tidalNodes.any { it.mediaId == AutoMenuCodec.FOLDER_ROON_LISTEN_LATER })

        val llRoot = AutoMenuCodec.buildListenLaterRootNodes(listOf(item))
        assertEquals(1, llRoot.size)
        assertTrue(llRoot.all { it.styleHint == AutoMenuCodec.STYLE_GRID && it.isPlayable })

        val tidalLatest = AutoMenuCodec.buildTidalLatestNodes(
            listOf(AlbumSummary(id = "1", title = "A", artist = "B", imagePath = null))
        )
        assertEquals(AutoMenuCodec.PLAY_ALBUM + "1", tidalLatest.first().mediaId)
        assertEquals(AutoMenuCodec.FOLDER_SVC_TIDAL, tidalLatest.last().mediaId)

        val next = AutoMenuCodec.buildStorytelNextNodes(
            listOf(
                StorytelBook(id = "1", title = "Startet", author = "X", posSec = 100, durationSec = 1000, imagePath = null),
                StorytelBook(id = "2", title = "Ny", author = "Y", posSec = 0, durationSec = 1000, imagePath = null)
            )
        )
        assertEquals(listOf("Ny"), next.map { it.title })
    }

    @Test
    fun nrkShowsOnlyOneP1Region() {
        val channels = listOf("p1", "p1_oslo_akershus", "p1_buskerud", "p1_rogaland", "p2", "p1pluss").map {
            NrkChannel(id = it, name = it.uppercase(), tag = "")
        }
        val nodes = AutoMenuCodec.buildNrkRootNodes(emptyList(), emptyList(), channels)
        val ids = nodes.filter { it.mediaId.startsWith(AutoMenuCodec.PLAY_NRK_LIVE) }
            .map { it.mediaId.removePrefix(AutoMenuCodec.PLAY_NRK_LIVE) }
        assertEquals(listOf("p1", "p2", "p1pluss"), ids)

        val fav = BoardTile(kind = "nrk_live", ref = "p1_rogaland", name = "NRK P1 Rogaland")
        val withFav = AutoMenuCodec.buildNrkRootNodes(listOf(fav), emptyList(), channels, strings = nbStrings)
            .filter { it.mediaId.startsWith(AutoMenuCodec.PLAY_NRK_LIVE) }
            .map { it.mediaId.removePrefix(AutoMenuCodec.PLAY_NRK_LIVE) }
        assertEquals(listOf("p1_rogaland", "p2", "p1pluss"), withFav)
    }

    @Test
    fun englishAutoMenuVerifiesRootTabsNineTilesGroupsLocalLibraryFavoritesTidalAndPlurals() {
        val roots = AutoMenuCodec.buildRootFolderSpecs(hasStorytel = true, strings = enStrings)
        assertEquals(4, roots.size)
        assertEquals(listOf("Tiles", "Storytel", "Pocket Casts", "Radio Paradise"), roots.map { it.title })
        assertEquals("NRK, Storytel, Pocket Casts, Listen Later, TIDAL", roots.first().subtitle)
        assertEquals("Last 10 books and For you", roots[1].subtitle)
        assertEquals("Up Next in Pocket Casts", roots[2].subtitle)
        assertEquals("FLAC Interactive stations", roots[3].subtitle)

        val rootsNoStorytel = AutoMenuCodec.buildRootFolderSpecs(hasStorytel = false, strings = enStrings)
        assertEquals("NRK, Pocket Casts, Library, Listen Later, TIDAL", rootsNoStorytel.first().subtitle)
        assertEquals("Live channels, podcasts and series", rootsNoStorytel[1].subtitle)

        // All 9 English home tile titles.
        val homeTiles = AutoMenuCodec.buildHomeTileSpecs(hasStorytel = true, strings = enStrings)
        assertEquals(9, homeTiles.size)
        assertEquals(
            listOf(
                "NRK", "Storytel", "Pocket Casts",
                "NRK Podcasts", "Storytel Next", "Pocket Casts Next",
                "Listen Later", "TIDAL library", "Recently played"
            ),
            homeTiles.map { it.title }
        )
        assertEquals("100 latest albums", homeTiles[7].subtitle)

        val homeTilesFallback = AutoMenuCodec.buildHomeTileSpecs(
            hasStorytel = false,
            hasListenLater = false,
            hasTidal = false,
            strings = enStrings
        )
        assertEquals("Library", homeTilesFallback[1].title)
        assertEquals("Local music", homeTilesFallback[4].title)
        assertEquals("Favourites", homeTilesFallback[6].title)
        assertEquals("Latest albums", homeTilesFallback[7].title)

        // Pocket Casts English group titles and subscription folder.
        val upNextEp = PocketEpisode("ep-q1", "pod-1", "Queued Ep", "Pod", "https://ex.no/q1.mp3", 120, 1200, null)
        val inProgEp = PocketEpisode("ep-1", "pod-1", "Started Ep", "Pod", "https://ex.no/ep1.mp3", 600, 1200, null)
        val sub = PocketSubscription("pod-1", "Pod", "Author", null)
        val pocketNodes = AutoMenuCodec.buildPocketRootNodes(
            newEpisodes = emptyList(),
            subs = listOf(sub),
            inProgressEpisodes = listOf(inProgEp),
            upNextEpisodes = listOf(upNextEp),
            strings = enStrings
        )
        assertEquals("Up Next in Pocket Casts", pocketNodes.first { it.title == "Queued Ep" }.groupTitle)
        assertEquals("In progress", pocketNodes.first { it.title == "Started Ep" }.groupTitle)
        assertEquals("Subscriptions", pocketNodes.last().title)
        assertEquals("Explore", pocketNodes.last().groupTitle)

        // Storytel English group titles and For you folders.
        val books = listOf(
            StorytelBook(id = "b1", title = "Book 1", author = "Author 1", posSec = 300, durationSec = 4200, imagePath = null)
        )
        val stNodes = AutoMenuCodec.buildStorytelNodes(books, strings = enStrings)
        val playableBook = stNodes.first { it.isPlayable }
        assertEquals("Last 10 books", playableBook.groupTitle)
        assertEquals("Author 1 · 1h 5m left", playableBook.subtitle)
        val forYouFolders = stNodes.filter { it.isBrowsable }
        assertEquals(
            listOf("For you – Adult", "For you – Young Adult", "For you – Kids"),
            forYouFolders.map { it.title }
        )
        assertTrue(forYouFolders.all { it.groupTitle == "For you" })

        // NRK English group titles.
        val nrkNodes = AutoMenuCodec.buildNrkRootNodes(
            favorites = listOf(BoardTile(kind = "nrk_pod", ref = "serie:dagsnytt_atten", name = "Dagsnytt 18")),
            boardTiles = emptyList(),
            channels = listOf(NrkChannel("p2", "NRK P2", "Culture")),
            categoryPages = listOf(NrkCategoryPage("doc", "Documentary")),
            strings = enStrings
        )
        assertEquals("Live channels", nrkNodes.first { it.title == "NRK P2" }.groupTitle)
        assertEquals("Favourites & Series", nrkNodes.first { it.title == "Dagsnytt 18" }.groupTitle)
        assertEquals("Explore categories", nrkNodes.first { it.title == "Documentary" }.groupTitle)

        // Local library, favorites, and TIDAL English nodes.
        val localAlb = AlbumSummary("10", "Abbey Road", "The Beatles", null, 1969, extId = "")
        val localRoot = AutoMenuCodec.buildLocalLibraryRootNodes(listOf(localAlb), strings = enStrings)
        assertEquals(
            listOf("Recently added (local)", "Artists (A–Z)", "Albums (A–Z)"),
            localRoot.take(3).map { it.title }
        )
        assertTrue(localRoot.take(3).all { it.groupTitle == "Local library" })

        val favNodes = AutoMenuCodec.buildFavoritesAndMusicNodes(
            favorites = listOf(BrowserItem(id = "1", name = "Fav Track", isAudio = true, hasItems = false)),
            musicApps = listOf(LyrionAppEntry(cmd = "tidal", name = "TIDAL", iconPath = null)),
            strings = enStrings
        )
        assertEquals(
            listOf("Local library", "TIDAL", "Recently added to library", "Fav Track"),
            favNodes.map { it.title }
        )

        val tidalNodes = AutoMenuCodec.buildStreamingServiceNodes(
            serviceTitle = "TIDAL",
            cmd = "tidal",
            items = listOf(BrowserItem(id = "mixes", name = "My Mixes", isAudio = true, hasItems = true)),
            recentAlbums = listOf(localAlb),
            fallbackIconUrl = "local://tile/tidal",
            strings = enStrings
        )
        assertEquals("Local library", tidalNodes.first().title)
        assertEquals("Local library", tidalNodes.first { it.title == "Abbey Road" }.groupTitle)

        val tidalLatest = AutoMenuCodec.buildTidalLatestNodes(listOf(localAlb), strings = enStrings)
        assertEquals("More in TIDAL", tidalLatest.last().title)

        // Letter bucket plural formatting in English.
        val artistBuckets = AutoMenuCodec.buildLetterBucketNodes(
            prefix = AutoMenuCodec.PREFIX_LOCAL_ARTIST_BUCKET,
            countsByLetter = mapOf("M" to 1, "A" to 3),
            formatCount = enStrings.formatArtistCount
        )
        assertEquals(listOf("3 artists", "1 artist"), artistBuckets.map { it.subtitle })

        val albumBuckets = AutoMenuCodec.buildLetterBucketNodes(
            prefix = AutoMenuCodec.PREFIX_LOCAL_ALBUM_BUCKET,
            countsByLetter = mapOf("A" to 1, "B" to 2),
            formatCount = enStrings.formatAlbumCount
        )
        assertEquals(listOf("1 album", "2 albums"), albumBuckets.map { it.subtitle })

        // Remaining time formatting in both EN and NB.
        assertEquals("4h 12m left", AutoMenuCodec.formatRemaining(0, (4 * 60 + 12) * 60, enStrings))
        assertEquals("15m left", AutoMenuCodec.formatRemaining(0, 15 * 60, enStrings))
        assertEquals("< 1m left", AutoMenuCodec.formatRemaining(0, 30, enStrings))
        assertEquals("4t 12m igjen", AutoMenuCodec.formatRemaining(0, (4 * 60 + 12) * 60, nbStrings))
        assertEquals("15m igjen", AutoMenuCodec.formatRemaining(0, 15 * 60, nbStrings))
        assertEquals("< 1m igjen", AutoMenuCodec.formatRemaining(0, 30, nbStrings))
    }
}
