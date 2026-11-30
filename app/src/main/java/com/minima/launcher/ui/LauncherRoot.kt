package com.minima.launcher.ui

import android.app.Activity
import android.appwidget.AppWidgetProviderInfo
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.minima.launcher.R
import com.minima.launcher.data.AppInfo
import com.minima.launcher.data.Folder
import com.minima.launcher.data.GestureAction
import com.minima.launcher.data.Settings
import com.minima.launcher.system.SystemActions
import com.minima.launcher.ui.theme.MinimaTheme
import com.minima.launcher.ui.theme.isDarkTheme

enum class Overlay { NONE, DRAWER, SETTINGS, WIDGET_PICKER }

private sealed interface DialogState {
    data class PickFolder(val appKey: String) : DialogState
    data class NewFolder(val appKey: String?) : DialogState
    data class RenameApp(val app: AppInfo) : DialogState
    data class RenameFolder(val folder: Folder) : DialogState
}

private fun enterAnim(animate: Boolean): EnterTransition =
    if (animate) slideInVertically(tween(320, easing = FastOutSlowInEasing)) { it / 4 } + fadeIn(tween(240))
    else EnterTransition.None

private fun exitAnim(animate: Boolean): ExitTransition =
    if (animate) slideOutVertically(tween(260, easing = FastOutSlowInEasing)) { it / 4 } + fadeOut(tween(200))
    else ExitTransition.None

