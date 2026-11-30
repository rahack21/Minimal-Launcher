package com.minima.launcher.icons

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Resources
import android.graphics.drawable.Drawable
import androidx.core.content.res.ResourcesCompat
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory

/**
 * Custom icon support: reads standard icon packs (ADW / Nova / GO format, appfilter.xml)
 * that the user has installed from the Play Store.
 */
class IconPackManager(private val context: Context) {
    data class IconPack(val packageName: String, val label: String)

    private var loadedPack: String? = null
    private var resources: Resources? = null
    private var mapping: Map<String, String> = emptyMap()

    fun installedPacks(): List<IconPack> {
        val pm = context.packageManager
        return THEME_ACTIONS
            .flatMap { action -> runCatching { pm.queryIntentActivities(Intent(action), 0) }.getOrDefault(emptyList()) }
            .map { it.activityInfo.packageName }
            .distinct()
            .mapNotNull { pkg ->
                runCatching { IconPack(pkg, pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()) }.getOrNull()
            }
            .sortedBy { it.label.lowercase() }
    }

    @Synchronized
    fun invalidate() {
        loadedPack = null
        resources = null
        mapping = emptyMap()
    }

    @SuppressLint("DiscouragedApi")
    @Synchronized
    fun iconFor(pack: String?, component: ComponentName): Drawable? {
        if (pack == null) return null
        if (pack != loadedPack) load(pack)
        val res = resources ?: return null
        val name = mapping[component.flattenToString()] ?: return null
        val id = res.getIdentifier(name, "drawable", pack)
        if (id == 0) return null
        return runCatching { ResourcesCompat.getDrawable(res, id, null) }.getOrNull()
    }

    @SuppressLint("DiscouragedApi")
    private fun load(pack: String) {
        loadedPack = pack
        resources = null
        mapping = emptyMap()
        val res = runCatching { context.packageManager.getResourcesForApplication(pack) }.getOrNull() ?: return
        resources = res
        val result = HashMap<String, String>()
        runCatching {
            val xmlId = res.getIdentifier("appfilter", "xml", pack)
            val parser: XmlPullParser = if (xmlId != 0) {
                res.getXml(xmlId)
            } else {
                XmlPullParserFactory.newInstance().newPullParser().apply {
                    setInput(res.assets.open("appfilter.xml"), "UTF-8")
                }
            }
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG && parser.name == "item") {
                    val comp = parser.getAttributeValue(null, "component")
                    val drawable = parser.getAttributeValue(null, "drawable")
                    if (comp != null && drawable != null && comp.startsWith("ComponentInfo{")) {
                        val inner = comp.removePrefix("ComponentInfo{").removeSuffix("}")
                        ComponentName.unflattenFromString(inner)?.let {
                            result.putIfAbsent(it.flattenToString(), drawable)
                        }
                    }
                }
                event = parser.next()
            }
        }
        mapping = result
    }

    private companion object {
        val THEME_ACTIONS = listOf(
            "org.adw.launcher.THEMES",
            "com.gau.go.launcherex.theme",
            "com.novalauncher.THEME",
            "com.teslacoilsw.launcher.THEME",
        )
    }
}
