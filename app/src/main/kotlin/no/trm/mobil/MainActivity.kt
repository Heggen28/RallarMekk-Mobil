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
                "Kameratillatelse kreves for QR-skanning. Du kan også lime inn QR-JSON manuelt.",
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
                            Toast.makeText(this, "Kobler til på nytt…", Toast.LENGTH_SHORT).show()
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
            setPrompt("Skann QR-kode fra RallarMekk Mobilserver i Lyrion")
            setBeepEnabled(false)
            setOrientationLocked(true)
        }
        qrScanLauncher.launch(options)
    }

    private fun performQrRegistration(rawQrJson: String) {
        Toast.makeText(this, "Registrerer på hjemme-LAN…", Toast.LENGTH_SHORT).show()
        bgExecutor.execute {
            try {
                val deviceName = "${Build.MANUFACTURER} ${Build.MODEL}".trim()
                val profile = app.onboardingClient.registerWithQr(rawQrJson, deviceName)
                runOnUiThread {
                    roonController.resetForServerChange()
                    hasProfile = true
                    Toast.makeText(
                        this,
                        "Registrert som ${profile.sshUser} (modus: ${profile.grantedMode.wireValue})",
                        Toast.LENGTH_LONG
                    ).show()
                }
            } catch (e: Throwable) {
                runOnUiThread {
                    AlertDialog.Builder(this)
                        .setTitle("QR-registrering feilet")
                        .setMessage(e.message ?: "Ukjent feil under registrering på hjemme-LAN")
                        .setPositiveButton("OK", null)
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
        Toast.makeText(this, "Tester port 3483…", Toast.LENGTH_SHORT).show()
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
                    Toast.makeText(this, "Port 127.0.0.1:3483 svarte!", Toast.LENGTH_SHORT).show()
                    if (autoEnableAfterSuccess) {
                        startPhonePlayerWithNotificationPermission()
                    }
                } else {
                    Toast.makeText(
                        this,
                        "Port 3483 er fortsatt ikke tilgjengelig eller sperret på serveren.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    private fun showPlayerSwitchDialog() {
        val profile = app.profileStore.load()
        val phoneStatus = app.phonePlayerController.status
        val modeLabel = profile?.grantedMode?.wireValue ?: "ikke konfigurert"
        val isSlimBlocked = (app.tunnelManager.currentState() as? TunnelState.ConnectedSsh)?.slimPortBlocked == true ||
            phoneStatus.phase == PhonePlayerPhase.BLOCKED_SLIM_PORT ||
            (profile != null && !profile.isManualLanOnly && profile.grantedMode == GrantedMode.MODE_9000)

        if (profile == null) {
            AlertDialog.Builder(this)
                .setTitle("Telefonspiller")
                .setMessage("Konfigurer en Lyrion-server først under Oppsett.")
                .setPositiveButton("OK", null)
                .show()
            return
        }

        if (isSlimBlocked) {
            AlertDialog.Builder(this)
                .setTitle("Kun fjernkontroll (:9000)")
                .setMessage(
                    "Lokal spiller (port 3483) er sperret på serveren for denne enheten (gjeldende modus: $modeLabel).\n\n" +
                        "Hvis du oppgraderer enheten til «3483+9000» i Lyrion-innstillingene (RallarMekk Mobilserver), kan du trykke «Prøv port 3483 på nytt» nedenfor."
                )
                .setPositiveButton("Prøv port 3483 på nytt") { _, _ ->
                    probeAndUpgradeSlimPort(autoEnableAfterSuccess = true)
                }
                .setNegativeButton("Lukk", null)
                .show()
            return
        }

        val statusLine = when (phoneStatus.phase) {
            PhonePlayerPhase.PLAYING -> "Spiller lyd nå"
            PhonePlayerPhase.CONNECTED -> "På · Klar i Lyrion (:3483)"
            PhonePlayerPhase.STARTING -> phoneStatus.statusMessage ?: "Kobler til :3483…"
            PhonePlayerPhase.ERROR -> phoneStatus.statusMessage ?: "Feil ved oppstart"
            PhonePlayerPhase.BLOCKED_SLIM_PORT -> "Port 3483 sperret"
            PhonePlayerPhase.OFF -> "Av"
        }
        val msg = "Enhet: ${phoneStatus.playerName}\nMAC: ${phoneStatus.virtualMac}\nStatus: $statusLine"

        val builder = AlertDialog.Builder(this)
            .setTitle("Telefonspiller (Squeezelite)")
            .setMessage(msg)
            .setNegativeButton("Lukk", null)

        if (phoneStatus.isEnabled) {
            builder.setPositiveButton("Slå av") { _, _ ->
                turnOffPhonePlayerAndReturnToRemote()
            }
            if (roonController.uiState.selectedMac != phoneStatus.virtualMac) {
                builder.setNeutralButton("Velg sone") { _, _ ->
                    roonController.selectZone(phoneStatus.virtualMac)
                }
            } else {
                builder.setNeutralButton("Bluetooth…") { _, _ ->
                    openSystemBluetoothOrVolumePanel()
                }
            }
        } else {
            val curMac = roonController.uiState.selectedMac
            val remotePlaying = curMac.isNotBlank() &&
                !curMac.equals(phoneStatus.virtualMac, ignoreCase = true) &&
                roonController.uiState.nowPlaying.mode == "play"
            if (remotePlaying) {
                builder.setPositiveButton("Flytt avspilling hit") { _, _ ->
                    startPhonePlayerWithNotificationPermission(transferFromMac = curMac)
                }
                builder.setNeutralButton("Start tom") { _, _ ->
                    startPhonePlayerWithNotificationPermission(transferFromMac = null)
                }
            } else {
                builder.setPositiveButton("Slå på") { _, _ ->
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
                Toast.makeText(this, "Fant ikke Bluetooth-panelet på telefonen.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun showSetupMenuDialog() {
        val profile = app.profileStore.load()
        val currentSummary = if (profile != null) {
            "Tilkoblet: RallarMekk (${profile.sshUser ?: "kun LAN"})"
        } else {
            "Ingen server konfigurert"
        }

        val options = arrayOf(
            "Koble til på nytt nå",
            "Skann QR-kode",
            "Legg til hurtigflis i nedtrekksmenyen",
            "Avansert…"
        )

        AlertDialog.Builder(this)
            .setTitle("Oppsett\n$currentSummary")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> app.tunnelManager.retryNow()
                    1 -> startQrScanWithPermission()
                    2 -> requestAddQuickSettingsTile()
                    3 -> showAdvancedSetupDialog()
                }
            }
            .setNegativeButton("Lukk", null)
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
                            "RallarMekk-hurtigflisen er lagt til i nedtrekksmenyen."
                        StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED ->
                            "RallarMekk-hurtigflisen ligger allerede i nedtrekksmenyen."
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
            .setTitle("Hurtigflis i nedtrekksmenyen")
            .setMessage(
                "Trekk ned hurtiginnstillinger fra toppen av skjermen, trykk på blyantikonet (Rediger) og dra «RallarMekk» opp blant flisene dine."
            )
            .setPositiveButton("OK", null)
            .show()
    }

    private fun showAdvancedSetupDialog() {
        val options = arrayOf(
            "Manuell Lyrion-server (kun LAN)",
            "Lim inn QR-JSON manuelt",
            "Nullstill serverprofil"
        )

        AlertDialog.Builder(this)
            .setTitle("Avansert oppsett")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> showManualServerDialog()
                    1 -> showPasteQrDialog()
                    2 -> {
                        AlertDialog.Builder(this)
                            .setTitle("Nullstille serverprofil?")
                            .setMessage("Appen mister serveradressen og må skanne QR-koden på nytt neste gang.")
                            .setPositiveButton("Nullstill") { _, _ ->
                                app.profileStore.clear()
                                app.tunnelManager.setProfile(null)
                                roonController.resetForServerChange()
                                hasProfile = false
                            }
                            .setNegativeButton("Avbryt", null)
                            .show()
                    }
                }
            }
            .setNegativeButton("Avbryt", null)
            .show()
    }

    private fun showPasteQrDialog() {
        val input = EditText(this).apply {
            hint = "{\"v\":1,\"lanHost\":\"...\",...}"
            minLines = 4
            maxLines = 8
        }
        AlertDialog.Builder(this)
            .setTitle("Lim inn QR-JSON")
            .setView(input)
            .setPositiveButton("Registrer") { _, _ ->
                val text = input.text.toString().trim()
                if (text.isNotEmpty()) {
                    performQrRegistration(text)
                }
            }
            .setNegativeButton("Avbryt", null)
            .show()
    }

    private fun showManualServerDialog() {
        val existing = app.profileStore.load()
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 8)
        }
        val hostEdit = EditText(this).apply {
            hint = "Lyrion IP / vertsnavn (f.eks. lyrion.lan)"
            setText(existing?.lanHost.orEmpty())
        }
        val httpPortEdit = EditText(this).apply {
            hint = "HTTP-port (standard 9000)"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            setText((existing?.lanHttpPort ?: LocalRouter.HTTP_PORT).toString())
        }
        val slimPortEdit = EditText(this).apply {
            hint = "SlimProto-port (standard 3483)"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            setText((existing?.lanSlimPort ?: LocalRouter.SLIM_PORT).toString())
        }
        container.addView(hostEdit)
        container.addView(httpPortEdit)
        container.addView(slimPortEdit)

        AlertDialog.Builder(this)
            .setTitle("Manuell Lyrion-server")
            .setView(container)
            .setPositiveButton("Lagre") { _, _ ->
                try {
                    val host = hostEdit.text.toString().trim()
                    val httpPort = httpPortEdit.text.toString().trim().toIntOrNull() ?: 9000
                    val slimPort = slimPortEdit.text.toString().trim().toIntOrNull() ?: 3483
                    app.onboardingClient.configureManualServer(host, httpPort, slimPort)
                    roonController.resetForServerChange()
                    hasProfile = true
                } catch (e: Throwable) {
                    Toast.makeText(this, e.message ?: "Ugyldig serveradresse", Toast.LENGTH_LONG).show()
                }
            }
            .setNegativeButton("Avbryt", null)
            .show()
    }
}
