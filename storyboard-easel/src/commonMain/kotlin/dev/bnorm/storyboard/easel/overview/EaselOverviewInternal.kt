package dev.bnorm.storyboard.easel.overview

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.HorizontalScrollbar
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isMetaPressed
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import kotlin.math.exp
import kotlin.math.roundToInt
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.*
import dev.bnorm.storyboard.Frame
import dev.bnorm.storyboard.Storyboard
import dev.bnorm.storyboard.easel.Animatic
import dev.bnorm.storyboard.easel.SceneMode
import dev.bnorm.storyboard.easel.ScenePreview
import dev.bnorm.storyboard.easel.internal.requestFocus
import dev.bnorm.storyboard.easel.rememberSharedContentState
import dev.bnorm.storyboard.easel.sharedElement

// TODO keep assistant up-to-date?
// TODO disable assistant navigation while in overview?
@Composable
context(_: AnimatedVisibilityScope, _: SharedTransitionScope)
internal fun EaselOverviewInternal(
    animatic: Animatic,
    overviewState: OverviewState,
    isVisible: Boolean,
    onExitOverview: (Storyboard.Index) -> Unit,
    modifier: Modifier = Modifier,
) {
    fun onClick(columnIndex: Int, itemIndex: Int, item: OverviewState.StateItem<*>) {
        if (item == overviewState.currentItem) {
            onExitOverview(item.index)
        }
        overviewState.jumpTo(columnIndex, itemIndex)
    }

    BoxWithConstraints(
        modifier = modifier
            .onOverviewNavigation(overviewState, onExitOverview)
            .overviewZoom(overviewState)
    ) {
        val viewSize = DpSize(maxWidth, maxHeight)

        // Zoom scales the real layout size so scrolling, centering, and hit testing stay correct.
        val itemSize = calculateItemSize(
            viewSize = viewSize,
            itemSize = animatic.storyboard.format.size
        ) * overviewState.zoom

        // Desktop trackpad pinch arrives through a platform gesture API, not pointer events.
        // Anchored at the pointer so pinch zooms where the mouse is.
        PinchZoomEffect { overviewState.zoomBy(it, anchor = overviewState.pointerPosition) }

        val hState = rememberOverviewSceneScroll(viewSize, itemSize, overviewState)

        LazyRow(
            state = hState,
            modifier = Modifier.fillMaxSize(),
        ) {
            itemsIndexed(overviewState.columns) { columnIndex, column ->
                val isCurrentColumn = columnIndex == overviewState.currentColumnIndex
                val verticalPaddingDp = (maxHeight - itemSize.height).coerceAtLeast(0.dp) / 2
                val vState = rememberOverviewStateScroll(itemSize, column)

                with(LocalDensity.current) {
                    vState.KeepAnchorOnResize(
                        itemPx = itemSize.height.toPx(),
                        leadingPaddingPx = verticalPaddingDp.toPx(),
                        anchorPx = overviewState.zoomAnchor?.y ?: (maxHeight.toPx() / 2),
                    )
                }

                // TODO how to keep the user from scrolling to a start or end frame?
                //  - invisible padding item with different content padding?
                Box {
                    OverviewLazyColumn(
                        state = vState,
                        storyboard = animatic.storyboard,
                        column = column,
                        isVisible = isVisible,
                        verticalPaddingDp = verticalPaddingDp,
                        itemSize = itemSize,
                        isCurrentColumn = isCurrentColumn,
                        onClick = { itemIndex, item ->
                            onClick(
                                columnIndex = columnIndex,
                                itemIndex = itemIndex,
                                item = item
                            )
                        },
                    )

                    // Overlaid so the header does not shift the column's vertical centering.
                    ColumnHeader(
                        title = column.scene.title,
                        subtitle = column.subtitle,
                        // Select the column's first frame. Empty columns have nothing to select.
                        onClick = {
                            if (column.items.isNotEmpty()) {
                                overviewState.jumpTo(columnIndex, 0)
                            }
                        },
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .width(itemSize.width)
                            .padding(top = 16.dp, start = 8.dp, end = 8.dp),
                    )
                }
            }
        }

        val currentIndex = overviewState.currentItem.index
        val currentColumn = overviewState.columns[overviewState.currentColumnIndex]
        // Global slide number, matching the column header ranges, then the scene,frame index.
        val currentSlide = currentColumn.firstSlide + currentColumn.currentItemIndex
        Surface(
            modifier = Modifier.align(Alignment.BottomStart).alpha(0.75f).padding(32.dp),
            elevation = 4.dp,
            shape = RoundedCornerShape(8.dp),
        ) {
            Text(
                text = "$currentSlide · $currentIndex",
                style = MaterialTheme.typography.h6,
                modifier = Modifier.padding(8.dp),
            )
        }

        LaunchedEffect(currentIndex) {
            animatic.jumpTo(currentIndex)
        }

        HorizontalScrollbar(
            adapter = rememberScrollbarAdapter(hState),
            modifier = Modifier.fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(bottom = 8.dp)
        )
    }
}

