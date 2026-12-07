package com.glassos26.launcher.widgets

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle

/**
 * Wraps [AppWidgetHost] (hostId = 1026) and [AppWidgetManager] to manage
 * binding, configuration, and view creation for system AppWidgets.
 */
class GlassAppWidgetHost(private val context: Context) {

    companion object {
        const val HOST_ID = 1026
        const val REQUEST_BIND_APPWIDGET = 2001
        const val REQUEST_CONFIGURE_APPWIDGET = 2002
    }

    val appWidgetManager: AppWidgetManager = AppWidgetManager.getInstance(context.applicationContext)
    val appWidgetHost: AppWidgetHost = AppWidgetHost(context.applicationContext, HOST_ID)

    private var listening = false

    fun startListening() {
        if (!listening) {
            appWidgetHost.startListening()
            listening = true
        }
    }

    fun stopListening() {
        if (listening) {
            appWidgetHost.stopListening()
            listening = false
        }
    }

    fun getInstalledProviders(): List<AppWidgetProviderInfo> {
        return appWidgetManager.installedProviders ?: emptyList()
    }

    fun allocateAppWidgetId(): Int {
        return appWidgetHost.allocateAppWidgetId()
    }

    fun deleteAppWidgetId(appWidgetId: Int) {
        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            appWidgetHost.deleteAppWidgetId(appWidgetId)
        }
    }

    fun bindAppWidgetIdIfAllowed(
        appWidgetId: Int,
        provider: ComponentName,
        options: Bundle? = null
    ): Boolean {
        return appWidgetManager.bindAppWidgetIdIfAllowed(appWidgetId, provider, options)
    }

    fun createBindIntent(appWidgetId: Int, provider: AppWidgetProviderInfo): Intent {
        return Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, provider.provider)
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, provider.profile)
        }
    }

    fun needsConfigure(info: AppWidgetProviderInfo): Boolean {
        return info.configure != null
    }

    fun startConfigureActivity(
        activity: Activity,
        appWidgetId: Int,
        requestCode: Int = REQUEST_CONFIGURE_APPWIDGET
    ) {
        try {
            appWidgetHost.startAppWidgetConfigureActivityForResult(
                activity,
                appWidgetId,
                0,
                requestCode,
                null
            )
        } catch (_: Exception) {
            // Fallback if provider configure activity cannot be launched
        }
    }

    fun createView(appWidgetId: Int): AppWidgetHostView? {
        val info = appWidgetManager.getAppWidgetInfo(appWidgetId) ?: return null
        return appWidgetHost.createView(context, appWidgetId, info).apply {
            setAppWidget(appWidgetId, info)
        }
    }

    /**
     * Handles activity results from [REQUEST_BIND_APPWIDGET] and [REQUEST_CONFIGURE_APPWIDGET].
     * Returns true if the requestCode was handled.
     */
    fun handleActivityResult(
        activity: Activity,
        requestCode: Int,
        resultCode: Int,
        data: Intent?,
        onWidgetReady: (appWidgetId: Int) -> Unit,
        onWidgetCancelled: (appWidgetId: Int) -> Unit
    ): Boolean {
        val appWidgetId = data?.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        return when (requestCode) {
            REQUEST_BIND_APPWIDGET -> {
                if (resultCode == Activity.RESULT_OK && appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    val info = appWidgetManager.getAppWidgetInfo(appWidgetId)
                    if (info != null && needsConfigure(info)) {
                        startConfigureActivity(activity, appWidgetId, REQUEST_CONFIGURE_APPWIDGET)
                    } else {
                        onWidgetReady(appWidgetId)
                    }
                } else {
                    if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                        deleteAppWidgetId(appWidgetId)
                    }
                    onWidgetCancelled(appWidgetId)
                }
                true
            }
            REQUEST_CONFIGURE_APPWIDGET -> {
                if (resultCode == Activity.RESULT_OK && appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    onWidgetReady(appWidgetId)
                } else {
                    if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                        deleteAppWidgetId(appWidgetId)
                    }
                    onWidgetCancelled(appWidgetId)
                }
                true
            }
            else -> false
        }
    }
}
