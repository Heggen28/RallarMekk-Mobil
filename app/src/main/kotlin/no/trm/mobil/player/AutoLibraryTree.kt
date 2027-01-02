package no.trm.mobil.player

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaConstants
import androidx.media3.session.MediaLibraryService
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.ListenableFuture
import no.trm.mobil.R
import no.trm.mobil.core.KeyManager
import no.trm.mobil.core.SshTunnelManager
import no.trm.mobil.core.TunnelState
import no.trm.mobil.lyrion.AlbumSummary
import no.trm.mobil.lyrion.BoardTile
import no.trm.mobil.lyrion.BrowserItem
import no.trm.mobil.lyrion.LibraryArtistItem
import no.trm.mobil.lyrion.LibrarySourceScope
import no.trm.mobil.lyrion.LyrionAppEntry
import no.trm.mobil.lyrion.LyrionFormatters
import no.trm.mobil.lyrion.LyrionRpcClient
import no.trm.mobil.lyrion.NrkCategoryPage
import no.trm.mobil.lyrion.NrkChannel
import no.trm.mobil.lyrion.NrkPageItem
import no.trm.mobil.lyrion.PocketEpisode
import no.trm.mobil.lyrion.PocketSubscription
import no.trm.mobil.lyrion.RoonListenLaterItem
import no.trm.mobil.lyrion.ListenLaterSupport
import no.trm.mobil.lyrion.StorytelBook
import no.trm.mobil.lyrion.StorytelSupport
import no.trm.mobil.lyrion.TidalLibrarySupport
import org.json.JSONArray
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.Base64
import java.util.Collections
import java.util.Locale
import java.util.concurrent.Callable
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Pure-JVM container for all user-visible Android Auto menu strings and plural formatters.
 * Uses no android.* types in its properties or constructor so unit tests in :app run without stubs.
 */
data class AutoMenuStrings(
    val tabTiles: String = "Tiles",
    val tabStorytelSub: String = "Last 10 books and For you",
    val tabNrkSub: String = "Live channels, podcasts and series",
    val tabRpSub: String = "FLAC Interactive stations",
    val library: String = "Library",
    val localLibrary: String = "Local library",
    val localLibrarySub: String = "Recently added, Artists (A–Z) and Albums (A–Z)",
    val localMusic: String = "Local music",
    val tileLocalMusicSub: String = "Artists and albums A–Z",
    val tileLibrarySub: String = "Latest albums and favourites",
    val tileStorytelSub: String = "Last 10 books and For you",
    val tileStorytelNext: String = "Storytel Next",
    val notStarted: String = "Not started",
    val tilePocketNext: String = "Pocket Casts Next",
    val upNextPocket: String = "Up Next in Pocket Casts",
    val subscriptions: String = "Subscriptions",
    val subscription: String = "Subscription",
    val allYourPodcasts: String = "All your podcasts",
    val nrkPodcasts: String = "NRK Podcasts",
    val tileNrkPodsSub: String = "Favourites and series",
    val nrkLive: String = "NRK Live",
    val nrkEpisode: String = "NRK Episode",
    val liveChannels: String = "Live channels",
    val live: String = "Live",
    val favourites: String = "Favourites",
    val favourite: String = "Favourite",
    val tileFavouritesSub: String = "Services and favourites",
    val tidalLibrary: String = "TIDAL library",
    val latestAlbums: String = "Latest albums",
    val recentlyAddedLibrary: String = "Recently added to library",
    val recentlyPlayed: String = "Recently played",
    val tileHistorySub: String = "Resume and recently played",
    val formatTileHistoryLast: (String) -> String = { title -> "Last: $title" },
    val groupFavouritesAndSeries: String = "Favourites & Series",
    val exploreNrk: String = "Explore NRK",
    val groupExploreCategories: String = "Explore categories",
    val groupLast10Books: String = "Last 10 books",
    val forYou: String = "For you",
    val stForYouAdult: String = "For you – Adult",
    val stForYouAdultSub: String = "Recommendations, new releases and curated lists",
    val stForYouYouth: String = "For you – Young Adult",
    val stForYouYouthSub: String = "Young adult books and popular series",
    val stForYouKids: String = "For you – Kids",
    val stForYouKidsSub: String = "Kids books for you and popular kids lists",
    val stYouthLists: String = "Young adult lists",
    val stPopularYouthBooks: String = "Popular young adult books",
    val stForKids: String = "For kids",
    val stMoreKidsLists: String = "More kids lists",
    val inProgress: String = "In progress",
    val newEpisodes: String = "New episodes",
    val explore: String = "Explore",
    val localHifiAlbums: String = "Local HiFi albums",
    val lyrionFavouriteSpace: String = "Lyrion Favourite",
    val lyrionFavourite: String = "Lyrion favourite",
    val resumePlayback: String = "Resume playback",
    val groupPickUp: String = "Pick up where you left off",
    val groupRecentlyPlayedPhone: String = "Recently played on phone",
    val streamingService: String = "Streaming service",
    val localAlbums: String = "Local albums",
    val folder: String = "Folder",
    val rpGroup: String = "FLAC Interactive stations (skip track with Next)",
    val rpMainSub: String = "Eclectic signature mix · FLAC Interactive",
    val rpMellowSub: String = "Mellow, acoustic and atmospheric · FLAC Interactive",
    val rpRockSub: String = "Classic and modern rock · FLAC Interactive",
    val rpGlobalSub: String = "World music and global rhythms · FLAC Interactive",
    val rpBeyondSub: String = "Adventurous jazz, electronica and prog · FLAC Interactive",
    val rpSerenitySub: String = "Ambient and calm soundscapes · FLAC Interactive",
    val rpVelvetSub: String = "Soul, R&B and warm grooves · FLAC Interactive",
    val rpParaSoulSub: String = "Classic and modern soul and funk · FLAC Interactive",
    val rpKfatSub: String = "Americana, roots and country rock · FLAC Interactive",
    val rp2050Sub: String = "Modern indie and alternative · FLAC Interactive",
    val rpFlacInteractive: String = "FLAC Interactive",
    val moreLocalAlbums: String = "More local albums",
    val showAllRecentlyAdded: String = "Show all recently added",
    val recentlyAddedLocal: String = "Recently added (local)",
    val latestLocalHifiAlbums: String = "Latest local HiFi albums",
    val artistsAz: String = "Artists (A–Z)",
    val albumArtistsByLetter: String = "Album artists by first letter",
    val albumsAz: String = "Albums (A–Z)",
    val localAlbumsByLetter: String = "Local albums by first letter",
    val moreInTidal: String = "More in TIDAL",
    val moreInTidalSub: String = "Local library, menus and favourites",
    val localAlbumArtist: String = "Local album artist",
    val recentRootTitle: String = "Resume",
    val resumePodcast: String = "Resume podcast",
    val pcSelectAccountTitle: String = "Choose Pocket Casts account on phone",
    val pcSelectAccountSub: String = "Open the RallarMekk app and choose an account for this zone",
    val playLatestEpisode: String = "Play latest episode",
    val episodes: String = "Episodes",
    val series: String = "Series",
    val formatRemainingHm: (Int, Int) -> String = { h, m -> "${h}h ${m}m left" },
    val formatRemainingM: (Int) -> String = { m -> "${m}m left" },
    val remainingLt1m: String = "< 1m left",
    val formatLatestAlbumsCount: (Int) -> String = { n -> if (n == 1) "$n latest album" else "$n latest albums" },
    val formatArtistCount: (Int) -> String = { n -> if (n == 1) "$n artist" else "$n artists" },
    val formatAlbumCount: (Int) -> String = { n -> if (n == 1) "$n album" else "$n albums" }
) {
    fun formatRemaining(posSec: Int, durationSec: Int): String {
        if (durationSec <= 0) return ""
        val remMin = ((durationSec - posSec).coerceAtLeast(0)) / 60
        val h = remMin / 60
        val m = remMin % 60
        return when {
            h > 0 -> formatRemainingHm(h, m)
            m > 0 -> formatRemainingM(m)
            else -> remainingLt1m
        }
    }

    companion object {
        val DEFAULT_EN = AutoMenuStrings()

        fun fromContext(context: Context): AutoMenuStrings {
            val res = context.resources
            return AutoMenuStrings(
                tabTiles = context.getString(R.string.auto_tab_tiles),
                tabStorytelSub = context.getString(R.string.auto_tab_storytel_sub),
                tabNrkSub = context.getString(R.string.auto_tab_nrk_sub),
                tabRpSub = context.getString(R.string.auto_tab_rp_sub),
                library = context.getString(R.string.auto_library),
                localLibrary = context.getString(R.string.auto_local_library),
                localLibrarySub = context.getString(R.string.auto_local_library_sub),
                localMusic = context.getString(R.string.auto_local_music),
                tileLocalMusicSub = context.getString(R.string.auto_tile_local_music_sub),
                tileLibrarySub = context.getString(R.string.auto_tile_library_sub),
                tileStorytelSub = context.getString(R.string.auto_tile_storytel_sub),
                tileStorytelNext = context.getString(R.string.auto_tile_storytel_next),
                notStarted = context.getString(R.string.auto_not_started),
                tilePocketNext = context.getString(R.string.auto_tile_pocket_next),
                upNextPocket = context.getString(R.string.auto_up_next_pocket),
                subscriptions = context.getString(R.string.auto_subscriptions),
                subscription = context.getString(R.string.auto_subscription),
                allYourPodcasts = context.getString(R.string.auto_all_your_podcasts),
                nrkPodcasts = context.getString(R.string.auto_nrk_podcasts),
                tileNrkPodsSub = context.getString(R.string.auto_tile_nrk_pods_sub),
                nrkLive = context.getString(R.string.auto_nrk_live),
                nrkEpisode = context.getString(R.string.auto_nrk_episode),
                liveChannels = context.getString(R.string.auto_live_channels),
                live = context.getString(R.string.auto_live),
                favourites = context.getString(R.string.auto_favourites),
                favourite = context.getString(R.string.auto_favourite),
                tileFavouritesSub = context.getString(R.string.auto_tile_favourites_sub),
                tidalLibrary = context.getString(R.string.auto_tidal_library),
                latestAlbums = context.getString(R.string.auto_latest_albums),
                recentlyAddedLibrary = context.getString(R.string.auto_recently_added_library),
                recentlyPlayed = context.getString(R.string.auto_recently_played),
                tileHistorySub = context.getString(R.string.auto_tile_history_sub),
                formatTileHistoryLast = { title -> context.getString(R.string.auto_tile_history_last, title) },
                groupFavouritesAndSeries = context.getString(R.string.auto_group_favourites_and_series),
                exploreNrk = context.getString(R.string.auto_explore_nrk),
                groupExploreCategories = context.getString(R.string.auto_group_explore_categories),
                groupLast10Books = context.getString(R.string.auto_group_last_10_books),
                forYou = context.getString(R.string.auto_for_you),
                stForYouAdult = context.getString(R.string.auto_st_for_you_adult),
                stForYouAdultSub = context.getString(R.string.auto_st_for_you_adult_sub),
                stForYouYouth = context.getString(R.string.auto_st_for_you_youth),
                stForYouYouthSub = context.getString(R.string.auto_st_for_you_youth_sub),
                stForYouKids = context.getString(R.string.auto_st_for_you_kids),
                stForYouKidsSub = context.getString(R.string.auto_st_for_you_kids_sub),
                stYouthLists = context.getString(R.string.auto_st_youth_lists),
                stPopularYouthBooks = context.getString(R.string.auto_st_popular_youth_books),
                stForKids = context.getString(R.string.auto_st_for_kids),
                stMoreKidsLists = context.getString(R.string.auto_st_more_kids_lists),
                inProgress = context.getString(R.string.auto_in_progress),
                newEpisodes = context.getString(R.string.auto_new_episodes),
                explore = context.getString(R.string.auto_explore),
                localHifiAlbums = context.getString(R.string.auto_local_hifi_albums),
                lyrionFavouriteSpace = context.getString(R.string.auto_lyrion_favourite_space),
                lyrionFavourite = context.getString(R.string.auto_lyrion_favourite),
                resumePlayback = context.getString(R.string.auto_resume_playback),
                groupPickUp = context.getString(R.string.auto_group_pick_up),
                groupRecentlyPlayedPhone = context.getString(R.string.auto_group_recently_played_phone),
                streamingService = context.getString(R.string.auto_streaming_service),
                localAlbums = context.getString(R.string.auto_local_albums),
                folder = context.getString(R.string.auto_folder),
                rpGroup = context.getString(R.string.auto_rp_group),
                rpMainSub = context.getString(R.string.auto_rp_main_sub),
                rpMellowSub = context.getString(R.string.auto_rp_mellow_sub),
                rpRockSub = context.getString(R.string.auto_rp_rock_sub),
                rpGlobalSub = context.getString(R.string.auto_rp_global_sub),
                rpBeyondSub = context.getString(R.string.auto_rp_beyond_sub),
                rpSerenitySub = context.getString(R.string.auto_rp_serenity_sub),
                rpVelvetSub = context.getString(R.string.auto_rp_velvet_sub),
                rpParaSoulSub = context.getString(R.string.auto_rp_parasoul_sub),
                rpKfatSub = context.getString(R.string.auto_rp_kfat_sub),
                rp2050Sub = context.getString(R.string.auto_rp_2050_sub),
                rpFlacInteractive = context.getString(R.string.auto_rp_flac_interactive),
                moreLocalAlbums = context.getString(R.string.auto_more_local_albums),
                showAllRecentlyAdded = context.getString(R.string.auto_show_all_recently_added),
                recentlyAddedLocal = context.getString(R.string.auto_recently_added_local),
                latestLocalHifiAlbums = context.getString(R.string.auto_latest_local_hifi_albums),
                artistsAz = context.getString(R.string.auto_artists_az),
                albumArtistsByLetter = context.getString(R.string.auto_album_artists_by_letter),
                albumsAz = context.getString(R.string.auto_albums_az),
                localAlbumsByLetter = context.getString(R.string.auto_local_albums_by_letter),
                moreInTidal = context.getString(R.string.auto_more_in_tidal),
                moreInTidalSub = context.getString(R.string.auto_more_in_tidal_sub),
                localAlbumArtist = context.getString(R.string.auto_local_album_artist),
                recentRootTitle = context.getString(R.string.auto_recent_root_title),
                resumePodcast = context.getString(R.string.auto_resume_podcast),
                pcSelectAccountTitle = context.getString(R.string.auto_pc_select_account_title),
                pcSelectAccountSub = context.getString(R.string.auto_pc_select_account_sub),
                playLatestEpisode = context.getString(R.string.auto_play_latest_episode),
                episodes = context.getString(R.string.auto_episodes),
                series = context.getString(R.string.auto_series),
                formatRemainingHm = { h, m -> context.getString(R.string.auto_remaining_hm, h, m) },
                formatRemainingM = { m -> context.getString(R.string.auto_remaining_m, m) },
                remainingLt1m = context.getString(R.string.auto_remaining_lt_1m),
                formatLatestAlbumsCount = { n -> res.getQuantityString(R.plurals.auto_latest_albums_count, n, n) },
                formatArtistCount = { n -> res.getQuantityString(R.plurals.auto_artist_count, n, n) },
                formatAlbumCount = { n -> res.getQuantityString(R.plurals.auto_album_count, n, n) }
            )
        }
    }
}

/**
 * Ren JVM-testbar modell, URL-trygg kodek, 3×2 glassflis-oppsett, tjenestespesifikke visninger
 * og disk-serialisering for Android Auto-treet.
 * Bruker ingen `android.*` eller `org.json.*`-typer slik at enhetstester i `:app` kjører uten stubs.
 */
object AutoMenuCodec {

    const val ROOT_ID = "trm_root"
    const val RECENT_ROOT = "trm_recent_root"

    // 4 hovedfaner (maks 4 i Android Auto så «Mer»-skuff unngås)
    const val FOLDER_HOME_TILES = "trm_folder:home_tiles"
    const val FOLDER_STORYTEL = "trm_folder:storytel"
    const val FOLDER_POCKET = "trm_folder:pocket"
    const val FOLDER_SVC_RADIOPARADISE = "trm_folder:svc_radioparadise"
    const val FOLDER_HISTORY = "trm_folder:history"
    const val FOLDER_BOARD = "trm_folder:board"

    // Kompakte fliser + tjeneste- og undermapper
    const val FOLDER_POCKET_SUBS = "trm_folder:pocket_subs"
    const val FOLDER_ST_FOR_YOU_ADULT = "trm_folder:st_for_you_adult"
    const val FOLDER_ST_FOR_YOU_YOUTH = "trm_folder:st_for_you_youth"
    const val FOLDER_ST_FOR_YOU_KIDS = "trm_folder:st_for_you_kids"
    const val FOLDER_LIBRARY = "trm_folder:library"
    const val FOLDER_SVC_TIDAL = "trm_folder:svc_tidal"
    const val FOLDER_SVC_SPOTIFY = "trm_folder:svc_spotify"
    const val FOLDER_SVC_YTMUSIC = "trm_folder:svc_ytmusic"
    const val FOLDER_NRK = "trm_folder:nrk"
    const val FOLDER_FAVORITES = "trm_folder:favorites"
    const val FOLDER_RECENT_ALBUMS = "trm_folder:recent_albums"
    const val FOLDER_LOCAL_LIBRARY = "trm_folder:local_library"
    const val FOLDER_LOCAL_RECENT = "trm_folder:local_recent"
    const val FOLDER_LOCAL_ARTISTS_AZ = "trm_folder:local_artists_az"
    const val FOLDER_LOCAL_ALBUMS_AZ = "trm_folder:local_albums_az"
    const val FOLDER_ROON_LISTEN_LATER = "trm_folder:roon_listen_later"
    const val FOLDER_TIDAL_LATEST = "trm_folder:tidal_latest"
    const val FOLDER_NRK_LIVE = "trm_folder:nrk_live"
    const val FOLDER_NRK_PODS = "trm_folder:nrk_pods"
    const val FOLDER_ST_NEXT = "trm_folder:st_next"
    const val TIDAL_LATEST_COUNT = 100

    const val PREFIX_NRK_SERIES = "trm_nrk_series:"
    const val PREFIX_NRK_PAGE = "trm_nrk_page:"
    const val PREFIX_PC_SUB = "trm_pc_sub:"
    const val PREFIX_XML_FOLDER = "trm_xml_folder:"
    const val PREFIX_LOCAL_ARTIST_BUCKET = "trm_local_art_let:"
    const val PREFIX_LOCAL_ALBUM_BUCKET = "trm_local_alb_let:"
    const val PREFIX_LOCAL_ARTIST = "trm_local_artist:"

    const val PLAY_RESUME_LAST = "trm_play:resume_last"
    const val PLAY_TILE = "trm_play:tile:"
    const val PLAY_NRK_LIVE = "trm_play:nrk_live:"
    const val PLAY_NRK_LATEST = "trm_play:nrk_latest:"
    const val PLAY_NRK_EP = "trm_play:nrk_ep:"
    const val PLAY_ST_RESUME = "trm_play:st_resume"
    const val PLAY_ST_BOOK = "trm_play:st_book:"
    const val PLAY_PC_RESUME = "trm_play:pc_resume"
    const val PLAY_PC_EP = "trm_play:pc_ep:"
    const val PLAY_XML = "trm_play:xml:"
    const val PLAY_ALBUM = "trm_play:album:"
    const val PLAY_TRACK_ID = "trm_play:track:"
    const val PLAY_DIRECT_URL = "trm_play:url:"
    const val PLAY_LISTEN_LATER = "trm_play:roon_ll:"

