package no.trm.mobil.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridItemInfo
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LocalPinnableContainer
import androidx.compose.ui.layout.PinnableContainer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toOffset
import androidx.compose.ui.zIndex
import no.trm.mobil.lyrion.PocketSubscription

/** The order the person has given the podcast tiles. */
object PocketPodcastOrder {

    /**
     * Sorts [podcasts] by [saved] uuids. Podcasts without a saved place come last, in the order they came,
     * so that a new podcast never pushes the placed tiles around.
     */
    fun apply(podcasts: List<PocketSubscription>, saved: List<String>): List<PocketSubscription> {
        if (saved.isEmpty()) return applyAccountOrder(podcasts)
        val rank = HashMap<String, Int>(saved.size * 2)
        saved.forEachIndexed { i, uuid -> rank.putIfAbsent(uuid, i) }
        return podcasts.sortedBy { rank[it.uuid] ?: Int.MAX_VALUE }
    }

    /** The order from the Pocket Casts app, when the person has dragged the podcasts there. */
    private fun applyAccountOrder(podcasts: List<PocketSubscription>): List<PocketSubscription> {
        if (podcasts.mapNotNullTo(HashSet()) { it.sortPosition }.size < 2) return podcasts
        return podcasts.sortedBy { it.sortPosition ?: Int.MAX_VALUE }
    }

    /** Moves [uuid] to the place that [target] has now. Everything between them shifts one step. */
    fun move(order: List<String>, uuid: String, target: String): List<String> {
        val from = order.indexOf(uuid)
        val to = order.indexOf(target)
        if (from < 0 || to < 0 || from == to) return order
        return order.toMutableList().apply { add(to, removeAt(from)) }
    }
}

private const val TILE_KEY_PREFIX = "pod_"
private const val EDGE_SCROLL_DP_PER_SECOND = 1400f

/** Keeps track of the tile under the finger. Positions are in the viewport of the grid. */
private class PodcastTileDragState(val grid: LazyGridState) {
    var draggedUuid by mutableStateOf<String?>(null)
        private set
    private var startOffset = Offset.Zero
    private var dragged by mutableStateOf(Offset.Zero)
    private var pin: PinnableContainer.PinnedHandle? = null

    /** The uuids on the screen, in order, and what to do when a tile gets a new place. */
    var order: List<String> = emptyList()
    var onOrderChange: (List<String>) -> Unit = {}

    private val draggedItem: LazyGridItemInfo?
        get() = draggedUuid?.let { uuid ->
            grid.layoutInfo.visibleItemsInfo.firstOrNull { it.key == TILE_KEY_PREFIX + uuid }
        }

    /** How far the tile is drawn from its place in the grid. */
    val translation: Offset
        get() = draggedItem?.let { startOffset + dragged - it.offset.toOffset() } ?: Offset.Zero

    fun start(uuid: String, container: PinnableContainer?): Boolean {
        val item = grid.layoutInfo.visibleItemsInfo.firstOrNull { it.key == TILE_KEY_PREFIX + uuid } ?: return false
        pin?.release()
        // Keeps the tile, and with it the gesture, alive while the grid scrolls.
        pin = container?.pin()
        startOffset = item.offset.toOffset()
        dragged = Offset.Zero
        draggedUuid = uuid
        return true
    }

    fun dragBy(delta: Offset) {
        if (draggedUuid == null) return
        dragged += delta
        moveToTarget()
    }

    fun end() {
        draggedUuid = null
        dragged = Offset.Zero
        pin?.release()
        pin = null
    }

    fun moveToTarget() {
        val uuid = draggedUuid ?: return
        val own = draggedItem
        val visible = grid.layoutInfo.visibleItemsInfo
        val anchor = visible.firstOrNull { it.tileUuid() != null } ?: return
        // Wait for the grid to show the last move. Otherwise the tile jumps back and forth.
        val anchorPlace = order.indexOf(anchor.tileUuid())
        if (own != null && own.index - anchor.index != order.indexOf(uuid) - anchorPlace) return
        val size = (own ?: anchor).size
        val center = startOffset + dragged + Offset(size.width / 2f, size.height / 2f)
        val target = visible.firstOrNull {
            val other = it.tileUuid()
            other != null && other != uuid &&
                center.x >= it.offset.x && center.x < it.offset.x + it.size.width &&
                center.y >= it.offset.y && center.y < it.offset.y + it.size.height
        }?.tileUuid() ?: return
        val next = PocketPodcastOrder.move(order, uuid, target)
        if (next == order) return
        order = next
        // The grid follows its first tile. Stay in place when that is the one that moves.
        grid.requestScrollToItem(grid.firstVisibleItemIndex, grid.firstVisibleItemScrollOffset)
        onOrderChange(next)
    }

