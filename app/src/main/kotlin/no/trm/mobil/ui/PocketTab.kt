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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.items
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
import androidx.compose.material3.VerticalDivider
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
import no.trm.mobil.lyrion.ExtraPodcasts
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


// ==================== POCKET CASTS ====================

@Composable
fun RoonPocketTab(
    ui: RoonUiState,
    controller: RoonController,
    deviceLayout: TrmDeviceLayout = TrmDeviceLayout.PHONE_PORTRAIT
) {
    val canExplore = ui.canExplorePocketCasts
    val canManage = ui.canManagePocketEpisodes
    val canLibrary = ui.canUsePocketLibrary
    val canFolders = canLibrary && ui.pocketHasPlus
    var showClearQueueDialog by remember { mutableStateOf(false) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var moreMenuExpanded by remember { mutableStateOf(false) }
    var searchDraft by remember(ui.pocketSearchQuery) { mutableStateOf(ui.pocketSearchQuery) }

    val primaryTabs = remember {
        listOf(
            "new_releases" to R.string.tabs_pocket_new,
            "in_progress" to R.string.tabs_pocket_in_progress,
            "subs" to R.string.tabs_pocket_podcasts,
            "up_next" to R.string.tabs_pocket_up_next
        )
    }
    val extraTabs = remember(canExplore, canLibrary) {
        buildList {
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
    val hasAccountSwitch = !ui.isPocketAccountBoardLocked && ui.pocketAccounts.size > 1 && ui.activePocketAccountId.isNotBlank()
    val activeExtraTab = extraTabs.firstOrNull { it.first == ui.pocketTab && !ui.pocketSearchActive }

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

    val pills = primaryTabs.map { (key, labelRes) ->
        RoonFilterPill(
            id = "pocket_$key",
            label = stringResource(labelRes),
            selected = ui.pocketTab == key && !ui.pocketSearchActive,
            accentColor = RoonColors.PocketCoral,
            onClick = { controller.switchPocketTab(key) }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        RoonCompactFilterBar(
            pills = pills,
            searchQuery = searchDraft,
            onSearchQueryChange = { searchDraft = it },
            searchPlaceholder = stringResource(R.string.tabs_pocket_search_placeholder),
            onSearchSubmit = { controller.searchPocketCasts(searchDraft) },
            onSearchClear = {
                searchDraft = ""
                controller.clearPocketSearch()
            },
            accentColor = RoonColors.PocketCoral,
            showSearchButton = canExplore,
            trailingChip = if (extraTabs.isNotEmpty() || hasAccountSwitch) {
                {
                    Box {
                        val chipActive = activeExtraTab != null
                        val chipLabel = activeExtraTab?.let { stringResource(it.second) }
                            ?: stringResource(R.string.b9_lists_pocket_more_library)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 10.dp)
                                    .width(1.dp)
                                    .height(12.dp)
                                    .background(RoonColors.Hairline)
                            )
                            Column(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { moreMenuExpanded = true }
                                    .padding(horizontal = 2.dp, vertical = 7.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = chipLabel,
                                        color = if (chipActive) RoonColors.TextPrimary else RoonColors.TextSecondary.copy(alpha = 0.82f),
                                        fontSize = 13.sp,
                                        fontWeight = if (chipActive) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    Icon(
                                        imageVector = TrmIcons.ExpandMore,
                                        contentDescription = null,
                                        tint = if (chipActive) RoonColors.PocketCoral else RoonColors.TextSecondary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                if (chipActive) {
                                    Spacer(Modifier.height(2.dp))
                                    Box(
                                        modifier = Modifier
                                            .width(18.dp)
                                            .height(1.5.dp)
                                            .clip(RoundedCornerShape(99.dp))
                                            .background(RoonColors.PocketCoral)
                                    )
                                }
                            }
                        }
                        DropdownMenu(
                            expanded = moreMenuExpanded,
                            onDismissRequest = { moreMenuExpanded = false },
                            containerColor = RoonContextSheetBg
                        ) {
                            for ((key, labelRes) in extraTabs) {
                                val tabIcon = when (key) {
                                    "discover" -> TrmIcons.Explore
                                    "playlists" -> TrmIcons.FilterList
                                    "starred" -> TrmIcons.Star
                                    "history" -> TrmIcons.History
                                    else -> TrmIcons.Podcasts
                                }
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = stringResource(labelRes),
                                            fontWeight = if (ui.pocketTab == key) FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (ui.pocketTab == key) RoonColors.PocketCoral else RoonColors.TextPrimary
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = tabIcon,
                                            contentDescription = null,
                                            tint = RoonColors.PocketCoral,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    onClick = {
                                        moreMenuExpanded = false
                                        controller.switchPocketTab(key)
                                    }
                                )
                            }
                            if (hasAccountSwitch) {
                                val accLabel = ui.pocketAccounts.firstOrNull { it.id == ui.activePocketAccountId }?.label
                                    ?: ui.activePocketAccountId
                                DropdownMenuItem(
                                    text = {
                                        Text(stringResource(R.string.tabs_pocket_account_chip, accLabel))
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = TrmIcons.SwapHoriz,
                                            contentDescription = null,
                                            tint = RoonColors.TextSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    onClick = {
                                        moreMenuExpanded = false
                                        controller.requestPocketAccountPicker()
                                    }
                                )
                            }
                        }
                    }
                }
            } else {
                null
            }
        )

        val openDetail = ui.pocketPodcastDetail
        if (deviceLayout.useMasterDetailLists && openDetail != null) {
            Row(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .weight(0.44f)
                        .fillMaxHeight()
                ) {
                    PocketTabBody(
                        ui = ui,
                        controller = controller,
                        ignorePodcastDetail = true,
                        onCreateFolder = { showCreateFolderDialog = true },
                        onClearQueue = { showClearQueueDialog = true }
                    )
                }
                VerticalDivider(color = RoonColors.Hairline, thickness = 0.5.dp)
                Box(
                    modifier = Modifier
                        .weight(0.56f)
                        .fillMaxHeight()
                ) {
                    if (ExtraPodcasts.isExtra(openDetail.uuid)) {
                        ExtraPodcastDetailView(detail = openDetail, ui = ui, controller = controller)
                    } else {
                        PocketPodcastDetailView(
                            detail = openDetail,
                            ui = ui,
                            canExplore = canExplore,
                            controller = controller
                        )
                    }
                }
            }
        } else {
            PocketTabBody(
                ui = ui,
                controller = controller,
                ignorePodcastDetail = false,
                onCreateFolder = { showCreateFolderDialog = true },
                onClearQueue = { showClearQueueDialog = true }
            )
        }
    }
}

@Composable
private fun PocketTabBody(
    ui: RoonUiState,
    controller: RoonController,
    ignorePodcastDetail: Boolean = false,
    onCreateFolder: () -> Unit,
    onClearQueue: () -> Unit
) {
    // Returns stay outside Column here: a return from inside it can corrupt the slot table
    // when a nested view does the same, and that crashed the app when search results arrived.
    val canExplore = ui.canExplorePocketCasts
    val canManage = ui.canManagePocketEpisodes
    val canLibrary = ui.canUsePocketLibrary
    val canFolders = canLibrary && ui.pocketHasPlus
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
    if (!ignorePodcastDetail && openDetail != null && ExtraPodcasts.isExtra(openDetail.uuid)) {
        ExtraPodcastDetailView(detail = openDetail, ui = ui, controller = controller)
        return
    }
    if (!ignorePodcastDetail && openDetail != null) {
        PocketPodcastDetailView(
            detail = openDetail,
            ui = ui,
            canExplore = canExplore,
            controller = controller
        )
        return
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
        val hasPocketTiles = ui.pocketSubscriptions.isNotEmpty() || (canFolders && ui.pocketFolders.isNotEmpty())
        if (ui.isPocketLoading && !hasPocketTiles) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = RoonColors.PocketCoral, modifier = Modifier.size(28.dp))
            }
        } else if (ui.pocketError != null) {
            PocketErrorState(
                message = ui.pocketError,
                onRetry = { controller.reloadPocketNow() }
            )
        } else if (!hasPocketTiles && ui.extraPodcasts.podcasts.isEmpty() && ui.extraPodcasts.problems.isEmpty()) {
            PocketEmptyState(onReload = { controller.reloadPocketNow() })
        } else {
            val displayPodcasts = if (canFolders && (ui.pocketFolders.isNotEmpty() || ui.pocketRootPodcasts.isNotEmpty())) {
                ui.pocketRootPodcasts
            } else {
                ui.pocketSubscriptions
            }
            PocketPodcastGrid(
                podcasts = displayPodcasts + ui.extraPodcasts.podcasts,
                savedOrder = ui.pocketPodcastOrder,
                onOpen = { controller.openPocketSubscription(it) },
                onSaveOrder = { controller.savePocketPodcastOrder(it) }
            ) {
                if (canFolders) {
                    item(key = "folders_action_row", span = { GridItemSpan(maxLineSpan) }) {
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
                                    .clickable(enabled = !ui.isPocketActionBusy) { onCreateFolder() }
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
                        items(
                            items = ui.pocketFolders,
                            key = { "folder_${it.uuid}" },
                            span = { GridItemSpan(maxLineSpan) }
                        ) { folder ->
                            PocketFolderRow(
                                folder = folder,
                                onClick = { controller.openPocketFolder(folder) }
                            )
                        }
                    }
                }
                items(
                    items = ui.extraPodcasts.problems,
                    key = { "problem_$it" },
                    span = { GridItemSpan(maxLineSpan) }
                ) { problem ->
                    Text(text = problem, color = RoonColors.TextSecondary, fontSize = 12.sp)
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
            contentPadding = PaddingValues(vertical = 4.dp)
        ) {
            if (isUpNext && canManage && ui.pocketEpisodes.isNotEmpty()) {
                item(key = "up_next_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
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
                                .background(RoonColors.SurfaceElevated)
                                .border(0.5.dp, RoonColors.Hairline, RoundedCornerShape(999.dp))
                                .clickable(enabled = !ui.isPocketActionBusy) { onClearQueue() }
                                .padding(horizontal = 11.dp, vertical = 5.dp),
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
                    HorizontalDivider(
                        color = RoonColors.Hairline.copy(alpha = 0.5f),
                        thickness = 0.5.dp,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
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
                    onGoToSeries = if (ep.podcastUuid.isNotBlank()) {
                        {
                            controller.openPocketPodcast(
                                uuid = ep.podcastUuid,
                                title = ep.podcastTitle,
                                imagePath = ep.imagePath.orEmpty()
                            )
                        }
                    } else {
                        null
                    },
                    onPlayNext = if (canManage) {
                        { controller.mutatePocketUpNext(PocketUpNextOp.PLAY_NEXT, ep = ep) }
                    } else {
                        null
                    },
                    onAddToQueue = if (canManage) {
                        { controller.mutatePocketUpNext(PocketUpNextOp.PLAY_LAST, ep = ep) }
                    } else {
                        null
                    },
                    onToggleStar = if (canManage) {
                        { controller.setPocketEpisodeState(ep, starred = !ep.starred) }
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
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            filters.forEachIndexed { idx, (key, labelRes) ->
                if (idx > 0) {
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 10.dp)
                            .width(1.dp)
                            .height(12.dp)
                            .background(RoonColors.Hairline)
                    )
                }
                val active = ui.pocketSearchFilter == key
                Text(
                    text = stringResource(labelRes),
                    color = if (active) RoonColors.PocketCoral else RoonColors.TextSecondary,
                    fontSize = 12.5.sp,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .clickable { controller.setPocketSearchFilter(key) }
                        .padding(vertical = 2.dp)
                )
            }
        }
        HorizontalDivider(color = RoonColors.Hairline.copy(alpha = 0.5f), thickness = 0.5.dp)

        PocketGlobalSearchBody(ui = ui, controller = controller)
    }
}

@Composable
private fun PocketGlobalSearchBody(
    ui: RoonUiState,
    controller: RoonController
) {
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
        contentPadding = PaddingValues(vertical = 6.dp)
    ) {
        if (showPodcasts) {
            item {
                Text(
                    text = stringResource(R.string.tabs_pocket_search_section_podcasts),
                    fontFamily = FontFamily.Serif,
                    color = RoonColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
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
                    fontFamily = FontFamily.Serif,
                    color = RoonColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(
                        start = 16.dp,
                        end = 16.dp,
                        top = if (showPodcasts) 14.dp else 6.dp,
                        bottom = 6.dp
                    )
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
                    },
                    onGoToSeries = if (ep.podcastUuid.isNotBlank()) {
                        {
                            controller.openPocketPodcast(
                                uuid = ep.podcastUuid,
                                title = ep.podcastTitle,
                                imagePath = ep.imagePath.orEmpty()
                            )
                        }
                    } else {
                        null
                    },
                    onPlayNext = if (ui.canManagePocketEpisodes) {
                        { controller.mutatePocketUpNext(PocketUpNextOp.PLAY_NEXT, ep = ep) }
                    } else {
                        null
                    },
                    onAddToQueue = if (ui.canManagePocketEpisodes) {
                        { controller.mutatePocketUpNext(PocketUpNextOp.PLAY_LAST, ep = ep) }
                    } else {
                        null
                    },
                    onToggleStar = if (ui.canManagePocketEpisodes) {
                        { controller.setPocketEpisodeState(ep, starred = !ep.starred) }
                    } else {
                        null
                    }
                )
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
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { controller.openPocketDiscoverList(section.sourceId, localizedTitle) }
                        .padding(vertical = 12.dp, horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = localizedTitle,
                        color = RoonColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = TrmIcons.ChevronRight,
                        contentDescription = null,
                        tint = RoonColors.TextMuted.copy(alpha = 0.75f),
                        modifier = Modifier.size(19.dp)
                    )
                }
                HorizontalDivider(
                    color = RoonColors.Hairline.copy(alpha = 0.5f),
                    thickness = 0.5.dp
                )
            }
        }

        if (index.categories.isNotEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.tabs_pocket_discover_categories),
                    fontFamily = FontFamily.Serif,
                    color = RoonColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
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
                                .border(0.5.dp, RoonColors.Hairline, RoundedCornerShape(10.dp))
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

        PocketDiscoverListBody(ui = ui, controller = controller)
    }
}

