package no.trm.mobil.lyrion

import android.content.Context
import androidx.annotation.StringRes
import no.trm.mobil.R
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

data class LyrionPlayer(
    val id: String,
    val name: String,
    val model: String,
    val modelName: String,
    val connected: Boolean,
    val power: Boolean,
    val isPlaying: Boolean
)

data class ChapterItem(
    val title: String,
    val startSec: Int
)

data class QueueTrackItem(
    val index: Int,
    val title: String,
    val artist: String,
    val durationSec: Int,
    val imagePath: String?,
    val isCurrent: Boolean
)

/** Spill nå, spill neste (etter låten som spiller) eller legg sist i køen. */
enum class QueueMode(@StringRes val labelRes: Int, val playlistControlCmd: String, val xmlCmd: String) {
    PLAY(R.string.models_queue_play, "load", "play"),
    NEXT(R.string.models_queue_play_next, "insert", "insert"),
    END(R.string.models_queue_add, "add", "add")
}

enum class PreferredStreamingService(
    val wireValue: String,
    val displayName: String,
    val lyrionCmd: String,
    val appCmdHints: List<String> = listOf(lyrionCmd)
) {
    TIDAL("tidal", "TIDAL", "tidal", listOf("tidal")),
    SPOTIFY("spotty", "Spotify", "spotty", listOf("spotty", "spotify")),
    YOUTUBE_MUSIC("youtubemusic", "YouTube Music", "youtubemusic", listOf("youtubemusic", "ytmusic"));

    val id: String get() = wireValue

    companion object {
        fun fromWire(value: String?): PreferredStreamingService {
            val clean = value?.trim()?.lowercase().orEmpty()
            return entries.firstOrNull {
                it.wireValue == clean || it.lyrionCmd == clean || clean in it.appCmdHints
            } ?: TIDAL
        }

        fun fromId(raw: String?): PreferredStreamingService = fromWire(raw)
    }
}

data class AlbumTrack(
    val id: String,
    val trackNum: Int,
    val title: String,
    val artist: String,
    val durationSec: Int,
    val disc: Int = 1,
    val discCount: Int = 1,
    val formatBadge: String = "",
    val albumTitle: String = "",
    val albumId: String = "",
    val imagePath: String? = null,
    val trackId: String = id,
    val artistId: String = "",
    val isPlaying: Boolean = false
)

data class NowPlayingState(
    val mode: String = "stop", // play, pause, stop
    val power: Boolean = true,
    val volume: Int = 50,
    val maxVol: Int = 100,
    val title: String = IDLE_TITLE_SENTINEL,
    val subtitle: String = "",
    val artist: String = "",
    val album: String = "",
    val badge: String = "Lyrion",
    val source: String = "music", // music, storytel, pocket, nrk_live, nrk_prog, podcast
    val isLive: Boolean = false,
    val channel: String = "",
    val lagSec: Int = 0,
    val posSec: Int = 0,
    val durationSec: Int = 0,
    val artworkPath: String? = null,
    val fallbackArtworkPath: String? = null,
    val audioFormatLabel: String = "",
    val chapters: List<ChapterItem> = emptyList(),
    val queueIndex: Int = 0,
    val queueTotal: Int = 0,
    val queueTracks: List<QueueTrackItem> = emptyList(),
    val trackId: String = "",
    val albumId: String = "",
    val artistId: String = "",
    val year: Int = 0,
    val trackNum: String = "",
    val disc: String = "",
    val trackUrl: String = "",
    val bitrateLabel: String = "",
    val sampleRateLabel: String = "",
    val shuffleMode: Int = 0,
    val repeatMode: Int = 0,
    val sleepRemainingSec: Int = 0,
    val sleepSecondsRemaining: Int = sleepRemainingSec,
    val isFavorite: Boolean = false,
    val pocketEpisodeUuid: String = "",
    val podcastUuid: String = "",
    val podcastTitle: String = "",
    val storytelBookId: String = "",
    val bookId: String = storytelBookId,
    val syncedMacs: List<String> = emptyList(),
    val syncedPlayerNames: List<String> = emptyList(),
    val isLiveRadioSong: Boolean = false,
    val liveChannelName: String = "",
    val channelName: String = liveChannelName,
    val channelId: String = channel,
    val liveProgramTitle: String = "",
    val epgShowTitle: String = liveProgramTitle,
    val epgShowDescription: String = "",
    val epgTimeRange: String = "",
    val liveMusicTitle: String = "",
    val liveSongTitle: String = liveMusicTitle,
    val liveMusicArtist: String = "",
    val liveSongArtist: String = liveMusicArtist
) {
    companion object {
        const val IDLE_TITLE_SENTINEL = "Ingenting spilles"

        fun isIdleTitle(raw: String?): Boolean {
            val clean = raw?.trim().orEmpty()
            return clean.isEmpty() || clean == IDLE_TITLE_SENTINEL
        }
    }
}

data class TrackTechMeta(
    val bitrateLabel: String = "",
    val sampleRateLabel: String = "",
    val bitDepthLabel: String = "",
    val trackNum: String = "",
    val disc: String = ""
)

data class ArtistDetail(
    val name: String,
    val artistId: String = "",
    val albums: List<AlbumSummary> = emptyList(),
    val tracks: List<AlbumTrack> = emptyList(),
    val imagePath: String? = null
)

data class BoardTile(
    val kind: String,
    val ref: String = "",
    val acc: String = "",
    val url: String = "",
    val name: String,
    val sub: String = "",
    val colorHex: String = "",
    val imagePath: String? = null
) {
    fun stableKey(): String {
        if (kind == "resume_st" || kind == "resume_pc") return kind
        val r = ref.trim().lowercase()
        val u = url.trim()
        if (r.isEmpty() && u.isEmpty()) {
            return "$kind|${name.trim().lowercase()}"
        }
        return "$kind|$r|$u"
    }
}

