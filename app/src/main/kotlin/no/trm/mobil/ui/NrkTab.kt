@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package no.trm.mobil.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import no.trm.mobil.R
import no.trm.mobil.lyrion.BoardTile
import no.trm.mobil.lyrion.NrkChannel
import no.trm.mobil.lyrion.NrkEpisode
import no.trm.mobil.lyrion.NrkPageItem
import no.trm.mobil.lyrion.NrkSearchHit

private fun isChannelPlayingNow(ch: NrkChannel, ui: RoonUiState): Boolean {
    val np = ui.nowPlaying
    if (np.source != "nrk_live" || np.mode != "play") return false
    return ch.id.equals(np.channel, ignoreCase = true) ||
        ch.name.equals(np.liveChannelName, ignoreCase = true) ||
        ch.name.equals(np.channel, ignoreCase = true) ||
        (ch.tag.isNotBlank() && ch.tag.equals(np.channel, ignoreCase = true))
}

/**
 * NRK Radio tab with live EPG channel cards, split click grammar (row -> EPG & podcasts sheet,
 * dedicated play button -> immediate playback), podcasts, explore categories, and search.
 */
@Composable
fun RoonNrkTab(
    ui: RoonUiState,
    controller: RoonController,
    deviceLayout: TrmDeviceLayout = TrmDeviceLayout.PHONE_PORTRAIT
) {
    var searchDraft by remember(ui.nrkSearchQuery) { mutableStateOf(ui.nrkSearchQuery) }

    val pills = NrkSubTab.entries.map { sub ->
        RoonFilterPill(
            id = "nrk_${sub.name}",
            label = stringResource(sub.labelRes),
            selected = ui.nrkSubTab == sub && ui.nrkSearchHits == null && ui.nrkSeriesDetail == null,
            accentColor = RoonColors.NrkBlue,
            onClick = { controller.switchNrkSubTab(sub) }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        RoonCompactFilterBar(
            pills = pills,
            searchQuery = searchDraft,
            onSearchQueryChange = { searchDraft = it },
            searchPlaceholder = stringResource(R.string.tabs_search_nrk),
            onSearchSubmit = { controller.searchNrk(searchDraft) },
            onSearchClear = {
                searchDraft = ""
                controller.searchNrk("")
            },
            accentColor = RoonColors.NrkBlue
        )

        if (ui.isNrkLoading && ui.nrkChannels.isEmpty() && ui.nrkSeriesDetail == null && ui.nrkPageItems.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = RoonColors.NrkBlue, modifier = Modifier.size(28.dp))
            }
            return
        }

        val series = ui.nrkSeriesDetail
        val hits = ui.nrkSearchHits

        if (deviceLayout.useMasterDetailLists && series != null) {
            Row(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .weight(0.45f)
                        .fillMaxHeight()
                ) {
                    if (hits != null) {
                        NrkSearchResultsView(hits = hits, query = ui.nrkSearchQuery, ui = ui, controller = controller)
                    } else {
                        when (ui.nrkSubTab) {
                            NrkSubTab.FOR_YOU -> NrkForYouView(ui = ui, controller = controller)
                            NrkSubTab.EXPLORE -> NrkExploreView(ui = ui, controller = controller)
                            NrkSubTab.LIVE -> NrkLiveChannelsView(ui = ui, controller = controller)
                        }
                    }
                }
                VerticalDivider(color = RoonColors.Hairline, thickness = 1.dp)
                Box(
                    modifier = Modifier
                        .weight(0.55f)
                        .fillMaxHeight()
                ) {
                    NrkSeriesDetailView(ui = ui, controller = controller, showBackRow = false)
                }
            }
            return
        }

        if (series != null) {
            NrkSeriesDetailView(ui = ui, controller = controller)
            return
        }

        if (hits != null) {
            NrkSearchResultsView(hits = hits, query = ui.nrkSearchQuery, ui = ui, controller = controller)
            return
        }

        when (ui.nrkSubTab) {
            NrkSubTab.FOR_YOU -> NrkForYouView(ui = ui, controller = controller)
            NrkSubTab.EXPLORE -> NrkExploreView(ui = ui, controller = controller)
            NrkSubTab.LIVE -> NrkLiveChannelsView(ui = ui, controller = controller)
        }
    }
}

