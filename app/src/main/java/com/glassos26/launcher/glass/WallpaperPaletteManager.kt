package com.glassos26.launcher.glass

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class GlassPaletteState(
    val dominantColor: Int = 0xFF1C2430.toInt(),
    val vibrantColor: Int = 0xFF4A90E2.toInt(),
    val mutedColor: Int = 0xFF2C3E50.toInt(),
    val isDarkWallpaper: Boolean = true,
    val tintOverlayColor: Int = 0x38FFFFFF,
    val textColorPrimary: Int = 0xFFFFFFFF.toInt(),
    val textColorSecondary: Int = 0xB3FFFFFF.toInt()
)

class WallpaperPaletteManager(private val context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _paletteState = MutableStateFlow(GlassPaletteState())
    val paletteState: StateFlow<GlassPaletteState> = _paletteState.asStateFlow()

    fun extractFromWallpaper() {
        scope.launch {
            val drawable = try {
                WallpaperManager.getInstance(appContext).drawable
            } catch (_: SecurityException) {
                null
            } catch (_: Exception) {
                null
            }
            if (drawable != null) {
                val bitmap = drawableToScaledBitmap(drawable)
                if (bitmap != null) {
                    computePalette(bitmap)
                }
            }
        }
    }

    fun extractFromDrawable(drawable: Drawable?) {
        if (drawable == null) return
        scope.launch {
            val bitmap = drawableToScaledBitmap(drawable)
            if (bitmap != null) {
                computePalette(bitmap)
            }
        }
    }

    fun extractFromBitmap(bitmap: Bitmap) {
        scope.launch {
            val scaled = if (bitmap.width > MAX_SAMPLE_SIZE || bitmap.height > MAX_SAMPLE_SIZE) {
                Bitmap.createScaledBitmap(bitmap, MAX_SAMPLE_SIZE, MAX_SAMPLE_SIZE, true)
            } else {
                bitmap
            }
            computePalette(scaled)
        }
    }

    private fun computePalette(bitmap: Bitmap) {
        val palette = Palette.from(bitmap).maximumColorCount(16).generate()
        val defaultState = GlassPaletteState()
        val dominant = palette.getDominantColor(defaultState.dominantColor)
        val vibrant = palette.getVibrantColor(palette.getLightVibrantColor(defaultState.vibrantColor))
        val muted = palette.getMutedColor(palette.getDarkMutedColor(defaultState.mutedColor))

        val luminance = ColorUtils.calculateLuminance(dominant)
        val isDark = luminance < 0.45

        val tintOverlay = if (isDark) {
            ColorUtils.setAlphaComponent(dominant, 0x42)
        } else {
            ColorUtils.setAlphaComponent(0xFFFFFF, 0x4D)
        }

        val textPrimary = if (isDark) 0xFFFFFFFF.toInt() else 0xFF12141A.toInt()
        val textSecondary = if (isDark) 0xB3FFFFFF.toInt() else 0xB312141A.toInt()

        _paletteState.value = GlassPaletteState(
            dominantColor = dominant,
            vibrantColor = vibrant,
            mutedColor = muted,
            isDarkWallpaper = isDark,
            tintOverlayColor = tintOverlay,
            textColorPrimary = textPrimary,
            textColorSecondary = textSecondary
        )
    }

    private fun drawableToScaledBitmap(drawable: Drawable): Bitmap? {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            val src = drawable.bitmap
            return if (src.width > MAX_SAMPLE_SIZE || src.height > MAX_SAMPLE_SIZE) {
                Bitmap.createScaledBitmap(src, MAX_SAMPLE_SIZE, MAX_SAMPLE_SIZE, true)
            } else {
                src
            }
        }
        val width = drawable.intrinsicWidth.takeIf { it > 0 }?.coerceAtMost(MAX_SAMPLE_SIZE)
            ?: MAX_SAMPLE_SIZE
        val height = drawable.intrinsicHeight.takeIf { it > 0 }?.coerceAtMost(MAX_SAMPLE_SIZE)
            ?: MAX_SAMPLE_SIZE
        return try {
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            drawable.setBounds(0, 0, canvas.width, canvas.height)
            drawable.draw(canvas)
            bitmap
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        private const val MAX_SAMPLE_SIZE = 128
    }
}
