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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.random.Random
import kotlinx.coroutines.launch
import no.trm.mobil.R
import no.trm.mobil.lyrion.AlbumSummary
import no.trm.mobil.lyrion.AlbumTrack
import no.trm.mobil.lyrion.ArtistDetail
import no.trm.mobil.lyrion.BrowserItem
import no.trm.mobil.lyrion.LibrarySourceScope
import no.trm.mobil.lyrion.LyrionFormatters
import no.trm.mobil.lyrion.PreferredStreamingService
import no.trm.mobil.lyrion.QueueMode
import no.trm.mobil.lyrion.RoonListenLaterItem

/**
 * Crisp 24dp Material bookmark vector icon used for the Roon Listen Later mini-tile.
 */
private val ListenLaterBookmarkIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "ListenLaterBookmark",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).addPath(
        pathData = addPathNodes("M17,3H7c-1.1,0 -1.99,0.9 -1.99,2L5,21l7,-3 7,3V5c0,-1.1 -0.9,-2 -2,-2z"),
        pathFillType = PathFillType.NonZero,
        fill = SolidColor(Color.Black)
    ).build()
}

private fun isYouTubeMusicCmd(cmd: String): Boolean =
    cmd.contains("youtube", ignoreCase = true) || cmd.contains("ytmusic", ignoreCase = true)

private fun isRadioParadiseApp(cmd: String, name: String = ""): Boolean {
    val low = "$cmd $name".lowercase()
    return low.contains("radioparadise") || low.contains("radio paradise") || low.contains("paradise")
}

private fun musicAppAccentColor(cmd: String, name: String = ""): Color {
    val low = "$cmd $name".lowercase()
    return when {
        cmd == RoonController.LISTEN_LATER_APP_CMD || low.contains("listen_later") -> RoonColors.SignalViolet
        low.contains("tidal") -> RoonColors.TidalCyan
        low.contains("spotty") || low.contains("spotify") -> RoonColors.SpotifyGreen
        isYouTubeMusicCmd(cmd) || low.contains("youtube") || low.contains("ytmusic") -> RoonColors.YouTubeRed
        isRadioParadiseApp(cmd, name) || low.contains("radio") || low.contains("tunein") -> RoonColors.TunnelCyan
        low.contains("podcast") -> RoonColors.PocketCoral
        else -> RoonColors.RoonGold
    }
}

private fun musicAppIcon(cmd: String, name: String = ""): ImageVector {
    val low = "$cmd $name".lowercase()
    return when {
        cmd == RoonController.LISTEN_LATER_APP_CMD || low.contains("listen_later") -> ListenLaterBookmarkIcon
        low.contains("tidal") -> TrmIcons.TidalMark
        isYouTubeMusicCmd(cmd) || low.contains("youtube") || low.contains("ytmusic") -> TrmIcons.YouTubeMusicMark
        low.contains("spotty") || low.contains("spotify") -> TrmIcons.SpotifyMark
        isRadioParadiseApp(cmd, name) -> TrmIcons.RadioWavesMark
        low.contains("radio") || low.contains("tunein") -> TrmIcons.Radio
        low.contains("favorite") || low.contains("favoritt") -> TrmIcons.Favorite
        low.contains("playlist") || low.contains("spillelist") -> TrmIcons.QueueMusic
        low.contains("podcast") -> TrmIcons.Podcasts
        else -> TrmIcons.Public
    }
}

private data class LibraryMiniTileSpec(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val accentColor: Color,
    val selected: Boolean,
    val onClick: () -> Unit
)

private fun libraryMiniTileColumns(deviceLayout: TrmDeviceLayout): Int = when (deviceLayout) {
    TrmDeviceLayout.PHONE_PORTRAIT -> 3
    TrmDeviceLayout.PHONE_LANDSCAPE,
    TrmDeviceLayout.TABLET_PORTRAIT,
    // The player panel takes part of the width here; with five, "YouTube Music" was cut.
    TrmDeviceLayout.TABLET_LANDSCAPE -> 4
}

private fun preferredServiceAccentColor(service: PreferredStreamingService): Color = when (service) {
    PreferredStreamingService.TIDAL -> RoonColors.TidalCyan
    PreferredStreamingService.SPOTIFY -> RoonColors.SpotifyGreen
    PreferredStreamingService.YOUTUBE_MUSIC -> RoonColors.YouTubeRed
}

private fun sourceBadgeColors(badge: String, isOnlineStream: Boolean): Pair<Color, Color> {
    val low = badge.lowercase()
    return when {
        low.contains("youtube") || low.contains("yt") -> RoonColors.YouTubeRed.copy(alpha = 0.92f) to Color.White
        low.contains("spotify") || low.contains("spotty") -> RoonColors.SpotifyGreen.copy(alpha = 0.92f) to Color(0xFF0E1014)
        isOnlineStream -> RoonColors.TidalCyan.copy(alpha = 0.92f) to Color(0xFF0E1014)
        else -> Color(0xD8111317) to RoonColors.LosslessGreen
    }
}

/**
 * Music tab supporting Local Library (Albums & Artists), Streaming Services (TIDAL, Spotify,
 * YouTube Music), Playlists, Favorites, and Roon Listen Later.
 *
 * Uses a non-scrolling wrapped Mini-Tile Grid + inline Search header so zero horizontal
 * scroll containers compete with root HorizontalPager tab swipes.
 */
