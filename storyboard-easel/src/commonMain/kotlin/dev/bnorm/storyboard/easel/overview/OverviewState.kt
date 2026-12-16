package dev.bnorm.storyboard.easel.overview

import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Offset
import dev.bnorm.storyboard.Scene
import dev.bnorm.storyboard.Storyboard
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

@Stable
internal class OverviewState internal constructor(
    internal val columns: List<SceneColumn<*>>,
) {
    internal var currentColumnIndex by mutableStateOf(0)

    /** Scale factor for overview item size, adjusted by pinch or Ctrl/Cmd + scroll. */
    internal var zoom by mutableFloatStateOf(1f)

    /**
     * Point in overview coordinates that stays fixed during the latest zoom, or null for the
     * view center. Plain field: it is only read while recomposing for a [zoom] change.
     */
    internal var zoomAnchor: Offset? = null
        private set

    /** Last known pointer position in overview coordinates, used to anchor platform pinch. */
    internal var pointerPosition: Offset? = null

    /** Multiplies [zoom] by [factor], clamped to a usable range, keeping [anchor] fixed on screen. */
    internal fun zoomBy(factor: Float, anchor: Offset? = null) {
        zoomAnchor = anchor
        zoom = (zoom * factor).coerceIn(0.25f, 3f)
    }
    internal val currentItem: StateItem<*>
        get() = columns[currentColumnIndex].let { it.items[it.currentItemIndex] }

    fun jumpToIndex(index: Storyboard.Index) {
        // TODO this can probably be optimized since we don't hide scenes anymore...
        currentColumnIndex =
            columns.binarySearch { compareValues(it.index, index.sceneIndex) }
                .coerceAtLeast(0)

        val column = columns[currentColumnIndex]
        column.currentItemIndex =
            column.items.binarySearch { compareValues(it.index.frameIndex, index.frameIndex) }
                .coerceAtLeast(0)
    }

    internal fun jumpTo(columnIndex: Int, itemIndex: Int) {
        val coercedColumnIndex = columnIndex.coerceIn(columns.indices)
        currentColumnIndex = coercedColumnIndex
        val column = columns[coercedColumnIndex]
        column.currentItemIndex = itemIndex.coerceIn(column.items.indices)
    }

    internal fun jumpTo(columnIndex: Int) {
        val coercedColumnIndex = columnIndex.coerceIn(columns.indices)
        currentColumnIndex = coercedColumnIndex
    }

    @Immutable
    internal class SceneColumn<T>(
        val scene: Scene<*>,
        val index: Int,
        val start: Boolean,
        val end: Boolean,
        /** 1-based slide number of this column's first frame, counted across all scenes. */
        val firstSlide: Int,
        /** 1-based slide range of this column's frames, like `12–18`, or null if it has no frames. */
        val subtitle: String?,
        val items: ImmutableList<StateItem<T>>,
    ) {
        var currentItemIndex by mutableStateOf(0)
    }


    @Immutable
    internal class StateItem<T>(
        val index: Storyboard.Index,
        val state: T,
    )

    companion object {
        internal fun of(storyboard: Storyboard): OverviewState {
            val lastSceneIndex = storyboard.scenes.lastIndex
            // Running count of frames in earlier scenes, used for 1-based slide numbers.
            var frameOffset = 0

            fun <T> SceneColumn(scene: Scene<T>, sceneIndex: Int): SceneColumn<T> {
                val first = frameOffset + 1
                val last = frameOffset + scene.frames.size
                frameOffset = last
                val subtitle = when {
                    scene.frames.isEmpty() -> null
                    first == last -> "$first"
                    else -> "$first–$last"
                }
                return SceneColumn(
                    scene = scene,
                    index = sceneIndex,
                    start = sceneIndex > 0,
                    end = sceneIndex < lastSceneIndex,
                    firstSlide = first,
                    subtitle = subtitle,
                    items = scene.frames.mapIndexed { stateIndex, state ->
                        StateItem(
                            index = Storyboard.Index(sceneIndex, stateIndex),
                            state = state,
                        )
                    }.toImmutableList(),
                )
            }

            val columns = storyboard.scenes
                .mapIndexed { sceneIndex, scene -> SceneColumn(scene, sceneIndex) }
                .toImmutableList()

            return OverviewState(
                columns = columns,
            )
        }
    }
}