    const val STYLE_DEFAULT = 0
    const val STYLE_LIST = 1
    const val STYLE_GRID = 2
    const val STYLE_CATEGORY_GRID = 4

    const val COMPLETION_NONE = -1
    const val COMPLETION_UNPLAYED = 0
    const val COMPLETION_PARTIAL = 1
    const val COMPLETION_FINISHED = 2

    const val ROOT_FOLDER_COUNT = 4
    const val HOME_TILE_COUNT = 9

    val DISK_CACHED_FOLDER_IDS = listOf(
        FOLDER_STORYTEL,
        FOLDER_POCKET,
        FOLDER_POCKET_SUBS,
        FOLDER_SVC_RADIOPARADISE,
        FOLDER_ST_FOR_YOU_ADULT,
        FOLDER_ST_FOR_YOU_YOUTH,
        FOLDER_ST_FOR_YOU_KIDS,
        FOLDER_NRK,
        FOLDER_SVC_TIDAL,
        FOLDER_LIBRARY,
        FOLDER_RECENT_ALBUMS,
        FOLDER_LOCAL_LIBRARY,
        FOLDER_LOCAL_RECENT,
        FOLDER_ROON_LISTEN_LATER,
        FOLDER_TIDAL_LATEST,
        FOLDER_NRK_LIVE,
        FOLDER_NRK_PODS,
        FOLDER_ST_NEXT,
        FOLDER_FAVORITES,
        FOLDER_BOARD
    )

    private const val CACHE_HEADER = "TRM_AUTO_CACHE_V6"

    data class AutoNodeSpec(
        val mediaId: String,
        val title: String,
        val subtitle: String = "",
        val imageUrl: String? = null,
        val isBrowsable: Boolean,
        val isPlayable: Boolean,
        val mediaType: Int = MediaMetadata.MEDIA_TYPE_MUSIC,
        val styleHint: Int = STYLE_DEFAULT,
        val groupTitle: String = "",
        val completionStatus: Int = COMPLETION_NONE,
        val completionFraction: Double = -1.0,
        val childrenBrowsableStyle: Int = STYLE_DEFAULT,
        val childrenPlayableStyle: Int = STYLE_DEFAULT
    )

    data class CachedAutoFolder(
        val savedAtEpochMs: Long,
        val items: List<AutoNodeSpec>
    )

    fun encodeTuple(vararg parts: String): String {
        val enc = Base64.getUrlEncoder().withoutPadding()
        return parts.joinToString(".") { p ->
            enc.encodeToString(p.toByteArray(StandardCharsets.UTF_8))
        }
    }

    fun decodeTuple(encoded: String, expectedMinParts: Int): List<String>? {
        if (encoded.isEmpty()) return null
        val dec = Base64.getUrlDecoder()
        val rawParts = encoded.split('.')
        if (rawParts.size < expectedMinParts) return null
        val out = ArrayList<String>(rawParts.size)
        for (part in rawParts) {
            val text = runCatching {
                String(dec.decode(part), StandardCharsets.UTF_8)
            }.getOrNull() ?: return null
            out.add(text)
        }
        return out
    }

    fun formatRemaining(
        posSec: Int,
        durationSec: Int,
        strings: AutoMenuStrings = AutoMenuStrings.DEFAULT_EN
    ): String = strings.formatRemaining(posSec, durationSec)

    /** Uten Storytel på serveren tar NRK Radio plassen i fanelista. */
    fun buildRootFolderSpecs(
        hasStorytel: Boolean,
        hasListenLater: Boolean = true,
        hasTidal: Boolean = true,
        strings: AutoMenuStrings = AutoMenuStrings.DEFAULT_EN
    ): List<AutoNodeSpec> {
        val parts = mutableListOf("NRK")
        if (hasStorytel) parts.add("Storytel")
        parts.add("Pocket Casts")
        if (!hasStorytel) parts.add(strings.library)
        if (hasListenLater) parts.add("Listen Later")
        if (hasTidal) parts.add("TIDAL")
        return listOf(
        AutoNodeSpec(
            mediaId = FOLDER_HOME_TILES,
            title = strings.tabTiles,
            subtitle = parts.joinToString(", "),
            imageUrl = "android.resource://no.trm.mobil/drawable/ic_auto_tab_tiles",
            isBrowsable = true,
            isPlayable = false,
            mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_MIXED,
            styleHint = STYLE_GRID,
            childrenBrowsableStyle = STYLE_GRID,
            childrenPlayableStyle = STYLE_GRID
        ),
        if (hasStorytel) {
            AutoNodeSpec(
                mediaId = FOLDER_STORYTEL,
                title = "Storytel",
                subtitle = strings.tabStorytelSub,
                imageUrl = "android.resource://no.trm.mobil/drawable/ic_auto_tab_storytel",
                isBrowsable = true,
                isPlayable = false,
                mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_AUDIO_BOOKS,
                styleHint = STYLE_LIST,
                childrenBrowsableStyle = STYLE_LIST,
                childrenPlayableStyle = STYLE_LIST
            )
        } else {
            AutoNodeSpec(
                mediaId = FOLDER_NRK,
                title = "NRK Radio",
                subtitle = strings.tabNrkSub,
                imageUrl = "android.resource://no.trm.mobil/drawable/ic_auto_tab_mic",
                isBrowsable = true,
                isPlayable = false,
                mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_RADIO_STATIONS,
                styleHint = STYLE_GRID,
                childrenBrowsableStyle = STYLE_GRID,
                childrenPlayableStyle = STYLE_GRID
            )
        },
        AutoNodeSpec(
            mediaId = FOLDER_POCKET,
            title = "Pocket Casts",
            subtitle = strings.upNextPocket,
            imageUrl = "android.resource://no.trm.mobil/drawable/ic_auto_tab_pocket",
            isBrowsable = true,
            isPlayable = false,
            mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_PODCASTS,
            styleHint = STYLE_LIST,
            childrenBrowsableStyle = STYLE_LIST,
            childrenPlayableStyle = STYLE_LIST
        ),
        AutoNodeSpec(
            mediaId = FOLDER_SVC_RADIOPARADISE,
            title = "Radio Paradise",
            subtitle = strings.tabRpSub,
            imageUrl = "android.resource://no.trm.mobil/drawable/ic_auto_tab_radio",
            isBrowsable = true,
            isPlayable = false,
            mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_RADIO_STATIONS,
            styleHint = STYLE_LIST,
            childrenBrowsableStyle = STYLE_LIST,
            childrenPlayableStyle = STYLE_LIST
        )
    )
    }

    private fun homeTile(
        mediaId: String,
        title: String,
        subtitle: String,
        imageUrl: String,
        mediaType: Int,
        childrenBrowsableStyle: Int = STYLE_LIST,
        childrenPlayableStyle: Int = STYLE_LIST
    ) = AutoNodeSpec(
        mediaId = mediaId,
        title = title,
        subtitle = subtitle,
        imageUrl = imageUrl,
        isBrowsable = true,
        isPlayable = false,
        mediaType = mediaType,
        styleHint = STYLE_GRID,
        childrenBrowsableStyle = childrenBrowsableStyle,
        childrenPlayableStyle = childrenPlayableStyle
    )

