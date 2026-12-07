package com.glassos26.launcher.ui

import android.graphics.drawable.Drawable
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.glassos26.launcher.R
import com.glassos26.launcher.data.AppInfo
import com.glassos26.launcher.data.BuiltInWidgetType
import com.glassos26.launcher.data.GridItem
import com.glassos26.launcher.data.LauncherState
import com.glassos26.launcher.drawer.AppLibraryPageView
import com.glassos26.launcher.glass.GlassPaletteState
import com.glassos26.launcher.glass.LiquidGlassContainerView
import com.glassos26.launcher.glass.SquircleIconRenderer
import com.glassos26.launcher.widgets.GlassAppWidgetHost
import com.glassos26.launcher.widgets.LiquidGlassWidgetFrame

/**
 * ViewPager2 adapter binding 4x6 [CellLayout] workspace pages and the
 * rightmost [AppLibraryPageView].
 */
class WorkspacePagerAdapter(
    private val blurTarget: ViewGroup,
    private val windowBackground: Drawable?,
    private val widgetHost: GlassAppWidgetHost,
    private val jiggleController: JiggleDragController,
    private val onLaunchApp: (AppInfo) -> Unit,
    private val onOpenFolder: (GridItem.FolderItem) -> Unit,
    private val onRemoveItem: (GridItem) -> Unit,
    private val onEmptyLongPress: () -> Unit,
    private val onOpenSpotlight: () -> Unit,
    private val onEnterJiggleMode: () -> Unit
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    private var state: LauncherState = LauncherState()
    private var palette: GlassPaletteState = GlassPaletteState()
    private var appLibraryPageView: AppLibraryPageView? = null

    fun submitState(newState: LauncherState, newPalette: GlassPaletteState) {
        state = newState
        palette = newPalette
        notifyDataSetChanged()
    }

    fun getAppLibraryPage(): AppLibraryPageView? = appLibraryPageView

    override fun getItemCount(): Int = state.pageCount.coerceAtLeast(1) + 1

    override fun getItemViewType(position: Int): Int {
        return if (position == itemCount - 1) VIEW_TYPE_APP_LIBRARY else VIEW_TYPE_WORKSPACE
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        return if (viewType == VIEW_TYPE_APP_LIBRARY) {
            val libraryView = AppLibraryPageView(parent.context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                setupBlur(blurTarget, windowBackground)
                onAppClick = this@WorkspacePagerAdapter.onLaunchApp
                onSearchPillClick = this@WorkspacePagerAdapter.onOpenSpotlight
            }
            appLibraryPageView = libraryView
            AppLibraryHolder(libraryView)
        } else {
            val page = LayoutInflater.from(parent.context)
                .inflate(R.layout.page_workspace, parent, false) as CellLayout
            WorkspaceHolder(page)
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (holder) {
            is WorkspaceHolder -> holder.bind(position)
            is AppLibraryHolder -> holder.bind(state, palette)
        }
    }

    inner class WorkspaceHolder(private val cellLayout: CellLayout) :
        RecyclerView.ViewHolder(cellLayout) {

        private val iconRenderer = SquircleIconRenderer.getInstance(cellLayout.context)

        fun bind(pageIndex: Int) {
            cellLayout.removeAllViews()
            cellLayout.setOnLongClickListener {
                onEmptyLongPress()
                true
            }

            jiggleController.bindDropTarget(cellLayout, pageIndex) {
                state.gridItems.filter { it.page == pageIndex }
            }

            val pageItems = state.gridItems.filter { it.page == pageIndex }
            val jiggleViews = mutableListOf<View>()
            val appsByComponent = state.apps.associateBy { it.componentKey }
            val appsByPackage = state.apps.associateBy { it.packageName }

            for (item in pageItems) {
                val childView = when (item) {
                    is GridItem.AppShortcut -> createAppShortcutView(item, appsByComponent, appsByPackage)
                    is GridItem.FolderItem -> createFolderView(item, appsByComponent, appsByPackage)
                    is GridItem.WidgetItem -> createWidgetView(item)
                }
                cellLayout.addItemView(childView, item.cellX, item.cellY, item.spanX, item.spanY)
                jiggleViews.add(childView)
            }

            jiggleController.setJiggleEnabled(jiggleViews, state.isJiggleMode)
        }

        private fun createAppShortcutView(
            item: GridItem.AppShortcut,
            appsByComponent: Map<String, AppInfo>,
            appsByPackage: Map<String, AppInfo>
        ): View {
            val ctx = cellLayout.context
            val view = LayoutInflater.from(ctx).inflate(R.layout.item_app_icon, cellLayout, false)
            val iconImage = view.findViewById<ImageView>(R.id.icon_image)
            val iconLabel = view.findViewById<TextView>(R.id.icon_label)
            val removeBadge = view.findViewById<ImageView>(R.id.remove_badge)

            val key = "${item.packageName}/${item.activityName}"
            val appInfo = appsByComponent[key] ?: appsByPackage[item.packageName]
            val iconSizePx = ctx.resources.getDimensionPixelSize(R.dimen.icon_size)

            if (appInfo != null) {
                iconImage.setImageBitmap(
                    iconRenderer.renderAppIcon(
                        app = appInfo,
                        style = state.iconStyle,
                        sizePx = iconSizePx,
                        accentColor = palette.vibrantColor
                    )
                )
                iconLabel.text = appInfo.label
                view.setOnClickListener {
                    if (!state.isJiggleMode) {
                        onLaunchApp(appInfo)
                    }
                }
            } else {
                iconLabel.text = item.label
                view.setOnClickListener(null)
            }

            iconLabel.setTextColor(palette.textColorPrimary)
            removeBadge.visibility = if (state.isJiggleMode) View.VISIBLE else View.GONE
            removeBadge.setOnClickListener { onRemoveItem(item) }

            view.setOnLongClickListener {
                if (!state.isJiggleMode) {
                    onEnterJiggleMode()
                }
                jiggleController.startDrag(view, item)
                true
            }
            return view
        }

        private fun createFolderView(
            item: GridItem.FolderItem,
            appsByComponent: Map<String, AppInfo>,
            appsByPackage: Map<String, AppInfo>
        ): View {
            val ctx = cellLayout.context
            val view = LayoutInflater.from(ctx).inflate(R.layout.item_folder_icon, cellLayout, false)
            val glassContainer = view.findViewById<LiquidGlassContainerView>(R.id.folder_glass_container)
            val folderLabel = view.findViewById<TextView>(R.id.folder_label)
            val removeBadge = view.findViewById<ImageView>(R.id.remove_badge)
            val miniSlots = listOf<ImageView>(
                view.findViewById(R.id.mini_icon_0),
                view.findViewById(R.id.mini_icon_1),
                view.findViewById(R.id.mini_icon_2),
                view.findViewById(R.id.mini_icon_3)
            )

            glassContainer.setCornerRadius(ctx.resources.getDimension(R.dimen.icon_corner_radius))
            glassContainer.setupBlur(blurTarget, windowBackground)
            glassContainer.applyPalette(palette)

            val miniSizePx = ctx.resources.getDimensionPixelSize(R.dimen.folder_mini_icon_size)
            for (i in miniSlots.indices) {
                val shortcut = item.items.getOrNull(i)
                val appInfo = shortcut?.let {
                    appsByComponent["${it.packageName}/${it.activityName}"]
                        ?: appsByPackage[it.packageName]
                }
                if (appInfo != null) {
                    miniSlots[i].setImageBitmap(
                        iconRenderer.renderAppIcon(
                            app = appInfo,
                            style = state.iconStyle,
                            sizePx = miniSizePx,
                            accentColor = palette.vibrantColor
                        )
                    )
                } else {
                    miniSlots[i].setImageDrawable(null)
                }
            }

            folderLabel.text = item.title
            folderLabel.setTextColor(palette.textColorPrimary)
            removeBadge.visibility = if (state.isJiggleMode) View.VISIBLE else View.GONE
            removeBadge.setOnClickListener { onRemoveItem(item) }

            view.setOnClickListener {
                if (!state.isJiggleMode) {
                    onOpenFolder(item)
                }
            }
            view.setOnLongClickListener {
                if (!state.isJiggleMode) {
                    onEnterJiggleMode()
                }
                jiggleController.startDrag(view, item)
                true
            }
            return view
        }

        private fun createWidgetView(item: GridItem.WidgetItem): View {
            val ctx = cellLayout.context
            val density = ctx.resources.displayMetrics.density
            val marginPx = (6 * density).toInt()
            val badgeSize = (20 * density).toInt()

            val wrapper = FrameLayout(ctx).apply {
                clipChildren = false
                clipToPadding = false
            }

            val frame = LiquidGlassWidgetFrame(ctx).apply {
                setWidgetSpan(item.spanX, item.spanY)
                setupBlur(blurTarget, windowBackground)
                applyPalette(palette)
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                ).apply {
                    setMargins(marginPx, marginPx, marginPx, marginPx)
                }
            }

            if (item.isBuiltIn) {
                frame.bindBuiltIn(item.builtInType ?: BuiltInWidgetType.CLOCK)
            } else if (item.appWidgetId != -1) {
                widgetHost.createView(item.appWidgetId)?.let { hostView ->
                    frame.bindAppWidget(hostView)
                }
            }

            wrapper.addView(frame)

            val removeBadge = ImageView(ctx).apply {
                setImageResource(R.drawable.ic_remove_badge)
                visibility = if (state.isJiggleMode) View.VISIBLE else View.GONE
                layoutParams = FrameLayout.LayoutParams(badgeSize, badgeSize).apply {
                    gravity = Gravity.TOP or Gravity.START
                }
                setOnClickListener { onRemoveItem(item) }
            }
            wrapper.addView(removeBadge)

            wrapper.setOnLongClickListener {
                if (!state.isJiggleMode) {
                    onEnterJiggleMode()
                }
                jiggleController.startDrag(wrapper, item)
                true
            }
            return wrapper
        }
    }

    class AppLibraryHolder(private val pageView: AppLibraryPageView) :
        RecyclerView.ViewHolder(pageView) {

        fun bind(state: LauncherState, palette: GlassPaletteState) {
            pageView.setCategorizedApps(state.categorizedApps)
            pageView.setIconStyle(state.iconStyle)
            pageView.applyPalette(palette)
        }
    }

    companion object {
        private const val VIEW_TYPE_WORKSPACE = 0
        private const val VIEW_TYPE_APP_LIBRARY = 1
    }
}
