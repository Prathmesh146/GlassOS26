package com.glassos26.launcher.drawer

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.glassos26.launcher.R
import com.glassos26.launcher.data.AppCategory
import com.glassos26.launcher.data.AppInfo
import com.glassos26.launcher.data.IconStyle
import com.glassos26.launcher.glass.GlassPaletteState
import com.glassos26.launcher.glass.LiquidGlassContainerView
import com.glassos26.launcher.glass.SquircleIconRenderer

/**
 * Rightmost ViewPager2 page displaying auto-grouped [AppCategory] pods in [LiquidGlassContainerView]
 * cards (3 large icons + 1 mini 2x2 quadrant per pod, tap to expand category).
 */
class AppLibraryPageView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    private val searchPill: LiquidGlassContainerView
    private val podsRecycler: RecyclerView
    private val expandedContainer: LiquidGlassContainerView
    private val expandedTitle: TextView
    private val expandedClose: TextView
    private val expandedRecycler: RecyclerView

    private val iconRenderer = SquircleIconRenderer.getInstance(context)
    private val podsAdapter: AppLibraryAdapter
    private val expandedAdapter: SpotlightAdapter

    private var iconStyle: IconStyle = IconStyle.LIGHT
    private var paletteState: GlassPaletteState = GlassPaletteState()

    var onAppClick: ((AppInfo) -> Unit)? = null
    var onSearchPillClick: (() -> Unit)? = null

    init {
        LayoutInflater.from(context).inflate(R.layout.page_app_library, this, true)
        searchPill = findViewById(R.id.library_search_pill)
        podsRecycler = findViewById(R.id.library_pods_recycler)
        expandedContainer = findViewById(R.id.library_expanded_container)
        expandedTitle = findViewById(R.id.library_expanded_title)
        expandedClose = findViewById(R.id.library_expanded_close)
        expandedRecycler = findViewById(R.id.library_expanded_recycler)

        searchPill.setCornerRadius(resources.getDimension(R.dimen.pill_corner_radius))
        expandedContainer.setCornerRadius(resources.getDimension(R.dimen.glass_corner_radius))

        podsAdapter = AppLibraryAdapter(
            iconRenderer = iconRenderer,
            onAppClick = { app -> onAppClick?.invoke(app) },
            onCategoryExpand = { pod -> openExpandedCategory(pod) }
        )
        podsRecycler.layoutManager = GridLayoutManager(context, 2)
        podsRecycler.adapter = podsAdapter

        expandedAdapter = SpotlightAdapter(iconRenderer) { app ->
            closeExpandedCategory()
            onAppClick?.invoke(app)
        }
        expandedRecycler.layoutManager = GridLayoutManager(context, 4)
        expandedRecycler.adapter = expandedAdapter

        searchPill.setOnClickListener { onSearchPillClick?.invoke() }
        expandedClose.setOnClickListener { closeExpandedCategory() }
    }

    fun setupBlur(rootView: ViewGroup, background: Drawable?) {
        searchPill.setupBlur(rootView, background)
        expandedContainer.setupBlur(rootView, background)
        podsAdapter.setBlurTarget(rootView, background)
    }

    fun setCategorizedApps(categorized: Map<AppCategory, List<AppInfo>>) {
        val pods = AppCategory.values().mapNotNull { category ->
            val list = categorized[category]
            if (list.isNullOrEmpty()) null else CategoryPod(category, list)
        }
        podsAdapter.submitList(pods)
    }

    fun setIconStyle(style: IconStyle) {
        iconStyle = style
        podsAdapter.updateAppearance(iconStyle, paletteState)
        expandedAdapter.updateIconAppearance(iconStyle, paletteState.vibrantColor, Color.WHITE)
    }

    fun applyPalette(palette: GlassPaletteState) {
        paletteState = palette
        searchPill.applyPalette(palette)
        expandedContainer.applyPalette(palette)
        podsAdapter.updateAppearance(iconStyle, palette)
        expandedAdapter.updateIconAppearance(iconStyle, palette.vibrantColor, Color.WHITE)
    }

    fun isCategoryExpanded(): Boolean = expandedContainer.visibility == View.VISIBLE

    fun closeExpandedCategory() {
        expandedContainer.visibility = View.GONE
    }

    private fun openExpandedCategory(pod: CategoryPod) {
        expandedTitle.text = pod.category.title
        expandedAdapter.submitList(pod.apps)
        expandedContainer.visibility = View.VISIBLE
        expandedContainer.alpha = 0f
        expandedContainer.animate().alpha(1f).setDuration(180L).start()
    }
}