@Composable
fun LauncherRoot(vm: LauncherViewModel, homeTicks: Int, onPickWidget: (AppWidgetProviderInfo) -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val rawApps by vm.apps.collectAsStateWithLifecycle()
    val battery by vm.battery.collectAsStateWithLifecycle()
    val lowPower by vm.lowPower.collectAsStateWithLifecycle()
    val settings = state.settings
    val animate = settings.animations && !lowPower
    val context = LocalContext.current

    var overlay by rememberSaveable { mutableStateOf(Overlay.NONE) }
    var openFolderId by rememberSaveable { mutableStateOf<String?>(null) }
    var focusSearch by remember { mutableStateOf(false) }
    var dialog by remember { mutableStateOf<DialogState?>(null) }

    // Home button pressed while launcher is in front → back to a clean home screen
    LaunchedEffect(homeTicks) {
        overlay = Overlay.NONE
        openFolderId = null
        dialog = null
    }

    val apps = remember(rawApps, state.renamed) {
        rawApps.map { a -> state.renamed[a.key]?.let { a.copy(label = it) } ?: a }.sortedBy { it.label.lowercase() }
    }
    val appMap = remember(apps) { apps.associateBy { it.key } }
    val visibleApps = remember(apps, state.hidden) { apps.filterNot { it.key in state.hidden } }
    val privateApps = remember(apps, state.hidden) { apps.filter { it.key in state.hidden } }

    val runGesture: (GestureAction) -> Unit = { action ->
        when (action) {
            GestureAction.NONE -> Unit
            GestureAction.APP_DRAWER -> { focusSearch = false; overlay = Overlay.DRAWER }
            GestureAction.NOTIFICATIONS -> SystemActions.expandNotifications(context)
            GestureAction.SEARCH -> { focusSearch = true; overlay = Overlay.DRAWER }
            GestureAction.SETTINGS -> overlay = Overlay.SETTINGS
            GestureAction.INCOGNITO -> vm.toggleIncognito()
        }
    }

    val menu = AppMenuActions(
        onAddHome = { vm.addToHome(it.key) },
        onAddToFolder = { dialog = if (state.folders.isEmpty()) DialogState.NewFolder(it.key) else DialogState.PickFolder(it.key) },
        onRename = { dialog = DialogState.RenameApp(it) },
        onHide = { vm.setHidden(it.key, true) },
        onInfo = { vm.openAppInfo(it) },
        onUninstall = { vm.uninstall(it) },
    )

    // Status bar icons: light over wallpaper, theme-aware over drawer/settings
    val dark = isDarkTheme(settings.themeMode)
    val view = LocalView.current
    SideEffect {
        (view.context as? Activity)?.window?.let { w ->
            WindowCompat.getInsetsController(w, view).apply {
                val lightBars = overlay != Overlay.NONE && !dark
                isAppearanceLightStatusBars = lightBars
                isAppearanceLightNavigationBars = lightBars
            }
        }
    }

    MinimaTheme(settings.themeMode, amoled = lowPower) {
        val homeAlpha by animateFloatAsState(if (overlay == Overlay.NONE) 1f else 0f, tween(if (animate) 250 else 0), label = "homeAlpha")
        Box(Modifier.fillMaxSize()) {
            HomeScreen(
                vm = vm,
                state = state,
                apps = appMap,
                battery = battery,
                lowPower = lowPower,
                animate = animate,
                modifier = Modifier.graphicsLayer {
                    alpha = homeAlpha
                    val scale = 0.94f + 0.06f * homeAlpha
                    scaleX = scale; scaleY = scale
                },
                onGesture = runGesture,
                onOpenDrawer = { runGesture(GestureAction.APP_DRAWER) },
                onOpenSettings = { overlay = Overlay.SETTINGS },
                onAddWidget = { overlay = Overlay.WIDGET_PICKER },
                onOpenFolder = { openFolderId = it },
                onRenameFolder = { dialog = DialogState.RenameFolder(it) },
                menu = menu,
            )

            AnimatedVisibility(overlay == Overlay.DRAWER, enter = enterAnim(animate), exit = exitAnim(animate)) {
                AppDrawer(
                    apps = visibleApps,
                    settings = settings,
                    focusSearch = focusSearch,
                    lowPower = lowPower,
                    animate = animate,
                    onLaunch = { vm.launch(it); overlay = Overlay.NONE },
                    menu = menu,
                    onClose = { overlay = Overlay.NONE; focusSearch = false },
                )
            }
            AnimatedVisibility(overlay == Overlay.SETTINGS, enter = enterAnim(animate), exit = exitAnim(animate)) {
                SettingsScreen(
                    vm = vm,
                    state = state,
                    battery = battery,
                    lowPower = lowPower,
                    privateApps = privateApps,
                    onAddWidget = { overlay = Overlay.WIDGET_PICKER },
                    onClose = { overlay = Overlay.NONE },
                )
            }
            AnimatedVisibility(overlay == Overlay.WIDGET_PICKER, enter = enterAnim(animate), exit = exitAnim(animate)) {
                WidgetPicker(
                    host = vm.widgetHost,
                    onPick = { onPickWidget(it); overlay = Overlay.NONE },
                    onClose = { overlay = Overlay.NONE },
                )
            }
        }

        openFolderId?.let { id ->
            val folder = state.folders.find { it.id == id }
            if (folder == null) openFolderId = null
            else FolderDialog(
                folder = folder,
                apps = appMap,
                settings = settings,
                animate = animate,
                onLaunch = { vm.launch(it); openFolderId = null },
                onRename = { dialog = DialogState.RenameFolder(folder) },
                onDelete = { vm.deleteFolder(folder.id); openFolderId = null },
                onRemoveApp = { vm.removeFromFolder(folder.id, it) },
                onDismiss = { openFolderId = null },
            )
        }

        when (val d = dialog) {
            is DialogState.PickFolder -> FolderPickerDialog(
                folders = state.folders,
                onPick = { vm.addToFolder(it, d.appKey); dialog = null },
                onNew = { dialog = DialogState.NewFolder(d.appKey) },
                onDismiss = { dialog = null },
            )
            is DialogState.NewFolder -> TextInputDialog(
                title = stringResource(R.string.new_folder),
                initial = stringResource(R.string.folder_name),
                onConfirm = { vm.createFolder(it, d.appKey); dialog = null },
                onDismiss = { dialog = null },
            )
            is DialogState.RenameApp -> TextInputDialog(
                title = stringResource(R.string.rename_app),
                initial = state.renamed[d.app.key] ?: d.app.label,
                allowEmpty = true,
                onConfirm = { vm.renameApp(d.app.key, it); dialog = null },
                onDismiss = { dialog = null },
            )
            is DialogState.RenameFolder -> TextInputDialog(
                title = stringResource(R.string.rename),
                initial = d.folder.name,
                onConfirm = { vm.renameFolder(d.folder.id, it); dialog = null },
                onDismiss = { dialog = null },
            )
            null -> Unit
        }
    }

    // A launcher never "exits" on back — it just closes whatever is open
    BackHandler(enabled = true) {
        when {
            dialog != null -> dialog = null
            openFolderId != null -> openFolderId = null
            overlay != Overlay.NONE -> { overlay = Overlay.NONE; focusSearch = false }
        }
    }
}

@Composable
private fun FolderDialog(
    folder: Folder,
    apps: Map<String, AppInfo>,
    settings: Settings,
    animate: Boolean,
    onLaunch: (AppInfo) -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onRemoveApp: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(28.dp), tonalElevation = 6.dp) {
            Column(Modifier.padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(folder.name, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    IconButton(onClick = onRename) { Icon(Icons.Default.Edit, stringResource(R.string.rename)) }
                    IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, stringResource(R.string.delete_folder)) }
                }
                val items = folder.apps.mapNotNull { apps[it] }
                if (items.isEmpty()) {
                    Text(stringResource(R.string.folder_empty), modifier = Modifier.padding(vertical = 16.dp))
                }
                val labelStyle = MaterialTheme.typography.labelMedium.copy(color = MaterialTheme.colorScheme.onSurface)
                items.chunked(4).forEach { row ->
                    Row(Modifier.fillMaxWidth()) {
                        row.forEach { app ->
                            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                var menuOpen by remember { mutableStateOf(false) }
                                AppIcon(app, settings.iconShape, settings.showLabels, labelStyle, animate, { onLaunch(app) }, { menuOpen = true })
                                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.remove_from_folder)) },
                                        onClick = { menuOpen = false; onRemoveApp(app.key) },
                                    )
                                }
                            }
                        }
                        repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}