@Composable
private fun NrkForYouView(
    ui: RoonUiState,
    controller: RoonController
) {
    val defaultSectionTitle = stringResource(R.string.tabs_nrk_recommended)
    val grouped = remember(ui.nrkForYouItems, defaultSectionTitle) {
        ui.nrkForYouItems
            .groupBy { it.section.ifBlank { defaultSectionTitle } }
            .entries
            .take(5)
            .toList()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 8.dp, horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        if (ui.nrkChannels.isNotEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.tabs_nrk_live_now),
                    fontFamily = FontFamily.Serif,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = RoonColors.TextPrimary
                )
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(ui.nrkChannels.take(12), key = { it.id }) { ch ->
                        val isPlaying = isChannelPlayingNow(ch, ui)
                        NrkLiveChannelCard(
                            ch = ch,
                            isPlaying = isPlaying,
                            onOpenDetail = { controller.openNrkChannelDetail(ch) },
                            onPlay = { controller.playNrkChannel(ch) }
                        )
                    }
                }
            }
        }

        if (ui.nrkFavorites.isNotEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.tabs_nrk_favorites_podcasts),
                    fontFamily = FontFamily.Serif,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = RoonColors.TextPrimary
                )
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (fav in ui.nrkFavorites) {
                        NrkFavoriteRow(fav = fav, ui = ui, controller = controller)
                    }
                }
            }
        }

        for ((secTitle, items) in grouped) {
            item {
                Text(
                    text = secTitle,
                    fontFamily = FontFamily.Serif,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = RoonColors.TextPrimary
                )
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(items) { item ->
                        NrkPageItemCarouselCard(item = item, controller = controller)
                    }
                }
            }
        }
    }
}

/**
 * Horizontal live NRK channel card with EPG program title, gold active indicator,
 * and split click grammar (card opens EPG & podcasts sheet; play button starts playback).
 */
