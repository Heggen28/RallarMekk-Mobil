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
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import no.trm.mobil.core.GrantedMode
import no.trm.mobil.core.LocalRouter
import no.trm.mobil.core.TunnelState
import no.trm.mobil.lyrion.PreferredStreamingService
import no.trm.mobil.player.PhonePlayerPhase
import no.trm.mobil.player.TrmQuickTileService
import no.trm.mobil.ui.RallarMekkTheme
import no.trm.mobil.ui.RoonColors
import no.trm.mobil.ui.RoonController
import no.trm.mobil.ui.RoonRootScreen
import no.trm.mobil.ui.TrmIcons
import java.util.concurrent.Executors

private sealed interface MainActivitySheet {
    data object SetupMenu : MainActivitySheet
    data object AdvancedSetup : MainActivitySheet
    data object ConfirmReset : MainActivitySheet
    data object PasteQr : MainActivitySheet
    data object ManualServer : MainActivitySheet
    data object PlayerSwitch : MainActivitySheet
    data object QuickSettingsHelp : MainActivitySheet
    data class ErrorMessage(val title: String, val message: String) : MainActivitySheet
}

class MainActivity : AppCompatActivity() {

    private lateinit var app: TrmMobilApp
    private lateinit var roonController: RoonController

    private val bgExecutor = Executors.newSingleThreadExecutor()
    private var tunnelState by mutableStateOf<TunnelState>(TunnelState.Disconnected)
    private var hasProfile by mutableStateOf(false)
    private var activeSheet by mutableStateOf<MainActivitySheet?>(null)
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
                    onOpenPlayerDialog = { activeSheet = MainActivitySheet.PlayerSwitch },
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
                    onOpenSetupDialog = { activeSheet = MainActivitySheet.SetupMenu },
                    onScanQr = { startQrScanWithPermission() },
                    onOpenAdvancedSetup = { activeSheet = MainActivitySheet.AdvancedSetup }
                )

                val currentSheet = activeSheet
                if (currentSheet != null) {
                    MainActivityModalSheet(
                        sheet = currentSheet,
                        onDismiss = { activeSheet = null }
                    )
                }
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
                    activeSheet = MainActivitySheet.ErrorMessage(
                        title = getString(R.string.act_qr_failed_title),
                        message = e.message ?: getString(R.string.act_qr_failed_unknown)
                    )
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
        activeSheet = MainActivitySheet.QuickSettingsHelp
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun MainActivityModalSheet(
        sheet: MainActivitySheet,
        onDismiss: () -> Unit
    ) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = sheetState,
            containerColor = RoonColors.Surface,
            contentColor = RoonColors.TextPrimary,
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp)
            ) {
                when (sheet) {
                    MainActivitySheet.SetupMenu -> SetupMenuSheetContent(onDismiss = onDismiss)
                    MainActivitySheet.AdvancedSetup -> AdvancedSetupSheetContent(onDismiss = onDismiss)
                    MainActivitySheet.ConfirmReset -> ConfirmResetSheetContent(onDismiss = onDismiss)
                    MainActivitySheet.PasteQr -> PasteQrSheetContent(onDismiss = onDismiss)
                    MainActivitySheet.ManualServer -> ManualServerSheetContent(onDismiss = onDismiss)
                    MainActivitySheet.PlayerSwitch -> PlayerSwitchSheetContent(onDismiss = onDismiss)
                    MainActivitySheet.QuickSettingsHelp -> SimpleMessageSheetContent(
                        title = stringResource(R.string.act_qs_tile_help_title),
                        message = stringResource(R.string.act_qs_tile_help_message),
                        onDismiss = onDismiss
                    )
                    is MainActivitySheet.ErrorMessage -> SimpleMessageSheetContent(
                        title = sheet.title,
                        message = sheet.message,
                        onDismiss = onDismiss
                    )
                }
            }
        }
    }

    @Composable
    private fun SetupMenuSheetContent(onDismiss: () -> Unit) {
        val profile = app.profileStore.load()
        val currentSummary = if (profile != null) {
            stringResource(
                R.string.act_setup_connected_summary,
                profile.sshUser ?: stringResource(R.string.act_lan_only)
            )
        } else {
            stringResource(R.string.act_setup_no_server)
        }
        val selectedService = roonController.uiState.preferredStreamingService

        SheetHeader(
            title = stringResource(R.string.b9_shell_settings_title),
            subtitle = currentSummary
        )
        Spacer(Modifier.height(16.dp))

        // Preferred Streaming Service selector
        Text(
            text = stringResource(R.string.b9_shell_preferred_streaming_title),
            color = RoonColors.TextPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.b9_shell_preferred_streaming_sub),
            color = RoonColors.TextSecondary,
            fontSize = 12.sp
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            for (service in PreferredStreamingService.entries) {
                val isSelected = service == selectedService
                val accent = when (service) {
                    PreferredStreamingService.TIDAL -> RoonColors.TidalCyan
                    PreferredStreamingService.SPOTIFY -> RoonColors.SpotifyGreen
                    PreferredStreamingService.YOUTUBE_MUSIC -> RoonColors.YouTubeRed
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (isSelected) RoonColors.SurfaceElevated else RoonColors.Background
                        )
                        .border(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) RoonColors.RoonGold else RoonColors.Hairline,
                            shape = RoundedCornerShape(10.dp)
                        )
                        .clickable { roonController.setPreferredStreamingService(service) }
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(accent)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = service.displayName,
                            color = if (isSelected) RoonColors.TextPrimary else RoonColors.TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        HorizontalDivider(color = RoonColors.Hairline, thickness = 1.dp)
        Spacer(Modifier.height(14.dp))

        Text(
            text = stringResource(R.string.b9_shell_server_section),
            color = RoonColors.TextSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(8.dp))

        SheetActionRow(
            icon = TrmIcons.Public,
            label = stringResource(R.string.act_setup_reconnect_now),
            onClick = {
                onDismiss()
                app.tunnelManager.retryNow()
            }
        )
        SheetActionRow(
            icon = TrmIcons.QrCodeScanner,
            label = stringResource(R.string.act_setup_scan_qr),
            onClick = {
                onDismiss()
                startQrScanWithPermission()
            }
        )
        SheetActionRow(
            icon = TrmIcons.Smartphone,
            label = stringResource(R.string.act_setup_add_qs_tile),
            onClick = {
                onDismiss()
                requestAddQuickSettingsTile()
            }
        )
        SheetActionRow(
            icon = TrmIcons.Tune,
            label = stringResource(R.string.act_setup_advanced),
            onClick = { activeSheet = MainActivitySheet.AdvancedSetup }
        )

        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, RoonColors.Hairline),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = RoonColors.TextSecondary)
        ) {
            Text(stringResource(R.string.act_close))
        }
    }

    @Composable
    private fun AdvancedSetupSheetContent(onDismiss: () -> Unit) {
        SheetHeader(title = stringResource(R.string.act_adv_title))
        Spacer(Modifier.height(14.dp))

        SheetActionRow(
            icon = TrmIcons.Edit,
            label = stringResource(R.string.act_adv_manual_server),
            onClick = { activeSheet = MainActivitySheet.ManualServer }
        )
        SheetActionRow(
            icon = TrmIcons.Notes,
            label = stringResource(R.string.act_adv_paste_qr),
            onClick = { activeSheet = MainActivitySheet.PasteQr }
        )
        SheetActionRow(
            icon = TrmIcons.DeleteOutline,
            label = stringResource(R.string.act_adv_reset_profile),
            tint = RoonColors.ErrorRed,
            onClick = { activeSheet = MainActivitySheet.ConfirmReset }
        )

        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, RoonColors.Hairline),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = RoonColors.TextSecondary)
        ) {
            Text(stringResource(R.string.act_cancel))
        }
    }

    @Composable
    private fun ConfirmResetSheetContent(onDismiss: () -> Unit) {
        SheetHeader(title = stringResource(R.string.act_reset_confirm_title))
        Spacer(Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.act_reset_confirm_message),
            color = RoonColors.TextSecondary,
            fontSize = 14.sp,
            lineHeight = 20.sp
        )
        Spacer(Modifier.height(20.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, RoonColors.Hairline),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = RoonColors.TextSecondary)
            ) {
                Text(stringResource(R.string.act_cancel))
            }
            Button(
                onClick = {
                    onDismiss()
                    app.profileStore.clear()
                    app.tunnelManager.setProfile(null)
                    roonController.resetForServerChange()
                    hasProfile = false
                },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = RoonColors.ErrorRed,
                    contentColor = Color(0xFF111215)
                )
            ) {
                Text(stringResource(R.string.act_reset), fontWeight = FontWeight.SemiBold)
            }
        }
    }

    @Composable
    private fun PasteQrSheetContent(onDismiss: () -> Unit) {
        var qrText by remember { mutableStateOf("") }

        SheetHeader(title = stringResource(R.string.act_paste_qr_title))
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = qrText,
            onValueChange = { qrText = it },
            modifier = Modifier.fillMaxWidth(),
            minLines = 4,
            maxLines = 8,
            placeholder = {
                Text(
                    text = stringResource(R.string.b9_shell_paste_qr_placeholder),
                    color = RoonColors.TextMuted,
                    fontSize = 13.sp
                )
            },
            colors = roonTextFieldColors()
        )
        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, RoonColors.Hairline),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = RoonColors.TextSecondary)
            ) {
                Text(stringResource(R.string.act_cancel))
            }
            Button(
                onClick = {
                    val trimmed = qrText.trim()
                    onDismiss()
                    if (trimmed.isNotEmpty()) {
                        performQrRegistration(trimmed)
                    }
                },
                enabled = qrText.isNotBlank(),
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = RoonColors.Accent,
                    contentColor = Color(0xFF111215)
                )
            ) {
                Text(stringResource(R.string.act_register), fontWeight = FontWeight.SemiBold)
            }
        }
    }

    @Composable
    private fun ManualServerSheetContent(onDismiss: () -> Unit) {
        val existing = remember { app.profileStore.load() }
        var host by remember { mutableStateOf(existing?.lanHost.orEmpty()) }
        var httpPort by remember { mutableStateOf((existing?.lanHttpPort ?: LocalRouter.HTTP_PORT).toString()) }
        var slimPort by remember { mutableStateOf((existing?.lanSlimPort ?: LocalRouter.SLIM_PORT).toString()) }

        SheetHeader(title = stringResource(R.string.act_manual_server_title))
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = host,
            onValueChange = { host = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text(stringResource(R.string.act_manual_host_hint)) },
            colors = roonTextFieldColors()
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = httpPort,
                onValueChange = { httpPort = it.filter { ch -> ch.isDigit() } },
                modifier = Modifier.weight(1f),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                label = { Text(stringResource(R.string.act_manual_http_port_hint)) },
                colors = roonTextFieldColors()
            )
            OutlinedTextField(
                value = slimPort,
                onValueChange = { slimPort = it.filter { ch -> ch.isDigit() } },
                modifier = Modifier.weight(1f),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                label = { Text(stringResource(R.string.act_manual_slim_port_hint)) },
                colors = roonTextFieldColors()
            )
        }
        Spacer(Modifier.height(18.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, RoonColors.Hairline),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = RoonColors.TextSecondary)
            ) {
                Text(stringResource(R.string.act_cancel))
            }
            Button(
                onClick = {
                    try {
                        val trimmedHost = host.trim()
                        val hPort = httpPort.trim().toIntOrNull() ?: 9000
                        val sPort = slimPort.trim().toIntOrNull() ?: 3483
                        app.onboardingClient.configureManualServer(trimmedHost, hPort, sPort)
                        roonController.resetForServerChange()
                        hasProfile = true
                        onDismiss()
                    } catch (e: Throwable) {
                        Toast.makeText(
                            this@MainActivity,
                            e.message ?: getString(R.string.act_invalid_server_address),
                            Toast.LENGTH_LONG
                        ).show()
                    }
                },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = RoonColors.Accent,
                    contentColor = Color(0xFF111215)
                )
            ) {
                Text(stringResource(R.string.act_save), fontWeight = FontWeight.SemiBold)
            }
        }
    }

    @Composable
    private fun PlayerSwitchSheetContent(onDismiss: () -> Unit) {
        val profile = app.profileStore.load()
        val phoneStatus = app.phonePlayerController.status
        val modeLabel = profile?.grantedMode?.wireValue ?: stringResource(R.string.act_not_configured)
        val isSlimBlocked = (app.tunnelManager.currentState() as? TunnelState.ConnectedSsh)?.slimPortBlocked == true ||
            phoneStatus.phase == PhonePlayerPhase.BLOCKED_SLIM_PORT ||
            (profile != null && !profile.isManualLanOnly && profile.grantedMode == GrantedMode.MODE_9000)

        if (profile == null) {
            SimpleMessageSheetContent(
                title = stringResource(R.string.act_phone_player_title),
                message = stringResource(R.string.act_phone_player_no_server),
                onDismiss = onDismiss
            )
            return
        }

        if (isSlimBlocked) {
            SheetHeader(title = stringResource(R.string.act_slim_blocked_title))
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.act_slim_blocked_message, modeLabel),
                color = RoonColors.TextSecondary,
                fontSize = 14.sp,
                lineHeight = 20.sp
            )
            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, RoonColors.Hairline),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = RoonColors.TextSecondary)
                ) {
                    Text(stringResource(R.string.act_close))
                }
                Button(
                    onClick = {
                        onDismiss()
                        probeAndUpgradeSlimPort(autoEnableAfterSuccess = true)
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RoonColors.Accent,
                        contentColor = Color(0xFF111215)
                    )
                ) {
                    Text(stringResource(R.string.act_retry_port_3483), fontWeight = FontWeight.SemiBold)
                }
            }
            return
        }

        val statusLine = when (phoneStatus.phase) {
            PhonePlayerPhase.PLAYING -> stringResource(R.string.act_phone_status_playing)
            PhonePlayerPhase.CONNECTED -> stringResource(R.string.act_phone_status_connected)
            PhonePlayerPhase.STARTING -> phoneStatus.statusMessage ?: stringResource(R.string.act_phone_status_starting)
            PhonePlayerPhase.ERROR -> phoneStatus.statusMessage ?: stringResource(R.string.act_phone_status_error)
            PhonePlayerPhase.BLOCKED_SLIM_PORT -> stringResource(R.string.act_phone_status_blocked)
            PhonePlayerPhase.OFF -> stringResource(R.string.act_phone_status_off)
        }

        SheetHeader(title = stringResource(R.string.b9_shell_phone_player_sheet_title))
        Spacer(Modifier.height(12.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(RoonColors.Background)
                .border(1.dp, RoonColors.Hairline, RoundedCornerShape(12.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            KeyValueLine(
                label = stringResource(R.string.b9_shell_phone_player_device),
                value = phoneStatus.playerName
            )
            KeyValueLine(
                label = stringResource(R.string.b9_shell_phone_player_mac),
                value = phoneStatus.virtualMac
            )
            KeyValueLine(
                label = stringResource(R.string.b9_shell_phone_player_status),
                value = statusLine,
                valueColor = when (phoneStatus.phase) {
                    PhonePlayerPhase.PLAYING -> RoonColors.SignalViolet
                    PhonePlayerPhase.CONNECTED -> RoonColors.LosslessGreen
                    PhonePlayerPhase.STARTING -> RoonColors.WarningAmber
                    PhonePlayerPhase.ERROR, PhonePlayerPhase.BLOCKED_SLIM_PORT -> RoonColors.ErrorRed
                    PhonePlayerPhase.OFF -> RoonColors.TextSecondary
                }
            )
        }

        Spacer(Modifier.height(16.dp))

        if (phoneStatus.isEnabled) {
            Button(
                onClick = {
                    onDismiss()
                    turnOffPhonePlayerAndReturnToRemote()
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = RoonColors.ErrorRed.copy(alpha = 0.9f),
                    contentColor = Color(0xFF111215)
                )
            ) {
                Text(stringResource(R.string.act_turn_off), fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(8.dp))
            if (roonController.uiState.selectedMac != phoneStatus.virtualMac) {
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        roonController.selectZone(phoneStatus.virtualMac)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, RoonColors.Hairline),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = RoonColors.TextPrimary)
                ) {
                    Text(stringResource(R.string.act_choose_zone))
                }
            } else {
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        openSystemBluetoothOrVolumePanel()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, RoonColors.Hairline),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = RoonColors.TextPrimary)
                ) {
                    Text(stringResource(R.string.act_bluetooth_ellipsis))
                }
            }
        } else {
            val curMac = roonController.uiState.selectedMac
            val remotePlaying = curMac.isNotBlank() &&
                !curMac.equals(phoneStatus.virtualMac, ignoreCase = true) &&
                roonController.uiState.nowPlaying.mode == "play"
            if (remotePlaying) {
                Button(
                    onClick = {
                        onDismiss()
                        startPhonePlayerWithNotificationPermission(transferFromMac = curMac)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RoonColors.RoonGold,
                        contentColor = Color(0xFF111215)
                    )
                ) {
                    Text(stringResource(R.string.act_transfer_playback_here), fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        startPhonePlayerWithNotificationPermission(transferFromMac = null)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, RoonColors.Hairline),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = RoonColors.TextPrimary)
                ) {
                    Text(stringResource(R.string.act_start_empty))
                }
            } else {
                Button(
                    onClick = {
                        onDismiss()
                        startPhonePlayerWithNotificationPermission()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RoonColors.Accent,
                        contentColor = Color(0xFF111215)
                    )
                ) {
                    Text(stringResource(R.string.act_turn_on), fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, RoonColors.Hairline),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = RoonColors.TextSecondary)
        ) {
            Text(stringResource(R.string.act_close))
        }
    }

    @Composable
    private fun SimpleMessageSheetContent(
        title: String,
        message: String,
        onDismiss: () -> Unit
    ) {
        SheetHeader(title = title)
        Spacer(Modifier.height(10.dp))
        Text(
            text = message,
            color = RoonColors.TextSecondary,
            fontSize = 14.sp,
            lineHeight = 20.sp
        )
        Spacer(Modifier.height(18.dp))
        Button(
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = RoonColors.Accent,
                contentColor = Color(0xFF111215)
            )
        ) {
            Text(stringResource(R.string.act_ok), fontWeight = FontWeight.SemiBold)
        }
    }

    @Composable
    private fun SheetHeader(
        title: String,
        subtitle: String? = null
    ) {
        Text(
            text = title,
            fontFamily = FontFamily.Serif,
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
            color = RoonColors.TextPrimary
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                color = RoonColors.TextSecondary,
                fontSize = 13.sp
            )
        }
    }

    @Composable
    private fun SheetActionRow(
        icon: ImageVector,
        label: String,
        tint: Color = RoonColors.TextPrimary,
        onClick: () -> Unit
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 8.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(14.dp))
            Text(
                text = label,
                color = tint,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = TrmIcons.ChevronRight,
                contentDescription = null,
                tint = RoonColors.TextMuted,
                modifier = Modifier.size(18.dp)
            )
        }
    }

    @Composable
    private fun KeyValueLine(
        label: String,
        value: String,
        valueColor: Color = RoonColors.TextPrimary
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = RoonColors.TextSecondary,
                fontSize = 12.sp
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = value,
                color = valueColor,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }

    @Composable
    private fun roonTextFieldColors() = OutlinedTextFieldDefaults.colors(
        focusedTextColor = RoonColors.TextPrimary,
        unfocusedTextColor = RoonColors.TextPrimary,
        focusedBorderColor = RoonColors.RoonGold,
        unfocusedBorderColor = RoonColors.Hairline,
        focusedLabelColor = RoonColors.RoonGold,
        unfocusedLabelColor = RoonColors.TextSecondary,
        cursorColor = RoonColors.RoonGold,
        focusedContainerColor = RoonColors.Background,
        unfocusedContainerColor = RoonColors.Background
    )
}
