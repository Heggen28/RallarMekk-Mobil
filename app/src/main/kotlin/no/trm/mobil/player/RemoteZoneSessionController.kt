package no.trm.mobil.player

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import no.trm.mobil.core.KeyManager
import no.trm.mobil.core.SshTunnelManager
import no.trm.mobil.core.TunnelState
import no.trm.mobil.lyrion.LyrionFormatters
import no.trm.mobil.lyrion.LyrionRpcClient
import no.trm.mobil.lyrion.NowPlayingState
import no.trm.mobil.ui.ArtworkCache
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit

internal class Media3ArtworkResolver(private val context: Context) {
    @Volatile
    private var cachedArtKey: String = ""

    @Volatile
    private var cachedArtUri: Uri? = null

    fun currentCachedUri(): Uri? = cachedArtUri

    fun resolve(snap: NowPlayingState, active: Boolean): Pair<Uri?, ByteArray?> {
        if (!active) return null to null
        val primaryArt = snap.artworkPath ?: snap.fallbackArtworkPath ?: return null to null
        val artUri = ArtworkContentProvider.registerArtworkUrl(context, primaryArt)
        if (primaryArt == cachedArtKey && artUri == cachedArtUri) {
            return artUri to null
        }
        val artBytes = ArtworkCache.fetchJpegBytesWithFallback(snap.artworkPath, snap.fallbackArtworkPath, 960)
        if (artBytes != null && artUri != null) {
            ArtworkContentProvider.seedCachedJpeg(context, primaryArt, artBytes)
            cachedArtKey = primaryArt
            cachedArtUri = artUri
        }
        return artUri to (if (artUri == null) artBytes else null)
    }
}

/**
 * Holder en aktiv `MediaSession` med `DeviceInfo.PLAYBACK_TYPE_REMOTE` når telefonen styrer
 * en ekstern Lyrion-sone (Touch / Duet / romspiller) og lokal telefonspiller ikke er aktiv.
 * Gjør at fysiske volumknapper, systemets volum-HUD og låseskjermkontroller virker også i
 * bakgrunnen og på låst skjerm, med automatisk hvilegrense etter 3 min på pause.
 */
