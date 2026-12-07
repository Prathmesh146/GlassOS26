package com.glassos26.launcher.ui

import android.annotation.SuppressLint
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.appcompat.app.AppCompatActivity
import androidx.core.graphics.ColorUtils
import androidx.lifecycle.lifecycleScope
import androidx.viewpager2.widget.ViewPager2
import com.glassos26.launcher.R
import com.glassos26.launcher.data.AppInfo
import com.glassos26.launcher.data.BuiltInWidgetType
import com.glassos26.launcher.data.GridItem
import com.glassos26.launcher.data.GridStateStore
import com.glassos26.launcher.data.LauncherModel
import com.glassos26.launcher.data.LauncherPrefs
import com.glassos26.launcher.data.LauncherState
import com.glassos26.launcher.databinding.ActivityMainBinding
import com.glassos26.launcher.drawer.CustomizationSheetDialog
import com.glassos26.launcher.glass.GlassPaletteState
import com.glassos26.launcher.glass.WallpaperPaletteManager
import com.glassos26.launcher.widgets.GlassAppWidgetHost
import com.glassos26.launcher.widgets.WidgetPickerBottomSheet
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.abs

/**
 * GlassOS 26 Home Screen Activity for Xiaomi Mi A1 (Android 9, API 28).
 * Hosts the ViewPager2 workspace + App Library, floating Liquid Glass Dock & Search Pill,
 * Spotlight Search overlay, Folder Modal, Customization Sheet, and AppWidgetHost lifecycle.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var model: LauncherModel
    private lateinit var prefs: LauncherPrefs
    private lateinit var paletteManager: WallpaperPaletteManager
    private lateinit var widgetHost: GlassAppWidgetHost
    private lateinit var jiggleController: JiggleDragController
    private lateinit var folderModalController: FolderModalController
    private lateinit var pagerAdapter: WorkspacePagerAdapter

    private var currentState: LauncherState = LauncherState()
    private var currentPalette: GlassPaletteState = GlassPaletteState()
    private var customTintAlpha: Float? = null

    private var pendingWidgetSpanX: Int = 2
    private var pendingWidgetSpanY: Int = 2

    private var touchSlop: Int = 24
    private var gestureStartX: Float = 0f
    private var gestureStartY: Float = 0f
    private var gestureHandled: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureTranslucentStatusBar()

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        touchSlop = ViewConfiguration.get(this).scaledTouchSlop
        prefs = LauncherPrefs(this)
        model = LauncherModel(this)
        paletteManager = WallpaperPaletteManager(this)
        widgetHost = GlassAppWidgetHost(this)

        val windowBg = window.decorView.background

        binding.searchPill.setupBlur(binding.blurTarget, windowBg)
        binding.dockView.setupBlur(binding.blurTarget, windowBg)
        binding.spotlightOverlay.setupBlur(binding.blurTarget, windowBg)

        jiggleController = JiggleDragController(
            onMoveItem = { id, page, x, y -> model.moveGridItem(id, page, x, y) },
            onCreateFolder = { targetId, draggedId -> model.createFolder(targetId, draggedId) },
            onAddToFolder = { folderId, shortcut -> model.addToFolder(folderId, shortcut) }
        )

        folderModalController = FolderModalController(
            container = binding.folderModalContainer,
            blurTarget = binding.blurTarget,
            windowBackground = windowBg,
            onLaunchApp = { app -> launchApp(app) },
            onRenameFolder = { folderId, title -> model.renameFolder(folderId, title) },
            onRemoveFromFolder = { folderId, shortcutId ->
                model.removeFromFolder(folderId, shortcutId)
            }
        )

        pagerAdapter = WorkspacePagerAdapter(
            blurTarget = binding.blurTarget,
            windowBackground = windowBg,
            widgetHost = widgetHost,
            jiggleController = jiggleController,
            onLaunchApp = { app -> launchApp(app) },
            onOpenFolder = { folder ->
                folderModalController.open(folder, currentState, effectivePalette())
            },
            onRemoveItem = { item -> removeGridItem(item) },
            onEmptyLongPress = { openCustomizationSheet() },
            onOpenSpotlight = { binding.spotlightOverlay.show() },
            onEnterJiggleMode = { model.setJiggleMode(true) }
        )

        binding.workspacePager.adapter = pagerAdapter
        binding.workspacePager.offscreenPageLimit = 2
        binding.workspacePager.registerOnPageChangeCallback(object :
            ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                val isAppLibrary = position == pagerAdapter.itemCount - 1
                binding.bottomChrome.visibility = if (isAppLibrary) View.GONE else View.VISIBLE
                updatePageIndicator(position)
            }
        })

        binding.searchPill.setOnClickListener {
            binding.spotlightOverlay.show()
        }

        binding.spotlightOverlay.onAppClick = { app ->
            launchApp(app)
        }

        lifecycleScope.launch {
            combine(model.state, paletteManager.paletteState) { state, palette ->
                state to palette
            }.collect { (state, palette) ->
                currentState = state
                currentPalette = palette
                renderAll(state, effectivePalette())
            }
        }

        model.initialize()
        paletteManager.extractFromWallpaper()
    }

    override fun onStart() {
        super.onStart()
        widgetHost.startListening()
    }

    override fun onResume() {
        super.onResume()
        model.refreshApps()
        paletteManager.extractFromWallpaper()
    }

    override fun onStop() {
        super.onStop()
        widgetHost.stopListening()
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        widgetHost.handleActivityResult(
            activity = this,
            requestCode = requestCode,
            resultCode = resultCode,
            data = data,
            onWidgetReady = { appWidgetId ->
                addSystemWidgetToWorkspace(appWidgetId, pendingWidgetSpanX, pendingWidgetSpanY)
            },
            onWidgetCancelled = { _ -> }
        )
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        if (binding.spotlightOverlay.isShowing()) {
            binding.spotlightOverlay.dismiss()
        }
        if (folderModalController.isOpen) {
            folderModalController.close()
        }
        if (currentState.isJiggleMode) {
            model.setJiggleMode(false)
        }
        binding.workspacePager.setCurrentItem(0, true)
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        when {
            binding.spotlightOverlay.isShowing() -> binding.spotlightOverlay.dismiss()
            folderModalController.isOpen -> folderModalController.close()
            pagerAdapter.getAppLibraryPage()?.isCategoryExpanded() == true -> {
                pagerAdapter.getAppLibraryPage()?.closeExpandedCategory()
            }
            currentState.isJiggleMode -> model.setJiggleMode(false)
            binding.workspacePager.currentItem != 0 -> binding.workspacePager.setCurrentItem(0, true)
            else -> Unit
        }
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                gestureStartX = ev.rawX
                gestureStartY = ev.rawY
                gestureHandled = false
            }
            MotionEvent.ACTION_MOVE -> {
                if (!gestureHandled && !binding.spotlightOverlay.isShowing() && !folderModalController.isOpen) {
                    val dx = ev.rawX - gestureStartX
                    val dy = ev.rawY - gestureStartY
                    val isWorkspacePage = binding.workspacePager.currentItem < pagerAdapter.itemCount - 1
                    if (isWorkspacePage && !currentState.isJiggleMode &&
                        dy > touchSlop * 2.5f && abs(dy) > abs(dx) * 1.5f
                    ) {
                        gestureHandled = true
                        val statusBarZone = getStatusBarHeight() + (24 * resources.displayMetrics.density)
                        if (gestureStartY <= statusBarZone) {
                            expandNotificationShade()
                        } else {
                            binding.spotlightOverlay.show()
                        }
                        return true
                    }
                }
            }
        }
        return super.dispatchTouchEvent(ev)
    }

    private fun renderAll(state: LauncherState, palette: GlassPaletteState) {
        updateStatusBarAppearance(palette)

        pagerAdapter.submitState(state, palette)
        binding.searchPill.applyPalette(palette)
        binding.dockView.applyPalette(palette)
        binding.dockView.bindDock(
            state = state,
            palette = palette,
            onLaunchApp = { app -> launchApp(app) },
            onLongPressSlot = { _, _, _ ->
                if (!state.isJiggleMode) {
                    model.setJiggleMode(true)
                }
            },
            onRemoveSlot = { slotIndex -> model.setDockItem(slotIndex, null) }
        )
        jiggleController.setJiggleEnabled(binding.dockView.getSlotViews(), state.isJiggleMode)

        binding.spotlightOverlay.setApps(state.apps, state.recentApps)
        binding.spotlightOverlay.setIconStyle(state.iconStyle)
        binding.spotlightOverlay.applyPalette(palette)

        folderModalController.updateIfOpen(state, palette)
        updatePageIndicator(binding.workspacePager.currentItem)
    }

    private fun effectivePalette(): GlassPaletteState {
        val alpha = customTintAlpha ?: return currentPalette
        val alphaByte = (alpha.coerceIn(0f, 0.8f) * 255).toInt()
        val base = if (currentPalette.isDarkWallpaper) currentPalette.dominantColor else Color.WHITE
        return currentPalette.copy(tintOverlayColor = ColorUtils.setAlphaComponent(base, alphaByte))
    }

    private fun updatePageIndicator(activePage: Int) {
        val totalWorkspacePages = currentState.pageCount.coerceAtLeast(1)
        val container = binding.pageIndicator
        container.removeAllViews()
        val density = resources.displayMetrics.density
        val dotSize = (7 * density).toInt()
        val margin = (4 * density).toInt()

        for (i in 0 until totalWorkspacePages) {
            val dot = ImageView(this).apply {
                setImageResource(
                    if (i == activePage) R.drawable.bg_page_dot_active else R.drawable.bg_page_dot_inactive
                )
                layoutParams = LinearLayout.LayoutParams(dotSize, dotSize).apply {
                    setMargins(margin, 0, margin, 0)
                }
            }
            container.addView(dot)
        }
    }

    private fun openCustomizationSheet() {
        val sheet = CustomizationSheetDialog().apply {
            initialIconStyle = currentState.iconStyle
            initialJiggleMode = currentState.isJiggleMode
            initialTintAlpha = prefs.getGlassTintAlpha()
            onIconStyleSelected = { style -> model.setIconStyle(style) }
            onTintAlphaChanged = { alpha ->
                prefs.setGlassTintAlpha(alpha)
                customTintAlpha = alpha
                renderAll(currentState, effectivePalette())
            }
            onToggleJiggleMode = { enabled -> model.setJiggleMode(enabled) }
            onAddWidgetClick = { openWidgetPicker() }
            onPickWallpaperClick = {
                try {
                    startActivity(Intent(Intent.ACTION_SET_WALLPAPER))
                } catch (_: Exception) {
                }
            }
        }
        sheet.show(supportFragmentManager, "customize_home")
    }

    private fun openWidgetPicker() {
        val picker = WidgetPickerBottomSheet().apply {
            onBuiltInWidgetSelected = { type, spanX, spanY ->
                addBuiltInWidgetToWorkspace(type, spanX, spanY)
            }
            onSystemWidgetSelected = { provider, spanX, spanY ->
                requestSystemWidgetBind(provider, spanX, spanY)
            }
        }
        picker.show(supportFragmentManager, "widget_picker")
    }

    private fun addBuiltInWidgetToWorkspace(type: BuiltInWidgetType, spanX: Int, spanY: Int) {
        val targetPage = binding.workspacePager.currentItem
            .coerceIn(0, (currentState.pageCount - 1).coerceAtLeast(0))
        val (cellX, cellY) = findFreeRegion(targetPage, spanX, spanY)
        val item = GridItem.WidgetItem(
            id = "widget_builtin_${UUID.randomUUID()}",
            isBuiltIn = true,
            builtInType = type,
            spanX = spanX,
            spanY = spanY,
            page = targetPage,
            cellX = cellX,
            cellY = cellY
        )
        model.addGridItem(item)
    }

    private fun requestSystemWidgetBind(provider: AppWidgetProviderInfo, spanX: Int, spanY: Int) {
        pendingWidgetSpanX = spanX
        pendingWidgetSpanY = spanY
        val appWidgetId = widgetHost.allocateAppWidgetId()
        val allowed = widgetHost.bindAppWidgetIdIfAllowed(appWidgetId, provider.provider)
        if (allowed) {
            if (widgetHost.needsConfigure(provider)) {
                widgetHost.startConfigureActivity(this, appWidgetId)
            } else {
                addSystemWidgetToWorkspace(appWidgetId, spanX, spanY)
            }
        } else {
            @Suppress("DEPRECATION")
            startActivityForResult(
                widgetHost.createBindIntent(appWidgetId, provider),
                GlassAppWidgetHost.REQUEST_BIND_APPWIDGET
            )
        }
    }

    private fun addSystemWidgetToWorkspace(appWidgetId: Int, spanX: Int, spanY: Int) {
        val targetPage = binding.workspacePager.currentItem
            .coerceIn(0, (currentState.pageCount - 1).coerceAtLeast(0))
        val (cellX, cellY) = findFreeRegion(targetPage, spanX, spanY)
        val item = GridItem.WidgetItem(
            id = "widget_sys_${appWidgetId}_${UUID.randomUUID()}",
            isBuiltIn = false,
            builtInType = null,
            appWidgetId = appWidgetId,
            spanX = spanX,
            spanY = spanY,
            page = targetPage,
            cellX = cellX,
            cellY = cellY
        )
        model.addGridItem(item)
    }

    private fun findFreeRegion(page: Int, spanX: Int, spanY: Int): Pair<Int, Int> {
        val occupied = Array(GridStateStore.GRID_COLUMNS) { BooleanArray(GridStateStore.GRID_ROWS) }
        currentState.gridItems.filter { it.page == page }.forEach { item ->
            for (x in item.cellX until (item.cellX + item.spanX).coerceAtMost(GridStateStore.GRID_COLUMNS)) {
                for (y in item.cellY until (item.cellY + item.spanY).coerceAtMost(GridStateStore.GRID_ROWS)) {
                    occupied[x][y] = true
                }
            }
        }
        for (y in 0..(GridStateStore.GRID_ROWS - spanY)) {
            for (x in 0..(GridStateStore.GRID_COLUMNS - spanX)) {
                var fits = true
                for (dx in 0 until spanX) {
                    for (dy in 0 until spanY) {
                        if (occupied[x + dx][y + dy]) {
                            fits = false
                            break
                        }
                    }
                    if (!fits) break
                }
                if (fits) return x to y
            }
        }
        return 0 to 0
    }

    private fun removeGridItem(item: GridItem) {
        if (item is GridItem.WidgetItem && !item.isBuiltIn && item.appWidgetId != -1) {
            widgetHost.deleteAppWidgetId(item.appWidgetId)
        }
        model.removeGridItem(item.id)
    }

    private fun launchApp(app: AppInfo) {
        val intent = packageManager.getLaunchIntentForPackage(app.packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } ?: return
        try {
            startActivity(intent)
            model.recordAppLaunch(app)
        } catch (_: Exception) {
        }
    }

    private fun configureTranslucentStatusBar() {
        window.clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS)
        window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
        window.statusBarColor = Color.TRANSPARENT
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
    }

    private fun updateStatusBarAppearance(palette: GlassPaletteState) {
        @Suppress("DEPRECATION")
        var flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
        if (!palette.isDarkWallpaper) {
            @Suppress("DEPRECATION")
            flags = flags or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        }
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = flags
    }

    private fun getStatusBarHeight(): Int {
        val resId = resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (resId > 0) resources.getDimensionPixelSize(resId) else 0
    }

    @SuppressLint("WrongConstant", "PrivateApi")
    private fun expandNotificationShade() {
        try {
            val service = getSystemService("statusbar") ?: return
            val statusBarManager = Class.forName("android.app.StatusBarManager")
            val expand = statusBarManager.getMethod("expandNotificationsPanel")
            expand.invoke(service)
        } catch (_: Exception) {
        }
    }
}