@Composable
private fun PocketDiscoverListBody(
    ui: RoonUiState,
    controller: RoonController
) {
    val page = ui.pocketDiscoverListPage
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
        contentPadding = PaddingValues(vertical = 6.dp)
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
                    },
                    onGoToSeries = if (ep.podcastUuid.isNotBlank()) {
                        {
                            controller.openPocketPodcast(
                                uuid = ep.podcastUuid,
                                title = ep.podcastTitle,
                                imagePath = ep.imagePath.orEmpty()
                            )
                        }
                    } else {
                        null
                    },
                    onPlayNext = if (ui.canManagePocketEpisodes) {
                        { controller.mutatePocketUpNext(PocketUpNextOp.PLAY_NEXT, ep = ep) }
                    } else {
                        null
                    },
                    onAddToQueue = if (ui.canManagePocketEpisodes) {
                        { controller.mutatePocketUpNext(PocketUpNextOp.PLAY_LAST, ep = ep) }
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

/** A podcast from another service than Pocket Casts: the episodes, newest first. */
@Composable
private fun ExtraPodcastDetailView(
    detail: PocketPodcastDetail,
    ui: RoonUiState,
    controller: RoonController
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { controller.navigatePocketBack() }
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.tabs_cd_back),
                tint = RoonColors.PocketCoral,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(12.dp))
            LyrionArtwork(
                imagePath = detail.imagePath.ifBlank { null },
                fallbackText = detail.title,
                modifier = Modifier.size(56.dp),
                cornerRadiusDp = 8
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = detail.title,
                    color = RoonColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = listOf(ui.selectedPocketSub?.serviceName.orEmpty(), detail.author)
                        .filter { it.isNotBlank() }
                        .joinToString(" · "),
                    color = RoonColors.TextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        val error = ui.pocketPodcastError
        if (ui.isPocketPodcastLoading && detail.episodes.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = RoonColors.PocketCoral, modifier = Modifier.size(28.dp))
            }
        } else if (error != null && detail.episodes.isEmpty()) {
            PocketErrorState(message = error, onRetry = { controller.reloadExtraPodcast() })
        } else if (detail.episodes.isEmpty()) {
            PocketEmptyState(onReload = { controller.reloadExtraPodcast() })
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 20.dp)) {
                items(detail.episodes, key = { it.uuid }) { ep ->
                    PocketEpisodeRow(ep = ep, showPodcastTitle = false, onPlay = { controller.playPocketEpisode(ep) })
                }
                if (detail.hasMore) {
                    item(key = "load_more") {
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
            contentPadding = PaddingValues(bottom = 20.dp)
        ) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(RoonColors.Surface)
                        .border(0.5.dp, RoonColors.Hairline, RoundedCornerShape(14.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.Top) {
                        LyrionArtwork(
                            imagePath = detail.imagePath.ifBlank { null },
                            fallbackText = detail.title,
                            modifier = Modifier.size(96.dp),
                            cornerRadiusDp = 10
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = detail.title,
                                fontFamily = FontFamily.Serif,
                                color = RoonColors.TextPrimary,
                                fontSize = 18.sp,
                                lineHeight = 23.sp,
                                fontWeight = FontWeight.SemiBold,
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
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
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (ui.canManagePocketEpisodes) {
                            val showArch = ui.pocketPodcastIncludeArchived
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .clickable { controller.togglePocketPodcastIncludeArchived() }
                                    .padding(horizontal = 4.dp, vertical = 3.dp),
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
                                    color = if (showArch) RoonColors.PocketCoral else RoonColors.TextSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = if (showArch) FontWeight.SemiBold else FontWeight.Normal
                                )
                            }
                        }
                        Box {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .clickable { sortMenuExpanded = true }
                                    .padding(horizontal = 4.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = stringResource(pocketSortLabelRes(ui.pocketPodcastSort)),
                                    color = RoonColors.TextSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Icon(
                                    imageVector = TrmIcons.ExpandMore,
                                    contentDescription = stringResource(R.string.tabs_pocket_cd_sort),
                                    tint = RoonColors.TextMuted,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = sortMenuExpanded,
                                onDismissRequest = { sortMenuExpanded = false },
                                containerColor = RoonContextSheetBg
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
                HorizontalDivider(
                    color = RoonColors.Hairline.copy(alpha = 0.6f),
                    thickness = 0.5.dp,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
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
                        },
                        onPlayNext = if (ui.canManagePocketEpisodes) {
                            { controller.mutatePocketUpNext(PocketUpNextOp.PLAY_NEXT, ep = ep) }
                        } else {
                            null
                        },
                        onAddToQueue = if (ui.canManagePocketEpisodes) {
                            { controller.mutatePocketUpNext(PocketUpNextOp.PLAY_LAST, ep = ep) }
                        } else {
                            null
                        },
                        onToggleStar = if (ui.canManagePocketEpisodes) {
                            { controller.setPocketEpisodeState(ep, starred = !ep.starred) }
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
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LyrionArtwork(
                imagePath = imagePath,
                fallbackText = title,
                modifier = Modifier.size(48.dp),
                cornerRadiusDp = 6
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = RoonColors.TextPrimary,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (author.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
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
                    modifier = Modifier.size(17.dp)
                )
            }
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = TrmIcons.ChevronRight,
                contentDescription = null,
                tint = RoonColors.TextMuted.copy(alpha = 0.75f),
                modifier = Modifier.size(18.dp)
            )
        }
        HorizontalDivider(
            color = RoonColors.Hairline.copy(alpha = 0.5f),
            thickness = 0.5.dp,
            modifier = Modifier.padding(horizontal = 16.dp)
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
        contentPadding = PaddingValues(vertical = 6.dp)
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
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(RoonColors.PocketCoral.copy(alpha = 0.14f)),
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
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(
                        if (playlist.manual) R.string.tabs_pocket_playlist_manual else R.string.tabs_pocket_playlist_smart
                    ),
                    color = RoonColors.TextSecondary,
                    fontSize = 11.5.sp
                )
            }
            Icon(
                imageVector = TrmIcons.ChevronRight,
                contentDescription = null,
                tint = RoonColors.TextMuted.copy(alpha = 0.75f),
                modifier = Modifier.size(18.dp)
            )
        }
        HorizontalDivider(
            color = RoonColors.Hairline.copy(alpha = 0.5f),
            thickness = 0.5.dp,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
    }
}

@Composable
private fun PocketPlaylistDetailView(
    ui: RoonUiState,
    controller: RoonController
) {
    val playlist = ui.pocketActivePlaylist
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

        PocketPlaylistDetailBody(ui = ui, controller = controller)
    }
}

@Composable
private fun PocketPlaylistDetailBody(
    ui: RoonUiState,
    controller: RoonController
) {
    val playlist = ui.pocketActivePlaylist
    val canManage = ui.canManagePocketEpisodes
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
        contentPadding = PaddingValues(vertical = 4.dp)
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
                },
                onGoToSeries = if (ep.podcastUuid.isNotBlank()) {
                    {
                        controller.openPocketPodcast(
                            uuid = ep.podcastUuid,
                            title = ep.podcastTitle,
                            imagePath = ep.imagePath.orEmpty()
                        )
                    }
                } else {
                    null
                },
                onPlayNext = if (canManage) {
                    { controller.mutatePocketUpNext(PocketUpNextOp.PLAY_NEXT, ep = ep) }
                } else {
                    null
                },
                onAddToQueue = if (canManage) {
                    { controller.mutatePocketUpNext(PocketUpNextOp.PLAY_LAST, ep = ep) }
                } else {
                    null
                },
                onToggleStar = if (canManage) {
                    { controller.setPocketEpisodeState(ep, starred = !ep.starred) }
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
            .border(0.5.dp, RoonColors.Hairline, RoundedCornerShape(10.dp))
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

        PocketFolderDetailBody(ui = ui, controller = controller)
    }
}