/**
 * Header for a scene column. Shows the scene [title] if set and the slide-range [subtitle].
 * Draws nothing when both are null. Clicking it calls [onClick].
 */
@Composable
private fun ColumnHeader(
    title: String?,
    subtitle: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (title == null && subtitle == null) {
        return
    }
    Surface(
        modifier = modifier.alpha(0.75f),
        elevation = 4.dp,
        shape = RoundedCornerShape(8.dp),
    ) {
        // Clickable inside the Surface so its shape clips the ripple.
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .pointerHoverIcon(PointerIcon.Hand)
                .clickable(onClick = onClick)
                .padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            if (title != null) {
                Text(title, style = MaterialTheme.typography.subtitle1, textAlign = TextAlign.Center, maxLines = 1)
            }
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.caption, maxLines = 1)
            }
        }
    }
}

/**
 * Updates [OverviewState.zoom] from multi-pointer pinch and Ctrl/Cmd + scroll, and records the
 * pointer position for platform pinch gestures. Ctrl/Cmd + scroll zooms around the view center.
 * Multi-pointer pinch zooms around the pointers' centroid.
 *
 * Runs on [PointerEventPass.Initial] so zoom events are consumed before the lazy lists scroll.
 * Browsers report trackpad pinch as Ctrl + wheel, so the scroll branch also covers pinch on web.
 * Single-pointer drags and plain scrolls pass through to keep panning unchanged.
 */
private fun Modifier.overviewZoom(overview: OverviewState): Modifier = pointerInput(overview) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            event.changes.firstOrNull()?.let { overview.pointerPosition = it.position }
            if (event.type == PointerEventType.Scroll) {
                val modifiers = event.keyboardModifiers
                if (modifiers.isCtrlPressed || modifiers.isMetaPressed) {
                    val deltaY = event.changes.sumOf { it.scrollDelta.y.toDouble() }.toFloat()
                    // Scroll down (positive delta) zooms out.
                    overview.zoomBy(exp(-deltaY * 0.1f))
                    event.changes.forEach { it.consume() }
                }
            } else if (event.changes.count { it.pressed } >= 2) {
                val zoomChange = event.calculateZoom()
                if (zoomChange != 1f) {
                    overview.zoomBy(zoomChange, anchor = event.calculateCentroid())
                }
                event.changes.forEach { it.consume() }
            }
        }
    }
}

@Composable
private fun rememberOverviewSceneScroll(
    viewSize: DpSize,
    itemSize: DpSize,
    overview: OverviewState,
): LazyListState {
    val horizontalPaddingDp = (viewSize.width - itemSize.width).coerceAtLeast(0.dp) / 2
    val horizontalScrollOffset = with(LocalDensity.current) { horizontalPaddingDp.toPx() }

    val hIndex = overview.currentColumnIndex
    val hState = rememberLazyListState(hIndex, -horizontalScrollOffset.toInt())
    // Only re-center when the selected column changes. Size changes (zoom, window resize)
    // keep the zoom anchor fixed through KeepAnchorOnResize instead.
    val currentOffset by rememberUpdatedState(horizontalScrollOffset)
    LaunchedEffect(hIndex) {
        hState.animateScrollToItem(hIndex, -currentOffset.toInt())
    }

    with(LocalDensity.current) {
        hState.KeepAnchorOnResize(
            itemPx = itemSize.width.toPx(),
            leadingPaddingPx = 0f,
            anchorPx = overview.zoomAnchor?.x ?: (viewSize.width.toPx() / 2),
        )
    }

    return hState
}

