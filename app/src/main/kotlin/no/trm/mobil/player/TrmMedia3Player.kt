package no.trm.mobil.player

import android.net.Uri
import android.os.Looper
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.DeviceInfo
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.util.UnstableApi
import com.google.common.util.concurrent.ListenableFuture
import no.trm.mobil.lyrion.LyrionFormatters
import no.trm.mobil.lyrion.NowPlayingState
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

class ImmediateListenableFuture<T>(private val value: T) : ListenableFuture<T> {
    override fun cancel(mayInterruptIfRunning: Boolean): Boolean = false
    override fun isCancelled(): Boolean = false
    override fun isDone(): Boolean = true
    override fun get(): T = value
    override fun get(timeout: Long, unit: TimeUnit): T = value
    override fun addListener(listener: Runnable, executor: Executor) {
        executor.execute(listener)
    }
}

class CompletableListenableFuture<T> : ListenableFuture<T> {
    private val latch = CountDownLatch(1)
    private val valueRef = AtomicReference<T>()
    private val listeners = mutableListOf<Pair<Runnable, Executor>>()
    @Volatile
    private var completed = false

    fun set(value: T) {
        val toNotify: List<Pair<Runnable, Executor>>
        synchronized(this) {
            if (completed) return
            valueRef.set(value)
            completed = true
            toNotify = listeners.toList()
            listeners.clear()
        }
        latch.countDown()
        for ((r, ex) in toNotify) {
            ex.execute(r)
        }
    }

    override fun cancel(mayInterruptIfRunning: Boolean): Boolean = false
    override fun isCancelled(): Boolean = false
    override fun isDone(): Boolean = completed

    override fun get(): T {
        latch.await()
        return valueRef.get()
    }

    override fun get(timeout: Long, unit: TimeUnit): T {
        if (!latch.await(timeout, unit)) {
            throw java.util.concurrent.TimeoutException("Timed out waiting for ListenableFuture")
        }
        return valueRef.get()
    }

    override fun addListener(listener: Runnable, executor: Executor) {
        val runNow = synchronized(this) {
            if (completed) {
                true
            } else {
                listeners.add(listener to executor)
                false
            }
        }
        if (runNow) {
            executor.execute(listener)
        }
    }
}

/**
 * Ren ruting av Media3-spoling og hopp (musikk vs. talelyd vs. NRK direkte).
 * Enhetstestes direkte i JVM.
 */
object Media3SeekRouter {

    sealed interface Action {
        data class SeekPosSec(val targetSec: Int) : Action
        data class SkipTrack(val delta: Int) : Action
        data class SeekLiveLagSec(val targetLagSec: Int) : Action
    }

    fun resolveRelativeSeek(
        deltaSec: Int,
        isLive: Boolean,
        posSec: Int,
        durationSec: Int,
        lagSec: Int
    ): Action {
        if (isLive) {
            return Action.SeekLiveLagSec((lagSec - deltaSec).coerceIn(0, 10_590))
        }
        val maxSec = if (durationSec > 0) durationSec else Int.MAX_VALUE
        return Action.SeekPosSec((posSec + deltaSec).coerceIn(0, maxSec))
    }

