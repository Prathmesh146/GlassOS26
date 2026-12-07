package com.glassos26.launcher.glass

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.core.graphics.ColorUtils
import com.glassos26.launcher.data.AppInfo
import com.glassos26.launcher.data.IconStyle

/**
 * Extracts adaptive and legacy app icons, clips them into a continuous superellipse
 * squircle path, and caches rendered glass-styled bitmaps in an [LruCache] for all 4
 * [IconStyle] modes so workspace & drawer icons use zero live BlurView instances at 60fps.
 */
class SquircleIconRenderer(context: Context) {

    private val density = context.resources.displayMetrics.density

    private val cache: LruCache<String, Bitmap> = object : LruCache<String, Bitmap>(CACHE_SIZE_KB) {
        override fun sizeOf(key: String, value: Bitmap): Int {
            return (value.byteCount / 1024).coerceAtLeast(1)
        }
    }

    fun renderAppIcon(
        app: AppInfo,
        style: IconStyle,
        sizePx: Int,
        accentColor: Int = DEFAULT_ACCENT
    ): Bitmap {
        return renderIcon(
            cacheKey = app.componentKey,
            rawIcon = app.icon,
            style = style,
            sizePx = sizePx,
            accentColor = accentColor
        )
    }

    fun renderIcon(
        cacheKey: String,
        rawIcon: Drawable?,
        style: IconStyle,
        sizePx: Int,
        accentColor: Int = DEFAULT_ACCENT
    ): Bitmap {
        val safeSize = sizePx.coerceAtLeast(16)
        val tintKey = if (style == IconStyle.COLOR_TINTED) accentColor else 0
        val fullKey = "${cacheKey}_${style.name}_${safeSize}_$tintKey"
        cache.get(fullKey)?.let { return it }

        val output = Bitmap.createBitmap(safeSize, safeSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val bounds = RectF(0f, 0f, safeSize.toFloat(), safeSize.toFloat())
        val squirclePath = Path()
        SquircleGeometry.buildSquirclePath(squirclePath, bounds, -1f)

        val saveCount = canvas.save()
        canvas.clipPath(squirclePath)

        // Base glass backdrop
        when (style) {
            IconStyle.LIGHT -> canvas.drawColor(0xFFF4F6FA.toInt())
            IconStyle.DARK -> canvas.drawColor(0xFF1A1D24.toInt())
            IconStyle.COLOR_TINTED -> {
                val tintedBg = ColorUtils.setAlphaComponent(accentColor, 0xCC)
                canvas.drawColor(0xFF141820.toInt())
                canvas.drawColor(tintedBg)
            }
            IconStyle.CLEAR_GLASS -> canvas.drawColor(0x38FFFFFF)
        }

        // Draw app icon content
        if (rawIcon != null) {
            val iconBitmap = extractRawIconBitmap(rawIcon, safeSize, style)
            val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            when (style) {
                IconStyle.LIGHT -> Unit
                IconStyle.DARK -> {
                    val cm = ColorMatrix().apply { setSaturation(0.92f) }
                    iconPaint.colorFilter = ColorMatrixColorFilter(cm)
                }
                IconStyle.COLOR_TINTED -> {
                    val cm = ColorMatrix().apply { setSaturation(0.15f) }
                    iconPaint.colorFilter = ColorMatrixColorFilter(cm)
                }
                IconStyle.CLEAR_GLASS -> {
                    val cm = ColorMatrix().apply { setSaturation(0f) }
                    iconPaint.colorFilter = ColorMatrixColorFilter(cm)
                    iconPaint.alpha = 210
                }
            }
            canvas.drawBitmap(iconBitmap, 0f, 0f, iconPaint)

            if (style == IconStyle.COLOR_TINTED) {
                val tintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = ColorUtils.setAlphaComponent(accentColor, 0x88)
                    xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
                }
                canvas.drawRect(bounds, tintPaint)
            }
        }

        // Top-left Liquid Glass specular sheen overlay
        val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f,
                0f,
                safeSize.toFloat(),
                safeSize.toFloat(),
                intArrayOf(
                    when (style) {
                        IconStyle.CLEAR_GLASS -> 0x55FFFFFF
                        IconStyle.DARK -> 0x28FFFFFF
                        else -> 0x38FFFFFF
                    },
                    0x00FFFFFF
                ),
                floatArrayOf(0f, 0.58f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(bounds, sheenPaint)

        // Inner 1dp specular rim inside clip
        val strokePx = density * 1f
        val rimInset = strokePx * 0.5f
        val rimRect = RectF(rimInset, rimInset, safeSize - rimInset, safeSize - rimInset)
        val rimPath = Path()
        SquircleGeometry.buildSquirclePath(rimPath, rimRect, -1f)
        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.style = Paint.Style.STROKE
            strokeWidth = strokePx
            shader = LinearGradient(
                0f,
                0f,
                safeSize.toFloat(),
                safeSize.toFloat(),
                intArrayOf(0xB3FFFFFF.toInt(), 0x26FFFFFF, 0x55FFFFFF),
                floatArrayOf(0f, 0.48f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(rimPath, rimPaint)

        canvas.restoreToCount(saveCount)
        cache.put(fullKey, output)
        return output
    }

    fun clearCache() {
        cache.evictAll()
    }

    private fun extractRawIconBitmap(drawable: Drawable, sizePx: Int, style: IconStyle): Bitmap {
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        if (drawable is AdaptiveIconDrawable) {
            val inset = (sizePx * 0.16f).toInt()
            if (style != IconStyle.CLEAR_GLASS) {
                drawable.background?.let { bg ->
                    bg.setBounds(-inset, -inset, sizePx + inset, sizePx + inset)
                    bg.draw(canvas)
                }
            }
            drawable.foreground?.let { fg ->
                fg.setBounds(-inset, -inset, sizePx + inset, sizePx + inset)
                fg.draw(canvas)
            }
        } else {
            val pad = (sizePx * 0.1f).toInt()
            drawable.setBounds(pad, pad, sizePx - pad, sizePx - pad)
            drawable.draw(canvas)
        }
        return bmp
    }

    companion object {
        private const val CACHE_SIZE_KB = 16 * 1024
        private const val DEFAULT_ACCENT = 0xFF0A84FF.toInt()

        @Volatile
        private var instance: SquircleIconRenderer? = null

        fun getInstance(context: Context): SquircleIconRenderer {
            return instance ?: synchronized(this) {
                instance ?: SquircleIconRenderer(context.applicationContext).also { instance = it }
            }
        }
    }
}
