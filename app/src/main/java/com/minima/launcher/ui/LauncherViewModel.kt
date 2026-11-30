package com.minima.launcher.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.minima.launcher.LauncherApp
import com.minima.launcher.data.AppInfo
import com.minima.launcher.data.Folder
import com.minima.launcher.data.HomeEntry
import com.minima.launcher.data.LauncherState
import com.minima.launcher.data.Settings
import com.minima.launcher.data.WidgetConfig
import com.minima.launcher.icons.IconPackManager
import com.minima.launcher.system.BatteryMonitor
import com.minima.launcher.system.BatteryStatus
import com.minima.launcher.system.WidgetHostManager
import com.minima.launcher.work.MaintenanceWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

class LauncherViewModel(app: Application) : AndroidViewModel(app) {
    private val c = (app as LauncherApp).container
    private val store = c.store

    val state: StateFlow<LauncherState> = store.state
    val battery: StateFlow<BatteryStatus> = c.battery.status
    val widgetHost: WidgetHostManager = c.widgets

    private val _apps = MutableStateFlow<List<AppInfo>>(emptyList())
    val apps: StateFlow<List<AppInfo>> = _apps.asStateFlow()

    val lowPower: StateFlow<Boolean> =
        combine(state, battery) { s, b -> BatteryMonitor.isLowPower(s.settings.batteryMode, b) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val started = MutableStateFlow(false)
    private var loadJob: Job? = null
    private val unregisterPackages: () -> Unit

    init {
        refreshApps(useCacheFirst = true)
        unregisterPackages = c.repository.observeChanges { refreshApps() }
        viewModelScope.launch {
            state.map { it.settings.iconPack }.distinctUntilChanged().drop(1).collect { refreshApps() }
        }
        // Widgets update only while visible AND not in battery-saver
        viewModelScope.launch {
            combine(started, lowPower) { s, lp -> s && !lp }.distinctUntilChanged()
                .collect { widgetHost.setListening(it) }
        }
    }

    fun onStart() {
        c.battery.start()
        started.value = true
    }

    fun onStop() {
        started.value = false
        c.battery.stop()
    }

    fun refreshApps(useCacheFirst: Boolean = false) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            if (useCacheFirst && _apps.value.isEmpty()) {
                _apps.value = withContext(Dispatchers.IO) { c.repository.cached() }
            }
            val fresh = c.repository.load(state.value.settings.iconPack)
            _apps.value = fresh
            prune(fresh)
        }
    }

    /** Remove uninstalled apps from home and folders. */
    private fun prune(apps: List<AppInfo>) {
        if (apps.isEmpty()) return
        val keys = apps.mapTo(HashSet()) { it.key }
        store.update { s ->
            s.copy(
                home = s.home.filter { e -> HomeEntry.appKey(e)?.let { it in keys } ?: true },
                folders = s.folders.map { f -> f.copy(apps = f.apps.filter { it in keys }) },
            )
        }
    }

    // ---- Apps ----
    fun launch(app: AppInfo) {
        c.repository.launch(app.key)
        if (!state.value.settings.incognito) {
            store.update { it.copy(usage = it.usage + (app.key to (it.usage[app.key] ?: 0) + 1)) }
        }
    }

    fun openAppInfo(app: AppInfo) = c.repository.openAppInfo(app.key)
    fun uninstall(app: AppInfo) = c.repository.uninstall(app.packageName)

    fun renameApp(key: String, label: String) = store.update { s ->
        s.copy(renamed = if (label.isBlank()) s.renamed - key else s.renamed + (key to label))
    }

    fun setHidden(key: String, hidden: Boolean) = store.update { s ->
        if (hidden) {
            s.copy(
                hidden = s.hidden + key,
                home = s.home - HomeEntry.app(key),
                folders = s.folders.map { f -> f.copy(apps = f.apps - key) },
            )
        } else s.copy(hidden = s.hidden - key)
    }

    // ---- Home layout ----
    fun addToHome(key: String) = store.update { s ->
        val e = HomeEntry.app(key)
        if (e in s.home) s else s.copy(home = s.home + e)
    }

    fun removeFromHome(entry: String) = store.update { it.copy(home = it.home - entry) }

    fun moveEntry(entry: String, delta: Int) = store.update { s ->
        val i = s.home.indexOf(entry)
        val j = i + delta
        if (i < 0 || j !in s.home.indices) s
        else s.copy(home = s.home.toMutableList().apply { add(j, removeAt(i)) })
    }

    // ---- Folders ----
    fun createFolder(name: String, firstApp: String?) {
        val folder = Folder(UUID.randomUUID().toString(), name.ifBlank { "Folder" }, listOfNotNull(firstApp))
        store.update { s ->
            val withoutApp = if (firstApp != null) s.home - HomeEntry.app(firstApp) else s.home
            s.copy(folders = s.folders + folder, home = withoutApp + HomeEntry.folder(folder.id))
        }
    }

    fun addToFolder(folderId: String, key: String) = store.update { s ->
        s.copy(
            folders = s.folders.map { f -> if (f.id == folderId && key !in f.apps) f.copy(apps = f.apps + key) else f },
            home = s.home - HomeEntry.app(key),
        )
    }

    fun removeFromFolder(folderId: String, key: String) = store.update { s ->
        s.copy(folders = s.folders.map { f -> if (f.id == folderId) f.copy(apps = f.apps - key) else f })
    }

    fun renameFolder(id: String, name: String) = store.update { s ->
        s.copy(folders = s.folders.map { f -> if (f.id == id) f.copy(name = name) else f })
    }

    fun deleteFolder(id: String) = store.update { s ->
        s.copy(folders = s.folders.filterNot { it.id == id }, home = s.home - HomeEntry.folder(id))
    }

    // ---- Widgets ----
    fun addWidget(id: Int) = store.update { it.copy(widgets = it.widgets + WidgetConfig(id)) }

    fun removeWidget(id: Int) {
        widgetHost.delete(id)
        store.update { s -> s.copy(widgets = s.widgets.filterNot { it.id == id }) }
    }

    fun resizeWidget(id: Int, deltaDp: Int) = store.update { s ->
        s.copy(widgets = s.widgets.map { if (it.id == id) it.copy(heightDp = (it.heightDp + deltaDp).coerceIn(80, 560)) else it })
    }

    fun moveWidget(id: Int, delta: Int) = store.update { s ->
        val i = s.widgets.indexOfFirst { it.id == id }
        val j = i + delta
        if (i < 0 || j !in s.widgets.indices) s
        else s.copy(widgets = s.widgets.toMutableList().apply { add(j, removeAt(i)) })
    }

    // ---- Settings / privacy ----
    fun updateSettings(transform: (Settings) -> Settings) {
        val before = state.value.settings
        store.update { it.copy(settings = transform(it.settings)) }
        val after = state.value.settings
        if (before.periodicUpdates != after.periodicUpdates) {
            MaintenanceWorker.sync(getApplication(), after.periodicUpdates)
        }
    }

    fun toggleIncognito() = updateSettings { it.copy(incognito = !it.incognito) }
    fun clearUsage() = store.update { it.copy(usage = emptyMap()) }

    fun iconPacks(): List<IconPackManager.IconPack> = c.iconPacks.installedPacks()

    // ---- Backup / updates ----
    fun exportBackup(uri: Uri) = c.backup.export(uri)
    fun importBackup(uri: Uri) = c.backup.import(uri)
    fun restoreAutoBackup() = c.backup.restoreLatestAuto()
    fun lastAutoBackupTime(): Long? = c.backup.latestAutoBackup()?.lastModified()
    fun runMaintenanceNow() = MaintenanceWorker.runNow(getApplication())

    override fun onCleared() {
        unregisterPackages()
        super.onCleared()
    }
}
