package no.trm.mobil.lyrion

import no.trm.mobil.TestStringResources
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LyrionFormattersTest {

    @Test
    fun prioritizeTidalOverSpotifyAlwaysPlacesTidalFirstAndSpotifyLast() {
        val apps = listOf("Spotty", "Radio Paradise", "TIDAL", "Favoritter")
        val sorted = LyrionFormatters.prioritizeTidalOverSpotify(apps) { it }
        assertEquals(listOf("TIDAL", "Radio Paradise", "Favoritter", "Spotty"), sorted)
    }

    @Test
    fun normalizeArtworkUrlUnwrapsImageProxyAndRoutesLocalPaths() {
        assertNull(LyrionFormatters.normalizeArtworkUrl(null))
        assertNull(LyrionFormatters.normalizeArtworkUrl("   "))
        assertNull(LyrionFormatters.normalizeArtworkUrl("html/images/radio.png"))
        assertEquals(
            "https://cdn.example/cov.jpg",
            LyrionFormatters.normalizeArtworkUrl("https://cdn.example/cov.jpg")
        )
        assertEquals(
            "https://gfx.nrk.no/abc123",
            LyrionFormatters.normalizeArtworkUrl("/imageproxy/https%3A%2F%2Fgfx.nrk.no%2Fabc123/image.png")
        )
        assertEquals(
            "https://resources.tidal.com/images/test/750x750.jpg",
            LyrionFormatters.normalizeArtworkUrl("/imageproxy/http%3A%2F%2Fresources.tidal.com%2Fimages%2Ftest%2F750x750.jpg/image.jpg")
        )
        assertEquals(
            "http://127.0.0.1:9000/imageproxy/https%3A%2F%2Fcdn.example%2Fcov.jpg/image_800x800_o.png",
            LyrionFormatters.imageProxyFallbackUrl("https://cdn.example/cov.jpg")
        )
        assertEquals(
            "http://127.0.0.1:9000/imageproxy/http%3A%2F%2Flegacy.example%2Fcov.jpg/image.png",
            LyrionFormatters.normalizeArtworkUrl("http://legacy.example/cov.jpg")
        )
        assertEquals(
            "http://127.0.0.1:9000/music/abc/cover_300x300_o",
            LyrionFormatters.normalizeArtworkUrl("/music/abc/cover_300x300_o")
        )
        assertEquals(
            "http://127.0.0.1:9000/plugins/TIDAL/html/icon.png",
            LyrionFormatters.normalizeArtworkUrl("plugins/TIDAL/html/icon.png")
        )
        assertEquals(
            "http://127.0.0.1:9000/material/",
            LyrionFormatters.normalizeArtworkUrl("http://127.0.0.1:9000/material/")
        )
    }

    @Test
    fun alarmMediaPlaceholderAlbumsAndTouchOnlyTilesAreFiltered() {
        assertTrue(LyrionFormatters.isProtectedAlarmMedia(album = "Vekkerklokkelyder", artist = "mmcblk0p2"))
        assertTrue(LyrionFormatters.isProtectedAlarmMedia(title = "Digital vekkerklokke"))
        assertFalse("songs named Alarm Clock must be playable", LyrionFormatters.isProtectedAlarmMedia(title = "Alarm Clock", album = "Alarm Clock"))
        assertTrue(LyrionFormatters.isProtectedAlarmMedia(url = "file:///mnt/mmcblk0p2/Vekkerklokkelyder/01.mp3"))
        assertFalse(LyrionFormatters.isProtectedAlarmMedia(title = "Kind Of Blue", album = "Kind Of Blue", artist = "Miles Davis", url = "tidal://2178486.flc"))

        assertTrue(LyrionFormatters.isEmptyOrPlaceholderAlbumTitle(""))
        assertTrue(LyrionFormatters.isEmptyOrPlaceholderAlbumTitle("No Album"))
        assertTrue(LyrionFormatters.isEmptyOrPlaceholderAlbumTitle("Ukjent album"))
        assertTrue(LyrionFormatters.isEmptyOrPlaceholderAlbumTitle("Unknown album"))
        assertFalse(LyrionFormatters.isEmptyOrPlaceholderAlbumTitle("Wall Of Eyes"))

        assertTrue(LyrionFormatters.isTouchOnlyUnsupportedTile("app", "alarm", "Vekkerklokke"))
        assertTrue(LyrionFormatters.isTouchOnlyUnsupportedTile("app", "alarm", "Alarm clock"))
        assertTrue(LyrionFormatters.isTouchOnlyUnsupportedTile("app", "roon", "Roon"))
        assertTrue(LyrionFormatters.isTouchOnlyUnsupportedTile("app", "sleep", "Sovetimer"))
        assertTrue(LyrionFormatters.isTouchOnlyUnsupportedTile("app", "sleep", "Sleep timer"))
        assertFalse(LyrionFormatters.isTouchOnlyUnsupportedTile("app", "nrk", "NRK Radio"))
        assertFalse(LyrionFormatters.isTouchOnlyUnsupportedTile("lms_app", "tidal", "TIDAL"))
    }

    @Test
    fun boardTileStableKeyIgnoresDynamicResumeTitles() {
        val st1 = BoardTile(kind = "resume_st", name = "Bok 1", sub = "Storytel")
        val st2 = BoardTile(kind = "resume_st", name = "Bok 2", sub = "Storytel")
        assertEquals(st1.stableKey(), st2.stableKey())

        val nrk = BoardTile(kind = "nrk_live", ref = "p2", name = "NRK P2")
        assertEquals("nrk_live|p2|", nrk.stableKey())
    }

    @Test
    fun formatAudioLabelShowsFlacKbpsFromTrackInfoAndIgnoresZero() {
        assertEquals("", LyrionFormatters.formatCleanBitrate("0"))
        assertEquals("818 kbps", LyrionFormatters.formatCleanBitrate("818kbps CBR"))
        assertEquals(
            "FLAC · 818 kbps",
            LyrionFormatters.formatAudioLabel(
                typeRaw = "flc",
                rateHz = 0.0,
                bits = 0,
                rawBitrate = "0",
                techMeta = TrackTechMeta(bitrateLabel = "818 kbps")
            )
        )
        assertEquals(
            "FLAC · 44.1 kHz / 16-bit · 818 kbps",
            LyrionFormatters.formatAudioLabel(
                typeRaw = "flc",
                rateHz = 44100.0,
                bits = 16,
                rawBitrate = "0",
                techMeta = TrackTechMeta(bitrateLabel = "818 kbps")
            )
        )
    }

    @Test
    fun isSpokenWordSourceOnlyMatchesAudiobooksAndPodcasts() {
        assertFalse(LyrionFormatters.isSpokenWordSource("music"))
        assertFalse(LyrionFormatters.isSpokenWordSource("nrk_live"))
        assertTrue(LyrionFormatters.isSpokenWordSource("storytel"))
        assertTrue(LyrionFormatters.isSpokenWordSource("pocket"))
        assertTrue(LyrionFormatters.isSpokenWordSource("nrk_prog"))
    }

    @Test
    fun logoUrlForKnownRefMapsNrkChannelsAndBoardTiles() {
        assertEquals(
            "http://127.0.0.1:9000/plugins/TrmTouchBoard/html/logos/p2.png",
            LyrionFormatters.logoUrlForKnownRef("nrk_live", "p2")
        )
        assertEquals(
            "http://127.0.0.1:9000/plugins/TrmTouchBoard/html/logos/fortsett_lydbok.png",
            LyrionFormatters.logoUrlForKnownRef("resume_st", "")
        )
        assertNotNull(LyrionFormatters.logoUrlForKnownRef("nrk_pod", "dagsnytt_atten"))
    }

    @Test
    fun formatHmsAndFindCurrentChapterWorkForAudiobooks() {
        assertEquals("0:45", LyrionFormatters.formatHms(45))
        assertEquals("1:05:09", LyrionFormatters.formatHms(3909))

        val chs = listOf(
            ChapterItem("Kapittel 1", 0),
            ChapterItem("Kapittel 2", 600),
            ChapterItem("Kapittel 3", 1200)
        )
        assertEquals("Kapittel 1", LyrionFormatters.findCurrentChapter(chs, 599)?.title)
        assertEquals("Kapittel 2", LyrionFormatters.findCurrentChapter(chs, 600)?.title)
        assertEquals("Kapittel 3", LyrionFormatters.findCurrentChapter(chs, 1800)?.title)
    }

    @Test
    fun formatRemainingSupportsBothNorwegianAndEnglishResourceFormats() {
        val original = LyrionModelStrings.remainingFormatter
        try {
            // Norwegian resource formats.
            LyrionModelStrings.remainingFormatter = { h, m, under ->
                when {
                    under -> TestStringResources.getString("nb", "models_remaining_under_min")
                    h > 0 -> TestStringResources.getString("nb", "models_remaining_hm", h, m)
                    else -> TestStringResources.getString("nb", "models_remaining_m", m)
                }
            }
            assertEquals("1t 30m igjen", LyrionFormatters.formatRemaining(0, 5400))
            assertEquals("25m igjen", LyrionFormatters.formatRemaining(0, 1500))
            assertEquals("< 1m igjen", LyrionFormatters.formatRemaining(590, 600))
            assertEquals("", LyrionFormatters.formatRemaining(0, 0))

            // English resource formats.
            LyrionModelStrings.remainingFormatter = { h, m, under ->
                when {
                    under -> TestStringResources.getString("en", "models_remaining_under_min")
                    h > 0 -> TestStringResources.getString("en", "models_remaining_hm", h, m)
                    else -> TestStringResources.getString("en", "models_remaining_m", m)
                }
            }
            assertEquals("1h 30m left", LyrionFormatters.formatRemaining(0, 5400))
            assertEquals("25m left", LyrionFormatters.formatRemaining(0, 1500))
            assertEquals("< 1m left", LyrionFormatters.formatRemaining(590, 600))
            assertEquals("", LyrionFormatters.formatRemaining(0, 0))
        } finally {
            LyrionModelStrings.remainingFormatter = original
        }
    }
}
