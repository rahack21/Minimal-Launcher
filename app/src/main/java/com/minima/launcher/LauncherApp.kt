package com.minima.launcher

import android.app.Application
import com.minima.launcher.data.AppCache
import com.minima.launcher.data.AppRepository
import com.minima.launcher.data.BackupManager
import com.minima.launcher.data.LauncherStore
import com.minima.launcher.icons.IconPackManager
import com.minima.launcher.system.BatteryMonitor
import com.minima.launcher.system.WidgetHostManager
import com.minima.launcher.work.MaintenanceWorker

class LauncherApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        MaintenanceWorker.sync(this, container.store.state.value.settings.periodicUpdates)
    }
}

/** Simple manual dependency container. */
class AppContainer(app: Application) {
    val store = LauncherStore(app)
    val iconPacks = IconPackManager(app)
    val repository = AppRepository(app, iconPacks, AppCache(app))
    val battery = BatteryMonitor(app)
    val widgets = WidgetHostManager(app)
    val backup = BackupManager(app, store)
}
