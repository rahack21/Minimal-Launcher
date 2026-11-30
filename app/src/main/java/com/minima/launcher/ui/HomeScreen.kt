package com.minima.launcher.ui

import android.text.format.DateFormat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.minima.launcher.R
import com.minima.launcher.data.AppInfo
import com.minima.launcher.data.Folder
import com.minima.launcher.data.GestureAction
import com.minima.launcher.data.HomeEntry
import com.minima.launcher.data.LauncherState
import com.minima.launcher.system.BatteryStatus
import com.minima.launcher.system.SystemActions
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    vm: LauncherViewModel,
    state: LauncherState,
    apps: Map<String, AppInfo>,
    battery: BatteryStatus,
    lowPower: Boolean,
    animate: Boolean,
    modifier: Modifier,
    onGesture: (GestureAction) -> Unit,
    onOpenDrawer: () -> Unit,
    onOpenSettings: () -> Unit,
    onAddWidget: () -> Unit,
    onOpenFolder: (String) -> Unit,
    onRenameFolder: (Folder) -> Unit,
    menu: AppMenuActions,
) {
    val s = state.settings
    var editMode by remember { mutableStateOf(false) }
    val currentOnGesture by rememberUpdatedState(onGesture)
    val threshold = with(LocalDensity.current) { 64.dp.toPx() }
    val labelStyle = homeText(MaterialTheme.typography.labelMedium)

    // Swipe up / swipe down gestures
    val swipeModifier = if (s.gestureNavigation) {
        Modifier.pointerInput(s.swipeUp, s.swipeDown, threshold) {
            var total = 0f
            detectVerticalDragGestures(
                onDragStart = { total = 0f },
                onDragEnd = {
                    when {
                        total < -threshold -> currentOnGesture(s.swipeUp)
                        total > threshold -> currentOnGesture(s.swipeDown)
                    }
                },
            ) { change, dragAmount ->
                change.consume()
                total += dragAmount
            }
        }
    } else Modifier

    Column(
        modifier
            .fillMaxSize()
            .then(swipeModifier)
            .pointerInput(s.gestureNavigation, s.doubleTap) {
                detectTapGestures(
                    onDoubleTap = if (s.gestureNavigation) ({ _ -> currentOnGesture(s.doubleTap) }) else null,
                    onLongPress = { editMode = !editMode },
                    onTap = { if (editMode) editMode = false },
                )
            }
            .systemBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        HomeHeader(battery, lowPower, s.incognito)
        Spacer(Modifier.height(20.dp))

        // Widgets (dynamic: add, resize, reorder, remove in edit mode)
        Column(
            Modifier.weight(1f).fillMaxWidth().animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            state.widgets.forEach { w ->
                key(w.id) {
                    WidgetCard(
                        config = w,
                        host = vm.widgetHost,
                        editMode = editMode,
                        animate = animate,
                        onResize = { vm.resizeWidget(w.id, it) },
                        onMove = { vm.moveWidget(w.id, it) },
                        onRemove = { vm.removeWidget(w.id) },
                    )
                }
            }
            AnimatedVisibility(editMode) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { editMode = false; onAddWidget() }) {
                        Text(stringResource(R.string.add_widget), color = Color.White)
                    }
                    TextButton(onClick = { editMode = false }) {
                        Text(stringResource(R.string.done), color = Color.White)
                    }
                }
            }
        }

        // Suggestions (hidden in incognito)
        if (!s.incognito) {
            val suggested = remember(state.usage, apps, state.hidden, s.gridColumns) {
                state.usage.entries.sortedByDescending { it.value }
                    .mapNotNull { apps[it.key] }
                    .filter { it.key !in state.hidden }
                    .take(s.gridColumns)
            }
            if (suggested.isNotEmpty()) {
                Text(stringResource(R.string.suggested), style = homeText(MaterialTheme.typography.labelSmall))
                Row(Modifier.fillMaxWidth()) {
                    suggested.forEach { app ->
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            AppIcon(app, s.iconShape, false, labelStyle, animate, { vm.launch(app) }, {})
                        }
                    }
                    repeat(s.gridColumns - suggested.size) { Spacer(Modifier.weight(1f)) }
                }
                Spacer(Modifier.height(8.dp))
            }
        }

        // Favourites & folders
        Column(Modifier.animateContentSize()) {
            state.home.chunked(s.gridColumns).forEach { row ->
                Row(Modifier.fillMaxWidth()) {
                    row.forEach { entry ->
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            HomeSlot(vm, entry, state, apps, labelStyle, animate, onOpenFolder, onRenameFolder, menu)
                        }
                    }
                    repeat(s.gridColumns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }

        // Dock buttons (classic) or swipe handle (gesture navigation)
        if (!s.gestureNavigation) {
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                TextButton(onClick = onOpenDrawer) { Text(stringResource(R.string.apps), color = Color.White) }
                TextButton(onClick = onOpenSettings) { Text(stringResource(R.string.settings), color = Color.White) }
            }
        } else {
            Box(
                Modifier.fillMaxWidth().padding(top = 8.dp).clickable(onClick = onOpenDrawer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Default.KeyboardArrowUp, contentDescription = stringResource(R.string.apps), tint = Color.White.copy(alpha = 0.7f))
            }
        }
    }
}

