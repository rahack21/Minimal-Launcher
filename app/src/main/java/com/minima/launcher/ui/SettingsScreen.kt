package com.minima.launcher.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import com.minima.launcher.R
import com.minima.launcher.data.AppInfo
import com.minima.launcher.data.BatteryMode
import com.minima.launcher.data.GestureAction
import com.minima.launcher.data.IconShape
import com.minima.launcher.data.LauncherState
import com.minima.launcher.data.ThemeMode
import com.minima.launcher.icons.IconPackManager
import com.minima.launcher.system.BatteryStatus
import com.minima.launcher.system.SystemActions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsScreen(
    vm: LauncherViewModel,
    state: LauncherState,
    battery: BatteryStatus,
    lowPower: Boolean,
    privateApps: List<AppInfo>,
    onAddWidget: () -> Unit,
    onClose: () -> Unit,
) {
    val s = state.settings
    val context = LocalContext.current
    fun toast(res: Int) = Toast.makeText(context, res, Toast.LENGTH_SHORT).show()

    val packs by produceState(initialValue = emptyList<IconPackManager.IconPack>()) {
        value = withContext(Dispatchers.IO) { vm.iconPacks() }
    }
    var backupTick by remember { mutableIntStateOf(0) }
    val lastAuto = remember(backupTick) { vm.lastAutoBackupTime() }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) toast(if (vm.exportBackup(uri)) R.string.backup_done else R.string.backup_failed)
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) toast(if (vm.importBackup(uri)) R.string.restore_done else R.string.restore_failed)
    }
    var currentLang by remember { mutableStateOf(AppCompatDelegate.getApplicationLocales().toLanguageTags().substringBefore('-')) }

    val gestureOptions = GestureAction.entries.map { it to stringResource(it.labelRes()) }

    Surface(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize().systemBarsPadding(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
        ) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.settings), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                    IconButton(onClick = onClose) { Icon(Icons.Default.Close, stringResource(R.string.close)) }
                }
            }

            // ---------- Appearance ----------
            item {
                SectionTitle(stringResource(R.string.section_appearance))
                ChoiceRow(
                    stringResource(R.string.theme),
                    listOf(
                        ThemeMode.SYSTEM to stringResource(R.string.theme_system),
                        ThemeMode.LIGHT to stringResource(R.string.theme_light),
                        ThemeMode.DARK to stringResource(R.string.theme_dark),
                    ),
                    s.themeMode,
                ) { m -> vm.updateSettings { it.copy(themeMode = m) } }
                ChoiceRow(
                    stringResource(R.string.icon_pack),
                    listOf<Pair<String?, String>>(null to stringResource(R.string.icon_pack_default)) +
                        packs.map { it.packageName to it.label },
                    s.iconPack,
                ) { p -> vm.updateSettings { it.copy(iconPack = p) } }
                ChoiceRow(
                    stringResource(R.string.icon_shape),
                    listOf(
                        IconShape.ORIGINAL to stringResource(R.string.shape_original),
                        IconShape.CIRCLE to stringResource(R.string.shape_circle),
                        IconShape.SQUIRCLE to stringResource(R.string.shape_squircle),
                        IconShape.SQUARE to stringResource(R.string.shape_square),
                    ),
                    s.iconShape,
                ) { v -> vm.updateSettings { it.copy(iconShape = v) } }
                ChoiceRow(stringResource(R.string.grid_columns), (3..6).map { it to it.toString() }, s.gridColumns) { n ->
                    vm.updateSettings { it.copy(gridColumns = n) }
                }
                SwitchRow(stringResource(R.string.show_labels), checked = s.showLabels) { v -> vm.updateSettings { it.copy(showLabels = v) } }
                SwitchRow(stringResource(R.string.animations), stringResource(R.string.animations_desc), s.animations) { v ->
                    vm.updateSettings { it.copy(animations = v) }
                }
            }

            // ---------- Gestures ----------
            item {
                SectionTitle(stringResource(R.string.section_gestures))
                SwitchRow(stringResource(R.string.gesture_navigation), stringResource(R.string.gesture_navigation_desc), s.gestureNavigation) { v ->
                    vm.updateSettings { it.copy(gestureNavigation = v) }
                }
                if (s.gestureNavigation) {
                    ChoiceRow(stringResource(R.string.swipe_up), gestureOptions, s.swipeUp) { a -> vm.updateSettings { it.copy(swipeUp = a) } }
                    ChoiceRow(stringResource(R.string.swipe_down), gestureOptions, s.swipeDown) { a -> vm.updateSettings { it.copy(swipeDown = a) } }
                    ChoiceRow(stringResource(R.string.double_tap), gestureOptions, s.doubleTap) { a -> vm.updateSettings { it.copy(doubleTap = a) } }
                }
            }

            // ---------- Battery ----------
            item {
                SectionTitle(stringResource(R.string.section_battery))
                ChoiceRow(
                    stringResource(R.string.battery_mode),
                    listOf(
                        BatteryMode.OFF to stringResource(R.string.battery_off),
                        BatteryMode.AUTO to stringResource(R.string.battery_auto),
                        BatteryMode.ALWAYS to stringResource(R.string.battery_always),
                    ),
                    s.batteryMode,
                ) { m -> vm.updateSettings { it.copy(batteryMode = m) } }
                val status = buildString {
                    append("${battery.level}%")
                    if (battery.charging) append(" · ").append(stringResource(R.string.charging))
                }
                Text(status, style = MaterialTheme.typography.bodyMedium)
                Text(
                    stringResource(if (lowPower) R.string.saver_on else R.string.saver_off),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ActionRow(stringResource(R.string.system_battery_settings)) { SystemActions.openBatterySettings(context) }
            }

            // ---------- Privacy ----------
            item {
                SectionTitle(stringResource(R.string.section_privacy))
                SwitchRow(stringResource(R.string.incognito), stringResource(R.string.incognito_desc), s.incognito) { v ->
                    vm.updateSettings { it.copy(incognito = v) }
                }
                ActionRow(stringResource(R.string.clear_history)) { vm.clearUsage(); toast(R.string.history_cleared) }
                Text(stringResource(R.string.private_apps), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 8.dp))
                if (privateApps.isEmpty()) {
                    Text(stringResource(R.string.no_private_apps), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                privateApps.forEach { app ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(app.label, modifier = Modifier.weight(1f))
                        TextButton(onClick = { vm.setHidden(app.key, false) }) { Text(stringResource(R.string.unhide)) }
                    }
                }
            }

            // ---------- Widgets ----------
            item {
                SectionTitle(stringResource(R.string.section_widgets))
                ActionRow(stringResource(R.string.add_widget), stringResource(R.string.add_widget_desc), onAddWidget)
                Text(stringResource(R.string.edit_home_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            // ---------- Backup ----------
            item {
                SectionTitle(stringResource(R.string.section_backup))
                ActionRow(stringResource(R.string.export_backup), stringResource(R.string.export_backup_desc)) {
                    val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
                    exportLauncher.launch("minima-backup-$stamp.json")
                }
                ActionRow(stringResource(R.string.import_backup)) { importLauncher.launch(arrayOf("application/json", "*/*")) }
                ActionRow(
                    stringResource(R.string.restore_auto),
                    lastAuto?.let { stringResource(R.string.last_auto_backup, DateFormat.getDateTimeInstance().format(Date(it))) }
                        ?: stringResource(R.string.no_auto_backup),
                ) {
                    if (lastAuto != null) toast(if (vm.restoreAutoBackup()) R.string.restore_done else R.string.restore_failed)
                }
            }

            // ---------- Language ----------
            item {
                SectionTitle(stringResource(R.string.section_language))
                ChoiceRow(
                    stringResource(R.string.section_language),
                    listOf("" to stringResource(R.string.language_system), "en" to "English", "hi" to "हिन्दी"),
                    currentLang,
                ) { tag ->
                    currentLang = tag
                    AppCompatDelegate.setApplicationLocales(
                        if (tag.isEmpty()) LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(tag)
                    )
                }
            }

            // ---------- Updates ----------
            item {
                SectionTitle(stringResource(R.string.section_updates))
                SwitchRow(stringResource(R.string.periodic_updates), stringResource(R.string.periodic_updates_desc), s.periodicUpdates) { v ->
                    vm.updateSettings { it.copy(periodicUpdates = v) }
                }
                ActionRow(stringResource(R.string.refresh_now)) {
                    vm.refreshApps()
                    vm.runMaintenanceNow()
                    backupTick++
                }
                ActionRow(stringResource(R.string.check_updates)) { SystemActions.openStorePage(context) }
            }

            // ---------- General ----------
            item {
                SectionTitle(stringResource(R.string.section_general))
                ActionRow(stringResource(R.string.set_default)) { SystemActions.openHomeSettings(context) }
                Column(Modifier.padding(vertical = 12.dp)) {
                    Text(stringResource(R.string.offline_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
