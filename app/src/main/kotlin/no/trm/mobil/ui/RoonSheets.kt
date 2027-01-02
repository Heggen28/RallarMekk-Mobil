package no.trm.mobil.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import no.trm.mobil.R
import no.trm.mobil.core.TunnelState
import no.trm.mobil.lyrion.BoardTile
import no.trm.mobil.lyrion.ChapterItem
import no.trm.mobil.lyrion.LyrionFormatters
import no.trm.mobil.lyrion.LyrionPlayer
import no.trm.mobil.lyrion.MusicInfoBundle
import no.trm.mobil.lyrion.MusicInfoPart
import no.trm.mobil.lyrion.NowPlayingState
import no.trm.mobil.lyrion.NrkChannel
import no.trm.mobil.lyrion.NrkEpgEntry
import no.trm.mobil.lyrion.NrkPodcast
import no.trm.mobil.lyrion.OpmlItem
import no.trm.mobil.lyrion.SignalPathNode
import no.trm.mobil.player.PhonePlayerPhase
import no.trm.mobil.player.PhonePlayerStatus
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val MatteSheetColor = Color(0xFF15171C)
private val MatteCardColor = Color(0xFF191C23)
private val TabletPaneBgColor = Color(0xFF121419)
private val DarkOnGoldColor = Color(0xFF111215)

/**
 * Latest mounted controller reference so sheets invoked with legacy 3-arg or 7-arg signatures
 * from RoonMainScreen can still invoke interactive Pocket Casts, chapter seek, and NRK switcher actions.
 */
private var latestActiveController: RoonController? = null

/**
 * Compatibility alias for callers referencing Beta 9's responsive Now Playing sheet name.
 */
@Composable
fun RoonNowPlayingSheet(
    ui: RoonUiState,
    tunnelState: TunnelState,
    phonePlayerStatus: PhonePlayerStatus,
    controller: RoonController,
    deviceLayout: TrmDeviceLayout = TrmDeviceLayout.PHONE_PORTRAIT
) {
    RoonNowPlayingScreen(
        ui = ui,
        tunnelState = tunnelState,
        phonePlayerStatus = phonePlayerStatus,
        controller = controller,
        deviceLayout = deviceLayout
    )
}

@Composable
fun RoonNowPlayingScreen(
    ui: RoonUiState,
    tunnelState: TunnelState,
    phonePlayerStatus: PhonePlayerStatus,
    controller: RoonController,
    deviceLayout: TrmDeviceLayout = TrmDeviceLayout.PHONE_PORTRAIT
) {
    SideEffect {
        latestActiveController = controller
    }

    BackHandler {
        controller.setNowPlayingOpen(false)
    }

    val np = ui.nowPlaying
    val isPhoneZone = phonePlayerStatus.virtualMac.isNotBlank() &&
        ui.selectedMac.equals(phonePlayerStatus.virtualMac, ignoreCase = true)
    val isPlayingNow = np.mode == "play" || (isPhoneZone && phonePlayerStatus.phase == PhonePlayerPhase.PLAYING)
    val isSpokenWord = LyrionFormatters.isSpokenWordSource(np.source)
    val isRadio = np.isLive || np.source == "nrk_live"
    val zoneName = resolveActiveZoneName(ui = ui, phonePlayerStatus = phonePlayerStatus, isPhoneZone = isPhoneZone)
    val hasActiveMedia = !NowPlayingState.isIdleTitle(np.title)
    var showCoverContextSheet by remember { mutableStateOf(false) }
    val onCoverLongClick: (() -> Unit)? = if (hasActiveMedia) {
        { showCoverContextSheet = true }
    } else {
        null
    }

    if (showCoverContextSheet && hasActiveMedia) {
        NowPlayingCoverContextSheet(
            np = np,
            controller = controller,
            onDismiss = { showCoverContextSheet = false }
        )
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = RoonColors.Background
    ) {
        when (deviceLayout) {
            TrmDeviceLayout.PHONE_LANDSCAPE -> {
                NowPlayingPhoneLandscapeLayout(
                    ui = ui,
                    tunnelState = tunnelState,
                    isPhoneZone = isPhoneZone,
                    zoneName = zoneName,
                    isPlayingNow = isPlayingNow,
                    isRadio = isRadio,
                    isSpokenWord = isSpokenWord,
                    controller = controller,
                    onCoverLongClick = onCoverLongClick
                )
            }

            TrmDeviceLayout.TABLET_LANDSCAPE -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                ) {
                    NowPlayingTopBar(
                        ui = ui,
                        tunnelState = tunnelState,
                        isRadio = isRadio,
                        isSpokenWord = isSpokenWord,
                        controller = controller
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(24.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(0.52f)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.Center
                        ) {
                            NowPlayingPortraitContent(
                                ui = ui,
                                isPhoneZone = isPhoneZone,
                                zoneName = zoneName,
                                isPlayingNow = isPlayingNow,
                                isRadio = isRadio,
                                isSpokenWord = isSpokenWord,
                                isTablet = true,
                                controller = controller,
                                onCoverLongClick = onCoverLongClick
                            )
                        }
                        NowPlayingTabletSidePane(
                            ui = ui,
                            isRadio = isRadio,
                            isSpokenWord = isSpokenWord,
                            controller = controller,
                            modifier = Modifier
                                .weight(0.48f)
                                .fillMaxHeight()
                        )
                    }
                }
            }

            TrmDeviceLayout.PHONE_PORTRAIT, TrmDeviceLayout.TABLET_PORTRAIT -> {
                val maxContentWidth = if (deviceLayout == TrmDeviceLayout.TABLET_PORTRAIT) 540.dp else 460.dp
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    NowPlayingTopBar(
                        ui = ui,
                        tunnelState = tunnelState,
                        isRadio = isRadio,
                        isSpokenWord = isSpokenWord,
                        controller = controller
                    )
                    Box(
                        modifier = Modifier
                            .widthIn(max = maxContentWidth)
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        NowPlayingPortraitContent(
                            ui = ui,
                            isPhoneZone = isPhoneZone,
                            zoneName = zoneName,
                            isPlayingNow = isPlayingNow,
                            isRadio = isRadio,
                            isSpokenWord = isSpokenWord,
                            isTablet = deviceLayout.isTablet,
                            controller = controller,
                            onCoverLongClick = onCoverLongClick
                        )
                    }
                }
            }
        }
    }
}

/**
 * Persistent embedded right-hand Now Playing & Play Queue panel for TABLET_LANDSCAPE.
 */
@Composable
fun RoonTabletEmbeddedNowPlayingPane(
    ui: RoonUiState,
    tunnelState: TunnelState,
    phonePlayerStatus: PhonePlayerStatus,
    controller: RoonController,
    modifier: Modifier = Modifier
) {
    SideEffect {
        latestActiveController = controller
    }

    val np = ui.nowPlaying
    val isPhoneZone = phonePlayerStatus.virtualMac.isNotBlank() &&
        ui.selectedMac.equals(phonePlayerStatus.virtualMac, ignoreCase = true)
    val isPlayingNow = np.mode == "play" || (isPhoneZone && phonePlayerStatus.phase == PhonePlayerPhase.PLAYING)
    val isSpokenWord = LyrionFormatters.isSpokenWordSource(np.source)
    val isRadio = np.isLive || np.source == "nrk_live"
    val hasTrack = np.mode != "stop" || !NowPlayingState.isIdleTitle(np.title)
    val connected = tunnelState is TunnelState.ConnectedLan || tunnelState is TunnelState.ConnectedSsh

    val displayTitle = when {
        np.isLiveRadioSong && np.liveSongTitle.isNotBlank() -> np.liveSongTitle
        NowPlayingState.isIdleTitle(np.title) -> stringResource(R.string.models_nothing_playing)
        else -> np.title
    }
    val displayArtist = when {
        np.isLiveRadioSong && np.liveSongArtist.isNotBlank() -> np.liveSongArtist
        isRadio -> listOfNotNull(
            np.channelName.takeIf { it.isNotBlank() },
            np.epgShowTitle.takeIf { it.isNotBlank() }
        ).joinToString(" · ").ifBlank { np.subtitle.ifBlank { np.badge } }
        isSpokenWord -> np.podcastTitle.ifBlank { np.artist.ifBlank { np.subtitle } }
        else -> np.artist.ifBlank { np.subtitle }
    }
    val compactFormat = formatCompactHiFiLabel(np)
    val glowColor = resolveSourceGlowColor(np = np, isRadio = isRadio, isSpokenWord = isSpokenWord)
    val hasActiveMedia = !NowPlayingState.isIdleTitle(np.title)

    var showChaptersMode by remember(np.chapters.size) { mutableStateOf(false) }
    var showCoverContextSheet by remember { mutableStateOf(false) }

    if (showCoverContextSheet && hasActiveMedia) {
        NowPlayingCoverContextSheet(
            np = np,
            controller = controller,
            onDismiss = { showCoverContextSheet = false }
        )
    }

    Column(
        modifier = modifier
            .background(TabletPaneBgColor)
    ) {
        // Panel header: "Spiller nå" + More (⋯) + Expand full-screen icon
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 8.dp, top = 8.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.sheets_now_playing),
                color = RoonColors.TextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = { controller.openNowPlayingMoreSheet() },
                modifier = Modifier.size(34.dp)
            ) {
                HorizontalMoreDotsIcon(
                    tint = RoonColors.TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(
                onClick = { controller.setNowPlayingOpen(true) },
                modifier = Modifier.size(34.dp)
            ) {
                ExpandFullScreenIcon(
                    tint = RoonColors.TextSecondary,
                    modifier = Modifier.size(16.dp),
                    contentDescription = stringResource(R.string.b9_sheets_expand_now_playing)
                )
            }
        }

        HorizontalDivider(color = RoonColors.Hairline, thickness = 1.dp)

        // Compact horizontal Now Playing card
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AmbientGlowArtwork(
                imagePath = np.artworkPath,
                fallbackImagePath = np.fallbackArtworkPath,
                fallbackText = np.badge,
                glowColor = glowColor,
                cornerRadiusDp = 10,
                glowAlpha = 0.20f,
                onClick = { controller.setNowPlayingOpen(true) },
                onLongClick = if (hasActiveMedia) {
                    { showCoverContextSheet = true }
                } else {
                    null
                },
                modifier = Modifier.size(92.dp)
            )

            Spacer(Modifier.width(16.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = displayTitle,
                    fontFamily = FontFamily.Serif,
                    fontSize = 20.sp,
                    lineHeight = 25.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = RoonColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .then(if (hasTrack) Modifier.clickable { controller.onNowPlayingTitleClick() } else Modifier)
                )

                if (displayArtist.isNotBlank()) {
                    Text(
                        text = displayArtist,
                        color = if (np.isLiveRadioSong || !isRadio) RoonColors.TextSecondary else RoonColors.NrkBlue,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .then(if (hasTrack) Modifier.clickable { controller.onNowPlayingArtistClick() } else Modifier)
                    )
                }

                // Compact Hi-Fi format / Signal Path pill
                Row(
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(MatteCardColor)
                        .border(1.dp, RoonColors.Hairline, RoundedCornerShape(6.dp))
                        .clickable { controller.setSignalPathOpen(true) }
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (connected) RoonColors.RoonGold else RoonColors.TextMuted)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = compactFormat,
                        color = RoonColors.TextSecondary,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                }

                // Inline transport row: ⏮ [40.dp GOLD ⏸/▶] ⏭   🔁 ☰
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            when {
                                isRadio -> controller.seekLiveLag((np.lagSec + 30).coerceAtMost(10_590))
                                isSpokenWord -> controller.jumpChapterDelta(-1)
                                else -> controller.skipTrack(-1)
                            }
                        },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = TrmIcons.SkipPrevious,
                            contentDescription = stringResource(R.string.sheets_previous),
                            tint = RoonColors.TextPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Spacer(Modifier.width(6.dp))

                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(RoonColors.RoonGold)
                            .clickable { controller.togglePlayPause() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isPlayingNow) TrmIcons.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isPlayingNow) {
                                stringResource(R.string.sheets_pause)
                            } else {
                                stringResource(R.string.sheets_play)
                            },
                            tint = DarkOnGoldColor,
                            modifier = Modifier.size(21.dp)
                        )
                    }

                    Spacer(Modifier.width(6.dp))

                    IconButton(
                        onClick = {
                            when {
                                isRadio -> controller.seekLiveLag((np.lagSec - 30).coerceAtLeast(0))
                                isSpokenWord -> controller.jumpChapterDelta(1)
                                else -> controller.skipTrack(1)
                            }
                        },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = TrmIcons.SkipNext,
                            contentDescription = stringResource(R.string.sheets_next),
                            tint = RoonColors.TextPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Spacer(Modifier.weight(1f))

                    if (!isRadio && !isSpokenWord) {
                        IconButton(
                            onClick = { controller.toggleRepeat() },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = if (np.repeatMode == 1) TrmIcons.RepeatOne else TrmIcons.Repeat,
                                contentDescription = stringResource(R.string.b9_sheets_repeat),
                                tint = if (np.repeatMode != 0) RoonColors.RoonGold else RoonColors.TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            if (np.chapters.isNotEmpty() && isSpokenWord) {
                                showChaptersMode = !showChaptersMode
                            } else {
                                controller.setQueueSheetOpen(true)
                            }
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = if (showChaptersMode) TrmIcons.MenuBook else TrmIcons.QueueMusic,
                            contentDescription = stringResource(R.string.b9_sheets_queue_tab),
                            tint = RoonColors.RoonGold,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = RoonColors.Hairline, thickness = 1.dp)

        // Queue / Chapters section header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showChaptersMode && np.chapters.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.b9_sheets_chapters_tab),
                    color = RoonColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            } else {
                Text(
                    text = stringResource(R.string.b9_sheets_tablet_queue_title),
                    color = RoonColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.b9_sheets_tablet_queue_up_next),
                    color = RoonColors.TextMuted,
                    fontSize = 13.sp
                )
            }

            Spacer(Modifier.weight(1f))

            if (np.chapters.isNotEmpty()) {
                Text(
                    text = if (showChaptersMode) {
                        stringResource(R.string.b9_sheets_queue_tab)
                    } else {
                        stringResource(R.string.b9_sheets_chapters_tab)
                    },
                    color = RoonColors.RoonGold,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { showChaptersMode = !showChaptersMode }
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                )
            }

            if (!showChaptersMode && np.queueTracks.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.b9_sheets_clear_queue),
                    color = RoonColors.TextMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { controller.clearQueue() }
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                )
            }
        }

        if (showChaptersMode && np.chapters.isNotEmpty()) {
            InlineChaptersList(
                chapters = np.chapters,
                posSec = np.posSec,
                durationSec = np.durationSec,
                accentColor = RoonColors.RoonGold,
                onSeekChapter = { controller.seekTo(it.startSec) },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 18.dp)
            )
        } else {
            TabletInteractiveQueueList(
                ui = ui,
                controller = controller,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
        }
    }
}

