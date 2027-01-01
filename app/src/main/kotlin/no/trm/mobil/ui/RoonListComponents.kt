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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import no.trm.mobil.R
import no.trm.mobil.lyrion.LyrionFormatters
import no.trm.mobil.lyrion.QueueMode

/**
 * Filter pill descriptor used by [RoonCompactFilterBar].
 */
data class RoonFilterPill(
    val id: String,
    val label: String,
    val selected: Boolean,
    val accentColor: Color = RoonColors.Accent,
    val icon: ImageVector? = null,
    val onClick: () -> Unit
)

/**
 * Extra custom action row for [RoonMediaContextSheet].
 */
data class RoonContextMenuAction(
    val label: String,
    val icon: ImageVector,
    val tint: Color = RoonColors.TextPrimary,
    val enabled: Boolean = true,
    val onClick: () -> Unit
)

/**
 * Borderless Roon/TIDAL-style track row with track number or gold active equalizer,
 * crisp typography, optional format badge, duration, and overflow context trigger.
 */
@Composable
fun RoonTrackRow(
    title: String,
    modifier: Modifier = Modifier,
    trackNumber: Int? = null,
    subtitle: String = "",
    durationSec: Int = 0,
    formatBadge: String = "",
    imagePath: String? = null,
    isPlaying: Boolean = false,
    accentColor: Color = RoonColors.RoonGold,
    showDivider: Boolean = true,
    onClick: () -> Unit,
    onMoreClick: (() -> Unit)? = null
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (isPlaying) accentColor.copy(alpha = 0.08f) else Color.Transparent)
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = { onMoreClick?.invoke() }
                )
                .padding(start = 16.dp, end = if (onMoreClick != null) 4.dp else 16.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (imagePath != null) {
                Box(contentAlignment = Alignment.Center) {
                    LyrionArtwork(
                        imagePath = imagePath,
                        fallbackText = title.take(3),
                        modifier = Modifier.size(44.dp),
                        cornerRadiusDp = 5
                    )
                    if (isPlaying) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(Color(0xAA0E1014)),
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
            } else if (trackNumber != null || isPlaying) {
                Box(
                    modifier = Modifier.width(30.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (isPlaying) {
                        Icon(
                            imageVector = TrmIcons.GraphicEq,
                            contentDescription = stringResource(R.string.b9_lists_cd_now_playing),
                            tint = RoonColors.RoonGold,
                            modifier = Modifier.size(18.dp)
                        )
                    } else if (trackNumber != null && trackNumber > 0) {
                        Text(
                            text = trackNumber.toString(),
                            color = RoonColors.TextMuted,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = if (isPlaying) RoonColors.RoonGold else RoonColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = if (isPlaying) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle.isNotBlank() || formatBadge.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (subtitle.isNotBlank()) {
                            Text(
                                text = subtitle,
                                color = RoonColors.TextSecondary,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                        }
                        if (formatBadge.isNotBlank()) {
                            Text(
                                text = formatBadge,
                                color = RoonColors.TextMuted,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            if (durationSec > 0) {
                Spacer(Modifier.width(10.dp))
                Text(
                    text = LyrionFormatters.formatHms(durationSec),
                    color = if (isPlaying) RoonColors.RoonGold else RoonColors.TextMuted,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace
                )
            }

            if (onMoreClick != null) {
                IconButton(
                    onClick = onMoreClick,
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = stringResource(R.string.b9_lists_cd_more_options),
                        tint = RoonColors.TextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
        if (showDivider) {
            HorizontalDivider(
                color = RoonColors.Hairline.copy(alpha = 0.55f),
                thickness = 0.5.dp,
                modifier = Modifier.padding(start = if (imagePath != null) 72.dp else 46.dp, end = 16.dp)
            )
        }
    }
}

/**
 * Unified dark ModalBottomSheet context menu for tracks, albums, episodes, and channels.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoonMediaContextSheet(
    title: String,
    subtitle: String = "",
    imagePath: String? = null,
    accentColor: Color = RoonColors.Accent,
    onDismiss: () -> Unit,
    onPlayNow: (() -> Unit)? = null,
    onPlayNext: (() -> Unit)? = null,
    onAddToQueue: (() -> Unit)? = null,
    onGoToAlbum: (() -> Unit)? = null,
    onGoToArtist: (() -> Unit)? = null,
    goToSeriesLabel: String? = null,
    onGoToSeries: (() -> Unit)? = null,
    onMusicInfo: (() -> Unit)? = null,
    extraActions: List<RoonContextMenuAction> = emptyList()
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
                .navigationBarsPadding()
                .padding(bottom = 16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (imagePath != null) {
                    LyrionArtwork(
                        imagePath = imagePath,
                        fallbackText = title.take(3),
                        modifier = Modifier.size(48.dp),
                        cornerRadiusDp = 6
                    )
                    Spacer(Modifier.width(12.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        color = RoonColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (subtitle.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = subtitle,
                            color = RoonColors.TextSecondary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            HorizontalDivider(color = RoonColors.Hairline, thickness = 1.dp)
            Spacer(Modifier.height(4.dp))

            if (onPlayNow != null) {
                ContextMenuRow(
                    icon = Icons.Default.PlayArrow,
                    label = stringResource(R.string.b9_lists_action_play_now),
                    tint = accentColor,
                    onClick = {
                        onDismiss()
                        onPlayNow()
                    }
                )
            }
            if (onPlayNext != null) {
                ContextMenuRow(
                    icon = TrmIcons.QueuePlayNext,
                    label = stringResource(R.string.b9_lists_action_play_next),
                    onClick = {
                        onDismiss()
                        onPlayNext()
                    }
                )
            }
            if (onAddToQueue != null) {
                ContextMenuRow(
                    icon = TrmIcons.PlaylistAdd,
                    label = stringResource(R.string.b9_lists_action_add_to_queue),
                    onClick = {
                        onDismiss()
                        onAddToQueue()
                    }
                )
            }
            if (onGoToAlbum != null) {
                ContextMenuRow(
                    icon = TrmIcons.Album,
                    label = stringResource(R.string.b9_lists_action_go_to_album),
                    onClick = {
                        onDismiss()
                        onGoToAlbum()
                    }
                )
            }
            if (onGoToArtist != null) {
                ContextMenuRow(
                    icon = TrmIcons.Person,
                    label = stringResource(R.string.b9_lists_action_go_to_artist),
                    onClick = {
                        onDismiss()
                        onGoToArtist()
                    }
                )
            }
            if (onGoToSeries != null) {
                ContextMenuRow(
                    icon = TrmIcons.Podcasts,
                    label = goToSeriesLabel ?: stringResource(R.string.b9_lists_action_go_to_series),
                    onClick = {
                        onDismiss()
                        onGoToSeries()
                    }
                )
            }
            if (onMusicInfo != null) {
                ContextMenuRow(
                    icon = TrmIcons.InfoOutline,
                    label = stringResource(R.string.b9_lists_action_music_info),
                    tint = RoonColors.RoonGold,
                    onClick = {
                        onDismiss()
                        onMusicInfo()
                    }
                )
            }
            for (extra in extraActions) {
                ContextMenuRow(
                    icon = extra.icon,
                    label = extra.label,
                    tint = extra.tint,
                    enabled = extra.enabled,
                    onClick = {
                        onDismiss()
                        extra.onClick()
                    }
                )
            }
        }
    }
}

@Composable
private fun ContextMenuRow(
    icon: ImageVector,
    label: String,
    tint: Color = RoonColors.TextPrimary,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val resolvedTint = if (enabled) tint else RoonColors.TextMuted
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = resolvedTint,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(14.dp))
        Text(
            text = label,
            color = if (enabled) RoonColors.TextPrimary else RoonColors.TextMuted,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Compact 1-row filter pill strip with an inline expandable search bar so lists maximize vertical space.
 */
@Composable
fun RoonCompactFilterBar(
    pills: List<RoonFilterPill>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    searchPlaceholder: String,
    onSearchSubmit: () -> Unit,
    onSearchClear: () -> Unit,
    accentColor: Color = RoonColors.Accent,
    showSearchButton: Boolean = true,
    trailingChip: (@Composable () -> Unit)? = null
) {
    var searchExpanded by remember(searchQuery.isNotEmpty()) { mutableStateOf(searchQuery.isNotEmpty()) }

    if (searchExpanded && showSearchButton) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    if (searchQuery.isNotEmpty()) {
                        onSearchClear()
                    }
                    searchExpanded = false
                },
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.b9_lists_cd_close_search),
                    tint = RoonColors.TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                modifier = Modifier.weight(1f),
                placeholder = {
                    Text(
                        text = searchPlaceholder,
                        fontSize = 13.sp,
                        color = RoonColors.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                singleLine = true,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = onSearchClear) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = stringResource(R.string.tabs_cd_clear),
                                tint = RoonColors.TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearchSubmit() }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = RoonColors.Surface,
                    unfocusedContainerColor = RoonColors.Surface,
                    focusedBorderColor = accentColor,
                    unfocusedBorderColor = RoonColors.Hairline,
                    focusedTextColor = RoonColors.TextPrimary,
                    unfocusedTextColor = RoonColors.TextPrimary
                ),
                shape = RoundedCornerShape(10.dp)
            )
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LazyRow(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(pills, key = { it.id }) { pill ->
                    val bgColor = if (pill.selected) pill.accentColor else RoonColors.Surface
                    val borderColor = if (pill.selected) pill.accentColor else RoonColors.Hairline
                    val fgColor = if (pill.selected) Color(0xFF0E1014) else RoonColors.TextPrimary
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(bgColor)
                            .border(1.dp, borderColor, RoundedCornerShape(999.dp))
                            .clickable(onClick = pill.onClick)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (pill.icon != null) {
                            Icon(
                                imageVector = pill.icon,
                                contentDescription = null,
                                tint = if (pill.selected) Color(0xFF0E1014) else pill.accentColor,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Text(
                            text = pill.label,
                            color = fgColor,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
                if (trailingChip != null) {
                    item(key = "trailing_chip") {
                        trailingChip()
                    }
                }
            }
            if (showSearchButton) {
                Box(
                    modifier = Modifier
                        .padding(end = 12.dp)
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(RoonColors.Surface)
                        .border(1.dp, RoonColors.Hairline, CircleShape)
                        .clickable { searchExpanded = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = stringResource(R.string.b9_lists_cd_search),
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

/**
 * Shared search input field for sub-views that keep an inline search box.
 */
@Composable
internal fun ServiceSearchBar(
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
        placeholder = {
            Text(
                placeholder,
                fontSize = 13.sp,
                color = RoonColors.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        singleLine = true,
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = RoonColors.TextSecondary) },
        trailingIcon = {
            if (value.isNotEmpty()) {
                IconButton(onClick = onClear) {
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

/**
 * Shared queue dropdown menu: Play, Play next, Add to queue.
 */
@Composable
internal fun QueueMenu(expanded: Boolean, onDismiss: () -> Unit, onPick: (QueueMode) -> Unit) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        for (mode in QueueMode.entries) {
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
