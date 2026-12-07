package com.glassos26.launcher.widgets

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.glassos26.launcher.R
import com.glassos26.launcher.data.BuiltInWidgetType
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import kotlin.math.ceil

/**
 * Bottom sheet listing the 4 built-in GlassOS widgets and installed system AppWidgets.
 */
class WidgetPickerBottomSheet : BottomSheetDialogFragment() {

    var onBuiltInWidgetSelected: ((type: BuiltInWidgetType, spanX: Int, spanY: Int) -> Unit)? = null
    var onSystemWidgetSelected: ((provider: AppWidgetProviderInfo, spanX: Int, spanY: Int) -> Unit)? = null

    sealed class PickerEntry {
        data class Header(val title: String) : PickerEntry()
        data class BuiltIn(
            val type: BuiltInWidgetType,
            val title: String,
            val subtitle: String,
            val spanX: Int,
            val spanY: Int
        ) : PickerEntry()

        data class SystemWidget(
            val info: AppWidgetProviderInfo,
            val label: String,
            val icon: Drawable?,
            val spanX: Int,
            val spanY: Int
        ) : PickerEntry()
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(R.layout.sheet_widget_picker, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val recycler = view.findViewById<RecyclerView>(R.id.widget_picker_recycler)
        recycler.layoutManager = LinearLayoutManager(requireContext())

        val entries = buildEntries()
        recycler.adapter = PickerAdapter(entries) { entry ->
            when (entry) {
                is PickerEntry.BuiltIn -> {
                    onBuiltInWidgetSelected?.invoke(entry.type, entry.spanX, entry.spanY)
                    dismissAllowingStateLoss()
                }
                is PickerEntry.SystemWidget -> {
                    onSystemWidgetSelected?.invoke(entry.info, entry.spanX, entry.spanY)
                    dismissAllowingStateLoss()
                }
                is PickerEntry.Header -> Unit
            }
        }
    }

    private fun buildEntries(): List<PickerEntry> {
        val ctx = requireContext()
        val list = mutableListOf<PickerEntry>()
        list.add(PickerEntry.Header(ctx.getString(R.string.widget_section_built_in)))
        list.add(
            PickerEntry.BuiltIn(
                type = BuiltInWidgetType.CLOCK,
                title = ctx.getString(R.string.widget_clock_title),
                subtitle = "2x2 · Hybrid Analog & Digital",
                spanX = 2,
                spanY = 2
            )
        )
        list.add(
            PickerEntry.BuiltIn(
                type = BuiltInWidgetType.BATTERY,
                title = ctx.getString(R.string.widget_battery_title),
                subtitle = "2x2 · Live Power Ring",
                spanX = 2,
                spanY = 2
            )
        )
        list.add(
            PickerEntry.BuiltIn(
                type = BuiltInWidgetType.CALENDAR,
                title = ctx.getString(R.string.widget_calendar_title),
                subtitle = "2x2 · Date & Next Event",
                spanX = 2,
                spanY = 2
            )
        )
        list.add(
            PickerEntry.BuiltIn(
                type = BuiltInWidgetType.FOCUS_TIMER,
                title = ctx.getString(R.string.widget_focus_timer_title),
                subtitle = "4x2 · Pomodoro 25:00 / 05:00",
                spanX = 4,
                spanY = 2
            )
        )

        val pm: PackageManager = ctx.packageManager
        val providers = AppWidgetManager.getInstance(ctx).installedProviders.orEmpty()
        if (providers.isNotEmpty()) {
            list.add(PickerEntry.Header(ctx.getString(R.string.widget_section_system)))
            providers
                .sortedBy { it.loadLabel(pm)?.lowercase() ?: "" }
                .forEach { info ->
                    val label = info.loadLabel(pm).orEmpty().ifBlank { info.provider.className }
                    val preview = try {
                        info.loadIcon(ctx, resources.displayMetrics.densityDpi)
                    } catch (_: Exception) {
                        null
                    }
                    val spanX = estimateSpan(info.minWidth).coerceIn(2, 4)
                    val spanY = estimateSpan(info.minHeight).coerceIn(2, 4)
                    list.add(PickerEntry.SystemWidget(info, label, preview, spanX, spanY))
                }
        }
        return list
    }