@Composable
private fun rememberOverviewStateScroll(
    itemSize: DpSize,
    column: OverviewState.SceneColumn<*>,
): LazyListState {
    val verticalScrollOffset = when (column.items.isEmpty()) {
        true -> with(LocalDensity.current) { itemSize.height.toPx() / 2 }
        false -> 0
    }

    val vIndex = column.currentItemIndex + if (column.start) 1 else 0
    val vState = rememberLazyListState(vIndex, -verticalScrollOffset.toInt())
    
    // Only re-center when the selected item changes. Zoom is handled by KeepAnchorOnResize.
    val currentOffset by rememberUpdatedState(verticalScrollOffset)
    LaunchedEffect(vIndex) {
        vState.animateScrollToItem(vIndex, -currentOffset.toInt())
    }

    return vState
}

/**
 * Keeps the content under [anchorPx] fixed when the uniform item size changes, such as on zoom.
 *
 * [itemPx] is the size of every item along the scroll axis. [leadingPaddingPx] is the list's
 * content padding before the first item, which may change with the item size. [anchorPx] is the
 * viewport position, measured from the viewport start, that stays fixed. The scroll is adjusted
 * in a [SideEffect] with [LazyListState.requestScrollToItem], so it applies in the same frame as
 * the new item size.
 */
@Composable
private fun LazyListState.KeepAnchorOnResize(itemPx: Float, leadingPaddingPx: Float, anchorPx: Float) {
    val previous = remember { floatArrayOf(itemPx, leadingPaddingPx) }
    SideEffect {
        val oldItemPx = previous[0]
        val oldPaddingPx = previous[1]
        if (oldItemPx != itemPx && oldItemPx > 0f && itemPx > 0f) {
            // Anchor position in item space (items laid end to end, padding excluded).
            val anchor = firstVisibleItemIndex * oldItemPx + firstVisibleItemScrollOffset + anchorPx - oldPaddingPx
            val start = (anchor * (itemPx / oldItemPx) - (anchorPx - leadingPaddingPx)).coerceAtLeast(0f)
            val index = (start / itemPx).toInt()
            requestScrollToItem(index, (start - index * itemPx).roundToInt())
        }
        previous[0] = itemPx
        previous[1] = leadingPaddingPx
    }
}

@Composable
context(_: AnimatedVisibilityScope, _: SharedTransitionScope)
private fun OverviewLazyColumn(
    state: LazyListState,
    storyboard: Storyboard,
    column: OverviewState.SceneColumn<*>,
    isVisible: Boolean,
    verticalPaddingDp: Dp,
    itemSize: DpSize,
    isCurrentColumn: Boolean,
    onClick: (Int, OverviewState.StateItem<*>) -> Unit,
) {
    LazyColumn(
        state = state,
        userScrollEnabled = column.items.size > 1,
        contentPadding = PaddingValues(vertical = verticalPaddingDp),
        modifier = Modifier.fillMaxHeight()
    ) {
        if (column.start) {
            item("start") {
                Item(itemSize) {
                    ScenePreview(
                        storyboard = storyboard,
                        scene = column.scene,
                        frame = Frame.Start,
                        modifier = Modifier.alpha(0.5f),
                    )
                }
            }
        }

        itemsIndexed(column.items) { itemIndex, item ->
            val isCurrentIndex = isCurrentColumn && column.currentItemIndex == itemIndex
            val currentColor by animateColorAsState(
                when {
                    isCurrentIndex -> MaterialTheme.colors.secondary
                    else -> Color.Transparent
                }
            )

            Item(
                size = itemSize,
                borderColor = currentColor,
                onClick = { onClick(itemIndex, item) }
            ) {
                ScenePreview(
                    storyboard = storyboard,
                    index = item.index,
                    modifier = when (isCurrentIndex) {
                        false -> Modifier
                        true -> Modifier.sharedElement(rememberSharedContentState(OverviewCurrentItemKey))
                    },
                    sceneMode = if (isVisible && isCurrentIndex) SceneMode.Story else SceneMode.Preview,
                )
            }
        }

        if (column.end) {
            item("end") {
                Item(itemSize) {
                    ScenePreview(
                        storyboard = storyboard,
                        scene = column.scene,
                        frame = Frame.End,
                        modifier = Modifier.alpha(0.5f),
                    )
                }
            }
        }
    }
}