@Composable
private fun NowPlayingTopBar(
    ui: RoonUiState,
    tunnelState: TunnelState,
    isRadio: Boolean,
    isSpokenWord: Boolean,
    controller: RoonController
) {
    val np = ui.nowPlaying
    val sleepSec = np.sleepSecondsRemaining
    val connected = tunnelState is TunnelState.ConnectedLan || tunnelState is TunnelState.ConnectedSsh

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = { controller.setNowPlayingOpen(false) }) {
            Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = stringResource(R.string.sheets_close_now_playing),
                tint = RoonColors.TextPrimary,
                modifier = Modifier.size(26.dp)
            )
        }

        // Center pill: filled colored source pill for Spoken Word; Signal Path format pill for Music & NRK Live
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.Center
        ) {
            if (isSpokenWord) {
                val pillColor = resolveSpokenWordAccent(np.source)
                val pillLabel = when (np.source) {
                    "storytel" -> stringResource(R.string.b9_sheets_source_storytel)
                    "nrk_prog" -> stringResource(R.string.b9_sheets_source_nrk_podcast)
                    "podcast" -> np.badge.ifBlank { stringResource(R.string.tabs_pocket_podcasts) }
                    else -> stringResource(R.string.b9_sheets_source_pocket)
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(pillColor)
                        .clickable { controller.openCurrentPodcastOrChannelPage() }
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = pillLabel,
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            } else {
                val shortFormat = if (isRadio) {
                    np.audioFormatLabel.takeIf { it.isNotBlank() }?.let { formatCompactHiFiLabel(np) }
                        ?: stringResource(R.string.b9_sheets_source_nrk_live)
                } else {
                    formatCompactHiFiLabel(np)
                }
                val dotColor = when {
                    !connected -> RoonColors.TextMuted
                    isRadio -> RoonColors.NrkBlue
                    else -> RoonColors.RoonGold
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(RoonColors.Surface)
                        .border(1.dp, RoonColors.Hairline, RoundedCornerShape(999.dp))
                        .clickable { controller.setSignalPathOpen(true) }
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = stringResource(R.string.b9_sheets_format_and_signal_path, shortFormat),
                        color = RoonColors.TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        SleepTimerTopAction(
            sleepSecondsRemaining = sleepSec,
            onClick = { controller.openSleepTimerSheet() }
        )

        IconButton(onClick = { controller.openNowPlayingMoreSheet() }) {
            Icon(
                imageVector = Icons.Default.MoreVert,
                contentDescription = stringResource(R.string.b9_sheets_more_options),
                tint = RoonColors.TextPrimary
            )
        }
    }
}

@Composable
private fun SleepTimerTopAction(
    sleepSecondsRemaining: Int,
    onClick: () -> Unit
) {
    val active = sleepSecondsRemaining > 0
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (active) RoonColors.SurfaceElevated else Color.Transparent)
            .then(
                if (active) {
                    Modifier.border(1.dp, RoonColors.RoonGold.copy(alpha = 0.65f), RoundedCornerShape(999.dp))
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick)
            .padding(horizontal = if (active) 9.dp else 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = TrmIcons.Bedtime,
            contentDescription = stringResource(R.string.b9_sheets_sleep_timer),
            tint = if (active) RoonColors.RoonGold else RoonColors.TextSecondary,
            modifier = Modifier.size(19.dp)
        )
        if (active) {
            Spacer(Modifier.width(4.dp))
            Text(
                text = formatSleepShort(sleepSecondsRemaining),
                color = RoonColors.RoonGold,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun NowPlayingPortraitContent(
    ui: RoonUiState,
    isPhoneZone: Boolean,
    zoneName: String,
    isPlayingNow: Boolean,
    isRadio: Boolean,
    isSpokenWord: Boolean,
    isTablet: Boolean,
    controller: RoonController,
    onCoverLongClick: (() -> Unit)? = null
) {
    val np = ui.nowPlaying
    val glowColor = resolveSourceGlowColor(np = np, isRadio = isRadio, isSpokenWord = isSpokenWord)
    val maxArtSize = if (isTablet) 360.dp else 326.dp

    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(Modifier.height(4.dp))

            AmbientGlowArtwork(
                imagePath = np.artworkPath,
                fallbackImagePath = np.fallbackArtworkPath,
                fallbackText = np.badge,
                glowColor = glowColor,
                cornerRadiusDp = if (isSpokenWord || isRadio) 16 else 14,
                onLongClick = onCoverLongClick,
                modifier = Modifier
                    .widthIn(max = maxArtSize)
                    .fillMaxWidth(if (isSpokenWord || isRadio) 0.80f else 0.88f)
                    .aspectRatio(1f)
            )

            Spacer(Modifier.height(20.dp))

            when {
                isRadio -> {
                    NrkLiveMetadataAndTransport(
                        ui = ui,
                        isPlayingNow = isPlayingNow,
                        controller = controller
                    )
                }

                isSpokenWord -> {
                    SpokenWordMetadataAndTransport(
                        ui = ui,
                        isPlayingNow = isPlayingNow,
                        controller = controller
                    )
                }

                else -> {
                    MusicEditorialMetadataBlock(
                        np = np,
                        controller = controller
                    )
                    UndoSeekBanner(ui = ui, controller = controller)
                    Spacer(Modifier.height(14.dp))
                    MusicEditorialTransportBlock(
                        ui = ui,
                        isPlayingNow = isPlayingNow,
                        playButtonSize = 64.dp,
                        controller = controller
                    )
                    Spacer(Modifier.height(18.dp))
                    MusicBottomCornerPills(
                        np = np,
                        isPhoneZone = isPhoneZone,
                        zoneName = zoneName,
                        queueFirst = false,
                        controller = controller
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
        }

        // Docked bottom bars for Spoken Word & NRK Direkte
        when {
            isSpokenWord -> {
                SpokenWordBottomDock(
                    np = np,
                    controller = controller
                )
            }

            isRadio -> {
                NrkLiveBottomDock(
                    np = np,
                    controller = controller
                )
            }
        }
    }
}

@Composable
private fun NowPlayingPhoneLandscapeLayout(
    ui: RoonUiState,
    tunnelState: TunnelState,
    isPhoneZone: Boolean,
    zoneName: String,
    isPlayingNow: Boolean,
    isRadio: Boolean,
    isSpokenWord: Boolean,
    controller: RoonController,
    onCoverLongClick: (() -> Unit)? = null
) {
    val np = ui.nowPlaying
    val connected = tunnelState is TunnelState.ConnectedLan || tunnelState is TunnelState.ConnectedSsh
    val glowColor = resolveSourceGlowColor(np = np, isRadio = isRadio, isSpokenWord = isSpokenWord)

    Row(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left column: Rounded cover + compact format / source pill directly below
        Column(
            modifier = Modifier
                .weight(0.42f)
                .fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            AmbientGlowArtwork(
                imagePath = np.artworkPath,
                fallbackImagePath = np.fallbackArtworkPath,
                fallbackText = np.badge,
                glowColor = glowColor,
                cornerRadiusDp = 14,
                onLongClick = onCoverLongClick,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .widthIn(max = 228.dp)
                    .aspectRatio(1f)
            )

            Spacer(Modifier.height(10.dp))

            if (isSpokenWord) {
                val pillColor = resolveSpokenWordAccent(np.source)
                val pillLabel = when (np.source) {
                    "storytel" -> stringResource(R.string.b9_sheets_source_storytel)
                    "nrk_prog" -> stringResource(R.string.b9_sheets_source_nrk_podcast)
                    "podcast" -> np.badge.ifBlank { stringResource(R.string.tabs_pocket_podcasts) }
                    else -> stringResource(R.string.b9_sheets_source_pocket)
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(pillColor)
                        .clickable { controller.openCurrentPodcastOrChannelPage() }
                        .padding(horizontal = 14.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = pillLabel,
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(RoonColors.Surface)
                        .border(1.dp, RoonColors.Hairline, RoundedCornerShape(999.dp))
                        .clickable { controller.setSignalPathOpen(true) }
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    !connected -> RoonColors.TextMuted
                                    isRadio -> RoonColors.NrkBlue
                                    else -> RoonColors.RoonGold
                                }
                            )
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = formatCompactHiFiLabel(np),
                        color = RoonColors.TextSecondary,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }

        // Right column: Top actions (⌄ left, 🌙 + ⋮ right), metadata, timeline, transport, bottom pills
        Column(
            modifier = Modifier
                .weight(0.58f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { controller.setNowPlayingOpen(false) },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.sheets_close_now_playing),
                        tint = RoonColors.TextSecondary
                    )
                }
                Spacer(Modifier.weight(1f))
                SleepTimerTopAction(
                    sleepSecondsRemaining = np.sleepSecondsRemaining,
                    onClick = { controller.openSleepTimerSheet() }
                )
                IconButton(
                    onClick = { controller.openNowPlayingMoreSheet() },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = stringResource(R.string.b9_sheets_more_options),
                        tint = RoonColors.TextPrimary
                    )
                }
            }

            when {
                isRadio -> {
                    NrkLiveMetadataAndTransport(
                        ui = ui,
                        isPlayingNow = isPlayingNow,
                        compactLandscape = true,
                        controller = controller
                    )
                    NrkLiveBottomDock(
                        np = np,
                        compact = true,
                        controller = controller
                    )
                }

                isSpokenWord -> {
                    SpokenWordMetadataAndTransport(
                        ui = ui,
                        isPlayingNow = isPlayingNow,
                        compactLandscape = true,
                        controller = controller
                    )
                    SpokenWordBottomDock(
                        np = np,
                        compact = true,
                        controller = controller
                    )
                }

                else -> {
                    MusicEditorialMetadataBlock(
                        np = np,
                        compact = true,
                        controller = controller
                    )
                    UndoSeekBanner(ui = ui, controller = controller)
                    MusicEditorialTransportBlock(
                        ui = ui,
                        isPlayingNow = isPlayingNow,
                        playButtonSize = 54.dp,
                        controller = controller
                    )
                    MusicBottomCornerPills(
                        np = np,
                        isPhoneZone = isPhoneZone,
                        zoneName = zoneName,
                        queueFirst = true,
                        controller = controller
                    )
                }
            }
        }
    }
}

// ============================================================================
// 1. Music Now Playing — Editorial Metadata, Gold Scrubber, 5-Icon Transport & Corner Pills
// ============================================================================

@Composable
private fun MusicEditorialMetadataBlock(
    np: NowPlayingState,
    compact: Boolean = false,
    controller: RoonController
) {
    val hasTrack = np.mode != "stop" || !NowPlayingState.isIdleTitle(np.title)
    val isLiveRadioSong = np.source == "music" && np.isLiveRadioSong

    val primaryTitle = when {
        isLiveRadioSong && np.liveSongTitle.isNotBlank() -> np.liveSongTitle
        NowPlayingState.isIdleTitle(np.title) -> stringResource(R.string.models_nothing_playing)
        else -> np.title
    }
    val artistText = when {
        isLiveRadioSong && np.liveSongArtist.isNotBlank() -> np.liveSongArtist
        else -> np.artist.ifBlank { np.subtitle }
    }
    val albumOrShowText = when {
        isLiveRadioSong -> np.epgShowTitle.ifBlank { np.album }
        else -> np.album.takeIf { it.isNotBlank() && !it.equals(artistText, ignoreCase = true) }.orEmpty()
    }
    val activeChapter = LyrionFormatters.findCurrentChapter(np.chapters, np.posSec)

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.Start
    ) {
        // Preserve clear station header chip when an internet radio station (e.g. Radio Paradise) plays a song
        if (isLiveRadioSong) {
            val channelLabel = np.channelName.ifBlank { np.subtitle.ifBlank { np.badge } }
            if (channelLabel.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .padding(bottom = 4.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(RoonColors.Surface)
                        .border(1.dp, RoonColors.Hairline, RoundedCornerShape(999.dp))
                        .clickable { controller.onNowPlayingTitleClick() }
                        .padding(horizontal = 10.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = TrmIcons.Radio,
                        contentDescription = null,
                        tint = RoonColors.RoonGold,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = channelLabel,
                        color = RoonColors.RoonGold,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Top Row: Left-aligned clickable Serif title + Favorite heart IconButton on right
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = primaryTitle,
                fontFamily = FontFamily.Serif,
                fontSize = if (compact) 22.sp else 24.sp,
                lineHeight = if (compact) 27.sp else 30.sp,
                fontWeight = FontWeight.SemiBold,
                color = RoonColors.TextPrimary,
                maxLines = if (compact) 1 else 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(6.dp))
                    .then(if (hasTrack) Modifier.clickable { controller.onNowPlayingTitleClick() } else Modifier)
            )
            Spacer(Modifier.width(8.dp))
            IconButton(
                onClick = { controller.toggleFavorite() },
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = if (np.isFavorite) TrmIcons.Favorite else TrmIcons.FavoriteBorder,
                    contentDescription = if (np.isFavorite) {
                        stringResource(R.string.b9_sheets_unfavorite)
                    } else {
                        stringResource(R.string.b9_sheets_favorite)
                    },
                    tint = if (np.isFavorite) RoonColors.RoonGold else RoonColors.TextSecondary,
                    modifier = Modifier.size(23.dp)
                )
            }
        }

        // Directly underneath: clickable Artist in RoonGold + " · " + clickable Album in TextSecondary
        if (artistText.isNotBlank() || albumOrShowText.isNotBlank()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (artistText.isNotBlank()) {
                    Text(
                        text = artistText,
                        color = RoonColors.RoonGold,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .clip(RoundedCornerShape(4.dp))
                            .then(if (hasTrack) Modifier.clickable { controller.onNowPlayingArtistClick() } else Modifier)
                    )
                }
                if (artistText.isNotBlank() && albumOrShowText.isNotBlank()) {
                    Text(
                        text = " · ",
                        color = RoonColors.TextMuted,
                        fontSize = 15.sp
                    )
                }
                if (albumOrShowText.isNotBlank()) {
                    Text(
                        text = albumOrShowText,
                        color = RoonColors.TextSecondary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .clip(RoundedCornerShape(4.dp))
                            .then(if (hasTrack) Modifier.clickable { controller.onNowPlayingTitleClick() } else Modifier)
                    )
                }
            }
        }

        if (activeChapter != null && activeChapter.title.isNotBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = activeChapter.title,
                color = RoonColors.TextMuted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .clickable { controller.setChaptersOpen(true) }
            )
        }
    }
}

