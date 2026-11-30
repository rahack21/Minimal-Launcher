@file:OptIn(ExperimentalFoundationApi::class)

package com.minima.launcher.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.minima.launcher.R
import com.minima.launcher.data.AppInfo
import com.minima.launcher.data.Folder
import com.minima.launcher.data.GestureAction
import com.minima.launcher.data.IconShape

/** White text with a soft shadow, readable on any wallpaper. */
val HomeTextShadow = Shadow(Color.Black.copy(alpha = 0.45f), Offset(0f, 2f), 8f)

fun homeText(base: TextStyle) = base.copy(color = Color.White, shadow = HomeTextShadow)

fun IconShape.clipModifier(): Modifier = when (this) {
    IconShape.ORIGINAL -> Modifier
    IconShape.CIRCLE -> Modifier.clip(CircleShape)
    IconShape.SQUIRCLE -> Modifier.clip(RoundedCornerShape(30))
    IconShape.SQUARE -> Modifier.clip(RoundedCornerShape(12))
}

fun GestureAction.labelRes(): Int = when (this) {
    GestureAction.NONE -> R.string.action_none
    GestureAction.APP_DRAWER -> R.string.action_drawer
    GestureAction.NOTIFICATIONS -> R.string.action_notifications
    GestureAction.SEARCH -> R.string.action_search
    GestureAction.SETTINGS -> R.string.action_settings
    GestureAction.INCOGNITO -> R.string.action_incognito
}

/** Callbacks for the long-press menu on an app. */
class AppMenuActions(
    val onAddHome: (AppInfo) -> Unit,
    val onAddToFolder: (AppInfo) -> Unit,
    val onRename: (AppInfo) -> Unit,
    val onHide: (AppInfo) -> Unit,
    val onInfo: (AppInfo) -> Unit,
    val onUninstall: (AppInfo) -> Unit,
)

@Composable
fun AppIcon(
    app: AppInfo,
    shape: IconShape,
    showLabel: Boolean,
    labelStyle: TextStyle,
    animate: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed && animate) 0.88f else 1f, label = "iconPress")
    Column(
        Modifier
            .width(76.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(app.icon, contentDescription = app.label, modifier = Modifier.size(52.dp).then(shape.clipModifier()))
        if (showLabel) {
            Text(
                app.label,
                style = labelStyle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 4.dp, start = 2.dp, end = 2.dp),
            )
        }
    }
}

@Composable
fun FolderIcon(
    folder: Folder,
    apps: Map<String, AppInfo>,
    showLabel: Boolean,
    labelStyle: TextStyle,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Column(
        Modifier.width(76.dp).combinedClickable(onClick = onClick, onLongClick = onLongClick).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.25f)).padding(6.dp),
        ) {
            val previews = folder.apps.mapNotNull { apps[it] }.take(4)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                previews.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        row.forEach { Image(it.icon, contentDescription = null, modifier = Modifier.size(18.dp)) }
                    }
                }
            }
        }
        if (showLabel) {
            Text(
                folder.name, style = labelStyle, maxLines = 1, overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@Composable
fun AppMenu(expanded: Boolean, app: AppInfo, actions: AppMenuActions, onDismiss: () -> Unit, showAddHome: Boolean = true) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        if (showAddHome) {
            DropdownMenuItem(text = { Text(stringResource(R.string.add_to_home)) }, onClick = { onDismiss(); actions.onAddHome(app) })
        }
        DropdownMenuItem(text = { Text(stringResource(R.string.add_to_folder)) }, onClick = { onDismiss(); actions.onAddToFolder(app) })
        DropdownMenuItem(text = { Text(stringResource(R.string.rename)) }, onClick = { onDismiss(); actions.onRename(app) })
        DropdownMenuItem(text = { Text(stringResource(R.string.hide_app)) }, onClick = { onDismiss(); actions.onHide(app) })
        DropdownMenuItem(text = { Text(stringResource(R.string.app_info)) }, onClick = { onDismiss(); actions.onInfo(app) })
        DropdownMenuItem(text = { Text(stringResource(R.string.uninstall)) }, onClick = { onDismiss(); actions.onUninstall(app) })
    }
}

@Composable
fun TextInputDialog(
    title: String,
    initial: String,
    allowEmpty: Boolean = false,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(value = text, onValueChange = { text = it }, singleLine = true) },
        confirmButton = {
            TextButton(onClick = { onConfirm(text.trim()) }, enabled = allowEmpty || text.isNotBlank()) {
                Text(stringResource(R.string.ok))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
fun FolderPickerDialog(folders: List<Folder>, onPick: (String) -> Unit, onNew: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.add_to_folder)) },
        text = {
            Column {
                folders.forEach { f ->
                    Text(
                        f.name,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.fillMaxWidth().clickable { onPick(f.id) }.padding(vertical = 12.dp),
                    )
                }
                TextButton(onClick = onNew) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.new_folder))
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

// ---------- Settings building blocks ----------

@Composable
fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 24.dp, bottom = 4.dp),
    )
}

@Composable
fun <T> ChoiceRow(title: String, options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    Column(Modifier.padding(vertical = 8.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            options.forEach { (value, label) ->
                FilterChip(selected = value == selected, onClick = { onSelect(value) }, label = { Text(label) })
            }
        }
    }
}

@Composable
fun SwitchRow(title: String, subtitle: String? = null, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            subtitle?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun ActionRow(title: String, subtitle: String? = null, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        subtitle?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
