package com.glassos26.launcher.data

import android.graphics.drawable.Drawable

data class AppInfo(
    val label: String,
    val packageName: String,
    val activityName: String,
    val category: AppCategory,
    val icon: Drawable? = null
) {
    val componentKey: String
        get() = "$packageName/$activityName"
}
