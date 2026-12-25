@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package no.trm.mobil.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import no.trm.mobil.R
import no.trm.mobil.lyrion.AlbumSummary
import no.trm.mobil.lyrion.ArtistDetail
import no.trm.mobil.lyrion.BoardTile
import no.trm.mobil.lyrion.BrowserItem
import no.trm.mobil.lyrion.LibraryArtistItem
import no.trm.mobil.lyrion.LibrarySourceScope
import no.trm.mobil.lyrion.LyrionFormatters
import no.trm.mobil.lyrion.NrkPageItem
import no.trm.mobil.lyrion.PocketDiscoverLocalizer
import no.trm.mobil.lyrion.PocketDiscoverRegion
import no.trm.mobil.lyrion.PocketEpisode
import no.trm.mobil.lyrion.PocketEpisodeDetails
import no.trm.mobil.lyrion.PocketFolder
import no.trm.mobil.lyrion.PocketFolderColors
import no.trm.mobil.lyrion.PocketPlaylistSummary
import no.trm.mobil.lyrion.PocketPodcastDetail
import no.trm.mobil.lyrion.PocketSortOrder
import no.trm.mobil.lyrion.PocketSubscription
import no.trm.mobil.lyrion.PocketUpNextOp
import no.trm.mobil.lyrion.QueueMode
import no.trm.mobil.lyrion.RoonListenLaterItem
import no.trm.mobil.lyrion.StorytelBook
import java.text.NumberFormat
import java.util.Locale

// ==================== MUSIKK (TIDAL / BIBLIOTEK / SPOTIFY) ====================

@Composable
fun RoonMusicTab(
    ui: RoonUiState,
    controller: RoonController
) {
    val activeCmd = ui.activeMusicAppCmd
    val isTidal = activeCmd.contains("tidal", true)
    val isSpotify = activeCmd.contains("spotty", true) || activeCmd.contains("spotify", true)
    val isLibrary = activeCmd == RoonController.LIBRARY_APP_CMD
    val isListenLater = activeCmd == RoonController.LISTEN_LATER_APP_CMD
    val accent = when {
        isTidal -> RoonColors.TidalCyan
        isSpotify -> RoonColors.SpotifyGreen
        isListenLater -> RoonColors.SignalViolet
        else -> RoonColors.Accent
    }
    var searchDraft by remember(activeCmd, ui.musicSearchQuery) { mutableStateOf(ui.musicSearchQuery) }

    Column(modifier = Modifier.fillMaxSize()) {
        if (ui.musicApps.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(ui.musicApps) { appEntry ->
                    val active = appEntry.cmd == activeCmd
                    val pillColor = when {
                        !active -> RoonColors.Surface
                        appEntry.cmd == RoonController.LISTEN_LATER_APP_CMD -> RoonColors.SignalViolet
                        appEntry.cmd.contains("tidal", true) -> RoonColors.TidalCyan
                        appEntry.cmd.contains("spotty", true) || appEntry.cmd.contains("spotify", true) -> RoonColors.SpotifyGreen
                        else -> RoonColors.Accent
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(pillColor)
                            .border(
                                1.dp,
                                if (active) pillColor else RoonColors.Hairline,
                                RoundedCornerShape(999.dp)
                            )
                            .clickable { controller.selectMusicApp(appEntry.cmd) }
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = appEntry.name,
                            color = if (active) Color(0xFF0E1014) else RoonColors.TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        val activeAppName = ui.musicApps.firstOrNull { it.cmd == activeCmd }?.name
            ?: stringResource(R.string.tabs_music_default_name)
        val libraryScopeHint = stringResource(ui.libraryScope.searchHintRes)
        ServiceSearchBar(
            value = searchDraft,
            onValueChange = { searchDraft = it },
            placeholder = when {
                isLibrary && ui.libraryViewMode == LibraryViewMode.ARTISTS -> {
                    val cnt = ui.libraryArtists.size
                    if (cnt > 0) {
                        pluralStringResource(R.plurals.tabs_search_album_artists_count, cnt, cnt)
                    } else {
                        stringResource(R.string.tabs_search_album_artists)
                    }
                }
                isLibrary && ui.libraryAlbums.isNotEmpty() -> {
                    if (ui.libraryHasMore && ui.libraryTotalCount <= ui.libraryAlbums.size) {
                        stringResource(R.string.tabs_search_albums_more, ui.libraryAlbums.size, libraryScopeHint)
                    } else {
                        val totalCount = ui.libraryTotalCount.coerceAtLeast(ui.libraryAlbums.size)
                        pluralStringResource(R.plurals.tabs_search_albums_count, totalCount, totalCount, libraryScopeHint)
                    }
                }
                isLibrary -> stringResource(R.string.tabs_search_library, libraryScopeHint)
                isListenLater -> stringResource(R.string.tabs_search_listen_later)
                else -> stringResource(R.string.tabs_search_in_app, activeAppName)
            },
            accentColor = accent,
            onSearch = { controller.searchMusic(searchDraft) },
            onClear = {
                searchDraft = ""
                controller.searchMusic("")
            }
        )

        if (isLibrary) {
            val album = ui.selectedAlbum
            val artist = ui.selectedArtist
            if (album != null) {
                LibraryAlbumDetailView(album = album, ui = ui, controller = controller)
            } else if (artist != null) {
                LibraryArtistDetailView(artist = artist, ui = ui, controller = controller)
            } else {
                LibraryMainView(ui = ui, controller = controller)
            }
            return
        }

        if (isListenLater) {
            ListenLaterView(ui = ui, controller = controller)
            return
        }

        val curParent = ui.musicBreadcrumbs.lastOrNull()
        if (ui.musicBreadcrumbs.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { controller.navigateMusicBack() }
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.tabs_cd_back),
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = (listOf(activeAppName) + ui.musicBreadcrumbs.map { it.title }).joinToString(" / "),
                    color = accent,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (curParent != null && curParent.isAudio) {
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(accent)
                            .clickable { controller.playCurrentMusicFolder() }
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = if (isSpotify) stringResource(R.string.tabs_play_list) else stringResource(R.string.tabs_play_all),
                            color = Color(0xFF0E1014),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        } else {
            Spacer(Modifier.height(8.dp))
        }

        if (ui.isMusicLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = accent, modifier = Modifier.size(28.dp))
            }
        } else if (ui.musicItems.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.tabs_empty_items), color = RoonColors.TextMuted, fontSize = 13.sp)
            }
        } else {
            val isRoot = ui.musicBreadcrumbs.isEmpty() && ui.musicSearchQuery.isBlank()
            val artworkCount = ui.musicItems.count { it.imagePath != null && it.hasItems }
            val useArtworkGrid = !isRoot && artworkCount >= (ui.musicItems.size / 2).coerceAtLeast(2)

            if (isRoot && (isTidal || isSpotify)) {
                MusicRootShortcutGrid(
                    items = ui.musicItems,
                    isSpotify = isSpotify,
                    accent = accent,
                    controller = controller
                )
            } else if (useArtworkGrid) {
                MusicArtworkGrid(
                    items = ui.musicItems,
                    accent = accent,
                    controller = controller
                )
            } else {
                MusicTrackAndFolderList(
                    items = ui.musicItems,
                    accent = accent,
                    controller = controller
                )
            }
        }
    }
}

