package com.glassos26.launcher.drawer

import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.SeekBar
import android.widget.TextView
import com.glassos26.launcher.R
import com.glassos26.launcher.data.IconStyle
import com.google.android.material.bottomsheet.BottomSheetDialogFragment

/**
 * Long-press Home Screen glass bottom sheet for switching the 4 [IconStyle] values,
 * adjusting glass tint / picking wallpaper, toggling jiggle mode, and launching WidgetPickerBottomSheet.
 */
class CustomizationSheetDialog : BottomSheetDialogFragment() {

    var initialIconStyle: IconStyle = IconStyle.LIGHT
    var initialJiggleMode: Boolean = false
    var initialTintAlpha: Float = 0.22f

    var onIconStyleSelected: ((IconStyle) -> Unit)? = null
    var onTintAlphaChanged: ((Float) -> Unit)? = null
    var onToggleJiggleMode: ((Boolean) -> Unit)? = null
    var onAddWidgetClick: (() -> Unit)? = null
    var onPickWallpaperClick: (() -> Unit)? = null

    private var selectedStyle: IconStyle = IconStyle.LIGHT
    private var jiggleEnabled: Boolean = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(R.layout.sheet_customize_home, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        selectedStyle = initialIconStyle
        jiggleEnabled = initialJiggleMode

        val chipLight = view.findViewById<TextView>(R.id.style_chip_light)
        val chipDark = view.findViewById<TextView>(R.id.style_chip_dark)
        val chipTinted = view.findViewById<TextView>(R.id.style_chip_tinted)
        val chipClear = view.findViewById<TextView>(R.id.style_chip_clear)

        val chips = mapOf(
            IconStyle.LIGHT to chipLight,
            IconStyle.DARK to chipDark,
            IconStyle.COLOR_TINTED to chipTinted,
            IconStyle.CLEAR_GLASS to chipClear
        )

        fun renderChips() {
            chips.forEach { (style, chip) ->
                val isSelected = style == selectedStyle
                styleGlassButton(
                    chip,
                    fillColor = if (isSelected) Color.argb(95, 255, 255, 255) else Color.argb(32, 255, 255, 255),
                    strokeColor = if (isSelected) Color.WHITE else Color.argb(60, 255, 255, 255)
                )
            }
        }

        chips.forEach { (style, chip) ->
            chip.setOnClickListener {
                selectedStyle = style
                renderChips()
                onIconStyleSelected?.invoke(style)
            }
        }
        renderChips()

        val tintSeekBar = view.findViewById<SeekBar>(R.id.customize_tint_seekbar)
        tintSeekBar.progress = (initialTintAlpha * 100f).toInt().coerceIn(0, 60)
        tintSeekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) {
                    onTintAlphaChanged?.invoke(progress / 100f)
                }
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
        })

        val wallpaperBtn = view.findViewById<TextView>(R.id.customize_btn_wallpaper)
        val jiggleBtn = view.findViewById<TextView>(R.id.customize_btn_jiggle)
        val addWidgetBtn = view.findViewById<TextView>(R.id.customize_btn_add_widget)

        styleGlassButton(wallpaperBtn, Color.argb(40, 255, 255, 255), Color.argb(75, 255, 255, 255))
        styleGlassButton(addWidgetBtn, Color.argb(40, 255, 255, 255), Color.argb(75, 255, 255, 255))

        fun renderJiggleBtn() {
            jiggleBtn.text = if (jiggleEnabled) {
                getString(R.string.customize_done)
            } else {
                getString(R.string.customize_jiggle_mode)
            }
            styleGlassButton(
                jiggleBtn,
                if (jiggleEnabled) Color.argb(90, 74, 144, 226) else Color.argb(40, 255, 255, 255),
                Color.argb(90, 255, 255, 255)
            )
        }
        renderJiggleBtn()

        wallpaperBtn.setOnClickListener {
            val callback = onPickWallpaperClick
            if (callback != null) {
                callback.invoke()
            } else {
                try {
                    startActivity(Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), "Wallpaper"))
                } catch (_: Exception) {
                }
            }
            dismissAllowingStateLoss()
        }

        jiggleBtn.setOnClickListener {
            jiggleEnabled = !jiggleEnabled
            renderJiggleBtn()
            onToggleJiggleMode?.invoke(jiggleEnabled)
            dismissAllowingStateLoss()
        }

        addWidgetBtn.setOnClickListener {
            dismissAllowingStateLoss()
            onAddWidgetClick?.invoke()
        }
    }

    private fun styleGlassButton(view: View, fillColor: Int, strokeColor: Int) {
        val dp = resources.displayMetrics.density
        view.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 14 * dp
            setColor(fillColor)
            setStroke((1 * dp).toInt(), strokeColor)
        }
    }

    companion object {
        const val TAG = "CustomizationSheetDialog"
    }
}