@Composable
private fun Item(
    size: DpSize,
    borderColor: Color = Color.Transparent,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Box(
        Modifier
            .size(size)
            // !!! Make sure this padding is set in the default parameter of `toItemSize` !!!
            .padding(4.dp)
            .border(2.dp, borderColor, RoundedCornerShape(6.dp))
            .padding(4.dp)
    ) {
        content()

        // Cover the scene content with a clickable modifier
        // to disable interaction while in overview.
        Box(
            modifier = Modifier.fillMaxSize()
                .pointerHoverIcon(if (onClick != null) PointerIcon.Hand else PointerIcon.Default)
                .clickable(
                    interactionSource = null, indication = null, // disable ripple effect
                    onClick = { onClick?.invoke() }
                )
        )
    }
}

private fun calculateItemSize(
    viewSize: DpSize,
    itemSize: IntSize,
    scale: Float = 5f,
    itemPadding: Dp = 20.dp,
    min: Dp = 256.dp,
    max: Dp = 512.dp,
): DpSize {
    val aspectRatio = itemSize.width.toFloat() / itemSize.height

    fun fromWidth(itemWidth: Dp): DpSize = DpSize(
        height = itemPadding + itemWidth / aspectRatio,
        width = itemPadding + itemWidth,
    )

    fun fromHeight(itemHeight: Dp): DpSize = DpSize(
        height = itemPadding + itemHeight,
        width = itemPadding + itemHeight * aspectRatio,
    )

    val maxItemWidth = viewSize.width / scale - itemPadding
    val maxItemHeight = viewSize.height / scale - itemPadding

    return if (maxItemWidth / maxItemHeight < aspectRatio) {
        when (aspectRatio > 1f) {
            true -> fromWidth(itemWidth = maxItemWidth.coerceIn(min, max))
            false -> fromHeight(itemHeight = (maxItemWidth / aspectRatio).coerceIn(min, max))
        }
    } else {
        when (aspectRatio > 1f) {
            true -> fromWidth(itemWidth = (maxItemHeight * aspectRatio).coerceIn(min, max))
            false -> fromHeight(itemHeight = maxItemHeight.coerceIn(min, max))
        }
    }
}

@Composable
context(animatedVisibilityScope: AnimatedVisibilityScope)
private fun Modifier.onOverviewNavigation(
    overview: OverviewState,
    onExitOverview: (Storyboard.Index) -> Unit,
): Modifier {
    fun handle(event: KeyEvent): Boolean {
        // Disable navigation until enter/exit animation is complete.
        if (animatedVisibilityScope.transition.isRunning) return false

        if (event.type == KeyEventType.KeyDown) {
            val currentColumnIndex = overview.currentColumnIndex
            when (event.key) {
                Key.Enter -> {
                    onExitOverview(overview.currentItem.index)
                    return true
                }

                Key.DirectionRight -> {
                    var index = currentColumnIndex + 1
                    while (index < overview.columns.size && overview.columns[index].items.isEmpty()) index += 1
                    overview.jumpTo(index)
                    return true
                }

                Key.DirectionLeft -> {
                    var index = currentColumnIndex - 1
                    while (index >= 0 && overview.columns[index].items.isEmpty()) index -= 1
                    overview.jumpTo(index)
                    return true
                }

                Key.DirectionDown -> {
                    val column = overview.columns[currentColumnIndex]
                    overview.jumpTo(currentColumnIndex, column.currentItemIndex + 1)
                    return true
                }

                Key.DirectionUp -> {
                    val column = overview.columns[currentColumnIndex]
                    overview.jumpTo(currentColumnIndex, column.currentItemIndex - 1)
                    return true
                }

                else -> return false
            }
        }

        return false
    }

    return requestFocus().onKeyEvent { handle(it) }
}
