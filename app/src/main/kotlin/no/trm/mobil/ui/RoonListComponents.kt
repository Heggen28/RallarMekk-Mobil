@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package no.trm.mobil.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import no.trm.mobil.R
import no.trm.mobil.lyrion.LyrionFormatters
import no.trm.mobil.lyrion.QueueMode

internal val RoonContextSheetBg = Color(0xFF16181E)

/**
 * Filter item descriptor used by [RoonCompactFilterBar].
 * When [showDot] is true, renders a subtle colored accent dot before the text trigger
 * (e.g. "• TIDAL", "• Spotify", "• YouTube Music") instead of a plain text tab.
 */
data class RoonFilterPill(
    val id: String,
    val label: String,
    val selected: Boolean,
    val accentColor: Color = RoonColors.Accent,
    val icon: ImageVector? = null,
    val showDot: Boolean = false,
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
 * One line that is drawn smaller, down to 60 %, instead of being cut when the name is too long for
 * its button. The text keeps its normal size wherever there is room.
 */
@Composable
internal fun RoonFitLineText(
    text: String,
    color: Color,
    fontSize: TextUnit,
    fontWeight: FontWeight,
    modifier: Modifier = Modifier,
    textAlign: TextAlign? = null
) {
    val measurer = rememberTextMeasurer()
    val style = LocalTextStyle.current.merge(TextStyle(fontSize = fontSize, fontWeight = fontWeight))
    BoxWithConstraints(modifier = modifier) {
        val room = constraints.maxWidth
        val density = LocalDensity.current
        val fitted = remember(text, style, room, density) {
            var size = style.fontSize
            while (size.value > fontSize.value * 0.6f &&
                measurer.measure(text, style.copy(fontSize = size), softWrap = false, maxLines = 1).size.width > room
            ) {
                size = (size.value - 0.5f).sp
            }
            size
        }
        Text(
            text = text,
            color = color,
            fontSize = fitted,
            fontWeight = fontWeight,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = textAlign
        )
    }
}

/**
 * Gapless thin editorial progress line used beneath NRK live channels, audiobooks, and podcast rows.
 */
@Composable
internal fun RoonEditorialProgressBar(
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier,
    trackColor: Color = Color(0xFF232730),
    height: Dp = 3.dp
) {
    val clamped = progress.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(99.dp))
            .background(trackColor)
    ) {
        if (clamped > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(clamped)
                    .clip(RoundedCornerShape(99.dp))
                    .background(color)
            )
        }
    }
}

