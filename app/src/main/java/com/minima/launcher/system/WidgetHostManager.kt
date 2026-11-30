package com.minima.launcher.system

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.Intent

/** Thin wrapper around the platform widget host. */
class WidgetHostManager(private val context: Context) {
    val manager: AppWidgetManager = AppWidgetManager.getInstance(context)
    val host = AppWidgetHost(context, HOST_ID)
    private var listening = false

    /** Widgets only receive updates while listening — paused in background and in battery-saver. */
    fun setListening(on: Boolean) {
        if (on == listening) return
        listening = on
        runCatching { if (on) host.startListening() else host.stopListening() }
    }

    fun providers(): List<AppWidgetProviderInfo> = manager.installedProviders

    fun allocateId(): Int = host.allocateAppWidgetId()

    fun bindIfAllowed(id: Int, provider: AppWidgetProviderInfo): Boolean =
        runCatching { manager.bindAppWidgetIdIfAllowed(id, provider.provider) }.getOrDefault(false)

    fun bindIntent(id: Int, provider: AppWidgetProviderInfo): Intent =
        Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, provider.provider)

    fun needsConfigure(id: Int): Boolean = manager.getAppWidgetInfo(id)?.configure != null

    fun delete(id: Int) = runCatching { host.deleteAppWidgetId(id) }

    fun createView(ctx: Context, id: Int): AppWidgetHostView? {
        val info = manager.getAppWidgetInfo(id) ?: return null
        return runCatching { host.createView(ctx, id, info) }.getOrNull()
    }

    private companion object {
        const val HOST_ID = 0x4D494E
    }
}
