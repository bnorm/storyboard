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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.style.TextAlign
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

    BoxWithConstraints(modifier = modifier.onOverviewNavigation(overviewState, onExitOverview)) {
        val viewSize = DpSize(maxWidth, maxHeight)
        val itemSize = calculateItemSize(
            viewSize = viewSize,
            itemSize = animatic.storyboard.format.size
        )

        val hState = rememberOverviewSceneScroll(viewSize, itemSize, overviewState)

        LazyRow(
            state = hState,
            modifier = Modifier.fillMaxSize(),
        ) {
            itemsIndexed(overviewState.columns) { columnIndex, column ->
                val isCurrentColumn = columnIndex == overviewState.currentColumnIndex
                val verticalPaddingDp = (maxHeight - itemSize.height).coerceAtLeast(0.dp) / 2
                val vState = rememberOverviewStateScroll(itemSize, column)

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
    LaunchedEffect(hIndex, horizontalScrollOffset) {
        hState.animateScrollToItem(hIndex, -horizontalScrollOffset.toInt())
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
    LaunchedEffect(vIndex, verticalScrollOffset) {
        vState.animateScrollToItem(vIndex, -verticalScrollOffset.toInt())
    }

    return vState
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
