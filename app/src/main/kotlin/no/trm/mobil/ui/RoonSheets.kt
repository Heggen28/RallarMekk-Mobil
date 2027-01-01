package no.trm.mobil.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import no.trm.mobil.R
import no.trm.mobil.core.TunnelState
import no.trm.mobil.lyrion.BoardTile
import no.trm.mobil.lyrion.LyrionFormatters
import no.trm.mobil.lyrion.LyrionPlayer
import no.trm.mobil.lyrion.MusicInfoBundle
import no.trm.mobil.lyrion.NowPlayingState
import no.trm.mobil.lyrion.NrkChannel
import no.trm.mobil.lyrion.NrkEpgEntry
import no.trm.mobil.lyrion.NrkPodcast
import no.trm.mobil.lyrion.OpmlItem
import no.trm.mobil.lyrion.SignalPathNode
import no.trm.mobil.player.PhonePlayerPhase
import no.trm.mobil.player.PhonePlayerStatus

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
    BackHandler {
        controller.setNowPlayingOpen(false)
    }

    val np = ui.nowPlaying
    val isPhoneZone = phonePlayerStatus.virtualMac.isNotBlank() &&
        ui.selectedMac.equals(phonePlayerStatus.virtualMac, ignoreCase = true)
    val isPlayingNow = np.mode == "play" || (isPhoneZone && phonePlayerStatus.phase == PhonePlayerPhase.PLAYING)
    val isSpokenWord = LyrionFormatters.isSpokenWordSource(np.source)
    val isRadio = np.isLive || np.source == "nrk_live"

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = RoonColors.Background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            NowPlayingTopBar(
                ui = ui,
                tunnelState = tunnelState,
                phonePlayerStatus = phonePlayerStatus,
                isPhoneZone = isPhoneZone,
                controller = controller
            )

            when (deviceLayout) {
                TrmDeviceLayout.PHONE_LANDSCAPE -> {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 20.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(0.42f)
                                .fillMaxHeight(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            LyrionArtwork(
                                imagePath = np.artworkPath,
                                fallbackImagePath = np.fallbackArtworkPath,
                                fallbackText = np.badge,
                                modifier = Modifier
                                    .widthIn(max = 260.dp)
                                    .fillMaxWidth(0.92f)
                                    .aspectRatio(1f),
                                cornerRadiusDp = 10
                            )
                            Spacer(Modifier.height(10.dp))
                            SignalPathPill(
                                np = np,
                                isSpokenWord = isSpokenWord,
                                tunnelState = tunnelState,
                                onClick = { controller.setSignalPathOpen(true) }
                            )
                        }
                        Column(
                            modifier = Modifier
                                .weight(0.58f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            NowPlayingMetadataBlock(
                                np = np,
                                isRadio = isRadio,
                                isSpokenWord = isSpokenWord,
                                controller = controller
                            )
                            UndoSeekBanner(ui = ui, controller = controller)
                            Spacer(Modifier.height(12.dp))
                            NowPlayingTransportSection(
                                ui = ui,
                                isPlayingNow = isPlayingNow,
                                isRadio = isRadio,
                                isSpokenWord = isSpokenWord,
                                controller = controller
                            )
                            Spacer(Modifier.height(14.dp))
                            NowPlayingSourceToolbar(
                                np = np,
                                isRadio = isRadio,
                                isSpokenWord = isSpokenWord,
                                controller = controller
                            )
                        }
                    }
                }

                TrmDeviceLayout.TABLET_LANDSCAPE -> {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(24.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(0.52f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            LyrionArtwork(
                                imagePath = np.artworkPath,
                                fallbackImagePath = np.fallbackArtworkPath,
                                fallbackText = np.badge,
                                modifier = Modifier
                                    .widthIn(max = 320.dp)
                                    .fillMaxWidth(0.76f)
                                    .aspectRatio(1f),
                                cornerRadiusDp = 12
                            )
                            Spacer(Modifier.height(16.dp))
                            NowPlayingMetadataBlock(
                                np = np,
                                isRadio = isRadio,
                                isSpokenWord = isSpokenWord,
                                controller = controller
                            )
                            Spacer(Modifier.height(10.dp))
                            SignalPathPill(
                                np = np,
                                isSpokenWord = isSpokenWord,
                                tunnelState = tunnelState,
                                onClick = { controller.setSignalPathOpen(true) }
                            )
                            UndoSeekBanner(ui = ui, controller = controller)
                            Spacer(Modifier.height(14.dp))
                            NowPlayingTransportSection(
                                ui = ui,
                                isPlayingNow = isPlayingNow,
                                isRadio = isRadio,
                                isSpokenWord = isSpokenWord,
                                controller = controller
                            )
                            Spacer(Modifier.height(14.dp))
                            NowPlayingSourceToolbar(
                                np = np,
                                isRadio = isRadio,
                                isSpokenWord = isSpokenWord,
                                controller = controller
                            )
                        }

                        // Right pane: interactive Queue or Chapters/EPG side panel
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

                TrmDeviceLayout.PHONE_PORTRAIT, TrmDeviceLayout.TABLET_PORTRAIT -> {
                    val maxContentWidth = if (deviceLayout == TrmDeviceLayout.TABLET_PORTRAIT) 560.dp else 460.dp
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Column(
                            modifier = Modifier
                                .widthIn(max = maxContentWidth)
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 20.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Spacer(Modifier.height(8.dp))
                            LyrionArtwork(
                                imagePath = np.artworkPath,
                                fallbackImagePath = np.fallbackArtworkPath,
                                fallbackText = np.badge,
                                modifier = Modifier
                                    .widthIn(max = if (deviceLayout.isTablet) 360.dp else 300.dp)
                                    .fillMaxWidth(0.82f)
                                    .aspectRatio(1f),
                                cornerRadiusDp = 10
                            )
                            Spacer(Modifier.height(18.dp))
                            NowPlayingMetadataBlock(
                                np = np,
                                isRadio = isRadio,
                                isSpokenWord = isSpokenWord,
                                controller = controller
                            )
                            Spacer(Modifier.height(12.dp))
                            SignalPathPill(
                                np = np,
                                isSpokenWord = isSpokenWord,
                                tunnelState = tunnelState,
                                onClick = { controller.setSignalPathOpen(true) }
                            )
                            UndoSeekBanner(ui = ui, controller = controller)
                            Spacer(Modifier.height(16.dp))
                            NowPlayingTransportSection(
                                ui = ui,
                                isPlayingNow = isPlayingNow,
                                isRadio = isRadio,
                                isSpokenWord = isSpokenWord,
                                controller = controller
                            )
                            Spacer(Modifier.height(18.dp))
                            NowPlayingSourceToolbar(
                                np = np,
                                isRadio = isRadio,
                                isSpokenWord = isSpokenWord,
                                controller = controller
                            )
                            Spacer(Modifier.height(12.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NowPlayingTopBar(
    ui: RoonUiState,
    tunnelState: TunnelState,
    phonePlayerStatus: PhonePlayerStatus,
    isPhoneZone: Boolean,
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
                tint = RoonColors.TextPrimary
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(8.dp))
                .clickable { controller.setZoneSheetOpen(true) }
                .padding(horizontal = 8.dp, vertical = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = if (isPhoneZone) {
                    stringResource(R.string.sheets_this_phone_upper)
                } else {
                    stringResource(R.string.sheets_remote_control_upper)
                },
                fontSize = 10.sp,
                letterSpacing = 1.2.sp,
                fontWeight = if (isPhoneZone) FontWeight.SemiBold else FontWeight.Normal,
                color = if (isPhoneZone) RoonColors.TunnelCyan else RoonColors.TextMuted
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (connected) RoonColors.SignalViolet else RoonColors.TextMuted)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = if (isPhoneZone) {
                        phonePlayerStatus.playerName
                    } else {
                        ui.selectedPlayer?.name ?: stringResource(R.string.sheets_no_zone)
                    },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = RoonColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.width(2.dp))
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = stringResource(R.string.sheets_switch_or_transfer_zone),
                    tint = RoonColors.TextSecondary,
                    modifier = Modifier.size(15.dp)
                )
            }
        }

        // Compact Signal Path quick pill in top bar
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(RoonColors.Surface)
                .border(1.dp, RoonColors.Hairline, RoundedCornerShape(999.dp))
                .clickable { controller.setSignalPathOpen(true) }
                .padding(horizontal = 8.dp, vertical = 5.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = TrmIcons.GraphicEq,
                contentDescription = stringResource(R.string.sheets_signal_path),
                tint = if (connected) RoonColors.SignalViolet else RoonColors.TextMuted,
                modifier = Modifier.size(16.dp)
            )
        }

        Spacer(Modifier.width(4.dp))

        // Sleep Timer button with active countdown badge
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(if (sleepSec > 0) RoonColors.SurfaceElevated else Color.Transparent)
                .then(
                    if (sleepSec > 0) {
                        Modifier.border(1.dp, RoonColors.RoonGold.copy(alpha = 0.7f), RoundedCornerShape(999.dp))
                    } else {
                        Modifier
                    }
                )
                .clickable { controller.openSleepTimerSheet() }
                .padding(horizontal = if (sleepSec > 0) 8.dp else 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = TrmIcons.Bedtime,
                contentDescription = stringResource(R.string.b9_sheets_sleep_timer),
                tint = if (sleepSec > 0) RoonColors.RoonGold else RoonColors.TextSecondary,
                modifier = Modifier.size(20.dp)
            )
            if (sleepSec > 0) {
                Spacer(Modifier.width(4.dp))
                Text(
                    text = formatSleepShort(sleepSec),
                    color = RoonColors.RoonGold,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // More options menu button (replaces the accidental red Stop trap button)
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
private fun NowPlayingMetadataBlock(
    np: NowPlayingState,
    isRadio: Boolean,
    isSpokenWord: Boolean,
    controller: RoonController
) {
    val hasTrack = np.mode != "stop" || !NowPlayingState.isIdleTitle(np.title)
    val isPodcast = np.source == "pocket" || np.source == "nrk_prog"
    val isRadioMetadata = isRadio || (np.source == "music" && np.isLiveRadioSong)
    val activeChapter = LyrionFormatters.findCurrentChapter(np.chapters, np.posSec)

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        when {
            isRadioMetadata -> {
                // Radio: clearly separate Channel/Programme from Song/Artist when music plays
                val channelLabel = np.channelName.ifBlank {
                    np.subtitle.ifBlank { np.badge }
                }
                val showTitle = np.epgShowTitle.ifBlank {
                    if (np.isLiveRadioSong) "" else np.title.takeUnless { NowPlayingState.isIdleTitle(it) }.orEmpty()
                }

                // Channel & Programme block (tapping opens Channel EPG & podcasts)
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { controller.onNowPlayingTitleClick() }
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = TrmIcons.Radio,
                            contentDescription = null,
                            tint = RoonColors.NrkBlue,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = channelLabel,
                            color = RoonColors.NrkBlue,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            imageVector = TrmIcons.ChevronRight,
                            contentDescription = null,
                            tint = RoonColors.NrkBlue,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    if (showTitle.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = showTitle,
                            fontFamily = if (np.isLiveRadioSong) FontFamily.SansSerif else FontFamily.Serif,
                            fontSize = if (np.isLiveRadioSong) 14.sp else 21.sp,
                            lineHeight = if (np.isLiveRadioSong) 19.sp else 27.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (np.isLiveRadioSong) RoonColors.TextSecondary else RoonColors.TextPrimary,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (np.epgTimeRange.isNotBlank()) {
                        Text(
                            text = np.epgTimeRange,
                            color = RoonColors.TextMuted,
                            fontSize = 11.sp
                        )
                    }
                }

                // Live Song / Artist block when music is playing on radio
                if (np.isLiveRadioSong && (np.liveSongTitle.isNotBlank() || np.liveSongArtist.isNotBlank())) {
                    Spacer(Modifier.height(8.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(RoonColors.Surface)
                            .border(1.dp, RoonColors.Hairline, RoundedCornerShape(10.dp))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (np.liveSongTitle.isNotBlank()) {
                            Text(
                                text = np.liveSongTitle,
                                fontFamily = FontFamily.Serif,
                                fontSize = 19.sp,
                                lineHeight = 24.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = RoonColors.TextPrimary,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (np.liveSongArtist.isNotBlank()) {
                            Spacer(Modifier.height(3.dp))
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { controller.onNowPlayingArtistClick() }
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = np.liveSongArtist,
                                    color = RoonColors.RoonGold,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    textDecoration = TextDecoration.Underline,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.width(2.dp))
                                Icon(
                                    imageVector = TrmIcons.ChevronRight,
                                    contentDescription = stringResource(R.string.b9_sheets_go_to_artist),
                                    tint = RoonColors.RoonGold,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            isPodcast -> {
                // Podcasts (Pocket Casts & NRK Podcasts)
                val displayTitle = if (NowPlayingState.isIdleTitle(np.title)) {
                    stringResource(R.string.models_nothing_playing)
                } else {
                    np.title
                }
                val seriesTitle = np.podcastTitle.ifBlank { np.album.ifBlank { np.subtitle } }
                val distinctSongArtist = when {
                    np.isLiveRadioSong && np.liveSongArtist.isNotBlank() -> np.liveSongArtist
                    np.artist.isNotBlank() &&
                        !np.artist.equals(seriesTitle, ignoreCase = true) &&
                        !np.artist.equals(np.subtitle, ignoreCase = true) -> np.artist
                    else -> ""
                }

                // Episode title (tapping opens Podcast/Series page)
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .then(if (hasTrack) Modifier.clickable { controller.onNowPlayingTitleClick() } else Modifier)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = displayTitle,
                        fontFamily = FontFamily.Serif,
                        fontSize = 21.sp,
                        lineHeight = 27.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = RoonColors.TextPrimary,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (seriesTitle.isNotBlank()) {
                    Spacer(Modifier.height(3.dp))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { controller.onNowPlayingTitleClick() }
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = seriesTitle,
                            color = RoonColors.TextSecondary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            imageVector = TrmIcons.ChevronRight,
                            contentDescription = null,
                            tint = RoonColors.TextSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }

                if (distinctSongArtist.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { controller.onNowPlayingArtistClick() }
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = distinctSongArtist,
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
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                if (activeChapter != null) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = activeChapter.title,
                        color = RoonColors.TextMuted,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Always render explicit "Go to series" chip for podcasts
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(RoonColors.SurfaceElevated)
                        .border(1.dp, RoonColors.Hairline, RoundedCornerShape(999.dp))
                        .clickable { controller.openCurrentPodcastOrChannelPage() }
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = TrmIcons.Podcasts,
                        contentDescription = null,
                        tint = if (np.source == "pocket") RoonColors.PocketCoral else RoonColors.NrkBlue,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.b9_sheets_go_to_series),
                        color = RoonColors.TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(Modifier.width(2.dp))
                    Icon(
                        imageVector = TrmIcons.ChevronRight,
                        contentDescription = null,
                        tint = RoonColors.TextSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            else -> {
                // Music and Storytel
                val displayTitle = if (NowPlayingState.isIdleTitle(np.title)) {
                    stringResource(R.string.models_nothing_playing)
                } else {
                    np.title
                }

                // 1. Track title -> opens Album (for music) or Series/Book
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .then(if (hasTrack) Modifier.clickable { controller.onNowPlayingTitleClick() } else Modifier)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = displayTitle,
                        fontFamily = FontFamily.Serif,
                        fontSize = 22.sp,
                        lineHeight = 28.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = RoonColors.TextPrimary,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // 2. Artist / Author -> opens Artist discography
                val artistLine = np.artist.ifBlank { np.subtitle }
                if (artistLine.isNotBlank()) {
                    Spacer(Modifier.height(3.dp))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .then(if (hasTrack) Modifier.clickable { controller.onNowPlayingArtistClick() } else Modifier)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = artistLine,
                            color = RoonColors.RoonGold,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (hasTrack) {
                            Spacer(Modifier.width(2.dp))
                            Icon(
                                imageVector = TrmIcons.ChevronRight,
                                contentDescription = stringResource(R.string.b9_sheets_go_to_artist),
                                tint = RoonColors.RoonGold.copy(alpha = 0.8f),
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }

                // 3. Album / Chapter -> opens Album
                val line3 = listOfNotNull(
                    np.album.takeIf { it.isNotBlank() && it != artistLine },
                    activeChapter?.title
                ).joinToString(" · ")
                if (line3.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .then(
                                if (hasTrack && (np.album.isNotBlank() || np.chapters.isNotEmpty())) {
                                    Modifier.clickable { controller.onNowPlayingTitleClick() }
                                } else {
                                    Modifier
                                }
                            )
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = line3,
                            color = RoonColors.TextSecondary,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (hasTrack && np.album.isNotBlank()) {
                            Spacer(Modifier.width(2.dp))
                            Icon(
                                imageVector = TrmIcons.ChevronRight,
                                contentDescription = stringResource(R.string.b9_sheets_go_to_album),
                                tint = RoonColors.TextMuted,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SignalPathPill(
    np: NowPlayingState,
    isSpokenWord: Boolean,
    tunnelState: TunnelState,
    onClick: () -> Unit
) {
    val baseFormat = np.audioFormatLabel.ifBlank { np.badge }
    val formatLabel = if (!np.isLive && !isSpokenWord && np.queueTotal > 1 && np.queueIndex > 0) {
        stringResource(R.string.sheets_format_with_track, baseFormat, np.queueIndex, np.queueTotal)
    } else {
        baseFormat
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(RoonColors.Surface)
            .border(1.dp, RoonColors.Hairline, RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(
                    if (tunnelState is TunnelState.ConnectedLan || tunnelState is TunnelState.ConnectedSsh) {
                        RoonColors.SignalViolet
                    } else {
                        RoonColors.TextMuted
                    }
                )
        )
        Spacer(Modifier.width(7.dp))
        Text(
            text = formatLabel,
            fontSize = 12.sp,
            color = RoonColors.TextPrimary,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun UndoSeekBanner(
    ui: RoonUiState,
    controller: RoonController
) {
    val np = ui.nowPlaying
    if (ui.undoPosSec != null && !np.isLive) {
        Spacer(Modifier.height(12.dp))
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

@Composable
private fun NowPlayingTransportSection(
    ui: RoonUiState,
    isPlayingNow: Boolean,
    isRadio: Boolean,
    isSpokenWord: Boolean,
    controller: RoonController
) {
    when {
        isRadio -> NrkLiveTransportBlock(ui = ui, isPlayingOverride = isPlayingNow, controller = controller)
        isSpokenWord -> SpokenWordTransportBlock(ui = ui, isPlayingOverride = isPlayingNow, controller = controller)
        else -> StandardMusicTransportBlock(ui = ui, isPlayingOverride = isPlayingNow, controller = controller)
    }
}

@Composable
private fun NowPlayingSourceToolbar(
    np: NowPlayingState,
    isRadio: Boolean,
    isSpokenWord: Boolean,
    controller: RoonController
) {
    when {
        isRadio -> {
            // NRK Live Radio toolbar: EPG & Podcasts, Sleep Timer, Favorite, Volume
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ToolbarChip(
                    icon = TrmIcons.Radio,
                    label = stringResource(R.string.b9_sheets_epg_and_podcasts),
                    tint = RoonColors.NrkBlue,
                    borderColor = RoonColors.NrkBlue.copy(alpha = 0.6f),
                    onClick = { controller.openCurrentPodcastOrChannelPage() }
                )
                ToolbarChip(
                    icon = TrmIcons.Bedtime,
                    label = if (np.sleepSecondsRemaining > 0) {
                        formatSleepShort(np.sleepSecondsRemaining)
                    } else {
                        stringResource(R.string.b9_sheets_sleep_timer)
                    },
                    tint = if (np.sleepSecondsRemaining > 0) RoonColors.RoonGold else RoonColors.TextPrimary,
                    onClick = { controller.openSleepTimerSheet() }
                )
                ToolbarChip(
                    icon = if (np.isFavorite) TrmIcons.Favorite else TrmIcons.FavoriteBorder,
                    label = stringResource(R.string.b9_sheets_favorite),
                    tint = if (np.isFavorite) RoonColors.ErrorRed else RoonColors.TextPrimary,
                    onClick = { controller.toggleFavorite() }
                )
                ToolbarChip(
                    icon = TrmIcons.Speaker,
                    label = stringResource(R.string.sheets_volume_percent, np.volume),
                    tint = RoonColors.TextPrimary,
                    onClick = { controller.setZoneSheetOpen(true) }
                )
            }
        }

        isSpokenWord -> {
            // Spoken Word (Storytel & Podcasts) dedicated toolbar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (np.chapters.isNotEmpty()) {
                    ToolbarChip(
                        icon = TrmIcons.MenuBook,
                        label = if (np.source == "nrk_prog") {
                            stringResource(R.string.sheets_segments)
                        } else {
                            stringResource(R.string.sheets_chapters)
                        },
                        tint = RoonColors.TextPrimary,
                        onClick = { controller.setChaptersOpen(true) }
                    )
                }
                ToolbarChip(
                    icon = TrmIcons.Notes,
                    label = stringResource(R.string.b9_sheets_show_notes),
                    tint = RoonColors.TextPrimary,
                    onClick = { controller.openNowPlayingShowNotes() }
                )
                ToolbarChip(
                    icon = TrmIcons.Podcasts,
                    label = stringResource(R.string.b9_sheets_go_to_series),
                    tint = if (np.source == "storytel") RoonColors.StorytelOrange else RoonColors.PocketCoral,
                    onClick = { controller.openCurrentPodcastOrChannelPage() }
                )
                ToolbarChip(
                    icon = TrmIcons.Bedtime,
                    label = if (np.sleepSecondsRemaining > 0) {
                        formatSleepShort(np.sleepSecondsRemaining)
                    } else {
                        stringResource(R.string.b9_sheets_sleep_timer)
                    },
                    tint = if (np.sleepSecondsRemaining > 0) RoonColors.RoonGold else RoonColors.TextPrimary,
                    onClick = { controller.openSleepTimerSheet() }
                )
                ToolbarChip(
                    icon = if (np.isFavorite) TrmIcons.Star else TrmIcons.StarOutline,
                    label = stringResource(R.string.b9_sheets_favorite),
                    tint = if (np.isFavorite) RoonColors.RoonGold else RoonColors.TextPrimary,
                    onClick = { controller.toggleFavorite() }
                )
                if (np.queueTotal > 0 || np.queueTracks.isNotEmpty()) {
                    ToolbarChip(
                        icon = TrmIcons.QueueMusic,
                        label = stringResource(R.string.sheets_queue_with_count, np.queueTotal),
                        tint = RoonColors.TextPrimary,
                        onClick = { controller.setQueueSheetOpen(true) }
                    )
                }
                if (np.source == "pocket") {
                    ToolbarChip(
                        icon = Icons.Default.Check,
                        label = stringResource(R.string.sheets_done),
                        tint = RoonColors.PocketCoral,
                        borderColor = RoonColors.PocketCoral,
                        onClick = { controller.markPocketDone() }
                    )
                }
                ToolbarChip(
                    icon = TrmIcons.Speaker,
                    label = stringResource(R.string.sheets_volume_percent, np.volume),
                    tint = RoonColors.TextPrimary,
                    onClick = { controller.setZoneSheetOpen(true) }
                )
            }
        }

        else -> {
            // Music toolbar: Shuffle, Repeat, Favorite, Queue (never hidden), Volume
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { controller.toggleShuffle() }) {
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
                    IconButton(onClick = { controller.toggleRepeat() }) {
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
                    IconButton(onClick = { controller.toggleFavorite() }) {
                        Icon(
                            imageVector = if (np.isFavorite) TrmIcons.Favorite else TrmIcons.FavoriteBorder,
                            contentDescription = if (np.isFavorite) {
                                stringResource(R.string.b9_sheets_unfavorite)
                            } else {
                                stringResource(R.string.b9_sheets_favorite)
                            },
                            tint = if (np.isFavorite) RoonColors.ErrorRed else RoonColors.TextSecondary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    IconButton(onClick = { controller.setQueueSheetOpen(true) }) {
                        Icon(
                            imageVector = TrmIcons.QueueMusic,
                            contentDescription = stringResource(R.string.sheets_queue_with_count, np.queueTotal),
                            tint = RoonColors.TextPrimary,
                            modifier = Modifier.size(23.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { controller.setQueueSheetOpen(true) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, RoonColors.Hairline),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        Icon(TrmIcons.QueueMusic, contentDescription = null, modifier = Modifier.size(15.dp), tint = RoonColors.TextPrimary)
                        Spacer(Modifier.width(4.dp))
                        Text(
                            stringResource(R.string.sheets_queue_with_count, np.queueTotal),
                            fontSize = 12.sp,
                            color = RoonColors.TextPrimary,
                            maxLines = 1
                        )
                    }
                    if (np.chapters.isNotEmpty()) {
                        OutlinedButton(
                            onClick = { controller.setChaptersOpen(true) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, RoonColors.Hairline),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                        ) {
                            Icon(TrmIcons.MenuBook, contentDescription = null, modifier = Modifier.size(14.dp), tint = RoonColors.TextPrimary)
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.sheets_chapters), fontSize = 12.sp, color = RoonColors.TextPrimary, maxLines = 1)
                        }
                    }
                    OutlinedButton(
                        onClick = { controller.setZoneSheetOpen(true) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, RoonColors.Hairline),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.sheets_volume_percent, np.volume),
                            fontSize = 12.sp,
                            color = RoonColors.TextPrimary,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolbarChip(
    icon: ImageVector,
    label: String,
    tint: Color,
    borderColor: Color = RoonColors.Hairline,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(RoonColors.Surface)
            .border(1.dp, borderColor, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(15.dp)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            color = tint,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}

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
            .clip(RoundedCornerShape(12.dp))
            .background(RoonColors.Surface)
            .border(1.dp, RoonColors.Hairline, RoundedCornerShape(12.dp))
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
                val currentChapter = LyrionFormatters.findCurrentChapter(np.chapters, np.posSec)
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(np.chapters) { ch ->
                        val active = ch == currentChapter
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) RoonColors.SurfaceElevated else RoonColors.Background)
                                .border(
                                    1.dp,
                                    if (active) RoonColors.TunnelCyan else RoonColors.Hairline,
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable { controller.seekTo(ch.startSec) }
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = ch.title,
                                color = RoonColors.TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                modifier = Modifier.weight(1f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = LyrionFormatters.formatHms(ch.startSec),
                                color = if (active) RoonColors.TunnelCyan else RoonColors.TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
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
                EditableQueueList(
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

@Composable
private fun SpokenWordTransportBlock(
    ui: RoonUiState,
    isPlayingOverride: Boolean,
    controller: RoonController
) {
    val np = ui.nowPlaying
    val dur = np.durationSec.coerceAtLeast(0)
    val accent = when (np.source) {
        "storytel" -> RoonColors.StorytelOrange
        "pocket" -> RoonColors.PocketCoral
        "nrk_prog" -> RoonColors.NrkBlue
        else -> RoonColors.Accent
    }
    var draggingCoarse by remember { mutableStateOf(false) }
    var coarseVal by remember(np.posSec) { mutableFloatStateOf(np.posSec.toFloat()) }

    var showFineSlider by remember { mutableStateOf(false) }
    val fineHalfWindow = minOf(300, (dur.coerceAtLeast(120) / 4).coerceAtLeast(60))
    val fineMin = (np.posSec - fineHalfWindow).coerceAtLeast(0)
    val fineMax = (fineMin + fineHalfWindow * 2).coerceAtMost(dur.coerceAtLeast(fineMin + 1))
    var draggingFine by remember { mutableStateOf(false) }
    var fineVal by remember(np.posSec) { mutableFloatStateOf(np.posSec.toFloat()) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (dur > 0) {
            Slider(
                value = if (draggingCoarse) coarseVal else np.posSec.toFloat().coerceIn(0f, dur.toFloat()),
                onValueChange = {
                    draggingCoarse = true
                    coarseVal = it
                },
                onValueChangeFinished = {
                    draggingCoarse = false
                    controller.seekTo(coarseVal.toInt())
                },
                valueRange = 0f..dur.toFloat(),
                colors = SliderDefaults.colors(
                    thumbColor = accent,
                    activeTrackColor = accent,
                    inactiveTrackColor = RoonColors.Hairline
                )
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = LyrionFormatters.formatHms(if (draggingCoarse) coarseVal.toInt() else np.posSec),
                    fontSize = 12.sp,
                    color = RoonColors.TextSecondary
                )
                val rem = LyrionFormatters.formatRemaining(if (draggingCoarse) coarseVal.toInt() else np.posSec, dur)
                if (rem.isNotBlank()) {
                    Text(rem, fontSize = 12.sp, color = accent, fontWeight = FontWeight.Medium)
                }
                Text(LyrionFormatters.formatHms(dur), fontSize = 12.sp, color = RoonColors.TextSecondary)
            }
        }

        // Storytel / Pocket Casts style: prev chapter · -15s · play/pause · +30s · next chapter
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
                    tint = RoonColors.TextSecondary,
                    modifier = Modifier.size(26.dp)
                )
            }
            OutlinedButton(
                onClick = { controller.seekRelativeSeconds(-15) },
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, RoonColors.Hairline),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(stringResource(R.string.sheets_minus_15s), color = RoonColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            IconButton(
                onClick = { controller.togglePlayPause() },
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(accent)
            ) {
                Icon(
                    imageVector = if (isPlayingOverride) TrmIcons.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (isPlayingOverride) stringResource(R.string.sheets_pause) else stringResource(R.string.sheets_play),
                    tint = Color(0xFF111215),
                    modifier = Modifier.size(32.dp)
                )
            }
            OutlinedButton(
                onClick = { controller.seekRelativeSeconds(30) },
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, RoonColors.Hairline),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(stringResource(R.string.sheets_plus_30s), color = RoonColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            IconButton(onClick = { controller.jumpChapterDelta(1) }) {
                Icon(
                    imageVector = TrmIcons.SkipNext,
                    contentDescription = if (np.chapters.isNotEmpty()) {
                        stringResource(R.string.sheets_next_chapter)
                    } else {
                        stringResource(R.string.sheets_plus_5_min)
                    },
                    tint = RoonColors.TextSecondary,
                    modifier = Modifier.size(26.dp)
                )
            }
        }

        if (dur > 600) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (showFineSlider) RoonColors.SurfaceElevated else RoonColors.Surface)
                    .border(1.dp, RoonColors.Hairline, RoundedCornerShape(999.dp))
                    .clickable { showFineSlider = !showFineSlider }
                    .padding(horizontal = 12.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(TrmIcons.Tune, contentDescription = null, tint = RoonColors.TextSecondary, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (showFineSlider) stringResource(R.string.sheets_hide_fine_scrub) else stringResource(R.string.sheets_fine_scrub),
                    color = RoonColors.TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            if (showFineSlider) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(RoonColors.Surface)
                        .border(1.dp, RoonColors.Hairline, RoundedCornerShape(10.dp))
                        .padding(12.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(LyrionFormatters.formatHms(fineMin), fontSize = 11.sp, color = RoonColors.TextMuted)
                        Text(
                            text = LyrionFormatters.formatHms(if (draggingFine) fineVal.toInt() else np.posSec),
                            fontSize = 12.sp,
                            color = RoonColors.LosslessGreen,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(LyrionFormatters.formatHms(fineMax), fontSize = 11.sp, color = RoonColors.TextMuted)
                    }
                    Slider(
                        value = if (draggingFine) fineVal else np.posSec.toFloat().coerceIn(fineMin.toFloat(), fineMax.toFloat()),
                        onValueChange = {
                            draggingFine = true
                            fineVal = it
                        },
                        onValueChangeFinished = {
                            draggingFine = false
                            controller.seekTo(fineVal.toInt())
                        },
                        valueRange = fineMin.toFloat()..fineMax.toFloat().coerceAtLeast(fineMin + 1f),
                        colors = SliderDefaults.colors(
                            thumbColor = RoonColors.LosslessGreen,
                            activeTrackColor = RoonColors.LosslessGreen,
                            inactiveTrackColor = RoonColors.Hairline
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun NrkLiveTransportBlock(
    ui: RoonUiState,
    isPlayingOverride: Boolean,
    controller: RoonController
) {
    val np = ui.nowPlaying
    val maxWindowSec = 10_590f
    var dragging by remember { mutableStateOf(false) }
    var sliderPos by remember(np.lagSec) { mutableFloatStateOf((maxWindowSec - np.lagSec).coerceIn(0f, maxWindowSec)) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(RoonColors.Surface)
            .border(1.dp, RoonColors.Hairline, RoundedCornerShape(10.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (np.lagSec > 0) {
                    stringResource(R.string.sheets_timeshift_lag, LyrionFormatters.formatHms(np.lagSec))
                } else {
                    stringResource(R.string.sheets_live_badge)
                },
                color = if (np.lagSec > 0) RoonColors.WarningAmber else RoonColors.NrkBlue,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
            Text(stringResource(R.string.sheets_live_window_3h), color = RoonColors.TextMuted, fontSize = 11.sp)
        }

        Slider(
            value = if (dragging) sliderPos else (maxWindowSec - np.lagSec).coerceIn(0f, maxWindowSec),
            onValueChange = {
                dragging = true
                sliderPos = it
            },
            onValueChangeFinished = {
                dragging = false
                val targetLag = (maxWindowSec - sliderPos).toInt().coerceIn(0, 10_590)
                controller.seekLiveLag(targetLag)
            },
            valueRange = 0f..maxWindowSec,
            colors = SliderDefaults.colors(
                thumbColor = RoonColors.NrkBlue,
                activeTrackColor = RoonColors.NrkBlue,
                inactiveTrackColor = RoonColors.Hairline
            )
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = { controller.seekLiveLag(0, fromStart = true) },
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, RoonColors.Hairline),
                contentPadding = PaddingValues(horizontal = 9.dp, vertical = 6.dp)
            ) {
                Text(stringResource(R.string.sheets_from_start), fontSize = 11.sp, color = RoonColors.TextPrimary)
            }
            OutlinedButton(
                onClick = { controller.seekLiveLag(np.lagSec + 30) },
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, RoonColors.Hairline),
                contentPadding = PaddingValues(horizontal = 9.dp, vertical = 6.dp)
            ) {
                Text(stringResource(R.string.sheets_minus_30s), fontSize = 11.sp, color = RoonColors.TextPrimary)
            }
            IconButton(
                onClick = { controller.togglePlayPause() },
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(RoonColors.NrkBlue)
            ) {
                Icon(
                    imageVector = if (isPlayingOverride) TrmIcons.Pause else Icons.Default.PlayArrow,
                    contentDescription = stringResource(R.string.sheets_pause_play),
                    tint = Color(0xFF0A1018),
                    modifier = Modifier.size(28.dp)
                )
            }
            if (np.lagSec >= 30) {
                OutlinedButton(
                    onClick = { controller.seekLiveLag((np.lagSec - 30).coerceAtLeast(0)) },
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, RoonColors.Hairline),
                    contentPadding = PaddingValues(horizontal = 9.dp, vertical = 6.dp)
                ) {
                    Text(stringResource(R.string.sheets_plus_30s), fontSize = 11.sp, color = RoonColors.TextPrimary)
                }
            }
            OutlinedButton(
                onClick = { controller.jumpNrkLive() },
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(
                    1.dp,
                    if (np.lagSec > 0) RoonColors.ErrorRed else RoonColors.Hairline
                ),
                contentPadding = PaddingValues(horizontal = 9.dp, vertical = 6.dp)
            ) {
                Text(
                    stringResource(R.string.b9_sheets_jump_to_live),
                    fontSize = 11.sp,
                    color = if (np.lagSec > 0) RoonColors.ErrorRed else RoonColors.TextSecondary,
                    fontWeight = if (np.lagSec > 0) FontWeight.Bold else FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun StandardMusicTransportBlock(
    ui: RoonUiState,
    isPlayingOverride: Boolean,
    controller: RoonController
) {
    val np = ui.nowPlaying
    val dur = np.durationSec.coerceAtLeast(0)
    var dragging by remember { mutableStateOf(false) }
    var dragVal by remember(np.posSec) { mutableFloatStateOf(np.posSec.toFloat()) }

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                colors = SliderDefaults.colors(
                    thumbColor = RoonColors.Accent,
                    activeTrackColor = RoonColors.Accent,
                    inactiveTrackColor = RoonColors.Hairline
                )
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(LyrionFormatters.formatHms(if (dragging) dragVal.toInt() else np.posSec), fontSize = 12.sp, color = RoonColors.TextSecondary)
                Text(LyrionFormatters.formatHms(dur), fontSize = 12.sp, color = RoonColors.TextSecondary)
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { controller.skipTrack(-1) },
                modifier = Modifier.size(52.dp)
            ) {
                Icon(TrmIcons.SkipPrevious, contentDescription = stringResource(R.string.sheets_previous), tint = RoonColors.TextPrimary, modifier = Modifier.size(34.dp))
            }
            IconButton(
                onClick = { controller.togglePlayPause() },
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(RoonColors.Accent)
            ) {
                Icon(
                    imageVector = if (isPlayingOverride) TrmIcons.Pause else Icons.Default.PlayArrow,
                    contentDescription = stringResource(R.string.sheets_play_pause),
                    tint = Color(0xFF111215),
                    modifier = Modifier.size(34.dp)
                )
            }
            IconButton(
                onClick = { controller.skipTrack(1) },
                modifier = Modifier.size(52.dp)
            ) {
                Icon(TrmIcons.SkipNext, contentDescription = stringResource(R.string.sheets_next), tint = RoonColors.TextPrimary, modifier = Modifier.size(34.dp))
            }
        }
    }
}

/**
 * Editable play queue sheet: reorder (move up/down), remove track, clear queue, and open Music Information.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoonQueueSheet(
    ui: RoonUiState,
    controller: RoonController
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val np = ui.nowPlaying
    ModalBottomSheet(
        onDismissRequest = { controller.setQueueSheetOpen(false) },
        sheetState = sheetState,
        containerColor = RoonColors.Surface,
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
            EditableQueueList(
                ui = ui,
                controller = controller,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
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
        LazyColumn(
            modifier = modifier,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(tracks, key = { "${it.index}|${it.title}" }) { tr ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (tr.isCurrent) RoonColors.SurfaceElevated else RoonColors.Background)
                        .border(
                            1.dp,
                            if (tr.isCurrent) RoonColors.SignalViolet else RoonColors.Hairline,
                            RoundedCornerShape(8.dp)
                        )
                        .clickable { controller.jumpToQueueIndex(tr.index) }
                        .padding(horizontal = 8.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LyrionArtwork(
                        imagePath = tr.imagePath,
                        fallbackText = (tr.index + 1).toString(),
                        modifier = Modifier.size(38.dp),
                        cornerRadiusDp = 4
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = tr.title,
                            color = if (tr.isCurrent) RoonColors.SignalViolet else RoonColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = if (tr.isCurrent) FontWeight.SemiBold else FontWeight.Normal,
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

                    // Move up
                    IconButton(
                        onClick = { controller.moveQueueItem(tr.index, tr.index - 1) },
                        enabled = tr.index > 0,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = TrmIcons.ArrowUpward,
                            contentDescription = stringResource(R.string.b9_sheets_move_up),
                            tint = if (tr.index > 0) RoonColors.TextSecondary else RoonColors.TextMuted.copy(alpha = 0.35f),
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    // Move down
                    IconButton(
                        onClick = { controller.moveQueueItem(tr.index, tr.index + 1) },
                        enabled = tr.index < tracks.lastIndex,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = TrmIcons.ArrowDownward,
                            contentDescription = stringResource(R.string.b9_sheets_move_down),
                            tint = if (tr.index < tracks.lastIndex) RoonColors.TextSecondary else RoonColors.TextMuted.copy(alpha = 0.35f),
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    // Remove track from queue
                    IconButton(
                        onClick = { controller.removeQueueItem(tr.index) },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = TrmIcons.DeleteOutline,
                            contentDescription = stringResource(R.string.b9_sheets_remove_from_queue),
                            tint = RoonColors.TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    // Music Information menu action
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
                            tint = RoonColors.TextPrimary,
                            modifier = Modifier.size(17.dp)
                        )
                    }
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
        containerColor = RoonColors.Surface,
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
                            .background(RoonColors.SignalViolet)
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
                        .clip(RoundedCornerShape(8.dp))
                        .background(RoonColors.Background)
                        .border(1.dp, RoonColors.Hairline, RoundedCornerShape(8.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    node.isHighlight -> RoonColors.SignalViolet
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
    BackHandler {
        controller.setZoneSheetOpen(false)
    }

    val np = ui.nowPlaying
    var volDraft by remember(np.volume) { mutableFloatStateOf(np.volume.toFloat()) }
    var draggingVol by remember { mutableStateOf(false) }

    // Resolve partner MACs currently synced with the active player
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
                    .clip(RoundedCornerShape(8.dp))
                    .background(RoonColors.Surface)
                    .border(1.dp, RoonColors.Hairline, RoundedCornerShape(8.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    // The phone may be selected while its player is off, and is then not in the server's player list.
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
                        color = RoonColors.Accent,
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
                            thumbColor = RoonColors.Accent,
                            activeTrackColor = RoonColors.Accent,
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
                    .clip(RoundedCornerShape(8.dp))
                    .background(RoonColors.SurfaceElevated)
                    .border(
                        1.dp,
                        if (phonePlayerStatus.isEnabled) phoneTint.copy(alpha = 0.7f) else RoonColors.Hairline,
                        RoundedCornerShape(8.dp)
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
                                .clip(RoundedCornerShape(8.dp))
                                .background(RoonColors.Surface)
                                .border(1.dp, RoonColors.Hairline, RoundedCornerShape(8.dp))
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
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) RoonColors.SurfaceElevated else RoonColors.Surface)
            .border(
                1.dp,
                when {
                    selected -> RoonColors.LosslessGreen.copy(alpha = 0.7f)
                    isSyncedWithActive -> RoonColors.SignalViolet.copy(alpha = 0.7f)
                    else -> RoonColors.Hairline
                },
                RoundedCornerShape(8.dp)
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
                // Zone Sync / Unsync toggle button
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
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val np = ui.nowPlaying
    val current = LyrionFormatters.findCurrentChapter(np.chapters, np.posSec)

    ModalBottomSheet(
        onDismissRequest = { controller.setChaptersOpen(false) },
        sheetState = sheetState,
        containerColor = RoonColors.Surface,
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
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(320.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(np.chapters) { ch ->
                    val active = ch == current
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (active) RoonColors.SurfaceElevated else RoonColors.Background)
                            .border(
                                1.dp,
                                if (active) RoonColors.TunnelCyan else RoonColors.Hairline,
                                RoundedCornerShape(8.dp)
                            )
                            .clickable {
                                controller.setChaptersOpen(false)
                                controller.seekTo(ch.startSec)
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = ch.title,
                            color = RoonColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier.weight(1f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = LyrionFormatters.formatHms(ch.startSec),
                            color = if (active) RoonColors.TunnelCyan else RoonColors.TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoonTrackInfoSheet(
    ui: RoonUiState,
    controller: RoonController
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val np = ui.nowPlaying
    ModalBottomSheet(
        onDismissRequest = { controller.setTrackInfoOpen(false) },
        sheetState = sheetState,
        containerColor = RoonColors.Surface,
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
                            color = RoonColors.SignalViolet,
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
            .clip(RoundedCornerShape(8.dp))
            .background(RoonColors.Background)
            .border(1.dp, RoonColors.Hairline, RoundedCornerShape(8.dp))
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
            Text(actionLabel, fontSize = 12.sp, color = RoonColors.TunnelCyan, fontWeight = FontWeight.SemiBold)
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
        containerColor = RoonColors.Surface,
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
        containerColor = RoonColors.Surface,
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
                        Text(stringResource(R.string.sheets_show_all), fontSize = 12.sp, color = RoonColors.TunnelCyan)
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
                            .clip(RoundedCornerShape(8.dp))
                            .background(RoonColors.Background)
                            .border(1.dp, RoonColors.Hairline, RoundedCornerShape(8.dp))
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
                            Text(stringResource(R.string.sheets_show_again), fontSize = 12.sp, color = RoonColors.TunnelCyan)
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// Beta 9 New Sheets
// ============================================================================

/**
 * Sleep timer selector sheet with standard presets (15, 30, 45, 60, 90 min) and Cancel when active.
 */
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
        containerColor = RoonColors.Surface,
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
                        .clip(RoundedCornerShape(8.dp))
                        .background(RoonColors.SurfaceElevated)
                        .border(1.dp, RoonColors.RoonGold.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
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
                        .clip(RoundedCornerShape(8.dp))
                        .background(RoonColors.Background)
                        .border(1.dp, RoonColors.Hairline, RoundedCornerShape(8.dp))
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

/**
 * Now Playing overflow menu sheet: contextual navigation, Music Information, Signal Path,
 * Sleep Timer, and deliberate Stop Playback.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoonNowPlayingMoreSheet(
    state: RoonUiState,
    controller: RoonController,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val np = state.nowPlaying
    val isRadio = np.isLive || np.source == "nrk_live" || (np.source == "music" && np.isLiveRadioSong)
    val isSpokenWord = LyrionFormatters.isSpokenWordSource(np.source)
    val isPodcast = np.source == "pocket" || np.source == "nrk_prog"

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = RoonColors.Surface,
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

            // Context-aware navigation actions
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

            // Music Information (Lyrion musicartistinfo + trackinfo)
            MoreMenuRow(
                icon = TrmIcons.InfoOutline,
                title = stringResource(R.string.b9_sheets_more_music_info),
                subtitle = stringResource(R.string.b9_sheets_more_music_info_sub),
                tint = RoonColors.TunnelCyan,
                onClick = {
                    val effectiveArtist = if (np.isLiveRadioSong && np.liveSongArtist.isNotBlank()) {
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
                tint = RoonColors.SignalViolet,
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

            // Deliberate Stop Playback menu action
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
            .clip(RoundedCornerShape(8.dp))
            .background(RoonColors.Background)
            .border(1.dp, RoonColors.Hairline, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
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

/**
 * Tabbed Music Information sheet: Artist biography, Album review, Lyrics, and interactive Lyrion Track Info drill-down.
 */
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
        containerColor = RoonColors.Surface,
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

            // Tab selector chips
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
            } else {
                when (selectedTab) {
                    0 -> MusicInfoTextBody(
                        text = bundle?.biography,
                        emptyText = stringResource(R.string.b9_sheets_music_info_no_bio)
                    )

                    1 -> MusicInfoTextBody(
                        text = bundle?.albumReview,
                        emptyText = stringResource(R.string.b9_sheets_music_info_no_review)
                    )

                    2 -> MusicInfoTextBody(
                        text = bundle?.lyrics,
                        emptyText = stringResource(R.string.b9_sheets_music_info_no_lyrics)
                    )

                    else -> {
                        // Interactive Lyrion Track Info drill-down using submenuStack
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
                                    tint = RoonColors.TunnelCyan,
                                    modifier = Modifier
                                        .size(16.dp)
                                        .rotate(180f)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "${stringResource(R.string.b9_sheets_music_info_back)} · ${submenuStack.last().first}",
                                    color = RoonColors.TunnelCyan,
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

                        if (activeItems.isEmpty()) {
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
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(RoonColors.Background)
                                            .border(1.dp, RoonColors.Hairline, RoundedCornerShape(8.dp))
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
private fun MusicInfoTextBody(
    text: String?,
    emptyText: String
) {
    val cleaned = remember(text) { stripHtmlTags(text.orEmpty()) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 120.dp, max = 380.dp)
            .verticalScroll(rememberScrollState())
    ) {
        if (cleaned.isBlank()) {
            Text(
                text = emptyText,
                color = RoonColors.TextSecondary,
                fontSize = 13.sp,
                modifier = Modifier.padding(vertical = 12.dp)
            )
        } else {
            Text(
                text = cleaned,
                color = RoonColors.TextPrimary,
                fontSize = 14.sp,
                lineHeight = 21.sp
            )
        }
    }
}

/**
 * NRK Channel EPG Detail sheet: channel header, Play channel button, full schedule with active highlight,
 * and NRK Podcasts list.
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
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = RoonColors.Surface,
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
                    imagePath = channel.imageUrl ?: channel.imagePath,
                    fallbackText = channel.name.take(4),
                    modifier = Modifier.size(56.dp),
                    cornerRadiusDp = 8
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = channel.name,
                        fontFamily = FontFamily.Serif,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = RoonColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (channel.currentProgram.isNotBlank()) {
                        Text(
                            text = channel.currentProgram,
                            color = RoonColors.NrkBlue,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (channel.currentTimeRange.isNotBlank()) {
                        Text(
                            text = channel.currentTimeRange,
                            color = RoonColors.TextMuted,
                            fontSize = 11.sp
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.sheets_close), tint = RoonColors.TextSecondary)
                }
            }

            Button(
                onClick = { onPlayChannel(channel) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = RoonColors.NrkBlue,
                    contentColor = Color(0xFF0A1018)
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

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "schedule_header") {
                    Text(
                        text = stringResource(R.string.b9_sheets_nrk_schedule_title),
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
                                .padding(vertical = 16.dp),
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
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (entry.isCurrent) RoonColors.SurfaceElevated else RoonColors.Background)
                                .border(
                                    1.dp,
                                    if (entry.isCurrent) RoonColors.NrkBlue else RoonColors.Hairline,
                                    RoundedCornerShape(8.dp)
                                )
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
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
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (entry.isCurrent) {
                                    Text(
                                        text = stringResource(R.string.b9_sheets_nrk_now_on_air),
                                        color = Color(0xFF0A1018),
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
                        }
                    }
                }

                if (nrkPodcasts.isNotEmpty()) {
                    item(key = "nrk_podcasts_header") {
                        Spacer(Modifier.height(6.dp))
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
                                .clip(RoundedCornerShape(8.dp))
                                .background(RoonColors.Background)
                                .border(1.dp, RoonColors.Hairline, RoundedCornerShape(8.dp))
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
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

/**
 * Show notes / book description sheet for the currently playing podcast episode or audiobook,
 * with an always-visible "Go to series" button.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoonNowPlayingPocketNotesSheet(
    state: RoonUiState,
    onOpenSeries: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val np = state.nowPlaying
    val rawNotes = state.pocketEpisodeDetails?.showNotes?.takeIf { it.isNotBlank() }
        ?: np.epgShowDescription.takeIf { it.isNotBlank() }
        ?: ""
    val cleanNotes = remember(rawNotes) { stripHtmlTags(rawNotes) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = RoonColors.Surface,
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
                    modifier = Modifier.size(52.dp),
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
                        fontSize = 17.sp,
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
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.sheets_close), tint = RoonColors.TextSecondary)
                }
            }

            // Always-visible "Go to series" button
            OutlinedButton(
                onClick = onOpenSeries,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, RoonColors.RoonGold.copy(alpha = 0.7f))
            ) {
                Icon(TrmIcons.Podcasts, contentDescription = null, tint = RoonColors.RoonGold, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.b9_sheets_go_to_series),
                    color = RoonColors.RoonGold,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            HorizontalDivider(color = RoonColors.Hairline, thickness = 1.dp)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp, max = 380.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                when {
                    state.isPocketEpisodeDetailLoading && cleanNotes.isBlank() -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = RoonColors.RoonGold
                            )
                            Spacer(Modifier.width(8.dp))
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
                            fontSize = 13.sp,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    }

                    else -> {
                        Text(
                            text = cleanNotes,
                            color = RoonColors.TextPrimary,
                            fontSize = 14.sp,
                            lineHeight = 21.sp
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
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