data class DirectResumePreview(
    val id: String = "",
    val title: String = "",
    val subtitle: String = "",
    val imagePath: String? = null,
    val posSec: Int = 0,
    val durationSec: Int = 0,
    val needsAccountSelection: Boolean = false,
    /** The exact Pocket Casts episode behind the preview, so that a press starts what is shown. */
    val episode: PocketEpisode? = null
) {
    val hasContent: Boolean get() = title.isNotBlank()
    val progressFraction: Float
        get() = if (durationSec > 0 && posSec > 0) {
            (posSec.toFloat() / durationSec.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
}

data class StorytelBook(
    val id: String,
    val title: String,
    val author: String,
    val posSec: Int,
    val durationSec: Int,
    val imagePath: String?
)

/** Pocket Casts episode. [status]: 1=unplayed, 2=in_progress, 3=played, 0=unknown. */
data class PocketEpisode(
    val uuid: String,
    val podcastUuid: String,
    val title: String,
    val podcastTitle: String,
    val url: String,
    val posSec: Int,
    val durationSec: Int,
    val imagePath: String?,
    val published: String = "",
    val season: Int = 0,
    val episodeNumber: Int = 0,
    val episodeType: String = "",
    val starred: Boolean = false,
    val archived: Boolean = false,
    val status: Int = 0
)

enum class PocketUpNextOp(val rpcValue: String) {
    PLAY_NEXT("play_next"),
    PLAY_LAST("play_last"),
    REMOVE("remove"),
    MOVE("move"),
    REORDER("reorder"),
    CLEAR("clear")
}

data class PocketEpisodeDetails(
    val uuid: String,
    val podcastUuid: String,
    val title: String,
    val podcastTitle: String,
    val published: String,
    val durationSec: Int? = null,
    val posSec: Int? = null,
    val status: Int? = null,
    val starred: Boolean? = null,
    val archived: Boolean? = null,
    val imagePath: String = "",
    val showNotes: String = "",
    val hasShowNotes: Boolean = false,
    val chapters: List<ChapterItem> = emptyList()
)

data class PocketEpisodeStateResult(
    val ok: Boolean,
    val uuid: String,
    val podcastUuid: String,
    val status: Int,
    val posSec: Int,
    val starred: Boolean,
    val archived: Boolean
)

data class PocketSubscription(
    val uuid: String,
    val title: String,
    val author: String,
    val imagePath: String?,
    /** The place from drag and drop in the Pocket Casts app. Null when the server does not send it. */
    val sortPosition: Int? = null,
    /** The name of the service an extra podcast comes from, as the server gives it. Empty for Pocket Casts. */
    val serviceName: String = ""
)

/** Podcasts from other services than Pocket Casts, when the server collects them (`trm pod_list`). */
data class ExtraPodcasts(
    val podcasts: List<PocketSubscription> = emptyList(),
    /** What the person should know about services that did not answer, such as an expired login. */
    val problems: List<String> = emptyList()
) {
    companion object {
        private const val ID_PREFIX = "ext:"

        fun uuidFor(serverId: String): String = ID_PREFIX + serverId
        fun isExtra(podcastUuid: String): Boolean = podcastUuid.startsWith(ID_PREFIX)
        fun serverIdOf(podcastUuid: String): String = podcastUuid.removePrefix(ID_PREFIX)
    }
}

enum class PocketSortOrder(val rpcValue: String) {
    NEWEST("newest"),
    OLDEST("oldest"),
    SHORTEST("shortest"),
    LONGEST("longest"),
    TITLE("title");

    companion object {
        fun fromRpcValue(raw: String?): PocketSortOrder {
            val clean = raw?.trim()?.lowercase().orEmpty()
            return entries.firstOrNull { it.rpcValue == clean } ?: NEWEST
        }
    }
}

data class PocketPodcastDetail(
    val uuid: String,
    val title: String,
    val author: String,
    val description: String,
    val category: String,
    val episodeFrequency: String,
    val imagePath: String,
    val subscribed: Boolean,
    val defaultSort: PocketSortOrder,
    val totalEpisodes: Int,
    val unfilteredTotal: Int,
    val offset: Int,
    val limit: Int,
    val sort: PocketSortOrder,
    val hasMore: Boolean,
    val episodes: List<PocketEpisode>
)

data class PocketSearchPodcast(
    val uuid: String,
    val title: String,
    val author: String,
    val imagePath: String,
    val subscribed: Boolean
)

data class PocketSearchResults(
    val query: String,
    val podcasts: List<PocketSearchPodcast>,
    val episodes: List<PocketEpisode>
)

data class PocketDiscoverRegion(
    val code: String,
    val name: String
)

data class PocketDiscoverSection(
    val id: String,
    val title: String,
    val kind: String,
    val style: String,
    val sourceId: String
)

data class PocketDiscoverCategory(
    val id: Int,
    val name: String,
    val sourceId: String
)

data class PocketDiscoverIndex(
    val region: String,
    val regionName: String,
    val regions: List<PocketDiscoverRegion>,
    val sections: List<PocketDiscoverSection>,
    val categories: List<PocketDiscoverCategory>
)

data class PocketDiscoverItem(
    val itemType: String,
    val uuid: String,
    val podcastUuid: String,
    val podcastTitle: String,
    val title: String,
    val author: String,
    val description: String,
    val url: String,
    val durationSec: Int,
    val published: String,
    val imagePath: String,
    val subscribed: Boolean
)

data class PocketDiscoverListPage(
    val title: String,
    val subtitle: String,
    val description: String,
    val items: List<PocketDiscoverItem>,
    val total: Int,
    val offset: Int,
    val hasMore: Boolean
)

/**
 * Localizes fixed Pocket Casts Discover headings, parameterized patterns, categories, and regions
 * into Norwegian bokmål when [isNorwegian] is true. Unknown headings are always returned unchanged.
 */
object PocketDiscoverLocalizer {
    private val TOP_OF_YEAR_RE = Regex("""^top\s+(\d+)\s+of\s+(\d{4})$""", RegexOption.IGNORE_CASE)
    private val TOP_N_RE = Regex("""^top\s+(\d+)$""", RegexOption.IGNORE_CASE)
    private val BEST_OF_YEAR_RE = Regex("""^best\s+of\s+(\d{4})$""", RegexOption.IGNORE_CASE)
    private val POPULAR_IN_RE = Regex("""^popular\s+in\s+(.+)$""", RegexOption.IGNORE_CASE)
    private val MOST_POPULAR_IN_RE = Regex("""^most\s+popular\s+in\s+(.+)$""", RegexOption.IGNORE_CASE)
    private val LOVED_BY_RE = Regex("""^loved\s+by\s+listeners\s+of\s+(.+)$""", RegexOption.IGNORE_CASE)
    private val BECAUSE_YOU_LIKE_RE = Regex("""^because\s+you\s+like\s+(.+)$""", RegexOption.IGNORE_CASE)

    private val FIXED_HEADINGS_NO = mapOf(
        "featured" to "Utvalgte",
        "trending" to "Trender",
        "popular" to "Populært",
        "staff picks" to "Redaksjonens utvalgte",
        "you might like" to "Du vil kanskje like",
        "browse by category" to "Kategorier",
        "categories" to "Kategorier",
        "networks" to "Podkastnettverk",
        "podcast networks" to "Podkastnettverk",
        "new & noteworthy" to "Nytt og verdt å høre",
        "featured episodes" to "Utvalgte episoder",
        "fresh episodes" to "Utvalgte episoder"
    )

    private val CATEGORIES_NO = mapOf(
        "arts" to "Kunst",
        "business" to "Næringsliv",
        "comedy" to "Humor",
        "education" to "Utdanning",
        "leisure" to "Fritid",
        "government" to "Myndigheter",
        "health & fitness" to "Helse og trening",
        "health" to "Helse og trening",
        "kids & family" to "Barn og familie",
        "family" to "Barn og familie",
        "music" to "Musikk",
        "news" to "Nyheter",
        "religion & spirituality" to "Religion og livssyn",
        "spirituality" to "Religion og livssyn",
        "science" to "Vitenskap",
        "society & culture" to "Samfunn og kultur",
        "culture" to "Samfunn og kultur",
        "sports" to "Sport",
        "technology" to "Teknologi",
        "tv & film" to "TV og film",
        "fiction" to "Fiksjon",
        "history" to "Historie",
        "true crime" to "Krim"
    )

    private val REGIONS_BY_CODE_NO = mapOf(
        "at" to "Østerrike",
        "au" to "Australia",
        "be" to "Belgia",
        "br" to "Brasil",
        "ca" to "Canada",
        "ch" to "Sveits",
        "cn" to "Kina",
        "cz" to "Tsjekkia",
        "de" to "Tyskland",
        "dk" to "Danmark",
        "es" to "Spania",
        "fi" to "Finland",
        "fr" to "Frankrike",
        "gb" to "Storbritannia",
        "global" to "Hele verden",
        "hk" to "Hongkong",
        "ie" to "Irland",
        "il" to "Israel",
        "in" to "India",
        "it" to "Italia",
        "jp" to "Japan",
        "kr" to "Sør-Korea",
        "mx" to "Mexico",
        "nl" to "Nederland",
        "no" to "Norge",
        "nz" to "New Zealand",
        "ph" to "Filippinene",
        "pl" to "Polen",
        "pt" to "Portugal",
        "ru" to "Russland",
        "sa" to "Saudi-Arabia",
        "se" to "Sverige",
        "sg" to "Singapore",
        "tr" to "Tyrkia",
        "tw" to "Taiwan",
        "ua" to "Ukraina",
        "us" to "USA",
        "za" to "Sør-Afrika"
    )

    private val REGIONS_BY_NAME_NO = mapOf(
        "austria" to "Østerrike",
        "australia" to "Australia",
        "belgium" to "Belgia",
        "brazil" to "Brasil",
        "canada" to "Canada",
        "switzerland" to "Sveits",
        "china" to "Kina",
        "czech republic" to "Tsjekkia",
        "czechia" to "Tsjekkia",
        "germany" to "Tyskland",
        "denmark" to "Danmark",
        "spain" to "Spania",
        "finland" to "Finland",
        "france" to "Frankrike",
        "united kingdom" to "Storbritannia",
        "uk" to "Storbritannia",
        "great britain" to "Storbritannia",
        "worldwide" to "Hele verden",
        "global" to "Hele verden",
        "hong kong" to "Hongkong",
        "ireland" to "Irland",
        "israel" to "Israel",
        "india" to "India",
        "italy" to "Italia",
        "japan" to "Japan",
        "south korea" to "Sør-Korea",
        "korea" to "Sør-Korea",
        "mexico" to "Mexico",
        "netherlands" to "Nederland",
        "the netherlands" to "Nederland",
        "norway" to "Norge",
        "new zealand" to "New Zealand",
        "philippines" to "Filippinene",
        "poland" to "Polen",
        "portugal" to "Portugal",
        "russia" to "Russland",
        "saudi arabia" to "Saudi-Arabia",
        "sweden" to "Sverige",
        "singapore" to "Singapore",
        "turkey" to "Tyrkia",
        "türkiye" to "Tyrkia",
        "taiwan" to "Taiwan",
        "ukraine" to "Ukraina",
        "united states" to "USA",
        "united states of america" to "USA",
        "usa" to "USA",
        "us" to "USA",
        "south africa" to "Sør-Afrika"
    )

    private val INCOMPLETE_REC_HEADING_RE = Regex(
        """^(?:loved\s+by\s+listeners\s+of|because\s+you\s+like|likt\s+av\s+lyttere\s+(?:av|på)|fordi\s+du\s+liker)$""",
        RegexOption.IGNORE_CASE
    )

    fun isIncompleteRecommendationHeading(rawTitle: String): Boolean {
        val trimmed = rawTitle.trim()
        if (trimmed.isEmpty()) return false
        return INCOMPLETE_REC_HEADING_RE.matches(trimmed)
    }

    fun localizeHeading(rawTitle: String, isNorwegian: Boolean): String {
        if (!isNorwegian) return rawTitle
        val trimmed = rawTitle.trim()
        if (trimmed.isEmpty()) return rawTitle
        val low = trimmed.lowercase(java.util.Locale.ROOT)
        FIXED_HEADINGS_NO[low]?.let { return it }

        TOP_OF_YEAR_RE.matchEntire(trimmed)?.let { m ->
            return "Topp ${m.groupValues[1]} i ${m.groupValues[2]}"
        }
        TOP_N_RE.matchEntire(trimmed)?.let { m ->
            return "Topp ${m.groupValues[1]}"
        }
        BEST_OF_YEAR_RE.matchEntire(trimmed)?.let { m ->
            return "Det beste fra ${m.groupValues[1]}"
        }
        MOST_POPULAR_IN_RE.matchEntire(trimmed)?.let { m ->
            return "Mest populært i ${localizeCategory(m.groupValues[1].trim(), true)}"
        }
        POPULAR_IN_RE.matchEntire(trimmed)?.let { m ->
            return "Populært i ${localizeRegion("", m.groupValues[1].trim(), true)}"
        }
        LOVED_BY_RE.matchEntire(trimmed)?.let { m ->
            return "Likt av lyttere av ${m.groupValues[1].trim()}"
        }
        BECAUSE_YOU_LIKE_RE.matchEntire(trimmed)?.let { m ->
            return "Fordi du liker ${m.groupValues[1].trim()}"
        }
        CATEGORIES_NO[low]?.let { return it }
        return rawTitle
    }

    fun localizeCategory(rawName: String, isNorwegian: Boolean): String {
        if (!isNorwegian) return rawName
        val trimmed = rawName.trim()
        if (trimmed.isEmpty()) return rawName
        return CATEGORIES_NO[trimmed.lowercase(java.util.Locale.ROOT)] ?: rawName
    }

    fun localizeRegion(code: String, rawName: String, isNorwegian: Boolean): String {
        if (!isNorwegian) return rawName
        val cleanCode = code.trim().lowercase(java.util.Locale.ROOT)
        if (cleanCode.isNotEmpty()) {
            REGIONS_BY_CODE_NO[cleanCode]?.let { return it }
        }
        val trimmedName = rawName.trim()
        if (trimmedName.isNotEmpty()) {
            REGIONS_BY_NAME_NO[trimmedName.lowercase(java.util.Locale.ROOT)]?.let { return it }
        }
        return rawName
    }
}

data class PocketListPage<T>(
    val items: List<T>,
    val total: Int,
    val offset: Int,
    val hasMore: Boolean
)

data class PocketFolder(
    val uuid: String,
    val name: String,
    val color: Int = 0,
    val podcastCount: Int = 0,
    val sortPosition: Int = 0,
    val podcastsSortType: Int = 0,
    val imageUrl: String? = null
)

/**
 * 12-color palette (indices 0..11) for Pocket Casts folders, tuned for dark and light themes.
 */
object PocketFolderColors {
    private val DARK_COLORS = longArrayOf(
        0xFFE57373L,
        0xFFFFB74DL,
        0xFFFFD54FL,
        0xFF81C784L,
        0xFF4DB6ACL,
        0xFF4FC3F7L,
        0xFF7986CBL,
        0xFFBA68C8L,
        0xFFF06292L,
        0xFFA1887FL,
        0xFF90A4AEL,
        0xFFAAD576L
    )

    private val LIGHT_COLORS = longArrayOf(
        0xFFC62828L,
        0xFFEF6C00L,
        0xFFF9A825L,
        0xFF2E7D32L,
        0xFF00796BL,
        0xFF0277BDL,
        0xFF3949ABL,
        0xFF7B1FA2L,
        0xFFC2185BL,
        0xFF6D4C41L,
        0xFF546E7AL,
        0xFF558B2FL
    )

    fun argb(index: Int, dark: Boolean = true): Long {
        val palette = if (dark) DARK_COLORS else LIGHT_COLORS
        val safeIdx = ((index % palette.size) + palette.size) % palette.size
        return palette[safeIdx]
    }
}

data class PocketFoldersOverview(
    val hasPlus: Boolean,
    val tier: String,
    val folders: List<PocketFolder>,
    val rootPodcasts: List<PocketSubscription>
)

data class PocketFolderDetail(
    val folderUuid: String,
    val folderName: String,
    val color: Int,
    val podcasts: List<PocketSubscription>,
    val total: Int,
    val hasMore: Boolean
)

data class PocketPlaylistSummary(
    val uuid: String,
    val title: String,
    val manual: Boolean,
    val iconId: Int = 0,
    val sortType: Int = 0,
    val allPodcasts: Boolean = true,
    val starred: Boolean = false,
    val filterHours: Int = 0,
    val filterDuration: Boolean = false,
    val longerThan: Int = 20,
    val shorterThan: Int = 40,
    val downloadOnly: Boolean = false
)

data class PocketPlaylistDetail(
    val uuid: String,
    val title: String,
    val manual: Boolean,
    val episodes: List<PocketEpisode>,
    val total: Int,
    val hasMore: Boolean,
    val limited: Boolean = false,
    val scannedPodcasts: Int = 0,
    val totalPodcasts: Int = 0,
    val downloadOnly: Boolean = false
)

data class NrkChannel(
    val id: String,
    val name: String,
    val tag: String = "",
    val imagePath: String? = null,
    val currentProgram: String = "",
    val nextProgram: String = "",
    val currentTimeRange: String = "",
    val imageUrl: String? = imagePath,
    val programProgress: Float = 0f
)

data class NrkEpgEntry(
    val title: String,
    val description: String = "",
    val startIso: String = "",
    val endIso: String = "",
    val startLabel: String = "",
    val endLabel: String = "",
    val isCurrent: Boolean = false,
    val startEpochSec: Long = 0L,
    val endEpochSec: Long? = null,
    val startEpochMs: Long = startEpochSec * 1000L,
    val endEpochMs: Long = (endEpochSec ?: 0L) * 1000L
)

data class NrkChannelLiveEpg(
    val channelId: String,
    val currentProgram: String = "",
    val nextProgram: String = "",
    val currentTimeRange: String = "",
    val currentDescription: String = "",
    val programProgress: Float = 0f
)

typealias OpmlItem = BrowserItem
typealias NrkPodcast = NrkPageItem

/** The parts of the music information sheet. They are loaded side by side and shown as they arrive. */
enum class MusicInfoPart { BIOGRAPHY, ALBUM_REVIEW, LYRICS, TRACK_INFO }

data class MusicInfoBundle(
    val artistName: String = "",
    val albumTitle: String = "",
    val trackTitle: String = "",
    val biography: String? = null,
    val albumReview: String? = null,
    val lyrics: String? = null,
    val trackInfoItems: List<OpmlItem> = emptyList(),
    val pendingParts: Set<MusicInfoPart> = emptySet()
) {
    /** Takes over one loaded [part] from [loaded] and marks it as no longer pending. */
    fun withPart(part: MusicInfoPart, loaded: MusicInfoBundle): MusicInfoBundle {
        val done = copy(pendingParts = pendingParts - part)
        return when (part) {
            MusicInfoPart.BIOGRAPHY -> done.copy(biography = loaded.biography)
            MusicInfoPart.ALBUM_REVIEW -> done.copy(albumReview = loaded.albumReview)
            MusicInfoPart.LYRICS -> done.copy(lyrics = loaded.lyrics)
            MusicInfoPart.TRACK_INFO -> done.copy(trackInfoItems = loaded.trackInfoItems)
        }
    }

    val artist: String get() = artistName
    val album: String get() = albumTitle
    val title: String get() = trackTitle
}

data class NrkCategoryPage(
    val id: String,
    val title: String,
    val imagePath: String? = null
)

data class NrkPageItem(
    val id: String,
    val kind: String,
    val title: String,
    val section: String,
    val imagePath: String? = null
)

data class NrkEpisode(
    val id: String,
    val podRef: String,
    val title: String,
    val subtitle: String,
    val durationSec: Int,
    val date: String,
    val imagePath: String? = null
)

data class NrkSeriesDetail(
    val id: String,
    val title: String,
    val imagePath: String? = null,
    val episodes: List<NrkEpisode> = emptyList()
)

data class NrkSearchHit(
    val id: String,
    val kind: String,
    val title: String,
    val subtitle: String,
    val imagePath: String? = null
)

enum class LibrarySourceScope(@StringRes val labelRes: Int, @StringRes val searchHintRes: Int) {
    TIDAL_ONLY(R.string.models_scope_tidal_only, R.string.models_scope_hint_tidal),
    LOCAL_ONLY(R.string.models_scope_local_only, R.string.models_scope_hint_local),
    ALL(R.string.models_scope_all, R.string.models_scope_hint_all)
}

data class AlbumSummary(
    val id: String,
    val title: String,
    val artist: String,
    val imagePath: String?,
    val year: Int = 0,
    val extId: String = "",
    val sourceBadge: String = ""
) {
    val isOnlineStream: Boolean
        get() = LyrionFormatters.isOnlineServiceExtId(extId)
}

data class LibraryArtistItem(
    val id: String,
    val name: String,
    val textKey: String = "",
    val extId: String = ""
) {
    val bucketLetter: String
        get() = LyrionFormatters.normalizeIndexLetter(textKey.ifBlank { name })
}

data class LyrionAppEntry(
    val cmd: String,
    val name: String,
    val iconPath: String?
)

data class BrowserItem(
    val id: String,
    val name: String,
    val subtitle: String = "",
    val hasItems: Boolean = false,
    val isAudio: Boolean = false,
    val type: String = "",
    val imagePath: String? = null,
    val url: String? = null
)

data class SignalPathNode(
    val title: String,
    val detail: String,
    val isEncrypted: Boolean = false,
    val isHighlight: Boolean = false
)

data class RoonListenLaterItem(
    val kind: String = "album",
    val key: String = "",
    val title: String,
    val artist: String = "",
    val album: String = "",
    val year: Int = 0,
    val source: String = "TIDAL",
    val format: String = "",
    val added: String = "",
    val imagePath: String? = null
)

data class PocketAccountInfo(
    val id: String,
    val label: String,
    val email: String = ""
)

data class RoonListenLaterState(
    val available: Boolean = false,
    val paired: Boolean = false,
    val awaitingEnable: Boolean = false,
    val coreName: String = "",
    val updatedAt: String = "",
    val waitingCount: Int = 0,
    val items: List<RoonListenLaterItem> = emptyList()
)

object RoonListenLaterMatcher {
    private val EDITION_SUFFIX_RE = Regex(
        """\s*[\(\[]\s*(?:remaster(?:ed)?|deluxe|expanded|anniversary|special|bonus|mono|stereo|live|feat\.?|ft\.?)[^\)\]]*[\)\]]\s*$""",
        RegexOption.IGNORE_CASE
    )
    private val WHITESPACE_RE = Regex("""\s+""")

    fun cleanSearchTitle(raw: String): String {
        var cur = raw.trim()
        while (true) {
            val next = cur.replace(EDITION_SUFFIX_RE, "").trim()
            if (next == cur || next.length < 2) break
            cur = next
        }
        return cur.replace(WHITESPACE_RE, " ").trim()
    }

    private fun normalizeTokens(raw: String): List<String> {
        return raw.lowercase()
            .replace(Regex("""[^\p{L}\p{N}\s]"""), " ")
            .split(WHITESPACE_RE)
            .filter { it.length >= 2 }
    }

    fun pickBestTidalCandidate(item: RoonListenLaterItem, candidates: List<BrowserItem>): BrowserItem? {
        if (candidates.isEmpty()) return null
        val targetTitle = item.title.trim().lowercase()
        val cleanTitle = cleanSearchTitle(item.title).lowercase()
        val targetArtist = item.artist.trim().lowercase()
        val titleTokens = normalizeTokens(cleanTitle.ifBlank { targetTitle })
        val artistTokens = normalizeTokens(targetArtist)

        var bestItem: BrowserItem? = null
        var bestScore = Int.MIN_VALUE

        for (c in candidates) {
            if (c.id.isBlank()) continue
            val cName = c.name.trim()
            if ((cName.startsWith("Alle ", ignoreCase = true) || cName.startsWith("All ", ignoreCase = true)) && cName.endsWith("→")) continue
            val cSub = c.subtitle.trim()
            if (LyrionFormatters.isProtectedAlarmMedia(title = cName, album = cSub)) continue

            val cLow = cName.lowercase()
            val cClean = cleanSearchTitle(cName).lowercase()
            val cSubLow = cSub.lowercase()
            val hay = "$cLow $cSubLow"

            var score = 0
            val titleExact = cLow == targetTitle || (cleanTitle.isNotEmpty() && cClean == cleanTitle)
            val titleContains = (cleanTitle.length >= 3 && cLow.contains(cleanTitle)) ||
                (targetTitle.length >= 3 && cLow.contains(targetTitle))
            when {
                cLow == targetTitle -> score += 120
                cleanTitle.isNotEmpty() && cClean == cleanTitle -> score += 105
                titleContains -> score += 60
                else -> {
                    val matchedTitleTokens = titleTokens.count { hay.contains(it) }
                    if (titleTokens.isNotEmpty() && matchedTitleTokens == titleTokens.size) {
                        score += 45
                    } else if (matchedTitleTokens > 0) {
                        score += matchedTitleTokens * 12
                    }
                }
            }
            if (score <= 0) continue

            if (targetArtist.isNotBlank()) {
                val matchedArtist = artistTokens.count { hay.contains(it) }
                when {
                    cSubLow.contains(targetArtist) || cLow.contains(targetArtist) -> score += 70
                    artistTokens.isNotEmpty() && matchedArtist == artistTokens.size -> score += 55
                    matchedArtist > 0 -> score += matchedArtist * 20
                    !titleExact -> score -= 35
                }
            }

            when (item.kind.lowercase()) {
                "track" -> if (c.isAudio && !c.hasItems) score += 20 else if (c.hasItems) score += 5
                "artist" -> if (c.hasItems) score += 20
                else -> {
                    if (c.hasItems && c.isAudio) score += 20
                    else if (c.hasItems) score += 12
                    else if (c.isAudio) score += 8
                }
            }

            if (score >= 45 && score > bestScore) {
                bestScore = score
                bestItem = c
            }
        }
        return bestItem
    }
}

object LyrionModelStrings {
    @Volatile
    var remainingFormatter: (hours: Int, minutes: Int, underOneMin: Boolean) -> String = { h, m, under ->
        when {
            under -> "< 1m left"
            h > 0 -> "${h}h ${m}m left"
            else -> "${m}m left"
        }
    }

    fun install(context: Context) {
        val app = context.applicationContext
        remainingFormatter = { h, m, under ->
            when {
                under -> app.getString(R.string.models_remaining_under_min)
                h > 0 -> app.getString(R.string.models_remaining_hm, h, m)
                else -> app.getString(R.string.models_remaining_m, m)
            }
        }
    }
}

object LyrionFormatters {
    private const val LOCAL_BASE = "http://127.0.0.1:9000"
    private const val LOGOS_BASE = "$LOCAL_BASE/plugins/TrmTouchBoard/html/logos"

    fun <T> prioritizeTidalOverSpotify(items: List<T>, labelOf: (T) -> String): List<T> {
        if (items.size <= 1) return items
        val tidal = mutableListOf<T>()
        val middle = mutableListOf<T>()
        val spotify = mutableListOf<T>()
        for (item in items) {
            val low = labelOf(item).lowercase()
            when {
                low.contains("tidal") -> tidal.add(item)
                low.contains("spotty") || low.contains("spotify") -> spotify.add(item)
                else -> middle.add(item)
            }
        }
        return tidal + middle + spotify
    }

    fun normalizeArtworkUrl(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        if (isPlaceholderArtworkPath(trimmed)) return null

        val proxyMatch = IMAGEPROXY_RE.matchEntire(trimmed)
        if (proxyMatch != null) {
            val decoded = runCatching {
                URLDecoder.decode(proxyMatch.groupValues[1], StandardCharsets.UTF_8.name())
            }.getOrNull()?.trim().orEmpty()
            val decodedHost = runCatching { java.net.URI(decoded).host }.getOrNull()
            if (isPrivateOrLoopbackHttpUrl(decoded) ||
                no.trm.mobil.player.ArtworkTokenRegistry.isPrivateOrLoopbackHost(decodedHost)
            ) {
                return null
            }
            if (decoded.startsWith("https://", ignoreCase = true)) {
                return decoded
            }
            if (decoded.startsWith("http://", ignoreCase = true)) {
                return "https://" + decoded.substring("http://".length)
            }
        }

        if (trimmed.startsWith("local://tile/", ignoreCase = true)) {
            return trimmed.lowercase()
        }

        if (trimmed.startsWith("https://", ignoreCase = true)) {
            return trimmed
        }
        if (trimmed.startsWith("http://127.0.0.1:9000/", ignoreCase = true) ||
            trimmed.startsWith("http://localhost:9000/", ignoreCase = true)
        ) {
            return trimmed
        }
        if (trimmed.startsWith("http://", ignoreCase = true)) {
            val rawHost = runCatching { java.net.URI(trimmed).host }.getOrNull()
            if (isPrivateOrLoopbackHttpUrl(trimmed) ||
                no.trm.mobil.player.ArtworkTokenRegistry.isPrivateOrLoopbackHost(rawHost)
            ) {
                return null
            }
            val encoded = URLEncoder.encode(trimmed, StandardCharsets.UTF_8.name()).replace("+", "%20")
            return "$LOCAL_BASE/imageproxy/$encoded/image.png"
        }
        return "$LOCAL_BASE/${trimmed.removePrefix("/")}"
    }

    fun imageProxyFallbackUrl(rawHttpsUrl: String?): String? {
        val trimmed = rawHttpsUrl?.trim().orEmpty()
        if (!trimmed.startsWith("https://", ignoreCase = true)) return null
        val rawHost = runCatching { java.net.URI(trimmed).host }.getOrNull()
        if (no.trm.mobil.player.ArtworkTokenRegistry.isPrivateOrLoopbackHost(rawHost)) {
            return null
        }
        val encoded = URLEncoder.encode(trimmed, StandardCharsets.UTF_8.name()).replace("+", "%20")
        return "$LOCAL_BASE/imageproxy/$encoded/image_800x800_o.png"
    }

    fun isTouchOnlyUnsupportedTile(kind: String, ref: String, name: String = ""): Boolean {
        val k = kind.trim().lowercase()
        val r = ref.trim().lowercase()
        val n = name.trim().lowercase()
        if ((k == "app" || k == "lms_app") && r in setOf("alarm", "roon", "sleep", "sovetimer")) {
            return true
        }
        if (k == "app" && (
                n.startsWith("vekkerklokke") ||
                n.startsWith("alarm clock") ||
                n.startsWith("sovetimer") ||
                n.startsWith("sleep timer") ||
                n.startsWith("roon")
            )
        ) {
            return true
        }
        return false
    }

    fun isProtectedAlarmMedia(
        title: String = "",
        album: String = "",
        artist: String = "",
        url: String = ""
    ): Boolean {
        val t = title.trim().lowercase()
        val al = album.trim().lowercase()
        val ar = artist.trim().lowercase()
        val u = url.trim().lowercase()
        if (t.contains("vekkerklokke") || al.contains("vekkerklokke") || u.contains("vekkerklokke")) {
            return true
        }
        if (u.contains("/vekkerklokkelyder/")) {
            return true
        }
        if (ar == "mmcblk0p2") {
            return true
        }
        return false
    }

    fun isEmptyOrPlaceholderAlbumTitle(title: String?): Boolean {
        val clean = title?.trim()?.lowercase().orEmpty()
        return clean.isEmpty() || clean in setOf("ukjent album", "unknown album", "no album", "ingen album", "-")
    }

    val NORWEGIAN_INDEX_LETTERS = listOf(
        "A", "B", "C", "D", "E", "F", "G", "H", "I", "J", "K", "L", "M", "N",
        "O", "P", "Q", "R", "S", "T", "U", "V", "W", "X", "Y", "Z", "Æ", "Ø", "Å", "#"
    )

    fun normalizeIndexLetter(raw: String?): String {
        val s = raw?.trim().orEmpty()
        if (s.isEmpty()) return "#"
        val ch = s[0].uppercaseChar()
        return if (ch in 'A'..'Z' || ch == 'Æ' || ch == 'Ø' || ch == 'Å') ch.toString() else "#"
    }

    fun isOnlineServiceExtId(extId: String?): Boolean {
        val clean = extId?.trim()?.lowercase().orEmpty()
        if (clean.isEmpty()) return false
        return clean.startsWith("tidal:") ||
            clean.startsWith("spotify:") ||
            clean.startsWith("spotty:") ||
            clean.startsWith("qobuz:") ||
            clean.startsWith("deezer:") ||
            clean.startsWith("http://") ||
            clean.startsWith("https://")
    }

    fun isTidalExtId(extId: String?): Boolean {
        val clean = extId?.trim()?.lowercase().orEmpty()
        return clean.startsWith("tidal:")
    }

    fun matchesLibraryScope(extId: String?, scope: LibrarySourceScope): Boolean = when (scope) {
        LibrarySourceScope.TIDAL_ONLY -> isTidalExtId(extId)
        LibrarySourceScope.LOCAL_ONLY -> !isOnlineServiceExtId(extId)
        LibrarySourceScope.ALL -> true
    }

    fun sourceBadgeFromExtId(extId: String?): String {
        val clean = extId?.trim()?.lowercase().orEmpty()
        if (clean.isEmpty()) return ""
        return when {
            clean.startsWith("tidal:") -> "TIDAL"
            clean.startsWith("spotify:") || clean.startsWith("spotty:") -> "SPOTIFY"
            clean.startsWith("qobuz:") -> "QOBUZ"
            clean.startsWith("deezer:") -> "DEEZER"
            clean.contains(':') -> clean.substringBefore(':').uppercase()
            else -> ""
        }
    }

    fun shortTrackFormatBadge(
        rawType: String?,
        sampleSizeBits: Int = 0,
        sampleRateHz: Double = 0.0,
        extId: String? = null
    ): String {
        val base = when (rawType?.trim()?.lowercase().orEmpty()) {
            "flc", "flac" -> "FLAC"
            "mp3" -> "MP3"
            "aac", "m4a", "mp4", "mov" -> "AAC"
            "alc", "alac" -> "ALAC"
            "wav" -> "WAV"
            "aif", "aiff" -> "AIFF"
            "ogg", "vorbis" -> "OGG"
            "ops", "opus" -> "OPUS"
            "dsf", "dff" -> "DSD"
            "wma" -> "WMA"
            "" -> ""
            else -> rawType!!.trim().uppercase()
        }
        if (base.isEmpty()) {
            return if (isOnlineServiceExtId(extId)) sourceBadgeFromExtId(extId) else ""
        }
        if ((base == "FLAC" || base == "ALAC" || base == "WAV" || base == "AIFF") &&
            sampleSizeBits > 16 && sampleRateHz > 0
        ) {
            val khz = sampleRateHz / 1000.0
            val khzStr = if (khz % 1.0 == 0.0) khz.toInt().toString() else String.format("%.1f", khz)
            return "$base $sampleSizeBits/$khzStr"
        }
        return base
    }

    fun formatCleanBitrate(raw: String?): String {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty() || trimmed == "0" || trimmed.equals("0kbps", true) || trimmed.equals("0 kbps", true)) {
            return ""
        }
        val m = KBPS_RE.find(trimmed)
        if (m != null) {
            val num = m.groupValues[1].toIntOrNull() ?: 0
            return if (num > 0) "$num kbps" else ""
        }
        val plainNum = trimmed.toIntOrNull()
        if (plainNum != null) {
            return if (plainNum > 0) "$plainNum kbps" else ""
        }
        return trimmed
    }

    fun formatAudioLabel(
        typeRaw: String?,
        rateHz: Double,
        bits: Int,
        rawBitrate: String?,
        techMeta: TrackTechMeta? = null,
        sessBadge: String = ""
    ): String {
        val type = when (typeRaw?.trim()?.lowercase().orEmpty()) {
            "flc", "flac" -> "FLAC"
            "mp3" -> "MP3"
            "aac", "mp4", "m4a", "mov" -> "AAC"
            "spt", "spotify" -> "Spotify"
            "ogg", "ops" -> "Ogg"
            "wav" -> "WAV"
            "aif", "aiff" -> "AIFF"
            "" -> ""
            else -> typeRaw!!.trim().uppercase()
        }
        val parts = mutableListOf<String>()
        if (type.isNotBlank()) parts.add(type)

        val rateLabel = if (rateHz > 0) {
            val khz = rateHz / 1000.0
            val khzStr = if (khz % 1.0 == 0.0) "${khz.toInt()} kHz" else String.format("%.1f kHz", khz)
            if (bits > 0) "$khzStr / ${bits}-bit" else khzStr
        } else {
            val sr = techMeta?.sampleRateLabel.orEmpty()
            val bd = techMeta?.bitDepthLabel.orEmpty()
            when {
                sr.isNotBlank() && bd.isNotBlank() -> "$sr / $bd"
                sr.isNotBlank() -> sr
                else -> ""
            }
        }
        if (rateLabel.isNotBlank()) parts.add(rateLabel)

        val kbps = formatCleanBitrate(rawBitrate).ifBlank { techMeta?.bitrateLabel.orEmpty() }
        if (kbps.isNotBlank()) parts.add(kbps)

        val badge = sessBadge.trim()
        if (parts.isEmpty() && badge.isNotBlank()) return badge
        return parts.joinToString(" · ")
    }

    private fun isPlaceholderArtworkPath(raw: String): Boolean {
        val stripped = raw
            .removePrefix("http://127.0.0.1:9000")
            .removePrefix("http://localhost:9000")
            .removePrefix("/")
            .lowercase()
        return stripped in setOf(
            "html/images/radio.png",
            "html/images/cover.png",
            "html/images/favorites.png",
            "html/images/musicfolder.png",
            "html/images/playlist.png"
        )
    }

    private fun isPrivateOrLoopbackHttpUrl(url: String): Boolean {
        val after = url.substringAfter("://").substringBefore("/").substringBefore(":").lowercase()
        return after == "127.0.0.1" ||
            after == "localhost" ||
            after.startsWith("192.168.") ||
            after.startsWith("10.") ||
            PRIVATE_172_RE.matches(after)
    }

    private val IMAGEPROXY_RE = Regex(
        """^(?:https?://(?:127\.0\.0\.1|localhost):9000)?/?imageproxy/([^/]+)/.*$""",
        RegexOption.IGNORE_CASE
    )
    private val KBPS_RE = Regex("""(\d+)\s*kbps""", RegexOption.IGNORE_CASE)
    private val PRIVATE_172_RE = Regex("""^172\.(1[6-9]|2\d|3[0-1])\..*""")

    fun isSpokenWordSource(source: String): Boolean {
        return source in setOf("storytel", "pocket", "nrk_prog", "podcast")
    }

    fun logoUrlForKnownRef(kind: String, ref: String, name: String = ""): String? {
        val r = ref.trim().lowercase()
        val key = when (kind) {
            "resume_st" -> "fortsett_lydbok"
            "resume_pc" -> "fortsett_podkast"
            "nrk_live" -> when (r) {
                "p1_oslo_akershus" -> "p1_oslo_akershus"
                "p1_vestfold_telemark" -> "p1_vestfold_telemark"
                in KNOWN_NRK_LOGO_KEYS -> r
                else -> "nrk"
            }
            "nrk_pod" -> if (r in KNOWN_LOGO_KEYS) r else "nrk"
            "roon_listen_later" -> "roon"
            else -> when {
                r in KNOWN_LOGO_KEYS -> r
                r == "roon_listen_later" -> "roon"
                r == "pocket" -> "pocket"
                r == "spotify" || r == "spotty" -> "spotty"
                name.contains("radio paradise", ignoreCase = true) -> "radio_paradise"
                name.contains("dagsnytt", ignoreCase = true) -> "nrk"
                else -> null
            }
        } ?: return null
        return "$LOGOS_BASE/$key.png"
    }

    fun formatHms(totalSec: Int): String {
        val safe = totalSec.coerceAtLeast(0)
        val h = safe / 3600
        val m = (safe % 3600) / 60
        val s = safe % 60
        return if (h > 0) {
            String.format("%d:%02d:%02d", h, m, s)
        } else {
            String.format("%d:%02d", m, s)
        }
    }

    fun formatRemaining(posSec: Int, durationSec: Int): String {
        if (durationSec <= 0) return ""
        val remMin = ((durationSec - posSec).coerceAtLeast(0)) / 60
        val h = remMin / 60
        val m = remMin % 60
        return LyrionModelStrings.remainingFormatter(h, m, remMin <= 0)
    }

    fun findCurrentChapter(chapters: List<ChapterItem>, posSec: Int): ChapterItem? {
        var cur: ChapterItem? = null
        for (c in chapters) {
            if (posSec >= c.startSec) {
                cur = c
            } else {
                break
            }
        }
        return cur
    }

    private val KNOWN_NRK_LOGO_KEYS = setOf(
        "p1", "p1pluss", "p2", "p3", "alltid_nyheter", "radio_super", "klassisk",
        "jazz", "mp3", "sport", "sapmi", "p1_buskerud", "p1_finnmark",
        "p1_hordaland", "p1_innlandet", "p1_nordland", "p1_oslo_akershus",
        "p1_ostfold", "p1_rogaland", "p1_sorlandet", "p1_troms",
        "p1_trondelag", "p1_vestfold_telemark"
    )

    private val KNOWN_LOGO_KEYS = KNOWN_NRK_LOGO_KEYS + setOf(
        "nrk", "storytel", "pocket", "pocket_casts", "tidal", "spotty", "spotify",
        "roon", "sleep", "sovetimer", "alarm", "horespill", "radioparadise", "radio_paradise",
        "fortsett_lydbok", "fortsett_podkast"
    )
}
