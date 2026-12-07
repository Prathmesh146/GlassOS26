package com.glassos26.launcher.ui

import android.content.Context
import android.content.res.ColorStateList
import android.util.AttributeSet
import android.view.Gravity
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.widget.ImageViewCompat
import com.glassos26.launcher.R
import com.glassos26.launcher.glass.GlassPaletteState
import com.glassos26.launcher.glass.LiquidGlassContainerView

/**
 * Floating Liquid Glass search pill above the dock.
 * Tapping opens Spotlight Search.
 */
class SearchPillView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : LiquidGlassContainerView(context, attrs, defStyleAttr) {

    private val iconView: ImageView
    private val labelView: TextView

    init {
        setCornerRadius(resources.getDimension(R.dimen.pill_corner_radius))

        val density = resources.displayMetrics.density
        val padH = (16 * density).toInt()
        val iconSize = (15 * density).toInt()
        val gap = (6 * density).toInt()

        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(padH, 0, padH, 0)
            layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT)
        }

        iconView = ImageView(context).apply {
            setImageResource(R.drawable.ic_search_glass)
            layoutParams = LinearLayout.LayoutParams(iconSize, iconSize)
        }
        labelView = TextView(context).apply {
            setText(R.string.search_pill_label)
            textSize = 13f
            setTextColor(resources.getColor(R.color.glass_text_primary, null))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                marginStart = gap
            }
        }

        row.addView(iconView)
        row.addView(labelView)
        addView(row)
    }

    override fun applyPalette(palette: GlassPaletteState) {
        super.applyPalette(palette)
        labelView.setTextColor(palette.textColorPrimary)
        ImageViewCompat.setImageTintList(iconView, ColorStateList.valueOf(palette.textColorPrimary))
    }
}
