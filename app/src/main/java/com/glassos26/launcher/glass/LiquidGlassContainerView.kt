package com.glassos26.launcher.glass

import android.content.Context
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import com.glassos26.launcher.R
import eightbitlab.com.blurview.BlurView
import eightbitlab.com.blurview.RenderScriptBlur

/**
 * Liquid Glass container wrapping [BlurView] with [RenderScriptBlur] (API 28),
 * a continuous rounded-squircle [ViewOutlineProvider], adaptive Palette tint overlay,
 * and a 1dp [LiquidGlassRimDrawable] specular rim foreground.
 */
open class LiquidGlassContainerView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    private val blurView: BlurView
    private val tintOverlayView: View
    private val rimDrawable: LiquidGlassRimDrawable

    private val outlinePath = Path()
    private val outlineRect = RectF()
    private var cornerRadiusPx: Float = resources.getDimension(R.dimen.glass_corner_radius)
    private var currentPalette: GlassPaletteState = GlassPaletteState()

    init {
        blurView = BlurView(context).apply {
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
            setOverlayColor(Color.TRANSPARENT)
        }
        tintOverlayView = View(context).apply {
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
            setBackgroundColor(currentPalette.tintOverlayColor)
        }
        super.addView(blurView, 0, blurView.layoutParams)
        super.addView(tintOverlayView, 1, tintOverlayView.layoutParams)

        rimDrawable = LiquidGlassRimDrawable(context, cornerRadiusPx)
        foreground = rimDrawable

        clipToOutline = true
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                val w = view.width
                val h = view.height
                if (w <= 0 || h <= 0) return
                outlineRect.set(0f, 0f, w.toFloat(), h.toFloat())
                SquircleGeometry.buildSquirclePath(outlinePath, outlineRect, cornerRadiusPx)
                outline.setConvexPath(outlinePath)
            }
        }
    }

    fun setCornerRadius(radiusPx: Float) {
        if (cornerRadiusPx != radiusPx) {
            cornerRadiusPx = radiusPx
            rimDrawable.setCornerRadius(radiusPx)
            invalidateOutline()
        }
    }

    fun setupBlur(rootView: ViewGroup, background: Drawable?) {
        setupBlur(rootView, background, DEFAULT_BLUR_RADIUS)
    }

    fun setupBlur(rootView: ViewGroup, background: Drawable?, blurRadius: Float) {
        val facade = blurView.setupWith(rootView, RenderScriptBlur(context))
        if (background != null) {
            facade.setFrameClearDrawable(background)
        }
        facade.setBlurRadius(blurRadius)
            .setBlurAutoUpdate(true)
    }

    open fun applyPalette(palette: GlassPaletteState) {
        currentPalette = palette
        tintOverlayView.setBackgroundColor(palette.tintOverlayColor)
    }

    fun setTintOverlayColor(color: Int) {
        tintOverlayView.setBackgroundColor(color)
    }

    companion object {
        private const val DEFAULT_BLUR_RADIUS = 20f
    }
}
