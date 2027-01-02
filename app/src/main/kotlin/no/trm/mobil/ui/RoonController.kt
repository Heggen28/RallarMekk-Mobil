package no.trm.mobil.ui

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import no.trm.mobil.R
import no.trm.mobil.core.TunnelState
import no.trm.mobil.lyrion.AlbumSummary
import no.trm.mobil.lyrion.AlbumTrack
import no.trm.mobil.lyrion.ArtistDetail
import no.trm.mobil.lyrion.BoardTile
import no.trm.mobil.lyrion.BrowserItem
import no.trm.mobil.lyrion.DirectResumePreview
import no.trm.mobil.lyrion.ExtraPodcasts
import no.trm.mobil.lyrion.LibraryArtistItem
import no.trm.mobil.lyrion.LibrarySourceScope
import no.trm.mobil.lyrion.LyrionAppEntry
import no.trm.mobil.lyrion.LyrionFormatters
import no.trm.mobil.lyrion.LyrionPlayer
import no.trm.mobil.lyrion.LyrionRpcClient
import no.trm.mobil.lyrion.MusicInfoBundle
import no.trm.mobil.lyrion.MusicInfoPart
import no.trm.mobil.lyrion.NowPlayingState
import no.trm.mobil.lyrion.NrkCategoryPage
import no.trm.mobil.lyrion.NrkChannel
import no.trm.mobil.lyrion.NrkEpgEntry
import no.trm.mobil.lyrion.NrkEpisode
import no.trm.mobil.lyrion.NrkPageItem
import no.trm.mobil.lyrion.NrkPodcast
import no.trm.mobil.lyrion.NrkSearchHit
import no.trm.mobil.lyrion.NrkSeriesDetail
import no.trm.mobil.lyrion.OpmlItem
import no.trm.mobil.lyrion.PocketEpisode
import no.trm.mobil.lyrion.PocketSubscription
import no.trm.mobil.lyrion.PreferredStreamingService
import no.trm.mobil.lyrion.QueueMode
import no.trm.mobil.lyrion.RoonListenLaterItem
import no.trm.mobil.lyrion.RoonListenLaterState
import no.trm.mobil.lyrion.SignalPathNode
import no.trm.mobil.lyrion.ListenLaterSupport
import no.trm.mobil.lyrion.PocketAccountInfo
import no.trm.mobil.lyrion.PocketCastsActionsSupport
import no.trm.mobil.lyrion.PocketCastsExploreSupport
import no.trm.mobil.lyrion.PocketCastsLibrarySupport
import no.trm.mobil.lyrion.PocketDiscoverIndex
import no.trm.mobil.lyrion.PocketDiscoverItem
import no.trm.mobil.lyrion.PocketDiscoverListPage
import no.trm.mobil.lyrion.PocketEpisodeDetails
import no.trm.mobil.lyrion.PocketFolder
import no.trm.mobil.lyrion.PocketFolderDetail
import no.trm.mobil.lyrion.PocketPlaylistDetail
import no.trm.mobil.lyrion.PocketPlaylistSummary
import no.trm.mobil.lyrion.PocketPodcastDetail
import no.trm.mobil.lyrion.PocketSearchResults
import no.trm.mobil.lyrion.PocketSortOrder
import no.trm.mobil.lyrion.PocketUpNextOp
import no.trm.mobil.lyrion.StorytelBook
import no.trm.mobil.lyrion.StorytelSupport
import no.trm.mobil.lyrion.TidalLibrarySupport
import no.trm.mobil.player.CarZoneSwitchPolicy
import no.trm.mobil.player.RemoteVolumeLogic
import org.json.JSONArray
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit

enum class RoonTab(@StringRes val labelRes: Int) {
    OVERSIKT(R.string.ctrl_tab_overview),
    MUSIKK_TIDAL(R.string.ctrl_tab_music),
    NRK(R.string.ctrl_tab_nrk),
    STORYTEL(R.string.ctrl_tab_storytel),
    PODKASTER(R.string.ctrl_tab_podcasts);

    companion object {
        /** Storytel vises bare når serveren har det. */
        fun visible(hasStorytel: Boolean): List<RoonTab> =
            entries.filter { it != STORYTEL || hasStorytel }
    }
}

/** What a press on a resume card on the Home tab does. */
internal enum class ResumeCardAction { OPEN_NOW_PLAYING, RESUME_CURRENT, START_SHOWN }

enum class NrkSubTab(@StringRes val labelRes: Int) {
    FOR_YOU(R.string.ctrl_nrk_for_you),
    EXPLORE(R.string.ctrl_nrk_explore),
    LIVE(R.string.ctrl_nrk_live)
}

enum class StorytelSubTab(@StringRes val labelRes: Int) {
    SHELF(R.string.ctrl_storytel_shelf),
    EXPLORE(R.string.ctrl_storytel_explore)
}

enum class TileMoveMode {
    FIRST,
    EARLIER,
    LATER,
    LAST
}

enum class LibraryViewMode(@StringRes val labelRes: Int) {
    ALBUMS(R.string.ctrl_view_albums),
    ARTISTS(R.string.ctrl_view_artists)
}

data class VolumeHudState(
    val zoneName: String,
    val volume: Int,
    val maxVol: Int,
    val isAtCap: Boolean = false,
    val isLocalPhone: Boolean = false,
    val triggerSeq: Long = 0L
)

data class MusicBreadcrumb(
    val itemId: String?,
    val title: String,
    val isAudio: Boolean = false
)

data class RoonUiState(
    val activeTab: RoonTab = RoonTab.OVERSIKT,
    val hasStorytel: Boolean = false,
    val hasListenLater: Boolean = false,
    val hasTidal: Boolean = false,
    val pocketAccounts: List<PocketAccountInfo> = emptyList(),
    val activePocketAccountId: String = "",
    val isPocketAccountBoardLocked: Boolean = false,
    val needsPocketAccountSelection: Boolean = false,
    val pocketExploreSupported: Boolean = false,
    val pocketActionsSupported: Boolean = false,
    val pocketLibrarySupported: Boolean = false,
    val pocketRightsAllowed: Boolean = false,
    val players: List<LyrionPlayer> = emptyList(),
    val selectedMac: String = "",
    val maxVol: Int = 100,
    val tiles: List<BoardTile> = emptyList(),
    val archivedTiles: List<BoardTile> = emptyList(),
    val managingTileKey: String? = null,
    val showArchivedTilesSheet: Boolean = false,
    val nowPlaying: NowPlayingState = NowPlayingState(),
    val recentAlbums: List<AlbumSummary> = emptyList(),
    val libraryAlbums: List<AlbumSummary> = emptyList(),
    val libraryTotalCount: Int = 0,
    val libraryNextOffset: Int = 0,
    val libraryHasMore: Boolean = false,
    val isLibraryLoadingMore: Boolean = false,
    val librarySort: String = "new",
    val libraryScope: LibrarySourceScope = LibrarySourceScope.TIDAL_ONLY,
    val libraryViewMode: LibraryViewMode = LibraryViewMode.ALBUMS,
    val libraryArtists: List<LibraryArtistItem> = emptyList(),
    val isLibraryArtistsLoading: Boolean = false,
    val selectedAlbum: AlbumSummary? = null,
    val selectedAlbumTracks: List<AlbumTrack> = emptyList(),
    val isAlbumTracksLoading: Boolean = false,
    val selectedArtist: ArtistDetail? = null,
    val isArtistLoading: Boolean = false,
    val musicApps: List<LyrionAppEntry> = emptyList(),
    val activeMusicAppCmd: String = "",
    val musicBreadcrumbs: List<MusicBreadcrumb> = emptyList(),
    val musicItems: List<BrowserItem> = emptyList(),
    val musicSearchQuery: String = "",
    val isMusicLoading: Boolean = false,
    val listenLaterState: RoonListenLaterState = RoonListenLaterState(),
    val isListenLaterLoading: Boolean = false,
    val storytelSubTab: StorytelSubTab = StorytelSubTab.SHELF,
    val storytelBooks: List<StorytelBook> = emptyList(),
    val isStorytelLoading: Boolean = false,
    val storytelBreadcrumbs: List<MusicBreadcrumb> = emptyList(),
    val storytelExploreItems: List<BrowserItem> = emptyList(),
    val storytelSearchQuery: String = "",
    val isStorytelExploreLoading: Boolean = false,
    val pocketTab: String = "subs",
    val pocketSubscriptions: List<PocketSubscription> = emptyList(),
    val selectedPocketSub: PocketSubscription? = null,
    val pocketSubEpisodes: List<PocketEpisode> = emptyList(),
    val pocketEpisodes: List<PocketEpisode> = emptyList(),
    val isPocketLoading: Boolean = false,
    val pocketError: String? = null,
    val pocketSearchActive: Boolean = false,
    val pocketSearchQuery: String = "",
    val pocketSearchFilter: String = "all",
    val pocketSearchResults: PocketSearchResults? = null,
    val isPocketSearchLoading: Boolean = false,
    val pocketSearchError: String? = null,
    val pocketDiscoverIndex: PocketDiscoverIndex? = null,
    val isPocketDiscoverLoading: Boolean = false,
    val pocketDiscoverError: String? = null,
    val pocketDiscoverListSourceId: String? = null,
    val pocketDiscoverListTitle: String = "",
    val pocketDiscoverListPage: PocketDiscoverListPage? = null,
    val isPocketDiscoverListLoading: Boolean = false,
    val isPocketDiscoverListLoadingMore: Boolean = false,
    val pocketDiscoverListError: String? = null,
    val pocketPodcastDetail: PocketPodcastDetail? = null,
    val pocketPodcastQuery: String = "",
    val pocketPodcastSort: PocketSortOrder = PocketSortOrder.NEWEST,
    val pocketPodcastIncludeArchived: Boolean = false,
    val isPocketPodcastLoading: Boolean = false,
    val isPocketPodcastLoadingMore: Boolean = false,
    val pocketPodcastError: String? = null,
    val isPocketSubscriptionUpdating: Boolean = false,
    val selectedPocketEpisode: PocketEpisode? = null,
    val pocketEpisodeDetails: PocketEpisodeDetails? = null,
    val isPocketEpisodeDetailLoading: Boolean = false,
    val pocketEpisodeDetailError: String? = null,
    val isPocketActionBusy: Boolean = false,
    val pocketHasPlus: Boolean = false,
    val pocketFolders: List<PocketFolder> = emptyList(),
    val pocketRootPodcasts: List<PocketSubscription> = emptyList(),
    /** Podcast uuids in the order the person has dragged the tiles to. Empty until the first drag. */
    val pocketPodcastOrder: List<String> = emptyList(),
    val extraPodcasts: ExtraPodcasts = ExtraPodcasts(),
    val pocketActiveFolder: PocketFolderDetail? = null,
    val pocketFolderLoading: Boolean = false,
    val pocketFolderError: String? = null,
    val pocketPlaylists: List<PocketPlaylistSummary> = emptyList(),
    val pocketPlaylistsLoading: Boolean = false,
    val pocketPlaylistsError: String? = null,
    val pocketActivePlaylist: PocketPlaylistDetail? = null,
    val pocketPlaylistLoading: Boolean = false,
    val pocketPlaylistError: String? = null,
    val pocketListHasMore: Boolean = false,
    val pocketListLoadingMore: Boolean = false,
    val nrkSubTab: NrkSubTab = NrkSubTab.FOR_YOU,
    val nrkChannels: List<NrkChannel> = emptyList(),
    val nrkFavorites: List<BoardTile> = emptyList(),
    val nrkCategoryPages: List<NrkCategoryPage> = emptyList(),
    val nrkOpenPageId: String? = null,
    val nrkOpenPageTitle: String = "",
    val nrkPageItems: List<NrkPageItem> = emptyList(),
    val nrkForYouItems: List<NrkPageItem> = emptyList(),
    val nrkSeriesDetail: NrkSeriesDetail? = null,
    val nrkSearchQuery: String = "",
    val nrkSearchHits: List<NrkSearchHit>? = null,
    val isNrkLoading: Boolean = false,
    val undoPosSec: Int? = null,
    val showNowPlaying: Boolean = false,
    val showTrackInfoSheet: Boolean = false,
    val showZoneSheet: Boolean = false,
    val isTransferringZone: Boolean = false,
    val recentZoneMacs: List<String> = emptyList(),
    val showSignalPathSheet: Boolean = false,
    val showChaptersSheet: Boolean = false,
    val showQueueSheet: Boolean = false,
    val volumeHud: VolumeHudState? = null,
    /** Sonen [nowPlaying] er hentet fra. Avviker fra [selectedMac] rett etter oppstart og sonebytte. */
    val nowPlayingMac: String = "",
    val toastMessage: String? = null,
    val preferredStreamingService: PreferredStreamingService = PreferredStreamingService.TIDAL,
    val nrkChannelDetailOpen: Boolean = false,
    val nrkChannelDetailChannel: NrkChannel? = null,
    val nrkChannelDetailSchedule: List<NrkEpgEntry> = emptyList(),
    val nrkChannelDetailLoading: Boolean = false,
    val musicInfoSheetOpen: Boolean = false,
    val musicInfoLoading: Boolean = false,
    val musicInfoBundle: MusicInfoBundle? = null,
    val musicInfoSubmenuStack: List<Pair<String, List<OpmlItem>>> = emptyList(),
    val sleepTimerSheetOpen: Boolean = false,
    val nowPlayingMoreSheetOpen: Boolean = false,
    val nowPlayingShowNotesOpen: Boolean = false,
    val nowPlayingShowNotesLoading: Boolean = false,
    val storytelResumePreview: DirectResumePreview? = null,
    val pocketResumePreview: DirectResumePreview? = null,
    val zoneSyncMap: Map<String, List<String>> = emptyMap()
) {
    val selectedPlayer: LyrionPlayer?
        get() = players.firstOrNull { it.id == selectedMac } ?: players.firstOrNull()

    val nrkPodcasts: List<NrkPodcast>
        get() = nrkForYouItems

    val canExplorePocketCasts: Boolean
        get() = pocketExploreSupported &&
            pocketRightsAllowed &&
            !needsPocketAccountSelection &&
            activePocketAccountId.isNotBlank()

    val canManagePocketEpisodes: Boolean
        get() = pocketActionsSupported &&
            pocketRightsAllowed &&
            !needsPocketAccountSelection &&
            activePocketAccountId.isNotBlank()

    val canUsePocketLibrary: Boolean
        get() = pocketLibrarySupported &&
            pocketRightsAllowed &&
            !needsPocketAccountSelection &&
            activePocketAccountId.isNotBlank()
}