@Composable
fun RoonMusicTab(
    ui: RoonUiState,
    controller: RoonController,
    deviceLayout: TrmDeviceLayout = TrmDeviceLayout.PHONE_PORTRAIT
) {
    val activeCmd = ui.activeMusicAppCmd
    val activeAppEntry = ui.musicApps.firstOrNull { it.cmd == activeCmd }
    val isTidal = activeCmd.contains("tidal", ignoreCase = true)
    val isSpotify = activeCmd.contains("spotty", ignoreCase = true) || activeCmd.contains("spotify", ignoreCase = true)
    val isYouTubeMusic = isYouTubeMusicCmd(activeCmd)
    val isLibrary = activeCmd == RoonController.LIBRARY_APP_CMD
    val isListenLater = activeCmd == RoonController.LISTEN_LATER_APP_CMD
    val accent = if (isLibrary) {
        RoonColors.RoonGold
    } else {
        musicAppAccentColor(activeCmd, activeAppEntry?.name.orEmpty())
    }
    var searchDraft by remember(activeCmd, ui.musicSearchQuery) { mutableStateOf(ui.musicSearchQuery) }

    val albumsLabel = stringResource(R.string.b9_lists_music_pill_albums)
    val artistsLabel = stringResource(R.string.b9_lists_music_pill_artists)
    val miniTiles = remember(ui.musicApps, activeCmd, ui.libraryViewMode, albumsLabel, artistsLabel) {
        buildList {
            add(
                LibraryMiniTileSpec(
                    id = "library_albums",
                    label = albumsLabel,
                    icon = TrmIcons.Album,
                    accentColor = RoonColors.RoonGold,
                    selected = isLibrary && ui.libraryViewMode == LibraryViewMode.ALBUMS,
                    onClick = {
                        if (!isLibrary) controller.selectMusicApp(RoonController.LIBRARY_APP_CMD)
                        controller.setLibraryViewMode(LibraryViewMode.ALBUMS)
                    }
                )
            )
            add(
                LibraryMiniTileSpec(
                    id = "library_artists",
                    label = artistsLabel,
                    icon = TrmIcons.Person,
                    accentColor = RoonColors.RoonGold,
                    selected = isLibrary && ui.libraryViewMode == LibraryViewMode.ARTISTS,
                    onClick = {
                        if (!isLibrary) controller.selectMusicApp(RoonController.LIBRARY_APP_CMD)
                        controller.setLibraryViewMode(LibraryViewMode.ARTISTS)
                    }
                )
            )
            for (appEntry in ui.musicApps) {
                if (appEntry.cmd == RoonController.LIBRARY_APP_CMD) continue
                add(
                    LibraryMiniTileSpec(
                        id = "app_${appEntry.cmd}",
                        label = appEntry.name,
                        icon = musicAppIcon(appEntry.cmd, appEntry.name),
                        accentColor = musicAppAccentColor(appEntry.cmd, appEntry.name),
                        selected = appEntry.cmd == activeCmd,
                        onClick = { controller.selectMusicApp(appEntry.cmd) }
                    )
                )
            }
        }
    }

    val activeAppName = activeAppEntry?.name
        ?: stringResource(R.string.tabs_music_default_name)
    val libraryScopeHint = stringResource(ui.libraryScope.searchHintRes)
    val searchPlaceholder = when {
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
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LibraryMiniTileSearchHeader(
            tiles = miniTiles,
            columns = libraryMiniTileColumns(deviceLayout),
            compactVerticalPadding = deviceLayout == TrmDeviceLayout.PHONE_LANDSCAPE,
            searchQuery = searchDraft,
            committedSearchQuery = ui.musicSearchQuery,
            isInstantFilter = isListenLater,
            onSearchQueryChange = { next ->
                searchDraft = next
                if (isListenLater) {
                    controller.searchMusic(next)
                }
            },
            searchPlaceholder = searchPlaceholder,
            onSearchSubmit = { controller.searchMusic(searchDraft) },
            onSearchClear = {
                searchDraft = ""
                controller.searchMusic("")
            },
            accentColor = accent
        )

        if (isLibrary) {
            val album = ui.selectedAlbum
            val artist = ui.selectedArtist
            if (deviceLayout.useMasterDetailLists) {
                Row(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .weight(0.44f)
                            .fillMaxHeight()
                    ) {
                        LibraryMainView(
                            ui = ui,
                            controller = controller,
                            columns = 2
                        )
                    }
                    VerticalDivider(color = RoonColors.Hairline, thickness = 0.5.dp)
                    Box(
                        modifier = Modifier
                            .weight(0.56f)
                            .fillMaxHeight()
                    ) {
                        when {
                            album != null -> LibraryAlbumDetailView(
                                album = album,
                                ui = ui,
                                controller = controller,
                                showBackRow = false
                            )
                            artist != null -> LibraryArtistDetailView(
                                artist = artist,
                                ui = ui,
                                controller = controller,
                                showBackRow = false
                            )
                            else -> Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = stringResource(R.string.b9_lists_music_select_item_hint),
                                    color = RoonColors.TextMuted,
                                    fontSize = 13.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            } else {
                if (album != null) {
                    LibraryAlbumDetailView(album = album, ui = ui, controller = controller)
                } else if (artist != null) {
                    LibraryArtistDetailView(artist = artist, ui = ui, controller = controller)
                } else {
                    LibraryMainView(
                        ui = ui,
                        controller = controller,
                        columns = if (deviceLayout == TrmDeviceLayout.PHONE_PORTRAIT) 2 else 3
                    )
                }
            }
            return
        }

        if (isListenLater) {
            ListenLaterView(
                ui = ui,
                controller = controller,
                columns = if (deviceLayout == TrmDeviceLayout.PHONE_PORTRAIT) 2 else 3
            )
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
                    modifier = Modifier.size(17.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = (listOf(activeAppName) + ui.musicBreadcrumbs.map { it.title }).joinToString(" / "),
                    color = RoonColors.TextSecondary,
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
                            .background(RoonColors.RoonGold)
                            .clickable { controller.playCurrentMusicFolder() }
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = if (isSpotify) stringResource(R.string.tabs_play_list) else stringResource(R.string.tabs_play_all),
                            color = Color(0xFF111215),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            HorizontalDivider(color = RoonColors.Hairline.copy(alpha = 0.5f), thickness = 0.5.dp)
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
            val gridColumns = if (deviceLayout == TrmDeviceLayout.PHONE_PORTRAIT) 2 else 3

            if (isRoot && (isTidal || isSpotify || isYouTubeMusic)) {
                MusicRootShortcutGrid(
                    items = ui.musicItems,
                    isSpotify = isSpotify,
                    isYouTubeMusic = isYouTubeMusic,
                    accent = accent,
                    controller = controller
                )
            } else if (useArtworkGrid) {
                MusicArtworkGrid(
                    items = ui.musicItems,
                    accent = accent,
                    columns = gridColumns,
                    controller = controller
                )
            } else {
                MusicTrackAndFolderList(
                    items = ui.musicItems,
                    ui = ui,
                    accent = accent,
                    controller = controller
                )
            }
        }
    }
}

/**
 * Non-scrolling wrapped Mini-Tile Grid + inline Search bar for the Library tab header.
 * Eliminates horizontal scroll interception so HorizontalPager tab side-swipe works cleanly.
 */
@Composable
private fun LibraryMiniTileSearchHeader(
    tiles: List<LibraryMiniTileSpec>,
    columns: Int,
    compactVerticalPadding: Boolean,
    searchQuery: String,
    committedSearchQuery: String,
    isInstantFilter: Boolean,
    onSearchQueryChange: (String) -> Unit,
    searchPlaceholder: String,
    onSearchSubmit: () -> Unit,
    onSearchClear: () -> Unit,
    accentColor: Color
) {
    val focusManager = LocalFocusManager.current
    var searchFocused by remember { mutableStateOf(false) }
    val safeColumns = columns.coerceAtLeast(1)
    val tileRows = remember(tiles, safeColumns) { tiles.chunked(safeColumns) }
    val resolvedAccent = if (accentColor == RoonColors.Accent) RoonColors.RoonGold else accentColor
    val verticalPad = if (compactVerticalPadding) 6.dp else 10.dp
    val searchFieldHeight = if (compactVerticalPadding) 36.dp else 38.dp
    val searchShape = RoundedCornerShape(10.dp)
    val highlightSearchBorder = searchFocused || searchQuery.isNotEmpty()
    val hasPendingSubmit = !isInstantFilter &&
        searchQuery.isNotEmpty() &&
        searchQuery.trim() != committedSearchQuery.trim()

    Column(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = verticalPad),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            for (rowTiles in tileRows) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (tile in rowTiles) {
                        LibraryMiniTile(
                            tile = tile,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    repeat(safeColumns - rowTiles.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(searchFieldHeight)
                    .clip(searchShape)
                    .background(RoonColors.Surface)
                    .border(
                        width = if (highlightSearchBorder) 1.dp else 0.8.dp,
                        color = if (highlightSearchBorder) resolvedAccent.copy(alpha = 0.62f) else RoonColors.Hairline,
                        shape = searchShape
                    )
                    .padding(start = 11.dp, end = if (searchQuery.isNotEmpty()) 4.dp else 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = stringResource(R.string.b9_lists_cd_search),
                    tint = if (highlightSearchBorder) resolvedAccent else RoonColors.TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = searchPlaceholder,
                            color = RoonColors.TextMuted,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        singleLine = true,
                        textStyle = TextStyle(
                            color = RoonColors.TextPrimary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Normal
                        ),
                        cursorBrush = SolidColor(resolvedAccent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                onSearchSubmit()
                                focusManager.clearFocus()
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { searchFocused = it.isFocused }
                    )
                }
                if (hasPendingSubmit) {
                    Spacer(Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(resolvedAccent.copy(alpha = 0.16f))
                            .clickable {
                                onSearchSubmit()
                                focusManager.clearFocus()
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.b9_lists_music_search_submit),
                            color = resolvedAccent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
                if (searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = {
                            onSearchClear()
                            focusManager.clearFocus()
                        },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.tabs_cd_clear),
                            tint = RoonColors.TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
        HorizontalDivider(
            color = RoonColors.Hairline.copy(alpha = 0.6f),
            thickness = 0.5.dp
        )
    }
}

/**
 * Crisp 42dp dark frosted mini-tile for switching between Library views (Albums, Artists)
 * and installed Lyrion streaming/radio sources without horizontal scrolling.
 */
@Composable
private fun LibraryMiniTile(
    tile: LibraryMiniTileSpec,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(10.dp)
    val bgColor = if (tile.selected) tile.accentColor.copy(alpha = 0.14f) else RoonColors.Surface
    val borderWidth = if (tile.selected) 1.2.dp else 0.8.dp
    val borderColor = if (tile.selected) tile.accentColor else RoonColors.Hairline
    val iconTint = if (tile.selected) tile.accentColor else tile.accentColor.copy(alpha = 0.82f)
    val textColor = if (tile.selected) RoonColors.TextPrimary else RoonColors.TextSecondary
    val textWeight = if (tile.selected) FontWeight.Bold else FontWeight.Medium

    Row(
        modifier = modifier
            .height(42.dp)
            .clip(shape)
            .background(bgColor)
            .border(width = borderWidth, color = borderColor, shape = shape)
            .selectable(
                selected = tile.selected,
                role = Role.Tab,
                onClick = tile.onClick
            )
            .padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = tile.icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(15.5.dp)
        )
        Text(
            text = tile.label,
            color = textColor,
            fontSize = 12.sp,
            fontWeight = textWeight,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MusicRootShortcutGrid(
    items: List<BrowserItem>,
    isSpotify: Boolean,
    isYouTubeMusic: Boolean,
    accent: Color,
    controller: RoonController
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (isYouTubeMusic) {
            item(key = "ytmusic_badge_header") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(bottom = 2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(RoonColors.YouTubeRed)
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.b9_lists_music_badge_ytmusic),
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "YouTube Music",
                        color = RoonColors.TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
        items(items.chunked(2)) { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                for (item in pair) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(60.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSpotify) RoonColors.SurfaceElevated else RoonColors.Surface)
                            .border(
                                0.5.dp,
                                if (isYouTubeMusic) RoonColors.YouTubeRed.copy(alpha = 0.35f) else RoonColors.Hairline,
                                RoundedCornerShape(10.dp)
                            )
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
                                modifier = Modifier.size(60.dp),
                                cornerRadiusDp = 8
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(60.dp)
                                    .background(RoonColors.SurfaceElevated),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (item.hasItems) TrmIcons.Folder else TrmIcons.GraphicEq,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = item.name,
                            color = RoonColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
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
    columns: Int,
    controller: RoonController
) {
    var contextItem by remember { mutableStateOf<BrowserItem?>(null) }

    contextItem?.let { item ->
        RoonMediaContextSheet(
            title = item.name,
            subtitle = item.subtitle,
            imagePath = item.imagePath,
            accentColor = accent,
            onDismiss = { contextItem = null },
            onPlayNow = { controller.playMusicItem(item) },
            onPlayNext = if (item.isAudio && item.id.isNotBlank()) {
                { controller.queueMusicItem(item, QueueMode.NEXT) }
            } else null,
            onAddToQueue = if (item.isAudio && item.id.isNotBlank()) {
                { controller.queueMusicItem(item, QueueMode.END) }
            } else null,
            onGoToArtist = if (item.subtitle.isNotBlank()) {
                { controller.openArtistInPreferredStreamingService(item.subtitle) }
            } else null,
            onMusicInfo = {
                controller.openMusicInformation(
                    artist = item.subtitle,
                    album = if (item.hasItems) item.name else "",
                    track = if (!item.hasItems) item.name else ""
                )
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        items(items.chunked(columns)) { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                for (item in rowItems) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .combinedClickable(
                                onClick = {
                                    if (item.hasItems) controller.openMusicFolder(item)
                                    else controller.playMusicItem(item)
                                },
                                onLongClick = { contextItem = item }
                            )
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                        ) {
                            LyrionArtwork(
                                imagePath = item.imagePath,
                                fallbackText = item.name,
                                modifier = Modifier.fillMaxSize(),
                                cornerRadiusDp = 10
                            )
                            if (item.isAudio || !item.hasItems) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(8.dp)
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xD815171C))
                                        .border(0.5.dp, RoonColors.Hairline, CircleShape)
                                        .clickable { controller.playMusicItem(item) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PlayArrow,
                                        contentDescription = stringResource(R.string.tabs_cd_play),
                                        tint = RoonColors.RoonGold,
                                        modifier = Modifier.size(18.dp)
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
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                repeat(columns - rowItems.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun MusicTrackAndFolderList(
    items: List<BrowserItem>,
    ui: RoonUiState,
    accent: Color,
    controller: RoonController
) {
    var contextItem by remember { mutableStateOf<BrowserItem?>(null) }

    contextItem?.let { item ->
        val queueable = item.isAudio && item.id.isNotBlank()
        val isActiveNowPlaying = !item.hasItems &&
            ui.nowPlaying.trackUrl.isNotBlank() &&
            item.name.equals(ui.nowPlaying.title, ignoreCase = true)
        RoonMediaContextSheet(
            title = item.name,
            subtitle = item.subtitle,
            imagePath = item.imagePath,
            accentColor = accent,
            onDismiss = { contextItem = null },
            onPlayNow = { controller.playMusicItem(item) },
            onPlayNext = if (queueable) { { controller.queueMusicItem(item, QueueMode.NEXT) } } else null,
            onAddToQueue = if (queueable) { { controller.queueMusicItem(item, QueueMode.END) } } else null,
            onGoToArtist = if (item.subtitle.isNotBlank()) {
                { controller.openArtistInPreferredStreamingService(item.subtitle) }
            } else null,
            onMusicInfo = {
                controller.openMusicInformation(
                    artist = item.subtitle,
                    track = item.name
                )
            },
            isFavorite = isActiveNowPlaying && ui.nowPlaying.isFavorite,
            onToggleFavorite = if (isActiveNowPlaying) {
                { controller.toggleFavorite() }
            } else null
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 4.dp)
    ) {
        itemsIndexed(items) { idx, item ->
            val queueable = item.isAudio && item.id.isNotBlank()
            if (!item.hasItems) {
                val isPlaying = ui.nowPlaying.mode == "play" &&
                    item.name.equals(ui.nowPlaying.title, ignoreCase = true)
                val activeFormat = if (isPlaying) ui.nowPlaying.audioFormatLabel else ""
                RoonTrackRow(
                    title = item.name,
                    trackNumber = if (item.imagePath == null) idx + 1 else null,
                    subtitle = item.subtitle,
                    formatBadge = activeFormat,
                    imagePath = item.imagePath,
                    isPlaying = isPlaying,
                    accentColor = RoonColors.RoonGold,
                    onClick = { controller.playMusicItem(item) },
                    onMoreClick = { contextItem = item }
                )
            } else {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .combinedClickable(
                                onClick = { controller.openMusicFolder(item) },
                                onLongClick = { if (queueable) contextItem = item }
                            )
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (item.imagePath != null) {
                            LyrionArtwork(
                                imagePath = item.imagePath,
                                fallbackText = item.name.take(3),
                                modifier = Modifier.size(46.dp),
                                cornerRadiusDp = 6
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(RoonColors.SurfaceElevated),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = TrmIcons.Folder,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.name,
                                color = RoonColors.TextPrimary,
                                fontSize = 14.5.sp,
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
                        if (item.isAudio) {
                            IconButton(
                                onClick = { controller.playMusicItem(item) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    Icons.Default.PlayArrow,
                                    contentDescription = stringResource(R.string.tabs_cd_play),
                                    tint = RoonColors.RoonGold,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Icon(
                            TrmIcons.ChevronRight,
                            contentDescription = null,
                            tint = RoonColors.TextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                        if (queueable) {
                            IconButton(
                                onClick = { contextItem = item },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    Icons.Default.MoreVert,
                                    contentDescription = stringResource(R.string.tabs_cd_options),
                                    tint = RoonColors.TextMuted.copy(alpha = 0.8f),
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }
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

@Composable
private fun LibraryMainView(
    ui: RoonUiState,
    controller: RoonController,
    columns: Int = 2
) {
    var sortMenuExpanded by remember { mutableStateOf(false) }
    val sortOptions = remember {
        listOf(
            "new" to R.string.tabs_sort_recent,
            "artflow" to R.string.tabs_sort_artist,
            "album" to R.string.tabs_sort_alpha,
            "yearalbum" to R.string.tabs_sort_year
        )
    }
    val activeSortLabelRes = sortOptions.firstOrNull { it.first == ui.librarySort }?.second
        ?: R.string.tabs_sort_recent

    Column(modifier = Modifier.fillMaxSize()) {
        // Minimal editorial source-scope & sort strip ("• Kun TIDAL   Lokalt   Alle      Nylig ▾")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val visibleScopes = if (ui.hasTidal) {
                    LibrarySourceScope.entries
                } else {
                    LibrarySourceScope.entries.filter { it != LibrarySourceScope.TIDAL_ONLY }
                }
                for (scopeOpt in visibleScopes) {
                    val active = ui.libraryScope == scopeOpt
                    val dotColor = when (scopeOpt) {
                        LibrarySourceScope.TIDAL_ONLY -> RoonColors.TidalCyan
                        LibrarySourceScope.LOCAL_ONLY -> RoonColors.LosslessGreen
                        LibrarySourceScope.ALL -> null
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .clickable { controller.setLibraryScope(scopeOpt) }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (dotColor != null) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(if (active) dotColor else dotColor.copy(alpha = 0.65f))
                            )
                        }
                        Text(
                            text = stringResource(scopeOpt.labelRes),
                            color = if (active) RoonColors.TextPrimary else RoonColors.TextMuted,
                            fontSize = 12.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            if (ui.libraryViewMode == LibraryViewMode.ALBUMS) {
                Box {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .clickable { sortMenuExpanded = true }
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = stringResource(activeSortLabelRes),
                            color = RoonColors.TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1
                        )
                        Icon(
                            imageVector = TrmIcons.ExpandMore,
                            contentDescription = null,
                            tint = RoonColors.TextMuted,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = sortMenuExpanded,
                        onDismissRequest = { sortMenuExpanded = false },
                        containerColor = RoonContextSheetBg
                    ) {
                        for ((key, labelRes) in sortOptions) {
                            val selected = ui.librarySort == key
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = stringResource(labelRes),
                                        color = if (selected) RoonColors.RoonGold else RoonColors.TextPrimary,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                },
                                trailingIcon = if (selected) {
                                    {
                                        Icon(
                                            imageVector = TrmIcons.Check,
                                            contentDescription = null,
                                            tint = RoonColors.RoonGold,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                } else null,
                                onClick = {
                                    sortMenuExpanded = false
                                    controller.setLibrarySort(key)
                                }
                            )
                        }
                    }
                }
            }
        }

        if (ui.libraryViewMode == LibraryViewMode.ARTISTS) {
            LibraryArtistListView(ui = ui, controller = controller)
        } else {
            LibraryAlbumGridView(ui = ui, controller = controller, columns = columns)
        }
    }
}

@Composable
private fun LibraryAlbumGridView(
    ui: RoonUiState,
    controller: RoonController,
    columns: Int = 2
) {
    var contextAlbum by remember { mutableStateOf<AlbumSummary?>(null) }

    contextAlbum?.let { album ->
        RoonMediaContextSheet(
            title = album.title,
            subtitle = album.artist,
            imagePath = album.imagePath,
            accentColor = RoonColors.RoonGold,
            onDismiss = { contextAlbum = null },
            onPlayNow = { controller.playAlbum(album) },
            onPlayNext = { controller.queueAlbum(album, QueueMode.NEXT) },
            onAddToQueue = { controller.queueAlbum(album, QueueMode.END) },
            onGoToArtist = if (album.artist.isNotBlank()) {
                { controller.openArtistInPreferredStreamingService(album.artist) }
            } else null,
            onMusicInfo = {
                controller.openMusicInformation(artist = album.artist, album = album.title)
            }
        )
    }

    if (ui.isMusicLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = RoonColors.RoonGold, modifier = Modifier.size(28.dp))
        }
        return
    }
    val rows = remember(ui.libraryAlbums, columns) { ui.libraryAlbums.chunked(columns) }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (ui.libraryAlbums.isNotEmpty()) {
            item(key = "albums_count_line") {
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
                    color = RoonColors.TextMuted,
                    fontSize = 11.5.sp
                )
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
                            RoonColors.RoonGold
                        }
                        OutlinedButton(
                            onClick = { controller.setLibraryScope(nextScope) },
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, nextColor)
                        ) {
                            Text(nextLabel, color = nextColor, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
        itemsIndexed(
            items = rows,
            key = { index, rowAlbums -> "${rowAlbums.firstOrNull()?.id.orEmpty()}_$index" }
        ) { rowIndex, rowAlbums ->
            if (ui.libraryHasMore && !ui.isLibraryLoadingMore && rowIndex >= (rows.lastIndex - 3).coerceAtLeast(0)) {
                LaunchedEffect(rowIndex, ui.libraryNextOffset, ui.librarySort, ui.libraryScope) {
                    controller.loadMoreLibraryAlbums()
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                for (album in rowAlbums) {
                    val showBadge = ui.libraryScope == LibrarySourceScope.ALL
                    val badgeLabel = album.sourceBadge.ifBlank { stringResource(R.string.tabs_badge_local) }
                    val (badgeBg, badgeFg) = sourceBadgeColors(badgeLabel, album.isOnlineStream)
                    val isSelected = ui.selectedAlbum?.id == album.id
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .combinedClickable(
                                onClick = { controller.openLibraryAlbum(album) },
                                onLongClick = { contextAlbum = album }
                            )
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .then(
                                    if (isSelected) {
                                        Modifier.border(1.5.dp, RoonColors.RoonGold, RoundedCornerShape(10.dp))
                                    } else {
                                        Modifier
                                    }
                                )
                        ) {
                            LyrionArtwork(
                                imagePath = album.imagePath,
                                fallbackText = album.title,
                                modifier = Modifier.fillMaxSize(),
                                cornerRadiusDp = 10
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
                            color = if (isSelected) RoonColors.RoonGold else RoonColors.TextPrimary,
                            fontSize = 13.5.sp,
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
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                repeat(columns - rowAlbums.size) { Spacer(Modifier.weight(1f)) }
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
                    CircularProgressIndicator(color = RoonColors.RoonGold, modifier = Modifier.size(22.dp))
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
            CircularProgressIndicator(color = RoonColors.RoonGold, modifier = Modifier.size(28.dp))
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
                    RoonColors.RoonGold
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { controller.setLibraryScope(nextScope) },
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, nextColor)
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
                map[letter] = idx + 1
            }
        }
        map
    }

    Row(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 16.dp)
        ) {
            item {
                Text(
                    text = pluralStringResource(R.plurals.tabs_album_artists_count, ui.libraryArtists.size, ui.libraryArtists.size),
                    color = RoonColors.TextMuted,
                    fontSize = 11.5.sp,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
            }
            itemsIndexed(
                items = ui.libraryArtists,
                key = { idx, item -> "${item.id}_$idx" }
            ) { _, artist ->
                val badge = LyrionFormatters.sourceBadgeFromExtId(artist.extId)
                val isSelected = ui.selectedArtist?.name.equals(artist.name, ignoreCase = true)
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (isSelected) RoonColors.RoonGold.copy(alpha = 0.06f) else Color.Transparent)
                            .clickable { controller.openLibraryArtist(artist) }
                            .padding(vertical = 10.dp, horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(RoonColors.SurfaceElevated)
                                .border(
                                    0.5.dp,
                                    if (isSelected) RoonColors.RoonGold else RoonColors.Hairline,
                                    CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = artist.bucketLetter,
                                color = if (isSelected) RoonColors.RoonGold else RoonColors.TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = artist.name,
                            color = if (isSelected) RoonColors.RoonGold else RoonColors.TextPrimary,
                            fontSize = 14.5.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (ui.libraryScope == LibrarySourceScope.ALL && badge.isNotBlank()) {
                            val (bBg, bFg) = sourceBadgeColors(badge, isOnlineStream = true)
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(bBg.copy(alpha = 0.18f))
                                    .padding(horizontal = 6.dp, vertical = 1.5.dp)
                            ) {
                                Text(badge, color = bFg, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Spacer(Modifier.width(6.dp))
                        }
                        Icon(
                            TrmIcons.ChevronRight,
                            contentDescription = null,
                            tint = RoonColors.TextMuted.copy(alpha = 0.75f),
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    HorizontalDivider(
                        color = RoonColors.Hairline.copy(alpha = 0.5f),
                        thickness = 0.5.dp,
                        modifier = Modifier.padding(start = 46.dp)
                    )
                }
            }
        }

        // Fast A–Å index rail along right edge
        LazyColumn(
            modifier = Modifier
                .width(24.dp)
                .padding(vertical = 6.dp, horizontal = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            items(LyrionFormatters.NORWEGIAN_INDEX_LETTERS) { letter ->
                val targetIndex = letterFirstItemIndex[letter]
                Text(
                    text = letter,
                    color = if (targetIndex != null) RoonColors.TextSecondary else RoonColors.TextMuted.copy(alpha = 0.3f),
                    fontSize = 10.sp,
                    fontWeight = if (targetIndex != null) FontWeight.SemiBold else FontWeight.Normal,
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

/**
 * Editorial Album Detail View matching Nano Banana Image 1 Left:
 * 104.dp rounded cover on left, Serif 20.sp album title, clickable warm gold artist name,
 * warm gold filled [▶ Spill] pill + dark matte [🔀 Miks] pill + subtle ⋮ menu.
 */
@Composable
private fun LibraryAlbumDetailView(
    album: AlbumSummary,
    ui: RoonUiState,
    controller: RoonController,
    showBackRow: Boolean = true
) {
    val hasMultipleDiscs = remember(ui.selectedAlbumTracks) {
        ui.selectedAlbumTracks.map { it.disc }.distinct().size > 1
    }
    val localBadge = stringResource(R.string.tabs_badge_local)
    val albumFormatLabel = remember(ui.selectedAlbumTracks, album.sourceBadge, localBadge) {
        ui.selectedAlbumTracks.firstOrNull { it.formatBadge.isNotBlank() }?.formatBadge
            ?: album.sourceBadge.ifBlank { if (!album.isOnlineStream) localBadge else "" }
    }
    var showAlbumContext by remember { mutableStateOf(false) }
    var contextTrack by remember { mutableStateOf<Pair<Int, AlbumTrack>?>(null) }

    if (showAlbumContext) {
        RoonMediaContextSheet(
            title = album.title,
            subtitle = album.artist,
            imagePath = album.imagePath,
            accentColor = RoonColors.RoonGold,
            onDismiss = { showAlbumContext = false },
            onPlayNow = { controller.playAlbum(album) },
            onPlayNext = { controller.queueAlbum(album, QueueMode.NEXT) },
            onAddToQueue = { controller.queueAlbum(album, QueueMode.END) },
            onGoToArtist = if (album.artist.isNotBlank()) {
                { controller.openArtistInPreferredStreamingService(album.artist) }
            } else null,
            onMusicInfo = {
                controller.openMusicInformation(artist = album.artist, album = album.title)
            }
        )
    }

    contextTrack?.let { (idx, tr) ->
        val artistName = tr.artist.ifBlank { album.artist }
        val isActiveNowPlaying = ui.nowPlaying.trackUrl.isNotBlank() && (
            (tr.id.isNotBlank() && tr.id == ui.nowPlaying.trackId) ||
                (tr.title.equals(ui.nowPlaying.title, ignoreCase = true) &&
                    album.title.equals(ui.nowPlaying.album, ignoreCase = true))
            )
        RoonMediaContextSheet(
            title = tr.title,
            subtitle = artistName.ifBlank { album.title },
            imagePath = tr.imagePath ?: album.imagePath,
            accentColor = RoonColors.RoonGold,
            onDismiss = { contextTrack = null },
            onPlayNow = { controller.playLibraryAlbumTrack(album, idx) },
            onPlayNext = { controller.queueAlbumTrack(album, idx, tr, QueueMode.NEXT) },
            onAddToQueue = { controller.queueAlbumTrack(album, idx, tr, QueueMode.END) },
            onGoToArtist = if (artistName.isNotBlank()) {
                { controller.openArtistInPreferredStreamingService(artistName) }
            } else null,
            onMusicInfo = {
                controller.openMusicInformation(
                    artist = artistName,
                    album = album.title,
                    track = tr.title,
                    trackId = tr.id
                )
            },
            isFavorite = isActiveNowPlaying && ui.nowPlaying.isFavorite,
            onToggleFavorite = if (isActiveNowPlaying) {
                { controller.toggleFavorite() }
            } else null
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                if (showBackRow) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { controller.navigateMusicBack() }
                            .padding(bottom = 10.dp),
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
                            text = stringResource(R.string.tabs_back_to_albums),
                            color = RoonColors.TextSecondary,
                            fontSize = 12.5.sp
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LyrionArtwork(
                        imagePath = album.imagePath,
                        fallbackText = album.title,
                        modifier = Modifier.size(104.dp),
                        cornerRadiusDp = 10
                    )
                    Spacer(Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = album.title,
                            fontFamily = FontFamily.Serif,
                            fontSize = 20.sp,
                            lineHeight = 25.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = RoonColors.TextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (album.artist.isNotBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = album.artist,
                                color = RoonColors.RoonGold,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.clickable {
                                    controller.openArtistInPreferredStreamingService(album.artist)
                                }
                            )
                        }
                        val metaSummary = listOfNotNull(
                            albumFormatLabel.takeIf { it.isNotBlank() },
                            album.year.takeIf { it > 0 }?.toString()
                        ).joinToString(" · ")
                        if (metaSummary.isNotBlank()) {
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = metaSummary,
                                color = RoonColors.TextMuted,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Warm gold filled [▶ Spill] pill
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(RoonColors.RoonGold)
                                    .clickable { controller.playAlbum(album) }
                                    .padding(horizontal = 16.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    tint = Color(0xFF111215),
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = stringResource(R.string.b9_lists_action_play_short),
                                    color = Color(0xFF111215),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }

                            // Dark matte [🔀 Miks] pill
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(RoonColors.SurfaceElevated)
                                    .border(1.dp, RoonColors.Hairline, RoundedCornerShape(999.dp))
                                    .clickable {
                                        if (ui.nowPlaying.shuffleMode == 0) {
                                            controller.toggleShuffle()
                                        }
                                        val startIdx = if (ui.selectedAlbumTracks.size > 1) {
                                            Random.nextInt(ui.selectedAlbumTracks.size)
                                        } else {
                                            0
                                        }
                                        controller.playLibraryAlbumTrack(album, startIdx)
                                    }
                                    .padding(horizontal = 14.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = TrmIcons.Shuffle,
                                    contentDescription = null,
                                    tint = RoonColors.TextPrimary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = stringResource(R.string.b9_lists_action_mix),
                                    color = RoonColors.TextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1
                                )
                            }

                            IconButton(
                                onClick = { showAlbumContext = true },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = stringResource(R.string.b9_lists_cd_more_options),
                                    tint = RoonColors.TextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
            HorizontalDivider(
                color = RoonColors.Hairline.copy(alpha = 0.6f),
                thickness = 0.5.dp,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
        if (ui.isAlbumTracksLoading) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = RoonColors.RoonGold, modifier = Modifier.size(26.dp))
                }
            }
        } else {
            itemsIndexed(ui.selectedAlbumTracks) { idx, tr ->
                val showDiscHeader = hasMultipleDiscs && (idx == 0 || ui.selectedAlbumTracks[idx - 1].disc != tr.disc)
                if (showDiscHeader) {
                    Text(
                        text = stringResource(R.string.tabs_disc_number, tr.disc),
                        color = RoonColors.RoonGold,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = if (idx == 0) 10.dp else 14.dp, bottom = 4.dp)
                    )
                }
                val isPlaying = ui.nowPlaying.mode == "play" && (
                    (tr.id.isNotBlank() && tr.id == ui.nowPlaying.trackId) ||
                        (tr.title.equals(ui.nowPlaying.title, ignoreCase = true) &&
                            album.title.equals(ui.nowPlaying.album, ignoreCase = true))
                    )
                val badge = if (isPlaying) {
                    ui.nowPlaying.audioFormatLabel.ifBlank { tr.formatBadge }
                } else {
                    tr.formatBadge
                }
                RoonTrackRow(
                    title = tr.title,
                    trackNumber = tr.trackNum.takeIf { it > 0 } ?: (idx + 1),
                    subtitle = if (tr.artist.isNotBlank() && tr.artist != album.artist) tr.artist else "",
                    durationSec = tr.durationSec,
                    formatBadge = badge,
                    isPlaying = isPlaying,
                    onClick = { controller.playLibraryAlbumTrack(album, idx) },
                    onMoreClick = { contextTrack = idx to tr }
                )
            }
        }
    }
}

/**
 * Editorial Artist Detail View matching the same compact horizontal header grammar as Album Detail.
 */
@Composable
private fun LibraryArtistDetailView(
    artist: ArtistDetail,
    ui: RoonUiState,
    controller: RoonController,
    showBackRow: Boolean = true
) {
    var showArtistContext by remember { mutableStateOf(false) }
    var contextTrack by remember { mutableStateOf<AlbumTrack?>(null) }

    if (showArtistContext) {
        val prefSvc = ui.preferredStreamingService
        RoonMediaContextSheet(
            title = artist.name,
            subtitle = prefSvc.displayName,
            imagePath = artist.imagePath,
            accentColor = RoonColors.RoonGold,
            onDismiss = { showArtistContext = false },
            onMusicInfo = { controller.openMusicInformation(artist = artist.name) },
            extraActions = listOf(
                RoonContextMenuAction(
                    label = stringResource(R.string.b9_lists_action_open_in_service, prefSvc.displayName),
                    icon = TrmIcons.Explore,
                    tint = preferredServiceAccentColor(prefSvc),
                    onClick = { controller.openArtistInPreferredStreamingService(artist.name) }
                )
            )
        )
    }

    contextTrack?.let { tr ->
        val matchingAlbum = artist.albums.firstOrNull {
            (tr.albumId.isNotBlank() && it.id == tr.albumId) ||
                (tr.albumTitle.isNotBlank() && it.title.equals(tr.albumTitle, ignoreCase = true))
        }
        val isActiveNowPlaying = ui.nowPlaying.trackUrl.isNotBlank() && (
            (tr.id.isNotBlank() && tr.id == ui.nowPlaying.trackId) ||
                tr.title.equals(ui.nowPlaying.title, ignoreCase = true)
            )
        RoonMediaContextSheet(
            title = tr.title,
            subtitle = listOf(artist.name, tr.albumTitle).filter { it.isNotBlank() }.joinToString(" · "),
            imagePath = tr.imagePath ?: artist.imagePath,
            accentColor = RoonColors.RoonGold,
            onDismiss = { contextTrack = null },
            onPlayNow = { controller.playArtistTrack(tr) },
            onGoToAlbum = matchingAlbum?.let { alb -> { controller.openLibraryAlbum(alb) } },
            onMusicInfo = {
                controller.openMusicInformation(
                    artist = artist.name,
                    album = tr.albumTitle,
                    track = tr.title,
                    trackId = tr.id
                )
            },
            isFavorite = isActiveNowPlaying && ui.nowPlaying.isFavorite,
            onToggleFavorite = if (isActiveNowPlaying) {
                { controller.toggleFavorite() }
            } else null
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                if (showBackRow) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { controller.navigateMusicBack() }
                            .padding(bottom = 10.dp),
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
                            text = stringResource(R.string.tabs_back_to_library),
                            color = RoonColors.TextSecondary,
                            fontSize = 12.5.sp
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LyrionArtwork(
                        imagePath = artist.imagePath,
                        fallbackText = artist.name,
                        modifier = Modifier.size(104.dp),
                        cornerRadiusDp = 12
                    )
                    Spacer(Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = artist.name,
                            fontFamily = FontFamily.Serif,
                            fontSize = 20.sp,
                            lineHeight = 25.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = RoonColors.TextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!ui.isArtistLoading) {
                            val summary = listOfNotNull(
                                artist.albums.size.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.tabs_albums_count, it, it) },
                                artist.tracks.size.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.tabs_tracks_count, it, it) }
                            ).joinToString(" · ")
                            val subLabel = summary.ifBlank { ui.preferredStreamingService.displayName }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = subLabel,
                                color = RoonColors.RoonGold,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.clickable {
                                    controller.openArtistInPreferredStreamingService(artist.name)
                                }
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Warm gold filled [▶ Spill] pill
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(RoonColors.RoonGold)
                                    .clickable {
                                        when {
                                            artist.albums.isNotEmpty() -> controller.playAlbum(artist.albums.first())
                                            artist.tracks.isNotEmpty() -> controller.playArtistTrack(artist.tracks.first())
                                            else -> controller.openArtistInPreferredStreamingService(artist.name)
                                        }
                                    }
                                    .padding(horizontal = 16.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    tint = Color(0xFF111215),
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = stringResource(R.string.b9_lists_action_play_short),
                                    color = Color(0xFF111215),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }

                            // Dark matte [🔀 Miks] pill
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(RoonColors.SurfaceElevated)
                                    .border(1.dp, RoonColors.Hairline, RoundedCornerShape(999.dp))
                                    .clickable {
                                        if (ui.nowPlaying.shuffleMode == 0) {
                                            controller.toggleShuffle()
                                        }
                                        when {
                                            artist.tracks.isNotEmpty() ->
                                                controller.playArtistTrack(artist.tracks[Random.nextInt(artist.tracks.size)])
                                            artist.albums.isNotEmpty() ->
                                                controller.playAlbum(artist.albums[Random.nextInt(artist.albums.size)])
                                            else ->
                                                controller.openArtistInPreferredStreamingService(artist.name)
                                        }
                                    }
                                    .padding(horizontal = 14.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = TrmIcons.Shuffle,
                                    contentDescription = null,
                                    tint = RoonColors.TextPrimary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = stringResource(R.string.b9_lists_action_mix),
                                    color = RoonColors.TextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1
                                )
                            }

                            IconButton(
                                onClick = { showArtistContext = true },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = stringResource(R.string.b9_lists_cd_more_options),
                                    tint = RoonColors.TextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
            HorizontalDivider(
                color = RoonColors.Hairline.copy(alpha = 0.6f),
                thickness = 0.5.dp,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }

        if (ui.isArtistLoading) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = RoonColors.RoonGold, modifier = Modifier.size(26.dp))
                }
            }
        } else {
            if (artist.albums.isNotEmpty()) {
                item {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                        Text(
                            text = stringResource(R.string.tabs_section_albums),
                            fontFamily = FontFamily.Serif,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = RoonColors.TextPrimary
                        )
                        Spacer(Modifier.height(10.dp))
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
                                        cornerRadiusDp = 8
                                    )
                                    Spacer(Modifier.height(5.dp))
                                    Text(
                                        text = album.title,
                                        color = RoonColors.TextPrimary,
                                        fontSize = 12.5.sp,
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
            }

            if (artist.tracks.isNotEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.tabs_section_library_tracks),
                        fontFamily = FontFamily.Serif,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = RoonColors.TextPrimary,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp)
                    )
                    HorizontalDivider(
                        color = RoonColors.Hairline.copy(alpha = 0.6f),
                        thickness = 0.5.dp,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
                itemsIndexed(artist.tracks) { idx, tr ->
                    val isPlaying = ui.nowPlaying.mode == "play" && (
                        (tr.id.isNotBlank() && tr.id == ui.nowPlaying.trackId) ||
                            tr.title.equals(ui.nowPlaying.title, ignoreCase = true)
                        )
                    RoonTrackRow(
                        title = tr.title,
                        trackNumber = idx + 1,
                        subtitle = tr.albumTitle.ifBlank { tr.artist },
                        durationSec = tr.durationSec,
                        formatBadge = if (isPlaying) ui.nowPlaying.audioFormatLabel.ifBlank { tr.formatBadge } else tr.formatBadge,
                        isPlaying = isPlaying,
                        onClick = { controller.playArtistTrack(tr) },
                        onMoreClick = { contextTrack = tr }
                    )
                }
            }
        }
    }
}

@Composable
private fun ListenLaterView(
    ui: RoonUiState,
    controller: RoonController,
    columns: Int = 2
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
    val rows = remember(filtered, columns) { filtered.chunked(columns) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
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
                    border = BorderStroke(1.dp, RoonColors.SignalViolet.copy(alpha = 0.7f)),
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
                        .clip(RoundedCornerShape(12.dp))
                        .background(RoonColors.Surface)
                        .border(0.5.dp, RoonColors.SignalViolet.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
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
            items(rows) { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    for (item in rowItems) {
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
                    repeat(columns - rowItems.size) { Spacer(Modifier.weight(1f)) }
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
    val badgeLabel = if (isLibrary) stringResource(R.string.tabs_badge_local) else item.source.uppercase()
    val (badgeBg, badgeFg) = sourceBadgeColors(badgeLabel, !isLibrary)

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
                cornerRadiusDp = 10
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
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(Color(0xD815171C))
                    .border(0.5.dp, RoonColors.Hairline, CircleShape)
                    .clickable(onClick = onPlay),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = stringResource(R.string.tabs_cd_play_in_tidal),
                    tint = RoonColors.SignalViolet,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = item.title,
            color = RoonColors.TextPrimary,
            fontSize = 13.5.sp,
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