    fun resolveSeek(
        currentIndex: Int,
        requestedIndex: Int,
        positionMs: Long,
        seekCommand: Int,
        source: String,
        isLive: Boolean,
        posSec: Int,
        durationSec: Int,
        lagSec: Int
    ): Action? {
        if (seekCommand == Player.COMMAND_SEEK_FORWARD) {
            return resolveRelativeSeek(30, isLive, posSec, durationSec, lagSec)
        }
        if (seekCommand == Player.COMMAND_SEEK_BACK) {
            return resolveRelativeSeek(-15, isLive, posSec, durationSec, lagSec)
        }

        val isSpoken = LyrionFormatters.isSpokenWordSource(source)

        val isNext = seekCommand == Player.COMMAND_SEEK_TO_NEXT ||
            seekCommand == Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM ||
            (currentIndex == 1 && requestedIndex == 2)

        if (isNext) {
            return when {
                isLive -> Action.SeekLiveLagSec((lagSec - 30).coerceAtLeast(0))
                isSpoken -> {
                    val maxSec = if (durationSec > 0) durationSec else Int.MAX_VALUE
                    Action.SeekPosSec((posSec + 30).coerceIn(0, maxSec))
                }
                else -> Action.SkipTrack(1)
            }
        }

        val isPrev = seekCommand == Player.COMMAND_SEEK_TO_PREVIOUS ||
            seekCommand == Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM ||
            (currentIndex == 1 && requestedIndex == 0)

        if (isPrev) {
            return when {
                isLive -> Action.SeekLiveLagSec((lagSec + 30).coerceAtMost(10_590))
                isSpoken -> Action.SeekPosSec((posSec - 15).coerceAtLeast(0))
                else -> Action.SkipTrack(-1)
            }
        }

        if (!isLive && durationSec > 0 && positionMs != C.TIME_UNSET && positionMs >= 0L) {
            val targetSec = (positionMs / 1000L).toInt().coerceIn(0, durationSec)
            return Action.SeekPosSec(targetSec)
        }

        return null
    }

    fun hasActiveMediaItem(
        engineActive: Boolean,
        enginePlaying: Boolean,
        np: NowPlayingState
    ): Boolean {
        val hasRealTitle = !NowPlayingState.isIdleTitle(np.title)
        if (hasRealTitle) return true
        return engineActive && (
            enginePlaying ||
                np.mode == "play" ||
                np.mode == "pause" ||
                np.queueTotal > 0
            )
    }

    fun resolveNotificationTitle(
        rawTitle: String,
        playingFallback: String = "Playing…"
    ): String {
        return if (NowPlayingState.isIdleTitle(rawTitle)) {
            playingFallback
        } else {
            rawTitle
        }
    }
}

/**
 * Ren JVM-logikk for volum og levetid når RallarMekk Mobil fungerer som aktiv fjernkontroll
 * for en ekstern Lyrion-sone (låseskjerm / bakgrunn med Media3 PLAYBACK_TYPE_REMOTE).
 */
object RemoteVolumeLogic {
    const val DEFAULT_VOLUME_STEP_PCT = 3
    const val REMOTE_IDLE_GRACE_MS = 180_000L

    fun clampDeviceVolume(volume: Int, maxVol: Int): Pair<Int, Int> {
        val safeMax = maxVol.coerceIn(10, 100)
        return safeMax to volume.coerceIn(0, safeMax)
    }

    fun computeSteppedVolume(currentVolume: Int, deltaPct: Int, maxVol: Int): Int {
        val (safeMax, safeCur) = clampDeviceVolume(currentVolume, maxVol)
        return (safeCur + deltaPct).coerceIn(0, safeMax)
    }

    fun shouldKeepRemoteSessionAlive(
        isLocalPlayerActive: Boolean,
        isAutomotiveConnected: Boolean,
        remoteMac: String,
        phoneMac: String,
        mode: String,
        isAppInForeground: Boolean,
        elapsedSinceActiveMs: Long
    ): Boolean {
        if (isLocalPlayerActive || isAutomotiveConnected) return false
        if (remoteMac.isBlank()) return false
        if (phoneMac.isNotBlank() && remoteMac.equals(phoneMac, ignoreCase = true)) return false
        return when (mode) {
            "play" -> true
            "pause" -> isAppInForeground || (elapsedSinceActiveMs in 0L until REMOTE_IDLE_GRACE_MS)
            else -> false
        }
    }
}

/**
 * Ren JVM-politikk for automatisk bytte til telefonspiller i bil / ved Bluetooth-lyd / på 5G.
 */
object CarZoneSwitchPolicy {
    // AudioDeviceInfo sink-typer for Bluetooth-lyd (heltallskonstanter i Android SDK)
    private const val TYPE_BLUETOOTH_A2DP = 8
    private const val TYPE_BLE_HEADSET = 26
    private const val TYPE_BLE_SPEAKER = 27
    private const val TYPE_BLE_BROADCAST = 30

