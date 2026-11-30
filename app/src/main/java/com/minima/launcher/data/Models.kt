package com.minima.launcher.data

import androidx.compose.ui.graphics.ImageBitmap

/** An installed, launchable activity. [key] is the flattened ComponentName. */
data class AppInfo(
    val key: String,
    val packageName: String,
    val label: String,
    val icon: ImageBitmap,
)

data class Folder(val id: String, val name: String, val apps: List<String>)

data class WidgetConfig(val id: Int, val heightDp: Int = 180)

enum class ThemeMode { SYSTEM, LIGHT, DARK }
enum class BatteryMode { OFF, AUTO, ALWAYS }
enum class IconShape { ORIGINAL, CIRCLE, SQUIRCLE, SQUARE }
enum class GestureAction { NONE, APP_DRAWER, NOTIFICATIONS, SEARCH, SETTINGS, INCOGNITO }

data class Settings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val iconPack: String? = null,
    val iconShape: IconShape = IconShape.ORIGINAL,
    val showLabels: Boolean = true,
    val gridColumns: Int = 4,
    val gestureNavigation: Boolean = true,
    val swipeUp: GestureAction = GestureAction.APP_DRAWER,
    val swipeDown: GestureAction = GestureAction.NOTIFICATIONS,
    val doubleTap: GestureAction = GestureAction.SETTINGS,
    val animations: Boolean = true,
    val batteryMode: BatteryMode = BatteryMode.AUTO,
    val incognito: Boolean = false,
    val periodicUpdates: Boolean = true,
)

/** Everything the launcher persists. Stored on-device only (fully offline). */
data class LauncherState(
    val settings: Settings = Settings(),
    val home: List<String> = emptyList(),          // HomeEntry strings, in order
    val folders: List<Folder> = emptyList(),
    val hidden: Set<String> = emptySet(),          // private apps
    val renamed: Map<String, String> = emptyMap(), // custom labels
    val usage: Map<String, Int> = emptyMap(),      // launch counts (not recorded in incognito)
    val widgets: List<WidgetConfig> = emptyList(),
)

/** Home screen entries are stored as "app:<componentKey>" or "folder:<folderId>". */
object HomeEntry {
    fun app(key: String) = "app:$key"
    fun folder(id: String) = "folder:$id"
    fun appKey(entry: String): String? = if (entry.startsWith("app:")) entry.removePrefix("app:") else null
    fun folderId(entry: String): String? = if (entry.startsWith("folder:")) entry.removePrefix("folder:") else null
}