@Composable
private fun MusicRootShortcutGrid(
    items: List<BrowserItem>,
    isSpotify: Boolean,
    accent: Color,
    controller: RoonController
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(items.chunked(2)) { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                for (item in pair) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(62.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSpotify) RoonColors.SurfaceElevated else RoonColors.Surface)
                            .border(1.dp, RoonColors.Hairline, RoundedCornerShape(8.dp))
                            .clickable {
                                if (item.hasItems) controller.openMusicFolder(item)
                                else controller.playMusicItem(item)
                            }
                            .padding(end = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (item.imagePath != null) {
                            LyrionArtwork(
                                imagePath = item.imagePath,
                                fallbackText = item.name.take(3),
                                modifier = Modifier.size(62.dp),
                                cornerRadiusDp = 6
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(62.dp)
                                    .background(RoonColors.Background),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (item.hasItems) TrmIcons.Folder else TrmIcons.GraphicEq,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = item.name,
                            color = RoonColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun MusicArtworkGrid(
    items: List<BrowserItem>,
    accent: Color,
    controller: RoonController
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        items(items.chunked(2)) { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                for (item in pair) {
                    val queueable = item.isAudio && item.id.isNotBlank()
                    var menuOpen by remember(item.id) { mutableStateOf(false) }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .combinedClickable(
                                onClick = {
                                    if (item.hasItems) controller.openMusicFolder(item)
                                    else controller.playMusicItem(item)
                                },
                                onLongClick = { if (queueable) menuOpen = true }
                            )
                    ) {
                        QueueMenu(menuOpen, { menuOpen = false }) { mode -> controller.queueMusicItem(item, mode) }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                        ) {
                            LyrionArtwork(
                                imagePath = item.imagePath,
                                fallbackText = item.name,
                                modifier = Modifier.fillMaxSize(),
                                cornerRadiusDp = 8
                            )
                            if (item.isAudio || !item.hasItems) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(8.dp)
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(accent)
                                        .clickable { controller.playMusicItem(item) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PlayArrow,
                                        contentDescription = stringResource(R.string.tabs_cd_play),
                                        tint = Color(0xFF0E1014),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = item.name,
                            color = RoonColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (item.subtitle.isNotBlank()) {
                            Text(
                                text = item.subtitle,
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

@Composable
private fun MusicTrackAndFolderList(
    items: List<BrowserItem>,
    accent: Color,
    controller: RoonController
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(items) { item ->
            val queueable = item.isAudio && item.id.isNotBlank()
            var menuOpen by remember(item.id) { mutableStateOf(false) }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(RoonColors.Surface)
                    .border(1.dp, RoonColors.Hairline, RoundedCornerShape(8.dp))
                    .combinedClickable(
                        onClick = {
                            if (item.hasItems) controller.openMusicFolder(item)
                            else controller.playMusicItem(item)
                        },
                        onLongClick = { if (queueable) menuOpen = true }
                    )
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (item.imagePath != null) {
                    LyrionArtwork(
                        imagePath = item.imagePath,
                        fallbackText = item.name.take(3),
                        modifier = Modifier.size(46.dp),
                        cornerRadiusDp = 5
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(RoonColors.SurfaceElevated)
                            .border(1.dp, RoonColors.Hairline, RoundedCornerShape(5.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (item.hasItems) TrmIcons.Folder else TrmIcons.GraphicEq,
                            contentDescription = null,
                            tint = RoonColors.TextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.name,
                        color = RoonColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (item.subtitle.isNotBlank()) {
                        Text(
                            text = item.subtitle,
                            color = RoonColors.TextSecondary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (item.hasItems) {
                    if (item.isAudio) {
                        IconButton(onClick = { controller.playMusicItem(item) }) {
                            Icon(Icons.Default.PlayArrow, contentDescription = stringResource(R.string.tabs_cd_play), tint = accent)
                        }
                    }
                    Icon(TrmIcons.ChevronRight, contentDescription = null, tint = RoonColors.TextMuted)
                } else {
                    Icon(Icons.Default.PlayArrow, contentDescription = stringResource(R.string.tabs_cd_play), tint = accent, modifier = Modifier.size(20.dp))
                }
                if (queueable) {
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.tabs_cd_options), tint = RoonColors.TextMuted)
                        }
                        QueueMenu(menuOpen, { menuOpen = false }) { mode -> controller.queueMusicItem(item, mode) }
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryMainView(
    ui: RoonUiState,
    controller: RoonController
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Kildebryter: Kun TIDAL (kun når TIDAL-album finnes) | Kun lokalt | Alle
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                val visibleScopes = if (ui.hasTidal) {
                    LibrarySourceScope.entries
                } else {
                    LibrarySourceScope.entries.filter { it != LibrarySourceScope.TIDAL_ONLY }
                }
                for (scopeOpt in visibleScopes) {
                    val active = ui.libraryScope == scopeOpt
                    val activeColor = when (scopeOpt) {
                        LibrarySourceScope.TIDAL_ONLY -> RoonColors.TidalCyan
                        LibrarySourceScope.LOCAL_ONLY -> RoonColors.LosslessGreen
                        LibrarySourceScope.ALL -> RoonColors.Accent
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (active) activeColor else RoonColors.Surface)
                            .border(
                                1.dp,
                                if (active) activeColor else RoonColors.Hairline,
                                RoundedCornerShape(999.dp)
                            )
                            .clickable { controller.setLibraryScope(scopeOpt) }
                            .padding(horizontal = 9.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = stringResource(scopeOpt.labelRes),
                            color = if (active) Color(0xFF0E1014) else RoonColors.TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            // Visningsbryter: Album vs. Artister
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                for (mode in LibraryViewMode.entries) {
                    val selected = ui.libraryViewMode == mode
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (selected) RoonColors.Accent else RoonColors.Surface)
                            .border(
                                1.dp,
                                if (selected) RoonColors.Accent else RoonColors.Hairline,
                                RoundedCornerShape(999.dp)
                            )
                            .clickable { controller.setLibraryViewMode(mode) }
                            .padding(horizontal = 9.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = stringResource(mode.labelRes),
                            color = if (selected) Color(0xFF0E1014) else RoonColors.TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        if (ui.libraryViewMode == LibraryViewMode.ARTISTS) {
            LibraryArtistListView(ui = ui, controller = controller)
        } else {
            LibraryAlbumGridView(ui = ui, controller = controller)
        }
    }
}

@Composable
private fun LibraryAlbumGridView(
    ui: RoonUiState,
    controller: RoonController
) {
    if (ui.isMusicLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = RoonColors.Accent, modifier = Modifier.size(28.dp))
        }
        return
    }
    val rows = remember(ui.libraryAlbums) { ui.libraryAlbums.chunked(2) }
    val sortOptions = remember {
        listOf(
            "new" to R.string.tabs_sort_recent,
            "artflow" to R.string.tabs_sort_artist,
            "album" to R.string.tabs_sort_alpha,
            "yearalbum" to R.string.tabs_sort_year
        )
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val shownCount = ui.libraryAlbums.size
                val totalCount = ui.libraryTotalCount.coerceAtLeast(shownCount)
                val countText = when {
                    ui.libraryHasMore && totalCount > shownCount ->
                        stringResource(R.string.tabs_albums_shown_of_total, shownCount, totalCount)
                    ui.libraryHasMore ->
                        stringResource(R.string.tabs_albums_count_more, shownCount)
                    else ->
                        pluralStringResource(R.plurals.tabs_albums_count, totalCount, totalCount)
                }
                Text(
                    text = countText,
                    color = RoonColors.TextSecondary,
                    fontSize = 12.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    for ((key, labelRes) in sortOptions) {
                        val selected = ui.librarySort == key
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (selected) RoonColors.Accent else RoonColors.Surface)
                                .border(
                                    1.dp,
                                    if (selected) RoonColors.Accent else RoonColors.Hairline,
                                    RoundedCornerShape(999.dp)
                                )
                                .clickable { controller.setLibrarySort(key) }
                                .padding(horizontal = 9.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = stringResource(labelRes),
                                color = if (selected) Color(0xFF0E1014) else RoonColors.TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
        if (rows.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 36.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val emptyText = when {
                        ui.musicSearchQuery.isNotBlank() -> stringResource(R.string.tabs_empty_albums)
                        ui.libraryScope == LibrarySourceScope.LOCAL_ONLY -> stringResource(R.string.tabs_empty_local_albums)
                        ui.libraryScope == LibrarySourceScope.TIDAL_ONLY -> stringResource(R.string.tabs_empty_tidal_albums)
                        else -> stringResource(R.string.tabs_empty_albums)
                    }
                    Text(
                        text = emptyText,
                        color = RoonColors.TextMuted,
                        fontSize = 13.sp
                    )
                    if (ui.musicSearchQuery.isBlank() && ui.libraryScope != LibrarySourceScope.ALL) {
                        val nextScope = if (ui.libraryScope == LibrarySourceScope.LOCAL_ONLY && ui.hasTidal) {
                            LibrarySourceScope.TIDAL_ONLY
                        } else {
                            LibrarySourceScope.ALL
                        }
                        val nextLabel = if (nextScope == LibrarySourceScope.TIDAL_ONLY) {
                            stringResource(R.string.tabs_switch_to_tidal_only)
                        } else {
                            stringResource(R.string.tabs_show_all)
                        }
                        val nextColor = if (nextScope == LibrarySourceScope.TIDAL_ONLY) {
                            RoonColors.TidalCyan
                        } else {
                            RoonColors.Accent
                        }
                        OutlinedButton(
                            onClick = { controller.setLibraryScope(nextScope) },
                            shape = RoundedCornerShape(999.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, nextColor)
                        ) {
                            Text(nextLabel, color = nextColor, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
        itemsIndexed(
            items = rows,
            key = { index, pair -> "${pair.firstOrNull()?.id.orEmpty()}_$index" }
        ) { pairIndex, pair ->
            if (ui.libraryHasMore && !ui.isLibraryLoadingMore && pairIndex >= (rows.lastIndex - 3).coerceAtLeast(0)) {
                LaunchedEffect(pairIndex, ui.libraryNextOffset, ui.librarySort, ui.libraryScope) {
                    controller.loadMoreLibraryAlbums()
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                for (album in pair) {
                    val showBadge = ui.libraryScope == LibrarySourceScope.ALL
                    val badgeLabel = album.sourceBadge.ifBlank { stringResource(R.string.tabs_badge_local) }
                    val badgeBg = if (album.isOnlineStream) {
                        RoonColors.TidalCyan.copy(alpha = 0.92f)
                    } else {
                        Color(0xD8111317)
                    }
                    val badgeFg = if (album.isOnlineStream) {
                        Color(0xFF0E1014)
                    } else {
                        RoonColors.LosslessGreen
                    }
                    var menuOpen by remember(album.id) { mutableStateOf(false) }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .combinedClickable(
                                onClick = { controller.openLibraryAlbum(album) },
                                onLongClick = { menuOpen = true }
                            )
                    ) {
                        QueueMenu(menuOpen, { menuOpen = false }) { mode -> controller.queueAlbum(album, mode) }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                        ) {
                            LyrionArtwork(
                                imagePath = album.imagePath,
                                fallbackText = album.title,
                                modifier = Modifier.fillMaxSize(),
                                cornerRadiusDp = 8
                            )
                            if (showBadge) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(6.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(badgeBg)
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = badgeLabel,
                                        color = badgeFg,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = album.title,
                            color = RoonColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val artistSub = listOfNotNull(
                            album.artist.takeIf { it.isNotBlank() },
                            album.year.takeIf { it > 0 }?.toString()
                        ).joinToString(" · ")
                        if (artistSub.isNotBlank()) {
                            Text(
                                text = artistSub,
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
        if (ui.isLibraryLoadingMore) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = RoonColors.Accent, modifier = Modifier.size(22.dp))
                }
            }
        }
    }
}

@Composable
private fun LibraryArtistListView(
    ui: RoonUiState,
    controller: RoonController
) {
    if (ui.isLibraryArtistsLoading || ui.isMusicLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = RoonColors.Accent, modifier = Modifier.size(28.dp))
        }
        return
    }
    if (ui.libraryArtists.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            val emptyArtistText = when {
                ui.musicSearchQuery.isNotBlank() -> stringResource(R.string.tabs_empty_artists)
                ui.libraryScope == LibrarySourceScope.LOCAL_ONLY -> stringResource(R.string.tabs_empty_local_artists)
                ui.libraryScope == LibrarySourceScope.TIDAL_ONLY -> stringResource(R.string.tabs_empty_tidal_artists)
                else -> stringResource(R.string.tabs_empty_artists)
            }
            Text(
                text = emptyArtistText,
                color = RoonColors.TextMuted,
                fontSize = 13.sp
            )
            if (ui.musicSearchQuery.isBlank() && ui.libraryScope != LibrarySourceScope.ALL) {
                val nextScope = if (ui.libraryScope == LibrarySourceScope.LOCAL_ONLY && ui.hasTidal) {
                    LibrarySourceScope.TIDAL_ONLY
                } else {
                    LibrarySourceScope.ALL
                }
                val nextLabel = if (nextScope == LibrarySourceScope.TIDAL_ONLY) {
                    stringResource(R.string.tabs_switch_to_tidal_only)
                } else {
                    stringResource(R.string.tabs_show_all)
                }
                val nextColor = if (nextScope == LibrarySourceScope.TIDAL_ONLY) {
                    RoonColors.TidalCyan
                } else {
                    RoonColors.Accent
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { controller.setLibraryScope(nextScope) },
                    shape = RoundedCornerShape(999.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, nextColor)
                ) {
                    Text(nextLabel, color = nextColor, fontSize = 12.sp)
                }
            }
        }
        return
    }

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val letterFirstItemIndex = remember(ui.libraryArtists) {
        val map = LinkedHashMap<String, Int>()
        ui.libraryArtists.forEachIndexed { idx, art ->
            val letter = art.bucketLetter
            if (!map.containsKey(letter)) {
                map[letter] = idx + 1 // +1 pga toppteller-raden
            }
        }
        map
    }

    Row(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            item {
                Text(
                    text = pluralStringResource(R.plurals.tabs_album_artists_count, ui.libraryArtists.size, ui.libraryArtists.size),
                    color = RoonColors.TextSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }
            itemsIndexed(
                items = ui.libraryArtists,
                key = { idx, item -> "${item.id}_$idx" }
            ) { idx, artist ->
                val badge = LyrionFormatters.sourceBadgeFromExtId(artist.extId)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(RoonColors.Surface)
                        .border(1.dp, RoonColors.Hairline, RoundedCornerShape(8.dp))
                        .clickable { controller.openLibraryArtist(artist) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(RoonColors.SurfaceElevated)
                            .border(1.dp, RoonColors.Hairline, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = artist.bucketLetter,
                            color = RoonColors.Accent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = artist.name,
                        color = RoonColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (ui.libraryScope == LibrarySourceScope.ALL && badge.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(RoonColors.TidalCyan.copy(alpha = 0.2f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(badge, color = RoonColors.TidalCyan, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Spacer(Modifier.width(6.dp))
                    }
                    Icon(TrmIcons.ChevronRight, contentDescription = null, tint = RoonColors.TextMuted, modifier = Modifier.size(18.dp))
                }
            }
        }

        // Raskt A–Å bokstavhopp langs høyre kant
        LazyColumn(
            modifier = Modifier
                .width(26.dp)
                .padding(vertical = 6.dp, horizontal = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            items(LyrionFormatters.NORWEGIAN_INDEX_LETTERS) { letter ->
                val targetIndex = letterFirstItemIndex[letter]
                Text(
                    text = letter,
                    color = if (targetIndex != null) RoonColors.Accent else RoonColors.TextMuted.copy(alpha = 0.35f),
                    fontSize = 10.sp,
                    fontWeight = if (targetIndex != null) FontWeight.Bold else FontWeight.Normal,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp))
                        .clickable(enabled = targetIndex != null) {
                            if (targetIndex != null) {
                                scope.launch { listState.scrollToItem(targetIndex) }
                            }
                        }
                        .padding(vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun LibraryAlbumDetailView(
    album: AlbumSummary,
    ui: RoonUiState,
    controller: RoonController
) {
    val hasMultipleDiscs = remember(ui.selectedAlbumTracks) {
        ui.selectedAlbumTracks.map { it.disc }.distinct().size > 1
    }
    val localBadge = stringResource(R.string.tabs_badge_local)
    val albumFormatLabel = remember(ui.selectedAlbumTracks, album.sourceBadge, localBadge) {
        ui.selectedAlbumTracks.firstOrNull { it.formatBadge.isNotBlank() }?.formatBadge
            ?: album.sourceBadge.ifBlank { if (!album.isOnlineStream) localBadge else "" }
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { controller.navigateMusicBack() }
                    .padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.tabs_cd_back), tint = RoonColors.Accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.tabs_back_to_albums), color = RoonColors.Accent, fontSize = 13.sp)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                LyrionArtwork(
                    imagePath = album.imagePath,
                    fallbackText = album.title,
                    modifier = Modifier.size(100.dp),
                    cornerRadiusDp = 8
                )
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = album.title,
                        fontFamily = FontFamily.Serif,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = RoonColors.TextPrimary
                    )
                    if (album.artist.isNotBlank()) {
                        Text(album.artist, color = RoonColors.TextSecondary, fontSize = 13.sp)
                    }
                    if (albumFormatLabel.isNotBlank() || album.year > 0) {
                        Spacer(Modifier.height(5.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (albumFormatLabel.isNotBlank()) {
                                val fmtColor = if (album.isOnlineStream) RoonColors.TidalCyan else RoonColors.LosslessGreen
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(fmtColor.copy(alpha = 0.16f))
                                        .border(1.dp, fmtColor.copy(alpha = 0.45f), RoundedCornerShape(4.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = albumFormatLabel,
                                        color = fmtColor,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            if (album.year > 0) {
                                Text(
                                    text = album.year.toString(),
                                    color = RoonColors.TextMuted,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { controller.playAlbum(album) },
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = RoonColors.Accent, contentColor = Color(0xFF111215)),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.tabs_play_album), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (mode in listOf(QueueMode.NEXT, QueueMode.END)) {
                    OutlinedButton(
                        onClick = { controller.queueAlbum(album, mode) },
                        shape = RoundedCornerShape(999.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)
                    ) {
                        Text(stringResource(mode.labelRes), color = RoonColors.TextPrimary, fontSize = 12.sp)
                    }
                }
            }
        }
        if (ui.isAlbumTracksLoading) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = RoonColors.Accent, modifier = Modifier.size(26.dp))
                }
            }
        } else {
            itemsIndexed(ui.selectedAlbumTracks) { idx, tr ->
                val showDiscHeader = hasMultipleDiscs && (idx == 0 || ui.selectedAlbumTracks[idx - 1].disc != tr.disc)
                if (showDiscHeader) {
                    Text(
                        text = stringResource(R.string.tabs_disc_number, tr.disc),
                        color = RoonColors.Accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = if (idx == 0) 4.dp else 10.dp, bottom = 4.dp)
                    )
                }
                var menuOpen by remember(tr.id) { mutableStateOf(false) }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(RoonColors.Surface)
                        .border(1.dp, RoonColors.Hairline, RoundedCornerShape(8.dp))
                        .combinedClickable(
                            onClick = { controller.playLibraryAlbumTrack(album, idx) },
                            onLongClick = { menuOpen = true }
                        )
                        .padding(start = 12.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = tr.trackNum.toString(),
                        color = RoonColors.TextMuted,
                        fontSize = 12.sp,
                        modifier = Modifier.width(26.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(tr.title, color = RoonColors.TextPrimary, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (tr.artist.isNotBlank() && tr.artist != album.artist) {
                            Text(tr.artist, color = RoonColors.TextSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    if (tr.durationSec > 0) {
                        Text(LyrionFormatters.formatHms(tr.durationSec), color = RoonColors.TextMuted, fontSize = 12.sp)
                    }
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.tabs_cd_options), tint = RoonColors.TextMuted)
                        }
                        QueueMenu(menuOpen, { menuOpen = false }) { mode ->
                            controller.queueAlbumTrack(album, idx, tr, mode)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryArtistDetailView(
    artist: ArtistDetail,
    ui: RoonUiState,
    controller: RoonController
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { controller.navigateMusicBack() }
                    .padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.tabs_cd_back), tint = RoonColors.Accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.tabs_back_to_library), color = RoonColors.Accent, fontSize = 13.sp)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                LyrionArtwork(
                    imagePath = artist.imagePath,
                    fallbackText = artist.name,
                    modifier = Modifier.size(84.dp),
                    cornerRadiusDp = 42
                )
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = artist.name,
                        fontFamily = FontFamily.Serif,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = RoonColors.TextPrimary
                    )
                    if (!ui.isArtistLoading) {
                        val summary = listOfNotNull(
                            artist.albums.size.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.tabs_albums_count, it, it) },
                            artist.tracks.size.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.tabs_tracks_count, it, it) }
                        ).joinToString(" · ")
                        if (summary.isNotBlank()) {
                            Text(summary, color = RoonColors.TextSecondary, fontSize = 12.sp)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { controller.openTidalSearchFor(artist.name) },
                        shape = RoundedCornerShape(999.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, RoonColors.TidalCyan),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text(stringResource(R.string.tabs_open_in_tidal), color = RoonColors.TidalCyan, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }

        if (ui.isArtistLoading) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = RoonColors.Accent, modifier = Modifier.size(26.dp))
                }
            }
        } else {
            if (artist.albums.isNotEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.tabs_section_albums),
                        fontFamily = FontFamily.Serif,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = RoonColors.TextPrimary
                    )
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(artist.albums) { album ->
                            Column(
                                modifier = Modifier
                                    .width(128.dp)
                                    .clickable { controller.openLibraryAlbum(album) }
                            ) {
                                LyrionArtwork(
                                    imagePath = album.imagePath,
                                    fallbackText = album.title,
                                    modifier = Modifier.size(128.dp),
                                    cornerRadiusDp = 6
                                )
                                Spacer(Modifier.height(5.dp))
                                Text(
                                    text = album.title,
                                    color = RoonColors.TextPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (album.year > 0) {
                                    Text(
                                        text = album.year.toString(),
                                        color = RoonColors.TextMuted,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (artist.tracks.isNotEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.tabs_section_library_tracks),
                        fontFamily = FontFamily.Serif,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = RoonColors.TextPrimary
                    )
                }
                items(artist.tracks) { tr ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(RoonColors.Surface)
                            .border(1.dp, RoonColors.Hairline, RoundedCornerShape(8.dp))
                            .clickable { controller.playArtistTrack(tr) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tr.title, color = RoonColors.TextPrimary, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (tr.artist.isNotBlank()) {
                                Text(tr.artist, color = RoonColors.TextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        if (tr.durationSec > 0) {
                            Spacer(Modifier.width(8.dp))
                            Text(LyrionFormatters.formatHms(tr.durationSec), color = RoonColors.TextMuted, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ListenLaterView(
    ui: RoonUiState,
    controller: RoonController
) {
    val state = ui.listenLaterState
    val q = ui.musicSearchQuery.trim().lowercase()
    val filtered = remember(state.items, q) {
        if (q.isEmpty()) {
            state.items
        } else {
            state.items.filter { item ->
                item.title.lowercase().contains(q) ||
                    item.artist.lowercase().contains(q) ||
                    item.album.lowercase().contains(q)
            }
        }
    }
    val rows = remember(filtered) { filtered.chunked(2) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (state.paired) stringResource(R.string.tabs_listen_later_count, filtered.size) else "Roon Listen Later",
                        color = RoonColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    val meta = listOfNotNull(
                        state.coreName.takeIf { it.isNotBlank() },
                        state.updatedAt.takeIf { it.isNotBlank() }?.let { stringResource(R.string.tabs_updated_at, it) }
                    ).joinToString(" · ")
                    if (meta.isNotBlank()) {
                        Text(meta, color = RoonColors.TextMuted, fontSize = 11.sp)
                    }
                }
                OutlinedButton(
                    onClick = { controller.refreshListenLaterFromRoon() },
                    enabled = !ui.isListenLaterLoading,
                    shape = RoundedCornerShape(999.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, RoonColors.SignalViolet),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    if (ui.isListenLaterLoading) {
                        CircularProgressIndicator(
                            color = RoonColors.SignalViolet,
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        text = if (ui.isListenLaterLoading) stringResource(R.string.tabs_fetching) else stringResource(R.string.tabs_refresh_from_roon),
                        color = RoonColors.SignalViolet,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        if (!state.paired && state.items.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(RoonColors.Surface)
                        .border(1.dp, RoonColors.SignalViolet.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.tabs_roon_connect_title),
                        color = RoonColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = stringResource(R.string.tabs_roon_connect_body),
                        color = RoonColors.TextSecondary,
                        fontSize = 12.sp
                    )
                }
            }
        } else if (rows.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 36.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (q.isNotEmpty()) stringResource(R.string.tabs_listen_later_no_hits) else stringResource(R.string.tabs_listen_later_empty),
                        color = RoonColors.TextMuted,
                        fontSize = 13.sp
                    )
                }
            }
        } else {
            items(rows) { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    for (item in pair) {
                        ListenLaterAlbumCard(
                            item = item,
                            onPlay = { controller.openListenLater(item) },
                            onSearchTidal = {
                                val searchQ = listOf(item.artist, item.title).filter { it.isNotBlank() }.joinToString(" ")
                                controller.openTidalSearchFor(searchQ)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun ListenLaterAlbumCard(
    item: RoonListenLaterItem,
    onPlay: () -> Unit,
    onSearchTidal: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isLibrary = item.source.equals("library", ignoreCase = true)
    val badgeBg = if (isLibrary) Color(0xD8111317) else RoonColors.TidalCyan.copy(alpha = 0.92f)
    val badgeFg = if (isLibrary) RoonColors.LosslessGreen else Color(0xFF0E1014)
    val badgeLabel = if (isLibrary) stringResource(R.string.tabs_badge_local) else item.source.uppercase()

    Column(
        modifier = modifier.clickable(onClick = onPlay)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
        ) {
            LyrionArtwork(
                imagePath = item.imagePath,
                fallbackText = item.title,
                modifier = Modifier.fillMaxSize(),
                cornerRadiusDp = 8
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(badgeBg)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = badgeLabel,
                    color = badgeFg,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(RoonColors.SignalViolet)
                    .clickable(onClick = onPlay),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = stringResource(R.string.tabs_cd_play_in_tidal),
                    tint = Color(0xFF0E1014),
                    modifier = Modifier.size(20.dp)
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
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = stringResource(R.string.tabs_search_in_tidal),
            color = RoonColors.TidalCyan,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.clickable(onClick = onSearchTidal)
        )
    }
}

// ==================== NRK RADIO (NRK ANDROID-OPPSETT) ====================

@Composable
fun RoonNrkTab(
    ui: RoonUiState,
    controller: RoonController
) {
    var searchDraft by remember(ui.nrkSearchQuery) { mutableStateOf(ui.nrkSearchQuery) }

    Column(modifier = Modifier.fillMaxSize()) {
        ServiceSearchBar(
            value = searchDraft,
            onValueChange = { searchDraft = it },
            placeholder = stringResource(R.string.tabs_search_nrk),
            accentColor = RoonColors.NrkBlue,
            onSearch = { controller.searchNrk(searchDraft) },
            onClear = {
                searchDraft = ""
                controller.searchNrk("")
            }
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            for (sub in NrkSubTab.entries) {
                val active = ui.nrkSubTab == sub && ui.nrkSearchHits == null && ui.nrkSeriesDetail == null
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (active) RoonColors.NrkBlue else RoonColors.Surface)
                        .border(
                            1.dp,
                            if (active) RoonColors.NrkBlue else RoonColors.Hairline,
                            RoundedCornerShape(999.dp)
                        )
                        .clickable { controller.switchNrkSubTab(sub) }
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = stringResource(sub.labelRes),
                        color = if (active) Color(0xFF0A1018) else RoonColors.TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        if (ui.isNrkLoading && ui.nrkChannels.isEmpty() && ui.nrkSeriesDetail == null && ui.nrkPageItems.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = RoonColors.NrkBlue, modifier = Modifier.size(28.dp))
            }
            return
        }

        val series = ui.nrkSeriesDetail
        if (series != null) {
            NrkSeriesDetailView(ui = ui, controller = controller)
            return
        }

        val hits = ui.nrkSearchHits
        if (hits != null) {
            NrkSearchResultsView(hits = hits, query = ui.nrkSearchQuery, controller = controller)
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
                    items(ui.nrkChannels.take(12)) { ch ->
                        Column(
                            modifier = Modifier
                                .width(110.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(RoonColors.Surface)
                                .border(1.dp, RoonColors.Hairline, RoundedCornerShape(8.dp))
                                .clickable { controller.playNrkChannel(ch) }
                                .padding(8.dp)
                        ) {
                            LyrionArtwork(
                                imagePath = ch.imagePath,
                                fallbackText = ch.tag.ifBlank { "NRK" },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f),
                                cornerRadiusDp = 6
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.tabs_nrk_live_badge),
                                color = RoonColors.NrkBlue,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = ch.name.removePrefix("NRK "),
                                color = RoonColors.TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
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
                        NrkFavoriteRow(fav = fav, controller = controller)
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

@Composable
private fun NrkFavoriteRow(
    fav: BoardTile,
    controller: RoonController
) {
    val isLive = fav.kind == "nrk_live"
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(RoonColors.Surface)
            .border(1.dp, RoonColors.Hairline, RoundedCornerShape(8.dp))
            .clickable {
                if (isLive) {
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
            Text(
                text = if (isLive) stringResource(R.string.tabs_nrk_live_channel_timeshift) else stringResource(R.string.tabs_nrk_podcast),
                color = RoonColors.TextSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(onClick = { controller.playTile(fav) }) {
            Icon(Icons.Default.PlayArrow, contentDescription = stringResource(R.string.tabs_cd_play), tint = RoonColors.NrkBlue)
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
    controller: RoonController
) {
    val detail = ui.nrkSeriesDetail ?: return
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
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
        items(detail.episodes) { ep ->
            val durMin = if (ep.durationSec > 0) stringResource(R.string.tabs_duration_min, (ep.durationSec / 60).coerceAtLeast(1)) else ""
            val meta = listOf(ep.date.take(10), durMin).filter { it.isNotBlank() }.joinToString(" · ")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(RoonColors.Surface)
                    .border(1.dp, RoonColors.Hairline, RoundedCornerShape(8.dp))
                    .clickable { controller.playNrkEpisode(ep) }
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
                Spacer(Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(RoonColors.NrkBlue),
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
    hits: List<no.trm.mobil.lyrion.NrkSearchHit>,
    query: String,
    controller: RoonController
) {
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
        items(hits) { hit ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(RoonColors.Surface)
                    .border(1.dp, RoonColors.Hairline, RoundedCornerShape(8.dp))
                    .clickable { controller.playNrkSearchHit(hit) }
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
                Icon(
                    imageVector = if (hit.kind == "episode" || hit.kind == "channel") Icons.Default.PlayArrow else TrmIcons.ChevronRight,
                    contentDescription = null,
                    tint = RoonColors.NrkBlue
                )
            }
        }
    }
}

@Composable
private fun NrkLiveChannelsView(
    ui: RoonUiState,
    controller: RoonController
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(ui.nrkChannels) { ch ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(RoonColors.Surface)
                    .border(1.dp, RoonColors.Hairline, RoundedCornerShape(8.dp))
                    .clickable { controller.playNrkChannel(ch) }
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LyrionArtwork(
                    imagePath = ch.imagePath,
                    fallbackText = ch.tag.ifBlank { "NRK" },
                    modifier = Modifier.size(46.dp),
                    cornerRadiusDp = 6
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(ch.name, color = RoonColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(stringResource(R.string.tabs_nrk_live_timeshift), color = RoonColors.TextSecondary, fontSize = 12.sp)
                }
                Icon(Icons.Default.PlayArrow, contentDescription = stringResource(R.string.tabs_cd_play), tint = RoonColors.NrkBlue)
            }
        }
    }
}

// ==================== STORYTEL (STORYTEL ANDROID-OPPSETT) ====================

@Composable
fun RoonStorytelTab(
    ui: RoonUiState,
    controller: RoonController
) {
    var searchDraft by remember(ui.storytelSearchQuery) { mutableStateOf(ui.storytelSearchQuery) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            for (sub in StorytelSubTab.entries) {
                val active = ui.storytelSubTab == sub
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (active) RoonColors.StorytelOrange else RoonColors.Surface)
                        .border(
                            1.dp,
                            if (active) RoonColors.StorytelOrange else RoonColors.Hairline,
                            RoundedCornerShape(999.dp)
                        )
                        .clickable { controller.switchStorytelSubTab(sub) }
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = stringResource(sub.labelRes),
                        color = if (active) Color(0xFF110D0A) else RoonColors.TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        if (ui.storytelSubTab == StorytelSubTab.SHELF) {
            if (ui.isStorytelLoading && ui.storytelBooks.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = RoonColors.StorytelOrange, modifier = Modifier.size(28.dp))
                }
                return
            }
            val hero = ui.storytelBooks.firstOrNull()
            val rest = if (ui.storytelBooks.size > 1) ui.storytelBooks.drop(1) else emptyList()
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (hero != null) {
                    item {
                        StorytelHeroCard(book = hero, onPlay = { controller.playStorytelBook(hero) })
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
                    items(rest) { book ->
                        StorytelBookRow(book = book, onPlay = { controller.playStorytelBook(book) })
                    }
                }
            }
            return
        }

        ServiceSearchBar(
            value = searchDraft,
            onValueChange = { searchDraft = it },
            placeholder = stringResource(R.string.tabs_search_storytel),
            accentColor = RoonColors.StorytelOrange,
            onSearch = { controller.searchStorytelExplore(searchDraft) },
            onClear = {
                searchDraft = ""
                controller.searchStorytelExplore("")
            }
        )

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
        } else {
            Spacer(Modifier.height(6.dp))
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
    onPlay: () -> Unit
) {
    val rem = LyrionFormatters.formatRemaining(book.posSec, book.durationSec)
    val progress = if (book.durationSec > 0) (book.posSec.toFloat() / book.durationSec).coerceIn(0f, 1f) else 0f
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(RoonColors.SurfaceElevated)
            .border(1.dp, RoonColors.Hairline, RoundedCornerShape(10.dp))
            .clickable(onClick = onPlay)
            .padding(14.dp)
    ) {
        Text(
            text = stringResource(R.string.tabs_storytel_continue_listening),
            color = RoonColors.StorytelOrange,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )
        Spacer(Modifier.height(10.dp))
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
                    color = RoonColors.TextPrimary,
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
                color = RoonColors.StorytelOrange,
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
    onPlay: () -> Unit
) {
    val rem = LyrionFormatters.formatRemaining(book.posSec, book.durationSec)
    val progress = if (book.durationSec > 0) (book.posSec.toFloat() / book.durationSec).coerceIn(0f, 1f) else 0f
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(RoonColors.Surface)
            .border(1.dp, RoonColors.Hairline, RoundedCornerShape(8.dp))
            .clickable(onClick = onPlay)
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LyrionArtwork(
                imagePath = book.imagePath,
                fallbackText = stringResource(R.string.tabs_fallback_book),
                modifier = Modifier.size(54.dp),
                cornerRadiusDp = 5
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(book.title, color = RoonColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    text = listOf(book.author, rem).filter { it.isNotBlank() }.joinToString(" · "),
                    color = RoonColors.TextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(Icons.Default.PlayArrow, contentDescription = stringResource(R.string.tabs_cd_play), tint = RoonColors.StorytelOrange)
        }
        if (book.durationSec > 0 && book.posSec > 0) {
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(99.dp)),
                color = RoonColors.StorytelOrange,
                trackColor = RoonColors.Hairline
            )
        }
    }
}

// ==================== POCKET CASTS (POCKET CASTS ANDROID-OPPSETT) ====================

@Composable
fun RoonPocketTab(
    ui: RoonUiState,
    controller: RoonController
) {
    val canExplore = ui.canExplorePocketCasts
    val canManage = ui.canManagePocketEpisodes
    val canLibrary = ui.canUsePocketLibrary
    val canFolders = canLibrary && ui.pocketHasPlus
    val subTabs = remember(canExplore, canLibrary) {
        buildList {
            add("subs" to R.string.tabs_pocket_podcasts)
            add("up_next" to R.string.tabs_pocket_up_next)
            add("in_progress" to R.string.tabs_pocket_in_progress)
            add("new_releases" to R.string.tabs_pocket_new)
            if (canLibrary) {
                add("playlists" to R.string.tabs_pocket_filters)
                add("starred" to R.string.tabs_pocket_starred)
                add("history" to R.string.tabs_pocket_history)
            }
            if (canExplore) {
                add("discover" to R.string.tabs_pocket_discover)
            }
        }
    }
    var searchDraft by remember(ui.pocketSearchQuery) { mutableStateOf(ui.pocketSearchQuery) }
    var showClearQueueDialog by remember { mutableStateOf(false) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }

    if (showCreateFolderDialog && canFolders) {
        PocketFolderEditDialog(
            title = stringResource(R.string.tabs_pocket_folder_create_title),
            confirmLabel = stringResource(R.string.tabs_pocket_folder_create_confirm),
            initialName = "",
            initialColor = 0,
            onDismiss = { showCreateFolderDialog = false },
            onConfirm = { name, color ->
                showCreateFolderDialog = false
                controller.createPocketFolder(name = name, color = color)
            }
        )
    }

    if (showClearQueueDialog) {
        AlertDialog(
            onDismissRequest = { showClearQueueDialog = false },
            containerColor = RoonColors.SurfaceElevated,
            titleContentColor = RoonColors.TextPrimary,
            textContentColor = RoonColors.TextSecondary,
            title = {
                Text(
                    text = stringResource(R.string.tabs_pocket_clear_queue_title),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold
                )
            },
            dismissButton = {
                TextButton(onClick = { showClearQueueDialog = false }) {
                    Text(stringResource(R.string.tabs_pocket_cancel), color = RoonColors.TextSecondary)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearQueueDialog = false
                        controller.mutatePocketUpNext(PocketUpNextOp.CLEAR, confirm = true)
                    }
                ) {
                    Text(
                        text = stringResource(R.string.tabs_pocket_clear_queue_confirm),
                        color = RoonColors.PocketCoral,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        )
    }

    val openEpisode = ui.selectedPocketEpisode
    if (openEpisode != null && canManage) {
        PocketEpisodeDetailSheet(
            ep = openEpisode,
            ui = ui,
            controller = controller
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(subTabs) { (key, labelRes) ->
                val active = ui.pocketTab == key && !ui.pocketSearchActive
                val tabIcon = when (key) {
                    "discover" -> TrmIcons.Explore
                    "playlists" -> TrmIcons.FilterList
                    "starred" -> TrmIcons.Star
                    "history" -> TrmIcons.History
                    else -> null
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (active) RoonColors.PocketCoral else RoonColors.Surface)
                        .border(
                            1.dp,
                            if (active) RoonColors.PocketCoral else RoonColors.Hairline,
                            RoundedCornerShape(999.dp)
                        )
                        .clickable { controller.switchPocketTab(key) }
                        .padding(horizontal = 13.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (tabIcon != null) {
                        Icon(
                            imageVector = tabIcon,
                            contentDescription = null,
                            tint = if (active) Color(0xFF140B0B) else RoonColors.PocketCoral,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Text(
                        text = stringResource(labelRes),
                        color = if (active) Color(0xFF140B0B) else RoonColors.TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            if (!ui.isPocketAccountBoardLocked && ui.pocketAccounts.size > 1 && ui.activePocketAccountId.isNotBlank()) {
                item {
                    val accLabel = ui.pocketAccounts.firstOrNull { it.id == ui.activePocketAccountId }?.label
                        ?: ui.activePocketAccountId
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(RoonColors.SurfaceElevated)
                            .border(1.dp, RoonColors.Hairline, RoundedCornerShape(999.dp))
                            .clickable { controller.requestPocketAccountPicker() }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.tabs_pocket_account_chip, accLabel),
                            color = RoonColors.TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        if (ui.needsPocketAccountSelection && ui.pocketAccounts.size > 1) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(RoonColors.SurfaceElevated)
                            .border(1.dp, RoonColors.PocketCoral, RoundedCornerShape(10.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.tabs_pocket_choose_account_title),
                            color = RoonColors.TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = stringResource(R.string.tabs_pocket_choose_account_body),
                            color = RoonColors.TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                }
                items(ui.pocketAccounts) { acc ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(RoonColors.Surface)
                            .border(1.dp, RoonColors.Hairline, RoundedCornerShape(8.dp))
                            .clickable { controller.selectPocketAccountForCurrentZone(acc.id) }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = acc.label,
                                color = RoonColors.TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (acc.email.isNotBlank()) {
                                Text(
                                    text = acc.email,
                                    color = RoonColors.TextSecondary,
                                    fontSize = 12.sp
                                )
                            }
                        }
                        Icon(
                            imageVector = TrmIcons.ChevronRight,
                            contentDescription = stringResource(R.string.tabs_cd_select),
                            tint = RoonColors.PocketCoral
                        )
                    }
                }
            }
            return
        }

        val openDetail = ui.pocketPodcastDetail
        if (openDetail != null) {
            PocketPodcastDetailView(
                detail = openDetail,
                ui = ui,
                canExplore = canExplore,
                controller = controller
            )
            return
        }

        val inSubDrillDown = ui.pocketDiscoverListSourceId != null ||
            (ui.pocketTab == "playlists" && canLibrary && (ui.pocketActivePlaylist != null || ui.pocketPlaylistLoading)) ||
            (ui.pocketTab == "subs" && canFolders && (ui.pocketActiveFolder != null || ui.pocketFolderLoading))
        if (canExplore && !inSubDrillDown) {
            ServiceSearchBar(
                value = searchDraft,
                onValueChange = { searchDraft = it },
                placeholder = stringResource(R.string.tabs_pocket_search_placeholder),
                accentColor = RoonColors.PocketCoral,
                onSearch = { controller.searchPocketCasts(searchDraft) },
                onClear = {
                    searchDraft = ""
                    controller.clearPocketSearch()
                }
            )
            Spacer(Modifier.height(6.dp))
        }

        if (canExplore && (ui.pocketSearchActive || ui.pocketSearchResults != null)) {
            PocketGlobalSearchView(ui = ui, controller = controller)
            return
        }

        if (ui.pocketTab == "discover" && canExplore) {
            if (ui.pocketDiscoverListSourceId != null) {
                PocketDiscoverListView(ui = ui, controller = controller)
            } else {
                PocketDiscoverIndexView(ui = ui, controller = controller)
            }
            return
        }

        if (ui.pocketTab == "playlists" && canLibrary) {
            if (ui.pocketActivePlaylist != null || ui.pocketPlaylistLoading) {
                PocketPlaylistDetailView(ui = ui, controller = controller)
            } else {
                PocketPlaylistsIndexView(ui = ui, controller = controller)
            }
            return
        }

        if (ui.pocketTab == "subs") {
            if (canFolders && (ui.pocketActiveFolder != null || ui.pocketFolderLoading)) {
                PocketFolderDetailView(ui = ui, controller = controller)
                return
            }
            if (ui.isPocketLoading && ui.pocketSubscriptions.isEmpty() && (!canFolders || ui.pocketFolders.isEmpty())) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = RoonColors.PocketCoral, modifier = Modifier.size(28.dp))
                }
            } else if (ui.pocketError != null) {
                PocketErrorState(
                    message = ui.pocketError,
                    onRetry = { controller.reloadPocketNow() }
                )
            } else if (ui.pocketSubscriptions.isEmpty() && (!canFolders || ui.pocketFolders.isEmpty())) {
                PocketEmptyState(onReload = { controller.reloadPocketNow() })
            } else {
                val displayPodcasts = if (canFolders && (ui.pocketFolders.isNotEmpty() || ui.pocketRootPodcasts.isNotEmpty())) {
                    ui.pocketRootPodcasts
                } else {
                    ui.pocketSubscriptions
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (canFolders) {
                        item(key = "folders_action_row") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(RoonColors.SurfaceElevated)
                                        .border(1.dp, RoonColors.Hairline, RoundedCornerShape(999.dp))
                                        .clickable(enabled = !ui.isPocketActionBusy) { showCreateFolderDialog = true }
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = TrmIcons.CreateNewFolder,
                                        contentDescription = null,
                                        tint = RoonColors.PocketCoral,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.tabs_pocket_new_folder),
                                        color = RoonColors.TextPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                        if (ui.pocketFolders.isNotEmpty()) {
                            items(ui.pocketFolders, key = { "folder_${it.uuid}" }) { folder ->
                                PocketFolderRow(
                                    folder = folder,
                                    onClick = { controller.openPocketFolder(folder) }
                                )
                            }
                        }
                    }
                    items(displayPodcasts.chunked(3)) { trio ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            for (sub in trio) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { controller.openPocketSubscription(sub) }
                                ) {
                                    LyrionArtwork(
                                        imagePath = sub.imagePath,
                                        fallbackText = sub.title,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(1f),
                                        cornerRadiusDp = 8
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = sub.title,
                                        color = RoonColors.TextPrimary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            repeat(3 - trio.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
            return
        }

        if (ui.isPocketLoading && ui.pocketEpisodes.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = RoonColors.PocketCoral, modifier = Modifier.size(28.dp))
            }
        } else if (ui.pocketError != null && ui.pocketEpisodes.isEmpty()) {
            PocketErrorState(
                message = ui.pocketError,
                onRetry = { controller.reloadPocketNow() }
            )
        } else if (ui.pocketEpisodes.isEmpty()) {
            val emptyRes = when (ui.pocketTab) {
                "starred" -> R.string.tabs_pocket_starred_empty
                "history" -> R.string.tabs_pocket_history_empty
                else -> R.string.tabs_pocket_empty
            }
            PocketEmptyState(
                messageRes = emptyRes,
                onReload = { controller.reloadPocketNow() }
            )
        } else {
            val isUpNext = ui.pocketTab == "up_next"
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isUpNext && canManage && ui.pocketEpisodes.isNotEmpty()) {
                    item(key = "up_next_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = pluralStringResource(
                                    R.plurals.tabs_episodes_count,
                                    ui.pocketEpisodes.size,
                                    ui.pocketEpisodes.size
                                ),
                                color = RoonColors.TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(RoonColors.Surface)
                                    .border(1.dp, RoonColors.Hairline, RoundedCornerShape(999.dp))
                                    .clickable(enabled = !ui.isPocketActionBusy) { showClearQueueDialog = true }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = TrmIcons.DeleteOutline,
                                    contentDescription = null,
                                    tint = RoonColors.PocketCoral,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = stringResource(R.string.tabs_pocket_clear_queue),
                                    color = RoonColors.PocketCoral,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
                itemsIndexed(
                    ui.pocketEpisodes,
                    key = { idx, ep -> ep.uuid.ifBlank { "${ep.title}_$idx" } }
                ) { idx, ep ->
                    PocketEpisodeRow(
                        ep = ep,
                        canManage = canManage,
                        onPlay = { controller.playPocketEpisode(ep) },
                        onOpenDetail = if (canManage) {
                            { controller.openPocketEpisodeDetail(ep) }
                        } else {
                            null
                        },
                        upNextIndex = if (isUpNext && canManage) idx else -1,
                        upNextTotal = if (isUpNext && canManage) ui.pocketEpisodes.size else 0,
                        onUpNextMoveUp = if (isUpNext && canManage) {
                            { controller.mutatePocketUpNext(PocketUpNextOp.MOVE, ep = ep, dir = "up") }
                        } else {
                            null
                        },
                        onUpNextMoveDown = if (isUpNext && canManage) {
                            { controller.mutatePocketUpNext(PocketUpNextOp.MOVE, ep = ep, dir = "down") }
                        } else {
                            null
                        },
                        onUpNextMoveTop = if (isUpNext && canManage) {
                            { controller.mutatePocketUpNext(PocketUpNextOp.MOVE, ep = ep, dir = "top") }
                        } else {
                            null
                        },
                        onUpNextRemove = if (isUpNext && canManage) {
                            { controller.mutatePocketUpNext(PocketUpNextOp.REMOVE, ep = ep) }
                        } else {
                            null
                        }
                    )
                }
                if (ui.pocketError != null) {
                    item(key = "tab_episodes_error") {
                        PocketErrorState(
                            message = ui.pocketError,
                            onRetry = { controller.loadMorePocketTabEpisodes() },
                            fillMaxSize = false
                        )
                    }
                } else if (ui.pocketListHasMore) {
                    item(key = "tab_episodes_load_more") {
                        PocketLoadMoreButton(
                            loading = ui.pocketListLoadingMore,
                            onClick = { controller.loadMorePocketTabEpisodes() }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PocketGlobalSearchView(
    ui: RoonUiState,
    controller: RoonController
) {
    val filters = remember {
        listOf(
            "all" to R.string.tabs_pocket_search_all,
            "podcasts" to R.string.tabs_pocket_search_podcasts,
            "episodes" to R.string.tabs_pocket_search_episodes
        )
    }
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            for ((key, labelRes) in filters) {
                val active = ui.pocketSearchFilter == key
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (active) RoonColors.PocketCoral else RoonColors.Surface)
                        .border(
                            1.dp,
                            if (active) RoonColors.PocketCoral else RoonColors.Hairline,
                            RoundedCornerShape(999.dp)
                        )
                        .clickable { controller.setPocketSearchFilter(key) }
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = stringResource(labelRes),
                        color = if (active) Color(0xFF140B0B) else RoonColors.TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        val results = ui.pocketSearchResults
        if (ui.isPocketSearchLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = RoonColors.PocketCoral, modifier = Modifier.size(28.dp))
            }
            return
        }
        if (ui.pocketSearchError != null) {
            PocketErrorState(
                message = ui.pocketSearchError,
                onRetry = { controller.searchPocketCasts(ui.pocketSearchQuery, ui.pocketSearchFilter) }
            )
            return
        }
        val showPodcasts = results != null && (ui.pocketSearchFilter == "all" || ui.pocketSearchFilter == "podcasts") && results.podcasts.isNotEmpty()
        val showEpisodes = results != null && (ui.pocketSearchFilter == "all" || ui.pocketSearchFilter == "episodes") && results.episodes.isNotEmpty()
        if (!showPodcasts && !showEpisodes) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = stringResource(R.string.tabs_pocket_search_empty),
                    color = RoonColors.TextMuted,
                    fontSize = 13.sp
                )
            }
            return
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (showPodcasts) {
                item {
                    Text(
                        text = stringResource(R.string.tabs_pocket_search_section_podcasts),
                        color = RoonColors.TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                    )
                }
                items(results.podcasts, key = { "pod_${it.uuid}" }) { pod ->
                    PocketPodcastRow(
                        title = pod.title,
                        author = pod.author,
                        imagePath = pod.imagePath.ifBlank { null },
                        subscribed = pod.subscribed,
                        onClick = {
                            controller.openPocketPodcast(
                                uuid = pod.uuid,
                                title = pod.title,
                                author = pod.author,
                                imagePath = pod.imagePath,
                                subscribedHint = pod.subscribed
                            )
                        }
                    )
                }
            }
            if (showEpisodes) {
                item {
                    Text(
                        text = stringResource(R.string.tabs_pocket_search_section_episodes),
                        color = RoonColors.TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = if (showPodcasts) 10.dp else 4.dp, bottom = 2.dp)
                    )
                }
                items(results.episodes, key = { "ep_${it.uuid}_${it.title}" }) { ep ->
                    PocketEpisodeRow(
                        ep = ep,
                        canManage = ui.canManagePocketEpisodes,
                        onPlay = { controller.playPocketEpisode(ep) },
                        onOpenDetail = if (ui.canManagePocketEpisodes) {
                            { controller.openPocketEpisodeDetail(ep) }
                        } else {
                            null
                        }
                    )
                }
            }
        }
    }
}

private fun isNorwegianLocale(): Boolean =
    Locale.getDefault().language.lowercase() in setOf("nb", "nn", "no")

@Composable
private fun PocketDiscoverIndexView(
    ui: RoonUiState,
    controller: RoonController
) {
    val index = ui.pocketDiscoverIndex
    val isNo = isNorwegianLocale()
    var showRegionDialog by remember { mutableStateOf(false) }

    if (ui.isPocketDiscoverLoading && index == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = RoonColors.PocketCoral, modifier = Modifier.size(28.dp))
        }
        return
    }
    if (ui.pocketDiscoverError != null) {
        PocketErrorState(
            message = ui.pocketDiscoverError,
            onRetry = { controller.reloadPocketNow() }
        )
        return
    }
    if (index == null) {
        PocketEmptyState(onReload = { controller.reloadPocketNow() })
        return
    }
    val visibleSections = remember(index.sections) {
        index.sections.filterNot { PocketDiscoverLocalizer.isIncompleteRecommendationHeading(it.title) }
    }
    if (visibleSections.isEmpty() && index.categories.isEmpty()) {
        PocketEmptyState(onReload = { controller.reloadPocketNow() })
        return
    }

    if (showRegionDialog && index.regions.isNotEmpty()) {
        PocketRegionPickerDialog(
            regions = index.regions,
            selectedCode = index.region,
            onDismiss = { showRegionDialog = false },
            onSelect = { region ->
                showRegionDialog = false
                controller.selectPocketDiscoverRegion(region.code)
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (index.regions.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val regionLabel = PocketDiscoverLocalizer.localizeRegion(
                        index.region,
                        index.regionName.ifBlank { index.region.uppercase() },
                        isNo
                    )
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(RoonColors.SurfaceElevated)
                            .border(1.dp, RoonColors.Hairline, RoundedCornerShape(999.dp))
                            .clickable { showRegionDialog = true }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = TrmIcons.Public,
                            contentDescription = stringResource(R.string.tabs_pocket_cd_region),
                            tint = RoonColors.PocketCoral,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = regionLabel,
                            color = RoonColors.TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        if (ui.isPocketDiscoverLoading) {
            item {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp),
                    color = RoonColors.PocketCoral,
                    trackColor = RoonColors.Hairline
                )
            }
        }

        items(visibleSections, key = { "sec_${it.id}_${it.sourceId}" }) { section ->
            val localizedTitle = PocketDiscoverLocalizer.localizeHeading(section.title, isNo)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(RoonColors.Surface)
                    .border(1.dp, RoonColors.Hairline, RoundedCornerShape(10.dp))
                    .clickable { controller.openPocketDiscoverList(section.sourceId, localizedTitle) }
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = localizedTitle,
                    color = RoonColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = TrmIcons.ChevronRight,
                    contentDescription = null,
                    tint = RoonColors.TextMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        if (index.categories.isNotEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.tabs_pocket_discover_categories),
                    color = RoonColors.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                )
            }
            items(index.categories.chunked(2)) { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (cat in pair) {
                        val localizedCat = PocketDiscoverLocalizer.localizeCategory(cat.name, isNo)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(RoonColors.Surface)
                                .border(1.dp, RoonColors.Hairline, RoundedCornerShape(10.dp))
                                .clickable { controller.openPocketDiscoverList(cat.sourceId, localizedCat) }
                                .padding(horizontal = 12.dp, vertical = 12.dp)
                        ) {
                            Text(
                                text = localizedCat,
                                color = RoonColors.TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun PocketRegionPickerDialog(
    regions: List<PocketDiscoverRegion>,
    selectedCode: String,
    onDismiss: () -> Unit,
    onSelect: (PocketDiscoverRegion) -> Unit
) {
    val isNo = isNorwegianLocale()
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = RoonColors.SurfaceElevated,
        titleContentColor = RoonColors.TextPrimary,
        textContentColor = RoonColors.TextPrimary,
        title = {
            Text(
                text = stringResource(R.string.tabs_pocket_discover_region_title),
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(320.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items(regions, key = { it.code }) { reg ->
                    val selected = reg.code.equals(selectedCode, ignoreCase = true)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) RoonColors.Surface else Color.Transparent)
                            .clickable { onSelect(reg) }
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = PocketDiscoverLocalizer.localizeRegion(reg.code, reg.name, isNo),
                            color = if (selected) RoonColors.PocketCoral else RoonColors.TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier.weight(1f)
                        )
                        if (selected) {
                            Icon(
                                imageVector = TrmIcons.Check,
                                contentDescription = null,
                                tint = RoonColors.PocketCoral,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.tabs_pocket_cancel), color = RoonColors.TextSecondary)
            }
        }
    )
}

@Composable
private fun PocketDiscoverListView(
    ui: RoonUiState,
    controller: RoonController
) {
    val page = ui.pocketDiscoverListPage
    val isNo = isNorwegianLocale()
    val rawHeading = page?.title?.ifBlank { ui.pocketDiscoverListTitle } ?: ui.pocketDiscoverListTitle
    val heading = PocketDiscoverLocalizer.localizeHeading(
        PocketDiscoverLocalizer.localizeCategory(rawHeading, isNo),
        isNo
    )
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { controller.navigatePocketBack() }
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.tabs_cd_back),
                tint = RoonColors.PocketCoral,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = heading,
                    color = RoonColors.PocketCoral,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!page?.subtitle.isNullOrBlank()) {
                    Text(
                        text = page?.subtitle.orEmpty(),
                        color = RoonColors.TextSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (ui.isPocketDiscoverListLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = RoonColors.PocketCoral, modifier = Modifier.size(28.dp))
            }
            return
        }
        if (ui.pocketDiscoverListError != null && (page == null || page.items.isEmpty())) {
            PocketErrorState(
                message = ui.pocketDiscoverListError,
                onRetry = {
                    val srcId = ui.pocketDiscoverListSourceId.orEmpty()
                    if (srcId.isNotBlank()) {
                        controller.openPocketDiscoverList(srcId, ui.pocketDiscoverListTitle)
                    }
                }
            )
            return
        }
        if (page == null || page.items.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = stringResource(R.string.tabs_pocket_discover_empty),
                    color = RoonColors.TextMuted,
                    fontSize = 13.sp
                )
            }
            return
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(page.items, key = { "${it.itemType}_${it.uuid}_${it.title}" }) { item ->
                if (item.itemType.equals("episode", ignoreCase = true)) {
                    val ep = PocketEpisode(
                        uuid = item.uuid,
                        podcastUuid = item.podcastUuid,
                        title = item.title,
                        podcastTitle = item.podcastTitle.ifBlank { item.author },
                        url = item.url,
                        posSec = 0,
                        durationSec = item.durationSec,
                        imagePath = item.imagePath.ifBlank { null },
                        published = item.published
                    )
                    PocketEpisodeRow(
                        ep = ep,
                        canManage = ui.canManagePocketEpisodes,
                        onPlay = { controller.playPocketDiscoverEpisode(item) },
                        onOpenDetail = if (ui.canManagePocketEpisodes) {
                            { controller.openPocketEpisodeDetail(ep) }
                        } else {
                            null
                        }
                    )
                } else {
                    PocketPodcastRow(
                        title = item.title,
                        author = item.author,
                        imagePath = item.imagePath.ifBlank { null },
                        subscribed = item.subscribed,
                        onClick = {
                            controller.openPocketPodcast(
                                uuid = item.uuid,
                                title = item.title,
                                author = item.author,
                                imagePath = item.imagePath,
                                subscribedHint = item.subscribed
                            )
                        }
                    )
                }
            }
            if (ui.pocketDiscoverListError != null) {
                item {
                    PocketErrorState(
                        message = ui.pocketDiscoverListError,
                        onRetry = { controller.loadMorePocketDiscoverList() },
                        fillMaxSize = false
                    )
                }
            } else if (page.hasMore) {
                item {
                    PocketLoadMoreButton(
                        loading = ui.isPocketDiscoverListLoadingMore,
                        onClick = { controller.loadMorePocketDiscoverList() }
                    )
                }
            }
        }
    }
}

@Composable
private fun PocketPodcastDetailView(
    detail: PocketPodcastDetail,
    ui: RoonUiState,
    canExplore: Boolean,
    controller: RoonController
) {
    var descriptionExpanded by remember(detail.uuid) { mutableStateOf(false) }
    var showUnsubscribeDialog by remember(detail.uuid) { mutableStateOf(false) }
    var showFolderPicker by remember(detail.uuid) { mutableStateOf(false) }
    var sortMenuExpanded by remember(detail.uuid) { mutableStateOf(false) }
    var epSearchDraft by remember(detail.uuid, ui.pocketPodcastQuery) { mutableStateOf(ui.pocketPodcastQuery) }
    val canPickFolder = ui.canUsePocketLibrary && ui.pocketHasPlus && detail.subscribed

    if (showFolderPicker && canPickFolder) {
        PocketPickFolderDialog(
            folders = ui.pocketFolders,
            onDismiss = { showFolderPicker = false },
            onSelect = { pickedFolderUuid ->
                showFolderPicker = false
                controller.movePocketPodcastsToFolder(listOf(detail.uuid), pickedFolderUuid)
            }
        )
    }

    val cleanDescription = remember(detail.description) {
        detail.description
            .replace(Regex("<[^>]*>"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
    val metaLine = remember(detail.category, detail.episodeFrequency) {
        listOf(detail.category, detail.episodeFrequency).filter { it.isNotBlank() }.joinToString(" · ")
    }
    val formattedCount = remember(detail.totalEpisodes) {
        NumberFormat.getIntegerInstance().format(detail.totalEpisodes.coerceAtLeast(detail.episodes.size))
    }

    if (showUnsubscribeDialog) {
        AlertDialog(
            onDismissRequest = { showUnsubscribeDialog = false },
            containerColor = RoonColors.SurfaceElevated,
            titleContentColor = RoonColors.TextPrimary,
            textContentColor = RoonColors.TextSecondary,
            title = {
                Text(
                    text = stringResource(R.string.tabs_pocket_unsubscribe_title, detail.title),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold
                )
            },
            dismissButton = {
                TextButton(onClick = { showUnsubscribeDialog = false }) {
                    Text(stringResource(R.string.tabs_pocket_cancel), color = RoonColors.TextSecondary)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showUnsubscribeDialog = false
                        controller.setPocketSubscription(detail.uuid, detail.title, subscribe = false)
                    }
                ) {
                    Text(
                        text = stringResource(R.string.tabs_pocket_unsubscribe_confirm),
                        color = RoonColors.PocketCoral,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { controller.navigatePocketBack() }
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.tabs_cd_back),
                tint = RoonColors.PocketCoral,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = detail.title,
                color = RoonColors.PocketCoral,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(RoonColors.SurfaceElevated)
                        .border(1.dp, RoonColors.Hairline, RoundedCornerShape(12.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.Top) {
                        LyrionArtwork(
                            imagePath = detail.imagePath.ifBlank { null },
                            fallbackText = detail.title,
                            modifier = Modifier.size(92.dp),
                            cornerRadiusDp = 10
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = detail.title,
                                color = RoonColors.TextPrimary,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (detail.author.isNotBlank()) {
                                Text(
                                    text = detail.author,
                                    color = RoonColors.TextSecondary,
                                    fontSize = 13.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (metaLine.isNotBlank()) {
                                Text(
                                    text = metaLine,
                                    color = RoonColors.TextMuted,
                                    fontSize = 11.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (canExplore || canPickFolder) {
                                Spacer(Modifier.height(4.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (canExplore) {
                                        if (detail.subscribed) {
                                            OutlinedButton(
                                                onClick = { showUnsubscribeDialog = true },
                                                enabled = !ui.isPocketSubscriptionUpdating,
                                                shape = RoundedCornerShape(999.dp),
                                                border = BorderStroke(1.dp, RoonColors.PocketCoral),
                                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = TrmIcons.Check,
                                                    contentDescription = null,
                                                    tint = RoonColors.PocketCoral,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                                Spacer(Modifier.width(6.dp))
                                                Text(
                                                    text = stringResource(R.string.tabs_pocket_following),
                                                    color = RoonColors.PocketCoral,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        } else {
                                            Button(
                                                onClick = {
                                                    controller.setPocketSubscription(detail.uuid, detail.title, subscribe = true)
                                                },
                                                enabled = !ui.isPocketSubscriptionUpdating,
                                                shape = RoundedCornerShape(999.dp),
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = RoonColors.PocketCoral,
                                                    contentColor = Color(0xFF140B0B)
                                                ),
                                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.tabs_pocket_follow),
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                    if (canPickFolder) {
                                        OutlinedButton(
                                            onClick = { showFolderPicker = true },
                                            enabled = !ui.isPocketActionBusy,
                                            shape = RoundedCornerShape(999.dp),
                                            border = BorderStroke(1.dp, RoonColors.Hairline),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                        ) {
                                            Icon(
                                                imageVector = TrmIcons.Folder,
                                                contentDescription = null,
                                                tint = RoonColors.TextSecondary,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Spacer(Modifier.width(5.dp))
                                            Text(
                                                text = stringResource(R.string.tabs_pocket_folder),
                                                color = RoonColors.TextPrimary,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (cleanDescription.isNotBlank()) {
                        val isLong = cleanDescription.length > 140
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = isLong) { descriptionExpanded = !descriptionExpanded },
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = cleanDescription,
                                color = RoonColors.TextSecondary,
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                                maxLines = if (descriptionExpanded) Int.MAX_VALUE else 3,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (isLong) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = stringResource(
                                            if (descriptionExpanded) R.string.tabs_pocket_show_less else R.string.tabs_pocket_show_more
                                        ),
                                        color = RoonColors.PocketCoral,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Icon(
                                        imageVector = if (descriptionExpanded) TrmIcons.ExpandLess else TrmIcons.ExpandMore,
                                        contentDescription = null,
                                        tint = RoonColors.PocketCoral,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (canExplore) {
                item {
                    OutlinedTextField(
                        value = epSearchDraft,
                        onValueChange = { epSearchDraft = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = {
                            Text(
                                text = stringResource(R.string.tabs_pocket_search_episodes_hint),
                                fontSize = 13.sp,
                                color = RoonColors.TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        singleLine = true,
                        leadingIcon = {
                            Icon(Icons.Default.Search, contentDescription = null, tint = RoonColors.TextSecondary, modifier = Modifier.size(18.dp))
                        },
                        trailingIcon = {
                            if (epSearchDraft.isNotEmpty()) {
                                IconButton(
                                    onClick = {
                                        epSearchDraft = ""
                                        controller.searchPocketPodcastEpisodes("")
                                    }
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = stringResource(R.string.tabs_cd_clear),
                                        tint = RoonColors.TextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { controller.searchPocketPodcastEpisodes(epSearchDraft) }),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = RoonColors.Surface,
                            unfocusedContainerColor = RoonColors.Surface,
                            focusedBorderColor = RoonColors.PocketCoral,
                            unfocusedBorderColor = RoonColors.Hairline,
                            focusedTextColor = RoonColors.TextPrimary,
                            unfocusedTextColor = RoonColors.TextPrimary
                        ),
                        shape = RoundedCornerShape(8.dp)
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val countNum = detail.totalEpisodes.coerceAtLeast(detail.episodes.size)
                    Text(
                        text = pluralStringResource(R.plurals.tabs_pocket_episodes_total, countNum, formattedCount),
                        color = RoonColors.TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (ui.canManagePocketEpisodes) {
                            val showArch = ui.pocketPodcastIncludeArchived
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(if (showArch) RoonColors.PocketCoral.copy(alpha = 0.16f) else RoonColors.Surface)
                                    .border(
                                        1.dp,
                                        if (showArch) RoonColors.PocketCoral else RoonColors.Hairline,
                                        RoundedCornerShape(999.dp)
                                    )
                                    .clickable { controller.togglePocketPodcastIncludeArchived() }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = TrmIcons.Archive,
                                    contentDescription = null,
                                    tint = if (showArch) RoonColors.PocketCoral else RoonColors.TextSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = stringResource(R.string.tabs_pocket_show_archived),
                                    color = if (showArch) RoonColors.PocketCoral else RoonColors.TextPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        Box {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(RoonColors.Surface)
                                    .border(1.dp, RoonColors.Hairline, RoundedCornerShape(999.dp))
                                    .clickable { sortMenuExpanded = true }
                                    .padding(horizontal = 11.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = TrmIcons.Sort,
                                    contentDescription = stringResource(R.string.tabs_pocket_cd_sort),
                                    tint = RoonColors.PocketCoral,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = stringResource(pocketSortLabelRes(ui.pocketPodcastSort)),
                                    color = RoonColors.TextPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            DropdownMenu(
                                expanded = sortMenuExpanded,
                                onDismissRequest = { sortMenuExpanded = false }
                            ) {
                                for (order in PocketSortOrder.entries) {
                                    val selected = order == ui.pocketPodcastSort
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = stringResource(pocketSortLabelRes(order)),
                                                color = if (selected) RoonColors.PocketCoral else RoonColors.TextPrimary,
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                            )
                                        },
                                        onClick = {
                                            sortMenuExpanded = false
                                            controller.setPocketPodcastSort(order)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (ui.isPocketPodcastLoading) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = RoonColors.PocketCoral, modifier = Modifier.size(28.dp))
                    }
                }
            } else if (ui.pocketPodcastError != null && detail.episodes.isEmpty()) {
                item {
                    PocketErrorState(
                        message = ui.pocketPodcastError,
                        onRetry = { controller.retryPocketPodcastDetail() },
                        fillMaxSize = false
                    )
                }
            } else if (detail.episodes.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.tabs_pocket_no_episodes),
                            color = RoonColors.TextMuted,
                            fontSize = 13.sp
                        )
                    }
                }
            } else {
                items(detail.episodes, key = { it.uuid.ifBlank { "${it.title}_${it.published}" } }) { ep ->
                    PocketEpisodeRow(
                        ep = ep,
                        showPodcastTitle = false,
                        canManage = ui.canManagePocketEpisodes,
                        onPlay = { controller.playPocketEpisode(ep) },
                        onOpenDetail = if (ui.canManagePocketEpisodes) {
                            { controller.openPocketEpisodeDetail(ep) }
                        } else {
                            null
                        }
                    )
                }
                if (ui.pocketPodcastError != null) {
                    item {
                        PocketErrorState(
                            message = ui.pocketPodcastError,
                            onRetry = { controller.loadMorePocketPodcastEpisodes() },
                            fillMaxSize = false
                        )
                    }
                } else if (detail.hasMore) {
                    item {
                        PocketLoadMoreButton(
                            loading = ui.isPocketPodcastLoadingMore,
                            onClick = { controller.loadMorePocketPodcastEpisodes() }
                        )
                    }
                }
            }
        }
    }
}

private fun pocketSortLabelRes(sort: PocketSortOrder): Int = when (sort) {
    PocketSortOrder.NEWEST -> R.string.tabs_pocket_sort_newest
    PocketSortOrder.OLDEST -> R.string.tabs_pocket_sort_oldest
    PocketSortOrder.SHORTEST -> R.string.tabs_pocket_sort_shortest
    PocketSortOrder.LONGEST -> R.string.tabs_pocket_sort_longest
    PocketSortOrder.TITLE -> R.string.tabs_pocket_sort_title
}

@Composable
private fun PocketPodcastRow(
    title: String,
    author: String,
    imagePath: String?,
    subscribed: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(RoonColors.Surface)
            .border(1.dp, RoonColors.Hairline, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LyrionArtwork(
            imagePath = imagePath,
            fallbackText = title,
            modifier = Modifier.size(50.dp),
            cornerRadiusDp = 6
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = RoonColors.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (author.isNotBlank()) {
                Text(
                    text = author,
                    color = RoonColors.TextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (subscribed) {
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = TrmIcons.CheckCircle,
                contentDescription = stringResource(R.string.tabs_pocket_cd_subscribed),
                tint = RoonColors.PocketCoral,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(Modifier.width(4.dp))
        Icon(
            imageVector = TrmIcons.ChevronRight,
            contentDescription = null,
            tint = RoonColors.TextMuted,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun PocketLoadMoreButton(
    loading: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        OutlinedButton(
            onClick = onClick,
            enabled = !loading,
            shape = RoundedCornerShape(999.dp),
            border = BorderStroke(1.dp, RoonColors.PocketCoral)
        ) {
            if (loading) {
                CircularProgressIndicator(
                    color = RoonColors.PocketCoral,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.tabs_pocket_loading_more),
                    color = RoonColors.PocketCoral,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            } else {
                Text(
                    text = stringResource(R.string.tabs_pocket_load_more),
                    color = RoonColors.PocketCoral,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun PocketErrorState(
    message: String,
    onRetry: () -> Unit,
    fillMaxSize: Boolean = true
) {
    Box(
        modifier = if (fillMaxSize) Modifier.fillMaxSize() else Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(24.dp)
        ) {
            Icon(
                imageVector = TrmIcons.ErrorOutline,
                contentDescription = null,
                tint = RoonColors.ErrorRed,
                modifier = Modifier.size(30.dp)
            )
            Text(
                text = stringResource(R.string.tabs_pocket_error_title),
                color = RoonColors.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            if (message.isNotBlank()) {
                Text(
                    text = message,
                    color = RoonColors.TextSecondary,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
            }
            OutlinedButton(
                onClick = onRetry,
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, RoonColors.PocketCoral)
            ) {
                Text(
                    text = stringResource(R.string.tabs_pocket_retry),
                    color = RoonColors.PocketCoral,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun PocketEmptyState(
    onReload: () -> Unit,
    messageRes: Int = R.string.tabs_pocket_empty
) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(24.dp)
        ) {
            Text(
                text = stringResource(messageRes),
                color = RoonColors.TextMuted,
                fontSize = 14.sp
            )
            OutlinedButton(
                onClick = onReload,
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, RoonColors.PocketCoral)
            ) {
                Text(stringResource(R.string.tabs_reload), color = RoonColors.PocketCoral, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun PocketPlaylistsIndexView(
    ui: RoonUiState,
    controller: RoonController
) {
    if (ui.pocketPlaylistsLoading && ui.pocketPlaylists.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = RoonColors.PocketCoral, modifier = Modifier.size(28.dp))
        }
        return
    }
    if (ui.pocketPlaylistsError != null && ui.pocketPlaylists.isEmpty()) {
        PocketErrorState(
            message = ui.pocketPlaylistsError,
            onRetry = { controller.reloadPocketNow() }
        )
        return
    }
    if (ui.pocketPlaylists.isEmpty()) {
        PocketEmptyState(
            messageRes = R.string.tabs_pocket_filters_empty,
            onReload = { controller.reloadPocketNow() }
        )
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(ui.pocketPlaylists, key = { "pl_${it.uuid}" }) { pl ->
            PocketPlaylistRow(
                playlist = pl,
                onClick = { controller.openPocketPlaylist(pl) }
            )
        }
    }
}

@Composable
private fun PocketPlaylistRow(
    playlist: PocketPlaylistSummary,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(RoonColors.Surface)
            .border(1.dp, RoonColors.Hairline, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(RoonColors.PocketCoral.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (playlist.manual) TrmIcons.QueueMusic else TrmIcons.FilterList,
                contentDescription = null,
                tint = RoonColors.PocketCoral,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = playlist.title,
                color = RoonColors.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(
                    if (playlist.manual) R.string.tabs_pocket_playlist_manual else R.string.tabs_pocket_playlist_smart
                ),
                color = RoonColors.TextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
        }
        Icon(
            imageVector = TrmIcons.ChevronRight,
            contentDescription = null,
            tint = RoonColors.TextMuted,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun PocketPlaylistDetailView(
    ui: RoonUiState,
    controller: RoonController
) {
    val playlist = ui.pocketActivePlaylist
    val canManage = ui.canManagePocketEpisodes
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { controller.navigatePocketBack() }
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.tabs_cd_back),
                tint = RoonColors.PocketCoral,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = playlist?.title.orEmpty(),
                color = RoonColors.PocketCoral,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (playlist != null && playlist.total > 0) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = pluralStringResource(R.plurals.tabs_episodes_count, playlist.total, playlist.total),
                    color = RoonColors.TextSecondary,
                    fontSize = 11.sp
                )
            }
        }

        if (ui.pocketPlaylistLoading && (playlist == null || playlist.episodes.isEmpty())) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = RoonColors.PocketCoral, modifier = Modifier.size(28.dp))
            }
            return
        }
        if (ui.pocketPlaylistError != null && (playlist == null || playlist.episodes.isEmpty())) {
            PocketErrorState(
                message = ui.pocketPlaylistError,
                onRetry = { controller.retryPocketActivePlaylist() }
            )
            return
        }
        if (playlist != null && playlist.downloadOnly) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 24.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(RoonColors.SurfaceElevated)
                        .border(1.dp, RoonColors.Hairline, RoundedCornerShape(10.dp))
                        .padding(14.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = TrmIcons.FilterList,
                        contentDescription = null,
                        tint = RoonColors.PocketCoral,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = stringResource(R.string.pocket_filter_downloaded_unsupported),
                        color = RoonColors.TextSecondary,
                        fontSize = 13.sp
                    )
                }
            }
            return
        }
        if (playlist != null && playlist.limited) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(RoonColors.SurfaceElevated)
                    .border(1.dp, RoonColors.Hairline, RoundedCornerShape(8.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = TrmIcons.FilterList,
                    contentDescription = null,
                    tint = RoonColors.PocketCoral,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = stringResource(
                        R.string.pocket_filter_limited_notice,
                        playlist.scannedPodcasts,
                        playlist.totalPodcasts
                    ),
                    color = RoonColors.TextSecondary,
                    fontSize = 12.sp
                )
            }
        }
        if (playlist == null || playlist.episodes.isEmpty()) {
            PocketEmptyState(
                messageRes = R.string.tabs_pocket_no_episodes,
                onReload = { controller.retryPocketActivePlaylist() }
            )
            return
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(
                playlist.episodes,
                key = { idx, ep -> ep.uuid.ifBlank { "${ep.title}_$idx" } }
            ) { _, ep ->
                PocketEpisodeRow(
                    ep = ep,
                    canManage = canManage,
                    onPlay = { controller.playPocketEpisode(ep) },
                    onOpenDetail = if (canManage) {
                        { controller.openPocketEpisodeDetail(ep) }
                    } else {
                        null
                    }
                )
            }
            if (ui.pocketPlaylistError != null) {
                item(key = "pl_error") {
                    PocketErrorState(
                        message = ui.pocketPlaylistError,
                        onRetry = { controller.loadMorePocketPlaylistEpisodes() },
                        fillMaxSize = false
                    )
                }
            } else if (playlist.hasMore) {
                item(key = "pl_load_more") {
                    PocketLoadMoreButton(
                        loading = ui.pocketPlaylistLoading,
                        onClick = { controller.loadMorePocketPlaylistEpisodes() }
                    )
                }
            }
        }
    }
}

@Composable
private fun PocketFolderRow(
    folder: PocketFolder,
    onClick: () -> Unit
) {
    val folderColor = Color(PocketFolderColors.argb(folder.color, dark = true))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(RoonColors.Surface)
            .border(1.dp, RoonColors.Hairline, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(folderColor.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = TrmIcons.Folder,
                contentDescription = null,
                tint = folderColor,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = folder.name,
                color = RoonColors.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = pluralStringResource(
                    R.plurals.tabs_pocket_folder_podcast_count,
                    folder.podcastCount,
                    folder.podcastCount
                ),
                color = RoonColors.TextSecondary,
                fontSize = 12.sp
            )
        }
        Icon(
            imageVector = TrmIcons.ChevronRight,
            contentDescription = null,
            tint = RoonColors.TextMuted,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun PocketFolderDetailView(
    ui: RoonUiState,
    controller: RoonController
) {
    val folder = ui.pocketActiveFolder
    val folderColor = Color(PocketFolderColors.argb(folder?.color ?: 0, dark = true))
    var showRenameDialog by remember(folder?.folderUuid) { mutableStateOf(false) }
    var showMoveDialog by remember(folder?.folderUuid) { mutableStateOf(false) }
    var showDeleteDialog by remember(folder?.folderUuid) { mutableStateOf(false) }

    if (showRenameDialog && folder != null) {
        PocketFolderEditDialog(
            title = stringResource(R.string.tabs_pocket_folder_rename_title),
            confirmLabel = stringResource(R.string.tabs_pocket_folder_save),
            initialName = folder.folderName,
            initialColor = folder.color,
            onDismiss = { showRenameDialog = false },
            onConfirm = { newName, newColor ->
                showRenameDialog = false
                controller.renamePocketFolder(folder.folderUuid, newName, newColor)
            }
        )
    }

    if (showMoveDialog && folder != null) {
        val currentInFolder = remember(folder.podcasts) { folder.podcasts.mapTo(HashSet()) { it.uuid } }
        PocketMovePodcastsToFolderDialog(
            subscriptions = ui.pocketSubscriptions,
            existingPodcastUuids = currentInFolder,
            onDismiss = { showMoveDialog = false },
            onConfirm = { selectedUuids ->
                showMoveDialog = false
                controller.movePocketPodcastsToFolder(selectedUuids, folder.folderUuid)
            }
        )
    }

    if (showDeleteDialog && folder != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            containerColor = RoonColors.SurfaceElevated,
            titleContentColor = RoonColors.TextPrimary,
            textContentColor = RoonColors.TextSecondary,
            title = {
                Text(
                    text = stringResource(R.string.tabs_pocket_folder_delete_title, folder.folderName),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold
                )
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(stringResource(R.string.tabs_pocket_cancel), color = RoonColors.TextSecondary)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        controller.deletePocketFolder(folder.folderUuid)
                    }
                ) {
                    Text(
                        text = stringResource(R.string.tabs_pocket_folder_delete_confirm),
                        color = RoonColors.ErrorRed,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { controller.navigatePocketBack() }
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.tabs_cd_back),
                tint = folderColor,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = TrmIcons.Folder,
                contentDescription = null,
                tint = folderColor,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = folder?.folderName.orEmpty(),
                color = RoonColors.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }

        if (folder != null) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "folder_rename") {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(RoonColors.SurfaceElevated)
                            .border(1.dp, RoonColors.Hairline, RoundedCornerShape(999.dp))
                            .clickable(enabled = !ui.isPocketActionBusy) { showRenameDialog = true }
                            .padding(horizontal = 11.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = TrmIcons.Edit,
                            contentDescription = null,
                            tint = folderColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = stringResource(R.string.tabs_pocket_folder_rename),
                            color = RoonColors.TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
                item(key = "folder_move") {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(RoonColors.SurfaceElevated)
                            .border(1.dp, RoonColors.Hairline, RoundedCornerShape(999.dp))
                            .clickable(enabled = !ui.isPocketActionBusy && ui.pocketSubscriptions.isNotEmpty()) {
                                showMoveDialog = true
                            }
                            .padding(horizontal = 11.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = TrmIcons.DriveFileMove,
                            contentDescription = null,
                            tint = folderColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = stringResource(R.string.tabs_pocket_folder_move_podcasts),
                            color = RoonColors.TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
                item(key = "folder_delete") {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(RoonColors.SurfaceElevated)
                            .border(1.dp, RoonColors.Hairline, RoundedCornerShape(999.dp))
                            .clickable(enabled = !ui.isPocketActionBusy) { showDeleteDialog = true }
                            .padding(horizontal = 11.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = TrmIcons.DeleteOutline,
                            contentDescription = null,
                            tint = RoonColors.ErrorRed,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = stringResource(R.string.tabs_pocket_folder_delete),
                            color = RoonColors.ErrorRed,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        if (ui.pocketFolderLoading && (folder == null || folder.podcasts.isEmpty())) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = folderColor, modifier = Modifier.size(28.dp))
            }
            return
        }
        if (ui.pocketFolderError != null && (folder == null || folder.podcasts.isEmpty())) {
            PocketErrorState(
                message = ui.pocketFolderError,
                onRetry = { controller.retryPocketActiveFolder() }
            )
            return
        }
        if (folder == null || folder.podcasts.isEmpty()) {
            PocketEmptyState(
                messageRes = R.string.tabs_pocket_folder_empty,
                onReload = { controller.retryPocketActiveFolder() }
            )
            return
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(folder.podcasts, key = { "fpod_${it.uuid}" }) { sub ->
                PocketPodcastRow(
                    title = sub.title,
                    author = sub.author,
                    imagePath = sub.imagePath,
                    subscribed = false,
                    onClick = { controller.openPocketSubscription(sub) }
                )
            }
            if (ui.pocketFolderError != null) {
                item(key = "folder_error") {
                    PocketErrorState(
                        message = ui.pocketFolderError,
                        onRetry = { controller.loadMorePocketFolderPodcasts() },
                        fillMaxSize = false
                    )
                }
            } else if (folder.hasMore) {
                item(key = "folder_load_more") {
                    PocketLoadMoreButton(
                        loading = ui.pocketFolderLoading,
                        onClick = { controller.loadMorePocketFolderPodcasts() }
                    )
                }
            }
        }
    }
}

@Composable
private fun PocketFolderEditDialog(
    title: String,
    confirmLabel: String,
    initialName: String,
    initialColor: Int,
    onDismiss: () -> Unit,
    onConfirm: (name: String, color: Int) -> Unit
) {
    var nameDraft by remember(initialName) { mutableStateOf(initialName) }
    var selectedColor by remember(initialColor) { mutableStateOf(((initialColor % 12) + 12) % 12) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = RoonColors.SurfaceElevated,
        titleContentColor = RoonColors.TextPrimary,
        textContentColor = RoonColors.TextPrimary,
        title = {
            Text(
                text = title,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = { nameDraft = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.tabs_pocket_folder_name_hint),
                            color = RoonColors.TextMuted,
                            fontSize = 13.sp
                        )
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = RoonColors.Surface,
                        unfocusedContainerColor = RoonColors.Surface,
                        focusedBorderColor = Color(PocketFolderColors.argb(selectedColor, dark = true)),
                        unfocusedBorderColor = RoonColors.Hairline,
                        focusedTextColor = RoonColors.TextPrimary,
                        unfocusedTextColor = RoonColors.TextPrimary
                    ),
                    shape = RoundedCornerShape(8.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (rowStart in listOf(0, 6)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            for (idx in rowStart until rowStart + 6) {
                                val swatchColor = Color(PocketFolderColors.argb(idx, dark = true))
                                val isSelected = selectedColor == idx
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(swatchColor)
                                        .border(
                                            width = if (isSelected) 2.5.dp else 1.dp,
                                            color = if (isSelected) Color.White else Color.Transparent,
                                            shape = CircleShape
                                        )
                                        .clickable { selectedColor = idx },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isSelected) {
                                        Icon(
                                            imageVector = TrmIcons.Check,
                                            contentDescription = stringResource(R.string.tabs_pocket_cd_folder_color, idx + 1),
                                            tint = Color(0xFF140B0B),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.tabs_pocket_cancel), color = RoonColors.TextSecondary)
            }
        },
        confirmButton = {
            TextButton(
                enabled = nameDraft.trim().isNotEmpty(),
                onClick = { onConfirm(nameDraft.trim(), selectedColor) }
            ) {
                Text(
                    text = confirmLabel,
                    color = if (nameDraft.trim().isNotEmpty()) RoonColors.PocketCoral else RoonColors.TextMuted,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    )
}

@Composable
private fun PocketMovePodcastsToFolderDialog(
    subscriptions: List<PocketSubscription>,
    existingPodcastUuids: Set<String>,
    onDismiss: () -> Unit,
    onConfirm: (List<String>) -> Unit
) {
    var selectedUuids by remember(subscriptions) { mutableStateOf(emptySet<String>()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = RoonColors.SurfaceElevated,
        titleContentColor = RoonColors.TextPrimary,
        textContentColor = RoonColors.TextPrimary,
        title = {
            Text(
                text = stringResource(R.string.tabs_pocket_folder_move_podcasts),
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(subscriptions, key = { "move_${it.uuid}" }) { sub ->
                    val checked = sub.uuid in selectedUuids
                    val alreadyIn = sub.uuid in existingPodcastUuids
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (checked) RoonColors.Surface else Color.Transparent)
                            .clickable {
                                selectedUuids = if (checked) {
                                    selectedUuids - sub.uuid
                                } else {
                                    selectedUuids + sub.uuid
                                }
                            }
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LyrionArtwork(
                            imagePath = sub.imagePath,
                            fallbackText = sub.title,
                            modifier = Modifier.size(36.dp),
                            cornerRadiusDp = 5
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = sub.title,
                                color = RoonColors.TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (alreadyIn) {
                                Text(
                                    text = stringResource(R.string.tabs_pocket_folder_in_folder),
                                    color = RoonColors.TextMuted,
                                    fontSize = 11.sp
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Icon(
                            imageVector = if (checked) TrmIcons.CheckCircle else TrmIcons.CheckCircleOutline,
                            contentDescription = null,
                            tint = if (checked) RoonColors.PocketCoral else RoonColors.TextMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.tabs_pocket_cancel), color = RoonColors.TextSecondary)
            }
        },
        confirmButton = {
            TextButton(
                enabled = selectedUuids.isNotEmpty(),
                onClick = { onConfirm(selectedUuids.toList()) }
            ) {
                Text(
                    text = stringResource(R.string.tabs_pocket_folder_move_confirm),
                    color = if (selectedUuids.isNotEmpty()) RoonColors.PocketCoral else RoonColors.TextMuted,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    )
}

@Composable
private fun PocketPickFolderDialog(
    folders: List<PocketFolder>,
    onDismiss: () -> Unit,
    onSelect: (folderUuid: String?) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = RoonColors.SurfaceElevated,
        titleContentColor = RoonColors.TextPrimary,
        textContentColor = RoonColors.TextPrimary,
        title = {
            Text(
                text = stringResource(R.string.tabs_pocket_folder_choose_title),
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(300.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                item(key = "no_folder") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(RoonColors.Surface)
                            .clickable { onSelect(null) }
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = TrmIcons.Folder,
                            contentDescription = null,
                            tint = RoonColors.TextMuted,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.tabs_pocket_no_folder),
                            color = RoonColors.TextPrimary,
                            fontSize = 14.sp
                        )
                    }
                }
                items(folders, key = { "pick_${it.uuid}" }) { folder ->
                    val folderColor = Color(PocketFolderColors.argb(folder.color, dark = true))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(RoonColors.Surface)
                            .clickable { onSelect(folder.uuid) }
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = TrmIcons.Folder,
                            contentDescription = null,
                            tint = folderColor,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = folder.name,
                            color = RoonColors.TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.tabs_pocket_cancel), color = RoonColors.TextSecondary)
            }
        }
    )
}

private fun formatShortPublishedDate(raw: String): String {
    val clean = raw.trim()
    if (clean.length >= 10 && clean[4] == '-' && clean[7] == '-') {
        return clean.substring(0, 10)
    }
    return clean.take(16)
}

private fun formatShowNotesPlain(raw: String): String {
    if (raw.isBlank()) return ""
    return raw
        .replace(Regex("(?i)<br\\s*/?>"), "\n")
        .replace(Regex("(?i)</p>"), "\n\n")
        .replace(Regex("(?i)</li>"), "\n")
        .replace(Regex("(?i)<li[^>]*>"), "• ")
        .replace(Regex("<[^>]*>"), "")
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&nbsp;", " ")
        .replace(Regex("\n{3,}"), "\n\n")
        .trim()
}

@Composable
private fun PocketEpisodeRow(
    ep: PocketEpisode,
    showPodcastTitle: Boolean = true,
    canManage: Boolean = false,
    onPlay: () -> Unit,
    onOpenDetail: (() -> Unit)? = null,
    upNextIndex: Int = -1,
    upNextTotal: Int = 0,
    onUpNextMoveUp: (() -> Unit)? = null,
    onUpNextMoveDown: (() -> Unit)? = null,
    onUpNextMoveTop: (() -> Unit)? = null,
    onUpNextRemove: (() -> Unit)? = null
) {
    var upNextMenuOpen by remember(ep.uuid, upNextIndex) { mutableStateOf(false) }
    val rem = LyrionFormatters.formatRemaining(ep.posSec, ep.durationSec)
    val durationFallback = if (rem.isBlank() && ep.durationSec >= 60) {
        stringResource(R.string.tabs_duration_min, ep.durationSec / 60)
    } else {
        ""
    }
    val timeMeta = rem.ifBlank { durationFallback }
    val pubShort = remember(ep.published) { formatShortPublishedDate(ep.published) }
    val metaLine = listOfNotNull(
        ep.podcastTitle.takeIf { showPodcastTitle && it.isNotBlank() },
        pubShort.takeIf { it.isNotBlank() },
        timeMeta.takeIf { it.isNotBlank() }
    ).joinToString(" · ")
    val progress = if (ep.durationSec > 0 && ep.posSec > 0) (ep.posSec.toFloat() / ep.durationSec).coerceIn(0f, 1f) else 0f
    val rowClick = if (canManage && onOpenDetail != null) onOpenDetail else onPlay
    val showUpNextMenu = canManage && upNextIndex >= 0 && upNextTotal > 0

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(RoonColors.Surface)
            .border(1.dp, RoonColors.Hairline, RoundedCornerShape(8.dp))
            .clickable(onClick = rowClick)
            .padding(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LyrionArtwork(
                imagePath = ep.imagePath,
                fallbackText = "POD",
                modifier = Modifier.size(48.dp),
                cornerRadiusDp = 6
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                if (metaLine.isNotBlank() || ep.starred || ep.status == 3 || ep.archived) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (ep.starred) {
                            Icon(
                                imageVector = TrmIcons.Star,
                                contentDescription = stringResource(R.string.tabs_pocket_cd_starred),
                                tint = RoonColors.WarningAmber,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                        if (metaLine.isNotBlank()) {
                            Text(
                                text = metaLine,
                                color = RoonColors.PocketCoral,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                        }
                        if (ep.status == 3) {
                            Text(
                                text = stringResource(R.string.tabs_pocket_badge_played),
                                color = RoonColors.TextMuted,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(RoonColors.SurfaceElevated)
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                        if (ep.archived) {
                            Text(
                                text = stringResource(R.string.tabs_pocket_badge_archived),
                                color = RoonColors.TextMuted,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(RoonColors.SurfaceElevated)
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                Text(
                    text = ep.title,
                    color = if (ep.status == 3 || ep.archived) RoonColors.TextSecondary else RoonColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (showUpNextMenu) {
                Box {
                    IconButton(
                        onClick = { upNextMenuOpen = true },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = stringResource(R.string.tabs_pocket_cd_queue_actions),
                            tint = RoonColors.TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = upNextMenuOpen,
                        onDismissRequest = { upNextMenuOpen = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.tabs_pocket_move_top)) },
                            leadingIcon = { Icon(TrmIcons.VerticalAlignTop, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            enabled = upNextIndex > 0,
                            onClick = {
                                upNextMenuOpen = false
                                onUpNextMoveTop?.invoke()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.tabs_pocket_move_up)) },
                            leadingIcon = { Icon(TrmIcons.ArrowUpward, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            enabled = upNextIndex > 0,
                            onClick = {
                                upNextMenuOpen = false
                                onUpNextMoveUp?.invoke()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.tabs_pocket_move_down)) },
                            leadingIcon = { Icon(TrmIcons.ArrowDownward, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            enabled = upNextIndex < upNextTotal - 1,
                            onClick = {
                                upNextMenuOpen = false
                                onUpNextMoveDown?.invoke()
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(R.string.tabs_pocket_remove_queue),
                                    color = RoonColors.PocketCoral
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    TrmIcons.DeleteOutline,
                                    contentDescription = null,
                                    tint = RoonColors.PocketCoral,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            onClick = {
                                upNextMenuOpen = false
                                onUpNextRemove?.invoke()
                            }
                        )
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(RoonColors.PocketCoral)
                    .clickable(onClick = onPlay),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = stringResource(R.string.tabs_cd_play), tint = Color(0xFF140B0B), modifier = Modifier.size(18.dp))
            }
        }
        if (progress > 0f) {
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(99.dp)),
                color = RoonColors.PocketCoral,
                trackColor = RoonColors.Hairline
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PocketEpisodeDetailSheet(
    ep: PocketEpisode,
    ui: RoonUiState,
    controller: RoonController
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val details = ui.pocketEpisodeDetails?.takeIf { it.uuid == ep.uuid }
    val resolvedTitle = details?.title?.ifBlank { ep.title } ?: ep.title
    val resolvedPodcastTitle = details?.podcastTitle?.ifBlank { ep.podcastTitle } ?: ep.podcastTitle
    val resolvedPodcastUuid = details?.podcastUuid?.ifBlank { ep.podcastUuid } ?: ep.podcastUuid
    val resolvedPublished = details?.published?.ifBlank { ep.published } ?: ep.published
    val resolvedImagePath = details?.imagePath?.ifBlank { null } ?: ep.imagePath
    val resolvedDurationSec = details?.durationSec ?: ep.durationSec
    val resolvedPosSec = details?.posSec ?: ep.posSec
    val resolvedStatus = details?.status ?: ep.status
    val resolvedStarred = details?.starred ?: ep.starred
    val resolvedArchived = details?.archived ?: ep.archived
    val isPlayed = resolvedStatus == 3
    val pubShort = remember(resolvedPublished) { formatShortPublishedDate(resolvedPublished) }
    val rem = LyrionFormatters.formatRemaining(resolvedPosSec, resolvedDurationSec)
    val durationFallback = if (rem.isBlank() && resolvedDurationSec >= 60) {
        stringResource(R.string.tabs_duration_min, resolvedDurationSec / 60)
    } else {
        ""
    }
    val metaLine = listOfNotNull(
        pubShort.takeIf { it.isNotBlank() },
        rem.ifBlank { durationFallback }.takeIf { it.isNotBlank() }
    ).joinToString(" · ")
    val showNotesPlain = remember(details?.showNotes) {
        formatShowNotesPlain(details?.showNotes.orEmpty())
    }

    ModalBottomSheet(
        onDismissRequest = { controller.closePocketEpisodeDetail() },
        sheetState = sheetState,
        containerColor = RoonColors.Surface,
        contentColor = RoonColors.TextPrimary
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "ep_header") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.Top) {
                        LyrionArtwork(
                            imagePath = resolvedImagePath,
                            fallbackText = "POD",
                            modifier = Modifier.size(72.dp),
                            cornerRadiusDp = 10
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = resolvedTitle,
                                color = RoonColors.TextPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (resolvedPodcastTitle.isNotBlank()) {
                                val canOpenPod = resolvedPodcastUuid.isNotBlank()
                                Text(
                                    text = resolvedPodcastTitle,
                                    color = RoonColors.PocketCoral,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = if (canOpenPod) {
                                        Modifier.clickable {
                                            controller.closePocketEpisodeDetail()
                                            controller.openPocketPodcast(
                                                uuid = resolvedPodcastUuid,
                                                title = resolvedPodcastTitle,
                                                imagePath = resolvedImagePath.orEmpty()
                                            )
                                        }
                                    } else {
                                        Modifier
                                    }
                                )
                            }
                            if (metaLine.isNotBlank()) {
                                Text(
                                    text = metaLine,
                                    color = RoonColors.TextSecondary,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }

                    Button(
                        onClick = {
                            controller.closePocketEpisodeDetail()
                            controller.playPocketEpisode(ep)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = RoonColors.PocketCoral,
                            contentColor = Color(0xFF140B0B)
                        ),
                        contentPadding = PaddingValues(vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.tabs_pocket_play),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            item(key = "ep_actions") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(RoonColors.SurfaceElevated)
                        .border(1.dp, RoonColors.Hairline, RoundedCornerShape(10.dp))
                        .padding(vertical = 8.dp, horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    PocketEpisodeActionTile(
                        icon = TrmIcons.QueuePlayNext,
                        label = stringResource(R.string.tabs_pocket_play_next),
                        active = false,
                        enabled = !ui.isPocketActionBusy,
                        modifier = Modifier.weight(1f),
                        onClick = { controller.mutatePocketUpNext(PocketUpNextOp.PLAY_NEXT, ep = ep) }
                    )
                    PocketEpisodeActionTile(
                        icon = TrmIcons.PlaylistAdd,
                        label = stringResource(R.string.tabs_pocket_play_last),
                        active = false,
                        enabled = !ui.isPocketActionBusy,
                        modifier = Modifier.weight(1f),
                        onClick = { controller.mutatePocketUpNext(PocketUpNextOp.PLAY_LAST, ep = ep) }
                    )
                    PocketEpisodeActionTile(
                        icon = if (isPlayed) TrmIcons.CheckCircle else TrmIcons.CheckCircleOutline,
                        label = stringResource(
                            if (isPlayed) R.string.tabs_pocket_mark_unplayed else R.string.tabs_pocket_mark_played
                        ),
                        active = isPlayed,
                        enabled = !ui.isPocketActionBusy,
                        modifier = Modifier.weight(1f),
                        onClick = { controller.setPocketEpisodeState(ep, played = !isPlayed) }
                    )
                    PocketEpisodeActionTile(
                        icon = if (resolvedStarred) TrmIcons.Star else TrmIcons.StarOutline,
                        label = stringResource(
                            if (resolvedStarred) R.string.tabs_pocket_unstar else R.string.tabs_pocket_star
                        ),
                        active = resolvedStarred,
                        activeTint = RoonColors.WarningAmber,
                        enabled = !ui.isPocketActionBusy,
                        modifier = Modifier.weight(1f),
                        onClick = { controller.setPocketEpisodeState(ep, starred = !resolvedStarred) }
                    )
                    PocketEpisodeActionTile(
                        icon = if (resolvedArchived) TrmIcons.Unarchive else TrmIcons.Archive,
                        label = stringResource(
                            if (resolvedArchived) R.string.tabs_pocket_unarchive else R.string.tabs_pocket_archive
                        ),
                        active = resolvedArchived,
                        enabled = !ui.isPocketActionBusy,
                        modifier = Modifier.weight(1f),
                        onClick = { controller.setPocketEpisodeState(ep, archived = !resolvedArchived) }
                    )
                }
            }

            if (ui.isPocketEpisodeDetailLoading) {
                item(key = "ep_loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = RoonColors.PocketCoral, modifier = Modifier.size(26.dp))
                    }
                }
            } else if (ui.pocketEpisodeDetailError != null) {
                item(key = "ep_error") {
                    PocketErrorState(
                        message = ui.pocketEpisodeDetailError,
                        onRetry = { controller.retryPocketEpisodeDetail() },
                        fillMaxSize = false
                    )
                }
            } else {
                val chapters = details?.chapters.orEmpty()
                if (chapters.isNotEmpty()) {
                    item(key = "ep_chapters_header") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            HorizontalDivider(color = RoonColors.Hairline)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = TrmIcons.MenuBook,
                                    contentDescription = null,
                                    tint = RoonColors.PocketCoral,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "${stringResource(R.string.tabs_pocket_chapters)} (${chapters.size})",
                                    color = RoonColors.TextPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                    itemsIndexed(chapters, key = { idx, ch -> "ch_${idx}_${ch.startSec}" }) { _, ch ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(RoonColors.Background)
                                .border(1.dp, RoonColors.Hairline, RoundedCornerShape(8.dp))
                                .clickable {
                                    controller.closePocketEpisodeDetail()
                                    controller.playPocketEpisodeAt(ep, ch.startSec)
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = ch.title,
                                color = RoonColors.TextPrimary,
                                fontSize = 13.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = LyrionFormatters.formatHms(ch.startSec),
                                color = RoonColors.PocketCoral,
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }

                item(key = "ep_show_notes") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        HorizontalDivider(color = RoonColors.Hairline)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = TrmIcons.Notes,
                                contentDescription = null,
                                tint = RoonColors.PocketCoral,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(R.string.tabs_pocket_show_notes),
                                color = RoonColors.TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (showNotesPlain.isNotBlank()) {
                            Text(
                                text = showNotesPlain,
                                color = RoonColors.TextSecondary,
                                fontSize = 13.sp,
                                lineHeight = 19.sp
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.tabs_pocket_no_show_notes),
                                color = RoonColors.TextMuted,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PocketEpisodeActionTile(
    icon: ImageVector,
    label: String,
    active: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    activeTint: Color = RoonColors.PocketCoral,
    onClick: () -> Unit
) {
    val tint = when {
        !enabled -> RoonColors.TextMuted
        active -> activeTint
        else -> RoonColors.TextPrimary
    }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            color = if (active) activeTint else RoonColors.TextSecondary,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

// ==================== FELLES SØKEFELT ====================

@Composable
private fun ServiceSearchBar(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    accentColor: Color,
    onSearch: () -> Unit,
    onClear: () -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        placeholder = { Text(placeholder, fontSize = 13.sp, color = RoonColors.TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        singleLine = true,
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = RoonColors.TextSecondary) },
        trailingIcon = {
            if (value.isNotEmpty()) {
                IconButton(onClick = onClear) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.tabs_cd_clear), tint = RoonColors.TextSecondary, modifier = Modifier.size(18.dp))
                }
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch() }),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = RoonColors.Surface,
            unfocusedContainerColor = RoonColors.Surface,
            focusedBorderColor = accentColor,
            unfocusedBorderColor = RoonColors.Hairline,
            focusedTextColor = RoonColors.TextPrimary,
            unfocusedTextColor = RoonColors.TextPrimary
        ),
        shape = RoundedCornerShape(8.dp)
    )
}

/** Felles meny: Spill, Spill neste, Legg i kø. */
@Composable
private fun QueueMenu(expanded: Boolean, onDismiss: () -> Unit, onPick: (QueueMode) -> Unit) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        for (mode in QueueMode.values()) {
            DropdownMenuItem(
                text = { Text(stringResource(mode.labelRes)) },
                onClick = {
                    onDismiss()
                    onPick(mode)
                }
            )
        }
    }
}
