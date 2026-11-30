package com.minima.launcher.system

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import android.provider.Settings as AndroidSettings

object SystemActions {
    /** Opens the notification shade (used by the swipe-down gesture). */
    @SuppressLint("WrongConstant", "PrivateApi")
    fun expandNotifications(context: Context): Boolean = runCatching {
        val service = context.getSystemService("statusbar")
        Class.forName("android.app.StatusBarManager").getMethod("expandNotificationsPanel").invoke(service)
    }.isSuccess

    fun start(context: Context, intent: Intent): Boolean = runCatching {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.isSuccess

    fun openClock(context: Context) = start(context, Intent(AlarmClock.ACTION_SHOW_ALARMS))

    fun openBatterySettings(context: Context) =
        start(context, Intent(AndroidSettings.ACTION_BATTERY_SAVER_SETTINGS)) ||
            start(context, Intent(AndroidSettings.ACTION_SETTINGS))

    fun openHomeSettings(context: Context) =
        start(context, Intent(AndroidSettings.ACTION_HOME_SETTINGS)) ||
            start(context, Intent(AndroidSettings.ACTION_SETTINGS))

    fun openStorePage(context: Context) {
        val pkg = context.packageName
        start(context, Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg"))) ||
            start(context, Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$pkg")))
    }
}