@Composable
private fun NrkLiveChannelCard(
    ch: NrkChannel,
    isPlaying: Boolean,
    onOpenDetail: () -> Unit,
    onPlay: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(142.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (isPlaying) RoonColors.RoonGold.copy(alpha = 0.12f) else RoonColors.Surface)
            .border(
                width = if (isPlaying) 1.5.dp else 1.dp,
                color = if (isPlaying) RoonColors.RoonGold else RoonColors.Hairline,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onOpenDetail)
            .padding(8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
        ) {
            LyrionArtwork(
                imagePath = ch.imagePath,
                fallbackText = ch.tag.ifBlank { "NRK" },
                modifier = Modifier.fillMaxSize(),
                cornerRadiusDp = 6
            )
            if (isPlaying) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(RoonColors.RoonGold)
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Icon(
                        imageVector = TrmIcons.GraphicEq,
                        contentDescription = stringResource(R.string.b9_lists_nrk_playing_now),
                        tint = Color(0xFF0E1014),
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(if (isPlaying) RoonColors.RoonGold else RoonColors.NrkBlue)
                    .clickable(onClick = onPlay),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = stringResource(R.string.tabs_cd_play),
                    tint = Color(0xFF0A1018),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = if (isPlaying) stringResource(R.string.b9_lists_nrk_playing_now).uppercase() else stringResource(R.string.tabs_nrk_live_badge),
                color = if (isPlaying) RoonColors.RoonGold else RoonColors.NrkBlue,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            if (ch.currentTimeRange.isNotBlank()) {
                Text(
                    text = ch.currentTimeRange,
                    color = RoonColors.TextMuted,
                    fontSize = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Text(
            text = ch.name.removePrefix("NRK "),
            color = if (isPlaying) RoonColors.RoonGold else RoonColors.TextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (ch.currentProgram.isNotBlank()) {
            Text(
                text = ch.currentProgram,
                color = RoonColors.TextSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (ch.programProgress > 0f) {
            Spacer(Modifier.height(4.dp))
            LinearProgressIndicator(
                progress = { ch.programProgress.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .clip(RoundedCornerShape(99.dp)),
                color = if (isPlaying) RoonColors.RoonGold else RoonColors.NrkBlue,
                trackColor = RoonColors.Hairline
            )
        }
    }
}

@Composable
private fun NrkFavoriteRow(
    fav: BoardTile,
    ui: RoonUiState,
    controller: RoonController
) {
    val isLive = fav.kind == "nrk_live"
    val matchingChannel = remember(ui.nrkChannels, fav.ref, fav.name) {
        if (!isLive) null
        else ui.nrkChannels.firstOrNull {
            it.id.equals(fav.ref, ignoreCase = true) || it.name.equals(fav.name, ignoreCase = true)
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(RoonColors.Surface)
            .border(1.dp, RoonColors.Hairline, RoundedCornerShape(8.dp))
            .clickable {
                if (isLive && matchingChannel != null) {
                    controller.openNrkChannelDetail(matchingChannel)
                } else if (isLive) {
                    controller.playTile(fav)
                } else {
                    val ref = if (fav.kind == "nrk_series") "serie:${fav.ref}" else fav.ref
                    controller.openNrkSeries(ref, fav.name)
                }
            }
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LyrionArtwork(
            imagePath = fav.imagePath,
            fallbackText = "NRK",
            modifier = Modifier.size(48.dp),
            cornerRadiusDp = 6
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = fav.name,
                color = RoonColors.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val subText = when {
                isLive && !matchingChannel?.currentProgram.isNullOrBlank() -> matchingChannel!!.currentProgram
                isLive -> stringResource(R.string.tabs_nrk_live_channel_timeshift)
                else -> stringResource(R.string.tabs_nrk_podcast)
            }
            Text(
                text = subText,
                color = RoonColors.TextSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(RoonColors.NrkBlue)
                .clickable { controller.playTile(fav) },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = stringResource(R.string.tabs_cd_play),
                tint = Color(0xFF0A1018),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun NrkPageItemCarouselCard(
    item: NrkPageItem,
    controller: RoonController
) {
    Column(
        modifier = Modifier
            .width(136.dp)
            .clickable {
                val ref = if (item.kind == "series") "serie:${item.id}" else item.id
                controller.openNrkSeries(ref, item.title)
            }
    ) {
        LyrionArtwork(
            imagePath = item.imagePath,
            fallbackText = item.title,
            modifier = Modifier.size(136.dp),
            cornerRadiusDp = 8
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = item.title,
            color = RoonColors.TextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun NrkExploreView(
    ui: RoonUiState,
    controller: RoonController
) {
    val openPageId = ui.nrkOpenPageId
    if (openPageId == null) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(ui.nrkCategoryPages.chunked(2)) { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    for (page in pair) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(68.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(RoonColors.Surface)
                                .border(1.dp, RoonColors.Hairline, RoundedCornerShape(8.dp))
                                .clickable { controller.openNrkCategoryPage(page) }
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LyrionArtwork(
                                imagePath = page.imagePath,
                                fallbackText = page.title,
                                modifier = Modifier.size(50.dp),
                                cornerRadiusDp = 6
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = page.title,
                                color = RoonColors.TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { controller.navigateNrkBack() }
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.tabs_cd_back), tint = RoonColors.NrkBlue, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(ui.nrkOpenPageTitle.ifBlank { stringResource(R.string.tabs_nrk_categories) }, color = RoonColors.NrkBlue, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        if (ui.isNrkLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = RoonColors.NrkBlue, modifier = Modifier.size(28.dp))
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(ui.nrkPageItems.chunked(2)) { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        for (item in pair) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        val ref = if (item.kind == "series") "serie:${item.id}" else item.id
                                        controller.openNrkSeries(ref, item.title)
                                    }
                            ) {
                                LyrionArtwork(
                                    imagePath = item.imagePath,
                                    fallbackText = item.title,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1f),
                                    cornerRadiusDp = 8
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = item.title,
                                    color = RoonColors.TextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (item.section.isNotBlank()) {
                                    Text(
                                        text = item.section,
                                        color = RoonColors.TextSecondary,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun NrkSeriesDetailView(
    ui: RoonUiState,
    controller: RoonController,
    showBackRow: Boolean = true
) {
    val detail = ui.nrkSeriesDetail ?: return
    var contextEpisode by remember { mutableStateOf<NrkEpisode?>(null) }

    contextEpisode?.let { ep ->
        RoonMediaContextSheet(
            title = ep.title,
            subtitle = detail.title,
            imagePath = ep.imagePath ?: detail.imagePath,
            accentColor = RoonColors.NrkBlue,
            onDismiss = { contextEpisode = null },
            onPlayNow = { controller.playNrkEpisode(ep) }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            if (showBackRow) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { controller.navigateNrkBack() }
                        .padding(bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.tabs_cd_back), tint = RoonColors.NrkBlue, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.tabs_back_to_nrk), color = RoonColors.NrkBlue, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                LyrionArtwork(
                    imagePath = detail.imagePath,
                    fallbackText = detail.title,
                    modifier = Modifier.size(92.dp),
                    cornerRadiusDp = 8
                )
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = detail.title,
                        fontFamily = FontFamily.Serif,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = RoonColors.TextPrimary
                    )
                    Text(
                        text = pluralStringResource(R.plurals.tabs_episodes_count, detail.episodes.size, detail.episodes.size),
                        color = RoonColors.TextSecondary,
                        fontSize = 12.sp
                    )
                }
            }
        }
        items(detail.episodes, key = { it.id.ifBlank { it.title } }) { ep ->
            val durMin = if (ep.durationSec > 0) stringResource(R.string.tabs_duration_min, (ep.durationSec / 60).coerceAtLeast(1)) else ""
            val meta = listOf(ep.date.take(10), durMin).filter { it.isNotBlank() }.joinToString(" · ")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(RoonColors.Surface)
                    .border(1.dp, RoonColors.Hairline, RoundedCornerShape(8.dp))
                    .combinedClickable(
                        onClick = { controller.playNrkEpisode(ep) },
                        onLongClick = { contextEpisode = ep }
                    )
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LyrionArtwork(
                    imagePath = ep.imagePath ?: detail.imagePath,
                    fallbackText = "NRK",
                    modifier = Modifier.size(52.dp),
                    cornerRadiusDp = 6
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    if (meta.isNotBlank()) {
                        Text(meta, color = RoonColors.NrkBlue, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    }
                    Text(
                        text = ep.title,
                        color = RoonColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (ep.subtitle.isNotBlank()) {
                        Text(
                            text = ep.subtitle,
                            color = RoonColors.TextSecondary,
                            fontSize = 12.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = { contextEpisode = ep },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = stringResource(R.string.b9_lists_cd_more_options),
                        tint = RoonColors.TextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(Modifier.width(4.dp))
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(RoonColors.NrkBlue)
                        .clickable { controller.playNrkEpisode(ep) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = stringResource(R.string.tabs_cd_play), tint = Color(0xFF0A1018), modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun NrkSearchResultsView(
    hits: List<NrkSearchHit>,
    query: String,
    ui: RoonUiState,
    controller: RoonController
) {
    var contextHit by remember { mutableStateOf<NrkSearchHit?>(null) }

    val resolveChannelForHit: (NrkSearchHit) -> NrkChannel = { hit ->
        ui.nrkChannels.firstOrNull {
            it.id.equals(hit.id, ignoreCase = true) || it.name.equals(hit.title, ignoreCase = true)
        } ?: NrkChannel(
            id = hit.id,
            name = hit.title,
            imagePath = hit.imagePath,
            currentProgram = hit.subtitle
        )
    }

    val openSeriesForEpisodeHit: (NrkSearchHit) -> Unit = { hit ->
        val rawSeries = hit.subtitle.substringBefore(" · ").trim()
        val seriesTitle = rawSeries.ifBlank { hit.title }
        val siblingSeries = hits.firstOrNull {
            it.kind != "episode" && it.kind != "channel" &&
                (it.title.equals(seriesTitle, ignoreCase = true) ||
                    (rawSeries.isNotBlank() && it.title.contains(rawSeries, ignoreCase = true)))
        }
        val knownForYou = ui.nrkForYouItems.firstOrNull {
            it.title.equals(seriesTitle, ignoreCase = true)
        }
        val knownFav = ui.nrkFavorites.firstOrNull {
            it.kind != "nrk_live" && it.name.equals(seriesTitle, ignoreCase = true)
        }
        when {
            siblingSeries != null -> {
                val ref = if (siblingSeries.kind == "series") "serie:${siblingSeries.id}" else siblingSeries.id
                controller.openNrkSeries(ref, siblingSeries.title)
            }
            knownForYou != null -> {
                val ref = if (knownForYou.kind == "series") "serie:${knownForYou.id}" else knownForYou.id
                controller.openNrkSeries(ref, knownForYou.title)
            }
            knownFav != null -> {
                val ref = if (knownFav.kind == "nrk_series") "serie:${knownFav.ref}" else knownFav.ref
                controller.openNrkSeries(ref, knownFav.name)
            }
            rawSeries.isNotBlank() -> controller.searchNrk(rawSeries)
            else -> controller.openNrkSeries(hit.id, seriesTitle)
        }
    }

    contextHit?.let { hit ->
        when (hit.kind) {
            "channel" -> {
                val ch = resolveChannelForHit(hit)
                RoonMediaContextSheet(
                    title = hit.title,
                    subtitle = hit.subtitle,
                    imagePath = hit.imagePath,
                    accentColor = RoonColors.NrkBlue,
                    onDismiss = { contextHit = null },
                    onPlayNow = { controller.playNrkSearchHit(hit) },
                    goToSeriesLabel = stringResource(R.string.b9_lists_action_go_to_channel),
                    onGoToSeries = { controller.openNrkChannelDetail(ch) }
                )
            }
            "episode" -> {
                RoonMediaContextSheet(
                    title = hit.title,
                    subtitle = hit.subtitle,
                    imagePath = hit.imagePath,
                    accentColor = RoonColors.NrkBlue,
                    onDismiss = { contextHit = null },
                    onPlayNow = { controller.playNrkSearchHit(hit) },
                    onGoToSeries = { openSeriesForEpisodeHit(hit) }
                )
            }
            else -> {
                val ref = if (hit.kind == "series") "serie:${hit.id}" else hit.id
                RoonMediaContextSheet(
                    title = hit.title,
                    subtitle = hit.subtitle,
                    imagePath = hit.imagePath,
                    accentColor = RoonColors.NrkBlue,
                    onDismiss = { contextHit = null },
                    onGoToSeries = { controller.openNrkSeries(ref, hit.title) }
                )
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { controller.navigateNrkBack() }
                    .padding(bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.tabs_cd_back), tint = RoonColors.NrkBlue, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.tabs_nrk_search_hits, query, hits.size), color = RoonColors.NrkBlue, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
        }
        items(hits, key = { "${it.kind}_${it.id}" }) { hit ->
            val isPlayableHit = hit.kind == "episode" || hit.kind == "channel"
            val onRowTap: () -> Unit = {
                when (hit.kind) {
                    "channel" -> controller.openNrkChannelDetail(resolveChannelForHit(hit))
                    "episode" -> openSeriesForEpisodeHit(hit)
                    else -> {
                        val ref = if (hit.kind == "series") "serie:${hit.id}" else hit.id
                        controller.openNrkSeries(ref, hit.title)
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(RoonColors.Surface)
                    .border(1.dp, RoonColors.Hairline, RoundedCornerShape(8.dp))
                    .combinedClickable(
                        onClick = onRowTap,
                        onLongClick = { contextHit = hit }
                    )
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LyrionArtwork(
                    imagePath = hit.imagePath,
                    fallbackText = "NRK",
                    modifier = Modifier.size(48.dp),
                    cornerRadiusDp = 6
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(hit.title, color = RoonColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (hit.subtitle.isNotBlank()) {
                        Text(hit.subtitle, color = RoonColors.TextSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                IconButton(
                    onClick = { contextHit = hit },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = stringResource(R.string.b9_lists_cd_more_options),
                        tint = RoonColors.TextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
                if (isPlayableHit) {
                    Spacer(Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(RoonColors.NrkBlue)
                            .clickable { controller.playNrkSearchHit(hit) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = stringResource(R.string.tabs_cd_play),
                            tint = Color(0xFF0A1018),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                } else {
                    Icon(
                        imageVector = TrmIcons.ChevronRight,
                        contentDescription = null,
                        tint = RoonColors.NrkBlue
                    )
                }
            }
        }
    }
}

/**
 * Full live NRK channel list with live EPG metadata, active gold indicator,
 * and split click grammar (row -> EPG & podcasts sheet; play button -> immediate playback).
 */
@Composable
private fun NrkLiveChannelsView(
    ui: RoonUiState,
    controller: RoonController
) {
    var contextChannel by remember { mutableStateOf<NrkChannel?>(null) }

    contextChannel?.let { ch ->
        RoonMediaContextSheet(
            title = ch.name,
            subtitle = ch.currentProgram,
            imagePath = ch.imagePath,
            accentColor = RoonColors.NrkBlue,
            onDismiss = { contextChannel = null },
            onPlayNow = { controller.playNrkChannel(ch) },
            goToSeriesLabel = stringResource(R.string.b9_lists_action_go_to_channel),
            onGoToSeries = { controller.openNrkChannelDetail(ch) }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(ui.nrkChannels, key = { it.id }) { ch ->
            val isPlaying = isChannelPlayingNow(ch, ui)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isPlaying) RoonColors.RoonGold.copy(alpha = 0.11f) else RoonColors.Surface)
                    .border(
                        width = if (isPlaying) 1.5.dp else 1.dp,
                        color = if (isPlaying) RoonColors.RoonGold else RoonColors.Hairline,
                        shape = RoundedCornerShape(10.dp)
                    )
                    .combinedClickable(
                        onClick = { controller.openNrkChannelDetail(ch) },
                        onLongClick = { contextChannel = ch }
                    )
                    .padding(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(contentAlignment = Alignment.Center) {
                        LyrionArtwork(
                            imagePath = ch.imagePath,
                            fallbackText = ch.tag.ifBlank { "NRK" },
                            modifier = Modifier.size(52.dp),
                            cornerRadiusDp = 6
                        )
                        if (isPlaying) {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0x990E1014)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = TrmIcons.GraphicEq,
                                    contentDescription = stringResource(R.string.b9_lists_nrk_playing_now),
                                    tint = RoonColors.RoonGold,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = ch.name,
                                color = if (isPlaying) RoonColors.RoonGold else RoonColors.TextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (ch.currentTimeRange.isNotBlank()) {
                                Text(
                                    text = ch.currentTimeRange,
                                    color = if (isPlaying) RoonColors.RoonGold else RoonColors.NrkBlue,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                        if (ch.currentProgram.isNotBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = ch.currentProgram,
                                color = RoonColors.TextPrimary,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.b9_lists_nrk_epg_hint),
                                color = RoonColors.TextSecondary,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (ch.nextProgram.isNotBlank()) {
                            Text(
                                text = stringResource(R.string.b9_lists_nrk_next_program, ch.nextProgram),
                                color = RoonColors.TextMuted,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(
                        onClick = { contextChannel = ch },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = stringResource(R.string.b9_lists_cd_more_options),
                            tint = RoonColors.TextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(if (isPlaying) RoonColors.RoonGold else RoonColors.NrkBlue)
                            .clickable { controller.playNrkChannel(ch) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = stringResource(R.string.tabs_cd_play),
                            tint = Color(0xFF0A1018),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                if (ch.programProgress > 0f) {
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { ch.programProgress.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(RoundedCornerShape(99.dp)),
                        color = if (isPlaying) RoonColors.RoonGold else RoonColors.NrkBlue,
                        trackColor = RoonColors.Hairline
                    )
                }
            }
        }
    }
}
