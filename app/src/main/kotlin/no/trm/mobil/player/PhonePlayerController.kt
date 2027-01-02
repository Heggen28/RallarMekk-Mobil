package no.trm.mobil.player

import android.app.UiModeManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.ServiceConnection
import android.content.res.Configuration
import android.database.ContentObserver
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import no.trm.mobil.ProfileStore
import no.trm.mobil.R
import no.trm.mobil.core.GrantedMode
import no.trm.mobil.core.KeyManager
import no.trm.mobil.core.SshTunnelManager
import no.trm.mobil.core.TunnelState
import no.trm.mobil.lyrion.LyrionFormatters
import no.trm.mobil.lyrion.LyrionRpcClient
import no.trm.mobil.lyrion.NowPlayingState
import org.json.JSONArray
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

enum class PhonePlayerPhase {
    OFF,
    STARTING,
    CONNECTED,
    PLAYING,
    BLOCKED_SLIM_PORT,
    ERROR
}

data class PhonePlayerStatus(
    val phase: PhonePlayerPhase = PhonePlayerPhase.OFF,
    val playerName: String = "",
    val virtualMac: String = "",
    val statusMessage: String? = null
) {
    val isEnabled: Boolean
        get() = phase == PhonePlayerPhase.STARTING ||
            phase == PhonePlayerPhase.CONNECTED ||
            phase == PhonePlayerPhase.PLAYING
}

/**
 * Styrer telefonens innebygde Squeezelite-spiller fra hovedprosessen:
 * - Binder og snakker med `:squeezelite` (`SqueezeliteProcessService`) over `Messenger` IPC
 * - Kobler `TunnelState`, `AudioFocus`, `ACTION_AUDIO_BECOMING_NOISY`, `WakeLock`/`WifiLock`
 * - Oppdaterer Media3 `TrmMedia3Player` og holder synk mot Lyrion JSON-RPC (`127.0.0.1:9000`)
 */
