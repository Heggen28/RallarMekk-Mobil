package no.trm.mobil.ui

import androidx.activity.compose.BackHandler
import androidx.compose.ui.platform.LocalDensity
import no.trm.mobil.lyrion.DirectResumePreview
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import no.trm.mobil.lyrion.PreferredStreamingService
import no.trm.mobil.lyrion.RoonListenLaterItem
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

    // Variant B navigation order: Home · Library · NRK · Podcasts · Storytel (when available)
    val tabs = remember(ui.hasStorytel) {
        buildList {
            add(RoonTab.OVERSIKT)
            add(RoonTab.MUSIKK_TIDAL)
            add(RoonTab.NRK)
            add(RoonTab.PODKASTER)
            if (ui.hasStorytel) add(RoonTab.STORYTEL)
        }
    }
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
    val navigateActiveSubBack: () -> Unit = {
        when (ui.activeTab) {
            RoonTab.MUSIKK_TIDAL -> controller.navigateMusicBack()
            RoonTab.NRK -> controller.navigateNrkBack()
            RoonTab.STORYTEL -> controller.navigateStorytelBack()
            RoonTab.PODKASTER -> controller.navigatePocketBack()
            RoonTab.OVERSIKT -> false
        }
    }

    val hasModalOpen = ui.showNowPlaying ||
        ui.showZoneSheet ||
        ui.sleepTimerSheetOpen ||
        ui.nowPlayingMoreSheetOpen ||
        ui.musicInfoSheetOpen ||
        ui.nrkChannelDetailOpen ||
        ui.nowPlayingShowNotesOpen
    val shouldInterceptBack = !hasModalOpen && (hasTabSubBack || ui.activeTab != RoonTab.OVERSIKT)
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

    val onSelectTab: (RoonTab) -> Unit = { tab ->
        controller.selectTab(tab)
        pagerScope.launch {
            pagerState.animateScrollToPage(tabs.indexOf(tab).coerceAtLeast(0))
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val deviceLayout = remember(maxWidth, maxHeight) {
            ResponsiveLayout.resolveDeviceLayout(maxWidth.value.toInt(), maxHeight.value.toInt())
        }
        val activeNavTab = tabs.getOrNull(pagerState.targetPage) ?: ui.activeTab
        val isPhoneZone = phonePlayerStatus.virtualMac.isNotBlank() &&
            ui.selectedMac.equals(phonePlayerStatus.virtualMac, ignoreCase = true)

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
                        ui = ui,
                        activeTab = activeNavTab,
                        hasSubBack = hasTabSubBack,
                        isPhoneZone = isPhoneZone,
                        tunnelState = tunnelState,
                        phonePlayerStatus = phonePlayerStatus,
                        onSubBack = navigateActiveSubBack,
                        onBrandClick = onRetryConnection,
                        onZoneClick = { controller.setZoneSheetOpen(true) },
                        onPlayerClick = onOpenPlayerDialog,
                        onSetupClick = onOpenSetupDialog
                    )
                    TunnelAlertBanner(tunnelState = tunnelState, onRetry = onRetryConnection)
                    HorizontalDivider(color = RoonColors.Hairline.copy(alpha = 0.72f), thickness = 0.5.dp)
                }
            },
            bottomBar = {
                when {
                    !deviceLayout.useNavigationRail -> {
                        // PHONE_PORTRAIT: Floating rounded Mini-Player card above pill-free gold Bottom Navigation
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(RoonColors.Background)
                        ) {
                            RoonMiniPlayerBar(
                                ui = ui,
                                tunnelState = tunnelState,
                                phonePlayerStatus = phonePlayerStatus,
                                applyNavBarPadding = false,
                                onOpenNowPlaying = { controller.setNowPlayingOpen(true) },
                                onTogglePlayPause = { controller.togglePlayPause() },
                                onNextTrack = { controller.skipTrack(1) },
                                onSeekForward30 = { controller.seekRelativeSeconds(30) }
                            )
                            HorizontalDivider(color = RoonColors.Hairline.copy(alpha = 0.8f), thickness = 0.5.dp)
                            RoonBottomNavigationBar(
                                tabs = tabs,
                                activeTab = activeNavTab,
                                onSelectTab = onSelectTab
                            )
                        }
                    }

                    deviceLayout.useDockedTabletTransportBar -> {
                        // TABLET_PORTRAIT / TABLET_LANDSCAPE: Full-width Docked Roon Remote Bottom Transport Bar
                        RoonDockedTabletTransportBar(
                            ui = ui,
                            tunnelState = tunnelState,
                            phonePlayerStatus = phonePlayerStatus,
                            isLandscapeTablet = deviceLayout == TrmDeviceLayout.TABLET_LANDSCAPE,
                            onOpenNowPlaying = { controller.setNowPlayingOpen(true) },
                            onToggleShuffle = { controller.toggleShuffle() },
                            onPrevTrack = { controller.skipTrack(-1) },
                            onTogglePlayPause = { controller.togglePlayPause() },
                            onNextTrack = { controller.skipTrack(1) },
                            onToggleRepeat = { controller.toggleRepeat() },
                            onSeekRelative = { controller.seekRelativeSeconds(it) },
                            onSeekTo = { controller.seekTo(it) },
                            onSetVolume = { controller.setVolume(it) },
                            onOpenSignalPath = { controller.setSignalPathOpen(true) },
                            onOpenQueue = { controller.setQueueSheetOpen(true) },
                            onOpenZoneSheet = { controller.setZoneSheetOpen(true) }
                        )
                    }

                    else -> {
                        // PHONE_LANDSCAPE: Floating Mini-Player card along the bottom
                        RoonMiniPlayerBar(
                            ui = ui,
                            tunnelState = tunnelState,
                            phonePlayerStatus = phonePlayerStatus,
                            applyNavBarPadding = true,
                            onOpenNowPlaying = { controller.setNowPlayingOpen(true) },
                            onTogglePlayPause = { controller.togglePlayPause() },
                            onNextTrack = { controller.skipTrack(1) },
                            onSeekForward30 = { controller.seekRelativeSeconds(30) }
                        )
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(RoonColors.Background)
            ) {
                if (deviceLayout.useNavigationRail) {
                    RoonSideNavigationRail(
                        tabs = tabs,
                        activeTab = activeNavTab,
                        showLabels = deviceLayout.showWideRailLabels || deviceLayout.isTablet,
                        showTopEmblem = deviceLayout == TrmDeviceLayout.TABLET_LANDSCAPE,
                        onSelectTab = onSelectTab
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(1.dp)
                            .background(RoonColors.Hairline)
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(if (deviceLayout.usePermanentNowPlayingSidePanel) 0.58f else 1f)
                        .fillMaxHeight()
                        .background(RoonColors.Background)
                ) {
                    HorizontalPager(
                        state = pagerState,
                        userScrollEnabled = true,
                        modifier = Modifier.fillMaxSize()
                    ) { page ->
                        when (tabs.getOrElse(page) { RoonTab.OVERSIKT }) {
                            RoonTab.OVERSIKT -> RoonOverviewTab(
                                ui = ui,
                                controller = controller,
                                deviceLayout = deviceLayout
                            )
                            RoonTab.MUSIKK_TIDAL -> RoonMusicTab(
                                ui = ui,
                                controller = controller,
                                deviceLayout = deviceLayout
                            )
                            RoonTab.NRK -> RoonNrkTab(
                                ui = ui,
                                controller = controller,
                                deviceLayout = deviceLayout
                            )
                            RoonTab.STORYTEL -> RoonStorytelTab(
                                ui = ui,
                                controller = controller,
                                deviceLayout = deviceLayout
                            )
                            RoonTab.PODKASTER -> RoonPocketTab(
                                ui = ui,
                                controller = controller,
                                deviceLayout = deviceLayout
                            )
                        }
                    }
                }

                if (deviceLayout.usePermanentNowPlayingSidePanel) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(1.dp)
                            .background(RoonColors.Hairline)
                    )
                    RoonTabletEmbeddedNowPlayingPane(
                        ui = ui,
                        tunnelState = tunnelState,
                        phonePlayerStatus = phonePlayerStatus,
                        controller = controller,
                        modifier = Modifier
                            .weight(0.42f)
                            .fillMaxHeight()
                    )
                }
            }
        }

        if (ui.showNowPlaying) {
            RoonNowPlayingScreen(
                ui = ui,
                tunnelState = tunnelState,
                phonePlayerStatus = phonePlayerStatus,
                controller = controller,
                deviceLayout = deviceLayout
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

        if (ui.sleepTimerSheetOpen) {
            RoonSleepTimerSheet(
                currentRemainingSeconds = ui.nowPlaying.sleepSecondsRemaining,
                onSelectMinutes = { controller.setSleepTimer(it) },
                onDismiss = { controller.closeSleepTimerSheet() }
            )
        }

        if (ui.nowPlayingMoreSheetOpen) {
            RoonNowPlayingMoreSheet(
                state = ui,
                controller = controller,
                onDismiss = { controller.closeNowPlayingMoreSheet() }
            )
        }

        if (ui.musicInfoSheetOpen) {
            RoonMusicInfoSheet(
                loading = ui.musicInfoLoading,
                bundle = ui.musicInfoBundle,
                submenuStack = ui.musicInfoSubmenuStack,
                onOpenSubmenu = { controller.openMusicInfoTrackSubmenu(it) },
                onPopSubmenu = { controller.popMusicInfoTrackSubmenu() },
                onDismiss = { controller.closeMusicInformation() }
            )
        }

        if (ui.nrkChannelDetailOpen && ui.nrkChannelDetailChannel != null) {
            RoonNrkChannelDetailSheet(
                channel = ui.nrkChannelDetailChannel!!,
                schedule = ui.nrkChannelDetailSchedule,
                loading = ui.nrkChannelDetailLoading,
                nrkPodcasts = ui.nrkPodcasts,
                onPlayChannel = { controller.playNrkChannel(it) },
                onOpenPodcast = {
                    controller.closeNrkChannelDetail()
                    controller.openNrkPodcast(it)
                },
                onDismiss = { controller.closeNrkChannelDetail() },
                controller = controller
            )
        }

        if (ui.nowPlayingShowNotesOpen) {
            RoonNowPlayingPocketNotesSheet(
                state = ui,
                onOpenSeries = {
                    controller.closeNowPlayingShowNotes()
                    controller.openCurrentPodcastOrChannelPage()
                },
                onDismiss = { controller.closeNowPlayingShowNotes() },
                controller = controller
            )
        }

        val visibleOverviewTilesForManage = remember(ui.tiles) {
            ui.tiles.filterNot(RoonController::isOverviewRedundantTile)
        }
        val visibleArchivedTiles = remember(ui.archivedTiles) {
            ui.archivedTiles.filterNot(RoonController::isOverviewRedundantTile)
        }
        val managingKey = ui.managingTileKey
        val managingTile = if (managingKey != null) {
            visibleOverviewTilesForManage.firstOrNull { it.stableKey() == managingKey }
                ?: ui.tiles.firstOrNull { it.stableKey() == managingKey }
        } else null
        if (managingTile != null) {
            val visibleIdx = visibleOverviewTilesForManage.indexOf(managingTile)
            val idx = if (visibleIdx >= 0) visibleIdx else ui.tiles.indexOf(managingTile)
            val total = if (visibleIdx >= 0) visibleOverviewTilesForManage.size else ui.tiles.size
            RoonTileManageSheet(
                tile = managingTile,
                index = idx,
                total = total,
                onMove = { mode -> controller.moveTile(managingTile.stableKey(), mode) },
                onArchive = { controller.archiveTile(managingTile.stableKey()) },
                onDismiss = { controller.closeTileManager() }
            )
        }

        if (ui.showArchivedTilesSheet) {
            RoonArchivedTilesSheet(
                archivedTiles = visibleArchivedTiles,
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

private fun navLabelRes(tab: RoonTab): Int = when (tab) {
    RoonTab.OVERSIKT -> R.string.b9_shell_nav_home
    RoonTab.MUSIKK_TIDAL -> R.string.b9_shell_nav_library
    RoonTab.NRK -> R.string.b9_shell_nav_nrk
    RoonTab.PODKASTER -> R.string.b9_shell_nav_podcasts
    RoonTab.STORYTEL -> R.string.b9_shell_nav_storytel
}

private fun navIcon(tab: RoonTab): ImageVector = when (tab) {
    RoonTab.OVERSIKT -> TrmIcons.Home
    RoonTab.MUSIKK_TIDAL -> TrmIcons.LibraryMusic
    RoonTab.NRK -> TrmIcons.Radio
    RoonTab.PODKASTER -> TrmIcons.Podcasts
    RoonTab.STORYTEL -> TrmIcons.MenuBook
}

@Composable
private fun RoonBottomNavigationBar(
    tabs: List<RoonTab>,
    activeTab: RoonTab,
    onSelectTab: (RoonTab) -> Unit
) {
    NavigationBar(
        containerColor = RoonColors.FooterBg,
        contentColor = RoonColors.TextPrimary,
        tonalElevation = 0.dp
    ) {
        for (tab in tabs) {
            val selected = tab == activeTab
            NavigationBarItem(
                selected = selected,
                onClick = { onSelectTab(tab) },
                icon = {
                    Icon(
                        imageVector = navIcon(tab),
                        contentDescription = stringResource(navLabelRes(tab)),
                        modifier = Modifier.size(21.dp)
                    )
                },
                label = {
                    Text(
                        text = stringResource(navLabelRes(tab)),
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = RoonColors.RoonGold,
                    selectedTextColor = RoonColors.RoonGold,
                    indicatorColor = Color.Transparent,
                    unselectedIconColor = RoonColors.TextMuted,
                    unselectedTextColor = RoonColors.TextMuted
                )
            )
        }
    }
}

@Composable
private fun RoonSideNavigationRail(
    tabs: List<RoonTab>,
    activeTab: RoonTab,
    showLabels: Boolean,
    showTopEmblem: Boolean,
    onSelectTab: (RoonTab) -> Unit
) {
    val labelHeight = with(LocalDensity.current) { MaterialTheme.typography.labelMedium.lineHeight.toDp() }
    NavigationRail(
        containerColor = RoonColors.FooterBg,
        contentColor = RoonColors.TextPrimary,
        // The scaffold has already kept the menu clear of the system bars. Doing it twice took the
        // height that the last item needed.
        windowInsets = WindowInsets(0, 0, 0, 0)
    ) {
        BoxWithConstraints(modifier = Modifier.weight(1f)) {
            val fit = SideMenuLayout.resolve(
                availableDp = maxHeight.value,
                labelHeightDp = if (showLabels) labelHeight.value else null,
                itemCount = tabs.size,
                wantsEmblem = showTopEmblem
            )
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(SideMenuLayout.ITEM_GAP_DP.dp)
            ) {
                if (fit.showEmblem) {
                    Box(
                        modifier = Modifier
                            .padding(top = 6.dp, bottom = 6.dp)
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(RoonColors.SurfaceElevated)
                            .border(1.dp, RoonColors.Hairline, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_stat_trm_r),
                            contentDescription = null,
                            tint = RoonColors.TextPrimary.copy(alpha = 0.9f),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(Modifier.height(SideMenuLayout.EMBLEM_SPACE_DP.dp))
                }
                Spacer(Modifier.height(SideMenuLayout.TOP_SPACE_DP.dp))
                for (tab in tabs) {
                    val selected = tab == activeTab
                    NavigationRailItem(
                        selected = selected,
                        onClick = { onSelectTab(tab) },
                        modifier = Modifier.padding(vertical = fit.itemPaddingDp.dp),
                        alwaysShowLabel = showLabels,
                        icon = {
                            Box(
                                modifier = Modifier.width(44.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.CenterStart)
                                            .width(2.5.dp)
                                            .height(20.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(RoonColors.RoonGold)
                                    )
                                }
                                Icon(
                                    imageVector = navIcon(tab),
                                    contentDescription = stringResource(navLabelRes(tab)),
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        },
                        label = if (showLabels) {
                            {
                                Text(
                                    text = stringResource(navLabelRes(tab)),
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        } else null,
                        colors = NavigationRailItemDefaults.colors(
                            selectedIconColor = RoonColors.RoonGold,
                            selectedTextColor = RoonColors.RoonGold,
                            indicatorColor = Color.Transparent,
                            unselectedIconColor = RoonColors.TextMuted,
                            unselectedTextColor = RoonColors.TextMuted
                        )
                    )
                }
            }
        }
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
            val accentColor = if (hud.isAtCap) RoonColors.WarningAmber else RoonColors.RoonGold

            Surface(
                color = RoonColors.SurfaceElevated.copy(alpha = 0.97f),
                shape = RoundedCornerShape(12.dp),
                shadowElevation = 10.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = 1.dp,
                        color = if (hud.isAtCap) RoonColors.WarningAmber.copy(alpha = 0.7f) else RoonColors.RoonGold.copy(alpha = 0.55f),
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
                        tint = if (hud.isAtCap) RoonColors.WarningAmber else RoonColors.RoonGold,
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
            .background(RoonColors.SurfaceElevated)
            .border(1.5.dp, RoonColors.RoonGold.copy(alpha = 0.65f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_stat_trm_r),
            contentDescription = null,
            tint = RoonColors.RoonGold,
            modifier = Modifier.size(size * 0.76f)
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
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = RoonColors.RoonGold,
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
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, RoonColors.Hairline),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = RoonColors.TextSecondary)
        ) {
            Text(stringResource(R.string.main_welcome_advanced_setup))
        }
    }
}

/**
 * Slim contextual top header: understated RallarMekk serif + subtle connection dot on Home,
 * clean back arrow + contextual title on inner sub-views, and compact zone pill + phone status + gear on right.
 */
@Composable
private fun RoonHeaderBar(
    ui: RoonUiState,
    activeTab: RoonTab,
    hasSubBack: Boolean,
    isPhoneZone: Boolean,
    tunnelState: TunnelState,
    phonePlayerStatus: PhonePlayerStatus,
    onSubBack: () -> Unit,
    onBrandClick: () -> Unit,
    onZoneClick: () -> Unit,
    onPlayerClick: () -> Unit,
    onSetupClick: () -> Unit
) {
    val dotColor = when (tunnelState) {
        is TunnelState.ConnectedLan, is TunnelState.ConnectedSsh -> RoonColors.LosslessGreen
        TunnelState.ProbingLan, is TunnelState.ConnectingSsh, is TunnelState.BackingOff -> RoonColors.WarningAmber
        else -> RoonColors.ErrorRed
    }
    val isConnected = tunnelState is TunnelState.ConnectedLan || tunnelState is TunnelState.ConnectedSsh
    val connectionText = when (tunnelState) {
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

    val subTitle = when (activeTab) {
        RoonTab.MUSIKK_TIDAL -> ui.selectedAlbum?.title
            ?: ui.selectedArtist?.name
            ?: ui.musicBreadcrumbs.lastOrNull()?.title
        RoonTab.NRK -> ui.nrkSeriesDetail?.title
            ?: ui.nrkOpenPageTitle.takeIf { ui.nrkOpenPageId != null && it.isNotBlank() }
        RoonTab.STORYTEL -> ui.storytelBreadcrumbs.lastOrNull()?.title
        RoonTab.PODKASTER -> ui.pocketPodcastDetail?.title
            ?: ui.selectedPocketSub?.title
            ?: ui.pocketActiveFolder?.folderName
            ?: ui.pocketActivePlaylist?.title
            ?: ui.pocketDiscoverListTitle.takeIf { ui.pocketDiscoverListSourceId != null && it.isNotBlank() }
        RoonTab.OVERSIKT -> null
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 14.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (hasSubBack) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onSubBack)
                    .padding(vertical = 5.dp, horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.b9_shell_cd_back),
                    tint = RoonColors.TextPrimary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = subTitle?.takeIf { it.isNotBlank() } ?: stringResource(navLabelRes(activeTab)),
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = RoonColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        } else {
            val headerTitle = when {
                !isConnected -> connectionText
                activeTab == RoonTab.OVERSIKT -> connectionText
                else -> stringResource(navLabelRes(activeTab))
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onBrandClick)
                    .padding(vertical = 5.dp, horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = headerTitle,
                    fontFamily = FontFamily.Serif,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = RoonColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.width(7.dp))
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }
        }

        Spacer(Modifier.width(6.dp))
        ZoneSelectorPill(
            isPhoneZone = isPhoneZone,
            zoneName = ui.selectedPlayer?.name,
            roundedPill = true,
            onClick = onZoneClick
        )

        val phoneTint = when (phonePlayerStatus.phase) {
            PhonePlayerPhase.PLAYING -> RoonColors.RoonGold
            PhonePlayerPhase.CONNECTED -> RoonColors.LosslessGreen
            PhonePlayerPhase.STARTING -> RoonColors.WarningAmber
            PhonePlayerPhase.BLOCKED_SLIM_PORT, PhonePlayerPhase.ERROR -> RoonColors.ErrorRed
            PhonePlayerPhase.OFF -> RoonColors.TextMuted
        }
        IconButton(
            onClick = onPlayerClick,
            modifier = Modifier.size(34.dp)
        ) {
            Icon(
                imageVector = TrmIcons.Smartphone,
                contentDescription = stringResource(R.string.main_cd_phone_player),
                tint = phoneTint,
                modifier = Modifier.size(18.dp)
            )
        }
        IconButton(
            onClick = onSetupClick,
            modifier = Modifier.size(34.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Settings,
                contentDescription = stringResource(R.string.main_cd_setup),
                tint = RoonColors.TextSecondary,
                modifier = Modifier.size(19.dp)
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

private data class FrostedSourceCardSpec(
    val id: String,
    val title: String,
    val icon: ImageVector,
    val accentColor: Color,
    val iconTint: Color,
    val isPlaying: Boolean,
    val iconWidth: Dp? = null,
    val iconHeight: Dp? = null,
    val showTitle: Boolean = true,
    val onClick: () -> Unit
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RoonOverviewTab(
    ui: RoonUiState,
    controller: RoonController,
    deviceLayout: TrmDeviceLayout = TrmDeviceLayout.PHONE_PORTRAIT
) {
    val np = ui.nowPlaying
    val isPlaying = np.mode == "play"
    val haptics = LocalHapticFeedback.current
    var listenLaterExpanded by rememberSaveable { mutableStateOf(false) }
    var contextListenLaterItem by remember { mutableStateOf<RoonListenLaterItem?>(null) }

    contextListenLaterItem?.let { llItem ->
        val subtitle = listOfNotNull(
            llItem.artist.takeIf { it.isNotBlank() },
            llItem.year.takeIf { it > 0 }?.toString()
        ).joinToString(" · ")
        RoonMediaContextSheet(
            title = llItem.title,
            subtitle = subtitle,
            imagePath = llItem.imagePath,
            accentColor = RoonColors.SignalViolet,
            onDismiss = { contextListenLaterItem = null },
            onPlayNow = { controller.playListenLater(llItem) },
            onGoToArtist = if (llItem.artist.isNotBlank()) {
                { controller.openArtistInPreferredStreamingService(llItem.artist) }
            } else null,
            onMusicInfo = {
                val isTrack = llItem.kind.equals("track", ignoreCase = true)
                val isArtist = llItem.kind.equals("artist", ignoreCase = true)
                controller.openMusicInformation(
                    artist = if (isArtist) llItem.title else llItem.artist,
                    album = when {
                        isArtist -> ""
                        isTrack -> llItem.album
                        else -> llItem.title
                    },
                    track = if (isTrack) llItem.title else ""
                )
            }
        )
    }

    // Build signature Hero Frosted-Glass Source Cards (always balanced as 4 or 6 cards)
    val nrkLabel = stringResource(R.string.b9_shell_nav_nrk)
    val libraryLabel = stringResource(R.string.b9_shell_source_library)

    val prefService = ui.preferredStreamingService
    val tidalApp = ui.musicApps.firstOrNull { it.cmd.equals("tidal", ignoreCase = true) }
    val spotifyApp = ui.musicApps.firstOrNull {
        it.cmd.equals("spotty", ignoreCase = true) || it.cmd.contains("spotify", ignoreCase = true)
    }
    val ytMusicApp = ui.musicApps.firstOrNull {
        it.cmd.contains("youtube", ignoreCase = true) || it.cmd.equals("ytmusic", ignoreCase = true)
    }

    val isBadgeSpotify = np.badge.contains("spotify", ignoreCase = true) || np.badge.contains("spotty", ignoreCase = true)
    val isBadgeYtMusic = np.badge.contains("youtube", ignoreCase = true)
    val isBadgeRp = np.badge.contains("paradise", ignoreCase = true) ||
        np.trackUrl.startsWith("radioparadise://", ignoreCase = true)

    val primaryServiceCard = when (prefService) {
        PreferredStreamingService.SPOTIFY -> FrostedSourceCardSpec(
            id = "spotify",
            title = "Spotify",
            icon = TrmIcons.SpotifyMark,
            accentColor = RoonColors.SpotifyGreen,
            iconTint = RoonColors.SpotifyGreen,
            isPlaying = isPlaying && np.source == "music" && isBadgeSpotify,
            onClick = {
                if (spotifyApp != null) {
                    controller.selectTab(RoonTab.MUSIKK_TIDAL)
                    controller.selectMusicApp(spotifyApp.cmd)
                } else {
                    controller.openStreamingServicesRoot()
                }
            }
        )
        PreferredStreamingService.YOUTUBE_MUSIC -> FrostedSourceCardSpec(
            id = "youtubemusic",
            title = "YouTube Music",
            icon = TrmIcons.YouTubeMusicMark,
            accentColor = RoonColors.YouTubeRed,
            iconTint = RoonColors.YouTubeRed,
            isPlaying = isPlaying && np.source == "music" && isBadgeYtMusic,
            onClick = {
                if (ytMusicApp != null) {
                    controller.selectTab(RoonTab.MUSIKK_TIDAL)
                    controller.selectMusicApp(ytMusicApp.cmd)
                } else {
                    controller.openStreamingServicesRoot()
                }
            }
        )
        PreferredStreamingService.TIDAL -> FrostedSourceCardSpec(
            id = "tidal",
            title = "TIDAL",
            icon = TrmIcons.TidalMark,
            accentColor = RoonColors.TidalCyan,
            iconTint = Color.White,
            isPlaying = isPlaying && np.source == "music" && !isBadgeSpotify && !isBadgeYtMusic && !isBadgeRp,
            onClick = {
                if (tidalApp != null) {
                    controller.selectTab(RoonTab.MUSIKK_TIDAL)
                    controller.selectMusicApp(tidalApp.cmd)
                } else {
                    controller.openStreamingServicesRoot()
                }
            }
        )
    }

    val sourceCards = buildList {
        add(primaryServiceCard)
        add(
            FrostedSourceCardSpec(
                id = "nrk",
                title = nrkLabel,
                icon = TrmIcons.NrkLogoMark,
                accentColor = RoonColors.NrkBlue,
                iconTint = Color.White,
                isPlaying = isPlaying && (np.source == "nrk_live" || np.source == "nrk_prog"),
                iconWidth = if (deviceLayout.isTablet) 76.dp else 66.dp,
                iconHeight = if (deviceLayout.isTablet) 29.dp else 25.dp,
                showTitle = false,
                onClick = { controller.openNrkForYou() }
            )
        )
        if (ui.hasStorytel) {
            add(
                FrostedSourceCardSpec(
                    id = "storytel",
                    title = "Storytel",
                    icon = TrmIcons.StorytelMark,
                    accentColor = RoonColors.StorytelOrange,
                    iconTint = RoonColors.StorytelOrange,
                    isPlaying = isPlaying && np.source == "storytel",
                    onClick = { controller.selectTab(RoonTab.STORYTEL) }
                )
            )
        }
        add(
            FrostedSourceCardSpec(
                id = "pocket",
                title = "Pocket Casts",
                icon = TrmIcons.PocketCastsMark,
                accentColor = RoonColors.PocketCoral,
                iconTint = RoonColors.PocketCoral,
                isPlaying = isPlaying && np.source == "pocket",
                onClick = { controller.selectTab(RoonTab.PODKASTER) }
            )
        )

        // Row 3: installed secondary streaming services (YouTube Music / Spotify / TIDAL; never Radio Paradise)
        if (ytMusicApp != null && primaryServiceCard.id != "youtubemusic" && size < 6) {
            add(
                FrostedSourceCardSpec(
                    id = "youtubemusic",
                    title = "YouTube Music",
                    icon = TrmIcons.YouTubeMusicMark,
                    accentColor = RoonColors.YouTubeRed,
                    iconTint = RoonColors.YouTubeRed,
                    isPlaying = isPlaying && np.source == "music" && isBadgeYtMusic,
                    onClick = {
                        controller.selectTab(RoonTab.MUSIKK_TIDAL)
                        controller.selectMusicApp(ytMusicApp.cmd)
                    }
                )
            )
        }
        if (spotifyApp != null && primaryServiceCard.id != "spotify" && size < 6) {
            add(
                FrostedSourceCardSpec(
                    id = "spotify",
                    title = "Spotify",
                    icon = TrmIcons.SpotifyMark,
                    accentColor = RoonColors.SpotifyGreen,
                    iconTint = RoonColors.SpotifyGreen,
                    isPlaying = isPlaying && np.source == "music" && isBadgeSpotify,
                    onClick = {
                        controller.selectTab(RoonTab.MUSIKK_TIDAL)
                        controller.selectMusicApp(spotifyApp.cmd)
                    }
                )
            )
        }
        if (tidalApp != null && primaryServiceCard.id != "tidal" && size < 6) {
            add(
                FrostedSourceCardSpec(
                    id = "tidal",
                    title = "TIDAL",
                    icon = TrmIcons.TidalMark,
                    accentColor = RoonColors.TidalCyan,
                    iconTint = Color.White,
                    isPlaying = isPlaying && np.source == "music" && !isBadgeSpotify && !isBadgeYtMusic && !isBadgeRp,
                    onClick = {
                        controller.selectTab(RoonTab.MUSIKK_TIDAL)
                        controller.selectMusicApp(tidalApp.cmd)
                    }
                )
            )
        }

        // Keep the hero grid strictly even (2x2 or 3x2) by rounding odd counts with Library
        if (size % 2 != 0 && size < 6) {
            add(
                FrostedSourceCardSpec(
                    id = "library",
                    title = libraryLabel,
                    icon = TrmIcons.LibraryMusic,
                    accentColor = RoonColors.SignalViolet,
                    iconTint = RoonColors.SignalViolet,
                    isPlaying = false,
                    onClick = {
                        controller.selectTab(RoonTab.MUSIKK_TIDAL)
                        controller.selectMusicApp(RoonController.LIBRARY_APP_CMD)
                        controller.setLibraryViewMode(LibraryViewMode.ALBUMS)
                    }
                )
            )
        }
    }

    val visibleTiles = remember(ui.tiles) {
        ui.tiles.filterNot(RoonController::isOverviewRedundantTile)
    }
    val visibleArchivedTiles = remember(ui.archivedTiles) {
        ui.archivedTiles.filterNot(RoonController::isOverviewRedundantTile)
    }

    val sourceCols = if (deviceLayout.isLandscape && sourceCards.size > 4) 3 else 2
    val cardHeight = if (deviceLayout.isTablet) 124.dp else 108.dp
    val llCols = if (deviceLayout.isTablet || deviceLayout.isLandscape) 3 else 2

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Signature Frosted-Glass Source Cards (2x2 or 3x2)
        item {
            val sourceRows = sourceCards.chunked(sourceCols)
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                for (rowSpecs in sourceRows) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        for (spec in rowSpecs) {
                            FrostedSourceCard(
                                spec = spec,
                                cardHeight = cardHeight,
                                isTablet = deviceLayout.isTablet,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(sourceCols - rowSpecs.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // 2. 50/50 Direct Resume Row (double-height preview cards for Storytel & Pocket Casts)
        item {
            val npMatchesZone = ui.nowPlayingMac.isNotBlank() &&
                ui.nowPlayingMac.equals(ui.selectedMac, ignoreCase = true)
            val storytelPreview = remember(np, npMatchesZone, ui.storytelResumePreview, ui.storytelBooks) {
                RoonController.resolveEffectiveStorytelPreview(
                    np = np,
                    isSameZone = npMatchesZone,
                    preview = ui.storytelResumePreview,
                    books = ui.storytelBooks
                )
            }
            val pocketPreview = remember(np, npMatchesZone, ui.pocketResumePreview, ui.needsPocketAccountSelection) {
                val base = if (ui.needsPocketAccountSelection && ui.pocketResumePreview == null) {
                    DirectResumePreview(needsAccountSelection = true)
                } else {
                    ui.pocketResumePreview
                }
                RoonController.resolveEffectivePocketPreview(
                    np = np,
                    isSameZone = npMatchesZone,
                    preview = base
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (ui.hasStorytel) {
                    FrostedDirectResumeCard(
                        serviceLabel = stringResource(R.string.b9_shell_resume_storytel),
                        fallbackTitle = stringResource(R.string.b9_shell_resume_ready_storytel),
                        chooseAccountLabel = stringResource(R.string.b9_shell_resume_choose_account),
                        preview = storytelPreview,
                        serviceIcon = TrmIcons.StorytelMark,
                        accentColor = RoonColors.StorytelOrange,
                        isPlaying = isPlaying && npMatchesZone && np.source == "storytel",
                        isTablet = deviceLayout.isTablet,
                        onClick = { controller.resumeStorytelDirect() },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
                FrostedDirectResumeCard(
                    serviceLabel = stringResource(R.string.b9_shell_resume_pocket_casts),
                    fallbackTitle = stringResource(R.string.b9_shell_resume_ready_pocket),
                    chooseAccountLabel = stringResource(R.string.b9_shell_resume_choose_account),
                    preview = pocketPreview,
                    serviceIcon = TrmIcons.PocketCastsMark,
                    accentColor = RoonColors.PocketCoral,
                    isPlaying = isPlaying && npMatchesZone && np.source == "pocket",
                    isTablet = deviceLayout.isTablet,
                    onClick = { controller.resumePocketCastsDirect() },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
        }

        // 3. Collapsible Roon Listen Later Accordion (collapsed by default)
        if (ui.hasListenLater) {
            item {
                val llState = ui.listenLaterState
                val llItems = llState.items
                val accordionShape = RoundedCornerShape(16.dp)
                val borderAlpha = if (listenLaterExpanded) 0.48f else 0.28f

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(accordionShape)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color(0xFF181B22),
                                    Color(0xFF12141A)
                                )
                            )
                        )
                        .border(
                            width = 1.dp,
                            color = RoonColors.SignalViolet.copy(alpha = borderAlpha),
                            shape = accordionShape
                        )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val next = !listenLaterExpanded
                                listenLaterExpanded = next
                                if (next) {
                                    controller.ensureListenLaterLoaded()
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = TrmIcons.Bookmark,
                            contentDescription = null,
                            tint = RoonColors.SignalViolet,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.b9_shell_listen_later_title),
                            fontFamily = FontFamily.Serif,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = RoonColors.TextPrimary
                        )
                        if (llItems.isNotEmpty()) {
                            Spacer(Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(RoonColors.SignalViolet.copy(alpha = 0.18f))
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = llItems.size.toString(),
                                    color = RoonColors.SignalViolet,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        if (listenLaterExpanded) {
                            IconButton(
                                onClick = { controller.refreshListenLaterFromRoon() },
                                enabled = !ui.isListenLaterLoading,
                                modifier = Modifier.size(30.dp)
                            ) {
                                if (ui.isListenLaterLoading) {
                                    CircularProgressIndicator(
                                        color = RoonColors.SignalViolet,
                                        modifier = Modifier.size(15.dp),
                                        strokeWidth = 1.8.dp
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = stringResource(R.string.b9_shell_cd_refresh_listen_later),
                                        tint = RoonColors.TextSecondary,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.width(4.dp))
                        }
                        Icon(
                            imageVector = if (listenLaterExpanded) TrmIcons.ExpandLess else TrmIcons.ExpandMore,
                            contentDescription = stringResource(
                                if (listenLaterExpanded) R.string.b9_shell_cd_collapse else R.string.b9_shell_cd_expand
                            ),
                            tint = RoonColors.TextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    AnimatedVisibility(visible = listenLaterExpanded) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            HorizontalDivider(
                                color = RoonColors.Hairline.copy(alpha = 0.65f),
                                thickness = 0.5.dp
                            )
                            when {
                                ui.isListenLaterLoading && llItems.isEmpty() -> {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 24.dp, horizontal = 16.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        CircularProgressIndicator(
                                            color = RoonColors.SignalViolet,
                                            modifier = Modifier.size(20.dp),
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            text = stringResource(R.string.b9_shell_listen_later_loading),
                                            color = RoonColors.TextSecondary,
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                                llItems.isEmpty() -> {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 22.dp, horizontal = 16.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (!llState.paired) {
                                                stringResource(R.string.tabs_roon_connect_body)
                                            } else {
                                                stringResource(R.string.b9_shell_listen_later_empty)
                                            },
                                            color = RoonColors.TextMuted,
                                            fontSize = 13.sp,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                                else -> {
                                    val llRows = llItems.chunked(llCols)
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        for (rowItems in llRows) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                for (item in rowItems) {
                                                    Column(
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .combinedClickable(
                                                                onClick = { controller.playListenLater(item) },
                                                                onLongClick = {
                                                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                                    contextListenLaterItem = item
                                                                }
                                                            )
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .aspectRatio(1f)
                                                                .clip(RoundedCornerShape(10.dp))
                                                                .border(
                                                                    width = 1.dp,
                                                                    color = RoonColors.Hairline.copy(alpha = 0.65f),
                                                                    shape = RoundedCornerShape(10.dp)
                                                                )
                                                        ) {
                                                            LyrionArtwork(
                                                                imagePath = item.imagePath,
                                                                fallbackText = item.title,
                                                                modifier = Modifier.fillMaxSize(),
                                                                cornerRadiusDp = 10
                                                            )
                                                            Box(
                                                                modifier = Modifier
                                                                    .align(Alignment.BottomEnd)
                                                                    .padding(7.dp)
                                                                    .size(28.dp)
                                                                    .clip(CircleShape)
                                                                    .background(Color(0xD815171C))
                                                                    .border(0.5.dp, RoonColors.Hairline, CircleShape),
                                                                contentAlignment = Alignment.Center
                                                            ) {
                                                                Icon(
                                                                    imageVector = Icons.Default.PlayArrow,
                                                                    contentDescription = null,
                                                                    tint = RoonColors.SignalViolet,
                                                                    modifier = Modifier.size(16.dp)
                                                                )
                                                            }
                                                        }
                                                        Spacer(Modifier.height(6.dp))
                                                        Text(
                                                            text = item.title,
                                                            color = RoonColors.TextPrimary,
                                                            fontSize = 13.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        val sub = listOfNotNull(
                                                            item.artist.takeIf { it.isNotBlank() },
                                                            item.year.takeIf { it > 0 }?.toString()
                                                        ).joinToString(" · ")
                                                        if (sub.isNotBlank()) {
                                                            Text(
                                                                text = sub,
                                                                color = RoonColors.TextSecondary,
                                                                fontSize = 11.5.sp,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                    }
                                                }
                                                repeat(llCols - rowItems.size) {
                                                    Spacer(Modifier.weight(1f))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Deduplicated Frosted-glass Quick Picks (visibleTiles) with long-press tile management & archive restore
        if (visibleTiles.isNotEmpty() || visibleArchivedTiles.isNotEmpty()) {
            item {
                val hasArchived = visibleArchivedTiles.isNotEmpty()
                SectionHeading(
                    title = stringResource(R.string.main_section_quick_picks),
                    actionLabel = if (hasArchived) stringResource(R.string.main_archived_count, visibleArchivedTiles.size) else null,
                    onAction = if (hasArchived) { { controller.setArchivedTilesSheetOpen(true) } } else null
                )
                Spacer(Modifier.height(10.dp))
                if (visibleTiles.isEmpty()) {
                    Text(
                        text = stringResource(R.string.main_all_tiles_archived),
                        color = RoonColors.TextMuted,
                        fontSize = 13.sp
                    )
                } else {
                    val cols = if (deviceLayout == TrmDeviceLayout.TABLET_LANDSCAPE) 2 else deviceLayout.overviewColumns
                    val rows = visibleTiles.chunked(cols)
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        for (rowTiles in rows) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                for (tile in rowTiles) {
                                    RoonBoardTileCard(
                                        tile = tile,
                                        isCurrentlyPlaying = isTileCurrentlyPlaying(tile, np),
                                        modifier = Modifier.weight(1f),
                                        onClick = { controller.playTile(tile) },
                                        onLongClick = { controller.openTileManager(tile) }
                                    )
                                }
                                repeat(cols - rowTiles.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Signature Nano Banana frosted-glass source card with dark charcoal glass gradient,
 * soft colored radial inner glow, 1.5dp neon/gold rim border, centered vector brand mark,
 * and warm gold "Playing now" pill badge.
 */
@Composable
private fun FrostedSourceCard(
    spec: FrostedSourceCardSpec,
    cardHeight: Dp,
    isTablet: Boolean,
    modifier: Modifier = Modifier
) {
    val activeAccent = if (spec.isPlaying) RoonColors.RoonGold else spec.accentColor
    val cardShape = RoundedCornerShape(16.dp)
    val rimBrush = Brush.verticalGradient(
        colors = listOf(
            activeAccent.copy(alpha = if (spec.isPlaying) 0.96f else 0.82f),
            activeAccent.copy(alpha = if (spec.isPlaying) 0.62f else 0.40f)
        )
    )

    Box(
        modifier = modifier
            .height(cardHeight)
            .clip(cardShape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF181B22),
                        Color(0xFF111318)
                    )
                )
            )
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            activeAccent.copy(alpha = if (spec.isPlaying) 0.25f else 0.19f),
                            activeAccent.copy(alpha = 0.05f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.42f),
                        radius = size.maxDimension * 0.68f
                    ),
                    radius = size.maxDimension * 0.68f,
                    center = Offset(size.width * 0.5f, size.height * 0.42f)
                )
            }
            .border(
                width = 1.5.dp,
                brush = rimBrush,
                shape = cardShape
            )
            .clickable(onClick = spec.onClick)
            .padding(10.dp)
    ) {
        if (spec.isPlaying) {
            PlayingNowGoldBadge(
                modifier = Modifier.align(Alignment.TopEnd)
            )
        }

        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            val iconModifier = if (spec.iconWidth != null && spec.iconHeight != null) {
                Modifier.size(width = spec.iconWidth, height = spec.iconHeight)
            } else {
                Modifier.size(if (isTablet) 36.dp else 32.dp)
            }
            val resolvedIconTint = if (spec.isPlaying && (spec.id == "tidal" || spec.id == "nrk")) {
                RoonColors.RoonGold
            } else {
                spec.iconTint
            }
            Icon(
                imageVector = spec.icon,
                contentDescription = if (spec.showTitle) null else spec.title,
                tint = resolvedIconTint,
                modifier = iconModifier
            )
            if (spec.showTitle) {
                Spacer(Modifier.height(if (isTablet) 10.dp else 8.dp))
                RoonFitLineText(
                    text = spec.title,
                    color = if (spec.isPlaying) RoonColors.RoonGold else RoonColors.TextPrimary,
                    fontSize = if (isTablet) 15.sp else 14.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/**
 * Double-height 50%-width frosted-glass direct resume card for Storytel and Pocket Casts,
 * displaying artwork, title, author/podcast subtitle, and progress of the exact book or episode
 * that will play when tapped. The card grows with the text size of the phone.
 */
@Composable
private fun FrostedDirectResumeCard(
    serviceLabel: String,
    fallbackTitle: String,
    chooseAccountLabel: String,
    preview: DirectResumePreview?,
    serviceIcon: ImageVector,
    accentColor: Color,
    isPlaying: Boolean,
    isTablet: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeAccent = if (isPlaying) RoonColors.RoonGold else accentColor
    val shape = RoundedCornerShape(16.dp)
    val rimBrush = Brush.verticalGradient(
        colors = listOf(
            activeAccent.copy(alpha = if (isPlaying) 0.94f else 0.56f),
            activeAccent.copy(alpha = if (isPlaying) 0.58f else 0.26f)
        )
    )
    val headerText = if (isPlaying) {
        "$serviceLabel · ${stringResource(R.string.b9_shell_playing_now)}"
    } else {
        serviceLabel
    }
    val resolvedTitle = when {
        preview?.needsAccountSelection == true -> chooseAccountLabel
        preview?.hasContent == true -> preview.title
        else -> fallbackTitle
    }
    val resolvedSub = preview?.subtitle?.takeIf { it.isNotBlank() }.orEmpty()
    val progress = preview?.progressFraction ?: 0f
    val artSize = if (isTablet) 52.dp else 46.dp

    Box(
        modifier = modifier
            .heightIn(min = if (isTablet) 112.dp else 100.dp)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF181B22),
                        Color(0xFF12141A)
                    )
                )
            )
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            activeAccent.copy(alpha = if (isPlaying) 0.24f else 0.14f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.22f, size.height * 0.45f),
                        radius = size.maxDimension * 0.68f
                    ),
                    radius = size.maxDimension * 0.68f,
                    center = Offset(size.width * 0.22f, size.height * 0.45f)
                )
            }
            .border(
                width = if (isPlaying) 1.5.dp else 1.dp,
                brush = rimBrush,
                shape = shape
            )
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 11.dp, end = 11.dp, top = 9.dp, bottom = if (progress > 0f) 10.dp else 9.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(if (isTablet) 22.dp else 20.dp)
                        .clip(CircleShape)
                        .background(activeAccent.copy(alpha = if (isPlaying) 0.24f else 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) TrmIcons.GraphicEq else Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = activeAccent,
                        modifier = Modifier.size(if (isTablet) 14.dp else 13.dp)
                    )
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    text = headerText,
                    color = activeAccent,
                    fontSize = if (isTablet) 11.5.sp else 11.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = if (isTablet) 15.5.sp else 15.sp,
                    letterSpacing = (-0.1).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!preview?.imagePath.isNullOrBlank()) {
                    LyrionArtwork(
                        imagePath = preview!!.imagePath,
                        fallbackText = serviceLabel.take(2),
                        modifier = Modifier.size(artSize),
                        cornerRadiusDp = 9,
                        accentTint = activeAccent
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(artSize)
                            .clip(RoundedCornerShape(9.dp))
                            .background(activeAccent.copy(alpha = 0.14f))
                            .border(0.8.dp, activeAccent.copy(alpha = 0.35f), RoundedCornerShape(9.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = serviceIcon,
                            contentDescription = null,
                            tint = activeAccent,
                            modifier = Modifier.size(if (isTablet) 26.dp else 22.dp)
                        )
                    }
                }
                Spacer(Modifier.width(9.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = resolvedTitle,
                        color = if (isPlaying) RoonColors.RoonGold else RoonColors.TextPrimary,
                        fontSize = if (isTablet) 13.5.sp else 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        lineHeight = if (isTablet) 17.sp else 15.5.sp,
                        maxLines = if (resolvedSub.isNotBlank()) 2 else 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (resolvedSub.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = resolvedSub,
                            color = RoonColors.TextSecondary,
                            fontSize = if (isTablet) 11.5.sp else 11.sp,
                            lineHeight = if (isTablet) 15.5.sp else 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (progress > 0f) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(RoonColors.Hairline.copy(alpha = 0.45f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .height(2.5.dp)
                        .background(activeAccent)
                )
            }
        }
    }
}

@Composable
private fun PlayingNowGoldBadge(
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(RoonColors.RoonGold)
            .padding(horizontal = 8.dp, vertical = 2.5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = stringResource(R.string.b9_shell_playing_now),
            color = Color(0xFF111318),
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

private fun isTileCurrentlyPlaying(tile: BoardTile, np: NowPlayingState): Boolean {
    if (np.mode != "play") return false
    return when (tile.kind) {
        "nrk_live" -> np.source == "nrk_live" && (
            (tile.ref.isNotBlank() && (
                np.channel.equals(tile.ref, ignoreCase = true) ||
                    np.channelId.equals(tile.ref, ignoreCase = true)
                )) ||
                np.channelName.equals(tile.name, ignoreCase = true) ||
                np.title.contains(tile.name, ignoreCase = true)
            )
        "nrk_pod" -> np.source == "nrk_prog"
        "resume_st" -> np.source == "storytel"
        "resume_pc" -> np.source == "pocket"
        "lms_app" -> np.source == "music" && np.badge.contains(tile.name, ignoreCase = true)
        else -> false
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RoonBoardTileCard(
    tile: BoardTile,
    isCurrentlyPlaying: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val tileAccent = parseTileColorOrDefault(tile.colorHex)
    val rimColor = if (isCurrentlyPlaying) RoonColors.RoonGold else RoonColors.Hairline

    Row(
        modifier = modifier
            .height(66.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF181B22),
                        Color(0xFF12141A)
                    )
                )
            )
            .drawBehind {
                val glow = if (isCurrentlyPlaying) RoonColors.RoonGold else tileAccent
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            glow.copy(alpha = if (isCurrentlyPlaying) 0.20f else 0.12f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.18f, size.height * 0.5f),
                        radius = size.width * 0.7f
                    ),
                    radius = size.width * 0.7f,
                    center = Offset(size.width * 0.18f, size.height * 0.5f)
                )
            }
            .border(
                width = if (isCurrentlyPlaying) 1.5.dp else 1.dp,
                color = rimColor,
                shape = RoundedCornerShape(12.dp)
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                }
            )
            .padding(horizontal = 9.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LyrionArtwork(
            imagePath = tile.imagePath,
            fallbackText = tile.name.take(4),
            modifier = Modifier.size(46.dp),
            cornerRadiusDp = 8,
            accentTint = tileAccent
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = tile.name,
                    color = if (isCurrentlyPlaying) RoonColors.RoonGold else RoonColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (isCurrentlyPlaying) {
                    Icon(
                        imageVector = TrmIcons.GraphicEq,
                        contentDescription = stringResource(R.string.b9_shell_playing_now),
                        tint = RoonColors.RoonGold,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
            val sub = if (isCurrentlyPlaying) {
                stringResource(R.string.b9_shell_playing_now)
            } else {
                tile.sub.ifBlank {
                    when (tile.kind) {
                        "nrk_live" -> stringResource(R.string.main_tile_sub_live)
                        "nrk_pod" -> stringResource(R.string.main_tile_sub_nrk_podcasts)
                        "resume_st" -> "Storytel"
                        "resume_pc" -> "Pocket Casts"
                        "lms_app" -> stringResource(R.string.main_tile_sub_service)
                        else -> "Lyrion"
                    }
                }
            }
            Text(
                text = sub,
                color = if (isCurrentlyPlaying) RoonColors.RoonGold.copy(alpha = 0.9f) else RoonColors.TextSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private data class TransportBarMetadata(
    val primaryLine: String,
    val secondaryLine: String,
    val highlightSecondaryAsLiveArtist: Boolean
)

private fun resolveTransportBarMetadata(
    np: NowPlayingState,
    nothingPlayingLabel: String,
    zoneFallbackLabel: String
): TransportBarMetadata {
    if (NowPlayingState.isIdleTitle(np.title)) {
        return TransportBarMetadata(
            primaryLine = nothingPlayingLabel,
            secondaryLine = zoneFallbackLabel,
            highlightSecondaryAsLiveArtist = false
        )
    }
    val isRadioStream = np.isLive || np.source == "nrk_live" || np.isLiveRadioSong
    if (isRadioStream) {
        val channelPart = np.channelName
            .ifBlank { np.liveChannelName }
            .ifBlank { if (np.source == "music" && np.isLiveRadioSong) np.album else "" }
            .ifBlank { np.badge.takeIf { !it.equals("Lyrion", ignoreCase = true) }.orEmpty() }
        val programPart = np.epgShowTitle.ifBlank { np.liveProgramTitle }
        val primary = listOfNotNull(
            channelPart.takeIf { it.isNotBlank() },
            programPart.takeIf { it.isNotBlank() && !it.equals(channelPart, ignoreCase = true) }
        ).joinToString(" · ").ifBlank { np.title }

        if (np.isLiveRadioSong) {
            val songArtist = np.liveSongArtist.ifBlank { np.liveMusicArtist }.ifBlank { np.artist }
            val songTitle = np.liveSongTitle.ifBlank { np.liveMusicTitle }
                .ifBlank { np.title.takeIf { !it.equals(primary, ignoreCase = true) }.orEmpty() }
            val secondary = listOfNotNull(
                songArtist.takeIf { it.isNotBlank() },
                songTitle.takeIf { it.isNotBlank() && !it.equals(songArtist, ignoreCase = true) }
            ).joinToString(" — ").ifBlank { zoneFallbackLabel }
            return TransportBarMetadata(
                primaryLine = primary,
                secondaryLine = secondary,
                highlightSecondaryAsLiveArtist = songArtist.isNotBlank()
            )
        }

        val talkSecondary = np.epgTimeRange
            .ifBlank { np.subtitle }
            .ifBlank { np.artist }
            .ifBlank { zoneFallbackLabel }
        return TransportBarMetadata(
            primaryLine = primary,
            secondaryLine = talkSecondary,
            highlightSecondaryAsLiveArtist = false
        )
    }

    val secondary = listOfNotNull(
        np.artist.ifBlank { np.subtitle }.takeIf { it.isNotBlank() },
        LyrionFormatters.findCurrentChapter(np.chapters, np.posSec)?.title
    ).joinToString(" · ").ifBlank { zoneFallbackLabel }
    return TransportBarMetadata(
        primaryLine = np.title,
        secondaryLine = secondary,
        highlightSecondaryAsLiveArtist = false
    )
}

/**
 * Floating rounded Mini-Player card (#191C23) with 1dp hairline border,
 * 42dp cover art, full-banner tap to Now Playing, Play/Pause + Skip/+30 on the right,
 * and a thin 2dp warm gold (or NrkBlue when live) progress line clipped at the bottom edge.
 */
@Composable
private fun RoonMiniPlayerBar(
    ui: RoonUiState,
    tunnelState: TunnelState,
    phonePlayerStatus: PhonePlayerStatus,
    applyNavBarPadding: Boolean,
    onOpenNowPlaying: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNextTrack: () -> Unit,
    onSeekForward30: () -> Unit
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

    val meta = resolveTransportBarMetadata(
        np = np,
        nothingPlayingLabel = stringResource(R.string.models_nothing_playing),
        zoneFallbackLabel = ui.selectedPlayer?.name ?: stringResource(R.string.main_choose_zone)
    )

    val cardShape = RoundedCornerShape(14.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (applyNavBarPadding) Modifier.navigationBarsPadding() else Modifier)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Surface(
            color = Color(0xFF191C23),
            shape = cardShape,
            shadowElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .border(1.dp, RoonColors.Hairline, cardShape)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenNowPlaying)
                        .padding(start = 10.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LyrionArtwork(
                        imagePath = np.artworkPath,
                        fallbackImagePath = np.fallbackArtworkPath,
                        fallbackText = np.badge,
                        modifier = Modifier.size(42.dp),
                        cornerRadiusDp = 8
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = meta.primaryLine,
                            color = RoonColors.TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = meta.secondaryLine,
                            color = if (meta.highlightSecondaryAsLiveArtist) RoonColors.RoonGold else RoonColors.TextSecondary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Discrete non-interactive Signal Path status dot (full banner opens Now Playing)
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 6.dp)
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(signalDotColor)
                    )

                    IconButton(
                        onClick = onTogglePlayPause,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = if (isPlayingNow) TrmIcons.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isPlayingNow) {
                                stringResource(R.string.main_cd_pause)
                            } else {
                                stringResource(R.string.main_cd_play)
                            },
                            tint = RoonColors.TextPrimary,
                            modifier = Modifier.size(23.dp)
                        )
                    }

                    if (isMusic) {
                        IconButton(
                            onClick = onNextTrack,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = TrmIcons.SkipNext,
                                contentDescription = stringResource(R.string.main_cd_next_track),
                                tint = RoonColors.TextSecondary,
                                modifier = Modifier.size(20.dp)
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

                // Thin 2dp progress line clipped cleanly along the bottom edge of the rounded card
                val progressColor = if (np.isLive) RoonColors.NrkBlue else RoonColors.RoonGold
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(RoonColors.Hairline.copy(alpha = 0.5f))
                ) {
                    if (frac > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(frac)
                                .height(2.dp)
                                .background(progressColor)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Full-width Docked Tablet Bottom Transport Bar with 48dp cover + title/artist on left
 * (entire left block opens Now Playing), centered 5-icon transport row featuring a 42dp
 * warm gold circle Play/Pause + gold seek slider, and inline gold Volume slider + Zone pill
 * + Queue trigger on right.
 */
@Composable
private fun RoonDockedTabletTransportBar(
    ui: RoonUiState,
    tunnelState: TunnelState,
    phonePlayerStatus: PhonePlayerStatus,
    isLandscapeTablet: Boolean,
    onOpenNowPlaying: () -> Unit,
    onToggleShuffle: () -> Unit,
    onPrevTrack: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNextTrack: () -> Unit,
    onToggleRepeat: () -> Unit,
    onSeekRelative: (Int) -> Unit,
    onSeekTo: (Int) -> Unit,
    onSetVolume: (Int) -> Unit,
    onOpenSignalPath: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenZoneSheet: () -> Unit
) {
    val np = ui.nowPlaying
    val isPhoneZone = phonePlayerStatus.virtualMac.isNotBlank() &&
        ui.selectedMac.equals(phonePlayerStatus.virtualMac, ignoreCase = true)
    val isPlayingNow = np.mode == "play" || (isPhoneZone && phonePlayerStatus.phase == PhonePlayerPhase.PLAYING)
    val isSpoken = LyrionFormatters.isSpokenWordSource(np.source)
    val safeMaxVol = ui.maxVol.coerceIn(10, 100)
    val signalDotColor = when {
        tunnelState is TunnelState.ConnectedLan || tunnelState is TunnelState.ConnectedSsh ->
            if (isPlayingNow) RoonColors.SignalViolet else RoonColors.LosslessGreen
        else -> RoonColors.TextMuted
    }

    var isScrubbing by remember { mutableStateOf(false) }
    var scrubSec by remember(np.posSec, np.title) { mutableFloatStateOf(np.posSec.toFloat()) }
    var isDraggingVol by remember { mutableStateOf(false) }
    var draftVol by remember(np.volume) { mutableFloatStateOf(np.volume.coerceIn(0, safeMaxVol).toFloat()) }

    val meta = resolveTransportBarMetadata(
        np = np,
        nothingPlayingLabel = stringResource(R.string.models_nothing_playing),
        zoneFallbackLabel = ui.selectedPlayer?.name ?: stringResource(R.string.main_choose_zone)
    )

    Surface(
        color = RoonColors.FooterBg,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.navigationBarsPadding()) {
            HorizontalDivider(color = RoonColors.Hairline, thickness = 1.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Left: 48dp Cover art + title & artist (entire block opens Now Playing)
                Row(
                    modifier = Modifier
                        .weight(1.05f)
                        .clickable(onClick = onOpenNowPlaying),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LyrionArtwork(
                        imagePath = np.artworkPath,
                        fallbackImagePath = np.fallbackArtworkPath,
                        fallbackText = np.badge,
                        modifier = Modifier.size(48.dp),
                        cornerRadiusDp = 8
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = meta.primaryLine,
                            color = RoonColors.TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = meta.secondaryLine,
                            color = if (meta.highlightSecondaryAsLiveArtist) RoonColors.RoonGold else RoonColors.TextSecondary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Center: 5-icon transport row + warm gold seek slider with timestamps
                Column(
                    modifier = Modifier.weight(1.65f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(if (isLandscapeTablet) 10.dp else 6.dp)
                    ) {
                        if (!isSpoken && !np.isLive) {
                            IconButton(
                                onClick = onToggleShuffle,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = TrmIcons.Shuffle,
                                    contentDescription = stringResource(R.string.b9_shell_cd_shuffle),
                                    tint = if (np.shuffleMode != 0) RoonColors.RoonGold else RoonColors.TextMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        if (isSpoken) {
                            Text(
                                text = "-15",
                                color = RoonColors.TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { onSeekRelative(-15) }
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                            )
                        } else if (np.isLive) {
                            Text(
                                text = "-30",
                                color = RoonColors.TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { onSeekRelative(-30) }
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                            )
                        } else {
                            IconButton(
                                onClick = onPrevTrack,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = TrmIcons.SkipPrevious,
                                    contentDescription = stringResource(R.string.b9_shell_cd_previous_track),
                                    tint = RoonColors.TextPrimary,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }

                        // 42dp Warm Gold Circle Play/Pause with dark #111215 icon
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(RoonColors.RoonGold)
                                .clickable(onClick = onTogglePlayPause),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isPlayingNow) TrmIcons.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (isPlayingNow) {
                                    stringResource(R.string.main_cd_pause)
                                } else {
                                    stringResource(R.string.main_cd_play)
                                },
                                tint = Color(0xFF111215),
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        if (isSpoken || np.isLive) {
                            Text(
                                text = "+30",
                                color = RoonColors.TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { onSeekRelative(30) }
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                            )
                        } else {
                            IconButton(
                                onClick = onNextTrack,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = TrmIcons.SkipNext,
                                    contentDescription = stringResource(R.string.main_cd_next_track),
                                    tint = RoonColors.TextPrimary,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }

                        if (!isSpoken && !np.isLive) {
                            IconButton(
                                onClick = onToggleRepeat,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = if (np.repeatMode == 1) TrmIcons.RepeatOne else TrmIcons.Repeat,
                                    contentDescription = stringResource(R.string.b9_shell_cd_repeat),
                                    tint = if (np.repeatMode != 0) RoonColors.RoonGold else RoonColors.TextMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (np.isLive) {
                            Text(
                                text = stringResource(R.string.b9_shell_live_badge),
                                color = RoonColors.NrkBlue,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                            LinearProgressIndicator(
                                progress = { 1f },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(999.dp)),
                                color = RoonColors.NrkBlue,
                                trackColor = RoonColors.Hairline
                            )
                        } else {
                            val totalSec = np.durationSec.coerceAtLeast(1)
                            val shownSec = if (isScrubbing) scrubSec.toInt() else np.posSec.coerceIn(0, totalSec)
                            Text(
                                text = formatCompactTime(shownSec),
                                color = RoonColors.TextMuted,
                                fontSize = 11.sp
                            )
                            Slider(
                                value = shownSec.toFloat(),
                                onValueChange = {
                                    isScrubbing = true
                                    scrubSec = it
                                },
                                onValueChangeFinished = {
                                    isScrubbing = false
                                    onSeekTo(scrubSec.toInt())
                                },
                                valueRange = 0f..totalSec.toFloat(),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(22.dp),
                                colors = SliderDefaults.colors(
                                    thumbColor = RoonColors.RoonGold,
                                    activeTrackColor = RoonColors.RoonGold,
                                    inactiveTrackColor = RoonColors.Hairline
                                )
                            )
                            Text(
                                text = formatCompactTime(np.durationSec),
                                color = RoonColors.TextMuted,
                                fontSize = 11.sp
                            )
                        }
                    }
                }

                // Right: Signal Path, Inline Gold Volume Slider, Zone pill, and Queue button
                Row(
                    modifier = Modifier.weight(1.15f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .clickable(
                                onClickLabel = stringResource(R.string.b9_shell_cd_signal_path),
                                onClick = onOpenSignalPath
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(signalDotColor)
                        )
                    }

                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = if (isPhoneZone) TrmIcons.Smartphone else TrmIcons.Speaker,
                        contentDescription = stringResource(R.string.b9_shell_cd_volume),
                        tint = RoonColors.TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Slider(
                        value = if (isDraggingVol) draftVol else np.volume.coerceIn(0, safeMaxVol).toFloat(),
                        onValueChange = {
                            isDraggingVol = true
                            draftVol = it
                        },
                        onValueChangeFinished = {
                            isDraggingVol = false
                            onSetVolume(draftVol.toInt().coerceIn(0, safeMaxVol))
                        },
                        valueRange = 0f..safeMaxVol.toFloat(),
                        modifier = Modifier
                            .width(if (isLandscapeTablet) 104.dp else 82.dp)
                            .height(24.dp),
                        colors = SliderDefaults.colors(
                            thumbColor = RoonColors.RoonGold,
                            activeTrackColor = RoonColors.RoonGold,
                            inactiveTrackColor = RoonColors.Hairline
                        )
                    )

                    Spacer(Modifier.width(6.dp))
                    ZoneSelectorPill(
                        isPhoneZone = isPhoneZone,
                        zoneName = ui.selectedPlayer?.name,
                        roundedPill = false,
                        onClick = onOpenZoneSheet
                    )

                    Spacer(Modifier.width(if (isLandscapeTablet) 4.dp else 2.dp))
                    IconButton(
                        onClick = onOpenQueue,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = TrmIcons.QueueMusic,
                            contentDescription = stringResource(R.string.b9_shell_cd_queue),
                            tint = RoonColors.TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ZoneSelectorPill(
    isPhoneZone: Boolean,
    zoneName: String?,
    roundedPill: Boolean = false,
    onClick: () -> Unit
) {
    val shape = if (roundedPill) RoundedCornerShape(999.dp) else RoundedCornerShape(8.dp)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(RoonColors.Surface)
            .border(
                width = 1.dp,
                color = if (isPhoneZone) RoonColors.TunnelCyan.copy(alpha = 0.65f) else RoonColors.Hairline,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = if (roundedPill) 10.dp else 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (isPhoneZone) TrmIcons.Smartphone else TrmIcons.Speaker,
            contentDescription = if (isPhoneZone) {
                stringResource(R.string.main_cd_playing_on_phone)
            } else {
                stringResource(R.string.main_choose_zone)
            },
            tint = if (isPhoneZone) RoonColors.TunnelCyan else RoonColors.RoonGold,
            modifier = Modifier.size(13.dp)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = if (isPhoneZone) {
                stringResource(R.string.main_zone_this_phone)
            } else {
                zoneName?.take(14) ?: stringResource(R.string.main_zone_fallback)
            },
            color = RoonColors.TextPrimary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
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
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            color = RoonColors.TextPrimary
        )
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            Text(
                text = actionLabel,
                fontSize = 12.sp,
                color = RoonColors.RoonGold,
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

private fun formatCompactTime(totalSec: Int): String {
    val safe = totalSec.coerceAtLeast(0)
    val h = safe / 3600
    val m = (safe % 3600) / 60
    val s = safe % 60
    return if (h > 0) {
        "%d:%02d:%02d".format(h, m, s)
    } else {
        "%02d:%02d".format(m, s)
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