    /** Pixels to scroll this frame because the tile is held at the top or the bottom edge. */
    fun edgeScroll(maxStep: Float): Float {
        if (draggedUuid == null) return 0f
        val info = grid.layoutInfo
        val height = (draggedItem ?: info.visibleItemsInfo.firstOrNull { it.tileUuid() != null })?.size?.height ?: return 0f
        val top = startOffset.y + dragged.y
        val bottom = top + height
        val over = when {
            top < info.viewportStartOffset -> top - info.viewportStartOffset
            bottom > info.viewportEndOffset -> bottom - info.viewportEndOffset
            else -> return 0f
        }
        return (over / height).coerceIn(-1f, 1f) * maxStep
    }

    private fun LazyGridItemInfo.tileUuid(): String? =
        (key as? String)?.takeIf { it.startsWith(TILE_KEY_PREFIX) }?.removePrefix(TILE_KEY_PREFIX)
}

/**
 * Podcast covers, three in a row. Hold a tile and drag it to give it a new place, as in the Pocket Casts app.
 * [onSaveOrder] gets all uuids in the new order when the tile is released. [header] items use the full width.
 */
@Composable
internal fun PocketPodcastGrid(
    podcasts: List<PocketSubscription>,
    savedOrder: List<String>,
    onOpen: (PocketSubscription) -> Unit,
    onSaveOrder: (List<String>) -> Unit,
    modifier: Modifier = Modifier,
    gridState: LazyGridState = rememberLazyGridState(),
    header: LazyGridScope.() -> Unit = {}
) {
    var order by remember(savedOrder) { mutableStateOf(savedOrder) }
    val shown = remember(podcasts, order) { PocketPodcastOrder.apply(podcasts, order).distinctBy { it.uuid } }
    val drag = remember(gridState) { PodcastTileDragState(gridState) }
    drag.order = shown.map { it.uuid }
    drag.onOrderChange = { order = it }
    val saveOrder by rememberUpdatedState(onSaveOrder)
    val density = LocalDensity.current.density

    val draggedUuid = drag.draggedUuid
    LaunchedEffect(draggedUuid) {
        if (draggedUuid == null) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val seconds = ((now - last) / 1_000_000_000f).coerceAtMost(0.05f)
            last = now
            val step = drag.edgeScroll(maxStep = EDGE_SCROLL_DP_PER_SECOND * density * seconds)
            if (step != 0f && gridState.scrollBy(step) != 0f) drag.moveToTarget()
        }
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        state = gridState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        header()
        items(shown, key = { TILE_KEY_PREFIX + it.uuid }, contentType = { "podcast" }) { sub ->
            PodcastTile(
                sub = sub,
                drag = drag,
                onOpen = { onOpen(sub) },
                onDropped = { if (order != savedOrder) saveOrder(drag.order) }
            )
        }
    }
}

@Composable
private fun LazyGridItemScope.PodcastTile(
    sub: PocketSubscription,
    drag: PodcastTileDragState,
    onOpen: () -> Unit,
    onDropped: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val pinnable = LocalPinnableContainer.current
    val dropped by rememberUpdatedState(onDropped)
    val isDragged = drag.draggedUuid == sub.uuid

    DisposableEffect(drag, sub.uuid) {
        onDispose { if (drag.draggedUuid == sub.uuid) drag.end() }
    }

    Column(
        modifier = Modifier
            .zIndex(if (isDragged) 1f else 0f)
            .animateItem(
                fadeInSpec = null,
                placementSpec = if (isDragged) {
                    null
                } else {
                    spring(
                        stiffness = Spring.StiffnessMediumLow,
                        visibilityThreshold = IntOffset.VisibilityThreshold
                    )
                },
                fadeOutSpec = null
            )
            .clickable(onClick = onOpen)
            // Inside clickable, so that it gets the touch first: a held tile must not open the podcast when released.
            .pointerInput(drag, sub.uuid) {
                detectDragGesturesAfterLongPress(
                    onDragStart = {
                        if (drag.start(sub.uuid, pinnable)) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                    },
                    onDrag = { change, amount ->
                        change.consume()
                        drag.dragBy(amount)
                    },
                    onDragEnd = {
                        drag.end()
                        dropped()
                    },
                    onDragCancel = {
                        drag.end()
                        dropped()
                    }
                )
            }
            .graphicsLayer {
                if (drag.draggedUuid == sub.uuid) {
                    val offset = drag.translation
                    translationX = offset.x
                    translationY = offset.y
                    scaleX = 1.06f
                    scaleY = 1.06f
                    alpha = 0.94f
                }
            }
    ) {
        Box {
            LyrionArtwork(
                imagePath = sub.imagePath,
                fallbackText = sub.title,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f),
                cornerRadiusDp = 8
            )
            if (sub.serviceName.isNotEmpty()) {
                Text(
                    text = sub.serviceName,
                    color = Color.White,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(5.dp)
                        .background(Color.Black.copy(alpha = 0.62f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                )
            }
        }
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
