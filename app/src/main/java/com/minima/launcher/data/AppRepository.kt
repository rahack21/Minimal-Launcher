package com.minima.launcher.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import com.minima.launcher.icons.IconPackManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AppRepository(
    private val context: Context,
    private val iconPacks: IconPackManager,
    private val cache: AppCache,
) {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val user: UserHandle = Process.myUserHandle()
    private val iconSizePx = (context.resources.displayMetrics.density * 56).toInt()

    fun cached(): List<AppInfo> = cache.read()

    /** Queries all launchable activities, applying the selected icon pack. Also refreshes the offline cache. */
    suspend fun load(iconPack: String?): List<AppInfo> = withContext(Dispatchers.IO) {
        val dpi = context.resources.displayMetrics.densityDpi
        val apps = launcherApps.getActivityList(null, user)
            .filter { it.componentName.packageName != context.packageName }
            .map { info ->
                val cn = info.componentName
                val drawable = iconPacks.iconFor(iconPack, cn) ?: info.getIcon(dpi)
                AppInfo(
                    key = cn.flattenToString(),
                    packageName = cn.packageName,
                    label = info.label.toString(),
                    icon = drawable.toBitmap(iconSizePx, iconSizePx).asImageBitmap(),
                )
            }
            .sortedBy { it.label.lowercase() }
        cache.write(apps)
        apps
    }

    fun launch(key: String) {
        val cn = ComponentName.unflattenFromString(key) ?: return
        runCatching { launcherApps.startMainActivity(cn, user, null, null) }
    }

    fun openAppInfo(key: String) {
        val cn = ComponentName.unflattenFromString(key) ?: return
        runCatching { launcherApps.startAppDetailsActivity(cn, user, null, null) }
    }

    fun uninstall(packageName: String) {
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_DELETE, Uri.parse("package:$packageName"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    /** Calls [onChange] whenever apps are installed/removed/updated. Returns an unregister function. */
    fun observeChanges(onChange: () -> Unit): () -> Unit {
        val callback = object : LauncherApps.Callback() {
            override fun onPackageRemoved(packageName: String?, user: UserHandle?) = onChange()
            override fun onPackageAdded(packageName: String?, user: UserHandle?) = onChange()
            override fun onPackageChanged(packageName: String?, user: UserHandle?) = onChange()
            override fun onPackagesAvailable(packageNames: Array<out String>?, user: UserHandle?, replacing: Boolean) = onChange()
            override fun onPackagesUnavailable(packageNames: Array<out String>?, user: UserHandle?, replacing: Boolean) = onChange()
        }
        launcherApps.registerCallback(callback, Handler(Looper.getMainLooper()))
        return { launcherApps.unregisterCallback(callback) }
    }
}
