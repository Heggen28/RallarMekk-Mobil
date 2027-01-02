package no.trm.mobil.player

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.Looper
import android.os.Process
import android.util.Log
import android.view.KeyEvent
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.IntentCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionError
import androidx.media3.session.SessionResult
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import no.trm.mobil.MainActivity
import no.trm.mobil.R
import no.trm.mobil.TrmMobilApp
import no.trm.mobil.lyrion.LyrionFormatters
import no.trm.mobil.lyrion.NowPlayingState

/**
 * High-level playback category used to choose Android Auto Media3 custom action buttons.
 */
enum class AutoLayoutMode {
    MUSIC,
    NRK_LIVE,
    SPOKEN_WORD
}

/**
 * Custom Media3 session actions surfaced on Android Auto (both Landscape Coolwalk and Portrait screens).
 */
enum class AutoCustomAction(val actionId: String) {
    SHUFFLE(TrmPlayerService.ACTION_TOGGLE_SHUFFLE),
    /** Empty heart: a press adds. */
    FAVORITE(TrmPlayerService.ACTION_TOGGLE_FAVORITE),
    /** Filled heart: a press removes. */
    FAVORITE_ON(TrmPlayerService.ACTION_TOGGLE_FAVORITE),
    SEEK_BACK_30(TrmPlayerService.ACTION_SEEK_BACK_30),
    JUMP_LIVE(TrmPlayerService.ACTION_JUMP_LIVE),
    SEEK_BACK_15(TrmPlayerService.ACTION_SEEK_BACK_15),
    SEEK_FWD_30(TrmPlayerService.ACTION_SEEK_FWD_30),
    NEXT_CHAPTER(TrmPlayerService.ACTION_NEXT_CHAPTER)
}

/**
 * Pure JVM-testable resolver that maps the active playback source to source-aware Android Auto
 * Media3 custom actions without requiring Android framework classes.
 */
object AutoCustomLayoutResolver {

    fun resolveMode(source: String, isLive: Boolean): AutoLayoutMode {
        val cleanSource = source.trim().lowercase()
        return when {
            cleanSource == "nrk_live" || (isLive && cleanSource.startsWith("nrk")) -> AutoLayoutMode.NRK_LIVE
            LyrionFormatters.isSpokenWordSource(cleanSource) -> AutoLayoutMode.SPOKEN_WORD
            isLive -> AutoLayoutMode.NRK_LIVE
            else -> AutoLayoutMode.MUSIC
        }
    }

    fun resolveMode(state: NowPlayingState): AutoLayoutMode {
        return resolveMode(source = state.source, isLive = state.isLive)
    }

    fun resolveActions(
        source: String,
        isLive: Boolean,
        hasChapters: Boolean = false
    ): List<AutoCustomAction> {
        return when (resolveMode(source, isLive)) {
            AutoLayoutMode.MUSIC -> listOf(
                AutoCustomAction.SHUFFLE,
                AutoCustomAction.FAVORITE
            )
            AutoLayoutMode.NRK_LIVE -> listOf(
                AutoCustomAction.SEEK_BACK_30,
                AutoCustomAction.JUMP_LIVE
            )
            AutoLayoutMode.SPOKEN_WORD -> if (hasChapters) {
                listOf(
                    AutoCustomAction.SEEK_BACK_15,
                    AutoCustomAction.SEEK_FWD_30,
                    AutoCustomAction.NEXT_CHAPTER
                )
            } else {
                listOf(
                    AutoCustomAction.SEEK_BACK_15,
                    AutoCustomAction.SEEK_FWD_30,
                    AutoCustomAction.FAVORITE
                )
            }
        }
    }

    fun resolveActions(state: NowPlayingState): List<AutoCustomAction> {
        val actions = resolveActions(
            source = state.source,
            isLive = state.isLive,
            hasChapters = state.chapters.size > 1
        )
        return if (state.isFavorite) {
            actions.map { if (it == AutoCustomAction.FAVORITE) AutoCustomAction.FAVORITE_ON else it }
        } else {
            actions
        }
    }
}

