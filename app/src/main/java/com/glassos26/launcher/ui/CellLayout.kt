package com.glassos26.launcher.ui

import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.view.ViewGroup
import com.glassos26.launcher.data.GridStateStore

/**
 * 4x6 workspace grid supporting 1x1 app shortcuts, 1x1 folders,
 * and 2x2 / 4x2 / 4x4 widget containers.
 */
class CellLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : ViewGroup(context, attrs, defStyleAttr) {

    val columns: Int = GridStateStore.GRID_COLUMNS
    val rows: Int = GridStateStore.GRID_ROWS

    private var cellWidth: Int = 0
    private var cellHeight: Int = 0

    class LayoutParams(
        val cellX: Int,
        val cellY: Int,
        val spanX: Int = 1,
        val spanY: Int = 1
    ) : ViewGroup.LayoutParams(MATCH_PARENT, MATCH_PARENT)

    fun addItemView(view: View, cellX: Int, cellY: Int, spanX: Int = 1, spanY: Int = 1) {
        val clampedX = cellX.coerceIn(0, columns - 1)
        val clampedY = cellY.coerceIn(0, rows - 1)
        val clampedSpanX = spanX.coerceIn(1, columns - clampedX)
        val clampedSpanY = spanY.coerceIn(1, rows - clampedY)
        addView(view, LayoutParams(clampedX, clampedY, clampedSpanX, clampedSpanY))
    }

    fun pointToCell(x: Float, y: Float): Pair<Int, Int> {
        if (cellWidth <= 0 || cellHeight <= 0) return 0 to 0
        val cx = ((x - paddingLeft) / cellWidth).toInt().coerceIn(0, columns - 1)
        val cy = ((y - paddingTop) / cellHeight).toInt().coerceIn(0, rows - 1)
        return cx to cy
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val totalWidth = MeasureSpec.getSize(widthMeasureSpec)
        val totalHeight = MeasureSpec.getSize(heightMeasureSpec)

        val contentWidth = (totalWidth - paddingLeft - paddingRight).coerceAtLeast(0)
        val contentHeight = (totalHeight - paddingTop - paddingBottom).coerceAtLeast(0)

        cellWidth = contentWidth / columns
        cellHeight = contentHeight / rows

        for (i in 0 until childCount) {
            val child = getChildAt(i)
            if (child.visibility == View.GONE) continue
            val lp = child.layoutParams as? LayoutParams ?: continue
            val childW = cellWidth * lp.spanX
            val childH = cellHeight * lp.spanY
            child.measure(
                MeasureSpec.makeMeasureSpec(childW, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(childH, MeasureSpec.EXACTLY)
            )
        }

        setMeasuredDimension(totalWidth, totalHeight)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        for (i in 0 until childCount) {
            val child = getChildAt(i)
            if (child.visibility == View.GONE) continue
            val lp = child.layoutParams as? LayoutParams ?: continue
            val left = paddingLeft + lp.cellX * cellWidth
            val top = paddingTop + lp.cellY * cellHeight
            val right = left + lp.spanX * cellWidth
            val bottom = top + lp.spanY * cellHeight
            child.layout(left, top, right, bottom)
        }
    }

    override fun checkLayoutParams(p: ViewGroup.LayoutParams?): Boolean = p is LayoutParams

    override fun generateDefaultLayoutParams(): ViewGroup.LayoutParams = LayoutParams(0, 0, 1, 1)

    override fun generateLayoutParams(p: ViewGroup.LayoutParams?): ViewGroup.LayoutParams {
        return p as? LayoutParams ?: LayoutParams(0, 0, 1, 1)
    }
}
