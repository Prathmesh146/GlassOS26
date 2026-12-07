package com.glassos26.launcher.drawer

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.glassos26.launcher.R
import com.glassos26.launcher.data.AppInfo
import com.glassos26.launcher.data.IconStyle
import com.glassos26.launcher.glass.SquircleIconRenderer

/**
 * DiffUtil-backed adapter for Spotlight Search results and recent apps row.
 */
class SpotlightAdapter(
    private val iconRenderer: SquircleIconRenderer,
    private val horizontalItemWidthPx: Int = 0,
    private val onAppClick: (AppInfo) -> Unit
) : ListAdapter<AppInfo, SpotlightAdapter.AppViewHolder>(DiffCallback) {

    private var iconStyle: IconStyle = IconStyle.LIGHT
    private var accentColor: Int = 0xFF4A90E2.toInt()
    private var textColor: Int = 0xFFFFFFFF.toInt()

    fun updateIconAppearance(style: IconStyle, accent: Int, labelColor: Int) {
        if (iconStyle != style || accentColor != accent || textColor != labelColor) {
            iconStyle = style
            accentColor = accent
            textColor = labelColor
            notifyDataSetChanged()
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AppViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_spotlight_app, parent, false)
        if (horizontalItemWidthPx > 0) {
            view.layoutParams = RecyclerView.LayoutParams(
                horizontalItemWidthPx,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        return AppViewHolder(view)
    }

    override fun onBindViewHolder(holder: AppViewHolder, position: Int) {
        val app = getItem(position)
        val iconSizePx = holder.itemView.resources.getDimensionPixelSize(R.dimen.icon_size)
        val bitmap = iconRenderer.renderAppIcon(app, iconStyle, iconSizePx, accentColor)
        holder.iconView.setImageBitmap(bitmap)
        holder.labelView.text = app.label
        holder.labelView.setTextColor(textColor)
        holder.itemView.setOnClickListener { onAppClick(app) }
    }

    class AppViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val iconView: ImageView = itemView.findViewById(R.id.spotlight_app_icon)
        val labelView: TextView = itemView.findViewById(R.id.spotlight_app_label)
    }

    private object DiffCallback : DiffUtil.ItemCallback<AppInfo>() {
        override fun areItemsTheSame(oldItem: AppInfo, newItem: AppInfo): Boolean {
            return oldItem.componentKey == newItem.componentKey
        }

        override fun areContentsTheSame(oldItem: AppInfo, newItem: AppInfo): Boolean {
            return oldItem.label == newItem.label && oldItem.category == newItem.category
        }
    }
}