class RemoteZoneSessionController(
    private val context: Context,
    private val keyManager: KeyManager,
    private val tunnelManager: SshTunnelManager,
    private val isLocalPlayerActiveProvider: () -> Boolean,
    private val rpc: LyrionRpcClient = LyrionRpcClient()
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val ioExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "TrmRemoteSessionIo").apply { isDaemon = true }
    }
    private val scheduler = Executors.newSingleThreadScheduledExecutor { r ->
        Thread(r, "TrmRemoteSessionPoll").apply { isDaemon = true }
    }
    private val artworkResolver = Media3ArtworkResolver(context)
    private val favoriteChecker = SessionFavoriteChecker(
        lookup = rpc::fetchSnapshotFavoriteState,
        executor = Executors.newSingleThreadExecutor { r ->
            Thread(r, "TrmRemoteFavoriteIo").apply { isDaemon = true }
        },
        nowMs = SystemClock::elapsedRealtime
    )
    private val activeListeners = CopyOnWriteArrayList<(Boolean) -> Unit>()

    private val phoneVirtualMac: String by lazy {
        runCatching { keyManager.getOrCreateIdentity().virtualMac }.getOrDefault("")
    }

    private var media3Player: TrmMedia3Player? = null
    private var spokenLayoutListener: ((Boolean) -> Unit)? = null
    private var autoCustomLayoutListener: ((List<AutoCustomAction>) -> Unit)? = null
    private var volumeSyncedListener: ((mac: String, volume: Int) -> Unit)? = null
    private var yieldToLocalListener: (() -> Unit)? = null
    private var bgPollFuture: ScheduledFuture<*>? = null

    @Volatile
    private var lastSpokenLayout: Boolean? = null

    @Volatile
    private var lastAutoActions: List<AutoCustomAction>? = null

    @Volatile
    private var remoteMac: String = ""

    @Volatile
    private var remoteZoneName: String = ""

    @Volatile
    private var latestSnapshot: NowPlayingState = NowPlayingState()

    @Volatile
    private var latestMaxVol: Int = 100

    @Volatile
    private var sessionActive: Boolean = false

    @Volatile
    private var automotiveConnected: Boolean = false

    @Volatile
    private var appInForeground: Boolean = true

    @Volatile
    private var lastActiveElapsedMs: Long = 0L

    @Volatile
    private var optimisticVolumeUntilMs: Long = 0L

    @Volatile
    private var lastServiceStartElapsedMs: Long = 0L

    fun currentSnapshot(): NowPlayingState = latestSnapshot

    fun isRemoteSessionActive(): Boolean = sessionActive && !isLocalPlayerActiveProvider()

    fun isCurrentContentSpokenOrTimeShiftable(): Boolean {
        val snap = latestSnapshot
        return LyrionFormatters.isSpokenWordSource(snap.source) || snap.isLive
    }

    fun currentTitleForUi(): String = latestSnapshot.title.trim().takeIf {
        it.isNotEmpty() && it != "Ingenting spilles"
    }.orEmpty()

    fun currentZoneNameForUi(): String = remoteZoneName

    fun addActiveListener(listener: (Boolean) -> Unit) {
        activeListeners.add(listener)
        listener(isRemoteSessionActive())
    }

    fun removeActiveListener(listener: (Boolean) -> Unit) {
        activeListeners.remove(listener)
    }

    fun setSpokenLayoutListener(listener: ((Boolean) -> Unit)?) {
        spokenLayoutListener = listener
        if (listener != null && isRemoteSessionActive()) {
            val cur = isCurrentContentSpokenOrTimeShiftable()
            lastSpokenLayout = cur
            listener(cur)
        } else {
            lastSpokenLayout = null
        }
    }

    fun setAutoCustomLayoutListener(listener: ((List<AutoCustomAction>) -> Unit)?) {
        autoCustomLayoutListener = listener
        if (listener != null && isRemoteSessionActive()) {
            val cur = AutoCustomLayoutResolver.resolveActions(latestSnapshot)
            lastAutoActions = cur
            listener(cur)
        } else {
            lastAutoActions = null
        }
    }

    fun setVolumeChangedFromSessionListener(listener: ((mac: String, volume: Int) -> Unit)?) {
        volumeSyncedListener = listener
    }

    fun setOnYieldToLocalListener(listener: (() -> Unit)?) {
        yieldToLocalListener = listener
    }

    fun attachMedia3Player(player: TrmMedia3Player?) {
        media3Player = player
        if (player != null && isRemoteSessionActive()) {
            pushToMedia3(latestSnapshot, active = true)
        }
    }

    fun onAppForegroundChanged(inForeground: Boolean) {
        appInForeground = inForeground
        if (inForeground) {
            stopBackgroundPolling()
        } else if (isRemoteSessionActive()) {
            startBackgroundPolling()
        }
    }

    fun onAutomotiveConnected() {
        automotiveConnected = true
        yieldToLocalOrAuto()
    }

    fun onAutomotiveDisconnected() {
        automotiveConnected = false
    }

    fun yieldToLocalOrAuto() {
        val wasActive = sessionActive
        sessionActive = false
        stopBackgroundPolling()
        tunnelManager.setKeepAliveForRemoteSession(false)
        yieldToLocalListener?.invoke()
        if (wasActive) {
            notifyActiveListeners(false)
        }
    }

    fun onUiRemoteSnapshot(
        mac: String,
        zoneName: String,
        snap: NowPlayingState,
        maxVol: Int
    ) {
        val cleanMac = mac.trim()
        val now = SystemClock.elapsedRealtime()
        if (cleanMac != remoteMac) {
            optimisticVolumeUntilMs = 0L
        }
        val mergedSnap = mergeOptimisticVolume(snap, now)
        if (mergedSnap.mode == "play") {
            lastActiveElapsedMs = now
        }
        val elapsedSinceActive = if (lastActiveElapsedMs > 0L) (now - lastActiveElapsedMs).coerceAtLeast(0L) else Long.MAX_VALUE
        val keepAlive = RemoteVolumeLogic.shouldKeepRemoteSessionAlive(
            isLocalPlayerActive = isLocalPlayerActiveProvider(),
            isAutomotiveConnected = automotiveConnected,
            remoteMac = cleanMac,
            phoneMac = phoneVirtualMac,
            mode = mergedSnap.mode,
            isAppInForeground = appInForeground,
            elapsedSinceActiveMs = elapsedSinceActive
        )
        if (!keepAlive) {
            deactivateSession()
            return
        }

        val switchingZone = cleanMac != remoteMac || zoneName.trim() != remoteZoneName
        remoteMac = cleanMac
        remoteZoneName = zoneName.trim().ifBlank { "Lyrion-sone" }
        latestMaxVol = maxVol.coerceIn(10, 100)
        val sameTrack = SessionFavoriteChecker.keyOf(cleanMac, latestSnapshot) ==
            SessionFavoriteChecker.keyOf(cleanMac, mergedSnap)
        if (mergedSnap.isFavorite || (sameTrack && latestSnapshot.isFavorite)) {
            favoriteChecker.markKnown(cleanMac, mergedSnap)
        }
        latestSnapshot = mergedSnap
        if (switchingZone && mergedSnap.mode == "pause" && lastActiveElapsedMs == 0L) {
            lastActiveElapsedMs = now
        }

        val becameActive = !sessionActive
        sessionActive = true
        tunnelManager.setKeepAliveForRemoteSession(true)
        ensureServiceStartedIfPermitted(mergedSnap.mode == "play", force = becameActive)
        pushToMedia3(mergedSnap, active = true)
        if (becameActive) {
            notifyActiveListeners(true)
            if (!appInForeground) {
                startBackgroundPolling()
            }
        }
    }

    fun handleSetVolumeFromMediaSession(targetVol: Int) {
        val mac = remoteMac.ifBlank { return }
        if (!isRemoteSessionActive()) return
        val (_, clamped) = RemoteVolumeLogic.clampDeviceVolume(targetVol, latestMaxVol)
        applySessionVolume(mac, clamped)
    }

    fun handleAdjustVolumeFromMediaSession(direction: Int) {
        val mac = remoteMac.ifBlank { return }
        if (!isRemoteSessionActive()) return
        val next = RemoteVolumeLogic.computeSteppedVolume(
            currentVolume = latestSnapshot.volume,
            deltaPct = direction * RemoteVolumeLogic.DEFAULT_VOLUME_STEP_PCT,
            maxVol = latestMaxVol
        )
        applySessionVolume(mac, next)
    }

    private fun applySessionVolume(mac: String, targetVol: Int) {
        val now = SystemClock.elapsedRealtime()
        lastActiveElapsedMs = now
        optimisticVolumeUntilMs = now + 2_200L
        val updated = latestSnapshot.copy(volume = targetVol)
        latestSnapshot = updated
        pushToMedia3(updated, active = true)
        mainHandler.post { volumeSyncedListener?.invoke(mac, targetVol) }
        ioExecutor.execute {
            runCatching { rpc.setVolume(mac, targetVol, latestMaxVol) }
        }
    }

    fun handlePlayFromMediaSession() {
        val mac = remoteMac.ifBlank { return }
        if (!isRemoteSessionActive()) return
        lastActiveElapsedMs = SystemClock.elapsedRealtime()
        latestSnapshot = latestSnapshot.copy(mode = "play")
        pushToMedia3(latestSnapshot, active = true)
        ioExecutor.execute {
            runCatching {
                rpc.setExplicitPause(mac, pause = false)
                pollOnce(mac)
            }
        }
    }

    fun handlePauseFromMediaSession() {
        val mac = remoteMac.ifBlank { return }
        if (!isRemoteSessionActive()) return
        lastActiveElapsedMs = SystemClock.elapsedRealtime()
        latestSnapshot = latestSnapshot.copy(mode = "pause")
        pushToMedia3(latestSnapshot, active = true)
        ioExecutor.execute {
            runCatching {
                rpc.setExplicitPause(mac, pause = true)
                pollOnce(mac)
            }
        }
    }

    fun handleStopFromMediaSession() {
        val mac = remoteMac.ifBlank { return }
        if (!isRemoteSessionActive()) return
        ioExecutor.execute {
            runCatching { rpc.setExplicitPause(mac, pause = true) }
        }
        deactivateSession()
    }

    fun handleSkipFromMediaSession(delta: Int) {
        val mac = remoteMac.ifBlank { return }
        if (!isRemoteSessionActive()) return
        lastActiveElapsedMs = SystemClock.elapsedRealtime()
        ioExecutor.execute {
            runCatching {
                rpc.skipTrack(mac, delta)
                pollOnce(mac)
            }
        }
    }

    fun handleSeekPosFromMediaSession(targetSec: Int) {
        val mac = remoteMac.ifBlank { return }
        if (!isRemoteSessionActive()) return
        lastActiveElapsedMs = SystemClock.elapsedRealtime()
        ioExecutor.execute {
            runCatching {
                rpc.seekPosition(mac, posSec = targetSec)
                pollOnce(mac)
            }
        }
    }

    fun handleSeekLiveLagFromMediaSession(targetLagSec: Int) {
        val mac = remoteMac.ifBlank { return }
        if (!isRemoteSessionActive()) return
        lastActiveElapsedMs = SystemClock.elapsedRealtime()
        ioExecutor.execute {
            runCatching {
                rpc.seekPosition(mac, lagSec = targetLagSec)
                pollOnce(mac)
            }
        }
    }

    fun seekRelativeSeconds(deltaSec: Int) {
        val snap = latestSnapshot
        when (
            val act = Media3SeekRouter.resolveRelativeSeek(
                deltaSec = deltaSec,
                isLive = snap.isLive,
                posSec = snap.posSec,
                durationSec = snap.durationSec,
                lagSec = snap.lagSec
            )
        ) {
            is Media3SeekRouter.Action.SeekPosSec -> handleSeekPosFromMediaSession(act.targetSec)
            is Media3SeekRouter.Action.SeekLiveLagSec -> handleSeekLiveLagFromMediaSession(act.targetLagSec)
            is Media3SeekRouter.Action.SkipTrack -> handleSkipFromMediaSession(act.delta)
        }
    }

    fun jumpToLiveFromMediaSession() {
        if (!isRemoteSessionActive()) return
        handleSeekLiveLagFromMediaSession(0)
    }

    fun toggleShuffleFromMediaSession() {
        val mac = remoteMac.ifBlank { return }
        if (!isRemoteSessionActive()) return
        lastActiveElapsedMs = SystemClock.elapsedRealtime()
        val nextShuffle = if (latestSnapshot.shuffleMode == 0) 1 else 0
        ioExecutor.execute {
            runCatching {
                rpc.call(mac, listOf("playlist", "shuffle", nextShuffle))
                pollOnce(mac)
            }
        }
    }

    fun toggleFavoriteFromMediaSession() {
        val mac = remoteMac.ifBlank { return }
        if (!isRemoteSessionActive()) return
        lastActiveElapsedMs = SystemClock.elapsedRealtime()
        val snap = latestSnapshot
        ioExecutor.execute {
            runCatching {
                val newFav = rpc.toggleSnapshotFavoriteOnServer(mac, snap)
                pollOnce(mac, favoriteOverride = newFav)
            }
        }
    }

    fun seekNextChapterFromMediaSession() {
        if (!isRemoteSessionActive()) return
        val snap = latestSnapshot
        val next = snap.chapters.firstOrNull { it.startSec > snap.posSec + 2 }
        if (next != null) {
            handleSeekPosFromMediaSession(next.startSec)
        } else {
            seekRelativeSeconds(30)
        }
    }

    private fun mergeOptimisticVolume(incoming: NowPlayingState, nowElapsed: Long): NowPlayingState {
        return if (nowElapsed < optimisticVolumeUntilMs) {
            incoming.copy(volume = latestSnapshot.volume)
        } else {
            incoming
        }
    }

    private fun deactivateSession() {
        val wasActive = sessionActive
        sessionActive = false
        stopBackgroundPolling()
        tunnelManager.setKeepAliveForRemoteSession(false)
        if (!isLocalPlayerActiveProvider() && !automotiveConnected) {
            latestSnapshot = latestSnapshot.copy(mode = "stop")
            mainHandler.post {
                if (!isLocalPlayerActiveProvider() && !sessionActive) {
                    media3Player?.updatePlaybackSnapshot(
                        state = NowPlayingState(),
                        artworkData = null,
                        artworkUri = null,
                        active = false,
                        nativePlaying = false,
                        isRemoteZone = false,
                        remoteZoneName = "",
                        maxVolume = 100
                    )
                }
            }
        }
        if (wasActive) {
            notifyActiveListeners(false)
        }
    }

    private fun ensureServiceStartedIfPermitted(isPlaying: Boolean, force: Boolean) {
        if (!appInForeground && !sessionActive) return
        val now = SystemClock.elapsedRealtime()
        if (!force && now - lastServiceStartElapsedMs < 5_000L) return
        lastServiceStartElapsedMs = now
        val intent = Intent(context, TrmPlayerService::class.java).apply {
            action = if (isPlaying) {
                TrmPlayerService.ACTION_START_FOREGROUND_PLAYBACK
            } else {
                TrmPlayerService.ACTION_PREPARE_SESSION
            }
        }
        if (isPlaying) {
            runCatching { ContextCompat.startForegroundService(context, intent) }
                .onFailure { Log.w(TAG, "startForegroundService for remote feilet: ${it.message}") }
        } else {
            runCatching { context.startService(intent) }
        }
    }

    private fun pushToMedia3(snap: NowPlayingState, active: Boolean) {
        ioExecutor.execute {
            val (artUri, artBytes) = artworkResolver.resolve(snap, active)
            mainHandler.post {
                if (!sessionActive || isLocalPlayerActiveProvider()) return@post
                media3Player?.updatePlaybackSnapshot(
                    state = snap,
                    artworkData = if (artUri != null) null else artBytes,
                    artworkUri = artUri,
                    active = true,
                    nativePlaying = snap.mode == "play",
                    isRemoteZone = true,
                    remoteZoneName = remoteZoneName,
                    maxVolume = latestMaxVol
                )
                val spoken = isCurrentContentSpokenOrTimeShiftable()
                if (spoken != lastSpokenLayout) {
                    lastSpokenLayout = spoken
                    spokenLayoutListener?.invoke(spoken)
                }
                val actions = AutoCustomLayoutResolver.resolveActions(snap)
                if (actions != lastAutoActions) {
                    lastAutoActions = actions
                    autoCustomLayoutListener?.invoke(actions)
                }
            }
        }
    }

    private fun startBackgroundPolling() {
        bgPollFuture?.cancel(false)
        bgPollFuture = scheduler.scheduleWithFixedDelay({
            if (appInForeground || !isRemoteSessionActive()) return@scheduleWithFixedDelay
            val mac = remoteMac.ifBlank { return@scheduleWithFixedDelay }
            val st = tunnelManager.currentState()
            if (st is TunnelState.ConnectedLan || st is TunnelState.ConnectedSsh) {
                runCatching { pollOnce(mac) }
            }
        }, 2_500L, 5_000L, TimeUnit.MILLISECONDS)
    }

    private fun stopBackgroundPolling() {
        bgPollFuture?.cancel(false)
        bgPollFuture = null
    }

    private fun pollOnce(mac: String, favoriteOverride: Boolean? = null) {
        if (!isRemoteSessionActive()) return
        val raw = runCatching { rpc.fetchPlayerSnapshot(mac, latestMaxVol) }.getOrNull() ?: return
        val now = SystemClock.elapsedRealtime()
        val prev = latestSnapshot
        val snap = mergeOptimisticVolume(raw, now).let { s ->
            when {
                favoriteOverride != null -> s.copy(isFavorite = favoriteOverride)
                s.source == "pocket" && s.pocketEpisodeUuid.isNotBlank() && s.pocketEpisodeUuid == prev.pocketEpisodeUuid ->
                    s.copy(
                        isFavorite = favoriteChecker.knownState(mac, s) ?: prev.isFavorite,
                        podcastUuid = s.podcastUuid.ifBlank { prev.podcastUuid }
                    )
                s.source != "pocket" && s.trackUrl.isNotBlank() && s.trackUrl == prev.trackUrl ->
                    s.copy(isFavorite = favoriteChecker.knownState(mac, s) ?: prev.isFavorite)
                else -> s
            }
        }
        if (snap.mode == "play") {
            lastActiveElapsedMs = now
        }
        val elapsedSinceActive = if (lastActiveElapsedMs > 0L) (now - lastActiveElapsedMs).coerceAtLeast(0L) else Long.MAX_VALUE
        val keepAlive = RemoteVolumeLogic.shouldKeepRemoteSessionAlive(
            isLocalPlayerActive = isLocalPlayerActiveProvider(),
            isAutomotiveConnected = automotiveConnected,
            remoteMac = mac,
            phoneMac = phoneVirtualMac,
            mode = snap.mode,
            isAppInForeground = appInForeground,
            elapsedSinceActiveMs = elapsedSinceActive
        )
        if (!keepAlive) {
            deactivateSession()
            return
        }
        latestSnapshot = snap
        if (favoriteOverride != null) {
            favoriteChecker.markKnown(mac, snap)
        } else {
            favoriteChecker.check(mac, snap) { key, favorite -> applyCheckedFavorite(mac, key, favorite) }
        }
        pushToMedia3(snap, active = true)
    }

    private fun applyCheckedFavorite(mac: String, key: String, favorite: Boolean) {
        val cur = latestSnapshot
        if (mac != remoteMac || SessionFavoriteChecker.keyOf(mac, cur) != key || cur.isFavorite == favorite) return
        latestSnapshot = cur.copy(isFavorite = favorite)
        pushToMedia3(latestSnapshot, active = true)
    }

    private fun notifyActiveListeners(active: Boolean) {
        val emit = {
            for (l in activeListeners) {
                l(active)
            }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            emit()
        } else {
            mainHandler.post(emit)
        }
    }

    companion object {
        private const val TAG = "TrmRemoteSess"
    }
}
