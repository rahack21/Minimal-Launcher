package com.minima.launcher.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Offline cache of the app list + icons. The home screen appears instantly
 * from this cache on cold start, before PackageManager has been queried.
 */
class AppCache(context: Context) {
    private val dir = File(context.filesDir, "app_cache")
    private val index = File(dir, "index.json")

    fun read(): List<AppInfo> = runCatching {
        if (!index.exists()) return emptyList()
        val arr = JSONArray(index.readText())
        List(arr.length()) { arr.getJSONObject(it) }.mapNotNull { o ->
            val bmp = BitmapFactory.decodeFile(File(dir, o.getString("file")).path) ?: return@mapNotNull null
            AppInfo(o.getString("key"), o.getString("pkg"), o.getString("label"), bmp.asImageBitmap())
        }
    }.getOrDefault(emptyList())

    @Synchronized
    fun write(apps: List<AppInfo>) {
        runCatching {
            dir.mkdirs()
            val keep = HashSet<String>()
            val arr = JSONArray()
            apps.forEach { app ->
                val name = app.key.replace(Regex("[^A-Za-z0-9._-]"), "_") + ".png"
                keep += name
                File(dir, name).outputStream().use {
                    app.icon.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
                }
                arr.put(
                    JSONObject().put("key", app.key).put("pkg", app.packageName)
                        .put("label", app.label).put("file", name)
                )
            }
            val tmp = File(dir, "index.tmp")
            tmp.writeText(arr.toString())
            tmp.renameTo(index)
            dir.listFiles()?.filter { it.name.endsWith(".png") && it.name !in keep }?.forEach { it.delete() }
        }
    }
}
