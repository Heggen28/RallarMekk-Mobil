package no.trm.mobil.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import no.trm.mobil.R
import no.trm.mobil.core.TunnelState
import no.trm.mobil.lyrion.BoardTile
import no.trm.mobil.lyrion.LyrionFormatters
import no.trm.mobil.lyrion.NowPlayingState
import no.trm.mobil.player.PhonePlayerPhase
import no.trm.mobil.player.PhonePlayerStatus

@Composable
fun RoonRootScreen(
    controller: RoonController,
    tunnelState: TunnelState,
    hasProfile: Boolean,
    phonePlayerStatus: PhonePlayerStatus,
    onRetryConnection: () -> Unit,
    onOpenPlayerDialog: () -> Unit,
    onTogglePhonePlayer: (Boolean) -> Unit,
    onActivateAndTransferToPhone: (String) -> Unit,
    onRetrySlimPort: () -> Unit,
    onOpenBluetoothPanel: () -> Unit,
    onOpenSetupDialog: () -> Unit,
    onScanQr: () -> Unit,
    onOpenAdvancedSetup: () -> Unit
) {
    val ui = controller.uiState
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(ui.toastMessage) {
        val msg = ui.toastMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            controller.consumeToast()
        }
    }

    if (!hasProfile) {
        RoonWelcomeScreen(
            onScanQr = onScanQr,
            onOpenAdvancedSetup = onOpenAdvancedSetup
        )
        return
    }

    val tabs = remember(ui.hasStorytel) { RoonTab.visible(ui.hasStorytel) }
    val currentTabs by rememberUpdatedState(tabs)
    val pagerState = rememberPagerState(initialPage = tabs.indexOf(ui.activeTab).coerceAtLeast(0)) { tabs.size }
    val pagerScope = rememberCoroutineScope()

    LaunchedEffect(ui.activeTab, tabs) {
        val target = tabs.indexOf(ui.activeTab).coerceAtLeast(0)
        if (pagerState.settledPage != target && pagerState.targetPage != target) {
            pagerState.animateScrollToPage(target)
        }
    }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage to pagerState.isScrollInProgress }
            .collect { (settled, scrolling) ->
                if (!scrolling) {
                    val tab = currentTabs.getOrNull(settled)
                    if (tab != null && tab != controller.uiState.activeTab) {
                        controller.selectTab(tab)
                    }
                }
            }
    }

    val hasTabSubBack = when (ui.activeTab) {
        RoonTab.MUSIKK_TIDAL -> controller.hasMusicBack()
        RoonTab.NRK -> controller.hasNrkBack()
        RoonTab.STORYTEL -> controller.hasStorytelBack()
        RoonTab.PODKASTER -> controller.hasPocketBack()
        RoonTab.OVERSIKT -> false
    }
    val shouldInterceptBack = !ui.showNowPlaying &&
        !ui.showZoneSheet &&
        (hasTabSubBack || ui.activeTab != RoonTab.OVERSIKT)
    if (shouldInterceptBack) {
        BackHandler {
            val handledSub = when (ui.activeTab) {
                RoonTab.MUSIKK_TIDAL -> controller.navigateMusicBack()
                RoonTab.NRK -> controller.navigateNrkBack()
                RoonTab.STORYTEL -> controller.navigateStorytelBack()
                RoonTab.PODKASTER -> controller.navigatePocketBack()
                RoonTab.OVERSIKT -> false
            }
            if (!handledSub && ui.activeTab != RoonTab.OVERSIKT) {
                controller.selectTab(RoonTab.OVERSIKT)
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = RoonColors.Background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(RoonColors.Background)
                        .statusBarsPadding()
                ) {
                    RoonHeaderBar(
                        tunnelState = tunnelState,
                        phonePlayerStatus = phonePlayerStatus,
                        onBrandClick = onRetryConnection,
                        onPlayerClick = onOpenPlayerDialog,
                        onSetupClick = onOpenSetupDialog
                    )
                    TunnelAlertBanner(tunnelState = tunnelState, onRetry = onRetryConnection)
                    RoonTabStrip(
                        tabs = tabs,
                        activeTab = tabs.getOrNull(pagerState.targetPage) ?: ui.activeTab,
                        onSelectTab = { tab ->
                            controller.selectTab(tab)
                            pagerScope.launch {
                                pagerState.animateScrollToPage(tabs.indexOf(tab).coerceAtLeast(0))
                            }
                        }
                    )
                    HorizontalDivider(color = RoonColors.Hairline, thickness = 1.dp)
                }
            },
            bottomBar = {
                RoonTransportFooter(
                    ui = ui,
                    tunnelState = tunnelState,
                    phonePlayerStatus = phonePlayerStatus,
                    onOpenNowPlaying = { controller.setNowPlayingOpen(true) },
                    onTogglePlayPause = { controller.togglePlayPause() },
                    onNextTrack = { controller.skipTrack(1) },
                    onSeekForward30 = { controller.seekTo(ui.nowPlaying.posSec + 30) },
                    onOpenSignalPath = { controller.setSignalPathOpen(true) },
                    onOpenZoneSheet = { controller.setZoneSheetOpen(true) }
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(RoonColors.Background)
            ) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    when (tabs.getOrElse(page) { RoonTab.OVERSIKT }) {
                        RoonTab.OVERSIKT -> RoonOverviewTab(ui = ui, controller = controller)
                        RoonTab.MUSIKK_TIDAL -> RoonMusicTab(ui = ui, controller = controller)
                        RoonTab.NRK -> RoonNrkTab(ui = ui, controller = controller)
                        RoonTab.STORYTEL -> RoonStorytelTab(ui = ui, controller = controller)
                        RoonTab.PODKASTER -> RoonPocketTab(ui = ui, controller = controller)
                    }
                }
            }
        }

        if (ui.showNowPlaying) {
            RoonNowPlayingScreen(
                ui = ui,
                tunnelState = tunnelState,
                phonePlayerStatus = phonePlayerStatus,
                controller = controller
            )
        }

        if (ui.showSignalPathSheet) {
            RoonSignalPathSheet(
                nodes = controller.buildSignalPath(tunnelState),
                onDismiss = { controller.setSignalPathOpen(false) }
            )
        }

        if (ui.showZoneSheet) {
            RoonZoneVolumeSheet(
                ui = ui,
                tunnelState = tunnelState,
                controller = controller,
                phonePlayerStatus = phonePlayerStatus,
                onTogglePhonePlayer = onTogglePhonePlayer,
                onActivateAndTransferToPhone = onActivateAndTransferToPhone,
                onRetrySlimPort = onRetrySlimPort,
                onOpenBluetoothPanel = onOpenBluetoothPanel,
                onOpenPhonePlayerInfo = {
                    controller.setZoneSheetOpen(false)
                    onOpenPlayerDialog()
                }
            )
        }

        if (ui.showChaptersSheet) {
            RoonChaptersSheet(
                ui = ui,
                controller = controller
            )
        }

        if (ui.showQueueSheet) {
            RoonQueueSheet(
                ui = ui,
                controller = controller
            )
        }

        if (ui.showTrackInfoSheet) {
            RoonTrackInfoSheet(
                ui = ui,
                controller = controller
            )
        }

        val managingKey = ui.managingTileKey
        val managingTile = if (managingKey != null) {
            ui.tiles.firstOrNull { it.stableKey() == managingKey }
        } else null
        if (managingTile != null) {
            val idx = ui.tiles.indexOf(managingTile)
            RoonTileManageSheet(
                tile = managingTile,
                index = idx,
                total = ui.tiles.size,
                onMove = { mode -> controller.moveTile(managingTile.stableKey(), mode) },
                onArchive = { controller.archiveTile(managingTile.stableKey()) },
                onDismiss = { controller.closeTileManager() }
            )
        }

        if (ui.showArchivedTilesSheet) {
            RoonArchivedTilesSheet(
                archivedTiles = ui.archivedTiles,
                onRestore = { controller.restoreArchivedTile(it.stableKey()) },
                onRestoreAll = { controller.restoreAllArchivedTiles() },
                onDismiss = { controller.setArchivedTilesSheetOpen(false) }
            )
        }

        RoonVolumeHudOverlay(
            hud = if (ui.showZoneSheet) null else ui.volumeHud,
            onAdjust = { delta -> controller.adjustVolumeDelta(delta, showHud = true) },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        )
    }
}