@Composable
private fun PocketFolderDetailBody(
    ui: RoonUiState,
    controller: RoonController
) {
    val folder = ui.pocketActiveFolder
    val folderColor = Color(PocketFolderColors.argb(folder?.color ?: 0, dark = true))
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
        contentPadding = PaddingValues(vertical = 6.dp)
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
    onGoToSeries: (() -> Unit)? = null,
    onPlayNext: (() -> Unit)? = null,
    onAddToQueue: (() -> Unit)? = null,
    onToggleStar: (() -> Unit)? = null,
    upNextIndex: Int = -1,
    upNextTotal: Int = 0,
    onUpNextMoveUp: (() -> Unit)? = null,
    onUpNextMoveDown: (() -> Unit)? = null,
    onUpNextMoveTop: (() -> Unit)? = null,
    onUpNextRemove: (() -> Unit)? = null
) {
    var contextMenuOpen by remember(ep.uuid, upNextIndex) { mutableStateOf(false) }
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
    val progress = if (ep.durationSec > 0 && ep.posSec > 0) {
        (ep.posSec.toFloat() / ep.durationSec).coerceIn(0f, 1f)
    } else 0f
    // Split click grammar: tapping row opens episode details or podcast series; dedicated play button starts playback
    val rowClick = when {
        canManage && onOpenDetail != null -> onOpenDetail
        onGoToSeries != null -> onGoToSeries
        else -> onPlay
    }
    val showUpNextActions = canManage && upNextIndex >= 0 && upNextTotal > 0

    if (contextMenuOpen) {
        val extras = buildList {
            if (canManage && onOpenDetail != null) {
                add(
                    RoonContextMenuAction(
                        label = stringResource(R.string.b9_lists_pocket_episode_notes),
                        icon = TrmIcons.Notes,
                        onClick = onOpenDetail
                    )
                )
            }
            if (showUpNextActions) {
                add(
                    RoonContextMenuAction(
                        label = stringResource(R.string.tabs_pocket_move_top),
                        icon = TrmIcons.VerticalAlignTop,
                        enabled = upNextIndex > 0,
                        onClick = { onUpNextMoveTop?.invoke() }
                    )
                )
                add(
                    RoonContextMenuAction(
                        label = stringResource(R.string.tabs_pocket_move_up),
                        icon = TrmIcons.ArrowUpward,
                        enabled = upNextIndex > 0,
                        onClick = { onUpNextMoveUp?.invoke() }
                    )
                )
                add(
                    RoonContextMenuAction(
                        label = stringResource(R.string.tabs_pocket_move_down),
                        icon = TrmIcons.ArrowDownward,
                        enabled = upNextIndex < upNextTotal - 1,
                        onClick = { onUpNextMoveDown?.invoke() }
                    )
                )
                add(
                    RoonContextMenuAction(
                        label = stringResource(R.string.tabs_pocket_remove_queue),
                        icon = TrmIcons.DeleteOutline,
                        tint = RoonColors.PocketCoral,
                        onClick = { onUpNextRemove?.invoke() }
                    )
                )
            }
        }
        RoonMediaContextSheet(
            title = ep.title,
            subtitle = ep.podcastTitle,
            imagePath = ep.imagePath,
            accentColor = RoonColors.PocketCoral,
            onDismiss = { contextMenuOpen = false },
            onPlayNow = onPlay,
            onPlayNext = onPlayNext,
            onAddToQueue = onAddToQueue,
            onGoToSeries = onGoToSeries,
            isFavorite = ep.starred,
            onToggleFavorite = onToggleStar,
            extraActions = extras
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = rowClick,
                onLongClick = { contextMenuOpen = true }
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = if (progress > 0f) 8.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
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
                                color = RoonColors.PocketCoral.copy(alpha = 0.9f),
                                fontSize = 11.5.sp,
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
                                fontWeight = FontWeight.Medium,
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
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(RoonColors.SurfaceElevated)
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                }
                Text(
                    text = ep.title,
                    color = if (ep.status == 3 || ep.archived) RoonColors.TextSecondary else RoonColors.TextPrimary,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = { contextMenuOpen = true },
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
                    .background(Color(0xFF232730))
                    .clickable(onClick = onPlay),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.PlayArrow,
                    contentDescription = stringResource(R.string.tabs_cd_play),
                    tint = RoonColors.PocketCoral,
                    modifier = Modifier.size(17.dp)
                )
            }
        }
        if (progress > 0f) {
            RoonEditorialProgressBar(
                progress = progress,
                color = RoonColors.PocketCoral,
                trackColor = Color(0xFF232730),
                height = 2.5.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 76.dp, end = 16.dp)
            )
            Spacer(Modifier.height(10.dp))
        }
        HorizontalDivider(
            color = RoonColors.Hairline.copy(alpha = 0.5f),
            thickness = 0.5.dp,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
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

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {
                                controller.closePocketEpisodeDetail()
                                controller.playPocketEpisode(ep)
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = RoonColors.PocketCoral,
                                contentColor = Color(0xFF140B0B)
                            ),
                            contentPadding = PaddingValues(vertical = 10.dp, horizontal = 14.dp)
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
                        if (resolvedPodcastUuid.isNotBlank()) {
                            OutlinedButton(
                                onClick = {
                                    controller.closePocketEpisodeDetail()
                                    controller.openPocketPodcast(
                                        uuid = resolvedPodcastUuid,
                                        title = resolvedPodcastTitle,
                                        imagePath = resolvedImagePath.orEmpty()
                                    )
                                },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, RoonColors.PocketCoral),
                                contentPadding = PaddingValues(vertical = 10.dp, horizontal = 14.dp)
                            ) {
                                Icon(
                                    imageVector = TrmIcons.Podcasts,
                                    contentDescription = null,
                                    tint = RoonColors.PocketCoral,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.b9_lists_action_go_to_series),
                                    color = RoonColors.PocketCoral,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }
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
                    itemsIndexed(chapters, key = { idx, ch -> "ch_${idx}_${ch.startSec}" }) { idx, ch ->
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        controller.closePocketEpisodeDetail()
                                        controller.playPocketEpisodeAt(ep, ch.startSec)
                                    }
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = LyrionFormatters.formatHms(ch.startSec),
                                    color = RoonColors.TextSecondary,
                                    fontSize = 12.5.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                                Spacer(Modifier.width(14.dp))
                                Text(
                                    text = ch.title,
                                    color = RoonColors.TextPrimary,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    tint = RoonColors.PocketCoral,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            if (idx < chapters.lastIndex) {
                                HorizontalDivider(
                                    color = RoonColors.Hairline.copy(alpha = 0.5f),
                                    thickness = 0.5.dp
                                )
                            }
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

