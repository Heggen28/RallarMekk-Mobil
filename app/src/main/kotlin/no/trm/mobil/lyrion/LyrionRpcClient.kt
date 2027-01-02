package no.trm.mobil.lyrion

import android.content.Context
import android.content.SharedPreferences
import no.trm.mobil.R
import no.trm.mobil.core.LocalRouter
import no.trm.mobil.player.PersistedPhonePlayback
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.ConcurrentHashMap

/** Localized user-visible strings used by [LyrionRpcClient] and [LyrionResumePlanner]. */
interface LyrionRpcMessages {
    fun fallbackPodcast(): String
    fun fallbackResumePlayback(): String
    fun errorJsonRpc(): String
    fun fallbackTile(): String
    fun viaLocalLibrary(): String
    fun viaLibrary(): String
    fun errorNotFoundInTidal(title: String): String
    fun fallbackPlayback(): String
    fun nrkPodcasts(): String
    fun fallbackAudiobook(): String
    fun fallbackEpisode(): String
    fun fallbackTrackNumbered(number: Int): String
    fun fallbackTrack(): String
    fun errorAlarmBlocked(): String
    fun errorEmptyAlbum(): String
    fun errorAlarmBlockedAlbum(): String
    fun fallbackItem(): String
    fun searchCategoryArtist(): String
    fun searchCategoryAlbum(): String
    fun searchCategoryTrack(): String
    fun searchAllInCategory(categoryLower: String): String
    fun searchShowAllInCategory(): String
    fun errorTouchOnlyUnsupported(): String
    fun errorChoosePocketAccount(): String
    fun fallbackChapterNumbered(number: Int): String
}

object DefaultEnglishLyrionRpcMessages : LyrionRpcMessages {
    override fun fallbackPodcast(): String = "Podcast"
    override fun fallbackResumePlayback(): String = "Resume playback"
    override fun errorJsonRpc(): String = "JSON-RPC error"
    override fun fallbackTile(): String = "Tile"
    override fun viaLocalLibrary(): String = "local library"
    override fun viaLibrary(): String = "the library"
    override fun errorNotFoundInTidal(title: String): String = "Could not find \"$title\" directly in TIDAL"
    override fun fallbackPlayback(): String = "Playback"
    override fun nrkPodcasts(): String = "NRK Podcasts"
    override fun fallbackAudiobook(): String = "Audiobook"
    override fun fallbackEpisode(): String = "Episode"
    override fun fallbackTrackNumbered(number: Int): String = "Track $number"
    override fun fallbackTrack(): String = "Track"
    override fun errorAlarmBlocked(): String = "Blocked: alarm clock audio cannot be played from the app"
    override fun errorEmptyAlbum(): String = "Cannot play an empty or unavailable album"
    override fun errorAlarmBlockedAlbum(): String = "Blocked: alarm clock audio can never be played from the app"
    override fun fallbackItem(): String = "Item"
    override fun searchCategoryArtist(): String = "Artist"
    override fun searchCategoryAlbum(): String = "Album"
    override fun searchCategoryTrack(): String = "Track"
    override fun searchAllInCategory(categoryLower: String): String = "All $categoryLower →"
    override fun searchShowAllInCategory(): String = "Show all results in this category"
    override fun errorTouchOnlyUnsupported(): String = "This Touch feature is not supported on mobile"
    override fun errorChoosePocketAccount(): String = "Choose a Pocket Casts account for this player in the RallarMekk app first"
    override fun fallbackChapterNumbered(number: Int): String = "Part $number"
}

private class AndroidLyrionRpcMessages(private val appContext: Context) : LyrionRpcMessages {
    override fun fallbackPodcast(): String = appContext.getString(R.string.rpc_fallback_podcast)
    override fun fallbackResumePlayback(): String = appContext.getString(R.string.rpc_fallback_resume_playback)
    override fun errorJsonRpc(): String = appContext.getString(R.string.rpc_error_json_rpc)
    override fun fallbackTile(): String = appContext.getString(R.string.rpc_fallback_tile)
    override fun viaLocalLibrary(): String = appContext.getString(R.string.rpc_via_local_library)
    override fun viaLibrary(): String = appContext.getString(R.string.rpc_via_library)
    override fun errorNotFoundInTidal(title: String): String = appContext.getString(R.string.rpc_error_not_found_in_tidal, title)
    override fun fallbackPlayback(): String = appContext.getString(R.string.rpc_fallback_playback)
    override fun nrkPodcasts(): String = appContext.getString(R.string.rpc_nrk_podcasts)
    override fun fallbackAudiobook(): String = appContext.getString(R.string.rpc_fallback_audiobook)
    override fun fallbackEpisode(): String = appContext.getString(R.string.rpc_fallback_episode)
    override fun fallbackTrackNumbered(number: Int): String = appContext.getString(R.string.rpc_fallback_track_numbered, number)
    override fun fallbackTrack(): String = appContext.getString(R.string.rpc_fallback_track)
    override fun errorAlarmBlocked(): String = appContext.getString(R.string.rpc_error_alarm_blocked)
    override fun errorEmptyAlbum(): String = appContext.getString(R.string.rpc_error_empty_album)
    override fun errorAlarmBlockedAlbum(): String = appContext.getString(R.string.rpc_error_alarm_blocked_album)
    override fun fallbackItem(): String = appContext.getString(R.string.rpc_fallback_item)
    override fun searchCategoryArtist(): String = appContext.getString(R.string.rpc_search_cat_artist)
    override fun searchCategoryAlbum(): String = appContext.getString(R.string.rpc_search_cat_album)
    override fun searchCategoryTrack(): String = appContext.getString(R.string.rpc_search_cat_track)
    override fun searchAllInCategory(categoryLower: String): String = appContext.getString(R.string.rpc_search_all_in_category, categoryLower)
    override fun searchShowAllInCategory(): String = appContext.getString(R.string.rpc_search_show_all_category)
    override fun errorTouchOnlyUnsupported(): String = appContext.getString(R.string.rpc_error_touch_only_unsupported)
    override fun errorChoosePocketAccount(): String = appContext.getString(R.string.rpc_error_choose_pocket_account)
    override fun fallbackChapterNumbered(number: Int): String = appContext.getString(R.string.rpc_fallback_chapter_numbered, number)
}

object LyrionRpcStrings {
    @Volatile
    var provider: LyrionRpcMessages = DefaultEnglishLyrionRpcMessages

    fun install(context: Context) {
        provider = AndroidLyrionRpcMessages(context.applicationContext ?: context)
    }
}

sealed interface LyrionResumePlan {
    data object AlreadyPlaying : LyrionResumePlan
    data object Unpause : LyrionResumePlan
    data class ResumeNrkLive(val channel: String, val lagSec: Int) : LyrionResumePlan
    data class ResumeStorytel(val bookId: String) : LyrionResumePlan
    data class ResumePocketEpisode(val ep: PocketEpisode) : LyrionResumePlan
    data class PlayQueue(val restorePosSec: Int, val targetQueueIndexZeroBased: Int = -1) : LyrionResumePlan
    data class ReplayTrackId(val trackId: String, val restorePosSec: Int) : LyrionResumePlan
    data class ReplayDirectUrl(val url: String, val title: String, val restorePosSec: Int) : LyrionResumePlan
}

object LyrionResumePlanner {
    fun plan(
        liveMode: String,
        playlistTracks: Int,
        sessActive: Boolean,
        sessSource: String,
        sessChannel: String,
        sessLagSec: Int,
        sessBookId: String,
        sessEpUuid: String,
        sessTitle: String,
        sessSubtitle: String,
        sessStreamUrl: String,
        sessPosSec: Int,
        sessDurationSec: Int,
        statusTimeSec: Int,
        fallbackSnapshot: NowPlayingState?,
        currentQueueIndexZeroBased: Int = 0,
        persistedQueueIndexZeroBased: Int = -1,
        persistedPosSec: Int = 0,
        persistedSource: String = "",
        persistedPocketUuid: String = "",
        persistedStorytelBookId: String = "",
        persistedTrackId: String = "",
        persistedTrackUrl: String = "",
        persistedTitle: String = "",
        persistedSubtitle: String = "",
        persistedDurationSec: Int = 0
    ): LyrionResumePlan {
        val fallbackPos = fallbackSnapshot?.takeUnless { it.isLive }?.posSec ?: 0
        val bestSavedPos = maxOf(
            sessPosSec.coerceAtLeast(0),
            statusTimeSec.coerceAtLeast(0),
            persistedPosSec.coerceAtLeast(0),
            fallbackPos.coerceAtLeast(0)
        )
        return when {
            liveMode == "play" -> LyrionResumePlan.AlreadyPlaying
            liveMode == "pause" -> LyrionResumePlan.Unpause
            sessActive && sessSource == "nrk_live" && sessChannel.isNotBlank() ->
                LyrionResumePlan.ResumeNrkLive(sessChannel, sessLagSec)
            sessActive && sessSource == "storytel" ->
                LyrionResumePlan.ResumeStorytel(sessBookId.ifBlank { persistedStorytelBookId })
            sessActive && sessSource == "pocket" && playlistTracks <= 0 &&
                (sessEpUuid.isNotBlank() || sessStreamUrl.isNotBlank() || persistedPocketUuid.isNotBlank() || persistedTrackUrl.isNotBlank()) ->
                LyrionResumePlan.ResumePocketEpisode(
                    PocketEpisode(
                        uuid = sessEpUuid.ifBlank { persistedPocketUuid },
                        podcastUuid = "",
                        title = sessTitle.ifBlank { persistedTitle.ifBlank { LyrionRpcStrings.provider.fallbackPodcast() } },
                        podcastTitle = sessSubtitle.ifBlank { persistedSubtitle.ifBlank { "Pocket Casts" } },
                        url = sessStreamUrl.ifBlank { persistedTrackUrl },
                        posSec = maxOf(sessPosSec, persistedPosSec).takeIf { it > 0 } ?: (fallbackSnapshot?.posSec ?: 0),
                        durationSec = maxOf(sessDurationSec, persistedDurationSec).takeIf { it > 0 } ?: (fallbackSnapshot?.durationSec ?: 0),
                        imagePath = null
                    )
                )
            fallbackSnapshot?.isLive == true && fallbackSnapshot.channel.isNotBlank() ->
                LyrionResumePlan.ResumeNrkLive(fallbackSnapshot.channel, fallbackSnapshot.lagSec)
            persistedSource == "nrk_live" && playlistTracks <= 0 && fallbackSnapshot?.channel?.isNotBlank() == true ->
                LyrionResumePlan.ResumeNrkLive(fallbackSnapshot.channel, fallbackSnapshot.lagSec)
            // Storytel-strømmen i køen er en tidsbegrenset lenke: start boka på nytt via Storytel
            // (ny lenke og lagret posisjon) i stedet for å spille av den gamle køen.
            persistedSource == "storytel" ->
                LyrionResumePlan.ResumeStorytel(persistedStorytelBookId)
            persistedSource == "pocket" && playlistTracks <= 0 &&
                (persistedPocketUuid.isNotBlank() || persistedTrackUrl.isNotBlank()) ->
                LyrionResumePlan.ResumePocketEpisode(
                    PocketEpisode(
                        uuid = persistedPocketUuid,
                        podcastUuid = "",
                        title = persistedTitle.ifBlank { LyrionRpcStrings.provider.fallbackPodcast() },
                        podcastTitle = persistedSubtitle.ifBlank { "Pocket Casts" },
                        url = persistedTrackUrl,
                        posSec = persistedPosSec.coerceAtLeast(0),
                        durationSec = persistedDurationSec.coerceAtLeast(0),
                        imagePath = null
                    )
                )
            playlistTracks > 0 -> {
                val restorePos = if (bestSavedPos > 3) bestSavedPos else 0
                val targetIdx = if (persistedQueueIndexZeroBased in 0 until playlistTracks &&
                    persistedQueueIndexZeroBased != currentQueueIndexZeroBased
                ) {
                    persistedQueueIndexZeroBased
                } else {
                    -1
                }
                LyrionResumePlan.PlayQueue(restorePosSec = restorePos, targetQueueIndexZeroBased = targetIdx)
            }
            persistedTrackId.trim().toLongOrNull()?.let { it > 0L } == true ->
                LyrionResumePlan.ReplayTrackId(
                    trackId = persistedTrackId.trim(),
                    restorePosSec = if (bestSavedPos > 3) bestSavedPos else 0
                )
            persistedTrackUrl.isNotBlank() ->
                LyrionResumePlan.ReplayDirectUrl(
                    url = persistedTrackUrl,
                    title = persistedTitle.ifBlank { LyrionRpcStrings.provider.fallbackResumePlayback() },
                    restorePosSec = if (bestSavedPos > 3) bestSavedPos else 0
                )
            else -> {
                val restorePos = if (bestSavedPos > 3) bestSavedPos else 0
                LyrionResumePlan.PlayQueue(restorePosSec = restorePos)
            }
        }
    }
}

/** The server answered, but reported that it could not carry out the command. */
class LyrionServerErrorException(message: String) : IOException(message)