    fun isBluetoothAudioSinkType(deviceType: Int, isSink: Boolean): Boolean {
        if (!isSink) return false
        return deviceType == TYPE_BLUETOOTH_A2DP ||
            deviceType == TYPE_BLE_HEADSET ||
            deviceType == TYPE_BLE_SPEAKER ||
            deviceType == TYPE_BLE_BROADCAST
    }

    fun shouldKeepSleepingPhoneSelected(
        savedIsPhone: Boolean,
        slimPortBlocked: Boolean
    ): Boolean {
        return savedIsPhone && !slimPortBlocked
    }

    fun shouldAutoSwitchToPhone(
        phoneMac: String,
        slimPortBlocked: Boolean,
        isAutomotiveOrCarMode: Boolean,
        newlyConnectedBluetoothAudio: Boolean,
        transitionedToRemoteSsh: Boolean,
        isInitialProcessResolveWithBluetoothAudio: Boolean
    ): Boolean {
        if (phoneMac.isBlank() || slimPortBlocked) return false
        return isAutomotiveOrCarMode ||
            newlyConnectedBluetoothAudio ||
            transitionedToRemoteSsh ||
            isInitialProcessResolveWithBluetoothAudio
    }
}

/**
 * Struper Binder/Media3-invalidering til faktiske strukturelle endringer eller spoling > 4 sek,
 * slik at Android Auto ikke kveles av unødige `invalidateState()`-kall hvert 2. sekund.
 */
object Media3StateDiff {

    data class StructuralSignature(
        val hasTrack: Boolean,
        val isPlaying: Boolean,
        val pbState: Int,
        val title: String,
        val artist: String,
        val album: String,
        val artworkUriStr: String,
        val durationSec: Int,
        val isLive: Boolean,
        val mediaId: String,
        val isRemoteMode: Boolean = false,
        val deviceVolume: Int = 0,
        val maxDeviceVolume: Int = 100,
        val remoteZoneLabel: String = ""
    )

    fun shouldInvalidate(
        prevSig: StructuralSignature?,
        nextSig: StructuralSignature,
        expectedPosSec: Int,
        incomingPosSec: Int
    ): Boolean {
        if (prevSig == null || prevSig != nextSig) return true
        if (nextSig.isLive || !nextSig.hasTrack) return false
        return kotlin.math.abs(incomingPosSec - expectedPosSec) > 4
    }
}

