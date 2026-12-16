package dev.tiago.tankoreader.ui.folders

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.zIndex
import dev.tiago.tankoreader.R
import dev.tiago.tankoreader.domain.model.LibraryRootFolder
import dev.tiago.tankoreader.ui.theme.Spacing

/** Drag state of the folder list, hoisted so the screen can show the hint bar (12b). */
@Stable
class FolderDragState {
    var draggingId by mutableStateOf<Long?>(null)
        internal set
    var fromIndex by mutableIntStateOf(-1)
        internal set
    var targetIndex by mutableIntStateOf(-1)
        internal set
    internal var offset by mutableFloatStateOf(0f)
    internal val heights = mutableStateMapOf<Long, Int>()

    val isMoving: Boolean get() = draggingId != null && targetIndex != fromIndex

    internal fun reset() {
        draggingId = null
        fromIndex = -1
        targetIndex = -1
        offset = 0f
    }
}

@Composable
fun rememberFolderDragState(): FolderDragState = remember { FolderDragState() }

/**
 * Index where an item dragged from [from] by [offset] px lands, given the item heights and the
 * gap between them. An item moves past a neighbour once it crosses half of it.
 */
internal fun dragTargetIndex(from: Int, offset: Float, heights: List<Int>, gapPx: Float): Int {
    var target = from
    var remaining = offset
    if (offset > 0) {
        while (target + 1 < heights.size) {
            val step = heights[target + 1] + gapPx
            if (remaining > step / 2) {
                remaining -= step
                target++
            } else {
                break
            }
        }
    } else {
        while (target - 1 >= 0) {
            val step = heights[target - 1] + gapPx
            if (-remaining > step / 2) {
                remaining += step
                target--
            } else {
                break
            }
        }
    }
    return target
}

/**
 * Root folders in section order; drag by the handle to reorder (12b): the card lifts (scale 1.02,
 * surfaceContainerHighest, outline), the others make room, and the drop calls [onMove].
 * TalkBack gets "Mover para cima" / "Mover para baixo" actions instead.
 */
@Composable
fun ReorderableFolderList(
    roots: List<LibraryRootFolder>,
    dragState: FolderDragState,
    isScanning: (rootId: Long) -> Boolean,
    onMove: (rootId: Long, toIndex: Int) -> Unit,
    onToggleDirection: (LibraryRootFolder) -> Unit,
    onRemove: (LibraryRootFolder) -> Unit,
    modifier: Modifier = Modifier,
    roomy: Boolean = false,
) {
    val gapPx = with(LocalDensity.current) { Spacing.space2.toPx() }
    val currentRoots by rememberUpdatedState(roots)
    val currentOnMove by rememberUpdatedState(onMove)
    val moveUp = stringResource(R.string.folders_move_up)
    val moveDown = stringResource(R.string.folders_move_down)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.space2)) {
        roots.forEachIndexed { index, root ->
            key(root.rootId) {
                val dragging = dragState.draggingId == root.rootId
                val shift = when {
                    dragState.draggingId == null || dragging -> 0f
                    else -> {
                        val draggedHeight = dragState.heights[dragState.draggingId] ?: 0
                        val from = dragState.fromIndex
                        val target = dragState.targetIndex
                        when {
                            index in (from + 1)..target -> -(draggedHeight + gapPx)
                            index in target until from -> draggedHeight + gapPx
                            else -> 0f
                        }
                    }
                }
                FolderCard(
                    root = root,
                    scanning = isScanning(root.rootId),
                    countStyle = FolderCountStyle.FOLDERS_SCREEN,
                    onToggleDirection = { onToggleDirection(root) },
                    onRemove = { onRemove(root) },
                    lifted = dragging,
                    roomy = roomy,
                    modifier = Modifier
                        .onSizeChanged { dragState.heights[root.rootId] = it.height }
                        .zIndex(if (dragging) 1f else 0f)
                        .graphicsLayer {
                            translationY = if (dragging) dragState.offset else shift
                            val scale = if (dragging) 1.02f else 1f
                            scaleX = scale
                            scaleY = scale
                        }
                        .semantics {
                            customActions = buildList {
                                if (index > 0) add(CustomAccessibilityAction(moveUp) { onMove(root.rootId, index - 1); true })
                                if (index < roots.lastIndex) add(CustomAccessibilityAction(moveDown) { onMove(root.rootId, index + 1); true })
                            }
                        },
                    handle = {
                        DragHandleIcon(
                            lifted = dragging,
                            modifier = Modifier.pointerInput(root.rootId) {
                                detectDragGestures(
                                    onDragStart = {
                                        val from = currentRoots.indexOfFirst { it.rootId == root.rootId }
                                        dragState.draggingId = root.rootId
                                        dragState.fromIndex = from
                                        dragState.targetIndex = from
                                        dragState.offset = 0f
                                    },
                                    onDrag = { change, amount ->
                                        change.consume()
                                        dragState.offset += amount.y
                                        val heights = currentRoots.map { dragState.heights[it.rootId] ?: 0 }
                                        dragState.targetIndex = dragTargetIndex(dragState.fromIndex, dragState.offset, heights, gapPx)
                                    },
                                    onDragEnd = {
                                        val id = dragState.draggingId
                                        val target = dragState.targetIndex
                                        val moved = id != null && target != dragState.fromIndex
                                        dragState.reset()
                                        if (moved) currentOnMove(id, target)
                                    },
                                    onDragCancel = { dragState.reset() },
                                )
                            },
                        )
                    },
                )
            }
        }
    }
}
