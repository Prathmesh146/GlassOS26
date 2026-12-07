package com.glassos26.launcher.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

class AppRepository(private val context: Context) {

    private val _apps = MutableStateFlow<List<AppInfo>>(emptyList())
    val apps: StateFlow<List<AppInfo>> = _apps.asStateFlow()

    private val _categorizedApps = MutableStateFlow<Map<AppCategory, List<AppInfo>>>(emptyMap())
    val categorizedApps: StateFlow<Map<AppCategory, List<AppInfo>>> = _categorizedApps.asStateFlow()

    suspend fun refreshApps() {
        val loaded = withContext(Dispatchers.IO) {
            queryLaunchableApps()
        }
        _apps.value = loaded
        _categorizedApps.value = groupByCategory(loaded)
    }

    private fun queryLaunchableApps(): List<AppInfo> {
        val pm: PackageManager = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val selfPackage = context.packageName
        val resolveInfos = pm.queryIntentActivities(intent, 0)

        return resolveInfos
            .asSequence()
            .filter { it.activityInfo != null && it.activityInfo.packageName != selfPackage }
            .map { resolveInfo ->
                val activityInfo = resolveInfo.activityInfo
                val appInfo = activityInfo.applicationInfo
                val label = resolveInfo.loadLabel(pm)?.toString()?.trim().orEmpty()
                    .ifEmpty { activityInfo.packageName }
                val icon = try {
                    resolveInfo.loadIcon(pm)
                } catch (_: Exception) {
                    null
                }
                val category = resolveCategory(
                    packageName = activityInfo.packageName,
                    appInfoCategory = appInfo.category
                )
                AppInfo(
                    label = label,
                    packageName = activityInfo.packageName,
                    activityName = activityInfo.name,
                    category = category,
                    icon = icon
                )
            }
            .distinctBy { it.componentKey }
            .sortedBy { it.label.lowercase() }
            .toList()
    }

    companion object {
        fun resolveCategory(packageName: String, appInfoCategory: Int): AppCategory {
            val fromSystem = when (appInfoCategory) {
                ApplicationInfo.CATEGORY_SOCIAL -> AppCategory.SOCIAL
                ApplicationInfo.CATEGORY_PRODUCTIVITY -> AppCategory.PRODUCTIVITY
                ApplicationInfo.CATEGORY_VIDEO,
                ApplicationInfo.CATEGORY_AUDIO,
                ApplicationInfo.CATEGORY_IMAGE -> AppCategory.ENTERTAINMENT
                ApplicationInfo.CATEGORY_GAME -> AppCategory.GAMES
                ApplicationInfo.CATEGORY_MAPS,
                ApplicationInfo.CATEGORY_NEWS -> AppCategory.UTILITIES
                else -> null
            }
            if (fromSystem != null) return fromSystem

            val pkg = packageName.lowercase()
            return when {
                pkg.contains("whatsapp") || pkg.contains("telegram") || pkg.contains("discord") ||
                    pkg.contains("instagram") || pkg.contains("facebook") || pkg.contains("twitter") ||
                    pkg.contains("snapchat") || pkg.contains("signal") || pkg.contains("messaging") ||
                    pkg.contains("dialer") || pkg.contains("contacts") -> AppCategory.SOCIAL

                pkg.contains("docs") || pkg.contains("sheets") || pkg.contains("slides") ||
                    pkg.contains("notes") || pkg.contains("keep") || pkg.contains("calendar") ||
                    pkg.contains("mail") || pkg.contains("gmail") || pkg.contains("outlook") ||
                    pkg.contains("notion") || pkg.contains("drive") -> AppCategory.PRODUCTIVITY

                pkg.contains("youtube") || pkg.contains("spotify") || pkg.contains("netflix") ||
                    pkg.contains("music") || pkg.contains("video") || pkg.contains("twitch") ||
                    pkg.contains("plex") || pkg.contains("gallery") || pkg.contains("photos") ||
                    pkg.contains("camera") -> AppCategory.ENTERTAINMENT

                pkg.contains("game") || pkg.contains("playgames") || pkg.contains("minecraft") ||
                    pkg.contains("roblox") -> AppCategory.GAMES

                pkg.contains("settings") || pkg.contains("calculator") || pkg.contains("clock") ||
                    pkg.contains("deskclock") || pkg.contains("files") || pkg.contains("browser") ||
                    pkg.contains("chrome") || pkg.contains("maps") || pkg.contains("weather") ||
                    pkg.contains("vending") -> AppCategory.UTILITIES

                else -> AppCategory.OTHER
            }
        }

        fun groupByCategory(apps: List<AppInfo>): Map<AppCategory, List<AppInfo>> {
            val grouped = apps.groupBy { it.category }
            return AppCategory.values()
                .mapNotNull { category ->
                    val list = grouped[category]
                    if (list.isNullOrEmpty()) null else category to list
                }
                .toMap()
        }
    }
}
