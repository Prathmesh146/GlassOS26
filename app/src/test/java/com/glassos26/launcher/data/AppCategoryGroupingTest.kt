package com.glassos26.launcher.data

import android.content.pm.ApplicationInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppCategoryGroupingTest {

    @Test
    fun resolveCategory_usesSystemCategoryFirst() {
        assertEquals(
            AppCategory.SOCIAL,
            AppRepository.resolveCategory("com.example.unknown", ApplicationInfo.CATEGORY_SOCIAL)
        )
        assertEquals(
            AppCategory.GAMES,
            AppRepository.resolveCategory("com.example.unknown", ApplicationInfo.CATEGORY_GAME)
        )
        assertEquals(
            AppCategory.ENTERTAINMENT,
            AppRepository.resolveCategory("com.example.unknown", ApplicationInfo.CATEGORY_VIDEO)
        )
        assertEquals(
            AppCategory.PRODUCTIVITY,
            AppRepository.resolveCategory("com.example.unknown", ApplicationInfo.CATEGORY_PRODUCTIVITY)
        )
    }

    @Test
    fun resolveCategory_fallsBackToPackageHeuristics() {
        assertEquals(
            AppCategory.SOCIAL,
            AppRepository.resolveCategory("com.whatsapp", ApplicationInfo.CATEGORY_UNDEFINED)
        )
        assertEquals(
            AppCategory.PRODUCTIVITY,
            AppRepository.resolveCategory("com.google.android.gm.mail", ApplicationInfo.CATEGORY_UNDEFINED)
        )
        assertEquals(
            AppCategory.ENTERTAINMENT,
            AppRepository.resolveCategory("com.spotify.music", ApplicationInfo.CATEGORY_UNDEFINED)
        )
        assertEquals(
            AppCategory.UTILITIES,
            AppRepository.resolveCategory("com.android.chrome", ApplicationInfo.CATEGORY_UNDEFINED)
        )
        assertEquals(
            AppCategory.OTHER,
            AppRepository.resolveCategory("com.custom.vendor.tool", ApplicationInfo.CATEGORY_UNDEFINED)
        )
    }

    @Test
    fun groupByCategory_omitsEmptyCategoriesAndPreservesEnumOrder() {
        val apps = listOf(
            AppInfo("Chrome", "com.android.chrome", "Main", AppCategory.UTILITIES),
            AppInfo("WhatsApp", "com.whatsapp", "Main", AppCategory.SOCIAL),
            AppInfo("Telegram", "org.telegram.messenger", "Main", AppCategory.SOCIAL),
            AppInfo("Custom", "com.custom.app", "Main", AppCategory.OTHER)
        )

        val grouped = AppRepository.groupByCategory(apps)

        assertEquals(
            listOf(AppCategory.SOCIAL, AppCategory.UTILITIES, AppCategory.OTHER),
            grouped.keys.toList()
        )
        assertEquals(2, grouped[AppCategory.SOCIAL]?.size)
        assertFalse(grouped.containsKey(AppCategory.GAMES))
        assertTrue(grouped.containsKey(AppCategory.UTILITIES))
    }
}
