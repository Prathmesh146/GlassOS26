package com.glassos26.launcher.ui

import android.content.ClipData
import android.view.DragEvent
import android.view.View
import androidx.dynamicanimation.animation.DynamicAnimation
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce
import com.glassos26.launcher.data.GridItem
import com.glassos26.launcher.data.GridStateStore
import java.util.WeakHashMap

/**
 * Coordinates iOS-style SpringAnimation jiggle mode and drag-and-drop
 * reordering / folder creation across [CellLayout] pages.
 */
class JiggleDragController(
    private val onMoveItem: (itemId: String, toPage: Int, toCellX: Int, toCellY: Int) -> Unit,
    private val onCreateFolder: (targetShortcutId: String, draggedShortcutId: String) -> Unit,
    private val onAddToFolder: (folderId: String, shortcut: GridItem.AppShortcut) -> Unit
) {

    data class DragPayload(val item: GridItem)

    private val activeSprings = WeakHashMap<View, SpringAnimation>()
    private var jiggling = false

    fun setJiggleEnabled(views: List<View>, enabled: Boolean) {
        jiggling = enabled
        if (enabled) {
            views.forEachIndexed { index, view ->
                startJiggle(view, if (index % 2 == 0) JIGGLE_ANGLE else -JIGGLE_ANGLE)
            }
        } else {
            views.forEach { view ->
                stopJiggle(view)
            }
        }
    }

    fun startJiggle(view: View, initialTarget: Float = JIGGLE_ANGLE) {
        val existing = activeSprings[view]
        if (existing != null) {
            existing.animateToFinalPosition(initialTarget)
            return
        }
        val springAnim = SpringAnimation(view, DynamicAnimation.ROTATION).apply {
            this.spring = SpringForce().apply {
                stiffness = SpringForce.STIFFNESS_LOW
                dampingRatio = SpringForce.DAMPING_RATIO_NO_BOUNCY
            }
            addEndListener { anim, canceled, _, _ ->
                if (!canceled && jiggling && view.isAttachedToWindow) {
                    val next = if (view.rotation > 0f) -JIGGLE_ANGLE else JIGGLE_ANGLE
                    (anim as SpringAnimation).animateToFinalPosition(next)
                }
            }
        }
        activeSprings[view] = springAnim
        springAnim.animateToFinalPosition(initialTarget)
    }

    fun stopJiggle(view: View) {
        val spring = activeSprings.remove(view)
        spring?.cancel()
        if (view.rotation != 0f) {
            SpringAnimation(view, DynamicAnimation.ROTATION, 0f).apply {
                spring = SpringForce(0f).apply {
                    stiffness = SpringForce.STIFFNESS_MEDIUM
                    dampingRatio = SpringForce.DAMPING_RATIO_MEDIUM_BOUNCY
                }
            }.start()
        }
    }

    fun startDrag(view: View, item: GridItem): Boolean {
        val clip = ClipData.newPlainText("glassos_grid_item", item.id)
        val shadow = View.DragShadowBuilder(view)
        return view.startDragAndDrop(clip, shadow, DragPayload(item), 0)
    }

    fun bindDropTarget(
        cellLayout: CellLayout,
        pageIndex: Int,
        itemsOnPageProvider: () -> List<GridItem>
    ) {
        cellLayout.setOnDragListener { _, event ->
            val payload = event.localState as? DragPayload ?: return@setOnDragListener false
            when (event.action) {
                DragEvent.ACTION_DRAG_STARTED -> true
                DragEvent.ACTION_DRAG_ENTERED,
                DragEvent.ACTION_DRAG_LOCATION -> true
                DragEvent.ACTION_DROP -> {
                    val dragged = payload.item
                    val (rawX, rawY) = cellLayout.pointToCell(event.x, event.y)
                    val targetX = rawX.coerceIn(0, (GridStateStore.GRID_COLUMNS - dragged.spanX).coerceAtLeast(0))
                    val targetY = rawY.coerceIn(0, (GridStateStore.GRID_ROWS - dragged.spanY).coerceAtLeast(0))

                    val existingAtCell = itemsOnPageProvider().firstOrNull { candidate ->
                        candidate.id != dragged.id &&
                            targetX in candidate.cellX until (candidate.cellX + candidate.spanX) &&
                            targetY in candidate.cellY until (candidate.cellY + candidate.spanY)
                    }

                    when {
                        dragged is GridItem.AppShortcut && existingAtCell is GridItem.AppShortcut -> {
                            onCreateFolder(existingAtCell.id, dragged.id)
                        }
                        dragged is GridItem.AppShortcut && existingAtCell is GridItem.FolderItem -> {
                            onAddToFolder(existingAtCell.id, dragged)
                        }
                        else -> {
                            onMoveItem(dragged.id, pageIndex, targetX, targetY)
                        }
                    }
                    true
                }
                DragEvent.ACTION_DRAG_ENDED -> true
                else -> false
            }
        }
    }

    companion object {
        private const val JIGGLE_ANGLE = 2.0f
    }
}