class PhonePlayerController(
    private val context: Context,
    private val keyManager: KeyManager,
    private val profileStore: ProfileStore,
    private val tunnelManager: SshTunnelManager,
    private val rpc: LyrionRpcClient = LyrionRpcClient(),
    private val playbackPersistence: PhonePlaybackPersistence = PhonePlaybackPersistence(context)
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val ioExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "TrmPhonePlayerIo").apply { isDaemon = true }
    }
    private val transportExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "TrmTransport").apply { isDaemon = true }
    }
    private val scheduler = Executors.newSingleThreadScheduledExecutor { r ->
        Thread(r, "TrmPhonePlayerPoll").apply { isDaemon = true }
    }

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    private val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager

    private val defaultPlayerName: String =
        "${Build.MANUFACTURER} ${Build.MODEL}".trim().ifBlank { "RallarMekk Mobil" }

    val virtualMac: String by lazy { keyManager.getOrCreateIdentity().virtualMac }

    var status by mutableStateOf(
        PhonePlayerStatus(
            phase = PhonePlayerPhase.OFF,
            playerName = defaultPlayerName,
            virtualMac = ""
        )
    )
        private set

    private val serviceListeners = CopyOnWriteArrayList<(PhonePlayerStatus) -> Unit>()
    private var media3Player: TrmMedia3Player? = null
    private var zoneConnectedCallback: ((mac: String, selectZone: Boolean) -> Unit)? = null
    private var uiRefreshCallback: (() -> Unit)? = null
    private var spokenLayoutCallback: ((Boolean) -> Unit)? = null
    private var autoCustomLayoutCallback: ((List<AutoCustomAction>) -> Unit)? = null
    private var localPlayerActivatedCallback: (() -> Unit)? = null
    private var forceSelectPhoneZoneCallback: ((String) -> Unit)? = null

    @Volatile
    private var automotiveConnected: Boolean = false

    @Volatile
    private var initialAudioDevicesObserved: Boolean = false

    @Volatile
    private var lastSpokenLayout: Boolean? = null

    @Volatile
    private var lastAutoActions: List<AutoCustomAction>? = null

    @Volatile
    private var desiredEnabled = false

    @Volatile
    private var engineStartSent = false

    @Volatile
    private var isBoundToSqueezelite = false

    @Volatile
    private var remoteMessenger: Messenger? = null

    @Volatile
    private var pendingTransferFromMac: String? = null

    @Volatile
    private var pendingSelectZone: Boolean = false

    private val pendingConnectPlayAction = AtomicReference<((String, LyrionRpcClient) -> Unit)?>(null)
    private val playActionSeq = AtomicInteger(0)

    @Volatile
    private var switchingTrackUntilElapsedMs: Long = 0L

    @Volatile
    private var lastAutoActionStartElapsedMs: Long = 0L

    @Volatile
    private var lastAutomotiveConnectElapsedMs: Long = 0L

    @Volatile
    private var nativePlaying: Boolean = false

    @Volatile
    private var latestSnapshot: NowPlayingState =
        playbackPersistence.toSeededNowPlayingState() ?: NowPlayingState()

    @Volatile
    private var latestMaxVol: Int = 100

    @Volatile
    private var activeAutoMediaIdHint: String = ""

    @Volatile
    private var activePocketUuidHint: String = ""

    @Volatile
    private var activeStorytelBookIdHint: String = ""

    @Volatile
    private var activeAutoHintElapsedMs: Long = 0L

    private val artworkResolver = Media3ArtworkResolver(context)
    private val favoriteChecker = SessionFavoriteChecker(
        lookup = rpc::fetchSnapshotFavoriteState,
        executor = Executors.newSingleThreadExecutor { r ->
            Thread(r, "TrmPhoneFavoriteIo").apply { isDaemon = true }
        },
        nowMs = SystemClock::elapsedRealtime
    )

    private var pollFuture: ScheduledFuture<*>? = null
    private var lockReleaseRunnable: Runnable? = null
    private var idleHibernateRunnable: Runnable? = null

    // Another app has the sound for a moment (dictation, a voice message). The player and its
    // foreground service are kept, since Android does not let us start them again from the background.
    @Volatile
    private var transientFocusPauseTimeout: Runnable? = null

    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null
    private var lastWakeLockAcquireElapsedMs: Long = 0L

    // Volumsynk (Android STREAM_MUSIC <-> Lyrion)
    private var volumeObserverRegistered = false
    private var volumeBroadcastRegistered = false
    private var lastAndroidStreamVol = -1
    private var lastSentLmsVolPct = -1

    @Volatile
    private var lastSentLmsVolMs = 0L

    // Usann til Lyrion har fått telefonens volum etter tilkobling. Lyrion sender sitt lagrede volum
    // når avspilling starter, og det skal ikke kunne skru opp telefonen.
    @Volatile
    private var volumeAlignedWithLyrion = false

    // Pause som er trykket, men som Lyrion ikke har bekreftet (f.eks. under nettbytte)
    private val unconfirmedPause = UnconfirmedPause()

    private val audioFocusHelper = PlayerAudioFocusHelper(
        context = context,
        onPauseImmediate = { keepFocus ->
            pauseOutputImmediatelyAndLyrion(keepFocusForTransientResume = keepFocus)
        },
        onResumeAllowed = { sendResumeToLyrion() }
    )

    private val volumeObserver = object : ContentObserver(mainHandler) {
        override fun onChange(selfChange: Boolean) {
            handleAndroidVolumeChanged()
        }
    }

    private val volumeBroadcastReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == ACTION_VOLUME_CHANGED) {
                val stream = intent.getIntExtra(EXTRA_VOLUME_STREAM_TYPE, -1)
                if (stream == -1 || stream == AudioManager.STREAM_MUSIC) {
                    handleAndroidVolumeChanged()
                }
            }
        }
    }

    @Volatile
    private var appInForeground: Boolean = false

    fun onAppForegroundChanged(inForeground: Boolean) {
        appInForeground = inForeground
    }

    private val bluetoothSinkCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            if (!initialAudioDevicesObserved) {
                initialAudioDevicesObserved = true
                return
            }
            val added = addedDevices ?: return
            if (added.any { CarZoneSwitchPolicy.isBluetoothAudioSinkType(it.type, it.isSink) }) {
                Log.i(TAG_AUTO, "Bluetooth-lydutgang tilkoblet -> velger telefonspiller automatisk")
                lastBluetoothConnectElapsedMs = SystemClock.elapsedRealtime()
                activatePhoneZoneForCarOrBluetooth(
                    prewarmEngine = BluetoothAutoPlayPolicy.shouldPrewarmEngine(
                        appInForeground = appInForeground,
                        carMode = automotiveConnected || isCarUiModeActive()
                    )
                )
            }
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            val removed = removedDevices?.filter { it.isSink }?.map { it.type }.orEmpty()
            if (!desiredEnabled || removed.none(HeadphoneRemovalPolicy::isPersonalOutput)) return
            // Normally Android has already sent «becoming noisy». The short wait also lets earbuds that only
            // switch Bluetooth profile come back before we decide that the sound went to the loudspeaker.
            mainHandler.postDelayed({
                val sinceNoisy = SystemClock.elapsedRealtime() - lastNoisyElapsedMs
                val remaining = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).map { it.type }
                if (sinceNoisy > HEADPHONE_REMOVAL_CHECK_MS * 3 &&
                    HeadphoneRemovalPolicy.shouldPause(removed, remaining)
                ) {
                    handleBecomingNoisy()
                }
            }, HEADPHONE_REMOVAL_CHECK_MS)
        }
    }

    /**
     * Lives as long as the app process. It used to belong to TrmPlayerService, which Android could stop while the
     * sound went on, and then nobody paused when the headphones were disconnected.
     */
    private val becomingNoisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                lastNoisyElapsedMs = SystemClock.elapsedRealtime()
                handleBecomingNoisy()
            }
        }
    }
    private var lastNoisyElapsedMs = -HEADPHONE_REMOVAL_CHECK_MS * 4

    private val ipcClientHandler = object : Handler(Looper.getMainLooper()) {
        override fun handleMessage(msg: Message) {
            val data = msg.data
            when (msg.what) {
                SqueezeliteIpc.EVENT_CONNECTION_STATE -> {
                    val addr = data.getString(SqueezeliteIpc.KEY_ADDRESS).orEmpty()
                    onSqueezeliteConnectionState(addr)
                }

                SqueezeliteIpc.EVENT_INITIAL_OUTPUT_READY -> {
                    onSqueezeliteInitialOutputReady()
                }

                SqueezeliteIpc.EVENT_POWERED_OFF -> {
                    onSqueezelitePoweredOff()
                }

                SqueezeliteIpc.EVENT_PLAYBACK_STATE -> {
                    val playing = data.getBoolean(SqueezeliteIpc.KEY_PLAYING, false)
                    onSqueezelitePlaybackState(playing)
                }

                SqueezeliteIpc.EVENT_VOLUME_CHANGED -> {
                    val pct = data.getInt(SqueezeliteIpc.KEY_VOLUME_PERCENT, -1)
                    if (pct >= 0) {
                        onSqueezeliteVolumeFromLms(pct)
                    }
                }

                SqueezeliteIpc.EVENT_STREAM_CUT -> {
                    onSqueezeliteStreamCut()
                }

                SqueezeliteIpc.EVENT_LOAD_FAILED -> {
                    val reason = data.getString(SqueezeliteIpc.KEY_MESSAGE)
                        ?: context.getString(R.string.playersvc_error_engine_start)
                    disableWithFailure(reason, blockedSlim = false)
                }

                SqueezeliteIpc.EVENT_NATIVE_LOG -> Unit
                else -> super.handleMessage(msg)
            }
        }
    }

    private val ipcClientMessenger = Messenger(ipcClientHandler)

    private val squeezeliteConn = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            remoteMessenger = Messenger(service)
            sendToSqueezelite(SqueezeliteIpc.MSG_REGISTER_CLIENT)
            if (desiredEnabled && !engineStartSent) {
                sendStartEngineToSqueezelite()
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            remoteMessenger = null
            engineStartSent = false
            nativePlaying = false
            releaseLocksNow()
            if (desiredEnabled) {
                val st = tunnelManager.currentState()
                if (st is TunnelState.ConnectedLan || (st is TunnelState.ConnectedSsh && !st.slimPortBlocked)) {
                    updateStatus(
                        phase = PhonePlayerPhase.STARTING,
                        message = context.getString(R.string.playersvc_status_restoring_engine)
                    )
                    mainHandler.postDelayed({
                        if (desiredEnabled && !engineStartSent) {
                            bindSqueezeliteProcess()
                        }
                    }, 600L)
                }
            }
        }
    }

    private val tunnelListener: (TunnelState) -> Unit = { state ->
        mainHandler.post {
            onTunnelStateChanged(state)
        }
    }

    init {
        updateStatus(PhonePlayerPhase.OFF, message = null, macOverride = "")
        AutoTileArtworkGenerator.preseedCoreTilesAsync(context)
        ioExecutor.execute {
            val mac = virtualMac
            updateStatus(status.phase, status.statusMessage, macOverride = mac)
        }
        runCatching {
            audioManager.registerAudioDeviceCallback(bluetoothSinkCallback, mainHandler)
        }
        runCatching {
            ContextCompat.registerReceiver(
                context,
                becomingNoisyReceiver,
                IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        }
        tunnelManager.addStateListener(tunnelListener)
    }

    fun attachMedia3Player(player: TrmMedia3Player?) {
        media3Player = player
        if (player != null) {
            val snap = latestSnapshot
            val active = desiredEnabled
            val playing = active && (nativePlaying || snap.mode == "play")
            player.updatePlaybackSnapshot(
                state = snap,
                artworkData = null,
                artworkUri = artworkResolver.currentCachedUri(),
                active = active,
                nativePlaying = playing
            )
        }
        pushMedia3Snapshot()
    }

    fun currentSnapshot(): NowPlayingState = latestSnapshot

    fun isLocalPlayerActive(): Boolean = desiredEnabled || status.isEnabled

    fun isCurrentContentSpokenOrTimeShiftable(): Boolean {
        val snap = latestSnapshot
        return LyrionFormatters.isSpokenWordSource(snap.source) || snap.isLive
    }

    fun setSpokenLayoutListener(listener: ((Boolean) -> Unit)?) {
        spokenLayoutCallback = listener
        if (listener != null) {
            val cur = isCurrentContentSpokenOrTimeShiftable()
            lastSpokenLayout = cur
            listener(cur)
        } else {
            lastSpokenLayout = null
        }
    }

    fun setAutoCustomLayoutListener(listener: ((List<AutoCustomAction>) -> Unit)?) {
        autoCustomLayoutCallback = listener
        if (listener != null) {
            val cur = AutoCustomLayoutResolver.resolveActions(latestSnapshot)
            lastAutoActions = cur
            listener(cur)
        } else {
            lastAutoActions = null
        }
    }

    private fun notifySpokenLayoutIfChanged() {
        val spoken = isCurrentContentSpokenOrTimeShiftable()
        if (spoken != lastSpokenLayout) {
            lastSpokenLayout = spoken
            spokenLayoutCallback?.invoke(spoken)
        }
        val actions = AutoCustomLayoutResolver.resolveActions(latestSnapshot)
        if (actions != lastAutoActions) {
            lastAutoActions = actions
            autoCustomLayoutCallback?.invoke(actions)
        }
    }

    fun setZoneCallbacks(
        onZoneConnected: ((mac: String, selectZone: Boolean) -> Unit)?,
        onUiRefresh: (() -> Unit)?
    ) {
        zoneConnectedCallback = onZoneConnected
        uiRefreshCallback = onUiRefresh
    }

    fun setOnLocalPlayerActivatedListener(listener: (() -> Unit)?) {
        localPlayerActivatedCallback = listener
    }

    fun setForceSelectPhoneZoneCallback(cb: ((String) -> Unit)?) {
        forceSelectPhoneZoneCallback = cb
    }

    fun refreshMedia3FromLocalState() {
        pushMedia3Snapshot()
    }

    fun isAutomotiveConnected(): Boolean = automotiveConnected

    fun isCarUiModeActive(): Boolean =
        (context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager)
            ?.currentModeType == Configuration.UI_MODE_TYPE_CAR

    fun hasConnectedBluetoothAudioSink(): Boolean = runCatching {
        audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            .any { CarZoneSwitchPolicy.isBluetoothAudioSinkType(it.type, it.isSink) }
    }.getOrDefault(false)

    /**
     * Sant når en «spill»-tast mest sannsynlig er sendt av Bluetooth-enheten selv ved tilkobling,
     * og ikke er et trykk. Se [BluetoothAutoPlayPolicy].
     */
    fun isLikelyAutomaticBluetoothPlay(keyCode: Int, fromBluetoothStack: Boolean): Boolean {
        return BluetoothAutoPlayPolicy.isLikelyAutomaticPlay(
            keyCode = keyCode,
            fromBluetoothStack = fromBluetoothStack,
            hasBluetoothOutput = hasConnectedBluetoothAudioSink() || hasConnectedHearingAid(),
            msSinceBluetoothConnected = msSinceBluetoothConnected()
        )
    }

    private fun hasConnectedHearingAid(): Boolean = runCatching {
        audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            .any { it.type == AudioDeviceInfo.TYPE_HEARING_AID }
    }.getOrDefault(false)

    private fun persistPhoneAsSelectedZoneInPrefs(mac: String) {
        val sp = context.getSharedPreferences("trm_roon_ui", Context.MODE_PRIVATE)
        val raw = sp.getString("mobile_recent_zone_macs", null).orEmpty()
        val updated = mutableListOf(mac)
        val arr = runCatching { JSONArray(raw) }.getOrNull()
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val s = arr.optString(i, "").trim()
                if (s.isNotEmpty() && !s.equals(mac, ignoreCase = true) && updated.size < 12) {
                    updated.add(s)
                }
            }
        }
        val outArr = JSONArray()
        updated.forEach { outArr.put(it) }
        sp.edit()
            .putString("selected_mac", mac)
            .putString("mobile_recent_zone_macs", outArr.toString())
            .apply()
    }

    fun activatePhoneZoneForCarOrBluetooth(prewarmEngine: Boolean = true) {
        localPlayerActivatedCallback?.invoke()
        if (profileStore.load() == null || isSlimPortBlockedForQuickTile()) return
        val mac = virtualMac.ifBlank { return }
        persistPhoneAsSelectedZoneInPrefs(mac)
        mainHandler.post { forceSelectPhoneZoneCallback?.invoke(mac) }
        if (prewarmEngine && !desiredEnabled) {
            enablePhonePlayer(transferFromMac = null, selectOnConnect = true)
        }
    }

    fun addStatusListener(listener: (PhonePlayerStatus) -> Unit) {
        serviceListeners.add(listener)
        listener(status)
    }

    fun removeStatusListener(listener: (PhonePlayerStatus) -> Unit) {
        serviceListeners.remove(listener)
    }

    fun currentVirtualMac(): String = virtualMac

    fun isCurrentlyPlayingAudio(): Boolean {
        return desiredEnabled &&
            (nativePlaying || status.phase == PhonePlayerPhase.PLAYING || latestSnapshot.mode == "play")
    }

    fun isSlimPortBlockedForQuickTile(): Boolean {
        val profile = profileStore.load() ?: return false
        val curTunnel = tunnelManager.currentState()
        return (!profile.isManualLanOnly && profile.grantedMode == GrantedMode.MODE_9000) ||
            (curTunnel as? TunnelState.ConnectedSsh)?.slimPortBlocked == true ||
            status.phase == PhonePlayerPhase.BLOCKED_SLIM_PORT
    }

    fun currentTitleForUi(): String {
        val live = latestSnapshot.title.trim()
        if (!NowPlayingState.isIdleTitle(live)) return live
        val persisted = playbackPersistence.getPersistedPlayback()?.title?.trim().orEmpty()
        return if (!NowPlayingState.isIdleTitle(persisted)) persisted else ""
    }

    fun toggleFromQuickTile() {
        if (isCurrentlyPlayingAudio()) {
            pauseOutputImmediatelyAndLyrion(keepFocusForTransientResume = false)
            return
        }
        if (status.phase == PhonePlayerPhase.STARTING) {
            disablePhonePlayer(stopLyrionPlayback = true)
            return
        }
        if (desiredEnabled && status.phase == PhonePlayerPhase.CONNECTED) {
            startMediaLibraryService(preferForeground = true)
            sendPlayToLyrion()
            return
        }
        val seededTitle = currentTitleForUi().ifBlank { "RallarMekk" }
        latestSnapshot = latestSnapshot.copy(mode = "play", title = seededTitle)
        val snapBefore = latestSnapshot
        val persisted = playbackPersistence.getPersistedPlayback()
        startMediaLibraryService(preferForeground = true)
        playAutoAction { mac, client ->
            client.resumeOrPlay(mac, snapBefore, persisted)
        }
    }

    fun updateMaxVolHint(maxVol: Int) {
        latestMaxVol = maxVol.coerceIn(10, 100)
    }

    fun clearBlockedHintIfCleared() {
        if (status.phase == PhonePlayerPhase.BLOCKED_SLIM_PORT || status.phase == PhonePlayerPhase.ERROR) {
            updateStatus(PhonePlayerPhase.OFF, message = null)
        }
    }

    /** Brukeren har valgt noe å spille på telefonen, så en eldre pause som ikke kom fram, gjelder ikke lenger. */
    fun notePlayRequested() {
        unconfirmedPause.clear()
    }

    fun enablePhonePlayer(transferFromMac: String? = null, selectOnConnect: Boolean = true) {
        val profile = profileStore.load()
        if (profile == null) {
            updateStatus(PhonePlayerPhase.ERROR, context.getString(R.string.playersvc_error_configure_server))
            return
        }
        val curTunnel = tunnelManager.currentState()
        if ((!profile.isManualLanOnly && profile.grantedMode == GrantedMode.MODE_9000) ||
            (curTunnel as? TunnelState.ConnectedSsh)?.slimPortBlocked == true
        ) {
            updateStatus(
                PhonePlayerPhase.BLOCKED_SLIM_PORT,
                context.getString(R.string.playersvc_error_slim_port_blocked)
            )
            return
        }

        cancelIdleHibernate()
        // Slås spilleren på uten at noen ba om lyd (f.eks. Bluetooth), må en pause som aldri kom fram, fortsatt gjelde
        if (!transferFromMac.isNullOrBlank()) unconfirmedPause.clear()
        desiredEnabled = true
        localPlayerActivatedCallback?.invoke()
        pendingTransferFromMac = transferFromMac?.takeIf { it.isNotBlank() && it != virtualMac }
        pendingSelectZone = selectOnConnect

        tunnelManager.setKeepAliveForPlayer(true)
        tunnelManager.onStart()
        registerVolumeObserver()
        updateStatus(PhonePlayerPhase.STARTING, context.getString(R.string.playersvc_status_connecting_slim))
        startMediaLibraryService()
        startSnapshotPolling()

        val stateAfterStart = tunnelManager.currentState()
        when (stateAfterStart) {
            is TunnelState.ConnectedLan -> bindSqueezeliteProcess()
            is TunnelState.ConnectedSsh -> {
                if (stateAfterStart.slimPortBlocked) {
                    disableWithFailure(
                        context.getString(R.string.playersvc_error_slim_port_blocked),
                        blockedSlim = true
                    )
                } else {
                    bindSqueezeliteProcess()
                }
            }
            is TunnelState.AuthFailed -> disableWithFailure(stateAfterStart.message, blockedSlim = false)
            is TunnelState.HostKeyMismatch -> disableWithFailure(stateAfterStart.message, blockedSlim = false)
            is TunnelState.PortConflict -> disableWithFailure(stateAfterStart.message, blockedSlim = false)
            else -> Unit // onTunnelStateChanged vil binde straks tunnelen er klar
        }
    }

    fun disablePhonePlayer(stopLyrionPlayback: Boolean = false) {
        cancelIdleHibernate()
        desiredEnabled = false
        pendingTransferFromMac = null
        pendingSelectZone = false
        pendingConnectPlayAction.set(null)
        nativePlaying = false

        val mac = virtualMac
        if (stopLyrionPlayback) {
            val pauseToken = unconfirmedPause.request()
            transportExecutor.execute {
                runCatching { rpc.call(mac, listOf("trm", "sync_now")) }
                // Et nytt trykk på «spill» kan ha opphevet pausen mens den lå i kø
                if (unconfirmedPause.pendingToken() == pauseToken) {
                    runCatching { pauseAndConfirm(mac, pauseToken) }
                }
            }
        }

        stopSnapshotPolling()
        unregisterVolumeObserver()
        endTransientFocusPause()
        audioFocusHelper.abandonFocus()
        releaseLocksNow()
        tunnelManager.setKeepAliveForPlayer(false)

        stopAndUnbindSqueezeliteProcess()
        playbackPersistence.recordSnapshot(latestSnapshot, forceFlushToDisk = true)
        latestSnapshot = latestSnapshot.copy(mode = "pause")
        pushMedia3Snapshot()
        updateStatus(PhonePlayerPhase.OFF, message = null)
        uiRefreshCallback?.invoke()
    }

    fun handleBecomingNoisy() {
        if (!desiredEnabled) return
        if (!nativePlaying && latestSnapshot.mode != "play" && status.phase != PhonePlayerPhase.PLAYING) {
            giveUpTransientFocusPause()
            audioFocusHelper.abandonFocus()
            return
        }
        pauseOutputImmediatelyAndLyrion(keepFocusForTransientResume = false)
    }

    fun handleStopFromMediaSession() {
        if (!desiredEnabled) return
        pauseOutputImmediatelyAndLyrion(keepFocusForTransientResume = false)
    }

    fun pauseOutputImmediatelyAndLyrion(keepFocusForTransientResume: Boolean = false) {
        if (!desiredEnabled) return
        if (engineStartSent) {
            sendToSqueezelite(SqueezeliteIpc.MSG_STOP_OUTPUT_NOW)
        }
        nativePlaying = false
        latestSnapshot = latestSnapshot.copy(mode = "pause")
        val pauseToken = unconfirmedPause.request()
        playbackPersistence.recordSnapshot(latestSnapshot, forceFlushToDisk = true)
        if (keepFocusForTransientResume) {
            beginTransientFocusPause()
        } else {
            endTransientFocusPause()
            audioFocusHelper.abandonFocus()
            scheduleLockRelease()
            scheduleIdleHibernate()
        }
        if (status.phase == PhonePlayerPhase.PLAYING) {
            updateStatus(PhonePlayerPhase.CONNECTED, message = null)
        }
        pushMedia3Snapshot()
        val mac = virtualMac
        transportExecutor.execute {
            runCatching {
                pauseAndConfirm(mac, pauseToken)
                rpc.call(mac, listOf("trm", "sync_now"))
                fetchAndPushSnapshotNow(mac)
                mainHandler.post { uiRefreshCallback?.invoke() }
            }
        }
    }

    fun stopLocalPlayback() {
        if (!desiredEnabled) return
        if (engineStartSent) {
            sendToSqueezelite(SqueezeliteIpc.MSG_STOP_OUTPUT_NOW)
        }
        nativePlaying = false
        latestSnapshot = latestSnapshot.copy(mode = "stop")
        val pauseToken = unconfirmedPause.request()
        playbackPersistence.recordSnapshot(latestSnapshot, forceFlushToDisk = true)
        endTransientFocusPause()
        audioFocusHelper.abandonFocus()
        scheduleLockRelease()
        scheduleIdleHibernate()
        if (status.phase == PhonePlayerPhase.PLAYING) {
            updateStatus(PhonePlayerPhase.CONNECTED, message = null)
        }
        pushMedia3Snapshot()
        val mac = virtualMac
        transportExecutor.execute {
            runCatching {
                rpc.call(mac, listOf("stop"))
                unconfirmedPause.confirm(pauseToken)
                rpc.call(mac, listOf("trm", "sync_now"))
                fetchAndPushSnapshotNow(mac)
                mainHandler.post { uiRefreshCallback?.invoke() }
            }
        }
    }

    fun sendPlayToLyrion() {
        if (!desiredEnabled) return
        cancelIdleHibernate()
        val granted = audioFocusHelper.requestFocus()
        if (!granted) return
        unconfirmedPause.clear()
        awaitSoundAfterTransientFocusPause()
        acquireLocksForPlayback()
        val snapBefore = latestSnapshot
        val persisted = playbackPersistence.getPersistedPlayback()
        latestSnapshot = snapBefore.copy(mode = "play")
        pushMedia3Snapshot()
        val mac = virtualMac
        transportExecutor.execute {
            if (!ensureTunnelAndRpcReady()) return@execute
            runCatching {
                rpc.resumeOrPlay(mac, snapBefore, persisted)
                fetchAndPushSnapshotNow(mac)
                mainHandler.post { uiRefreshCallback?.invoke() }
            }
        }
    }

    fun notifyAutomotiveControllerConnected() {
        lastAutomotiveConnectElapsedMs = SystemClock.elapsedRealtime()
        automotiveConnected = true
        cancelIdleHibernate()
        activatePhoneZoneForCarOrBluetooth(prewarmEngine = true)
    }

    fun notifyAutomotiveControllerDisconnected() {
        automotiveConnected = false
        if (desiredEnabled && !nativePlaying && latestSnapshot.mode != "play") {
            scheduleIdleHibernate()
        }
    }

    fun handlePlayFromMediaSession() {
        if (SystemClock.elapsedRealtime() - lastAutoActionStartElapsedMs < 2_500L) {
            return
        }
        if (desiredEnabled) {
            sendPlayToLyrion()
            return
        }
        val snapBefore = latestSnapshot
        val persisted = playbackPersistence.getPersistedPlayback()
        playAutoAction { mac, client ->
            client.resumeOrPlay(mac, snapBefore, persisted)
        }
    }

    fun handlePauseFromMediaSession() {
        val now = SystemClock.elapsedRealtime()
        val playing = nativePlaying || latestSnapshot.mode == "play"
        val justConnectedCar = now - lastAutomotiveConnectElapsedMs in 0L..1_500L
        val justStartedAuto = now - lastAutoActionStartElapsedMs in 0L..1_200L
        if (playing && (justConnectedCar || justStartedAuto)) {
            return
        }
        pauseOutputImmediatelyAndLyrion(keepFocusForTransientResume = false)
    }

    fun playAutoAction(
        mediaIdHint: String = "",
        action: (mac: String, rpc: LyrionRpcClient) -> Unit
    ) {
        cancelIdleHibernate()
        val now = SystemClock.elapsedRealtime()
        lastAutoActionStartElapsedMs = now
        val switchingSpecificItem = mediaIdHint.isNotBlank()
        if (switchingSpecificItem) {
            switchingTrackUntilElapsedMs = now + 8_000L
            activeAutoMediaIdHint = mediaIdHint
            activeAutoHintElapsedMs = now
            activePocketUuidHint = if (mediaIdHint.startsWith(AutoMenuCodec.PLAY_PC_EP)) {
                AutoMenuCodec.decodeTuple(mediaIdHint.removePrefix(AutoMenuCodec.PLAY_PC_EP), 1)
                    ?.firstOrNull().orEmpty()
            } else {
                ""
            }
            activeStorytelBookIdHint = if (mediaIdHint.startsWith(AutoMenuCodec.PLAY_ST_BOOK)) {
                mediaIdHint.removePrefix(AutoMenuCodec.PLAY_ST_BOOK)
            } else {
                ""
            }
        } else {
            activeAutoMediaIdHint = ""
            activePocketUuidHint = ""
            activeStorytelBookIdHint = ""
        }
        Log.i(
            TAG_AUTO,
            "playAutoAction hint='$mediaIdHint' desired=$desiredEnabled phase=${status.phase} tunnel=${tunnelManager.currentState()}"
        )
        val granted = audioFocusHelper.requestFocus()
        if (!granted) {
            Log.w(TAG_AUTO, "playAutoAction aborted: audio focus denied")
            return
        }
        unconfirmedPause.clear()
        awaitSoundAfterTransientFocusPause()
        acquireLocksForPlayback()
        val mySeq = playActionSeq.incrementAndGet()
        if (switchingSpecificItem && engineStartSent) {
            sendToSqueezelite(SqueezeliteIpc.MSG_STOP_OUTPUT_NOW)
            nativePlaying = false
        }
        val readyPhase = status.phase == PhonePlayerPhase.CONNECTED || status.phase == PhonePlayerPhase.PLAYING
        if (desiredEnabled && readyPhase) {
            val mac = virtualMac
            transportExecutor.execute {
                if (!ensureTunnelAndRpcReady(mySeq)) {
                    Log.w(TAG_AUTO, "playAutoAction dropped/failed tunnel health check seq=$mySeq")
                    return@execute
                }
                if (playActionSeq.get() != mySeq) return@execute
                runCatching {
                    if (switchingSpecificItem) {
                        runCatching { rpc.call(mac, listOf("trm", "sync_now"), readTimeoutMs = 2_500) }
                        runCatching { rpc.call(mac, listOf("stop"), readTimeoutMs = 2_500) }
                    }
                    rpc.call(mac, listOf("power", 1))
                    action(mac, rpc)
                    Log.i(TAG_AUTO, "playAutoAction executed seq=$mySeq hint='$mediaIdHint'")
                    fetchAndPushSnapshotNow(mac)
                    mainHandler.post { uiRefreshCallback?.invoke() }
                }.onFailure { err ->
                    Log.e(TAG_AUTO, "playAutoAction failed hint='$mediaIdHint': ${err.message}", err)
                }
            }
            return
        }
        pendingConnectPlayAction.set { mac, client ->
            if (playActionSeq.get() != mySeq) return@set
            if (switchingSpecificItem) {
                runCatching { client.call(mac, listOf("trm", "sync_now"), readTimeoutMs = 2_500) }
                runCatching { client.call(mac, listOf("stop"), readTimeoutMs = 2_500) }
            }
            action(mac, client)
            Log.i(TAG_AUTO, "playAutoAction executed on connect seq=$mySeq hint='$mediaIdHint'")
        }
        if (!desiredEnabled) {
            enablePhonePlayer(transferFromMac = null, selectOnConnect = true)
        } else {
            // Spilleren står i STARTING (f.eks. etter dødt nett/SSH): verifiser tunnel og bind på nytt ved behov
            transportExecutor.execute {
                ensureTunnelAndRpcReady(mySeq)
                if (playActionSeq.get() != mySeq) return@execute
                mainHandler.post {
                    if (desiredEnabled && !isBoundToSqueezelite && !engineStartSent) {
                        bindSqueezeliteProcess()
                    }
                }
            }
        }
    }

    fun seekRelativeSeconds(deltaSec: Int) {
        if (!desiredEnabled) return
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
            is Media3SeekRouter.Action.SeekPosSec -> sendSeekPosToLyrion(act.targetSec)
            is Media3SeekRouter.Action.SeekLiveLagSec -> sendSeekLiveLagToLyrion(act.targetLagSec)
            is Media3SeekRouter.Action.SkipTrack -> sendSkipToLyrion(act.delta)
        }
    }

    fun sendResumeToLyrion() {
        sendPlayToLyrion()
    }

    fun sendSkipToLyrion(delta: Int) {
        if (!desiredEnabled) return
        val mac = virtualMac
        transportExecutor.execute {
            runCatching {
                rpc.skipTrack(mac, delta)
                fetchAndPushSnapshotNow(mac)
            }
        }
    }

    fun sendSeekPosToLyrion(targetSec: Int) {
        if (!desiredEnabled) return
        val mac = virtualMac
        transportExecutor.execute {
            runCatching {
                rpc.seekPosition(mac, posSec = targetSec)
                fetchAndPushSnapshotNow(mac)
            }
        }
    }

    fun sendSeekLiveLagToLyrion(targetLagSec: Int) {
        if (!desiredEnabled) return
        val mac = virtualMac
        transportExecutor.execute {
            runCatching {
                rpc.seekPosition(mac, lagSec = targetLagSec)
                fetchAndPushSnapshotNow(mac)
            }
        }
    }

    fun jumpToLiveFromMediaSession() {
        if (!desiredEnabled) return
        sendSeekLiveLagToLyrion(0)
    }

    fun toggleShuffleFromMediaSession() {
        if (!desiredEnabled) return
        val mac = virtualMac
        val nextShuffle = if (latestSnapshot.shuffleMode == 0) 1 else 0
        transportExecutor.execute {
            runCatching {
                rpc.call(mac, listOf("playlist", "shuffle", nextShuffle))
                fetchAndPushSnapshotNow(mac)
                mainHandler.post { uiRefreshCallback?.invoke() }
            }
        }
    }

    fun toggleFavoriteFromMediaSession() {
        if (!desiredEnabled) return
        val mac = virtualMac
        val snap = latestSnapshot
        transportExecutor.execute {
            runCatching {
                val newFav = rpc.toggleSnapshotFavoriteOnServer(mac, snap)
                fetchAndPushSnapshotNow(mac, favoriteOverride = newFav)
                mainHandler.post { uiRefreshCallback?.invoke() }
            }
        }
    }

    fun seekNextChapterFromMediaSession() {
        if (!desiredEnabled) return
        val snap = latestSnapshot
        val next = snap.chapters.firstOrNull { it.startSec > snap.posSec + 2 }
        if (next != null) {
            sendSeekPosToLyrion(next.startSec)
        } else {
            seekRelativeSeconds(30)
        }
    }

    fun notifySnapshotFromUi(mac: String, state: NowPlayingState, maxVol: Int) {
        latestMaxVol = maxVol.coerceIn(10, 100)
        if (!desiredEnabled || mac != virtualMac) return
        val hintFresh = (SystemClock.elapsedRealtime() - activeAutoHintElapsedMs) < 15_000L
        val persisted = playbackPersistence.recordSnapshot(
            incoming = state,
            activeMediaIdHint = if (hintFresh) activeAutoMediaIdHint else "",
            pocketUuidHint = if (hintFresh) activePocketUuidHint else "",
            storytelBookIdHint = if (hintFresh) activeStorytelBookIdHint else ""
        )
        val snap = PhonePlaybackStateCodec.applyPreservedPosToSnapshot(state, persisted)
        rememberFavoriteFromUi(mac, previous = latestSnapshot, incoming = snap)
        latestSnapshot = snap
        pushMedia3Snapshot()
    }

    /** A favourite state changed in the app's own screens replaces what the session has looked up. */
    private fun rememberFavoriteFromUi(mac: String, previous: NowPlayingState, incoming: NowPlayingState) {
        val sameTrack = SessionFavoriteChecker.keyOf(mac, previous) == SessionFavoriteChecker.keyOf(mac, incoming)
        if (incoming.isFavorite || (sameTrack && previous.isFavorite)) {
            favoriteChecker.markKnown(mac, incoming)
        }
    }

    private fun applyCheckedFavorite(mac: String, key: String, favorite: Boolean) {
        val cur = latestSnapshot
        if (SessionFavoriteChecker.keyOf(mac, cur) != key || cur.isFavorite == favorite) return
        latestSnapshot = cur.copy(isFavorite = favorite)
        pushMedia3Snapshot()
    }

    fun clampAndSyncHardwareVolumeKey(isVolumeUp: Boolean): Boolean {
        if (!desiredEnabled) return false
        val maxStep = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val curStep = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        val nextStep = (curStep + if (isVolumeUp) 1 else -1).coerceIn(0, maxStep)
        val nextPct = PhoneVolumeMapper.stepToPercent(nextStep, maxStep)
        if (isVolumeUp && nextPct > latestMaxVol) {
            return true // Fang tasten så volumet ikke bryter maxVol-sperren i TrmRettigheter
        }
        return false // La Android vise vanlig volum-HUD og trigge ContentObserver
    }

    /**
     * Lyrion svarer OK på «pause» uten å gjøre noe mens sporet bufres, og spiller så videre.
     * Pausen regnes derfor som bekreftet først når Lyrion ikke lenger melder «play».
     */
    private fun pauseAndConfirm(mac: String, token: Int): Boolean {
        for (attempt in 0 until PAUSE_CONFIRM_ATTEMPTS) {
            if (attempt > 0) {
                runCatching { Thread.sleep(PAUSE_CONFIRM_INTERVAL_MS) }
                // Noen har trykket «spill» eller en ny pause i mellomtiden
                if (unconfirmedPause.pendingToken() != token) return !unconfirmedPause.isPending
            }
            rpc.call(mac, listOf("pause", "1"))
            if (rpc.call(mac, listOf("status", "-", 1)).optString("mode", "") != "play") {
                unconfirmedPause.confirm(token)
                return true
            }
        }
        return false
    }

    /** Sender en ubekreftet pause på nytt. Kjøres på [transportExecutor], i rekkefølge med spill og pause. */
    private fun resendUnconfirmedPause(mac: String): Boolean {
        val token = unconfirmedPause.pendingToken() ?: return true
        return runCatching { pauseAndConfirm(mac, token) }.getOrDefault(false).also { ok ->
            Log.i(TAG_AUTO, "Pause sendt på nytt etter brudd, bekreftet=$ok")
        }
    }

    private fun isReadyForPlayer(state: TunnelState): Boolean =
        state is TunnelState.ConnectedLan || (state is TunnelState.ConnectedSsh && !state.slimPortBlocked)

    private fun onTunnelStateChanged(state: TunnelState) {
        // Gjelder også når spilleren er slått av (dvale etter pause), ellers spiller Lyrion videre ved neste tilkobling
        if (isReadyForPlayer(state) && unconfirmedPause.isPending) {
            val mac = virtualMac
            transportExecutor.execute { resendUnconfirmedPause(mac) }
        }
        if (!desiredEnabled) return
        when (state) {
            is TunnelState.ConnectedLan -> {
                if (!isBoundToSqueezelite && !engineStartSent) {
                    bindSqueezeliteProcess()
                }
            }

            is TunnelState.ConnectedSsh -> {
                if (state.slimPortBlocked) {
                    disableWithFailure(
                        context.getString(R.string.playersvc_error_slim_port_blocked),
                        blockedSlim = true
                    )
                } else if (!isBoundToSqueezelite && !engineStartSent) {
                    bindSqueezeliteProcess()
                }
            }

            is TunnelState.AuthFailed -> disableWithFailure(state.message, blockedSlim = false)
            is TunnelState.HostKeyMismatch -> disableWithFailure(state.message, blockedSlim = false)
            is TunnelState.PortConflict -> disableWithFailure(state.message, blockedSlim = false)
            is TunnelState.BackingOff -> {
                if (status.phase != PhonePlayerPhase.PLAYING) {
                    updateStatus(
                        PhonePlayerPhase.STARTING,
                        context.getString(R.string.playersvc_status_network_wait, state.delaySeconds)
                    )
                }
            }
            is TunnelState.ProbingLan, is TunnelState.ConnectingSsh -> {
                if (status.phase != PhonePlayerPhase.PLAYING) {
                    updateStatus(
                        PhonePlayerPhase.STARTING,
                        context.getString(R.string.playersvc_status_connecting_rallarmekk)
                    )
                }
            }
            TunnelState.Disconnected, is TunnelState.Error -> Unit
        }
    }

    private fun disableWithFailure(message: String, blockedSlim: Boolean) {
        cancelIdleHibernate()
        desiredEnabled = false
        pendingTransferFromMac = null
        pendingSelectZone = false
        pendingConnectPlayAction.set(null)
        nativePlaying = false

        stopSnapshotPolling()
        unregisterVolumeObserver()
        endTransientFocusPause()
        audioFocusHelper.abandonFocus()
        releaseLocksNow()
        tunnelManager.setKeepAliveForPlayer(false)
        stopAndUnbindSqueezeliteProcess()

        latestSnapshot = NowPlayingState()
        pushMedia3Snapshot()
        updateStatus(
            phase = if (blockedSlim) PhonePlayerPhase.BLOCKED_SLIM_PORT else PhonePlayerPhase.ERROR,
            message = message
        )
        uiRefreshCallback?.invoke()
    }

    private fun startMediaLibraryService(preferForeground: Boolean = false) {
        val bgIntent = Intent(context, TrmPlayerService::class.java).apply {
            action = TrmPlayerService.ACTION_PREPARE_SESSION
        }
        val startedBg = runCatching { context.startService(bgIntent) }.isSuccess
        if (!startedBg && preferForeground) {
            val fgIntent = Intent(context, TrmPlayerService::class.java).apply {
                action = TrmPlayerService.ACTION_START_FOREGROUND_PLAYBACK
            }
            runCatching { ContextCompat.startForegroundService(context, fgIntent) }
        }
    }

    private fun bindSqueezeliteProcess() {
        if (!desiredEnabled || isBoundToSqueezelite) return
        val intent = Intent(context, SqueezeliteProcessService::class.java)
        runCatching {
            isBoundToSqueezelite = context.bindService(
                intent,
                squeezeliteConn,
                Context.BIND_AUTO_CREATE or Context.BIND_IMPORTANT
            )
        }
    }

    private fun sendStartEngineToSqueezelite() {
        if (!desiredEnabled || engineStartSent) return
        engineStartSent = true
        volumeAlignedWithLyrion = false
        val mobile = isCellularOrMetered()
        sendToSqueezelite(SqueezeliteIpc.MSG_START_ENGINE) {
            putString(SqueezeliteIpc.KEY_MAC, virtualMac)
            putString(SqueezeliteIpc.KEY_NAME, defaultPlayerName)
            putBoolean(SqueezeliteIpc.KEY_MOBILE_NETWORK, mobile)
        }
    }

    private fun stopAndUnbindSqueezeliteProcess() {
        if (remoteMessenger != null && engineStartSent) {
            sendToSqueezelite(SqueezeliteIpc.MSG_STOP_ENGINE)
        }
        engineStartSent = false
        remoteMessenger = null
        if (isBoundToSqueezelite) {
            isBoundToSqueezelite = false
            runCatching { context.unbindService(squeezeliteConn) }
        }
        runCatching {
            context.stopService(Intent(context, SqueezeliteProcessService::class.java))
        }
    }

    private fun sendToSqueezelite(what: Int, fill: Bundle.() -> Unit = {}) {
        val target = remoteMessenger ?: return
        val msg = Message.obtain(null, what).apply {
            replyTo = ipcClientMessenger
            data = Bundle().apply(fill)
        }
        runCatching { target.send(msg) }
    }

    private fun onSqueezeliteConnectionState(address: String) {
        if (!desiredEnabled) return
        if (address.isBlank()) {
            if (status.phase != PhonePlayerPhase.PLAYING) {
                updateStatus(PhonePlayerPhase.STARTING, context.getString(R.string.playersvc_status_connecting_lyrion))
            }
            return
        }

        val mac = virtualMac
        val transferFrom = pendingTransferFromMac
        pendingTransferFromMac = null
        val autoAction = pendingConnectPlayAction.getAndSet(null)
        val shouldSelect = pendingSelectZone
        pendingSelectZone = false

        updateStatus(
            phase = if (nativePlaying) PhonePlayerPhase.PLAYING else PhonePlayerPhase.CONNECTED,
            message = null
        )

        transportExecutor.execute {
            ensureTunnelAndRpcReady()
            resendUnconfirmedPause(mac)
            runCatching { rpc.call(mac, listOf("playerpref", "mp3StreamingMethod", "1")) }
            // Lyrions standard (PauseOff-PlayOn) starter musikken av seg selv når en spiller som falt ut
            // under avspilling, kobler til igjen. Telefonen skal bare spille når noen ber om det.
            runCatching { rpc.call(mac, listOf("playerpref", "powerOnResume", "PauseOff-NoneOn")) }
            alignLyrionVolumeToPhone(mac)
            runCatching { rpc.call(mac, listOf("power", 1)) }
            if (!transferFrom.isNullOrBlank() && transferFrom != mac) {
                runCatching { rpc.transferPlayback(transferFrom, mac) }
            }
            if (autoAction != null) {
                runCatching { autoAction(mac, rpc) }
                    .onFailure { err ->
                        Log.e(TAG_AUTO, "pendingConnectPlayAction failed: ${err.message}", err)
                    }
            }
            mainHandler.post {
                zoneConnectedCallback?.invoke(mac, shouldSelect || !transferFrom.isNullOrBlank() || autoAction != null)
                if (autoAction != null) uiRefreshCallback?.invoke()
            }
            fetchAndPushSnapshotNow(mac)
        }
    }

    private fun onSqueezeliteInitialOutputReady() {
        if (!desiredEnabled) return
        val mac = virtualMac
        ioExecutor.execute {
            runCatching { rpc.call(mac, listOf("power", 1)) }
        }
    }

    private fun onSqueezelitePoweredOff() {
        nativePlaying = false
        endTransientFocusPause()
        audioFocusHelper.abandonFocus()
        scheduleLockRelease()
        scheduleIdleHibernate()
        if (desiredEnabled) {
            updateStatus(PhonePlayerPhase.CONNECTED, message = null)
        }
        ioExecutor.execute {
            fetchAndPushSnapshotNow(virtualMac)
        }
    }

    private fun onSqueezelitePlaybackState(playing: Boolean) {
        nativePlaying = playing
        if (!desiredEnabled) return
        if (playing && unconfirmedPause.isPending) {
            // Lyrion fortsatte etter et brudd fordi pausen ikke kom fram
            nativePlaying = false
            sendToSqueezelite(SqueezeliteIpc.MSG_STOP_OUTPUT_NOW)
            val mac = virtualMac
            transportExecutor.execute { resendUnconfirmedPause(mac) }
            return
        }
        if (playing) {
            cancelIdleHibernate()
            val granted = audioFocusHelper.requestFocus()
            if (!granted) {
                pauseOutputImmediatelyAndLyrion()
                return
            }
            acquireLocksForPlayback()
            media3Player?.updateEngineState(active = desiredEnabled, nativePlaying = true)
            endTransientFocusPause()
            updateStatus(PhonePlayerPhase.PLAYING, message = null)
        } else {
            scheduleLockRelease()
            if (SystemClock.elapsedRealtime() >= switchingTrackUntilElapsedMs) {
                scheduleIdleHibernate()
            }
            updateStatus(PhonePlayerPhase.CONNECTED, message = null)
        }
        media3Player?.updateEngineState(active = desiredEnabled, nativePlaying = playing)
        ioExecutor.execute {
            fetchAndPushSnapshotNow(virtualMac)
        }
    }

    private fun onSqueezeliteStreamCut() {
        if (!desiredEnabled) return
        val mac = virtualMac
        ioExecutor.execute {
            // Vent til LocalRouter er tilbake online etter evt. Wi-Fi <-> 5G-bytte
            for (i in 0 until 60) {
                if (!desiredEnabled) return@execute
                if (isReadyForPlayer(tunnelManager.currentState())) break
                runCatching { Thread.sleep(250L) }
            }
            // Kom ikke forbindelsen tilbake, starter Lyrion strømmen selv når spilleren kobler til igjen
            if (!desiredEnabled || !isReadyForPlayer(tunnelManager.currentState())) return@execute
            runCatching { Thread.sleep(250L) }
            // «time +0» starter strømmen på nytt hvis Lyrion tror at det spilles. En pause som ikke kom fram
            // under bruddet, må derfor sendes først. På en pauset spiller tar «time +0» bare vare på posisjonen.
            transportExecutor.execute {
                if (!desiredEnabled || !resendUnconfirmedPause(mac)) return@execute
                runCatching { rpc.call(mac, listOf("time", "+0")) }
                fetchAndPushSnapshotNow(mac)
            }
        }
    }

    /** Telefonens eget volum gjelder ved tilkobling, slik at Lyrions lagrede volum ikke skrur den opp. */
    private fun alignLyrionVolumeToPhone(mac: String) {
        runCatching {
            val maxStep = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            val curStep = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
            rpc.setVolume(mac, PhoneVolumeMapper.stepToPercent(curStep, maxStep), latestMaxVol)
            lastSentLmsVolMs = SystemClock.elapsedRealtime()
            volumeAlignedWithLyrion = true
        }
    }

    private fun onSqueezeliteVolumeFromLms(percent: Int) {
        if (!desiredEnabled || !volumeAlignedWithLyrion) return
        val now = SystemClock.elapsedRealtime()
        if (lastSentLmsVolMs > 0L && now - lastSentLmsVolMs < 750L) {
            return
        }
        if (!nativePlaying && latestSnapshot.mode != "play") {
            return
        }
        val capped = percent.coerceIn(0, latestMaxVol)
        val maxStep = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val targetStep = PhoneVolumeMapper.percentToStep(capped, maxStep)
        val curStep = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        if (targetStep != curStep) {
            lastAndroidStreamVol = targetStep
            runCatching {
                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetStep, 0)
            }
        }
    }

    private fun handleAndroidVolumeChanged() {
        if (!desiredEnabled) return
        val maxStep = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val curStep = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        if (curStep == lastAndroidStreamVol) return

        var vol100 = PhoneVolumeMapper.stepToPercent(curStep, maxStep)
        if (vol100 > latestMaxVol) {
            vol100 = latestMaxVol
            val cappedStep = (vol100 * maxStep) / 100
            lastAndroidStreamVol = cappedStep
            runCatching {
                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, cappedStep, 0)
            }
        } else {
            lastAndroidStreamVol = curStep
        }

        if (vol100 != lastSentLmsVolPct) {
            lastSentLmsVolPct = vol100
            lastSentLmsVolMs = SystemClock.elapsedRealtime()
            val mac = virtualMac
            ioExecutor.execute {
                runCatching {
                    rpc.setVolume(mac, vol100, latestMaxVol)
                    volumeAlignedWithLyrion = true
                }
            }
        }
    }

    private fun registerVolumeObserver() {
        lastAndroidStreamVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        if (!volumeObserverRegistered) {
            runCatching {
                context.contentResolver.registerContentObserver(Settings.System.CONTENT_URI, true, volumeObserver)
                volumeObserverRegistered = true
            }
        }
        if (!volumeBroadcastRegistered) {
            runCatching {
                ContextCompat.registerReceiver(
                    context,
                    volumeBroadcastReceiver,
                    IntentFilter(ACTION_VOLUME_CHANGED),
                    ContextCompat.RECEIVER_NOT_EXPORTED
                )
                volumeBroadcastRegistered = true
            }
        }
    }

    private fun unregisterVolumeObserver() {
        if (volumeObserverRegistered) {
            runCatching { context.contentResolver.unregisterContentObserver(volumeObserver) }
            volumeObserverRegistered = false
        }
        if (volumeBroadcastRegistered) {
            runCatching { context.unregisterReceiver(volumeBroadcastReceiver) }
            volumeBroadcastRegistered = false
        }
    }

    private fun startSnapshotPolling() {
        pollFuture?.cancel(false)
        pollFuture = scheduler.scheduleWithFixedDelay({
            if (!desiredEnabled) return@scheduleWithFixedDelay
            val st = tunnelManager.currentState()
            val ok = st is TunnelState.ConnectedLan || (st is TunnelState.ConnectedSsh && !st.slimPortBlocked)
            if (ok && status.phase != PhonePlayerPhase.STARTING) {
                runCatching { fetchAndPushSnapshotNow(virtualMac) }
            }
        }, 1500L, 4000L, TimeUnit.MILLISECONDS)
    }

    private fun stopSnapshotPolling() {
        pollFuture?.cancel(false)
        pollFuture = null
    }

    private fun fetchAndPushSnapshotNow(mac: String, favoriteOverride: Boolean? = null) {
        val rawSnap = runCatching { rpc.fetchPlayerSnapshot(mac, latestMaxVol) }.getOrNull() ?: return
        val hintFresh = (SystemClock.elapsedRealtime() - activeAutoHintElapsedMs) < 15_000L
        val persisted = playbackPersistence.recordSnapshot(
            incoming = rawSnap,
            activeMediaIdHint = if (hintFresh) activeAutoMediaIdHint else "",
            pocketUuidHint = if (hintFresh) activePocketUuidHint else "",
            storytelBookIdHint = if (hintFresh) activeStorytelBookIdHint else ""
        )
        val prev = latestSnapshot
        val snap = PhonePlaybackStateCodec.applyPreservedPosToSnapshot(rawSnap, persisted).let { s ->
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
        latestSnapshot = snap
        if (favoriteOverride != null) {
            favoriteChecker.markKnown(mac, snap)
        } else {
            favoriteChecker.check(mac, snap) { key, favorite -> applyCheckedFavorite(mac, key, favorite) }
        }
        val (artUri, artBytes) = resolveArtworkForSnapshot(snap, active = true)
        mainHandler.post {
            val playingNow = nativePlaying || snap.mode == "play"
            if (desiredEnabled && playingNow) {
                acquireLocksForPlayback()
            }
            media3Player?.updatePlaybackSnapshot(
                state = snap,
                artworkData = if (artUri != null) null else artBytes,
                artworkUri = artUri,
                active = desiredEnabled,
                nativePlaying = playingNow
            )
            notifySpokenLayoutIfChanged()
            TrmQuickTileService.requestTileSync(context)
        }
    }

    private fun pushMedia3Snapshot() {
        val snap = latestSnapshot
        val active = desiredEnabled
        val playing = active && (nativePlaying || snap.mode == "play")
        val hasSeeded = !NowPlayingState.isIdleTitle(snap.title)
        ioExecutor.execute {
            val (artUri, artBytes) = if (active || hasSeeded) {
                resolveArtworkForSnapshot(snap, active = true)
            } else {
                null to null
            }
            mainHandler.post {
                media3Player?.updatePlaybackSnapshot(
                    state = snap,
                    artworkData = if (artUri != null) null else artBytes,
                    artworkUri = artUri,
                    active = active,
                    nativePlaying = playing
                )
                notifySpokenLayoutIfChanged()
            }
        }
    }

    private fun resolveArtworkForSnapshot(snap: NowPlayingState, active: Boolean): Pair<Uri?, ByteArray?> {
        return artworkResolver.resolve(snap, active)
    }

    private fun ensureTunnelAndRpcReady(seqCheck: Int = -1): Boolean {
        val deadline = SystemClock.elapsedRealtime() + 6_000L
        while (SystemClock.elapsedRealtime() < deadline) {
            if (seqCheck >= 0 && playActionSeq.get() != seqCheck) return false
            val st = tunnelManager.currentState()
            val ok = st is TunnelState.ConnectedLan || (st is TunnelState.ConnectedSsh && !st.slimPortBlocked)
            if (ok) break
            runCatching { Thread.sleep(150L) }
        }
        if (seqCheck >= 0 && playActionSeq.get() != seqCheck) return false
        val pingOk = runCatching {
            rpc.call("", listOf("serverstatus", 0, 0), readTimeoutMs = 2_500)
            true
        }.getOrDefault(false)
        if (!pingOk) {
            Log.w(TAG_AUTO, "RPC serverstatus failed before playback; triggering reconnectAndAwaitReady")
            runCatching { tunnelManager.reconnectAndAwaitReady(timeoutMs = 8_000L) }
            if (seqCheck >= 0 && playActionSeq.get() != seqCheck) return false
            return runCatching {
                rpc.call("", listOf("serverstatus", 0, 0), readTimeoutMs = 3_500)
                true
            }.getOrDefault(false)
        }
        return true
    }

    private fun beginTransientFocusPause() = holdSession(TRANSIENT_FOCUS_KEEP_MS)

    /** Playing again was asked for. Hold on until the sound is there, so the session never looks paused in between. */
    private fun awaitSoundAfterTransientFocusPause() {
        if (transientFocusPauseTimeout != null) holdSession(TRANSIENT_FOCUS_RESTART_MS)
    }

    private fun holdSession(timeoutMs: Long) {
        transientFocusPauseTimeout?.let { mainHandler.removeCallbacks(it) }
        cancelIdleHibernate()
        val r = Runnable { giveUpTransientFocusPause() }
        transientFocusPauseTimeout = r
        setSessionHeldBack(true)
        mainHandler.postDelayed(r, timeoutMs)
    }

    /** The other app kept the sound, or the headphones were unplugged: this is now an ordinary pause. */
    private fun giveUpTransientFocusPause() {
        if (transientFocusPauseTimeout == null) return
        endTransientFocusPause()
        audioFocusHelper.abandonFocus()
        scheduleLockRelease()
        scheduleIdleHibernate()
    }

    private fun endTransientFocusPause() {
        transientFocusPauseTimeout?.let { mainHandler.removeCallbacks(it) }
        transientFocusPauseTimeout = null
        setSessionHeldBack(false)
    }

    private fun setSessionHeldBack(held: Boolean) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            media3Player?.setTransientFocusPause(held)
        } else {
            mainHandler.post { media3Player?.setTransientFocusPause(held) }
        }
    }

    private fun scheduleIdleHibernate() {
        if (automotiveConnected) return
        if (transientFocusPauseTimeout != null) return
        idleHibernateRunnable?.let { mainHandler.removeCallbacks(it) }
        val r = Runnable {
            idleHibernateRunnable = null
            if (automotiveConnected) return@Runnable
            if (!desiredEnabled) return@Runnable
            if (nativePlaying || latestSnapshot.mode == "play") return@Runnable
            if (status.phase == PhonePlayerPhase.STARTING) return@Runnable
            if (SystemClock.elapsedRealtime() < switchingTrackUntilElapsedMs) return@Runnable
            Log.i(TAG_AUTO, "Idle hibernate after pause/stop (stopping background squeezelite)")
            disablePhonePlayer(stopLyrionPlayback = false)
        }
        idleHibernateRunnable = r
        mainHandler.postDelayed(r, IDLE_HIBERNATE_DELAY_MS)
    }

    private fun cancelIdleHibernate() {
        idleHibernateRunnable?.let { mainHandler.removeCallbacks(it) }
        idleHibernateRunnable = null
    }

    private fun acquireLocksForPlayback() {
        cancelIdleHibernate()
        lockReleaseRunnable?.let { mainHandler.removeCallbacks(it) }
        lockReleaseRunnable = null
        if (wakeLock == null) {
            wakeLock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "trm:player_cpu").apply {
                setReferenceCounted(false)
            }
        }
        if (wifiLock == null) {
            val wifiMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                WifiManager.WIFI_MODE_FULL_LOW_LATENCY
            } else {
                @Suppress("DEPRECATION")
                WifiManager.WIFI_MODE_FULL_HIGH_PERF
            }
            wifiLock = wifiManager.createWifiLock(wifiMode, "trm:player_wifi").apply {
                setReferenceCounted(false)
            }
        }
        val now = SystemClock.elapsedRealtime()
        runCatching {
            val wl = wakeLock
            if (wl != null) {
                if (!wl.isHeld) {
                    wl.acquire(WAKELOCK_SAFETY_TIMEOUT_MS)
                    lastWakeLockAcquireElapsedMs = now
                } else if (now - lastWakeLockAcquireElapsedMs >= WAKELOCK_REFRESH_INTERVAL_MS) {
                    wl.release()
                    wl.acquire(WAKELOCK_SAFETY_TIMEOUT_MS)
                    lastWakeLockAcquireElapsedMs = now
                }
            }
        }
        runCatching {
            if (wifiLock?.isHeld == false) wifiLock?.acquire()
        }
    }

    private fun scheduleLockRelease() {
        lockReleaseRunnable?.let { mainHandler.removeCallbacks(it) }
        val r = Runnable {
            if (!nativePlaying) {
                releaseLocksNow()
            }
        }
        lockReleaseRunnable = r
        mainHandler.postDelayed(r, 15_000L)
    }

    private fun releaseLocksNow() {
        lockReleaseRunnable?.let { mainHandler.removeCallbacks(it) }
        lockReleaseRunnable = null
        lastWakeLockAcquireElapsedMs = 0L
        runCatching { if (wakeLock?.isHeld == true) wakeLock?.release() }
        runCatching { if (wifiLock?.isHeld == true) wifiLock?.release() }
    }

    private fun isCellularOrMetered(): Boolean {
        val active = connectivityManager.activeNetwork
        val caps = active?.let { connectivityManager.getNetworkCapabilities(it) }
        val cellular = caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
        return cellular || connectivityManager.isActiveNetworkMetered
    }

    private fun updateStatus(
        phase: PhonePlayerPhase,
        message: String?,
        macOverride: String? = null
    ) {
        val applyBlock = {
            val next = PhonePlayerStatus(
                phase = phase,
                playerName = defaultPlayerName,
                virtualMac = macOverride ?: status.virtualMac,
                statusMessage = message
            )
            status = next
            for (l in serviceListeners) {
                l(next)
            }
            TrmQuickTileService.requestTileSync(context)
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            applyBlock()
        } else {
            mainHandler.post(applyBlock)
        }
    }

    companion object {
        // Delt med TrmMediaButtonReceiver, som ikke har tilgang til kontrolleren
        @Volatile
        private var lastBluetoothConnectElapsedMs: Long = -1L

        fun msSinceBluetoothConnected(): Long? {
            val connectedAt = lastBluetoothConnectElapsedMs
            return if (connectedAt >= 0L) SystemClock.elapsedRealtime() - connectedAt else null
        }

        private const val PAUSE_CONFIRM_ATTEMPTS = 8
        private const val PAUSE_CONFIRM_INTERVAL_MS = 500L
        private const val TAG_AUTO = "TrmAuto"
        private const val ACTION_VOLUME_CHANGED = "android.media.VOLUME_CHANGED_ACTION"
        private const val EXTRA_VOLUME_STREAM_TYPE = "android.media.EXTRA_VOLUME_STREAM_TYPE"
        private const val HEADPHONE_REMOVAL_CHECK_MS = 700L
        private const val IDLE_HIBERNATE_DELAY_MS = 45_000L
        private const val TRANSIENT_FOCUS_KEEP_MS = 10 * 60 * 1000L
        private const val TRANSIENT_FOCUS_RESTART_MS = 30_000L
        private const val WAKELOCK_SAFETY_TIMEOUT_MS = 6 * 60 * 60 * 1000L
        private const val WAKELOCK_REFRESH_INTERVAL_MS = 30 * 60 * 1000L
    }
}