@Composable
private fun RoonVolumeHudOverlay(
    hud: VolumeHudState?,
    onAdjust: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = hud != null,
        enter = fadeIn() + slideInVertically(initialOffsetY = { -it / 2 }),
        exit = fadeOut() + slideOutVertically(targetOffsetY = { -it / 2 }),
        modifier = modifier
    ) {
        if (hud != null) {
            val safeMax = hud.maxVol.coerceIn(10, 100)
            val targetFrac = (hud.volume.toFloat() / safeMax.toFloat()).coerceIn(0f, 1f)
            val animatedFrac by animateFloatAsState(targetValue = targetFrac, label = "roonVolumeHud")
            val accentColor = if (hud.isAtCap) RoonColors.WarningAmber else RoonColors.Accent

            Surface(
                color = RoonColors.SurfaceElevated.copy(alpha = 0.97f),
                shape = RoundedCornerShape(12.dp),
                shadowElevation = 10.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = 1.dp,
                        color = if (hud.isAtCap) RoonColors.WarningAmber.copy(alpha = 0.7f) else RoonColors.Accent.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(12.dp)
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (hud.isLocalPhone) TrmIcons.Smartphone else TrmIcons.Speaker,
                        contentDescription = null,
                        tint = if (hud.isAtCap) RoonColors.WarningAmber else RoonColors.TunnelCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = hud.zoneName,
                                color = RoonColors.TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (hud.isAtCap && hud.maxVol < 100) {
                                    stringResource(R.string.main_volume_capped, hud.volume, hud.maxVol)
                                } else {
                                    stringResource(R.string.main_volume_percent, hud.volume)
                                },
                                color = accentColor,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { animatedFrac },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = accentColor,
                            trackColor = RoonColors.Hairline
                        )
                    }
                    if (!hud.isLocalPhone) {
                        Spacer(Modifier.width(6.dp))
                        IconButton(
                            onClick = { onAdjust(-3) },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                imageVector = TrmIcons.Remove,
                                contentDescription = stringResource(R.string.main_cd_volume_down),
                                tint = RoonColors.TextPrimary,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        IconButton(
                            onClick = { onAdjust(3) },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = stringResource(R.string.main_cd_volume_up),
                                tint = RoonColors.TextPrimary,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoonBrandMark(
    size: Dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(RoonColors.BrandMarkRed),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_stat_trm_r),
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(size * 0.82f)
        )
    }
}

@Composable
private fun RoonWelcomeScreen(
    onScanQr: () -> Unit,
    onOpenAdvancedSetup: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RoonColors.Background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        RoonBrandMark(size = 68.dp)
        Spacer(Modifier.height(16.dp))
        Text(
            text = "RallarMekk",
            fontFamily = FontFamily.Serif,
            fontSize = 30.sp,
            fontWeight = FontWeight.SemiBold,
            color = RoonColors.TextPrimary
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.main_welcome_description),
            color = RoonColors.TextSecondary,
            fontSize = 14.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(28.dp))
        Button(
            onClick = onScanQr,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = RoonColors.Accent,
                contentColor = Color(0xFF111215)
            )
        ) {
            Icon(TrmIcons.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.main_welcome_scan_qr), fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = onOpenAdvancedSetup,
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp),
            shape = RoundedCornerShape(8.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, RoonColors.Hairline),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = RoonColors.TextSecondary)
        ) {
            Text(stringResource(R.string.main_welcome_advanced_setup))
        }
    }
}