/**
 * Crisp borderless editorial track row on matte graphite with "1." numbering or warm gold
 * active equalizer bars, subtle "FLAC 24/96" micro-label, duration, and whisper-quiet 0.5.dp hairline.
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
                .background(if (isPlaying) accentColor.copy(alpha = 0.04f) else Color.Transparent)
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = { onMoreClick?.invoke() }
                )
                .padding(
                    start = 16.dp,
                    end = if (onMoreClick != null) 4.dp else 16.dp,
                    top = 11.dp,
                    bottom = 11.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (imagePath != null) {
                Box(contentAlignment = Alignment.Center) {
                    LyrionArtwork(
                        imagePath = imagePath,
                        fallbackText = title.take(3),
                        modifier = Modifier.size(44.dp),
                        cornerRadiusDp = 6
                    )
                    if (isPlaying) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xAA0D0E11)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = TrmIcons.GraphicEq,
                                contentDescription = stringResource(R.string.b9_lists_cd_now_playing),
                                tint = RoonColors.RoonGold,
                                modifier = Modifier.size(18.dp)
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
                            modifier = Modifier.size(17.dp)
                        )
                    } else if (trackNumber != null && trackNumber > 0) {
                        Text(
                            text = "${trackNumber}.",
                            color = RoonColors.TextSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Normal,
                            maxLines = 1
                        )
                    }
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = if (isPlaying) RoonColors.RoonGold else RoonColors.TextPrimary,
                    fontSize = 14.5.sp,
                    fontWeight = if (isPlaying) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle.isNotBlank() || formatBadge.isNotBlank()) {
                    Spacer(Modifier.height(3.dp))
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
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(RoonColors.SurfaceElevated)
                                    .padding(horizontal = 5.dp, vertical = 1.5.dp)
                            ) {
                                Text(
                                    text = formatBadge,
                                    color = RoonColors.TextSecondary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium,
                                    letterSpacing = 0.2.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            if (durationSec > 0) {
                Spacer(Modifier.width(10.dp))
                Text(
                    text = LyrionFormatters.formatHms(durationSec),
                    color = if (isPlaying) RoonColors.RoonGold else RoonColors.TextSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Normal
                )
            }

            if (onMoreClick != null) {
                IconButton(
                    onClick = onMoreClick,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = stringResource(R.string.b9_lists_cd_more_options),
                        tint = RoonColors.TextMuted.copy(alpha = 0.8f),
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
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

/**
 * Matte #16181E ModalBottomSheet context menu with 48.dp rounded cover, bold title/artist header,
 * subtle hairline divider, and spacious left-aligned icon + label rows.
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
    isFavorite: Boolean = false,
    onToggleFavorite: (() -> Unit)? = null,
    extraActions: List<RoonContextMenuAction> = emptyList()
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
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (imagePath != null) {
                    LyrionArtwork(
                        imagePath = imagePath,
                        fallbackText = title.take(3),
                        modifier = Modifier.size(48.dp),
                        cornerRadiusDp = 6
                    )
                    Spacer(Modifier.width(14.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        color = RoonColors.TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (subtitle.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = subtitle,
                            color = RoonColors.TextSecondary,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            HorizontalDivider(
                color = RoonColors.Hairline.copy(alpha = 0.85f),
                thickness = 0.5.dp,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
            Spacer(Modifier.height(6.dp))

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
                    onClick = {
                        onDismiss()
                        onMusicInfo()
                    }
                )
            }
            if (onToggleFavorite != null) {
                ContextMenuRow(
                    icon = if (isFavorite) TrmIcons.Favorite else TrmIcons.FavoriteBorder,
                    label = stringResource(
                        if (isFavorite) R.string.b9_lists_action_remove_from_favorites
                        else R.string.b9_lists_action_add_to_favorites
                    ),
                    tint = if (isFavorite) RoonColors.RoonGold else RoonColors.TextSecondary,
                    onClick = {
                        onDismiss()
                        onToggleFavorite()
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
    tint: Color = RoonColors.TextSecondary,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val resolvedTint = if (enabled) tint else RoonColors.TextMuted
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = resolvedTint,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(16.dp))
        Text(
            text = label,
            color = if (enabled) RoonColors.TextPrimary else RoonColors.TextMuted,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Sleek minimal editorial filter bar: borderless clean text tabs separated by subtle vertical
 * hairlines ("Album | Artister"), dot-accented service triggers ("• TIDAL", "• Spotify",
 * "• YouTube Music"), and a clean search icon that smoothly expands inline.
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
    var requestKeyboardOnExpand by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }

    Column(modifier = Modifier.fillMaxWidth()) {
        AnimatedContent(
            targetState = searchExpanded && showSearchButton,
            transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(110)) },
            label = "roonEditorialFilterSearch"
        ) { expanded ->
            if (expanded) {
                LaunchedEffect(requestKeyboardOnExpand) {
                    if (requestKeyboardOnExpand) {
                        runCatching { focusRequester.requestFocus() }
                        requestKeyboardOnExpand = false
                    }
                }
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
                            requestKeyboardOnExpand = false
                            searchExpanded = false
                        },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.b9_lists_cd_close_search),
                            tint = RoonColors.TextSecondary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(RoonColors.Surface)
                            .border(0.5.dp, RoonColors.Hairline, RoundedCornerShape(9.dp))
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = if (accentColor == RoonColors.Accent) RoonColors.RoonGold else accentColor,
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
                                cursorBrush = SolidColor(
                                    if (accentColor == RoonColors.Accent) RoonColors.RoonGold else accentColor
                                ),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { onSearchSubmit() }),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(focusRequester)
                            )
                        }
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = onSearchClear,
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
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LazyRow(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(start = 16.dp, end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        itemsIndexed(pills, key = { _, p -> p.id }) { index, pill ->
                            if (index > 0) {
                                val prev = pills[index - 1]
                                if (!pill.showDot && !prev.showDot) {
                                    Box(
                                        modifier = Modifier
                                            .padding(horizontal = 10.dp)
                                            .width(1.dp)
                                            .height(12.dp)
                                            .background(RoonColors.Hairline)
                                    )
                                } else {
                                    Spacer(Modifier.width(14.dp))
                                }
                            }
                            val isGoldNeutral = pill.accentColor == RoonColors.Accent ||
                                pill.accentColor == RoonColors.RoonGold
                            val fgColor = when {
                                pill.selected && pill.showDot -> RoonColors.TextPrimary
                                pill.selected && isGoldNeutral -> RoonColors.RoonGold
                                pill.selected -> RoonColors.TextPrimary
                                pill.showDot -> RoonColors.TextSecondary
                                else -> RoonColors.TextSecondary.copy(alpha = 0.82f)
                            }
                            val showBottomBar = pill.selected && (!isGoldNeutral || pill.showDot)
                            Column(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable(onClick = pill.onClick)
                                    .padding(horizontal = 2.dp, vertical = 7.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    if (pill.showDot) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (pill.selected) pill.accentColor
                                                    else pill.accentColor.copy(alpha = 0.78f)
                                                )
                                        )
                                    } else if (pill.icon != null) {
                                        Icon(
                                            imageVector = pill.icon,
                                            contentDescription = null,
                                            tint = if (pill.selected) pill.accentColor else RoonColors.TextSecondary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                    Text(
                                        text = pill.label,
                                        color = fgColor,
                                        fontSize = 13.sp,
                                        fontWeight = if (pill.selected) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                                if (showBottomBar) {
                                    Spacer(Modifier.height(2.dp))
                                    Box(
                                        modifier = Modifier
                                            .width(18.dp)
                                            .height(1.5.dp)
                                            .clip(RoundedCornerShape(99.dp))
                                            .background(pill.accentColor)
                                    )
                                }
                            }
                        }
                        if (trailingChip != null) {
                            item(key = "trailing_chip") {
                                trailingChip()
                            }
                        }
                    }
                    if (showSearchButton) {
                        IconButton(
                            onClick = {
                                requestKeyboardOnExpand = true
                                searchExpanded = true
                            },
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = stringResource(R.string.b9_lists_cd_search),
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
            thickness = 0.5.dp
        )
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
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        containerColor = RoonContextSheetBg
    ) {
        for (mode in QueueMode.entries) {
            DropdownMenuItem(
                text = { Text(stringResource(mode.labelRes), color = RoonColors.TextPrimary) },
                onClick = {
                    onDismiss()
                    onPick(mode)
                }
            )
        }
    }
}
