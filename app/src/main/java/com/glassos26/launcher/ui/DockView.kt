package com.glassos26.launcher.ui

import android.content.Context
import android.util.AttributeSet
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import com.glassos26.launcher.R
import com.glassos26.launcher.data.AppInfo
import com.glassos26.launcher.data.GridItem
import com.glassos26.launcher.data.GridStateStore
import com.glassos26.launcher.data.LauncherState
import com.glassos26.launcher.glass.GlassPaletteState
import com.glassos26.launcher.glass.LiquidGlassContainerView
import com.glassos26.launcher.glass.SquircleIconRenderer

/**
 * Floating 4-slot Liquid Glass dock pinned at the bottom of the workspace.
 */
class DockView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : LiquidGlassContainerView(context, attrs, defStyleAttr) {

    private val slotRow: LinearLayout
    private val slotViews = mutableListOf<View>()
    private val iconRenderer = SquircleIconRenderer.getInstance(context)

    init {
        setCornerRadius(resources.getDimension(R.dimen.dock_corner_radius))

        val padH = (12 * resources.displayMetrics.density).toInt()
        slotRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(padH, 0, padH, 0)
            clipChildren = false
            clipToPadding = false
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        }

        val inflater = LayoutInflater.from(context)
        repeat(GridStateStore.DOCK_SLOTS) {
            val slotView = inflater.inflate(R.layout.item_app_icon, slotRow, false).apply {
                findViewById<View>(R.id.icon_label).visibility = View.GONE
                layoutParams = LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 1f)
            }
            slotViews.add(slotView)
            slotRow.addView(slotView)
        }
        addView(slotRow)
    }

    fun bindDock(
        state: LauncherState,
        palette: GlassPaletteState,
        onLaunchApp: (AppInfo) -> Unit,
        onLongPressSlot: (View, Int, GridItem.AppShortcut?) -> Unit,
        onRemoveSlot: (Int) -> Unit
    ) {
        val iconSizePx = resources.getDimensionPixelSize(R.dimen.icon_size)
        val appsByComponent = state.apps.associateBy { it.componentKey }
        val appsByPackage = state.apps.associateBy { it.packageName }

        for (index in 0 until GridStateStore.DOCK_SLOTS) {
            val slotView = slotViews[index]
            val shortcut = state.dockItems.getOrNull(index)
            val iconImage = slotView.findViewById<ImageView>(R.id.icon_image)
            val removeBadge = slotView.findViewById<ImageView>(R.id.remove_badge)

            if (shortcut == null) {
                iconImage.setImageDrawable(null)
                removeBadge.visibility = View.GONE
                slotView.setOnClickListener(null)
                slotView.setOnLongClickListener {
                    onLongPressSlot(slotView, index, null)
                    true
                }
                continue
            }

            val key = "${shortcut.packageName}/${shortcut.activityName}"
            val appInfo = appsByComponent[key] ?: appsByPackage[shortcut.packageName]
            if (appInfo != null) {
                val bmp = iconRenderer.renderAppIcon(
                    app = appInfo,
                    style = state.iconStyle,
                    sizePx = iconSizePx,
                    accentColor = palette.vibrantColor
                )
                iconImage.setImageBitmap(bmp)
                slotView.setOnClickListener {
                    if (!state.isJiggleMode) {
                        onLaunchApp(appInfo)
                    }
                }
            } else {
                iconImage.setImageDrawable(null)
                slotView.setOnClickListener(null)
            }

            removeBadge.visibility = if (state.isJiggleMode) View.VISIBLE else View.GONE
            removeBadge.setOnClickListener { onRemoveSlot(index) }
            slotView.setOnLongClickListener {
                onLongPressSlot(slotView, index, shortcut)
                true
            }
        }
    }

    fun getSlotViews(): List<View> = slotViews
}