/**
 * Hovedprosessens felles Media3 `MediaLibraryService` for lokal avspilling og Android Auto.
 * Holder én enkelt `MediaLibrarySession` pakket rundt `TrmMedia3Player` (`SimpleBasePlayer`),
 * eksponerer 5 bilmapper via `AutoLibraryTree` + `ArtworkContentProvider`, og koordinerer med `PhonePlayerController`.
 */
@OptIn(UnstableApi::class)
class TrmPlayerService : MediaLibraryService() {

    private lateinit var app: TrmMobilApp
    private lateinit var player: TrmMedia3Player
    private lateinit var autoLibraryTree: AutoLibraryTree
    private var mediaLibrarySession: MediaLibrarySession? = null
    private var noisyReceiverRegistered = false

    private val seekBack15Command = SessionCommand(ACTION_SEEK_BACK_15, Bundle.EMPTY)
    private val seekFwd30Command = SessionCommand(ACTION_SEEK_FWD_30, Bundle.EMPTY)
    private val seekBack30Command = SessionCommand(ACTION_SEEK_BACK_30, Bundle.EMPTY)
    private val jumpLiveCommand = SessionCommand(ACTION_JUMP_LIVE, Bundle.EMPTY)
    private val toggleShuffleCommand = SessionCommand(ACTION_TOGGLE_SHUFFLE, Bundle.EMPTY)
    private val toggleFavoriteCommand = SessionCommand(ACTION_TOGGLE_FAVORITE, Bundle.EMPTY)
    private val nextChapterCommand = SessionCommand(ACTION_NEXT_CHAPTER, Bundle.EMPTY)

    private fun currentActiveSnapshot(): NowPlayingState {
        return if (useRemoteZoneRouting()) {
            app.remoteZoneSessionController.currentSnapshot()
        } else {
            app.phonePlayerController.currentSnapshot()
        }
    }

    private fun buildCustomCommandButtons(actions: List<AutoCustomAction>): List<CommandButton> {
        return actions.map { action ->
            when (action) {
                AutoCustomAction.SHUFFLE -> CommandButton.Builder(CommandButton.ICON_SHUFFLE_OFF)
                    .setCustomIconResId(R.drawable.ic_auto_shuffle)
                    .setDisplayName(getString(R.string.auto_action_shuffle))
                    .setSessionCommand(toggleShuffleCommand)
                    .build()
                AutoCustomAction.FAVORITE -> CommandButton.Builder(CommandButton.ICON_HEART_UNFILLED)
                    .setCustomIconResId(R.drawable.ic_auto_favorite_border)
                    .setDisplayName(getString(R.string.auto_action_favorite))
                    .setSessionCommand(toggleFavoriteCommand)
                    .build()
                AutoCustomAction.FAVORITE_ON -> CommandButton.Builder(CommandButton.ICON_HEART_FILLED)
                    .setCustomIconResId(R.drawable.ic_auto_favorite)
                    .setDisplayName(getString(R.string.auto_action_favorite_remove))
                    .setSessionCommand(toggleFavoriteCommand)
                    .build()
                AutoCustomAction.SEEK_BACK_30 -> CommandButton.Builder(CommandButton.ICON_SKIP_BACK_30)
                    .setCustomIconResId(R.drawable.ic_replay_30)
                    .setDisplayName(getString(R.string.auto_action_replay_30))
                    .setSessionCommand(seekBack30Command)
                    .build()
                AutoCustomAction.JUMP_LIVE -> CommandButton.Builder(CommandButton.ICON_RADIO)
                    .setCustomIconResId(R.drawable.ic_auto_live)
                    .setDisplayName(getString(R.string.auto_action_jump_live))
                    .setSessionCommand(jumpLiveCommand)
                    .build()
                AutoCustomAction.SEEK_BACK_15 -> CommandButton.Builder(CommandButton.ICON_SKIP_BACK_15)
                    .setCustomIconResId(R.drawable.ic_replay_15)
                    .setDisplayName(getString(R.string.playersvc_seek_back_15))
                    .setSessionCommand(seekBack15Command)
                    .build()
                AutoCustomAction.SEEK_FWD_30 -> CommandButton.Builder(CommandButton.ICON_SKIP_FORWARD_30)
                    .setCustomIconResId(R.drawable.ic_forward_30)
                    .setDisplayName(getString(R.string.playersvc_seek_fwd_30))
                    .setSessionCommand(seekFwd30Command)
                    .build()
                AutoCustomAction.NEXT_CHAPTER -> CommandButton.Builder(CommandButton.ICON_NEXT)
                    .setDisplayName(getString(R.string.auto_action_next_chapter))
                    .setSessionCommand(nextChapterCommand)
                    .build()
            }
        }
    }

