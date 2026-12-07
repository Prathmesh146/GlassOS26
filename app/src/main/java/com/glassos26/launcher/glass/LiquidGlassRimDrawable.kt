package com.glassos26.launcher.glass

import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable

/**
 * Custom [Drawable] rendering a 1dp top-left specular rim highlight
 * (#B3FFFFFF -> #26FFFFFF -> #55FFFFFF) along a continuous rounded-squircle path.
 */
class LiquidGlassRimDrawable(
    context: Context,
    private var cornerRadiusPx: Float = -1f
) : Drawable() {

    private val strokeWidthPx: Float = context.resources.displayMetrics.density * 1f

    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = strokeWidthPx
    }

    private val rimPath = Path()
    private val rimBounds = RectF()
    private var rimAlpha = 255

    fun setCornerRadius(radiusPx: Float) {
        if (cornerRadiusPx != radiusPx) {
            cornerRadiusPx = radiusPx
            rebuildGeometry(bounds)
            invalidateSelf()
        }
    }

    override fun onBoundsChange(bounds: Rect) {
        super.onBoundsChange(bounds)
        rebuildGeometry(bounds)
    }

    private fun rebuildGeometry(bounds: Rect) {
        if (bounds.isEmpty) {
            rimPath.reset()
            return
        }
        val inset = strokeWidthPx * 0.5f
        rimBounds.set(
            bounds.left + inset,
            bounds.top + inset,
            bounds.right - inset,
            bounds.bottom - inset
        )
        val adjustedRadius = if (cornerRadiusPx > 0f) {
            (cornerRadiusPx - inset).coerceAtLeast(1f)
        } else {
            -1f
        }
        SquircleGeometry.buildSquirclePath(rimPath, rimBounds, adjustedRadius)

        rimPaint.shader = LinearGradient(
            rimBounds.left,
            rimBounds.top,
            rimBounds.right,
            rimBounds.bottom,
            intArrayOf(COLOR_TOP_LEFT, COLOR_MID, COLOR_BOTTOM_RIGHT),
            floatArrayOf(0f, 0.48f, 1f),
            Shader.TileMode.CLAMP
        )
    }

    override fun draw(canvas: Canvas) {
        if (rimPath.isEmpty || rimAlpha == 0) return
        canvas.drawPath(rimPath, rimPaint)
    }

    override fun setAlpha(alpha: Int) {
        if (rimAlpha != alpha) {
            rimAlpha = alpha
            rimPaint.alpha = alpha
            invalidateSelf()
        }
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        rimPaint.colorFilter = colorFilter
        invalidateSelf()
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

    companion object {
        private const val COLOR_TOP_LEFT = 0xB3FFFFFF.toInt()
        private const val COLOR_MID = 0x26FFFFFF
        private const val COLOR_BOTTOM_RIGHT = 0x55FFFFFF
    }
}