@Composable
private fun MusicEditorialTransportBlock(
    ui: RoonUiState,
    isPlayingNow: Boolean,
    playButtonSize: Dp,
    controller: RoonController
) {
    val np = ui.nowPlaying
    val dur = np.durationSec.coerceAtLeast(0)
    var dragging by remember { mutableStateOf(false) }
    var dragVal by remember(np.posSec) { mutableFloatStateOf(np.posSec.toFloat()) }

    Column(
        modifier = Modifier.fillMaxWidth()
    ) {
        if (dur > 0) {
            Slider(
                value = if (dragging) dragVal else np.posSec.toFloat().coerceIn(0f, dur.toFloat()),
                onValueChange = {
                    dragging = true
                    dragVal = it
                },
                onValueChangeFinished = {
                    dragging = false
                    controller.seekTo(dragVal.toInt())
                },
                valueRange = 0f..dur.toFloat(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp),
                colors = SliderDefaults.colors(
                    thumbColor = RoonColors.RoonGold,
                    activeTrackColor = RoonColors.RoonGold,
                    inactiveTrackColor = RoonColors.Hairline
                )
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = LyrionFormatters.formatHms(if (dragging) dragVal.toInt() else np.posSec),
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    color = RoonColors.TextMuted
                )
                Text(
                    text = LyrionFormatters.formatHms(dur),
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    color = RoonColors.TextMuted
                )
            }
        } else {
            LinearProgressIndicator(
                progress = { if (isPlayingNow) 1f else 0f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(999.dp)),
                color = RoonColors.RoonGold,
                trackColor = RoonColors.Hairline
            )
            if (np.posSec > 0) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = LyrionFormatters.formatHms(np.posSec),
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    color = RoonColors.TextMuted
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // Single clean 5-icon transport row: [Shuffle] [Prev] [Gold Play/Pause] [Next] [Repeat]
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { controller.toggleShuffle() },
                modifier = Modifier.size(42.dp)
            ) {
                Icon(
                    imageVector = TrmIcons.Shuffle,
                    contentDescription = if (np.shuffleMode != 0) {
                        stringResource(R.string.b9_sheets_shuffle_on)
                    } else {
                        stringResource(R.string.b9_sheets_shuffle)
                    },
                    tint = if (np.shuffleMode != 0) RoonColors.RoonGold else RoonColors.TextSecondary,
                    modifier = Modifier.size(22.dp)
                )
            }

            IconButton(
                onClick = { controller.skipTrack(-1) },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = TrmIcons.SkipPrevious,
                    contentDescription = stringResource(R.string.sheets_previous),
                    tint = RoonColors.TextPrimary,
                    modifier = Modifier.size(32.dp)
                )
            }

            Box(
                modifier = Modifier
                    .size(playButtonSize)
                    .clip(CircleShape)
                    .background(RoonColors.RoonGold)
                    .clickable { controller.togglePlayPause() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPlayingNow) TrmIcons.Pause else Icons.Default.PlayArrow,
                    contentDescription = stringResource(R.string.sheets_play_pause),
                    tint = DarkOnGoldColor,
                    modifier = Modifier.size(playButtonSize * 0.48f)
                )
            }

            IconButton(
                onClick = { controller.skipTrack(1) },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = TrmIcons.SkipNext,
                    contentDescription = stringResource(R.string.sheets_next),
                    tint = RoonColors.TextPrimary,
                    modifier = Modifier.size(32.dp)
                )
            }

            IconButton(
                onClick = { controller.toggleRepeat() },
                modifier = Modifier.size(42.dp)
            ) {
                Icon(
                    imageVector = if (np.repeatMode == 1) TrmIcons.RepeatOne else TrmIcons.Repeat,
                    contentDescription = when (np.repeatMode) {
                        1 -> stringResource(R.string.b9_sheets_repeat_one)
                        2 -> stringResource(R.string.b9_sheets_repeat_all)
                        else -> stringResource(R.string.b9_sheets_repeat)
                    },
                    tint = if (np.repeatMode != 0) RoonColors.RoonGold else RoonColors.TextSecondary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun MusicBottomCornerPills(
    np: NowPlayingState,
    isPhoneZone: Boolean,
    zoneName: String,
    queueFirst: Boolean,
    controller: RoonController
) {
    val queueLabel = when {
        np.queueTotal > 0 && np.queueIndex > 0 -> stringResource(
            R.string.b9_sheets_queue_index_total,
            np.queueIndex,
            np.queueTotal
        )
        np.queueTotal > 0 -> stringResource(R.string.b9_sheets_queue_count_short, np.queueTotal)
        else -> stringResource(R.string.b9_sheets_queue_tab)
    }
    val zoneLabel = if (queueFirst) {
        stringResource(R.string.b9_sheets_volume_and_zone, np.volume, zoneName)
    } else {
        stringResource(R.string.b9_sheets_zone_and_volume, zoneName, np.volume)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (queueFirst) {
            BottomCornerPill(
                icon = TrmIcons.QueueMusic,
                iconTint = RoonColors.TextSecondary,
                label = queueLabel,
                onClick = { controller.setQueueSheetOpen(true) }
            )
            Spacer(Modifier.width(10.dp))
            BottomCornerPill(
                icon = if (isPhoneZone) TrmIcons.Smartphone else TrmIcons.Speaker,
                iconTint = if (isPhoneZone) RoonColors.TunnelCyan else RoonColors.TextSecondary,
                label = zoneLabel,
                onClick = { controller.setZoneSheetOpen(true) }
            )
        } else {
            BottomCornerPill(
                icon = if (isPhoneZone) TrmIcons.Smartphone else TrmIcons.Speaker,
                iconTint = if (isPhoneZone) RoonColors.TunnelCyan else RoonColors.TextSecondary,
                label = zoneLabel,
                onClick = { controller.setZoneSheetOpen(true) }
            )
            Spacer(Modifier.width(10.dp))
            BottomCornerPill(
                icon = TrmIcons.QueueMusic,
                iconTint = RoonColors.TextSecondary,
                label = queueLabel,
                onClick = { controller.setQueueSheetOpen(true) }
            )
        }
    }
}

@Composable
private fun BottomCornerPill(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .widthIn(max = 200.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(RoonColors.Surface)
            .border(1.dp, RoonColors.Hairline, RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(15.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            color = RoonColors.TextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

// ============================================================================
// 2. Spoken Word Now Playing — Waveform Ruler, Circular Seek & Docked Action Bar
// ============================================================================

@Composable
private fun SpokenWordMetadataAndTransport(
    ui: RoonUiState,
    isPlayingNow: Boolean,
    compactLandscape: Boolean = false,
    controller: RoonController
) {
    val np = ui.nowPlaying
    val hasTrack = np.mode != "stop" || !NowPlayingState.isIdleTitle(np.title)
    val accent = resolveSpokenWordAccent(np.source)
    val dur = np.durationSec.coerceAtLeast(0)

    val displayTitle = if (NowPlayingState.isIdleTitle(np.title)) {
        stringResource(R.string.models_nothing_playing)
    } else {
        np.title
    }
    val seriesTitle = if (np.source == "storytel") {
        np.artist.ifBlank { np.album.ifBlank { np.subtitle } }
    } else {
        np.podcastTitle.ifBlank { np.album.ifBlank { np.subtitle } }
    }
    val distinctSongArtist = when {
        np.isLiveRadioSong && np.liveSongArtist.isNotBlank() -> np.liveSongArtist
        np.source != "storytel" &&
            np.artist.isNotBlank() &&
            !np.artist.equals(seriesTitle, ignoreCase = true) &&
            !np.artist.equals(np.subtitle, ignoreCase = true) -> np.artist
        else -> ""
    }

    val activeChapter = LyrionFormatters.findCurrentChapter(np.chapters, np.posSec)
    val chapterIdx = if (activeChapter != null) np.chapters.indexOf(activeChapter) + 1 else 0
    val chapterLabel = when {
        activeChapter != null && activeChapter.title.isNotBlank() -> activeChapter.title
        chapterIdx > 0 -> stringResource(R.string.b9_sheets_chapter_short, chapterIdx)
        else -> null
    }

    var draggingCoarse by remember { mutableStateOf(false) }
    var coarseVal by remember(np.posSec) { mutableFloatStateOf(np.posSec.toFloat()) }
    var fineScrubActive by remember { mutableStateOf(false) }
    var fineScrubPos by remember { mutableFloatStateOf(0f) }

    val effectivePosSec = when {
        draggingCoarse -> coarseVal.roundToInt()
        fineScrubActive -> fineScrubPos.roundToInt()
        else -> np.posSec
    }.coerceIn(0, dur.coerceAtLeast(1))

    val remainingText = if (dur > 0) {
        LyrionFormatters.formatRemaining(effectivePosSec, dur).takeIf { it.isNotBlank() }
    } else {
        null
    }
    val subStatusLine = listOfNotNull(chapterLabel, remainingText).joinToString(" · ")

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Centered Serif title
        Text(
            text = displayTitle,
            fontFamily = FontFamily.Serif,
            fontSize = if (compactLandscape) 20.sp else 23.sp,
            lineHeight = if (compactLandscape) 25.sp else 29.sp,
            fontWeight = FontWeight.SemiBold,
            color = RoonColors.TextPrimary,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .then(if (hasTrack) Modifier.clickable { controller.onNowPlayingTitleClick() } else Modifier)
                .padding(horizontal = 6.dp, vertical = 2.dp)
        )

        // Always-visible clickable series / author subtitle
        Spacer(Modifier.height(3.dp))
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .clickable { controller.openCurrentPodcastOrChannelPage() }
                .padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = seriesTitle.ifBlank { stringResource(R.string.b9_sheets_go_to_series) },
                color = RoonColors.TextSecondary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Icon(
                imageVector = TrmIcons.ChevronRight,
                contentDescription = null,
                tint = RoonColors.TextMuted,
                modifier = Modifier.size(15.dp)
            )
        }

        // Active chapter + remaining time ("Kap. X · Y min igjen")
        if (subStatusLine.isNotBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = subStatusLine,
                color = RoonColors.TextMuted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .then(
                        if (np.chapters.isNotEmpty()) {
                            Modifier.clickable { controller.openNowPlayingShowNotes() }
                        } else {
                            Modifier
                        }
                    )
                    .padding(horizontal = 6.dp, vertical = 1.dp)
            )
        }

        // Distinct gold artist chip when music plays inside a spoken-word programme
        if (distinctSongArtist.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(RoonColors.Surface)
                    .border(1.dp, RoonColors.RoonGold.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
                    .clickable { controller.onNowPlayingArtistClick() }
                    .padding(horizontal = 10.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = distinctSongArtist,
                    color = RoonColors.RoonGold,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Icon(
                    imageVector = TrmIcons.ChevronRight,
                    contentDescription = stringResource(R.string.b9_sheets_go_to_artist),
                    tint = RoonColors.RoonGold,
                    modifier = Modifier.size(14.dp)
                )
            }
        }

        UndoSeekBanner(ui = ui, controller = controller)

        Spacer(Modifier.height(if (compactLandscape) 8.dp else 14.dp))

        if (dur > 0) {
            Slider(
                value = effectivePosSec.toFloat().coerceIn(0f, dur.toFloat()),
                onValueChange = {
                    draggingCoarse = true
                    coarseVal = it
                },
                onValueChangeFinished = {
                    draggingCoarse = false
                    controller.seekTo(coarseVal.roundToInt())
                },
                valueRange = 0f..dur.toFloat(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp),
                colors = SliderDefaults.colors(
                    thumbColor = accent,
                    activeTrackColor = accent,
                    inactiveTrackColor = RoonColors.Hairline
                )
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = LyrionFormatters.formatHms(effectivePosSec),
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    color = if (fineScrubActive) accent else RoonColors.TextSecondary
                )
                Text(
                    text = LyrionFormatters.formatHms(dur),
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    color = RoonColors.TextSecondary
                )
            }

            Spacer(Modifier.height(if (compactLandscape) 4.dp else 8.dp))

            // Canvas fine-tick waveform ruler directly underneath timestamps (horizontal drag = fine scrub)
            SpokenWordWaveformRuler(
                seedKey = np.pocketEpisodeUuid.ifBlank { np.storytelBookId.ifBlank { np.title } },
                progress = (effectivePosSec.toFloat() / dur.toFloat()).coerceIn(0f, 1f),
                accentColor = accent,
                onFineDragStart = {
                    fineScrubActive = true
                    fineScrubPos = np.posSec.toFloat()
                },
                onFineDragDeltaSec = { deltaSec ->
                    fineScrubPos = (fineScrubPos + deltaSec).coerceIn(0f, dur.toFloat())
                },
                onFineDragEnd = {
                    val target = fineScrubPos.roundToInt().coerceIn(0, dur)
                    fineScrubActive = false
                    controller.seekTo(target)
                },
                onFineDragCancel = {
                    fineScrubActive = false
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (compactLandscape) 20.dp else 26.dp)
            )
        }

        Spacer(Modifier.height(if (compactLandscape) 10.dp else 16.dp))

        // Transport row: [⏮] [44.dp circular -15s] [64.dp accent ⏸/▶] [44.dp circular +30s] [⏭]
        val mainPlaySize = if (compactLandscape) 54.dp else 64.dp
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { controller.jumpChapterDelta(-1) }) {
                Icon(
                    imageVector = TrmIcons.SkipPrevious,
                    contentDescription = if (np.chapters.isNotEmpty()) {
                        stringResource(R.string.sheets_prev_chapter)
                    } else {
                        stringResource(R.string.sheets_minus_5_min)
                    },
                    tint = RoonColors.TextPrimary,
                    modifier = Modifier.size(26.dp)
                )
            }

            CircularSeekButton(
                label = stringResource(R.string.sheets_minus_15s),
                clockwise = false,
                size = 44.dp,
                onClick = { controller.seekRelativeSeconds(-15) }
            )

            Box(
                modifier = Modifier
                    .size(mainPlaySize)
                    .clip(CircleShape)
                    .background(accent)
                    .clickable { controller.togglePlayPause() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPlayingNow) TrmIcons.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (isPlayingNow) {
                        stringResource(R.string.sheets_pause)
                    } else {
                        stringResource(R.string.sheets_play)
                    },
                    tint = Color.White,
                    modifier = Modifier.size(mainPlaySize * 0.48f)
                )
            }

            CircularSeekButton(
                label = stringResource(R.string.sheets_plus_30s),
                clockwise = true,
                size = 44.dp,
                onClick = { controller.seekRelativeSeconds(30) }
            )

            IconButton(onClick = { controller.jumpChapterDelta(1) }) {
                Icon(
                    imageVector = TrmIcons.SkipNext,
                    contentDescription = if (np.chapters.isNotEmpty()) {
                        stringResource(R.string.sheets_next_chapter)
                    } else {
                        stringResource(R.string.sheets_plus_5_min)
                    },
                    tint = RoonColors.TextPrimary,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }
}

@Composable
private fun SpokenWordWaveformRuler(
    seedKey: String,
    progress: Float,
    accentColor: Color,
    onFineDragStart: () -> Unit,
    onFineDragDeltaSec: (Float) -> Unit,
    onFineDragEnd: () -> Unit,
    onFineDragCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tickCount = 56
    val heights = remember(seedKey) {
        val hash = seedKey.hashCode()
        FloatArray(tickCount) { idx ->
            val phaseA = ((hash and 0xFF) * 0.07f) + idx * 0.63f
            val phaseB = (((hash ushr 8) and 0xFF) * 0.05f) + idx * 1.37f
            val pauseDip = if ((idx + (hash and 7)) % 10 == 0) 0.22f else 1f
            val raw = (0.48f + 0.30f * sin(phaseA) + 0.22f * cos(phaseB)) * pauseDip
            raw.coerceIn(0.18f, 1.0f)
        }
    }
    val unplayedColor = RoonColors.TextMuted.copy(alpha = 0.34f)
    val playedColor = accentColor.copy(alpha = 0.72f)
    val axisColor = RoonColors.Hairline.copy(alpha = 0.65f)

    // Keep the long-lived pointerInput coroutine pointed at the latest callbacks and state
    val latestOnStart by rememberUpdatedState(onFineDragStart)
    val latestOnDelta by rememberUpdatedState(onFineDragDeltaSec)
    val latestOnEnd by rememberUpdatedState(onFineDragEnd)
    val latestOnCancel by rememberUpdatedState(onFineDragCancel)

    Canvas(
        modifier = modifier.pointerInput(seedKey) {
            detectHorizontalDragGestures(
                onDragStart = { latestOnStart() },
                onDragEnd = { latestOnEnd() },
                onDragCancel = { latestOnCancel() },
                onHorizontalDrag = { change, dragAmount ->
                    change.consume()
                    val dpDelta = dragAmount / density
                    latestOnDelta(dpDelta * 0.45f)
                }
            )
        }
    ) {
        val w = size.width
        val h = size.height
        val cy = h / 2f
        val strokePx = 1.4.dp.toPx()

        drawLine(
            color = axisColor,
            start = Offset(0f, cy),
            end = Offset(w, cy),
            strokeWidth = 0.75.dp.toPx()
        )

        if (w <= 0f) return@Canvas
        val step = w / (tickCount - 1).coerceAtLeast(1)
        for (i in 0 until tickCount) {
            val x = i * step
            val frac = i.toFloat() / (tickCount - 1).coerceAtLeast(1)
            val halfTick = (h * 0.46f) * heights[i]
            drawLine(
                color = if (frac <= progress) playedColor else unplayedColor,
                start = Offset(x, cy - halfTick),
                end = Offset(x, cy + halfTick),
                strokeWidth = strokePx,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
private fun SpokenWordBottomDock(
    np: NowPlayingState,
    compact: Boolean = false,
    controller: RoonController
) {
    val accent = resolveSpokenWordAccent(np.source)
    val sleepActive = np.sleepSecondsRemaining > 0

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (compact) Color.Transparent else RoonColors.FooterBg)
    ) {
        if (!compact) {
            HorizontalDivider(color = RoonColors.Hairline, thickness = 1.dp)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = if (compact) 4.dp else 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            DockActionItem(
                icon = TrmIcons.Notes,
                label = stringResource(R.string.b9_sheets_dock_chapters),
                tint = if (np.chapters.isNotEmpty()) RoonColors.TextPrimary else RoonColors.TextSecondary,
                onClick = {
                    if (np.chapters.isNotEmpty() && np.source != "pocket") {
                        controller.setChaptersOpen(true)
                    } else {
                        controller.openNowPlayingShowNotes()
                    }
                }
            )
            DockActionItem(
                icon = TrmIcons.MenuBook,
                label = stringResource(R.string.b9_sheets_dock_notes),
                tint = RoonColors.TextSecondary,
                onClick = { controller.openNowPlayingShowNotes() }
            )
            DockActionItem(
                icon = if (np.source == "storytel") TrmIcons.MenuBook else TrmIcons.Podcasts,
                label = stringResource(R.string.b9_sheets_dock_series),
                tint = RoonColors.TextSecondary,
                onClick = { controller.openCurrentPodcastOrChannelPage() }
            )
            DockActionItem(
                icon = TrmIcons.Bedtime,
                label = if (sleepActive) {
                    formatSleepShort(np.sleepSecondsRemaining)
                } else {
                    stringResource(R.string.b9_sheets_dock_sleep)
                },
                tint = if (sleepActive) RoonColors.RoonGold else RoonColors.TextSecondary,
                onClick = { controller.openSleepTimerSheet() }
            )
            DockActionItem(
                icon = if (np.isFavorite) TrmIcons.Star else TrmIcons.StarOutline,
                label = stringResource(R.string.b9_sheets_dock_star),
                tint = if (np.isFavorite) accent else RoonColors.TextSecondary,
                onClick = { controller.toggleFavorite() }
            )
        }
    }
}

@Composable
private fun DockActionItem(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            color = tint,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

// ============================================================================
// 3. NRK Direkte Now Playing — Live Pill, 3h Timeshift Scrubber & 3-Item Bottom Dock
// ============================================================================

@Composable
private fun NrkLiveMetadataAndTransport(
    ui: RoonUiState,
    isPlayingNow: Boolean,
    compactLandscape: Boolean = false,
    controller: RoonController
) {
    val np = ui.nowPlaying
    val maxWindowSec = 10_590f
    var dragging by remember { mutableStateOf(false) }
    var sliderPos by remember(np.lagSec) {
        mutableFloatStateOf((maxWindowSec - np.lagSec).coerceIn(0f, maxWindowSec))
    }

    val channelLabel = np.channelName.ifBlank { np.subtitle.ifBlank { np.badge } }
    val showTitle = np.epgShowTitle.ifBlank {
        if (np.isLiveRadioSong) "" else np.title.takeUnless { NowPlayingState.isIdleTitle(it) }.orEmpty()
    }
    val combinedHeader = when {
        channelLabel.isNotBlank() && showTitle.isNotBlank() && !showTitle.equals(channelLabel, ignoreCase = true) ->
            "$channelLabel · $showTitle"
        showTitle.isNotBlank() -> showTitle
        else -> channelLabel.ifBlank { stringResource(R.string.b9_sheets_source_nrk_live) }
    }
    val isAtLiveEdge = np.lagSec <= 5

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Filled NrkBlue "● DIREKTE" pill (tapping jumps back to live)
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(
                    if (isAtLiveEdge) RoonColors.NrkBlue else RoonColors.NrkBlue.copy(alpha = 0.18f)
                )
                .then(
                    if (!isAtLiveEdge) {
                        Modifier.border(1.dp, RoonColors.NrkBlue, RoundedCornerShape(999.dp))
                    } else {
                        Modifier
                    }
                )
                .clickable { controller.jumpNrkLive() }
                .padding(horizontal = 14.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(if (isAtLiveEdge) Color.White else RoonColors.WarningAmber)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = if (isAtLiveEdge) {
                    stringResource(R.string.b9_sheets_nrk_live_pill)
                } else {
                    "-${LyrionFormatters.formatHms(np.lagSec)} · ${stringResource(R.string.b9_sheets_nrk_live_pill)}"
                },
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp
            )
        }

        Spacer(Modifier.height(10.dp))

        // Bold clickable "NRK P2 · Program"
        Text(
            text = combinedHeader,
            color = RoonColors.TextPrimary,
            fontSize = if (compactLandscape) 18.sp else 20.sp,
            lineHeight = if (compactLandscape) 23.sp else 26.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .clickable { controller.onNowPlayingTitleClick() }
                .padding(horizontal = 10.dp, vertical = 2.dp)
        )

        if (np.epgTimeRange.isNotBlank()) {
            Text(
                text = np.epgTimeRange,
                color = RoonColors.TextMuted,
                fontSize = 12.sp
            )
        }

        // Separated live song + gold clickable artist when music plays on NRK radio
        if (np.isLiveRadioSong && (np.liveSongTitle.isNotBlank() || np.liveSongArtist.isNotBlank())) {
            Spacer(Modifier.height(10.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(RoonColors.Surface)
                    .border(1.dp, RoonColors.Hairline, RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (np.liveSongTitle.isNotBlank()) {
                    Text(
                        text = np.liveSongTitle,
                        fontFamily = FontFamily.Serif,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = RoonColors.TextPrimary,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (np.liveSongArtist.isNotBlank()) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { controller.onNowPlayingArtistClick() }
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = np.liveSongArtist,
                            color = RoonColors.RoonGold,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            imageVector = TrmIcons.ChevronRight,
                            contentDescription = stringResource(R.string.b9_sheets_go_to_artist),
                            tint = RoonColors.RoonGold,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(if (compactLandscape) 10.dp else 16.dp))

        // "-3t ────────● Nå" NrkBlue timeshift scrubber
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.b9_sheets_nrk_minus_3h),
                color = RoonColors.TextSecondary,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace
            )
            Text(
                text = stringResource(R.string.b9_sheets_nrk_now),
                color = if (isAtLiveEdge) RoonColors.TextPrimary else RoonColors.NrkBlue,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .clickable { controller.jumpNrkLive() }
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            )
        }

        Slider(
            value = if (dragging) sliderPos else (maxWindowSec - np.lagSec).coerceIn(0f, maxWindowSec),
            onValueChange = {
                dragging = true
                sliderPos = it
            },
            onValueChangeFinished = {
                dragging = false
                val targetLag = (maxWindowSec - sliderPos).roundToInt().coerceIn(0, 10_590)
                controller.seekLiveLag(targetLag)
            },
            valueRange = 0f..maxWindowSec,
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp),
            colors = SliderDefaults.colors(
                thumbColor = RoonColors.NrkBlue,
                activeTrackColor = RoonColors.NrkBlue,
                inactiveTrackColor = RoonColors.Hairline
            )
        )

        Spacer(Modifier.height(if (compactLandscape) 8.dp else 14.dp))

        // Transport row: [44.dp circular -30s]   [64.dp NRK-Blue ⏸/▶]   [44.dp circular +30s]
        val mainPlaySize = if (compactLandscape) 54.dp else 64.dp
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CircularSeekButton(
                label = stringResource(R.string.sheets_minus_30s),
                clockwise = false,
                size = 44.dp,
                onClick = { controller.seekLiveLag((np.lagSec + 30).coerceAtMost(10_590)) }
            )

            Box(
                modifier = Modifier
                    .size(mainPlaySize)
                    .clip(CircleShape)
                    .background(RoonColors.NrkBlue)
                    .clickable { controller.togglePlayPause() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPlayingNow) TrmIcons.Pause else Icons.Default.PlayArrow,
                    contentDescription = stringResource(R.string.sheets_pause_play),
                    tint = Color.White,
                    modifier = Modifier.size(mainPlaySize * 0.48f)
                )
            }

            CircularSeekButton(
                label = stringResource(R.string.sheets_plus_30s),
                clockwise = true,
                size = 44.dp,
                enabled = np.lagSec > 0,
                onClick = { controller.seekLiveLag((np.lagSec - 30).coerceAtLeast(0)) }
            )
        }
    }
}

@Composable
private fun NrkLiveBottomDock(
    np: NowPlayingState,
    compact: Boolean = false,
    controller: RoonController
) {
    val sleepActive = np.sleepSecondsRemaining > 0
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (compact) Color.Transparent else RoonColors.FooterBg)
            .padding(horizontal = 14.dp, vertical = if (compact) 4.dp else 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        NrkBottomDockPill(
            icon = TrmIcons.InfoOutline,
            label = stringResource(R.string.b9_sheets_nrk_program_info),
            tint = RoonColors.TextPrimary,
            onClick = { controller.openCurrentPodcastOrChannelPage() },
            modifier = Modifier.weight(1f)
        )
        NrkBottomDockPill(
            icon = TrmIcons.SwapHoriz,
            label = stringResource(R.string.b9_sheets_nrk_switch_channel),
            tint = RoonColors.TextPrimary,
            onClick = { controller.openCurrentPodcastOrChannelPage() },
            modifier = Modifier.weight(1f)
        )
        NrkBottomDockPill(
            icon = TrmIcons.Bedtime,
            label = if (sleepActive) {
                formatSleepShort(np.sleepSecondsRemaining)
            } else {
                stringResource(R.string.b9_sheets_dock_sleep)
            },
            tint = if (sleepActive) RoonColors.RoonGold else RoonColors.TextPrimary,
            onClick = { controller.openSleepTimerSheet() },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun NrkBottomDockPill(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(RoonColors.Surface)
            .border(1.dp, RoonColors.Hairline, RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(14.dp)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            color = tint,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

// ============================================================================
// Shared Visual Primitives — Ambient Glow Artwork, Circular Seek Arc & Canvas Icons
// ============================================================================

/**
 * Long-press context menu sheet for Now Playing cover artwork across all phone and tablet layouts.
 */
@Composable
private fun NowPlayingCoverContextSheet(
    np: NowPlayingState,
    controller: RoonController,
    onDismiss: () -> Unit
) {
    val isRadio = np.isLive || np.source == "nrk_live" || (np.source == "music" && np.isLiveRadioSong)
    val isSpokenWord = LyrionFormatters.isSpokenWordSource(np.source)
    val accentColor = resolveSourceGlowColor(np = np, isRadio = isRadio, isSpokenWord = isSpokenWord)

    val liveArtist = np.liveSongArtist.ifBlank { np.liveMusicArtist }.trim()
    val seriesOrAuthor = if (np.source == "storytel") {
        np.artist.ifBlank { np.album.ifBlank { np.subtitle } }.trim()
    } else {
        np.podcastTitle.ifBlank { np.album.ifBlank { np.subtitle } }.trim()
    }

    val activeTitle = when {
        np.isLiveRadioSong && np.liveSongTitle.isNotBlank() -> np.liveSongTitle
        isRadio -> {
            val channelLabel = np.channelName.ifBlank { np.liveChannelName }
            val showTitle = np.epgShowTitle.ifBlank { np.liveProgramTitle }
            if (showTitle.isNotBlank() && !showTitle.equals(channelLabel, ignoreCase = true)) {
                showTitle
            } else {
                np.title
            }
        }
        else -> np.title
    }

    val activeSubtitle = when {
        np.isLiveRadioSong -> {
            val channelLabel = np.channelName.ifBlank { np.liveChannelName }
            listOfNotNull(
                liveArtist.ifBlank { np.artist }.takeIf { it.isNotBlank() },
                channelLabel.takeIf { it.isNotBlank() && !it.equals(activeTitle, ignoreCase = true) }
            ).joinToString(" · ").ifBlank { np.subtitle.ifBlank { np.badge } }
        }
        isRadio -> {
            val channelLabel = np.channelName.ifBlank { np.liveChannelName.ifBlank { np.subtitle.ifBlank { np.badge } } }
            if (!channelLabel.equals(activeTitle, ignoreCase = true)) {
                channelLabel
            } else {
                np.epgShowTitle.ifBlank { np.epgTimeRange.ifBlank { np.badge } }
            }
        }
        isSpokenWord -> seriesOrAuthor
        else -> np.artist.ifBlank { np.subtitle.ifBlank { np.album } }
    }

    val hasNavigableArtist = when {
        isRadio -> liveArtist.isNotBlank()
        isSpokenWord -> {
            liveArtist.isNotBlank() || (
                np.source != "storytel" &&
                    np.artist.isNotBlank() &&
                    !np.artist.equals(seriesOrAuthor, ignoreCase = true) &&
                    !np.artist.equals(np.subtitle, ignoreCase = true) &&
                    !np.artist.equals(np.channel, ignoreCase = true) &&
                    !np.artist.equals(np.channelId, ignoreCase = true)
                )
        }
        else -> np.artist.isNotBlank() || liveArtist.isNotBlank()
    }

    val useSeriesOrChannelAction = isRadio || isSpokenWord
    val seriesOrChannelLabel = when {
        isRadio -> stringResource(R.string.b9_sheets_go_to_channel)
        isSpokenWord -> stringResource(R.string.b9_sheets_go_to_series)
        else -> null
    }

    RoonMediaContextSheet(
        title = activeTitle,
        subtitle = activeSubtitle,
        imagePath = np.artworkPath?.takeIf { it.isNotBlank() } ?: np.fallbackArtworkPath ?: "",
        accentColor = accentColor,
        onDismiss = onDismiss,
        onGoToAlbum = if (!useSeriesOrChannelAction) {
            { controller.onNowPlayingTitleClick() }
        } else {
            null
        },
        onGoToArtist = if (hasNavigableArtist) {
            { controller.onNowPlayingArtistClick() }
        } else {
            null
        },
        goToSeriesLabel = seriesOrChannelLabel,
        onGoToSeries = if (useSeriesOrChannelAction) {
            { controller.openCurrentPodcastOrChannelPage() }
        } else {
            null
        },
        onMusicInfo = { controller.openMusicInformation() }
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AmbientGlowArtwork(
    imagePath: String?,
    fallbackImagePath: String?,
    fallbackText: String,
    glowColor: Color,
    cornerRadiusDp: Int,
    glowAlpha: Float = 0.24f,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val longPressLabel = stringResource(R.string.b9_sheets_cover_options)
    val shape = RoundedCornerShape(cornerRadiusDp.dp)
    val clickModifier = if (onClick != null || onLongClick != null) {
        Modifier
            .clip(shape)
            .combinedClickable(
                onClick = onClick ?: {},
                onLongClickLabel = if (onLongClick != null) longPressLabel else null,
                onLongClick = if (onLongClick != null) {
                    {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongClick()
                    }
                } else {
                    null
                }
            )
    } else {
        Modifier
    }

    Box(
        modifier = modifier.drawBehind {
            val radius = size.minDimension * 0.72f
            if (radius > 0f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            glowColor.copy(alpha = glowAlpha),
                            glowColor.copy(alpha = glowAlpha * 0.35f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = radius
                    ),
                    radius = radius,
                    center = center
                )
            }
        },
        contentAlignment = Alignment.Center
    ) {
        LyrionArtwork(
            imagePath = imagePath,
            fallbackImagePath = fallbackImagePath,
            fallbackText = fallbackText,
            cornerRadiusDp = cornerRadiusDp,
            modifier = Modifier
                .fillMaxSize()
                .then(clickModifier)
        )
    }
}

/**
 * 44.dp circular outline seek button (-15s / +30s / -30s / +30s) with Canvas arc & arrowhead.
 */
@Composable
private fun CircularSeekButton(
    label: String,
    clockwise: Boolean,
    size: Dp = 44.dp,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val ringColor = if (enabled) {
        RoonColors.TextSecondary.copy(alpha = 0.72f)
    } else {
        RoonColors.TextMuted.copy(alpha = 0.32f)
    }
    val textColor = if (enabled) RoonColors.TextPrimary else RoonColors.TextMuted.copy(alpha = 0.45f)

    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 1.4.dp.toPx()
            val inset = 3.5.dp.toPx()
            val diameter = this.size.minDimension - inset * 2f
            val r = diameter / 2f
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f

            if (clockwise) {
                drawArc(
                    color = ringColor,
                    startAngle = -52f,
                    sweepAngle = 316f,
                    useCenter = false,
                    topLeft = Offset(cx - r, cy - r),
                    size = Size(diameter, diameter),
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
                val tipRad = Math.toRadians(-80.0)
                val baseRad = Math.toRadians(-95.0)
                val wing = 2.7.dp.toPx()
                val path = Path().apply {
                    moveTo(
                        cx + (r * cos(tipRad)).toFloat(),
                        cy + (r * sin(tipRad)).toFloat()
                    )
                    lineTo(
                        cx + ((r - wing) * cos(baseRad)).toFloat(),
                        cy + ((r - wing) * sin(baseRad)).toFloat()
                    )
                    lineTo(
                        cx + ((r + wing) * cos(baseRad)).toFloat(),
                        cy + ((r + wing) * sin(baseRad)).toFloat()
                    )
                    close()
                }
                drawPath(path = path, color = ringColor)
            } else {
                drawArc(
                    color = ringColor,
                    startAngle = -128f,
                    sweepAngle = -316f,
                    useCenter = false,
                    topLeft = Offset(cx - r, cy - r),
                    size = Size(diameter, diameter),
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
                val tipRad = Math.toRadians(-100.0)
                val baseRad = Math.toRadians(-85.0)
                val wing = 2.7.dp.toPx()
                val path = Path().apply {
                    moveTo(
                        cx + (r * cos(tipRad)).toFloat(),
                        cy + (r * sin(tipRad)).toFloat()
                    )
                    lineTo(
                        cx + ((r - wing) * cos(baseRad)).toFloat(),
                        cy + ((r - wing) * sin(baseRad)).toFloat()
                    )
                    lineTo(
                        cx + ((r + wing) * cos(baseRad)).toFloat(),
                        cy + ((r + wing) * sin(baseRad)).toFloat()
                    )
                    close()
                }
                drawPath(path = path, color = ringColor)
            }
        }
        Text(
            text = label,
            color = textColor,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun HorizontalMoreDotsIcon(
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val cy = size.height / 2f
        val r = 1.6.dp.toPx()
        drawCircle(color = tint, radius = r, center = Offset(size.width * 0.2f, cy))
        drawCircle(color = tint, radius = r, center = Offset(size.width * 0.5f, cy))
        drawCircle(color = tint, radius = r, center = Offset(size.width * 0.8f, cy))
    }
}

@Composable
private fun ExpandFullScreenIcon(
    tint: Color,
    contentDescription: String?,
    modifier: Modifier = Modifier
) {
    val semanticsModifier = if (!contentDescription.isNullOrBlank()) {
        modifier.semantics { this.contentDescription = contentDescription }
    } else {
        modifier
    }
    Canvas(modifier = semanticsModifier) {
        val stroke = 1.6.dp.toPx()
        val pad = 2.dp.toPx()
        val w = size.width
        val h = size.height
        val arm = (size.minDimension - pad * 2f) * 0.34f

        // Top-right expand corner + diagonal
        drawLine(tint, Offset(w - pad - arm, pad), Offset(w - pad, pad), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(tint, Offset(w - pad, pad), Offset(w - pad, pad + arm), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(tint, Offset(w - pad, pad), Offset(w * 0.58f, h * 0.42f), strokeWidth = stroke, cap = StrokeCap.Round)

        // Bottom-left expand corner + diagonal
        drawLine(tint, Offset(pad, h - pad - arm), Offset(pad, h - pad), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(tint, Offset(pad, h - pad), Offset(pad + arm, h - pad), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(tint, Offset(pad, h - pad), Offset(w * 0.42f, h * 0.58f), strokeWidth = stroke, cap = StrokeCap.Round)
    }
}

@Composable
private fun QueueGripDots(
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val r = 1.15.dp.toPx()
        val xLeft = size.width * 0.30f
        val xRight = size.width * 0.70f
        for (row in 0..2) {
            val y = size.height * (0.22f + row * 0.28f)
            drawCircle(color = tint, radius = r, center = Offset(xLeft, y))
            drawCircle(color = tint, radius = r, center = Offset(xRight, y))
        }
    }
}

@Composable
private fun UndoSeekBanner(
    ui: RoonUiState,
    controller: RoonController
) {
    val np = ui.nowPlaying
    if (ui.undoPosSec != null && !np.isLive) {
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF2B220B))
                .border(1.dp, RoonColors.WarningAmber, RoundedCornerShape(8.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.sheets_undo_seek_prompt, LyrionFormatters.formatHms(ui.undoPosSec)),
                color = RoonColors.WarningAmber,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = { controller.undoLastSeek() },
                    shape = RoundedCornerShape(6.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RoonColors.WarningAmber,
                        contentColor = Color(0xFF1A1204)
                    )
                ) {
                    Text(stringResource(R.string.sheets_undo_seek), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(6.dp))
                IconButton(
                    onClick = { controller.dismissUndoSeek() },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.sheets_close),
                        tint = RoonColors.WarningAmber,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

// ============================================================================
// Tablet Side Pane & Interactive Queue Lists
// ============================================================================

@Composable
private fun NowPlayingTabletSidePane(
    ui: RoonUiState,
    isRadio: Boolean,
    isSpokenWord: Boolean,
    controller: RoonController,
    modifier: Modifier = Modifier
) {
    val np = ui.nowPlaying
    val hasChapters = np.chapters.isNotEmpty()
    val defaultMode = when {
        isRadio -> 2
        isSpokenWord && hasChapters -> 1
        else -> 0
    }
    var selectedPane by remember(isRadio, isSpokenWord, hasChapters) { mutableIntStateOf(defaultMode) }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(TabletPaneBgColor)
            .border(1.dp, RoonColors.Hairline, RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SidePaneTabChip(
                label = stringResource(R.string.b9_sheets_queue_tab),
                selected = selectedPane == 0,
                onClick = { selectedPane = 0 }
            )
            if (hasChapters) {
                SidePaneTabChip(
                    label = stringResource(R.string.b9_sheets_chapters_tab),
                    selected = selectedPane == 1,
                    onClick = { selectedPane = 1 }
                )
            }
            if (isRadio) {
                SidePaneTabChip(
                    label = stringResource(R.string.b9_sheets_epg_tab),
                    selected = selectedPane == 2,
                    onClick = { selectedPane = 2 }
                )
            }
            Spacer(Modifier.weight(1f))
            if (selectedPane == 0 && np.queueTracks.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.b9_sheets_clear_queue),
                    color = RoonColors.ErrorRed,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { controller.clearQueue() }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                )
            }
        }

        HorizontalDivider(color = RoonColors.Hairline, thickness = 1.dp)

        when (selectedPane) {
            1 -> {
                InlineChaptersList(
                    chapters = np.chapters,
                    posSec = np.posSec,
                    durationSec = np.durationSec,
                    accentColor = if (isSpokenWord) resolveSpokenWordAccent(np.source) else RoonColors.RoonGold,
                    onSeekChapter = { controller.seekTo(it.startSec) },
                    modifier = Modifier.fillMaxSize()
                )
            }

            2 -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (np.epgShowTitle.isNotBlank()) {
                        Text(
                            text = np.epgShowTitle,
                            fontFamily = FontFamily.Serif,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = RoonColors.TextPrimary
                        )
                    }
                    if (np.epgTimeRange.isNotBlank()) {
                        Text(
                            text = np.epgTimeRange,
                            fontSize = 12.sp,
                            color = RoonColors.NrkBlue,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    if (np.epgShowDescription.isNotBlank()) {
                        Text(
                            text = stripHtmlTags(np.epgShowDescription),
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = RoonColors.TextSecondary
                        )
                    }
                    OutlinedButton(
                        onClick = { controller.openCurrentPodcastOrChannelPage() },
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, RoonColors.NrkBlue.copy(alpha = 0.7f))
                    ) {
                        Icon(TrmIcons.Radio, contentDescription = null, tint = RoonColors.NrkBlue, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.b9_sheets_epg_and_podcasts), color = RoonColors.NrkBlue, fontSize = 12.sp)
                    }
                }
            }

            else -> {
                TabletInteractiveQueueList(
                    ui = ui,
                    controller = controller,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
private fun SidePaneTabChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Text(
        text = label,
        color = if (selected) RoonColors.TextPrimary else RoonColors.TextSecondary,
        fontSize = 12.sp,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (selected) RoonColors.SurfaceElevated else Color.Transparent)
            .border(
                1.dp,
                if (selected) RoonColors.RoonGold.copy(alpha = 0.7f) else RoonColors.Hairline,
                RoundedCornerShape(999.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    )
}

/**
 * Clean borderless interactive queue list for Tablet Embedded Pane (Image 3 Left).
 */
@Composable
private fun TabletInteractiveQueueList(
    ui: RoonUiState,
    controller: RoonController,
    modifier: Modifier = Modifier
) {
    val tracks = ui.nowPlaying.queueTracks
    if (tracks.isEmpty()) {
        Box(
            modifier = modifier.padding(horizontal = 18.dp, vertical = 16.dp)
        ) {
            Text(
                text = stringResource(R.string.sheets_queue_empty),
                color = RoonColors.TextSecondary,
                fontSize = 13.sp
            )
        }
    } else {
        LazyColumn(modifier = modifier) {
            items(tracks, key = { "${it.index}|${it.title}" }) { tr ->
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (tr.isCurrent) RoonColors.RoonGold.copy(alpha = 0.08f) else Color.Transparent)
                            .clickable { controller.jumpToQueueIndex(tr.index) }
                            .padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Subtle 6-dot grip handle (tapping moves track up when possible)
                        Box(
                            modifier = Modifier
                                .size(width = 18.dp, height = 28.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .clickable(enabled = tr.index > 0) {
                                    controller.moveQueueItem(tr.index, tr.index - 1)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            QueueGripDots(
                                tint = RoonColors.TextMuted.copy(alpha = 0.65f),
                                modifier = Modifier.size(width = 10.dp, height = 16.dp)
                            )
                        }

                        Spacer(Modifier.width(6.dp))

                        LyrionArtwork(
                            imagePath = tr.imagePath,
                            fallbackText = (tr.index + 1).toString(),
                            modifier = Modifier.size(38.dp),
                            cornerRadiusDp = 5
                        )

                        Spacer(Modifier.width(10.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${tr.index + 1}. ${tr.title}",
                                color = if (tr.isCurrent) RoonColors.RoonGold else RoonColors.TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = if (tr.isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (tr.artist.isNotBlank()) {
                                Text(
                                    text = tr.artist,
                                    color = RoonColors.TextSecondary,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        IconButton(
                            onClick = { controller.moveQueueItem(tr.index, tr.index - 1) },
                            enabled = tr.index > 0,
                            modifier = Modifier.size(26.dp)
                        ) {
                            Icon(
                                imageVector = TrmIcons.ArrowUpward,
                                contentDescription = stringResource(R.string.b9_sheets_move_up),
                                tint = if (tr.index > 0) RoonColors.TextMuted else RoonColors.TextMuted.copy(alpha = 0.25f),
                                modifier = Modifier.size(14.dp)
                            )
                        }

                        IconButton(
                            onClick = { controller.moveQueueItem(tr.index, tr.index + 1) },
                            enabled = tr.index < tracks.lastIndex,
                            modifier = Modifier.size(26.dp)
                        ) {
                            Icon(
                                imageVector = TrmIcons.ArrowDownward,
                                contentDescription = stringResource(R.string.b9_sheets_move_down),
                                tint = if (tr.index < tracks.lastIndex) RoonColors.TextMuted else RoonColors.TextMuted.copy(alpha = 0.25f),
                                modifier = Modifier.size(14.dp)
                            )
                        }

                        IconButton(
                            onClick = { controller.removeQueueItem(tr.index) },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = stringResource(R.string.b9_sheets_remove_from_queue),
                                tint = RoonColors.TextMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    HorizontalDivider(
                        color = RoonColors.Hairline.copy(alpha = 0.55f),
                        thickness = 0.5.dp,
                        modifier = Modifier.padding(start = 74.dp, end = 14.dp)
                    )
                }
            }
        }
    }
}

/**
 * Editable play queue modal sheet: reorder (move up/down), remove track (✕), clear queue, and Music Information.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoonQueueSheet(
    ui: RoonUiState,
    controller: RoonController
) {
    SideEffect {
        latestActiveController = controller
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val np = ui.nowPlaying
    ModalBottomSheet(
        onDismissRequest = { controller.setQueueSheetOpen(false) },
        sheetState = sheetState,
        containerColor = MatteSheetColor,
        contentColor = RoonColors.TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.sheets_play_queue_with_count, np.queueTotal),
                    fontFamily = FontFamily.Serif,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = RoonColors.TextPrimary
                )
                if (np.queueTracks.isNotEmpty()) {
                    OutlinedButton(
                        onClick = { controller.clearQueue() },
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, RoonColors.ErrorRed.copy(alpha = 0.6f)),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.b9_sheets_clear_queue),
                            color = RoonColors.ErrorRed,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
            HorizontalDivider(color = RoonColors.Hairline, thickness = 1.dp)
            EditableQueueList(
                ui = ui,
                controller = controller,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp)
            )
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun EditableQueueList(
    ui: RoonUiState,
    controller: RoonController,
    modifier: Modifier = Modifier
) {
    val tracks = ui.nowPlaying.queueTracks
    if (tracks.isEmpty()) {
        Text(
            text = stringResource(R.string.sheets_queue_empty),
            color = RoonColors.TextSecondary,
            fontSize = 13.sp,
            modifier = Modifier.padding(bottom = 16.dp)
        )
    } else {
        LazyColumn(modifier = modifier) {
            items(tracks, key = { "${it.index}|${it.title}" }) { tr ->
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (tr.isCurrent) RoonColors.RoonGold.copy(alpha = 0.10f) else Color.Transparent)
                            .clickable { controller.jumpToQueueIndex(tr.index) }
                            .padding(horizontal = 6.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LyrionArtwork(
                            imagePath = tr.imagePath,
                            fallbackText = (tr.index + 1).toString(),
                            modifier = Modifier.size(40.dp),
                            cornerRadiusDp = 5
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${tr.index + 1}. ${tr.title}",
                                color = if (tr.isCurrent) RoonColors.RoonGold else RoonColors.TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = if (tr.isCurrent) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val sub = listOfNotNull(
                                tr.artist.takeIf { it.isNotBlank() },
                                tr.durationSec.takeIf { it > 0 }?.let { LyrionFormatters.formatHms(it) }
                            ).joinToString(" · ")
                            if (sub.isNotBlank()) {
                                Text(
                                    text = sub,
                                    color = RoonColors.TextSecondary,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        IconButton(
                            onClick = { controller.moveQueueItem(tr.index, tr.index - 1) },
                            enabled = tr.index > 0,
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                imageVector = TrmIcons.ArrowUpward,
                                contentDescription = stringResource(R.string.b9_sheets_move_up),
                                tint = if (tr.index > 0) RoonColors.TextSecondary else RoonColors.TextMuted.copy(alpha = 0.30f),
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        IconButton(
                            onClick = { controller.moveQueueItem(tr.index, tr.index + 1) },
                            enabled = tr.index < tracks.lastIndex,
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                imageVector = TrmIcons.ArrowDownward,
                                contentDescription = stringResource(R.string.b9_sheets_move_down),
                                tint = if (tr.index < tracks.lastIndex) RoonColors.TextSecondary else RoonColors.TextMuted.copy(alpha = 0.30f),
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        IconButton(
                            onClick = { controller.removeQueueItem(tr.index) },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = stringResource(R.string.b9_sheets_remove_from_queue),
                                tint = RoonColors.TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        IconButton(
                            onClick = {
                                controller.openMusicInformation(
                                    artist = tr.artist,
                                    album = "",
                                    track = tr.title,
                                    trackId = "",
                                    playlistIndex = tr.index
                                )
                            },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = stringResource(R.string.b9_sheets_music_info),
                                tint = RoonColors.TextSecondary,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                    HorizontalDivider(
                        color = RoonColors.Hairline.copy(alpha = 0.5f),
                        thickness = 0.5.dp,
                        modifier = Modifier.padding(start = 56.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoonSignalPathSheet(
    nodes: List<SignalPathNode>,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MatteSheetColor,
        contentColor = RoonColors.TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(RoonColors.RoonGold)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.sheets_signal_path_title),
                        fontFamily = FontFamily.Serif,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = RoonColors.TextPrimary
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.sheets_close), tint = RoonColors.TextSecondary)
                }
            }

            HorizontalDivider(color = RoonColors.Hairline, thickness = 1.dp)

            nodes.forEachIndexed { idx, node ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(RoonColors.Background)
                        .border(1.dp, RoonColors.Hairline, RoundedCornerShape(10.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    node.isHighlight -> RoonColors.RoonGold
                                    node.isEncrypted -> RoonColors.TunnelCyan
                                    else -> RoonColors.LosslessGreen
                                }
                            )
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(node.title, color = RoonColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text(node.detail, color = RoonColors.TextSecondary, fontSize = 12.sp)
                    }
                    if (node.isEncrypted) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = stringResource(R.string.sheets_encrypted),
                            tint = RoonColors.TunnelCyan,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                if (idx < nodes.lastIndex) {
                    Box(
                        modifier = Modifier
                            .padding(start = 20.dp)
                            .width(2.dp)
                            .height(10.dp)
                            .background(RoonColors.Hairline)
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
fun RoonZoneVolumeSheet(
    ui: RoonUiState,
    tunnelState: TunnelState,
    controller: RoonController,
    phonePlayerStatus: PhonePlayerStatus,
    onTogglePhonePlayer: (Boolean) -> Unit,
    onActivateAndTransferToPhone: (String) -> Unit,
    onRetrySlimPort: () -> Unit,
    onOpenBluetoothPanel: () -> Unit,
    onOpenPhonePlayerInfo: () -> Unit
) {
    SideEffect {
        latestActiveController = controller
    }

    BackHandler {
        controller.setZoneSheetOpen(false)
    }

    val np = ui.nowPlaying
    var volDraft by remember(np.volume) { mutableFloatStateOf(np.volume.toFloat()) }
    var draggingVol by remember { mutableStateOf(false) }

    val activeMacLower = ui.selectedMac.lowercase()
    val syncedWithActive = remember(ui.zoneSyncMap, activeMacLower, np.syncedMacs) {
        buildSet {
            ui.zoneSyncMap[activeMacLower]?.forEach { add(it.lowercase()) }
            np.syncedMacs.forEach { add(it.lowercase()) }
            remove(activeMacLower)
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = RoonColors.Background,
        contentColor = RoonColors.TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { controller.setZoneSheetOpen(false) }) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = stringResource(R.string.sheets_close_zones_volume),
                            tint = RoonColors.TextPrimary
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.sheets_zones_volume),
                        fontFamily = FontFamily.Serif,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = RoonColors.TextPrimary
                    )
                }
                IconButton(onClick = { controller.togglePower() }) {
                    Icon(
                        imageVector = TrmIcons.PowerSettingsNew,
                        contentDescription = stringResource(R.string.sheets_power_toggle),
                        tint = if (np.power) RoonColors.LosslessGreen else RoonColors.ErrorRed
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(RoonColors.Surface)
                    .border(1.dp, RoonColors.Hairline, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    val isPhoneZone = phonePlayerStatus.virtualMac.isNotBlank() &&
                        ui.selectedMac.equals(phonePlayerStatus.virtualMac, ignoreCase = true)
                    Text(
                        text = if (isPhoneZone) {
                            phonePlayerStatus.playerName
                        } else {
                            ui.selectedPlayer?.name ?: stringResource(R.string.sheets_active_zone)
                        },
                        color = RoonColors.TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                    Text(
                        text = stringResource(R.string.sheets_percent_value, if (draggingVol) volDraft.toInt() else np.volume),
                        color = RoonColors.RoonGold,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
                if (np.syncedPlayerNames.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = TrmIcons.Link,
                            contentDescription = null,
                            tint = RoonColors.SignalViolet,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = stringResource(
                                R.string.b9_sheets_sync_group_banner,
                                np.syncedPlayerNames.joinToString(", ")
                            ),
                            color = RoonColors.SignalViolet,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.b9_sheets_unsync),
                            color = RoonColors.ErrorRed,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { controller.unsyncPlayer(ui.selectedMac) }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { controller.adjustVolumeDelta(-4) }) {
                        Icon(TrmIcons.Remove, contentDescription = stringResource(R.string.sheets_volume_down), tint = RoonColors.TextPrimary)
                    }
                    Slider(
                        value = if (draggingVol) volDraft else np.volume.toFloat().coerceIn(0f, ui.maxVol.toFloat()),
                        onValueChange = {
                            draggingVol = true
                            volDraft = it
                        },
                        onValueChangeFinished = {
                            draggingVol = false
                            controller.setVolume(volDraft.toInt())
                        },
                        valueRange = 0f..ui.maxVol.toFloat().coerceAtLeast(10f),
                        modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(
                            thumbColor = RoonColors.RoonGold,
                            activeTrackColor = RoonColors.RoonGold,
                            inactiveTrackColor = RoonColors.Hairline
                        )
                    )
                    IconButton(onClick = { controller.adjustVolumeDelta(4) }) {
                        Icon(Icons.Default.Add, contentDescription = stringResource(R.string.sheets_volume_up), tint = RoonColors.TextPrimary)
                    }
                }
            }

            val phoneMac = phonePlayerStatus.virtualMac
            val phoneSelected = phoneMac.isNotBlank() && ui.selectedMac == phoneMac
            val canTransfer = ui.selectedMac.isNotBlank() &&
                (np.mode == "play" || np.mode == "pause" || np.queueTotal > 0 || np.isLive)

            val phoneTint = when (phonePlayerStatus.phase) {
                PhonePlayerPhase.PLAYING -> RoonColors.SignalViolet
                PhonePlayerPhase.CONNECTED -> RoonColors.LosslessGreen
                PhonePlayerPhase.STARTING -> RoonColors.WarningAmber
                PhonePlayerPhase.BLOCKED_SLIM_PORT, PhonePlayerPhase.ERROR -> RoonColors.ErrorRed
                PhonePlayerPhase.OFF -> RoonColors.TunnelCyan
            }
            val phoneSub = when (phonePlayerStatus.phase) {
                PhonePlayerPhase.PLAYING -> stringResource(R.string.sheets_phone_playing)
                PhonePlayerPhase.CONNECTED -> stringResource(R.string.sheets_phone_connected)
                PhonePlayerPhase.STARTING -> phonePlayerStatus.statusMessage ?: stringResource(R.string.sheets_phone_connecting)
                PhonePlayerPhase.BLOCKED_SLIM_PORT -> stringResource(R.string.sheets_phone_blocked_slim_port)
                PhonePlayerPhase.ERROR -> phonePlayerStatus.statusMessage ?: stringResource(R.string.sheets_phone_error)
                PhonePlayerPhase.OFF -> stringResource(R.string.sheets_phone_off)
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(RoonColors.SurfaceElevated)
                    .border(
                        1.dp,
                        if (phonePlayerStatus.isEnabled) phoneTint.copy(alpha = 0.7f) else RoonColors.Hairline,
                        RoundedCornerShape(10.dp)
                    )
                    .clickable {
                        when (phonePlayerStatus.phase) {
                            PhonePlayerPhase.BLOCKED_SLIM_PORT -> onOpenPhonePlayerInfo()
                            PhonePlayerPhase.CONNECTED, PhonePlayerPhase.PLAYING -> {
                                if (!phoneSelected && phoneMac.isNotBlank()) {
                                    controller.selectZone(phoneMac)
                                } else {
                                    onOpenPhonePlayerInfo()
                                }
                            }
                            PhonePlayerPhase.STARTING -> onOpenPhonePlayerInfo()
                            PhonePlayerPhase.OFF, PhonePlayerPhase.ERROR -> {
                                controller.setZoneSheetOpen(false)
                                onTogglePhonePlayer(true)
                            }
                        }
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(TrmIcons.Smartphone, contentDescription = null, tint = phoneTint)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.sheets_this_phone_named, phonePlayerStatus.playerName),
                        color = RoonColors.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = phoneSub,
                        color = RoonColors.TextSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                when (phonePlayerStatus.phase) {
                    PhonePlayerPhase.BLOCKED_SLIM_PORT -> {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(RoonColors.Surface)
                                .border(1.dp, RoonColors.Hairline, RoundedCornerShape(999.dp))
                                .clickable(onClick = onRetrySlimPort)
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(stringResource(R.string.sheets_try_slim_port), color = RoonColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                    PhonePlayerPhase.STARTING -> {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(RoonColors.Surface)
                                .border(1.dp, RoonColors.Hairline, RoundedCornerShape(999.dp))
                                .clickable { onTogglePhonePlayer(false) }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(stringResource(R.string.sheets_turn_off), color = RoonColors.ErrorRed, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                    PhonePlayerPhase.CONNECTED, PhonePlayerPhase.PLAYING -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(RoonColors.Surface)
                                    .border(1.dp, RoonColors.Hairline, RoundedCornerShape(999.dp))
                                    .clickable(onClick = onOpenBluetoothPanel)
                                    .padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = TrmIcons.Bluetooth,
                                    contentDescription = stringResource(R.string.sheets_bluetooth_audio_panel),
                                    tint = RoonColors.TunnelCyan,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(Modifier.width(3.dp))
                                Text(stringResource(R.string.sheets_bluetooth_ellipsis), color = RoonColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                            }
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(RoonColors.Surface)
                                    .border(1.dp, RoonColors.Hairline, RoundedCornerShape(999.dp))
                                    .clickable { onTogglePhonePlayer(false) }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(stringResource(R.string.sheets_turn_off), color = RoonColors.ErrorRed, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                    PhonePlayerPhase.OFF, PhonePlayerPhase.ERROR -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (canTransfer && !phoneSelected) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(RoonColors.Surface)
                                        .border(1.dp, RoonColors.TunnelCyan, RoundedCornerShape(999.dp))
                                        .clickable(enabled = !ui.isTransferringZone) {
                                            controller.setZoneSheetOpen(false)
                                            onActivateAndTransferToPhone(ui.selectedMac)
                                        }
                                        .padding(horizontal = 9.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = TrmIcons.SwapHoriz,
                                        contentDescription = stringResource(R.string.sheets_enable_and_transfer_here),
                                        tint = RoonColors.TunnelCyan,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(Modifier.width(3.dp))
                                    Text(stringResource(R.string.sheets_here), color = RoonColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(RoonColors.Surface)
                                    .border(1.dp, RoonColors.Hairline, RoundedCornerShape(999.dp))
                                    .clickable {
                                        controller.setZoneSheetOpen(false)
                                        onTogglePhonePlayer(true)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(stringResource(R.string.sheets_enable), color = RoonColors.LosslessGreen, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            val isOnServerLan = tunnelState is TunnelState.ConnectedLan
            val zonePartition = remember(ui.players, ui.selectedMac, ui.recentZoneMacs, phoneMac, isOnServerLan) {
                RoonController.partitionPlayersForZoneSheet(
                    players = ui.players,
                    selectedMac = ui.selectedMac,
                    recentMacs = ui.recentZoneMacs,
                    phoneMac = phoneMac,
                    isOnServerLan = isOnServerLan
                )
            }
            var otherZonesExpanded by remember(isOnServerLan) { mutableStateOf(false) }

            val quickRecent = ui.recentZoneMacs
                .filter { it != ui.selectedMac }
                .mapNotNull { id -> ui.players.firstOrNull { it.id == id && it.connected } }
                .take(3)
            if (isOnServerLan && quickRecent.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.sheets_recently_used),
                        color = RoonColors.TextMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.6.sp
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        for (recentPlayer in quickRecent) {
                            val isPhone = phoneMac.isNotBlank() && recentPlayer.id == phoneMac
                            Row(
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 40.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(RoonColors.SurfaceElevated)
                                    .border(
                                        1.dp,
                                        if (recentPlayer.isPlaying) RoonColors.LosslessGreen.copy(alpha = 0.7f) else RoonColors.Hairline,
                                        RoundedCornerShape(999.dp)
                                    )
                                    .clickable { controller.selectZone(recentPlayer.id) }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (isPhone) TrmIcons.Smartphone else TrmIcons.Speaker,
                                    contentDescription = null,
                                    tint = if (recentPlayer.isPlaying) RoonColors.LosslessGreen else RoonColors.TunnelCyan,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = recentPlayer.name,
                                    color = RoonColors.TextPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = RoonColors.Hairline, thickness = 1.dp)

            if (ui.isTransferringZone) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = RoonColors.TunnelCyan,
                    trackColor = RoonColors.Hairline
                )
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(zonePartition.primaryPlayers, key = { it.id }) { p ->
                    ZonePlayerRow(
                        player = p,
                        ui = ui,
                        phoneMac = phoneMac,
                        phonePlayerStatus = phonePlayerStatus,
                        canTransfer = canTransfer,
                        isSyncedWithActive = p.id.lowercase() in syncedWithActive,
                        controller = controller,
                        onTogglePhonePlayer = onTogglePhonePlayer
                    )
                }
                if (zonePartition.dropdownPlayers.isNotEmpty()) {
                    item(key = "other_players_dropdown_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 44.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(RoonColors.Surface)
                                .border(1.dp, RoonColors.Hairline, RoundedCornerShape(10.dp))
                                .clickable { otherZonesExpanded = !otherZonesExpanded }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = TrmIcons.Speaker,
                                contentDescription = null,
                                tint = RoonColors.TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = stringResource(
                                    R.string.sheets_other_players_dropdown,
                                    zonePartition.dropdownPlayers.size
                                ),
                                color = RoonColors.TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = stringResource(
                                    if (otherZonesExpanded) R.string.sheets_hide_other_players
                                    else R.string.sheets_show_other_players
                                ),
                                tint = RoonColors.TextSecondary,
                                modifier = Modifier
                                    .size(18.dp)
                                    .rotate(if (otherZonesExpanded) 180f else 0f)
                            )
                        }
                    }
                    if (otherZonesExpanded) {
                        items(zonePartition.dropdownPlayers, key = { it.id }) { p ->
                            ZonePlayerRow(
                                player = p,
                                ui = ui,
                                phoneMac = phoneMac,
                                phonePlayerStatus = phonePlayerStatus,
                                canTransfer = canTransfer,
                                isSyncedWithActive = p.id.lowercase() in syncedWithActive,
                                controller = controller,
                                onTogglePhonePlayer = onTogglePhonePlayer,
                                onAfterSelect = { otherZonesExpanded = false }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ZonePlayerRow(
    player: LyrionPlayer,
    ui: RoonUiState,
    phoneMac: String,
    phonePlayerStatus: PhonePlayerStatus,
    canTransfer: Boolean,
    isSyncedWithActive: Boolean,
    controller: RoonController,
    onTogglePhonePlayer: (Boolean) -> Unit,
    onAfterSelect: (() -> Unit)? = null
) {
    val p = player
    val selected = p.id == ui.selectedMac
    val isThisPhone = phoneMac.isNotBlank() && p.id == phoneMac
    val isRecent = p.connected && p.id in ui.recentZoneMacs
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (p.connected) 1f else 0.58f)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) RoonColors.SurfaceElevated else RoonColors.Surface)
            .border(
                1.dp,
                when {
                    selected -> RoonColors.LosslessGreen.copy(alpha = 0.7f)
                    isSyncedWithActive -> RoonColors.SignalViolet.copy(alpha = 0.7f)
                    else -> RoonColors.Hairline
                },
                RoundedCornerShape(10.dp)
            )
            .clickable {
                if (isThisPhone && !p.connected && !phonePlayerStatus.isEnabled) {
                    controller.setZoneSheetOpen(false)
                    onTogglePhonePlayer(true)
                } else {
                    controller.selectZone(p.id)
                    onAfterSelect?.invoke()
                }
            }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (isThisPhone) TrmIcons.Smartphone else TrmIcons.Speaker,
            contentDescription = null,
            tint = when {
                isSyncedWithActive -> RoonColors.SignalViolet
                p.isPlaying -> RoonColors.LosslessGreen
                isThisPhone && p.connected -> RoonColors.TunnelCyan
                else -> RoonColors.TextSecondary
            },
            modifier = Modifier.size(19.dp)
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = p.name,
                color = RoonColors.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = listOfNotNull(
                    when {
                        selected -> stringResource(R.string.sheets_active_now)
                        isSyncedWithActive -> stringResource(R.string.b9_sheets_synced)
                        isRecent -> stringResource(R.string.sheets_recently_used_single)
                        else -> null
                    },
                    if (isThisPhone) stringResource(R.string.sheets_this_phone) else p.modelName.takeIf { it.isNotBlank() },
                    if (!p.connected) stringResource(R.string.sheets_disconnected) else if (p.isPlaying) stringResource(R.string.sheets_now_playing) else if (p.power) stringResource(R.string.sheets_ready) else stringResource(R.string.sheets_standby)
                ).joinToString(" · "),
                color = when {
                    selected -> RoonColors.LosslessGreen
                    isSyncedWithActive -> RoonColors.SignalViolet
                    else -> RoonColors.TextSecondary
                },
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (selected) {
            Spacer(Modifier.width(8.dp))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(RoonColors.Background)
                    .border(1.dp, RoonColors.LosslessGreen.copy(alpha = 0.7f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = stringResource(R.string.sheets_active_zone),
                    tint = RoonColors.LosslessGreen,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.sheets_active), color = RoonColors.LosslessGreen, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
        } else if (p.connected) {
            Spacer(Modifier.width(6.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (ui.selectedMac.isNotBlank()) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (isSyncedWithActive) RoonColors.SignalViolet.copy(alpha = 0.18f) else RoonColors.Background)
                            .border(
                                1.dp,
                                if (isSyncedWithActive) RoonColors.SignalViolet else RoonColors.Hairline,
                                RoundedCornerShape(999.dp)
                            )
                            .clickable {
                                if (isSyncedWithActive) {
                                    controller.unsyncPlayer(p.id)
                                } else {
                                    controller.syncPlayerWith(p.id)
                                }
                            }
                            .padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = TrmIcons.Link,
                            contentDescription = if (isSyncedWithActive) {
                                stringResource(R.string.b9_sheets_unsync)
                            } else {
                                stringResource(R.string.b9_sheets_sync_with_active)
                            },
                            tint = if (isSyncedWithActive) RoonColors.SignalViolet else RoonColors.TextSecondary,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = if (isSyncedWithActive) {
                                stringResource(R.string.b9_sheets_unsync)
                            } else {
                                stringResource(R.string.b9_sheets_sync_with_active)
                            },
                            color = if (isSyncedWithActive) RoonColors.SignalViolet else RoonColors.TextPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                if (canTransfer) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(RoonColors.Background)
                            .border(1.dp, RoonColors.Hairline, RoundedCornerShape(999.dp))
                            .clickable(enabled = !ui.isTransferringZone) {
                                controller.transferPlaybackToZone(p.id)
                            }
                            .padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = TrmIcons.SwapHoriz,
                            contentDescription = stringResource(R.string.sheets_transfer_playback),
                            tint = RoonColors.TunnelCyan,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = stringResource(R.string.sheets_transfer),
                            color = RoonColors.TextPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(RoonColors.Background)
                            .border(1.dp, RoonColors.Hairline, RoundedCornerShape(999.dp))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(stringResource(R.string.sheets_select), color = RoonColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoonChaptersSheet(
    ui: RoonUiState,
    controller: RoonController
) {
    SideEffect {
        latestActiveController = controller
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val np = ui.nowPlaying
    val accent = if (LyrionFormatters.isSpokenWordSource(np.source)) {
        resolveSpokenWordAccent(np.source)
    } else {
        RoonColors.RoonGold
    }

    ModalBottomSheet(
        onDismissRequest = { controller.setChaptersOpen(false) },
        sheetState = sheetState,
        containerColor = MatteSheetColor,
        contentColor = RoonColors.TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = if (np.source == "nrk_prog") {
                    stringResource(R.string.sheets_segments_with_count, np.chapters.size)
                } else {
                    stringResource(R.string.sheets_chapters_with_count, np.chapters.size)
                },
                fontFamily = FontFamily.Serif,
                fontSize = 19.sp,
                fontWeight = FontWeight.SemiBold,
                color = RoonColors.TextPrimary
            )
            HorizontalDivider(color = RoonColors.Hairline, thickness = 1.dp)
            InlineChaptersList(
                chapters = np.chapters,
                posSec = np.posSec,
                durationSec = np.durationSec,
                accentColor = accent,
                onSeekChapter = { ch ->
                    controller.setChaptersOpen(false)
                    controller.seekTo(ch.startSec)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
            )
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun InlineChaptersList(
    chapters: List<ChapterItem>,
    posSec: Int,
    durationSec: Int,
    accentColor: Color,
    onSeekChapter: (ChapterItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val current = LyrionFormatters.findCurrentChapter(chapters, posSec)
    LazyColumn(modifier = modifier) {
        items(chapters.size) { idx ->
            val ch = chapters[idx]
            val active = ch == current
            val nextStart = chapters.getOrNull(idx + 1)?.startSec ?: durationSec
            val chProgress = if (active && nextStart > ch.startSec) {
                ((posSec - ch.startSec).toFloat() / (nextStart - ch.startSec).toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSeekChapter(ch) }
                    .padding(vertical = 9.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = LyrionFormatters.formatHms(ch.startSec),
                        color = if (active) accentColor else RoonColors.TextMuted,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier.width(54.dp)
                    )
                    Text(
                        text = ch.title,
                        color = if (active) RoonColors.TextPrimary else RoonColors.TextSecondary,
                        fontSize = 14.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier.weight(1f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (active) {
                        Spacer(Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                if (active && nextStart > ch.startSec) {
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { chProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 54.dp)
                            .height(2.5.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = accentColor,
                        trackColor = RoonColors.Hairline
                    )
                }
            }
            HorizontalDivider(
                color = RoonColors.Hairline.copy(alpha = 0.55f),
                thickness = 0.5.dp
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoonTrackInfoSheet(
    ui: RoonUiState,
    controller: RoonController
) {
    SideEffect {
        latestActiveController = controller
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val np = ui.nowPlaying
    ModalBottomSheet(
        onDismissRequest = { controller.setTrackInfoOpen(false) },
        sheetState = sheetState,
        containerColor = MatteSheetColor,
        contentColor = RoonColors.TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LyrionArtwork(
                    imagePath = np.artworkPath,
                    fallbackImagePath = np.fallbackArtworkPath,
                    fallbackText = np.badge,
                    modifier = Modifier.size(64.dp),
                    cornerRadiusDp = 8
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (NowPlayingState.isIdleTitle(np.title)) {
                            stringResource(R.string.models_nothing_playing)
                        } else {
                            np.title
                        },
                        fontFamily = FontFamily.Serif,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = RoonColors.TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (np.audioFormatLabel.isNotBlank()) {
                        Text(
                            text = np.audioFormatLabel,
                            fontSize = 12.sp,
                            color = RoonColors.RoonGold,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
                IconButton(onClick = { controller.setTrackInfoOpen(false) }) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.sheets_close), tint = RoonColors.TextSecondary)
                }
            }

            HorizontalDivider(color = RoonColors.Hairline, thickness = 1.dp)

            val artistName = np.artist.ifBlank { np.subtitle }
            if (artistName.isNotBlank()) {
                TrackInfoMetaRow(
                    label = stringResource(R.string.sheets_track_info_artist),
                    value = artistName,
                    actionLabel = stringResource(R.string.sheets_open),
                    onClick = {
                        controller.setTrackInfoOpen(false)
                        controller.onNowPlayingArtistClick()
                    }
                )
            }
            if (np.album.isNotBlank()) {
                TrackInfoMetaRow(
                    label = stringResource(R.string.sheets_track_info_album),
                    value = np.album,
                    actionLabel = stringResource(R.string.sheets_open),
                    onClick = {
                        controller.setTrackInfoOpen(false)
                        controller.onNowPlayingTitleClick()
                    }
                )
            }
            if (np.year > 0) {
                TrackInfoMetaRow(label = stringResource(R.string.sheets_track_info_released), value = np.year.toString())
            }
            if (np.trackNum.isNotBlank()) {
                val trackPos = if (np.disc.isNotBlank() && np.disc != "1") {
                    stringResource(R.string.sheets_disc_and_track, np.disc, np.trackNum)
                } else {
                    stringResource(R.string.sheets_track_number_value, np.trackNum)
                }
                TrackInfoMetaRow(label = stringResource(R.string.sheets_track_info_track_number), value = trackPos)
            }
            if (np.durationSec > 0) {
                TrackInfoMetaRow(label = stringResource(R.string.sheets_track_info_duration), value = LyrionFormatters.formatHms(np.durationSec))
            }
            TrackInfoMetaRow(label = stringResource(R.string.sheets_track_info_source), value = np.badge.ifBlank { "Lyrion" })
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun TrackInfoMetaRow(
    label: String,
    value: String,
    actionLabel: String? = null,
    onClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(RoonColors.Background)
            .border(1.dp, RoonColors.Hairline, RoundedCornerShape(10.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, fontSize = 11.sp, color = RoonColors.TextMuted)
            Text(value, fontSize = 14.sp, color = RoonColors.TextPrimary, fontWeight = FontWeight.Medium)
        }
        if (!actionLabel.isNullOrBlank() && onClick != null) {
            Spacer(Modifier.width(8.dp))
            Text(actionLabel, fontSize = 12.sp, color = RoonColors.RoonGold, fontWeight = FontWeight.SemiBold)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoonTileManageSheet(
    tile: BoardTile,
    index: Int,
    total: Int,
    onMove: (TileMoveMode) -> Unit,
    onArchive: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MatteSheetColor,
        contentColor = RoonColors.TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LyrionArtwork(
                    imagePath = tile.imagePath,
                    fallbackText = tile.name.take(4),
                    modifier = Modifier.size(48.dp),
                    cornerRadiusDp = 6
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tile.name,
                        fontFamily = FontFamily.Serif,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = RoonColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.sheets_tile_position, index + 1, total),
                        fontSize = 12.sp,
                        color = RoonColors.TextSecondary
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.sheets_close), tint = RoonColors.TextSecondary)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TileMoveButton(stringResource(R.string.sheets_tile_move_first), enabled = index > 0, modifier = Modifier.weight(1f)) {
                    onMove(TileMoveMode.FIRST)
                }
                TileMoveButton(stringResource(R.string.sheets_tile_move_earlier), enabled = index > 0, modifier = Modifier.weight(1f)) {
                    onMove(TileMoveMode.EARLIER)
                }
                TileMoveButton(stringResource(R.string.sheets_tile_move_later), enabled = index in 0 until (total - 1), modifier = Modifier.weight(1f)) {
                    onMove(TileMoveMode.LATER)
                }
                TileMoveButton(stringResource(R.string.sheets_tile_move_last), enabled = index in 0 until (total - 1), modifier = Modifier.weight(1f)) {
                    onMove(TileMoveMode.LAST)
                }
            }

            OutlinedButton(
                onClick = onArchive,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, RoonColors.Hairline)
            ) {
                Text(stringResource(R.string.sheets_tile_archive_mobile), color = RoonColors.ErrorRed, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun TileMoveButton(
    label: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, RoonColors.Hairline),
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            color = if (enabled) RoonColors.TextPrimary else RoonColors.TextMuted,
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoonArchivedTilesSheet(
    archivedTiles: List<BoardTile>,
    onRestore: (BoardTile) -> Unit,
    onRestoreAll: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MatteSheetColor,
        contentColor = RoonColors.TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.sheets_archived_tiles_with_count, archivedTiles.size),
                    fontFamily = FontFamily.Serif,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = RoonColors.TextPrimary
                )
                if (archivedTiles.size > 1) {
                    OutlinedButton(
                        onClick = onRestoreAll,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, RoonColors.Hairline),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(stringResource(R.string.sheets_show_all), fontSize = 12.sp, color = RoonColors.RoonGold)
                    }
                }
            }
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(archivedTiles) { tile ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(RoonColors.Background)
                            .border(1.dp, RoonColors.Hairline, RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LyrionArtwork(
                            imagePath = tile.imagePath,
                            fallbackText = tile.name.take(4),
                            modifier = Modifier.size(38.dp),
                            cornerRadiusDp = 5
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = tile.name,
                            color = RoonColors.TextPrimary,
                            fontSize = 14.sp,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = { onRestore(tile) },
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, RoonColors.Hairline),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(stringResource(R.string.sheets_show_again), fontSize = 12.sp, color = RoonColors.RoonGold)
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// Beta 9 Sheets — Sleep Timer, More Options, Music Info, NRK EPG & Show Notes
// ============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoonSleepTimerSheet(
    currentRemainingSeconds: Int,
    onSelectMinutes: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val presets = remember { listOf(15, 30, 45, 60, 90) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MatteSheetColor,
        contentColor = RoonColors.TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = TrmIcons.Bedtime,
                        contentDescription = null,
                        tint = RoonColors.RoonGold,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.b9_sheets_sleep_timer_title),
                        fontFamily = FontFamily.Serif,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = RoonColors.TextPrimary
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.sheets_close), tint = RoonColors.TextSecondary)
                }
            }

            if (currentRemainingSeconds > 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(RoonColors.SurfaceElevated)
                        .border(1.dp, RoonColors.RoonGold.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(
                            R.string.b9_sheets_sleep_timer_active,
                            LyrionFormatters.formatHms(currentRemainingSeconds)
                        ),
                        color = RoonColors.RoonGold,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    OutlinedButton(
                        onClick = {
                            onSelectMinutes(0)
                            onDismiss()
                        },
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, RoonColors.ErrorRed.copy(alpha = 0.7f)),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.b9_sheets_sleep_cancel),
                            color = RoonColors.ErrorRed,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            } else {
                Text(
                    text = stringResource(R.string.b9_sheets_sleep_timer_inactive),
                    color = RoonColors.TextSecondary,
                    fontSize = 13.sp
                )
            }

            presets.forEach { minutes ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(RoonColors.Background)
                        .border(1.dp, RoonColors.Hairline, RoundedCornerShape(10.dp))
                        .clickable {
                            onSelectMinutes(minutes)
                            onDismiss()
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.b9_sheets_sleep_minutes, minutes),
                        color = RoonColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Icon(
                        imageVector = TrmIcons.ChevronRight,
                        contentDescription = null,
                        tint = RoonColors.TextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoonNowPlayingMoreSheet(
    state: RoonUiState,
    controller: RoonController,
    onDismiss: () -> Unit
) {
    SideEffect {
        latestActiveController = controller
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val np = state.nowPlaying
    val isRadio = np.isLive || np.source == "nrk_live" || (np.source == "music" && np.isLiveRadioSong)
    val isSpokenWord = LyrionFormatters.isSpokenWordSource(np.source)
    val isPodcast = np.source == "pocket" || np.source == "nrk_prog" || np.source == "podcast"

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MatteSheetColor,
        contentColor = RoonColors.TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.b9_sheets_more_title),
                    fontFamily = FontFamily.Serif,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = RoonColors.TextPrimary
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.sheets_close), tint = RoonColors.TextSecondary)
                }
            }

            HorizontalDivider(color = RoonColors.Hairline, thickness = 1.dp)

            when {
                isRadio -> {
                    MoreMenuRow(
                        icon = TrmIcons.Radio,
                        title = stringResource(R.string.b9_sheets_go_to_channel),
                        subtitle = np.channelName.ifBlank { np.subtitle.ifBlank { np.badge } },
                        tint = RoonColors.NrkBlue,
                        onClick = {
                            onDismiss()
                            controller.openCurrentPodcastOrChannelPage()
                        }
                    )
                    if (np.isLiveRadioSong && np.liveSongArtist.isNotBlank()) {
                        MoreMenuRow(
                            icon = TrmIcons.Person,
                            title = stringResource(R.string.b9_sheets_go_to_artist),
                            subtitle = np.liveSongArtist,
                            tint = RoonColors.RoonGold,
                            onClick = {
                                onDismiss()
                                controller.onNowPlayingArtistClick()
                            }
                        )
                    }
                }

                isPodcast || isSpokenWord -> {
                    MoreMenuRow(
                        icon = TrmIcons.Podcasts,
                        title = stringResource(R.string.b9_sheets_go_to_series),
                        subtitle = np.podcastTitle.ifBlank { np.album.ifBlank { np.subtitle } },
                        tint = RoonColors.RoonGold,
                        onClick = {
                            onDismiss()
                            controller.openCurrentPodcastOrChannelPage()
                        }
                    )
                    MoreMenuRow(
                        icon = TrmIcons.Notes,
                        title = stringResource(R.string.b9_sheets_show_notes),
                        subtitle = null,
                        tint = RoonColors.TextPrimary,
                        onClick = {
                            onDismiss()
                            controller.openNowPlayingShowNotes()
                        }
                    )
                }

                else -> {
                    if (np.album.isNotBlank() || !NowPlayingState.isIdleTitle(np.title)) {
                        MoreMenuRow(
                            icon = TrmIcons.Album,
                            title = stringResource(R.string.b9_sheets_go_to_album),
                            subtitle = np.album.ifBlank { null },
                            tint = RoonColors.TextPrimary,
                            onClick = {
                                onDismiss()
                                controller.onNowPlayingTitleClick()
                            }
                        )
                    }
                    val artistName = np.artist.ifBlank { np.subtitle }
                    if (artistName.isNotBlank()) {
                        MoreMenuRow(
                            icon = TrmIcons.Person,
                            title = stringResource(R.string.b9_sheets_go_to_artist),
                            subtitle = artistName,
                            tint = RoonColors.RoonGold,
                            onClick = {
                                onDismiss()
                                controller.onNowPlayingArtistClick()
                            }
                        )
                    }
                }
            }

            MoreMenuRow(
                icon = TrmIcons.Speaker,
                title = stringResource(R.string.sheets_zones_volume),
                subtitle = stringResource(R.string.sheets_volume_percent, np.volume),
                tint = RoonColors.TextPrimary,
                onClick = {
                    onDismiss()
                    controller.setZoneSheetOpen(true)
                }
            )

            MoreMenuRow(
                icon = TrmIcons.InfoOutline,
                title = stringResource(R.string.b9_sheets_more_music_info),
                subtitle = stringResource(R.string.b9_sheets_more_music_info_sub),
                tint = RoonColors.TunnelCyan,
                onClick = {
                    val effectiveArtist = if (np.isLiveRadioSong) {
                        np.liveSongArtist
                    } else {
                        np.artist.ifBlank { np.subtitle }
                    }
                    val effectiveTrack = if (np.isLiveRadioSong && np.liveSongTitle.isNotBlank()) {
                        np.liveSongTitle
                    } else {
                        np.title
                    }
                    onDismiss()
                    controller.openMusicInformation(
                        artist = effectiveArtist,
                        album = np.album,
                        track = effectiveTrack,
                        trackId = np.trackId,
                        playlistIndex = if (np.queueIndex > 0) np.queueIndex - 1 else null
                    )
                }
            )

            MoreMenuRow(
                icon = TrmIcons.Notes,
                title = stringResource(R.string.b9_sheets_more_track_details),
                subtitle = np.audioFormatLabel.ifBlank { null },
                tint = RoonColors.TextPrimary,
                onClick = {
                    onDismiss()
                    controller.setTrackInfoOpen(true)
                }
            )

            MoreMenuRow(
                icon = TrmIcons.GraphicEq,
                title = stringResource(R.string.b9_sheets_more_signal_path),
                subtitle = null,
                tint = RoonColors.RoonGold,
                onClick = {
                    onDismiss()
                    controller.setSignalPathOpen(true)
                }
            )

            MoreMenuRow(
                icon = TrmIcons.Bedtime,
                title = stringResource(R.string.b9_sheets_more_sleep_timer),
                subtitle = if (np.sleepSecondsRemaining > 0) {
                    stringResource(
                        R.string.b9_sheets_more_sleep_active_sub,
                        LyrionFormatters.formatHms(np.sleepSecondsRemaining)
                    )
                } else {
                    null
                },
                tint = if (np.sleepSecondsRemaining > 0) RoonColors.RoonGold else RoonColors.TextPrimary,
                onClick = {
                    onDismiss()
                    controller.openSleepTimerSheet()
                }
            )

            HorizontalDivider(color = RoonColors.Hairline, thickness = 1.dp)

            MoreMenuRow(
                icon = TrmIcons.Stop,
                title = stringResource(R.string.b9_sheets_more_stop_playback),
                subtitle = stringResource(R.string.b9_sheets_more_stop_sub),
                tint = RoonColors.ErrorRed,
                onClick = {
                    onDismiss()
                    controller.stopPlayback()
                }
            )

            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun MoreMenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    tint: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(RoonColors.Background)
            .border(1.dp, RoonColors.Hairline, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = if (tint == RoonColors.ErrorRed) RoonColors.ErrorRed else RoonColors.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = RoonColors.TextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Icon(
            imageVector = TrmIcons.ChevronRight,
            contentDescription = null,
            tint = RoonColors.TextMuted,
            modifier = Modifier.size(16.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoonMusicInfoSheet(
    loading: Boolean,
    bundle: MusicInfoBundle?,
    submenuStack: List<Pair<String, List<OpmlItem>>>,
    onOpenSubmenu: (OpmlItem) -> Unit,
    onPopSubmenu: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableIntStateOf(0) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MatteSheetColor,
        contentColor = RoonColors.TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.b9_sheets_music_info_title),
                        fontFamily = FontFamily.Serif,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = RoonColors.TextPrimary
                    )
                    val metaHeader = listOfNotNull(
                        bundle?.trackTitle?.takeIf { it.isNotBlank() },
                        bundle?.artistName?.takeIf { it.isNotBlank() }
                    ).joinToString(" · ")
                    if (metaHeader.isNotBlank()) {
                        Text(
                            text = metaHeader,
                            color = RoonColors.TextSecondary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.sheets_close), tint = RoonColors.TextSecondary)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val tabs = listOf(
                    stringResource(R.string.b9_sheets_music_info_tab_bio),
                    stringResource(R.string.b9_sheets_music_info_tab_review),
                    stringResource(R.string.b9_sheets_music_info_tab_lyrics),
                    stringResource(R.string.b9_sheets_music_info_tab_trackinfo)
                )
                tabs.forEachIndexed { idx, label ->
                    SidePaneTabChip(
                        label = label,
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx }
                    )
                }
            }

            HorizontalDivider(color = RoonColors.Hairline, thickness = 1.dp)

            if (loading && bundle == null && submenuStack.isEmpty()) {
                MusicInfoLoadingRow()
            } else {
                when (selectedTab) {
                    0 -> MusicInfoTextBody(
                        loading = MusicInfoPart.BIOGRAPHY in bundle?.pendingParts.orEmpty(),
                        text = bundle?.biography,
                        emptyText = stringResource(R.string.b9_sheets_music_info_no_bio)
                    )

                    1 -> MusicInfoTextBody(
                        loading = MusicInfoPart.ALBUM_REVIEW in bundle?.pendingParts.orEmpty(),
                        text = bundle?.albumReview,
                        emptyText = stringResource(R.string.b9_sheets_music_info_no_review)
                    )

                    2 -> MusicInfoTextBody(
                        loading = MusicInfoPart.LYRICS in bundle?.pendingParts.orEmpty(),
                        text = bundle?.lyrics,
                        emptyText = stringResource(R.string.b9_sheets_music_info_no_lyrics)
                    )

                    else -> {
                        val activeItems = if (submenuStack.isNotEmpty()) {
                            submenuStack.last().second
                        } else {
                            bundle?.trackInfoItems.orEmpty()
                        }

                        if (submenuStack.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(RoonColors.SurfaceElevated)
                                    .clickable(onClick = onPopSubmenu)
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = TrmIcons.ChevronRight,
                                    contentDescription = stringResource(R.string.b9_sheets_music_info_back),
                                    tint = RoonColors.RoonGold,
                                    modifier = Modifier
                                        .size(16.dp)
                                        .rotate(180f)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "${stringResource(R.string.b9_sheets_music_info_back)} · ${submenuStack.last().first}",
                                    color = RoonColors.RoonGold,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (loading) {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth(),
                                color = RoonColors.RoonGold,
                                trackColor = RoonColors.Hairline
                            )
                        }

                        val trackInfoPending = submenuStack.isEmpty() &&
                            MusicInfoPart.TRACK_INFO in bundle?.pendingParts.orEmpty()
                        if (trackInfoPending) {
                            MusicInfoLoadingRow()
                        } else if (activeItems.isEmpty()) {
                            Text(
                                text = stringResource(R.string.b9_sheets_music_info_no_trackinfo),
                                color = RoonColors.TextSecondary,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(vertical = 16.dp)
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 360.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(activeItems) { item ->
                                    val canDrill = item.hasItems && item.id.isNotBlank()
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(RoonColors.Background)
                                            .border(1.dp, RoonColors.Hairline, RoundedCornerShape(10.dp))
                                            .then(if (canDrill) Modifier.clickable { onOpenSubmenu(item) } else Modifier)
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.name,
                                                color = RoonColors.TextPrimary,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Medium
                                            )
                                            if (item.subtitle.isNotBlank()) {
                                                Text(
                                                    text = item.subtitle,
                                                    color = RoonColors.TextSecondary,
                                                    fontSize = 12.sp
                                                )
                                            }
                                        }
                                        if (canDrill) {
                                            Icon(
                                                imageVector = TrmIcons.ChevronRight,
                                                contentDescription = null,
                                                tint = RoonColors.TextMuted,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun MusicInfoLoadingRow() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(20.dp),
            strokeWidth = 2.dp,
            color = RoonColors.RoonGold
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = stringResource(R.string.b9_sheets_music_info_loading),
            color = RoonColors.TextSecondary,
            fontSize = 13.sp
        )
    }
}

@Composable
private fun MusicInfoTextBody(
    loading: Boolean,
    text: String?,
    emptyText: String
) {
    // Some biographies are close to 100,000 characters, so only the part on screen is laid out.
    val blocks = remember(text) { splitTextIntoBlocks(stripHtmlTags(text.orEmpty())) }
    if (loading) {
        MusicInfoLoadingRow()
        return
    }
    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 120.dp, max = 380.dp)
    ) {
        if (blocks.isEmpty()) {
            item {
                Text(
                    text = emptyText,
                    color = RoonColors.TextSecondary,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            }
        } else {
            items(blocks) { block ->
                Text(
                    text = block,
                    color = RoonColors.TextPrimary,
                    fontSize = 14.sp,
                    lineHeight = 21.sp
                )
            }
        }
    }
}

/** Splits a long text at line breaks, and a very long line at a space, without losing any words. */
internal fun splitTextIntoBlocks(text: String, maxChars: Int = 1_500): List<String> {
    if (text.isBlank()) return emptyList()
    val blocks = mutableListOf<String>()
    var rest = text.trim()
    while (rest.length > maxChars) {
        val cut = rest.lastIndexOf('\n', maxChars).takeIf { it > 0 }
            ?: rest.lastIndexOf(' ', maxChars).takeIf { it > 0 }
            ?: maxChars
        blocks.add(rest.substring(0, cut))
        rest = if (rest[cut] == '\n' || rest[cut] == ' ') rest.substring(cut + 1) else rest.substring(cut)
    }
    if (rest.isNotEmpty()) blocks.add(rest)
    return blocks
}

/**
 * NRK Channel EPG Detail & Live Channel Switcher sheet (Image 2 Right):
 * Rounded dark "NRK Radio Live" card with monogram badges (P1/P2/P3/AN/etc.), "På lufta nå: ...",
 * thin NrkBlue EPG progress bar (programProgress), full today schedule, and NRK Podcasts.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoonNrkChannelDetailSheet(
    channel: NrkChannel,
    schedule: List<NrkEpgEntry>,
    loading: Boolean,
    nrkPodcasts: List<NrkPodcast>,
    onPlayChannel: (NrkChannel) -> Unit,
    onOpenPodcast: (NrkPodcast) -> Unit,
    onDismiss: () -> Unit,
    controller: RoonController? = null
) {
    if (controller != null) {
        SideEffect { latestActiveController = controller }
    }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val ctrl = controller ?: latestActiveController
    val liveNrkChannels = ctrl?.uiState?.nrkChannels.orEmpty()
    val switcherChannels = remember(channel, liveNrkChannels) {
        if (liveNrkChannels.isEmpty()) {
            listOf(channel)
        } else if (liveNrkChannels.any { it.id.equals(channel.id, ignoreCase = true) }) {
            liveNrkChannels
        } else {
            listOf(channel) + liveNrkChannels
        }
    }
    var switcherExpanded by remember(channel.id) { mutableStateOf(switcherChannels.size <= 5) }
    val visibleChannels = if (switcherExpanded) {
        switcherChannels
    } else {
        val top = switcherChannels.take(4).toMutableList()
        if (top.none { it.id.equals(channel.id, ignoreCase = true) }) {
            top.add(0, channel)
        }
        top.distinctBy { it.id.lowercase() }
    }
    val visibleChannelIds = visibleChannels.map { it.id }
    LaunchedEffect(visibleChannelIds) { ctrl?.requestNrkEpg(visibleChannelIds) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MatteSheetColor,
        contentColor = RoonColors.TextPrimary
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 580.dp)
                .padding(horizontal = 18.dp, vertical = 6.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top rounded dark "NRK Radio Live" card with monogram badges & EPG progress bars
            item(key = "nrk_live_switcher_card") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MatteCardColor)
                        .border(1.dp, RoonColors.Hairline, RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.b9_sheets_nrk_radio_live_header),
                            color = RoonColors.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (switcherChannels.size > 4) {
                                Text(
                                    text = if (switcherExpanded) {
                                        stringResource(R.string.sheets_close)
                                    } else {
                                        stringResource(R.string.sheets_show_all)
                                    },
                                    color = RoonColors.NrkBlue,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { switcherExpanded = !switcherExpanded }
                                        .padding(horizontal = 6.dp, vertical = 3.dp)
                                )
                            }
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = stringResource(R.string.sheets_close),
                                    tint = RoonColors.TextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    visibleChannels.forEachIndexed { idx, ch ->
                        val isSelected = ch.id.equals(channel.id, ignoreCase = true)
                        NrkLiveChannelProgressRow(
                            channel = ch,
                            isSelected = isSelected,
                            onSelect = {
                                if (!isSelected && ctrl != null) {
                                    ctrl.openNrkChannelDetail(ch)
                                } else {
                                    onPlayChannel(ch)
                                }
                            },
                            onPlay = { onPlayChannel(ch) }
                        )
                        if (idx < visibleChannels.lastIndex) {
                            HorizontalDivider(
                                color = RoonColors.Hairline.copy(alpha = 0.6f),
                                thickness = 0.5.dp
                            )
                        }
                    }
                }
            }

            // Primary Play button for the inspected channel
            item(key = "nrk_play_selected_button") {
                Button(
                    onClick = { onPlayChannel(channel) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RoonColors.NrkBlue,
                        contentColor = Color.White
                    )
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.b9_sheets_nrk_play_channel, channel.name),
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
            }

            // Full today EPG schedule
            item(key = "schedule_header") {
                Text(
                    text = "${stringResource(R.string.b9_sheets_nrk_schedule_title)} · ${channel.name}",
                    color = RoonColors.TextMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.8.sp
                )
            }

            if (loading && schedule.isEmpty()) {
                item(key = "schedule_loading") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 18.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = RoonColors.NrkBlue
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.b9_sheets_nrk_schedule_loading),
                            color = RoonColors.TextSecondary,
                            fontSize = 13.sp
                        )
                    }
                }
            } else if (schedule.isEmpty()) {
                item(key = "schedule_empty") {
                    Text(
                        text = stringResource(R.string.b9_sheets_nrk_schedule_empty),
                        color = RoonColors.TextSecondary,
                        fontSize = 13.sp
                    )
                }
            } else {
                items(schedule) { entry ->
                    val timeRange = listOfNotNull(
                        entry.startLabel.takeIf { it.isNotBlank() },
                        entry.endLabel.takeIf { it.isNotBlank() }
                    ).joinToString("–")

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (entry.isCurrent) MatteCardColor else RoonColors.Background)
                            .border(
                                1.dp,
                                if (entry.isCurrent) RoonColors.NrkBlue else RoonColors.Hairline,
                                RoundedCornerShape(10.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = timeRange,
                                color = if (entry.isCurrent) RoonColors.NrkBlue else RoonColors.TextMuted,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (entry.isCurrent) {
                                Text(
                                    text = stringResource(R.string.b9_sheets_nrk_now_on_air),
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(RoonColors.NrkBlue)
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = entry.title,
                            color = RoonColors.TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = if (entry.isCurrent) FontWeight.SemiBold else FontWeight.Medium
                        )
                        if (entry.description.isNotBlank()) {
                            Text(
                                text = stripHtmlTags(entry.description),
                                color = RoonColors.TextSecondary,
                                fontSize = 12.sp,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (entry.isCurrent && channel.programProgress > 0f) {
                            Spacer(Modifier.height(2.dp))
                            LinearProgressIndicator(
                                progress = { channel.programProgress.coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(999.dp)),
                                color = RoonColors.NrkBlue,
                                trackColor = RoonColors.Hairline
                            )
                        }
                    }
                }
            }

            // NRK Podcasts list
            if (nrkPodcasts.isNotEmpty()) {
                item(key = "nrk_podcasts_header") {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.b9_sheets_nrk_podcasts_section),
                        color = RoonColors.TextMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.8.sp
                    )
                }
                items(nrkPodcasts, key = { "${it.kind}|${it.id}" }) { pod ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(RoonColors.Background)
                            .border(1.dp, RoonColors.Hairline, RoundedCornerShape(10.dp))
                            .clickable { onOpenPodcast(pod) }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LyrionArtwork(
                            imagePath = pod.imagePath,
                            fallbackText = pod.title.take(3),
                            modifier = Modifier.size(40.dp),
                            cornerRadiusDp = 6
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = pod.title,
                                color = RoonColors.TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (pod.section.isNotBlank()) {
                                Text(
                                    text = pod.section,
                                    color = RoonColors.TextSecondary,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Icon(
                            imageVector = TrmIcons.ChevronRight,
                            contentDescription = null,
                            tint = RoonColors.TextMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            item(key = "nrk_bottom_spacer") {
                Spacer(Modifier.height(6.dp))
            }
        }
    }
}

@Composable
private fun NrkLiveChannelProgressRow(
    channel: NrkChannel,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onPlay: () -> Unit
) {
    val monogram = remember(channel.id, channel.name) { nrkChannelMonogram(channel) }
    val progress = channel.programProgress.coerceIn(0f, 1f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onSelect)
            .padding(vertical = 3.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 30.dp, minHeight = 22.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(if (isSelected) RoonColors.NrkBlue else Color(0xFF2A2F3A))
                    .padding(horizontal = 5.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = monogram,
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }

            Spacer(Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = channel.name,
                    color = RoonColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val onAirLine = when {
                    channel.currentProgram.isNotBlank() ->
                        stringResource(R.string.b9_sheets_nrk_on_air_now, channel.currentProgram)
                    channel.currentTimeRange.isNotBlank() -> channel.currentTimeRange
                    else -> ""
                }
                if (onAirLine.isNotBlank()) {
                    Spacer(Modifier.height(1.dp))
                    Text(
                        text = onAirLine,
                        color = RoonColors.TextSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = RoonColors.NrkBlue,
                    trackColor = RoonColors.Hairline
                )
            }

            Spacer(Modifier.width(6.dp))

            IconButton(
                onClick = onPlay,
                modifier = Modifier.size(30.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = stringResource(R.string.b9_sheets_nrk_play_channel, channel.name),
                    tint = if (isSelected) RoonColors.NrkBlue else RoonColors.TextSecondary,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

/**
 * Show notes & inline Chapters modal sheet for Spoken Word (Image 2 Middle):
 * Dark #15171C sheet with cover + title header, 4–5 quick action icon-above-label buttons,
 * non-stale loading indicator (state.nowPlayingShowNotesLoading), clean Omtale text,
 * and inline Kapitler list with active coral/gold highlight.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoonNowPlayingPocketNotesSheet(
    state: RoonUiState,
    onOpenSeries: () -> Unit,
    onDismiss: () -> Unit,
    controller: RoonController? = null
) {
    if (controller != null) {
        SideEffect { latestActiveController = controller }
    }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val ctrl = controller ?: latestActiveController
    val np = state.nowPlaying
    val accent = if (LyrionFormatters.isSpokenWordSource(np.source)) {
        resolveSpokenWordAccent(np.source)
    } else {
        RoonColors.RoonGold
    }

    // Strict anti-stale guard: only accept pocketEpisodeDetails for active Pocket playback with a matching non-blank UUID
    val matchingDetails = state.pocketEpisodeDetails?.takeIf { details ->
        np.source == "pocket" &&
            np.pocketEpisodeUuid.isNotBlank() &&
            details.uuid.equals(np.pocketEpisodeUuid, ignoreCase = true)
    }
    val isLoadingNotes = state.nowPlayingShowNotesLoading ||
        (np.source == "pocket" && state.isPocketEpisodeDetailLoading && matchingDetails == null)

    val rawNotes = if (isLoadingNotes) {
        ""
    } else {
        matchingDetails?.showNotes?.takeIf { it.isNotBlank() }
            ?: np.epgShowDescription.takeIf { it.isNotBlank() }
            ?: ""
    }
    val cleanNotes = remember(rawNotes) { stripHtmlTags(rawNotes) }
    val chapters = np.chapters.ifEmpty { matchingDetails?.chapters.orEmpty() }
    val isPocket = np.source == "pocket"

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MatteSheetColor,
        contentColor = RoonColors.TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Cover + Title Header
            Row(verticalAlignment = Alignment.CenterVertically) {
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
                        text = if (NowPlayingState.isIdleTitle(np.title)) {
                            stringResource(R.string.b9_sheets_notes_title)
                        } else {
                            np.title
                        },
                        fontFamily = FontFamily.Serif,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = RoonColors.TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val seriesSub = np.podcastTitle.ifBlank { np.artist.ifBlank { np.subtitle } }
                    if (seriesSub.isNotBlank()) {
                        Text(
                            text = seriesSub,
                            color = RoonColors.TextSecondary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.sheets_close),
                        tint = RoonColors.TextSecondary
                    )
                }
            }

            HorizontalDivider(color = RoonColors.Hairline, thickness = 1.dp)

            // 4–5 quick action icon-above-label buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isPocket && ctrl != null) {
                    DockActionItem(
                        icon = TrmIcons.QueuePlayNext,
                        label = stringResource(R.string.b9_sheets_action_play_next),
                        tint = RoonColors.TextSecondary,
                        onClick = { ctrl.queueNowPlayingPocket(true) }
                    )
                    DockActionItem(
                        icon = TrmIcons.PlaylistAdd,
                        label = stringResource(R.string.b9_sheets_action_add_queue),
                        tint = RoonColors.TextSecondary,
                        onClick = { ctrl.queueNowPlayingPocket(false) }
                    )
                }
                if (ctrl != null) {
                    DockActionItem(
                        icon = if (np.isFavorite) TrmIcons.Star else TrmIcons.StarOutline,
                        label = stringResource(R.string.b9_sheets_dock_star),
                        tint = if (np.isFavorite) accent else RoonColors.TextSecondary,
                        onClick = { ctrl.toggleFavorite() }
                    )
                }
                if (isPocket && ctrl != null) {
                    DockActionItem(
                        icon = Icons.Default.Check,
                        label = stringResource(R.string.b9_sheets_action_done),
                        tint = RoonColors.TextSecondary,
                        onClick = {
                            onDismiss()
                            ctrl.markPocketDone()
                        }
                    )
                } else if (ctrl != null) {
                    DockActionItem(
                        icon = TrmIcons.Bedtime,
                        label = stringResource(R.string.b9_sheets_dock_sleep),
                        tint = if (np.sleepSecondsRemaining > 0) RoonColors.RoonGold else RoonColors.TextSecondary,
                        onClick = {
                            onDismiss()
                            ctrl.openSleepTimerSheet()
                        }
                    )
                }
                DockActionItem(
                    icon = if (np.source == "storytel") TrmIcons.MenuBook else TrmIcons.Podcasts,
                    label = stringResource(R.string.b9_sheets_dock_series),
                    tint = RoonColors.TextSecondary,
                    onClick = onOpenSeries
                )
            }

            HorizontalDivider(color = RoonColors.Hairline, thickness = 1.dp)

            // Scrollable Omtale & inline Kapitler body
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 140.dp, max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.b9_sheets_notes_title),
                    color = RoonColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )

                when {
                    isLoadingNotes -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 20.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = accent
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = stringResource(R.string.b9_sheets_notes_loading),
                                color = RoonColors.TextSecondary,
                                fontSize = 13.sp
                            )
                        }
                    }

                    cleanNotes.isBlank() -> {
                        Text(
                            text = stringResource(R.string.b9_sheets_notes_empty),
                            color = RoonColors.TextSecondary,
                            fontSize = 13.sp
                        )
                    }

                    else -> {
                        Text(
                            text = cleanNotes,
                            color = RoonColors.TextSecondary,
                            fontSize = 14.sp,
                            lineHeight = 21.sp
                        )
                    }
                }

                if (chapters.isNotEmpty()) {
                    HorizontalDivider(color = RoonColors.Hairline, thickness = 1.dp)

                    Text(
                        text = stringResource(R.string.b9_sheets_dock_chapters),
                        color = RoonColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )

                    val currentChapter = LyrionFormatters.findCurrentChapter(chapters, np.posSec)
                    Column(modifier = Modifier.fillMaxWidth()) {
                        chapters.forEachIndexed { idx, ch ->
                            val active = ch == currentChapter
                            val nextStart = chapters.getOrNull(idx + 1)?.startSec ?: np.durationSec
                            val chProgress = if (active && nextStart > ch.startSec) {
                                ((np.posSec - ch.startSec).toFloat() / (nextStart - ch.startSec).toFloat())
                                    .coerceIn(0f, 1f)
                            } else {
                                0f
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = ctrl != null) {
                                        ctrl?.seekTo(ch.startSec)
                                    }
                                    .padding(vertical = 9.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = LyrionFormatters.formatHms(ch.startSec),
                                        color = if (active) accent else RoonColors.TextMuted,
                                        fontSize = 12.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                        modifier = Modifier.width(54.dp)
                                    )
                                    Text(
                                        text = ch.title,
                                        color = if (active) RoonColors.TextPrimary else RoonColors.TextSecondary,
                                        fontSize = 14.sp,
                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (active) {
                                        Spacer(Modifier.width(8.dp))
                                        Icon(
                                            imageVector = Icons.Default.PlayArrow,
                                            contentDescription = null,
                                            tint = accent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                if (active && nextStart > ch.startSec) {
                                    Spacer(Modifier.height(6.dp))
                                    LinearProgressIndicator(
                                        progress = { chProgress },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 54.dp)
                                            .height(2.5.dp)
                                            .clip(RoundedCornerShape(999.dp)),
                                        color = accent,
                                        trackColor = RoonColors.Hairline
                                    )
                                }
                            }
                            if (idx < chapters.lastIndex) {
                                HorizontalDivider(
                                    color = RoonColors.Hairline.copy(alpha = 0.55f),
                                    thickness = 0.5.dp
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(6.dp))
        }
    }
}

// ============================================================================
// Pure Formatting & Monogram Helpers
// ============================================================================

@Composable
private fun resolveActiveZoneName(
    ui: RoonUiState,
    phonePlayerStatus: PhonePlayerStatus,
    isPhoneZone: Boolean
): String {
    return if (isPhoneZone) {
        phonePlayerStatus.playerName.ifBlank { stringResource(R.string.sheets_this_phone) }
    } else {
        ui.selectedPlayer?.name?.takeIf { it.isNotBlank() } ?: stringResource(R.string.sheets_no_zone)
    }
}

private fun resolveSpokenWordAccent(source: String): Color = when (source) {
    "storytel" -> RoonColors.StorytelOrange
    "nrk_prog" -> RoonColors.NrkBlue
    else -> RoonColors.PocketCoral
}

private fun resolveSourceGlowColor(
    np: NowPlayingState,
    isRadio: Boolean,
    isSpokenWord: Boolean
): Color = when {
    isRadio -> RoonColors.NrkBlue
    isSpokenWord -> resolveSpokenWordAccent(np.source)
    else -> RoonColors.RoonGold
}

private val HIFI_RATE_BITS_RE = Regex("""(\d+(?:\.\d+)?)\s*kHz\s*/\s*(\d+)-bit""", RegexOption.IGNORE_CASE)
private val HIFI_BITS_RATE_RE = Regex("""(\d+)-bit\s*/\s*(\d+(?:\.\d+)?)\s*kHz""", RegexOption.IGNORE_CASE)
private val HIFI_RATE_ONLY_RE = Regex("""(\d+(?:\.\d+)?)\s*kHz""", RegexOption.IGNORE_CASE)
private val HIFI_KBPS_RE = Regex("""(\d+\s*kbps)""", RegexOption.IGNORE_CASE)

/**
 * Formats Lyrion audio format strings into a compact audiophile pill label such as "FLAC 24/96".
 */
private fun formatCompactHiFiLabel(np: NowPlayingState): String {
    val raw = np.audioFormatLabel.trim()
    if (raw.isEmpty()) return np.badge.ifBlank { "Lyrion" }

    val parts = raw.split("·").map { it.trim() }.filter { it.isNotEmpty() }
    val codec = parts.firstOrNull().orEmpty().ifBlank { np.badge.ifBlank { "Lyrion" } }

    HIFI_RATE_BITS_RE.find(raw)?.let { m ->
        val khz = m.groupValues[1]
        val bits = m.groupValues[2]
        return "$codec $bits/$khz"
    }
    HIFI_BITS_RATE_RE.find(raw)?.let { m ->
        val bits = m.groupValues[1]
        val khz = m.groupValues[2]
        return "$codec $bits/$khz"
    }
    HIFI_KBPS_RE.find(raw)?.let { m ->
        val kbps = m.groupValues[1]
        return if (codec.equals(kbps, ignoreCase = true)) kbps else "$codec $kbps"
    }
    HIFI_RATE_ONLY_RE.find(raw)?.let { m ->
        val khz = m.groupValues[1]
        return "$codec ${khz}kHz"
    }
    return if (parts.size >= 2) "${parts[0]} ${parts[1]}" else codec
}

/**
 * Derives a compact 2-3 character monogram badge ("P1", "P2", "P3", "AN", "KL", etc.) for NRK channels.
 */
private fun nrkChannelMonogram(channel: NrkChannel): String {
    val id = channel.id.trim().lowercase()
    return when {
        id.startsWith("p1pluss") || id.startsWith("p1+") -> "P1+"
        id.startsWith("p1") -> "P1"
        id == "p2" -> "P2"
        id == "p3" -> "P3"
        id.contains("nyheter") -> "AN"
        id.contains("mp3") -> "mP3"
        id.contains("klassisk") -> "KL"
        id.contains("jazz") -> "JZ"
        id.contains("sport") -> "SP"
        id.contains("super") -> "SU"
        id.contains("sapmi") -> "SÁ"
        id.contains("folk") -> "FM"
        else -> {
            val stripped = channel.name.removePrefix("NRK").removePrefix("nrk").trim()
            val words = stripped.split(Regex("""\s+""")).filter { it.isNotEmpty() }
            when {
                words.size >= 2 -> "${words[0].first().uppercaseChar()}${words[1].first().uppercaseChar()}"
                stripped.length >= 2 -> stripped.take(2).uppercase()
                stripped.isNotEmpty() -> stripped.uppercase()
                else -> "NRK"
            }
        }
    }
}

private fun formatSleepShort(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val mins = (safe + 59) / 60
    return if (mins >= 60) {
        val h = mins / 60
        val m = mins % 60
        if (m == 0) "${h}h" else "${h}h${m}m"
    } else {
        "${mins}m"
    }
}

private val HTML_BREAK_RE = Regex("""<\s*(?:br|/p|/div|/li)\s*/?>""", RegexOption.IGNORE_CASE)
private val HTML_TAG_RE = Regex("""<[^>]+>""")
private val MULTI_NEWLINE_RE = Regex("""\n{3,}""")

private fun stripHtmlTags(raw: String): String {
    if (raw.isBlank()) return ""
    return raw
        .replace(HTML_BREAK_RE, "\n")
        .replace(HTML_TAG_RE, "")
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&nbsp;", " ")
        .replace(MULTI_NEWLINE_RE, "\n\n")
        .trim()
}
