package com.glassos26.launcher.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class LauncherState(
    val apps: List<AppInfo> = emptyList(),
    val categorizedApps: Map<AppCategory, List<AppInfo>> = emptyMap(),
    val gridItems: List<GridItem> = emptyList(),
    val dockItems: List<GridItem.AppShortcut?> = List(GridStateStore.DOCK_SLOTS) { null },
    val pageCount: Int = 2,
    val iconStyle: IconStyle = IconStyle.LIGHT,
    val isJiggleMode: Boolean = false,
    val recentApps: List<AppInfo> = emptyList()
)

class LauncherModel(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = LauncherPrefs(appContext)
    private val store = GridStateStore(prefs)
    private val repository = AppRepository(appContext)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(
        LauncherState(
            gridItems = store.loadItems(),
            dockItems = store.loadDock(),
            pageCount = prefs.getPageCount(),
            iconStyle = prefs.getIconStyle()
        )
    )
    val state: StateFlow<LauncherState> = _state.asStateFlow()

    fun initialize() {
        refreshApps()
    }

    fun refreshApps() {
        scope.launch {
            repository.refreshApps()
            val apps = repository.apps.value
            val categorized = repository.categorizedApps.value
            val recent = resolveRecentApps(apps)

            _state.update { current ->
                current.copy(
                    apps = apps,
                    categorizedApps = categorized,
                    recentApps = recent
                )
            }
            seedDefaultLayoutIfEmpty(apps)
        }
    }

    fun setIconStyle(style: IconStyle) {
        prefs.setIconStyle(style)
        _state.update { it.copy(iconStyle = style) }
    }

    fun setJiggleMode(enabled: Boolean) {
        _state.update { it.copy(isJiggleMode = enabled) }
    }

    fun addGridItem(item: GridItem) {
        val updated = _state.value.gridItems.filterNot { it.id == item.id } + item
        val newPageCount = maxOf(_state.value.pageCount, item.page + 1)
        prefs.setPageCount(newPageCount)
        store.saveItems(updated)
        _state.update { it.copy(gridItems = updated, pageCount = newPageCount) }
    }

    fun updateGridItem(item: GridItem) {
        val updated = _state.value.gridItems.map { if (it.id == item.id) item else it }
        store.saveItems(updated)
        _state.update { it.copy(gridItems = updated) }
    }

    fun removeGridItem(itemId: String) {
        val updated = _state.value.gridItems.filterNot { it.id == itemId }
        store.saveItems(updated)
        _state.update { it.copy(gridItems = updated) }
    }

    fun moveGridItem(itemId: String, toPage: Int, toCellX: Int, toCellY: Int) {
        val clampedX = toCellX.coerceIn(0, GridStateStore.GRID_COLUMNS - 1)
        val clampedY = toCellY.coerceIn(0, GridStateStore.GRID_ROWS - 1)
        val updated = _state.value.gridItems.map { item ->
            if (item.id != itemId) {
                item
            } else {
                when (item) {
                    is GridItem.AppShortcut -> item.copy(page = toPage, cellX = clampedX, cellY = clampedY)
                    is GridItem.FolderItem -> item.copy(page = toPage, cellX = clampedX, cellY = clampedY)
                    is GridItem.WidgetItem -> item.copy(page = toPage, cellX = clampedX, cellY = clampedY)
                }
            }
        }
        val newPageCount = maxOf(_state.value.pageCount, toPage + 1)
        prefs.setPageCount(newPageCount)
        store.saveItems(updated)
        _state.update { it.copy(gridItems = updated, pageCount = newPageCount) }
    }

    fun createFolder(
        targetShortcutId: String,
        draggedShortcutId: String,
        title: String = "Folder"
    ) {
        val items = _state.value.gridItems
        val target = items.firstOrNull { it.id == targetShortcutId } as? GridItem.AppShortcut ?: return
        val dragged = items.firstOrNull { it.id == draggedShortcutId } as? GridItem.AppShortcut ?: return
        if (target.id == dragged.id) return

        val folder = GridItem.FolderItem(
            id = "folder_${UUID.randomUUID()}",
            title = title,
            items = listOf(target, dragged),
            page = target.page,
            cellX = target.cellX,
            cellY = target.cellY
        )
        val updated = items.filterNot { it.id == target.id || it.id == dragged.id } + folder
        store.saveItems(updated)
        _state.update { it.copy(gridItems = updated) }
    }

    fun addToFolder(folderId: String, shortcut: GridItem.AppShortcut) {
        val items = _state.value.gridItems
        val updated = items.mapNotNull { item ->
            when {
                item.id == shortcut.id -> null
                item.id == folderId && item is GridItem.FolderItem -> {
                    item.copy(items = item.items + shortcut)
                }
                else -> item
            }
        }
        store.saveItems(updated)
        _state.update { it.copy(gridItems = updated) }
    }

    fun renameFolder(folderId: String, newTitle: String) {
        val cleanTitle = newTitle.trim().ifEmpty { "Folder" }
        val updated = _state.value.gridItems.map { item ->
            if (item.id == folderId && item is GridItem.FolderItem) {
                item.copy(title = cleanTitle)
            } else {
                item
            }
        }
        store.saveItems(updated)
        _state.update { it.copy(gridItems = updated) }
    }

    fun removeFromFolder(folderId: String, shortcutId: String) {
        val items = _state.value.gridItems
        val folder = items.firstOrNull { it.id == folderId } as? GridItem.FolderItem ?: return
        val remaining = folder.items.filterNot { it.id == shortcutId }
        val updated = when {
            remaining.isEmpty() -> items.filterNot { it.id == folderId }
            remaining.size == 1 -> {
                val single = remaining.first().copy(
                    page = folder.page,
                    cellX = folder.cellX,
                    cellY = folder.cellY
                )
                items.filterNot { it.id == folderId } + single
            }
            else -> items.map {
                if (it.id == folderId) folder.copy(items = remaining) else it
            }
        }
        store.saveItems(updated)
        _state.update { it.copy(gridItems = updated) }
    }

    fun setDockItem(slotIndex: Int, shortcut: GridItem.AppShortcut?) {
        if (slotIndex !in 0 until GridStateStore.DOCK_SLOTS) return
        val updatedDock = _state.value.dockItems.toMutableList()
        updatedDock[slotIndex] = shortcut
        store.saveDock(updatedDock)
        _state.update { it.copy(dockItems = updatedDock) }
    }

    fun addPage() {
        val nextCount = _state.value.pageCount + 1
        prefs.setPageCount(nextCount)
        _state.update { it.copy(pageCount = nextCount) }
    }

    fun recordAppLaunch(app: AppInfo) {
        prefs.addRecentPackage(app.packageName)
        val recent = resolveRecentApps(_state.value.apps)
        _state.update { it.copy(recentApps = recent) }
    }

    fun findApp(packageName: String, activityName: String): AppInfo? {
        return _state.value.apps.firstOrNull {
            it.packageName == packageName && it.activityName == activityName
        } ?: _state.value.apps.firstOrNull { it.packageName == packageName }
    }

    private fun resolveRecentApps(apps: List<AppInfo>): List<AppInfo> {
        val recentPackages = prefs.getRecentPackages()
        val byPackage = apps.associateBy { it.packageName }
        val resolved = recentPackages.mapNotNull { byPackage[it] }
        return if (resolved.isNotEmpty()) resolved else apps.take(4)
    }

    private fun seedDefaultLayoutIfEmpty(apps: List<AppInfo>) {
        if (_state.value.gridItems.isNotEmpty() || apps.isEmpty()) return

        val clockWidget = GridItem.WidgetItem(
            id = "widget_default_clock",
            isBuiltIn = true,
            builtInType = BuiltInWidgetType.CLOCK,
            spanX = 2,
            spanY = 2,
            page = 0,
            cellX = 0,
            cellY = 0
        )
        val batteryWidget = GridItem.WidgetItem(
            id = "widget_default_battery",
            isBuiltIn = true,
            builtInType = BuiltInWidgetType.BATTERY,
            spanX = 2,
            spanY = 2,
            page = 0,
            cellX = 2,
            cellY = 0
        )

        val dockApps = apps.take(GridStateStore.DOCK_SLOTS)
        val dock = List(GridStateStore.DOCK_SLOTS) { index ->
            dockApps.getOrNull(index)?.let { app ->
                GridItem.AppShortcut(
                    id = "dock_${app.packageName}_$index",
                    packageName = app.packageName,
                    activityName = app.activityName,
                    label = app.label,
                    page = -1,
                    cellX = index,
                    cellY = 0
                )
            }
        }

        val page0Apps = apps.drop(GridStateStore.DOCK_SLOTS).take(16)
        val shortcuts = page0Apps.mapIndexed { idx, app ->
            val cellX = idx % GridStateStore.GRID_COLUMNS
            val cellY = 2 + (idx / GridStateStore.GRID_COLUMNS)
            GridItem.AppShortcut(
                id = "shortcut_${app.packageName}_$idx",
                packageName = app.packageName,
                activityName = app.activityName,
                label = app.label,
                page = 0,
                cellX = cellX,
                cellY = cellY
            )
        }

        val initialGrid = listOf(clockWidget, batteryWidget) + shortcuts
        store.saveItems(initialGrid)
        store.saveDock(dock)
        _state.update {
            it.copy(
                gridItems = initialGrid,
                dockItems = dock,
                pageCount = maxOf(it.pageCount, 2)
            )
        }
    }
}
