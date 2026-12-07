package com.glassos26.launcher.data

import org.json.JSONArray
import org.json.JSONObject

class GridStateStore(private val prefs: LauncherPrefs) {

    fun loadItems(): List<GridItem> {
        val raw = prefs.getGridJson() ?: return emptyList()
        return deserializeItems(raw)
    }

    fun saveItems(items: List<GridItem>) {
        prefs.setGridJson(serializeItems(items))
    }

    fun loadDock(): List<GridItem.AppShortcut?> {
        val raw = prefs.getDockJson() ?: return List(DOCK_SLOTS) { null }
        return deserializeDock(raw)
    }

    fun saveDock(dock: List<GridItem.AppShortcut?>) {
        prefs.setDockJson(serializeDock(dock))
    }

    companion object {
        const val GRID_COLUMNS = 4
        const val GRID_ROWS = 6
        const val DOCK_SLOTS = 4

        private const val TYPE_SHORTCUT = "shortcut"
        private const val TYPE_FOLDER = "folder"
        private const val TYPE_WIDGET = "widget"

        fun serializeItems(items: List<GridItem>): String {
            val array = JSONArray()
            items.forEach { item ->
                array.put(itemToJson(item))
            }
            return array.toString()
        }

        fun deserializeItems(json: String): List<GridItem> {
            if (json.isBlank()) return emptyList()
            return try {
                val array = JSONArray(json)
                buildList {
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        jsonToItem(obj)?.let { add(it) }
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }

        fun serializeDock(dock: List<GridItem.AppShortcut?>): String {
            val array = JSONArray()
            for (slot in 0 until DOCK_SLOTS) {
                val item = dock.getOrNull(slot)
                if (item == null) {
                    array.put(JSONObject.NULL)
                } else {
                    array.put(itemToJson(item))
                }
            }
            return array.toString()
        }

        fun deserializeDock(json: String): List<GridItem.AppShortcut?> {
            val result = MutableList<GridItem.AppShortcut?>(DOCK_SLOTS) { null }
            if (json.isBlank()) return result
            return try {
                val array = JSONArray(json)
                for (slot in 0 until minOf(DOCK_SLOTS, array.length())) {
                    if (array.isNull(slot)) continue
                    val obj = array.optJSONObject(slot) ?: continue
                    val parsed = jsonToItem(obj) as? GridItem.AppShortcut
                    result[slot] = parsed
                }
                result
            } catch (_: Exception) {
                result
            }
        }

        private fun itemToJson(item: GridItem): JSONObject {
            return JSONObject().apply {
                put("id", item.id)
                put("page", item.page)
                put("cellX", item.cellX)
                put("cellY", item.cellY)
                put("spanX", item.spanX)
                put("spanY", item.spanY)
                when (item) {
                    is GridItem.AppShortcut -> {
                        put("type", TYPE_SHORTCUT)
                        put("packageName", item.packageName)
                        put("activityName", item.activityName)
                        put("label", item.label)
                    }
                    is GridItem.FolderItem -> {
                        put("type", TYPE_FOLDER)
                        put("title", item.title)
                        val children = JSONArray()
                        item.items.forEach { child -> children.put(itemToJson(child)) }
                        put("items", children)
                    }
                    is GridItem.WidgetItem -> {
                        put("type", TYPE_WIDGET)
                        put("isBuiltIn", item.isBuiltIn)
                        put("builtInType", item.builtInType?.name ?: "")
                        put("appWidgetId", item.appWidgetId)
                    }
                }
            }
        }

        private fun jsonToItem(obj: JSONObject): GridItem? {
            val id = obj.optString("id", "").takeIf { it.isNotBlank() } ?: return null
            val page = obj.optInt("page", 0)
            val cellX = obj.optInt("cellX", 0).coerceIn(0, GRID_COLUMNS - 1)
            val cellY = obj.optInt("cellY", 0).coerceIn(0, GRID_ROWS - 1)
            val spanX = obj.optInt("spanX", 1).coerceIn(1, GRID_COLUMNS)
            val spanY = obj.optInt("spanY", 1).coerceIn(1, GRID_ROWS)

            return when (obj.optString("type")) {
                TYPE_SHORTCUT -> {
                    val packageName = obj.optString("packageName", "")
                    val activityName = obj.optString("activityName", "")
                    if (packageName.isBlank() || activityName.isBlank()) return null
                    GridItem.AppShortcut(
                        id = id,
                        packageName = packageName,
                        activityName = activityName,
                        label = obj.optString("label", ""),
                        page = page,
                        cellX = cellX,
                        cellY = cellY,
                        spanX = spanX,
                        spanY = spanY
                    )
                }
                TYPE_FOLDER -> {
                    val title = obj.optString("title", "Folder")
                    val childrenArray = obj.optJSONArray("items") ?: JSONArray()
                    val children = buildList {
                        for (i in 0 until childrenArray.length()) {
                            val childObj = childrenArray.optJSONObject(i) ?: continue
                            val child = jsonToItem(childObj) as? GridItem.AppShortcut
                            if (child != null) add(child)
                        }
                    }
                    GridItem.FolderItem(
                        id = id,
                        title = title,
                        items = children,
                        page = page,
                        cellX = cellX,
                        cellY = cellY,
                        spanX = spanX,
                        spanY = spanY
                    )
                }
                TYPE_WIDGET -> {
                    val isBuiltIn = obj.optBoolean("isBuiltIn", false)
                    val builtInName = obj.optString("builtInType", "")
                    val builtInType = BuiltInWidgetType.values().firstOrNull { it.name == builtInName }
                    val appWidgetId = obj.optInt("appWidgetId", -1)
                    GridItem.WidgetItem(
                        id = id,
                        isBuiltIn = isBuiltIn,
                        builtInType = builtInType,
                        appWidgetId = appWidgetId,
                        spanX = spanX,
                        spanY = spanY,
                        page = page,
                        cellX = cellX,
                        cellY = cellY
                    )
                }
                else -> null
            }
        }
    }
}