    private fun buildCustomCommandButtonsForActiveSource(): List<CommandButton> {
        val actions = AutoCustomLayoutResolver.resolveActions(currentActiveSnapshot())
        return buildCustomCommandButtons(actions)
    }

    private fun useRemoteZoneRouting(): Boolean {
        return !app.phonePlayerController.isLocalPlayerActive() &&
            app.remoteZoneSessionController.isRemoteSessionActive()
    }

    private fun shouldShowSeekButtons(): Boolean {
        return if (useRemoteZoneRouting()) {
            app.remoteZoneSessionController.isCurrentContentSpokenOrTimeShiftable()
        } else {
            app.phonePlayerController.isCurrentContentSpokenOrTimeShiftable()
        }
    }

    /**
     * True from the moment the service has become a foreground service until the session ends. Android refuses to
     * start a foreground service again from the background, so it is kept through track changes and short pauses.
     */
    private var foregroundHeld = false

    private fun stopForegroundIfNoActiveSession() {
        if (!app.phonePlayerController.status.isEnabled &&
            !app.remoteZoneSessionController.isRemoteSessionActive()
        ) {
            foregroundHeld = false
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private val becomingNoisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                app.phonePlayerController.handleBecomingNoisy()
            }
        }
    }

    private val statusListener: (PhonePlayerStatus) -> Unit = { _ ->
        stopForegroundIfNoActiveSession()
    }

    private val remoteSessionActiveListener: (Boolean) -> Unit = { _ ->
        stopForegroundIfNoActiveSession()
    }

    private val connectedAutomotiveKeys = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    private fun controllerKey(controller: MediaSession.ControllerInfo): String {
        return "${controller.packageName}:${controller.uid}"
    }

    private fun isAutomotiveController(
        session: MediaSession,
        controller: MediaSession.ControllerInfo
    ): Boolean {
        return session.isAutomotiveController(controller) ||
            session.isAutoCompanionController(controller) ||
            controller.packageName in KNOWN_AUTOMOTIVE_PACKAGES
    }

    private fun isTrustedConnectController(
        session: MediaSession,
        controller: MediaSession.ControllerInfo
    ): Boolean {
        val uid = controller.uid
        if (uid == Process.myUid() || uid == Process.SYSTEM_UID || uid == 0 || uid == Process.BLUETOOTH_UID) {
            return true
        }
        if (controller.packageName == packageName) return true
        if (isAutomotiveController(session, controller)) return true
        if (session.isMediaNotificationController(controller)) return true
        return controller.packageName in KNOWN_ASSISTANT_OR_SYSTEM_PACKAGES
    }

    private fun isTrustedBrowseController(
        session: MediaSession,
        controller: MediaSession.ControllerInfo
    ): Boolean {
        val uid = controller.uid
        if (uid == Process.myUid() || uid == Process.SYSTEM_UID || uid == 0) return true
        if (controller.packageName == packageName) return true
        return isAutomotiveController(session, controller)
    }

    private val libraryCallback = object : MediaLibrarySession.Callback {
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo
        ): MediaSession.ConnectionResult {
            if (!isTrustedConnectController(session, controller)) {
                Log.w("TrmAuto", "Avviste ukjent MediaController: pkg=${controller.packageName} uid=${controller.uid}")
                return MediaSession.ConnectionResult.reject()
            }
            val base = super.onConnect(session, controller)
            val isAuto = isAutomotiveController(session, controller)
            if (isAuto) {
                connectedAutomotiveKeys.add(controllerKey(controller))
                app.remoteZoneSessionController.onAutomotiveConnected()
                app.phonePlayerController.notifyAutomotiveControllerConnected()
                app.tunnelManager.setKeepAliveForBoundBrowser(true)
            }
            val sessionCmds = base.availableSessionCommands.buildUpon()
                .add(seekBack15Command)
                .add(seekFwd30Command)
                .add(seekBack30Command)
                .add(jumpLiveCommand)
                .add(toggleShuffleCommand)
                .add(toggleFavoriteCommand)
                .add(nextChapterCommand)
                .build()
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(sessionCmds)
                .setAvailablePlayerCommands(base.availablePlayerCommands)
                .setCustomLayout(buildCustomCommandButtonsForActiveSource())
                .build()
        }

        override fun onDisconnected(
            session: MediaSession,
            controller: MediaSession.ControllerInfo
        ) {
            super.onDisconnected(session, controller)
            val key = controllerKey(controller)
            val hadAuto = connectedAutomotiveKeys.remove(key) || isAutomotiveController(session, controller)
            if (hadAuto) {
                val stillHasAuto = session.connectedControllers.any {
                    it != controller && isAutomotiveController(session, it)
                }
                if (!stillHasAuto) {
                    connectedAutomotiveKeys.clear()
                    app.remoteZoneSessionController.onAutomotiveDisconnected()
                    app.phonePlayerController.notifyAutomotiveControllerDisconnected()
                    app.tunnelManager.setKeepAliveForBoundBrowser(false)
                    stopForegroundIfNoActiveSession()
                }
            }
        }

        override fun onMediaButtonEvent(
            session: MediaSession,
            controllerInfo: MediaSession.ControllerInfo,
            intent: Intent
        ): Boolean {
            // Trykk i varsel, låseskjerm, egen app, Android Auto og assistent er alltid ekte
            val fromUi = controllerInfo.packageName == packageName ||
                session.isMediaNotificationController(controllerInfo) ||
                isAutomotiveController(session, controllerInfo) ||
                controllerInfo.packageName in UI_MEDIA_BUTTON_PACKAGES
            val key = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_KEY_EVENT, KeyEvent::class.java)
            if (!fromUi && key != null) {
                val fromBluetooth = controllerInfo.uid == Process.BLUETOOTH_UID ||
                    controllerInfo.packageName.endsWith(".bluetooth")
                if (app.phonePlayerController.isLikelyAutomaticBluetoothPlay(key.keyCode, fromBluetooth)) {
                    Log.i("TrmAuto", "Ignorerer automatisk «spill» ved Bluetooth-tilkobling pkg=${controllerInfo.packageName}")
                    return true
                }
            }
            return super.onMediaButtonEvent(session, controllerInfo, intent)
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle
        ): ListenableFuture<SessionResult> {
            return when (customCommand.customAction) {
                ACTION_SEEK_BACK_15 -> {
                    if (useRemoteZoneRouting()) {
                        app.remoteZoneSessionController.seekRelativeSeconds(-15)
                    } else {
                        app.phonePlayerController.seekRelativeSeconds(-15)
                    }
                    ImmediateListenableFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
                ACTION_SEEK_FWD_30 -> {
                    if (useRemoteZoneRouting()) {
                        app.remoteZoneSessionController.seekRelativeSeconds(30)
                    } else {
                        app.phonePlayerController.seekRelativeSeconds(30)
                    }
                    ImmediateListenableFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
                ACTION_SEEK_BACK_30 -> {
                    if (useRemoteZoneRouting()) {
                        app.remoteZoneSessionController.seekRelativeSeconds(-30)
                    } else {
                        app.phonePlayerController.seekRelativeSeconds(-30)
                    }
                    ImmediateListenableFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
                ACTION_JUMP_LIVE -> {
                    if (useRemoteZoneRouting()) {
                        app.remoteZoneSessionController.jumpToLiveFromMediaSession()
                    } else {
                        app.phonePlayerController.jumpToLiveFromMediaSession()
                    }
                    ImmediateListenableFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
                ACTION_TOGGLE_SHUFFLE -> {
                    if (useRemoteZoneRouting()) {
                        app.remoteZoneSessionController.toggleShuffleFromMediaSession()
                    } else {
                        app.phonePlayerController.toggleShuffleFromMediaSession()
                    }
                    ImmediateListenableFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
                ACTION_TOGGLE_FAVORITE -> {
                    if (useRemoteZoneRouting()) {
                        app.remoteZoneSessionController.toggleFavoriteFromMediaSession()
                    } else {
                        app.phonePlayerController.toggleFavoriteFromMediaSession()
                    }
                    ImmediateListenableFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
                ACTION_NEXT_CHAPTER -> {
                    if (useRemoteZoneRouting()) {
                        app.remoteZoneSessionController.seekNextChapterFromMediaSession()
                    } else {
                        app.phonePlayerController.seekNextChapterFromMediaSession()
                    }
                    ImmediateListenableFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
                else -> ImmediateListenableFuture(SessionResult(SessionResult.RESULT_ERROR_NOT_SUPPORTED))
            }
        }

        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<MediaItem>> {
            if (!isTrustedBrowseController(session, browser)) {
                return ImmediateListenableFuture(LibraryResult.ofError(SessionError.ERROR_PERMISSION_DENIED))
            }
            // Vekker tunnel hvis Android Auto / MediaBrowser binder før Play, uten å starte foreground-spiller.
            app.tunnelManager.setKeepAliveForBoundBrowser(true)
            autoLibraryTree.prewarmIfNeeded()
            val rootItem = if (params?.isRecent == true) {
                autoLibraryTree.getRecentRootMediaItem()
            } else {
                autoLibraryTree.getRootMediaItem()
            }
            val outParams = LibraryParams.Builder()
                .apply {
                    if (params != null) {
                        setOffline(params.isOffline)
                        setRecent(params.isRecent)
                        setSuggested(params.isSuggested)
                    }
                    setExtras(AutoLibraryTree.createCarBrowseExtras())
                }
                .build()
            return ImmediateListenableFuture(LibraryResult.ofItem(rootItem, outParams))
        }

        override fun onPlaybackResumption(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            app.tunnelManager.setKeepAliveForBoundBrowser(true)
            val resumed = autoLibraryTree.buildPlaybackResumptionResult()
                ?: return Futures.immediateFailedFuture(
                    UnsupportedOperationException(getString(R.string.playersvc_error_no_saved_playback))
                )
            return ImmediateListenableFuture(resumed)
        }

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            if (!isTrustedBrowseController(session, browser)) {
                return ImmediateListenableFuture(LibraryResult.ofError(SessionError.ERROR_PERMISSION_DENIED))
            }
            app.tunnelManager.setKeepAliveForBoundBrowser(true)
            return autoLibraryTree.getChildrenFuture(parentId, page, pageSize, params)
        }

        override fun onGetItem(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            mediaId: String
        ): ListenableFuture<LibraryResult<MediaItem>> {
            if (!isTrustedBrowseController(session, browser)) {
                return ImmediateListenableFuture(LibraryResult.ofError(SessionError.ERROR_PERMISSION_DENIED))
            }
            return autoLibraryTree.getItemFuture(mediaId)
        }

        override fun onSetMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
            startIndex: Int,
            startPositionMs: Long
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            Log.i(
                "TrmAuto",
                "onSetMediaItems pkg=${controller.packageName} ids=${mediaItems.joinToString { it.mediaId }}"
            )
            return super.onSetMediaItems(mediaSession, controller, mediaItems, startIndex, startPositionMs)
        }

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>
        ): ListenableFuture<MutableList<MediaItem>> {
            Log.i(
                "TrmAuto",
                "onAddMediaItems pkg=${controller.packageName} ids=${mediaItems.joinToString { it.mediaId }}"
            )
            return autoLibraryTree.resolveMediaItemsForPlayback(mediaItems)
        }

        override fun onSearch(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<Void>> {
            if (!isTrustedBrowseController(session, browser)) {
                return ImmediateListenableFuture(LibraryResult.ofError(SessionError.ERROR_PERMISSION_DENIED))
            }
            app.tunnelManager.setKeepAliveForBoundBrowser(true)
            autoLibraryTree.searchAsync(query) { count ->
                session.notifySearchResultChanged(browser, query, count, params)
            }
            return ImmediateListenableFuture(LibraryResult.ofVoid())
        }

        override fun onGetSearchResult(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            if (!isTrustedBrowseController(session, browser)) {
                return ImmediateListenableFuture(LibraryResult.ofError(SessionError.ERROR_PERMISSION_DENIED))
            }
            return autoLibraryTree.getSearchResultFuture(query, page, pageSize, params)
        }
    }

    override fun onCreate() {
        super.onCreate()
        app = application as TrmMobilApp
        val notificationProvider = DefaultMediaNotificationProvider.Builder(this)
            .setChannelId(MEDIA_CHANNEL_ID)
            .setNotificationId(MEDIA_NOTIFICATION_ID)
            .build()
            .apply {
                setSmallIcon(R.drawable.ic_stat_trm_r)
            }
        setMediaNotificationProvider(notificationProvider)

        autoLibraryTree = AutoLibraryTree(
            context = this,
            keyManager = app.keyManager,
            tunnelManager = app.tunnelManager,
            playbackPersistence = app.playbackPersistence,
            onChildrenChanged = { parentId, count ->
                mediaLibrarySession?.notifyChildrenChanged(parentId, count, null)
            }
        )

        player = TrmMedia3Player(
            looper = Looper.getMainLooper(),
            onPlayCommand = {
                if (useRemoteZoneRouting()) {
                    app.remoteZoneSessionController.handlePlayFromMediaSession()
                } else {
                    app.phonePlayerController.handlePlayFromMediaSession()
                }
            },
            onPauseCommand = {
                if (useRemoteZoneRouting()) {
                    app.remoteZoneSessionController.handlePauseFromMediaSession()
                } else {
                    app.phonePlayerController.handlePauseFromMediaSession()
                }
            },
            onStopCommand = {
                if (useRemoteZoneRouting()) {
                    app.remoteZoneSessionController.handleStopFromMediaSession()
                } else {
                    app.phonePlayerController.handleStopFromMediaSession()
                }
            },
            onSkipCommand = { delta ->
                if (useRemoteZoneRouting()) {
                    app.remoteZoneSessionController.handleSkipFromMediaSession(delta)
                } else {
                    app.phonePlayerController.sendSkipToLyrion(delta)
                }
            },
            onSeekPosCommand = { sec ->
                if (useRemoteZoneRouting()) {
                    app.remoteZoneSessionController.handleSeekPosFromMediaSession(sec)
                } else {
                    app.phonePlayerController.sendSeekPosToLyrion(sec)
                }
            },
            onSeekLiveLagCommand = { lag ->
                if (useRemoteZoneRouting()) {
                    app.remoteZoneSessionController.handleSeekLiveLagFromMediaSession(lag)
                } else {
                    app.phonePlayerController.sendSeekLiveLagToLyrion(lag)
                }
            },
            onPlayMediaItemCommand = { item ->
                app.remoteZoneSessionController.onAutomotiveConnected()
                autoLibraryTree.buildPlayAction(item.mediaId)?.let { action ->
                    app.phonePlayerController.playAutoAction(mediaIdHint = item.mediaId, action = action)
                }
            },
            onSetDeviceVolumeCommand = { vol ->
                if (useRemoteZoneRouting()) {
                    app.remoteZoneSessionController.handleSetVolumeFromMediaSession(vol)
                }
            },
            onAdjustDeviceVolumeCommand = { dir ->
                if (useRemoteZoneRouting()) {
                    app.remoteZoneSessionController.handleAdjustVolumeFromMediaSession(dir)
                }
            },
            playingFallbackProvider = { getString(R.string.playersvc_playing_fallback) }
        )

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val piFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val sessionActivity = PendingIntent.getActivity(this, 1001, launchIntent, piFlags)

        mediaLibrarySession = MediaLibrarySession.Builder(this, player, libraryCallback)
            .setSessionActivity(sessionActivity)
            .setCustomLayout(buildCustomCommandButtonsForActiveSource())
            .build()
            // Media3 shows the media notification and runs in the foreground only for sessions it knows about.
            // Nothing in this app connects a controller, so without this call playback stops in the background.
            .also { addSession(it) }

        val updateCustomLayout: (List<AutoCustomAction>) -> Unit = { actions ->
            mediaLibrarySession?.setCustomLayout(buildCustomCommandButtons(actions))
        }
        app.phonePlayerController.attachMedia3Player(player)
        app.phonePlayerController.setAutoCustomLayoutListener(updateCustomLayout)
        app.phonePlayerController.addStatusListener(statusListener)
        app.remoteZoneSessionController.attachMedia3Player(player)
        app.remoteZoneSessionController.setAutoCustomLayoutListener(updateCustomLayout)
        app.remoteZoneSessionController.addActiveListener(remoteSessionActiveListener)
        registerBecomingNoisy()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (::autoLibraryTree.isInitialized) {
            autoLibraryTree.onConfigurationChanged()
        }
        // Refresh localized notification channel name, custom action buttons, and player fallback title.
        ensurePlaybackNotificationChannel(updateExisting = true)
        if (::app.isInitialized) {
            mediaLibrarySession?.setCustomLayout(buildCustomCommandButtonsForActiveSource())
        }
        if (::player.isInitialized) {
            player.onLocaleChanged()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_START_FOREGROUND_PLAYBACK) {
            promoteToForegroundImmediately()
        }
        return super.onStartCommand(intent, flags, startId)
    }

    override fun onUpdateNotification(session: MediaSession, startInForegroundRequired: Boolean) {
        val keep = foregroundHeld && (
            app.phonePlayerController.isLocalPlayerActive() ||
                app.remoteZoneSessionController.isRemoteSessionActive()
            )
        // With nothing loaded yet, Media3 would remove the notification and leave the foreground
        if (keep && session.player.playbackState == Player.STATE_IDLE) return
        val foreground = startInForegroundRequired || keep
        super.onUpdateNotification(session, foreground)
        foregroundHeld = foreground
    }

    private fun ensurePlaybackNotificationChannel(updateExisting: Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = getSystemService(NotificationManager::class.java) ?: return
        val existing = nm.getNotificationChannel(MEDIA_CHANNEL_ID)
        if (existing == null || updateExisting) {
            nm.createNotificationChannel(
                NotificationChannel(
                    MEDIA_CHANNEL_ID,
                    getString(R.string.playersvc_notification_channel_name),
                    NotificationManager.IMPORTANCE_LOW
                )
            )
        }
    }

    private fun promoteToForegroundImmediately() {
        runCatching {
            ensurePlaybackNotificationChannel(updateExisting = false)
            val launchIntent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val contentPi = PendingIntent.getActivity(
                this,
                1001,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val isLocalActive = app.phonePlayerController.isLocalPlayerActive()
            val title = if (isLocalActive) {
                app.phonePlayerController.currentTitleForUi().ifBlank { "RallarMekk" }
            } else {
                app.remoteZoneSessionController.currentTitleForUi().ifBlank { "RallarMekk" }
            }
            val subText = if (isLocalActive) {
                getString(R.string.playersvc_notification_connecting)
            } else {
                app.remoteZoneSessionController.currentZoneNameForUi()
                    .ifBlank { getString(R.string.playersvc_notification_remote_active) }
            }
            val notification = NotificationCompat.Builder(this, MEDIA_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_trm_r)
                .setContentTitle(title)
                .setContentText(subText)
                .setContentIntent(contentPi)
                .setOngoing(true)
                .setSilent(true)
                .build()
            val fgType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            } else {
                0
            }
            // Every startForegroundService call needs an answer, but must not replace the media controls
            val shown = if (foregroundHeld) {
                getSystemService(NotificationManager::class.java)?.activeNotifications
                    ?.firstOrNull { it.id == MEDIA_NOTIFICATION_ID }?.notification
            } else {
                null
            }
            ServiceCompat.startForeground(this, MEDIA_NOTIFICATION_ID, shown ?: notification, fgType)
            foregroundHeld = true
        }.onFailure { err ->
            Log.w("TrmAuto", "promoteToForegroundImmediately feilet: ${err.message}")
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? {
        return mediaLibrarySession
    }

    override fun onDestroy() {
        unregisterBecomingNoisy()
        connectedAutomotiveKeys.clear()
        app.tunnelManager.setKeepAliveForBoundBrowser(false)
        app.remoteZoneSessionController.onAutomotiveDisconnected()
        app.phonePlayerController.notifyAutomotiveControllerDisconnected()
        app.remoteZoneSessionController.removeActiveListener(remoteSessionActiveListener)
        app.remoteZoneSessionController.setAutoCustomLayoutListener(null)
        app.remoteZoneSessionController.setSpokenLayoutListener(null)
        app.remoteZoneSessionController.attachMedia3Player(null)
        app.phonePlayerController.removeStatusListener(statusListener)
        app.phonePlayerController.setAutoCustomLayoutListener(null)
        app.phonePlayerController.setSpokenLayoutListener(null)
        app.phonePlayerController.attachMedia3Player(null)
        autoLibraryTree.shutdown()
        mediaLibrarySession?.release()
        mediaLibrarySession = null
        player.release()
        super.onDestroy()
    }

    private fun registerBecomingNoisy() {
        if (noisyReceiverRegistered) return
        val filter = IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(becomingNoisyReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(becomingNoisyReceiver, filter)
        }
        noisyReceiverRegistered = true
    }

    private fun unregisterBecomingNoisy() {
        if (!noisyReceiverRegistered) return
        runCatching { unregisterReceiver(becomingNoisyReceiver) }
        noisyReceiverRegistered = false
    }

    companion object {
        const val ACTION_PREPARE_SESSION = "no.trm.mobil.player.PREPARE_SESSION"
        const val ACTION_START_FOREGROUND_PLAYBACK = "no.trm.mobil.player.START_FOREGROUND_PLAYBACK"
        const val ACTION_SEEK_BACK_15 = "TRM_SEEK_BACK_15"
        const val ACTION_SEEK_FWD_30 = "TRM_SEEK_FWD_30"
        const val ACTION_SEEK_BACK_30 = "TRM_SEEK_BACK_30"
        const val ACTION_JUMP_LIVE = "TRM_JUMP_LIVE"
        const val ACTION_TOGGLE_SHUFFLE = "TRM_TOGGLE_SHUFFLE"
        const val ACTION_TOGGLE_FAVORITE = "TRM_TOGGLE_FAVORITE"
        const val ACTION_NEXT_CHAPTER = "TRM_NEXT_CHAPTER"
        private const val MEDIA_CHANNEL_ID = "default_channel_id"
        private const val MEDIA_NOTIFICATION_ID = 1001

        private val KNOWN_AUTOMOTIVE_PACKAGES = setOf(
            "com.google.android.projection.gearhead",
            "com.google.android.carassistant"
        )
        private val UI_MEDIA_BUTTON_PACKAGES = setOf(
            "com.android.systemui",
            "com.google.android.googlequicksearchbox"
        )
        private val KNOWN_ASSISTANT_OR_SYSTEM_PACKAGES = setOf(
            "com.android.systemui",
            "android",
            "com.google.android.googlequicksearchbox",
            "com.android.bluetooth"
        )
    }
}
