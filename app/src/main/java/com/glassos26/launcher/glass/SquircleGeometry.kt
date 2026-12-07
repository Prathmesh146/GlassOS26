package com.glassos26.launcher.glass

import android.graphics.Path
import android.graphics.RectF
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

/**
 * Shared continuous-curvature squircle geometry helpers for GlassOS 26.
 * Produces strictly convex [Path] instances compatible with API 28 Outline.setConvexPath().
 */
internal object SquircleGeometry {

    private const val SUPERELLIPSE_EXPONENT = 4.2f
    private const val CORNER_STEPS = 12

    /**
     * Populates [outPath] with a continuous superellipse squircle for square-ish bounds
     * or a squircle-cornered rounded rectangle for wider containers.
     *
     * @param cornerRadius Desired corner radius in px; pass <= 0f for full-squircle icon shape.
     */
    fun buildSquirclePath(outPath: Path, bounds: RectF, cornerRadius: Float = -1f) {
        outPath.reset()
        val w = bounds.width()
        val h = bounds.height()
        if (w <= 0f || h <= 0f) return

        val maxR = min(w, h) * 0.5f
        val r = if (cornerRadius <= 0f) maxR else min(cornerRadius, maxR)

        if (abs(w - h) < 1f && r >= maxR * 0.9f) {
            buildFullSuperellipse(outPath, bounds, SUPERELLIPSE_EXPONENT)
            return
        }

        // Corner-superellipse: 4 superellipse quadrants of radius r connected by straight edges.
        // Strictly convex for any exponent >= 2.0.
        val exp = 3.4f
        val p = 2f / exp
        val left = bounds.left
        val top = bounds.top
        val right = bounds.right
        val bottom = bounds.bottom

        // Top-right corner: center (right - r, top + r), angle -pi/2 -> 0
        val trCx = right - r
        val trCy = top + r
        outPath.moveTo(trCx, top)
        appendCornerArc(outPath, trCx, trCy, r, p, -Math.PI / 2.0, 0.0)

        // Bottom-right corner: center (right - r, bottom - r), angle 0 -> pi/2
        val brCx = right - r
        val brCy = bottom - r
        outPath.lineTo(right, brCy)
        appendCornerArc(outPath, brCx, brCy, r, p, 0.0, Math.PI / 2.0)

        // Bottom-left corner: center (left + r, bottom - r), angle pi/2 -> pi
        val blCx = left + r
        val blCy = bottom - r
        outPath.lineTo(blCx, bottom)
        appendCornerArc(outPath, blCx, blCy, r, p, Math.PI / 2.0, Math.PI)

        // Top-left corner: center (left + r, top + r), angle pi -> 3pi/2
        val tlCx = left + r
        val tlCy = top + r
        outPath.lineTo(left, tlCy)
        appendCornerArc(outPath, tlCx, tlCy, r, p, Math.PI, 1.5 * Math.PI)

        outPath.close()
    }

    private fun buildFullSuperellipse(outPath: Path, bounds: RectF, exponent: Float) {
        val cx = bounds.centerX()
        val cy = bounds.centerY()
        val a = bounds.width() * 0.5f
        val b = bounds.height() * 0.5f
        val p = 2f / exponent
        val totalSteps = CORNER_STEPS * 4

        for (i in 0 until totalSteps) {
            val theta = (2.0 * Math.PI * i) / totalSteps
            val cosT = cos(theta).toFloat()
            val sinT = sin(theta).toFloat()
            val x = cx + a * sign(cosT) * abs(cosT).pow(p)
            val y = cy + b * sign(sinT) * abs(sinT).pow(p)
            if (i == 0) {
                outPath.moveTo(x, y)
            } else {
                outPath.lineTo(x, y)
            }
        }
        outPath.close()
    }

    private fun appendCornerArc(
        outPath: Path,
        cx: Float,
        cy: Float,
        r: Float,
        p: Float,
        startAngle: Double,
        endAngle: Double
    ) {
        for (i in 1..CORNER_STEPS) {
            val theta = startAngle + (endAngle - startAngle) * i / CORNER_STEPS
            val cosT = cos(theta).toFloat()
            val sinT = sin(theta).toFloat()
            val x = cx + r * sign(cosT) * abs(cosT).pow(p)
            val y = cy + r * sign(sinT) * abs(sinT).pow(p)
            outPath.lineTo(x, y)
        }
    }
}
