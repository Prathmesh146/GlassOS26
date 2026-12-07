package com.glassos26.launcher.data

enum class BuiltInWidgetType {
    CLOCK,
    BATTERY,
    CALENDAR,
    FOCUS_TIMER
}

sealed class GridItem {
    abstract val id: String
    abstract val page: Int
    abstract val cellX: Int
    abstract val cellY: Int
    abstract val spanX: Int
    abstract val spanY: Int

    data class AppShortcut(
        override val id: String,
        val packageName: String,
        val activityName: String,
        val label: String = "",
        override val page: Int,
        override val cellX: Int,
        override val cellY: Int,
        override val spanX: Int = 1,
        override val spanY: Int = 1
    ) : GridItem()

    data class FolderItem(
        override val id: String,
        val title: String,
        val items: List<AppShortcut>,
        override val page: Int,
        override val cellX: Int,
        override val cellY: Int,
        override val spanX: Int = 1,
        override val spanY: Int = 1
    ) : GridItem()

    data class WidgetItem(
        override val id: String,
        val isBuiltIn: Boolean,
        val builtInType: BuiltInWidgetType? = null,
        val appWidgetId: Int = -1,
        override val spanX: Int,
        override val spanY: Int,
        override val page: Int,
        override val cellX: Int,
        override val cellY: Int
    ) : GridItem()
}