@OptIn(UnstableApi::class)
class TrmMedia3Player(
    looper: Looper = Looper.getMainLooper(),
    private val onPlayCommand: () -> Unit,
    private val onPauseCommand: () -> Unit,
    private val onStopCommand: () -> Unit,
    private val onSkipCommand: (Int) -> Unit,
    private val onSeekPosCommand: (Int) -> Unit,
    private val onSeekLiveLagCommand: (Int) -> Unit,
    private val onPlayMediaItemCommand: (MediaItem) -> Unit = {},
    private val onSetDeviceVolumeCommand: (Int) -> Unit = {},
    private val onAdjustDeviceVolumeCommand: (Int) -> Unit = {},
    private val playingFallbackProvider: () -> String = { "Playing…" }
) : SimpleBasePlayer(looper) {

    private var snapshot = NowPlayingState()
    private var artworkBytes: ByteArray? = null
    private var artworkUri: Uri? = null
    private var engineActive: Boolean = false
    private var enginePlaying: Boolean = false
    private var remoteMode: Boolean = false
    private var remoteZoneLabel: String = ""
    private var remoteCurrentVolume: Int = 50
    private var remoteMaxVolume: Int = 100
    private var preMuteRemoteVolume: Int = 25
    private var pendingLoadingItem: MediaItem? = null
    private var pendingLoadingElapsedMs: Long = 0L
    private var lastSignature: Media3StateDiff.StructuralSignature? = null
    private var lastSnapshotAnchorPosSec: Int = 0
    private var lastSnapshotAnchorElapsedMs: Long = 0L
    private var lastSnapshotWasPlaying: Boolean = false

    fun updatePlaybackSnapshot(
        state: NowPlayingState,
        artworkData: ByteArray?,
        artworkUri: Uri? = null,
        active: Boolean,
        nativePlaying: Boolean,
        isRemoteZone: Boolean = false,
        remoteZoneName: String = "",
        maxVolume: Int = 100
    ) {
        snapshot = state
        artworkBytes = artworkData
        this.artworkUri = artworkUri
        engineActive = active
        enginePlaying = nativePlaying
        remoteMode = isRemoteZone
        remoteZoneLabel = if (isRemoteZone) remoteZoneName.trim() else ""
        val (safeMax, safeVol) = RemoteVolumeLogic.clampDeviceVolume(state.volume, maxVolume)
        remoteMaxVolume = safeMax
        remoteCurrentVolume = safeVol
        if (isRemoteZone && safeVol > 0) {
            preMuteRemoteVolume = safeVol
        }
        if (active && (nativePlaying || !NowPlayingState.isIdleTitle(state.title))) {
            pendingLoadingItem = null
        }

        val hasTrack = Media3SeekRouter.hasActiveMediaItem(active, nativePlaying, state)
        val loadingActive = !hasTrack &&
            pendingLoadingItem?.let { SystemClock.elapsedRealtime() - pendingLoadingElapsedMs < 8_000L } == true
        val isPlayingNow = (active && (state.mode == "play" || nativePlaying)) || loadingActive
        val pbState = when {
            loadingActive -> Player.STATE_BUFFERING
            !hasTrack -> Player.STATE_IDLE
            else -> Player.STATE_READY
        }
        val displayTitle = Media3SeekRouter.resolveNotificationTitle(state.title, playingFallbackProvider())
        val artistLine = state.artist.ifBlank { state.subtitle }.ifBlank { "RallarMekk" }
        val albumLine = state.album.ifBlank { state.badge }
        val itemId = "trm_cur_${state.trackId.ifBlank { state.title.hashCode().toString() }}"
        val nextSig = Media3StateDiff.StructuralSignature(
            hasTrack = hasTrack,
            isPlaying = isPlayingNow,
            pbState = pbState,
            title = displayTitle,
            artist = artistLine,
            album = albumLine,
            artworkUriStr = artworkUri?.toString().orEmpty(),
            durationSec = state.durationSec,
            isLive = state.isLive,
            mediaId = itemId,
            isRemoteMode = isRemoteZone,
            deviceVolume = safeVol,
            maxDeviceVolume = safeMax,
            remoteZoneLabel = remoteZoneLabel
        )
        val nowElapsed = SystemClock.elapsedRealtime()
        val elapsedSec = if (lastSnapshotWasPlaying && lastSnapshotAnchorElapsedMs > 0L) {
            ((nowElapsed - lastSnapshotAnchorElapsedMs).coerceAtLeast(0L) / 1000L).toInt()
        } else {
            0
        }
        val expectedPosSec = (lastSnapshotAnchorPosSec + elapsedSec).coerceAtLeast(0)

        if (Media3StateDiff.shouldInvalidate(lastSignature, nextSig, expectedPosSec, state.posSec)) {
            lastSignature = nextSig
            lastSnapshotAnchorPosSec = state.posSec.coerceAtLeast(0)
            lastSnapshotAnchorElapsedMs = nowElapsed
            lastSnapshotWasPlaying = isPlayingNow
            invalidateState()
        }
    }

    fun updateEngineState(active: Boolean, nativePlaying: Boolean) {
        if (engineActive == active && enginePlaying == nativePlaying) return
        engineActive = active
        enginePlaying = nativePlaying
        lastSignature = null
        invalidateState()
    }

    private var transientFocusPause = false

    /**
     * While another app borrows the sound, the session still wants to play but is held back. Media3
     * then keeps the foreground service, so the sound can come back while the app is in the background.
     */
    fun setTransientFocusPause(held: Boolean) {
        if (transientFocusPause == held) return
        transientFocusPause = held
        lastSignature = null
        invalidateState()
    }

    fun onLocaleChanged() {
        lastSignature = null
        invalidateState()
    }

    override fun getState(): State {
        val np = snapshot
        val hasTrack = Media3SeekRouter.hasActiveMediaItem(engineActive, enginePlaying, np)
        val loadingItem = if (!hasTrack) {
            pendingLoadingItem?.takeIf { SystemClock.elapsedRealtime() - pendingLoadingElapsedMs < 8_000L }
        } else {
            null
        }
        val isPlayingNow = (engineActive && (np.mode == "play" || enginePlaying)) || loadingItem != null
        val pbState = when {
            loadingItem != null -> Player.STATE_BUFFERING
            !hasTrack -> Player.STATE_IDLE
            else -> Player.STATE_READY
        }

        val cmdsBuilder = Player.Commands.Builder().addAll(
            Player.COMMAND_PLAY_PAUSE,
            Player.COMMAND_PREPARE,
            Player.COMMAND_STOP,
            Player.COMMAND_SET_MEDIA_ITEM,
            Player.COMMAND_CHANGE_MEDIA_ITEMS,
            Player.COMMAND_GET_CURRENT_MEDIA_ITEM,
            Player.COMMAND_GET_METADATA,
            Player.COMMAND_GET_TIMELINE
        )
        if (hasTrack) {
            cmdsBuilder.addAll(
                Player.COMMAND_SEEK_TO_NEXT,
                Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                Player.COMMAND_SEEK_TO_PREVIOUS,
                Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
                Player.COMMAND_SEEK_BACK,
                Player.COMMAND_SEEK_FORWARD
            )
            if (!np.isLive && np.durationSec > 0) {
                cmdsBuilder.add(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM)
            }
        }
        if (remoteMode) {
            cmdsBuilder.addAll(
                Player.COMMAND_GET_DEVICE_VOLUME,
                Player.COMMAND_SET_DEVICE_VOLUME_WITH_FLAGS,
                Player.COMMAND_ADJUST_DEVICE_VOLUME_WITH_FLAGS
            )
            @Suppress("DEPRECATION")
            cmdsBuilder.addAll(
                Player.COMMAND_SET_DEVICE_VOLUME,
                Player.COMMAND_ADJUST_DEVICE_VOLUME
            )
        } else {
            cmdsBuilder.addAll(
                Player.COMMAND_GET_AUDIO_ATTRIBUTES,
                Player.COMMAND_GET_DEVICE_VOLUME
            )
        }

        val playlist = if (hasTrack) {
            val displayTitle = Media3SeekRouter.resolveNotificationTitle(np.title, playingFallbackProvider())
            val artistLine = np.artist.ifBlank { np.subtitle }.ifBlank { "RallarMekk" }
            val albumLine = np.album.ifBlank { np.badge }
            val subtitleLine = if (remoteMode && remoteZoneLabel.isNotBlank()) {
                "$remoteZoneLabel · $artistLine"
            } else {
                artistLine
            }
            val albumMetaLine = if (remoteMode && remoteZoneLabel.isNotBlank()) {
                listOfNotNull(remoteZoneLabel, albumLine.takeIf { it.isNotBlank() }).joinToString(" · ")
            } else {
                albumLine
            }
            val metaBuilder = MediaMetadata.Builder()
                .setTitle(displayTitle)
                .setArtist(artistLine)
                .setAlbumTitle(albumMetaLine)
                .setDisplayTitle(displayTitle)
                .setSubtitle(subtitleLine)
                .setIsPlayable(true)
            if (artworkUri != null) {
                metaBuilder.setArtworkUri(artworkUri)
            } else {
                val art = artworkBytes
                if (art != null && art.isNotEmpty()) {
                    metaBuilder.setArtworkData(art, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
                }
            }
            val meta = metaBuilder.build()

            val durationUs = if (!np.isLive && np.durationSec > 0) {
                np.durationSec.toLong() * 1_000_000L
            } else {
                C.TIME_UNSET
            }

            val prevItem = MediaItemData.Builder("trm_prev")
                .setMediaItem(MediaItem.Builder().setMediaId("trm_prev").build())
                .setIsSeekable(false)
                .build()
            val curItem = MediaItemData.Builder("trm_cur_${np.trackId.ifBlank { np.title.hashCode().toString() }}")
                .setMediaItem(
                    MediaItem.Builder()
                        .setMediaId("trm_current")
                        .setMediaMetadata(meta)
                        .build()
                )
                .setMediaMetadata(meta)
                .setDurationUs(durationUs)
                .setIsSeekable(!np.isLive && np.durationSec > 0)
                .setIsDynamic(np.isLive)
                .build()
            val nextItem = MediaItemData.Builder("trm_next")
                .setMediaItem(MediaItem.Builder().setMediaId("trm_next").build())
                .setIsSeekable(false)
                .build()

            listOf(prevItem, curItem, nextItem)
        } else if (loadingItem != null) {
            val loadingData = MediaItemData.Builder(loadingItem.mediaId.ifBlank { "trm_loading" })
                .setMediaItem(loadingItem)
                .setMediaMetadata(loadingItem.mediaMetadata)
                .build()
            listOf(loadingData)
        } else {
            emptyList()
        }

        val currentIdx = when {
            hasTrack -> 1
            loadingItem != null -> 0
            else -> C.INDEX_UNSET
        }
        val posMs = if (np.isLive || loadingItem != null) 0L else (np.posSec.coerceAtLeast(0).toLong() * 1_000L)
        val posSupplier = if (isPlayingNow && !np.isLive && np.durationSec > 0 && loadingItem == null) {
            PositionSupplier.getExtrapolating(posMs, 1f)
        } else {
            PositionSupplier.getConstant(posMs)
        }

        val (safeMax, safeVol) = RemoteVolumeLogic.clampDeviceVolume(
            volume = if (remoteMode) remoteCurrentVolume else np.volume,
            maxVol = if (remoteMode) remoteMaxVolume else 100
        )
        val deviceInfo = if (remoteMode) {
            DeviceInfo.Builder(DeviceInfo.PLAYBACK_TYPE_REMOTE)
                .setMinVolume(0)
                .setMaxVolume(safeMax)
                .setRoutingControllerId(remoteZoneLabel.ifBlank { null })
                .build()
        } else {
            DeviceInfo.Builder(DeviceInfo.PLAYBACK_TYPE_LOCAL)
                .setMinVolume(0)
                .setMaxVolume(100)
                .build()
        }
        val audioAttrs = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val heldBack = transientFocusPause && !isPlayingNow && hasTrack && !remoteMode
        return State.Builder()
            .setAvailableCommands(cmdsBuilder.build())
            .setPlayWhenReady(isPlayingNow || heldBack, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
            .setPlaybackSuppressionReason(
                if (heldBack) {
                    Player.PLAYBACK_SUPPRESSION_REASON_TRANSIENT_AUDIO_FOCUS_LOSS
                } else {
                    Player.PLAYBACK_SUPPRESSION_REASON_NONE
                }
            )
            .setPlaybackState(pbState)
            .setPlaylist(playlist)
            .setCurrentMediaItemIndex(currentIdx)
            .setContentPositionMs(posSupplier)
            .setSeekBackIncrementMs(15_000L)
            .setSeekForwardIncrementMs(30_000L)
            .setAudioAttributes(audioAttrs)
            .setDeviceInfo(deviceInfo)
            .setDeviceVolume(safeVol)
            .setIsDeviceMuted(remoteMode && safeVol == 0)
            .build()
    }

    override fun handlePrepare(): ListenableFuture<*> {
        invalidateState()
        return ImmediateListenableFuture<Void?>(null)
    }

    override fun handleSetMediaItems(
        mediaItems: MutableList<MediaItem>,
        startIndex: Int,
        startPositionMs: Long
    ): ListenableFuture<*> {
        val chosen = if (startIndex in mediaItems.indices) mediaItems[startIndex] else mediaItems.firstOrNull()
        if (chosen != null && (chosen.mediaId == "trm_current" || chosen.mediaId == AutoMenuCodec.PLAY_RESUME_LAST)) {
            lastSignature = null
            onPlayCommand()
            return ImmediateListenableFuture<Void?>(null)
        }
        pendingLoadingItem = chosen
        pendingLoadingElapsedMs = SystemClock.elapsedRealtime()
        lastSignature = null
        invalidateState()
        if (chosen != null) {
            onPlayMediaItemCommand(chosen)
        }
        return ImmediateListenableFuture<Void?>(null)
    }

    override fun handleSetPlayWhenReady(playWhenReady: Boolean): ListenableFuture<*> {
        if (playWhenReady) {
            onPlayCommand()
        } else {
            onPauseCommand()
        }
        return ImmediateListenableFuture<Void?>(null)
    }

    override fun handleStop(): ListenableFuture<*> {
        onStopCommand()
        return ImmediateListenableFuture<Void?>(null)
    }

    override fun handleSeek(
        mediaItemIndex: Int,
        positionMs: Long,
        seekCommand: Int
    ): ListenableFuture<*> {
        val np = snapshot
        val action = Media3SeekRouter.resolveSeek(
            currentIndex = if (playlistIsReady()) 1 else C.INDEX_UNSET,
            requestedIndex = mediaItemIndex,
            positionMs = positionMs,
            seekCommand = seekCommand,
            source = np.source,
            isLive = np.isLive,
            posSec = np.posSec,
            durationSec = np.durationSec,
            lagSec = np.lagSec
        )
        when (action) {
            is Media3SeekRouter.Action.SeekPosSec -> onSeekPosCommand(action.targetSec)
            is Media3SeekRouter.Action.SkipTrack -> onSkipCommand(action.delta)
            is Media3SeekRouter.Action.SeekLiveLagSec -> onSeekLiveLagCommand(action.targetLagSec)
            null -> Unit
        }
        return ImmediateListenableFuture<Void?>(null)
    }

    override fun handleSetDeviceVolume(deviceVolume: Int, flags: Int): ListenableFuture<*> {
        if (remoteMode) {
            val (_, clamped) = RemoteVolumeLogic.clampDeviceVolume(deviceVolume, remoteMaxVolume)
            remoteCurrentVolume = clamped
            if (clamped > 0) preMuteRemoteVolume = clamped
            snapshot = snapshot.copy(volume = clamped)
            lastSignature = null
            invalidateState()
            onSetDeviceVolumeCommand(clamped)
        }
        return ImmediateListenableFuture<Void?>(null)
    }

    override fun handleIncreaseDeviceVolume(flags: Int): ListenableFuture<*> {
        if (remoteMode) {
            val next = RemoteVolumeLogic.computeSteppedVolume(
                currentVolume = remoteCurrentVolume,
                deltaPct = RemoteVolumeLogic.DEFAULT_VOLUME_STEP_PCT,
                maxVol = remoteMaxVolume
            )
            remoteCurrentVolume = next
            if (next > 0) preMuteRemoteVolume = next
            snapshot = snapshot.copy(volume = next)
            lastSignature = null
            invalidateState()
            onAdjustDeviceVolumeCommand(1)
        }
        return ImmediateListenableFuture<Void?>(null)
    }

    override fun handleDecreaseDeviceVolume(flags: Int): ListenableFuture<*> {
        if (remoteMode) {
            val next = RemoteVolumeLogic.computeSteppedVolume(
                currentVolume = remoteCurrentVolume,
                deltaPct = -RemoteVolumeLogic.DEFAULT_VOLUME_STEP_PCT,
                maxVol = remoteMaxVolume
            )
            remoteCurrentVolume = next
            if (next > 0) preMuteRemoteVolume = next
            snapshot = snapshot.copy(volume = next)
            lastSignature = null
            invalidateState()
            onAdjustDeviceVolumeCommand(-1)
        }
        return ImmediateListenableFuture<Void?>(null)
    }

    override fun handleSetDeviceMuted(muted: Boolean, flags: Int): ListenableFuture<*> {
        if (remoteMode) {
            val target = if (muted) {
                if (remoteCurrentVolume > 0) preMuteRemoteVolume = remoteCurrentVolume
                0
            } else {
                RemoteVolumeLogic.clampDeviceVolume(preMuteRemoteVolume.coerceAtLeast(1), remoteMaxVolume).second
            }
            remoteCurrentVolume = target
            snapshot = snapshot.copy(volume = target)
            lastSignature = null
            invalidateState()
            onSetDeviceVolumeCommand(target)
        }
        return ImmediateListenableFuture<Void?>(null)
    }

    private fun playlistIsReady(): Boolean {
        return Media3SeekRouter.hasActiveMediaItem(engineActive, enginePlaying, snapshot)
    }
}