@Composable
private fun RoonHeaderBar(
    tunnelState: TunnelState,
    phonePlayerStatus: PhonePlayerStatus,
    onBrandClick: () -> Unit,
    onPlayerClick: () -> Unit,
    onSetupClick: () -> Unit
) {
    val dotColor = when (tunnelState) {
        is TunnelState.ConnectedLan, is TunnelState.ConnectedSsh -> RoonColors.LosslessGreen
        TunnelState.ProbingLan, is TunnelState.ConnectingSsh, is TunnelState.BackingOff -> RoonColors.WarningAmber
        else -> RoonColors.ErrorRed
    }
    val brandText = when (tunnelState) {
        is TunnelState.ConnectedSsh -> if (tunnelState.slimPortBlocked) "RallarMekk (:9000)" else "RallarMekk"
        is TunnelState.ConnectedLan -> "RallarMekk"
        TunnelState.ProbingLan, is TunnelState.ConnectingSsh -> stringResource(R.string.main_status_connecting)
        is TunnelState.BackingOff -> stringResource(R.string.main_status_connecting_backoff, tunnelState.delaySeconds)
        TunnelState.Disconnected -> stringResource(R.string.main_status_disconnected)
        is TunnelState.AuthFailed -> stringResource(R.string.main_status_auth_failed)
        is TunnelState.HostKeyMismatch -> stringResource(R.string.main_status_host_key_mismatch)
        is TunnelState.PortConflict -> stringResource(R.string.main_status_port_conflict)
        is TunnelState.Error -> stringResource(R.string.main_status_error)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(6.dp))
                .clickable(onClick = onBrandClick)
                .padding(vertical = 4.dp, horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RoonBrandMark(size = 26.dp)
            Spacer(Modifier.width(9.dp))
            Text(
                text = brandText,
                fontFamily = FontFamily.Serif,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                color = RoonColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
        }

        val phoneTint = when (phonePlayerStatus.phase) {
            PhonePlayerPhase.PLAYING -> RoonColors.SignalViolet
            PhonePlayerPhase.CONNECTED -> RoonColors.LosslessGreen
            PhonePlayerPhase.STARTING -> RoonColors.WarningAmber
            PhonePlayerPhase.BLOCKED_SLIM_PORT, PhonePlayerPhase.ERROR -> RoonColors.ErrorRed
            PhonePlayerPhase.OFF -> RoonColors.TextSecondary
        }
        IconButton(onClick = onPlayerClick) {
            Icon(
                imageVector = TrmIcons.Smartphone,
                contentDescription = stringResource(R.string.main_cd_phone_player),
                tint = phoneTint,
                modifier = Modifier.size(20.dp)
            )
        }
        IconButton(onClick = onSetupClick) {
            Icon(
                imageVector = Icons.Default.Settings,
                contentDescription = stringResource(R.string.main_cd_setup),
                tint = RoonColors.TextSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun TunnelAlertBanner(
    tunnelState: TunnelState,
    onRetry: () -> Unit
) {
    val msg = when (tunnelState) {
        is TunnelState.ConnectedSsh -> if (tunnelState.slimPortBlocked) {
            stringResource(R.string.main_banner_slim_port_blocked)
        } else null
        is TunnelState.BackingOff -> stringResource(R.string.main_banner_backing_off, tunnelState.delaySeconds, tunnelState.reason)
        is TunnelState.AuthFailed -> stringResource(R.string.main_banner_auth_failed, tunnelState.message)
        is TunnelState.HostKeyMismatch -> tunnelState.message
        is TunnelState.PortConflict -> tunnelState.message
        is TunnelState.Error -> tunnelState.message
        else -> null
    } ?: return

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF451A1A))
            .clickable(onClick = onRetry)
            .padding(horizontal = 16.dp, vertical = 7.dp)
    ) {
        Text(
            text = msg,
            color = Color(0xFFFECACA),
            fontSize = 12.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun RoonTabStrip(
    tabs: List<RoonTab>,
    activeTab: RoonTab,
    onSelectTab: (RoonTab) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        for (tab in tabs) {
            val selected = tab == activeTab
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (selected) RoonColors.SurfaceElevated else Color.Transparent)
                    .border(
                        width = if (selected) 1.dp else 0.dp,
                        color = if (selected) RoonColors.Hairline else Color.Transparent,
                        shape = RoundedCornerShape(6.dp)
                    )
                    .clickable { onSelectTab(tab) }
                    .padding(horizontal = 9.dp, vertical = 7.dp)
            ) {
                Text(
                    text = stringResource(tab.labelRes),
                    color = if (selected) RoonColors.TextPrimary else RoonColors.TextSecondary,
                    fontSize = 13.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun RoonOverviewTab(
    ui: RoonUiState,
    controller: RoonController
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            val hasArchived = ui.archivedTiles.isNotEmpty()
            SectionHeading(
                title = stringResource(R.string.main_section_quick_picks),
                subtitle = if (hasArchived) "" else (ui.selectedPlayer?.name ?: stringResource(R.string.main_select_zone_below)),
                actionLabel = if (hasArchived) stringResource(R.string.main_archived_count, ui.archivedTiles.size) else null,
                onAction = if (hasArchived) { { controller.setArchivedTilesSheetOpen(true) } } else null
            )
            Spacer(Modifier.height(10.dp))
            if (ui.tiles.isEmpty()) {
                Text(
                    text = if (hasArchived) {
                        stringResource(R.string.main_all_tiles_archived)
                    } else {
                        stringResource(R.string.main_loading_tile_board)
                    },
                    color = RoonColors.TextMuted,
                    fontSize = 13.sp
                )
            } else {
                val rows = ui.tiles.chunked(2)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (pair in rows) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            for (tile in pair) {
                                RoonBoardTileCard(
                                    tile = tile,
                                    modifier = Modifier.weight(1f),
                                    onClick = { controller.playTile(tile) },
                                    onLongClick = { controller.openTileManager(tile) }
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        if (ui.musicApps.isNotEmpty()) {
            item {
                SectionHeading(title = stringResource(R.string.main_section_streaming_services))
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(ui.musicApps) { appEntry ->
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(RoonColors.Surface)
                                .border(1.dp, RoonColors.Hairline, RoundedCornerShape(8.dp))
                                .clickable {
                                    controller.selectTab(RoonTab.MUSIKK_TIDAL)
                                    controller.selectMusicApp(appEntry.cmd)
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LyrionArtwork(
                                imagePath = appEntry.iconPath,
                                fallbackText = appEntry.name.take(3),
                                modifier = Modifier.size(28.dp),
                                cornerRadiusDp = 4
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = appEntry.name,
                                color = RoonColors.TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        if (ui.recentAlbums.isNotEmpty()) {
            item {
                val recentIsTidal = ui.recentAlbums.any { LyrionFormatters.isTidalExtId(it.extId) }
                SectionHeading(
                    title = if (recentIsTidal) {
                        stringResource(R.string.main_section_recent_tidal)
                    } else {
                        stringResource(R.string.main_section_recent)
                    },
                    actionLabel = stringResource(R.string.main_action_show_all),
                    onAction = { controller.openTidalLibraryRecent() }
                )
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(ui.recentAlbums) { album ->
                        Column(
                            modifier = Modifier
                                .width(136.dp)
                                .clickable { controller.openOverviewRecentAlbum(album) }
                        ) {
                            LyrionArtwork(
                                imagePath = album.imagePath,
                                fallbackText = album.title,
                                modifier = Modifier.size(136.dp),
                                cornerRadiusDp = 6
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = album.title,
                                color = RoonColors.TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (album.artist.isNotBlank()) {
                                Text(
                                    text = album.artist,
                                    color = RoonColors.TextSecondary,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RoonBoardTileCard(
    tile: BoardTile,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    Row(
        modifier = modifier
            .height(64.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(RoonColors.Surface)
            .border(1.dp, RoonColors.Hairline, RoundedCornerShape(8.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                }
            )
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LyrionArtwork(
            imagePath = tile.imagePath,
            fallbackText = tile.name.take(4),
            modifier = Modifier.size(46.dp),
            cornerRadiusDp = 5,
            accentTint = parseTileColorOrDefault(tile.colorHex)
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = tile.name,
                color = RoonColors.TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val sub = tile.sub.ifBlank {
                when (tile.kind) {
                    "nrk_live" -> stringResource(R.string.main_tile_sub_live)
                    "nrk_pod" -> stringResource(R.string.main_tile_sub_nrk_podcasts)
                    "resume_st" -> "Storytel"
                    "resume_pc" -> "Pocket Casts"
                    "lms_app" -> stringResource(R.string.main_tile_sub_service)
                    else -> "Lyrion"
                }
            }
            Text(
                text = sub,
                color = RoonColors.TextSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RoonTransportFooter(
    ui: RoonUiState,
    tunnelState: TunnelState,
    phonePlayerStatus: PhonePlayerStatus,
    onOpenNowPlaying: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNextTrack: () -> Unit,
    onSeekForward30: () -> Unit,
    onOpenSignalPath: () -> Unit,
    onOpenZoneSheet: () -> Unit
) {
    val np = ui.nowPlaying
    val isPhoneZone = phonePlayerStatus.virtualMac.isNotBlank() &&
        ui.selectedMac.equals(phonePlayerStatus.virtualMac, ignoreCase = true)
    val isPlayingNow = np.mode == "play" || (isPhoneZone && phonePlayerStatus.phase == PhonePlayerPhase.PLAYING)
    val isSpoken = LyrionFormatters.isSpokenWordSource(np.source)
    val isMusic = !np.isLive && !isSpoken
    val frac = when {
        np.isLive -> 1f
        np.durationSec > 0 -> (np.posSec.toFloat() / np.durationSec).coerceIn(0f, 1f)
        else -> 0f
    }
    val signalDotColor = when {
        tunnelState is TunnelState.ConnectedLan || tunnelState is TunnelState.ConnectedSsh ->
            if (isPlayingNow) RoonColors.SignalViolet else RoonColors.LosslessGreen
        else -> RoonColors.TextMuted
    }

    Surface(
        color = RoonColors.FooterBg,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.navigationBarsPadding()) {
            LinearProgressIndicator(
                progress = { frac },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
                color = if (np.isLive) RoonColors.TunnelCyan else RoonColors.Accent,
                trackColor = RoonColors.Hairline
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onOpenNowPlaying),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LyrionArtwork(
                        imagePath = np.artworkPath,
                        fallbackImagePath = np.fallbackArtworkPath,
                        fallbackText = np.badge,
                        modifier = Modifier.size(46.dp),
                        cornerRadiusDp = 5
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (NowPlayingState.isIdleTitle(np.title)) {
                                stringResource(R.string.models_nothing_playing)
                            } else {
                                np.title
                            },
                            color = RoonColors.TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val subLine = listOfNotNull(
                            np.artist.ifBlank { np.subtitle }.takeIf { it.isNotBlank() },
                            LyrionFormatters.findCurrentChapter(np.chapters, np.posSec)?.title
                        ).joinToString(" · ").ifBlank { ui.selectedPlayer?.name ?: stringResource(R.string.main_choose_zone) }
                        Text(
                            text = subLine,
                            color = RoonColors.TextSecondary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Roon Signal Path indicator dot
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onOpenSignalPath),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(11.dp)
                            .clip(CircleShape)
                            .background(signalDotColor)
                            .border(2.dp, RoonColors.Hairline, CircleShape)
                    )
                }

                // Roon Zone selector pill
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(RoonColors.Surface)
                        .border(
                            width = 1.dp,
                            color = if (isPhoneZone) RoonColors.TunnelCyan.copy(alpha = 0.65f) else RoonColors.Hairline,
                            shape = RoundedCornerShape(6.dp)
                        )
                        .clickable(onClick = onOpenZoneSheet)
                        .padding(horizontal = 7.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isPhoneZone) TrmIcons.Smartphone else TrmIcons.Speaker,
                        contentDescription = if (isPhoneZone) {
                            stringResource(R.string.main_cd_playing_on_phone)
                        } else {
                            stringResource(R.string.main_choose_zone)
                        },
                        tint = if (isPhoneZone) RoonColors.TunnelCyan else RoonColors.TextSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (isPhoneZone) {
                            stringResource(R.string.main_zone_this_phone)
                        } else {
                            ui.selectedPlayer?.name?.take(11) ?: stringResource(R.string.main_zone_fallback)
                        },
                        color = RoonColors.TextPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                }

                IconButton(
                    onClick = onTogglePlayPause,
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = if (isPlayingNow) TrmIcons.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isPlayingNow) {
                            stringResource(R.string.main_cd_pause)
                        } else {
                            stringResource(R.string.main_cd_play)
                        },
                        tint = RoonColors.TextPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }

                if (isMusic) {
                    IconButton(
                        onClick = onNextTrack,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = TrmIcons.SkipNext,
                            contentDescription = stringResource(R.string.main_cd_next_track),
                            tint = RoonColors.TextSecondary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                } else if (isSpoken) {
                    Text(
                        text = "+30",
                        color = RoonColors.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onSeekForward30)
                            .padding(horizontal = 6.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionHeading(
    title: String,
    subtitle: String = "",
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        Text(
            text = title,
            fontFamily = FontFamily.Serif,
            fontSize = 19.sp,
            fontWeight = FontWeight.SemiBold,
            color = RoonColors.TextPrimary
        )
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            Text(
                text = actionLabel,
                fontSize = 12.sp,
                color = RoonColors.TunnelCyan,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            )
        } else if (subtitle.isNotBlank()) {
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = RoonColors.TextMuted
            )
        }
    }
}

private fun parseTileColorOrDefault(raw: String): Color {
    val clean = raw.trim().removePrefix("0x").removePrefix("0X").removePrefix("#")
    if (clean.length == 8) {
        val rgb = clean.substring(0, 6).toLongOrNull(16) ?: return RoonColors.SurfaceElevated
        val alpha = clean.substring(6, 8).toLongOrNull(16) ?: 0xFFL
        return Color(((alpha shl 24) or rgb).toInt())
    }
    return RoonColors.SurfaceElevated
}