@Composable
private fun HomeSlot(
    vm: LauncherViewModel,
    entry: String,
    state: LauncherState,
    apps: Map<String, AppInfo>,
    labelStyle: androidx.compose.ui.text.TextStyle,
    animate: Boolean,
    onOpenFolder: (String) -> Unit,
    onRenameFolder: (Folder) -> Unit,
    menu: AppMenuActions,
) {
    val s = state.settings
    var menuOpen by remember { mutableStateOf(false) }
    val appKey = HomeEntry.appKey(entry)
    val folder = HomeEntry.folderId(entry)?.let { id -> state.folders.find { it.id == id } }

    Box {
        when {
            appKey != null -> {
                val app = apps[appKey] ?: return@Box
                AppIcon(app, s.iconShape, s.showLabels, labelStyle, animate, { vm.launch(app) }, { menuOpen = true })
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.move_left)) }, onClick = { menuOpen = false; vm.moveEntry(entry, -1) })
                    DropdownMenuItem(text = { Text(stringResource(R.string.move_right)) }, onClick = { menuOpen = false; vm.moveEntry(entry, 1) })
                    DropdownMenuItem(text = { Text(stringResource(R.string.remove_from_home)) }, onClick = { menuOpen = false; vm.removeFromHome(entry) })
                    DropdownMenuItem(text = { Text(stringResource(R.string.add_to_folder)) }, onClick = { menuOpen = false; menu.onAddToFolder(app) })
                    DropdownMenuItem(text = { Text(stringResource(R.string.rename)) }, onClick = { menuOpen = false; menu.onRename(app) })
                    DropdownMenuItem(text = { Text(stringResource(R.string.app_info)) }, onClick = { menuOpen = false; menu.onInfo(app) })
                }
            }
            folder != null -> {
                FolderIcon(folder, apps, s.showLabels, labelStyle, { onOpenFolder(folder.id) }, { menuOpen = true })
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.move_left)) }, onClick = { menuOpen = false; vm.moveEntry(entry, -1) })
                    DropdownMenuItem(text = { Text(stringResource(R.string.move_right)) }, onClick = { menuOpen = false; vm.moveEntry(entry, 1) })
                    DropdownMenuItem(text = { Text(stringResource(R.string.rename)) }, onClick = { menuOpen = false; onRenameFolder(folder) })
                    DropdownMenuItem(text = { Text(stringResource(R.string.delete_folder)) }, onClick = { menuOpen = false; vm.deleteFolder(folder.id) })
                }
            }
        }
    }
}

@Composable
private fun HomeHeader(battery: BatteryStatus, lowPower: Boolean, incognito: Boolean) {
    val context = LocalContext.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    // Ticks once per minute, aligned to the minute, and only while the launcher is visible
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                now = System.currentTimeMillis()
                delay(60_000 - now % 60_000)
            }
        }
    }
    val time = remember(now) { DateFormat.getTimeFormat(context).format(Date(now)) }
    val date = remember(now) {
        val pattern = DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEEdMMMM")
        SimpleDateFormat(pattern, Locale.getDefault()).format(Date(now))
    }

    Column(
        Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
            SystemActions.openClock(context)
        },
    ) {
        Text(time, style = homeText(MaterialTheme.typography.displayLarge.copy(fontWeight = FontWeight.Light)))
        Text(date, style = homeText(MaterialTheme.typography.titleMedium))
        Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${battery.level}%" + if (battery.charging) " ⚡" else "",
                style = homeText(MaterialTheme.typography.labelMedium),
            )
            if (lowPower) StatusChip(stringResource(R.string.battery_saver_active))
            if (incognito) StatusChip(stringResource(R.string.incognito))
        }
    }
}

@Composable
private fun StatusChip(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = Color.White,
        modifier = Modifier
            .background(Color.Black.copy(alpha = 0.35f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 3.dp),
    )
}