    private fun estimateSpan(minDp: Int): Int {
        // Approximate 72dp per cell
        val cells = ceil(minDp / 72.0).toInt().coerceAtLeast(2)
        return if (cells >= 3) 4 else 2
    }

    private class PickerAdapter(
        private val items: List<PickerEntry>,
        private val onClick: (PickerEntry) -> Unit
    ) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

        companion object {
            private const val TYPE_HEADER = 0
            private const val TYPE_ITEM = 1
        }

        override fun getItemViewType(position: Int): Int {
            return if (items[position] is PickerEntry.Header) TYPE_HEADER else TYPE_ITEM
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            val ctx = parent.context
            val dp = ctx.resources.displayMetrics.density
            if (viewType == TYPE_HEADER) {
                val tv = TextView(ctx).apply {
                    setTextColor(Color.argb(180, 255, 255, 255))
                    textSize = 12f
                    setPadding(0, (14 * dp).toInt(), 0, (6 * dp).toInt())
                }
                return object : RecyclerView.ViewHolder(tv) {}
            }

            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                val pad = (12 * dp).toInt()
                setPadding(pad, pad, pad, pad)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = 16 * dp
                    setColor(Color.argb(30, 255, 255, 255))
                    setStroke((1 * dp).toInt(), Color.argb(45, 255, 255, 255))
                }
                layoutParams = RecyclerView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = (8 * dp).toInt()
                }
            }
            val icon = ImageView(ctx).apply {
                id = android.R.id.icon
                val size = (40 * dp).toInt()
                layoutParams = LinearLayout.LayoutParams(size, size).apply {
                    marginEnd = (12 * dp).toInt()
                }
            }
            val col = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            val title = TextView(ctx).apply {
                id = android.R.id.text1
                setTextColor(Color.WHITE)
                textSize = 15f
            }
            val subtitle = TextView(ctx).apply {
                id = android.R.id.text2
                setTextColor(Color.argb(175, 255, 255, 255))
                textSize = 12f
            }
            col.addView(title)
            col.addView(subtitle)
            row.addView(icon)
            row.addView(col)

            return object : RecyclerView.ViewHolder(row) {}
        }

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            when (val entry = items[position]) {
                is PickerEntry.Header -> {
                    (holder.itemView as TextView).text = entry.title
                }
                is PickerEntry.BuiltIn -> {
                    holder.itemView.findViewById<ImageView>(android.R.id.icon)
                        .setImageResource(android.R.drawable.ic_menu_myplaces)
                    holder.itemView.findViewById<TextView>(android.R.id.text1).text = entry.title
                    holder.itemView.findViewById<TextView>(android.R.id.text2).text = entry.subtitle
                    holder.itemView.setOnClickListener { onClick(entry) }
                }
                is PickerEntry.SystemWidget -> {
                    val iconView = holder.itemView.findViewById<ImageView>(android.R.id.icon)
                    if (entry.icon != null) {
                        iconView.setImageDrawable(entry.icon)
                    } else {
                        iconView.setImageResource(android.R.drawable.sym_def_app_icon)
                    }
                    holder.itemView.findViewById<TextView>(android.R.id.text1).text = entry.label
                    holder.itemView.findViewById<TextView>(android.R.id.text2).text =
                        "${entry.spanX}x${entry.spanY} · System Widget"
                    holder.itemView.setOnClickListener { onClick(entry) }
                }
            }
        }

        override fun getItemCount(): Int = items.size
    }

    companion object {
        const val TAG = "WidgetPickerBottomSheet"
    }
}
