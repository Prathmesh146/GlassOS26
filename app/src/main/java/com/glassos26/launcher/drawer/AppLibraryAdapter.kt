package com.glassos26.launcher.drawer

import android.graphics.drawable.Drawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.glassos26.launcher.R
import com.glassos26.launcher.data.AppCategory
import com.glassos26.launcher.data.AppInfo
import com.glassos26.launcher.data.IconStyle
import com.glassos26.launcher.glass.GlassPaletteState
import com.glassos26.launcher.glass.LiquidGlassContainerView
import com.glassos26.launcher.glass.SquircleIconRenderer

data class CategoryPod(
    val category: AppCategory,
    val apps: List<AppInfo>
)

/**
 * Adapter rendering AppCategory pods with 3 large squircle icons + 1 mini 2x2 quadrant.
 */
class AppLibraryAdapter(
    private val iconRenderer: SquircleIconRenderer,
    private val onAppClick: (AppInfo) -> Unit,
    private val onCategoryExpand: (CategoryPod) -> Unit
) : ListAdapter<CategoryPod, AppLibraryAdapter.PodViewHolder>(DiffCallback) {

    private var iconStyle: IconStyle = IconStyle.LIGHT
    private var paletteState: GlassPaletteState = GlassPaletteState()
    private var blurRoot: ViewGroup? = null
    private var blurBackground: Drawable? = null

    fun setBlurTarget(rootView: ViewGroup, background: Drawable?) {
        blurRoot = rootView
        blurBackground = background
        notifyDataSetChanged()
    }

    fun updateAppearance(style: IconStyle, palette: GlassPaletteState) {
        iconStyle = style
        paletteState = palette
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PodViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_library_pod, parent, false)
        return PodViewHolder(view)
    }

    override fun onBindViewHolder(holder: PodViewHolder, position: Int) {
        val pod = getItem(position)
        val res = holder.itemView.resources
        val largeSize = res.getDimensionPixelSize(R.dimen.icon_size)
        val miniSize = res.getDimensionPixelSize(R.dimen.folder_mini_icon_size)

        holder.podCard.setCornerRadius(res.getDimension(R.dimen.glass_corner_radius))
        blurRoot?.let { root ->
            holder.podCard.setupBlur(root, blurBackground)
        }
        holder.podCard.applyPalette(paletteState)
        holder.titleView.text = pod.category.title
        holder.titleView.setTextColor(paletteState.textColorPrimary)

        val largeViews = listOf(holder.icon0, holder.icon1, holder.icon2)
        largeViews.forEachIndexed { idx, imageView ->
            val app = pod.apps.getOrNull(idx)
            if (app != null) {
                imageView.visibility = View.VISIBLE
                imageView.setImageBitmap(
                    iconRenderer.renderAppIcon(app, iconStyle, largeSize, paletteState.vibrantColor)
                )
                imageView.setOnClickListener { onAppClick(app) }
            } else {
                imageView.visibility = View.INVISIBLE
                imageView.setImageDrawable(null)
                imageView.setOnClickListener(null)
            }
        }

        val miniViews = listOf(holder.mini0, holder.mini1, holder.mini2, holder.mini3)
        val overflowApps = pod.apps.drop(3)
        miniViews.forEachIndexed { idx, imageView ->
            val app = overflowApps.getOrNull(idx)
            if (app != null) {
                imageView.visibility = View.VISIBLE
                imageView.setImageBitmap(
                    iconRenderer.renderAppIcon(app, iconStyle, miniSize, paletteState.vibrantColor)
                )
            } else {
                imageView.visibility = View.INVISIBLE
                imageView.setImageDrawable(null)
            }
        }

        holder.miniQuadrant.setOnClickListener { onCategoryExpand(pod) }
        holder.podCard.setOnClickListener { onCategoryExpand(pod) }
        holder.titleView.setOnClickListener { onCategoryExpand(pod) }
    }

    class PodViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val podCard: LiquidGlassContainerView = itemView.findViewById(R.id.library_pod_card)
        val titleView: TextView = itemView.findViewById(R.id.library_pod_title)
        val icon0: ImageView = itemView.findViewById(R.id.pod_icon_0)
        val icon1: ImageView = itemView.findViewById(R.id.pod_icon_1)
        val icon2: ImageView = itemView.findViewById(R.id.pod_icon_2)
        val miniQuadrant: View = itemView.findViewById(R.id.pod_mini_quadrant)
        val mini0: ImageView = itemView.findViewById(R.id.pod_mini_0)
        val mini1: ImageView = itemView.findViewById(R.id.pod_mini_1)
        val mini2: ImageView = itemView.findViewById(R.id.pod_mini_2)
        val mini3: ImageView = itemView.findViewById(R.id.pod_mini_3)
    }

    private object DiffCallback : DiffUtil.ItemCallback<CategoryPod>() {
        override fun areItemsTheSame(oldItem: CategoryPod, newItem: CategoryPod): Boolean {
            return oldItem.category == newItem.category
        }

        override fun areContentsTheSame(oldItem: CategoryPod, newItem: CategoryPod): Boolean {
            return oldItem.apps.map { it.componentKey } == newItem.apps.map { it.componentKey }
        }
    }
}