class RoonController(
    context: Context,
    private val rpc: LyrionRpcClient = LyrionRpcClient(),
    private val phoneVirtualMacProvider: () -> String = { "" },
    private val isPhonePlayerEnabledProvider: () -> Boolean = { false },
    private val isPhonePlayerPlayingProvider: () -> Boolean = { false },
    private val onLocalPhoneSetPause: (pause: Boolean) -> Unit = {},
    private val onLocalPhoneStop: () -> Unit = {},
    private val onEnablePhonePlayerForPlay: () -> Unit = {},
    private val onPhonePlayRequested: () -> Unit = {},
    private val onPhoneSnapshotUpdated: (String, NowPlayingState, Int) -> Unit = { _, _, _ -> },
    private val onRemoteSnapshotUpdated: (String, String, NowPlayingState, Int) -> Unit = { _, _, _, _ -> },
    private val onMaxVolUpdated: (Int) -> Unit = {},
    private val phonePlayerNameProvider: () -> String = { context.applicationContext.getString(R.string.ctrl_this_phone) },
    private val isSlimPortBlockedProvider: () -> Boolean = { false },
    private val shouldAutoPreferPhoneNowProvider: () -> Boolean = { false },
    private val onYieldRemoteSession: () -> Unit = {}
) {
    private val appContext: Context = context.applicationContext
    private val prefs = context.getSharedPreferences("trm_roon_ui", Context.MODE_PRIVATE)
    private val storytelSupport = StorytelSupport(context)
    private val listenLaterSupport = ListenLaterSupport(context)
    private val tidalSupport = TidalLibrarySupport(context)
    private val pocketExploreSupport = PocketCastsExploreSupport(context)
    private val pocketActionsSupport = PocketCastsActionsSupport(context)
    private val pocketLibrarySupport = PocketCastsLibrarySupport(context)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val ioExecutor = Executors.newFixedThreadPool(2)
    private val transportExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "TrmTransportIo").apply { isDaemon = true }
    }
    private val scheduler = Executors.newSingleThreadScheduledExecutor()

    /** Slow lookups (up to 10 seconds each), kept away from [ioExecutor] so that they never delay a tab or zone change. */
    private val slowLookupExecutor = Executors.newCachedThreadPool { r ->
        Thread(r, "TrmSlowLookupIo").apply { isDaemon = true }
    }
    private val musicInfoSeq = java.util.concurrent.atomic.AtomicLong(0L)
    private val musicInfoSubmenuSeq = java.util.concurrent.atomic.AtomicLong(0L)

    @Volatile
    private var userChangedLibraryScope = false

    var uiState by mutableStateOf(
        RoonUiState(
            selectedMac = prefs.getString("selected_mac", "").orEmpty(),
            hasStorytel = storytelSupport.isAvailable,
            hasListenLater = listenLaterSupport.isAvailable,
            hasTidal = tidalSupport.isAvailable,
            pocketExploreSupported = pocketExploreSupport.isAvailable,
            pocketActionsSupported = pocketActionsSupport.isAvailable,
            pocketLibrarySupported = pocketLibrarySupport.isAvailable,
            libraryScope = if (tidalSupport.isAvailable) LibrarySourceScope.TIDAL_ONLY else LibrarySourceScope.ALL,
            preferredStreamingService = PreferredStreamingService.fromWire(
                prefs.getString(PREF_STREAMING_SERVICE, null)
            )
        )
    )
        private set

    init {
        val sel = uiState.selectedMac
        val loaded = loadStringListPref(PREF_RECENT_ZONES)
        val merged = if (sel.isNotBlank() && loaded.firstOrNull() != sel) {
            (listOf(sel) + loaded).distinct().take(12).also {
                saveStringListPref(PREF_RECENT_ZONES, it)
            }
        } else {
            loaded
        }
        if (merged.isNotEmpty()) {
            uiState = uiState.copy(recentZoneMacs = merged)
        }
    }

    private var pollFuture: ScheduledFuture<*>? = null
    private var tickFuture: ScheduledFuture<*>? = null
    private var undoClearFuture: ScheduledFuture<*>? = null
    private var volumeHudFuture: ScheduledFuture<*>? = null
    private var volumeHudSeq = 0L

    @Volatile
    private var pollTickCount = 0

    @Volatile
    private var lastTunnelConnected = false
    @Volatile
    private var isConnectionUnderway = false

    @Volatile
    private var hasCompletedInitialZoneResolve = false

    @Volatile
    private var lastConnectedWasSsh = false

    @Volatile
    private var rawBoardTiles: List<BoardTile> = emptyList()

    @Volatile
    private var nrkFavImageEnrichStarted = false

    @Volatile
    private var pocketLoadedForMac: String = ""

    @Volatile
    private var storytelLoadedForMac: String = ""

    @Volatile
    private var musicInfoTrackId: String = ""

    @Volatile
    private var musicInfoPlaylistIndex: Int? = null

    @Volatile
    private var lastFavoriteCheckedUrl: String = ""

    @Volatile
    private var lastFavoriteCheckedState: Boolean = false

    @Volatile
    private var favoriteCheckInFlightUrl: String = ""

    @Volatile
    private var lastPocketStarCheckedUuid: String = ""

    @Volatile
    private var lastPocketStarCheckedState: Boolean = false

    @Volatile
    private var pocketStarCheckInFlightUuid: String = ""

    private val pocketPodcastUuidByEpisodeUuid = java.util.concurrent.ConcurrentHashMap<String, String>()
    private val favoriteMutationGen = java.util.concurrent.atomic.AtomicLong(0L)
    private val queueMutationSubmittedGen = java.util.concurrent.atomic.AtomicLong(0L)
    private val queueMutationSettledGen = java.util.concurrent.atomic.AtomicLong(0L)

    private val nrkEpgInFlight = java.util.concurrent.atomic.AtomicBoolean(false)
    private val nrkEpgRoundWanted = java.util.concurrent.atomic.AtomicBoolean(false)

    @Volatile
    private var nrkSwitcherChannelIds: List<String> = emptyList()

    @Volatile
    private var lastAppliedMediaSessionFavSeq: Long = 0L

    @Volatile
    private var lastResumePreviewMac: String = ""

    @Volatile
    private var lastResumePreviewAtMs: Long = 0L

    @Volatile
    private var resumePreviewInFlight: Boolean = false

    private val resumePreviewSeq = java.util.concurrent.atomic.AtomicLong(0L)

    @Volatile
    private var storytelPreviewResolvedMac: String = ""

    @Volatile
    private var pocketPreviewResolvedMac: String = ""

    @Volatile
    private var lastSpokenPlaybackKey: String? = null

    private fun updateOnMain(transform: (RoonUiState) -> RoonUiState) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            uiState = transform(uiState)
        } else {
            mainHandler.post { uiState = transform(uiState) }
        }
    }

    fun start() {
        stop()
        pollFuture = scheduler.scheduleWithFixedDelay({
            if (lastTunnelConnected) {
                pollStep()
            }
        }, 0L, 3500L, TimeUnit.MILLISECONDS)

        tickFuture = scheduler.scheduleWithFixedDelay({
            mainHandler.post {
                val np = uiState.nowPlaying
                if (lastTunnelConnected && np.mode == "play" && !np.isLive) {
                    val nextPos = if (np.durationSec > 0) {
                        (np.posSec + 1).coerceAtMost(np.durationSec)
                    } else {
                        np.posSec + 1
                    }
                    uiState = uiState.copy(nowPlaying = np.copy(posSec = nextPos))
                }
            }
        }, 1000L, 1000L, TimeUnit.MILLISECONDS)
    }

    fun stop() {
        pollFuture?.cancel(false)
        pollFuture = null
        tickFuture?.cancel(false)
        tickFuture = null
        undoClearFuture?.cancel(false)
        undoClearFuture = null
        volumeHudFuture?.cancel(false)
        volumeHudFuture = null
    }

    private fun submitIo(task: () -> Unit) {
        if (ioExecutor.isShutdown) return
        runCatching { ioExecutor.execute(task) }
    }

    fun resetForServerChange() {
        storytelSupport.clear()
        listenLaterSupport.clear()
        tidalSupport.clear()
        pocketExploreSupport.clear()
        pocketActionsSupport.clear()
        pocketLibrarySupport.clear()
        LyrionRpcClient.clearSharedPocketAccountState()
        ArtworkCache.clear()
        val editor = prefs.edit().remove("selected_mac")
        for (k in prefs.all.keys) {
            if (k.startsWith("pocket_acc_")) {
                editor.remove(k)
            }
        }
        editor.apply()
        pocketLoadedForMac = ""
        storytelLoadedForMac = ""
        hasCompletedInitialZoneResolve = false
        lastFavoriteCheckedUrl = ""
        lastFavoriteCheckedState = false
        favoriteCheckInFlightUrl = ""
        lastPocketStarCheckedUuid = ""
        lastPocketStarCheckedState = false
        pocketStarCheckInFlightUuid = ""
        pocketPodcastUuidByEpisodeUuid.clear()
        lastAppliedMediaSessionFavSeq = 0L
        lastResumePreviewMac = ""
        lastResumePreviewAtMs = 0L
        resumePreviewInFlight = false
        resumePreviewSeq.incrementAndGet()
        storytelPreviewResolvedMac = ""
        pocketPreviewResolvedMac = ""
        lastSpokenPlaybackKey = null
        updateOnMain {
            RoonUiState(
                hasStorytel = false,
                hasListenLater = false,
                hasTidal = false,
                libraryScope = LibrarySourceScope.ALL,
                preferredStreamingService = it.preferredStreamingService
            )
        }
    }

    fun shutdown() {
        stop()
        transportExecutor.shutdownNow()
        ioExecutor.shutdownNow()
        slowLookupExecutor.shutdownNow()
        scheduler.shutdownNow()
    }

    fun onTunnelStateChanged(tunnelState: TunnelState) {
        val connected = tunnelState is TunnelState.ConnectedLan || tunnelState is TunnelState.ConnectedSsh
        val isSshPlayable = tunnelState is TunnelState.ConnectedSsh && !tunnelState.slimPortBlocked
        val transitionedToSsh = isSshPlayable && !lastConnectedWasSsh
        if (tunnelState is TunnelState.ConnectedSsh) {
            lastConnectedWasSsh = true
        } else if (tunnelState is TunnelState.ConnectedLan) {
            lastConnectedWasSsh = false
        }
        val justConnected = connected && !lastTunnelConnected
        lastTunnelConnected = connected
        isConnectionUnderway = isTunnelUnderway(tunnelState)
        if (!connected || justConnected || transitionedToSsh) {
            updateOnMain { withPocketLoadingForTunnel(it, tunnelState) }
        }
        if (transitionedToSsh) {
            onYieldRemoteSession()
        }
        if (justConnected || transitionedToSsh) {
            pollTickCount = 0
            submitIo {
                refreshStorytelSupport()
                loadInitialAndActive(forceSwitchToPhone = transitionedToSsh)
                // A tab opened before the connection was up has not asked for its list yet.
                if (uiState.activeTab == RoonTab.PODKASTER) ensurePocketLoaded(force = false)
            }
        }
    }

    private fun refreshStorytelSupport() {
        val stAvail = storytelSupport.refresh(rpc)
        val llAvail = listenLaterSupport.refresh(rpc)
        val hadTidalInit = tidalSupport.hasInitializedValue
        val tidalAvail = tidalSupport.refresh(rpc)
        val pcExploreAvail = pocketExploreSupport.refresh(rpc)
        val pcActionsAvail = pocketActionsSupport.refresh(rpc)
        val pcLibraryAvail = pocketLibrarySupport.refresh(rpc)
        updateOnMain { cur ->
            val nextScope = when {
                !hadTidalInit && tidalAvail && !userChangedLibraryScope -> LibrarySourceScope.TIDAL_ONLY
                !tidalAvail && !userChangedLibraryScope && cur.libraryScope == LibrarySourceScope.TIDAL_ONLY -> LibrarySourceScope.ALL
                else -> cur.libraryScope
            }
            val nextCmd = if (!llAvail && cur.activeMusicAppCmd == LISTEN_LATER_APP_CMD) {
                cur.musicApps.firstOrNull { it.cmd != LISTEN_LATER_APP_CMD }?.cmd ?: LIBRARY_APP_CMD
            } else {
                cur.activeMusicAppCmd
            }
            val nextPocketTab = when {
                !pcExploreAvail && cur.pocketTab == "discover" -> "subs"
                !pcLibraryAvail && cur.pocketTab in POCKET_LIBRARY_TABS -> "subs"
                else -> cur.pocketTab
            }
            if (cur.hasStorytel == stAvail &&
                cur.hasListenLater == llAvail &&
                cur.hasTidal == tidalAvail &&
                cur.pocketExploreSupported == pcExploreAvail &&
                cur.pocketActionsSupported == pcActionsAvail &&
                cur.pocketLibrarySupported == pcLibraryAvail &&
                cur.pocketTab == nextPocketTab &&
                cur.libraryScope == nextScope &&
                cur.activeMusicAppCmd == nextCmd
            ) {
                cur
            } else {
                cur.copy(
                    hasStorytel = stAvail,
                    hasListenLater = llAvail,
                    hasTidal = tidalAvail,
                    pocketExploreSupported = pcExploreAvail,
                    pocketActionsSupported = pcActionsAvail,
                    pocketLibrarySupported = pcLibraryAvail,
                    pocketTab = nextPocketTab,
                    libraryScope = nextScope,
                    activeMusicAppCmd = nextCmd,
                    activeTab = if (!stAvail && cur.activeTab == RoonTab.STORYTEL) RoonTab.OVERSIKT else cur.activeTab
                )
            }
        }
    }

    fun selectTab(tab: RoonTab) {
        if (tab == RoonTab.STORYTEL && !uiState.hasStorytel) return
        updateOnMain { it.copy(activeTab = tab) }
        // Also while the connection is coming up: the list is asked for as soon as it is.
        if (tab == RoonTab.PODKASTER && isConnectionUnderway) updateOnMain { withPocketLoadingIfEmpty(it) }
        if (!lastTunnelConnected) return
        ioExecutor.execute {
            when (tab) {
                RoonTab.OVERSIKT -> {
                    refreshOverviewLists()
                    refreshDirectResumePreviewsAsync(uiState.selectedMac, force = true)
                }
                RoonTab.MUSIKK_TIDAL -> ensureMusicLoaded()
                RoonTab.NRK -> ensureNrkLoaded()
                RoonTab.STORYTEL -> {
                    if (uiState.storytelSubTab == StorytelSubTab.SHELF) {
                        ensureStorytelLoaded(force = false)
                    } else {
                        ensureStorytelExploreLoaded()
                    }
                }
                RoonTab.PODKASTER -> ensurePocketLoaded(force = false)
            }
        }
    }

    fun selectZone(mac: String) {
        val changed = !mac.equals(uiState.selectedMac, ignoreCase = true)
        prefs.edit().putString("selected_mac", mac).apply()
        val recent = recordRecentZone(mac)
        val phoneMac = phoneVirtualMacProvider()
        updateOnMain { cur ->
            cur.copy(
                selectedMac = mac,
                recentZoneMacs = recent,
                players = sortPlayersByRecency(cur.players, mac, recent, phoneMac),
                showZoneSheet = false,
                undoPosSec = null
            )
        }
        if (!lastTunnelConnected) return
        ioExecutor.execute {
            refreshBoardAndStatus(mac)
            if (changed) {
                onSelectedZoneSwitched(mac)
            }
        }
    }

    private fun onSelectedZoneSwitched(newMac: String) {
        if (!newMac.equals(pocketLoadedForMac, ignoreCase = true)) {
            updateOnMain {
                it.copy(
                    selectedPocketSub = null,
                    pocketSubEpisodes = emptyList(),
                    pocketSubscriptions = emptyList(),
                    extraPodcasts = ExtraPodcasts(),
                    pocketEpisodes = emptyList(),
                    activePocketAccountId = "",
                    isPocketAccountBoardLocked = false,
                    needsPocketAccountSelection = false,
                    pocketRightsAllowed = false,
                    pocketSearchActive = false,
                    pocketSearchQuery = "",
                    pocketSearchResults = null,
                    isPocketSearchLoading = false,
                    pocketDiscoverIndex = null,
                    isPocketDiscoverLoading = false,
                    pocketDiscoverListSourceId = null,
                    pocketDiscoverListTitle = "",
                    pocketDiscoverListPage = null,
                    isPocketDiscoverListLoading = false,
                    isPocketDiscoverListLoadingMore = false,
                    pocketPodcastDetail = null,
                    pocketPodcastQuery = "",
                    pocketPodcastSort = PocketSortOrder.NEWEST,
                    isPocketPodcastLoading = false,
                    isPocketPodcastLoadingMore = false,
                    pocketHasPlus = false,
                    pocketFolders = emptyList(),
                    pocketRootPodcasts = emptyList(),
                    pocketActiveFolder = null,
                    pocketFolderLoading = false,
                    pocketFolderError = null,
                    pocketPlaylists = emptyList(),
                    pocketPlaylistsLoading = false,
                    pocketPlaylistsError = null,
                    pocketActivePlaylist = null,
                    pocketPlaylistLoading = false,
                    pocketPlaylistError = null,
                    pocketListHasMore = false,
                    pocketListLoadingMore = false
                )
            }
        }
        if (!newMac.equals(storytelLoadedForMac, ignoreCase = true)) {
            updateOnMain { it.copy(storytelBooks = emptyList()) }
        }
        lastResumePreviewMac = ""
        lastResumePreviewAtMs = 0L
        storytelPreviewResolvedMac = ""
        pocketPreviewResolvedMac = ""
        updateOnMain {
            it.copy(
                storytelResumePreview = null,
                pocketResumePreview = null
            )
        }
        refreshDirectResumePreviewsAsync(newMac, force = true)
        when (uiState.activeTab) {
            RoonTab.PODKASTER -> ensurePocketLoaded(force = true, targetMac = newMac)
            RoonTab.STORYTEL -> {
                if (uiState.storytelSubTab == StorytelSubTab.SHELF) {
                    ensureStorytelLoaded(force = true, targetMac = newMac)
                }
            }
            else -> Unit
        }
    }

    fun setNowPlayingOpen(open: Boolean) {
        updateOnMain {
            it.copy(
                showNowPlaying = open,
                showTrackInfoSheet = if (!open) false else it.showTrackInfoSheet
            )
        }
    }

    fun setTrackInfoOpen(open: Boolean) {
        updateOnMain { it.copy(showTrackInfoSheet = open) }
    }

    fun setZoneSheetOpen(open: Boolean) {
        updateOnMain { it.copy(showZoneSheet = open) }
        if (open && lastTunnelConnected) {
            submitIo { refreshPlayers() }
        }
    }

    fun refreshPlayersNow() {
        if (!lastTunnelConnected) return
        submitIo { refreshPlayers() }
    }

    fun onPhonePlayerConnected(mac: String, selectIfRequested: Boolean) {
        if (!lastTunnelConnected || mac.isBlank()) return
        submitIo {
            var players = runCatching { rpc.fetchPlayers() }.getOrElse { emptyList() }
            if (players.none { it.id == mac && it.connected }) {
                runCatching { Thread.sleep(500L) }
                players = runCatching { rpc.fetchPlayers() }.getOrElse { players }
            }
            val phoneMac = phoneVirtualMacProvider()
            if (selectIfRequested) {
                prefs.edit().putString("selected_mac", mac).apply()
                val recent = recordRecentZone(mac)
                updateOnMain { cur ->
                    val list = if (players.isNotEmpty()) players else cur.players
                    cur.copy(
                        players = sortPlayersByRecency(list, mac, recent, phoneMac),
                        selectedMac = mac,
                        recentZoneMacs = recent,
                        showZoneSheet = false,
                        undoPosSec = null
                    )
                }
                refreshBoardAndStatus(mac)
                onSelectedZoneSwitched(mac)
            } else if (players.isNotEmpty()) {
                updateOnMain { cur ->
                    cur.copy(
                        players = sortPlayersByRecency(players, cur.selectedMac, cur.recentZoneMacs, phoneMac)
                    )
                }
            }
        }
    }

    fun onPhonePlayerDisabled(phoneMac: String) {
        if (phoneMac.isBlank()) return
        ioExecutor.execute {
            val players = runCatching { rpc.fetchPlayers() }.getOrElse { uiState.players }
            val stillSelectedPhone = uiState.selectedMac.equals(phoneMac, ignoreCase = true)
            if (!stillSelectedPhone) {
                updateOnMain { cur ->
                    cur.copy(players = sortPlayersByRecency(players, cur.selectedMac, cur.recentZoneMacs, phoneMac))
                }
                return@execute
            }
            val fallback = pickFallbackRemoteZone(players, phoneMac, uiState.recentZoneMacs)
            if (fallback != null) {
                prefs.edit().putString("selected_mac", fallback.id).apply()
                val recent = recordRecentZone(fallback.id)
                updateOnMain { cur ->
                    cur.copy(
                        selectedMac = fallback.id,
                        recentZoneMacs = recent,
                        players = sortPlayersByRecency(players, fallback.id, recent, phoneMac),
                        showZoneSheet = false,
                        undoPosSec = null,
                        toastMessage = appContext.getString(R.string.ctrl_toast_phone_disabled_controlling, fallback.name)
                    )
                }
                refreshBoardAndStatus(fallback.id)
                onSelectedZoneSwitched(fallback.id)
            } else {
                updateOnMain { cur ->
                    cur.copy(players = sortPlayersByRecency(players, cur.selectedMac, cur.recentZoneMacs, phoneMac))
                }
            }
        }
    }

    fun setSignalPathOpen(open: Boolean) {
        updateOnMain { it.copy(showSignalPathSheet = open) }
    }

    fun setChaptersOpen(open: Boolean) {
        updateOnMain { it.copy(showChaptersSheet = open) }
    }

    fun setQueueSheetOpen(open: Boolean) {
        updateOnMain { it.copy(showQueueSheet = open) }
    }

    fun consumeToast() {
        updateOnMain { it.copy(toastMessage = null) }
    }

    // ---------- Flishåndtering (flytt & arkiver på mobil) ----------

    fun openTileManager(tile: BoardTile) {
        updateOnMain { it.copy(managingTileKey = tile.stableKey()) }
    }

    fun closeTileManager() {
        updateOnMain { it.copy(managingTileKey = null) }
    }

    fun setArchivedTilesSheetOpen(open: Boolean) {
        updateOnMain { it.copy(showArchivedTilesSheet = open) }
    }

    fun moveTile(tileKey: String, mode: TileMoveMode) {
        val currentTiles = uiState.tiles
        val currentOrder = currentTiles.map { it.stableKey() }.toMutableList()
        val idx = currentOrder.indexOf(tileKey)
        if (idx < 0) return
        val visibleIndices = currentTiles.indices.filter { !isOverviewRedundantTile(currentTiles[it]) }
        val posInVisible = visibleIndices.indexOf(idx)
        val targetIdx = if (posInVisible >= 0 && visibleIndices.isNotEmpty()) {
            when (mode) {
                TileMoveMode.FIRST -> visibleIndices.first()
                TileMoveMode.EARLIER -> visibleIndices[(posInVisible - 1).coerceAtLeast(0)]
                TileMoveMode.LATER -> visibleIndices[(posInVisible + 1).coerceAtMost(visibleIndices.lastIndex)]
                TileMoveMode.LAST -> visibleIndices.last()
            }
        } else {
            when (mode) {
                TileMoveMode.FIRST -> 0
                TileMoveMode.EARLIER -> (idx - 1).coerceAtLeast(0)
                TileMoveMode.LATER -> (idx + 1).coerceAtMost(currentOrder.lastIndex)
                TileMoveMode.LAST -> currentOrder.lastIndex
            }
        }
        if (targetIdx == idx) return
        val item = currentOrder.removeAt(idx)
        currentOrder.add(targetIdx, item)
        saveStringListPref(PREF_TILE_ORDER, currentOrder)
        val (visible, archived) = applyMobileTilePrefs(rawBoardTiles)
        updateOnMain { it.copy(tiles = visible, archivedTiles = archived) }
    }

    fun archiveTile(tileKey: String) {
        val archived = loadStringListPref(PREF_TILE_ARCHIVED).toMutableList()
        if (tileKey !in archived) archived.add(tileKey)
        saveStringListPref(PREF_TILE_ARCHIVED, archived)
        val (visible, archList) = applyMobileTilePrefs(rawBoardTiles)
        updateOnMain {
            it.copy(
                tiles = visible,
                archivedTiles = archList,
                managingTileKey = null,
                toastMessage = appContext.getString(R.string.ctrl_toast_tile_archived)
            )
        }
    }

    fun restoreArchivedTile(tileKey: String) {
        val archived = loadStringListPref(PREF_TILE_ARCHIVED).filterNot { it == tileKey }
        saveStringListPref(PREF_TILE_ARCHIVED, archived)
        val (visible, archList) = applyMobileTilePrefs(rawBoardTiles)
        updateOnMain {
            it.copy(
                tiles = visible,
                archivedTiles = archList,
                showArchivedTilesSheet = archList.isNotEmpty()
            )
        }
    }

    fun restoreAllArchivedTiles() {
        saveStringListPref(PREF_TILE_ARCHIVED, emptyList())
        val (visible, archList) = applyMobileTilePrefs(rawBoardTiles)
        updateOnMain {
            it.copy(
                tiles = visible,
                archivedTiles = archList,
                showArchivedTilesSheet = false,
                toastMessage = appContext.getString(R.string.ctrl_toast_all_tiles_restored)
            )
        }
    }

    private fun loadStringListPref(key: String): List<String> {
        val raw = prefs.getString(key, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        val out = mutableListOf<String>()
        for (i in 0 until arr.length()) {
            val s = arr.optString(i, "").trim()
            if (s.isNotEmpty() && s !in out) out.add(s)
        }
        return out
    }

    private fun saveStringListPref(key: String, values: List<String>) {
        val arr = JSONArray()
        values.forEach { arr.put(it) }
        prefs.edit().putString(key, arr.toString()).apply()
    }

    private fun recordRecentZone(mac: String): List<String> {
        val clean = mac.trim()
        val current = loadStringListPref(PREF_RECENT_ZONES)
        if (clean.isEmpty()) return current
        val updated = (listOf(clean) + current.filterNot { it == clean }).take(12)
        saveStringListPref(PREF_RECENT_ZONES, updated)
        return updated
    }

    private fun applyMobileTilePrefs(raw: List<BoardTile>): Pair<List<BoardTile>, List<BoardTile>> {
        if (raw.isEmpty()) return emptyList<BoardTile>() to emptyList()
        val deduped = LinkedHashMap<String, BoardTile>()
        for (tile in raw) {
            val k = tile.stableKey()
            if (!deduped.containsKey(k)) {
                deduped[k] = tile
            }
        }
        val archivedKeys = loadStringListPref(PREF_TILE_ARCHIVED).toSet()
        val orderKeys = loadStringListPref(PREF_TILE_ORDER)
        val orderPos = orderKeys.withIndex().associate { it.value to it.index }

        val visible = mutableListOf<BoardTile>()
        val archived = mutableListOf<BoardTile>()
        for ((k, tile) in deduped) {
            if (k in archivedKeys) archived.add(tile) else visible.add(tile)
        }
        val sortedVisible = if (orderPos.isEmpty()) {
            visible
        } else {
            visible.withIndex()
                .sortedWith(compareBy({ orderPos[it.value.stableKey()] ?: (orderPos.size + it.index) }, { it.index }))
                .map { it.value }
        }
        return sortedVisible to archived
    }

    // ---------- Musikk (TIDAL / Bibliotek / Spotify) ----------

    fun selectMusicApp(cmd: String) {
        updateOnMain {
            it.copy(
                activeMusicAppCmd = cmd,
                musicBreadcrumbs = emptyList(),
                musicSearchQuery = "",
                selectedAlbum = null,
                selectedAlbumTracks = emptyList(),
                selectedArtist = null,
                isArtistLoading = false,
                isMusicLoading = true
            )
        }
        if (!lastTunnelConnected) return
        if (cmd == LIBRARY_APP_CMD) {
            if (uiState.libraryViewMode == LibraryViewMode.ARTISTS) {
                ioExecutor.execute { loadLibraryArtists(search = null, scope = uiState.libraryScope) }
            } else {
                ioExecutor.execute { loadLibraryAlbums(search = null, sort = uiState.librarySort, scope = uiState.libraryScope) }
            }
        } else if (cmd == LISTEN_LATER_APP_CMD) {
            ioExecutor.execute { loadListenLater(refresh = false) }
        } else {
            ioExecutor.execute { loadMusicBrowser(cmd, null, null) }
        }
    }

    fun openMusicFolder(item: BrowserItem) {
        val cmd = uiState.activeMusicAppCmd.ifBlank { return }
        if (cmd == LIBRARY_APP_CMD) return
        val crumbs = uiState.musicBreadcrumbs + MusicBreadcrumb(item.id, item.name, item.isAudio)
        updateOnMain { it.copy(musicBreadcrumbs = crumbs, isMusicLoading = true) }
        ioExecutor.execute { loadMusicBrowser(cmd, item.id, null) }
    }

    fun openLibraryAlbum(album: AlbumSummary) {
        updateOnMain {
            it.copy(
                selectedAlbum = album,
                selectedAlbumTracks = emptyList(),
                isAlbumTracksLoading = true
            )
        }
        if (!lastTunnelConnected) return
        ioExecutor.execute {
            val tracks = runCatching { rpc.fetchAlbumTracks(album.id) }.getOrElse { emptyList() }
            if (tracks.isEmpty()) {
                updateOnMain { cur ->
                    cur.copy(
                        recentAlbums = cur.recentAlbums.filterNot { it.id == album.id },
                        libraryAlbums = cur.libraryAlbums.filterNot { it.id == album.id },
                        selectedAlbum = null,
                        selectedAlbumTracks = emptyList(),
                        isAlbumTracksLoading = false,
                        toastMessage = appContext.getString(R.string.ctrl_toast_empty_or_blocked_album_hidden)
                    )
                }
            } else {
                updateOnMain { it.copy(selectedAlbumTracks = tracks, isAlbumTracksLoading = false) }
            }
        }
    }

    fun playArtistTrack(track: AlbumTrack) {
        val mac = uiState.selectedMac.ifBlank { return }
        if (track.id.isBlank()) return
        ioExecutor.execute {
            runAction(appContext.getString(R.string.ctrl_toast_playing_quoted, track.title)) {
                ensurePhonePlayerReadyIfSelected(mac)
                rpc.playLibraryTrackId(mac, track.id)
                updateOnMain { it.copy(undoPosSec = null) }
                refreshBoardAndStatus(mac)
            }
        }
    }

    fun openTidalSearchFor(query: String) {
        val clean = query.trim()
        val tidalCmd = uiState.musicApps
            .firstOrNull { it.cmd.contains("tidal", ignoreCase = true) || it.name.contains("tidal", ignoreCase = true) }
            ?.cmd ?: "tidal"
        updateOnMain {
            it.copy(
                activeTab = RoonTab.MUSIKK_TIDAL,
                activeMusicAppCmd = tidalCmd,
                musicSearchQuery = clean,
                musicBreadcrumbs = emptyList(),
                selectedAlbum = null,
                selectedArtist = null,
                isMusicLoading = true,
                showNowPlaying = false,
                showTrackInfoSheet = false
            )
        }
        if (!lastTunnelConnected) return
        ioExecutor.execute { loadMusicBrowser(tidalCmd, null, clean.ifBlank { null }) }
    }

    fun openNowPlayingArtist() {
        val np = uiState.nowPlaying
        val artistQuery = np.artist.ifBlank { np.subtitle }.trim()
        updateOnMain { it.copy(showNowPlaying = false, showTrackInfoSheet = false) }
        if (artistQuery.isBlank() && np.artistId.isBlank()) return

        when (np.source) {
            "storytel" -> {
                if (!uiState.hasStorytel) return
                updateOnMain { it.copy(activeTab = RoonTab.STORYTEL) }
                searchStorytelExplore(artistQuery)
            }
            "pocket" -> {
                updateOnMain { it.copy(activeTab = RoonTab.PODKASTER) }
                if (!lastTunnelConnected) return
                ioExecutor.execute {
                    ensurePocketLoaded(force = false)
                    val matched = uiState.pocketSubscriptions.firstOrNull {
                        it.title.equals(artistQuery, ignoreCase = true) ||
                            it.title.contains(artistQuery, ignoreCase = true)
                    }
                    if (matched != null) {
                        openPocketSubscription(matched)
                    }
                }
            }
            "nrk_prog", "nrk_live" -> {
                val query = np.channel.takeIf { np.source == "nrk_prog" && it.isNotBlank() }
                updateOnMain { it.copy(activeTab = RoonTab.NRK) }
                if (query != null) {
                    openNrkSeries(query, artistQuery)
                } else {
                    searchNrk(artistQuery)
                }
            }
            else -> {
                updateOnMain {
                    it.copy(
                        activeTab = RoonTab.MUSIKK_TIDAL,
                        activeMusicAppCmd = LIBRARY_APP_CMD,
                        selectedAlbum = null,
                        selectedArtist = ArtistDetail(name = artistQuery, artistId = np.artistId),
                        isArtistLoading = true
                    )
                }
                if (!lastTunnelConnected) return
                ioExecutor.execute {
                    val detail = rpc.fetchArtistDetail(np.artistId, artistQuery, scope = LibrarySourceScope.ALL)
                    if (detail.albums.isEmpty() && detail.tracks.isEmpty()) {
                        val service = uiState.preferredStreamingService
                        if (!isStreamingServiceMissing(service)) {
                            openArtistInPreferredStreamingService(artistQuery)
                            return@execute
                        }
                        showStreamingServiceMissing(service)
                    }
                    updateOnMain { it.copy(selectedArtist = detail, isArtistLoading = false) }
                }
            }
        }
    }

    private fun findStreamingApp(service: PreferredStreamingService): LyrionAppEntry? =
        uiState.musicApps.firstOrNull { app ->
            app.cmd.equals(service.lyrionCmd, ignoreCase = true) ||
                service.appCmdHints.any { hint -> app.cmd.equals(hint, ignoreCase = true) }
        }

    /** True when the app list is loaded and the service is not in it. */
    private fun isStreamingServiceMissing(service: PreferredStreamingService): Boolean =
        uiState.musicApps.isNotEmpty() && findStreamingApp(service) == null

    private fun showStreamingServiceMissing(service: PreferredStreamingService) {
        updateOnMain {
            it.copy(
                toastMessage = appContext.getString(R.string.ctrl_b9_toast_service_missing, service.displayName)
            )
        }
    }

    private fun streamingServiceForNowPlaying(np: NowPlayingState): PreferredStreamingService {
        val urlLow = np.trackUrl.lowercase()
        val badgeLow = np.badge.lowercase()
        return when {
            urlLow.contains("youtube") || urlLow.contains("ytmusic") || badgeLow.contains("youtube") ->
                PreferredStreamingService.YOUTUBE_MUSIC
            urlLow.contains("spotify") || urlLow.contains("spotty") || badgeLow.contains("spotify") ->
                PreferredStreamingService.SPOTIFY
            urlLow.contains("tidal") || badgeLow.contains("tidal") ->
                PreferredStreamingService.TIDAL
            else -> uiState.preferredStreamingService
        }
    }

    private fun openStreamingSearchForNowPlaying(np: NowPlayingState, query: String) {
        val clean = query.trim()
        if (clean.isEmpty()) return
        val service = streamingServiceForNowPlaying(np)
        if (isStreamingServiceMissing(service)) {
            showStreamingServiceMissing(service)
            return
        }
        val cmd = findStreamingApp(service)?.cmd ?: service.lyrionCmd
        updateOnMain {
            it.copy(
                activeTab = RoonTab.MUSIKK_TIDAL,
                activeMusicAppCmd = cmd,
                musicSearchQuery = clean,
                musicBreadcrumbs = emptyList(),
                selectedAlbum = null,
                selectedArtist = null,
                isMusicLoading = true,
                showNowPlaying = false,
                showTrackInfoSheet = false
            )
        }
        if (!lastTunnelConnected) {
            updateOnMain { it.copy(isMusicLoading = false) }
            return
        }
        ioExecutor.execute { loadMusicBrowser(cmd, null, clean) }
    }

    fun openNowPlayingAlbum() {
        val np = uiState.nowPlaying
        updateOnMain { it.copy(showNowPlaying = false, showTrackInfoSheet = false) }
        if (np.chapters.isNotEmpty() && LyrionFormatters.isSpokenWordSource(np.source)) {
            updateOnMain { it.copy(showNowPlaying = true, showChaptersSheet = true) }
            return
        }
        when (np.source) {
            "storytel" -> selectTab(RoonTab.STORYTEL)
            "pocket" -> openNowPlayingArtist()
            "podcast" -> openCurrentPodcastOrChannelPage()
            "nrk_prog" -> {
                val q = np.channel.ifBlank { np.artist.ifBlank { np.title } }
                updateOnMain { it.copy(activeTab = RoonTab.NRK) }
                if (np.channel.isNotBlank()) openNrkSeries(np.channel, np.artist) else searchNrk(q)
            }
            "nrk_live" -> selectTab(RoonTab.NRK)
            else -> {
                val albumTitle = np.album.trim()
                if (np.albumId.isBlank() && albumTitle.isBlank()) {
                    val fallbackQuery = listOf(np.artist, np.title)
                        .filter { it.isNotBlank() && !NowPlayingState.isIdleTitle(it) }
                        .joinToString(" ")
                        .trim()
                    if (fallbackQuery.isNotEmpty()) {
                        openStreamingSearchForNowPlaying(np, fallbackQuery)
                    }
                    return
                }
                if (!lastTunnelConnected) return
                updateOnMain {
                    it.copy(
                        activeTab = RoonTab.MUSIKK_TIDAL,
                        activeMusicAppCmd = LIBRARY_APP_CMD,
                        selectedArtist = null,
                        isMusicLoading = true
                    )
                }
                ioExecutor.execute {
                    val found = rpc.findLibraryAlbum(np.albumId, albumTitle, np.artist)
                    if (found != null) {
                        updateOnMain { it.copy(isMusicLoading = false) }
                        openLibraryAlbum(found)
                    } else {
                        val q = listOf(np.artist, albumTitle).filter { it.isNotBlank() }.joinToString(" ")
                        openStreamingSearchForNowPlaying(np, q.ifBlank { np.title })
                    }
                }
            }
        }
    }

    fun playLibraryAlbumTrack(album: AlbumSummary, trackIndexZeroBased: Int) {
        val mac = uiState.selectedMac.ifBlank { return }
        ioExecutor.execute {
            runAction(appContext.getString(R.string.ctrl_toast_playing_quoted, album.title)) {
                ensurePhonePlayerReadyIfSelected(mac)
                rpc.playTrackInAlbum(mac, album.id, trackIndexZeroBased)
                updateOnMain { it.copy(undoPosSec = null) }
                refreshBoardAndStatus(mac)
            }
        }
    }

    fun hasMusicBack(): Boolean {
        return uiState.selectedAlbum != null ||
            uiState.selectedArtist != null ||
            uiState.musicBreadcrumbs.isNotEmpty() ||
            uiState.musicSearchQuery.isNotEmpty()
    }

    fun navigateMusicBack(): Boolean {
        if (uiState.selectedAlbum != null) {
            updateOnMain { it.copy(selectedAlbum = null, selectedAlbumTracks = emptyList()) }
            return true
        }
        if (uiState.selectedArtist != null) {
            updateOnMain { it.copy(selectedArtist = null, isArtistLoading = false) }
            return true
        }
        val crumbs = uiState.musicBreadcrumbs
        if (crumbs.isNotEmpty()) {
            val newCrumbs = crumbs.dropLast(1)
            val cmd = uiState.activeMusicAppCmd.ifBlank { return false }
            updateOnMain { it.copy(musicBreadcrumbs = newCrumbs, isMusicLoading = true) }
            val fallbackSearch = if (newCrumbs.isEmpty()) uiState.musicSearchQuery.ifBlank { null } else null
            ioExecutor.execute { loadMusicBrowser(cmd, newCrumbs.lastOrNull()?.itemId, fallbackSearch) }
            return true
        }
        if (uiState.musicSearchQuery.isNotEmpty()) {
            searchMusic("")
            return true
        }
        return false
    }

    fun searchMusic(query: String) {
        val cmd = uiState.activeMusicAppCmd.ifBlank { return }
        val clean = query.trim()
        updateOnMain {
            it.copy(
                musicSearchQuery = clean,
                isMusicLoading = true,
                musicBreadcrumbs = emptyList(),
                selectedAlbum = null,
                selectedArtist = null
            )
        }
        if (cmd == LIBRARY_APP_CMD) {
            if (uiState.libraryViewMode == LibraryViewMode.ARTISTS) {
                updateOnMain { it.copy(libraryAlbums = emptyList(), isMusicLoading = false, isLibraryArtistsLoading = true) }
                ioExecutor.execute { loadLibraryArtists(clean.ifBlank { null }, uiState.libraryScope) }
            } else {
                updateOnMain { it.copy(libraryArtists = emptyList()) }
                ioExecutor.execute { loadLibraryAlbums(clean.ifBlank { null }, uiState.librarySort, uiState.libraryScope) }
            }
        } else if (cmd == LISTEN_LATER_APP_CMD) {
            updateOnMain { it.copy(isMusicLoading = false) }
        } else {
            ioExecutor.execute { loadMusicBrowser(cmd, null, clean.ifBlank { null }) }
        }
    }

    fun playMusicItem(item: BrowserItem) {
        val mac = uiState.selectedMac.ifBlank { return }
        val cmd = uiState.activeMusicAppCmd.ifBlank { return }
        ioExecutor.execute {
            runAction(appContext.getString(R.string.ctrl_toast_starting, item.name)) {
                ensurePhonePlayerReadyIfSelected(mac)
                rpc.playXmlItem(mac, cmd, item.id)
                updateOnMain { it.copy(undoPosSec = null) }
                refreshBoardAndStatus(mac)
            }
        }
    }

    fun playCurrentMusicFolder() {
        val mac = uiState.selectedMac.ifBlank { return }
        val cmd = uiState.activeMusicAppCmd.ifBlank { return }
        val parent = uiState.musicBreadcrumbs.lastOrNull() ?: return
        val itemId = parent.itemId ?: return
        ioExecutor.execute {
            runAction(appContext.getString(R.string.ctrl_toast_playing_quoted, parent.title)) {
                ensurePhonePlayerReadyIfSelected(mac)
                rpc.playXmlItem(mac, cmd, itemId)
                updateOnMain { it.copy(undoPosSec = null) }
                refreshBoardAndStatus(mac)
            }
        }
    }

    // ---------- NRK Radio ----------

    fun switchNrkSubTab(subTab: NrkSubTab) {
        updateOnMain {
            it.copy(
                nrkSubTab = subTab,
                nrkSeriesDetail = null,
                nrkSearchHits = null
            )
        }
        if (!lastTunnelConnected) return
        ioExecutor.execute { ensureNrkLoaded() }
    }

    fun openNrkCategoryPage(page: NrkCategoryPage) {
        updateOnMain {
            it.copy(
                nrkSubTab = NrkSubTab.EXPLORE,
                nrkOpenPageId = page.id,
                nrkOpenPageTitle = page.title,
                nrkPageItems = emptyList(),
                nrkSeriesDetail = null,
                isNrkLoading = true
            )
        }
        ioExecutor.execute {
            val items = runCatching { rpc.fetchNrkPageItems(page.id) }.getOrElse { emptyList() }
            updateOnMain { it.copy(nrkPageItems = items, isNrkLoading = false) }
        }
    }

    fun openNrkSeries(ref: String, fallbackTitle: String = "") {
        updateOnMain { it.copy(isNrkLoading = true) }
        ioExecutor.execute {
            val detail = runCatching { rpc.fetchNrkSeries(ref) }.getOrNull()
            updateOnMain { cur ->
                cur.copy(
                    nrkSeriesDetail = detail ?: NrkSeriesDetail(
                        id = ref,
                        title = fallbackTitle.ifBlank { ref },
                        episodes = emptyList()
                    ),
                    isNrkLoading = false
                )
            }
        }
    }

    fun playNrkEpisode(ep: NrkEpisode) {
        val mac = uiState.selectedMac.ifBlank { return }
        ioExecutor.execute {
            runAction(appContext.getString(R.string.ctrl_toast_starting_quoted, ep.title)) {
                ensurePhonePlayerReadyIfSelected(mac)
                rpc.playNrkEpisode(mac, ep.podRef, ep.id, latest = false)
                updateOnMain { it.copy(undoPosSec = null, showNowPlaying = true) }
                refreshBoardAndStatus(mac)
            }
        }
    }

    fun playNrkSearchHit(hit: NrkSearchHit) {
        val mac = uiState.selectedMac.ifBlank { return }
        when (hit.kind) {
            "channel" -> {
                ioExecutor.execute {
                    runAction(appContext.getString(R.string.ctrl_toast_starting, hit.title)) {
                        ensurePhonePlayerReadyIfSelected(mac)
                        rpc.playNrkLive(mac, hit.id)
                        updateOnMain { it.copy(undoPosSec = null) }
                        refreshBoardAndStatus(mac)
                    }
                }
            }
            "episode" -> {
                ioExecutor.execute {
                    runAction(appContext.getString(R.string.ctrl_toast_starting_quoted, hit.title)) {
                        ensurePhonePlayerReadyIfSelected(mac)
                        rpc.playNrkEpisode(mac, "", hit.id, latest = false)
                        updateOnMain { it.copy(undoPosSec = null, showNowPlaying = true) }
                        refreshBoardAndStatus(mac)
                    }
                }
            }
            else -> {
                val ref = if (hit.kind == "series") "serie:${hit.id}" else hit.id
                openNrkSeries(ref, hit.title)
            }
        }
    }

    fun searchNrk(query: String) {
        val clean = query.trim()
        updateOnMain { it.copy(nrkSearchQuery = clean, nrkSeriesDetail = null) }
        if (clean.isEmpty()) {
            updateOnMain { it.copy(nrkSearchHits = null) }
            return
        }
        if (!lastTunnelConnected) return
        updateOnMain { it.copy(isNrkLoading = true) }
        ioExecutor.execute {
            val hits = runCatching { rpc.searchNrk(clean) }.getOrElse { emptyList() }
            updateOnMain { it.copy(nrkSearchHits = hits, isNrkLoading = false) }
        }
    }

    fun hasNrkBack(): Boolean {
        return uiState.nrkSeriesDetail != null || uiState.nrkSearchHits != null || uiState.nrkOpenPageId != null
    }

    fun navigateNrkBack(): Boolean {
        if (uiState.nrkSeriesDetail != null) {
            updateOnMain { it.copy(nrkSeriesDetail = null) }
            return true
        }
        if (uiState.nrkSearchHits != null) {
            updateOnMain { it.copy(nrkSearchHits = null, nrkSearchQuery = "") }
            return true
        }
        if (uiState.nrkOpenPageId != null) {
            updateOnMain { it.copy(nrkOpenPageId = null, nrkOpenPageTitle = "", nrkPageItems = emptyList()) }
            return true
        }
        return false
    }

    // ---------- Storytel ----------

    fun switchStorytelSubTab(subTab: StorytelSubTab) {
        updateOnMain { it.copy(storytelSubTab = subTab) }
        if (!lastTunnelConnected) return
        ioExecutor.execute {
            if (subTab == StorytelSubTab.SHELF) {
                ensureStorytelLoaded(force = false)
            } else {
                ensureStorytelExploreLoaded()
            }
        }
    }

    fun openStorytelFolder(item: BrowserItem) {
        val crumbs = uiState.storytelBreadcrumbs + MusicBreadcrumb(item.id, item.name, item.isAudio)
        updateOnMain { it.copy(storytelBreadcrumbs = crumbs, isStorytelExploreLoading = true) }
        ioExecutor.execute { loadStorytelExplore(item.id, null) }
    }

    fun searchStorytelExplore(query: String) {
        val clean = query.trim()
        updateOnMain {
            it.copy(
                storytelSearchQuery = clean,
                storytelSubTab = StorytelSubTab.EXPLORE,
                storytelBreadcrumbs = emptyList(),
                isStorytelExploreLoading = true
            )
        }
        ioExecutor.execute { loadStorytelExplore(null, clean.ifBlank { null }) }
    }

    fun playStorytelBrowserItem(item: BrowserItem) {
        val mac = uiState.selectedMac.ifBlank { return }
        ioExecutor.execute {
            runAction(appContext.getString(R.string.ctrl_toast_starting_quoted, item.name)) {
                ensurePhonePlayerReadyIfSelected(mac)
                rpc.playXmlItem(mac, "trmstorytel", item.id)
                updateOnMain { it.copy(undoPosSec = null, showNowPlaying = true) }
                refreshBoardAndStatus(mac)
            }
        }
    }

    fun hasStorytelBack(): Boolean {
        return uiState.storytelBreadcrumbs.isNotEmpty() ||
            uiState.storytelSearchQuery.isNotEmpty() ||
            uiState.storytelSubTab == StorytelSubTab.EXPLORE
    }

    fun navigateStorytelBack(): Boolean {
        val crumbs = uiState.storytelBreadcrumbs
        if (crumbs.isNotEmpty()) {
            val newCrumbs = crumbs.dropLast(1)
            updateOnMain { it.copy(storytelBreadcrumbs = newCrumbs, isStorytelExploreLoading = true) }
            val fallbackSearch = if (newCrumbs.isEmpty()) uiState.storytelSearchQuery.ifBlank { null } else null
            ioExecutor.execute { loadStorytelExplore(newCrumbs.lastOrNull()?.itemId, fallbackSearch) }
            return true
        }
        if (uiState.storytelSearchQuery.isNotEmpty()) {
            searchStorytelExplore("")
            return true
        }
        if (uiState.storytelSubTab == StorytelSubTab.EXPLORE) {
            switchStorytelSubTab(StorytelSubTab.SHELF)
            return true
        }
        return false
    }

    // ---------- Pocket Casts ----------

    private fun pocketErrorMessage(e: Throwable): String =
        e.message?.takeIf { it.isNotBlank() } ?: appContext.getString(R.string.ctrl_unknown_error)

    fun switchPocketTab(tab: String) {
        if (tab == "discover" && !uiState.canExplorePocketCasts) return
        if (tab in POCKET_LIBRARY_TABS && !uiState.canUsePocketLibrary) return
        updateOnMain {
            it.copy(
                pocketTab = tab,
                pocketEpisodes = if (tab == it.pocketTab) it.pocketEpisodes else emptyList(),
                selectedPocketSub = null,
                pocketSubEpisodes = emptyList(),
                pocketPodcastDetail = null,
                pocketPodcastQuery = "",
                pocketPodcastSort = PocketSortOrder.NEWEST,
                pocketPodcastIncludeArchived = false,
                isPocketPodcastLoading = false,
                isPocketPodcastLoadingMore = false,
                pocketPodcastError = null,
                pocketDiscoverListSourceId = null,
                pocketDiscoverListTitle = "",
                pocketDiscoverListPage = null,
                isPocketDiscoverListLoading = false,
                isPocketDiscoverListLoadingMore = false,
                pocketDiscoverListError = null,
                pocketSearchActive = false,
                pocketSearchQuery = "",
                pocketSearchResults = null,
                isPocketSearchLoading = false,
                pocketSearchError = null,
                pocketActiveFolder = null,
                pocketFolderLoading = false,
                pocketFolderError = null,
                pocketActivePlaylist = null,
                pocketPlaylistLoading = false,
                pocketPlaylistError = null,
                pocketPlaylistsError = null,
                pocketListHasMore = false,
                pocketListLoadingMore = false,
                pocketError = null,
                pocketDiscoverError = if (tab == "discover") null else it.pocketDiscoverError,
                isPocketLoading = tab != "discover" && tab != "playlists",
                isPocketDiscoverLoading = tab == "discover" && it.pocketDiscoverIndex == null,
                pocketPlaylistsLoading = tab == "playlists"
            )
        }
        if (!lastTunnelConnected) return
        ioExecutor.execute {
            if (tab == "discover") {
                loadPocketDiscoverInternal(region = null, saveRegion = false)
            } else {
                ensurePocketLoaded(force = true)
            }
        }
    }

    fun reloadPocketNow() {
        if (!lastTunnelConnected) return
        if (uiState.pocketTab == "discover") {
            updateOnMain { it.copy(isPocketDiscoverLoading = true, pocketDiscoverError = null) }
            ioExecutor.execute { loadPocketDiscoverInternal(region = uiState.pocketDiscoverIndex?.region?.ifBlank { null }, saveRegion = false) }
            return
        }
        if (uiState.pocketTab == "playlists") {
            updateOnMain { it.copy(pocketPlaylistsLoading = true, pocketPlaylistsError = null) }
            ioExecutor.execute { ensurePocketLoaded(force = true) }
            return
        }
        updateOnMain { it.copy(isPocketLoading = true, pocketError = null) }
        ioExecutor.execute { ensurePocketLoaded(force = true) }
    }

    fun loadMorePocketTabEpisodes() {
        val st = uiState
        val tab = st.pocketTab
        if (tab !in POCKET_EPISODE_TABS) return
        if (!lastTunnelConnected || !st.pocketListHasMore || st.isPocketLoading || st.pocketListLoadingMore) return
        val mac = st.selectedMac.ifBlank { return }
        val nextOffset = st.pocketEpisodes.size
        updateOnMain { it.copy(pocketListLoadingMore = true, pocketError = null) }
        ioExecutor.execute {
            try {
                val page = rpc.fetchPocketListPage(mac = mac, tab = tab, offset = nextOffset, limit = 80)
                updateOnMain { cur ->
                    if (cur.pocketTab != tab) {
                        return@updateOnMain cur.copy(pocketListLoadingMore = false)
                    }
                    val seen = cur.pocketEpisodes.mapTo(HashSet()) { it.uuid.ifBlank { "${it.title}:${it.published}" } }
                    val appended = page.items.filter { seen.add(it.uuid.ifBlank { "${it.title}:${it.published}" }) }
                    cur.copy(
                        pocketEpisodes = cur.pocketEpisodes + appended,
                        pocketListHasMore = page.hasMore && appended.isNotEmpty(),
                        pocketListLoadingMore = false,
                        pocketError = null
                    )
                }
            } catch (e: Throwable) {
                val errMsg = pocketErrorMessage(e)
                updateOnMain { cur ->
                    if (cur.pocketTab != tab) {
                        return@updateOnMain cur.copy(pocketListLoadingMore = false)
                    }
                    cur.copy(
                        pocketListLoadingMore = false,
                        pocketError = errMsg
                    )
                }
            }
        }
    }

    fun searchPocketCasts(query: String, type: String = uiState.pocketSearchFilter) {
        if (!uiState.canExplorePocketCasts) return
        val clean = query.trim()
        val cleanType = type.trim().lowercase().ifBlank { "all" }
        if (clean.isEmpty()) {
            clearPocketSearch()
            return
        }
        val mac = uiState.selectedMac.ifBlank { return }
        updateOnMain {
            it.copy(
                pocketSearchActive = true,
                pocketSearchQuery = clean,
                pocketSearchFilter = cleanType,
                isPocketSearchLoading = true,
                pocketSearchError = null
            )
        }
        if (!lastTunnelConnected) return
        ioExecutor.execute {
            try {
                val res = rpc.searchPocketCasts(mac = mac, query = clean, type = cleanType, offset = 0, limit = 40)
                updateOnMain { cur ->
                    if (cur.pocketSearchQuery != clean || cur.pocketSearchFilter != cleanType) {
                        return@updateOnMain cur
                    }
                    cur.copy(
                        pocketSearchResults = res,
                        isPocketSearchLoading = false,
                        pocketSearchError = null
                    )
                }
            } catch (e: Throwable) {
                val errMsg = pocketErrorMessage(e)
                updateOnMain { cur ->
                    if (cur.pocketSearchQuery != clean || cur.pocketSearchFilter != cleanType) {
                        return@updateOnMain cur
                    }
                    cur.copy(
                        pocketSearchResults = null,
                        isPocketSearchLoading = false,
                        pocketSearchError = errMsg
                    )
                }
            }
        }
    }

    fun setPocketSearchFilter(type: String) {
        val cleanType = type.trim().lowercase().ifBlank { "all" }
        updateOnMain { it.copy(pocketSearchFilter = cleanType) }
        if (uiState.pocketSearchQuery.isNotBlank()) {
            searchPocketCasts(uiState.pocketSearchQuery, cleanType)
        }
    }

    fun clearPocketSearch() {
        updateOnMain {
            it.copy(
                pocketSearchActive = false,
                pocketSearchQuery = "",
                pocketSearchResults = null,
                isPocketSearchLoading = false,
                pocketSearchError = null
            )
        }
    }

    fun selectPocketDiscoverRegion(regionCode: String) {
        val clean = regionCode.trim().lowercase()
        if (clean.isEmpty() || !uiState.canExplorePocketCasts) return
        updateOnMain {
            it.copy(
                pocketDiscoverListSourceId = null,
                pocketDiscoverListTitle = "",
                pocketDiscoverListPage = null,
                pocketDiscoverListError = null,
                pocketDiscoverError = null,
                isPocketDiscoverLoading = true
            )
        }
        if (!lastTunnelConnected) return
        ioExecutor.execute {
            loadPocketDiscoverInternal(region = clean, saveRegion = true)
        }
    }

    fun openPocketDiscoverList(sourceId: String, title: String) {
        val cleanId = sourceId.trim()
        if (cleanId.isEmpty() || !uiState.canExplorePocketCasts) return
        val mac = uiState.selectedMac.ifBlank { return }
        val region = uiState.pocketDiscoverIndex?.region?.ifBlank { null }
        updateOnMain {
            it.copy(
                pocketDiscoverListSourceId = cleanId,
                pocketDiscoverListTitle = title,
                pocketDiscoverListPage = null,
                isPocketDiscoverListLoading = true,
                isPocketDiscoverListLoadingMore = false,
                pocketDiscoverListError = null
            )
        }
        if (!lastTunnelConnected) return
        ioExecutor.execute {
            try {
                val page = rpc.fetchPocketDiscoverList(mac = mac, sourceId = cleanId, region = region, offset = 0, limit = 40)
                updateOnMain { cur ->
                    if (cur.pocketDiscoverListSourceId != cleanId) return@updateOnMain cur
                    cur.copy(
                        pocketDiscoverListPage = page,
                        isPocketDiscoverListLoading = false,
                        pocketDiscoverListError = null
                    )
                }
            } catch (e: Throwable) {
                val errMsg = pocketErrorMessage(e)
                updateOnMain { cur ->
                    if (cur.pocketDiscoverListSourceId != cleanId) return@updateOnMain cur
                    cur.copy(
                        pocketDiscoverListPage = null,
                        isPocketDiscoverListLoading = false,
                        pocketDiscoverListError = errMsg
                    )
                }
            }
        }
    }

    fun loadMorePocketDiscoverList() {
        val st = uiState
        val sourceId = st.pocketDiscoverListSourceId ?: return
        val page = st.pocketDiscoverListPage ?: return
        if (!lastTunnelConnected || !page.hasMore || st.isPocketDiscoverListLoading || st.isPocketDiscoverListLoadingMore) return
        val mac = st.selectedMac.ifBlank { return }
        val region = st.pocketDiscoverIndex?.region?.ifBlank { null }
        val nextOffset = page.items.size
        updateOnMain { it.copy(isPocketDiscoverListLoadingMore = true, pocketDiscoverListError = null) }
        ioExecutor.execute {
            try {
                val nextPage = rpc.fetchPocketDiscoverList(mac = mac, sourceId = sourceId, region = region, offset = nextOffset, limit = 40)
                updateOnMain { cur ->
                    if (cur.pocketDiscoverListSourceId != sourceId) {
                        return@updateOnMain cur.copy(isPocketDiscoverListLoadingMore = false)
                    }
                    val curPage = cur.pocketDiscoverListPage
                        ?: return@updateOnMain cur.copy(isPocketDiscoverListLoadingMore = false)
                    val seen = curPage.items.mapTo(HashSet()) { "${it.itemType}:${it.uuid}:${it.title}" }
                    val appended = nextPage.items.filter { seen.add("${it.itemType}:${it.uuid}:${it.title}") }
                    cur.copy(
                        pocketDiscoverListPage = curPage.copy(
                            items = curPage.items + appended,
                            total = nextPage.total.coerceAtLeast(curPage.items.size + appended.size),
                            offset = nextPage.offset,
                            hasMore = nextPage.hasMore && appended.isNotEmpty()
                        ),
                        isPocketDiscoverListLoadingMore = false,
                        pocketDiscoverListError = null
                    )
                }
            } catch (e: Throwable) {
                val errMsg = pocketErrorMessage(e)
                updateOnMain { cur ->
                    if (cur.pocketDiscoverListSourceId != sourceId) {
                        return@updateOnMain cur.copy(isPocketDiscoverListLoadingMore = false)
                    }
                    cur.copy(
                        isPocketDiscoverListLoadingMore = false,
                        pocketDiscoverListError = errMsg
                    )
                }
            }
        }
    }

    fun playPocketDiscoverEpisode(item: PocketDiscoverItem) {
        val ep = PocketEpisode(
            uuid = item.uuid,
            podcastUuid = item.podcastUuid,
            title = item.title,
            podcastTitle = item.podcastTitle.ifBlank { item.author },
            url = item.url,
            posSec = 0,
            durationSec = item.durationSec,
            imagePath = item.imagePath.ifBlank { null },
            published = item.published
        )
        playPocketEpisode(ep)
    }

    fun openPocketSubscription(sub: PocketSubscription) {
        if (ExtraPodcasts.isExtra(sub.uuid)) return openExtraPodcast(sub)
        openPocketPodcast(
            uuid = sub.uuid,
            title = sub.title,
            author = sub.author,
            imagePath = sub.imagePath.orEmpty(),
            subscribedHint = true
        )
    }

    fun openPocketPodcast(
        uuid: String,
        title: String,
        author: String = "",
        imagePath: String = "",
        subscribedHint: Boolean = false
    ) {
        val cleanUuid = uuid.trim()
        if (cleanUuid.isEmpty()) return
        val mac = uiState.selectedMac.ifBlank { return }
        val placeholder = PocketPodcastDetail(
            uuid = cleanUuid,
            title = title,
            author = author,
            description = "",
            category = "",
            episodeFrequency = "",
            imagePath = imagePath,
            subscribed = subscribedHint,
            defaultSort = PocketSortOrder.NEWEST,
            totalEpisodes = 0,
            unfilteredTotal = 0,
            offset = 0,
            limit = 50,
            sort = PocketSortOrder.NEWEST,
            hasMore = false,
            episodes = emptyList()
        )
        updateOnMain {
            it.copy(
                selectedPocketSub = PocketSubscription(
                    uuid = cleanUuid,
                    title = title,
                    author = author,
                    imagePath = imagePath.ifBlank { null }
                ),
                pocketSubEpisodes = emptyList(),
                pocketPodcastDetail = placeholder,
                pocketPodcastQuery = "",
                pocketPodcastSort = PocketSortOrder.NEWEST,
                pocketPodcastIncludeArchived = false,
                isPocketPodcastLoading = true,
                isPocketPodcastLoadingMore = false,
                pocketPodcastError = null,
                isPocketLoading = false,
                selectedPocketEpisode = null,
                pocketEpisodeDetails = null,
                pocketEpisodeDetailError = null,
                isPocketEpisodeDetailLoading = false
            )
        }
        if (!lastTunnelConnected) return
        ioExecutor.execute {
            try {
                val detail = rpc.fetchPocketPodcastDetail(
                    mac = mac,
                    podcastUuid = cleanUuid,
                    fallbackPodcastTitle = title,
                    offset = 0,
                    limit = 50,
                    sort = PocketSortOrder.NEWEST,
                    query = "",
                    includeArchived = false
                )
                updateOnMain { cur ->
                    if (cur.pocketPodcastDetail?.uuid != cleanUuid) return@updateOnMain cur
                    cur.copy(
                        pocketPodcastDetail = detail,
                        pocketPodcastSort = detail.sort,
                        pocketSubEpisodes = detail.episodes,
                        isPocketPodcastLoading = false,
                        pocketPodcastError = null
                    )
                }
            } catch (e: Throwable) {
                val errMsg = pocketErrorMessage(e)
                updateOnMain { cur ->
                    if (cur.pocketPodcastDetail?.uuid != cleanUuid) return@updateOnMain cur
                    cur.copy(
                        isPocketPodcastLoading = false,
                        pocketPodcastError = errMsg
                    )
                }
            }
        }
    }

    fun setPocketPodcastSort(sort: PocketSortOrder) {
        val detail = uiState.pocketPodcastDetail ?: return
        if (uiState.pocketPodcastSort == sort && !uiState.isPocketPodcastLoading) return
        reloadPocketPodcastDetail(
            uuid = detail.uuid,
            fallbackTitle = detail.title,
            sort = sort,
            query = uiState.pocketPodcastQuery,
            includeArchived = uiState.pocketPodcastIncludeArchived
        )
    }

    fun searchPocketPodcastEpisodes(query: String) {
        val detail = uiState.pocketPodcastDetail ?: return
        if (!uiState.canExplorePocketCasts && query.isNotBlank()) return
        val clean = query.trim()
        reloadPocketPodcastDetail(
            uuid = detail.uuid,
            fallbackTitle = detail.title,
            sort = uiState.pocketPodcastSort,
            query = clean,
            includeArchived = uiState.pocketPodcastIncludeArchived
        )
    }

    fun togglePocketPodcastIncludeArchived() {
        if (!uiState.canManagePocketEpisodes) return
        val detail = uiState.pocketPodcastDetail ?: return
        val next = !uiState.pocketPodcastIncludeArchived
        reloadPocketPodcastDetail(
            uuid = detail.uuid,
            fallbackTitle = detail.title,
            sort = uiState.pocketPodcastSort,
            query = uiState.pocketPodcastQuery,
            includeArchived = next
        )
    }

    fun retryPocketPodcastDetail() {
        val detail = uiState.pocketPodcastDetail ?: return
        reloadPocketPodcastDetail(
            uuid = detail.uuid,
            fallbackTitle = detail.title,
            sort = uiState.pocketPodcastSort,
            query = uiState.pocketPodcastQuery,
            includeArchived = uiState.pocketPodcastIncludeArchived
        )
    }

    private fun reloadPocketPodcastDetail(
        uuid: String,
        fallbackTitle: String,
        sort: PocketSortOrder,
        query: String,
        includeArchived: Boolean = uiState.pocketPodcastIncludeArchived
    ) {
        val mac = uiState.selectedMac.ifBlank { return }
        updateOnMain {
            it.copy(
                pocketPodcastSort = sort,
                pocketPodcastQuery = query,
                pocketPodcastIncludeArchived = includeArchived,
                isPocketPodcastLoading = true,
                isPocketPodcastLoadingMore = false,
                pocketPodcastError = null
            )
        }
        if (!lastTunnelConnected) return
        ioExecutor.execute {
            try {
                val detail = rpc.fetchPocketPodcastDetail(
                    mac = mac,
                    podcastUuid = uuid,
                    fallbackPodcastTitle = fallbackTitle,
                    offset = 0,
                    limit = 50,
                    sort = sort,
                    query = query,
                    includeArchived = includeArchived
                )
                updateOnMain { cur ->
                    if (cur.pocketPodcastDetail?.uuid != uuid ||
                        cur.pocketPodcastSort != sort ||
                        cur.pocketPodcastQuery != query ||
                        cur.pocketPodcastIncludeArchived != includeArchived
                    ) {
                        return@updateOnMain cur
                    }
                    cur.copy(
                        pocketPodcastDetail = detail,
                        pocketSubEpisodes = detail.episodes,
                        isPocketPodcastLoading = false,
                        pocketPodcastError = null
                    )
                }
            } catch (e: Throwable) {
                val errMsg = pocketErrorMessage(e)
                updateOnMain { cur ->
                    if (cur.pocketPodcastDetail?.uuid != uuid ||
                        cur.pocketPodcastSort != sort ||
                        cur.pocketPodcastQuery != query ||
                        cur.pocketPodcastIncludeArchived != includeArchived
                    ) {
                        return@updateOnMain cur
                    }
                    cur.copy(
                        isPocketPodcastLoading = false,
                        pocketPodcastError = errMsg
                    )
                }
            }
        }
    }

    fun loadMorePocketPodcastEpisodes() {
        val st = uiState
        val detail = st.pocketPodcastDetail ?: return
        if (!lastTunnelConnected || !detail.hasMore || st.isPocketPodcastLoading || st.isPocketPodcastLoadingMore) return
        if (ExtraPodcasts.isExtra(detail.uuid)) return loadMoreExtraEpisodes(detail)
        val mac = st.selectedMac.ifBlank { return }
        val sort = st.pocketPodcastSort
        val query = st.pocketPodcastQuery
        val includeArchived = st.pocketPodcastIncludeArchived
        val nextOffset = detail.episodes.size
        updateOnMain { it.copy(isPocketPodcastLoadingMore = true, pocketPodcastError = null) }
        ioExecutor.execute {
            try {
                val next = rpc.fetchPocketPodcastDetail(
                    mac = mac,
                    podcastUuid = detail.uuid,
                    fallbackPodcastTitle = detail.title,
                    offset = nextOffset,
                    limit = 50,
                    sort = sort,
                    query = query,
                    includeArchived = includeArchived
                )
                updateOnMain { cur ->
                    val curDetail = cur.pocketPodcastDetail
                    if (curDetail == null ||
                        curDetail.uuid != detail.uuid ||
                        cur.pocketPodcastSort != sort ||
                        cur.pocketPodcastQuery != query ||
                        cur.pocketPodcastIncludeArchived != includeArchived
                    ) {
                        return@updateOnMain cur.copy(isPocketPodcastLoadingMore = false)
                    }
                    val seen = curDetail.episodes.mapTo(HashSet()) { it.uuid.ifBlank { "${it.title}:${it.published}" } }
                    val appended = next.episodes.filter { seen.add(it.uuid.ifBlank { "${it.title}:${it.published}" }) }
                    val merged = curDetail.episodes + appended
                    cur.copy(
                        pocketPodcastDetail = curDetail.copy(
                            episodes = merged,
                            totalEpisodes = next.totalEpisodes.coerceAtLeast(merged.size),
                            unfilteredTotal = next.unfilteredTotal.coerceAtLeast(merged.size),
                            offset = next.offset,
                            hasMore = next.hasMore && appended.isNotEmpty()
                        ),
                        pocketSubEpisodes = merged,
                        isPocketPodcastLoadingMore = false,
                        pocketPodcastError = null
                    )
                }
            } catch (e: Throwable) {
                val errMsg = pocketErrorMessage(e)
                updateOnMain { cur ->
                    if (cur.pocketPodcastDetail?.uuid != detail.uuid) {
                        return@updateOnMain cur.copy(isPocketPodcastLoadingMore = false)
                    }
                    cur.copy(
                        isPocketPodcastLoadingMore = false,
                        pocketPodcastError = errMsg
                    )
                }
            }
        }
    }

    fun setPocketSubscription(podcastUuid: String, podcastTitle: String, subscribe: Boolean) {
        if (!uiState.canExplorePocketCasts || uiState.isPocketSubscriptionUpdating) return
        val mac = uiState.selectedMac.ifBlank { return }
        val cleanUuid = podcastUuid.trim()
        if (cleanUuid.isEmpty()) return
        val prevSubscribed = uiState.pocketPodcastDetail?.takeIf { it.uuid == cleanUuid }?.subscribed ?: !subscribe

        fun applySubscribedState(cur: RoonUiState, value: Boolean, updating: Boolean): RoonUiState {
            val nextDetail = cur.pocketPodcastDetail?.let { d ->
                if (d.uuid == cleanUuid) d.copy(subscribed = value) else d
            }
            val nextSearch = cur.pocketSearchResults?.let { s ->
                s.copy(podcasts = s.podcasts.map { p -> if (p.uuid == cleanUuid) p.copy(subscribed = value) else p })
            }
            val nextDiscoverList = cur.pocketDiscoverListPage?.let { dl ->
                dl.copy(items = dl.items.map { item ->
                    if (item.itemType != "episode" && item.uuid == cleanUuid) item.copy(subscribed = value) else item
                })
            }
            return cur.copy(
                pocketPodcastDetail = nextDetail,
                pocketSearchResults = nextSearch,
                pocketDiscoverListPage = nextDiscoverList,
                isPocketSubscriptionUpdating = updating
            )
        }

        updateOnMain { cur -> applySubscribedState(cur, subscribe, updating = true) }
        if (!lastTunnelConnected) {
            updateOnMain { cur -> applySubscribedState(cur, prevSubscribed, updating = false) }
            return
        }
        ioExecutor.execute {
            try {
                val ok = rpc.setPocketSubscription(mac, cleanUuid, subscribe)
                if (ok) {
                    val toast = if (subscribe) {
                        appContext.getString(R.string.ctrl_toast_subscribed, podcastTitle)
                    } else {
                        appContext.getString(R.string.ctrl_toast_unsubscribed, podcastTitle)
                    }
                    val refreshedSubs = runCatching { rpc.fetchPocketSubscriptions(mac) }.getOrNull()
                    updateOnMain { cur ->
                        applySubscribedState(cur, subscribe, updating = false).copy(
                            pocketSubscriptions = refreshedSubs ?: cur.pocketSubscriptions,
                            toastMessage = toast
                        )
                    }
                } else {
                    updateOnMain { cur ->
                        applySubscribedState(cur, prevSubscribed, updating = false).copy(
                            toastMessage = appContext.getString(R.string.ctrl_toast_subscription_failed)
                        )
                    }
                }
            } catch (e: Throwable) {
                val errMsg = e.message?.takeIf { it.isNotBlank() }
                    ?: appContext.getString(R.string.ctrl_toast_subscription_failed)
                updateOnMain { cur ->
                    applySubscribedState(cur, prevSubscribed, updating = false).copy(
                        toastMessage = errMsg
                    )
                }
            }
        }
    }

    fun openPocketEpisodeDetail(ep: PocketEpisode) {
        if (!uiState.canManagePocketEpisodes) {
            playPocketEpisode(ep)
            return
        }
        val mac = uiState.selectedMac.ifBlank { return }
        updateOnMain {
            it.copy(
                selectedPocketEpisode = ep,
                pocketEpisodeDetails = null,
                isPocketEpisodeDetailLoading = true,
                pocketEpisodeDetailError = null
            )
        }
        if (!lastTunnelConnected) {
            updateOnMain { it.copy(isPocketEpisodeDetailLoading = false) }
            return
        }
        ioExecutor.execute {
            try {
                val details = rpc.fetchPocketEpisodeDetails(
                    mac = mac,
                    podcastUuid = ep.podcastUuid,
                    episodeUuid = ep.uuid
                )
                updateOnMain { cur ->
                    if (cur.selectedPocketEpisode?.uuid != ep.uuid) return@updateOnMain cur
                    fun mergeDetails(item: PocketEpisode): PocketEpisode =
                        if (item.uuid == ep.uuid) {
                            item.copy(
                                podcastUuid = details.podcastUuid.ifBlank { item.podcastUuid },
                                title = details.title.ifBlank { item.title },
                                podcastTitle = details.podcastTitle.ifBlank { item.podcastTitle },
                                published = details.published.ifBlank { item.published },
                                durationSec = details.durationSec?.takeIf { it > 0 } ?: item.durationSec,
                                posSec = details.posSec?.takeIf { it >= 0 } ?: item.posSec,
                                status = details.status?.takeIf { it > 0 } ?: item.status,
                                starred = details.starred ?: item.starred,
                                archived = details.archived ?: item.archived,
                                imagePath = details.imagePath.ifBlank { item.imagePath.orEmpty() }.ifBlank { null }
                            )
                        } else {
                            item
                        }

                    val updatedEp = mergeDetails(cur.selectedPocketEpisode ?: ep)
                    val nextPodcastDetail = cur.pocketPodcastDetail?.let { d ->
                        d.copy(episodes = d.episodes.map(::mergeDetails))
                    }
                    val nextActivePlaylist = cur.pocketActivePlaylist?.let { pl ->
                        pl.copy(episodes = pl.episodes.map(::mergeDetails))
                    }
                    val nextSearch = cur.pocketSearchResults?.let { s ->
                        s.copy(episodes = s.episodes.map(::mergeDetails))
                    }
                    cur.copy(
                        selectedPocketEpisode = updatedEp,
                        pocketEpisodeDetails = details,
                        pocketEpisodes = cur.pocketEpisodes.map(::mergeDetails),
                        pocketSubEpisodes = nextPodcastDetail?.episodes ?: cur.pocketSubEpisodes.map(::mergeDetails),
                        pocketPodcastDetail = nextPodcastDetail,
                        pocketActivePlaylist = nextActivePlaylist,
                        pocketSearchResults = nextSearch,
                        isPocketEpisodeDetailLoading = false,
                        pocketEpisodeDetailError = null
                    )
                }
            } catch (e: Throwable) {
                val errMsg = pocketErrorMessage(e)
                updateOnMain { cur ->
                    if (cur.selectedPocketEpisode?.uuid != ep.uuid) return@updateOnMain cur
                    cur.copy(
                        isPocketEpisodeDetailLoading = false,
                        pocketEpisodeDetailError = errMsg
                    )
                }
            }
        }
    }

    fun retryPocketEpisodeDetail() {
        val ep = uiState.selectedPocketEpisode ?: return
        openPocketEpisodeDetail(ep)
    }

    fun closePocketEpisodeDetail() {
        updateOnMain {
            it.copy(
                selectedPocketEpisode = null,
                pocketEpisodeDetails = null,
                isPocketEpisodeDetailLoading = false,
                pocketEpisodeDetailError = null
            )
        }
    }

    fun playPocketEpisodeAt(ep: PocketEpisode, posSec: Int) {
        val np = uiState.nowPlaying
        val isSamePlaying = np.source == "pocket" &&
            np.mode != "stop" &&
            (np.title == ep.title || (ep.url.isNotBlank() && np.trackUrl == ep.url))
        if (isSamePlaying) {
            seekTo(posSec)
            updateOnMain { it.copy(showNowPlaying = true) }
        } else {
            val safePos = posSec.coerceAtLeast(0)
            playPocketEpisode(ep.copy(posSec = safePos), startPosSec = safePos)
        }
    }

    fun mutatePocketUpNext(
        op: PocketUpNextOp,
        ep: PocketEpisode? = null,
        dir: String? = null,
        confirm: Boolean = false
    ) {
        if (!uiState.canManagePocketEpisodes || uiState.isPocketActionBusy) return
        val mac = uiState.selectedMac.ifBlank { return }
        if (!lastTunnelConnected) return
        updateOnMain { it.copy(isPocketActionBusy = true) }
        ioExecutor.execute {
            try {
                rpc.mutatePocketUpNext(
                    mac = mac,
                    op = op,
                    ep = ep,
                    dir = dir,
                    confirm = confirm
                )
                val toast = when (op) {
                    PocketUpNextOp.PLAY_NEXT -> appContext.getString(R.string.ctrl_toast_pocket_play_next)
                    PocketUpNextOp.PLAY_LAST -> appContext.getString(R.string.ctrl_toast_pocket_play_last)
                    PocketUpNextOp.REMOVE -> appContext.getString(R.string.ctrl_toast_pocket_removed_queue)
                    PocketUpNextOp.CLEAR -> appContext.getString(R.string.ctrl_toast_pocket_cleared_queue)
                    else -> null
                }
                val refreshedUpNext = if (uiState.pocketTab == "up_next") {
                    runCatching { rpc.fetchPocketListPage(mac, "up_next", offset = 0, limit = 80) }.getOrNull()
                } else {
                    null
                }
                val resetQueuedFinished = (op == PocketUpNextOp.PLAY_NEXT || op == PocketUpNextOp.PLAY_LAST) &&
                    ep != null &&
                    (ep.status == 3 || ep.archived)
                // Only a finished episode starts over; one in progress keeps its position when it leaves the archive.
                fun patchResetUnplayed(item: PocketEpisode): PocketEpisode =
                    patchQueuedPocketEpisode(op, ep, item)
                updateOnMain { cur ->
                    val baseTabEps = if (cur.pocketTab == "up_next" && refreshedUpNext != null) {
                        refreshedUpNext.items
                    } else if (cur.pocketTab == "up_next" && op == PocketUpNextOp.CLEAR) {
                        cur.pocketEpisodes.take(1)
                    } else {
                        cur.pocketEpisodes
                    }
                    val nextTabEps = if (resetQueuedFinished) baseTabEps.map(::patchResetUnplayed) else baseTabEps
                    val nextPodcastDetail = if (resetQueuedFinished) {
                        cur.pocketPodcastDetail?.let { d -> d.copy(episodes = d.episodes.map(::patchResetUnplayed)) }
                    } else {
                        cur.pocketPodcastDetail
                    }
                    val nextActivePlaylist = if (resetQueuedFinished) {
                        cur.pocketActivePlaylist?.let { pl -> pl.copy(episodes = pl.episodes.map(::patchResetUnplayed)) }
                    } else {
                        cur.pocketActivePlaylist
                    }
                    val nextSearch = if (resetQueuedFinished) {
                        cur.pocketSearchResults?.let { s -> s.copy(episodes = s.episodes.map(::patchResetUnplayed)) }
                    } else {
                        cur.pocketSearchResults
                    }
                    val nextSelected = if (resetQueuedFinished) {
                        cur.selectedPocketEpisode?.let(::patchResetUnplayed)
                    } else {
                        cur.selectedPocketEpisode
                    }
                    val nextDetails = if (resetQueuedFinished && ep != null) {
                        cur.pocketEpisodeDetails?.let { d ->
                            patchQueuedPocketEpisodeDetails(op, ep, d)
                        }
                    } else {
                        cur.pocketEpisodeDetails
                    }
                    cur.copy(
                        selectedPocketEpisode = nextSelected,
                        pocketEpisodeDetails = nextDetails,
                        pocketEpisodes = nextTabEps,
                        pocketListHasMore = if (cur.pocketTab == "up_next" && refreshedUpNext != null) {
                            refreshedUpNext.hasMore
                        } else if (cur.pocketTab == "up_next" && op == PocketUpNextOp.CLEAR) {
                            false
                        } else {
                            cur.pocketListHasMore
                        },
                        pocketPodcastDetail = nextPodcastDetail,
                        pocketSubEpisodes = nextPodcastDetail?.episodes ?: if (resetQueuedFinished) {
                            cur.pocketSubEpisodes.map(::patchResetUnplayed)
                        } else {
                            cur.pocketSubEpisodes
                        },
                        pocketActivePlaylist = nextActivePlaylist,
                        pocketSearchResults = nextSearch,
                        isPocketActionBusy = false,
                        toastMessage = toast ?: cur.toastMessage
                    )
                }
            } catch (e: Throwable) {
                val errMsg = pocketErrorMessage(e)
                updateOnMain { cur ->
                    cur.copy(
                        isPocketActionBusy = false,
                        toastMessage = errMsg
                    )
                }
            }
        }
    }

    fun setPocketEpisodeState(
        ep: PocketEpisode,
        played: Boolean? = null,
        starred: Boolean? = null,
        archived: Boolean? = null
    ) {
        if (!uiState.canManagePocketEpisodes || uiState.isPocketActionBusy) return
        val mac = uiState.selectedMac.ifBlank { return }
        if (!lastTunnelConnected) return
        updateOnMain { it.copy(isPocketActionBusy = true) }
        ioExecutor.execute {
            try {
                val res = rpc.setPocketEpisodeState(
                    mac = mac,
                    podcastUuid = ep.podcastUuid,
                    episodeUuid = ep.uuid,
                    played = played,
                    starred = starred,
                    archived = archived,
                    durationSec = ep.durationSec
                )
                val toast = when {
                    played == true -> appContext.getString(R.string.ctrl_toast_pocket_marked_played)
                    played == false -> appContext.getString(R.string.ctrl_toast_pocket_marked_unplayed)
                    starred == true -> appContext.getString(R.string.ctrl_toast_pocket_starred)
                    starred == false -> appContext.getString(R.string.ctrl_toast_pocket_unstarred)
                    archived == true -> appContext.getString(R.string.ctrl_toast_pocket_archived)
                    archived == false -> appContext.getString(R.string.ctrl_toast_pocket_unarchived)
                    else -> null
                }
                fun patchEpisode(item: PocketEpisode): PocketEpisode =
                    if (item.uuid == ep.uuid) {
                        item.copy(
                            status = if (res.status > 0) res.status else item.status,
                            posSec = res.posSec,
                            starred = res.starred,
                            archived = res.archived
                        )
                    } else {
                        item
                    }

                if (ep.uuid.isNotBlank() && starred != null) {
                    lastPocketStarCheckedUuid = ep.uuid
                    lastPocketStarCheckedState = res.starred
                }

                updateOnMain { cur ->
                    val nextSelected = cur.selectedPocketEpisode?.let(::patchEpisode)
                    val nextDetails = cur.pocketEpisodeDetails?.let { d ->
                        if (d.uuid == ep.uuid) {
                            d.copy(
                                status = if (res.status > 0) res.status else d.status,
                                posSec = res.posSec,
                                starred = res.starred,
                                archived = res.archived
                            )
                        } else {
                            d
                        }
                    }
                    val nextPodcastDetail = cur.pocketPodcastDetail?.let { d ->
                        val patchedEps = d.episodes.map(::patchEpisode).let { list ->
                            if (!cur.pocketPodcastIncludeArchived && archived == true) {
                                list.filterNot { it.uuid == ep.uuid }
                            } else {
                                list
                            }
                        }
                        d.copy(episodes = patchedEps)
                    }
                    val nextTabEps = cur.pocketEpisodes.map(::patchEpisode).let { list ->
                        when {
                            (cur.pocketTab == "up_next" || cur.pocketTab == "in_progress") &&
                                (played == true || archived == true) ->
                                list.filterNot { it.uuid == ep.uuid }
                            cur.pocketTab == "starred" && starred == false ->
                                list.filterNot { it.uuid == ep.uuid }
                            else -> list
                        }
                    }
                    val nextActivePlaylist = cur.pocketActivePlaylist?.let { pl ->
                        pl.copy(episodes = pl.episodes.map(::patchEpisode))
                    }
                    val nextSearch = cur.pocketSearchResults?.let { s ->
                        s.copy(episodes = s.episodes.map(::patchEpisode))
                    }
                    val nextNowPlaying = if (
                        starred != null &&
                        cur.nowPlaying.source == "pocket" &&
                        cur.nowPlaying.pocketEpisodeUuid == ep.uuid
                    ) {
                        cur.nowPlaying.copy(isFavorite = res.starred)
                    } else {
                        cur.nowPlaying
                    }
                    cur.copy(
                        nowPlaying = nextNowPlaying,
                        selectedPocketEpisode = nextSelected,
                        pocketEpisodeDetails = nextDetails,
                        pocketPodcastDetail = nextPodcastDetail,
                        pocketSubEpisodes = nextPodcastDetail?.episodes ?: cur.pocketSubEpisodes.map(::patchEpisode),
                        pocketEpisodes = nextTabEps,
                        pocketActivePlaylist = nextActivePlaylist,
                        pocketSearchResults = nextSearch,
                        isPocketActionBusy = false,
                        toastMessage = toast ?: cur.toastMessage
                    )
                }
            } catch (e: Throwable) {
                val errMsg = pocketErrorMessage(e)
                updateOnMain { cur ->
                    cur.copy(
                        isPocketActionBusy = false,
                        toastMessage = errMsg
                    )
                }
            }
        }
    }

    private fun loadPocketDiscoverInternal(region: String?, saveRegion: Boolean) {
        val mac = uiState.selectedMac.ifBlank { return }
        updateOnMain { it.copy(pocketDiscoverError = null) }
        try {
            val index = rpc.fetchPocketDiscover(mac = mac, region = region, saveRegion = saveRegion)
            updateOnMain { cur ->
                cur.copy(
                    pocketDiscoverIndex = index,
                    isPocketDiscoverLoading = false,
                    pocketDiscoverError = null
                )
            }
        } catch (e: Throwable) {
            val errMsg = pocketErrorMessage(e)
            updateOnMain { cur ->
                cur.copy(
                    isPocketDiscoverLoading = false,
                    pocketDiscoverError = errMsg
                )
            }
        }
    }

    fun openPocketFolder(folder: PocketFolder) {
        if (!uiState.canUsePocketLibrary) return
        val mac = uiState.selectedMac.ifBlank { return }
        val cleanUuid = folder.uuid.trim()
        if (cleanUuid.isEmpty()) return
        updateOnMain {
            it.copy(
                pocketActiveFolder = PocketFolderDetail(
                    folderUuid = cleanUuid,
                    folderName = folder.name,
                    color = folder.color,
                    podcasts = emptyList(),
                    total = folder.podcastCount,
                    hasMore = false
                ),
                pocketFolderLoading = true,
                pocketFolderError = null
            )
        }
        if (!lastTunnelConnected) {
            updateOnMain { it.copy(pocketFolderLoading = false) }
            return
        }
        ioExecutor.execute {
            try {
                val detail = rpc.fetchPocketFolderPodcasts(mac = mac, folderUuid = cleanUuid, offset = 0, limit = 80)
                updateOnMain { cur ->
                    if (cur.pocketActiveFolder?.folderUuid != cleanUuid) return@updateOnMain cur
                    cur.copy(
                        pocketActiveFolder = detail,
                        pocketFolderLoading = false,
                        pocketFolderError = null
                    )
                }
            } catch (e: Throwable) {
                val errMsg = pocketErrorMessage(e)
                updateOnMain { cur ->
                    if (cur.pocketActiveFolder?.folderUuid != cleanUuid) return@updateOnMain cur
                    cur.copy(
                        pocketFolderLoading = false,
                        pocketFolderError = errMsg
                    )
                }
            }
        }
    }

    fun retryPocketActiveFolder() {
        val active = uiState.pocketActiveFolder ?: return
        openPocketFolder(
            PocketFolder(
                uuid = active.folderUuid,
                name = active.folderName,
                color = active.color,
                podcastCount = active.total
            )
        )
    }

    fun loadMorePocketFolderPodcasts() {
        val st = uiState
        val active = st.pocketActiveFolder ?: return
        if (!lastTunnelConnected || !active.hasMore || st.pocketFolderLoading) return
        val mac = st.selectedMac.ifBlank { return }
        val nextOffset = active.podcasts.size
        updateOnMain { it.copy(pocketFolderLoading = true, pocketFolderError = null) }
        ioExecutor.execute {
            try {
                val next = rpc.fetchPocketFolderPodcasts(
                    mac = mac,
                    folderUuid = active.folderUuid,
                    offset = nextOffset,
                    limit = 80
                )
                updateOnMain { cur ->
                    val curFolder = cur.pocketActiveFolder
                    if (curFolder == null || curFolder.folderUuid != active.folderUuid) {
                        return@updateOnMain cur.copy(pocketFolderLoading = false)
                    }
                    val seen = curFolder.podcasts.mapTo(HashSet()) { it.uuid }
                    val appended = next.podcasts.filter { seen.add(it.uuid) }
                    val merged = curFolder.podcasts + appended
                    cur.copy(
                        pocketActiveFolder = curFolder.copy(
                            folderName = next.folderName.ifBlank { curFolder.folderName },
                            color = next.color,
                            podcasts = merged,
                            total = next.total.coerceAtLeast(merged.size),
                            hasMore = next.hasMore && appended.isNotEmpty()
                        ),
                        pocketFolderLoading = false,
                        pocketFolderError = null
                    )
                }
            } catch (e: Throwable) {
                val errMsg = pocketErrorMessage(e)
                updateOnMain { cur ->
                    if (cur.pocketActiveFolder?.folderUuid != active.folderUuid) {
                        return@updateOnMain cur.copy(pocketFolderLoading = false)
                    }
                    cur.copy(
                        pocketFolderLoading = false,
                        pocketFolderError = errMsg
                    )
                }
            }
        }
    }

    fun createPocketFolder(name: String, color: Int = 0, podcastUuids: List<String> = emptyList()) {
        if (!uiState.canUsePocketLibrary || !uiState.pocketHasPlus || uiState.isPocketActionBusy) return
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return
        val mac = uiState.selectedMac.ifBlank { return }
        if (!lastTunnelConnected) return
        updateOnMain { it.copy(isPocketActionBusy = true) }
        ioExecutor.execute {
            try {
                rpc.createPocketFolder(mac = mac, name = cleanName, color = color, podcastUuids = podcastUuids)
                val overview = runCatching { rpc.fetchPocketFolders(mac) }.getOrNull()
                updateOnMain { cur ->
                    cur.copy(
                        pocketHasPlus = overview?.hasPlus ?: cur.pocketHasPlus,
                        pocketFolders = overview?.folders ?: cur.pocketFolders,
                        pocketRootPodcasts = overview?.rootPodcasts ?: cur.pocketRootPodcasts,
                        isPocketActionBusy = false
                    )
                }
            } catch (e: Throwable) {
                val errMsg = pocketErrorMessage(e)
                updateOnMain { cur ->
                    cur.copy(
                        isPocketActionBusy = false,
                        toastMessage = errMsg
                    )
                }
            }
        }
    }

    fun renamePocketFolder(folderUuid: String, name: String, color: Int? = null) {
        if (!uiState.canUsePocketLibrary || !uiState.pocketHasPlus || uiState.isPocketActionBusy) return
        val cleanUuid = folderUuid.trim()
        val cleanName = name.trim()
        if (cleanUuid.isEmpty() || cleanName.isEmpty()) return
        val mac = uiState.selectedMac.ifBlank { return }
        if (!lastTunnelConnected) return
        updateOnMain { it.copy(isPocketActionBusy = true) }
        ioExecutor.execute {
            try {
                rpc.renamePocketFolder(mac = mac, folderUuid = cleanUuid, name = cleanName, color = color)
                val overview = runCatching { rpc.fetchPocketFolders(mac) }.getOrNull()
                updateOnMain { cur ->
                    val nextActive = cur.pocketActiveFolder?.let { f ->
                        if (f.folderUuid == cleanUuid) {
                            f.copy(folderName = cleanName, color = color ?: f.color)
                        } else {
                            f
                        }
                    }
                    cur.copy(
                        pocketHasPlus = overview?.hasPlus ?: cur.pocketHasPlus,
                        pocketFolders = overview?.folders ?: cur.pocketFolders,
                        pocketRootPodcasts = overview?.rootPodcasts ?: cur.pocketRootPodcasts,
                        pocketActiveFolder = nextActive,
                        isPocketActionBusy = false
                    )
                }
            } catch (e: Throwable) {
                val errMsg = pocketErrorMessage(e)
                updateOnMain { cur ->
                    cur.copy(
                        isPocketActionBusy = false,
                        toastMessage = errMsg
                    )
                }
            }
        }
    }

    fun deletePocketFolder(folderUuid: String) {
        if (!uiState.canUsePocketLibrary || !uiState.pocketHasPlus || uiState.isPocketActionBusy) return
        val cleanUuid = folderUuid.trim()
        if (cleanUuid.isEmpty()) return
        val mac = uiState.selectedMac.ifBlank { return }
        if (!lastTunnelConnected) return
        updateOnMain { it.copy(isPocketActionBusy = true) }
        ioExecutor.execute {
            try {
                rpc.deletePocketFolder(mac = mac, folderUuid = cleanUuid)
                val overview = runCatching { rpc.fetchPocketFolders(mac) }.getOrNull()
                updateOnMain { cur ->
                    cur.copy(
                        pocketHasPlus = overview?.hasPlus ?: cur.pocketHasPlus,
                        pocketFolders = overview?.folders ?: cur.pocketFolders.filterNot { it.uuid == cleanUuid },
                        pocketRootPodcasts = overview?.rootPodcasts ?: cur.pocketRootPodcasts,
                        pocketActiveFolder = if (cur.pocketActiveFolder?.folderUuid == cleanUuid) null else cur.pocketActiveFolder,
                        isPocketActionBusy = false
                    )
                }
            } catch (e: Throwable) {
                val errMsg = pocketErrorMessage(e)
                updateOnMain { cur ->
                    cur.copy(
                        isPocketActionBusy = false,
                        toastMessage = errMsg
                    )
                }
            }
        }
    }

    fun movePocketPodcastsToFolder(podcastUuids: List<String>, folderUuid: String?) {
        if (!uiState.canUsePocketLibrary || !uiState.pocketHasPlus || uiState.isPocketActionBusy) return
        val cleanUuids = podcastUuids.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleanUuids.isEmpty()) return
        val mac = uiState.selectedMac.ifBlank { return }
        if (!lastTunnelConnected) return
        val activeFolderUuid = uiState.pocketActiveFolder?.folderUuid
        val activeLimit = maxOf(80, uiState.pocketActiveFolder?.podcasts?.size ?: 80)
        updateOnMain { it.copy(isPocketActionBusy = true) }
        ioExecutor.execute {
            try {
                rpc.movePocketPodcastsToFolder(mac = mac, podcastUuids = cleanUuids, folderUuid = folderUuid)
                val overview = runCatching { rpc.fetchPocketFolders(mac) }.getOrNull()
                val refreshedActive = activeFolderUuid?.let { fUuid ->
                    runCatching { rpc.fetchPocketFolderPodcasts(mac, fUuid, offset = 0, limit = activeLimit) }.getOrNull()
                }
                updateOnMain { cur ->
                    cur.copy(
                        pocketHasPlus = overview?.hasPlus ?: cur.pocketHasPlus,
                        pocketFolders = overview?.folders ?: cur.pocketFolders,
                        pocketRootPodcasts = overview?.rootPodcasts ?: cur.pocketRootPodcasts,
                        pocketActiveFolder = if (refreshedActive != null && cur.pocketActiveFolder?.folderUuid == activeFolderUuid) {
                            refreshedActive
                        } else {
                            cur.pocketActiveFolder
                        },
                        isPocketActionBusy = false
                    )
                }
            } catch (e: Throwable) {
                val errMsg = pocketErrorMessage(e)
                updateOnMain { cur ->
                    cur.copy(
                        isPocketActionBusy = false,
                        toastMessage = errMsg
                    )
                }
            }
        }
    }

    fun openPocketPlaylist(playlist: PocketPlaylistSummary) {
        if (!uiState.canUsePocketLibrary) return
        val mac = uiState.selectedMac.ifBlank { return }
        val cleanUuid = playlist.uuid.trim()
        if (cleanUuid.isEmpty()) return
        updateOnMain {
            it.copy(
                pocketActivePlaylist = PocketPlaylistDetail(
                    uuid = cleanUuid,
                    title = playlist.title,
                    manual = playlist.manual,
                    episodes = emptyList(),
                    total = 0,
                    hasMore = false,
                    downloadOnly = playlist.downloadOnly
                ),
                pocketPlaylistLoading = true,
                pocketPlaylistError = null
            )
        }
        if (!lastTunnelConnected) {
            updateOnMain { it.copy(pocketPlaylistLoading = false) }
            return
        }
        ioExecutor.execute {
            try {
                val detail = rpc.fetchPocketPlaylistEpisodes(mac = mac, playlistUuid = cleanUuid, offset = 0, limit = 40)
                updateOnMain { cur ->
                    if (cur.pocketActivePlaylist?.uuid != cleanUuid) return@updateOnMain cur
                    cur.copy(
                        pocketActivePlaylist = detail,
                        pocketPlaylistLoading = false,
                        pocketPlaylistError = null
                    )
                }
            } catch (e: Throwable) {
                val errMsg = pocketErrorMessage(e)
                updateOnMain { cur ->
                    if (cur.pocketActivePlaylist?.uuid != cleanUuid) return@updateOnMain cur
                    cur.copy(
                        pocketPlaylistLoading = false,
                        pocketPlaylistError = errMsg
                    )
                }
            }
        }
    }

    fun retryPocketActivePlaylist() {
        val active = uiState.pocketActivePlaylist ?: return
        openPocketPlaylist(
            PocketPlaylistSummary(
                uuid = active.uuid,
                title = active.title,
                manual = active.manual,
                downloadOnly = active.downloadOnly
            )
        )
    }

    fun loadMorePocketPlaylistEpisodes() {
        val st = uiState
        val active = st.pocketActivePlaylist ?: return
        if (!lastTunnelConnected || !active.hasMore || st.pocketPlaylistLoading) return
        val mac = st.selectedMac.ifBlank { return }
        val nextOffset = active.episodes.size
        updateOnMain { it.copy(pocketPlaylistLoading = true, pocketPlaylistError = null) }
        ioExecutor.execute {
            try {
                val next = rpc.fetchPocketPlaylistEpisodes(
                    mac = mac,
                    playlistUuid = active.uuid,
                    offset = nextOffset,
                    limit = 40
                )
                updateOnMain { cur ->
                    val curPl = cur.pocketActivePlaylist
                    if (curPl == null || curPl.uuid != active.uuid) {
                        return@updateOnMain cur.copy(pocketPlaylistLoading = false)
                    }
                    val seen = curPl.episodes.mapTo(HashSet()) { it.uuid.ifBlank { "${it.title}:${it.published}" } }
                    val appended = next.episodes.filter { seen.add(it.uuid.ifBlank { "${it.title}:${it.published}" }) }
                    val merged = curPl.episodes + appended
                    cur.copy(
                        pocketActivePlaylist = curPl.copy(
                            title = next.title.ifBlank { curPl.title },
                            manual = next.manual,
                            episodes = merged,
                            total = next.total.coerceAtLeast(merged.size),
                            hasMore = next.hasMore && appended.isNotEmpty(),
                            limited = next.limited,
                            scannedPodcasts = next.scannedPodcasts,
                            totalPodcasts = next.totalPodcasts,
                            downloadOnly = next.downloadOnly
                        ),
                        pocketPlaylistLoading = false,
                        pocketPlaylistError = null
                    )
                }
            } catch (e: Throwable) {
                val errMsg = pocketErrorMessage(e)
                updateOnMain { cur ->
                    if (cur.pocketActivePlaylist?.uuid != active.uuid) {
                        return@updateOnMain cur.copy(pocketPlaylistLoading = false)
                    }
                    cur.copy(
                        pocketPlaylistLoading = false,
                        pocketPlaylistError = errMsg
                    )
                }
            }
        }
    }

    fun hasPocketBack(): Boolean =
        uiState.pocketPodcastDetail != null ||
            uiState.selectedPocketSub != null ||
            uiState.pocketActiveFolder != null ||
            uiState.pocketActivePlaylist != null ||
            uiState.pocketDiscoverListSourceId != null ||
            uiState.pocketSearchActive ||
            uiState.pocketSearchResults != null ||
            uiState.pocketSearchQuery.isNotEmpty()

    fun navigatePocketBack(): Boolean {
        if (uiState.pocketPodcastDetail != null || uiState.selectedPocketSub != null) {
            updateOnMain {
                it.copy(
                    selectedPocketSub = null,
                    pocketSubEpisodes = emptyList(),
                    pocketPodcastDetail = null,
                    pocketPodcastQuery = "",
                    pocketPodcastSort = PocketSortOrder.NEWEST,
                    pocketPodcastIncludeArchived = false,
                    isPocketPodcastLoading = false,
                    isPocketPodcastLoadingMore = false,
                    pocketPodcastError = null
                )
            }
            return true
        }
        if (uiState.pocketActiveFolder != null) {
            updateOnMain {
                it.copy(
                    pocketActiveFolder = null,
                    pocketFolderLoading = false,
                    pocketFolderError = null
                )
            }
            return true
        }
        if (uiState.pocketActivePlaylist != null) {
            updateOnMain {
                it.copy(
                    pocketActivePlaylist = null,
                    pocketPlaylistLoading = false,
                    pocketPlaylistError = null
                )
            }
            return true
        }
        if (uiState.pocketDiscoverListSourceId != null) {
            updateOnMain {
                it.copy(
                    pocketDiscoverListSourceId = null,
                    pocketDiscoverListTitle = "",
                    pocketDiscoverListPage = null,
                    isPocketDiscoverListLoading = false,
                    isPocketDiscoverListLoadingMore = false,
                    pocketDiscoverListError = null
                )
            }
            return true
        }
        if (uiState.pocketSearchActive || uiState.pocketSearchResults != null || uiState.pocketSearchQuery.isNotEmpty()) {
            clearPocketSearch()
            return true
        }
        return false
    }

    fun markPocketDone() {
        val mac = uiState.selectedMac.ifBlank { return }
        ioExecutor.execute {
            runAction(appContext.getString(R.string.ctrl_toast_marking_episode_done)) {
                rpc.markPocketEpisodeDone(mac)
                updateOnMain { it.copy(showNowPlaying = false) }
                refreshStatusOnly(mac)
                ensurePocketLoaded(force = true)
                refreshDirectResumePreviewsAsync(mac, force = true)
            }
        }
    }

    // ---------- Avspilling & Transport ----------

    /** Continues the audiobook shown on the Storytel card. If it is already playing, Now Playing opens. */
    fun resumeStorytelDirect() {
        val state = uiState
        val sameZone = state.nowPlayingMac.isNotBlank() && state.nowPlayingMac.equals(state.selectedMac, ignoreCase = true)
        if (continueCurrentIfShown("storytel", sameZone)) return
        val shown = resolveEffectiveStorytelPreview(
            np = state.nowPlaying,
            isSameZone = sameZone,
            preview = state.storytelResumePreview,
            books = state.storytelBooks
        )
        startShownCard(shown?.title.orEmpty().ifBlank { "Storytel" }) { mac ->
            if (shown != null && shown.id.isNotBlank()) {
                rpc.playStorytelBook(mac, shown.id)
            } else {
                rpc.playTile(mac, BoardTile(name = "Storytel", kind = "resume_st", ref = "storytel"))
            }
        }
    }

    /** Continues the episode shown on the Pocket Casts card. If it is already playing, Now Playing opens. */
    fun resumePocketCastsDirect() {
        val state = uiState
        val sameZone = state.nowPlayingMac.isNotBlank() && state.nowPlayingMac.equals(state.selectedMac, ignoreCase = true)
        if (continueCurrentIfShown("pocket", sameZone)) return
        val shown = state.pocketResumePreview
        if (state.needsPocketAccountSelection || shown?.needsAccountSelection == true) {
            updateOnMain {
                it.copy(toastMessage = appContext.getString(R.string.rpc_error_choose_pocket_account))
            }
            selectTab(RoonTab.PODKASTER)
            return
        }
        startShownCard(shown?.title.orEmpty().ifBlank { "Pocket Casts" }) { mac ->
            val episode = shown?.episode
            if (episode != null) {
                rpc.playPocketEpisode(mac, episode)
            } else {
                // Without an account on the tile, the same account as for the preview is used.
                rpc.playTile(mac, BoardTile(name = "Pocket Casts", kind = "resume_pc", ref = "pocket"))
            }
        }
    }

    private fun continueCurrentIfShown(source: String, sameZone: Boolean): Boolean =
        when (resumeCardAction(uiState.nowPlaying, sameZone, source)) {
            ResumeCardAction.OPEN_NOW_PLAYING -> {
                setNowPlayingOpen(true)
                true
            }
            ResumeCardAction.RESUME_CURRENT -> {
                togglePlayPause()
                true
            }
            ResumeCardAction.START_SHOWN -> false
        }

    private fun startShownCard(title: String, play: (String) -> Unit) {
        val mac = uiState.selectedMac.ifBlank { return }
        ioExecutor.execute {
            runAction(appContext.getString(R.string.ctrl_toast_starting, title)) {
                ensurePhonePlayerReadyIfSelected(mac)
                play(mac)
                updateOnMain { it.copy(undoPosSec = null) }
                refreshBoardAndStatus(mac)
            }
        }
    }

    fun playTile(tile: BoardTile) {
        val mac = uiState.selectedMac.ifBlank { return }
        when (tile.kind) {
            "app" -> when (tile.ref.lowercase()) {
                "nrk" -> selectTab(RoonTab.NRK)
                "horespill" -> {
                    selectTab(RoonTab.NRK)
                    openNrkCategoryPage(
                        NrkCategoryPage(
                            id = "hoerespill",
                            title = appContext.getString(R.string.ctrl_nrk_audio_drama)
                        )
                    )
                }
                "storytel" -> selectTab(RoonTab.STORYTEL)
                "pocket" -> selectTab(RoonTab.PODKASTER)
                else -> Unit
            }
            "lms_app" -> {
                val cmd = when {
                    tile.ref.equals("tidal", true) -> "tidal"
                    tile.ref.equals("spotty", true) -> "spotty"
                    else -> tile.ref.lowercase()
                }
                updateOnMain { it.copy(activeTab = RoonTab.MUSIKK_TIDAL) }
                selectMusicApp(cmd)
            }
            "roon_listen_later" -> {
                updateOnMain { it.copy(activeTab = RoonTab.MUSIKK_TIDAL) }
                selectMusicApp(LISTEN_LATER_APP_CMD)
            }
            else -> ioExecutor.execute {
                runAction(appContext.getString(R.string.ctrl_toast_starting, tile.name)) {
                    ensurePhonePlayerReadyIfSelected(mac)
                    rpc.playTile(mac, tile)
                    updateOnMain { it.copy(undoPosSec = null) }
                    refreshBoardAndStatus(mac)
                }
            }
        }
    }

    fun transferPlaybackToZone(toMac: String) {
        val fromMac = uiState.selectedMac
        if (fromMac.isBlank() || toMac.isBlank() || fromMac == toMac || uiState.isTransferringZone) return
        val targetName = uiState.players.firstOrNull { it.id == toMac }?.name
            ?: appContext.getString(R.string.ctrl_new_zone_fallback)
        updateOnMain { it.copy(isTransferringZone = true) }
        ioExecutor.execute {
            try {
                rpc.transferPlayback(fromMac, toMac)
                prefs.edit().putString("selected_mac", toMac).apply()
                val recent = recordRecentZone(toMac)
                val phoneMac = phoneVirtualMacProvider()
                updateOnMain { cur ->
                    cur.copy(
                        selectedMac = toMac,
                        recentZoneMacs = recent,
                        players = sortPlayersByRecency(cur.players, toMac, recent, phoneMac),
                        showZoneSheet = false,
                        isTransferringZone = false,
                        undoPosSec = null,
                        toastMessage = appContext.getString(R.string.ctrl_toast_transferred_playback, targetName)
                    )
                }
                refreshBoardAndStatus(toMac)
                onSelectedZoneSwitched(toMac)
                refreshPlayers()
            } catch (e: Throwable) {
                updateOnMain {
                    it.copy(
                        isTransferringZone = false,
                        toastMessage = appContext.getString(
                            R.string.ctrl_toast_transfer_failed,
                            e.message ?: appContext.getString(R.string.ctrl_unknown_error)
                        )
                    )
                }
            }
        }
    }

    fun playStorytelBook(book: StorytelBook) {
        val mac = uiState.selectedMac.ifBlank { return }
        ioExecutor.execute {
            runAction(appContext.getString(R.string.ctrl_toast_starting_quoted, book.title)) {
                ensurePhonePlayerReadyIfSelected(mac)
                rpc.playStorytelBook(mac, book.id)
                updateOnMain { it.copy(undoPosSec = null, showNowPlaying = true) }
                refreshBoardAndStatus(mac)
            }
        }
    }

    fun playPocketEpisode(ep: PocketEpisode, startPosSec: Int? = null) {
        val mac = uiState.selectedMac.ifBlank { return }
        val cleanEpUuid = ep.uuid.trim()
        val cleanPodUuid = ep.podcastUuid.trim()
        if (ExtraPodcasts.isExtra(cleanPodUuid)) return playExtraEpisode(mac, ep, startPosSec)
        if (cleanEpUuid.isNotEmpty()) {
            if (cleanPodUuid.isNotEmpty()) {
                pocketPodcastUuidByEpisodeUuid[cleanEpUuid] = cleanPodUuid
            }
            lastPocketStarCheckedUuid = cleanEpUuid
            lastPocketStarCheckedState = ep.starred
        }
        ioExecutor.execute {
            runAction(appContext.getString(R.string.ctrl_toast_starting_quoted, ep.title)) {
                ensurePhonePlayerReadyIfSelected(mac)
                rpc.playPocketEpisode(mac, ep, startPosSec = startPosSec)
                updateOnMain { it.copy(undoPosSec = null, showNowPlaying = true) }
                refreshBoardAndStatus(mac)
            }
        }
    }

    fun playNrkChannel(ch: NrkChannel) {
        val mac = uiState.selectedMac.ifBlank { return }
        ioExecutor.execute {
            runAction(appContext.getString(R.string.ctrl_toast_starting, ch.name)) {
                ensurePhonePlayerReadyIfSelected(mac)
                rpc.playNrkLive(mac, ch.id)
                updateOnMain { it.copy(undoPosSec = null) }
                refreshBoardAndStatus(mac)
            }
        }
    }

    private fun queueToast(mode: QueueMode, title: String) = when (mode) {
        QueueMode.PLAY -> appContext.getString(R.string.ctrl_toast_playing_quoted, title)
        QueueMode.NEXT -> appContext.getString(R.string.ctrl_toast_play_next_quoted, title)
        QueueMode.END -> appContext.getString(R.string.ctrl_toast_added_to_queue_quoted, title)
    }

    fun queueAlbum(album: AlbumSummary, mode: QueueMode) {
        if (mode == QueueMode.PLAY) return playAlbum(album)
        val mac = uiState.selectedMac.ifBlank { return }
        ioExecutor.execute {
            runAction(queueToast(mode, album.title)) {
                ensurePhonePlayerReadyIfSelected(mac, forPlay = false)
                rpc.queueAlbum(mac, album.id, mode)
                refreshStatusOnly(mac)
            }
        }
    }

    fun queueAlbumTrack(album: AlbumSummary, trackIndexZeroBased: Int, track: AlbumTrack, mode: QueueMode) {
        if (mode == QueueMode.PLAY) return playLibraryAlbumTrack(album, trackIndexZeroBased)
        val mac = uiState.selectedMac.ifBlank { return }
        ioExecutor.execute {
            runAction(queueToast(mode, track.title)) {
                ensurePhonePlayerReadyIfSelected(mac, forPlay = false)
                rpc.queueTrack(mac, album.id, track.id, mode)
                refreshStatusOnly(mac)
            }
        }
    }

    fun queueMusicItem(item: BrowserItem, mode: QueueMode) {
        if (mode == QueueMode.PLAY) return playMusicItem(item)
        val mac = uiState.selectedMac.ifBlank { return }
        val cmd = uiState.activeMusicAppCmd.ifBlank { return }
        ioExecutor.execute {
            runAction(queueToast(mode, item.name)) {
                ensurePhonePlayerReadyIfSelected(mac, forPlay = false)
                rpc.queueXmlItem(mac, cmd, item.id, mode)
                refreshStatusOnly(mac)
            }
        }
    }

    /** Listen Later: åpne albumsiden (låtliste, spill/spill neste/legg i kø) i stedet for å spille med en gang. */
    fun openListenLater(item: RoonListenLaterItem) {
        ioExecutor.execute {
            updateOnMain { it.copy(toastMessage = appContext.getString(R.string.ctrl_toast_opening_quoted, item.title)) }
            val album = runCatching { rpc.findListenLaterAlbum(item) }.getOrNull()
            if (album != null) {
                updateOnMain { it.copy(toastMessage = null) }
                mainHandler.post { openOverviewRecentAlbum(album) }
            } else {
                val q = listOf(item.artist, item.title).filter { it.isNotBlank() }.joinToString(" ").trim()
                updateOnMain {
                    it.copy(toastMessage = appContext.getString(R.string.ctrl_toast_album_not_in_library_searching_tidal))
                }
                mainHandler.post { openTidalSearchFor(q.ifBlank { item.title }) }
            }
        }
    }

    fun playAlbum(album: AlbumSummary) {
        val mac = uiState.selectedMac.ifBlank { return }
        ioExecutor.execute {
            runAction(appContext.getString(R.string.ctrl_toast_playing_quoted, album.title)) {
                ensurePhonePlayerReadyIfSelected(mac)
                rpc.playAlbum(mac, album.id)
                updateOnMain { it.copy(undoPosSec = null) }
                refreshBoardAndStatus(mac)
            }
        }
    }

    fun jumpToQueueIndex(index: Int) {
        val mac = uiState.selectedMac.ifBlank { return }
        transportExecutor.execute {
            runCatching {
                rpc.jumpToQueueIndex(mac, index)
                updateOnMain { it.copy(showQueueSheet = false, undoPosSec = null) }
                refreshStatusOnly(mac)
            }
        }
    }

    fun togglePlayPause() {
        val mac = uiState.selectedMac.ifBlank { return }
        val phoneMac = phoneVirtualMacProvider()
        val isLocalPhone = phoneMac.isNotBlank() && mac.equals(phoneMac, ignoreCase = true)
        if (isLocalPhone) {
            val currentlyPlaying = uiState.nowPlaying.mode == "play" || isPhonePlayerPlayingProvider()
            updateOnMain { cur ->
                cur.copy(nowPlaying = cur.nowPlaying.copy(mode = if (currentlyPlaying) "pause" else "play"))
            }
            if (currentlyPlaying) {
                onLocalPhoneSetPause(true)
                transportExecutor.execute {
                    runCatching { Thread.sleep(450L) }
                    refreshStatusOnly(mac)
                }
            } else {
                onLocalPhoneSetPause(false)
                transportExecutor.execute {
                    runCatching { Thread.sleep(450L) }
                    refreshStatusOnly(mac)
                }
            }
            return
        }

        val currentlyPlaying = uiState.nowPlaying.mode == "play"
        val nextSnap = uiState.nowPlaying.copy(mode = if (currentlyPlaying) "pause" else "play")
        updateOnMain { cur ->
            cur.copy(nowPlaying = nextSnap)
        }
        notifyZoneSnapshot(mac, nextSnap, uiState.maxVol)
        transportExecutor.execute {
            runCatching {
                rpc.setExplicitPause(mac, pause = currentlyPlaying)
                refreshStatusOnly(mac)
            }
        }
    }

    fun stopPlayback() {
        val mac = uiState.selectedMac.ifBlank { return }
        val phoneMac = phoneVirtualMacProvider()
        val isLocalPhone = phoneMac.isNotBlank() && mac.equals(phoneMac, ignoreCase = true)
        val nextSnap = uiState.nowPlaying.copy(mode = "stop")
        updateOnMain {
            it.copy(
                showNowPlaying = false,
                nowPlaying = nextSnap
            )
        }
        if (isLocalPhone && isPhonePlayerEnabledProvider()) {
            onLocalPhoneStop()
            return
        }
        notifyZoneSnapshot(mac, nextSnap, uiState.maxVol)
        transportExecutor.execute {
            runCatching {
                rpc.stopPlayback(mac)
                refreshStatusOnly(mac)
            }
        }
    }

    fun skipTrack(delta: Int) {
        val mac = uiState.selectedMac.ifBlank { return }
        transportExecutor.execute {
            runCatching {
                rpc.skipTrack(mac, delta)
                refreshStatusOnly(mac)
            }
        }
    }

    fun togglePower() {
        val mac = uiState.selectedMac.ifBlank { return }
        val next = !uiState.nowPlaying.power
        transportExecutor.execute {
            runCatching {
                rpc.setPower(mac, next)
                refreshStatusOnly(mac)
            }
        }
    }

    fun setVolume(target: Int) {
        val mac = uiState.selectedMac.ifBlank { return }
        val maxV = uiState.maxVol
        val clamped = target.coerceIn(0, maxV)
        val nextSnap = uiState.nowPlaying.copy(volume = clamped)
        updateOnMain { it.copy(nowPlaying = nextSnap) }
        notifyZoneSnapshot(mac, nextSnap, maxV)
        transportExecutor.execute {
            runCatching { rpc.setVolume(mac, clamped, maxV) }
        }
    }

    fun adjustVolumeDelta(delta: Int, showHud: Boolean = false) {
        val mac = uiState.selectedMac.ifBlank { return }
        if (!isVolumeKnownFor(mac)) {
            adjustVolumeFromServerValue(mac, delta, showHud)
            return
        }
        val np = uiState.nowPlaying
        val next = (np.volume + delta).coerceIn(0, uiState.maxVol)
        val atCap = delta > 0 && np.volume >= uiState.maxVol && uiState.maxVol < 100
        if (atCap && !showHud) {
            updateOnMain { it.copy(toastMessage = appContext.getString(R.string.ctrl_toast_volume_limit, uiState.maxVol)) }
        }
        val nextSnap = np.copy(volume = next)
        updateOnMain { it.copy(nowPlaying = nextSnap) }
        if (showHud) {
            showVolumeHud(volume = next, isAtCap = atCap, isLocalPhone = false)
        }
        notifyZoneSnapshot(mac, nextSnap, uiState.maxVol)
        transportExecutor.execute {
            runCatching { rpc.setVolume(mac, next, uiState.maxVol) }
        }
    }

    private fun isVolumeKnownFor(mac: String): Boolean =
        uiState.nowPlayingMac.equals(mac, ignoreCase = true)

    /**
     * Før sonens status er hentet, viser [RoonUiState.nowPlaying] forrige sone (eller 50 % ved oppstart).
     * Et trinn ned derfra kan gi høyere volum enn sonen har, så volumet hentes fra Lyrion først.
     */
    private fun adjustVolumeFromServerValue(mac: String, delta: Int, showHud: Boolean) {
        transportExecutor.execute {
            runCatching {
                val maxVol = if (delta > 0) {
                    runCatching { rpc.fetchBoard(mac).first }.getOrDefault(uiState.maxVol)
                } else {
                    100
                }
                val current = rpc.fetchPlayerSnapshot(mac, maxVol).volume
                val next = RemoteVolumeLogic.computeSteppedVolume(current, delta, maxVol)
                rpc.setVolume(mac, next, 100)
                if (showHud) {
                    mainHandler.post {
                        if (uiState.selectedMac.equals(mac, ignoreCase = true)) {
                            showVolumeHud(volume = next, isAtCap = false, isLocalPhone = false)
                        }
                    }
                }
                refreshStatusOnly(mac)
            }
        }
    }

    fun showVolumeHud(
        volume: Int = uiState.nowPlaying.volume,
        isAtCap: Boolean = false,
        isLocalPhone: Boolean = false
    ) {
        val zoneName = if (isLocalPhone) {
            appContext.getString(R.string.ctrl_this_phone)
        } else {
            uiState.selectedPlayer?.name?.takeIf { it.isNotBlank() } ?: appContext.getString(R.string.ctrl_active_zone)
        }
        val safeMax = uiState.maxVol.coerceIn(10, 100)
        val clamped = volume.coerceIn(0, safeMax)
        val seq = ++volumeHudSeq
        updateOnMain { cur ->
            cur.copy(
                volumeHud = VolumeHudState(
                    zoneName = zoneName,
                    volume = clamped,
                    maxVol = safeMax,
                    isAtCap = isAtCap,
                    isLocalPhone = isLocalPhone,
                    triggerSeq = seq
                )
            )
        }
        volumeHudFuture?.cancel(false)
        volumeHudFuture = scheduler.schedule({
            updateOnMain { cur ->
                if (cur.volumeHud?.triggerSeq == seq) {
                    cur.copy(volumeHud = null)
                } else {
                    cur
                }
            }
        }, 1800L, TimeUnit.MILLISECONDS)
    }

    fun onExternalRemoteVolumeSynced(mac: String, newVol: Int) {
        updateOnMain { cur ->
            if (!cur.selectedMac.equals(mac, ignoreCase = true)) return@updateOnMain cur
            val clamped = newVol.coerceIn(0, cur.maxVol)
            cur.copy(nowPlaying = cur.nowPlaying.copy(volume = clamped))
        }
    }

    private fun notifyZoneSnapshot(mac: String, snap: NowPlayingState, maxVol: Int) {
        val phoneMac = phoneVirtualMacProvider()
        if (phoneMac.isNotBlank() && mac.equals(phoneMac, ignoreCase = true)) {
            onPhoneSnapshotUpdated(mac, snap, maxVol)
            return
        }
        val zoneName = uiState.players.firstOrNull { it.id.equals(mac, ignoreCase = true) }
            ?.name
            ?.takeIf { it.isNotBlank() }
            ?: appContext.getString(R.string.ctrl_lyrion_zone_fallback)
        // Ikke gi låseskjermens volumknapper forrige sones volum
        if (!isVolumeKnownFor(mac)) return
        onRemoteSnapshotUpdated(mac, zoneName, snap, maxVol)
    }

    fun dismissUndoSeek() {
        undoClearFuture?.cancel(false)
        undoClearFuture = null
        updateOnMain { it.copy(undoPosSec = null) }
    }

    fun seekTo(targetSec: Int, recordUndo: Boolean = true) {
        val mac = uiState.selectedMac.ifBlank { return }
        val np = uiState.nowPlaying
        val prev = np.posSec
        val safeTarget = targetSec.coerceIn(0, if (np.durationSec > 0) np.durationSec else Int.MAX_VALUE)
        val isLargeJump = recordUndo && kotlin.math.abs(safeTarget - prev) >= 60
        updateOnMain {
            it.copy(
                undoPosSec = if (isLargeJump) prev else it.undoPosSec,
                nowPlaying = it.nowPlaying.copy(posSec = safeTarget)
            )
        }
        if (isLargeJump) {
            undoClearFuture?.cancel(false)
            undoClearFuture = scheduler.schedule({
                updateOnMain { it.copy(undoPosSec = null) }
            }, 8L, TimeUnit.SECONDS)
        }
        transportExecutor.execute {
            runCatching {
                rpc.seekPosition(mac, posSec = safeTarget)
                refreshStatusOnly(mac)
            }
        }
    }

    fun jumpChapterDelta(deltaChapters: Int) {
        val np = uiState.nowPlaying
        val chapters = np.chapters
        if (chapters.isEmpty()) {
            seekTo(np.posSec + (deltaChapters * 300))
            return
        }
        val cur = LyrionFormatters.findCurrentChapter(chapters, np.posSec)
        val idx = chapters.indexOf(cur).coerceAtLeast(0)
        val targetIdx = if (deltaChapters < 0 && cur != null && np.posSec - cur.startSec > 8) {
            idx
        } else {
            (idx + deltaChapters).coerceIn(0, chapters.lastIndex)
        }
        seekTo(chapters[targetIdx].startSec)
    }

    fun undoLastSeek() {
        val prev = uiState.undoPosSec ?: return
        dismissUndoSeek()
        seekTo(prev, recordUndo = false)
    }

    fun seekLiveLag(newLagSec: Int, fromStart: Boolean = false) {
        val mac = uiState.selectedMac.ifBlank { return }
        transportExecutor.execute {
            runCatching {
                if (fromStart) {
                    rpc.playNrkLive(mac, uiState.nowPlaying.channel, fromStart = true)
                } else {
                    rpc.seekPosition(mac, lagSec = newLagSec.coerceIn(0, 10_590))
                }
                refreshStatusOnly(mac)
            }
        }
    }

    fun buildSignalPath(tunnelState: TunnelState): List<SignalPathNode> {
        val st = uiState
        val np = st.nowPlaying
        val player = st.selectedPlayer
        val phoneMac = phoneVirtualMacProvider()
        val isPhoneZone = phoneMac.isNotBlank() && player?.id == phoneMac
        val sourceLabel = when (np.source) {
            "storytel" -> appContext.getString(R.string.ctrl_signal_source_storytel)
            "pocket" -> "Pocket Casts"
            "nrk_live", "nrk_prog" -> "NRK Radio"
            "podcast" -> np.badge.ifBlank { "Lyrion" }
            else -> np.badge.ifBlank { "Lyrion / TIDAL" }
        }
        val transportDetail = when (tunnelState) {
            is TunnelState.ConnectedLan -> appContext.getString(R.string.ctrl_signal_transport_lan)
            is TunnelState.ConnectedSsh -> appContext.getString(R.string.ctrl_signal_transport_ssh)
            else -> appContext.getString(R.string.ctrl_signal_transport_connecting)
        }
        val powerDetail = if (np.power) {
            appContext.getString(R.string.ctrl_signal_power_on_volume, np.volume)
        } else {
            appContext.getString(R.string.ctrl_signal_standby)
        }
        return listOf(
            SignalPathNode(
                title = appContext.getString(R.string.ctrl_signal_source_title, sourceLabel),
                detail = np.audioFormatLabel.ifBlank { appContext.getString(R.string.ctrl_signal_standard_stream) },
                isHighlight = true
            ),
            SignalPathNode(
                title = appContext.getString(R.string.ctrl_signal_server_title),
                detail = appContext.getString(R.string.ctrl_signal_server_detail)
            ),
            SignalPathNode(
                title = appContext.getString(R.string.ctrl_signal_transport_title),
                detail = transportDetail,
                isEncrypted = tunnelState is TunnelState.ConnectedSsh
            ),
            SignalPathNode(
                title = if (isPhoneZone) {
                    appContext.getString(
                        R.string.ctrl_signal_output_phone,
                        player?.name ?: appContext.getString(R.string.ctrl_this_phone)
                    )
                } else {
                    appContext.getString(
                        R.string.ctrl_signal_output_zone,
                        player?.name ?: appContext.getString(R.string.ctrl_signal_no_player_selected)
                    )
                },
                detail = if (isPhoneZone) {
                    listOfNotNull(
                        appContext.getString(R.string.ctrl_signal_builtin_squeezelite),
                        powerDetail
                    ).joinToString(" · ")
                } else {
                    listOfNotNull(
                        player?.modelName?.takeIf { it.isNotBlank() },
                        powerDetail
                    ).joinToString(" · ")
                }
            )
        )
    }

    // ---------- Polling & Internal Loaders ----------

    private fun pollStep() {
        pollTickCount++
        val curMac = uiState.selectedMac
        if (pollTickCount % STORYTEL_CHECK_TICKS == 0) {
            refreshStorytelSupport()
        }
        if (curMac.isBlank() || pollTickCount % 6 == 0) {
            loadInitialAndActive()
        } else {
            refreshStatusOnly(curMac)
        }
    }

    private fun loadInitialAndActive(forceSwitchToPhone: Boolean = false) {
        val rawPlayers = runCatching { rpc.fetchPlayers() }.getOrElse { return }
        val savedMac = uiState.selectedMac
        val phoneMac = phoneVirtualMacProvider()
        val phoneEnabled = isPhonePlayerEnabledProvider()
        val slimBlocked = isSlimPortBlockedProvider()
        val players = if (phoneMac.isNotBlank() && !slimBlocked &&
            rawPlayers.none { it.id.equals(phoneMac, ignoreCase = true) }
        ) {
            val thisPhoneLabel = appContext.getString(R.string.ctrl_this_phone)
            rawPlayers + LyrionPlayer(
                id = phoneMac,
                name = phonePlayerNameProvider().ifBlank { thisPhoneLabel },
                model = "squeezelite",
                modelName = thisPhoneLabel,
                connected = phoneEnabled,
                power = phoneEnabled,
                isPlaying = false
            )
        } else {
            rawPlayers
        }
        val savedIsPhone = phoneMac.isNotBlank() && savedMac.equals(phoneMac, ignoreCase = true)
        val isFirstResolve = !hasCompletedInitialZoneResolve
        hasCompletedInitialZoneResolve = true
        val autoSwitchToPhone = CarZoneSwitchPolicy.shouldAutoSwitchToPhone(
            phoneMac = phoneMac,
            slimPortBlocked = slimBlocked,
            isAutomotiveOrCarMode = false,
            newlyConnectedBluetoothAudio = false,
            transitionedToRemoteSsh = forceSwitchToPhone,
            isInitialProcessResolveWithBluetoothAudio = isFirstResolve && shouldAutoPreferPhoneNowProvider()
        )
        val mac = when {
            autoSwitchToPhone -> phoneMac
            CarZoneSwitchPolicy.shouldKeepSleepingPhoneSelected(savedIsPhone, slimBlocked) -> phoneMac
            savedIsPhone -> {
                pickFallbackRemoteZone(players, phoneMac, uiState.recentZoneMacs)?.id
                    ?: players.firstOrNull { it.isPlaying && it.connected }?.id
                    ?: players.firstOrNull { it.connected }?.id
                    ?: players.firstOrNull()?.id.orEmpty()
            }
            else -> {
                val chosen = players.firstOrNull { it.id.equals(savedMac, ignoreCase = true) }
                    ?: players.firstOrNull { it.isPlaying && it.connected }
                    ?: players.firstOrNull { it.connected }
                    ?: players.firstOrNull()
                chosen?.id.orEmpty()
            }
        }
        val recent = if (mac.isNotBlank() && !mac.equals(savedMac, ignoreCase = true)) {
            prefs.edit().putString("selected_mac", mac).apply()
            recordRecentZone(mac)
        } else {
            loadStringListPref(PREF_RECENT_ZONES)
        }
        updateOnMain { cur ->
            val effRecent = if (recent.isNotEmpty()) recent else cur.recentZoneMacs
            cur.copy(
                players = sortPlayersByRecency(players, mac, effRecent, phoneMac),
                selectedMac = mac,
                recentZoneMacs = effRecent
            )
        }
        if (mac.isNotBlank()) {
            refreshBoardAndStatus(mac)
            if (!mac.equals(savedMac, ignoreCase = true)) {
                onSelectedZoneSwitched(mac)
            }
        }
        refreshOverviewLists()
    }

    private fun refreshPlayers() {
        val players = runCatching { rpc.fetchPlayers() }.getOrNull() ?: return
        val phoneMac = phoneVirtualMacProvider()
        updateOnMain { cur ->
            cur.copy(
                players = sortPlayersByRecency(players, cur.selectedMac, cur.recentZoneMacs, phoneMac)
            )
        }
    }

    private fun refreshBoardAndStatus(mac: String) {
        val queueGenAtStart = queueMutationSubmittedGen.get()
        val boardPair = runCatching { rpc.fetchBoard(mac, includeListenLater = listenLaterSupport.isAvailable) }.getOrNull()
        val maxVol = boardPair?.first ?: uiState.maxVol
        if (boardPair != null) {
            rawBoardTiles = boardPair.second
        }
        val (visibleTiles, archivedTiles) = applyMobileTilePrefs(rawBoardTiles)
        var snap = runCatching { rpc.fetchPlayerSnapshot(mac, maxVol) }.getOrNull()
        if (snap != null && snap.source == "nrk_prog" && snap.channel.isNotBlank() &&
            (snap.artworkPath == null || snap.artworkPath.endsWith("/nrk.png"))
        ) {
            val resolvedArt = rpc.resolveNrkPodImage(snap.channel)
            if (resolvedArt != null) {
                snap = snap.copy(artworkPath = resolvedArt)
            }
        }
        onMaxVolUpdated(maxVol)
        if (snap != null) {
            snap = enrichSnapshotLocalMetadata(mac, snap)
            val zoneName = uiState.players.firstOrNull { it.id.equals(mac, ignoreCase = true) }
                ?.name
                ?.takeIf { it.isNotBlank() }
                ?: appContext.getString(R.string.ctrl_lyrion_zone_fallback)
            val phoneMac = phoneVirtualMacProvider()
            if (phoneMac.isNotBlank() && mac.equals(phoneMac, ignoreCase = true)) {
                onPhoneSnapshotUpdated(mac, snap, maxVol)
            } else {
                onRemoteSnapshotUpdated(mac, zoneName, snap, maxVol)
            }
        }
        updateOnMain { cur ->
            val updatedSyncMap = if (snap != null) {
                buildUpdatedZoneSyncMap(cur.zoneSyncMap, mac, snap.syncedMacs)
            } else {
                cur.zoneSyncMap
            }
            val effectiveSnap = snap?.let { fetched ->
                val hasPendingQueueOps = cur.selectedMac.equals(mac, ignoreCase = true) &&
                    (queueMutationSubmittedGen.get() != queueMutationSettledGen.get() ||
                        queueGenAtStart < queueMutationSubmittedGen.get())
                if (hasPendingQueueOps) {
                    fetched.copy(
                        queueTracks = cur.nowPlaying.queueTracks,
                        queueIndex = cur.nowPlaying.queueIndex,
                        queueTotal = cur.nowPlaying.queueTotal
                    )
                } else {
                    fetched
                }
            }
            val resetShowNotesLoading = if (effectiveSnap != null &&
                effectiveSnap.pocketEpisodeUuid.trim() != cur.nowPlaying.pocketEpisodeUuid.trim()
            ) {
                false
            } else {
                cur.nowPlayingShowNotesLoading
            }
            // The board tiles only fill the cards until the first real answer for this zone.
            val mayShowSeeds = boardPair != null && cur.selectedMac.equals(mac, ignoreCase = true)
            val seededSt = if (mayShowSeeds && cur.storytelResumePreview == null &&
                !mac.equals(storytelPreviewResolvedMac, ignoreCase = true)
            ) {
                rawBoardTiles.firstOrNull {
                    it.kind == "resume_st" &&
                        it.sub.equals("Storytel", ignoreCase = true) &&
                        it.name.isNotBlank()
                }?.let { tile ->
                    DirectResumePreview(
                        title = tile.name.trim(),
                        imagePath = tile.imagePath
                    )
                }
            } else null
            val seededPc = if (mayShowSeeds && cur.pocketResumePreview == null &&
                !mac.equals(pocketPreviewResolvedMac, ignoreCase = true)
            ) {
                rawBoardTiles.firstOrNull {
                    it.kind == "resume_pc" && it.sub.isNotBlank()
                }?.let { tile ->
                    DirectResumePreview(
                        title = tile.sub.trim(),
                        subtitle = tile.name.trim().takeUnless { it.equals(tile.sub.trim(), ignoreCase = true) }.orEmpty(),
                        imagePath = tile.imagePath
                    )
                }
            } else null
            cur.copy(
                maxVol = maxVol,
                tiles = if (boardPair != null) visibleTiles else cur.tiles,
                archivedTiles = if (boardPair != null) archivedTiles else cur.archivedTiles,
                nowPlaying = effectiveSnap ?: cur.nowPlaying,
                nowPlayingMac = if (effectiveSnap != null) mac else cur.nowPlayingMac,
                nowPlayingShowNotesLoading = resetShowNotesLoading,
                storytelResumePreview = cur.storytelResumePreview ?: seededSt,
                pocketResumePreview = cur.pocketResumePreview ?: seededPc,
                zoneSyncMap = updatedSyncMap
            )
        }
        if (boardPair != null) {
            enrichNrkPodBoardTileImagesAsync()
        }
        refreshResumePreviewsIfDue(mac)
        if (snap != null) noteSpokenPlayback(mac, snap)
    }

    /** Asks for new resume cards on the Home tab after something was played, and otherwise every five minutes. */
    private fun refreshResumePreviewsIfDue(mac: String) {
        if (uiState.activeTab != RoonTab.OVERSIKT || !uiState.selectedMac.equals(mac, ignoreCase = true)) return
        refreshDirectResumePreviewsAsync(mac, force = false)
    }

    /**
     * When an episode or audiobook starts, stops or is replaced, the cards are out of date. They are refreshed on
     * the next status step, so that the server has stored the position first.
     */
    private fun noteSpokenPlayback(mac: String, snap: NowPlayingState) {
        val key = spokenPlaybackKey(mac, snap)
        if (key == lastSpokenPlaybackKey) return
        val firstReading = lastSpokenPlaybackKey == null
        lastSpokenPlaybackKey = key
        if (!firstReading) lastResumePreviewAtMs = 0L
    }

    private fun refreshDirectResumePreviewsAsync(mac: String, force: Boolean = false) {
        val cleanMac = mac.trim()
        if (!lastTunnelConnected || cleanMac.isEmpty()) return
        val now = System.currentTimeMillis()
        if (!force && resumePreviewInFlight) return
        if (!force && cleanMac.equals(lastResumePreviewMac, ignoreCase = true) &&
            now - lastResumePreviewAtMs < RESUME_PREVIEW_INTERVAL_MS
        ) {
            return
        }
        resumePreviewInFlight = true
        val seq = resumePreviewSeq.incrementAndGet()
        lastResumePreviewMac = cleanMac
        lastResumePreviewAtMs = now
        submitSlowLookup {
            try {
                // A failed call keeps what is shown. An empty answer clears it, because nothing is left to resume.
                var storytel: Result<DirectResumePreview?>? = null
                if (storytelSupport.isAvailable) {
                    val freshBooks = runCatching { rpc.fetchStorytelBooks(cleanMac) }.getOrNull()
                    if (freshBooks != null) {
                        storytelLoadedForMac = cleanMac
                        updateOnMain { cur ->
                            if (cur.selectedMac.equals(cleanMac, ignoreCase = true)) {
                                cur.copy(storytelBooks = freshBooks)
                            } else {
                                cur
                            }
                        }
                    }
                    val books = freshBooks
                        ?: uiState.storytelBooks.takeIf { cleanMac.equals(storytelLoadedForMac, ignoreCase = true) }
                        ?: emptyList()
                    storytel = runCatching { rpc.fetchStorytelResumePreview(cleanMac, books) }
                }
                val pocket = runCatching { rpc.fetchPocketResumePreview(cleanMac) }

                if (seq != resumePreviewSeq.get()) return@submitSlowLookup
                if (storytel?.isFailure == true || pocket.isFailure) {
                    lastResumePreviewAtMs = System.currentTimeMillis() - RESUME_PREVIEW_INTERVAL_MS + RESUME_PREVIEW_RETRY_MS
                }
                if (storytel?.isSuccess == true) storytelPreviewResolvedMac = cleanMac
                if (pocket.isSuccess) pocketPreviewResolvedMac = cleanMac
                updateOnMain { cur ->
                    if (!cur.selectedMac.equals(cleanMac, ignoreCase = true)) {
                        cur
                    } else {
                        cur.copy(
                            storytelResumePreview = (storytel ?: Result.success(null)).getOrElse { cur.storytelResumePreview },
                            pocketResumePreview = pocket.getOrElse { cur.pocketResumePreview }
                        )
                    }
                }
            } finally {
                if (seq == resumePreviewSeq.get()) resumePreviewInFlight = false
            }
        }
    }

    private fun refreshStatusOnly(mac: String) {
        val queueGenAtStart = queueMutationSubmittedGen.get()
        var snap = runCatching { rpc.fetchPlayerSnapshot(mac, uiState.maxVol) }.getOrNull() ?: return
        if (snap.source == "nrk_prog" && snap.channel.isNotBlank() &&
            (snap.artworkPath == null || snap.artworkPath.endsWith("/nrk.png"))
        ) {
            val resolvedArt = rpc.resolveNrkPodImage(snap.channel)
            if (resolvedArt != null) {
                snap = snap.copy(artworkPath = resolvedArt)
            }
        }
        snap = enrichSnapshotLocalMetadata(mac, snap)
        val zoneName = uiState.players.firstOrNull { it.id.equals(mac, ignoreCase = true) }
            ?.name
            ?.takeIf { it.isNotBlank() }
            ?: appContext.getString(R.string.ctrl_lyrion_zone_fallback)
        val phoneMac = phoneVirtualMacProvider()
        if (phoneMac.isNotBlank() && mac.equals(phoneMac, ignoreCase = true)) {
            onPhoneSnapshotUpdated(mac, snap, uiState.maxVol)
        } else {
            onRemoteSnapshotUpdated(mac, zoneName, snap, uiState.maxVol)
        }
        updateOnMain { cur ->
            val hasPendingQueueOps = cur.selectedMac.equals(mac, ignoreCase = true) &&
                (queueMutationSubmittedGen.get() != queueMutationSettledGen.get() ||
                    queueGenAtStart < queueMutationSubmittedGen.get())
            val effectiveSnap = if (hasPendingQueueOps) {
                snap.copy(
                    queueTracks = cur.nowPlaying.queueTracks,
                    queueIndex = cur.nowPlaying.queueIndex,
                    queueTotal = cur.nowPlaying.queueTotal
                )
            } else {
                snap
            }
            val resetShowNotesLoading = if (
                effectiveSnap.pocketEpisodeUuid.trim() != cur.nowPlaying.pocketEpisodeUuid.trim()
            ) {
                false
            } else {
                cur.nowPlayingShowNotesLoading
            }
            cur.copy(
                nowPlaying = effectiveSnap,
                nowPlayingMac = mac,
                nowPlayingShowNotesLoading = resetShowNotesLoading,
                zoneSyncMap = buildUpdatedZoneSyncMap(cur.zoneSyncMap, mac, effectiveSnap.syncedMacs)
            )
        }
        refreshResumePreviewsIfDue(mac)
        noteSpokenPlayback(mac, snap)
    }

    private fun enrichNrkPodBoardTileImagesAsync() {
        val targets = rawBoardTiles.filter {
            it.kind == "nrk_pod" && it.ref.isNotBlank() &&
                (it.imagePath.isNullOrBlank() || it.imagePath.endsWith("/nrk.png"))
        }
        if (targets.isEmpty()) return
        ioExecutor.execute {
            var changed = false
            val updated = rawBoardTiles.map { tile ->
                if (tile.kind == "nrk_pod" && tile.ref.isNotBlank() &&
                    (tile.imagePath.isNullOrBlank() || tile.imagePath.endsWith("/nrk.png"))
                ) {
                    val img = rpc.resolveNrkPodImage(tile.ref)
                    if (img != null && img != tile.imagePath) {
                        changed = true
                        tile.copy(imagePath = img)
                    } else tile
                } else tile
            }
            if (changed) {
                rawBoardTiles = updated
                val (vis, arch) = applyMobileTilePrefs(updated)
                updateOnMain { it.copy(tiles = vis, archivedTiles = arch) }
            }
        }
    }

    private fun resolveBrowseMac(): String {
        val cur = uiState.players.firstOrNull { it.id == uiState.selectedMac && it.connected }?.id
        return cur
            ?: uiState.players.firstOrNull { it.connected }?.id
            ?: uiState.selectedMac.ifBlank { phoneVirtualMacProvider() }
    }

    private fun buildMusicAppTabs(rawApps: List<LyrionAppEntry>): List<LyrionAppEntry> {
        val tidal = mutableListOf<LyrionAppEntry>()
        val middle = mutableListOf<LyrionAppEntry>()
        val spotify = mutableListOf<LyrionAppEntry>()
        for (a in rawApps) {
            val low = "${a.cmd} ${a.name}".lowercase()
            when {
                low.contains("tidal") -> tidal.add(a)
                low.contains("spotty") || low.contains("spotify") -> spotify.add(a)
                else -> middle.add(a)
            }
        }
        val lib = LyrionAppEntry(cmd = LIBRARY_APP_CMD, name = appContext.getString(R.string.ctrl_app_library), iconPath = null)
        val tail = if (listenLaterSupport.isAvailable) {
            listOf(
                LyrionAppEntry(
                    cmd = LISTEN_LATER_APP_CMD,
                    name = "Listen Later",
                    iconPath = LyrionFormatters.logoUrlForKnownRef("roon_listen_later", "roon_listen_later")
                )
            )
        } else {
            emptyList()
        }
        return tidal + listOf(lib) + middle + spotify + tail
    }

    private fun refreshOverviewLists() {
        val tidalRecent = runCatching {
            rpc.fetchRecentAlbums(18, scope = LibrarySourceScope.TIDAL_ONLY)
        }.getOrNull()
        val albums = if (tidalRecent != null && tidalRecent.isEmpty()) {
            runCatching { rpc.fetchRecentAlbums(18, scope = LibrarySourceScope.ALL) }.getOrNull()
        } else {
            tidalRecent
        }
        val mac = resolveBrowseMac()
        val apps = runCatching { rpc.fetchMusicApps(mac) }.getOrNull()?.let { buildMusicAppTabs(it) }
        val nrk = if (uiState.nrkChannels.isEmpty()) runCatching { rpc.fetchNrkChannels() }.getOrNull() else null
        updateOnMain { cur ->
            val preferredCmd = cur.activeMusicAppCmd.ifBlank {
                apps?.firstOrNull()?.cmd.orEmpty()
            }
            cur.copy(
                recentAlbums = albums ?: cur.recentAlbums,
                musicApps = apps ?: cur.musicApps,
                activeMusicAppCmd = preferredCmd,
                nrkChannels = nrk ?: cur.nrkChannels
            )
        }
        refreshVisibleNrkEpgAsync()
    }

    fun openTidalLibraryRecent() {
        val targetScope = if (tidalSupport.isAvailable) LibrarySourceScope.TIDAL_ONLY else LibrarySourceScope.ALL
        updateOnMain {
            it.copy(
                activeTab = RoonTab.MUSIKK_TIDAL,
                activeMusicAppCmd = LIBRARY_APP_CMD,
                libraryScope = targetScope,
                libraryViewMode = LibraryViewMode.ALBUMS,
                librarySort = "new",
                musicBreadcrumbs = emptyList(),
                musicSearchQuery = "",
                selectedAlbum = null,
                selectedAlbumTracks = emptyList(),
                selectedArtist = null,
                isArtistLoading = false,
                libraryAlbums = emptyList(),
                isMusicLoading = true
            )
        }
        if (!lastTunnelConnected) return
        ioExecutor.execute {
            loadLibraryAlbums(search = null, sort = "new", scope = targetScope)
        }
    }

    fun openOverviewRecentAlbum(album: AlbumSummary) {
        val targetScope = if (LyrionFormatters.isTidalExtId(album.extId)) {
            LibrarySourceScope.TIDAL_ONLY
        } else {
            LibrarySourceScope.ALL
        }
        val needGridLoad = uiState.libraryAlbums.isEmpty() || uiState.libraryScope != targetScope
        updateOnMain {
            it.copy(
                activeTab = RoonTab.MUSIKK_TIDAL,
                activeMusicAppCmd = LIBRARY_APP_CMD,
                libraryScope = targetScope,
                libraryViewMode = LibraryViewMode.ALBUMS,
                musicBreadcrumbs = emptyList(),
                selectedArtist = null,
                isMusicLoading = false
            )
        }
        openLibraryAlbum(album)
        if (lastTunnelConnected && needGridLoad) {
            ioExecutor.execute {
                loadLibraryAlbums(search = null, sort = uiState.librarySort, scope = targetScope)
            }
        }
    }

    private fun ensureMusicLoaded() {
        val mac = resolveBrowseMac()
        var cmd = uiState.activeMusicAppCmd
        if (uiState.musicApps.isEmpty()) {
            val apps = runCatching { rpc.fetchMusicApps(mac) }.getOrElse { emptyList() }.let { buildMusicAppTabs(it) }
            val firstCmd = apps.firstOrNull()?.cmd.orEmpty()
            cmd = cmd.ifBlank { firstCmd }
            updateOnMain {
                it.copy(
                    musicApps = apps,
                    activeMusicAppCmd = it.activeMusicAppCmd.ifBlank { firstCmd }
                )
            }
        }
        if (cmd == LIBRARY_APP_CMD) {
            val search = uiState.musicSearchQuery.ifBlank { null }
            if (uiState.libraryViewMode == LibraryViewMode.ARTISTS) {
                if (uiState.libraryArtists.isEmpty()) {
                    loadLibraryArtists(search, uiState.libraryScope)
                }
            } else if (uiState.libraryAlbums.isEmpty()) {
                loadLibraryAlbums(search, uiState.librarySort, uiState.libraryScope)
            }
        } else if (cmd == LISTEN_LATER_APP_CMD) {
            if (!uiState.isListenLaterLoading && (uiState.listenLaterState.items.isEmpty() || !uiState.listenLaterState.paired)) {
                loadListenLater(refresh = false)
            }
        } else if (cmd.isNotBlank() && uiState.musicItems.isEmpty() && !uiState.isMusicLoading) {
            updateOnMain { it.copy(isMusicLoading = true) }
            loadMusicBrowser(cmd, uiState.musicBreadcrumbs.lastOrNull()?.itemId, uiState.musicSearchQuery.ifBlank { null })
        }
    }

    fun setLibrarySort(sort: String) {
        val safeSort = when (sort) {
            "artflow", "album", "yearalbum", "new" -> sort
            else -> "new"
        }
        if (uiState.librarySort == safeSort && uiState.libraryAlbums.isNotEmpty()) return
        val search = uiState.musicSearchQuery.ifBlank { null }
        val scope = uiState.libraryScope
        updateOnMain { it.copy(librarySort = safeSort, isMusicLoading = true) }
        if (!lastTunnelConnected) return
        ioExecutor.execute { loadLibraryAlbums(search, safeSort, scope) }
    }

    fun setLibraryScope(scope: LibrarySourceScope) {
        userChangedLibraryScope = true
        if (uiState.libraryScope == scope) return
        val search = uiState.musicSearchQuery.ifBlank { null }
        val mode = uiState.libraryViewMode
        val sort = uiState.librarySort
        updateOnMain {
            it.copy(
                libraryScope = scope,
                libraryAlbums = emptyList(),
                libraryArtists = emptyList(),
                isMusicLoading = mode == LibraryViewMode.ALBUMS,
                isLibraryArtistsLoading = mode == LibraryViewMode.ARTISTS
            )
        }
        if (!lastTunnelConnected) return
        ioExecutor.execute {
            if (mode == LibraryViewMode.ARTISTS) {
                loadLibraryArtists(search, scope)
            } else {
                loadLibraryAlbums(search, sort, scope)
            }
        }
    }

    fun setLibraryViewMode(mode: LibraryViewMode) {
        if (uiState.libraryViewMode == mode && uiState.selectedAlbum == null && uiState.selectedArtist == null) return
        val search = uiState.musicSearchQuery.ifBlank { null }
        val scope = uiState.libraryScope
        val sort = uiState.librarySort
        val needLoad = when (mode) {
            LibraryViewMode.ARTISTS -> uiState.libraryArtists.isEmpty()
            LibraryViewMode.ALBUMS -> uiState.libraryAlbums.isEmpty()
        }
        updateOnMain {
            it.copy(
                libraryViewMode = mode,
                selectedAlbum = null,
                selectedArtist = null,
                isMusicLoading = needLoad && mode == LibraryViewMode.ALBUMS,
                isLibraryArtistsLoading = needLoad && mode == LibraryViewMode.ARTISTS
            )
        }
        if (!lastTunnelConnected || !needLoad) return
        ioExecutor.execute {
            if (mode == LibraryViewMode.ARTISTS) {
                loadLibraryArtists(search, scope)
            } else {
                loadLibraryAlbums(search, sort, scope)
            }
        }
    }

    fun openLibraryArtist(item: LibraryArtistItem) {
        val scope = uiState.libraryScope
        updateOnMain {
            it.copy(
                selectedAlbum = null,
                selectedArtist = ArtistDetail(name = item.name, artistId = item.id),
                isArtistLoading = true
            )
        }
        if (!lastTunnelConnected) return
        ioExecutor.execute {
            val detail = rpc.fetchArtistDetail(item.id, item.name, scope = scope)
            updateOnMain { it.copy(selectedArtist = detail, isArtistLoading = false) }
        }
    }

    fun loadMoreLibraryAlbums() {
        val st = uiState
        if (!lastTunnelConnected || !st.libraryHasMore || st.isLibraryLoadingMore || st.isMusicLoading) return
        val offset = st.libraryNextOffset
        val sort = st.librarySort
        val scope = st.libraryScope
        val search = st.musicSearchQuery.ifBlank { null }
        updateOnMain { it.copy(isLibraryLoadingMore = true) }
        ioExecutor.execute {
            val page = runCatching {
                rpc.fetchLibraryAlbumsPage(
                    offset = offset,
                    pageSize = 200,
                    search = search,
                    sort = sort,
                    scope = scope
                )
            }.getOrNull()
            if (page == null) {
                updateOnMain { it.copy(isLibraryLoadingMore = false) }
                return@execute
            }
            updateOnMain { cur ->
                if (cur.librarySort != sort || cur.libraryScope != scope || cur.musicSearchQuery.ifBlank { null } != search) {
                    return@updateOnMain cur.copy(isLibraryLoadingMore = false)
                }
                val existingIds = cur.libraryAlbums.asSequence().map { it.id }.toHashSet()
                val appended = page.albums.filter { existingIds.add(it.id) }
                cur.copy(
                    libraryAlbums = cur.libraryAlbums + appended,
                    libraryTotalCount = page.totalCount.coerceAtLeast(cur.libraryAlbums.size + appended.size),
                    libraryNextOffset = page.nextOffset,
                    libraryHasMore = page.hasMore,
                    isLibraryLoadingMore = false
                )
            }
        }
    }

    private fun loadLibraryAlbums(
        search: String?,
        sort: String = uiState.librarySort,
        scope: LibrarySourceScope = uiState.libraryScope
    ) {
        val page = runCatching {
            rpc.fetchLibraryAlbumsPage(
                offset = 0,
                pageSize = 200,
                search = search,
                sort = sort,
                scope = scope
            )
        }.getOrNull()
        updateOnMain {
            it.copy(
                libraryAlbums = page?.albums ?: emptyList(),
                libraryTotalCount = page?.totalCount ?: 0,
                libraryNextOffset = page?.nextOffset ?: 0,
                libraryHasMore = page?.hasMore ?: false,
                isLibraryLoadingMore = false,
                isMusicLoading = false
            )
        }
    }

    private fun loadLibraryArtists(search: String?, scope: LibrarySourceScope = uiState.libraryScope) {
        val artists = runCatching {
            rpc.fetchLibraryArtists(search = search, scope = scope)
        }.getOrElse { emptyList() }
        updateOnMain {
            it.copy(
                libraryArtists = artists,
                isLibraryArtistsLoading = false,
                isMusicLoading = false
            )
        }
    }

    private fun loadMusicBrowser(cmd: String, itemId: String?, search: String?) {
        val mac = resolveBrowseMac()
        val items = runCatching { rpc.browseXmlItems(mac, cmd, itemId, search) }.getOrElse { emptyList() }
        updateOnMain { it.copy(musicItems = items, isMusicLoading = false) }
    }

    private fun loadListenLater(refresh: Boolean) {
        updateOnMain { it.copy(isListenLaterLoading = true, isMusicLoading = it.listenLaterState.items.isEmpty()) }
        val state = runCatching { rpc.fetchListenLater(refresh = refresh) }.getOrNull()
        updateOnMain {
            it.copy(
                listenLaterState = state ?: it.listenLaterState,
                isListenLaterLoading = false,
                isMusicLoading = false
            )
        }
    }

    /** Lazily loads Roon Listen Later items when expanding the Overview accordion if not yet loaded. */
    fun ensureListenLaterLoaded() {
        if (lastTunnelConnected && !uiState.isListenLaterLoading && uiState.listenLaterState.items.isEmpty()) {
            ioExecutor.execute { loadListenLater(refresh = false) }
        }
    }

    fun refreshListenLaterFromRoon() {
        if (!lastTunnelConnected) return
        ioExecutor.execute {
            loadListenLater(refresh = true)
            scheduler.schedule({
                if (lastTunnelConnected) {
                    val updated = runCatching { rpc.fetchListenLater(refresh = false) }.getOrNull()
                    if (updated != null) {
                        updateOnMain { it.copy(listenLaterState = updated, isListenLaterLoading = false) }
                    }
                }
            }, 4L, TimeUnit.SECONDS)
            scheduler.schedule({
                if (lastTunnelConnected) {
                    val updated = runCatching { rpc.fetchListenLater(refresh = false) }.getOrNull()
                    if (updated != null) {
                        updateOnMain { it.copy(listenLaterState = updated, isListenLaterLoading = false) }
                    }
                }
            }, 9L, TimeUnit.SECONDS)
        }
    }

    fun playListenLater(item: RoonListenLaterItem) {
        val mac = uiState.selectedMac.ifBlank { return }
        ioExecutor.execute {
            updateOnMain {
                it.copy(toastMessage = appContext.getString(R.string.ctrl_toast_searching_tidal_quoted, item.title))
            }
            try {
                ensurePhonePlayerReadyIfSelected(mac)
                val via = rpc.playListenLaterItem(mac, item)
                updateOnMain {
                    it.copy(
                        undoPosSec = null,
                        toastMessage = appContext.getString(R.string.ctrl_toast_playing_via_quoted, item.title, via)
                    )
                }
                refreshBoardAndStatus(mac)
            } catch (_: Throwable) {
                val q = listOf(item.artist, item.title).filter { it.isNotBlank() }.joinToString(" ").trim()
                updateOnMain {
                    it.copy(
                        toastMessage = appContext.getString(
                            R.string.ctrl_toast_no_direct_match_opening_tidal,
                            item.title
                        )
                    )
                }
                openTidalSearchFor(q.ifBlank { item.title })
            }
        }
    }

    private fun ensureNrkLoaded() {
        val needFavs = uiState.nrkFavorites.isEmpty() || uiState.nrkChannels.isEmpty()
        val needPages = uiState.nrkCategoryPages.isEmpty()
        if (!needFavs && !needPages && uiState.nrkForYouItems.isNotEmpty()) {
            refreshVisibleNrkEpgAsync()
            return
        }

        updateOnMain { it.copy(isNrkLoading = true) }
        val chs = if (uiState.nrkChannels.isEmpty()) runCatching { rpc.fetchNrkChannels() }.getOrNull() else null
        val favsRaw = runCatching { rpc.fetchNrkFavorites() }.getOrNull().orEmpty()
        val boardNrk = rawBoardTiles.ifEmpty { uiState.tiles }.filter { it.kind == "nrk_pod" || it.kind == "nrk_live" }
        val seenFavs = mutableSetOf<String>()
        val mergedFavs = mutableListOf<BoardTile>()
        for (item in favsRaw + boardNrk) {
            val key = "${item.kind}:${item.ref}"
            if (item.ref.isNotBlank() && seenFavs.add(key)) {
                mergedFavs.add(item)
            }
        }

        val pages = uiState.nrkCategoryPages.ifEmpty {
            runCatching { rpc.fetchNrkCategoryPages() }.getOrElse { emptyList() }
        }
        val forYouItems = if (uiState.nrkForYouItems.isEmpty() && pages.isNotEmpty()) {
            val podPage = pages.firstOrNull {
                it.id.contains("podcast", true) || it.title.contains("podkast", true)
            } ?: pages.first()
            runCatching { rpc.fetchNrkPageItems(podPage.id) }.getOrElse { emptyList() }
        } else {
            uiState.nrkForYouItems
        }

        updateOnMain {
            it.copy(
                nrkChannels = chs ?: it.nrkChannels,
                nrkFavorites = if (mergedFavs.isNotEmpty()) mergedFavs else it.nrkFavorites,
                nrkCategoryPages = pages,
                nrkForYouItems = forYouItems,
                isNrkLoading = false
            )
        }
        refreshVisibleNrkEpgAsync()
        if (mergedFavs.isNotEmpty() && !nrkFavImageEnrichStarted) {
            nrkFavImageEnrichStarted = true
            ioExecutor.execute {
                var changed = false
                val enriched = mergedFavs.map { fav ->
                    if ((fav.kind == "nrk_pod" || fav.kind == "nrk_series") &&
                        fav.ref.isNotBlank() &&
                        (fav.imagePath.isNullOrBlank() || fav.imagePath.endsWith("/nrk.png"))
                    ) {
                        val img = rpc.resolveNrkPodImage(fav.ref)
                        if (img != null && img != fav.imagePath) {
                            changed = true
                            fav.copy(imagePath = img)
                        } else fav
                    } else fav
                }
                if (changed) {
                    updateOnMain { it.copy(nrkFavorites = enriched) }
                }
            }
        }
    }

    private fun ensureStorytelLoaded(force: Boolean, targetMac: String = uiState.selectedMac) {
        val mac = targetMac.ifBlank { resolveBrowseMac() }
        if (!force && mac.equals(storytelLoadedForMac, ignoreCase = true) && uiState.storytelBooks.isNotEmpty()) return
        updateOnMain { it.copy(isStorytelLoading = true) }
        val books = runCatching { rpc.fetchStorytelBooks(mac) }.getOrNull()
        if (books != null) {
            storytelLoadedForMac = mac
        }
        updateOnMain {
            it.copy(storytelBooks = books ?: it.storytelBooks, isStorytelLoading = false)
        }
    }

    private fun ensureStorytelExploreLoaded() {
        if (uiState.storytelExploreItems.isNotEmpty() || uiState.isStorytelExploreLoading) return
        updateOnMain { it.copy(isStorytelExploreLoading = true) }
        loadStorytelExplore(uiState.storytelBreadcrumbs.lastOrNull()?.itemId, uiState.storytelSearchQuery.ifBlank { null })
    }

    private fun loadStorytelExplore(itemId: String?, search: String?) {
        val mac = resolveBrowseMac()
        val items = runCatching { rpc.browseXmlItems(mac, "trmstorytel", itemId, search) }.getOrElse { emptyList() }
        updateOnMain { it.copy(storytelExploreItems = items, isStorytelExploreLoading = false) }
    }

    fun selectPocketAccountForCurrentZone(accountId: String) {
        val mac = uiState.selectedMac.ifBlank { return }
        val cleanMac = mac.trim().lowercase()
        val cleanAcc = accountId.trim()
        prefs.edit().putString("pocket_acc_$cleanMac", cleanAcc).apply()
        rpc.setPreferredPocketAccountForMac(mac, cleanAcc)
        pocketLoadedForMac = ""
        updateOnMain {
            it.copy(
                selectedPocketSub = null,
                pocketSubEpisodes = emptyList(),
                pocketSubscriptions = emptyList(),
                extraPodcasts = ExtraPodcasts(),
                pocketEpisodes = emptyList(),
                activePocketAccountId = cleanAcc,
                pocketPodcastOrder = loadStringListPref(pocketPodcastOrderKey(cleanAcc)),
                needsPocketAccountSelection = cleanAcc.isEmpty(),
                pocketRightsAllowed = false,
                pocketError = null,
                pocketSearchActive = false,
                pocketSearchQuery = "",
                pocketSearchResults = null,
                pocketSearchError = null,
                pocketDiscoverIndex = null,
                pocketDiscoverError = null,
                pocketDiscoverListSourceId = null,
                pocketDiscoverListTitle = "",
                pocketDiscoverListPage = null,
                pocketDiscoverListError = null,
                pocketPodcastDetail = null,
                pocketPodcastQuery = "",
                pocketPodcastIncludeArchived = false,
                pocketPodcastError = null,
                selectedPocketEpisode = null,
                pocketEpisodeDetails = null,
                pocketEpisodeDetailError = null,
                isPocketEpisodeDetailLoading = false,
                pocketHasPlus = false,
                pocketFolders = emptyList(),
                pocketRootPodcasts = emptyList(),
                pocketActiveFolder = null,
                pocketFolderLoading = false,
                pocketFolderError = null,
                pocketPlaylists = emptyList(),
                pocketPlaylistsLoading = false,
                pocketPlaylistsError = null,
                pocketActivePlaylist = null,
                pocketPlaylistLoading = false,
                pocketPlaylistError = null,
                pocketListHasMore = false,
                pocketListLoadingMore = false,
                pocketResumePreview = null
            )
        }
        lastResumePreviewAtMs = 0L
        pocketPreviewResolvedMac = ""
        if (!lastTunnelConnected) return
        ioExecutor.execute {
            ensurePocketLoaded(force = true, targetMac = mac)
            refreshDirectResumePreviewsAsync(mac, force = true)
        }
    }

    fun requestPocketAccountPicker() {
        if (uiState.isPocketAccountBoardLocked || uiState.pocketAccounts.size <= 1) return
        updateOnMain {
            it.copy(
                needsPocketAccountSelection = true,
                selectedPocketSub = null,
                pocketPodcastDetail = null,
                pocketActiveFolder = null,
                pocketActivePlaylist = null,
                pocketDiscoverListSourceId = null,
                pocketSearchActive = false
            )
        }
    }

    /** Keeps the order of the podcast tiles on this device, one order for each Pocket Casts account. */
    fun savePocketPodcastOrder(uuids: List<String>) {
        // A service that is down right now must not lose the places its podcasts have
        val order = (uuids + uiState.pocketPodcastOrder).distinct()
        saveStringListPref(pocketPodcastOrderKey(uiState.activePocketAccountId), order)
        updateOnMain { it.copy(pocketPodcastOrder = order) }
    }

    private fun pocketPodcastOrderKey(accountId: String) = "pocket_podcast_order_${accountId.trim()}"

    /** Fetched after Pocket Casts is on the screen, so that a slow service never holds it back. */
    private fun loadExtraPodcasts(mac: String, force: Boolean) = submitSlowLookup {
        val extra = runCatching { rpc.fetchExtraPodcasts(mac, force) ?: ExtraPodcasts() }.getOrNull() ?: return@submitSlowLookup
        updateOnMain { if (it.selectedMac.equals(mac, ignoreCase = true)) it.copy(extraPodcasts = extra) else it }
    }

    private fun openExtraPodcast(sub: PocketSubscription) {
        val mac = uiState.selectedMac.ifBlank { return }
        updateOnMain {
            it.copy(
                selectedPocketSub = sub,
                pocketSubEpisodes = emptyList(),
                pocketPodcastDetail = PocketPodcastDetail(
                    uuid = sub.uuid,
                    title = sub.title,
                    author = sub.author,
                    description = "",
                    category = "",
                    episodeFrequency = "",
                    imagePath = sub.imagePath.orEmpty(),
                    subscribed = true,
                    defaultSort = PocketSortOrder.NEWEST,
                    totalEpisodes = 0,
                    unfilteredTotal = 0,
                    offset = 0,
                    limit = EXTRA_EPISODES_PAGE,
                    sort = PocketSortOrder.NEWEST,
                    hasMore = false,
                    episodes = emptyList()
                ),
                isPocketPodcastLoading = true,
                isPocketPodcastLoadingMore = false,
                pocketPodcastError = null,
                selectedPocketEpisode = null
            )
        }
        if (lastTunnelConnected) fetchExtraEpisodes(mac, sub, offset = 0)
    }

    private fun loadMoreExtraEpisodes(detail: PocketPodcastDetail) {
        val mac = uiState.selectedMac.ifBlank { return }
        updateOnMain { it.copy(isPocketPodcastLoadingMore = true, pocketPodcastError = null) }
        val sub = PocketSubscription(detail.uuid, detail.title, detail.author, detail.imagePath.ifBlank { null })
        fetchExtraEpisodes(mac, sub, offset = detail.offset + detail.limit)
    }

    private fun fetchExtraEpisodes(mac: String, sub: PocketSubscription, offset: Int) = submitSlowLookup {
        val page = runCatching { rpc.fetchExtraPodcastEpisodes(mac, sub, offset, EXTRA_EPISODES_PAGE) }
        updateOnMain { cur ->
            val detail = cur.pocketPodcastDetail
            if (detail?.uuid != sub.uuid) return@updateOnMain cur
            val done = cur.copy(isPocketPodcastLoading = false, isPocketPodcastLoadingMore = false)
            page.fold(
                onSuccess = { next ->
                    val merged = ((if (offset == 0) emptyList() else detail.episodes) + next.items).distinctBy { it.uuid }
                    done.copy(
                        pocketPodcastDetail = detail.copy(
                            episodes = merged,
                            offset = offset,
                            hasMore = next.hasMore && next.items.isNotEmpty()
                        ),
                        pocketPodcastError = null
                    )
                },
                onFailure = { done.copy(pocketPodcastError = pocketErrorMessage(it)) }
            )
        }
    }

    fun reloadExtraPodcast() {
        openExtraPodcast(uiState.selectedPocketSub?.takeIf { ExtraPodcasts.isExtra(it.uuid) } ?: return)
    }

    private fun playExtraEpisode(mac: String, ep: PocketEpisode, startPosSec: Int?) {
        ioExecutor.execute {
            runAction(appContext.getString(R.string.ctrl_toast_starting_quoted, ep.title)) {
                ensurePhonePlayerReadyIfSelected(mac)
                rpc.playExtraEpisode(mac, ep, startPosSec)
                updateOnMain { it.copy(undoPosSec = null, showNowPlaying = true) }
                refreshBoardAndStatus(mac)
            }
        }
    }

    private fun ensurePocketLoaded(force: Boolean, targetMac: String = uiState.selectedMac) {
        val mac = targetMac.ifBlank { return }
        updateOnMain { withPocketLoadingIfEmpty(it) }
        val savedChoice = prefs.getString("pocket_acc_${mac.trim().lowercase()}", "").orEmpty()
        rpc.setPreferredPocketAccountForMac(mac, savedChoice)
        val accounts = runCatching { rpc.fetchPocketAccounts() }.getOrElse { emptyList() }
        val resolvedAcc = runCatching { rpc.resolvePocketAccount(mac) }.getOrDefault("")
        val boardLocked = rpc.hasBoardLockedPocketAccount(mac)
        if (resolvedAcc.isEmpty() && accounts.size > 1) {
            updateOnMain {
                it.copy(
                    pocketAccounts = accounts,
                    activePocketAccountId = "",
                    isPocketAccountBoardLocked = false,
                    needsPocketAccountSelection = true,
                    pocketRightsAllowed = false,
                    pocketSubscriptions = emptyList(),
                    pocketEpisodes = emptyList(),
                    pocketHasPlus = false,
                    pocketFolders = emptyList(),
                    pocketRootPodcasts = emptyList(),
                    pocketPlaylists = emptyList(),
                    isPocketLoading = false,
                    pocketPlaylistsLoading = false
                )
            }
            return
        }
        val rightsAllowed = if (resolvedAcc.isNotBlank()) {
            runCatching { rpc.fetchPocketRightsAllowed(mac) }.getOrDefault(false)
        } else {
            false
        }
        val canExplore = uiState.pocketExploreSupported && rightsAllowed && resolvedAcc.isNotBlank()
        val canLibrary = uiState.pocketLibrarySupported && rightsAllowed && resolvedAcc.isNotBlank()
        val effectiveTab = when {
            uiState.pocketTab == "discover" && !canExplore -> "subs"
            uiState.pocketTab in POCKET_LIBRARY_TABS && !canLibrary -> "subs"
            else -> uiState.pocketTab
        }
        updateOnMain {
            it.copy(
                pocketAccounts = if (accounts.isNotEmpty()) accounts else it.pocketAccounts,
                activePocketAccountId = resolvedAcc,
                pocketPodcastOrder = loadStringListPref(pocketPodcastOrderKey(resolvedAcc)),
                isPocketAccountBoardLocked = boardLocked,
                needsPocketAccountSelection = false,
                pocketRightsAllowed = rightsAllowed,
                pocketTab = effectiveTab
            )
        }
        if (effectiveTab == "discover") {
            if (!force && mac.equals(pocketLoadedForMac, ignoreCase = true) && uiState.pocketDiscoverIndex != null) return
            updateOnMain { it.copy(isPocketDiscoverLoading = true, isPocketLoading = false, pocketDiscoverError = null) }
            try {
                val index = rpc.fetchPocketDiscover(mac = mac)
                pocketLoadedForMac = mac
                updateOnMain {
                    it.copy(
                        pocketDiscoverIndex = index,
                        isPocketDiscoverLoading = false,
                        isPocketLoading = false,
                        pocketDiscoverError = null
                    )
                }
            } catch (e: Throwable) {
                val errMsg = pocketErrorMessage(e)
                updateOnMain {
                    it.copy(
                        isPocketDiscoverLoading = false,
                        isPocketLoading = false,
                        pocketDiscoverError = errMsg
                    )
                }
            }
            return
        }
        if (effectiveTab == "playlists") {
            if (!force && mac.equals(pocketLoadedForMac, ignoreCase = true) && uiState.pocketPlaylists.isNotEmpty()) return
            updateOnMain { it.copy(pocketPlaylistsLoading = true, isPocketLoading = false, pocketPlaylistsError = null) }
            try {
                val playlists = rpc.fetchPocketPlaylists(mac)
                pocketLoadedForMac = mac
                updateOnMain {
                    it.copy(
                        pocketPlaylists = playlists,
                        pocketPlaylistsLoading = false,
                        isPocketLoading = false,
                        pocketPlaylistsError = null
                    )
                }
            } catch (e: Throwable) {
                val errMsg = pocketErrorMessage(e)
                updateOnMain {
                    it.copy(
                        pocketPlaylistsLoading = false,
                        isPocketLoading = false,
                        pocketPlaylistsError = errMsg
                    )
                }
            }
            return
        }
        if (effectiveTab == "subs") {
            if (!force && mac.equals(pocketLoadedForMac, ignoreCase = true) && uiState.pocketSubscriptions.isNotEmpty()) {
                updateOnMain { it.copy(isPocketLoading = false) }
                return
            }
            updateOnMain { it.copy(isPocketLoading = true, pocketError = null) }
            loadExtraPodcasts(mac, force)
            try {
                val subs = rpc.fetchPocketSubscriptions(mac)
                val foldersOverview = if (canLibrary) {
                    runCatching { rpc.fetchPocketFolders(mac) }.getOrNull()
                } else {
                    null
                }
                pocketLoadedForMac = mac
                updateOnMain {
                    it.copy(
                        pocketSubscriptions = subs,
                        pocketHasPlus = foldersOverview?.hasPlus ?: if (canLibrary) it.pocketHasPlus else false,
                        pocketFolders = foldersOverview?.folders ?: if (canLibrary) it.pocketFolders else emptyList(),
                        pocketRootPodcasts = foldersOverview?.rootPodcasts ?: if (canLibrary) it.pocketRootPodcasts else emptyList(),
                        isPocketLoading = false,
                        pocketError = null
                    )
                }
            } catch (e: Throwable) {
                val errMsg = pocketErrorMessage(e)
                updateOnMain {
                    it.copy(isPocketLoading = false, pocketError = errMsg)
                }
            }
            return
        }
        if (!force && mac.equals(pocketLoadedForMac, ignoreCase = true) && uiState.pocketEpisodes.isNotEmpty()) {
            updateOnMain { it.copy(isPocketLoading = false) }
            return
        }
        updateOnMain { it.copy(isPocketLoading = true, pocketListLoadingMore = false, pocketError = null) }
        try {
            val page = rpc.fetchPocketListPage(mac = mac, tab = effectiveTab, offset = 0, limit = 80)
            pocketLoadedForMac = mac
            updateOnMain {
                it.copy(
                    pocketEpisodes = page.items,
                    pocketListHasMore = page.hasMore,
                    pocketListLoadingMore = false,
                    isPocketLoading = false,
                    pocketError = null
                )
            }
        } catch (e: Throwable) {
            val errMsg = pocketErrorMessage(e)
            updateOnMain {
                it.copy(
                    isPocketLoading = false,
                    pocketListLoadingMore = false,
                    pocketError = errMsg
                )
            }
        }
    }

    private fun ensurePhonePlayerReadyIfSelected(mac: String, forPlay: Boolean = true) {
        val phoneMac = phoneVirtualMacProvider()
        if (phoneMac.isBlank() || !mac.equals(phoneMac, ignoreCase = true)) return
        if (forPlay) onPhonePlayRequested()
        if (isPhonePlayerEnabledProvider() &&
            uiState.players.any { it.id.equals(mac, ignoreCase = true) && it.connected }
        ) {
            return
        }
        if (!isPhonePlayerEnabledProvider()) {
            mainHandler.post { onEnablePhonePlayerForPlay() }
        }
        val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(3_000L)
        while (System.nanoTime() < deadline) {
            val connected = runCatching {
                rpc.fetchPlayers().any { it.id.equals(mac, ignoreCase = true) && it.connected }
            }.getOrDefault(false)
            if (isPhonePlayerEnabledProvider() && connected) {
                break
            }
            runCatching { Thread.sleep(150L) }
        }
    }

    // ---------- Beta 9: Streaming Preferences, EPG, Music Info, Transport & Sync ----------

    fun setPreferredStreamingService(service: PreferredStreamingService) {
        prefs.edit().putString(PREF_STREAMING_SERVICE, service.wireValue).apply()
        updateOnMain {
            it.copy(
                preferredStreamingService = service,
                toastMessage = appContext.getString(R.string.ctrl_b9_toast_pref_service_saved, service.displayName)
            )
        }
    }

    /**
     * Unified click-navigation handler for tapping the Now Playing title:
     * - Music -> open Album
     * - Radio (NRK Live / internet radio) -> open Channel EPG & podcasts sheet
     * - Podcast / Audiobook -> open Podcast/Series content page
     */
    fun onNowPlayingTitleClick() {
        val np = uiState.nowPlaying
        when {
            np.source == "nrk_live" || (np.source == "music" && np.isLiveRadioSong) -> {
                openCurrentPodcastOrChannelPage()
            }
            LyrionFormatters.isSpokenWordSource(np.source) -> {
                openCurrentPodcastOrChannelPage()
            }
            else -> openNowPlayingAlbum()
        }
    }

    /**
     * Unified click-navigation handler for tapping the Now Playing artist:
     * - Music -> open Artist discography
     * - Radio with live song artist -> search artist in preferred streaming service
     * - Podcast with live song artist -> search artist in preferred streaming service, else open Podcast/Series page
     */
    fun onNowPlayingArtistClick() {
        val np = uiState.nowPlaying
        val liveArtist = np.liveSongArtist.ifBlank { np.liveMusicArtist }.trim()
        when {
            np.source == "nrk_live" || (np.source == "music" && np.isLiveRadioSong) -> {
                if (liveArtist.isNotBlank()) {
                    openArtistInPreferredStreamingService(liveArtist)
                } else {
                    openCurrentPodcastOrChannelPage()
                }
            }
            np.source == "pocket" || np.source == "nrk_prog" || np.source == "podcast" -> {
                val seriesTitle = np.podcastTitle.ifBlank { np.album.ifBlank { np.subtitle } }.trim()
                val distinctArtist = when {
                    np.isLiveRadioSong && liveArtist.isNotBlank() -> liveArtist
                    np.artist.isNotBlank() &&
                        !np.artist.equals(seriesTitle, ignoreCase = true) &&
                        !np.artist.equals(np.subtitle, ignoreCase = true) &&
                        !np.artist.equals(np.channel, ignoreCase = true) &&
                        !np.artist.equals(np.channelId, ignoreCase = true) -> np.artist.trim()
                    else -> ""
                }
                if (distinctArtist.isNotBlank()) {
                    openArtistInPreferredStreamingService(distinctArtist)
                } else {
                    openCurrentPodcastOrChannelPage()
                }
            }
            np.source == "storytel" -> openCurrentPodcastOrChannelPage()
            else -> openNowPlayingArtist()
        }
    }

    /** Opens the active podcast series page, Storytel tab, or NRK channel EPG & podcasts sheet. */
    fun openCurrentPodcastOrChannelPage() {
        val np = uiState.nowPlaying
        when (np.source) {
            "nrk_live" -> {
                val chId = np.channelId.ifBlank { np.channel }.trim()
                val existing = uiState.nrkChannels.firstOrNull { it.id.equals(chId, ignoreCase = true) }
                val channel = existing ?: NrkChannel(
                    id = chId.ifBlank { "p1" },
                    name = np.channelName.ifBlank { np.liveChannelName.ifBlank { np.title } },
                    tag = "",
                    imagePath = np.artworkPath,
                    currentProgram = np.epgShowTitle.ifBlank { np.liveProgramTitle },
                    currentTimeRange = np.epgTimeRange,
                    imageUrl = np.artworkPath
                )
                openNrkChannelDetail(channel)
            }
            "nrk_prog" -> {
                updateOnMain { it.copy(showNowPlaying = false, showTrackInfoSheet = false, activeTab = RoonTab.NRK) }
                val slug = np.channelId.ifBlank { np.channel }.trim()
                if (slug.isNotBlank()) {
                    openNrkSeries(slug, np.podcastTitle.ifBlank { np.artist.ifBlank { np.title } })
                } else {
                    searchNrk(np.artist.ifBlank { np.title })
                }
            }
            "pocket" -> {
                updateOnMain { it.copy(showNowPlaying = false, showTrackInfoSheet = false, activeTab = RoonTab.PODKASTER) }
                val podUuid = resolveActivePocketPodcastUuid(np)
                val podTitle = np.podcastTitle.ifBlank { np.subtitle }.trim()
                if (podUuid.isNotBlank()) {
                    openPocketPodcast(
                        uuid = podUuid,
                        title = podTitle,
                        imagePath = np.artworkPath.orEmpty(),
                        subscribedHint = true
                    )
                } else if (lastTunnelConnected && podTitle.isNotBlank()) {
                    ioExecutor.execute {
                        ensurePocketLoaded(force = false)
                        val matched = uiState.pocketSubscriptions.firstOrNull {
                            it.title.equals(podTitle, ignoreCase = true) ||
                                it.title.contains(podTitle, ignoreCase = true)
                        }
                        if (matched != null) {
                            openPocketSubscription(matched)
                        }
                    }
                }
            }
            "podcast" -> {
                updateOnMain { it.copy(showNowPlaying = false, showTrackInfoSheet = false, activeTab = RoonTab.PODKASTER) }
                if (ExtraPodcasts.isExtra(np.podcastUuid)) {
                    openPocketSubscription(
                        uiState.extraPodcasts.podcasts.firstOrNull { it.uuid == np.podcastUuid }
                            ?: PocketSubscription(
                                uuid = np.podcastUuid,
                                title = np.podcastTitle,
                                author = "",
                                imagePath = np.artworkPath,
                                serviceName = np.badge
                            )
                    )
                }
            }
            "storytel" -> {
                updateOnMain { it.copy(showNowPlaying = false, showTrackInfoSheet = false) }
                if (uiState.hasStorytel) {
                    selectTab(RoonTab.STORYTEL)
                }
            }
            else -> {
                if (np.isLiveRadioSong) {
                    val isRp = np.trackUrl.startsWith("radioparadise://", ignoreCase = true) ||
                        np.badge.equals("Radio Paradise", ignoreCase = true) ||
                        np.channelName.contains("Radio Paradise", ignoreCase = true)
                    val rpApp = if (isRp) {
                        uiState.musicApps.firstOrNull {
                            it.cmd.equals("radioparadise", ignoreCase = true) ||
                                it.name.contains("Radio Paradise", ignoreCase = true)
                        }
                    } else {
                        null
                    }
                    if (isRp) {
                        val cmd = rpApp?.cmd ?: "radioparadise"
                        updateOnMain {
                            it.copy(
                                activeTab = RoonTab.MUSIKK_TIDAL,
                                showNowPlaying = false,
                                showTrackInfoSheet = false
                            )
                        }
                        selectMusicApp(cmd)
                    } else {
                        openNrkRadioBrowse()
                    }
                } else {
                    openNowPlayingArtist()
                }
            }
        }
    }

    fun openNrkChannelDetail(channel: NrkChannel) {
        updateOnMain {
            it.copy(
                nrkChannelDetailOpen = true,
                nrkChannelDetailChannel = channel,
                nrkChannelDetailSchedule = emptyList(),
                nrkChannelDetailLoading = true
            )
        }
        ioExecutor.execute {
            val schedule = runCatching { rpc.fetchNrkChannelSchedule(channel.id) }.getOrElse { emptyList() }
            updateOnMain { cur ->
                if (!cur.nrkChannelDetailOpen || cur.nrkChannelDetailChannel?.id != channel.id) {
                    return@updateOnMain cur
                }
                cur.copy(
                    nrkChannelDetailSchedule = schedule,
                    nrkChannelDetailLoading = false
                )
            }
            if (uiState.nrkForYouItems.isEmpty() && lastTunnelConnected) {
                runCatching { ensureNrkLoaded() }
            }
        }
    }

    fun closeNrkChannelDetail() {
        updateOnMain {
            it.copy(
                nrkChannelDetailOpen = false,
                nrkChannelDetailLoading = false
            )
        }
    }

    fun openNrkPodcast(item: NrkPodcast) {
        updateOnMain {
            it.copy(
                nrkChannelDetailOpen = false,
                showNowPlaying = false,
                activeTab = RoonTab.NRK
            )
        }
        val ref = if (item.kind == "series") "serie:${item.id}" else item.id
        openNrkSeries(ref, item.title)
    }

    fun openMusicInformation(
        artist: String = "",
        album: String = "",
        track: String = "",
        trackId: String = "",
        playlistIndex: Int? = null
    ) {
        val np = uiState.nowPlaying
        val useNowPlayingFallback = artist.isBlank() &&
            album.isBlank() &&
            track.isBlank() &&
            trackId.isBlank() &&
            playlistIndex == null
        val effArtist = if (useNowPlayingFallback) {
            np.liveSongArtist.ifBlank { np.artist }.trim()
        } else {
            artist.trim()
        }
        val effAlbum = if (useNowPlayingFallback) np.album.trim() else album.trim()
        val effTrack = if (useNowPlayingFallback) {
            np.liveSongTitle.ifBlank { np.title }.trim()
        } else {
            track.trim()
        }
        val effTrackId = if (useNowPlayingFallback) np.trackId.trim() else trackId.trim()
        val effIdx = if (useNowPlayingFallback) {
            if (np.queueIndex > 0) np.queueIndex - 1 else null
        } else {
            playlistIndex
        }
        musicInfoTrackId = effTrackId
        musicInfoPlaylistIndex = effIdx
        // Answers for information that was opened earlier are dropped.
        val seq = musicInfoSeq.incrementAndGet()
        musicInfoSubmenuSeq.incrementAndGet()
        val parts = if (lastTunnelConnected) MusicInfoPart.entries.toSet() else emptySet()

        updateOnMain {
            it.copy(
                musicInfoSheetOpen = true,
                musicInfoLoading = false,
                musicInfoBundle = MusicInfoBundle(
                    artistName = effArtist,
                    albumTitle = effAlbum,
                    trackTitle = effTrack,
                    pendingParts = parts
                ),
                musicInfoSubmenuStack = emptyList(),
                nowPlayingMoreSheetOpen = false
            )
        }
        if (parts.isEmpty()) return
        val mac = resolveBrowseMac()
        for (part in parts) {
            submitSlowLookup {
                if (musicInfoSeq.get() != seq) return@submitSlowLookup
                val loaded = runCatching {
                    rpc.fetchMusicInfoPart(
                        part = part,
                        playerId = mac,
                        artist = effArtist,
                        album = effAlbum,
                        track = effTrack,
                        trackId = effTrackId,
                        playlistIndex = effIdx
                    )
                }.getOrElse { MusicInfoBundle() }
                updateOnMain { cur ->
                    val bundle = cur.musicInfoBundle
                    if (musicInfoSeq.get() != seq || bundle == null) {
                        cur
                    } else {
                        cur.copy(musicInfoBundle = bundle.withPart(part, loaded))
                    }
                }
            }
        }
    }

    private fun submitSlowLookup(task: () -> Unit) {
        runCatching { slowLookupExecutor.execute(task) }
    }

    fun closeMusicInformation() {
        musicInfoSeq.incrementAndGet()
        musicInfoSubmenuSeq.incrementAndGet()
        updateOnMain {
            it.copy(
                musicInfoSheetOpen = false,
                musicInfoLoading = false,
                musicInfoSubmenuStack = emptyList()
            )
        }
    }

    fun openMusicInfoTrackSubmenu(item: OpmlItem) {
        if (!lastTunnelConnected || item.id.isBlank()) return
        val mac = resolveBrowseMac()
        val seq = musicInfoSubmenuSeq.incrementAndGet()
        updateOnMain { it.copy(musicInfoLoading = true) }
        submitSlowLookup {
            val children = runCatching {
                rpc.browseTrackInfoSubmenu(
                    playerId = mac,
                    itemId = item.id,
                    trackId = musicInfoTrackId,
                    playlistIndex = musicInfoPlaylistIndex
                )
            }.getOrElse { emptyList() }
            updateOnMain { cur ->
                if (!cur.musicInfoSheetOpen || musicInfoSubmenuSeq.get() != seq) return@updateOnMain cur
                cur.copy(
                    musicInfoLoading = false,
                    musicInfoSubmenuStack = cur.musicInfoSubmenuStack + (item.name to children)
                )
            }
        }
    }

    fun popMusicInfoTrackSubmenu() {
        musicInfoSubmenuSeq.incrementAndGet()
        updateOnMain { cur ->
            cur.copy(
                musicInfoLoading = false,
                musicInfoSubmenuStack = cur.musicInfoSubmenuStack.dropLast(1)
            )
        }
    }

    fun openSleepTimerSheet() {
        updateOnMain { it.copy(sleepTimerSheetOpen = true, nowPlayingMoreSheetOpen = false) }
    }

    fun closeSleepTimerSheet() {
        updateOnMain { it.copy(sleepTimerSheetOpen = false) }
    }

    fun setSleepTimer(minutes: Int) {
        val mac = uiState.selectedMac.ifBlank { return }
        val safeMinutes = minutes.coerceAtLeast(0)
        val seconds = safeMinutes * 60
        val toast = if (safeMinutes > 0) {
            appContext.getString(R.string.ctrl_b9_toast_sleep_set, safeMinutes)
        } else {
            appContext.getString(R.string.ctrl_b9_toast_sleep_cancelled)
        }
        updateOnMain { cur ->
            cur.copy(
                sleepTimerSheetOpen = false,
                nowPlaying = cur.nowPlaying.copy(
                    sleepRemainingSec = seconds,
                    sleepSecondsRemaining = seconds
                ),
                toastMessage = toast
            )
        }
        transportExecutor.execute {
            runCatching {
                rpc.setSleepTimer(mac, seconds)
                refreshStatusOnly(mac)
            }
        }
    }

    fun openNowPlayingMoreSheet() {
        updateOnMain { it.copy(nowPlayingMoreSheetOpen = true) }
    }

    fun closeNowPlayingMoreSheet() {
        updateOnMain { it.copy(nowPlayingMoreSheetOpen = false) }
    }

    /**
     * Resolves the Pocket Casts `podcast_uuid` for an active Now Playing snapshot when `trm session`
     * omits `podcast_uuid`, falling back to cached episode lists/details or subscription title matching.
     */
    fun resolveActivePocketPodcastUuid(np: NowPlayingState = uiState.nowPlaying): String {
        np.podcastUuid.trim().takeIf { it.isNotEmpty() }?.let { return it }
        val state = uiState
        val epUuid = np.pocketEpisodeUuid.trim()
        if (epUuid.isNotEmpty()) {
            state.pocketEpisodes.firstOrNull { it.uuid == epUuid }
                ?.podcastUuid?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
            state.pocketEpisodeDetails?.takeIf { it.uuid == epUuid }
                ?.podcastUuid?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
            state.selectedPocketEpisode?.takeIf { it.uuid == epUuid }
                ?.podcastUuid?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
            state.pocketSubEpisodes.firstOrNull { it.uuid == epUuid }
                ?.podcastUuid?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
            state.pocketPodcastDetail?.episodes?.firstOrNull { it.uuid == epUuid }
                ?.podcastUuid?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
            state.pocketActivePlaylist?.episodes?.firstOrNull { it.uuid == epUuid }
                ?.podcastUuid?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
            state.pocketSearchResults?.episodes?.firstOrNull { it.uuid == epUuid }
                ?.podcastUuid?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
            pocketPodcastUuidByEpisodeUuid[epUuid]?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
        }
        val podTitle = np.podcastTitle.ifBlank { np.subtitle }.trim()
        if (podTitle.isNotEmpty()) {
            val allSubs = state.pocketSubscriptions + state.pocketRootPodcasts
            allSubs.firstOrNull { it.title.trim().equals(podTitle, ignoreCase = true) }
                ?.uuid?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
            allSubs.firstOrNull { it.title.contains(podTitle, ignoreCase = true) }
                ?.uuid?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
        }
        return ""
    }

    private fun resolvePocketPodcastUuidWithServerFallback(mac: String, np: NowPlayingState): String {
        val local = resolveActivePocketPodcastUuid(np)
        if (local.isNotEmpty()) return local
        val podTitle = np.podcastTitle.ifBlank { np.subtitle }.trim()
        if (lastTunnelConnected && mac.isNotBlank() && podTitle.isNotEmpty() && uiState.pocketSubscriptions.isEmpty()) {
            val subs = runCatching { rpc.fetchPocketSubscriptions(mac) }.getOrNull().orEmpty()
            if (subs.isNotEmpty()) {
                val matched = subs.firstOrNull { it.title.trim().equals(podTitle, ignoreCase = true) }
                    ?: subs.firstOrNull { it.title.contains(podTitle, ignoreCase = true) }
                if (matched != null && matched.uuid.isNotBlank()) {
                    val epUuid = np.pocketEpisodeUuid.trim()
                    if (epUuid.isNotEmpty()) {
                        pocketPodcastUuidByEpisodeUuid[epUuid] = matched.uuid.trim()
                    }
                    return matched.uuid.trim()
                }
            }
        }
        return ""
    }

    private fun findCachedPocketEpisodeForNowPlaying(np: NowPlayingState): PocketEpisode? {
        val epUuid = np.pocketEpisodeUuid.trim()
        if (epUuid.isEmpty()) return null
        val state = uiState
        return state.pocketEpisodes.firstOrNull { it.uuid == epUuid }
            ?: state.selectedPocketEpisode?.takeIf { it.uuid == epUuid }
            ?: state.pocketSubEpisodes.firstOrNull { it.uuid == epUuid }
            ?: state.pocketPodcastDetail?.episodes?.firstOrNull { it.uuid == epUuid }
            ?: state.pocketActivePlaylist?.episodes?.firstOrNull { it.uuid == epUuid }
    }

    fun openNowPlayingShowNotes() {
        val np = uiState.nowPlaying
        val mac = uiState.selectedMac
        val requestedEpUuid = np.pocketEpisodeUuid.trim()
        val staleOrMissingDetails = uiState.pocketEpisodeDetails?.uuid != requestedEpUuid
        val shouldFetchPocketNotes = staleOrMissingDetails &&
            lastTunnelConnected &&
            mac.isNotBlank() &&
            np.source == "pocket" &&
            requestedEpUuid.isNotEmpty()

        updateOnMain { cur ->
            val clearStale = cur.pocketEpisodeDetails?.uuid != requestedEpUuid
            cur.copy(
                nowPlayingShowNotesOpen = true,
                nowPlayingMoreSheetOpen = false,
                pocketEpisodeDetails = if (clearStale) null else cur.pocketEpisodeDetails,
                nowPlayingShowNotesLoading = if (clearStale) shouldFetchPocketNotes else false
            )
        }

        if (shouldFetchPocketNotes) {
            ioExecutor.execute {
                val resolvedPodUuid = resolvePocketPodcastUuidWithServerFallback(mac, np)
                val details = runCatching {
                    rpc.fetchPocketEpisodeDetails(
                        mac = mac,
                        podcastUuid = resolvedPodUuid,
                        episodeUuid = requestedEpUuid
                    )
                }.getOrNull()
                if (details != null && details.podcastUuid.isNotBlank()) {
                    pocketPodcastUuidByEpisodeUuid[requestedEpUuid] = details.podcastUuid.trim()
                }
                if (details?.starred != null) {
                    lastPocketStarCheckedUuid = requestedEpUuid
                    lastPocketStarCheckedState = details.starred
                }
                updateOnMain { cur ->
                    if (cur.nowPlaying.pocketEpisodeUuid.trim() != requestedEpUuid) {
                        return@updateOnMain cur
                    }
                    val updatedNp = if (details != null) {
                        cur.nowPlaying.copy(
                            podcastUuid = cur.nowPlaying.podcastUuid.ifBlank {
                                details.podcastUuid.ifBlank { resolvedPodUuid }
                            },
                            isFavorite = details.starred ?: cur.nowPlaying.isFavorite
                        )
                    } else {
                        cur.nowPlaying
                    }
                    cur.copy(
                        nowPlaying = updatedNp,
                        pocketEpisodeDetails = details ?: cur.pocketEpisodeDetails,
                        nowPlayingShowNotesLoading = false
                    )
                }
            }
        }
    }

    fun closeNowPlayingShowNotes() {
        updateOnMain { it.copy(nowPlayingShowNotesOpen = false, nowPlayingShowNotesLoading = false) }
    }

    /** Adds the currently playing Pocket Casts episode to Up Next (`play_next` or `play_last`). */
    fun queueNowPlayingPocket(playNext: Boolean) {
        val mac = uiState.selectedMac.ifBlank { return }
        val np = uiState.nowPlaying
        val epUuid = np.pocketEpisodeUuid.trim()
        if (np.source != "pocket" || epUuid.isEmpty() || !lastTunnelConnected) return
        val op = if (playNext) PocketUpNextOp.PLAY_NEXT else PocketUpNextOp.PLAY_LAST
        val cachedEp = findCachedPocketEpisodeForNowPlaying(np)
        val cachedDetails = uiState.pocketEpisodeDetails?.takeIf { it.uuid == epUuid }

        ioExecutor.execute {
            try {
                val resolvedPodUuid = resolvePocketPodcastUuidWithServerFallback(mac, np)
                val targetEp = (cachedEp ?: PocketEpisode(
                    uuid = epUuid,
                    podcastUuid = resolvedPodUuid,
                    title = np.title.takeUnless { NowPlayingState.isIdleTitle(it) }.orEmpty(),
                    podcastTitle = np.podcastTitle.ifBlank { np.subtitle },
                    url = np.trackUrl,
                    posSec = np.posSec,
                    durationSec = np.durationSec,
                    imagePath = np.artworkPath,
                    published = cachedDetails?.published.orEmpty(),
                    starred = np.isFavorite
                )).let { base ->
                    if (base.podcastUuid.isBlank() && resolvedPodUuid.isNotBlank()) {
                        base.copy(podcastUuid = resolvedPodUuid)
                    } else {
                        base
                    }
                }

                val ok = rpc.mutatePocketUpNext(
                    mac = mac,
                    op = op,
                    ep = targetEp,
                    episodeUuid = epUuid
                )
                if (!ok) {
                    updateOnMain {
                        it.copy(toastMessage = appContext.getString(R.string.ctrl_b9_toast_pocket_queue_failed))
                    }
                    return@execute
                }
                val toast = if (playNext) {
                    appContext.getString(R.string.ctrl_toast_pocket_play_next)
                } else {
                    appContext.getString(R.string.ctrl_toast_pocket_play_last)
                }
                val refreshedUpNext = if (uiState.pocketTab == "up_next") {
                    runCatching { rpc.fetchPocketListPage(mac, "up_next", offset = 0, limit = 80) }.getOrNull()
                } else {
                    null
                }
                updateOnMain { cur ->
                    cur.copy(
                        pocketEpisodes = if (cur.pocketTab == "up_next" && refreshedUpNext != null) {
                            refreshedUpNext.items
                        } else {
                            cur.pocketEpisodes
                        },
                        pocketListHasMore = if (cur.pocketTab == "up_next" && refreshedUpNext != null) {
                            refreshedUpNext.hasMore
                        } else {
                            cur.pocketListHasMore
                        },
                        toastMessage = toast
                    )
                }
            } catch (e: Throwable) {
                val errMsg = e.message?.takeIf { it.isNotBlank() }
                    ?: appContext.getString(R.string.ctrl_b9_toast_pocket_queue_failed)
                updateOnMain { it.copy(toastMessage = errMsg) }
            }
        }
    }

    fun toggleShuffle() {
        val mac = uiState.selectedMac.ifBlank { return }
        val nextMode = (uiState.nowPlaying.shuffleMode + 1) % 3
        updateOnMain { cur -> cur.copy(nowPlaying = cur.nowPlaying.copy(shuffleMode = nextMode)) }
        transportExecutor.execute {
            runCatching {
                rpc.setShuffle(mac, nextMode)
                refreshStatusOnly(mac)
            }
        }
    }

    fun toggleRepeat() {
        val mac = uiState.selectedMac.ifBlank { return }
        val nextMode = (uiState.nowPlaying.repeatMode + 1) % 3
        updateOnMain { cur -> cur.copy(nowPlaying = cur.nowPlaying.copy(repeatMode = nextMode)) }
        transportExecutor.execute {
            runCatching {
                rpc.setRepeat(mac, nextMode)
                refreshStatusOnly(mac)
            }
        }
    }

    fun toggleFavorite() {
        val mac = uiState.selectedMac.ifBlank { return }
        val np = uiState.nowPlaying
        val wasFav = np.isFavorite
        val optimisticFav = !wasFav

        if (np.source == "pocket") {
            val epUuid = np.pocketEpisodeUuid.trim()
            if (epUuid.isEmpty()) return
            favoriteMutationGen.incrementAndGet()
            lastPocketStarCheckedUuid = epUuid
            lastPocketStarCheckedState = optimisticFav
            updateOnMain { cur ->
                cur.copy(nowPlaying = cur.nowPlaying.copy(isFavorite = optimisticFav))
            }
            transportExecutor.execute {
                try {
                    val resolvedPodUuid = resolvePocketPodcastUuidWithServerFallback(mac, np)
                    val res = rpc.setPocketEpisodeState(
                        mac = mac,
                        podcastUuid = resolvedPodUuid,
                        episodeUuid = epUuid,
                        starred = optimisticFav,
                        durationSec = np.durationSec
                    )
                    if (!res.ok) {
                        lastPocketStarCheckedUuid = epUuid
                        lastPocketStarCheckedState = wasFav
                        updateOnMain { cur ->
                            val revertedNp = if (cur.nowPlaying.pocketEpisodeUuid.trim() == epUuid) {
                                cur.nowPlaying.copy(isFavorite = wasFav)
                            } else {
                                cur.nowPlaying
                            }
                            cur.copy(
                                nowPlaying = revertedNp,
                                toastMessage = appContext.getString(R.string.ctrl_b9_toast_pocket_star_failed)
                            )
                        }
                        return@execute
                    }
                    val newStarred = res.starred
                    lastPocketStarCheckedUuid = epUuid
                    lastPocketStarCheckedState = newStarred
                    if (res.podcastUuid.isNotBlank()) {
                        pocketPodcastUuidByEpisodeUuid[epUuid] = res.podcastUuid.trim()
                    }
                    val toast = if (newStarred) {
                        appContext.getString(R.string.ctrl_toast_pocket_starred)
                    } else {
                        appContext.getString(R.string.ctrl_toast_pocket_unstarred)
                    }
                    fun patchStarred(item: PocketEpisode): PocketEpisode =
                        if (item.uuid == epUuid) {
                            item.copy(
                                status = if (res.status > 0) res.status else item.status,
                                starred = newStarred
                            )
                        } else {
                            item
                        }

                    updateOnMain { cur ->
                        val nextNp = if (cur.nowPlaying.source == "pocket" &&
                            cur.nowPlaying.pocketEpisodeUuid.trim() == epUuid
                        ) {
                            cur.nowPlaying.copy(
                                isFavorite = newStarred,
                                podcastUuid = cur.nowPlaying.podcastUuid.ifBlank {
                                    res.podcastUuid.ifBlank { resolvedPodUuid }
                                }
                            )
                        } else {
                            cur.nowPlaying
                        }
                        val nextDetails = cur.pocketEpisodeDetails?.let { d ->
                            if (d.uuid == epUuid) {
                                d.copy(
                                    status = if (res.status > 0) res.status else d.status,
                                    starred = newStarred
                                )
                            } else {
                                d
                            }
                        }
                        val nextSelected = cur.selectedPocketEpisode?.let(::patchStarred)
                        val nextPodcastDetail = cur.pocketPodcastDetail?.let { d ->
                            d.copy(episodes = d.episodes.map(::patchStarred))
                        }
                        val nextTabEps = cur.pocketEpisodes.map(::patchStarred).let { list ->
                            if (cur.pocketTab == "starred" && !newStarred) {
                                list.filterNot { it.uuid == epUuid }
                            } else {
                                list
                            }
                        }
                        val nextActivePlaylist = cur.pocketActivePlaylist?.let { pl ->
                            pl.copy(episodes = pl.episodes.map(::patchStarred))
                        }
                        cur.copy(
                            nowPlaying = nextNp,
                            selectedPocketEpisode = nextSelected,
                            pocketEpisodeDetails = nextDetails,
                            pocketPodcastDetail = nextPodcastDetail,
                            pocketSubEpisodes = nextPodcastDetail?.episodes ?: cur.pocketSubEpisodes.map(::patchStarred),
                            pocketEpisodes = nextTabEps,
                            pocketActivePlaylist = nextActivePlaylist,
                            toastMessage = toast
                        )
                    }
                } catch (e: Throwable) {
                    lastPocketStarCheckedUuid = epUuid
                    lastPocketStarCheckedState = wasFav
                    val errMsg = e.message?.takeIf { it.isNotBlank() }
                        ?: appContext.getString(R.string.ctrl_b9_toast_pocket_star_failed)
                    updateOnMain { cur ->
                        val revertedNp = if (cur.nowPlaying.pocketEpisodeUuid.trim() == epUuid) {
                            cur.nowPlaying.copy(isFavorite = wasFav)
                        } else {
                            cur.nowPlaying
                        }
                        cur.copy(
                            nowPlaying = revertedNp,
                            toastMessage = errMsg
                        )
                    }
                }
            }
            return
        }

        val url = np.trackUrl.trim()
        if (url.isEmpty()) return
        favoriteMutationGen.incrementAndGet()
        lastFavoriteCheckedUrl = url
        lastFavoriteCheckedState = optimisticFav
        updateOnMain { cur ->
            cur.copy(nowPlaying = cur.nowPlaying.copy(isFavorite = optimisticFav))
        }
        transportExecutor.execute {
            try {
                val newState = rpc.toggleFavorite(mac, url, np.title, wasFav)
                lastFavoriteCheckedUrl = url
                lastFavoriteCheckedState = newState
                val toast = if (newState) {
                    appContext.getString(R.string.ctrl_b9_toast_fav_added)
                } else {
                    appContext.getString(R.string.ctrl_b9_toast_fav_removed)
                }
                updateOnMain { cur ->
                    val nextNp = if (cur.nowPlaying.trackUrl.trim() == url) {
                        cur.nowPlaying.copy(isFavorite = newState)
                    } else {
                        cur.nowPlaying
                    }
                    cur.copy(
                        nowPlaying = nextNp,
                        toastMessage = toast
                    )
                }
            } catch (e: Throwable) {
                lastFavoriteCheckedUrl = url
                lastFavoriteCheckedState = wasFav
                val errMsg = e.message?.takeIf { it.isNotBlank() }
                    ?: appContext.getString(R.string.ctrl_b9_toast_fav_update_failed)
                updateOnMain { cur ->
                    val revertedNp = if (cur.nowPlaying.trackUrl.trim() == url) {
                        cur.nowPlaying.copy(isFavorite = wasFav)
                    } else {
                        cur.nowPlaying
                    }
                    cur.copy(
                        nowPlaying = revertedNp,
                        toastMessage = errMsg
                    )
                }
            }
        }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { moveQueueItem(fromIndex, toIndex) }
            return
        }
        val mac = uiState.selectedMac.ifBlank { return }
        val np = uiState.nowPlaying
        val currentTracks = np.queueTracks
        if (fromIndex == toIndex || fromIndex !in currentTracks.indices || toIndex !in currentTracks.indices) return

        val mutable = currentTracks.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        val reindexed = mutable.mapIndexed { idx, item ->
            if (item.index == idx) item else item.copy(index = idx)
        }
        val newCurZeroBased = reindexed.indexOfFirst { it.isCurrent }
        val nextTotal = maxOf(reindexed.size, np.queueTotal)
        val nextQueueIndex = when {
            newCurZeroBased >= 0 -> newCurZeroBased + 1
            np.queueIndex in 1..currentTracks.size -> {
                val oldCur = np.queueIndex - 1
                val shiftedCur = when {
                    oldCur == fromIndex -> toIndex
                    fromIndex < oldCur && toIndex >= oldCur -> oldCur - 1
                    fromIndex > oldCur && toIndex <= oldCur -> oldCur + 1
                    else -> oldCur
                }
                shiftedCur + 1
            }
            else -> np.queueIndex
        }
        uiState = uiState.copy(
            nowPlaying = np.copy(
                queueTracks = reindexed,
                queueIndex = nextQueueIndex,
                queueTotal = nextTotal
            )
        )

        val myGen = queueMutationSubmittedGen.incrementAndGet()
        transportExecutor.execute {
            try {
                runCatching { rpc.moveQueueItem(mac, fromIndex, toIndex) }
            } finally {
                queueMutationSettledGen.accumulateAndGet(myGen, ::maxOf)
                if (queueMutationSubmittedGen.get() == myGen) {
                    runCatching { refreshStatusOnly(mac) }
                }
            }
        }
    }

    fun removeQueueItem(index: Int) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { removeQueueItem(index) }
            return
        }
        val mac = uiState.selectedMac.ifBlank { return }
        val np = uiState.nowPlaying
        val currentTracks = np.queueTracks
        if (index !in currentTracks.indices) return

        val removedItem = currentTracks[index]
        val mutable = currentTracks.toMutableList()
        mutable.removeAt(index)
        val nextTotal = (np.queueTotal - 1).coerceAtLeast(mutable.size)
        val nextCurZeroBased = when {
            mutable.isEmpty() -> -1
            removedItem.isCurrent -> index.coerceAtMost(mutable.lastIndex)
            else -> mutable.indexOfFirst { it.isCurrent }
        }
        val reindexed = mutable.mapIndexed { idx, item ->
            val shouldBeCurrent = idx == nextCurZeroBased
            if (item.index == idx && item.isCurrent == shouldBeCurrent) {
                item
            } else {
                item.copy(index = idx, isCurrent = shouldBeCurrent)
            }
        }
        val nextQueueIndex = when {
            nextTotal <= 0 || reindexed.isEmpty() -> 0
            nextCurZeroBased >= 0 -> nextCurZeroBased + 1
            np.queueIndex > index + 1 -> (np.queueIndex - 1).coerceAtLeast(1)
            else -> np.queueIndex.coerceAtMost(nextTotal)
        }
        uiState = uiState.copy(
            nowPlaying = np.copy(
                queueTracks = reindexed,
                queueIndex = nextQueueIndex,
                queueTotal = nextTotal
            )
        )

        val myGen = queueMutationSubmittedGen.incrementAndGet()
        transportExecutor.execute {
            try {
                runCatching { rpc.removeQueueItem(mac, index) }
            } finally {
                queueMutationSettledGen.accumulateAndGet(myGen, ::maxOf)
                if (queueMutationSubmittedGen.get() == myGen) {
                    runCatching { refreshStatusOnly(mac) }
                }
            }
        }
    }

    fun clearQueue() {
        val mac = uiState.selectedMac.ifBlank { return }
        val myGen = queueMutationSubmittedGen.incrementAndGet()
        updateOnMain { cur ->
            cur.copy(
                showQueueSheet = false,
                nowPlaying = cur.nowPlaying.copy(
                    queueTracks = emptyList(),
                    queueIndex = 0,
                    queueTotal = 0
                ),
                toastMessage = appContext.getString(R.string.ctrl_b9_toast_queue_cleared)
            )
        }
        transportExecutor.execute {
            try {
                runCatching { rpc.clearQueue(mac) }
            } finally {
                queueMutationSettledGen.accumulateAndGet(myGen, ::maxOf)
                if (queueMutationSubmittedGen.get() == myGen) {
                    runCatching { refreshStatusOnly(mac) }
                }
            }
        }
    }

    fun syncPlayerWith(targetPlayerId: String) {
        val mac = uiState.selectedMac.ifBlank { return }
        val target = targetPlayerId.trim()
        if (target.isEmpty() || target.equals(mac, ignoreCase = true)) return
        transportExecutor.execute {
            runCatching {
                rpc.syncPlayers(mac, target)
                updateOnMain { it.copy(toastMessage = appContext.getString(R.string.ctrl_b9_toast_zones_synced)) }
                refreshStatusOnly(mac)
                refreshPlayers()
            }
        }
    }

    fun unsyncPlayer(playerId: String) {
        val target = playerId.trim().ifBlank { uiState.selectedMac }
        if (target.isEmpty()) return
        transportExecutor.execute {
            runCatching {
                rpc.unsyncPlayer(target)
                updateOnMain { it.copy(toastMessage = appContext.getString(R.string.ctrl_b9_toast_zone_unsynced)) }
                val activeMac = uiState.selectedMac
                if (activeMac.isNotBlank()) refreshStatusOnly(activeMac)
                refreshPlayers()
            }
        }
    }

    fun openStreamingServicesRoot() {
        val pref = uiState.preferredStreamingService
        val matchedApp = uiState.musicApps.firstOrNull { app ->
            app.cmd.equals(pref.lyrionCmd, ignoreCase = true) ||
                pref.appCmdHints.any { hint -> app.cmd.equals(hint, ignoreCase = true) }
        } ?: uiState.musicApps.firstOrNull {
            it.cmd != LIBRARY_APP_CMD && it.cmd != LISTEN_LATER_APP_CMD
        }
        val cmd = matchedApp?.cmd ?: pref.lyrionCmd
        updateOnMain {
            it.copy(
                activeTab = RoonTab.MUSIKK_TIDAL,
                showNowPlaying = false,
                showTrackInfoSheet = false
            )
        }
        selectMusicApp(cmd)
    }

    /** Opens the NRK tab on its primary "For deg" / "For You" view, clearing any sub-navigation. */
    fun openNrkForYou() {
        updateOnMain {
            it.copy(
                activeTab = RoonTab.NRK,
                nrkSubTab = NrkSubTab.FOR_YOU,
                nrkSeriesDetail = null,
                nrkOpenPageId = null,
                nrkOpenPageTitle = "",
                nrkPageItems = emptyList(),
                nrkSearchHits = null,
                showNowPlaying = false,
                showTrackInfoSheet = false
            )
        }
        if (!lastTunnelConnected) return
        ioExecutor.execute { ensureNrkLoaded() }
    }

    fun openNrkRadioBrowse() {
        updateOnMain {
            it.copy(
                activeTab = RoonTab.NRK,
                nrkSubTab = NrkSubTab.LIVE,
                nrkSeriesDetail = null,
                nrkSearchHits = null,
                showNowPlaying = false,
                showTrackInfoSheet = false
            )
        }
        if (!lastTunnelConnected) return
        ioExecutor.execute { ensureNrkLoaded() }
    }

    fun openArtistInPreferredStreamingService(artistName: String) {
        val clean = artistName.trim()
        if (clean.isEmpty()) return
        val service = uiState.preferredStreamingService
        if (isStreamingServiceMissing(service)) {
            showStreamingServiceMissing(service)
            return
        }
        val resolvedCmd = findStreamingApp(service)?.cmd ?: service.lyrionCmd

        updateOnMain {
            it.copy(
                activeTab = RoonTab.MUSIKK_TIDAL,
                activeMusicAppCmd = resolvedCmd,
                musicSearchQuery = clean,
                musicBreadcrumbs = emptyList(),
                musicItems = emptyList(),
                selectedAlbum = null,
                selectedArtist = null,
                isMusicLoading = true,
                showNowPlaying = false,
                showTrackInfoSheet = false,
                toastMessage = appContext.getString(
                    R.string.ctrl_b9_toast_searching_artist_in,
                    clean,
                    service.displayName
                )
            )
        }
        if (!lastTunnelConnected) {
            updateOnMain { it.copy(isMusicLoading = false) }
            return
        }
        val mac = resolveBrowseMac()
        ioExecutor.execute {
            val results = runCatching {
                rpc.searchArtistInStreamingService(service, clean, mac)
            }.getOrElse { emptyList() }

            val bestArtistFolder = results.firstOrNull {
                it.hasItems && !it.isAudio && it.name.equals(clean, ignoreCase = true)
            } ?: results.firstOrNull {
                it.hasItems && !it.isAudio && it.name.contains(clean, ignoreCase = true)
            }

            if (bestArtistFolder != null && bestArtistFolder.id.isNotBlank()) {
                val discography = runCatching {
                    rpc.browseXmlItems(mac, resolvedCmd, itemId = bestArtistFolder.id, search = null)
                }.getOrElse { emptyList() }
                if (discography.isNotEmpty()) {
                    updateOnMain {
                        if (!isArtistSearchShown(it, resolvedCmd, clean)) return@updateOnMain it
                        it.copy(
                            musicBreadcrumbs = listOf(MusicBreadcrumb(bestArtistFolder.id, bestArtistFolder.name, false)),
                            musicItems = discography,
                            isMusicLoading = false
                        )
                    }
                    return@execute
                }
            }

            updateOnMain {
                if (!isArtistSearchShown(it, resolvedCmd, clean)) return@updateOnMain it
                it.copy(
                    musicItems = results,
                    isMusicLoading = false
                )
            }
        }
    }

    /** False when the person has changed app, searched for something else or opened a folder in the meantime. */
    private fun isArtistSearchShown(state: RoonUiState, cmd: String, query: String): Boolean =
        state.activeMusicAppCmd == cmd && state.musicSearchQuery == query && state.musicBreadcrumbs.isEmpty()

    fun jumpNrkLive() {
        updateOnMain { it.copy(toastMessage = appContext.getString(R.string.ctrl_b9_toast_jumping_live)) }
        seekLiveLag(0, fromStart = false)
    }

    fun seekRelativeSeconds(deltaSec: Int) {
        val np = uiState.nowPlaying
        if (np.isLive) {
            val nextLag = (np.lagSec - deltaSec).coerceAtLeast(0)
            seekLiveLag(nextLag, fromStart = false)
        } else {
            seekTo((np.posSec + deltaSec).coerceAtLeast(0))
        }
    }

    /**
     * Updates "now" and "next" for the channels on screen and the channel that is playing. The network is used
     * only when a day schedule is missing or old. A call during a running update starts one more round afterwards.
     */
    private fun refreshVisibleNrkEpgAsync() {
        // Posted, so that state updates queued just before this call are in place when the channels are read.
        mainHandler.post {
            nrkEpgRoundWanted.set(true)
            if (nrkEpgInFlight.compareAndSet(false, true)) submitIo { runNrkEpgRounds() }
        }
    }

    private fun runNrkEpgRounds() {
        try {
            while (nrkEpgRoundWanted.getAndSet(false)) {
                val wanted = visibleNrkEpgChannelIds(uiState, nrkSwitcherChannelIds)
                if (wanted.isEmpty()) continue
                rpc.loadNrkEpg(wanted)
                updateOnMain { cur ->
                    cur.copy(
                        nrkChannels = rpc.withCachedNrkEpg(cur.nrkChannels),
                        nrkChannelDetailChannel = cur.nrkChannelDetailChannel?.let { detail ->
                            rpc.withCachedNrkEpg(listOf(detail)).first()
                                .takeIf { it.currentProgram.isNotBlank() } ?: detail
                        }
                    )
                }
            }
        } finally {
            nrkEpgInFlight.set(false)
            if (nrkEpgRoundWanted.get()) refreshVisibleNrkEpgAsync()
        }
    }

    /** Called by the channel sheet with the channels it shows, so that only those are looked up. */
    fun requestNrkEpg(channelIds: List<String>) {
        nrkSwitcherChannelIds = channelIds
        refreshVisibleNrkEpgAsync()
    }

    private fun scheduleFavoriteCheckIfNeeded(mac: String, url: String) {
        val cleanUrl = url.trim()
        if (!lastTunnelConnected || mac.isBlank() || cleanUrl.isEmpty()) return
        if (cleanUrl == lastFavoriteCheckedUrl || cleanUrl == favoriteCheckInFlightUrl) return
        favoriteCheckInFlightUrl = cleanUrl
        val genAtStart = favoriteMutationGen.get()
        submitIo {
            try {
                val isFav = rpc.favoriteState(mac, cleanUrl) ?: return@submitIo
                if (favoriteMutationGen.get() != genAtStart) return@submitIo
                lastFavoriteCheckedUrl = cleanUrl
                lastFavoriteCheckedState = isFav
                updateOnMain { cur ->
                    if (cur.nowPlaying.source != "pocket" && cur.nowPlaying.trackUrl.trim() == cleanUrl) {
                        val nextNp = cur.nowPlaying.copy(isFavorite = isFav)
                        if (cur.selectedMac.equals(mac, ignoreCase = true) && cur.nowPlaying.isFavorite != isFav) {
                            notifyZoneSnapshot(mac, nextNp, cur.maxVol)
                        }
                        cur.copy(nowPlaying = nextNp)
                    } else {
                        cur
                    }
                }
            } finally {
                if (favoriteCheckInFlightUrl == cleanUrl) {
                    favoriteCheckInFlightUrl = ""
                }
            }
        }
    }

    private fun lookupCachedPocketStarred(epUuid: String): Boolean? {
        if (epUuid.isEmpty()) return null
        val state = uiState
        state.pocketEpisodeDetails?.takeIf { it.uuid == epUuid }?.starred?.let { return it }
        state.selectedPocketEpisode?.takeIf { it.uuid == epUuid }?.let { return it.starred }
        state.pocketEpisodes.firstOrNull { it.uuid == epUuid }?.let { return it.starred }
        state.pocketSubEpisodes.firstOrNull { it.uuid == epUuid }?.let { return it.starred }
        state.pocketPodcastDetail?.episodes?.firstOrNull { it.uuid == epUuid }?.let { return it.starred }
        state.pocketActivePlaylist?.episodes?.firstOrNull { it.uuid == epUuid }?.let { return it.starred }
        return null
    }

    private fun schedulePocketStarCheckIfNeeded(mac: String, snap: NowPlayingState) {
        val epUuid = snap.pocketEpisodeUuid.trim()
        if (!lastTunnelConnected || mac.isBlank() || epUuid.isEmpty()) return
        if (epUuid == lastPocketStarCheckedUuid || epUuid == pocketStarCheckInFlightUuid) return
        pocketStarCheckInFlightUuid = epUuid
        val genAtStart = favoriteMutationGen.get()
        submitIo {
            try {
                val resolvedPodUuid = resolvePocketPodcastUuidWithServerFallback(mac, snap)
                val details = runCatching {
                    rpc.fetchPocketEpisodeDetails(
                        mac = mac,
                        podcastUuid = resolvedPodUuid,
                        episodeUuid = epUuid
                    )
                }.getOrNull() ?: return@submitIo
                if (details.podcastUuid.isNotBlank()) {
                    pocketPodcastUuidByEpisodeUuid[epUuid] = details.podcastUuid.trim()
                }
                if (favoriteMutationGen.get() != genAtStart) return@submitIo
                val starred = details.starred ?: false
                lastPocketStarCheckedUuid = epUuid
                lastPocketStarCheckedState = starred
                updateOnMain { cur ->
                    if (cur.nowPlaying.source == "pocket" && cur.nowPlaying.pocketEpisodeUuid.trim() == epUuid) {
                        val nextNp = cur.nowPlaying.copy(
                            isFavorite = starred,
                            podcastUuid = cur.nowPlaying.podcastUuid.ifBlank {
                                details.podcastUuid.ifBlank { resolvedPodUuid }
                            }
                        )
                        if (cur.selectedMac.equals(mac, ignoreCase = true) && cur.nowPlaying.isFavorite != starred) {
                            notifyZoneSnapshot(mac, nextNp, cur.maxVol)
                        }
                        cur.copy(nowPlaying = nextNp)
                    } else {
                        cur
                    }
                }
            } finally {
                if (pocketStarCheckInFlightUuid == epUuid) {
                    pocketStarCheckInFlightUuid = ""
                }
            }
        }
    }

    private fun enrichSnapshotLocalMetadata(mac: String, snap: NowPlayingState): NowPlayingState {
        val stamp = LyrionRpcClient.latestMediaSessionFavoriteStamp
        if (stamp != null && stamp.seq > lastAppliedMediaSessionFavSeq) {
            lastAppliedMediaSessionFavSeq = stamp.seq
            if (stamp.isPocket) {
                lastPocketStarCheckedUuid = stamp.key
                lastPocketStarCheckedState = stamp.isFavorite
                if (stamp.podcastUuid.isNotBlank()) {
                    pocketPodcastUuidByEpisodeUuid[stamp.key] = stamp.podcastUuid
                }
            } else {
                lastFavoriteCheckedUrl = stamp.key
                lastFavoriteCheckedState = stamp.isFavorite
            }
        }

        val cleanMac = mac.trim().lowercase()
        val playersByMac = uiState.players.associateBy { it.id.trim().lowercase() }
        val partnerNames = snap.syncedMacs
            .filterNot { it.equals(cleanMac, ignoreCase = true) }
            .mapNotNull { m -> playersByMac[m]?.name?.takeIf { it.isNotBlank() } }

        // After seeking back in live radio, the programme at the listening position is shown, not the one on air now.
        val nrkMatch = if (snap.source == "nrk_live") {
            val channelId = snap.channelId.ifBlank { snap.channel }.trim()
            if (!rpc.isNrkEpgSettled(channelId)) refreshVisibleNrkEpgAsync()
            rpc.nrkLiveEpg(channelId, lagSec = snap.lagSec)
        } else {
            null
        }

        val resolvedPocketPodcastUuid = if (snap.source == "pocket") {
            resolveActivePocketPodcastUuid(snap)
        } else {
            snap.podcastUuid
        }

        val favState = if (snap.source == "pocket") {
            val epUuid = snap.pocketEpisodeUuid.trim()
            when {
                epUuid.isEmpty() -> false
                epUuid == lastPocketStarCheckedUuid -> lastPocketStarCheckedState
                else -> {
                    val cached = lookupCachedPocketStarred(epUuid)
                    if (cached != null) {
                        lastPocketStarCheckedUuid = epUuid
                        lastPocketStarCheckedState = cached
                        cached
                    } else {
                        schedulePocketStarCheckIfNeeded(mac, snap)
                        if (uiState.nowPlaying.pocketEpisodeUuid.trim() == epUuid) {
                            uiState.nowPlaying.isFavorite
                        } else {
                            false
                        }
                    }
                }
            }
        } else {
            val cleanUrl = snap.trackUrl.trim()
            when {
                cleanUrl.isEmpty() -> false
                cleanUrl == lastFavoriteCheckedUrl -> lastFavoriteCheckedState
                else -> {
                    scheduleFavoriteCheckIfNeeded(mac, cleanUrl)
                    if (uiState.nowPlaying.trackUrl.trim() == cleanUrl) {
                        uiState.nowPlaying.isFavorite
                    } else {
                        false
                    }
                }
            }
        }

        return snap.copy(
            syncedPlayerNames = partnerNames,
            isFavorite = favState,
            podcastUuid = resolvedPocketPodcastUuid,
            epgShowTitle = snap.epgShowTitle.ifBlank { nrkMatch?.currentProgram.orEmpty() },
            epgTimeRange = snap.epgTimeRange.ifBlank { nrkMatch?.currentTimeRange.orEmpty() },
            sleepSecondsRemaining = snap.sleepRemainingSec
        )
    }

    private fun buildUpdatedZoneSyncMap(
        existing: Map<String, List<String>>,
        mac: String,
        syncedMacs: List<String>
    ): Map<String, List<String>> {
        val cleanMac = mac.trim().lowercase()
        if (cleanMac.isEmpty()) return existing
        val partners = syncedMacs.filterNot { it.equals(cleanMac, ignoreCase = true) }
        val updated = LinkedHashMap(existing)
        if (partners.isEmpty()) {
            updated.remove(cleanMac)
        } else {
            updated[cleanMac] = partners
        }
        return updated
    }

    private fun runAction(label: String, block: () -> Unit) {
        updateOnMain { it.copy(toastMessage = label) }
        try {
            block()
        } catch (e: Throwable) {
            updateOnMain {
                it.copy(
                    toastMessage = appContext.getString(
                        R.string.ctrl_toast_error,
                        e.message ?: appContext.getString(R.string.ctrl_unknown)
                    )
                )
            }
        }
    }

    companion object {
        private const val NRK_FOR_YOU_CHANNELS = 12
        private const val RESUME_PREVIEW_INTERVAL_MS = 5 * 60_000L
        private const val RESUME_PREVIEW_RETRY_MS = 30_000L

        /** The card shows what the zone is playing from [source], so a press must act on that and not start another item. */
        internal fun resumeCardAction(np: NowPlayingState, isSameZone: Boolean, source: String): ResumeCardAction = when {
            !isSameZone || np.source != source || np.mode == "stop" || NowPlayingState.isIdleTitle(np.title) ->
                ResumeCardAction.START_SHOWN
            np.mode == "play" -> ResumeCardAction.OPEN_NOW_PLAYING
            else -> ResumeCardAction.RESUME_CURRENT
        }

        /**
         * An empty podcast list is not an answer before the server has been asked, so the progress circle is shown
         * from the moment the tab opens. Discover and playlists have their own progress state.
         */
        internal fun withPocketLoadingIfEmpty(state: RoonUiState): RoonUiState {
            val isEmpty = when (state.pocketTab) {
                "discover", "playlists" -> false
                "subs" -> state.pocketSubscriptions.isEmpty() && state.pocketFolders.isEmpty()
                else -> state.pocketEpisodes.isEmpty()
            }
            return if (isEmpty && state.selectedMac.isNotBlank()) {
                state.copy(isPocketLoading = true, pocketError = null)
            } else {
                state
            }
        }

        /** True when the connection is up, or on its way up without the user having to do anything. */
        internal fun isTunnelUnderway(tunnelState: TunnelState): Boolean = when (tunnelState) {
            TunnelState.ProbingLan,
            is TunnelState.ConnectingSsh,
            is TunnelState.BackingOff,
            is TunnelState.ConnectedLan,
            is TunnelState.ConnectedSsh -> true
            else -> false
        }

        /** Shows progress in an open podcast tab while the connection comes up, and never leaves it hanging when it fails. */
        internal fun withPocketLoadingForTunnel(state: RoonUiState, tunnelState: TunnelState): RoonUiState = when {
            !isTunnelUnderway(tunnelState) -> if (state.isPocketLoading) state.copy(isPocketLoading = false) else state
            state.activeTab == RoonTab.PODKASTER -> withPocketLoadingIfEmpty(state)
            else -> state
        }

        /** Changes when an episode or audiobook starts, stops or is replaced in the zone. Other sources share one key. */
        internal fun spokenPlaybackKey(mac: String, snap: NowPlayingState): String {
            val item = when (snap.source) {
                "pocket" -> "pocket|${snap.pocketEpisodeUuid.ifBlank { snap.title }}"
                "storytel" -> "storytel|${snap.storytelBookId.ifBlank { snap.title }}"
                else -> ""
            }
            return if (item.isEmpty() || snap.mode == "stop") mac.lowercase() else "${mac.lowercase()}|$item"
        }

        /** The NRK channels whose programme is shown now: the open NRK page, the channel sheet and the playing channel. */
        internal fun visibleNrkEpgChannelIds(state: RoonUiState, switcherChannelIds: List<String>): Set<String> {
            val out = LinkedHashSet<String>()
            if (state.nowPlaying.source == "nrk_live") {
                out.add(state.nowPlaying.channelId.ifBlank { state.nowPlaying.channel })
            }
            if (state.nrkChannelDetailOpen) {
                state.nrkChannelDetailChannel?.let { out.add(it.id) }
                out.addAll(switcherChannelIds)
            }
            if (state.activeTab == RoonTab.NRK) {
                when (state.nrkSubTab) {
                    NrkSubTab.LIVE -> state.nrkChannels.forEach { out.add(it.id) }
                    NrkSubTab.FOR_YOU -> {
                        state.nrkChannels.take(NRK_FOR_YOU_CHANNELS).forEach { out.add(it.id) }
                        state.nrkFavorites.filter { it.kind == "nrk_live" }.forEach { out.add(it.ref) }
                    }
                    else -> Unit
                }
            }
            return out.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        }

        const val LIBRARY_APP_CMD = "__library__"
        const val LISTEN_LATER_APP_CMD = "__roon_listen_later__"
        private val POCKET_LIBRARY_TABS = setOf("starred", "history", "playlists")
        private const val EXTRA_EPISODES_PAGE = 50
        private val POCKET_EPISODE_TABS = setOf("in_progress", "up_next", "new_releases", "starred", "history")
        private const val PREF_TILE_ORDER = "mobile_tile_order"
        /** Omtrent hvert 5. minutt med 3,5 s mellom hvert steg. */
        private const val STORYTEL_CHECK_TICKS = 86
        private const val PREF_TILE_ARCHIVED = "mobile_archived_tiles"
        private const val PREF_RECENT_ZONES = "mobile_recent_zone_macs"
        private const val PREF_STREAMING_SERVICE = "trm_pref_streaming_service"

        /**
         * Updates a queued Pocket Casts episode's local state after play_next / play_last.
         * Only a finished episode (status == 3) resets to unplayed at posSec = 0;
         * an archived in-progress episode keeps its status and posSec when unarchived.
         */
        internal fun patchQueuedPocketEpisode(
            op: PocketUpNextOp,
            target: PocketEpisode?,
            item: PocketEpisode
        ): PocketEpisode {
            val shouldReset = (op == PocketUpNextOp.PLAY_NEXT || op == PocketUpNextOp.PLAY_LAST) &&
                target != null &&
                (target.status == 3 || target.archived)
            if (!shouldReset || target == null || item.uuid != target.uuid) return item
            return if (item.status == 3) {
                item.copy(status = 1, posSec = 0, archived = false)
            } else {
                item.copy(archived = false)
            }
        }

        internal fun patchQueuedPocketEpisodeDetails(
            op: PocketUpNextOp,
            target: PocketEpisode?,
            details: PocketEpisodeDetails
        ): PocketEpisodeDetails {
            val shouldReset = (op == PocketUpNextOp.PLAY_NEXT || op == PocketUpNextOp.PLAY_LAST) &&
                target != null &&
                (target.status == 3 || target.archived)
            if (!shouldReset || target == null || details.uuid != target.uuid) return details
            return if (target.status == 3) {
                details.copy(status = 1, posSec = 0, archived = false)
            } else {
                details.copy(archived = false)
            }
        }

        /**
         * Resolves the effective Storytel preview shown on the Overview direct-resume card:
         * prefers active Storytel playback/pause on the selected zone, otherwise enriches
         * [preview] with author and progress from [books], falling back to the top shelf book.
         */
        internal fun resolveEffectiveStorytelPreview(
            np: NowPlayingState,
            isSameZone: Boolean,
            preview: DirectResumePreview?,
            books: List<StorytelBook>
        ): DirectResumePreview? {
            if (isSameZone && np.source == "storytel" && np.mode != "stop" && !NowPlayingState.isIdleTitle(np.title)) {
                val matched = books.firstOrNull {
                    (np.storytelBookId.isNotBlank() && it.id == np.storytelBookId) ||
                        it.title.equals(np.title, ignoreCase = true)
                }
                val author = matched?.author?.trim().orEmpty()
                    .ifBlank {
                        np.artist.ifBlank { np.subtitle }
                            .trim()
                            .takeUnless { it.equals("Storytel", ignoreCase = true) || it.equals(np.title, ignoreCase = true) }
                            .orEmpty()
                    }
                    .ifBlank { preview?.subtitle.orEmpty() }
                return DirectResumePreview(
                    id = np.storytelBookId.ifBlank { preview?.id ?: matched?.id.orEmpty() },
                    title = np.title,
                    subtitle = author,
                    imagePath = np.artworkPath ?: preview?.imagePath ?: matched?.imagePath,
                    posSec = np.posSec,
                    durationSec = np.durationSec.takeIf { it > 0 } ?: (preview?.durationSec ?: matched?.durationSec ?: 0)
                )
            }
            if (preview != null && preview.hasContent) {
                val matched = if (preview.subtitle.isBlank() || preview.durationSec <= 0 || preview.imagePath.isNullOrBlank()) {
                    books.firstOrNull {
                        (preview.id.isNotBlank() && it.id == preview.id) ||
                            it.title.equals(preview.title, ignoreCase = true)
                    }
                } else null
                return if (matched != null) {
                    preview.copy(
                        id = preview.id.ifBlank { matched.id },
                        subtitle = preview.subtitle.ifBlank { matched.author.trim() },
                        imagePath = preview.imagePath ?: matched.imagePath,
                        posSec = if (preview.posSec > 0) preview.posSec else matched.posSec,
                        durationSec = if (preview.durationSec > 0) preview.durationSec else matched.durationSec
                    )
                } else {
                    preview
                }
            }
            return books.firstOrNull()?.let { book ->
                DirectResumePreview(
                    id = book.id,
                    title = book.title,
                    subtitle = book.author.trim(),
                    imagePath = book.imagePath,
                    posSec = book.posSec,
                    durationSec = book.durationSec
                )
            }
        }

        /**
         * Resolves the effective Pocket Casts preview shown on the Overview direct-resume card:
         * prefers active Pocket Casts playback/pause on the selected zone, otherwise returns [preview].
         */
        internal fun resolveEffectivePocketPreview(
            np: NowPlayingState,
            isSameZone: Boolean,
            preview: DirectResumePreview?
        ): DirectResumePreview? {
            if (isSameZone && np.source == "pocket" && np.mode != "stop" && !NowPlayingState.isIdleTitle(np.title)) {
                val pod = np.podcastTitle.ifBlank { np.artist }.ifBlank { np.subtitle }
                    .trim()
                    .takeUnless { it.equals(np.title, ignoreCase = true) }
                    .orEmpty()
                    .ifBlank { preview?.subtitle.orEmpty() }
                return DirectResumePreview(
                    id = np.pocketEpisodeUuid.ifBlank { preview?.id.orEmpty() },
                    title = np.title,
                    subtitle = pod,
                    imagePath = np.artworkPath ?: preview?.imagePath,
                    posSec = np.posSec,
                    durationSec = np.durationSec.takeIf { it > 0 } ?: (preview?.durationSec ?: 0)
                )
            }
            return preview
        }

        /**
         * Returns true for Overview quick-pick tiles that duplicate top-level hero cards,
         * the direct resume row, or the collapsible Listen Later section (TIDAL, NRK main /
         * NRK Podkaster main, Storytel / Fortsett, Pocket Casts / Fortsett, Spotify,
         * YouTube Music, and Roon Listen Later), while keeping specific NRK live channels,
         * specific NRK podcast series, audiobooks, and Radio Paradise.
         */
        internal fun isOverviewRedundantTile(tile: BoardTile): Boolean {
            val kind = tile.kind.trim().lowercase()
            val ref = tile.ref.trim().lowercase()
            val name = tile.name.trim().lowercase()

            if (kind == "nrk_live") return false
            if (ref.contains("radioparadise") ||
                ref.contains("radio_paradise") ||
                name.contains("radio paradise")
            ) {
                return false
            }

            // TIDAL
            if (ref == "tidal" ||
                name == "tidal" ||
                (kind == "lms_app" && (ref.contains("tidal") || name.contains("tidal")))
            ) {
                return true
            }

            // Spotify & YouTube Music root app tiles
            if (kind == "lms_app" || kind == "app") {
                if (ref in setOf("spotty", "spotify", "youtubemusic", "ytmusic") ||
                    name in setOf("spotify", "spotty", "youtube music", "ytmusic")
                ) {
                    return true
                }
            }

            // Roon Listen Later (already has its own collapsible section on Overview)
            if (kind == "roon_listen_later" ||
                ref == "roon_listen_later" ||
                ref == "listen_later" ||
                name == "listen later" ||
                name == "roon listen later" ||
                ((kind == "app" || kind == "lms_app") && ref == "roon")
            ) {
                return true
            }

            // NRK main / NRK Podkaster main (preserving specific nrk_live channels and nrk_pod series)
            val isRootNrkName = name in setOf(
                "nrk",
                "nrk radio",
                "nrk podkast",
                "nrk podkaster",
                "nrk podcast",
                "nrk podcasts"
            )
            if (kind == "lms_app" && (ref == "trmnrkradio" || ref == "nrk" || isRootNrkName)) return true
            if (kind == "app" && (ref == "nrk" || ref == "trmnrkradio" || isRootNrkName)) return true
            if (kind == "nrk_pod" && (ref.isEmpty() || ref in setOf("nrk", "root", "podcasts", "podkaster", "for_you"))) {
                return true
            }
            if (isRootNrkName && (ref.isEmpty() || ref in setOf("nrk", "trmnrkradio", "podcasts", "podkaster"))) {
                return true
            }

            // Storytel & Storytel resume
            if (kind == "resume_st") return true
            if ((kind == "lms_app" || kind == "app") && (ref == "trmstorytel" || ref == "storytel")) return true
            if (kind != "st_book" && name in setOf(
                    "storytel",
                    "fortsett storytel",
                    "resume storytel",
                    "fortsett lydbok",
                    "resume audiobook"
                )
            ) {
                return true
            }

            // Pocket Casts & Pocket Casts resume
            if (kind == "resume_pc") return true
            if ((kind == "lms_app" || kind == "app") &&
                ref in setOf("trmpocketcasts", "pocket", "pocket_casts", "pocketcasts")
            ) {
                return true
            }
            if (name in setOf(
                    "pocket casts",
                    "pocketcasts",
                    "fortsett pocket casts",
                    "resume pocket casts",
                    "fortsett podkast",
                    "resume podcast"
                )
            ) {
                return true
            }

            return false
        }

        fun sortPlayersByRecency(
            players: List<LyrionPlayer>,
            selectedMac: String,
            recentMacs: List<String>,
            phoneMac: String
        ): List<LyrionPlayer> {
            val recentIndex = recentMacs.withIndex().associate { it.value to it.index }
            return players.sortedWith(
                compareBy<LyrionPlayer> { p ->
                    when {
                        p.id == selectedMac -> 0
                        p.connected && recentIndex.containsKey(p.id) -> 1
                        p.connected && p.isPlaying -> 2
                        p.connected && phoneMac.isNotBlank() && p.id == phoneMac -> 3
                        p.connected -> 4
                        else -> 5
                    }
                }.thenBy { p ->
                    recentIndex[p.id] ?: Int.MAX_VALUE
                }.thenBy { p ->
                    p.name.lowercase()
                }
            )
        }

        fun pickFallbackRemoteZone(
            players: List<LyrionPlayer>,
            excludedPhoneMac: String,
            recentMacs: List<String>
        ): LyrionPlayer? {
            val remote = players.filterNot {
                excludedPhoneMac.isNotBlank() && it.id.equals(excludedPhoneMac, ignoreCase = true)
            }
            if (remote.isEmpty()) return null
            for (recentId in recentMacs) {
                val match = remote.firstOrNull { it.id.equals(recentId, ignoreCase = true) && it.connected }
                if (match != null) return match
            }
            return remote.firstOrNull { it.connected && it.isPlaying }
                ?: remote.firstOrNull { it.connected }
                ?: remote.firstOrNull()
        }

        data class ZoneSheetPartition(
            val primaryPlayers: List<LyrionPlayer>,
            val dropdownPlayers: List<LyrionPlayer>
        )

        /**
         * Splits sorted players into always-visible primary rows and a collapsed dropdown
         * when not connected directly on the server LAN: keeps only this phone and the
         * currently selected (or most recently selected) non-phone player visible at the top.
         */
        fun partitionPlayersForZoneSheet(
            players: List<LyrionPlayer>,
            selectedMac: String,
            recentMacs: List<String>,
            phoneMac: String,
            isOnServerLan: Boolean
        ): ZoneSheetPartition {
            if (isOnServerLan) {
                return ZoneSheetPartition(primaryPlayers = players, dropdownPlayers = emptyList())
            }
            val isPhoneId: (String) -> Boolean = { id ->
                phoneMac.isNotBlank() && id.equals(phoneMac, ignoreCase = true)
            }
            val lastSelectedOtherMac: String? = if (
                selectedMac.isNotBlank() &&
                !isPhoneId(selectedMac) &&
                players.any { it.id.equals(selectedMac, ignoreCase = true) }
            ) {
                selectedMac
            } else {
                recentMacs.firstOrNull { r ->
                    !isPhoneId(r) && players.any { p -> p.id.equals(r, ignoreCase = true) }
                }
            }
            val primary = ArrayList<LyrionPlayer>(2)
            val dropdown = ArrayList<LyrionPlayer>(players.size)
            for (p in players) {
                val keepAtTop = isPhoneId(p.id) ||
                    (lastSelectedOtherMac != null && p.id.equals(lastSelectedOtherMac, ignoreCase = true))
                if (keepAtTop) {
                    primary.add(p)
                } else {
                    dropdown.add(p)
                }
            }
            return ZoneSheetPartition(primaryPlayers = primary, dropdownPlayers = dropdown)
        }
    }
}