    /** 3×3 fliser i fast rekkefølge. Tilpasses dynamisk når Storytel, Listen Later eller TIDAL mangler på serveren. */
    fun buildHomeTileSpecs(
        persisted: PersistedPhonePlayback? = null,
        hasStorytel: Boolean,
        hasListenLater: Boolean = true,
        hasTidal: Boolean = true,
        strings: AutoMenuStrings = AutoMenuStrings.DEFAULT_EN
    ): List<AutoNodeSpec> {
        val histSub = persisted?.let { strings.formatTileHistoryLast(it.title) } ?: strings.tileHistorySub
        return listOf(
            homeTile(FOLDER_NRK_LIVE, "NRK", strings.liveChannels, "local://tile/nrk",
                MediaMetadata.MEDIA_TYPE_FOLDER_RADIO_STATIONS, STYLE_GRID, STYLE_GRID),
            if (hasStorytel) {
                homeTile(FOLDER_STORYTEL, "Storytel", strings.tileStorytelSub, "local://tile/storytel",
                    MediaMetadata.MEDIA_TYPE_FOLDER_AUDIO_BOOKS)
            } else {
                homeTile(FOLDER_LIBRARY, strings.library, strings.tileLibrarySub, "local://tile/library",
                    MediaMetadata.MEDIA_TYPE_FOLDER_ALBUMS, STYLE_GRID, STYLE_GRID)
            },
            homeTile(FOLDER_POCKET_SUBS, "Pocket Casts", strings.subscriptions, "local://tile/pocket",
                MediaMetadata.MEDIA_TYPE_FOLDER_PODCASTS, STYLE_GRID, STYLE_LIST),
            homeTile(FOLDER_NRK_PODS, strings.nrkPodcasts, strings.tileNrkPodsSub, "local://tile/nrkpod",
                MediaMetadata.MEDIA_TYPE_FOLDER_PODCASTS, STYLE_GRID, STYLE_GRID),
            if (hasStorytel) {
                homeTile(FOLDER_ST_NEXT, strings.tileStorytelNext, strings.notStarted, "local://tile/storytel_next",
                    MediaMetadata.MEDIA_TYPE_FOLDER_AUDIO_BOOKS)
            } else {
                homeTile(FOLDER_LOCAL_LIBRARY, strings.localMusic, strings.tileLocalMusicSub, "local://tile/local_library",
                    MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
            },
            homeTile(FOLDER_POCKET, strings.tilePocketNext, strings.upNextPocket, "local://tile/pocket_next",
                MediaMetadata.MEDIA_TYPE_FOLDER_PODCASTS),
            if (hasListenLater) {
                homeTile(FOLDER_ROON_LISTEN_LATER, "Listen Later", "Roon · TIDAL",
                    "local://tile/listen_later",
                    MediaMetadata.MEDIA_TYPE_FOLDER_ALBUMS, STYLE_GRID, STYLE_GRID)
            } else {
                homeTile(FOLDER_FAVORITES, strings.favourites, strings.tileFavouritesSub, "local://tile/library",
                    MediaMetadata.MEDIA_TYPE_FOLDER_MIXED, STYLE_GRID, STYLE_LIST)
            },
            if (hasTidal) {
                homeTile(FOLDER_TIDAL_LATEST, strings.tidalLibrary, strings.formatLatestAlbumsCount(TIDAL_LATEST_COUNT), "local://tile/tidal",
                    MediaMetadata.MEDIA_TYPE_FOLDER_ALBUMS, STYLE_GRID, STYLE_GRID)
            } else {
                homeTile(FOLDER_RECENT_ALBUMS, strings.latestAlbums, strings.recentlyAddedLibrary, "local://tile/library",
                    MediaMetadata.MEDIA_TYPE_FOLDER_ALBUMS, STYLE_GRID, STYLE_GRID)
            },
            homeTile(FOLDER_HISTORY, strings.recentlyPlayed, histSub, "local://tile/history",
                MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
        )
    }

    fun buildBoardNodes(
        tiles: List<BoardTile>,
        orderedKeys: List<String>,
        archivedKeys: Set<String>,
        @Suppress("UNUSED_PARAMETER") strings: AutoMenuStrings = AutoMenuStrings.DEFAULT_EN
    ): List<AutoNodeSpec> {
        val visible = tiles.filter { tile ->
            val key = tile.stableKey()
            val kLow = tile.kind.trim().lowercase()
            key !in archivedKeys &&
                kLow != "app" &&
                kLow != "lms_app" &&
                !LyrionFormatters.isTouchOnlyUnsupportedTile(tile.kind, tile.ref, tile.name) &&
                !LyrionFormatters.isProtectedAlarmMedia(title = tile.name, album = tile.sub, url = tile.url)
        }
        val orderIdx = orderedKeys.withIndex().associate { it.value to it.index }
        val sorted = visible.sortedWith(compareBy { orderIdx[it.stableKey()] ?: Int.MAX_VALUE })
        return sorted.map { tile ->
            val encoded = encodeTuple(tile.kind, tile.ref, tile.acc, tile.url, tile.name, tile.sub)
            val mType = when (tile.kind) {
                "nrk_live" -> MediaMetadata.MEDIA_TYPE_RADIO_STATION
                "resume_st", "st_book" -> MediaMetadata.MEDIA_TYPE_AUDIO_BOOK
                "resume_pc", "nrk_pod" -> MediaMetadata.MEDIA_TYPE_PODCAST_EPISODE
                else -> MediaMetadata.MEDIA_TYPE_MUSIC
            }
            val tileImage = when (tile.kind) {
                "nrk_live" -> "local://tile/${AutoTileArtworkGenerator.slugForNrkChannel(tile.ref)}"
                "resume_st" -> tile.imagePath ?: "local://tile/storytel"
                "resume_pc" -> tile.imagePath ?: "local://tile/pocket"
                else -> tile.imagePath
            }
            AutoNodeSpec(
                mediaId = "$PLAY_TILE$encoded",
                title = tile.name,
                subtitle = tile.sub,
                imageUrl = tileImage,
                isBrowsable = false,
                isPlayable = true,
                mediaType = mType,
                styleHint = STYLE_GRID
            )
        }
    }

    /** P1 Riks («p1») og P1-regionene («p1_…»). P1+ («p1pluss») er en egen kanal. */
    private fun isP1Region(id: String): Boolean {
        val c = id.trim().lowercase()
        return c == "p1" || c.startsWith("p1_")
    }

    /**
     * Bare én P1 i bilen: P1 fra favorittene/brettet, ellers P1 Riks, ellers første region.
     * Returnerer P1-kanalen som beholdes.
     */
    fun chooseSingleP1Region(favoriteIds: List<String>, channelIds: List<String>): String? {
        val fav = favoriteIds.map { it.trim().lowercase() }.firstOrNull { isP1Region(it) }
        if (fav != null) return fav
        val all = (favoriteIds + channelIds).map { it.trim().lowercase() }
        return all.firstOrNull { it == "p1" }
            ?: all.firstOrNull { isP1Region(it) }
    }

    /** The live channels that [buildNrkRootNodes] shows: favourites and channels, with a single P1. */
    fun shownNrkLiveChannelIds(tiles: List<BoardTile>, channels: List<NrkChannel>): List<String> {
        val favIds = tiles.filter { it.kind == "nrk_live" && it.ref.isNotBlank() }.map { it.ref }
        val keepP1 = chooseSingleP1Region(favIds, channels.map { it.id })
        return (favIds + channels.map { it.id })
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() && (!isP1Region(it) || it == keepP1) }
            .distinct()
    }

    fun buildNrkRootNodes(
        favorites: List<BoardTile>,
        boardTiles: List<BoardTile>,
        channels: List<NrkChannel>,
        categoryPages: List<NrkCategoryPage> = emptyList(),
        strings: AutoMenuStrings = AutoMenuStrings.DEFAULT_EN
    ): List<AutoNodeSpec> {
        val out = mutableListOf<AutoNodeSpec>()
        val seenFavs = mutableSetOf<String>()
        val seenLiveIds = mutableSetOf<String>()

        // 1. Direktekanaler som tydelig 3-kolonners flis-rutenett
        val liveFavs = (favorites + boardTiles).filter { it.kind == "nrk_live" && it.ref.isNotBlank() }
        val keepP1 = chooseSingleP1Region(liveFavs.map { it.ref }, channels.map { it.id })
        val channelsById = channels.associateBy { it.id.trim().lowercase() }
        fun formatNrkChannelSubtitle(ch: NrkChannel?): String {
            val prog = ch?.currentProgram?.trim().orEmpty()
            val range = ch?.currentTimeRange?.trim().orEmpty()
            return when {
                prog.isNotEmpty() && range.isNotEmpty() -> "$prog · $range"
                prog.isNotEmpty() -> prog
                !ch?.tag.isNullOrBlank() -> ch!!.tag
                else -> strings.nrkLive
            }
        }
        for (fav in liveFavs) {
            val cleanId = fav.ref.trim().lowercase()
            if (isP1Region(cleanId) && cleanId != keepP1) continue
            if (!seenLiveIds.add(cleanId)) continue
            out.add(
                AutoNodeSpec(
                    mediaId = "$PLAY_NRK_LIVE${fav.ref}",
                    title = fav.name,
                    subtitle = formatNrkChannelSubtitle(channelsById[cleanId]),
                    imageUrl = "local://tile/${AutoTileArtworkGenerator.slugForNrkChannel(fav.ref)}",
                    isBrowsable = false,
                    isPlayable = true,
                    mediaType = MediaMetadata.MEDIA_TYPE_RADIO_STATION,
                    styleHint = STYLE_GRID,
                    groupTitle = strings.liveChannels
                )
            )
        }
        for (ch in channels) {
            if (ch.id.isBlank()) continue
            val cleanId = ch.id.trim().lowercase()
            if (isP1Region(cleanId) && cleanId != keepP1) continue
            if (!seenLiveIds.add(cleanId)) continue
            out.add(
                AutoNodeSpec(
                    mediaId = "$PLAY_NRK_LIVE${ch.id}",
                    title = ch.name,
                    subtitle = formatNrkChannelSubtitle(ch),
                    imageUrl = "local://tile/${AutoTileArtworkGenerator.slugForNrkChannel(ch.id)}",
                    isBrowsable = false,
                    isPlayable = true,
                    mediaType = MediaMetadata.MEDIA_TYPE_RADIO_STATION,
                    styleHint = STYLE_GRID,
                    groupTitle = strings.liveChannels
                )
            )
        }

        // 2. Favorittpodkaster og NRK-serier som omslagsrutenett
        val nrkSeriesTiles = (favorites + boardTiles).filter {
            (it.kind == "nrk_pod" || it.kind == "nrk_series") && it.ref.isNotBlank()
        }
        for (fav in nrkSeriesTiles) {
            val key = "${fav.kind}:${fav.ref}"
            if (!seenFavs.add(key)) continue
            out.add(
                AutoNodeSpec(
                    mediaId = "$PREFIX_NRK_SERIES${fav.ref}",
                    title = fav.name,
                    subtitle = strings.nrkPodcasts,
                    imageUrl = fav.imagePath ?: "local://tile/nrk",
                    isBrowsable = true,
                    isPlayable = false,
                    mediaType = MediaMetadata.MEDIA_TYPE_PODCAST,
                    styleHint = STYLE_GRID,
                    groupTitle = strings.groupFavouritesAndSeries
                )
            )
        }

        // 3. Kategorisider fra NRK Radio
        for (cat in categoryPages) {
            if (cat.id.isBlank()) continue
            out.add(
                AutoNodeSpec(
                    mediaId = "$PREFIX_NRK_PAGE${encodeTuple(cat.id, cat.title)}",
                    title = cat.title,
                    subtitle = strings.exploreNrk,
                    imageUrl = cat.imagePath ?: "local://tile/nrk",
                    isBrowsable = true,
                    isPlayable = false,
                    mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_PODCASTS,
                    styleHint = STYLE_GRID,
                    groupTitle = strings.groupExploreCategories
                )
            )
        }
        return out
    }

    /** Storytel Neste: bøker i bokhylla som ikke er startet. */
    fun buildStorytelNextNodes(
        books: List<StorytelBook>,
        strings: AutoMenuStrings = AutoMenuStrings.DEFAULT_EN
    ): List<AutoNodeSpec> =
        books.filter { it.id.isNotBlank() && it.posSec <= 0 }.map { b ->
            AutoNodeSpec(
                mediaId = "$PLAY_ST_BOOK${b.id}",
                title = b.title,
                subtitle = listOf(
                    b.author,
                    if (b.durationSec > 0) strings.formatRemaining(0, b.durationSec) else ""
                ).filter { it.isNotBlank() }.joinToString(" · "),
                imageUrl = b.imagePath ?: "local://tile/storytel",
                isBrowsable = false,
                isPlayable = true,
                mediaType = MediaMetadata.MEDIA_TYPE_AUDIO_BOOK,
                styleHint = STYLE_LIST,
                completionStatus = COMPLETION_UNPLAYED
            )
        }

    fun buildStorytelNodes(
        books: List<StorytelBook>,
        strings: AutoMenuStrings = AutoMenuStrings.DEFAULT_EN
    ): List<AutoNodeSpec> {
        val out = mutableListOf<AutoNodeSpec>()
        for (b in books.take(10)) {
            if (b.id.isBlank()) continue
            val rem = if (b.posSec > 0 && b.durationSec > 0) {
                strings.formatRemaining(b.posSec, b.durationSec)
            } else {
                ""
            }
            val frac = if (b.durationSec > 0 && b.posSec > 0) {
                (b.posSec.toDouble() / b.durationSec.toDouble()).coerceIn(0.0, 1.0)
            } else {
                -1.0
            }
            val sub = listOf(b.author, rem).filter { it.isNotBlank() }.joinToString(" · ")
            out.add(
                AutoNodeSpec(
                    mediaId = "$PLAY_ST_BOOK${b.id}",
                    title = b.title,
                    subtitle = sub,
                    imageUrl = b.imagePath ?: "local://tile/storytel",
                    isBrowsable = false,
                    isPlayable = true,
                    mediaType = MediaMetadata.MEDIA_TYPE_AUDIO_BOOK,
                    styleHint = STYLE_LIST,
                    groupTitle = strings.groupLast10Books,
                    completionStatus = when {
                        frac >= 0.98 -> COMPLETION_FINISHED
                        frac > 0.0 -> COMPLETION_PARTIAL
                        b.durationSec > 0 -> COMPLETION_UNPLAYED
                        else -> COMPLETION_NONE
                    },
                    completionFraction = frac
                )
            )
        }
        out.add(
            AutoNodeSpec(
                mediaId = FOLDER_ST_FOR_YOU_ADULT,
                title = strings.stForYouAdult,
                subtitle = strings.stForYouAdultSub,
                imageUrl = "local://tile/storytel",
                isBrowsable = true,
                isPlayable = false,
                mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_AUDIO_BOOKS,
                styleHint = STYLE_LIST,
                groupTitle = strings.forYou,
                childrenBrowsableStyle = STYLE_LIST,
                childrenPlayableStyle = STYLE_LIST
            )
        )
        out.add(
            AutoNodeSpec(
                mediaId = FOLDER_ST_FOR_YOU_YOUTH,
                title = strings.stForYouYouth,
                subtitle = strings.stForYouYouthSub,
                imageUrl = "local://tile/storytel",
                isBrowsable = true,
                isPlayable = false,
                mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_AUDIO_BOOKS,
                styleHint = STYLE_LIST,
                groupTitle = strings.forYou,
                childrenBrowsableStyle = STYLE_LIST,
                childrenPlayableStyle = STYLE_LIST
            )
        )
        out.add(
            AutoNodeSpec(
                mediaId = FOLDER_ST_FOR_YOU_KIDS,
                title = strings.stForYouKids,
                subtitle = strings.stForYouKidsSub,
                imageUrl = "local://tile/storytel",
                isBrowsable = true,
                isPlayable = false,
                mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_AUDIO_BOOKS,
                styleHint = STYLE_LIST,
                groupTitle = strings.forYou,
                childrenBrowsableStyle = STYLE_LIST,
                childrenPlayableStyle = STYLE_LIST
            )
        )
        return out
    }

    fun buildPocketRootNodes(
        newEpisodes: List<PocketEpisode>,
        subs: List<PocketSubscription>,
        inProgressEpisodes: List<PocketEpisode> = emptyList(),
        upNextEpisodes: List<PocketEpisode> = emptyList(),
        strings: AutoMenuStrings = AutoMenuStrings.DEFAULT_EN
    ): List<AutoNodeSpec> {
        val out = mutableListOf<AutoNodeSpec>()
        val seenEpIds = mutableSetOf<String>()

        if (upNextEpisodes.isNotEmpty()) {
            for (ep in upNextEpisodes.take(30)) {
                if (ep.url.isBlank() && ep.uuid.isBlank()) continue
                val epKey = ep.uuid.ifBlank { ep.url }
                if (!seenEpIds.add(epKey)) continue
                out.add(buildPocketEpisodeSpec(ep, groupTitle = strings.upNextPocket, strings = strings))
            }
            for (ep in inProgressEpisodes.take(10)) {
                if (ep.url.isBlank() && ep.uuid.isBlank()) continue
                val epKey = ep.uuid.ifBlank { ep.url }
                if (!seenEpIds.add(epKey)) continue
                out.add(buildPocketEpisodeSpec(ep, groupTitle = strings.inProgress, strings = strings))
            }
        } else {
            for (ep in inProgressEpisodes.take(10)) {
                if (ep.url.isBlank() && ep.uuid.isBlank()) continue
                val epKey = ep.uuid.ifBlank { ep.url }
                if (!seenEpIds.add(epKey)) continue
                out.add(buildPocketEpisodeSpec(ep, groupTitle = strings.inProgress, strings = strings))
            }
            for (ep in newEpisodes.take(15)) {
                if (ep.url.isBlank() && ep.uuid.isBlank()) continue
                val epKey = ep.uuid.ifBlank { ep.url }
                if (!seenEpIds.add(epKey)) continue
                out.add(buildPocketEpisodeSpec(ep, groupTitle = strings.newEpisodes, strings = strings))
            }
        }

        out.add(
            AutoNodeSpec(
                mediaId = FOLDER_POCKET_SUBS,
                title = strings.subscriptions,
                subtitle = strings.allYourPodcasts,
                imageUrl = "local://tile/pocket",
                isBrowsable = true,
                isPlayable = false,
                mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_PODCASTS,
                styleHint = STYLE_LIST,
                groupTitle = strings.explore,
                childrenBrowsableStyle = STYLE_GRID,
                childrenPlayableStyle = STYLE_LIST
            )
        )
        return out
    }

    fun buildPocketSubscriptionNodes(
        subs: List<PocketSubscription>,
        strings: AutoMenuStrings = AutoMenuStrings.DEFAULT_EN
    ): List<AutoNodeSpec> {
        val out = mutableListOf<AutoNodeSpec>()
        for (sub in subs) {
            if (sub.uuid.isBlank()) continue
            val encoded = encodeTuple(sub.uuid, sub.title)
            out.add(
                AutoNodeSpec(
                    mediaId = "$PREFIX_PC_SUB$encoded",
                    title = sub.title,
                    subtitle = sub.author.ifBlank { strings.subscription },
                    imageUrl = sub.imagePath ?: "local://tile/pocket",
                    isBrowsable = true,
                    isPlayable = false,
                    mediaType = MediaMetadata.MEDIA_TYPE_PODCAST,
                    styleHint = STYLE_GRID,
                    groupTitle = strings.subscriptions
                )
            )
        }
        return out
    }

    fun buildPocketEpisodeSpec(
        ep: PocketEpisode,
        groupTitle: String = "",
        strings: AutoMenuStrings = AutoMenuStrings.DEFAULT_EN
    ): AutoNodeSpec {
        val encoded = encodeTuple(
            ep.uuid,
            ep.podcastUuid,
            ep.title,
            ep.podcastTitle,
            ep.url,
            ep.durationSec.toString(),
            ep.posSec.toString()
        )
        val frac = if (ep.durationSec > 0 && ep.posSec > 0) {
            (ep.posSec.toDouble() / ep.durationSec.toDouble()).coerceIn(0.0, 1.0)
        } else {
            -1.0
        }
        val rem = if (ep.posSec > 0 && ep.durationSec > 0) {
            strings.formatRemaining(ep.posSec, ep.durationSec)
        } else {
            ""
        }
        val sub = listOf(ep.podcastTitle, rem).filter { it.isNotBlank() }.joinToString(" · ")
        return AutoNodeSpec(
            mediaId = "$PLAY_PC_EP$encoded",
            title = ep.title,
            subtitle = sub,
            imageUrl = ep.imagePath ?: "local://tile/pocket",
            isBrowsable = false,
            isPlayable = true,
            mediaType = MediaMetadata.MEDIA_TYPE_PODCAST_EPISODE,
            styleHint = STYLE_LIST,
            groupTitle = groupTitle,
            completionStatus = when {
                frac >= 0.98 -> COMPLETION_FINISHED
                frac > 0.0 -> COMPLETION_PARTIAL
                ep.status == 3 -> COMPLETION_FINISHED
                ep.status == 1 || ep.durationSec > 0 -> COMPLETION_UNPLAYED
                else -> COMPLETION_NONE
            },
            completionFraction = frac
        )
    }

    fun buildStreamingServiceNodes(
        serviceTitle: String,
        cmd: String?,
        items: List<BrowserItem>,
        recentAlbums: List<AlbumSummary>,
        fallbackIconUrl: String,
        favorites: List<BrowserItem> = emptyList(),
        strings: AutoMenuStrings = AutoMenuStrings.DEFAULT_EN
    ): List<AutoNodeSpec> {
        val out = mutableListOf<AutoNodeSpec>()
        if (serviceTitle.equals("TIDAL", ignoreCase = true)) {
            out.add(
                AutoNodeSpec(
                    mediaId = FOLDER_LOCAL_LIBRARY,
                    title = strings.localLibrary,
                    subtitle = strings.localLibrarySub,
                    imageUrl = recentAlbums.firstOrNull { !it.isOnlineStream }?.imagePath
                        ?: recentAlbums.firstOrNull()?.imagePath
                        ?: fallbackIconUrl,
                    isBrowsable = true,
                    isPlayable = false,
                    mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_MIXED,
                    styleHint = STYLE_GRID,
                    groupTitle = strings.localLibrary,
                    childrenBrowsableStyle = STYLE_GRID,
                    childrenPlayableStyle = STYLE_GRID
                )
            )
        }
        if (!cmd.isNullOrBlank()) {
            for (bi in items.take(36)) {
                if (bi.id.isBlank()) continue
                val playableOnly = bi.isAudio && !bi.hasItems
                out.add(
                    AutoNodeSpec(
                        mediaId = if (playableOnly) {
                            "$PLAY_XML${encodeTuple(cmd, bi.id)}"
                        } else {
                            "$PREFIX_XML_FOLDER${encodeTuple(cmd, bi.id)}"
                        },
                        title = bi.name,
                        subtitle = bi.subtitle.ifBlank { serviceTitle },
                        imageUrl = bi.imagePath ?: fallbackIconUrl,
                        isBrowsable = !playableOnly,
                        isPlayable = playableOnly,
                        mediaType = if (playableOnly) MediaMetadata.MEDIA_TYPE_MUSIC else MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS,
                        styleHint = if (playableOnly) STYLE_LIST else STYLE_GRID,
                        groupTitle = serviceTitle
                    )
                )
            }
        }
        if (recentAlbums.isNotEmpty()) {
            out.add(
                AutoNodeSpec(
                    mediaId = FOLDER_RECENT_ALBUMS,
                    title = strings.recentlyAddedLibrary,
                    subtitle = strings.localHifiAlbums,
                    imageUrl = recentAlbums.firstOrNull()?.imagePath ?: fallbackIconUrl,
                    isBrowsable = true,
                    isPlayable = false,
                    mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_ALBUMS,
                    styleHint = STYLE_GRID,
                    groupTitle = strings.localLibrary
                )
            )
            for (alb in recentAlbums.take(6)) {
                out.add(
                    AutoNodeSpec(
                        mediaId = "$PLAY_ALBUM${alb.id}",
                        title = alb.title,
                        subtitle = alb.artist,
                        imageUrl = alb.imagePath ?: fallbackIconUrl,
                        isBrowsable = false,
                        isPlayable = true,
                        mediaType = MediaMetadata.MEDIA_TYPE_ALBUM,
                        styleHint = STYLE_GRID,
                        groupTitle = strings.localLibrary
                    )
                )
            }
        }
        for (fav in favorites.take(12)) {
            if (fav.id.isBlank()) continue
            val playableOnly = fav.isAudio && !fav.hasItems
            out.add(
                AutoNodeSpec(
                    mediaId = if (playableOnly) {
                        "$PLAY_XML${encodeTuple("favorites", fav.id)}"
                    } else {
                        "$PREFIX_XML_FOLDER${encodeTuple("favorites", fav.id)}"
                    },
                    title = fav.name,
                    subtitle = fav.subtitle.ifBlank { strings.lyrionFavouriteSpace },
                    imageUrl = fav.imagePath ?: fallbackIconUrl,
                    isBrowsable = !playableOnly,
                    isPlayable = playableOnly,
                    mediaType = if (playableOnly) MediaMetadata.MEDIA_TYPE_MUSIC else MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS,
                    styleHint = STYLE_GRID,
                    groupTitle = strings.favourites
                )
            )
        }
        return out
    }

    fun buildHistoryNodes(
        persisted: PersistedPhonePlayback?,
        history: List<ListeningHistoryEntry>,
        fallbackAlbums: List<AlbumSummary> = emptyList(),
        strings: AutoMenuStrings = AutoMenuStrings.DEFAULT_EN
    ): List<AutoNodeSpec> {
        val out = mutableListOf<AutoNodeSpec>()
        if (persisted != null) {
            val tag = PhonePlaybackStateCodec.deriveServiceTag(persisted.toSeededNowPlayingState())
            val timeBadge = if (!persisted.isLive && persisted.posSec > 3) {
                LyrionFormatters.formatHms(persisted.posSec)
            } else if (persisted.isLive) {
                strings.live
            } else {
                ""
            }
            val sub = listOf(tag, persisted.artist, timeBadge)
                .filter { it.isNotBlank() }
                .distinct()
                .joinToString(" · ")
            val frac = if (!persisted.isLive && persisted.durationSec > 0 && persisted.posSec > 0) {
                (persisted.posSec.toDouble() / persisted.durationSec.toDouble()).coerceIn(0.0, 1.0)
            } else {
                -1.0
            }
            out.add(
                AutoNodeSpec(
                    mediaId = PLAY_RESUME_LAST,
                    title = persisted.title,
                    subtitle = sub.ifBlank { strings.resumePlayback },
                    imageUrl = persisted.artworkUrl ?: "local://tile/history",
                    isBrowsable = false,
                    isPlayable = true,
                    mediaType = MediaMetadata.MEDIA_TYPE_MUSIC,
                    styleHint = STYLE_LIST,
                    groupTitle = strings.groupPickUp,
                    completionStatus = if (frac > 0.0) COMPLETION_PARTIAL else COMPLETION_NONE,
                    completionFraction = frac
                )
            )
        }

        val lastKey = persisted?.trackKey
        for (h in history) {
            if (persisted != null && h.entryKey == lastKey) continue
            val frac = if (h.durationSec > 0 && h.posSec > 0) {
                (h.posSec.toDouble() / h.durationSec.toDouble()).coerceIn(0.0, 1.0)
            } else {
                -1.0
            }
            val posText = if (h.posSec > 3) LyrionFormatters.formatHms(h.posSec) else ""
            val sub = listOf(h.subtitle, posText)
                .filter { it.isNotBlank() }
                .joinToString(" · ")
            out.add(
                AutoNodeSpec(
                    mediaId = h.mediaId,
                    title = h.title,
                    subtitle = sub,
                    imageUrl = h.imageUrl ?: "local://tile/history",
                    isBrowsable = false,
                    isPlayable = true,
                    mediaType = h.mediaType,
                    styleHint = STYLE_LIST,
                    groupTitle = strings.groupRecentlyPlayedPhone,
                    completionStatus = if (frac > 0.0) COMPLETION_PARTIAL else COMPLETION_NONE,
                    completionFraction = frac
                )
            )
        }

        if (out.size < 3 && fallbackAlbums.isNotEmpty()) {
            for (alb in fallbackAlbums.take(8)) {
                out.add(
                    AutoNodeSpec(
                        mediaId = "$PLAY_ALBUM${alb.id}",
                        title = alb.title,
                        subtitle = alb.artist,
                        imageUrl = alb.imagePath,
                        isBrowsable = false,
                        isPlayable = true,
                        mediaType = MediaMetadata.MEDIA_TYPE_ALBUM,
                        styleHint = STYLE_GRID,
                        groupTitle = strings.recentlyAddedLibrary
                    )
                )
            }
        }
        return out
    }

    fun buildFavoritesAndMusicNodes(
        favorites: List<BrowserItem>,
        musicApps: List<LyrionAppEntry>,
        strings: AutoMenuStrings = AutoMenuStrings.DEFAULT_EN
    ): List<AutoNodeSpec> {
        val out = mutableListOf<AutoNodeSpec>()
        out.add(
            AutoNodeSpec(
                mediaId = FOLDER_LOCAL_LIBRARY,
                title = strings.localLibrary,
                subtitle = strings.localLibrarySub,
                imageUrl = "local://tile/library",
                isBrowsable = true,
                isPlayable = false,
                mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_MIXED,
                styleHint = STYLE_GRID
            )
        )
        val prioritizedApps = LyrionFormatters.prioritizeTidalOverSpotify(musicApps) { "${it.cmd} ${it.name}" }
        for (app in prioritizedApps) {
            if (app.cmd.isBlank()) continue
            val isYtMusic = app.cmd.contains("youtubemusic", ignoreCase = true) ||
                app.cmd.contains("ytmusic", ignoreCase = true) ||
                app.name.contains("youtube music", ignoreCase = true)
            val appMediaId = if (isYtMusic) {
                FOLDER_SVC_YTMUSIC
            } else {
                "$PREFIX_XML_FOLDER${encodeTuple(app.cmd, "")}"
            }
            out.add(
                AutoNodeSpec(
                    mediaId = appMediaId,
                    title = app.name,
                    subtitle = strings.streamingService,
                    imageUrl = app.iconPath,
                    isBrowsable = true,
                    isPlayable = false,
                    mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_MIXED,
                    styleHint = STYLE_GRID
                )
            )
        }

        out.add(
            AutoNodeSpec(
                mediaId = FOLDER_RECENT_ALBUMS,
                title = strings.recentlyAddedLibrary,
                subtitle = strings.localAlbums,
                imageUrl = "local://tile/library",
                isBrowsable = true,
                isPlayable = false,
                mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_ALBUMS,
                styleHint = STYLE_GRID
            )
        )

        for (fav in favorites) {
            if (fav.id.isBlank()) continue
            if (LyrionFormatters.isProtectedAlarmMedia(title = fav.name, album = fav.subtitle, url = fav.url.orEmpty())) continue
            if (fav.isAudio && !fav.hasItems) {
                out.add(
                    AutoNodeSpec(
                        mediaId = "$PLAY_XML${encodeTuple("favorites", fav.id)}",
                        title = fav.name,
                        subtitle = fav.subtitle.ifBlank { strings.favourite },
                        imageUrl = fav.imagePath,
                        isBrowsable = false,
                        isPlayable = true,
                        mediaType = MediaMetadata.MEDIA_TYPE_MUSIC,
                        styleHint = STYLE_LIST
                    )
                )
            } else if (fav.hasItems) {
                out.add(
                    AutoNodeSpec(
                        mediaId = "$PREFIX_XML_FOLDER${encodeTuple("favorites", fav.id)}",
                        title = fav.name,
                        subtitle = fav.subtitle.ifBlank { strings.folder },
                        imageUrl = fav.imagePath,
                        isBrowsable = true,
                        isPlayable = false,
                        mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS,
                        styleHint = STYLE_GRID
                    )
                )
            }
        }
        return out
    }

    fun buildRadioParadiseNodes(
        pluginCmd: String? = null,
        pluginItems: List<BrowserItem> = emptyList(),
        fallbackIconUrl: String = "local://tile/radioparadise",
        strings: AutoMenuStrings = AutoMenuStrings.DEFAULT_EN
    ): List<AutoNodeSpec> {
        val out = mutableListOf<AutoNodeSpec>()
        val groupLabel = strings.rpGroup
        val interactiveStations = listOf(
            Triple("Main Mix", strings.rpMainSub, "radioparadise://4.flac"),
            Triple("Mellow Mix", strings.rpMellowSub, "radioparadise://4-1.flac"),
            Triple("Rock Mix (RockIt!)", strings.rpRockSub, "radioparadise://4-2.flac"),
            Triple("Global Mix", strings.rpGlobalSub, "radioparadise://4-3.flac"),
            Triple("Beyond", strings.rpBeyondSub, "radioparadise://4-5.flac"),
            Triple("Serenity", strings.rpSerenitySub, "radioparadise://4-42.flac"),
            Triple("Velvet", strings.rpVelvetSub, "radioparadise://4-9.flac"),
            Triple("ParaSoul", strings.rpParaSoulSub, "radioparadise://4-13.flac"),
            Triple("KFAT", strings.rpKfatSub, "radioparadise://4-945.flac"),
            Triple("Radio 2050", strings.rp2050Sub, "radioparadise://4-2050.flac")
        )
        val seenUrls = HashSet<String>()
        for ((title, sub, rpUrl) in interactiveStations) {
            seenUrls.add(rpUrl.lowercase())
            out.add(
                AutoNodeSpec(
                    mediaId = "$PLAY_DIRECT_URL${encodeTuple(rpUrl, "Radio Paradise - $title")}",
                    title = title,
                    subtitle = sub,
                    imageUrl = fallbackIconUrl,
                    isBrowsable = false,
                    isPlayable = true,
                    mediaType = MediaMetadata.MEDIA_TYPE_RADIO_STATION,
                    styleHint = STYLE_LIST,
                    groupTitle = groupLabel
                )
            )
        }
        for (bi in pluginItems.take(20)) {
            val u = bi.url?.trim().orEmpty()
            if (u.startsWith("radioparadise://", ignoreCase = true) && seenUrls.add(u.lowercase())) {
                out.add(
                    AutoNodeSpec(
                        mediaId = "$PLAY_DIRECT_URL${encodeTuple(u, bi.name)}",
                        title = bi.name,
                        subtitle = bi.subtitle.ifBlank { strings.rpFlacInteractive },
                        imageUrl = bi.imagePath ?: fallbackIconUrl,
                        isBrowsable = false,
                        isPlayable = true,
                        mediaType = MediaMetadata.MEDIA_TYPE_RADIO_STATION,
                        styleHint = STYLE_LIST,
                        groupTitle = groupLabel
                    )
                )
            }
        }
        return out
    }

    fun buildLibraryNodes(
        albums: List<AlbumSummary>,
        favorites: List<BrowserItem>,
        fallbackIconUrl: String = "local://tile/library",
        strings: AutoMenuStrings = AutoMenuStrings.DEFAULT_EN
    ): List<AutoNodeSpec> {
        val out = mutableListOf<AutoNodeSpec>()
        for (alb in albums.take(16)) {
            if (LyrionFormatters.isProtectedAlarmMedia(title = alb.title, artist = alb.artist)) continue
            out.add(
                AutoNodeSpec(
                    mediaId = "$PLAY_ALBUM${alb.id}",
                    title = alb.title,
                    subtitle = alb.artist,
                    imageUrl = alb.imagePath ?: fallbackIconUrl,
                    isBrowsable = false,
                    isPlayable = true,
                    mediaType = MediaMetadata.MEDIA_TYPE_ALBUM,
                    styleHint = STYLE_GRID,
                    groupTitle = strings.localHifiAlbums
                )
            )
        }
        if (albums.size > 16) {
            out.add(
                AutoNodeSpec(
                    mediaId = FOLDER_RECENT_ALBUMS,
                    title = strings.moreLocalAlbums,
                    subtitle = strings.showAllRecentlyAdded,
                    imageUrl = fallbackIconUrl,
                    isBrowsable = true,
                    isPlayable = false,
                    mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_ALBUMS,
                    styleHint = STYLE_LIST,
                    groupTitle = strings.localHifiAlbums
                )
            )
        }
        for (fav in favorites.take(20)) {
            if (fav.id.isBlank()) continue
            if (LyrionFormatters.isProtectedAlarmMedia(title = fav.name, album = fav.subtitle, url = fav.url.orEmpty())) continue
            val playableOnly = fav.isAudio && !fav.hasItems
            if (!playableOnly && !fav.hasItems) continue
            out.add(
                AutoNodeSpec(
                    mediaId = if (playableOnly) {
                        "$PLAY_XML${encodeTuple("favorites", fav.id)}"
                    } else {
                        "$PREFIX_XML_FOLDER${encodeTuple("favorites", fav.id)}"
                    },
                    title = fav.name,
                    subtitle = fav.subtitle.ifBlank { strings.lyrionFavourite },
                    imageUrl = fav.imagePath ?: fallbackIconUrl,
                    isBrowsable = !playableOnly,
                    isPlayable = playableOnly,
                    mediaType = if (playableOnly) MediaMetadata.MEDIA_TYPE_MUSIC else MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS,
                    styleHint = STYLE_LIST,
                    groupTitle = strings.favourites
                )
            )
        }
        return out
    }

    fun buildLocalLibraryRootNodes(
        recentLocalAlbums: List<AlbumSummary>,
        strings: AutoMenuStrings = AutoMenuStrings.DEFAULT_EN
    ): List<AutoNodeSpec> {
        val out = mutableListOf<AutoNodeSpec>()
        val coverHint = recentLocalAlbums.firstOrNull()?.imagePath ?: "local://tile/library"
        out.add(
            AutoNodeSpec(
                mediaId = FOLDER_LOCAL_RECENT,
                title = strings.recentlyAddedLocal,
                subtitle = strings.latestLocalHifiAlbums,
                imageUrl = coverHint,
                isBrowsable = true,
                isPlayable = false,
                mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_ALBUMS,
                styleHint = STYLE_GRID,
                groupTitle = strings.localLibrary,
                childrenBrowsableStyle = STYLE_LIST,
                childrenPlayableStyle = STYLE_GRID
            )
        )
        out.add(
            AutoNodeSpec(
                mediaId = FOLDER_LOCAL_ARTISTS_AZ,
                title = strings.artistsAz,
                subtitle = strings.albumArtistsByLetter,
                imageUrl = "local://tile/library",
                isBrowsable = true,
                isPlayable = false,
                mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_ARTISTS,
                styleHint = STYLE_GRID,
                groupTitle = strings.localLibrary,
                childrenBrowsableStyle = STYLE_GRID,
                childrenPlayableStyle = STYLE_LIST
            )
        )
        out.add(
            AutoNodeSpec(
                mediaId = FOLDER_LOCAL_ALBUMS_AZ,
                title = strings.albumsAz,
                subtitle = strings.localAlbumsByLetter,
                imageUrl = coverHint,
                isBrowsable = true,
                isPlayable = false,
                mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_ALBUMS,
                styleHint = STYLE_GRID,
                groupTitle = strings.localLibrary,
                childrenBrowsableStyle = STYLE_GRID,
                childrenPlayableStyle = STYLE_LIST
            )
        )
        for (alb in recentLocalAlbums.take(12)) {
            out.add(
                AutoNodeSpec(
                    mediaId = "$PLAY_ALBUM${alb.id}",
                    title = alb.title,
                    subtitle = listOfNotNull(
                        alb.artist.takeIf { it.isNotBlank() },
                        alb.year.takeIf { it > 0 }?.toString()
                    ).joinToString(" · "),
                    imageUrl = alb.imagePath ?: "local://tile/library",
                    isBrowsable = false,
                    isPlayable = true,
                    mediaType = MediaMetadata.MEDIA_TYPE_ALBUM,
                    styleHint = STYLE_GRID,
                    groupTitle = strings.recentlyAddedLocal
                )
            )
        }
        return out
    }

    /** Listen Later-flisen: bare Listen Later-lista, som omslagsrutenett (samme oppsett som TIDAL-biblioteket). */
    fun buildListenLaterRootNodes(
        items: List<RoonListenLaterItem>,
        strings: AutoMenuStrings = AutoMenuStrings.DEFAULT_EN
    ): List<AutoNodeSpec> =
        buildListenLaterNodes(items, strings).map { it.copy(styleHint = STYLE_GRID, groupTitle = "") }

    fun buildTidalLatestNodes(
        albums: List<AlbumSummary>,
        strings: AutoMenuStrings = AutoMenuStrings.DEFAULT_EN
    ): List<AutoNodeSpec> =
        buildTidalAlbumNodes(albums) + AutoNodeSpec(
            mediaId = FOLDER_SVC_TIDAL,
            title = strings.moreInTidal,
            subtitle = strings.moreInTidalSub,
            imageUrl = "local://tile/library",
            isBrowsable = true,
            isPlayable = false,
            mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_MIXED,
            styleHint = STYLE_GRID,
            childrenBrowsableStyle = STYLE_GRID,
            childrenPlayableStyle = STYLE_LIST
        )

    private fun buildTidalAlbumNodes(albums: List<AlbumSummary>): List<AutoNodeSpec> =
        albums.take(TIDAL_LATEST_COUNT).map { a ->
            AutoNodeSpec(
                mediaId = "$PLAY_ALBUM${a.id}",
                title = a.title,
                subtitle = a.artist,
                imageUrl = a.imagePath ?: "local://tile/tidal",
                isBrowsable = false,
                isPlayable = true,
                mediaType = MediaMetadata.MEDIA_TYPE_ALBUM,
                styleHint = STYLE_GRID
            )
        }

    fun buildListenLaterNodes(
        items: List<RoonListenLaterItem>,
        strings: AutoMenuStrings = AutoMenuStrings.DEFAULT_EN
    ): List<AutoNodeSpec> {
        return items.take(40).mapNotNull { item ->
            if (item.title.isBlank()) return@mapNotNull null
            val sub = listOfNotNull(
                item.artist.takeIf { it.isNotBlank() },
                if (item.source.equals("library", ignoreCase = true)) strings.localLibrary else "TIDAL"
            ).joinToString(" · ")
            AutoNodeSpec(
                mediaId = "$PLAY_LISTEN_LATER${encodeTuple(item.kind, item.title, item.artist, item.source)}",
                title = item.title,
                subtitle = sub,
                imageUrl = item.imagePath ?: "local://tile/listen_later",
                isBrowsable = false,
                isPlayable = true,
                mediaType = if (item.kind.equals("track", ignoreCase = true)) {
                    MediaMetadata.MEDIA_TYPE_MUSIC
                } else {
                    MediaMetadata.MEDIA_TYPE_ALBUM
                },
                styleHint = STYLE_LIST,
                groupTitle = "Roon Listen Later"
            )
        }
    }

    fun buildLetterBucketNodes(
        prefix: String,
        countsByLetter: Map<String, Int>,
        formatCount: (Int) -> String
    ): List<AutoNodeSpec> {
        val out = mutableListOf<AutoNodeSpec>()
        for (letter in LyrionFormatters.NORWEGIAN_INDEX_LETTERS) {
            val count = countsByLetter[letter] ?: 0
            if (count <= 0) continue
            out.add(
                AutoNodeSpec(
                    mediaId = "$prefix$letter",
                    title = letter,
                    subtitle = formatCount(count),
                    imageUrl = "local://tile/library",
                    isBrowsable = true,
                    isPlayable = false,
                    mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_MIXED,
                    styleHint = STYLE_GRID,
                    childrenBrowsableStyle = STYLE_LIST,
                    childrenPlayableStyle = STYLE_LIST
                )
            )
        }
        return out
    }

    fun buildLocalArtistsForLetterNodes(
        artists: List<LibraryArtistItem>,
        letter: String,
        strings: AutoMenuStrings = AutoMenuStrings.DEFAULT_EN
    ): List<AutoNodeSpec> {
        return artists
            .asSequence()
            .filter { it.bucketLetter == letter }
            .map { art ->
                AutoNodeSpec(
                    mediaId = "$PREFIX_LOCAL_ARTIST${encodeTuple(art.id, art.name)}",
                    title = art.name,
                    subtitle = strings.localAlbumArtist,
                    imageUrl = "local://tile/library",
                    isBrowsable = true,
                    isPlayable = false,
                    mediaType = MediaMetadata.MEDIA_TYPE_ARTIST,
                    styleHint = STYLE_LIST,
                    childrenBrowsableStyle = STYLE_GRID,
                    childrenPlayableStyle = STYLE_GRID
                )
            }
            .toList()
    }

    fun buildLocalAlbumsForLetterNodes(
        albums: List<AlbumSummary>,
        letter: String,
        @Suppress("UNUSED_PARAMETER") strings: AutoMenuStrings = AutoMenuStrings.DEFAULT_EN
    ): List<AutoNodeSpec> {
        return albums
            .asSequence()
            .filter { LyrionFormatters.normalizeIndexLetter(it.title) == letter }
            .map { alb ->
                AutoNodeSpec(
                    mediaId = "$PLAY_ALBUM${alb.id}",
                    title = alb.title,
                    subtitle = listOfNotNull(
                        alb.artist.takeIf { it.isNotBlank() },
                        alb.year.takeIf { it > 0 }?.toString()
                    ).joinToString(" · "),
                    imageUrl = alb.imagePath ?: "local://tile/library",
                    isBrowsable = false,
                    isPlayable = true,
                    mediaType = MediaMetadata.MEDIA_TYPE_ALBUM,
                    styleHint = STYLE_LIST
                )
            }
            .toList()
    }

    fun structuralListEquals(a: List<AutoNodeSpec>?, b: List<AutoNodeSpec>?): Boolean {
        if (a === b) return true
        if (a == null || b == null || a.size != b.size) return false
        for (i in a.indices) {
            val x = a[i]
            val y = b[i]
            if (x.mediaId != y.mediaId ||
                x.title != y.title ||
                x.subtitle != y.subtitle ||
                x.styleHint != y.styleHint ||
                x.groupTitle != y.groupTitle
            ) {
                return false
            }
        }
        return true
    }

    fun serializeCache(
        folders: Map<String, CachedAutoFolder>,
        languageTag: String = ""
    ): String {
        val enc = Base64.getUrlEncoder().withoutPadding()
        val sb = StringBuilder()
        sb.append(CACHE_HEADER).append('\n')
        val cleanLang = languageTag.trim()
        if (cleanLang.isNotEmpty()) {
            sb.append("L\t").append(cleanLang).append('\n')
        }
        for ((parentId, folder) in folders) {
            if (parentId.isBlank() || folder.items.isEmpty()) continue
            val encParent = enc.encodeToString(parentId.toByteArray(StandardCharsets.UTF_8))
            sb.append("P\t").append(encParent).append('\t').append(folder.savedAtEpochMs).append('\n')
            for (n in folder.items) {
                val flags = (if (n.isBrowsable) 1 else 0) or (if (n.isPlayable) 2 else 0)
                val row = encodeTuple(
                    n.mediaId,
                    n.title,
                    n.subtitle,
                    n.imageUrl.orEmpty(),
                    flags.toString(),
                    n.mediaType.toString(),
                    n.styleHint.toString(),
                    n.groupTitle,
                    n.completionStatus.toString(),
                    n.completionFraction.toString(),
                    n.childrenBrowsableStyle.toString(),
                    n.childrenPlayableStyle.toString()
                )
                sb.append("N\t").append(row).append('\n')
            }
        }
        return sb.toString()
    }

    fun deserializeCache(
        raw: String,
        expectedLanguageTag: String? = null
    ): Map<String, CachedAutoFolder> {
        val lines = raw.lineSequence().iterator()
        if (!lines.hasNext()) return emptyMap()
        if (lines.next().trim() != CACHE_HEADER) return emptyMap()

        var firstBodyLine: String? = null
        var cachedTag: String? = null
        if (lines.hasNext()) {
            val next = lines.next()
            if (next.startsWith("L\t")) {
                cachedTag = next.substring(2).trim()
            } else {
                firstBodyLine = next
            }
        }
        if (expectedLanguageTag != null && cachedTag != expectedLanguageTag) {
            return emptyMap()
        }

        val dec = Base64.getUrlDecoder()
        val out = LinkedHashMap<String, CachedAutoFolder>()
        var currentParent: String? = null
        var currentSavedAt = 0L
        var currentItems = mutableListOf<AutoNodeSpec>()

        fun flushCurrent() {
            val p = currentParent ?: return
            if (currentItems.isNotEmpty()) {
                out[p] = CachedAutoFolder(currentSavedAt, currentItems.toList())
            }
        }

        fun processLine(line: String) {
            if (line.startsWith("P\t")) {
                flushCurrent()
                val parts = line.split('\t')
                if (parts.size >= 3) {
                    val decodedParent = runCatching {
                        String(dec.decode(parts[1]), StandardCharsets.UTF_8)
                    }.getOrNull()
                    val ts = parts[2].toLongOrNull()
                    if (!decodedParent.isNullOrBlank() && ts != null) {
                        currentParent = decodedParent
                        currentSavedAt = ts
                        currentItems = mutableListOf()
                    } else {
                        currentParent = null
                    }
                } else {
                    currentParent = null
                }
            } else if (line.startsWith("N\t") && currentParent != null) {
                val fields = decodeTuple(line.substring(2), expectedMinParts = 6) ?: return
                val mediaId = fields[0]
                val title = fields[1]
                if (mediaId.isBlank() || title.isBlank()) return
                val flags = fields[4].toIntOrNull() ?: return
                val mType = fields[5].toIntOrNull() ?: MediaMetadata.MEDIA_TYPE_MUSIC
                val styleHint = fields.getOrNull(6)?.toIntOrNull() ?: STYLE_DEFAULT
                val groupTitle = fields.getOrNull(7).orEmpty()
                val completionStatus = fields.getOrNull(8)?.toIntOrNull() ?: COMPLETION_NONE
                val completionFraction = fields.getOrNull(9)?.toDoubleOrNull() ?: -1.0
                val chBrowsable = fields.getOrNull(10)?.toIntOrNull() ?: STYLE_DEFAULT
                val chPlayable = fields.getOrNull(11)?.toIntOrNull() ?: STYLE_DEFAULT
                currentItems.add(
                    AutoNodeSpec(
                        mediaId = mediaId,
                        title = title,
                        subtitle = fields[2],
                        imageUrl = fields[3].ifBlank { null },
                        isBrowsable = (flags and 1) != 0,
                        isPlayable = (flags and 2) != 0,
                        mediaType = mType,
                        styleHint = styleHint,
                        groupTitle = groupTitle,
                        completionStatus = completionStatus,
                        completionFraction = completionFraction,
                        childrenBrowsableStyle = chBrowsable,
                        childrenPlayableStyle = chPlayable
                    )
                )
            }
        }

        if (firstBodyLine != null) {
            processLine(firstBodyLine)
        }
        while (lines.hasNext()) {
            processLine(lines.next())
        }
        flushCurrent()
        return out
    }
}

/**
 * Bygger Android Auto-menytreet over Lyrion JSON-RPC med 3×2 glassfliser, `< 5 ms` lokal cache
 * (Stale-While-Revalidate i parallell) og `ArtworkContentProvider`-URI-er for alle omslag.
 */
@OptIn(UnstableApi::class)
class AutoLibraryTree(
    private val context: Context,
    private val keyManager: KeyManager,
    private val tunnelManager: SshTunnelManager,
    private val rpc: LyrionRpcClient = LyrionRpcClient(),
    private val playbackPersistence: PhonePlaybackPersistence = PhonePlaybackPersistence(context),
    private val onChildrenChanged: (parentId: String, itemCount: Int) -> Unit = { _, _ -> }
) {
    private val browseExecutor = Executors.newFixedThreadPool(6) { r ->
        Thread(r, "TrmAutoBrowse").apply { isDaemon = true }
    }
    private val backgroundRefreshExecutor = Executors.newFixedThreadPool(2) { r ->
        Thread(r, "TrmAutoRefresh").apply { isDaemon = true }
    }
    private val parallelFetchExecutor = Executors.newFixedThreadPool(4) { r ->
        Thread(r, "TrmAutoRpcSub").apply { isDaemon = true }
    }

    private val folderCache = ConcurrentHashMap<String, AutoMenuCodec.CachedAutoFolder>()
    private val knownNodesById = ConcurrentHashMap<String, AutoMenuCodec.AutoNodeSpec>()
    private val searchResultsByQuery = ConcurrentHashMap<String, List<AutoMenuCodec.AutoNodeSpec>>()
    private val inFlightRefreshes: MutableSet<String> = Collections.synchronizedSet(HashSet())
    private val cacheFile = File(context.cacheDir, CACHE_FILE_NAME)
    private val diskWriteLock = Any()
    private val languageLock = Any()

    @Volatile
    private var activeLanguageTag: String = currentLanguageTag()

    @Volatile
    private var prewarmScheduled = false

    @Volatile
    private var cachedBrowseMac: String = ""

    @Volatile
    private var cachedBrowseMacAtMs: Long = 0L

    @Volatile
    private var cachedMusicApps: List<LyrionAppEntry> = emptyList()

    @Volatile
    private var cachedMusicAppsAtMs: Long = 0L

    @Volatile
    private var nrkEnrichInFlight = false
    private val nrkEpgInFlight = java.util.concurrent.atomic.AtomicBoolean(false)

    @Volatile
    private var cachedLocalArtists: List<LibraryArtistItem> = emptyList()

    @Volatile
    private var cachedLocalArtistsAtMs: Long = 0L

    @Volatile
    private var cachedLocalAlbums: List<AlbumSummary> = emptyList()

    @Volatile
    private var cachedLocalAlbumsAtMs: Long = 0L

    private fun getLocalArtistsCached(): List<LibraryArtistItem> {
        val now = System.currentTimeMillis()
        if (cachedLocalArtists.isNotEmpty() && now - cachedLocalArtistsAtMs < 120_000L) {
            return cachedLocalArtists
        }
        val fresh = runCatching { rpc.fetchLibraryArtists(scope = LibrarySourceScope.LOCAL_ONLY) }.getOrElse { emptyList() }
        if (fresh.isNotEmpty()) {
            cachedLocalArtists = fresh
            cachedLocalArtistsAtMs = now
        }
        return fresh.ifEmpty { cachedLocalArtists }
    }

    private fun getLocalAlbumsCached(): List<AlbumSummary> {
        val now = System.currentTimeMillis()
        if (cachedLocalAlbums.isNotEmpty() && now - cachedLocalAlbumsAtMs < 120_000L) {
            return cachedLocalAlbums
        }
        val collected = mutableListOf<AlbumSummary>()
        var offset = 0
        while (offset < 2000) {
            val page = runCatching {
                rpc.fetchLibraryAlbumsPage(offset = offset, pageSize = 250, search = null, sort = "album", scope = LibrarySourceScope.LOCAL_ONLY)
            }.getOrNull() ?: break
            collected.addAll(page.albums)
            if (!page.hasMore || page.nextOffset <= offset) break
            offset = page.nextOffset
        }
        if (collected.isNotEmpty()) {
            cachedLocalAlbums = collected
            cachedLocalAlbumsAtMs = now
        }
        return collected.ifEmpty { cachedLocalAlbums }
    }

    private val storytelSupport = StorytelSupport(context)
    private val listenLaterSupport = ListenLaterSupport(context)
    private val tidalSupport = TidalLibrarySupport(context)

    @Volatile
    private var storytelCheckedAtMs: Long = 0L

    // Lagres i et felt fordi SharedPreferences bare holder en svak referanse til lytteren.
    private val storytelListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == StorytelSupport.KEY_AVAILABLE ||
            key == ListenLaterSupport.KEY_AVAILABLE ||
            key == TidalLibrarySupport.KEY_AVAILABLE
        ) {
            onChildrenChanged(AutoMenuCodec.ROOT_ID, AutoMenuCodec.ROOT_FOLDER_COUNT)
            onChildrenChanged(AutoMenuCodec.FOLDER_HOME_TILES, AutoMenuCodec.HOME_TILE_COUNT)
        }
    }

    init {
        AutoTileArtworkGenerator.preseedCoreTilesAsync(context)
        loadCacheFromDisk()
        storytelSupport.addListener(storytelListener)
        listenLaterSupport.addListener(storytelListener)
        tidalSupport.addListener(storytelListener)
    }

    /** Svarer aldri selv: faner og fliser bygges fra lagret verdi, og sjekken oppdaterer dem etterpå ved behov. */
    private fun scheduleStorytelCheck() {
        val now = SystemClock.elapsedRealtime()
        if (storytelCheckedAtMs != 0L && now - storytelCheckedAtMs < STORYTEL_CHECK_INTERVAL_MS) return
        if (!inFlightRefreshes.add(STORYTEL_CHECK_KEY)) return
        backgroundRefreshExecutor.execute {
            try {
                if (!awaitTunnelReady(timeoutMs = 8_000L)) return@execute
                storytelSupport.refresh(rpc)
                listenLaterSupport.refresh(rpc)
                tidalSupport.refresh(rpc)
                storytelCheckedAtMs = SystemClock.elapsedRealtime()
            } finally {
                inFlightRefreshes.remove(STORYTEL_CHECK_KEY)
            }
        }
    }

    fun shutdown() {
        storytelSupport.removeListener(storytelListener)
        listenLaterSupport.removeListener(storytelListener)
        tidalSupport.removeListener(storytelListener)
        browseExecutor.shutdownNow()
        backgroundRefreshExecutor.shutdownNow()
        parallelFetchExecutor.shutdownNow()
    }

    private fun currentLanguageTag(): String {
        val locales = context.resources.configuration.locales
        val locale = if (!locales.isEmpty) locales[0] else Locale.getDefault()
        return locale?.toLanguageTag().orEmpty()
    }

    private fun currentStrings(): AutoMenuStrings = AutoMenuStrings.fromContext(context)

    /** Called by the host service when device configuration (such as locale) changes. */
    fun onConfigurationChanged() {
        ensureLanguageCurrent(notifySession = true)
    }

    /**
     * Checks whether the active UI locale has changed since the cache was populated.
     * On change, clears in-memory and disk caches, regenerates tile artwork, triggers background
     * prewarm, and optionally notifies the Android Auto session to reload cached folders.
     */
    fun ensureLanguageCurrent(notifySession: Boolean = true): Boolean {
        val current = currentLanguageTag()
        if (current == activeLanguageTag) return false
        val previousFolderIds: List<String>
        synchronized(languageLock) {
            if (current == activeLanguageTag) return false
            activeLanguageTag = current
            previousFolderIds = folderCache.keys.toList()
            folderCache.clear()
            knownNodesById.clear()
            searchResultsByQuery.clear()
            synchronized(diskWriteLock) {
                runCatching {
                    if (cacheFile.exists()) cacheFile.delete()
                }
            }
            prewarmScheduled = false
        }
        Log.i(TAG_AUTO, "Locale changed to '$current'; invalidated Android Auto menu cache")
        AutoTileArtworkGenerator.ensureTilesForCurrentLocaleAsync(context)
        prewarmInBackground()
        if (notifySession) {
            onChildrenChanged(AutoMenuCodec.ROOT_ID, AutoMenuCodec.ROOT_FOLDER_COUNT)
            onChildrenChanged(AutoMenuCodec.FOLDER_HOME_TILES, AutoMenuCodec.HOME_TILE_COUNT)
            for (folderId in previousFolderIds) {
                if (folderId != AutoMenuCodec.ROOT_ID && folderId != AutoMenuCodec.FOLDER_HOME_TILES) {
                    onChildrenChanged(folderId, 0)
                }
            }
        }
        return true
    }

    fun getRootMediaItem(): MediaItem {
        ensureLanguageCurrent()
        val extras = Bundle().apply {
            putBoolean("android.media.browse.CONTENT_STYLE_SUPPORTED", true)
            putInt(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_BROWSABLE, MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM)
            putInt(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_PLAYABLE, MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM)
        }
        val meta = MediaMetadata.Builder()
            .setTitle("RallarMekk")
            .setIsBrowsable(true)
            .setIsPlayable(false)
            .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
            .setExtras(extras)
            .build()
        return MediaItem.Builder()
            .setMediaId(AutoMenuCodec.ROOT_ID)
            .setMediaMetadata(meta)
            .build()
    }

    fun getRecentRootMediaItem(): MediaItem {
        val meta = MediaMetadata.Builder()
            .setTitle(currentStrings().recentRootTitle)
            .setIsBrowsable(true)
            .setIsPlayable(false)
            .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
            .build()
        return MediaItem.Builder()
            .setMediaId(AutoMenuCodec.RECENT_ROOT)
            .setMediaMetadata(meta)
            .build()
    }

    fun buildPlaybackResumptionResult(): androidx.media3.session.MediaSession.MediaItemsWithStartPosition? {
        val p = playbackPersistence.getPersistedPlayback() ?: return null
        val startMs = if (p.isLive || p.posSec <= 0) 0L else p.posSec.toLong() * 1_000L
        val spec = AutoMenuCodec.AutoNodeSpec(
            mediaId = AutoMenuCodec.PLAY_RESUME_LAST,
            title = p.title,
            subtitle = p.subtitle.ifBlank { p.artist }.ifBlank { p.badge },
            imageUrl = p.artworkUrl ?: "local://tile/history",
            isBrowsable = false,
            isPlayable = true,
            mediaType = when (p.source) {
                "nrk_live" -> MediaMetadata.MEDIA_TYPE_RADIO_STATION
                "storytel" -> MediaMetadata.MEDIA_TYPE_AUDIO_BOOK
                "pocket", "nrk_prog" -> MediaMetadata.MEDIA_TYPE_PODCAST_EPISODE
                else -> MediaMetadata.MEDIA_TYPE_MUSIC
            }
        )
        return androidx.media3.session.MediaSession.MediaItemsWithStartPosition(
            listOf(toMediaItem(spec)),
            0,
            startMs
        )
    }

    fun prewarmIfNeeded() {
        if (prewarmScheduled) return
        prewarmScheduled = true
        prewarmInBackground()
    }

    private fun prewarmInBackground() {
        backgroundRefreshExecutor.execute {
            if (!awaitTunnelReady(timeoutMs = 8_000L)) return@execute
            val now = System.currentTimeMillis()
            val vMac = resolveVirtualMac()
            val bMac = resolveBrowseMacFast(vMac)
            getMusicAppsFast(bMac)

            val hasStorytel = storytelSupport.refresh(rpc)
            listenLaterSupport.refresh(rpc)
            tidalSupport.refresh(rpc)
            storytelCheckedAtMs = SystemClock.elapsedRealtime()
            val warmupIds = listOfNotNull(
                if (hasStorytel) AutoMenuCodec.FOLDER_STORYTEL else AutoMenuCodec.FOLDER_NRK,
                AutoMenuCodec.FOLDER_POCKET,
                AutoMenuCodec.FOLDER_SVC_RADIOPARADISE,
                AutoMenuCodec.FOLDER_NRK_LIVE,
                AutoMenuCodec.FOLDER_NRK_PODS
            )
            for (id in warmupIds) {
                val cached = folderCache[id]
                if (cached == null || now - cached.savedAtEpochMs > PREWARM_STALE_MS) {
                    refreshFolderInBackground(id, notifyOnDiff = true)
                }
            }
        }
    }

    fun getChildrenFuture(
        parentId: String,
        page: Int,
        pageSize: Int,
        params: MediaLibraryService.LibraryParams?
    ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
        ensureLanguageCurrent()
        val strings = currentStrings()
        if (parentId == AutoMenuCodec.ROOT_ID || parentId == AutoMenuCodec.FOLDER_HOME_TILES) {
            scheduleStorytelCheck()
        }

        if (parentId == AutoMenuCodec.ROOT_ID) {
            val roots = AutoMenuCodec.buildRootFolderSpecs(
                hasStorytel = storytelSupport.isAvailable,
                hasListenLater = listenLaterSupport.isAvailable,
                hasTidal = tidalSupport.isAvailable,
                strings = strings
            )
            rememberNodes(roots)
            val paged = slicePage(roots, page, pageSize).map { toMediaItem(it) }
            return ImmediateListenableFuture(LibraryResult.ofItemList(ImmutableList.copyOf(paged), params))
        }

        if (parentId == AutoMenuCodec.FOLDER_HOME_TILES) {
            val tiles = AutoMenuCodec.buildHomeTileSpecs(
                playbackPersistence.getPersistedPlayback(),
                storytelSupport.isAvailable,
                hasListenLater = listenLaterSupport.isAvailable,
                hasTidal = tidalSupport.isAvailable,
                strings = strings
            )
            rememberNodes(tiles)
            val paged = slicePage(tiles, page, pageSize).map { toMediaItem(it) }
            return ImmediateListenableFuture(LibraryResult.ofItemList(ImmutableList.copyOf(paged), params))
        }

        if (parentId == AutoMenuCodec.RECENT_ROOT) {
            val p = playbackPersistence.getPersistedPlayback()
            val items = if (p != null) {
                listOfNotNull(AutoMenuCodec.buildHistoryNodes(p, emptyList(), strings = strings).firstOrNull())
            } else {
                emptyList()
            }
            rememberNodes(items)
            return ImmediateListenableFuture(LibraryResult.ofItemList(ImmutableList.copyOf(items.map { toMediaItem(it) }), params))
        }

        if (parentId == AutoMenuCodec.FOLDER_HISTORY) {
            val persisted = playbackPersistence.getPersistedPlayback()
            val history = playbackPersistence.getHistory()
            val albumCache = folderCache[AutoMenuCodec.FOLDER_RECENT_ALBUMS]?.items.orEmpty()
            val nodes = AutoMenuCodec.buildHistoryNodes(
                persisted = persisted,
                history = history,
                strings = strings
            ).ifEmpty { albumCache.take(10) }
            if (nodes.isNotEmpty()) {
                rememberNodes(nodes)
                val paged = slicePage(nodes, page, pageSize).map { toMediaItem(it) }
                return ImmediateListenableFuture(LibraryResult.ofItemList(ImmutableList.copyOf(paged), params))
            }
        }

        val cached = folderCache[parentId]
        val now = System.currentTimeMillis()
        if (cached != null && cached.items.isNotEmpty()) {
            rememberNodes(cached.items)
            val paged = slicePage(cached.items, page, pageSize).map { toMediaItem(it) }
            if (now - cached.savedAtEpochMs > MEMORY_FRESH_MS) {
                scheduleAsyncRefresh(parentId)
            }
            return ImmediateListenableFuture(LibraryResult.ofItemList(ImmutableList.copyOf(paged), params))
        }

        val future = CompletableListenableFuture<LibraryResult<ImmutableList<MediaItem>>>()
        browseExecutor.execute {
            runCatching {
                val ready = awaitTunnelReady(timeoutMs = 5_000L)
                val nodes = if (ready) {
                    fetchChildrenLive(parentId)?.also { fresh ->
                        if (fresh.isNotEmpty()) {
                            cacheAndMaybePersist(parentId, fresh)
                        }
                    } ?: cached?.items.orEmpty()
                } else {
                    cached?.items.orEmpty()
                }
                rememberNodes(nodes)
                val paged = slicePage(nodes, page, pageSize).map { toMediaItem(it) }
                future.set(LibraryResult.ofItemList(ImmutableList.copyOf(paged), params))
            }.onFailure {
                val fallback = cached?.items.orEmpty()
                val paged = slicePage(fallback, page, pageSize).map { toMediaItem(it) }
                future.set(LibraryResult.ofItemList(ImmutableList.copyOf(paged), params))
            }
        }
        return future
    }

    fun getItemFuture(mediaId: String): ListenableFuture<LibraryResult<MediaItem>> {
        ensureLanguageCurrent()
        if (mediaId == AutoMenuCodec.ROOT_ID) {
            return ImmediateListenableFuture(LibraryResult.ofItem(getRootMediaItem(), null))
        }
        if (mediaId == AutoMenuCodec.RECENT_ROOT) {
            return ImmediateListenableFuture(LibraryResult.ofItem(getRecentRootMediaItem(), null))
        }
        val strings = currentStrings()
        val spec = knownNodesById[mediaId]
            ?: AutoMenuCodec.buildRootFolderSpecs(
                hasStorytel = storytelSupport.isAvailable,
                hasListenLater = listenLaterSupport.isAvailable,
                hasTidal = tidalSupport.isAvailable,
                strings = strings
            ).firstOrNull { it.mediaId == mediaId }
            ?: AutoMenuCodec.buildHomeTileSpecs(
                playbackPersistence.getPersistedPlayback(),
                storytelSupport.isAvailable,
                hasListenLater = listenLaterSupport.isAvailable,
                hasTidal = tidalSupport.isAvailable,
                strings = strings
            )
                .firstOrNull { it.mediaId == mediaId }
        return if (spec != null) {
            ImmediateListenableFuture(LibraryResult.ofItem(toMediaItem(spec), null))
        } else {
            ImmediateListenableFuture(LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE))
        }
    }

    fun resolveMediaItemsForPlayback(items: List<MediaItem>): ListenableFuture<MutableList<MediaItem>> {
        val hasVoiceSearch = items.any { it.mediaId.isBlank() && !it.requestMetadata.searchQuery.isNullOrBlank() }
        if (!hasVoiceSearch) {
            val resolved = items.map { enrichMediaItem(it) }.toMutableList()
            return ImmediateListenableFuture(resolved)
        }
        val future = CompletableListenableFuture<MutableList<MediaItem>>()
        browseExecutor.execute {
            runCatching {
                val out = mutableListOf<MediaItem>()
                for (item in items) {
                    val query = item.requestMetadata.searchQuery?.trim().orEmpty()
                    if (item.mediaId.isBlank() && query.isNotEmpty()) {
                        val hits = if (awaitTunnelReady(5_000L)) searchNodes(query) else emptyList()
                        val best = hits.firstOrNull { it.isPlayable } ?: hits.firstOrNull()
                        if (best != null) {
                            val playableSpec = if (best.mediaId.startsWith(AutoMenuCodec.PREFIX_NRK_SERIES)) {
                                val ref = best.mediaId.removePrefix(AutoMenuCodec.PREFIX_NRK_SERIES)
                                best.copy(
                                    mediaId = "${AutoMenuCodec.PLAY_NRK_LATEST}$ref",
                                    isBrowsable = false,
                                    isPlayable = true
                                )
                            } else {
                                best
                            }
                            out.add(toMediaItem(playableSpec))
                        }
                    } else {
                        out.add(enrichMediaItem(item))
                    }
                }
                future.set(out)
            }.onFailure {
                future.set(items.map { enrichMediaItem(it) }.toMutableList())
            }
        }
        return future
    }

    fun searchAsync(
        query: String,
        onDone: (count: Int) -> Unit
    ) {
        ensureLanguageCurrent()
        val clean = query.trim()
        if (clean.isEmpty()) {
            onDone(0)
            return
        }
        browseExecutor.execute {
            val hits = if (awaitTunnelReady(5_000L)) {
                runCatching { searchNodes(clean) }.getOrElse { emptyList() }
            } else {
                emptyList()
            }
            rememberNodes(hits)
            searchResultsByQuery[clean] = hits
            onDone(hits.size)
        }
    }

    fun getSearchResultFuture(
        query: String,
        page: Int,
        pageSize: Int,
        params: MediaLibraryService.LibraryParams?
    ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
        ensureLanguageCurrent()
        val clean = query.trim()
        val cached = searchResultsByQuery[clean]
        if (cached != null) {
            val paged = slicePage(cached, page, pageSize).map { toMediaItem(it) }
            return ImmediateListenableFuture(LibraryResult.ofItemList(ImmutableList.copyOf(paged), params))
        }
        val future = CompletableListenableFuture<LibraryResult<ImmutableList<MediaItem>>>()
        browseExecutor.execute {
            val hits = if (clean.isNotEmpty() && awaitTunnelReady(5_000L)) {
                runCatching { searchNodes(clean) }.getOrElse { emptyList() }
            } else {
                emptyList()
            }
            rememberNodes(hits)
            if (clean.isNotEmpty()) {
                searchResultsByQuery[clean] = hits
            }
            val paged = slicePage(hits, page, pageSize).map { toMediaItem(it) }
            future.set(LibraryResult.ofItemList(ImmutableList.copyOf(paged), params))
        }
        return future
    }

    fun buildPlayAction(mediaId: String): ((mac: String, rpc: LyrionRpcClient) -> Unit)? {
        if (mediaId.isBlank()) return null
        Log.i(TAG_AUTO, "buildPlayAction mediaId='$mediaId'")
        return when {
            mediaId == AutoMenuCodec.PLAY_RESUME_LAST -> {
                val p = playbackPersistence.getPersistedPlayback()
                return { mac, client -> client.resumeOrPlay(mac, p?.toSeededNowPlayingState(), p) }
            }

            mediaId.startsWith(AutoMenuCodec.PLAY_TILE) -> {
                val fields = AutoMenuCodec.decodeTuple(
                    mediaId.removePrefix(AutoMenuCodec.PLAY_TILE),
                    expectedMinParts = 6
                ) ?: return null
                val tile = BoardTile(
                    kind = fields[0],
                    ref = fields[1],
                    acc = fields[2],
                    url = fields[3],
                    name = fields[4],
                    sub = fields[5]
                )
                return { mac, client -> client.playTile(mac, tile) }
            }

            mediaId.startsWith(AutoMenuCodec.PLAY_NRK_LIVE) -> {
                val channelId = mediaId.removePrefix(AutoMenuCodec.PLAY_NRK_LIVE)
                return { mac, client -> client.playNrkLive(mac, channelId) }
            }

            mediaId.startsWith(AutoMenuCodec.PLAY_NRK_LATEST) -> {
                val podRef = mediaId.removePrefix(AutoMenuCodec.PLAY_NRK_LATEST)
                return { mac, client -> client.playNrkEpisode(mac, podRef, episodeId = null, latest = true) }
            }

            mediaId.startsWith(AutoMenuCodec.PLAY_NRK_EP) -> {
                val fields = AutoMenuCodec.decodeTuple(
                    mediaId.removePrefix(AutoMenuCodec.PLAY_NRK_EP),
                    expectedMinParts = 2
                ) ?: return null
                return { mac, client -> client.playNrkEpisode(mac, podRef = fields[0], episodeId = fields[1], latest = false) }
            }

            mediaId == AutoMenuCodec.PLAY_ST_RESUME -> {
                return { mac, client ->
                    client.call(mac, listOf("trm", "st_play", "resume:1", "mac:$mac"), readTimeoutMs = 15_000)
                }
            }

            mediaId.startsWith(AutoMenuCodec.PLAY_ST_BOOK) -> {
                val bookId = mediaId.removePrefix(AutoMenuCodec.PLAY_ST_BOOK)
                return { mac, client -> client.playStorytelBook(mac, bookId) }
            }

            mediaId == AutoMenuCodec.PLAY_PC_RESUME -> {
                val resumeTitle = currentStrings().resumePodcast
                return { mac, client ->
                    client.playTile(mac, BoardTile(kind = "resume_pc", name = resumeTitle))
                }
            }

            mediaId.startsWith(AutoMenuCodec.PLAY_PC_EP) -> {
                val fields = AutoMenuCodec.decodeTuple(
                    mediaId.removePrefix(AutoMenuCodec.PLAY_PC_EP),
                    expectedMinParts = 7
                ) ?: return null
                val menuDuration = fields[5].toIntOrNull() ?: 0
                val menuPos = fields[6].toIntOrNull() ?: 0
                val bestPos = playbackPersistence.resolveBestPocketPosSec(
                    uuid = fields[0],
                    fallbackPosSec = menuPos,
                    durationSec = menuDuration
                )
                val ep = PocketEpisode(
                    uuid = fields[0],
                    podcastUuid = fields[1],
                    title = fields[2],
                    podcastTitle = fields[3],
                    url = fields[4],
                    posSec = bestPos,
                    durationSec = menuDuration,
                    imagePath = null
                )
                return { mac, client -> client.playPocketEpisode(mac, ep) }
            }

            mediaId.startsWith(AutoMenuCodec.PLAY_XML) -> {
                val fields = AutoMenuCodec.decodeTuple(
                    mediaId.removePrefix(AutoMenuCodec.PLAY_XML),
                    expectedMinParts = 2
                ) ?: return null
                return { mac, client -> client.playXmlItem(mac, cmd = fields[0], itemId = fields[1]) }
            }

            mediaId.startsWith(AutoMenuCodec.PLAY_ALBUM) -> {
                val albumId = mediaId.removePrefix(AutoMenuCodec.PLAY_ALBUM)
                return { mac, client -> client.playAlbum(mac, albumId) }
            }

            mediaId.startsWith(AutoMenuCodec.PLAY_TRACK_ID) -> {
                val trackId = mediaId.removePrefix(AutoMenuCodec.PLAY_TRACK_ID)
                return { mac, client -> client.playLibraryTrackId(mac, trackId) }
            }

            mediaId.startsWith(AutoMenuCodec.PLAY_DIRECT_URL) -> {
                val fields = AutoMenuCodec.decodeTuple(
                    mediaId.removePrefix(AutoMenuCodec.PLAY_DIRECT_URL),
                    expectedMinParts = 2
                ) ?: return null
                return { mac, client ->
                    client.call(mac, listOf("playlist", "play", fields[0], fields[1]), readTimeoutMs = 15_000)
                }
            }

            mediaId.startsWith(AutoMenuCodec.PLAY_LISTEN_LATER) -> {
                val fields = AutoMenuCodec.decodeTuple(
                    mediaId.removePrefix(AutoMenuCodec.PLAY_LISTEN_LATER),
                    expectedMinParts = 4
                ) ?: return null
                val item = RoonListenLaterItem(
                    kind = fields[0],
                    title = fields[1],
                    artist = fields[2],
                    source = fields[3]
                )
                return { mac, client -> client.playListenLaterItem(mac, item) }
            }

            else -> null
        }
    }

    private fun resolveMediaConstantStyle(styleHint: Int): Int? = when (styleHint) {
        AutoMenuCodec.STYLE_LIST -> MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM
        AutoMenuCodec.STYLE_GRID -> MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM
        AutoMenuCodec.STYLE_CATEGORY_GRID -> MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_CATEGORY_GRID_ITEM
        else -> null
    }

    private fun toMediaItem(spec: AutoMenuCodec.AutoNodeSpec): MediaItem {
        val artUri = if (spec.imageUrl?.startsWith("android.resource://") == true) {
            Uri.parse(spec.imageUrl.replace("no.trm.mobil/", "${context.packageName}/"))
        } else {
            ArtworkContentProvider.registerArtworkUrl(context, spec.imageUrl)
        }
        val extras = Bundle().apply {
            resolveMediaConstantStyle(spec.styleHint)?.let {
                putInt(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_SINGLE_ITEM, it)
            }
            if (spec.groupTitle.isNotBlank()) {
                putString(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_GROUP_TITLE, spec.groupTitle)
            }
            if (spec.completionStatus >= 0) {
                putInt(MediaConstants.EXTRAS_KEY_COMPLETION_STATUS, spec.completionStatus)
            }
            if (spec.completionFraction >= 0.0) {
                putDouble(MediaConstants.EXTRAS_KEY_COMPLETION_PERCENTAGE, spec.completionFraction.coerceIn(0.0, 1.0))
            }
            if (spec.isBrowsable) {
                resolveMediaConstantStyle(spec.childrenBrowsableStyle)?.let {
                    putInt(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_BROWSABLE, it)
                }
                resolveMediaConstantStyle(spec.childrenPlayableStyle)?.let {
                    putInt(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_PLAYABLE, it)
                }
            }
        }
        val meta = MediaMetadata.Builder()
            .setTitle(spec.title)
            .setSubtitle(spec.subtitle)
            .setArtist(spec.subtitle)
            .setDisplayTitle(spec.title)
            .setIsBrowsable(spec.isBrowsable)
            .setIsPlayable(spec.isPlayable)
            .setMediaType(spec.mediaType)
            .apply {
                if (artUri != null) setArtworkUri(artUri)
                if (!extras.isEmpty) setExtras(extras)
            }
            .build()
        val builder = MediaItem.Builder()
            .setMediaId(spec.mediaId)
            .setMediaMetadata(meta)
        if (spec.isPlayable) {
            builder.setUri(Uri.parse("trm://media/${Uri.encode(spec.mediaId)}"))
        }
        return builder.build()
    }

    private fun enrichMediaItem(item: MediaItem): MediaItem {
        val id = item.mediaId
        if (id.isNotBlank()) {
            knownNodesById[id]?.let { return toMediaItem(it) }
            if (item.localConfiguration != null) return item
            return item.buildUpon()
                .setUri(Uri.parse("trm://media/${Uri.encode(id)}"))
                .build()
        }
        return item
    }

    private fun scheduleAsyncRefresh(parentId: String) {
        if (!inFlightRefreshes.add(parentId)) return
        backgroundRefreshExecutor.execute {
            try {
                if (!awaitTunnelReady(timeoutMs = 8_000L)) return@execute
                refreshFolderInBackground(parentId, notifyOnDiff = true)
            } finally {
                inFlightRefreshes.remove(parentId)
            }
        }
    }

    private fun refreshFolderInBackground(parentId: String, notifyOnDiff: Boolean) {
        val fresh = runCatching { fetchChildrenLive(parentId) }.getOrNull() ?: return
        if (fresh.isEmpty()) return
        val prev = folderCache[parentId]?.items
        cacheAndMaybePersist(parentId, fresh)
        rememberNodes(fresh)
        if (notifyOnDiff && !AutoMenuCodec.structuralListEquals(prev, fresh)) {
            onChildrenChanged(parentId, fresh.size)
        }
    }

    private fun cacheAndMaybePersist(parentId: String, fresh: List<AutoMenuCodec.AutoNodeSpec>) {
        folderCache[parentId] = AutoMenuCodec.CachedAutoFolder(System.currentTimeMillis(), fresh)
        if (parentId in AutoMenuCodec.DISK_CACHED_FOLDER_IDS ||
            parentId.startsWith(AutoMenuCodec.PREFIX_NRK_SERIES) ||
            parentId.startsWith(AutoMenuCodec.PREFIX_PC_SUB) ||
            parentId.startsWith(AutoMenuCodec.PREFIX_NRK_PAGE)
        ) {
            saveCacheToDisk()
        }
    }

    private fun fetchChildrenLive(parentId: String): List<AutoMenuCodec.AutoNodeSpec>? {
        val startMs = SystemClock.elapsedRealtime()
        val strings = currentStrings()
        val vMac = resolveVirtualMac()
        val browseMac = resolveBrowseMacFast(vMac)
        val result: List<AutoMenuCodec.AutoNodeSpec>? = when {
            parentId == AutoMenuCodec.FOLDER_SVC_RADIOPARADISE -> {
                val pluginItems = runCatching {
                    rpc.browseXmlItems(browseMac, "radioparadise", itemId = null, search = null)
                }.getOrElse { emptyList() }
                AutoMenuCodec.buildRadioParadiseNodes("radioparadise", pluginItems, strings = strings)
            }

            parentId == AutoMenuCodec.FOLDER_LIBRARY -> {
                val defaultScope = if (tidalSupport.isAvailable) LibrarySourceScope.TIDAL_ONLY else LibrarySourceScope.ALL
                val albumsFut = parallelFetchExecutor.submit(Callable {
                    runCatching { rpc.fetchRecentAlbums(24, scope = defaultScope) }.getOrElse { emptyList() }
                })
                val favsFut = parallelFetchExecutor.submit(Callable {
                    runCatching { rpc.browseXmlItems(browseMac, "favorites") }.getOrElse { emptyList() }
                })
                val albums = runCatching { albumsFut.get(8, TimeUnit.SECONDS) }.getOrElse { emptyList() }
                val favs = runCatching { favsFut.get(8, TimeUnit.SECONDS) }.getOrElse { emptyList() }
                AutoMenuCodec.buildLibraryNodes(albums, favs, strings = strings)
            }

            parentId == AutoMenuCodec.FOLDER_BOARD -> {
                val (_, tiles) = rpc.fetchBoard(vMac, includeListenLater = listenLaterSupport.isAvailable)
                val prefs = context.getSharedPreferences(ROON_PREFS_NAME, Context.MODE_PRIVATE)
                val order = readPrefList(prefs.getString(PREF_TILE_ORDER, null))
                val archived = readPrefList(prefs.getString(PREF_TILE_ARCHIVED, null)).toSet()
                scheduleAsyncNrkTileEnrichmentIfNeeded(AutoMenuCodec.FOLDER_BOARD, tiles)
                AutoMenuCodec.buildBoardNodes(tiles, order, archived, strings = strings)
            }

            parentId == AutoMenuCodec.FOLDER_HISTORY -> {
                val persisted = playbackPersistence.getPersistedPlayback()
                val history = playbackPersistence.getHistory()
                val defaultScope = if (tidalSupport.isAvailable) LibrarySourceScope.TIDAL_ONLY else LibrarySourceScope.ALL
                val albums = if (persisted == null && history.isEmpty()) {
                    runCatching { rpc.fetchRecentAlbums(12, scope = defaultScope) }.getOrElse { emptyList() }
                } else {
                    emptyList()
                }
                AutoMenuCodec.buildHistoryNodes(persisted, history, albums, strings = strings)
            }

            parentId == AutoMenuCodec.FOLDER_SVC_TIDAL -> {
                fetchStreamingServiceFolder(
                    serviceTitle = "TIDAL",
                    matcher = { it.cmd.contains("tidal", true) || it.name.contains("tidal", true) },
                    browseMac = browseMac,
                    fallbackIconUrl = "local://tile/tidal",
                    strings = strings
                )
            }

            parentId == AutoMenuCodec.FOLDER_SVC_SPOTIFY -> {
                fetchStreamingServiceFolder(
                    serviceTitle = "Spotify",
                    matcher = {
                        it.cmd.contains("spotty", true) ||
                            it.cmd.contains("spotify", true) ||
                            it.name.contains("spotify", true) ||
                            it.name.contains("spotty", true)
                    },
                    browseMac = browseMac,
                    fallbackIconUrl = "local://tile/spotify",
                    strings = strings
                )
            }

            parentId == AutoMenuCodec.FOLDER_SVC_YTMUSIC -> {
                fetchStreamingServiceFolder(
                    serviceTitle = "YouTube Music",
                    matcher = {
                        it.cmd.contains("youtubemusic", true) ||
                            it.cmd.contains("ytmusic", true) ||
                            it.name.contains("youtube music", true)
                    },
                    browseMac = browseMac,
                    fallbackIconUrl = "local://tile/library",
                    strings = strings
                )
            }

            parentId == AutoMenuCodec.FOLDER_NRK_LIVE || parentId == AutoMenuCodec.FOLDER_NRK_PODS -> {
                val all = fetchChildrenSpecsForNrkRoot(vMac, parentId, strings)
                if (parentId == AutoMenuCodec.FOLDER_NRK_LIVE) {
                    all.filter { it.mediaId.startsWith(AutoMenuCodec.PLAY_NRK_LIVE) }
                } else {
                    all.filterNot { it.mediaId.startsWith(AutoMenuCodec.PLAY_NRK_LIVE) }
                }
            }

            parentId == AutoMenuCodec.FOLDER_ST_NEXT -> {
                AutoMenuCodec.buildStorytelNextNodes(rpc.fetchStorytelBooks(vMac), strings = strings)
            }

            parentId == AutoMenuCodec.FOLDER_NRK -> {
                fetchChildrenSpecsForNrkRoot(vMac, parentId, strings)
            }

            parentId == AutoMenuCodec.FOLDER_STORYTEL -> {
                val books = rpc.fetchStorytelBooks(vMac)
                AutoMenuCodec.buildStorytelNodes(books, strings = strings)
            }

            parentId == AutoMenuCodec.FOLDER_ST_FOR_YOU_ADULT -> {
                fetchStorytelForYouFolder(category = "adult", browseMac = browseMac, strings = strings)
            }

            parentId == AutoMenuCodec.FOLDER_ST_FOR_YOU_YOUTH -> {
                fetchStorytelForYouFolder(category = "youth", browseMac = browseMac, strings = strings)
            }

            parentId == AutoMenuCodec.FOLDER_ST_FOR_YOU_KIDS -> {
                fetchStorytelForYouFolder(category = "kids", browseMac = browseMac, strings = strings)
            }

            parentId == AutoMenuCodec.FOLDER_POCKET -> {
                if (rpc.needsPocketAccountSelection(vMac)) {
                    listOf(
                        AutoMenuCodec.AutoNodeSpec(
                            mediaId = "info:pc_select_acc",
                            title = strings.pcSelectAccountTitle,
                            subtitle = strings.pcSelectAccountSub,
                            imageUrl = "local://tile/pocket",
                            isBrowsable = false,
                            isPlayable = false,
                            mediaType = MediaMetadata.MEDIA_TYPE_PODCAST_EPISODE
                        )
                    )
                } else {
                    val upNextFut = parallelFetchExecutor.submit(Callable {
                        runCatching { rpc.fetchPocketEpisodes(vMac, "up_next") }.getOrElse { emptyList() }
                    })
                    val inProgFut = parallelFetchExecutor.submit(Callable {
                        runCatching { rpc.fetchPocketEpisodes(vMac, "in_progress") }.getOrElse { emptyList() }
                    })
                    val upNext = runCatching { upNextFut.get(12, TimeUnit.SECONDS) }.getOrElse { emptyList() }
                    val inProg = runCatching { inProgFut.get(12, TimeUnit.SECONDS) }.getOrElse { emptyList() }
                    val newEps = if (upNext.isEmpty() && inProg.isEmpty()) {
                        runCatching { rpc.fetchPocketEpisodes(vMac, "new_releases") }.getOrElse { emptyList() }
                    } else {
                        emptyList()
                    }
                    AutoMenuCodec.buildPocketRootNodes(
                        newEpisodes = newEps,
                        subs = emptyList(),
                        inProgressEpisodes = inProg,
                        upNextEpisodes = upNext,
                        strings = strings
                    )
                }
            }

            parentId == AutoMenuCodec.FOLDER_POCKET_SUBS -> {
                if (rpc.needsPocketAccountSelection(vMac)) {
                    listOf(
                        AutoMenuCodec.AutoNodeSpec(
                            mediaId = "info:pc_select_acc",
                            title = strings.pcSelectAccountTitle,
                            subtitle = strings.pcSelectAccountSub,
                            imageUrl = "local://tile/pocket",
                            isBrowsable = false,
                            isPlayable = false,
                            mediaType = MediaMetadata.MEDIA_TYPE_PODCAST_EPISODE
                        )
                    )
                } else {
                    val subs = rpc.fetchPocketSubscriptions(vMac)
                    AutoMenuCodec.buildPocketSubscriptionNodes(subs, strings = strings)
                }
            }

            parentId == AutoMenuCodec.FOLDER_FAVORITES -> {
                val apps = getMusicAppsFast(browseMac)
                val favs = runCatching { rpc.browseXmlItems(browseMac, "favorites") }.getOrElse { emptyList() }
                AutoMenuCodec.buildFavoritesAndMusicNodes(favs, apps, strings = strings)
            }

            parentId == AutoMenuCodec.FOLDER_LOCAL_LIBRARY -> {
                val recent = runCatching { rpc.fetchRecentAlbums(20, scope = LibrarySourceScope.LOCAL_ONLY) }.getOrElse { emptyList() }
                AutoMenuCodec.buildLocalLibraryRootNodes(recent, strings = strings)
            }

            parentId == AutoMenuCodec.FOLDER_LOCAL_RECENT -> {
                val recent = runCatching { rpc.fetchRecentAlbums(40, scope = LibrarySourceScope.LOCAL_ONLY) }.getOrElse { emptyList() }
                recent.map { a ->
                    AutoMenuCodec.AutoNodeSpec(
                        mediaId = "${AutoMenuCodec.PLAY_ALBUM}${a.id}",
                        title = a.title,
                        subtitle = listOfNotNull(
                            a.artist.takeIf { it.isNotBlank() },
                            a.year.takeIf { it > 0 }?.toString()
                        ).joinToString(" · "),
                        imageUrl = a.imagePath ?: "local://tile/library",
                        isBrowsable = false,
                        isPlayable = true,
                        mediaType = MediaMetadata.MEDIA_TYPE_ALBUM,
                        styleHint = AutoMenuCodec.STYLE_GRID
                    )
                }
            }

            parentId == AutoMenuCodec.FOLDER_LOCAL_ARTISTS_AZ -> {
                val artists = getLocalArtistsCached()
                val counts = LinkedHashMap<String, Int>()
                for (a in artists) {
                    counts[a.bucketLetter] = (counts[a.bucketLetter] ?: 0) + 1
                }
                AutoMenuCodec.buildLetterBucketNodes(
                    prefix = AutoMenuCodec.PREFIX_LOCAL_ARTIST_BUCKET,
                    countsByLetter = counts,
                    formatCount = strings.formatArtistCount
                )
            }

            parentId.startsWith(AutoMenuCodec.PREFIX_LOCAL_ARTIST_BUCKET) -> {
                val letter = parentId.removePrefix(AutoMenuCodec.PREFIX_LOCAL_ARTIST_BUCKET)
                AutoMenuCodec.buildLocalArtistsForLetterNodes(getLocalArtistsCached(), letter, strings = strings)
            }

            parentId.startsWith(AutoMenuCodec.PREFIX_LOCAL_ARTIST) -> {
                val fields = AutoMenuCodec.decodeTuple(
                    parentId.removePrefix(AutoMenuCodec.PREFIX_LOCAL_ARTIST),
                    expectedMinParts = 2
                ) ?: return emptyList()
                val detail = rpc.fetchArtistDetail(fields[0], fields[1], scope = LibrarySourceScope.LOCAL_ONLY)
                detail.albums.map { alb ->
                    AutoMenuCodec.AutoNodeSpec(
                        mediaId = "${AutoMenuCodec.PLAY_ALBUM}${alb.id}",
                        title = alb.title,
                        subtitle = listOfNotNull(
                            alb.artist.takeIf { it.isNotBlank() },
                            alb.year.takeIf { it > 0 }?.toString()
                        ).joinToString(" · "),
                        imageUrl = alb.imagePath ?: "local://tile/library",
                        isBrowsable = false,
                        isPlayable = true,
                        mediaType = MediaMetadata.MEDIA_TYPE_ALBUM,
                        styleHint = AutoMenuCodec.STYLE_GRID
                    )
                }
            }

            parentId == AutoMenuCodec.FOLDER_LOCAL_ALBUMS_AZ -> {
                val albums = getLocalAlbumsCached()
                val counts = LinkedHashMap<String, Int>()
                for (alb in albums) {
                    val l = LyrionFormatters.normalizeIndexLetter(alb.title)
                    counts[l] = (counts[l] ?: 0) + 1
                }
                AutoMenuCodec.buildLetterBucketNodes(
                    prefix = AutoMenuCodec.PREFIX_LOCAL_ALBUM_BUCKET,
                    countsByLetter = counts,
                    formatCount = strings.formatAlbumCount
                )
            }

            parentId == AutoMenuCodec.FOLDER_ROON_LISTEN_LATER -> {
                val llState = runCatching { rpc.fetchListenLater(refresh = false) }.getOrNull()
                AutoMenuCodec.buildListenLaterRootNodes(llState?.items.orEmpty(), strings = strings)
            }

            parentId == AutoMenuCodec.FOLDER_TIDAL_LATEST -> {
                val albums = rpc.fetchRecentAlbums(AutoMenuCodec.TIDAL_LATEST_COUNT, scope = LibrarySourceScope.TIDAL_ONLY)
                AutoMenuCodec.buildTidalLatestNodes(albums, strings = strings)
            }

            parentId.startsWith(AutoMenuCodec.PREFIX_LOCAL_ALBUM_BUCKET) -> {
                val letter = parentId.removePrefix(AutoMenuCodec.PREFIX_LOCAL_ALBUM_BUCKET)
                AutoMenuCodec.buildLocalAlbumsForLetterNodes(getLocalAlbumsCached(), letter, strings = strings)
            }

            parentId == AutoMenuCodec.FOLDER_RECENT_ALBUMS -> {
                val defaultScope = if (tidalSupport.isAvailable) LibrarySourceScope.TIDAL_ONLY else LibrarySourceScope.ALL
                val albums = rpc.fetchRecentAlbums(30, scope = defaultScope)
                albums.map { a ->
                    AutoMenuCodec.AutoNodeSpec(
                        mediaId = "${AutoMenuCodec.PLAY_ALBUM}${a.id}",
                        title = a.title,
                        subtitle = a.artist,
                        imageUrl = a.imagePath,
                        isBrowsable = false,
                        isPlayable = true,
                        mediaType = MediaMetadata.MEDIA_TYPE_ALBUM,
                        styleHint = AutoMenuCodec.STYLE_GRID
                    )
                }
            }

            parentId.startsWith(AutoMenuCodec.PREFIX_NRK_PAGE) -> {
                val fields = AutoMenuCodec.decodeTuple(
                    parentId.removePrefix(AutoMenuCodec.PREFIX_NRK_PAGE),
                    expectedMinParts = 1
                ) ?: return emptyList()
                val pageItems = rpc.fetchNrkPageItems(fields[0])
                pageItems.take(40).mapNotNull { item -> mapNrkPageItem(item, strings) }
            }

            parentId.startsWith(AutoMenuCodec.PREFIX_NRK_SERIES) -> {
                val ref = parentId.removePrefix(AutoMenuCodec.PREFIX_NRK_SERIES)
                val detail = rpc.fetchNrkSeries(ref)
                val out = mutableListOf<AutoMenuCodec.AutoNodeSpec>()
                out.add(
                    AutoMenuCodec.AutoNodeSpec(
                        mediaId = "${AutoMenuCodec.PLAY_NRK_LATEST}$ref",
                        title = strings.playLatestEpisode,
                        subtitle = detail.title,
                        imageUrl = detail.imagePath ?: "local://tile/nrk",
                        isBrowsable = false,
                        isPlayable = true,
                        mediaType = MediaMetadata.MEDIA_TYPE_PODCAST_EPISODE,
                        styleHint = AutoMenuCodec.STYLE_LIST,
                        groupTitle = detail.title
                    )
                )
                for (ep in detail.episodes.take(30)) {
                    if (ep.id.isBlank()) continue
                    val sub = listOf(ep.subtitle, ep.date).filter { it.isNotBlank() }.joinToString(" · ")
                    out.add(
                        AutoMenuCodec.AutoNodeSpec(
                            mediaId = "${AutoMenuCodec.PLAY_NRK_EP}${AutoMenuCodec.encodeTuple(ep.podRef, ep.id)}",
                            title = ep.title,
                            subtitle = sub,
                            imageUrl = ep.imagePath ?: detail.imagePath ?: "local://tile/nrk",
                            isBrowsable = false,
                            isPlayable = true,
                            mediaType = MediaMetadata.MEDIA_TYPE_PODCAST_EPISODE,
                            styleHint = AutoMenuCodec.STYLE_LIST,
                            groupTitle = strings.episodes
                        )
                    )
                }
                out
            }

            parentId.startsWith(AutoMenuCodec.PREFIX_PC_SUB) -> {
                val fields = AutoMenuCodec.decodeTuple(
                    parentId.removePrefix(AutoMenuCodec.PREFIX_PC_SUB),
                    expectedMinParts = 2
                ) ?: return emptyList()
                val eps = rpc.fetchPocketPodcastEpisodes(vMac, podcastUuid = fields[0], fallbackPodcastTitle = fields[1])
                eps.take(30).map { ep ->
                    AutoMenuCodec.buildPocketEpisodeSpec(ep, groupTitle = fields[1], strings = strings)
                }
            }

            parentId.startsWith(AutoMenuCodec.PREFIX_XML_FOLDER) -> {
                val fields = AutoMenuCodec.decodeTuple(
                    parentId.removePrefix(AutoMenuCodec.PREFIX_XML_FOLDER),
                    expectedMinParts = 2
                ) ?: return emptyList()
                val cmd = fields[0]
                val itemId = fields[1].ifBlank { null }
                val items = rpc.browseXmlItems(browseMac, cmd, itemId = itemId, search = null)
                items.take(40).mapNotNull { bi ->
                    if (bi.id.isBlank()) return@mapNotNull null
                    val playableOnly = bi.isAudio && !bi.hasItems
                    if (playableOnly) {
                        val directUrl = bi.url?.trim().orEmpty()
                        val resolvedMediaId = when {
                            directUrl.startsWith("trmstorytel://", ignoreCase = true) -> {
                                val seg = directUrl.substringAfterLast('/').trim()
                                if (seg.isBlank() || seg.equals("resume", ignoreCase = true)) {
                                    AutoMenuCodec.PLAY_ST_RESUME
                                } else {
                                    "${AutoMenuCodec.PLAY_ST_BOOK}$seg"
                                }
                            }
                            directUrl.startsWith("radioparadise://", ignoreCase = true) ||
                                directUrl.startsWith("trmpc://", ignoreCase = true) ||
                                directUrl.startsWith("trmnrk://", ignoreCase = true) -> {
                                "${AutoMenuCodec.PLAY_DIRECT_URL}${AutoMenuCodec.encodeTuple(directUrl, bi.name)}"
                            }
                            else -> "${AutoMenuCodec.PLAY_XML}${AutoMenuCodec.encodeTuple(cmd, bi.id)}"
                        }
                        AutoMenuCodec.AutoNodeSpec(
                            mediaId = resolvedMediaId,
                            title = bi.name,
                            subtitle = bi.subtitle,
                            imageUrl = bi.imagePath,
                            isBrowsable = false,
                            isPlayable = true,
                            mediaType = if (cmd == "trmstorytel") MediaMetadata.MEDIA_TYPE_AUDIO_BOOK else MediaMetadata.MEDIA_TYPE_MUSIC,
                            styleHint = AutoMenuCodec.STYLE_LIST
                        )
                    } else if (bi.hasItems) {
                        AutoMenuCodec.AutoNodeSpec(
                            mediaId = "${AutoMenuCodec.PREFIX_XML_FOLDER}${AutoMenuCodec.encodeTuple(cmd, bi.id)}",
                            title = bi.name,
                            subtitle = bi.subtitle,
                            imageUrl = bi.imagePath,
                            isBrowsable = true,
                            isPlayable = false,
                            mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS,
                            styleHint = AutoMenuCodec.STYLE_GRID
                        )
                    } else {
                        null
                    }
                }
            }

            else -> emptyList()
        }
        Log.i(TAG_AUTO, "fetchChildrenLive('$parentId') -> ${result?.size ?: 0} items in ${SystemClock.elapsedRealtime() - startMs} ms")
        return result
    }

    private fun fetchStreamingServiceFolder(
        serviceTitle: String,
        matcher: (LyrionAppEntry) -> Boolean,
        browseMac: String,
        fallbackIconUrl: String,
        strings: AutoMenuStrings
    ): List<AutoMenuCodec.AutoNodeSpec> {
        val appsFut = parallelFetchExecutor.submit(Callable { getMusicAppsFast(browseMac) })
        val favsFut = parallelFetchExecutor.submit(Callable {
            runCatching { rpc.browseXmlItems(browseMac, "favorites") }.getOrElse { emptyList() }
        })
        val albumsFut = parallelFetchExecutor.submit(Callable {
            runCatching { rpc.fetchRecentAlbums(8, scope = LibrarySourceScope.LOCAL_ONLY) }.getOrElse { emptyList() }
        })
        val apps = runCatching { appsFut.get(8, TimeUnit.SECONDS) }.getOrElse { emptyList() }
        val app = apps.firstOrNull(matcher)
        val appItems = if (app != null && app.cmd.isNotBlank()) {
            runCatching { rpc.browseXmlItems(browseMac, app.cmd, itemId = null, search = null) }
                .getOrElse { emptyList() }
        } else {
            emptyList()
        }
        val albums = runCatching { albumsFut.get(8, TimeUnit.SECONDS) }.getOrElse { emptyList() }
        val favs = runCatching { favsFut.get(8, TimeUnit.SECONDS) }.getOrElse { emptyList() }
        return AutoMenuCodec.buildStreamingServiceNodes(
            serviceTitle = serviceTitle,
            cmd = app?.cmd,
            items = appItems,
            recentAlbums = albums,
            fallbackIconUrl = fallbackIconUrl,
            favorites = if (appItems.isEmpty()) favs else emptyList(),
            strings = strings
        )
    }

    private fun mapNrkPageItem(item: NrkPageItem, strings: AutoMenuStrings): AutoMenuCodec.AutoNodeSpec? {
        if (item.id.isBlank()) return null
        return when (item.kind.trim().lowercase()) {
            "channel" -> AutoMenuCodec.AutoNodeSpec(
                mediaId = "${AutoMenuCodec.PLAY_NRK_LIVE}${item.id}",
                title = item.title,
                subtitle = item.section.ifBlank { strings.nrkLive },
                imageUrl = item.imagePath ?: "local://tile/${AutoTileArtworkGenerator.slugForNrkChannel(item.id)}",
                isBrowsable = false,
                isPlayable = true,
                mediaType = MediaMetadata.MEDIA_TYPE_RADIO_STATION,
                styleHint = AutoMenuCodec.STYLE_GRID,
                groupTitle = item.section.ifBlank { strings.liveChannels }
            )
            "episode" -> AutoMenuCodec.AutoNodeSpec(
                mediaId = "${AutoMenuCodec.PLAY_NRK_EP}${AutoMenuCodec.encodeTuple("", item.id)}",
                title = item.title,
                subtitle = item.section.ifBlank { strings.nrkEpisode },
                imageUrl = item.imagePath ?: "local://tile/nrk",
                isBrowsable = false,
                isPlayable = true,
                mediaType = MediaMetadata.MEDIA_TYPE_PODCAST_EPISODE,
                styleHint = AutoMenuCodec.STYLE_LIST,
                groupTitle = item.section.ifBlank { strings.episodes }
            )
            else -> {
                val ref = if (!item.id.startsWith("serie:")) "serie:${item.id}" else item.id
                AutoMenuCodec.AutoNodeSpec(
                    mediaId = "${AutoMenuCodec.PREFIX_NRK_SERIES}$ref",
                    title = item.title,
                    subtitle = item.section.ifBlank { strings.nrkPodcasts },
                    imageUrl = item.imagePath ?: "local://tile/nrk",
                    isBrowsable = true,
                    isPlayable = false,
                    mediaType = MediaMetadata.MEDIA_TYPE_PODCAST,
                    styleHint = AutoMenuCodec.STYLE_GRID,
                    groupTitle = item.section.ifBlank { strings.series }
                )
            }
        }
    }

    private fun fetchChildrenSpecsForNrkRoot(
        vMac: String,
        folderId: String,
        strings: AutoMenuStrings
    ): List<AutoMenuCodec.AutoNodeSpec> {
        val favsFut = parallelFetchExecutor.submit(Callable {
            runCatching { rpc.fetchNrkFavorites() }.getOrElse { emptyList() }
        })
        val boardFut = parallelFetchExecutor.submit(Callable {
            runCatching { rpc.fetchBoard(vMac).second }.getOrElse { emptyList() }
        })
        val chanFut = parallelFetchExecutor.submit(Callable {
            runCatching { rpc.fetchNrkChannels() }.getOrElse { emptyList() }
        })
        val catFut = parallelFetchExecutor.submit(Callable {
            runCatching { rpc.fetchNrkCategoryPages() }.getOrElse { emptyList() }
        })
        val favs = runCatching { favsFut.get(12, TimeUnit.SECONDS) }.getOrElse { emptyList() }
        val board = runCatching { boardFut.get(12, TimeUnit.SECONDS) }.getOrElse { emptyList() }
        val baseChannels = runCatching { chanFut.get(12, TimeUnit.SECONDS) }.getOrElse { emptyList() }
        val channels = rpc.withCachedNrkEpg(baseChannels)
        val cats = runCatching { catFut.get(12, TimeUnit.SECONDS) }.getOrElse { emptyList() }
        scheduleAsyncNrkTileEnrichmentIfNeeded(folderId, favs + board)
        if (folderId != AutoMenuCodec.FOLDER_NRK_PODS) {
            scheduleAsyncNrkEpgIfNeeded(folderId, AutoMenuCodec.shownNrkLiveChannelIds(favs + board, baseChannels))
        }
        return AutoMenuCodec.buildNrkRootNodes(favs, board, channels, cats, strings = strings)
    }

    /** The channel list is shown at once. Programme titles are downloaded afterwards, and then the folder is updated. */
    private fun scheduleAsyncNrkEpgIfNeeded(folderId: String, channelIds: List<String>) {
        if (channelIds.all { rpc.isNrkEpgSettled(it) } || !nrkEpgInFlight.compareAndSet(false, true)) return
        backgroundRefreshExecutor.execute {
            try {
                runCatching { rpc.loadNrkEpg(channelIds) }
                if (channelIds.any { rpc.nrkLiveEpg(it) != null }) {
                    refreshFolderInBackground(folderId, notifyOnDiff = true)
                }
            } finally {
                nrkEpgInFlight.set(false)
            }
        }
    }

    private fun scheduleAsyncNrkTileEnrichmentIfNeeded(folderId: String, tiles: List<BoardTile>) {
        val missing = tiles.filter { tile ->
            (tile.kind == "nrk_pod" || tile.kind == "nrk_series") &&
                tile.ref.isNotBlank() &&
                (tile.imagePath.isNullOrBlank() || tile.imagePath.endsWith("/nrk.png"))
        }
        if (missing.isEmpty() || nrkEnrichInFlight) return
        nrkEnrichInFlight = true
        backgroundRefreshExecutor.execute {
            try {
                var resolvedAny = false
                for (tile in missing.take(8)) {
                    if (rpc.resolveNrkPodImage(tile.ref) != null) {
                        resolvedAny = true
                    }
                }
                if (resolvedAny) {
                    refreshFolderInBackground(folderId, notifyOnDiff = true)
                }
            } finally {
                nrkEnrichInFlight = false
            }
        }
    }

    private fun searchNodes(query: String): List<AutoMenuCodec.AutoNodeSpec> {
        val strings = currentStrings()
        val out = mutableListOf<AutoMenuCodec.AutoNodeSpec>()
        val nrkHits = runCatching { rpc.searchNrk(query) }.getOrElse { emptyList() }
        for (hit in nrkHits.take(12)) {
            when (hit.kind) {
                "channel" -> out.add(
                    AutoMenuCodec.AutoNodeSpec(
                        mediaId = "${AutoMenuCodec.PLAY_NRK_LIVE}${hit.id}",
                        title = hit.title,
                        subtitle = hit.subtitle.ifBlank { strings.nrkLive },
                        imageUrl = "local://tile/${AutoTileArtworkGenerator.slugForNrkChannel(hit.id)}",
                        isBrowsable = false,
                        isPlayable = true,
                        mediaType = MediaMetadata.MEDIA_TYPE_RADIO_STATION,
                        styleHint = AutoMenuCodec.STYLE_LIST
                    )
                )
                "episode" -> out.add(
                    AutoMenuCodec.AutoNodeSpec(
                        mediaId = "${AutoMenuCodec.PLAY_NRK_EP}${AutoMenuCodec.encodeTuple("", hit.id)}",
                        title = hit.title,
                        subtitle = hit.subtitle.ifBlank { strings.nrkEpisode },
                        imageUrl = hit.imagePath ?: "local://tile/nrk",
                        isBrowsable = false,
                        isPlayable = true,
                        mediaType = MediaMetadata.MEDIA_TYPE_PODCAST_EPISODE,
                        styleHint = AutoMenuCodec.STYLE_LIST
                    )
                )
                else -> {
                    val ref = if (hit.kind == "series") "serie:${hit.id}" else hit.id
                    out.add(
                        AutoMenuCodec.AutoNodeSpec(
                            mediaId = "${AutoMenuCodec.PREFIX_NRK_SERIES}$ref",
                            title = hit.title,
                            subtitle = hit.subtitle.ifBlank { strings.nrkPodcasts },
                            imageUrl = hit.imagePath ?: "local://tile/nrk",
                            isBrowsable = true,
                            isPlayable = false,
                            mediaType = MediaMetadata.MEDIA_TYPE_PODCAST,
                            styleHint = AutoMenuCodec.STYLE_GRID
                        )
                    )
                }
            }
        }
        val albums = runCatching { rpc.fetchRecentAlbums(8, query, scope = LibrarySourceScope.ALL) }.getOrElse { emptyList() }
        for (a in albums) {
            out.add(
                AutoMenuCodec.AutoNodeSpec(
                    mediaId = "${AutoMenuCodec.PLAY_ALBUM}${a.id}",
                    title = a.title,
                    subtitle = a.artist,
                    imageUrl = a.imagePath,
                    isBrowsable = false,
                    isPlayable = true,
                    mediaType = MediaMetadata.MEDIA_TYPE_ALBUM,
                    styleHint = AutoMenuCodec.STYLE_LIST
                )
            )
        }
        return out
    }

    private fun fetchStorytelForYouFolder(
        category: String,
        browseMac: String,
        strings: AutoMenuStrings
    ): List<AutoMenuCodec.AutoNodeSpec> {
        val topItems = runCatching { rpc.browseXmlItems(browseMac, "trmstorytel") }.getOrElse { emptyList() }
        if (topItems.isEmpty()) return emptyList()
        val out = mutableListOf<AutoMenuCodec.AutoNodeSpec>()
        val seenNames = HashSet<String>()

        fun addFolderItem(bi: BrowserItem, groupTitle: String) {
            if (bi.id.isBlank() || !bi.hasItems) return
            val key = bi.name.trim().lowercase()
            if (!seenNames.add(key)) return
            out.add(
                AutoMenuCodec.AutoNodeSpec(
                    mediaId = "${AutoMenuCodec.PREFIX_XML_FOLDER}${AutoMenuCodec.encodeTuple("trmstorytel", bi.id)}",
                    title = bi.name,
                    subtitle = bi.subtitle.ifBlank { "Storytel" },
                    imageUrl = bi.imagePath ?: "local://tile/storytel",
                    isBrowsable = true,
                    isPlayable = false,
                    mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_AUDIO_BOOKS,
                    styleHint = AutoMenuCodec.STYLE_LIST,
                    groupTitle = groupTitle,
                    childrenBrowsableStyle = AutoMenuCodec.STYLE_LIST,
                    childrenPlayableStyle = AutoMenuCodec.STYLE_LIST
                )
            )
        }

        fun addBookItem(bi: BrowserItem, groupTitle: String) {
            if (bi.id.isBlank()) return
            val directUrl = bi.url?.trim().orEmpty()
            val bookId = if (directUrl.startsWith("trmstorytel://", ignoreCase = true)) {
                directUrl.substringAfterLast('/').trim()
            } else {
                ""
            }
            val playable = bi.isAudio && !bi.hasItems
            val mediaId = when {
                playable && bookId.isNotBlank() && !bookId.equals("resume", ignoreCase = true) ->
                    "${AutoMenuCodec.PLAY_ST_BOOK}$bookId"
                playable ->
                    "${AutoMenuCodec.PLAY_XML}${AutoMenuCodec.encodeTuple("trmstorytel", bi.id)}"
                else ->
                    "${AutoMenuCodec.PREFIX_XML_FOLDER}${AutoMenuCodec.encodeTuple("trmstorytel", bi.id)}"
            }
            out.add(
                AutoMenuCodec.AutoNodeSpec(
                    mediaId = mediaId,
                    title = bi.name,
                    subtitle = bi.subtitle.ifBlank { "Storytel" },
                    imageUrl = bi.imagePath ?: "local://tile/storytel",
                    isBrowsable = !playable,
                    isPlayable = playable,
                    mediaType = if (playable) MediaMetadata.MEDIA_TYPE_AUDIO_BOOK else MediaMetadata.MEDIA_TYPE_FOLDER_AUDIO_BOOKS,
                    styleHint = AutoMenuCodec.STYLE_LIST,
                    groupTitle = groupTitle,
                    childrenBrowsableStyle = AutoMenuCodec.STYLE_LIST,
                    childrenPlayableStyle = AutoMenuCodec.STYLE_LIST
                )
            )
        }

        when (category) {
            "adult" -> {
                for (bi in topItems) {
                    if (!bi.hasItems || bi.id.isBlank()) continue
                    val low = bi.name.trim().lowercase()
                    if (low.startsWith("søk") ||
                        low == "lytt videre" ||
                        low == "finn en bok" ||
                        low == "bokhylla" ||
                        low.startsWith("sjangre") ||
                        low.contains("barn") ||
                        low.contains("kids") ||
                        low.contains("ungdom") ||
                        low.contains("teen")
                    ) {
                        continue
                    }
                    addFolderItem(bi, strings.stForYouAdult)
                }
            }

            "youth" -> {
                val genresFolder = topItems.firstOrNull {
                    it.hasItems && it.name.trim().lowercase().startsWith("sjangre")
                }
                val directYouth = topItems.firstOrNull {
                    val low = it.name.trim().lowercase()
                    it.hasItems && (low.contains("ungdom") || low.contains("teen"))
                }
                val youthSub = directYouth ?: genresFolder?.let { gf ->
                    runCatching { rpc.browseXmlItems(browseMac, "trmstorytel", gf.id) }
                        .getOrElse { emptyList() }
                        .firstOrNull {
                            val low = it.name.trim().lowercase()
                            it.hasItems && (low.contains("ungdom") || low.contains("teen"))
                        }
                }
                if (youthSub != null) {
                    val subLists = runCatching { rpc.browseXmlItems(browseMac, "trmstorytel", youthSub.id) }
                        .getOrElse { emptyList() }
                    for (item in subLists) {
                        if (item.hasItems) addFolderItem(item, strings.stYouthLists) else addBookItem(item, strings.stYouthLists)
                    }
                }
                val finnBok = topItems.firstOrNull {
                    it.hasItems && it.name.trim().lowercase() == "finn en bok"
                }
                if (finnBok != null) {
                    val genres = runCatching { rpc.browseXmlItems(browseMac, "trmstorytel", finnBok.id) }
                        .getOrElse { emptyList() }
                    val youthGenre = genres.firstOrNull {
                        it.hasItems && it.name.trim().lowercase().contains("ungdom")
                    }
                    if (youthGenre != null) {
                        val entries = runCatching { rpc.browseXmlItems(browseMac, "trmstorytel", youthGenre.id) }
                            .getOrElse { emptyList() }
                        val filtered = entries.filterNot {
                            val low = it.name.trim().lowercase()
                            low.startsWith("alle lengder") ||
                                low == "norsk" || low == "engelsk" || low == "alle språk" ||
                                low == "mest populære" || low == "nyeste" || low == "best vurdert"
                        }
                        for (book in filtered.take(20)) {
                            addBookItem(book, strings.stPopularYouthBooks)
                        }
                    }
                }
            }

            "kids" -> {
                for (bi in topItems) {
                    if (!bi.hasItems || bi.id.isBlank()) continue
                    val low = bi.name.trim().lowercase()
                    if (low == "barnebøker for deg" ||
                        low == "populære barn" ||
                        low == "barn" ||
                        low == "barnebøker"
                    ) {
                        addFolderItem(bi, strings.stForKids)
                    }
                }
                val kidsMore = topItems.firstOrNull {
                    it.hasItems && it.name.trim().lowercase() == "flere barnelister"
                }
                if (kidsMore != null) {
                    val moreItems = runCatching { rpc.browseXmlItems(browseMac, "trmstorytel", kidsMore.id) }
                        .getOrElse { emptyList() }
                    for (item in moreItems) {
                        if (item.hasItems) addFolderItem(item, strings.stMoreKidsLists) else addBookItem(item, strings.stMoreKidsLists)
                    }
                }
            }
        }
        return out
    }

    private fun resolveVirtualMac(): String = keyManager.getOrCreateIdentity().virtualMac

    private fun resolveBrowseMacFast(virtualMac: String): String {
        val now = SystemClock.elapsedRealtime()
        val cached = cachedBrowseMac
        if (cached.isNotBlank() && now - cachedBrowseMacAtMs < BROWSE_MAC_TTL_MS) {
            return cached
        }
        val players = runCatching { rpc.fetchPlayers() }.getOrElse { emptyList() }
        val selfConnected = players.firstOrNull { it.id.equals(virtualMac, ignoreCase = true) && it.connected }?.id
        val chosen = selfConnected
            ?: players.filter { it.connected }.take(4).firstOrNull { !rpc.isRestrictedBrowsePlayer(it.id) }?.id
            ?: players.take(4).firstOrNull { !rpc.isRestrictedBrowsePlayer(it.id) }?.id
            ?: players.firstOrNull { it.connected }?.id
            ?: players.firstOrNull()?.id
            ?: virtualMac
        if (chosen.isNotBlank()) {
            cachedBrowseMac = chosen
            cachedBrowseMacAtMs = now
        }
        return chosen
    }

    private fun getMusicAppsFast(browseMac: String): List<LyrionAppEntry> {
        val now = SystemClock.elapsedRealtime()
        val cached = cachedMusicApps
        if (cached.isNotEmpty() && now - cachedMusicAppsAtMs < MUSIC_APPS_TTL_MS) {
            return cached
        }
        val fresh = runCatching { rpc.fetchMusicApps(browseMac) }.getOrElse { emptyList() }
        if (fresh.isNotEmpty()) {
            cachedMusicApps = fresh
            cachedMusicAppsAtMs = now
            return fresh
        }
        return cached
    }

    private fun isTunnelReadyNow(): Boolean {
        val st = tunnelManager.currentState()
        return st is TunnelState.ConnectedLan || st is TunnelState.ConnectedSsh
    }

    private fun awaitTunnelReady(timeoutMs: Long): Boolean {
        if (isTunnelReadyNow()) return true
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val st = tunnelManager.currentState()
            if (st is TunnelState.ConnectedLan || st is TunnelState.ConnectedSsh) return true
            if (st is TunnelState.AuthFailed || st is TunnelState.HostKeyMismatch || st is TunnelState.PortConflict) {
                return false
            }
            runCatching { Thread.sleep(150L) }
        }
        return isTunnelReadyNow()
    }

    private fun rememberNodes(nodes: List<AutoMenuCodec.AutoNodeSpec>) {
        for (n in nodes) {
            knownNodesById[n.mediaId] = n
        }
    }

    private fun slicePage(
        items: List<AutoMenuCodec.AutoNodeSpec>,
        page: Int,
        pageSize: Int
    ): List<AutoMenuCodec.AutoNodeSpec> {
        if (items.isEmpty()) return emptyList()
        if (pageSize <= 0 || page < 0) return items
        val from = (page.toLong() * pageSize.toLong()).coerceAtLeast(0L)
        if (from >= items.size) return emptyList()
        val to = (from + pageSize.toLong()).coerceAtMost(items.size.toLong()).toInt()
        return items.subList(from.toInt(), to)
    }

    private fun readPrefList(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        val out = mutableListOf<String>()
        for (i in 0 until arr.length()) {
            val s = arr.optString(i, "").trim()
            if (s.isNotEmpty()) out.add(s)
        }
        return out
    }

    private fun loadCacheFromDisk() {
        ensureLanguageCurrent(notifySession = false)
        if (!cacheFile.isFile) return
        val raw = runCatching { cacheFile.readText(StandardCharsets.UTF_8) }.getOrNull().orEmpty()
        if (raw.isEmpty()) return
        val parsed = AutoMenuCodec.deserializeCache(raw, expectedLanguageTag = activeLanguageTag)
        if (parsed.isEmpty()) {
            synchronized(diskWriteLock) {
                runCatching {
                    if (cacheFile.exists()) cacheFile.delete()
                }
            }
            return
        }
        for ((k, v) in parsed) {
            folderCache[k] = v
            rememberNodes(v.items)
        }
    }

    private fun saveCacheToDisk() {
        synchronized(diskWriteLock) {
            val snapshot = LinkedHashMap<String, AutoMenuCodec.CachedAutoFolder>()
            for (id in AutoMenuCodec.DISK_CACHED_FOLDER_IDS) {
                folderCache[id]?.let { snapshot[id] = it }
            }
            val extraEntries = folderCache.entries
                .filter { it.key !in snapshot && it.value.items.isNotEmpty() }
                .sortedByDescending { it.value.savedAtEpochMs }
            for (e in extraEntries) {
                if (snapshot.size >= MAX_PERSISTED_FOLDERS) break
                snapshot[e.key] = e.value
            }
            if (snapshot.isEmpty()) return
            runCatching {
                val text = AutoMenuCodec.serializeCache(snapshot, languageTag = activeLanguageTag)
                if (text.length > MAX_CACHE_FILE_BYTES) return
                val tmp = File(context.cacheDir, "$CACHE_FILE_NAME.tmp")
                tmp.writeText(text, StandardCharsets.UTF_8)
                if (!tmp.renameTo(cacheFile)) {
                    cacheFile.writeText(text, StandardCharsets.UTF_8)
                    tmp.delete()
                }
            }
        }
    }

    companion object {
        private const val TAG_AUTO = "TrmAuto"
        private const val STORYTEL_CHECK_KEY = "trm_check:storytel"
        private const val STORYTEL_CHECK_INTERVAL_MS = 300_000L
        private const val CACHE_FILE_NAME = "auto_menu_cache_v2.txt"
        private const val MAX_CACHE_FILE_BYTES = 768 * 1024
        private const val MAX_PERSISTED_FOLDERS = 40
        private const val MEMORY_FRESH_MS = 30_000L
        private const val PREWARM_STALE_MS = 120_000L
        private const val BROWSE_MAC_TTL_MS = 60_000L
        private const val MUSIC_APPS_TTL_MS = 120_000L

        private const val ROON_PREFS_NAME = "trm_roon_ui"
        private const val PREF_TILE_ORDER = "mobile_tile_order"
        private const val PREF_TILE_ARCHIVED = "mobile_archived_tiles"

        fun createCarBrowseExtras(): Bundle = Bundle().apply {
            putBoolean("android.media.browse.SEARCH_SUPPORTED", true)
            putBoolean("android.media.browse.CONTENT_STYLE_SUPPORTED", true)
            putInt(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_BROWSABLE, MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM)
            putInt(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_PLAYABLE, MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM)
        }
    }
}
