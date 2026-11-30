package com.minima.launcher.data

import org.json.JSONArray
import org.json.JSONObject

/** JSON (de)serialisation for local storage and backup files. */
object StateJson {
    const val VERSION = 1

    /** [includeDeviceSpecific] = false leaves out usage history and widget ids (used for backups). */
    fun encode(s: LauncherState, includeDeviceSpecific: Boolean = true): JSONObject = JSONObject().apply {
        put("version", VERSION)
        put("settings", encodeSettings(s.settings))
        put("home", JSONArray(s.home))
        put("folders", JSONArray().apply {
            s.folders.forEach { f ->
                put(JSONObject().put("id", f.id).put("name", f.name).put("apps", JSONArray(f.apps)))
            }
        })
        put("hidden", JSONArray(s.hidden.toList()))
        put("renamed", JSONObject().apply { s.renamed.forEach { (k, v) -> put(k, v) } })
        if (includeDeviceSpecific) {
            put("usage", JSONObject().apply { s.usage.forEach { (k, v) -> put(k, v) } })
            put("widgets", JSONArray().apply {
                s.widgets.forEach { put(JSONObject().put("id", it.id).put("height", it.heightDp)) }
            })
        }
    }

    fun decode(o: JSONObject): LauncherState = LauncherState(
        settings = o.optJSONObject("settings")?.let(::decodeSettings) ?: Settings(),
        home = o.optJSONArray("home").strings(),
        folders = o.optJSONArray("folders").objects().map {
            Folder(it.getString("id"), it.optString("name"), it.optJSONArray("apps").strings())
        },
        hidden = o.optJSONArray("hidden").strings().toSet(),
        renamed = o.optJSONObject("renamed").stringMap(),
        usage = o.optJSONObject("usage")?.let { u -> u.keys().asSequence().associateWith { u.optInt(it) } }
            ?: emptyMap(),
        widgets = o.optJSONArray("widgets").objects().map { WidgetConfig(it.getInt("id"), it.optInt("height", 180)) },
    )

    private fun encodeSettings(st: Settings) = JSONObject().apply {
        put("themeMode", st.themeMode.name)
        put("iconPack", st.iconPack ?: JSONObject.NULL)
        put("iconShape", st.iconShape.name)
        put("showLabels", st.showLabels)
        put("gridColumns", st.gridColumns)
        put("gestureNavigation", st.gestureNavigation)
        put("swipeUp", st.swipeUp.name)
        put("swipeDown", st.swipeDown.name)
        put("doubleTap", st.doubleTap.name)
        put("animations", st.animations)
        put("batteryMode", st.batteryMode.name)
        put("incognito", st.incognito)
        put("periodicUpdates", st.periodicUpdates)
    }

    private fun decodeSettings(o: JSONObject): Settings {
        val d = Settings()
        return Settings(
            themeMode = o.enumOr("themeMode", d.themeMode),
            iconPack = if (o.isNull("iconPack")) null else o.optString("iconPack").ifBlank { null },
            iconShape = o.enumOr("iconShape", d.iconShape),
            showLabels = o.optBoolean("showLabels", d.showLabels),
            gridColumns = o.optInt("gridColumns", d.gridColumns).coerceIn(3, 6),
            gestureNavigation = o.optBoolean("gestureNavigation", d.gestureNavigation),
            swipeUp = o.enumOr("swipeUp", d.swipeUp),
            swipeDown = o.enumOr("swipeDown", d.swipeDown),
            doubleTap = o.enumOr("doubleTap", d.doubleTap),
            animations = o.optBoolean("animations", d.animations),
            batteryMode = o.enumOr("batteryMode", d.batteryMode),
            incognito = o.optBoolean("incognito", d.incognito),
            periodicUpdates = o.optBoolean("periodicUpdates", d.periodicUpdates),
        )
    }

    private inline fun <reified T : Enum<T>> JSONObject.enumOr(name: String, default: T): T {
        val v = optString(name)
        return enumValues<T>().firstOrNull { it.name == v } ?: default
    }

    private fun JSONArray?.strings(): List<String> =
        if (this == null) emptyList() else List(length()) { getString(it) }

    private fun JSONArray?.objects(): List<JSONObject> =
        if (this == null) emptyList() else List(length()) { getJSONObject(it) }

    private fun JSONObject?.stringMap(): Map<String, String> =
        if (this == null) emptyMap() else keys().asSequence().associateWith { getString(it) }
}
