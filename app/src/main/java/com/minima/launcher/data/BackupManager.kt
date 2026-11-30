package com.minima.launcher.data

import android.content.Context
import android.net.Uri
import com.minima.launcher.work.MaintenanceWorker
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Backup / restore of layout, folders, private apps, custom labels and settings.
 * Usage history and widget ids are intentionally NOT exported (privacy + widget ids are device-specific).
 */
class BackupManager(private val context: Context, private val store: LauncherStore) {
    private val autoDir = File(context.filesDir, "backups")

    fun export(uri: Uri): Boolean = runCatching {
        context.contentResolver.openOutputStream(uri, "wt")!!.bufferedWriter().use {
            it.write(backupJson().toString(2))
        }
    }.isSuccess

    fun import(uri: Uri): Boolean = runCatching {
        val text = context.contentResolver.openInputStream(uri)!!.bufferedReader().use { it.readText() }
        restore(JSONObject(text))
    }.isSuccess

    /** Called by the periodic worker. Keeps the 3 newest local backups (available offline). */
    fun writeAutoBackup() {
        autoDir.mkdirs()
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        File(autoDir, "auto-$stamp.json").writeText(backupJson().toString())
        autoDir.listFiles()?.sortedByDescending { it.name }?.drop(3)?.forEach { it.delete() }
    }

    fun latestAutoBackup(): File? = autoDir.listFiles()?.maxByOrNull { it.name }

    fun restoreLatestAuto(): Boolean = runCatching {
        restore(JSONObject(latestAutoBackup()!!.readText()))
    }.isSuccess

    private fun backupJson(): JSONObject =
        StateJson.encode(store.state.value, includeDeviceSpecific = false)
            .put("app", MAGIC)
            .put("createdAt", System.currentTimeMillis())

    private fun restore(json: JSONObject) {
        require(json.optString("app") == MAGIC) { "Not a launcher backup" }
        val restored = StateJson.decode(json)
        store.update { current -> restored.copy(usage = current.usage, widgets = current.widgets) }
        MaintenanceWorker.sync(context, restored.settings.periodicUpdates)
    }

    private companion object {
        const val MAGIC = "minima-launcher"
    }
}