class LyrionRpcClient(
    private val endpointUrl: String = "http://${LocalRouter.LOOPBACK_HOST}:${LocalRouter.HTTP_PORT}/jsonrpc.js"
) {
    private val nrkSeriesImageCache = ConcurrentHashMap<String, String>()
    private val searchNodeIdByCmd = ConcurrentHashMap<String, String>()
    private val pocketAccByMac = ConcurrentHashMap<String, String>()
    private val userChosenPocketAccByMac = ConcurrentHashMap<String, String>()

    @Volatile
    private var lastKnownPocketAccountCount: Int = -1

    @Volatile
    private var cachedTechKey: String = ""

    @Volatile
    private var cachedTechMeta: TrackTechMeta = TrackTechMeta()

    @Volatile
    private var cachedLocalLibraryId: String? = null

    @Volatile
    private var cachedTidalLibraryId: String? = null

    @Volatile
    private var cachedLibrariesAtMs: Long = 0L

    @Volatile
    private var cachedFallbackTidalArtists: List<LibraryArtistItem> = emptyList()

    @Volatile
    private var cachedFallbackTidalArtistsAtMs: Long = 0L

    private fun resolveLibraryIdWithStatus(scope: LibrarySourceScope): Pair<String?, Boolean> {
        if (scope == LibrarySourceScope.ALL) return null to true
        val now = System.currentTimeMillis()
        var callSucceeded = cachedLibrariesAtMs != 0L
        if (now - cachedLibrariesAtMs >= 60_000L || cachedLibrariesAtMs == 0L) {
            val res = runCatching { call("", listOf("libraries"), readTimeoutMs = 4_000) }.getOrNull()
            if (res != null) {
                callSucceeded = true
                val arr = res.optJSONArray("folder_loop")
                var foundLocal: String? = null
                var foundTidal: String? = null
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val id = o.opt("id")?.toString()?.trim().orEmpty()
                        val name = o.optString("name", "").trim().lowercase()
                        if (id.isBlank()) continue
                        if (foundLocal == null && (
                                name.contains("local music only") ||
                                    name.contains("local tracks only") ||
                                    name.contains("kun lokal") ||
                                    (name.contains("local") && !name.contains("prefer"))
                                )
                        ) {
                            foundLocal = id
                        }
                        if (foundTidal == null && (
                                name.contains("tidal tracks only") ||
                                    name.contains("tidal music only") ||
                                    name.contains("kun tidal")
                                )
                        ) {
                            foundTidal = id
                        }
                    }
                }
                cachedLocalLibraryId = foundLocal
                cachedTidalLibraryId = foundTidal
                cachedLibrariesAtMs = now
            } else {
                callSucceeded = false
            }
        }
        val id = when (scope) {
            LibrarySourceScope.TIDAL_ONLY -> cachedTidalLibraryId
            LibrarySourceScope.LOCAL_ONLY -> cachedLocalLibraryId
            LibrarySourceScope.ALL -> null
        }
        return id to callSucceeded
    }

    fun resolveLibraryIdForScope(scope: LibrarySourceScope): String? =
        resolveLibraryIdWithStatus(scope).first

    fun resolveLocalLibraryId(): String? = resolveLibraryIdForScope(LibrarySourceScope.LOCAL_ONLY)

    fun call(playerMac: String, cmd: List<Any>, readTimeoutMs: Int = 8_000): JSONObject {
        val params = JSONArray().apply {
            put(playerMac)
            val arr = JSONArray()
            for (item in cmd) {
                arr.put(item)
            }
            put(arr)
        }
        val body = JSONObject().apply {
            put("id", 1)
            put("method", "slim.request")
            put("params", params)
        }.toString()

        val conn = (URL(endpointUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 4_000
            readTimeout = readTimeoutMs
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            val host = runCatching { URL(endpointUrl).host }.getOrNull().orEmpty()
            if (host == LocalRouter.LOOPBACK_HOST || host.equals("localhost", ignoreCase = true)) {
                setRequestProperty(LocalRouter.AUTH_HEADER, LocalRouter.SHARED_AUTH_TOKEN)
            }
        }
        try {
            conn.outputStream.use { os ->
                os.write(body.toByteArray(StandardCharsets.UTF_8))
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                throw IOException("Lyrion HTTP $code: $text")
            }
            val root = JSONObject(text)
            if (root.has("error") && !root.isNull("error")) {
                throw IOException(root.opt("error")?.toString() ?: LyrionRpcStrings.provider.errorJsonRpc())
            }
            val result = root.optJSONObject("result") ?: JSONObject()
            if (result.has("error") && !result.isNull("error")) {
                val errText = result.opt("error")?.toString()?.trim().orEmpty()
                if (errText.isNotEmpty()) {
                    throw LyrionServerErrorException(errText)
                }
            }
            return result
        } finally {
            conn.disconnect()
        }
    }

    /** Har serveren Storytel? Null når svaret mangler eller ikke kan tolkes. */
    fun fetchStorytelSupport(): Boolean? = runCatching {
        StorytelSupport.parseCan(call("", listOf("can", "trm", "st_books", "?"), readTimeoutMs = 4_000).opt("_can"))
    }.getOrNull()

    /** Whether the server supports Pocket Casts Del 1 explore/search RPCs (`trm pc_search`). Null on network error. */
    fun fetchPocketCastsExploreSupport(): Boolean? = runCatching {
        call("", listOf("can", "trm", "pc_search", "?"), readTimeoutMs = 4_000).optInt("_can", 0) == 1
    }.getOrNull()

    /** Whether the server supports Pocket Casts Del 2 episode/Up Next action RPCs (`trm pc_ep_state`). Null on network error. */
    fun fetchPocketCastsActionsSupport(): Boolean? = runCatching {
        call("", listOf("can", "trm", "pc_ep_state", "?"), readTimeoutMs = 4_000).optInt("_can", 0) == 1
    }.getOrNull()

    /** Whether the server supports Pocket Casts Del 3 library RPCs (`trm pc_playlists`). Null on network error. */
    fun fetchPocketCastsLibrarySupport(): Boolean? = runCatching {
        call("", listOf("can", "trm", "pc_playlists", "?"), readTimeoutMs = 4_000).optInt("_can", 0) == 1
    }.getOrNull()

    /** Checks `trm rights` for `app_pocketcasts`. Returns true when allowed or when `trm rights` is unavailable. */
    fun fetchPocketRightsAllowed(mac: String): Boolean {
        if (mac.isBlank()) return true
        val res = runCatching { call(mac, listOf("trm", "rights"), readTimeoutMs = 4_000) }.getOrNull()
            ?: return true
        if (res.has("app_pocketcasts") && !res.isNull("app_pocketcasts")) {
            return res.optInt("app_pocketcasts", 1) != 0
        }
        return true
    }

    /** Har serveren Roon Listen Later-broen? Null ved manglende kontakt. */
    fun fetchListenLaterSupport(): Boolean? =
        runCatching { fetchListenLater(refresh = false).available }.getOrNull()

    /** Lettvekts O(1)-sjekk om Lyrion-biblioteket har minst ett importert TIDAL-album. */
    fun fetchTidalLibrarySupport(): Boolean? = runCatching {
        val (libId, libsOk) = resolveLibraryIdWithStatus(LibrarySourceScope.TIDAL_ONLY)
        if (!libsOk) return@runCatching null
        if (libId != null) {
            val res = call("", listOf("albums", 0, 1, "library_id:$libId"), readTimeoutMs = 6_000)
            res.optInt("count", 0) > 0 || (res.optJSONArray("albums_loop")?.length() ?: 0) > 0
        } else {
            val res = call("", listOf("albums", 0, 60, "tags:aljyEK", "sort:new"), readTimeoutMs = 6_000)
            if (parseAlbumSummaries(res.optJSONArray("albums_loop"), scopeFilter = LibrarySourceScope.TIDAL_ONLY).isNotEmpty()) {
                return@runCatching true
            }
            if (res.optInt("count", 0) > 60) {
                val tracksRes = call("", listOf("tracks", 0, 50, "tags:u", "sort:new"), readTimeoutMs = 6_000)
                val tracksArr = tracksRes.optJSONArray("titles_loop")
                if (tracksArr != null) {
                    for (i in 0 until tracksArr.length()) {
                        val url = tracksArr.optJSONObject(i)?.optString("url", "").orEmpty()
                        if (url.startsWith("tidal:", ignoreCase = true)) {
                            return@runCatching true
                        }
                    }
                }
            }
            false
        }
    }.getOrNull()

    fun fetchPlayers(): List<LyrionPlayer> {
        val res = call("", listOf("serverstatus", 0, 50))
        val arr = res.optJSONArray("players_loop") ?: return emptyList()
        val out = mutableListOf<LyrionPlayer>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("playerid").trim()
            if (id.isEmpty()) continue
            out.add(
                LyrionPlayer(
                    id = id,
                    name = o.optString("name", id),
                    model = o.optString("model", ""),
                    modelName = o.optString("modelname", ""),
                    connected = o.optInt("connected", 1) == 1,
                    power = o.optInt("power", 1) == 1,
                    isPlaying = o.optInt("isplaying", 0) == 1
                )
            )
        }
        return out
    }

    fun isRestrictedBrowsePlayer(mac: String): Boolean {
        if (mac.isBlank()) return false
        val res = runCatching {
            call(mac, listOf("trm", "board", "mac:$mac"), readTimeoutMs = 2_500)
        }.getOrNull() ?: return false
        val profile = res.optString("profile", "").trim().lowercase()
        val lockMenu = res.optInt("lock_menu", 0) == 1
        return profile == "barn" || profile == "kids" || lockMenu
    }

    fun fetchBoard(mac: String, includeListenLater: Boolean = false): Pair<Int, List<BoardTile>> {
        val res = call(mac, listOf("trm", "board", "mac:$mac"))
        val profile = res.optString("profile", "").trim().lowercase()
        val lockMenu = res.optInt("lock_menu", 0) == 1
        val maxVol = res.optInt("max_vol", 100).coerceIn(10, 100)
        val pcAcc = res.optString("pocket_acc", "").trim()
        if (mac.isNotBlank()) {
            val k = mac.trim().lowercase()
            if (pcAcc.isNotEmpty()) {
                pocketAccByMac[k] = pcAcc
            } else {
                pocketAccByMac.remove(k)
            }
        }
        val arr = res.optJSONArray("tiles_loop") ?: return maxVol to emptyList()
        val tiles = mutableListOf<BoardTile>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val kind = o.optString("kind", "lms_fav")
            val ref = o.optString("ref", "")
            val name = o.optString("name", LyrionRpcStrings.provider.fallbackTile())
            val url = o.optString("url", "")
            if (LyrionFormatters.isTouchOnlyUnsupportedTile(kind, ref, name)) continue
            if (LyrionFormatters.isProtectedAlarmMedia(title = name, url = url)) continue
            val rawImg = o.optString("image", "")
            val cachedNrk = if (kind == "nrk_pod") nrkSeriesImageCache[ref.removePrefix("serie:").trim()] else null
            val img = LyrionFormatters.normalizeArtworkUrl(rawImg)
                ?: cachedNrk
                ?: LyrionFormatters.logoUrlForKnownRef(kind, ref, name)
            tiles.add(
                BoardTile(
                    kind = kind,
                    ref = ref,
                    acc = o.optString("acc", ""),
                    url = url,
                    name = name,
                    sub = o.optString("sub", ""),
                    colorHex = o.optString("color", ""),
                    imagePath = img
                )
            )
        }
        val sortedTiles = LyrionFormatters.prioritizeTidalOverSpotify(tiles) {
            if (it.kind == "lms_app") "${it.ref} ${it.name}" else ""
        }
        val restricted = profile == "barn" || profile == "kids" || profile == "bestefar" || profile == "enkel" || lockMenu
        val withListenLater = if (includeListenLater && !restricted && sortedTiles.none {
                it.kind.equals("roon_listen_later", ignoreCase = true) ||
                    it.ref.equals("roon_listen_later", ignoreCase = true)
            }
        ) {
            sortedTiles + BoardTile(
                kind = "roon_listen_later",
                ref = "roon_listen_later",
                name = "Listen Later",
                sub = "Roon · TIDAL",
                colorHex = "0x312E81FF",
                imagePath = LyrionFormatters.logoUrlForKnownRef("roon_listen_later", "roon_listen_later", "Roon")
            )
        } else {
            sortedTiles
        }
        return maxVol to withListenLater
    }

    fun fetchListenLater(refresh: Boolean = false): RoonListenLaterState {
        val args = if (refresh) listOf("trm", "listen_later", "refresh:1") else listOf("trm", "listen_later")
        val res = call("", args, readTimeoutMs = 8_000)
        val arr = res.optJSONArray("items_loop")
        val items = mutableListOf<RoonListenLaterItem>()
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val title = o.optString("title", "").trim()
                if (title.isEmpty()) continue
                items.add(
                    RoonListenLaterItem(
                        kind = o.optString("kind", "album"),
                        key = o.optString("key", ""),
                        title = title,
                        artist = o.optString("artist", "").trim(),
                        album = o.optString("album", "").trim(),
                        year = o.optInt("year", 0),
                        source = o.optString("source", "TIDAL").ifBlank { "TIDAL" },
                        format = o.optString("format", "").trim(),
                        added = o.optString("added", "").trim(),
                        imagePath = LyrionFormatters.normalizeArtworkUrl(o.optString("image", ""))
                    )
                )
            }
        }
        val paired = res.optInt("paired", 0) == 1
        val awaitingEnable = res.optInt("awaiting_enable", 0) == 1
        val available = if (res.has("available")) {
            res.optInt("available", 0) == 1
        } else {
            paired || awaitingEnable || items.isNotEmpty()
        }
        return RoonListenLaterState(
            available = available,
            paired = paired,
            awaitingEnable = awaitingEnable,
            coreName = res.optString("core_name", "").trim(),
            updatedAt = res.optString("updated_at", "").trim(),
            waitingCount = res.optInt("waiting", items.size),
            items = items
        )
    }

    private fun searchTidalCategoryItems(mac: String, query: String, kind: String): List<BrowserItem> {
        val searchNodeId = findSearchNodeId(cmd = "tidal", playerId = mac)
        val args = mutableListOf<Any>("tidal", "items", 0, 30, "want_url:1")
        if (!searchNodeId.isNullOrEmpty()) args.add("item_id:$searchNodeId")
        args.add("search:$query")
        val raw = parseXmlLoop(call(mac, args, readTimeoutMs = 15_000))
        if (raw.isNotEmpty() && raw.size <= 6 && raw.none { it.isAudio } && raw.all { it.hasItems }) {
            val wantedKind = kind.trim().lowercase()
            val bucket = raw.firstOrNull { b ->
                val n = b.name.trim().lowercase()
                when (wantedKind) {
                    "track" -> n.contains("track") || n.contains("song") || n.contains("sanger") || n.contains("låt")
                    "artist" -> n.contains("artist")
                    else -> n.contains("album")
                }
            } ?: raw.firstOrNull { b ->
                val n = b.name.trim().lowercase()
                !n.startsWith("playlist") && !n.startsWith("spillelist")
            } ?: raw.first()
            if (bucket.id.isNotBlank()) {
                return runCatching {
                    parseXmlLoop(
                        call(
                            mac,
                            listOf("tidal", "items", 0, 25, "want_url:1", "item_id:${bucket.id}"),
                            readTimeoutMs = 12_000
                        )
                    )
                }.getOrElse { raw }
            }
        }
        return raw
    }

    fun playListenLaterItem(mac: String, item: RoonListenLaterItem): String {
        if (item.source.equals("library", ignoreCase = true) && item.kind.lowercase() != "artist") {
            val localMatch = runCatching { findLibraryAlbum("", item.title, item.artist) }.getOrNull()
            if (localMatch != null) {
                playAlbum(mac, localMatch.id)
                return LyrionRpcStrings.provider.viaLocalLibrary()
            }
        }

        val cleanTitle = RoonListenLaterMatcher.cleanSearchTitle(item.title)
        val queries = listOfNotNull(
            listOf(item.artist, item.title).filter { it.isNotBlank() }.joinToString(" ").trim().takeIf { it.isNotEmpty() },
            listOf(item.artist, cleanTitle).filter { it.isNotBlank() }.joinToString(" ").trim().takeIf { it.isNotEmpty() },
            cleanTitle.takeIf { it.isNotEmpty() }
        ).distinct()

        var matched: BrowserItem? = null
        for (q in queries) {
            val candidates = runCatching { searchTidalCategoryItems(mac, q, item.kind) }.getOrElse { emptyList() }
            matched = RoonListenLaterMatcher.pickBestTidalCandidate(item, candidates)
            if (matched != null) break
        }

        if (matched != null) {
            if (matched.isAudio) {
                playXmlItem(mac, "tidal", matched.id)
                return "TIDAL"
            }
            if (matched.hasItems) {
                val children = runCatching { browseXmlItems(mac, "tidal", itemId = matched.id) }.getOrElse { emptyList() }
                val playableChild = children.firstOrNull { it.isAudio }
                    ?: children.firstOrNull { it.hasItems && it.id.isNotBlank() }
                if (playableChild != null) {
                    playXmlItem(mac, "tidal", playableChild.id)
                    return "TIDAL"
                }
            }
            playXmlItem(mac, "tidal", matched.id)
            return "TIDAL"
        }

        if (item.kind.lowercase() != "artist") {
            val fallbackLocal = runCatching { findLibraryAlbum("", item.title, item.artist) }.getOrNull()
            if (fallbackLocal != null) {
                playAlbum(mac, fallbackLocal.id)
                return LyrionRpcStrings.provider.viaLibrary()
            }
        }
        throw IOException(LyrionRpcStrings.provider.errorNotFoundInTidal(item.title))
    }

    fun fetchPlayerSnapshot(mac: String, maxVol: Int): NowPlayingState {
        val st = call(mac, listOf("status", 0, 50, "tags:aAluKcJNjdrTIoeyts"))
        val sess = runCatching { call(mac, listOf("trm", "session")) }.getOrNull() ?: JSONObject()

        val loop = st.optJSONArray("playlist_loop")
        val curIndex = st.optInt("playlist_cur_index", 0).coerceAtLeast(0)
        val cur = findCurrentTrackObject(loop, curIndex)
        val remoteMeta = st.optJSONObject("remoteMeta")

        val mode = st.optString("mode", "stop")
        val power = st.optInt("power", 1) == 1
        val volume = st.optDouble("mixer volume", 50.0).toInt().coerceIn(0, 100)
        val queueTotal = st.optInt("playlist_tracks", loop?.length() ?: 0)

        val stTitle = firstNonBlank(
            cur.optString("title"),
            remoteMeta?.optString("title"),
            st.optString("current_title")
        )
        val stArtist = firstNonBlank(
            cur.optString("artist"),
            cur.optString("albumartist"),
            remoteMeta?.optString("artist"),
            remoteMeta?.optString("albumartist")
        )
        val stAlbum = firstNonBlank(
            cur.optString("album"),
            remoteMeta?.optString("album"),
            cur.optString("remote_title"),
            remoteMeta?.optString("remote_title")
        )
        val trackId = firstNonBlank(cur.optString("id"), remoteMeta?.optString("id"))
        val albumId = firstNonBlank(cur.optString("album_id"), remoteMeta?.optString("album_id"))
        val artistId = firstNonBlank(
            cur.optString("artist_id"),
            cur.optString("artist_ids"),
            remoteMeta?.optString("artist_id")
        ).substringBefore(",").trim()
        val year = cur.optInt("year", 0).takeIf { it > 0 }
            ?: (remoteMeta?.optInt("year", 0)?.takeIf { it > 0 } ?: 0)
        val trackUrl = firstNonBlank(cur.optString("url"), remoteMeta?.optString("url"))

        val rawArt = firstNonBlank(
            cur.optString("artwork_url"),
            remoteMeta?.optString("artwork_url"),
            coverPathFromId(cur.optString("coverid")),
            coverPathFromId(remoteMeta?.optString("coverid")),
            coverPathFromId(cur.optString("artwork_track_id")),
            coverPathFromId(remoteMeta?.optString("artwork_track_id"))
        )
        val stArtwork = LyrionFormatters.normalizeArtworkUrl(rawArt)

        val hasMedia = mode != "stop" || stTitle.isNotBlank() || queueTotal > 0
        val liveCoverFallback = if (hasMedia && mac.isNotBlank()) {
            val encMac = URLEncoder.encode(mac, StandardCharsets.UTF_8.name())
            val sig = (stTitle + "|" + stArtist + "|" + curIndex).hashCode()
            "http://${LocalRouter.LOOPBACK_HOST}:${LocalRouter.HTTP_PORT}/music/current/cover.jpg?player=$encMac&t=$sig"
        } else {
            null
        }

        val rawType = firstNonBlank(cur.optString("type"), remoteMeta?.optString("type"))
        val rateHz = cur.optDouble("samplerate", 0.0)
        val bits = cur.optInt("samplesize", 0)
        val rawBitrate = firstNonBlank(cur.optString("bitrate"), remoteMeta?.optString("bitrate"))
        val sessActive = sess.optInt("active", 0) == 1

        var techMeta: TrackTechMeta? = null
        if (!sessActive && hasMedia && mac.isNotBlank() &&
            LyrionFormatters.formatCleanBitrate(rawBitrate).isEmpty() &&
            rawType.isNotBlank() && !rawType.trim().equals("Radio", ignoreCase = true)
        ) {
            val techKey = "$mac|$curIndex|$trackId|$stTitle"
            techMeta = if (cachedTechKey == techKey) {
                cachedTechMeta
            } else {
                val fetched = fetchTrackTechMeta(mac, curIndex)
                cachedTechKey = techKey
                cachedTechMeta = fetched
                fetched
            }
        }

        val trackNum = firstNonBlank(cur.optString("tracknum"), remoteMeta?.optString("tracknum"), techMeta?.trackNum)
        val disc = firstNonBlank(cur.optString("disc"), remoteMeta?.optString("disc"), techMeta?.disc)
        val bitrateLabel = LyrionFormatters.formatCleanBitrate(rawBitrate)
            .ifBlank { techMeta?.bitrateLabel.orEmpty() }
        val sampleRateLabel = if (rateHz > 0) {
            val khz = rateHz / 1000.0
            val khzStr = if (khz % 1.0 == 0.0) "${khz.toInt()} kHz" else String.format("%.1f kHz", khz)
            if (bits > 0) "$khzStr / ${bits}-bit" else khzStr
        } else {
            listOfNotNull(
                techMeta?.sampleRateLabel?.takeIf { it.isNotBlank() },
                techMeta?.bitDepthLabel?.takeIf { it.isNotBlank() }
            ).joinToString(" / ")
        }

        val audioFormat = LyrionFormatters.formatAudioLabel(
            typeRaw = rawType,
            rateHz = rateHz,
            bits = bits,
            rawBitrate = rawBitrate,
            techMeta = techMeta,
            sessBadge = sess.optString("badge")
        )
        val shuffleMode = st.optInt("playlist shuffle", 0).coerceIn(0, 2)
        val repeatMode = st.optInt("playlist repeat", 0).coerceIn(0, 2)
        val willSleep = st.optDouble("will_sleep_in", 0.0).toInt().coerceAtLeast(0)
        val sleepRemainingSec = if (willSleep > 0) {
            willSleep
        } else {
            st.optDouble("sleep", 0.0).toInt().coerceAtLeast(0)
        }
        val syncedMacs = buildList {
            val master = st.optString("sync_master", "").trim().lowercase()
            if (master.isNotEmpty()) add(master)
            val slaves = st.optString("sync_slaves", "").trim()
            if (slaves.isNotEmpty()) {
                slaves.split(",").forEach { s ->
                    val clean = s.trim().lowercase()
                    if (clean.isNotEmpty() && clean !in this) add(clean)
                }
            }
        }
        val queueTracks = parseQueueTracks(loop, curIndex)
        if (sessActive) {
            val chapters = parseChapters(sess.optJSONArray("chapters_loop"))
            val src = sess.optString("source", "music")
            val fallbackLogo = if (src == "nrk_live") {
                LyrionFormatters.logoUrlForKnownRef("nrk_live", sess.optString("channel", ""), stTitle)
            } else null
            val sessImg = LyrionFormatters.normalizeArtworkUrl(sess.optString("image", ""))
                ?: stArtwork
                ?: fallbackLogo
                ?: liveCoverFallback
            val sessTitle = sess.optString("title").ifBlank { stTitle }.ifBlank { LyrionRpcStrings.provider.fallbackPlayback() }
            val sessSub = sess.optString("subtitle").ifBlank { stArtist }.ifBlank { stAlbum }
            val hasLiveSong = src == "nrk_live" && isNrkLiveSong(sessTitle, stTitle, stArtist, stAlbum)
            val liveChannelName = if (src == "nrk_live") sessTitle else ""
            val liveProgramTitle = if (src == "nrk_live" && !hasLiveSong) sessSub else ""
            val liveMusicTitle = if (hasLiveSong) stTitle else ""
            val liveMusicArtist = if (hasLiveSong && !stArtist.equals(sessTitle, ignoreCase = true)) stArtist else ""
            // An NRK podcast session has no channel. The series is in the stream address, and its name is the subtitle.
            val nrkSeriesSlug = if (src == "nrk_prog") {
                NRK_POD_URL_RE.find(trackUrl)?.groupValues?.get(1).orEmpty()
            } else {
                ""
            }
            val sessChannelId = sess.optString("channel", "").ifBlank { nrkSeriesSlug }
            val sessPodcastUuid = if (src == "podcast") {
                sess.optString("podcast_id", "").trim().let { if (it.isEmpty()) "" else ExtraPodcasts.uuidFor(it) }
            } else {
                sess.optString("podcast_uuid", "").trim()
            }
            val sessPodcastTitle = if (src == "pocket" || src == "nrk_prog" || src == "podcast") sessSub else ""
            val sessBookId = sess.optString("book_id", "").trim()
            return NowPlayingState(
                mode = mode,
                power = power,
                volume = volume,
                maxVol = maxVol,
                title = sessTitle,
                subtitle = sessSub,
                // For a live song without an artist the subtitle is the song title, which must not be shown as an artist.
                artist = if (hasLiveSong && liveMusicArtist.isEmpty()) "" else sessSub,
                album = sess.optString("badge").ifBlank { stAlbum },
                badge = sess.optString("badge").ifBlank { "RallarMekk" },
                source = src,
                isLive = sess.optInt("is_live", 0) == 1,
                channel = sessChannelId,
                lagSec = sess.optInt("lag", 0),
                posSec = sess.optInt("pos", st.optDouble("time", 0.0).toInt()),
                durationSec = sess.optInt("duration", st.optDouble("duration", cur.optDouble("duration", 0.0)).toInt()),
                artworkPath = sessImg,
                fallbackArtworkPath = liveCoverFallback ?: fallbackLogo,
                audioFormatLabel = audioFormat.ifBlank { sess.optString("badge", "") },
                chapters = chapters,
                queueIndex = if (queueTotal > 0) curIndex + 1 else 0,
                queueTotal = queueTotal,
                queueTracks = queueTracks,
                trackId = trackId,
                albumId = albumId,
                artistId = artistId,
                year = year,
                trackNum = trackNum,
                disc = disc,
                trackUrl = trackUrl,
                bitrateLabel = bitrateLabel,
                sampleRateLabel = sampleRateLabel,
                shuffleMode = shuffleMode,
                repeatMode = repeatMode,
                sleepRemainingSec = sleepRemainingSec,
                sleepSecondsRemaining = sleepRemainingSec,
                pocketEpisodeUuid = sess.optString("ep_uuid", "").trim(),
                podcastUuid = sessPodcastUuid,
                podcastTitle = sessPodcastTitle,
                storytelBookId = sessBookId,
                bookId = sessBookId,
                syncedMacs = syncedMacs,
                isLiveRadioSong = hasLiveSong,
                liveChannelName = liveChannelName,
                channelName = liveChannelName,
                channelId = sessChannelId,
                liveProgramTitle = liveProgramTitle,
                epgShowTitle = liveProgramTitle,
                liveMusicTitle = liveMusicTitle,
                liveSongTitle = liveMusicTitle,
                liveMusicArtist = liveMusicArtist,
                liveSongArtist = liveMusicArtist
            )
        }

        val nrkPodMatch = NRK_POD_URL_RE.find(trackUrl)
        if (nrkPodMatch != null) {
            val nrkSlug = nrkPodMatch.groupValues[1]
            val nrkCachedImg = nrkSeriesImageCache[nrkSlug]
            val nrkLogo = LyrionFormatters.logoUrlForKnownRef("nrk", "nrk")
            val primaryNrkArt = stArtwork ?: nrkCachedImg ?: nrkLogo
            return NowPlayingState(
                mode = mode,
                power = power,
                volume = volume,
                maxVol = maxVol,
                title = stTitle.ifBlank { LyrionRpcStrings.provider.nrkPodcasts() },
                subtitle = stArtist.ifBlank { nrkSlug.replace('_', ' ').replaceFirstChar { it.uppercase() } },
                artist = stArtist.ifBlank { nrkSlug },
                album = stAlbum.ifBlank { "NRK Radio" },
                badge = LyrionRpcStrings.provider.nrkPodcasts(),
                source = "nrk_prog",
                isLive = false,
                channel = nrkSlug,
                posSec = st.optDouble("time", 0.0).toInt(),
                durationSec = st.optDouble("duration", cur.optDouble("duration", 0.0)).toInt(),
                artworkPath = primaryNrkArt,
                fallbackArtworkPath = nrkLogo ?: liveCoverFallback,
                audioFormatLabel = audioFormat.ifBlank { LyrionRpcStrings.provider.nrkPodcasts() },
                queueIndex = if (queueTotal > 0) curIndex + 1 else 0,
                queueTotal = queueTotal,
                queueTracks = queueTracks,
                trackId = trackId,
                trackUrl = trackUrl,
                bitrateLabel = bitrateLabel,
                sampleRateLabel = sampleRateLabel,
                shuffleMode = shuffleMode,
                repeatMode = repeatMode,
                sleepRemainingSec = sleepRemainingSec,
                sleepSecondsRemaining = sleepRemainingSec,
                syncedMacs = syncedMacs,
                channelId = nrkSlug,
                podcastTitle = stArtist.ifBlank { nrkSlug.replace('_', ' ').replaceFirstChar { it.uppercase() } }
            )
        }

        val durationSec = st.optDouble("duration", cur.optDouble("duration", 0.0)).toInt()
        val isOnDemandStreamingUrl = trackUrl.contains("youtube", ignoreCase = true) ||
            trackUrl.contains("ytmusic", ignoreCase = true) ||
            trackUrl.contains("tidal", ignoreCase = true) ||
            trackUrl.contains("spotify", ignoreCase = true) ||
            trackUrl.contains("spotty", ignoreCase = true)
        val isRpStream = trackUrl.startsWith("radioparadise://", ignoreCase = true)
        val isRadioMusicStream = isRpStream ||
            (!isOnDemandStreamingUrl &&
                albumId.isBlank() &&
                (trackUrl.startsWith("http://", ignoreCase = true) || trackUrl.startsWith("https://", ignoreCase = true)) &&
                (rawType.trim().equals("Radio", ignoreCase = true) || durationSec <= 0))
        val detectedBadge = detectSourceBadge(cur, remoteMeta)
        val remoteStationTitle = firstNonBlank(cur.optString("remote_title"), remoteMeta?.optString("remote_title"))
        val radioStationName = when {
            !isRadioMusicStream -> ""
            isRpStream -> remoteStationTitle.takeIf { it.contains("paradise", ignoreCase = true) } ?: detectedBadge
            else -> remoteStationTitle.ifBlank { stAlbum }.ifBlank { detectedBadge }
        }
        val hasRadioSong = isRadioMusicStream && stArtist.isNotBlank()
        val subtitle = listOf(stArtist, stAlbum).filter { it.isNotBlank() }.joinToString(" · ")
        return NowPlayingState(
            mode = mode,
            power = power,
            volume = volume,
            maxVol = maxVol,
            title = stTitle.ifBlank { NowPlayingState.IDLE_TITLE_SENTINEL },
            subtitle = subtitle,
            artist = stArtist,
            album = stAlbum,
            badge = detectedBadge,
            source = "music",
            isLive = false,
            posSec = st.optDouble("time", 0.0).toInt(),
            durationSec = durationSec,
            artworkPath = stArtwork ?: liveCoverFallback,
            fallbackArtworkPath = liveCoverFallback,
            audioFormatLabel = audioFormat.ifBlank { "Lyrion" },
            queueIndex = if (queueTotal > 0) curIndex + 1 else 0,
            queueTotal = queueTotal,
            queueTracks = queueTracks,
            trackId = trackId,
            albumId = albumId,
            artistId = artistId,
            year = year,
            trackNum = trackNum,
            disc = disc,
            trackUrl = trackUrl,
            bitrateLabel = bitrateLabel,
            sampleRateLabel = sampleRateLabel,
            shuffleMode = shuffleMode,
            repeatMode = repeatMode,
            sleepRemainingSec = sleepRemainingSec,
            sleepSecondsRemaining = sleepRemainingSec,
            syncedMacs = syncedMacs,
            isLiveRadioSong = hasRadioSong,
            liveChannelName = radioStationName,
            channelName = radioStationName,
            liveMusicTitle = if (hasRadioSong) stTitle else "",
            liveSongTitle = if (hasRadioSong) stTitle else "",
            liveMusicArtist = if (hasRadioSong) stArtist else "",
            liveSongArtist = if (hasRadioSong) stArtist else ""
        )
    }

    fun jumpToQueueIndex(mac: String, index: Int) {
        call(mac, listOf("playlist", "index", index.coerceAtLeast(0).toString()))
    }

    fun fetchStorytelBooks(mac: String): List<StorytelBook> {
        val res = call(mac, listOf("trm", "st_books"), readTimeoutMs = 12_000)
        val arr = res.optJSONArray("books_loop") ?: return emptyList()
        val out = mutableListOf<StorytelBook>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val rawCover = o.optString("image").ifBlank { o.optString("cover", "") }
            out.add(
                StorytelBook(
                    id = o.opt("id")?.toString().orEmpty(),
                    title = o.optString("title", LyrionRpcStrings.provider.fallbackAudiobook()),
                    author = o.optString("author").ifBlank { o.optString("narrator", "Storytel") },
                    posSec = o.optInt("pos", 0),
                    durationSec = o.optInt("duration", 0),
                    imagePath = LyrionFormatters.normalizeArtworkUrl(rawCover)
                )
            )
        }
        return out
    }

    /**
     * Fetches the exact audiobook that `trm st_play resume:1` will start on [mac], enriched from [cachedBooks] when available.
     * Null means that there is nothing to resume. Network and server errors are thrown.
     */
    fun fetchStorytelResumePreview(
        mac: String,
        cachedBooks: List<StorytelBook> = emptyList()
    ): DirectResumePreview? {
        val cleanMac = mac.trim()
        if (cleanMac.isEmpty()) return null
        val res = call(cleanMac, listOf("trm", "st_resume_info", "mac:$cleanMac"), readTimeoutMs = 6_000)
        val id = res.optString("id", "").trim()
        val title = res.optString("title", "").trim()
        val img = LyrionFormatters.normalizeArtworkUrl(res.optString("image", ""))
        val matched = when {
            id.isNotEmpty() -> cachedBooks.firstOrNull { it.id == id }
                ?: cachedBooks.firstOrNull { title.isNotEmpty() && it.title.equals(title, ignoreCase = true) }
            title.isNotEmpty() -> cachedBooks.firstOrNull { it.title.equals(title, ignoreCase = true) }
            else -> cachedBooks.firstOrNull()
        }
        val effectiveTitle = title.ifBlank { matched?.title.orEmpty() }
        if (effectiveTitle.isEmpty()) return null
        return DirectResumePreview(
            id = id.ifBlank { matched?.id.orEmpty() },
            title = effectiveTitle,
            subtitle = matched?.author?.trim().orEmpty(),
            imagePath = img ?: matched?.imagePath,
            posSec = matched?.posSec ?: 0,
            durationSec = matched?.durationSec ?: 0
        )
    }

    private fun fetchPocketAccountsOrNull(): List<PocketAccountInfo>? {
        val res = runCatching { call("", listOf("trm", "pc_accounts")) }.getOrNull() ?: return null
        val accsArr = res.optJSONArray("accounts_loop")
        if (accsArr == null) {
            lastKnownPocketAccountCount = 0
            return emptyList()
        }
        val out = mutableListOf<PocketAccountInfo>()
        for (i in 0 until accsArr.length()) {
            val o = accsArr.optJSONObject(i) ?: continue
            val id = o.optString("id", "").trim()
            if (id.isEmpty()) continue
            val label = o.optString("label", "").trim().ifEmpty { id }
            val email = o.optString("email", "").trim()
            out.add(PocketAccountInfo(id = id, label = label, email = email))
        }
        lastKnownPocketAccountCount = out.size
        return out
    }

    fun fetchPocketAccounts(): List<PocketAccountInfo> = fetchPocketAccountsOrNull() ?: emptyList()

    private fun lookupPreferredPocketAccount(cleanMacKey: String): String {
        if (cleanMacKey.isEmpty()) return ""
        userChosenPocketAccByMac[cleanMacKey]?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
        sharedChosenPocketAccByMac[cleanMacKey]?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
        return pocketPrefsReader?.invoke(cleanMacKey)?.trim().orEmpty()
    }

    fun setPreferredPocketAccountForMac(mac: String, accountId: String) {
        val key = mac.trim().lowercase()
        if (key.isEmpty()) return
        val clean = accountId.trim()
        if (clean.isEmpty()) {
            userChosenPocketAccByMac.remove(key)
            if (pocketPrefsWriter != null) {
                sharedChosenPocketAccByMac.remove(key)
                pocketPrefsWriter?.invoke(key, "")
            }
        } else {
            userChosenPocketAccByMac[key] = clean
            if (pocketPrefsWriter != null) {
                sharedChosenPocketAccByMac[key] = clean
                pocketPrefsWriter?.invoke(key, clean)
            }
        }
    }

    fun hasBoardLockedPocketAccount(mac: String): Boolean {
        val key = mac.trim().lowercase()
        return key.isNotEmpty() && !pocketAccByMac[key].isNullOrBlank()
    }

    fun needsPocketAccountSelection(mac: String): Boolean {
        val resolved = resolvePocketAccount(mac)
        return resolved.isEmpty() && lastKnownPocketAccountCount > 1
    }

    fun resolvePocketAccount(mac: String): String {
        val key = mac.trim().lowercase()
        if (key.isNotEmpty()) {
            pocketAccByMac[key]?.takeIf { it.isNotEmpty() }?.let { return it }
            val boardRes = runCatching { call(mac, listOf("trm", "board", "mac:$mac")) }.getOrNull()
            val boardAcc = boardRes?.optString("pocket_acc", "")?.trim().orEmpty()
            if (boardAcc.isNotEmpty()) {
                pocketAccByMac[key] = boardAcc
                return boardAcc
            }
        }

        val chosen = lookupPreferredPocketAccount(key)
        val accounts = fetchPocketAccountsOrNull()
        if (accounts == null) {
            return chosen
        }
        if (accounts.size == 1) {
            return accounts[0].id
        }

        if (chosen.isNotEmpty() && accounts.any { it.id == chosen }) {
            return chosen
        }

        // Pocket Casts er personlig: lån aldri en annen spillers konto når flere kontoer finnes.
        return ""
    }

    /** Fetches a paginated Pocket Casts episode list (`in_progress`, `up_next`, `new_releases`, `starred`, `history`). */
    fun fetchPocketListPage(
        mac: String,
        tab: String,
        offset: Int = 0,
        limit: Int = 80
    ): PocketListPage<PocketEpisode> =
        fetchPocketEpisodesPage(mac = mac, tab = tab, offset = offset, limit = limit, query = "")

    /**
     * Fetches the exact Pocket Casts episode that `trm pc_play resume:1` will start on [mac].
     * Never borrows another player's account when multiple accounts exist on the server.
     * Null means that there is nothing to resume. Network and server errors are thrown.
     */
    fun fetchPocketResumePreview(mac: String): DirectResumePreview? {
        val cleanMac = mac.trim()
        if (cleanMac.isEmpty()) return null
        if (!fetchPocketRightsAllowed(cleanMac)) return null
        val acc = resolvePocketAccount(cleanMac)
        if (acc.isEmpty() && lastKnownPocketAccountCount > 1) {
            return DirectResumePreview(needsAccountSelection = true)
        }
        val cmd = mutableListOf<Any>("trm", "pc_resume_info")
        if (acc.isNotEmpty()) cmd.add("acc:$acc")
        val res = call(cleanMac, cmd, readTimeoutMs = 8_000)
        val epTitle = res.optString("title", "").trim()
        val podTitle = res.optString("podcast_title", "").trim()
        val img = LyrionFormatters.normalizeArtworkUrl(res.optString("image", ""))
        if (epTitle.isEmpty() && podTitle.isEmpty()) return null
        // The server resumes the first Up Next episode, and otherwise the latest one in progress.
        val matched = if (epTitle.isEmpty()) {
            null
        } else {
            sequenceOf("up_next" to 1, "in_progress" to 12).firstNotNullOfOrNull { (tab, limit) ->
                runCatching { fetchPocketListPage(cleanMac, tab, offset = 0, limit = limit).items }
                    .getOrNull().orEmpty()
                    .firstOrNull { it.title.equals(epTitle, ignoreCase = true) }
            }
        }
        val primary = epTitle.ifBlank { podTitle }
        val secondary = podTitle.takeIf { it.isNotBlank() && !it.equals(primary, ignoreCase = true) }.orEmpty()
        return DirectResumePreview(
            id = matched?.uuid.orEmpty(),
            title = primary,
            subtitle = secondary,
            imagePath = img ?: matched?.imagePath,
            posSec = matched?.posSec ?: 0,
            durationSec = matched?.durationSec ?: 0,
            episode = matched
        )
    }

    fun fetchPocketEpisodesPage(
        mac: String,
        tab: String,
        offset: Int = 0,
        limit: Int = 500,
        query: String = ""
    ): PocketListPage<PocketEpisode> {
        val safeOffset = offset.coerceAtLeast(0)
        val safeLimit = limit.coerceIn(1, 1000)
        val acc = resolvePocketAccount(mac)
        if (acc.isEmpty() && lastKnownPocketAccountCount > 1) {
            return PocketListPage(emptyList(), total = 0, offset = safeOffset, hasMore = false)
        }
        val cmd = mutableListOf<Any>(
            "trm", "pc_list",
            "tab:$tab",
            "offset:$safeOffset",
            "limit:$safeLimit"
        )
        val trimmedQ = query.trim()
        if (trimmedQ.isNotEmpty()) cmd.add("q:$trimmedQ")
        if (acc.isNotEmpty()) cmd.add("acc:$acc")
        val res = call(mac, cmd, readTimeoutMs = 12_000)
        val arr = res.optJSONArray("items_loop")
        val out = mutableListOf<PocketEpisode>()
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val podUuid = o.optString("podcast_uuid", "")
                val rawCover = o.optString("image").ifBlank {
                    if (podUuid.isNotBlank()) "https://static.pocketcasts.com/discover/images/200/$podUuid.jpg" else ""
                }
                out.add(
                    PocketEpisode(
                        uuid = o.optString("uuid", ""),
                        podcastUuid = podUuid,
                        title = o.optString("title", LyrionRpcStrings.provider.fallbackEpisode()),
                        podcastTitle = o.optString("podcast_title", "Pocket Casts"),
                        url = o.optString("url", ""),
                        posSec = o.optInt("pos", 0),
                        durationSec = o.optInt("duration", 0),
                        imagePath = LyrionFormatters.normalizeArtworkUrl(rawCover),
                        published = o.optString("published", ""),
                        starred = o.optInt("starred", 0) == 1,
                        archived = o.optInt("archived", 0) == 1,
                        status = o.optInt("status", 0)
                    )
                )
            }
        }
        val total = res.optInt("total", out.size)
        val resOffset = res.optInt("offset", safeOffset)
        val hasMore = res.optInt("has_more", 0) == 1
        return PocketListPage(items = out.distinctEpisodes(), total = total, offset = resOffset, hasMore = hasMore)
    }

    fun fetchPocketEpisodes(mac: String, tab: String): List<PocketEpisode> {
        val acc = resolvePocketAccount(mac)
        if (acc.isEmpty() && lastKnownPocketAccountCount > 1) return emptyList()
        val cmd = mutableListOf<Any>("trm", "pc_list", "tab:$tab")
        if (acc.isNotEmpty()) cmd.add("acc:$acc")
        val res = call(mac, cmd, readTimeoutMs = 12_000)
        val arr = res.optJSONArray("items_loop") ?: return emptyList()
        val out = mutableListOf<PocketEpisode>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val podUuid = o.optString("podcast_uuid", "")
            val rawCover = o.optString("image").ifBlank {
                if (podUuid.isNotBlank()) "https://static.pocketcasts.com/discover/images/200/$podUuid.jpg" else ""
            }
            out.add(
                PocketEpisode(
                    uuid = o.optString("uuid", ""),
                    podcastUuid = podUuid,
                    title = o.optString("title", LyrionRpcStrings.provider.fallbackEpisode()),
                    podcastTitle = o.optString("podcast_title", "Pocket Casts"),
                    url = o.optString("url", ""),
                    posSec = o.optInt("pos", 0),
                    durationSec = o.optInt("duration", 0),
                    imagePath = LyrionFormatters.normalizeArtworkUrl(rawCover),
                    published = o.optString("published", ""),
                    starred = o.optInt("starred", 0) == 1,
                    archived = o.optInt("archived", 0) == 1,
                    status = o.optInt("status", 0)
                )
            )
        }
        return out
    }

    fun fetchPocketSubscriptionsPage(
        mac: String,
        offset: Int = 0,
        limit: Int = 500,
        query: String = ""
    ): PocketListPage<PocketSubscription> {
        val safeOffset = offset.coerceAtLeast(0)
        val safeLimit = limit.coerceIn(1, 1000)
        val acc = resolvePocketAccount(mac)
        if (acc.isEmpty() && lastKnownPocketAccountCount > 1) {
            return PocketListPage(emptyList(), total = 0, offset = safeOffset, hasMore = false)
        }
        val cmd = mutableListOf<Any>(
            "trm", "pc_list",
            "tab:subs",
            "offset:$safeOffset",
            "limit:$safeLimit"
        )
        val trimmedQ = query.trim()
        if (trimmedQ.isNotEmpty()) cmd.add("q:$trimmedQ")
        if (acc.isNotEmpty()) cmd.add("acc:$acc")
        val res = call(mac, cmd, readTimeoutMs = 12_000)
        val arr = res.optJSONArray("items_loop")
        val out = mutableListOf<PocketSubscription>()
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val uuid = o.optString("uuid", "").trim()
                if (uuid.isEmpty()) continue
                val rawCover = o.optString("image").ifBlank {
                    "https://static.pocketcasts.com/discover/images/200/$uuid.jpg"
                }
                out.add(
                    PocketSubscription(
                        uuid = uuid,
                        title = o.optString("title", LyrionRpcStrings.provider.fallbackPodcast()),
                        author = o.optString("author", ""),
                        imagePath = LyrionFormatters.normalizeArtworkUrl(rawCover)
                    )
                )
            }
        }
        val total = res.optInt("total", out.size)
        val resOffset = res.optInt("offset", safeOffset)
        val hasMore = res.optInt("has_more", 0) == 1
        return PocketListPage(items = out.distinctBy { it.uuid }, total = total, offset = resOffset, hasMore = hasMore)
    }

    fun fetchPocketSubscriptions(mac: String): List<PocketSubscription> {
        val acc = resolvePocketAccount(mac)
        if (acc.isEmpty() && lastKnownPocketAccountCount > 1) return emptyList()
        val cmd = mutableListOf<Any>("trm", "pc_list", "tab:subs")
        if (acc.isNotEmpty()) cmd.add("acc:$acc")
        val res = call(mac, cmd, readTimeoutMs = 12_000)
        val arr = res.optJSONArray("items_loop") ?: return emptyList()
        val out = mutableListOf<PocketSubscription>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val uuid = o.optString("uuid", "").trim()
            if (uuid.isEmpty()) continue
            val rawCover = o.optString("image").ifBlank {
                "https://static.pocketcasts.com/discover/images/200/$uuid.jpg"
            }
            out.add(
                PocketSubscription(
                    uuid = uuid,
                    title = o.optString("title", LyrionRpcStrings.provider.fallbackPodcast()),
                    author = o.optString("author", ""),
                    imagePath = LyrionFormatters.normalizeArtworkUrl(rawCover),
                    sortPosition = if (o.isNull("sort_position")) null else o.optInt("sort_position")
                )
            )
        }
        return out.distinctBy { it.uuid }
    }

    /** Podcasts from other services. Null when the server has no such collection. */
    fun fetchExtraPodcasts(mac: String, force: Boolean = false): ExtraPodcasts? {
        if (call("", listOf("can", "trm", "pod_list", "?"), readTimeoutMs = 4_000).optInt("_can", 0) != 1) return null
        val acc = resolvePocketAccount(mac)
        if (acc.isEmpty()) return null
        val cmd = mutableListOf<Any>("trm", "pod_list", "acc:$acc")
        if (force) cmd.add("force:1")
        return parseExtraPodcasts(call(mac, cmd, readTimeoutMs = 35_000))
    }

    fun fetchExtraPodcastEpisodes(
        mac: String,
        podcast: PocketSubscription,
        offset: Int = 0,
        limit: Int = 50
    ): PocketListPage<PocketEpisode> {
        val cmd = mutableListOf<Any>(
            "trm", "pod_episodes",
            "id:${ExtraPodcasts.serverIdOf(podcast.uuid)}",
            "offset:$offset",
            "limit:$limit"
        )
        val acc = resolvePocketAccount(mac)
        if (acc.isNotEmpty()) cmd.add("acc:$acc")
        return parseExtraEpisodes(call(mac, cmd, readTimeoutMs = 35_000), podcast, offset)
    }

    fun playExtraEpisode(mac: String, ep: PocketEpisode, startPosSec: Int? = null) {
        val cmd = mutableListOf<Any>(
            "trm", "pod_play",
            "id:${ep.uuid}",
            "podcast_id:${ExtraPodcasts.serverIdOf(ep.podcastUuid)}",
            "title:${ep.title}",
            "podcast_title:${ep.podcastTitle}",
            "duration:${ep.durationSec}"
        )
        if (startPosSec != null) cmd.add("start_pos:${startPosSec.coerceAtLeast(0)}")
        val acc = resolvePocketAccount(mac)
        if (acc.isNotEmpty()) cmd.add("acc:$acc")
        call(mac, cmd, readTimeoutMs = 30_000)
    }

    fun fetchPocketPodcastDetail(
        mac: String,
        podcastUuid: String,
        fallbackPodcastTitle: String = "",
        offset: Int = 0,
        limit: Int = 50,
        sort: PocketSortOrder = PocketSortOrder.NEWEST,
        query: String = "",
        force: Boolean = false,
        includeArchived: Boolean = false
    ): PocketPodcastDetail {
        val safeOffset = offset.coerceAtLeast(0)
        val safeLimit = limit.coerceIn(1, 500)
        val acc = resolvePocketAccount(mac)
        if (acc.isEmpty() && lastKnownPocketAccountCount > 1) {
            return PocketPodcastDetail(
                uuid = podcastUuid,
                title = fallbackPodcastTitle,
                author = "",
                description = "",
                category = "",
                episodeFrequency = "",
                imagePath = "",
                subscribed = false,
                defaultSort = sort,
                totalEpisodes = 0,
                unfilteredTotal = 0,
                offset = safeOffset,
                limit = safeLimit,
                sort = sort,
                hasMore = false,
                episodes = emptyList()
            )
        }
        val cmd = mutableListOf<Any>(
            "trm", "pc_pod",
            "uuid:$podcastUuid",
            "offset:$safeOffset",
            "limit:$safeLimit",
            "sort:${sort.rpcValue}"
        )
        val trimmedQuery = query.trim()
        if (trimmedQuery.isNotEmpty()) cmd.add("q:$trimmedQuery")
        if (force) cmd.add("force:1")
        if (includeArchived) cmd.add("include_archived:1")
        if (acc.isNotEmpty()) cmd.add("acc:$acc")
        val res = call(mac, cmd, readTimeoutMs = 15_000)

        val resolvedUuid = res.optString("uuid").ifBlank { podcastUuid }
        val podTitle = res.optString("title").ifBlank { fallbackPodcastTitle }
        val rawPodCover = res.optString("image").ifBlank {
            if (resolvedUuid.isNotBlank()) "https://static.pocketcasts.com/discover/images/200/$resolvedUuid.jpg" else ""
        }
        val podImagePath = LyrionFormatters.normalizeArtworkUrl(rawPodCover).orEmpty()

        val arr = res.optJSONArray("episodes_loop")
        val episodes = mutableListOf<PocketEpisode>()
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val puuid = o.optString("podcast_uuid").ifBlank { resolvedUuid }
                val rawCover = o.optString("image").ifBlank {
                    if (puuid.isNotBlank()) "https://static.pocketcasts.com/discover/images/200/$puuid.jpg" else ""
                }
                episodes.add(
                    PocketEpisode(
                        uuid = o.optString("uuid", ""),
                        podcastUuid = puuid,
                        title = o.optString("title", LyrionRpcStrings.provider.fallbackEpisode()),
                        podcastTitle = o.optString("podcast_title").ifBlank { podTitle },
                        url = o.optString("url", ""),
                        posSec = o.optInt("pos", 0),
                        durationSec = o.optInt("duration", 0),
                        imagePath = LyrionFormatters.normalizeArtworkUrl(rawCover),
                        published = o.optString("published", ""),
                        season = o.optInt("season", 0),
                        episodeNumber = o.optInt("number", 0),
                        episodeType = o.optString("episode_type", ""),
                        starred = o.optInt("starred", 0) == 1,
                        archived = o.optInt("archived", 0) == 1,
                        status = o.optInt("status", 0)
                    )
                )
            }
        }
        val totalEpisodes = res.optInt("total_episodes", episodes.size)
        val unfilteredTotal = res.optInt("unfiltered_total", totalEpisodes)
        return PocketPodcastDetail(
            uuid = resolvedUuid,
            title = podTitle,
            author = res.optString("author", ""),
            description = res.optString("description", ""),
            category = res.optString("category", ""),
            episodeFrequency = res.optString("episode_frequency", ""),
            imagePath = podImagePath,
            subscribed = res.optInt("subscribed", 0) == 1,
            defaultSort = PocketSortOrder.fromRpcValue(res.optString("default_sort", "")),
            totalEpisodes = totalEpisodes,
            unfilteredTotal = unfilteredTotal,
            offset = res.optInt("offset", safeOffset),
            limit = res.optInt("limit", safeLimit),
            sort = PocketSortOrder.fromRpcValue(res.optString("sort", sort.rpcValue)),
            hasMore = res.optInt("has_more", 0) == 1,
            episodes = episodes.distinctEpisodes()
        )
    }

    fun fetchPocketPodcastEpisodes(mac: String, podcastUuid: String, fallbackPodcastTitle: String): List<PocketEpisode> =
        fetchPocketPodcastDetail(
            mac = mac,
            podcastUuid = podcastUuid,
            fallbackPodcastTitle = fallbackPodcastTitle,
            offset = 0,
            limit = 100
        ).episodes

    fun searchPocketCasts(
        mac: String,
        query: String,
        type: String = "all",
        offset: Int = 0,
        limit: Int = 40
    ): PocketSearchResults {
        val cleanQuery = query.trim()
        if (cleanQuery.isEmpty()) {
            return PocketSearchResults(query = "", podcasts = emptyList(), episodes = emptyList())
        }
        val acc = resolvePocketAccount(mac)
        if (acc.isEmpty() && lastKnownPocketAccountCount > 1) {
            return PocketSearchResults(query = cleanQuery, podcasts = emptyList(), episodes = emptyList())
        }
        val cleanType = type.trim().lowercase().ifBlank { "all" }
        val cmd = mutableListOf<Any>(
            "trm", "pc_search",
            "q:$cleanQuery",
            "type:$cleanType",
            "offset:${offset.coerceAtLeast(0)}",
            "limit:${limit.coerceIn(1, 100)}"
        )
        if (acc.isNotEmpty()) cmd.add("acc:$acc")
        val res = call(mac, cmd, readTimeoutMs = 15_000)

        val podcasts = mutableListOf<PocketSearchPodcast>()
        val podArr = res.optJSONArray("podcasts_loop")
        if (podArr != null) {
            for (i in 0 until podArr.length()) {
                val o = podArr.optJSONObject(i) ?: continue
                val uuid = o.optString("uuid", "").trim()
                if (uuid.isEmpty()) continue
                val rawCover = o.optString("image").ifBlank {
                    "https://static.pocketcasts.com/discover/images/200/$uuid.jpg"
                }
                podcasts.add(
                    PocketSearchPodcast(
                        uuid = uuid,
                        title = o.optString("title", LyrionRpcStrings.provider.fallbackPodcast()),
                        author = o.optString("author", ""),
                        imagePath = LyrionFormatters.normalizeArtworkUrl(rawCover).orEmpty(),
                        subscribed = o.optInt("subscribed", 0) == 1
                    )
                )
            }
        }

        val episodes = mutableListOf<PocketEpisode>()
        val epArr = res.optJSONArray("episodes_loop")
        if (epArr != null) {
            for (i in 0 until epArr.length()) {
                val o = epArr.optJSONObject(i) ?: continue
                val podUuid = o.optString("podcast_uuid", "")
                val rawCover = o.optString("image").ifBlank {
                    if (podUuid.isNotBlank()) "https://static.pocketcasts.com/discover/images/200/$podUuid.jpg" else ""
                }
                episodes.add(
                    PocketEpisode(
                        uuid = o.optString("uuid", ""),
                        podcastUuid = podUuid,
                        title = o.optString("title", LyrionRpcStrings.provider.fallbackEpisode()),
                        podcastTitle = o.optString("podcast_title", "Pocket Casts"),
                        url = o.optString("url", ""),
                        posSec = o.optInt("pos", 0),
                        durationSec = o.optInt("duration", 0),
                        imagePath = LyrionFormatters.normalizeArtworkUrl(rawCover),
                        published = o.optString("published", "")
                    )
                )
            }
        }

        return PocketSearchResults(
            query = res.optString("query").ifBlank { cleanQuery },
            podcasts = podcasts.distinctBy { it.uuid },
            episodes = episodes.distinctEpisodes()
        )
    }

    fun defaultPocketDiscoverLang(): String {
        val lang = java.util.Locale.getDefault().language.lowercase(java.util.Locale.ROOT)
        return if (lang == "nb" || lang == "nn" || lang == "no") "NO" else "EN"
    }

    private fun normalizePocketDiscoverLang(raw: String): String {
        val low = raw.trim().lowercase(java.util.Locale.ROOT)
        return if (low == "no" || low == "nb" || low == "nn") "NO" else "EN"
    }

    fun fetchPocketDiscover(
        mac: String,
        region: String? = null,
        saveRegion: Boolean = false,
        lang: String = defaultPocketDiscoverLang()
    ): PocketDiscoverIndex {
        val acc = resolvePocketAccount(mac)
        if (acc.isEmpty() && lastKnownPocketAccountCount > 1) {
            return PocketDiscoverIndex(
                region = "",
                regionName = "",
                regions = emptyList(),
                sections = emptyList(),
                categories = emptyList()
            )
        }
        val cmd = mutableListOf<Any>("trm", "pc_discover")
        val cleanRegion = region?.trim()?.lowercase().orEmpty()
        if (cleanRegion.isNotEmpty()) cmd.add("region:$cleanRegion")
        if (saveRegion) cmd.add("save_region:1")
        cmd.add("lang:${normalizePocketDiscoverLang(lang)}")
        if (acc.isNotEmpty()) cmd.add("acc:$acc")
        val res = call(mac, cmd, readTimeoutMs = 15_000)

        val regions = mutableListOf<PocketDiscoverRegion>()
        val regArr = res.optJSONArray("regions_loop")
        if (regArr != null) {
            for (i in 0 until regArr.length()) {
                val o = regArr.optJSONObject(i) ?: continue
                val code = o.optString("code", "").trim()
                if (code.isEmpty()) continue
                regions.add(
                    PocketDiscoverRegion(
                        code = code,
                        name = o.optString("name", code).ifBlank { code }
                    )
                )
            }
        }

        val sections = mutableListOf<PocketDiscoverSection>()
        val secArr = res.optJSONArray("sections_loop")
        if (secArr != null) {
            for (i in 0 until secArr.length()) {
                val o = secArr.optJSONObject(i) ?: continue
                val sourceId = o.optString("source_id", "").trim()
                if (sourceId.isEmpty()) continue
                sections.add(
                    PocketDiscoverSection(
                        id = o.optString("id", sourceId),
                        title = o.optString("title", ""),
                        kind = o.optString("kind", ""),
                        style = o.optString("style", ""),
                        sourceId = sourceId
                    )
                )
            }
        }

        val categories = mutableListOf<PocketDiscoverCategory>()
        val catArr = res.optJSONArray("categories_loop")
        if (catArr != null) {
            for (i in 0 until catArr.length()) {
                val o = catArr.optJSONObject(i) ?: continue
                val sourceId = o.optString("source_id", "").trim()
                if (sourceId.isEmpty()) continue
                categories.add(
                    PocketDiscoverCategory(
                        id = o.optInt("id", 0),
                        name = o.optString("name", ""),
                        sourceId = sourceId
                    )
                )
            }
        }

        return PocketDiscoverIndex(
            region = res.optString("region", ""),
            regionName = res.optString("region_name", ""),
            regions = regions.distinctBy { it.code },
            sections = sections.distinctBy { it.id to it.sourceId },
            categories = categories
        )
    }

    fun fetchPocketDiscoverList(
        mac: String,
        sourceId: String,
        region: String? = null,
        offset: Int = 0,
        limit: Int = 40,
        lang: String = defaultPocketDiscoverLang()
    ): PocketDiscoverListPage {
        val safeOffset = offset.coerceAtLeast(0)
        val safeLimit = limit.coerceIn(1, 100)
        val acc = resolvePocketAccount(mac)
        if (acc.isEmpty() && lastKnownPocketAccountCount > 1) {
            return PocketDiscoverListPage(
                title = "",
                subtitle = "",
                description = "",
                items = emptyList(),
                total = 0,
                offset = safeOffset,
                hasMore = false
            )
        }
        val cmd = mutableListOf<Any>(
            "trm", "pc_discover_list",
            "source_id:${sourceId.trim()}",
            "offset:$safeOffset",
            "limit:$safeLimit"
        )
        val cleanRegion = region?.trim()?.lowercase().orEmpty()
        if (cleanRegion.isNotEmpty()) cmd.add("region:$cleanRegion")
        cmd.add("lang:${normalizePocketDiscoverLang(lang)}")
        if (acc.isNotEmpty()) cmd.add("acc:$acc")
        val res = call(mac, cmd, readTimeoutMs = 15_000)

        val items = mutableListOf<PocketDiscoverItem>()
        val arr = res.optJSONArray("items_loop")
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val itemType = o.optString("item_type", "podcast").ifBlank { "podcast" }
                val uuid = o.optString("uuid", "")
                val podcastUuid = o.optString("podcast_uuid", "")
                val coverUuid = podcastUuid.ifBlank { if (itemType != "episode") uuid else "" }
                val rawCover = o.optString("image").ifBlank {
                    if (coverUuid.isNotBlank()) "https://static.pocketcasts.com/discover/images/200/$coverUuid.jpg" else ""
                }
                items.add(
                    PocketDiscoverItem(
                        itemType = itemType,
                        uuid = uuid,
                        podcastUuid = podcastUuid,
                        podcastTitle = o.optString("podcast_title", ""),
                        title = o.optString("title", ""),
                        author = o.optString("author", ""),
                        description = o.optString("description", ""),
                        url = o.optString("url", ""),
                        durationSec = o.optInt("duration", 0),
                        published = o.optString("published", ""),
                        imagePath = LyrionFormatters.normalizeArtworkUrl(rawCover).orEmpty(),
                        subscribed = o.optInt("subscribed", 0) == 1
                    )
                )
            }
        }

        return PocketDiscoverListPage(
            title = res.optString("title", ""),
            subtitle = res.optString("subtitle", ""),
            description = res.optString("description", ""),
            items = items.distinctBy { Triple(it.itemType, it.uuid, it.title) },
            total = res.optInt("total", items.size),
            offset = res.optInt("offset", safeOffset),
            hasMore = res.optInt("has_more", 0) == 1
        )
    }

    fun setPocketSubscription(mac: String, podcastUuid: String, subscribe: Boolean): Boolean {
        val acc = resolvePocketAccount(mac)
        if (acc.isEmpty() && lastKnownPocketAccountCount > 1) {
            throw IOException(LyrionRpcStrings.provider.errorChoosePocketAccount())
        }
        val subCmd = if (subscribe) "pc_subscribe" else "pc_unsubscribe"
        val cmd = mutableListOf<Any>("trm", subCmd, "uuid:${podcastUuid.trim()}")
        if (acc.isNotEmpty()) cmd.add("acc:$acc")
        val res = call(mac, cmd, readTimeoutMs = 15_000)
        return res.optInt("ok", 0) == 1
    }

    /** Fetches Pocket Casts episode details, readable show notes, and chapters via `trm pc_episode_info`. */
    fun fetchPocketEpisodeDetails(
        mac: String,
        podcastUuid: String,
        episodeUuid: String
    ): PocketEpisodeDetails {
        val cleanPod = podcastUuid.trim()
        val cleanEp = episodeUuid.trim()
        val acc = resolvePocketAccount(mac)
        if (acc.isEmpty() && lastKnownPocketAccountCount > 1) {
            return PocketEpisodeDetails(
                uuid = cleanEp,
                podcastUuid = cleanPod,
                title = "",
                podcastTitle = "",
                published = "",
                durationSec = null,
                posSec = null,
                status = null,
                starred = null,
                archived = null,
                imagePath = "",
                showNotes = "",
                hasShowNotes = false,
                chapters = emptyList()
            )
        }
        val cmd = mutableListOf<Any>(
            "trm", "pc_episode_info",
            "uuid:$cleanEp",
            "podcast:$cleanPod"
        )
        if (acc.isNotEmpty()) cmd.add("acc:$acc")
        val res = call(mac, cmd, readTimeoutMs = 15_000)

        val resolvedUuid = res.optString("uuid").ifBlank { cleanEp }
        val resolvedPodUuid = res.optString("podcast_uuid").ifBlank { cleanPod }
        val rawCover = res.optString("image").ifBlank {
            if (resolvedPodUuid.isNotBlank()) "https://static.pocketcasts.com/discover/images/200/$resolvedPodUuid.jpg" else ""
        }
        val showNotes = res.optString("show_notes", "")
        val hasShowNotes = if (res.has("has_show_notes")) {
            res.optInt("has_show_notes", 0) == 1
        } else {
            showNotes.isNotBlank()
        }
        return PocketEpisodeDetails(
            uuid = resolvedUuid,
            podcastUuid = resolvedPodUuid,
            title = res.optString("title", ""),
            podcastTitle = res.optString("podcast_title", ""),
            published = res.optString("published", ""),
            durationSec = if (res.has("duration") && !res.isNull("duration")) res.optInt("duration") else null,
            posSec = if (res.has("pos") && !res.isNull("pos")) res.optInt("pos") else null,
            status = if (res.has("status") && !res.isNull("status")) res.optInt("status") else null,
            starred = if (res.has("starred") && !res.isNull("starred")) res.optInt("starred") == 1 else null,
            archived = if (res.has("archived") && !res.isNull("archived")) res.optInt("archived") == 1 else null,
            imagePath = LyrionFormatters.normalizeArtworkUrl(rawCover).orEmpty(),
            showNotes = showNotes,
            hasShowNotes = hasShowNotes,
            chapters = parseChapters(res.optJSONArray("chapters_loop"))
        )
    }

    /** Mutates the Pocket Casts Up Next queue via `trm pc_upnext`. */
    fun mutatePocketUpNext(
        mac: String,
        op: PocketUpNextOp,
        ep: PocketEpisode? = null,
        episodeUuid: String = ep?.uuid.orEmpty(),
        toIndex: Int? = null,
        dir: String? = null,
        uuids: List<String>? = null,
        confirm: Boolean = false
    ): Boolean {
        val acc = resolvePocketAccount(mac)
        if (acc.isEmpty() && lastKnownPocketAccountCount > 1) {
            throw IOException(LyrionRpcStrings.provider.errorChoosePocketAccount())
        }
        val cmd = mutableListOf<Any>("trm", "pc_upnext", "op:${op.rpcValue}")
        val cleanUuid = episodeUuid.trim()
        if (cleanUuid.isNotEmpty()) cmd.add("uuid:$cleanUuid")
        if (ep != null) {
            if (ep.podcastUuid.isNotBlank()) cmd.add("podcast:${ep.podcastUuid.trim()}")
            if (ep.title.isNotBlank()) cmd.add("title:${ep.title}")
            if (ep.url.isNotBlank()) cmd.add("url:${ep.url}")
            if (ep.published.isNotBlank()) cmd.add("published:${ep.published}")
        }
        if (toIndex != null) cmd.add("to_index:${toIndex.coerceAtLeast(0)}")
        val cleanDir = dir?.trim()?.lowercase().orEmpty()
        if (cleanDir.isNotEmpty()) cmd.add("dir:$cleanDir")
        if (!uuids.isNullOrEmpty()) {
            val joined = uuids.map { it.trim() }.filter { it.isNotEmpty() }.joinToString(",")
            if (joined.isNotEmpty()) cmd.add("uuids:$joined")
        }
        if (confirm) cmd.add("confirm:1")
        if (acc.isNotEmpty()) cmd.add("acc:$acc")
        val res = call(mac, cmd, readTimeoutMs = 15_000)
        return res.optInt("ok", 0) == 1
    }

    /** Updates played, starred, or archived state for a Pocket Casts episode via `trm pc_ep_state`. */
    fun setPocketEpisodeState(
        mac: String,
        podcastUuid: String,
        episodeUuid: String,
        played: Boolean? = null,
        starred: Boolean? = null,
        archived: Boolean? = null,
        durationSec: Int = 0
    ): PocketEpisodeStateResult {
        val acc = resolvePocketAccount(mac)
        if (acc.isEmpty() && lastKnownPocketAccountCount > 1) {
            throw IOException(LyrionRpcStrings.provider.errorChoosePocketAccount())
        }
        val cleanPod = podcastUuid.trim()
        val cleanEp = episodeUuid.trim()
        val cmd = mutableListOf<Any>(
            "trm", "pc_ep_state",
            "uuid:$cleanEp",
            "podcast:$cleanPod"
        )
        if (played != null) cmd.add("played:${if (played) 1 else 0}")
        if (starred != null) cmd.add("starred:${if (starred) 1 else 0}")
        if (archived != null) cmd.add("archived:${if (archived) 1 else 0}")
        if (durationSec > 0) cmd.add("duration:$durationSec")
        if (acc.isNotEmpty()) cmd.add("acc:$acc")
        val res = call(mac, cmd, readTimeoutMs = 15_000)
        return PocketEpisodeStateResult(
            ok = res.optInt("ok", 0) == 1,
            uuid = res.optString("uuid").ifBlank { cleanEp },
            podcastUuid = res.optString("podcast_uuid").ifBlank { cleanPod },
            status = res.optInt("status", 0),
            posSec = res.optInt("pos", 0),
            starred = res.optInt("starred", 0) == 1,
            archived = res.optInt("archived", 0) == 1
        )
    }

    fun markPocketEpisodeDone(mac: String) {
        call(mac, listOf("trm", "pc_done"))
    }

    /** The app shows these lists keyed by episode, and Compose crashes if the same key occurs twice. */
    private fun List<PocketEpisode>.distinctEpisodes(): List<PocketEpisode> =
        distinctBy { it.uuid.ifBlank { "${it.title}_${it.published}" } }

    private fun parsePocketSubscriptionArray(arr: JSONArray?): List<PocketSubscription> {
        if (arr == null) return emptyList()
        val out = mutableListOf<PocketSubscription>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val uuid = o.optString("uuid", "").trim()
            if (uuid.isEmpty()) continue
            val rawCover = o.optString("image").ifBlank {
                "https://static.pocketcasts.com/discover/images/200/$uuid.jpg"
            }
            out.add(
                PocketSubscription(
                    uuid = uuid,
                    title = o.optString("title", LyrionRpcStrings.provider.fallbackPodcast()),
                    author = o.optString("author", ""),
                    imagePath = LyrionFormatters.normalizeArtworkUrl(rawCover),
                    sortPosition = if (o.isNull("sort_position")) null else o.optInt("sort_position")
                )
            )
        }
        return out.distinctBy { it.uuid }
    }

    private fun parsePocketEpisodeArray(arr: JSONArray?): List<PocketEpisode> {
        if (arr == null) return emptyList()
        val out = mutableListOf<PocketEpisode>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val podUuid = o.optString("podcast_uuid", "")
            val rawCover = o.optString("image").ifBlank {
                if (podUuid.isNotBlank()) "https://static.pocketcasts.com/discover/images/200/$podUuid.jpg" else ""
            }
            out.add(
                PocketEpisode(
                    uuid = o.optString("uuid", ""),
                    podcastUuid = podUuid,
                    title = o.optString("title", LyrionRpcStrings.provider.fallbackEpisode()),
                    podcastTitle = o.optString("podcast_title", "Pocket Casts"),
                    url = o.optString("url", ""),
                    posSec = o.optInt("pos", 0),
                    durationSec = o.optInt("duration", 0),
                    imagePath = LyrionFormatters.normalizeArtworkUrl(rawCover),
                    published = o.optString("published", ""),
                    season = o.optInt("season", 0),
                    episodeNumber = o.optInt("number", 0),
                    episodeType = o.optString("episode_type", ""),
                    starred = o.optInt("starred", 0) == 1,
                    archived = o.optInt("archived", 0) == 1,
                    status = o.optInt("status", 0)
                )
            )
        }
        return out.distinctEpisodes()
    }

    /** Fetches Pocket Casts folders and root podcasts via `trm pc_folders`. */
    fun fetchPocketFolders(mac: String): PocketFoldersOverview {
        val acc = resolvePocketAccount(mac)
        if (acc.isEmpty() && lastKnownPocketAccountCount > 1) {
            return PocketFoldersOverview(
                hasPlus = false,
                tier = "free",
                folders = emptyList(),
                rootPodcasts = emptyList()
            )
        }
        val cmd = mutableListOf<Any>("trm", "pc_folders")
        if (acc.isNotEmpty()) cmd.add("acc:$acc")
        val res = call(mac, cmd, readTimeoutMs = 15_000)

        val folders = mutableListOf<PocketFolder>()
        val foldersArr = res.optJSONArray("folders_loop")
        if (foldersArr != null) {
            for (i in 0 until foldersArr.length()) {
                val o = foldersArr.optJSONObject(i) ?: continue
                val uuid = o.optString("uuid").ifBlank { o.optString("folder_uuid", "") }.trim()
                if (uuid.isEmpty()) continue
                folders.add(
                    PocketFolder(
                        uuid = uuid,
                        name = o.optString("name", ""),
                        color = o.optInt("color", 0),
                        podcastCount = if (o.has("podcast_count")) o.optInt("podcast_count", 0) else o.optInt("count", 0),
                        sortPosition = o.optInt("sort_position", 0),
                        podcastsSortType = o.optInt("podcasts_sort_type", 0),
                        imageUrl = LyrionFormatters.normalizeArtworkUrl(o.optString("image", ""))
                    )
                )
            }
        }
        val rootArr = res.optJSONArray("root_podcasts_loop") ?: res.optJSONArray("podcasts_loop")
        return PocketFoldersOverview(
            hasPlus = res.optInt("has_plus", 0) == 1,
            tier = res.optString("tier", "free").ifBlank { "free" },
            folders = folders.distinctBy { it.uuid },
            rootPodcasts = parsePocketSubscriptionArray(rootArr)
        )
    }

    /** Fetches paginated podcasts inside a Pocket Casts folder via `trm pc_folders folder_uuid:...`. */
    fun fetchPocketFolderPodcasts(
        mac: String,
        folderUuid: String,
        offset: Int = 0,
        limit: Int = 80
    ): PocketFolderDetail {
        val cleanUuid = folderUuid.trim()
        val safeOffset = offset.coerceAtLeast(0)
        val safeLimit = limit.coerceIn(1, 500)
        val acc = resolvePocketAccount(mac)
        if (acc.isEmpty() && lastKnownPocketAccountCount > 1) {
            return PocketFolderDetail(
                folderUuid = cleanUuid,
                folderName = "",
                color = 0,
                podcasts = emptyList(),
                total = 0,
                hasMore = false
            )
        }
        val cmd = mutableListOf<Any>(
            "trm", "pc_folders",
            "folder_uuid:$cleanUuid",
            "offset:$safeOffset",
            "limit:$safeLimit"
        )
        if (acc.isNotEmpty()) cmd.add("acc:$acc")
        val res = call(mac, cmd, readTimeoutMs = 15_000)

        val podcasts = parsePocketSubscriptionArray(
            res.optJSONArray("podcasts_loop") ?: res.optJSONArray("items_loop")
        )
        return PocketFolderDetail(
            folderUuid = res.optString("folder_uuid").ifBlank { cleanUuid },
            folderName = res.optString("folder_name").ifBlank { res.optString("name", "") },
            color = res.optInt("color", 0),
            podcasts = podcasts,
            total = res.optInt("total", podcasts.size),
            hasMore = res.optInt("has_more", 0) == 1
        )
    }

    /** Creates a Pocket Casts folder via `trm pc_folder create`. */
    fun createPocketFolder(
        mac: String,
        name: String,
        color: Int = 0,
        podcastUuids: List<String> = emptyList()
    ): PocketFolder {
        val acc = resolvePocketAccount(mac)
        if (acc.isEmpty() && lastKnownPocketAccountCount > 1) {
            throw IOException(LyrionRpcStrings.provider.errorChoosePocketAccount())
        }
        val cleanName = name.trim()
        val cleanUuids = podcastUuids.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        val cmd = mutableListOf<Any>(
            "trm", "pc_folder", "create",
            "name:$cleanName",
            "color:$color"
        )
        if (cleanUuids.isNotEmpty()) cmd.add("podcasts:${cleanUuids.joinToString(",")}")
        if (acc.isNotEmpty()) cmd.add("acc:$acc")
        val res = call(mac, cmd, readTimeoutMs = 15_000)
        return PocketFolder(
            uuid = res.optString("folder_uuid").ifBlank { res.optString("uuid", "") }.trim(),
            name = res.optString("name").ifBlank { cleanName },
            color = res.optInt("color", color),
            podcastCount = if (res.has("podcast_count")) res.optInt("podcast_count", cleanUuids.size) else cleanUuids.size,
            sortPosition = res.optInt("sort_position", 0),
            podcastsSortType = res.optInt("podcasts_sort_type", 0),
            imageUrl = LyrionFormatters.normalizeArtworkUrl(res.optString("image", ""))
        )
    }

    /** Renames (and optionally recolors) a Pocket Casts folder via `trm pc_folder rename`. */
    fun renamePocketFolder(
        mac: String,
        folderUuid: String,
        name: String,
        color: Int? = null
    ): Boolean {
        val acc = resolvePocketAccount(mac)
        if (acc.isEmpty() && lastKnownPocketAccountCount > 1) {
            throw IOException(LyrionRpcStrings.provider.errorChoosePocketAccount())
        }
        val cmd = mutableListOf<Any>(
            "trm", "pc_folder", "rename",
            "folder_uuid:${folderUuid.trim()}",
            "name:${name.trim()}"
        )
        if (color != null) cmd.add("color:$color")
        if (acc.isNotEmpty()) cmd.add("acc:$acc")
        val res = call(mac, cmd, readTimeoutMs = 15_000)
        return res.optInt("ok", 0) == 1
    }

    /** Deletes a Pocket Casts folder via `trm pc_folder delete folder_uuid:... confirm:1`. */
    fun deletePocketFolder(mac: String, folderUuid: String): Boolean {
        val acc = resolvePocketAccount(mac)
        if (acc.isEmpty() && lastKnownPocketAccountCount > 1) {
            throw IOException(LyrionRpcStrings.provider.errorChoosePocketAccount())
        }
        val cmd = mutableListOf<Any>(
            "trm", "pc_folder", "delete",
            "folder_uuid:${folderUuid.trim()}",
            "confirm:1"
        )
        if (acc.isNotEmpty()) cmd.add("acc:$acc")
        val res = call(mac, cmd, readTimeoutMs = 15_000)
        return res.optInt("ok", 0) == 1
    }

    /** Moves podcasts into a folder (or back to root when [folderUuid] is null/blank) via `trm pc_folder move`. */
    fun movePocketPodcastsToFolder(
        mac: String,
        podcastUuids: List<String>,
        folderUuid: String?
    ): Boolean {
        val acc = resolvePocketAccount(mac)
        if (acc.isEmpty() && lastKnownPocketAccountCount > 1) {
            throw IOException(LyrionRpcStrings.provider.errorChoosePocketAccount())
        }
        val cleanUuids = podcastUuids.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleanUuids.isEmpty()) return false
        val cleanFolder = folderUuid?.trim().orEmpty()
        val cmd = mutableListOf<Any>(
            "trm", "pc_folder", "move",
            "podcasts:${cleanUuids.joinToString(",")}",
            "folder_uuid:$cleanFolder"
        )
        if (acc.isNotEmpty()) cmd.add("acc:$acc")
        val res = call(mac, cmd, readTimeoutMs = 15_000)
        return res.optInt("ok", 0) == 1
    }

    /** Fetches Pocket Casts filters / playlists via `trm pc_playlists`. */
    fun fetchPocketPlaylists(mac: String): List<PocketPlaylistSummary> {
        val acc = resolvePocketAccount(mac)
        if (acc.isEmpty() && lastKnownPocketAccountCount > 1) return emptyList()
        val cmd = mutableListOf<Any>("trm", "pc_playlists")
        if (acc.isNotEmpty()) cmd.add("acc:$acc")
        val res = call(mac, cmd, readTimeoutMs = 15_000)
        val arr = res.optJSONArray("playlists_loop") ?: res.optJSONArray("items_loop") ?: return emptyList()
        val out = mutableListOf<PocketPlaylistSummary>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val uuid = o.optString("uuid", "").trim()
            if (uuid.isEmpty()) continue
            out.add(
                PocketPlaylistSummary(
                    uuid = uuid,
                    title = o.optString("title", ""),
                    manual = o.optInt("manual", 0) == 1,
                    iconId = o.optInt("icon_id", 0),
                    sortType = o.optInt("sort_type", 0),
                    allPodcasts = o.optInt("all_podcasts", 1) == 1,
                    starred = o.optInt("starred", 0) == 1,
                    filterHours = o.optInt("filter_hours", 0),
                    filterDuration = o.optInt("filter_duration", 0) == 1,
                    longerThan = o.optInt("longer_than", 20),
                    shorterThan = o.optInt("shorter_than", 40),
                    downloadOnly = o.optInt("download_only", 0) == 1
                )
            )
        }
        return out.distinctBy { it.uuid }
    }

    /** Fetches paginated episodes for a Pocket Casts filter / playlist via `trm pc_playlists uuid:...`. */
    fun fetchPocketPlaylistEpisodes(
        mac: String,
        playlistUuid: String,
        offset: Int = 0,
        limit: Int = 40
    ): PocketPlaylistDetail {
        val cleanUuid = playlistUuid.trim()
        val safeOffset = offset.coerceAtLeast(0)
        val safeLimit = limit.coerceIn(1, 200)
        val acc = resolvePocketAccount(mac)
        if (acc.isEmpty() && lastKnownPocketAccountCount > 1) {
            return PocketPlaylistDetail(
                uuid = cleanUuid,
                title = "",
                manual = false,
                episodes = emptyList(),
                total = 0,
                hasMore = false
            )
        }
        val cmd = mutableListOf<Any>(
            "trm", "pc_playlists",
            "uuid:$cleanUuid",
            "offset:$safeOffset",
            "limit:$safeLimit"
        )
        if (acc.isNotEmpty()) cmd.add("acc:$acc")
        val res = call(mac, cmd, readTimeoutMs = 15_000)
        val episodes = parsePocketEpisodeArray(
            res.optJSONArray("episodes_loop") ?: res.optJSONArray("items_loop")
        )
        return PocketPlaylistDetail(
            uuid = res.optString("uuid").ifBlank { cleanUuid },
            title = res.optString("title", ""),
            manual = res.optInt("manual", 0) == 1,
            episodes = episodes,
            total = res.optInt("total", episodes.size),
            hasMore = res.optInt("has_more", 0) == 1,
            limited = res.optInt("limited", 0) == 1,
            scannedPodcasts = res.optInt("scanned_podcasts", 0),
            totalPodcasts = res.optInt("total_podcasts", 0),
            downloadOnly = res.optInt("download_only", 0) == 1
        )
    }

    fun fetchNrkChannels(): List<NrkChannel> {
        val res = call("", listOf("trm", "nrk_live"))
        val arr = res.optJSONArray("channels_loop") ?: return emptyList()
        val out = mutableListOf<NrkChannel>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id", "")
            val name = o.optString("name", "NRK")
            out.add(
                NrkChannel(
                    id = id,
                    name = name,
                    tag = o.optString("tag", ""),
                    imagePath = LyrionFormatters.logoUrlForKnownRef("nrk_live", id, name)
                )
            )
        }
        return out
    }

    fun resolveNrkPodImage(ref: String): String? {
        val cleanKey = ref.removePrefix("serie:").trim()
        if (cleanKey.isEmpty()) return null
        nrkSeriesImageCache[cleanKey]?.let { if (it.isNotBlank()) return it }
        val detail = runCatching { fetchNrkSeries(ref) }.getOrNull()
        val img = detail?.imagePath?.takeIf { it.isNotBlank() }
        if (img != null) {
            nrkSeriesImageCache[cleanKey] = img
        }
        return img
    }

    fun fetchNrkFavorites(): List<BoardTile> {
        val res = call("", listOf("trm", "nrk_favs"))
        val arr = res.optJSONArray("favs_loop") ?: return emptyList()
        val out = mutableListOf<BoardTile>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val kind = o.optString("kind", "nrk_live")
            val ref = o.optString("ref", "")
            val name = o.optString("name", "NRK")
            val cleanKey = ref.removePrefix("serie:").trim()
            val cached = if (kind == "nrk_pod" || kind == "nrk_series") nrkSeriesImageCache[cleanKey] else null
            out.add(
                BoardTile(
                    kind = kind,
                    ref = ref,
                    name = name,
                    imagePath = cached ?: LyrionFormatters.logoUrlForKnownRef(kind, ref, name)
                )
            )
        }
        return out
    }

    fun fetchNrkCategoryPages(): List<NrkCategoryPage> {
        val res = call("", listOf("trm", "nrk_pages"), readTimeoutMs = 15_000)
        val arr = res.optJSONArray("items_loop") ?: return emptyList()
        val out = mutableListOf<NrkCategoryPage>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id", "").trim()
            if (id.isEmpty()) continue
            out.add(
                NrkCategoryPage(
                    id = id,
                    title = o.optString("title", id),
                    imagePath = LyrionFormatters.normalizeArtworkUrl(o.optString("image", ""))
                )
            )
        }
        return out
    }

    fun fetchNrkPageItems(pageId: String): List<NrkPageItem> {
        val res = call("", listOf("trm", "nrk_pages", "page:$pageId"), readTimeoutMs = 15_000)
        val arr = res.optJSONArray("items_loop") ?: return emptyList()
        val out = mutableListOf<NrkPageItem>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id", "").trim()
            if (id.isEmpty()) continue
            val img = LyrionFormatters.normalizeArtworkUrl(o.optString("image", ""))
            if (img != null) {
                nrkSeriesImageCache[id.removePrefix("serie:").trim()] = img
            }
            out.add(
                NrkPageItem(
                    id = id,
                    kind = o.optString("kind", "podcast"),
                    title = o.optString("title", id),
                    section = o.optString("section", ""),
                    imagePath = img
                )
            )
        }
        return out
    }

    fun fetchNrkSeries(seriesRef: String): NrkSeriesDetail {
        val res = call("", listOf("trm", "nrk_series", "id:$seriesRef"), readTimeoutMs = 15_000)
        val seriesId = res.optString("id", seriesRef)
        val seriesTitle = res.optString("title", seriesRef)
        val seriesImg = LyrionFormatters.normalizeArtworkUrl(res.optString("image", ""))
        if (seriesImg != null) {
            nrkSeriesImageCache[seriesRef.removePrefix("serie:").trim()] = seriesImg
            nrkSeriesImageCache[seriesId.removePrefix("serie:").trim()] = seriesImg
        }
        val arr = res.optJSONArray("episodes_loop")
        val eps = mutableListOf<NrkEpisode>()
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                eps.add(
                    NrkEpisode(
                        id = o.optString("id", ""),
                        podRef = o.optString("pod").ifBlank { seriesId },
                        title = o.optString("title", LyrionRpcStrings.provider.fallbackEpisode()),
                        subtitle = o.optString("subtitle", ""),
                        durationSec = o.optInt("duration", 0),
                        date = o.optString("date", ""),
                        imagePath = LyrionFormatters.normalizeArtworkUrl(o.optString("image", "")) ?: seriesImg
                    )
                )
            }
        }
        return NrkSeriesDetail(
            id = seriesId,
            title = seriesTitle,
            imagePath = seriesImg,
            episodes = eps
        )
    }

    fun playNrkEpisode(mac: String, podRef: String, episodeId: String? = null, latest: Boolean = false) {
        val cmd = mutableListOf<Any>("trm", "nrk_play_ep")
        if (podRef.isNotBlank()) cmd.add("pod:$podRef")
        if (!episodeId.isNullOrBlank()) cmd.add("id:$episodeId")
        if (latest) cmd.add("latest:1")
        call(mac, cmd, readTimeoutMs = 15_000)
    }

    fun searchNrk(query: String): List<NrkSearchHit> {
        val res = call("", listOf("trm", "nrk_search", "q:$query"), readTimeoutMs = 15_000)
        val arr = res.optJSONArray("hits_loop") ?: return emptyList()
        val out = mutableListOf<NrkSearchHit>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id", "").trim()
            if (id.isEmpty()) continue
            val img = LyrionFormatters.normalizeArtworkUrl(o.optString("image", ""))
            if (img != null) {
                nrkSeriesImageCache[id.removePrefix("serie:").trim()] = img
            }
            out.add(
                NrkSearchHit(
                    id = id,
                    kind = o.optString("kind", "podcast"),
                    title = o.optString("title", id),
                    subtitle = o.optString("subtitle", ""),
                    imagePath = img
                )
            )
        }
        return out
    }

    data class LibraryAlbumsPage(
        val albums: List<AlbumSummary>,
        val totalCount: Int,
        val nextOffset: Int,
        val hasMore: Boolean
    )

    fun fetchRecentAlbums(
        limit: Int = 24,
        search: String? = null,
        scope: LibrarySourceScope = LibrarySourceScope.TIDAL_ONLY
    ): List<AlbumSummary> {
        val safeLimit = limit.coerceIn(1, 120)
        val libId = resolveLibraryIdForScope(scope)
        val initialLimit = if (libId != null || scope == LibrarySourceScope.ALL) {
            (safeLimit * 2).coerceAtLeast(36)
        } else {
            200
        }
        val args = mutableListOf<Any>("albums", 0, initialLimit, "tags:aljyEK", "sort:new")
        if (libId != null) args.add("library_id:$libId")
        if (!search.isNullOrBlank()) args.add("search:$search")
        val collected = LinkedHashMap<String, AlbumSummary>()
        val firstRes = runCatching { call("", args, readTimeoutMs = 10_000) }.getOrNull()
        for (alb in parseAlbumSummaries(firstRes?.optJSONArray("albums_loop"), scopeFilter = scope)) {
            if (!collected.containsKey(alb.id)) {
                collected[alb.id] = alb
                if (collected.size >= safeLimit) break
            }
        }
        if (collected.size < safeLimit && scope == LibrarySourceScope.TIDAL_ONLY && search.isNullOrBlank()) {
            val curYear = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
            for (yr in curYear downTo (curYear - 4)) {
                if (collected.size >= safeLimit) break
                val yrRes = runCatching {
                    call("", listOf("albums", 0, 100, "tags:aljyEK", "sort:new", "year:$yr"), readTimeoutMs = 10_000)
                }.getOrNull() ?: continue
                for (alb in parseAlbumSummaries(yrRes.optJSONArray("albums_loop"), scopeFilter = scope)) {
                    if (!collected.containsKey(alb.id)) {
                        collected[alb.id] = alb
                        if (collected.size >= safeLimit) break
                    }
                }
            }
            if (collected.isEmpty()) {
                val pageFallback = runCatching {
                    fetchLibraryAlbumsPage(
                        offset = 0,
                        pageSize = safeLimit,
                        search = null,
                        sort = "album",
                        scope = LibrarySourceScope.TIDAL_ONLY
                    )
                }.getOrNull()
                for (alb in pageFallback?.albums.orEmpty()) {
                    if (!collected.containsKey(alb.id)) {
                        collected[alb.id] = alb
                        if (collected.size >= safeLimit) break
                    }
                }
            }
        }
        return collected.values.take(safeLimit)
    }

    fun fetchLibraryAlbumsPage(
        offset: Int = 0,
        pageSize: Int = 200,
        search: String? = null,
        sort: String = "new",
        scope: LibrarySourceScope = LibrarySourceScope.TIDAL_ONLY
    ): LibraryAlbumsPage {
        val safeOffset = offset.coerceAtLeast(0)
        val safeSize = pageSize.coerceIn(20, 250)
        val safeSort = when (sort) {
            "artflow", "album", "yearalbum", "new" -> sort
            else -> "new"
        }
        val libId = resolveLibraryIdForScope(scope)
        if (libId != null || scope == LibrarySourceScope.ALL) {
            val args = mutableListOf<Any>("albums", safeOffset, safeSize, "tags:aljyEK", "sort:$safeSort")
            if (libId != null) args.add("library_id:$libId")
            if (!search.isNullOrBlank()) args.add("search:$search")
            val res = call("", args, readTimeoutMs = 12_000)
            val arr = res.optJSONArray("albums_loop")
            val rawLen = arr?.length() ?: 0
            val totalCount = res.optInt("count", safeOffset + rawLen).coerceAtLeast(safeOffset + rawLen)
            val albums = parseAlbumSummaries(arr, scopeFilter = scope)
            val nextOffset = safeOffset + rawLen
            val hasMore = rawLen > 0 && nextOffset < totalCount
            val effectiveTotal = if (libId == null && scope != LibrarySourceScope.ALL && !hasMore && albums.size < rawLen) {
                safeOffset + albums.size
            } else {
                totalCount
            }
            return LibraryAlbumsPage(
                albums = albums,
                totalCount = effectiveTotal,
                nextOffset = nextOffset,
                hasMore = hasMore
            )
        }

        val collected = LinkedHashMap<String, AlbumSummary>()
        var cursor = safeOffset
        var totalRawCount = safeOffset
        var batches = 0
        var reachedEnd = false
        while (collected.size < safeSize && batches < 8) {
            val batchSize = 250
            val args = mutableListOf<Any>("albums", cursor, batchSize, "tags:aljyEK", "sort:$safeSort")
            if (!search.isNullOrBlank()) args.add("search:$search")
            val res = call("", args, readTimeoutMs = 12_000)
            val arr = res.optJSONArray("albums_loop")
            val rawLen = arr?.length() ?: 0
            totalRawCount = res.optInt("count", cursor + rawLen).coerceAtLeast(cursor + rawLen)
            for (alb in parseAlbumSummaries(arr, scopeFilter = scope)) {
                collected.putIfAbsent(alb.id, alb)
            }
            cursor += rawLen
            batches++
            if (rawLen < batchSize || cursor >= totalRawCount) {
                reachedEnd = true
                break
            }
        }
        val resultList = collected.values.toList()
        val hasMore = !reachedEnd && cursor < totalRawCount
        if (scope == LibrarySourceScope.TIDAL_ONLY && safeSort == "new" && search.isNullOrBlank() && safeOffset == 0 && resultList.size < 20) {
            val fallback = fetchRecentAlbums(limit = safeSize.coerceAtMost(120), search = null, scope = LibrarySourceScope.TIDAL_ONLY)
            if (fallback.size > resultList.size) {
                return LibraryAlbumsPage(
                    albums = fallback,
                    totalCount = fallback.size,
                    nextOffset = fallback.size,
                    hasMore = false
                )
            }
        }
        return LibraryAlbumsPage(
            albums = resultList,
            totalCount = resultList.size,
            nextOffset = cursor,
            hasMore = hasMore
        )
    }

    fun fetchLibraryArtists(search: String? = null, scope: LibrarySourceScope = LibrarySourceScope.TIDAL_ONLY): List<LibraryArtistItem> {
        val libId = resolveLibraryIdForScope(scope)
        if (libId == null && scope == LibrarySourceScope.TIDAL_ONLY) {
            val now = System.currentTimeMillis()
            if (search.isNullOrBlank() && cachedFallbackTidalArtists.isNotEmpty() && now - cachedFallbackTidalArtistsAtMs < 60_000L) {
                return cachedFallbackTidalArtists
            }
            val byNameLower = LinkedHashMap<String, String>()
            var cursor = 0
            var batches = 0
            while (batches < 24) {
                val batchSize = 250
                val args = mutableListOf<Any>("albums", cursor, batchSize, "tags:aljyEK", "sort:artflow")
                if (!search.isNullOrBlank()) args.add("search:$search")
                val res = call("", args, readTimeoutMs = 15_000)
                val arr = res.optJSONArray("albums_loop") ?: break
                val rawLen = arr.length()
                if (rawLen == 0) break
                for (alb in parseAlbumSummaries(arr, scopeFilter = LibrarySourceScope.TIDAL_ONLY)) {
                    val aName = alb.artist.trim()
                    if (aName.isNotEmpty()) {
                        byNameLower.putIfAbsent(aName.lowercase(), aName)
                    }
                }
                val totalCount = res.optInt("count", cursor + rawLen)
                cursor += rawLen
                batches++
                if (rawLen < batchSize || cursor >= totalCount) break
            }
            val indexOrder = LyrionFormatters.NORWEGIAN_INDEX_LETTERS
            val out = byNameLower.values
                .map { name ->
                    LibraryArtistItem(
                        id = "",
                        name = name,
                        textKey = name,
                        extId = "tidal:artist"
                    )
                }
                .sortedWith(
                    compareBy<LibraryArtistItem> {
                        val idx = indexOrder.indexOf(it.bucketLetter)
                        if (idx >= 0) idx else indexOrder.size
                    }.thenBy { it.name.lowercase() }
                )
            if (search.isNullOrBlank() && out.isNotEmpty()) {
                cachedFallbackTidalArtists = out
                cachedFallbackTidalArtistsAtMs = now
            }
            return out
        }

        val out = mutableListOf<LibraryArtistItem>()
        val seenIds = HashSet<String>()
        var offset = 0
        val batchSize = 1500
        while (offset < 4500) {
            val args = mutableListOf<Any>(
                "artists", offset, batchSize,
                "role_id:ALBUMARTIST",
                "include_online_only_artists:1",
                "tags:Es"
            )
            if (libId != null) args.add("library_id:$libId")
            if (!search.isNullOrBlank()) args.add("search:$search")
            val res = call("", args, readTimeoutMs = 15_000)
            val arr = res.optJSONArray("artists_loop") ?: break
            val rawLen = arr.length()
            if (rawLen == 0) break
            for (i in 0 until rawLen) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.opt("id")?.toString()?.trim().orEmpty()
                val name = o.optString("artist", "").trim()
                if (id.isEmpty() || name.isEmpty()) continue
                val extId = o.optString("extid", "").trim()
                if (libId == null && !LyrionFormatters.matchesLibraryScope(extId, scope)) continue
                if (LyrionFormatters.isProtectedAlarmMedia(title = name, artist = name)) continue
                if (!seenIds.add(id)) continue
                out.add(
                    LibraryArtistItem(
                        id = id,
                        name = name,
                        textKey = o.optString("textkey", "").trim(),
                        extId = extId
                    )
                )
            }
            val totalCount = res.optInt("count", offset + rawLen)
            offset += rawLen
            if (rawLen < batchSize || offset >= totalCount) break
        }
        if (scope == LibrarySourceScope.TIDAL_ONLY && out.size < 25) {
            val fallback = scanTidalAlbumArtistsFallback(search)
            if (fallback.size > out.size) {
                val seenNames = out.mapTo(HashSet()) { it.name.lowercase() }
                for (fb in fallback) {
                    if (seenNames.add(fb.name.lowercase())) out.add(fb)
                }
            }
        }
        return out
    }

    private fun scanTidalAlbumArtistsFallback(search: String?): List<LibraryArtistItem> {
        val byNameLower = LinkedHashMap<String, String>()
        var cursor = 0
        var batches = 0
        while (batches < 24) {
            val batchSize = 250
            val args = mutableListOf<Any>("albums", cursor, batchSize, "tags:aljyEK", "sort:artflow")
            if (!search.isNullOrBlank()) args.add("search:$search")
            val res = runCatching { call("", args, readTimeoutMs = 15_000) }.getOrNull() ?: break
            val arr = res.optJSONArray("albums_loop") ?: break
            val rawLen = arr.length()
            if (rawLen == 0) break
            for (alb in parseAlbumSummaries(arr, scopeFilter = LibrarySourceScope.TIDAL_ONLY)) {
                val aName = alb.artist.trim()
                if (aName.isNotEmpty()) byNameLower.putIfAbsent(aName.lowercase(), aName)
            }
            val totalCount = res.optInt("count", cursor + rawLen)
            cursor += rawLen
            batches++
            if (rawLen < batchSize || cursor >= totalCount) break
        }
        val indexOrder = LyrionFormatters.NORWEGIAN_INDEX_LETTERS
        return byNameLower.values
            .map { name -> LibraryArtistItem(id = "", name = name, textKey = name, extId = "tidal:artist") }
            .sortedWith(
                compareBy<LibraryArtistItem> {
                    val idx = indexOrder.indexOf(it.bucketLetter)
                    if (idx >= 0) idx else indexOrder.size
                }.thenBy { it.name.lowercase() }
            )
    }

    private fun parseAlbumSummaries(arr: JSONArray?, scopeFilter: LibrarySourceScope = LibrarySourceScope.ALL): List<AlbumSummary> {
        if (arr == null) return emptyList()
        val out = mutableListOf<AlbumSummary>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.opt("id")?.toString()?.trim().orEmpty()
            if (id.isEmpty()) continue
            val extId = o.optString("extid", "").trim()
            if (!LyrionFormatters.matchesLibraryScope(extId, scopeFilter)) continue
            val rawTitle = o.optString("album", "").trim()
            val rawArtist = o.optString("artist", "").trim()
            if (LyrionFormatters.isEmptyOrPlaceholderAlbumTitle(rawTitle)) continue
            if (LyrionFormatters.isProtectedAlarmMedia(title = rawTitle, album = rawTitle, artist = rawArtist)) continue
            val trackId = o.optString("artwork_track_id", "").trim()
            val artworkUrl = o.optString("artwork_url", "").trim()
            val rawImg = when {
                trackId.isNotBlank() -> "/music/$trackId/cover_300x300_o"
                artworkUrl.isNotBlank() -> artworkUrl
                else -> ""
            }
            out.add(
                AlbumSummary(
                    id = id,
                    title = rawTitle,
                    artist = rawArtist,
                    imagePath = LyrionFormatters.normalizeArtworkUrl(rawImg),
                    year = o.optInt("year", 0),
                    extId = extId,
                    sourceBadge = LyrionFormatters.sourceBadgeFromExtId(extId)
                )
            )
        }
        return out
    }

    fun fetchAlbumTracks(albumId: String): List<AlbumTrack> {
        val res = call("", listOf("titles", 0, 300, "album_id:$albumId", "tags:altduiqoTIE", "sort:tracknum"))
        val arr = res.optJSONArray("titles_loop") ?: return emptyList()
        val out = mutableListOf<AlbumTrack>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val title = o.optString("title", LyrionRpcStrings.provider.fallbackTrackNumbered(i + 1))
            val artist = o.optString("artist", "")
            val album = o.optString("album", "")
            val url = o.optString("url", "")
            if (LyrionFormatters.isProtectedAlarmMedia(title = title, album = album, artist = artist, url = url)) {
                continue
            }
            val discNum = o.optString("disc", "").substringBefore('/').trim().toIntOrNull()?.coerceAtLeast(1) ?: 1
            val discCnt = o.optInt("disccount", 1).coerceAtLeast(1)
            val formatBadge = LyrionFormatters.shortTrackFormatBadge(
                rawType = o.optString("type", ""),
                sampleSizeBits = o.optInt("samplesize", 0),
                sampleRateHz = o.optDouble("samplerate", 0.0),
                extId = o.optString("extid", "")
            )
            out.add(
                AlbumTrack(
                    id = o.opt("id")?.toString().orEmpty(),
                    trackNum = o.optInt("tracknum", i + 1),
                    title = title,
                    artist = artist,
                    durationSec = o.optDouble("duration", 0.0).toInt(),
                    disc = discNum,
                    discCount = discCnt,
                    formatBadge = formatBadge
                )
            )
        }
        return out.sortedWith(compareBy<AlbumTrack> { it.disc }.thenBy { it.trackNum })
    }

    fun findLibraryAlbum(albumId: String, title: String, artist: String): AlbumSummary? {
        if (albumId.isNotBlank()) {
            val byId = runCatching {
                parseAlbumSummaries(call("", listOf("albums", 0, 5, "album_id:$albumId", "tags:aljyEK")).optJSONArray("albums_loop"))
            }.getOrNull().orEmpty().firstOrNull()
            if (byId != null) return byId
        }
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return null
        val candidates = runCatching {
            parseAlbumSummaries(call("", listOf("albums", 0, 25, "search:$cleanTitle", "tags:aljyEK")).optJSONArray("albums_loop"))
        }.getOrNull().orEmpty()
        return candidates.firstOrNull {
            it.title.equals(cleanTitle, ignoreCase = true) &&
                (artist.isBlank() || it.artist.contains(artist, ignoreCase = true))
        } ?: candidates.firstOrNull { it.title.equals(cleanTitle, ignoreCase = true) }
    }

    fun fetchArtistDetail(artistId: String, artistName: String, scope: LibrarySourceScope = LibrarySourceScope.ALL): ArtistDetail {
        val cleanName = artistName.trim()
        val libId = resolveLibraryIdForScope(scope)
        val albumArgs = mutableListOf<Any>("albums", 0, 80, "tags:aljyEK", "sort:yearalbum")
        if (libId != null) albumArgs.add("library_id:$libId")
        if (artistId.isNotBlank()) albumArgs.add("artist_id:$artistId") else albumArgs.add("search:$cleanName")
        val rawAlbums = parseAlbumSummaries(
            runCatching { call("", albumArgs).optJSONArray("albums_loop") }.getOrNull(),
            scopeFilter = scope
        )
        val filteredAlbums = if (artistId.isNotBlank()) {
            rawAlbums
        } else {
            rawAlbums.filter { it.artist.contains(cleanName, ignoreCase = true) }
        }

        val trackArgs = mutableListOf<Any>("titles", 0, 60, "tags:altduiqoTIE")
        if (libId != null) trackArgs.add("library_id:$libId")
        if (artistId.isNotBlank()) trackArgs.add("artist_id:$artistId") else trackArgs.add("search:$cleanName")
        val arr = runCatching { call("", trackArgs).optJSONArray("titles_loop") }.getOrNull()
        val tracks = mutableListOf<AlbumTrack>()
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val tExtId = o.optString("extid", "").trim()
                val tTitle = o.optString("title", "")
                val tArtist = o.optString("artist", "")
                val tAlbum = o.optString("album", "")
                val tUrl = o.optString("url", "")
                val scopeProbe = tExtId.ifBlank { tUrl }
                if (!LyrionFormatters.matchesLibraryScope(scopeProbe, scope)) continue
                if (tTitle.isBlank()) continue
                if (LyrionFormatters.isProtectedAlarmMedia(tTitle, tAlbum, tArtist, tUrl)) continue
                if (artistId.isBlank() && cleanName.isNotBlank() && !tArtist.contains(cleanName, ignoreCase = true)) {
                    continue
                }
                val tAlbumId = o.optString("album_id", "").trim()
                val tRawArt = firstNonBlank(
                    o.optString("artwork_url"),
                    coverPathFromId(o.optString("coverid")),
                    coverPathFromId(o.optString("artwork_track_id"))
                )
                tracks.add(
                    AlbumTrack(
                        id = o.opt("id")?.toString().orEmpty(),
                        trackNum = o.optInt("tracknum", i + 1),
                        title = tTitle,
                        artist = tArtist.ifBlank { cleanName },
                        durationSec = o.optDouble("duration", 0.0).toInt(),
                        formatBadge = LyrionFormatters.shortTrackFormatBadge(
                            rawType = o.optString("type", ""),
                            sampleSizeBits = o.optInt("samplesize", 0),
                            sampleRateHz = o.optDouble("samplerate", 0.0),
                            extId = tExtId
                        ),
                        albumTitle = tAlbum,
                        albumId = tAlbumId,
                        imagePath = LyrionFormatters.normalizeArtworkUrl(tRawArt)
                    )
                )
                if (tracks.size >= 40) break
            }
        }
        return ArtistDetail(
            name = cleanName,
            artistId = artistId,
            albums = filteredAlbums,
            tracks = tracks,
            imagePath = filteredAlbums.firstOrNull { it.imagePath != null }?.imagePath
        )
    }

    fun playLibraryTrackId(mac: String, trackId: String) {
        if (trackId.isBlank()) return
        val res = call("", listOf("songinfo", 0, 30, "track_id:$trackId"))
        val loop = res.optJSONArray("songinfo_loop")
        var tTitle = ""
        var tArtist = ""
        var tAlbum = ""
        var tUrl = ""
        if (loop != null) {
            for (i in 0 until loop.length()) {
                val obj = loop.optJSONObject(i) ?: continue
                if (obj.has("title")) tTitle = obj.optString("title")
                if (obj.has("artist")) tArtist = obj.optString("artist")
                if (obj.has("album")) tAlbum = obj.optString("album")
                if (obj.has("extid")) tUrl = obj.optString("extid")
                if (obj.has("url")) tUrl = obj.optString("url")
            }
        }
        if (LyrionFormatters.isProtectedAlarmMedia(tTitle, tAlbum, tArtist, tUrl)) {
            throw IOException(LyrionRpcStrings.provider.errorAlarmBlocked())
        }
        call(mac, listOf("playlistcontrol", "cmd:load", "track_id:$trackId"))
    }

    private fun assertAlbumSafeToPlay(albumId: String) {
        val res = call("", listOf("titles", 0, 50, "album_id:$albumId", "tags:altdu"))
        val arr = res.optJSONArray("titles_loop")
        if (arr == null || arr.length() == 0) {
            throw IOException(LyrionRpcStrings.provider.errorEmptyAlbum())
        }
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val t = o.optString("title", "")
            val al = o.optString("album", "")
            val ar = o.optString("artist", "")
            val u = o.optString("url", "")
            if (LyrionFormatters.isProtectedAlarmMedia(title = t, album = al, artist = ar, url = u)) {
                throw IOException(LyrionRpcStrings.provider.errorAlarmBlockedAlbum())
            }
        }
    }

    fun playTrackInAlbum(mac: String, albumId: String, trackIndexZeroBased: Int) {
        assertAlbumSafeToPlay(albumId)
        call(mac, listOf("playlistcontrol", "cmd:load", "album_id:$albumId"))
        if (trackIndexZeroBased > 0) {
            call(mac, listOf("playlist", "index", trackIndexZeroBased.toString()))
        }
    }

    fun fetchMusicApps(mac: String): List<LyrionAppEntry> {
        val entries = mutableListOf<LyrionAppEntry>()
        val seenCmds = HashSet<String>()
        val res = call(mac, listOf("apps", 0, 50))
        val arr = res.optJSONArray("appss_loop")
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val cmd = o.optString("cmd", "").trim()
                if (cmd.isEmpty() || cmd in EXCLUDED_TRM_APP_CMDS || !seenCmds.add(cmd)) continue
                val name = o.optString("name", cmd)
                entries.add(
                    LyrionAppEntry(
                        cmd = cmd,
                        name = name,
                        iconPath = LyrionFormatters.normalizeArtworkUrl(o.optString("icon", ""))
                            ?: LyrionFormatters.logoUrlForKnownRef("lms_app", cmd, name)
                    )
                )
            }
        }
        val radiosRes = runCatching { call(mac, listOf("radios", 0, 50)) }.getOrNull()
        val radiosArr = radiosRes?.optJSONArray("radioss_loop")
        if (radiosArr != null) {
            for (i in 0 until radiosArr.length()) {
                val o = radiosArr.optJSONObject(i) ?: continue
                val cmd = o.optString("cmd", "").trim()
                if ((cmd != "radioparadise" && cmd != "youtubemusic" && cmd != "ytmusic") || !seenCmds.add(cmd)) continue
                val name = o.optString("name", if (cmd == "radioparadise") "Radio Paradise" else "YouTube Music")
                entries.add(
                    LyrionAppEntry(
                        cmd = cmd,
                        name = name,
                        iconPath = LyrionFormatters.normalizeArtworkUrl(o.optString("icon", ""))
                            ?: LyrionFormatters.logoUrlForKnownRef("lms_app", cmd, name)
                    )
                )
            }
        }
        return LyrionFormatters.prioritizeTidalOverSpotify(entries) { "${it.cmd} ${it.name}" }
    }

    /**
     * Resolves the OPML search node id for a Lyrion app plugin, supporting both 1-level
     * search nodes (e.g. TIDAL) and 2-level search menus (e.g. Spotty and YouTube Music,
     * where root id "0" is a "Search"/"Søk" folder and child "0.0" is "New search"/"Nytt søk").
     */
    fun findSearchNodeId(cmd: String, playerId: String): String? {
        val cleanCmd = cmd.trim()
        if (cleanCmd.isEmpty()) return null
        val cacheKey = "$cleanCmd|${playerId.trim().lowercase()}"
        searchNodeIdByCmd[cacheKey]?.let { cached ->
            if (cached.isNotEmpty()) return cached
        }
        val res = runCatching {
            call(playerId, listOf(cleanCmd, "items", 0, 30, "want_url:1"), readTimeoutMs = 12_000)
        }.getOrNull() ?: return null
        val arr = res.optJSONArray("loop_loop") ?: return null
        var folderCandidateId: String? = null
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val t = o.optString("type", "").trim().lowercase()
            val n = o.optString("name", "").trim().lowercase()
            val id = o.opt("id")?.toString()?.trim().orEmpty()
            if (id.isEmpty()) continue
            if (t == "search") {
                // With an empty history this node turns into a folder after the first search, so it is not remembered.
                if (!hasSearchHistoryMenu(cleanCmd)) searchNodeIdByCmd[cacheKey] = id
                return id
            }
            if (folderCandidateId == null &&
                (n == "søk" || n == "search" || n == "søk..." || n == "search..." || n.startsWith("search ") || n.startsWith("søk "))
            ) {
                if (o.optInt("hasitems", 0) == 1) {
                    folderCandidateId = id
                } else {
                    if (!hasSearchHistoryMenu(cleanCmd)) searchNodeIdByCmd[cacheKey] = id
                    return id
                }
            }
        }
        val parentId = folderCandidateId ?: return null
        val subRes = runCatching {
            call(playerId, listOf(cleanCmd, "items", 0, 30, "want_url:1", "item_id:$parentId"), readTimeoutMs = 12_000)
        }.getOrNull()
        val subArr = subRes?.optJSONArray("loop_loop")
        if (subArr != null) {
            for (i in 0 until subArr.length()) {
                val o = subArr.optJSONObject(i) ?: continue
                val t = o.optString("type", "").trim().lowercase()
                val n = o.optString("name", "").trim().lowercase()
                val id = o.opt("id")?.toString()?.trim().orEmpty()
                if (id.isEmpty()) continue
                if (t == "search" || n == "nytt søk" || n == "new search" || n == "søk" || n == "search") {
                    searchNodeIdByCmd[cacheKey] = id
                    return id
                }
            }
        }
        searchNodeIdByCmd[cacheKey] = parentId
        return parentId
    }

    /**
     * Searches from the top level of an app. Spotify and YouTube Music have only a search field as item "0" until
     * something is searched for. After that, "0" is a folder with the history, and the search field is "0.0". The ids
     * in the first answer then no longer lead to the results, so they are moved to the new place.
     */
    private fun searchApp(cmd: String, playerId: String, query: String, limit: Int): List<BrowserItem> {
        fun searchFrom(nodeId: String?): List<BrowserItem> {
            val args = mutableListOf<Any>(cmd, "items", 0, limit, "want_url:1")
            if (!nodeId.isNullOrEmpty()) args.add("item_id:$nodeId")
            args.add("search:$query")
            return parseXmlLoop(call(playerId, args, readTimeoutMs = 15_000))
        }

        val nodeId = findSearchNodeId(cmd = cmd, playerId = playerId)
        val found = searchFrom(nodeId)
        if (nodeId.isNullOrEmpty() || !hasSearchHistoryMenu(cmd)) return found
        if (nodeId.contains('.')) {
            if (found.isNotEmpty()) return found
            // The history may have been cleared since the place was remembered.
            searchNodeIdByCmd.remove("${cmd.trim()}|${playerId.trim().lowercase()}")
            val freshId = findSearchNodeId(cmd = cmd, playerId = playerId)
            return if (freshId.isNullOrEmpty() || freshId == nodeId) found else searchFrom(freshId)
        }
        val movedTo = findSearchNodeId(cmd = cmd, playerId = playerId)
        return if (movedTo.isNullOrEmpty()) found else moveSearchResultIds(found, nodeId, movedTo)
    }

    /**
     * Searches a streaming service OPML tree and drills into the requested category bucket
     * ("artist", "album", or "track") when the plugin returns top-level category buckets.
     */
    fun findStreamingCategoryResults(
        cmd: String,
        query: String,
        categoryKind: String,
        playerId: String
    ): List<OpmlItem> {
        val cleanCmd = cmd.trim()
        val cleanQuery = query.trim()
        if (cleanCmd.isEmpty() || cleanQuery.isEmpty()) return emptyList()
        val raw = searchApp(cleanCmd, playerId, cleanQuery, limit = 40)
        val wanted = categoryKind.trim().lowercase()
        val namedBucket = findNamedCategory(raw, wanted)
        val onlyBuckets = raw.isNotEmpty() && raw.size <= 8 && raw.none { it.isAudio } && raw.all { it.hasItems }
        if (namedBucket != null || onlyBuckets) {
            val bucket = namedBucket ?: raw.firstOrNull { b ->
                val n = b.name.trim().lowercase()
                when (wanted) {
                    "artist" -> n.contains("artist")
                    "track" -> n.contains("track") || n.contains("song") || n.contains("sanger") || n.contains("låt")
                    "album" -> n.contains("album")
                    else -> n.contains(wanted)
                }
            } ?: raw.firstOrNull { b ->
                val n = b.name.trim().lowercase()
                !n.startsWith("playlist") && !n.startsWith("spillelist")
            } ?: raw.first()
            if (bucket.id.isNotBlank()) {
                return runCatching {
                    parseXmlLoop(
                        call(
                            playerId,
                            listOf(cleanCmd, "items", 0, 40, "want_url:1", "item_id:${bucket.id}"),
                            readTimeoutMs = 12_000
                        )
                    )
                }.getOrElse { raw }
            }
        }
        return raw
    }

    /** Searches for an artist directly in the user's preferred streaming service (TIDAL, Spotify, or YouTube Music). */
    fun searchArtistInStreamingService(
        service: PreferredStreamingService,
        artistName: String,
        playerId: String
    ): List<OpmlItem> {
        val cleanArtist = artistName.trim()
        if (cleanArtist.isEmpty()) return emptyList()
        return findStreamingCategoryResults(
            cmd = service.lyrionCmd,
            query = cleanArtist,
            categoryKind = "artist",
            playerId = playerId
        )
    }

    /**
     * Fetches one [part] of the music information: biography, album review or lyrics (via Lyrion's built-in
     * `musicartistinfo` plugin) or `trackinfo items`. Only that part is set in the result. Each call can take up
     * to 10 seconds, so the caller loads the parts side by side. Always passes a valid player MAC in `params[0]`.
     */
    fun fetchMusicInfoPart(
        part: MusicInfoPart,
        playerId: String,
        artist: String,
        album: String,
        track: String,
        trackId: String,
        playlistIndex: Int?
    ): MusicInfoBundle {
        val empty = MusicInfoBundle()
        val mac = playerId.trim().ifBlank {
            runCatching { fetchPlayers().firstOrNull { it.connected }?.id }.getOrNull().orEmpty()
        }
        if (mac.isEmpty()) return empty
        val cleanArtist = artist.trim()
        val cleanAlbum = album.trim()
        val cleanTrack = track.trim()

        fun infoText(command: String, vararg params: String): String? = runCatching {
            extractMusicArtistInfoText(
                call(mac, listOf("musicartistinfo", command) + params, readTimeoutMs = 10_000),
                command
            )
        }.getOrNull()

        return when (part) {
            MusicInfoPart.BIOGRAPHY -> if (cleanArtist.isEmpty()) empty else {
                empty.copy(biography = infoText("biography", "artist:$cleanArtist"))
            }
            MusicInfoPart.ALBUM_REVIEW -> if (cleanArtist.isEmpty() || cleanAlbum.isEmpty()) empty else {
                empty.copy(albumReview = infoText("albumreview", "artist:$cleanArtist", "album:$cleanAlbum"))
            }
            MusicInfoPart.LYRICS -> if (cleanArtist.isEmpty() || cleanTrack.isEmpty()) empty else {
                empty.copy(lyrics = infoText("lyrics", "artist:$cleanArtist", "title:$cleanTrack"))
            }
            MusicInfoPart.TRACK_INFO -> {
                val cleanTrackId = trackId.trim()
                val target = when {
                    cleanTrackId.toLongOrNull()?.let { it > 0L } == true -> "track_id:$cleanTrackId"
                    playlistIndex != null && playlistIndex >= 0 -> "playlist_index:$playlistIndex"
                    else -> return empty
                }
                empty.copy(
                    trackInfoItems = runCatching {
                        parseXmlLoop(
                            call(mac, listOf("trackinfo", "items", 0, 50, "want_url:1", target), readTimeoutMs = 8_000)
                        )
                    }.getOrElse { emptyList() }
                )
            }
        }
    }

    /** Drills into a submenu node returned by Lyrion's `trackinfo items`. */
    fun browseTrackInfoSubmenu(
        playerId: String,
        itemId: String,
        trackId: String = "",
        playlistIndex: Int? = null
    ): List<OpmlItem> {
        val cleanItemId = itemId.trim()
        if (cleanItemId.isEmpty()) return emptyList()
        val effectiveMac = playerId.trim().ifBlank {
            runCatching { fetchPlayers().firstOrNull { it.connected }?.id }.getOrNull().orEmpty()
        }
        if (effectiveMac.isEmpty()) return emptyList()
        val args = mutableListOf<Any>("trackinfo", "items", 0, 50, "want_url:1", "item_id:$cleanItemId")
        val cleanTrackId = trackId.trim()
        if (cleanTrackId.toLongOrNull()?.let { it > 0L } == true) {
            args.add("track_id:$cleanTrackId")
        } else if (playlistIndex != null && playlistIndex >= 0) {
            args.add("playlist_index:$playlistIndex")
        }
        return parseXmlLoop(call(effectiveMac, args, readTimeoutMs = 8_000))
    }

    private fun extractMusicArtistInfoText(res: JSONObject, key: String): String? {
        val direct = res.optString(key, "").trim()
        if (direct.isNotEmpty() && !direct.equals("null", ignoreCase = true)) {
            return cleanHtmlText(direct)
        }
        val alt = res.optString("text", "").trim()
        if (alt.isNotEmpty() && !alt.equals("null", ignoreCase = true)) {
            return cleanHtmlText(alt)
        }
        return null
    }

    private fun cleanHtmlText(raw: String): String? {
        val cleaned = raw
            .replace(Regex("""<br\s*/?>""", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("""</p>""", RegexOption.IGNORE_CASE), "\n\n")
            .replace(Regex("""<[^>]+>"""), "")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
            .replace(Regex("""\n{3,}"""), "\n\n")
            .trim()
        return cleaned.ifEmpty { null }
    }

    /** Downloads missing NRK day schedules for [channelIds]. Channels unknown to NRK do not affect the others. */
    fun loadNrkEpg(channelIds: Collection<String>) {
        nrkEpgStore.load(channelIds, System.currentTimeMillis())
    }

    /** True when [loadNrkEpg] would not use the network for this channel now. */
    fun isNrkEpgSettled(channelId: String): Boolean =
        nrkEpgStore.isSettled(channelId, System.currentTimeMillis())

    /** The programme on air [lagSec] seconds ago from the downloaded schedule, or null when it is not known. */
    fun nrkLiveEpg(channelId: String, lagSec: Int = 0): NrkChannelLiveEpg? =
        nrkEpgStore.liveAt(channelId, System.currentTimeMillis() - lagSec.coerceAtLeast(0) * 1000L)

    /** Fills "now", "next" and progress from the downloaded schedules without using the network. */
    fun withCachedNrkEpg(channels: List<NrkChannel>): List<NrkChannel> =
        channels.map { ch ->
            val live = nrkLiveEpg(ch.id)
            ch.copy(
                currentProgram = live?.currentProgram.orEmpty(),
                nextProgram = live?.nextProgram.orEmpty(),
                currentTimeRange = live?.currentTimeRange.orEmpty(),
                programProgress = live?.programProgress ?: 0f
            )
        }

    /** Today's EPG schedule for a single NRK radio channel from NRK's public PSAPI. */
    fun fetchNrkChannelSchedule(channelId: String): List<NrkEpgEntry> {
        val nowMs = System.currentTimeMillis()
        nrkEpgStore.load(listOf(channelId), nowMs)
        return nrkEpgStore.scheduleFor(channelId, nowMs)
    }

    /** Sets a Lyrion sleep timer in seconds (0 cancels any active timer). */
    fun setSleepTimer(playerId: String, seconds: Int) {
        call(playerId, listOf("sleep", seconds.coerceAtLeast(0)))
    }

    /** Sets Lyrion playlist shuffle mode (0 = off, 1 = songs, 2 = albums). */
    fun setShuffle(playerId: String, mode: Int) {
        call(playerId, listOf("playlist", "shuffle", mode.coerceIn(0, 2)))
    }

    /** Sets Lyrion playlist repeat mode (0 = off, 1 = single track, 2 = playlist). */
    fun setRepeat(playerId: String, mode: Int) {
        call(playerId, listOf("playlist", "repeat", mode.coerceIn(0, 2)))
    }

    /** Whether a media URL is saved in Lyrion favourites. Null when the server did not answer. */
    fun favoriteState(playerId: String, url: String): Boolean? {
        val cleanUrl = url.trim()
        if (cleanUrl.isEmpty()) return false
        return runCatching {
            call(playerId, listOf("favorites", "exists", cleanUrl), readTimeoutMs = 4_000)
        }.getOrNull()?.takeIf { it.has("exists") }?.let { it.optInt("exists", 0) == 1 }
    }

    /** The favourite (or Pocket Casts star) state of what [snap] shows. Null when it could not be read. */
    fun fetchSnapshotFavoriteState(playerId: String, snap: NowPlayingState): Boolean? {
        if (snap.source != "pocket") return favoriteState(playerId, snap.trackUrl)
        val epUuid = snap.pocketEpisodeUuid.trim()
        if (epUuid.isEmpty()) return null
        return runCatching {
            fetchPocketEpisodeDetails(playerId, resolveSnapshotPodcastUuid(playerId, snap), epUuid).starred
        }.getOrNull()
    }

    private fun resolveSnapshotPodcastUuid(playerId: String, snap: NowPlayingState): String {
        snap.podcastUuid.trim().takeIf { it.isNotEmpty() }?.let { return it }
        val podTitle = snap.podcastTitle.ifBlank { snap.subtitle }.trim()
        if (podTitle.isEmpty()) return ""
        val subs = runCatching { fetchPocketSubscriptions(playerId) }.getOrNull().orEmpty()
        val matched = subs.firstOrNull { it.title.trim().equals(podTitle, ignoreCase = true) }
            ?: subs.firstOrNull { it.title.contains(podTitle, ignoreCase = true) }
        return matched?.uuid?.trim().orEmpty()
    }

    /** Adds or removes a URL in Lyrion favourites, returning the new favourite state. */
    fun toggleFavorite(playerId: String, url: String, title: String, currentlyFavorite: Boolean): Boolean {
        val cleanUrl = url.trim()
        if (cleanUrl.isEmpty()) return currentlyFavorite
        // A failed lookup is thrown: guessing here could add a duplicate or report a removal that did not happen.
        val existsRes = call(playerId, listOf("favorites", "exists", cleanUrl), readTimeoutMs = 4_000)
        val exists = existsRes.optInt("exists", 0) == 1
        val existingId = existsRes.optString("index", "").trim()
            .ifBlank { existsRes.optString("id", "").trim() }
        return if (currentlyFavorite) {
            if (exists) {
                if (existingId.isNotEmpty()) {
                    call(playerId, listOf("favorites", "delete", "item_id:$existingId"))
                } else {
                    call(playerId, listOf("favorites", "delete", "url:$cleanUrl"))
                }
            }
            false
        } else {
            if (exists) {
                true
            } else {
                val cleanTitle = title.trim().ifBlank { cleanUrl }
                call(playerId, listOf("favorites", "add", "url:$cleanUrl", "title:$cleanTitle"))
                true
            }
        }
    }

    /**
     * Changes the favourite/starred state of [snap] from a MediaSession action (Android Auto / lockscreen).
     * The press follows the heart that was shown: an empty heart always adds and only a filled heart removes.
     * - Pocket Casts episodes use `trm pc_ep_state` ([setPocketEpisodeState]), never Lyrion `favorites`.
     * - All other sources use [toggleFavorite].
     */
    fun toggleSnapshotFavoriteOnServer(playerId: String, snap: NowPlayingState): Boolean {
        val wanted = !snap.isFavorite
        if (snap.source == "pocket") {
            val epUuid = snap.pocketEpisodeUuid.trim()
            if (epUuid.isEmpty()) return snap.isFavorite
            val podUuid = resolveSnapshotPodcastUuid(playerId, snap).ifBlank {
                runCatching { fetchPocketEpisodeDetails(playerId, "", epUuid).podcastUuid.trim() }.getOrDefault("")
            }
            val res = setPocketEpisodeState(
                mac = playerId,
                podcastUuid = podUuid,
                episodeUuid = epUuid,
                starred = wanted,
                durationSec = snap.durationSec
            )
            val newStarred = if (res.ok) res.starred else snap.isFavorite
            latestMediaSessionFavoriteStamp = MediaSessionFavoriteStamp(
                seq = mediaSessionFavoriteSeq.incrementAndGet(),
                isPocket = true,
                key = epUuid,
                isFavorite = newStarred,
                podcastUuid = res.podcastUuid.ifBlank { podUuid }
            )
            return newStarred
        }

        val cleanUrl = snap.trackUrl.trim()
        if (cleanUrl.isEmpty()) return snap.isFavorite
        val cleanTitle = snap.title
            .takeUnless { NowPlayingState.isIdleTitle(it) }
            ?.trim()
            .orEmpty()
            .ifBlank { snap.artist.trim() }
        val newFav = toggleFavorite(
            playerId = playerId,
            url = cleanUrl,
            title = cleanTitle,
            currentlyFavorite = snap.isFavorite
        )
        latestMediaSessionFavoriteStamp = MediaSessionFavoriteStamp(
            seq = mediaSessionFavoriteSeq.incrementAndGet(),
            isPocket = false,
            key = cleanUrl,
            isFavorite = newFav
        )
        return newFav
    }

    /** Moves a queue item from [from] to [to] (0-based indices). */
    fun moveQueueItem(playerId: String, from: Int, to: Int) {
        call(playerId, listOf("playlist", "move", from.coerceAtLeast(0), to.coerceAtLeast(0)))
    }

    /** Removes a queue item at [index] (0-based). */
    fun removeQueueItem(playerId: String, index: Int) {
        call(playerId, listOf("playlist", "delete", index.coerceAtLeast(0)))
    }

    /** Clears the player's active queue. */
    fun clearQueue(playerId: String) {
        call(playerId, listOf("playlist", "clear"))
    }

    /** Groups [slavePlayerId] into the sync group of [masterPlayerId]. */
    fun syncPlayers(masterPlayerId: String, slavePlayerId: String) {
        call(masterPlayerId, listOf("sync", slavePlayerId))
    }

    /** Removes [playerId] from its current sync group. */
    fun unsyncPlayer(playerId: String) {
        call(playerId, listOf("sync", "-"))
    }

    private fun parseXmlLoop(res: JSONObject): List<BrowserItem> {
        val arr = res.optJSONArray("loop_loop") ?: return emptyList()
        val out = mutableListOf<BrowserItem>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val rawName = o.optString("name").ifBlank { o.optString("title", LyrionRpcStrings.provider.fallbackItem()) }
            val lines = rawName.split("\n")
            val title = lines.firstOrNull().orEmpty().trim().ifBlank { rawName }
            val sub = if (lines.size > 1) lines.drop(1).joinToString(" · ").trim() else o.optString("line2", "")
            val url = o.optString("url", "").ifBlank { o.optString("play", "") }.ifBlank { null }
            if (LyrionFormatters.isProtectedAlarmMedia(title = title, subtitleOrAlbum(sub), "", url.orEmpty())) {
                continue
            }
            val rawImg = o.optString("image").ifBlank { o.optString("icon", "") }
            out.add(
                BrowserItem(
                    id = o.opt("id")?.toString().orEmpty(),
                    name = title,
                    subtitle = sub,
                    hasItems = o.optInt("hasitems", 0) == 1,
                    isAudio = o.optInt("isaudio", 0) == 1,
                    type = o.optString("type", ""),
                    imagePath = LyrionFormatters.normalizeArtworkUrl(rawImg),
                    url = url
                )
            )
        }
        return LyrionFormatters.prioritizeTidalOverSpotify(out) { "${it.name} ${it.subtitle}" }
    }

    private fun subtitleOrAlbum(sub: String): String = sub

    fun browseXmlItems(
        mac: String,
        cmd: String,
        itemId: String? = null,
        search: String? = null
    ): List<BrowserItem> {
        if (!search.isNullOrBlank() && itemId.isNullOrBlank()) {
            val rawItems = searchApp(cmd, mac, search, limit = 60)
            if (rawItems.isNotEmpty() && rawItems.size <= 6 && rawItems.none { it.isAudio } && rawItems.all { it.hasItems }) {
                return flattenSearchCategoryBuckets(mac, cmd, rawItems)
            }
            return rawItems
        }

        val args = mutableListOf<Any>(cmd, "items", 0, 60, "want_url:1")
        if (!itemId.isNullOrBlank()) args.add("item_id:$itemId")
        if (!search.isNullOrBlank()) args.add("search:$search")
        val res = call(mac, args, readTimeoutMs = 15_000)
        return parseXmlLoop(res)
    }

    private fun flattenSearchCategoryBuckets(
        mac: String,
        cmd: String,
        buckets: List<BrowserItem>
    ): List<BrowserItem> {
        val combined = mutableListOf<BrowserItem>()
        val artistBucket = buckets.firstOrNull {
            val n = it.name.trim().lowercase()
            n.contains("artist")
        }
        val albumBucket = buckets.firstOrNull {
            val n = it.name.trim().lowercase()
            n.contains("album")
        }
        val trackBucket = buckets.firstOrNull {
            val n = it.name.trim().lowercase()
            n.contains("sanger") || n.contains("track") || n.contains("song") || n.contains("låter")
        }

        fun fetchCat(bucket: BrowserItem?, limit: Int, fallbackLabel: String) {
            if (bucket == null || bucket.id.isBlank()) return
            val items = runCatching {
                parseXmlLoop(call(mac, listOf(cmd, "items", 0, limit, "want_url:1", "item_id:${bucket.id}"), readTimeoutMs = 12_000))
            }.getOrElse { emptyList() }
            for (it in items.take(limit)) {
                combined.add(
                    if (it.subtitle.isBlank()) it.copy(subtitle = fallbackLabel) else it
                )
            }
        }

        fetchCat(artistBucket, 3, LyrionRpcStrings.provider.searchCategoryArtist())
        fetchCat(albumBucket, 6, LyrionRpcStrings.provider.searchCategoryAlbum())
        fetchCat(trackBucket, 12, LyrionRpcStrings.provider.searchCategoryTrack())

        if (combined.isEmpty()) {
            val first = buckets.first()
            fetchCat(first, 20, first.name)
        }

        val nonAllBuckets = buckets.filterNot {
            val n = it.name.trim().lowercase()
            n == "alt" || n == "all"
        }
        val footerBuckets = nonAllBuckets.ifEmpty { buckets }
        for (cat in footerBuckets) {
            combined.add(
                cat.copy(
                    name = LyrionRpcStrings.provider.searchAllInCategory(cat.name.lowercase()),
                    subtitle = LyrionRpcStrings.provider.searchShowAllInCategory()
                )
            )
        }
        return combined
    }

    fun playXmlItem(mac: String, cmd: String, itemId: String) {
        call(mac, listOf(cmd, "playlist", "play", "item_id:$itemId"), readTimeoutMs = 15_000)
    }

    fun playTile(mac: String, tile: BoardTile) {
        if (LyrionFormatters.isTouchOnlyUnsupportedTile(tile.kind, tile.ref, tile.name)) {
            throw IOException(LyrionRpcStrings.provider.errorTouchOnlyUnsupported())
        }
        if (LyrionFormatters.isProtectedAlarmMedia(title = tile.name, album = tile.sub, url = tile.url)) {
            throw IOException(LyrionRpcStrings.provider.errorAlarmBlocked())
        }
        when (tile.kind) {
            "resume_st" -> call(mac, listOf("trm", "st_play", "resume:1", "mac:$mac"), readTimeoutMs = 15_000)
            "st_book" -> {
                val cmd = mutableListOf<Any>("trm", "st_play", "id:${tile.ref}")
                if (tile.acc.isNotBlank()) cmd.add("acc:${tile.acc}")
                call(mac, cmd, readTimeoutMs = 15_000)
            }
            "resume_pc" -> {
                val effAcc = tile.acc.ifBlank { resolvePocketAccount(mac) }
                if (effAcc.isEmpty() && lastKnownPocketAccountCount > 1) {
                    throw IOException(LyrionRpcStrings.provider.errorChoosePocketAccount())
                }
                val cmd = mutableListOf<Any>("trm", "pc_play", "resume:1")
                if (effAcc.isNotEmpty()) cmd.add("acc:$effAcc")
                call(mac, cmd, readTimeoutMs = 15_000)
            }
            "nrk_live" -> call(mac, listOf("trm", "nrk_play_live", "id:${tile.ref}"), readTimeoutMs = 15_000)
            "nrk_pod" -> call(mac, listOf("trm", "nrk_play_ep", "pod:${tile.ref}", "latest:1"), readTimeoutMs = 15_000)
            else -> {
                if (tile.url.isNotBlank()) {
                    call(mac, listOf("playlist", "play", tile.url, tile.name))
                }
            }
        }
    }

    fun playStorytelBook(mac: String, bookId: String) {
        call(mac, listOf("trm", "st_play", "id:$bookId"), readTimeoutMs = 15_000)
    }

    fun playPocketEpisode(mac: String, ep: PocketEpisode, startPosSec: Int? = null) {
        val acc = resolvePocketAccount(mac)
        if (acc.isEmpty() && lastKnownPocketAccountCount > 1) {
            throw IOException(LyrionRpcStrings.provider.errorChoosePocketAccount())
        }
        val safeStart = startPosSec?.coerceAtLeast(0)
        val cmd = mutableListOf<Any>(
            "trm", "pc_play",
            "uuid:${ep.uuid}",
            "podcast:${ep.podcastUuid}",
            "title:${ep.title}",
            "pod_title:${ep.podcastTitle}",
            "duration:${ep.durationSec}",
            "pos:${safeStart ?: ep.posSec}"
        )
        if (safeStart != null) cmd.add("start_pos:$safeStart")
        if (ep.url.isNotBlank()) cmd.add("url:${ep.url}")
        if (acc.isNotEmpty()) cmd.add("acc:$acc")
        call(mac, cmd, readTimeoutMs = 15_000)
    }

    fun playNrkLive(mac: String, channelId: String, offsetBackSec: Int? = null, fromStart: Boolean = false) {
        val cmd = mutableListOf<Any>("trm", "nrk_play_live", "id:$channelId")
        if (fromStart) cmd.add("from_start:1")
        if (offsetBackSec != null) cmd.add("offset_back:$offsetBackSec")
        call(mac, cmd, readTimeoutMs = 15_000)
    }

    fun queueAlbum(mac: String, albumId: String, mode: QueueMode) {
        assertAlbumSafeToPlay(albumId)
        call(mac, listOf("playlistcontrol", "cmd:${mode.playlistControlCmd}", "album_id:$albumId"))
    }

    fun queueTrack(mac: String, albumId: String, trackId: String, mode: QueueMode) {
        if (trackId.isBlank()) return
        assertAlbumSafeToPlay(albumId)
        call(mac, listOf("playlistcontrol", "cmd:${mode.playlistControlCmd}", "track_id:$trackId"))
    }

    fun queueXmlItem(mac: String, cmd: String, itemId: String, mode: QueueMode) {
        call(mac, listOf(cmd, "playlist", mode.xmlCmd, "item_id:$itemId"), readTimeoutMs = 15_000)
    }

    /** Finner albumet for et Listen Later-element i Lyrion-biblioteket (TIDAL-albumene er importert dit). */
    fun findListenLaterAlbum(item: RoonListenLaterItem): AlbumSummary? {
        if (item.kind.equals("artist", ignoreCase = true)) return null
        val title = if (item.kind.equals("track", ignoreCase = true) && item.album.isNotBlank()) item.album else item.title
        return findLibraryAlbum("", title, item.artist)
            ?: RoonListenLaterMatcher.cleanSearchTitle(title).takeIf { it.isNotBlank() && it != title }
                ?.let { findLibraryAlbum("", it, item.artist) }
    }

    fun playAlbum(mac: String, albumId: String) {
        assertAlbumSafeToPlay(albumId)
        call(mac, listOf("playlistcontrol", "cmd:load", "album_id:$albumId"))
    }

    fun transferPlayback(fromMac: String, toMac: String) {
        if (fromMac.isBlank() || toMac.isBlank() || fromMac == toMac) return
        val sess = runCatching { call(fromMac, listOf("trm", "session")) }.getOrNull() ?: JSONObject()
        val st = call(fromMac, listOf("status", 0, 200, "tags:u"))
        call(toMac, listOf("power", 1))

        val sessActive = sess.optInt("active", 0) == 1
        val src = sess.optString("source", "")
        if (sessActive && src == "storytel") {
            val bookId = sess.optString("book_id", "")
            runCatching { call(fromMac, listOf("trm", "sync_now")) }
            call(fromMac, listOf("stop"))
            if (bookId.isNotBlank()) {
                playStorytelBook(toMac, bookId)
            } else {
                call(toMac, listOf("trm", "st_play", "resume:1", "mac:$fromMac"), readTimeoutMs = 15_000)
            }
            return
        }
        if (sessActive && src == "pocket") {
            val loop0 = st.optJSONArray("playlist_loop")?.optJSONObject(0)
            val curUrl = loop0?.optString("url").orEmpty()
            val pos = sess.optInt("pos", st.optDouble("time", 0.0).toInt())
            runCatching { call(fromMac, listOf("trm", "sync_now")) }
            call(fromMac, listOf("stop"))
            playPocketEpisode(
                toMac,
                PocketEpisode(
                    uuid = sess.optString("ep_uuid", ""),
                    podcastUuid = "",
                    title = sess.optString("title", LyrionRpcStrings.provider.fallbackPodcast()),
                    podcastTitle = sess.optString("subtitle", "Pocket Casts"),
                    url = curUrl,
                    posSec = pos,
                    durationSec = sess.optInt("duration", 0),
                    imagePath = null
                )
            )
            return
        }
        if (sessActive && src == "podcast") {
            val pos = sess.optInt("pos", st.optDouble("time", 0.0).toInt())
            runCatching { call(fromMac, listOf("trm", "sync_now")) }
            call(fromMac, listOf("stop"))
            playExtraEpisode(
                toMac,
                PocketEpisode(
                    uuid = sess.optString("ep_id", ""),
                    podcastUuid = ExtraPodcasts.uuidFor(sess.optString("podcast_id", "")),
                    title = sess.optString("title", LyrionRpcStrings.provider.fallbackPodcast()),
                    podcastTitle = sess.optString("subtitle", ""),
                    url = "",
                    posSec = pos,
                    durationSec = sess.optInt("duration", 0),
                    imagePath = null
                ),
                startPosSec = pos
            )
            return
        }
        if (sessActive && src == "nrk_live") {
            val ch = sess.optString("channel", "")
            val lag = sess.optInt("lag", 0)
            call(fromMac, listOf("stop"))
            if (ch.isNotBlank()) {
                playNrkLive(toMac, ch, offsetBackSec = lag.takeIf { it > 5 })
            }
            return
        }

        val wasPlaying = st.optString("mode", "") == "play"
        val curIndex = st.optInt("playlist_cur_index", 0).coerceAtLeast(0)
        val posSec = st.optDouble("time", 0.0).toInt()
        val loop = st.optJSONArray("playlist_loop")
        val tracksToMove = mutableListOf<Pair<String, String>>() // trackId or "", url
        val titlesToMove = mutableListOf<String>()
        var adjustedTargetIdx = 0
        if (loop != null) {
            for (i in 0 until loop.length()) {
                val o = loop.optJSONObject(i) ?: continue
                val origIdx = o.optInt("playlist index", i)
                val tId = o.optString("id", "").trim()
                val tUrl = o.optString("url", "").trim()
                val tTitle = o.optString("title", LyrionRpcStrings.provider.fallbackTrack())
                val tArtist = o.optString("artist", "")
                val tAlbum = o.optString("album", "")
                if (LyrionFormatters.isProtectedAlarmMedia(tTitle, tAlbum, tArtist, tUrl)) {
                    continue
                }
                if (origIdx == curIndex) {
                    adjustedTargetIdx = tracksToMove.size
                }
                val numericId = tId.toLongOrNull()
                if (numericId != null && numericId > 0L) {
                    tracksToMove.add(tId to tUrl)
                    titlesToMove.add(tTitle)
                } else if (tUrl.isNotBlank()) {
                    tracksToMove.add("" to tUrl)
                    titlesToMove.add(tTitle)
                }
            }
        }
        runCatching { call(fromMac, listOf("trm", "sync_now")) }
        call(fromMac, listOf("stop"))
        if (tracksToMove.isEmpty()) return

        call(toMac, listOf("playlist", "clear"))
        tracksToMove.forEachIndexed { idx, (tid, turl) ->
            if (tid.isNotEmpty()) {
                call(toMac, listOf("playlistcontrol", "cmd:add", "track_id:$tid"))
            } else {
                call(toMac, listOf("playlist", "add", turl, titlesToMove[idx]))
            }
        }
        call(toMac, listOf("playlist", "index", adjustedTargetIdx.toString()))
        if (posSec > 2) {
            runCatching { Thread.sleep(750) }
            runCatching { call(toMac, listOf("time", posSec.toString())) }
        }
        if (!wasPlaying) {
            runCatching { call(toMac, listOf("pause", "1")) }
        }
    }

    fun resumeOrPlay(
        mac: String,
        fallbackSnapshot: NowPlayingState? = null,
        persisted: PersistedPhonePlayback? = null
    ) {
        call(mac, listOf("power", 1))
        val st = runCatching { call(mac, listOf("status", "-", 1, "tags:u")) }.getOrNull() ?: JSONObject()
        val liveMode = st.optString("mode", "")
        val playlistTracks = st.optInt("playlist_tracks", 0)
        val curIndex = st.optInt("playlist_cur_index", 0).coerceAtLeast(0)
        val statusTime = st.optDouble("time", 0.0).toInt()
        val sess = if (liveMode == "play" || liveMode == "pause") {
            JSONObject()
        } else {
            runCatching { call(mac, listOf("trm", "session")) }.getOrNull() ?: JSONObject()
        }
        val loop0 = st.optJSONArray("playlist_loop")?.optJSONObject(0)
        val plan = LyrionResumePlanner.plan(
            liveMode = liveMode,
            playlistTracks = playlistTracks,
            sessActive = sess.optInt("active", 0) == 1,
            sessSource = sess.optString("source", ""),
            sessChannel = sess.optString("channel", ""),
            sessLagSec = sess.optInt("lag", 0),
            sessBookId = sess.optString("book_id", ""),
            sessEpUuid = sess.optString("ep_uuid", ""),
            sessTitle = sess.optString("title", ""),
            sessSubtitle = sess.optString("subtitle", ""),
            sessStreamUrl = loop0?.optString("url").orEmpty(),
            sessPosSec = sess.optInt("pos", 0),
            sessDurationSec = sess.optInt("duration", 0),
            statusTimeSec = statusTime,
            fallbackSnapshot = fallbackSnapshot,
            currentQueueIndexZeroBased = curIndex,
            persistedQueueIndexZeroBased = persisted?.queueIndexZeroBased ?: -1,
            persistedPosSec = persisted?.posSec ?: 0,
            persistedSource = persisted?.source.orEmpty(),
            persistedPocketUuid = persisted?.pocketUuid.orEmpty(),
            persistedStorytelBookId = persisted?.storytelBookId.orEmpty(),
            persistedTrackId = persisted?.trackId.orEmpty(),
            persistedTrackUrl = persisted?.trackUrl.orEmpty(),
            persistedTitle = persisted?.title.orEmpty(),
            persistedSubtitle = persisted?.subtitle.orEmpty(),
            persistedDurationSec = persisted?.durationSec ?: 0
        )
        when (plan) {
            LyrionResumePlan.AlreadyPlaying -> Unit
            LyrionResumePlan.Unpause -> call(mac, listOf("pause", "0"))
            is LyrionResumePlan.ResumeNrkLive -> {
                playNrkLive(mac, plan.channel, offsetBackSec = plan.lagSec.takeIf { it > 5 })
            }
            is LyrionResumePlan.ResumeStorytel -> {
                if (plan.bookId.isNotBlank()) {
                    playStorytelBook(mac, plan.bookId)
                } else {
                    call(mac, listOf("trm", "st_play", "resume:1", "mac:$mac"), readTimeoutMs = 15_000)
                }
            }
            is LyrionResumePlan.ResumePocketEpisode -> playPocketEpisode(mac, plan.ep)
            is LyrionResumePlan.PlayQueue -> {
                if (plan.targetQueueIndexZeroBased >= 0) {
                    call(mac, listOf("playlist", "index", plan.targetQueueIndexZeroBased.toString()))
                } else {
                    call(mac, listOf("play"))
                }
                val isRpInteractive = loop0?.optString("url").orEmpty().startsWith("radioparadise://", ignoreCase = true)
                awaitPlayModeAndRestorePosition(mac, if (isRpInteractive) 0 else plan.restorePosSec)
            }
            is LyrionResumePlan.ReplayTrackId -> {
                playLibraryTrackId(mac, plan.trackId)
                awaitPlayModeAndRestorePosition(mac, plan.restorePosSec)
            }
            is LyrionResumePlan.ReplayDirectUrl -> {
                call(mac, listOf("playlist", "play", plan.url, plan.title), readTimeoutMs = 15_000)
                val isRpInteractive = plan.url.startsWith("radioparadise://", ignoreCase = true)
                awaitPlayModeAndRestorePosition(mac, if (isRpInteractive) 0 else plan.restorePosSec)
            }
        }
    }

    private fun awaitPlayModeAndRestorePosition(mac: String, restorePosSec: Int) {
        if (restorePosSec <= 3) return
        val deadline = System.currentTimeMillis() + 2_500L
        var nowPos = 0
        while (System.currentTimeMillis() < deadline) {
            runCatching { Thread.sleep(250L) }
            val afterSt = runCatching { call(mac, listOf("status", "-", 1, "tags:u")) }.getOrNull()
            val mode = afterSt?.optString("mode", "").orEmpty()
            nowPos = afterSt?.optDouble("time", 0.0)?.toInt() ?: 0
            if (mode == "play") break
        }
        if (nowPos < 5) {
            runCatching { seekPosition(mac, posSec = restorePosSec) }
            runCatching { Thread.sleep(400L) }
            val verifySt = runCatching { call(mac, listOf("status", "-", 1, "tags:u")) }.getOrNull()
            val verifiedPos = verifySt?.optDouble("time", 0.0)?.toInt() ?: 0
            if (verifiedPos < 5 && restorePosSec > 10) {
                runCatching { call(mac, listOf("time", restorePosSec.toString())) }
            }
        }
    }

    fun setExplicitPause(mac: String, pause: Boolean) {
        if (pause) {
            call(mac, listOf("pause", "1"))
            runCatching { call(mac, listOf("trm", "sync_now")) }
        } else {
            resumeOrPlay(mac, fallbackSnapshot = null)
        }
    }

    fun togglePlayPause(mac: String, currentlyPlaying: Boolean) {
        setExplicitPause(mac, pause = currentlyPlaying)
    }

    fun stopPlayback(mac: String) {
        runCatching { call(mac, listOf("trm", "sync_now")) }
        call(mac, listOf("stop"))
    }

    fun skipTrack(mac: String, delta: Int) {
        val sign = if (delta >= 0) "+$delta" else "$delta"
        call(mac, listOf("playlist", "index", sign))
    }

    fun setPower(mac: String, on: Boolean) {
        call(mac, listOf("power", if (on) 1 else 0))
    }

    fun setVolume(mac: String, target: Int, maxVol: Int) {
        val clamped = target.coerceIn(0, maxVol)
        call(mac, listOf("mixer", "volume", clamped.toString()))
    }

    fun seekPosition(mac: String, posSec: Int? = null, lagSec: Int? = null) {
        val cmd = mutableListOf<Any>("trm", "seek")
        if (posSec != null) cmd.add("pos:${posSec.coerceAtLeast(0)}")
        if (lagSec != null) cmd.add("lag:${lagSec.coerceAtLeast(0)}")
        runSeekWithFallback(
            allowFallback = lagSec == null && posSec != null,
            trmSeek = { call(mac, cmd, readTimeoutMs = 12_000) },
            plainSeek = { call(mac, listOf("time", (posSec ?: 0).coerceAtLeast(0).toString())) }
        )
    }

    private fun findCurrentTrackObject(loop: JSONArray?, curIndex: Int): JSONObject {
        if (loop == null || loop.length() == 0) return JSONObject()
        for (i in 0 until loop.length()) {
            val o = loop.optJSONObject(i) ?: continue
            if (o.optInt("playlist index", -1) == curIndex) return o
        }
        return loop.optJSONObject(curIndex) ?: loop.optJSONObject(0) ?: JSONObject()
    }

    private fun parseQueueTracks(loop: JSONArray?, curIndex: Int): List<QueueTrackItem> {
        if (loop == null || loop.length() == 0) return emptyList()
        val out = mutableListOf<QueueTrackItem>()
        for (i in 0 until loop.length()) {
            val o = loop.optJSONObject(i) ?: continue
            val idx = o.optInt("playlist index", i)
            val title = o.optString("title", LyrionRpcStrings.provider.fallbackTrackNumbered(idx + 1))
            val artist = o.optString("artist").ifBlank { o.optString("albumartist", "") }
            val album = o.optString("album", "")
            val url = o.optString("url", "")
            if (LyrionFormatters.isProtectedAlarmMedia(title, album, artist, url)) continue
            val rawArt = firstNonBlank(
                o.optString("artwork_url"),
                coverPathFromId(o.optString("coverid")),
                coverPathFromId(o.optString("artwork_track_id"))
            )
            out.add(
                QueueTrackItem(
                    index = idx,
                    title = title,
                    artist = artist,
                    durationSec = o.optDouble("duration", 0.0).toInt(),
                    imagePath = LyrionFormatters.normalizeArtworkUrl(rawArt),
                    isCurrent = idx == curIndex
                )
            )
        }
        return out
    }

    private fun fetchTrackTechMeta(mac: String, curIndex: Int): TrackTechMeta {
        val ti = runCatching {
            call(mac, listOf("trackinfo", "items", 0, 40, "playlist_index:$curIndex"), readTimeoutMs = 6_000)
        }.getOrNull() ?: return TrackTechMeta()
        val arr = ti.optJSONArray("loop_loop") ?: return TrackTechMeta()
        var moreId: String? = null
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val name = o.optString("name", "").trim().lowercase()
            if (o.optInt("hasitems", 0) == 1 && (name == "mer informasjon" || name == "more information")) {
                moreId = o.opt("id")?.toString()?.trim()
                break
            }
        }
        val subId = moreId?.takeIf { it.isNotEmpty() } ?: return TrackTechMeta()
        val sub = runCatching {
            call(mac, listOf("trackinfo", "items", 0, 30, "playlist_index:$curIndex", "item_id:$subId"), readTimeoutMs = 6_000)
        }.getOrNull() ?: return TrackTechMeta()
        val subArr = sub.optJSONArray("loop_loop") ?: return TrackTechMeta()

        var bitrate = ""
        var sampleRate = ""
        var bitDepth = ""
        var trackNum = ""
        var disc = ""
        for (i in 0 until subArr.length()) {
            val line = subArr.optJSONObject(i)?.optString("name", "")?.trim().orEmpty()
            val low = line.lowercase()
            when {
                low.startsWith("bithastighet:") || low.startsWith("bitrate:") -> {
                    bitrate = LyrionFormatters.formatCleanBitrate(line.substringAfter(":"))
                }
                low.startsWith("samplingsfrekvens:") || low.startsWith("sample rate:") -> {
                    sampleRate = line.substringAfter(":").trim()
                }
                low.startsWith("sample size:") || low.startsWith("bitdybde:") -> {
                    bitDepth = line.substringAfter(":").trim()
                }
                low.startsWith("spornummer:") || low.startsWith("track number:") -> {
                    trackNum = line.substringAfter(":").trim()
                }
                low.startsWith("disk:") || low.startsWith("disc:") -> {
                    disc = line.substringAfter(":").trim()
                }
            }
        }
        return TrackTechMeta(
            bitrateLabel = bitrate,
            sampleRateLabel = sampleRate,
            bitDepthLabel = bitDepth,
            trackNum = trackNum,
            disc = disc
        )
    }

    private fun coverPathFromId(id: String?): String {
        val clean = id?.trim().orEmpty()
        return if (clean.isNotEmpty() && clean != "0" && clean != "-1") {
            "/music/$clean/cover_800x800_o"
        } else {
            ""
        }
    }

    private fun firstNonBlank(vararg values: String?): String {
        for (v in values) {
            val t = v?.trim().orEmpty()
            if (t.isNotEmpty() && t != "null") return t
        }
        return ""
    }

    private fun parseChapters(arr: JSONArray?): List<ChapterItem> {
        if (arr == null) return emptyList()
        val list = mutableListOf<ChapterItem>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            list.add(
                ChapterItem(
                    title = o.optString("title", LyrionRpcStrings.provider.fallbackChapterNumbered(i + 1)),
                    startSec = o.optInt("start", 0)
                )
            )
        }
        return list
    }

    private fun detectSourceBadge(cur: JSONObject, remoteMeta: JSONObject?): String {
        val u = firstNonBlank(cur.optString("url"), remoteMeta?.optString("url")).lowercase()
        return when {
            u.contains("tidal") -> "TIDAL"
            u.contains("spotify") || u.contains("spotty") -> "Spotify"
            u.contains("youtubemusic") || u.contains("ytmusic") || u.contains("youtube") -> "YouTube Music"
            u.contains("radioparadise") -> "Radio Paradise"
            else -> "Lyrion"
        }
    }

    companion object {
        internal fun parseExtraPodcasts(res: JSONObject): ExtraPodcasts {
            val items = res.optJSONArray("items_loop")
            val podcasts = (0 until (items?.length() ?: 0)).mapNotNull { i ->
                val o = items?.optJSONObject(i) ?: return@mapNotNull null
                val id = o.optString("id", "").trim()
                if (id.isEmpty()) return@mapNotNull null
                PocketSubscription(
                    uuid = ExtraPodcasts.uuidFor(id),
                    title = o.optString("title", ""),
                    author = o.optString("author", ""),
                    imagePath = LyrionFormatters.normalizeArtworkUrl(o.optString("image")),
                    serviceName = o.optString("source_name", "")
                )
            }
            val sources = res.optJSONArray("sources_loop")
            val problems = (0 until (sources?.length() ?: 0)).mapNotNull { i ->
                val o = sources?.optJSONObject(i) ?: return@mapNotNull null
                val text = o.optString("error", "").trim()
                if (o.optInt("ok", 1) == 1 || text.isEmpty()) return@mapNotNull null
                "${o.optString("source_name", "")}: $text"
            }
            return ExtraPodcasts(podcasts.distinctBy { it.uuid }, problems)
        }

        internal fun parseExtraEpisodes(
            res: JSONObject,
            podcast: PocketSubscription,
            offset: Int
        ): PocketListPage<PocketEpisode> {
            val items = res.optJSONArray("items_loop")
            val episodes = (0 until (items?.length() ?: 0)).mapNotNull { i ->
                val o = items?.optJSONObject(i) ?: return@mapNotNull null
                val id = o.optString("id", "").trim()
                if (id.isEmpty()) return@mapNotNull null
                PocketEpisode(
                    uuid = id,
                    podcastUuid = podcast.uuid,
                    title = o.optString("title", ""),
                    podcastTitle = podcast.title,
                    url = "",
                    posSec = o.optInt("pos", 0),
                    durationSec = o.optInt("duration", 0),
                    imagePath = LyrionFormatters.normalizeArtworkUrl(o.optString("image")) ?: podcast.imagePath,
                    published = o.optString("published", ""),
                    status = if (o.optInt("done", 0) == 1) 3 else 0
                )
            }
            return PocketListPage(
                items = episodes.distinctBy { it.uuid },
                total = offset + episodes.size,
                offset = offset,
                hasMore = res.optInt("has_more", 0) == 1
            )
        }

        internal data class MediaSessionFavoriteStamp(
            val seq: Long,
            val isPocket: Boolean,
            val key: String,
            val isFavorite: Boolean,
            val podcastUuid: String = ""
        )

        private val mediaSessionFavoriteSeq = java.util.concurrent.atomic.AtomicLong(0L)

        @Volatile
        internal var latestMediaSessionFavoriteStamp: MediaSessionFavoriteStamp? = null

        private val sharedChosenPocketAccByMac = ConcurrentHashMap<String, String>()

        @Volatile
        private var pocketPrefsReader: ((String) -> String)? = null

        @Volatile
        private var pocketPrefsWriter: ((String, String) -> Unit)? = null

        fun bindPocketAccountPreferences(prefs: SharedPreferences) {
            pocketPrefsReader = { key -> prefs.getString("pocket_acc_$key", "").orEmpty() }
            pocketPrefsWriter = { key, acc ->
                val ed = prefs.edit()
                if (acc.isEmpty()) ed.remove("pocket_acc_$key") else ed.putString("pocket_acc_$key", acc)
                ed.apply()
            }
        }

        fun clearSharedPocketAccountState() {
            sharedChosenPocketAccByMac.clear()
            latestMediaSessionFavoriteStamp = null
        }

        /**
         * En vanlig Lyrion-server kjenner ikke `trm seek` og lukker forbindelsen uten svar. Da brukes `time`.
         * Ved tidsavbrudd kan serveren fortsatt holde på med spolingen, så da prøves ikke `time`.
         * An error reported by the server itself means that it refused the seek, so `time` is not tried then either.
         */
        internal fun runSeekWithFallback(
            allowFallback: Boolean,
            trmSeek: () -> Unit,
            plainSeek: () -> Unit
        ) {
            try {
                trmSeek()
            } catch (e: java.net.SocketTimeoutException) {
                throw e
            } catch (e: LyrionServerErrorException) {
                throw e
            } catch (e: IOException) {
                if (!allowFallback) throw e
                plainSeek()
            }
        }

        private val EXCLUDED_TRM_APP_CMDS = setOf("trmnrkradio", "trmstorytel", "trmpocketcasts")
        private val NRK_POD_URL_RE = Regex("""https?://[^/]*nrk\.no/(?:.*/)?fil/([^/]+)/""", RegexOption.IGNORE_CASE)
        private val ISO_HHMM_RE = Regex("""T(\d{2}:\d{2})""")
        private val MS_JSON_DATE_RE = Regex("""/Date\((-?\d+)([+-]\d{4})?\)/""")
        private val ISO_DURATION_RE = Regex(
            """^P(?:(\d+)D)?T(?:(\d+)H)?(?:(\d+)M)?(?:(\d+(?:[.,]\d+)?)S)?$""",
            RegexOption.IGNORE_CASE
        )
        private val NRK_ZONE_ID: java.time.ZoneId = java.time.ZoneId.of("Europe/Oslo")
        private val HH_MM_FMT: java.time.format.DateTimeFormatter =
            java.time.format.DateTimeFormatter.ofPattern("HH:mm", java.util.Locale.ROOT)

        /**
         * Whether NRK live radio plays a song now. The plugin puts the channel name in the album field for a song, and
         * also in the artist field when the song has no artist. A programme has the channel as artist, but not as album.
         */
        internal fun isNrkLiveSong(channelName: String, title: String, artist: String, album: String): Boolean {
            if (title.isBlank() || artist.isBlank() || title.equals(channelName, ignoreCase = true)) return false
            return !artist.equals(channelName, ignoreCase = true) || album.equals(channelName, ignoreCase = true)
        }

        /** Apps where item "0" is a search field first, and a folder with the history after the first search. */
        private fun hasSearchHistoryMenu(cmd: String): Boolean =
            cmd.trim().lowercase(java.util.Locale.ROOT) in setOf("spotty", "youtubemusic", "ytmusic")

        /** Result ids look like `0_query.3`. When the search field moves from `0` to `0.0`, they become `0.0_query.3`. */
        internal fun moveSearchResultIds(items: List<BrowserItem>, fromId: String, toId: String): List<BrowserItem> {
            if (fromId == toId) return items
            return items.map { item ->
                if (item.id.startsWith("${fromId}_")) item.copy(id = toId + item.id.removePrefix(fromId)) else item
            }
        }

        /** Spotify mixes categories and tracks in one answer, so the category is found by its exact name. */
        internal fun findNamedCategory(items: List<BrowserItem>, kind: String): BrowserItem? {
            val names = when (kind) {
                "artist" -> setOf("artists", "artist", "artister")
                "album" -> setOf("albums", "album", "albumer")
                "track" -> setOf("tracks", "songs", "sanger", "låter", "spor")
                else -> return null
            }
            return items.firstOrNull { item ->
                item.hasItems && !item.isAudio && item.id.isNotBlank() &&
                    item.name.trim().lowercase(java.util.Locale.ROOT) in names
            }
        }

        /** Maps Lyrion NRK channel slugs to NRK PSAPI `/epg/{id}` canonical channel IDs. */
        fun canonicalNrkEpgChannelId(channelId: String): String {
            val clean = channelId.trim().lowercase(java.util.Locale.ROOT)
            if (clean.isEmpty()) return ""
            return when {
                clean == "p1_vestfold_telemark" -> "p1_vestfold"
                clean == "p1_ostlandssendingen" -> "p1"
                clean == "super" -> "radio_super"
                clean == "folk" -> "folkemusikk"
                else -> clean
            }
        }

        /** Shared by the app UI and Android Auto, so that one download serves both. */
        private val nrkEpgStore = NrkEpgStore { url -> publicHttpGet(url) }

        private fun publicHttpGet(urlStr: String): PublicHttpResponse {
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 3_000
                readTimeout = 6_000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "RallarMekk-Mobil")
            }
            return try {
                val code = conn.responseCode
                val body = if (code in 200..299) {
                    conn.inputStream?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }.orEmpty()
                } else {
                    ""
                }
                PublicHttpResponse(code, body)
            } finally {
                conn.disconnect()
            }
        }

        internal fun formatNrkEpgDate(epochMs: Long): String =
            java.time.Instant.ofEpochMilli(epochMs).atZone(NRK_ZONE_ID).toLocalDate().toString()

        private data class ParsedTimestamp(
            val epochMs: Long,
            val zone: java.time.ZoneId,
            val label: String,
            val isoString: String
        )

        private data class RawParsedNrkEntry(
            val title: String,
            val description: String,
            val rawStart: String,
            val rawEnd: String,
            val startTs: ParsedTimestamp?,
            val endTs: ParsedTimestamp?,
            val durationMs: Long?,
            val explicitIsCurrent: Boolean?,
            val fallbackStartSec: Long,
            val fallbackEndSec: Long?
        )

        private fun parseNrkTimestamp(raw: String): ParsedTimestamp? {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return null
            val msMatch = MS_JSON_DATE_RE.find(trimmed)
            if (msMatch != null) {
                val epochMs = msMatch.groupValues[1].toLongOrNull() ?: return null
                val rawOffset = msMatch.groupValues.getOrNull(2).orEmpty()
                val zone: java.time.ZoneId = if (rawOffset.isNotEmpty()) {
                    runCatching { java.time.ZoneOffset.of(rawOffset) }.getOrDefault(NRK_ZONE_ID)
                } else {
                    NRK_ZONE_ID
                }
                val zdt = java.time.Instant.ofEpochMilli(epochMs).atZone(zone)
                return ParsedTimestamp(
                    epochMs = epochMs,
                    zone = zone,
                    label = zdt.format(HH_MM_FMT),
                    isoString = zdt.toOffsetDateTime().format(java.time.format.DateTimeFormatter.ISO_OFFSET_DATE_TIME)
                )
            }
            val odt = runCatching { java.time.OffsetDateTime.parse(trimmed) }.getOrNull()
            if (odt != null) {
                val epochMs = odt.toInstant().toEpochMilli()
                val zone: java.time.ZoneId = if (trimmed.endsWith("Z", ignoreCase = true)) {
                    NRK_ZONE_ID
                } else {
                    odt.offset
                }
                val label = ISO_HHMM_RE.find(trimmed)?.groupValues?.getOrNull(1)?.takeIf {
                    !trimmed.endsWith("Z", ignoreCase = true)
                } ?: odt.atZoneSameInstant(zone).format(HH_MM_FMT)
                return ParsedTimestamp(
                    epochMs = epochMs,
                    zone = zone,
                    label = label,
                    isoString = trimmed
                )
            }
            val inst = runCatching { java.time.Instant.parse(trimmed) }.getOrNull()
            if (inst != null) {
                val zdt = inst.atZone(NRK_ZONE_ID)
                return ParsedTimestamp(
                    epochMs = inst.toEpochMilli(),
                    zone = NRK_ZONE_ID,
                    label = zdt.format(HH_MM_FMT),
                    isoString = trimmed
                )
            }
            return null
        }

        internal fun parseIsoDurationMs(raw: String): Long? {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return null
            runCatching { java.time.Duration.parse(trimmed).toMillis() }.getOrNull()?.let { ms ->
                if (ms > 0L) return ms
            }
            val m = ISO_DURATION_RE.matchEntire(trimmed) ?: return null
            val days = m.groupValues[1].toLongOrNull() ?: 0L
            val hours = m.groupValues[2].toLongOrNull() ?: 0L
            val minutes = m.groupValues[3].toLongOrNull() ?: 0L
            val seconds = m.groupValues[4].replace(',', '.').toDoubleOrNull() ?: 0.0
            val totalMs = ((days * 86_400L + hours * 3_600L + minutes * 60L) * 1_000L) + (seconds * 1_000.0).toLong()
            return totalMs.takeIf { it > 0L }
        }

        private fun parseRawEntryObject(o: JSONObject, forcedCurrent: Boolean? = null): RawParsedNrkEntry? {
            val title = firstNonBlankStatic(o.optString("title"), o.optString("seriesTitle")).trim()
            if (title.isEmpty()) return null
            val desc = o.optString("description", "").trim()
            val rawStart = firstNonBlankStatic(
                o.optString("actualStart"),
                o.optString("plannedStart"),
                o.optString("startTime"),
                o.optString("start")
            )
            val rawEnd = firstNonBlankStatic(
                o.optString("actualEnd"),
                o.optString("plannedEnd"),
                o.optString("endTime"),
                o.optString("end")
            )
            val rawDuration = firstNonBlankStatic(o.optString("duration"), o.optString("plannedDuration"))
            val explicitCur = forcedCurrent ?: if (o.has("isCurrent") && !o.isNull("isCurrent")) {
                o.optBoolean("isCurrent", false)
            } else {
                null
            }
            val fallbackStartSec = o.optLong("startEpochMs", 0L).takeIf { it > 0L }?.div(1000L)
                ?: o.optLong("startEpochSec", 0L)
            val fallbackEndSec = o.optLong("endEpochMs", 0L).takeIf { it > 0L }?.div(1000L)
                ?: o.optLong("endEpochSec", 0L).takeIf { it > 0L }
            return RawParsedNrkEntry(
                title = title,
                description = desc,
                rawStart = rawStart,
                rawEnd = rawEnd,
                startTs = parseNrkTimestamp(rawStart),
                endTs = parseNrkTimestamp(rawEnd),
                durationMs = parseIsoDurationMs(rawDuration),
                explicitIsCurrent = explicitCur,
                fallbackStartSec = fallbackStartSec,
                fallbackEndSec = fallbackEndSec
            )
        }

        private fun materializeNrkEntries(rawList: List<RawParsedNrkEntry>, nowEpochMs: Long): List<NrkEpgEntry> {
            if (rawList.isEmpty()) return emptyList()
            val ordered = if (rawList.all { (it.startTs?.epochMs ?: 0L) > 0L }) {
                rawList.sortedBy { it.startTs?.epochMs ?: 0L }
            } else {
                rawList
            }
            val out = ArrayList<NrkEpgEntry>(ordered.size)
            for (i in ordered.indices) {
                val r = ordered[i]
                val startMs = r.startTs?.epochMs ?: (r.fallbackStartSec * 1000L)
                val zone = r.startTs?.zone ?: r.endTs?.zone ?: NRK_ZONE_ID
                val nextStartMs = ordered.getOrNull(i + 1)?.let { nxt ->
                    nxt.startTs?.epochMs ?: (nxt.fallbackStartSec * 1000L)
                }?.takeIf { startMs > 0L && it > startMs }
                val endMs = when {
                    r.endTs != null -> r.endTs.epochMs
                    r.durationMs != null && r.durationMs > 0L && startMs > 0L -> startMs + r.durationMs
                    r.fallbackEndSec != null && r.fallbackEndSec * 1000L > startMs -> r.fallbackEndSec * 1000L
                    nextStartMs != null -> nextStartMs
                    else -> 0L
                }
                val startLabel = r.startTs?.label
                    ?: formatIsoToHourMinute(r.rawStart).ifBlank {
                        if (startMs > 0L) java.time.Instant.ofEpochMilli(startMs).atZone(zone).format(HH_MM_FMT) else ""
                    }
                val endLabel = r.endTs?.label
                    ?: formatIsoToHourMinute(r.rawEnd).ifBlank {
                        if (endMs > 0L) java.time.Instant.ofEpochMilli(endMs).atZone(zone).format(HH_MM_FMT) else ""
                    }
                val startIso = r.startTs?.isoString ?: r.rawStart
                val endIso = when {
                    r.endTs != null -> r.endTs.isoString
                    r.rawEnd.isNotBlank() -> r.rawEnd
                    endMs > 0L -> java.time.Instant.ofEpochMilli(endMs)
                        .atZone(zone)
                        .toOffsetDateTime()
                        .format(java.time.format.DateTimeFormatter.ISO_OFFSET_DATE_TIME)
                    else -> ""
                }
                val isCurrent = r.explicitIsCurrent ?: (startMs > 0L && endMs > startMs && nowEpochMs in startMs until endMs)
                out.add(
                    NrkEpgEntry(
                        title = r.title,
                        description = r.description,
                        startIso = startIso,
                        endIso = endIso,
                        startLabel = startLabel,
                        endLabel = endLabel,
                        isCurrent = isCurrent,
                        startEpochSec = if (startMs > 0L) startMs / 1000L else 0L,
                        endEpochSec = if (endMs > 0L) endMs / 1000L else null,
                        startEpochMs = startMs.coerceAtLeast(0L),
                        endEpochMs = endMs.coerceAtLeast(0L)
                    )
                )
            }
            return out
        }

        private fun parseNrkEntriesArray(arr: JSONArray, nowEpochMs: Long): List<NrkEpgEntry> {
            val raw = ArrayList<RawParsedNrkEntry>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                parseRawEntryObject(o)?.let(raw::add)
            }
            return materializeNrkEntries(raw, nowEpochMs)
        }

        /** Picks the current and next programme for [nowEpochMs] from one channel's day schedule. */
        internal fun buildNrkLiveEpg(
            id: String,
            entries: List<NrkEpgEntry>,
            nowEpochMs: Long
        ): NrkChannelLiveEpg {
            val hasAnyTimestamps = entries.any { it.startEpochMs > 0L }
            val curIdx = if (hasAnyTimestamps) {
                val activeIdx = entries.indexOfLast {
                    it.startEpochMs > 0L && it.endEpochMs > it.startEpochMs &&
                        nowEpochMs in it.startEpochMs until it.endEpochMs
                }
                if (activeIdx >= 0) {
                    activeIdx
                } else {
                    entries.indexOfLast {
                        it.startEpochMs in 1..nowEpochMs && it.endEpochMs <= 0L
                    }
                }
            } else {
                0
            }

            val curEntry = entries.getOrNull(curIdx)
            val nextEntry = when {
                curEntry != null -> entries.subList(curIdx + 1, entries.size).firstOrNull {
                    !hasAnyTimestamps || it.startEpochMs >= curEntry.endEpochMs || it.startEpochMs > curEntry.startEpochMs
                } ?: entries.getOrNull(curIdx + 1)
                hasAnyTimestamps -> entries.firstOrNull { it.startEpochMs > nowEpochMs }
                else -> entries.getOrNull(1)
            }

            val timeRange = if (curEntry != null) {
                if (curEntry.startLabel.isNotEmpty() && curEntry.endLabel.isNotEmpty()) {
                    "${curEntry.startLabel}–${curEntry.endLabel}"
                } else {
                    curEntry.startLabel
                }
            } else {
                ""
            }
            val progress = if (curEntry != null &&
                curEntry.startEpochMs > 0L &&
                curEntry.endEpochMs > curEntry.startEpochMs
            ) {
                ((nowEpochMs - curEntry.startEpochMs).toFloat() /
                    (curEntry.endEpochMs - curEntry.startEpochMs).toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }

            return NrkChannelLiveEpg(
                channelId = id,
                currentProgram = curEntry?.title.orEmpty(),
                nextProgram = nextEntry?.title.orEmpty(),
                currentTimeRange = timeRange,
                currentDescription = curEntry?.description.orEmpty(),
                programProgress = progress
            )
        }

        /** Day schedules keyed by NRK channel id. NRK returns the channels in another order than requested. */
        internal fun parseNrkEpgDays(jsonBody: String, nowEpochMs: Long): Map<String, List<NrkEpgEntry>> {
            val out = LinkedHashMap<String, List<NrkEpgEntry>>()
            runCatching {
                val arr = JSONArray(jsonBody.trim())
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optJSONObject("channel")?.optString("id").orEmpty()
                        .ifBlank { obj.optString("id") }
                        .trim()
                        .lowercase(java.util.Locale.ROOT)
                    val entries = obj.optJSONArray("entries") ?: continue
                    if (id.isNotEmpty()) out[id] = parseNrkEntriesArray(entries, nowEpochMs)
                }
            }
            return out
        }

        /**
         * Pure JVM-testable parser for NRK PSAPI `/epg/{ids}` JSON arrays (and legacy object formats).
         * Returns a map keyed by lowercase channel id -> [NrkChannelLiveEpg].
         */
        fun parseNrkEpgJson(
            jsonBody: String,
            nowEpochMs: Long = System.currentTimeMillis()
        ): Map<String, NrkChannelLiveEpg> {
            val trimmed = jsonBody.trim()
            if (trimmed.isEmpty()) return emptyMap()
            val out = LinkedHashMap<String, NrkChannelLiveEpg>()

            fun parseChannelObj(obj: JSONObject) {
                val id = firstNonBlankStatic(
                    obj.optJSONObject("channel")?.optString("id"),
                    obj.optString("id"),
                    obj.optString("channelId")
                ).trim().lowercase(java.util.Locale.ROOT)
                if (id.isEmpty()) return

                val entriesArr = obj.optJSONArray("entries")
                    ?: obj.optJSONArray("programs")
                    ?: obj.optJSONArray("epgEntries")

                if (entriesArr != null && entriesArr.length() > 0) {
                    val entries = parseNrkEntriesArray(entriesArr, nowEpochMs)
                    if (entries.isEmpty()) return
                    out[id] = buildNrkLiveEpg(id, entries, nowEpochMs)
                    return
                }

                val curObj = obj.optJSONObject("current") ?: obj.optJSONObject("currentProgram")
                val nextObj = obj.optJSONObject("next") ?: obj.optJSONObject("nextProgram")
                val parsedCur = curObj?.let { parseRawEntryObject(it, forcedCurrent = true) }
                    ?.let { materializeNrkEntries(listOf(it), nowEpochMs).firstOrNull() }
                val curTitle = parsedCur?.title ?: curObj?.optString("title", "")?.trim().orEmpty()
                val curDesc = parsedCur?.description ?: curObj?.optString("description", "")?.trim().orEmpty()
                val nextTitle = nextObj?.let {
                    firstNonBlankStatic(it.optString("title"), it.optString("seriesTitle")).trim()
                }.orEmpty()
                val startLabel = parsedCur?.startLabel.orEmpty()
                val endLabel = parsedCur?.endLabel.orEmpty()
                val timeRange = if (startLabel.isNotEmpty() && endLabel.isNotEmpty()) {
                    "$startLabel–$endLabel"
                } else {
                    startLabel
                }
                val progress = if (parsedCur != null &&
                    parsedCur.startEpochMs > 0L &&
                    parsedCur.endEpochMs > parsedCur.startEpochMs &&
                    nowEpochMs in parsedCur.startEpochMs..parsedCur.endEpochMs
                ) {
                    ((nowEpochMs - parsedCur.startEpochMs).toFloat() /
                        (parsedCur.endEpochMs - parsedCur.startEpochMs).toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                }

                out[id] = NrkChannelLiveEpg(
                    channelId = id,
                    currentProgram = curTitle,
                    nextProgram = nextTitle,
                    currentTimeRange = timeRange,
                    currentDescription = curDesc,
                    programProgress = progress
                )
            }

            runCatching {
                if (trimmed.startsWith("[")) {
                    val arr = JSONArray(trimmed)
                    for (i in 0 until arr.length()) {
                        arr.optJSONObject(i)?.let(::parseChannelObj)
                    }
                } else {
                    val root = JSONObject(trimmed)
                    val channelsArr = root.optJSONArray("channels") ?: root.optJSONArray("items")
                    if (channelsArr != null) {
                        for (i in 0 until channelsArr.length()) {
                            channelsArr.optJSONObject(i)?.let(::parseChannelObj)
                        }
                    } else {
                        parseChannelObj(root)
                    }
                }
            }
            return out
        }

        /**
         * Pure JVM-testable parser for NRK PSAPI `/epg/{id}` schedule JSON arrays (and legacy object formats).
         */
        fun parseNrkEpgScheduleJson(
            jsonBody: String,
            nowEpochMs: Long = System.currentTimeMillis()
        ): List<NrkEpgEntry> {
            val trimmed = jsonBody.trim()
            if (trimmed.isEmpty()) return emptyList()
            val out = mutableListOf<NrkEpgEntry>()

            fun extractEntriesArray(obj: JSONObject): JSONArray? =
                obj.optJSONArray("entries")
                    ?: obj.optJSONArray("programs")
                    ?: obj.optJSONArray("epgEntries")

            runCatching {
                if (trimmed.startsWith("[")) {
                    val arr = JSONArray(trimmed)
                    val hasChannelWrappers = (0 until arr.length()).any { idx ->
                        val elem = arr.optJSONObject(idx)
                        elem != null && (extractEntriesArray(elem) != null || elem.optJSONObject("channel") != null)
                    }
                    if (hasChannelWrappers) {
                        for (i in 0 until arr.length()) {
                            val chObj = arr.optJSONObject(i) ?: continue
                            val entriesArr = extractEntriesArray(chObj) ?: continue
                            out.addAll(parseNrkEntriesArray(entriesArr, nowEpochMs))
                        }
                    } else {
                        out.addAll(parseNrkEntriesArray(arr, nowEpochMs))
                    }
                } else {
                    val root = JSONObject(trimmed)
                    val directArr = extractEntriesArray(root)
                    if (directArr != null) {
                        out.addAll(parseNrkEntriesArray(directArr, nowEpochMs))
                    } else {
                        val channelsArr = root.optJSONArray("channels") ?: root.optJSONArray("items")
                        if (channelsArr != null) {
                            for (i in 0 until channelsArr.length()) {
                                val chObj = channelsArr.optJSONObject(i) ?: continue
                                val entriesArr = extractEntriesArray(chObj) ?: continue
                                out.addAll(parseNrkEntriesArray(entriesArr, nowEpochMs))
                            }
                        } else {
                            val rawSingle = listOfNotNull(
                                root.optJSONObject("previous")?.let { parseRawEntryObject(it, forcedCurrent = false) },
                                root.optJSONObject("current")?.let { parseRawEntryObject(it, forcedCurrent = true) },
                                root.optJSONObject("next")?.let { parseRawEntryObject(it, forcedCurrent = false) }
                            )
                            out.addAll(materializeNrkEntries(rawSingle, nowEpochMs))
                        }
                    }
                }
            }
            return out
        }

        private fun firstNonBlankStatic(vararg values: String?): String {
            for (v in values) {
                val t = v?.trim().orEmpty()
                if (t.isNotEmpty() && t != "null") return t
            }
            return ""
        }

        private fun formatIsoToHourMinute(iso: String): String {
            if (iso.isBlank()) return ""
            return ISO_HHMM_RE.find(iso)?.groupValues?.getOrNull(1).orEmpty()
        }
    }
}
