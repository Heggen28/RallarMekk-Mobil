package no.trm.mobil

import android.Manifest
import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.view.KeyEvent
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import no.trm.mobil.core.GrantedMode
import no.trm.mobil.core.LocalRouter
import no.trm.mobil.core.TunnelState
import no.trm.mobil.player.PhonePlayerPhase
import no.trm.mobil.player.TrmQuickTileService
import no.trm.mobil.ui.RallarMekkTheme
import no.trm.mobil.ui.RoonController
import no.trm.mobil.ui.RoonRootScreen
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    private lateinit var app: TrmMobilApp
    private lateinit var roonController: RoonController

    private val bgExecutor = Executors.newSingleThreadExecutor()
    private var tunnelState by mutableStateOf<TunnelState>(TunnelState.Disconnected)
    private var hasProfile by mutableStateOf(false)
    private var lastVolumeKeyTimeMs = 0L

    private val stateListener: (TunnelState) -> Unit = { state ->
        runOnUiThread {
            tunnelState = state
            hasProfile = app.profileStore.load() != null
            roonController.onTunnelStateChanged(state)
        }
    }

    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchQrScanner()
        } else {
            Toast.makeText(
                this,
                getString(R.string.act_camera_permission_required),
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    private val qrScanLauncher = registerForActivityResult(ScanContract()) { result ->
        val contents = result.contents
        if (!contents.isNullOrBlank()) {
            performQrRegistration(contents)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }

        app = application as TrmMobilApp
        roonController = RoonController(
            context = this,
            phoneVirtualMacProvider = { app.phonePlayerController.status.virtualMac },
            isPhonePlayerEnabledProvider = { app.phonePlayerController.status.isEnabled },
            isPhonePlayerPlayingProvider = { app.phonePlayerController.isCurrentlyPlayingAudio() },
            onLocalPhoneSetPause = { pause ->
                if (pause) {
                    app.phonePlayerController.pauseOutputImmediatelyAndLyrion()
                } else {
                    requestNotificationPermissionIfNeeded()
                    app.remoteZoneSessionController.yieldToLocalOrAuto()
                    app.phonePlayerController.handlePlayFromMediaSession()
                }
            },
            onLocalPhoneStop = { app.phonePlayerController.stopLocalPlayback() },
            onEnablePhonePlayerForPlay = { startPhonePlayerWithNotificationPermission() },
            onPhonePlayRequested = { app.phonePlayerController.notePlayRequested() },
            onPhoneSnapshotUpdated = { mac, snap, maxVol ->
                app.phonePlayerController.notifySnapshotFromUi(mac, snap, maxVol)
            },
            onRemoteSnapshotUpdated = { mac, zoneName, snap, maxVol ->
                app.remoteZoneSessionController.onUiRemoteSnapshot(mac, zoneName, snap, maxVol)
            },
            onMaxVolUpdated = { maxVol ->
                app.phonePlayerController.updateMaxVolHint(maxVol)
            },
            phonePlayerNameProvider = { app.phonePlayerController.status.playerName },
            isSlimPortBlockedProvider = { app.phonePlayerController.isSlimPortBlockedForQuickTile() },
            shouldAutoPreferPhoneNowProvider = {
                app.phonePlayerController.isAutomotiveConnected() ||
                    app.phonePlayerController.isCarUiModeActive() ||
                    app.phonePlayerController.hasConnectedBluetoothAudioSink()
            },
            onYieldRemoteSession = { app.remoteZoneSessionController.yieldToLocalOrAuto() }
        )
        app.phonePlayerController.setForceSelectPhoneZoneCallback { mac ->
            roonController.selectZone(mac)
        }
        app.remoteZoneSessionController.setVolumeChangedFromSessionListener { mac, vol ->
            roonController.onExternalRemoteVolumeSynced(mac, vol)
        }
        app.phonePlayerController.setZoneCallbacks(
            onZoneConnected = { mac, selectZone ->
                roonController.onPhonePlayerConnected(mac, selectZone)
            },
            onUiRefresh = {
                roonController.refreshPlayersNow()
            }
        )
        hasProfile = app.profileStore.load() != null
        tunnelState = app.tunnelManager.currentState()

        setContent {
            RallarMekkTheme {
                RoonRootScreen(
                    controller = roonController,
                    tunnelState = tunnelState,
                    hasProfile = hasProfile,
                    phonePlayerStatus = app.phonePlayerController.status,
                    onRetryConnection = {
                        if (app.profileStore.load() != null) {
                            Toast.makeText(this, getString(R.string.act_reconnecting), Toast.LENGTH_SHORT).show()
                            app.tunnelManager.retryNow()
                        }
                    },
                    onOpenPlayerDialog = { showPlayerSwitchDialog() },
                    onTogglePhonePlayer = { enable ->
                        if (enable) {
                            startPhonePlayerWithNotificationPermission()
                        } else {
                            turnOffPhonePlayerAndReturnToRemote()
                        }
                    },
                    onActivateAndTransferToPhone = { fromMac ->
                        startPhonePlayerWithNotificationPermission(transferFromMac = fromMac)
                    },
                    onRetrySlimPort = { probeAndUpgradeSlimPort(autoEnableAfterSuccess = true) },
                    onOpenBluetoothPanel = { openSystemBluetoothOrVolumePanel() },
                    onOpenSetupDialog = { showSetupMenuDialog() },
                    onScanQr = { startQrScanWithPermission() },
                    onOpenAdvancedSetup = { showAdvancedSetupDialog() }
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        hasProfile = app.profileStore.load() != null
        app.tunnelManager.addStateListener(stateListener)
        app.tunnelManager.onStart()
        roonController.start()
    }

    override fun onStop() {
        roonController.stop()
        app.tunnelManager.removeStateListener(stateListener)
        super.onStop()
    }

    override fun onDestroy() {
        app.phonePlayerController.setForceSelectPhoneZoneCallback(null)
        app.phonePlayerController.setZoneCallbacks(null, null)
        app.remoteZoneSessionController.setVolumeChangedFromSessionListener(null)
        bgExecutor.shutdownNow()
        roonController.shutdown()
        super.onDestroy()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if ((event.keyCode == KeyEvent.KEYCODE_VOLUME_UP || event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) &&
            hasProfile
        ) {
            val up = event.keyCode == KeyEvent.KEYCODE_VOLUME_UP
            val phoneActive = app.phonePlayerController.status.isEnabled
            val phoneMac = app.phonePlayerController.status.virtualMac
            val phoneSelected = phoneMac.isNotBlank() && roonController.uiState.selectedMac == phoneMac
            if (phoneActive && phoneSelected) {
                if (event.action == KeyEvent.ACTION_DOWN) {
                    val blockedByCap = app.phonePlayerController.clampAndSyncHardwareVolumeKey(up)
                    if (blockedByCap) {
                        roonController.showVolumeHud(
                            volume = roonController.uiState.maxVol,
                            isAtCap = true,
                            isLocalPhone = true
                        )
                        return true
                    }
                }
                return super.dispatchKeyEvent(event)
            }
            if (event.action == KeyEvent.ACTION_DOWN) {
                val now = SystemClock.uptimeMillis()
                if (event.repeatCount == 0 || now - lastVolumeKeyTimeMs >= 140L) {
                    lastVolumeKeyTimeMs = now
                    roonController.adjustVolumeDelta(if (up) 3 else -3, showHud = true)
                }
            }
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    private fun startQrScanWithPermission() {
        val perm = ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
        if (perm == PackageManager.PERMISSION_GRANTED) {
            launchQrScanner()
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun launchQrScanner() {
        val options = ScanOptions().apply {
            setCaptureActivity(QrScanActivity::class.java)
            setDesiredBarcodeFormats(ScanOptions.QR_CODE)
            setPrompt(getString(R.string.act_qr_scan_prompt))
            setBeepEnabled(false)
            setOrientationLocked(true)
        }
        qrScanLauncher.launch(options)
    }

    private fun performQrRegistration(rawQrJson: String) {
        Toast.makeText(this, getString(R.string.act_qr_registering), Toast.LENGTH_SHORT).show()
        bgExecutor.execute {
            try {
                val deviceName = "${Build.MANUFACTURER} ${Build.MODEL}".trim()
                val profile = app.onboardingClient.registerWithQr(rawQrJson, deviceName, applicationContext)
                runOnUiThread {
                    roonController.resetForServerChange()
                    hasProfile = true
                    Toast.makeText(
                        this,
                        getString(R.string.act_qr_registered, profile.sshUser.orEmpty(), profile.grantedMode.wireValue),
                        Toast.LENGTH_LONG
                    ).show()
                }
            } catch (e: Throwable) {
                runOnUiThread {
                    AlertDialog.Builder(this)
                        .setTitle(getString(R.string.act_qr_failed_title))
                        .setMessage(e.message ?: getString(R.string.act_qr_failed_unknown))
                        .setPositiveButton(getString(R.string.act_ok), null)
                        .show()
                }
            }
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private fun startPhonePlayerWithNotificationPermission(transferFromMac: String? = null) {
        requestNotificationPermissionIfNeeded()
        app.remoteZoneSessionController.yieldToLocalOrAuto()
        app.phonePlayerController.enablePhonePlayer(
            transferFromMac = transferFromMac,
            selectOnConnect = true
        )
    }

    private fun turnOffPhonePlayerAndReturnToRemote() {
        val phoneMac = app.phonePlayerController.status.virtualMac
        app.phonePlayerController.disablePhonePlayer(stopLyrionPlayback = true)
        if (phoneMac.isNotBlank()) {
            roonController.onPhonePlayerDisabled(phoneMac)
        }
    }

    private fun probeAndUpgradeSlimPort(autoEnableAfterSuccess: Boolean) {
        val profile = app.profileStore.load() ?: return
        Toast.makeText(this, getString(R.string.act_slim_probe_testing), Toast.LENGTH_SHORT).show()
        bgExecutor.execute {
            val curState = app.tunnelManager.currentState()
            val st = if (curState is TunnelState.ConnectedLan) {
                curState
            } else {
                app.tunnelManager.reconnectAndAwaitReady()
            }
            val reachable = (st is TunnelState.ConnectedLan || st is TunnelState.ConnectedSsh) &&
                app.onboardingClient.probeSlimPortThroughRouter()
            if (reachable && profile.grantedMode == GrantedMode.MODE_9000) {
                app.onboardingClient.updateProfileGrantedMode(GrantedMode.MODE_3483_9000, reconnect = false)
            }
            runOnUiThread {
                if (reachable) {
                    app.phonePlayerController.clearBlockedHintIfCleared()
                    Toast.makeText(this, getString(R.string.act_slim_probe_success), Toast.LENGTH_SHORT).show()
                    if (autoEnableAfterSuccess) {
                        startPhonePlayerWithNotificationPermission()
                    }
                } else {
                    Toast.makeText(
                        this,
                        getString(R.string.act_slim_probe_blocked),
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    private fun showPlayerSwitchDialog() {
        val profile = app.profileStore.load()
        val phoneStatus = app.phonePlayerController.status
        val modeLabel = profile?.grantedMode?.wireValue ?: getString(R.string.act_not_configured)
        val isSlimBlocked = (app.tunnelManager.currentState() as? TunnelState.ConnectedSsh)?.slimPortBlocked == true ||
            phoneStatus.phase == PhonePlayerPhase.BLOCKED_SLIM_PORT ||
            (profile != null && !profile.isManualLanOnly && profile.grantedMode == GrantedMode.MODE_9000)

        if (profile == null) {
            AlertDialog.Builder(this)
                .setTitle(getString(R.string.act_phone_player_title))
                .setMessage(getString(R.string.act_phone_player_no_server))
                .setPositiveButton(getString(R.string.act_ok), null)
                .show()
            return
        }

        if (isSlimBlocked) {
            AlertDialog.Builder(this)
                .setTitle(getString(R.string.act_slim_blocked_title))
                .setMessage(getString(R.string.act_slim_blocked_message, modeLabel))
                .setPositiveButton(getString(R.string.act_retry_port_3483)) { _, _ ->
                    probeAndUpgradeSlimPort(autoEnableAfterSuccess = true)
                }
                .setNegativeButton(getString(R.string.act_close), null)
                .show()
            return
        }

        val statusLine = when (phoneStatus.phase) {
            PhonePlayerPhase.PLAYING -> getString(R.string.act_phone_status_playing)
            PhonePlayerPhase.CONNECTED -> getString(R.string.act_phone_status_connected)
            PhonePlayerPhase.STARTING -> phoneStatus.statusMessage ?: getString(R.string.act_phone_status_starting)
            PhonePlayerPhase.ERROR -> phoneStatus.statusMessage ?: getString(R.string.act_phone_status_error)
            PhonePlayerPhase.BLOCKED_SLIM_PORT -> getString(R.string.act_phone_status_blocked)
            PhonePlayerPhase.OFF -> getString(R.string.act_phone_status_off)
        }
        val msg = getString(
            R.string.act_phone_player_status_details,
            phoneStatus.playerName,
            phoneStatus.virtualMac,
            statusLine
        )

        val builder = AlertDialog.Builder(this)
            .setTitle(getString(R.string.act_phone_player_squeezelite_title))
            .setMessage(msg)
            .setNegativeButton(getString(R.string.act_close), null)

        if (phoneStatus.isEnabled) {
            builder.setPositiveButton(getString(R.string.act_turn_off)) { _, _ ->
                turnOffPhonePlayerAndReturnToRemote()
            }
            if (roonController.uiState.selectedMac != phoneStatus.virtualMac) {
                builder.setNeutralButton(getString(R.string.act_choose_zone)) { _, _ ->
                    roonController.selectZone(phoneStatus.virtualMac)
                }
            } else {
                builder.setNeutralButton(getString(R.string.act_bluetooth_ellipsis)) { _, _ ->
                    openSystemBluetoothOrVolumePanel()
                }
            }
        } else {
            val curMac = roonController.uiState.selectedMac
            val remotePlaying = curMac.isNotBlank() &&
                !curMac.equals(phoneStatus.virtualMac, ignoreCase = true) &&
                roonController.uiState.nowPlaying.mode == "play"
            if (remotePlaying) {
                builder.setPositiveButton(getString(R.string.act_transfer_playback_here)) { _, _ ->
                    startPhonePlayerWithNotificationPermission(transferFromMac = curMac)
                }
                builder.setNeutralButton(getString(R.string.act_start_empty)) { _, _ ->
                    startPhonePlayerWithNotificationPermission(transferFromMac = null)
                }
            } else {
                builder.setPositiveButton(getString(R.string.act_turn_on)) { _, _ ->
                    startPhonePlayerWithNotificationPermission()
                }
            }
        }
        builder.show()
    }

    private fun openSystemBluetoothOrVolumePanel() {
        val opened = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching { startActivity(Intent("android.settings.panel.action.VOLUME")) }.isSuccess
        } else {
            false
        }
        if (!opened) {
            runCatching { startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }.onFailure {
                Toast.makeText(this, getString(R.string.act_bluetooth_panel_not_found), Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun showSetupMenuDialog() {
        val profile = app.profileStore.load()
        val currentSummary = if (profile != null) {
            getString(
                R.string.act_setup_connected_summary,
                profile.sshUser ?: getString(R.string.act_lan_only)
            )
        } else {
            getString(R.string.act_setup_no_server)
        }

        val options = arrayOf(
            getString(R.string.act_setup_reconnect_now),
            getString(R.string.act_setup_scan_qr),
            getString(R.string.act_setup_add_qs_tile),
            getString(R.string.act_setup_advanced)
        )

        AlertDialog.Builder(this)
            .setTitle(getString(R.string.act_setup_title, currentSummary))
            .setItems(options) { _, which ->
                when (which) {
                    0 -> app.tunnelManager.retryNow()
                    1 -> startQrScanWithPermission()
                    2 -> requestAddQuickSettingsTile()
                    3 -> showAdvancedSetupDialog()
                }
            }
            .setNegativeButton(getString(R.string.act_close), null)
            .show()
    }

    private fun requestAddQuickSettingsTile() {
        requestNotificationPermissionIfNeeded()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val sbm = getSystemService(StatusBarManager::class.java)
            if (sbm != null) {
                sbm.requestAddTileService(
                    ComponentName(this, TrmQuickTileService::class.java),
                    getString(R.string.qs_tile_label),
                    Icon.createWithResource(this, R.drawable.ic_stat_trm_r),
                    ContextCompat.getMainExecutor(this)
                ) { resultCode ->
                    val msg = when (resultCode) {
                        StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED ->
                            getString(R.string.act_qs_tile_added)
                        StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED ->
                            getString(R.string.act_qs_tile_already_added)
                        else -> null
                    }
                    if (msg != null) {
                        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                    }
                }
                return
            }
        }
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.act_qs_tile_help_title))
            .setMessage(getString(R.string.act_qs_tile_help_message))
            .setPositiveButton(getString(R.string.act_ok), null)
            .show()
    }

    private fun showAdvancedSetupDialog() {
        val options = arrayOf(
            getString(R.string.act_adv_manual_server),
            getString(R.string.act_adv_paste_qr),
            getString(R.string.act_adv_reset_profile)
        )

        AlertDialog.Builder(this)
            .setTitle(getString(R.string.act_adv_title))
            .setItems(options) { _, which ->
                when (which) {
                    0 -> showManualServerDialog()
                    1 -> showPasteQrDialog()
                    2 -> {
                        AlertDialog.Builder(this)
                            .setTitle(getString(R.string.act_reset_confirm_title))
                            .setMessage(getString(R.string.act_reset_confirm_message))
                            .setPositiveButton(getString(R.string.act_reset)) { _, _ ->
                                app.profileStore.clear()
                                app.tunnelManager.setProfile(null)
                                roonController.resetForServerChange()
                                hasProfile = false
                            }
                            .setNegativeButton(getString(R.string.act_cancel), null)
                            .show()
                    }
                }
            }
            .setNegativeButton(getString(R.string.act_cancel), null)
            .show()
    }

    private fun showPasteQrDialog() {
        val input = EditText(this).apply {
            hint = "{\"v\":1,\"lanHost\":\"...\",...}"
            minLines = 4
            maxLines = 8
        }
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.act_paste_qr_title))
            .setView(input)
            .setPositiveButton(getString(R.string.act_register)) { _, _ ->
                val text = input.text.toString().trim()
                if (text.isNotEmpty()) {
                    performQrRegistration(text)
                }
            }
            .setNegativeButton(getString(R.string.act_cancel), null)
            .show()
    }

    private fun showManualServerDialog() {
        val existing = app.profileStore.load()
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 8)
        }
        val hostEdit = EditText(this).apply {
            hint = getString(R.string.act_manual_host_hint)
            setText(existing?.lanHost.orEmpty())
        }
        val httpPortEdit = EditText(this).apply {
            hint = getString(R.string.act_manual_http_port_hint)
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            setText((existing?.lanHttpPort ?: LocalRouter.HTTP_PORT).toString())
        }
        val slimPortEdit = EditText(this).apply {
            hint = getString(R.string.act_manual_slim_port_hint)
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            setText((existing?.lanSlimPort ?: LocalRouter.SLIM_PORT).toString())
        }
        container.addView(hostEdit)
        container.addView(httpPortEdit)
        container.addView(slimPortEdit)

        AlertDialog.Builder(this)
            .setTitle(getString(R.string.act_manual_server_title))
            .setView(container)
            .setPositiveButton(getString(R.string.act_save)) { _, _ ->
                try {
                    val host = hostEdit.text.toString().trim()
                    val httpPort = httpPortEdit.text.toString().trim().toIntOrNull() ?: 9000
                    val slimPort = slimPortEdit.text.toString().trim().toIntOrNull() ?: 3483
                    app.onboardingClient.configureManualServer(host, httpPort, slimPort)
                    roonController.resetForServerChange()
                    hasProfile = true
                } catch (e: Throwable) {
                    Toast.makeText(
                        this,
                        e.message ?: getString(R.string.act_invalid_server_address),
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
            .setNegativeButton(getString(R.string.act_cancel), null)
            .show()
    }
}
