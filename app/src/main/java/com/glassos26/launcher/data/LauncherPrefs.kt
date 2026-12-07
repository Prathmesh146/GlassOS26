package com.glassos26.launcher.data

import android.content.Context
import android.content.SharedPreferences

class LauncherPrefs(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getIconStyle(): IconStyle {
        val raw = prefs.getString(KEY_ICON_STYLE, IconStyle.LIGHT.name)
        return IconStyle.values().firstOrNull { it.name == raw } ?: IconStyle.LIGHT
    }

    fun setIconStyle(style: IconStyle) {
        prefs.edit().putString(KEY_ICON_STYLE, style.name).apply()
    }

    fun getGlassTintAlpha(): Float = prefs.getFloat(KEY_TINT_ALPHA, DEFAULT_TINT_ALPHA)

    fun setGlassTintAlpha(alpha: Float) {
        prefs.edit().putFloat(KEY_TINT_ALPHA, alpha.coerceIn(0f, 1f)).apply()
    }

    fun getPageCount(): Int = prefs.getInt(KEY_PAGE_COUNT, DEFAULT_PAGE_COUNT).coerceAtLeast(1)

    fun setPageCount(count: Int) {
        prefs.edit().putInt(KEY_PAGE_COUNT, count.coerceAtLeast(1)).apply()
    }

    fun getGridJson(): String? = prefs.getString(KEY_GRID_JSON, null)

    fun setGridJson(json: String) {
        prefs.edit().putString(KEY_GRID_JSON, json).apply()
    }

    fun getDockJson(): String? = prefs.getString(KEY_DOCK_JSON, null)

    fun setDockJson(json: String) {
        prefs.edit().putString(KEY_DOCK_JSON, json).apply()
    }

    fun getRecentPackages(): List<String> {
        val raw = prefs.getString(KEY_RECENT_PACKAGES, "") ?: ""
        if (raw.isBlank()) return emptyList()
        return raw.split(",").filter { it.isNotBlank() }
    }

    fun addRecentPackage(packageName: String) {
        val updated = buildList {
            add(packageName)
            addAll(getRecentPackages().filter { it != packageName })
        }.take(MAX_RECENT_PACKAGES)
        prefs.edit().putString(KEY_RECENT_PACKAGES, updated.joinToString(",")).apply()
    }

    companion object {
        private const val PREFS_NAME = "glassos26_prefs"
        private const val KEY_ICON_STYLE = "icon_style"
        private const val KEY_TINT_ALPHA = "glass_tint_alpha"
        private const val KEY_PAGE_COUNT = "page_count"
        private const val KEY_GRID_JSON = "grid_items_json"
        private const val KEY_DOCK_JSON = "dock_items_json"
        private const val KEY_RECENT_PACKAGES = "recent_packages"

        private const val DEFAULT_TINT_ALPHA = 0.22f
        private const val DEFAULT_PAGE_COUNT = 2
        private const val MAX_RECENT_PACKAGES = 8
    }
}
