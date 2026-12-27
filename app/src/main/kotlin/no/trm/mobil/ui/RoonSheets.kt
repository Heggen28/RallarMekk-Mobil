package no.trm.mobil.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import no.trm.mobil.R
import no.trm.mobil.core.TunnelState
import no.trm.mobil.lyrion.BoardTile
import no.trm.mobil.lyrion.LyrionFormatters
import no.trm.mobil.lyrion.LyrionPlayer
import no.trm.mobil.lyrion.NowPlayingState
import no.trm.mobil.lyrion.SignalPathNode
import no.trm.mobil.player.PhonePlayerPhase
import no.trm.mobil.player.PhonePlayerStatus

@Composable
fun RoonNowPlayingScreen(
    ui: RoonUiState,
    tunnelState: TunnelState,
    phonePlayerStatus: PhonePlayerStatus,
    controller: RoonController
) {
    BackHandler {
        controller.setNowPlayingOpen(false)
    }

    val np = ui.nowPlaying
    val isPhoneZone = phonePlayerStatus.virtualMac.isNotBlank() &&
        ui.selectedMac.equals(phonePlayerStatus.virtualMac, ignoreCase = true)
    val isPlayingNow = np.mode == "play" || (isPhoneZone && phonePlayerStatus.phase == PhonePlayerPhase.PLAYING)
    val isSpokenWord = LyrionFormatters.isSpokenWordSource(np.source)
    val activeChapter = LyrionFormatters.findCurrentChapter(np.chapters, np.posSec)

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = RoonColors.Background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Topplinje med sentrert sonenavn
            Row(
                modifier = Modifier.fillMaxWidth(),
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
                        .padding(horizontal = 10.dp, vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (isPhoneZone) stringResource(R.string.sheets_this_phone_upper) else stringResource(R.string.sheets_remote_control_upper),
                        fontSize = 10.sp,
                        letterSpacing = 1.2.sp,
                        fontWeight = if (isPhoneZone) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isPhoneZone) RoonColors.TunnelCyan else RoonColors.TextMuted
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (isPhoneZone) phonePlayerStatus.playerName else (ui.selectedPlayer?.name ?: stringResource(R.string.sheets_no_zone)),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = RoonColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.width(3.dp))
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = stringResource(R.string.sheets_switch_or_transfer_zone),
                            tint = RoonColors.TextSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
                IconButton(onClick = { controller.stopPlayback() }) {
                    Icon(
                        imageVector = TrmIcons.Stop,
                        contentDescription = stringResource(R.string.sheets_stop_playback),
                        tint = RoonColors.ErrorRed
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // Stort kvadratisk omslag med Lyrion fallback
            LyrionArtwork(
                imagePath = np.artworkPath,
                fallbackImagePath = np.fallbackArtworkPath,
                fallbackText = np.badge,
                modifier = Modifier
                    .widthIn(max = 300.dp)
                    .fillMaxWidth(0.80f)
                    .aspectRatio(1f),
                cornerRadiusDp = 10
            )

            Spacer(Modifier.height(18.dp))

            val hasTrack = np.mode != "stop" || !NowPlayingState.isIdleTitle(np.title)
            val displayTitle = if (NowPlayingState.isIdleTitle(np.title)) {
                stringResource(R.string.models_nothing_playing)
            } else {
                np.title
            }

            // 1. Tittel (klikkbar -> låtinfo)
            Text(
                text = displayTitle,
                fontFamily = FontFamily.Serif,
                fontSize = 23.sp,
                lineHeight = 29.sp,
                fontWeight = FontWeight.SemiBold,
                color = RoonColors.TextPrimary,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .then(
                        if (hasTrack) Modifier.clickable { controller.setTrackInfoOpen(true) } else Modifier
                    )
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            )

            // 2. Artist / Forfatter / Podkast (klikkbar -> artistvisning)
            val line2 = np.artist.ifBlank { np.subtitle }
            if (line2.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = line2,
                    color = RoonColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .then(
                            if (hasTrack) Modifier.clickable { controller.openNowPlayingArtist() } else Modifier
                        )
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }

            // 3. Album / Kapittel / Program (klikkbar -> albumvisning)
            val line3 = listOfNotNull(
                np.album.takeIf { it.isNotBlank() && it != line2 },
                activeChapter?.title
            ).joinToString(" · ")
            if (line3.isNotBlank()) {
                Spacer(Modifier.height(1.dp))
                Text(
                    text = line3,
                    color = RoonColors.TextSecondary,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .then(
                            if (hasTrack && (np.album.isNotBlank() || np.chapters.isNotEmpty())) {
                                Modifier.clickable { controller.openNowPlayingAlbum() }
                            } else Modifier
                        )
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }

            Spacer(Modifier.height(12.dp))

            // Signalsti- og lydkvalitetspille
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
                    .clickable { controller.setSignalPathOpen(true) }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(
                            if (tunnelState is TunnelState.ConnectedLan || tunnelState is TunnelState.ConnectedSsh)
                                RoonColors.SignalViolet
                            else
                                RoonColors.TextMuted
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

            if (ui.undoPosSec != null && !np.isLive) {
                Spacer(Modifier.height(14.dp))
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

            Spacer(Modifier.height(18.dp))

            // 3 rene avspillingskontroller: Direkte radio / Lydbok & Podkast / Musikk
            when {
                np.isLive -> NrkLiveTransportBlock(ui = ui, isPlayingOverride = isPlayingNow, controller = controller)
                isSpokenWord -> SpokenWordTransportBlock(ui = ui, isPlayingOverride = isPlayingNow, controller = controller)
                else -> StandardMusicTransportBlock(ui = ui, isPlayingOverride = isPlayingNow, controller = controller)
            }

            Spacer(Modifier.height(22.dp))

            // Bunnrad med hurtigvalg
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { controller.setSignalPathOpen(true) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(8.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, RoonColors.Hairline),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    Text(stringResource(R.string.sheets_signal_path), fontSize = 12.sp, color = RoonColors.TextPrimary, maxLines = 1)
                }

                if (np.chapters.isNotEmpty()) {
                    OutlinedButton(
                        onClick = { controller.setChaptersOpen(true) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, RoonColors.Hairline),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        Icon(TrmIcons.MenuBook, contentDescription = null, modifier = Modifier.size(14.dp), tint = RoonColors.TextPrimary)
                        Spacer(Modifier.width(4.dp))
                        Text(
                            if (np.source == "nrk_prog") stringResource(R.string.sheets_segments) else stringResource(R.string.sheets_chapters),
                            fontSize = 12.sp,
                            color = RoonColors.TextPrimary,
                            maxLines = 1
                        )
                    }
                } else if (!np.isLive && !isSpokenWord && (np.queueTracks.isNotEmpty() || np.queueTotal > 0)) {
                    OutlinedButton(
                        onClick = { controller.setQueueSheetOpen(true) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, RoonColors.Hairline),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        Icon(TrmIcons.QueueMusic, contentDescription = null, modifier = Modifier.size(15.dp), tint = RoonColors.TextPrimary)
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.sheets_queue_with_count, np.queueTotal), fontSize = 12.sp, color = RoonColors.TextPrimary, maxLines = 1)
                    }
                }

                if (np.source == "pocket") {
                    OutlinedButton(
                        onClick = { controller.markPocketDone() },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, RoonColors.PocketCoral),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp), tint = RoonColors.PocketCoral)
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.sheets_done), fontSize = 12.sp, color = RoonColors.PocketCoral, maxLines = 1)
                    }
                }

                OutlinedButton(
                    onClick = { controller.setZoneSheetOpen(true) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(8.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, RoonColors.Hairline),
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

        // Storytel / Pocket Casts-stil: ⏮ · -15s · ▶/❚❚ · +30s · ⏭
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { controller.jumpChapterDelta(-1) }) {
                Icon(
                    imageVector = TrmIcons.SkipPrevious,
                    contentDescription = if (np.chapters.isNotEmpty()) stringResource(R.string.sheets_prev_chapter) else stringResource(R.string.sheets_minus_5_min),
                    tint = RoonColors.TextSecondary,
                    modifier = Modifier.size(26.dp)
                )
            }
            OutlinedButton(
                onClick = { controller.seekTo(np.posSec - 15) },
                shape = RoundedCornerShape(999.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, RoonColors.Hairline),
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
                onClick = { controller.seekTo(np.posSec + 30) },
                shape = RoundedCornerShape(999.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, RoonColors.Hairline),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(stringResource(R.string.sheets_plus_30s), color = RoonColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            IconButton(onClick = { controller.jumpChapterDelta(1) }) {
                Icon(
                    imageVector = TrmIcons.SkipNext,
                    contentDescription = if (np.chapters.isNotEmpty()) stringResource(R.string.sheets_next_chapter) else stringResource(R.string.sheets_plus_5_min),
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
                text = if (np.lagSec > 0) stringResource(R.string.sheets_timeshift_lag, LyrionFormatters.formatHms(np.lagSec))
                else stringResource(R.string.sheets_live_badge),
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
                border = androidx.compose.foundation.BorderStroke(1.dp, RoonColors.Hairline),
                contentPadding = PaddingValues(horizontal = 9.dp, vertical = 6.dp)
            ) {
                Text(stringResource(R.string.sheets_from_start), fontSize = 11.sp, color = RoonColors.TextPrimary)
            }
            OutlinedButton(
                onClick = { controller.seekLiveLag(np.lagSec + 30) },
                shape = RoundedCornerShape(8.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, RoonColors.Hairline),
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
                    border = androidx.compose.foundation.BorderStroke(1.dp, RoonColors.Hairline),
                    contentPadding = PaddingValues(horizontal = 9.dp, vertical = 6.dp)
                ) {
                    Text(stringResource(R.string.sheets_plus_30s), fontSize = 11.sp, color = RoonColors.TextPrimary)
                }
            }
            OutlinedButton(
                onClick = { controller.seekLiveLag(0) },
                shape = RoundedCornerShape(8.dp),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    if (np.lagSec > 0) RoonColors.ErrorRed else RoonColors.Hairline
                ),
                contentPadding = PaddingValues(horizontal = 9.dp, vertical = 6.dp)
            ) {
                Text(
                    stringResource(R.string.sheets_live),
                    fontSize = 11.sp,
                    color = if (np.lagSec > 0) RoonColors.ErrorRed else RoonColors.TextSecondary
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
            Text(
                text = stringResource(R.string.sheets_play_queue_with_count, np.queueTotal),
                fontFamily = FontFamily.Serif,
                fontSize = 19.sp,
                fontWeight = FontWeight.SemiBold,
                color = RoonColors.TextPrimary
            )
            if (np.queueTracks.isEmpty()) {
                Text(stringResource(R.string.sheets_queue_empty), color = RoonColors.TextSecondary, fontSize = 13.sp, modifier = Modifier.padding(bottom = 16.dp))
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(np.queueTracks) { tr ->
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
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LyrionArtwork(
                                imagePath = tr.imagePath,
                                fallbackText = (tr.index + 1).toString(),
                                modifier = Modifier.size(40.dp),
                                cornerRadiusDp = 4
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tr.title,
                                    color = if (tr.isCurrent) RoonColors.SignalViolet else RoonColors.TextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = if (tr.isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (tr.artist.isNotBlank()) {
                                    Text(
                                        text = tr.artist,
                                        color = RoonColors.TextSecondary,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (tr.durationSec > 0) {
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = LyrionFormatters.formatHms(tr.durationSec),
                                    color = RoonColors.TextMuted,
                                    fontSize = 11.sp
                                )
                            }
                        }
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
                if (selected) RoonColors.LosslessGreen.copy(alpha = 0.7f) else RoonColors.Hairline,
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
                        isRecent -> stringResource(R.string.sheets_recently_used_single)
                        else -> null
                    },
                    if (isThisPhone) stringResource(R.string.sheets_this_phone) else p.modelName.takeIf { it.isNotBlank() },
                    if (!p.connected) stringResource(R.string.sheets_disconnected) else if (p.isPlaying) stringResource(R.string.sheets_now_playing) else if (p.power) stringResource(R.string.sheets_ready) else stringResource(R.string.sheets_standby)
                ).joinToString(" · "),
                color = if (selected) RoonColors.LosslessGreen else RoonColors.TextSecondary,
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
        } else if (p.connected && canTransfer) {
            Spacer(Modifier.width(8.dp))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(RoonColors.Background)
                    .border(1.dp, RoonColors.Hairline, RoundedCornerShape(999.dp))
                    .clickable(enabled = !ui.isTransferringZone) {
                        controller.transferPlaybackToZone(p.id)
                    }
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = TrmIcons.SwapHoriz,
                    contentDescription = stringResource(R.string.sheets_transfer_playback),
                    tint = RoonColors.TunnelCyan,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.sheets_transfer),
                    color = RoonColors.TextPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        } else if (p.connected) {
            Spacer(Modifier.width(8.dp))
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
                    onClick = { controller.openNowPlayingArtist() }
                )
            }
            if (np.album.isNotBlank()) {
                TrackInfoMetaRow(
                    label = stringResource(R.string.sheets_track_info_album),
                    value = np.album,
                    actionLabel = stringResource(R.string.sheets_open),
                    onClick = { controller.openNowPlayingAlbum() }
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
                border = androidx.compose.foundation.BorderStroke(1.dp, RoonColors.Hairline)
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
        border = androidx.compose.foundation.BorderStroke(1.dp, RoonColors.Hairline),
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
                        border = androidx.compose.foundation.BorderStroke(1.dp, RoonColors.Hairline),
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
                            border = androidx.compose.foundation.BorderStroke(1.dp, RoonColors.Hairline),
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
