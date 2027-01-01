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
import androidx.compose.foundation.lazy.itemsIndexed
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

private val StorytelPlayBadgeBg = Color(0xFF232730)

/**
 * Storytel tab in warm matte graphite editorial style: clean borderless audiobook rows,
 * thin StorytelOrange completion progress lines, crisp typography, split click grammar
 * (row -> audiobook details/chapters, play button -> immediate playback), and Master-Detail support.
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
        val moreByAuthorLabel = if (book.author.isNotBlank()) {
            stringResource(R.string.b9_lists_storytel_more_by_author, book.author)
        } else ""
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
            if (moreByAuthorLabel.isNotBlank()) {
                add(
                    RoonContextMenuAction(
                        label = moreByAuthorLabel,
                        icon = TrmIcons.Person,
                        onClick = { controller.searchStorytelExplore(book.author) }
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
            onSearchAuthor = if (book.author.isNotBlank()) {
                {
                    selectedBook = null
                    controller.searchStorytelExplore(book.author)
                }
            } else null,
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
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    if (hero != null) {
                        item(key = "storytel_hero") {
                            Box(modifier = Modifier.padding(16.dp)) {
                                StorytelHeroCard(
                                    book = hero,
                                    isPlaying = ui.nowPlaying.storytelBookId == hero.id && ui.nowPlaying.mode == "play",
                                    onOpenDetail = { selectedBook = hero },
                                    onPlay = { controller.playStorytelBook(hero) },
                                    onMore = { contextBook = hero }
                                )
                            }
                        }
                    }
                    if (rest.isNotEmpty()) {
                        item(key = "storytel_shelf_heading") {
                            Text(
                                text = stringResource(R.string.tabs_storytel_bookshelf),
                                fontFamily = FontFamily.Serif,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = RoonColors.TextPrimary,
                                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 8.dp)
                            )
                            HorizontalDivider(
                                color = RoonColors.Hairline.copy(alpha = 0.6f),
                                thickness = 0.5.dp,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                        itemsIndexed(rest, key = { _, b -> b.id }) { idx, book ->
                            StorytelBookRow(
                                book = book,
                                isPlaying = ui.nowPlaying.storytelBookId == book.id && ui.nowPlaying.mode == "play",
                                isSelected = deviceLayout.useMasterDetailLists && selectedBook?.id == book.id,
                                showDivider = idx < rest.lastIndex,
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
                    VerticalDivider(color = RoonColors.Hairline, thickness = 0.5.dp)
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
                                onOpenChapters = { controller.setChaptersOpen(true) },
                                onSearchAuthor = if (book.author.isNotBlank()) {
                                    { controller.searchStorytelExplore(book.author) }
                                } else null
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
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.tabs_cd_back),
                    tint = RoonColors.TextSecondary,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = (listOf("Storytel") + ui.storytelBreadcrumbs.map { it.title }).joinToString(" / "),
                    color = RoonColors.TextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            HorizontalDivider(color = RoonColors.Hairline.copy(alpha = 0.5f), thickness = 0.5.dp)
        }

        if (ui.isStorytelExploreLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = RoonColors.StorytelOrange, modifier = Modifier.size(28.dp))
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                itemsIndexed(ui.storytelExploreItems) { idx, item ->
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (item.hasItems) controller.openStorytelFolder(item)
                                    else if (item.isAudio) controller.playStorytelBrowserItem(item)
                                }
                                .padding(horizontal = 16.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (item.imagePath != null) {
                                LyrionArtwork(
                                    imagePath = item.imagePath,
                                    fallbackText = stringResource(R.string.tabs_fallback_book),
                                    modifier = Modifier.size(48.dp),
                                    cornerRadiusDp = 6
                                )
                                Spacer(Modifier.width(12.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.name,
                                    color = RoonColors.TextPrimary,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (item.subtitle.isNotBlank()) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = item.subtitle,
                                        color = RoonColors.TextSecondary,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (item.isAudio && !item.hasItems) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(StorytelPlayBadgeBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PlayArrow,
                                        contentDescription = stringResource(R.string.tabs_cd_play),
                                        tint = RoonColors.StorytelOrange,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            } else {
                                Icon(
                                    imageVector = TrmIcons.ChevronRight,
                                    contentDescription = null,
                                    tint = RoonColors.TextMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        if (idx < ui.storytelExploreItems.lastIndex) {
                            HorizontalDivider(
                                color = RoonColors.Hairline.copy(alpha = 0.5f),
                                thickness = 0.5.dp,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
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
            .clip(RoundedCornerShape(14.dp))
            .background(RoonColors.Surface)
            .border(
                width = 1.dp,
                color = if (isPlaying) RoonColors.RoonGold.copy(alpha = 0.65f) else RoonColors.Hairline,
                shape = RoundedCornerShape(14.dp)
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
                    tint = RoonColors.TextMuted.copy(alpha = 0.8f),
                    modifier = Modifier.size(17.dp)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            LyrionArtwork(
                imagePath = book.imagePath,
                fallbackText = stringResource(R.string.tabs_fallback_book),
                modifier = Modifier.size(88.dp),
                cornerRadiusDp = 8
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = book.title,
                    fontFamily = FontFamily.Serif,
                    color = if (isPlaying) RoonColors.RoonGold else RoonColors.TextPrimary,
                    fontSize = 18.sp,
                    lineHeight = 23.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (book.author.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = book.author,
                        color = RoonColors.TextSecondary,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (rem.isNotBlank()) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = rem,
                        color = RoonColors.StorytelOrange,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
        if (book.durationSec > 0) {
            Spacer(Modifier.height(11.dp))
            RoonEditorialProgressBar(
                progress = progress,
                color = if (isPlaying) RoonColors.RoonGold else RoonColors.StorytelOrange,
                trackColor = StorytelPlayBadgeBg,
                height = 3.dp,
                modifier = Modifier.fillMaxWidth()
            )
        }
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = onPlay,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(999.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = RoonColors.StorytelOrange,
                contentColor = Color(0xFF110D0A)
            ),
            contentPadding = PaddingValues(vertical = 9.dp, horizontal = 16.dp)
        ) {
            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.tabs_storytel_continue_audiobook), fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
    }
}

@Composable
private fun StorytelBookRow(
    book: StorytelBook,
    isPlaying: Boolean,
    isSelected: Boolean,
    showDivider: Boolean,
    onOpenDetail: () -> Unit,
    onPlay: () -> Unit,
    onMore: () -> Unit
) {
    val rem = LyrionFormatters.formatRemaining(book.posSec, book.durationSec)
    val progress = if (book.durationSec > 0 && book.posSec > 0) {
        (book.posSec.toFloat() / book.durationSec).coerceIn(0f, 1f)
    } else 0f

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                when {
                    isPlaying || isSelected -> RoonColors.RoonGold.copy(alpha = 0.05f)
                    else -> Color.Transparent
                }
            )
            .combinedClickable(
                onClick = onOpenDetail,
                onLongClick = onMore
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = if (progress > 0f) 8.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(contentAlignment = Alignment.Center) {
                LyrionArtwork(
                    imagePath = book.imagePath,
                    fallbackText = stringResource(R.string.tabs_fallback_book),
                    modifier = Modifier.size(52.dp),
                    cornerRadiusDp = 6
                )
                if (isPlaying) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xAA0D0E11)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = TrmIcons.GraphicEq,
                            contentDescription = stringResource(R.string.b9_lists_cd_now_playing),
                            tint = RoonColors.RoonGold,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = book.title,
                    color = if (isPlaying) RoonColors.RoonGold else RoonColors.TextPrimary,
                    fontSize = 14.5.sp,
                    fontWeight = if (isPlaying) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                val meta = listOf(book.author, rem).filter { it.isNotBlank() }.joinToString(" · ")
                if (meta.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = meta,
                        color = RoonColors.TextSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(
                onClick = onMore,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = stringResource(R.string.b9_lists_cd_more_options),
                    tint = RoonColors.TextMuted.copy(alpha = 0.8f),
                    modifier = Modifier.size(17.dp)
                )
            }
            Spacer(Modifier.width(4.dp))
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(if (isPlaying) RoonColors.StorytelOrange else StorytelPlayBadgeBg)
                    .clickable(onClick = onPlay),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = stringResource(R.string.tabs_cd_play),
                    tint = if (isPlaying) Color(0xFF110D0A) else RoonColors.StorytelOrange,
                    modifier = Modifier.size(17.dp)
                )
            }
        }
        if (progress > 0f) {
            RoonEditorialProgressBar(
                progress = progress,
                color = if (isPlaying) RoonColors.RoonGold else RoonColors.StorytelOrange,
                trackColor = StorytelPlayBadgeBg,
                height = 2.5.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 80.dp, end = 16.dp)
            )
            Spacer(Modifier.height(10.dp))
        }
        if (showDivider) {
            HorizontalDivider(
                color = RoonColors.Hairline.copy(alpha = 0.5f),
                thickness = 0.5.dp,
                modifier = Modifier.padding(horizontal = 16.dp)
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
    onSearchAuthor: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        containerColor = RoonContextSheetBg,
        contentColor = RoonColors.TextPrimary,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 4.dp)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(RoonColors.Hairline)
            )
        }
    ) {
        StorytelBookDetailPane(
            book = book,
            ui = ui,
            onPlay = onPlay,
            onOpenChapters = onOpenChapters,
            onSearchAuthor = onSearchAuthor,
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
    onSearchAuthor: (() -> Unit)? = null,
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
                cornerRadiusDp = 10
            )
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = book.title,
                    fontFamily = FontFamily.Serif,
                    color = RoonColors.TextPrimary,
                    fontSize = 19.sp,
                    lineHeight = 24.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                if (book.author.isNotBlank()) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = book.author,
                        color = if (onSearchAuthor != null) RoonColors.StorytelOrange else RoonColors.TextSecondary,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = if (onSearchAuthor != null) {
                            Modifier.clickable(onClick = onSearchAuthor)
                        } else Modifier
                    )
                }
                if (rem.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "$rem · ${stringResource(R.string.b9_lists_storytel_progress_pct, pct)}",
                        color = RoonColors.TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        if (book.durationSec > 0) {
            RoonEditorialProgressBar(
                progress = progress,
                color = RoonColors.StorytelOrange,
                trackColor = StorytelPlayBadgeBg,
                height = 3.dp,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onPlay,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(999.dp),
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
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, RoonColors.Hairline)
                ) {
                    Icon(TrmIcons.MenuBook, contentDescription = null, tint = RoonColors.StorytelOrange, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.b9_lists_storytel_open_chapters), color = RoonColors.TextPrimary, fontSize = 12.sp)
                }
            }
        }
    }
}
