@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package no.trm.mobil.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import no.trm.mobil.R
import no.trm.mobil.lyrion.LyrionFormatters
import no.trm.mobil.lyrion.StorytelBook

/**
 * Storytel tab with clean audiobook rows, progress indicators, split click grammar
 * (row -> audiobook details/chapters, play button -> immediate playback), and context menu.
 */
@Composable
fun RoonStorytelTab(
    ui: RoonUiState,
    controller: RoonController,
    deviceLayout: TrmDeviceLayout = TrmDeviceLayout.PHONE_PORTRAIT
) {
    var searchDraft by remember(ui.storytelSearchQuery) { mutableStateOf(ui.storytelSearchQuery) }
    var selectedBook by remember { mutableStateOf<StorytelBook?>(null) }
    var contextBook by remember { mutableStateOf<StorytelBook?>(null) }

    val pills = StorytelSubTab.entries.map { sub ->
        RoonFilterPill(
            id = "storytel_${sub.name}",
            label = stringResource(sub.labelRes),
            selected = ui.storytelSubTab == sub,
            accentColor = RoonColors.StorytelOrange,
            onClick = { controller.switchStorytelSubTab(sub) }
        )
    }

    contextBook?.let { book ->
        val isCurrent = ui.nowPlaying.storytelBookId == book.id && ui.nowPlaying.chapters.isNotEmpty()
        val extra = buildList {
            add(
                RoonContextMenuAction(
                    label = stringResource(R.string.b9_lists_storytel_book_details),
                    icon = TrmIcons.InfoOutline,
                    onClick = { selectedBook = book }
                )
            )
            if (isCurrent) {
                add(
                    RoonContextMenuAction(
                        label = stringResource(R.string.b9_lists_storytel_open_chapters),
                        icon = TrmIcons.MenuBook,
                        tint = RoonColors.StorytelOrange,
                        onClick = { controller.setChaptersOpen(true) }
                    )
                )
            }
        }
        RoonMediaContextSheet(
            title = book.title,
            subtitle = book.author,
            imagePath = book.imagePath,
            accentColor = RoonColors.StorytelOrange,
            onDismiss = { contextBook = null },
            onPlayNow = { controller.playStorytelBook(book) },
            extraActions = extra
        )
    }

    if (!deviceLayout.useMasterDetailLists && selectedBook != null) {
        val book = selectedBook!!
        StorytelBookDetailSheet(
            book = book,
            ui = ui,
            onPlay = {
                selectedBook = null
                controller.playStorytelBook(book)
            },
            onOpenChapters = {
                selectedBook = null
                controller.setChaptersOpen(true)
            },
            onDismiss = { selectedBook = null }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        RoonCompactFilterBar(
            pills = pills,
            searchQuery = searchDraft,
            onSearchQueryChange = { searchDraft = it },
            searchPlaceholder = stringResource(R.string.tabs_search_storytel),
            onSearchSubmit = {
                if (ui.storytelSubTab != StorytelSubTab.EXPLORE) {
                    controller.switchStorytelSubTab(StorytelSubTab.EXPLORE)
                }
                controller.searchStorytelExplore(searchDraft)
            },
            onSearchClear = {
                searchDraft = ""
                controller.searchStorytelExplore("")
            },
            accentColor = RoonColors.StorytelOrange
        )

        if (ui.storytelSubTab == StorytelSubTab.SHELF) {
            if (ui.isStorytelLoading && ui.storytelBooks.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = RoonColors.StorytelOrange, modifier = Modifier.size(28.dp))
                }
                return
            }

            val shelfContent: @Composable () -> Unit = {
                val hero = ui.storytelBooks.firstOrNull()
                val rest = if (ui.storytelBooks.size > 1) ui.storytelBooks.drop(1) else emptyList()
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (hero != null) {
                        item {
                            StorytelHeroCard(
                                book = hero,
                                isPlaying = ui.nowPlaying.storytelBookId == hero.id && ui.nowPlaying.mode == "play",
                                onOpenDetail = { selectedBook = hero },
                                onPlay = { controller.playStorytelBook(hero) },
                                onMore = { contextBook = hero }
                            )
                        }
                    }
                    if (rest.isNotEmpty()) {
                        item {
                            Text(
                                text = stringResource(R.string.tabs_storytel_bookshelf),
                                fontFamily = FontFamily.Serif,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = RoonColors.TextPrimary
                            )
                        }
                        items(rest, key = { it.id }) { book ->
                            StorytelBookRow(
                                book = book,
                                isPlaying = ui.nowPlaying.storytelBookId == book.id && ui.nowPlaying.mode == "play",
                                isSelected = deviceLayout.useMasterDetailLists && selectedBook?.id == book.id,
                                onOpenDetail = { selectedBook = book },
                                onPlay = { controller.playStorytelBook(book) },
                                onMore = { contextBook = book }
                            )
                        }
                    }
                }
            }

            if (deviceLayout.useMasterDetailLists) {
                Row(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .weight(0.48f)
                            .fillMaxHeight()
                    ) {
                        shelfContent()
                    }
                    VerticalDivider(color = RoonColors.Hairline, thickness = 1.dp)
                    Box(
                        modifier = Modifier
                            .weight(0.52f)
                            .fillMaxHeight()
                    ) {
                        val book = selectedBook ?: ui.storytelBooks.firstOrNull()
                        if (book != null) {
                            StorytelBookDetailPane(
                                book = book,
                                ui = ui,
                                onPlay = { controller.playStorytelBook(book) },
                                onOpenChapters = { controller.setChaptersOpen(true) }
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = stringResource(R.string.b9_lists_storytel_select_book_hint),
                                    color = RoonColors.TextMuted,
                                    fontSize = 13.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            } else {
                shelfContent()
            }
            return
        }

        if (ui.storytelBreadcrumbs.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { controller.navigateStorytelBack() }
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.tabs_cd_back), tint = RoonColors.StorytelOrange, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = (listOf("Storytel") + ui.storytelBreadcrumbs.map { it.title }).joinToString(" / "),
                    color = RoonColors.StorytelOrange,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (ui.isStorytelExploreLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = RoonColors.StorytelOrange, modifier = Modifier.size(28.dp))
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(ui.storytelExploreItems) { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(RoonColors.Surface)
                            .border(1.dp, RoonColors.Hairline, RoundedCornerShape(8.dp))
                            .clickable {
                                if (item.hasItems) controller.openStorytelFolder(item)
                                else if (item.isAudio) controller.playStorytelBrowserItem(item)
                            }
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (item.imagePath != null) {
                            LyrionArtwork(
                                imagePath = item.imagePath,
                                fallbackText = stringResource(R.string.tabs_fallback_book),
                                modifier = Modifier.size(48.dp),
                                cornerRadiusDp = 5
                            )
                            Spacer(Modifier.width(12.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.name, color = RoonColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            if (item.subtitle.isNotBlank()) {
                                Text(item.subtitle, color = RoonColors.TextSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        Icon(
                            imageVector = if (item.hasItems) TrmIcons.ChevronRight else Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = if (item.isAudio) RoonColors.StorytelOrange else RoonColors.TextMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StorytelHeroCard(
    book: StorytelBook,
    isPlaying: Boolean,
    onOpenDetail: () -> Unit,
    onPlay: () -> Unit,
    onMore: () -> Unit
) {
    val rem = LyrionFormatters.formatRemaining(book.posSec, book.durationSec)
    val progress = if (book.durationSec > 0) (book.posSec.toFloat() / book.durationSec).coerceIn(0f, 1f) else 0f
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (isPlaying) RoonColors.RoonGold.copy(alpha = 0.1f) else RoonColors.SurfaceElevated)
            .border(
                width = if (isPlaying) 1.5.dp else 1.dp,
                color = if (isPlaying) RoonColors.RoonGold else RoonColors.Hairline,
                shape = RoundedCornerShape(10.dp)
            )
            .combinedClickable(
                onClick = onOpenDetail,
                onLongClick = onMore
            )
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.tabs_storytel_continue_listening),
                color = if (isPlaying) RoonColors.RoonGold else RoonColors.StorytelOrange,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
            IconButton(
                onClick = onMore,
                modifier = Modifier.size(28.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = stringResource(R.string.b9_lists_cd_more_options),
                    tint = RoonColors.TextMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            LyrionArtwork(
                imagePath = book.imagePath,
                fallbackText = stringResource(R.string.tabs_fallback_book),
                modifier = Modifier.size(84.dp),
                cornerRadiusDp = 6
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = book.title,
                    fontFamily = FontFamily.Serif,
                    color = if (isPlaying) RoonColors.RoonGold else RoonColors.TextPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(book.author, color = RoonColors.TextSecondary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (rem.isNotBlank()) {
                    Text(rem, color = RoonColors.StorytelOrange, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
        if (book.durationSec > 0) {
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(99.dp)),
                color = if (isPlaying) RoonColors.RoonGold else RoonColors.StorytelOrange,
                trackColor = RoonColors.Hairline
            )
        }
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = onPlay,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(containerColor = RoonColors.StorytelOrange, contentColor = Color(0xFF110D0A))
        ) {
            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.tabs_storytel_continue_audiobook), fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun StorytelBookRow(
    book: StorytelBook,
    isPlaying: Boolean,
    isSelected: Boolean,
    onOpenDetail: () -> Unit,
    onPlay: () -> Unit,
    onMore: () -> Unit
) {
    val rem = LyrionFormatters.formatRemaining(book.posSec, book.durationSec)
    val progress = if (book.durationSec > 0) (book.posSec.toFloat() / book.durationSec).coerceIn(0f, 1f) else 0f
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(
                when {
                    isPlaying || isSelected -> RoonColors.RoonGold.copy(alpha = 0.1f)
                    else -> RoonColors.Surface
                }
            )
            .border(
                width = if (isPlaying || isSelected) 1.5.dp else 1.dp,
                color = if (isPlaying || isSelected) RoonColors.RoonGold else RoonColors.Hairline,
                shape = RoundedCornerShape(8.dp)
            )
            .combinedClickable(
                onClick = onOpenDetail,
                onLongClick = onMore
            )
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(contentAlignment = Alignment.Center) {
                LyrionArtwork(
                    imagePath = book.imagePath,
                    fallbackText = stringResource(R.string.tabs_fallback_book),
                    modifier = Modifier.size(54.dp),
                    cornerRadiusDp = 5
                )
                if (isPlaying) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color(0x990E1014)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = TrmIcons.GraphicEq,
                            contentDescription = stringResource(R.string.b9_lists_cd_now_playing),
                            tint = RoonColors.RoonGold,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = book.title,
                    color = if (isPlaying) RoonColors.RoonGold else RoonColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = listOf(book.author, rem).filter { it.isNotBlank() }.joinToString(" · "),
                    color = RoonColors.TextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onMore,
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
                    .background(RoonColors.StorytelOrange)
                    .clickable(onClick = onPlay),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = stringResource(R.string.tabs_cd_play),
                    tint = Color(0xFF110D0A),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        if (book.durationSec > 0 && book.posSec > 0) {
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(99.dp)),
                color = if (isPlaying) RoonColors.RoonGold else RoonColors.StorytelOrange,
                trackColor = RoonColors.Hairline
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StorytelBookDetailSheet(
    book: StorytelBook,
    ui: RoonUiState,
    onPlay: () -> Unit,
    onOpenChapters: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = RoonColors.Surface,
        contentColor = RoonColors.TextPrimary
    ) {
        StorytelBookDetailPane(
            book = book,
            ui = ui,
            onPlay = onPlay,
            onOpenChapters = onOpenChapters,
            modifier = Modifier.navigationBarsPadding()
        )
    }
}

@Composable
private fun StorytelBookDetailPane(
    book: StorytelBook,
    ui: RoonUiState,
    onPlay: () -> Unit,
    onOpenChapters: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rem = LyrionFormatters.formatRemaining(book.posSec, book.durationSec)
    val progress = if (book.durationSec > 0) (book.posSec.toFloat() / book.durationSec).coerceIn(0f, 1f) else 0f
    val pct = (progress * 100f).toInt().coerceIn(0, 100)
    val hasLiveChapters = ui.nowPlaying.storytelBookId == book.id && ui.nowPlaying.chapters.isNotEmpty()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LyrionArtwork(
                imagePath = book.imagePath,
                fallbackText = stringResource(R.string.tabs_fallback_book),
                modifier = Modifier.size(96.dp),
                cornerRadiusDp = 8
            )
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = book.title,
                    fontFamily = FontFamily.Serif,
                    color = RoonColors.TextPrimary,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                if (book.author.isNotBlank()) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = book.author,
                        color = RoonColors.TextSecondary,
                        fontSize = 13.sp
                    )
                }
                if (rem.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "$rem · ${stringResource(R.string.b9_lists_storytel_progress_pct, pct)}",
                        color = RoonColors.StorytelOrange,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        if (book.durationSec > 0) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(99.dp)),
                color = RoonColors.StorytelOrange,
                trackColor = RoonColors.Hairline
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onPlay,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = RoonColors.StorytelOrange,
                    contentColor = Color(0xFF110D0A)
                )
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.tabs_storytel_continue_audiobook), fontWeight = FontWeight.Bold)
            }
            if (hasLiveChapters) {
                OutlinedButton(
                    onClick = onOpenChapters,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, RoonColors.StorytelOrange)
                ) {
                    Icon(TrmIcons.MenuBook, contentDescription = null, tint = RoonColors.StorytelOrange, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.b9_lists_storytel_open_chapters), color = RoonColors.StorytelOrange, fontSize = 12.sp)
                }
            }
        }

        if (hasLiveChapters) {
            HorizontalDivider(color = RoonColors.Hairline)
            Text(
                text = stringResource(R.string.b9_lists_storytel_open_chapters),
                color = RoonColors.TextSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
