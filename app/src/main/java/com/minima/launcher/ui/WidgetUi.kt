package com.minima.launcher.ui

import android.appwidget.AppWidgetProviderInfo
import android.view.ViewGroup
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.minima.launcher.R
import com.minima.launcher.data.WidgetConfig
import com.minima.launcher.system.WidgetHostManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun WidgetCard(
    config: WidgetConfig,
    host: WidgetHostManager,
    editMode: Boolean,
    animate: Boolean,
    onResize: (Int) -> Unit,
    onMove: (Int) -> Unit,
    onRemove: () -> Unit,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val hostView = remember(config.id) { host.createView(context, config.id) }
    val height by animateDpAsState(
        targetValue = config.heightDp.dp,
        animationSpec = if (animate) spring() else snap(),
        label = "widgetHeight",
    )

    Column(Modifier.fillMaxWidth()) {
        if (hostView == null) {
            Text(stringResource(R.string.widget_unavailable), style = homeText(MaterialTheme.typography.bodyMedium))
        } else {
            AndroidView(
                factory = { hostView.also { (it.parent as? ViewGroup)?.removeView(it) } },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(height)
                    .clip(RoundedCornerShape(20.dp))
                    .onSizeChanged { size ->
                        // Tell responsive widgets how much space they have
                        val w = (size.width / density.density).toInt()
                        val h = (size.height / density.density).toInt()
                        @Suppress("DEPRECATION")
                        runCatching { hostView.updateAppWidgetSize(null, w, h, w, h) }
                    },
            )
        }
        AnimatedVisibility(editMode) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .background(Color.Black.copy(alpha = 0.4f), RoundedCornerShape(16.dp)),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = { onResize(-40) }) { Text("−", color = Color.White, style = MaterialTheme.typography.titleLarge) }
                TextButton(onClick = { onResize(40) }) { Text("+", color = Color.White, style = MaterialTheme.typography.titleLarge) }
                IconButton(onClick = { onMove(-1) }) { Icon(Icons.Default.KeyboardArrowUp, stringResource(R.string.move_up), tint = Color.White) }
                IconButton(onClick = { onMove(1) }) { Icon(Icons.Default.KeyboardArrowDown, stringResource(R.string.move_down), tint = Color.White) }
                IconButton(onClick = onRemove) { Icon(Icons.Default.Delete, stringResource(R.string.remove), tint = Color.White) }
            }
        }
    }
}

private data class ProviderRow(val info: AppWidgetProviderInfo, val label: String, val app: String)

@Composable
fun WidgetPicker(host: WidgetHostManager, onPick: (AppWidgetProviderInfo) -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    val rows by produceState(initialValue = emptyList<ProviderRow>()) {
        value = withContext(Dispatchers.IO) {
            val pm = context.packageManager
            host.providers().map { p ->
                val app = runCatching {
                    pm.getApplicationLabel(pm.getApplicationInfo(p.provider.packageName, 0)).toString()
                }.getOrDefault(p.provider.packageName)
                ProviderRow(p, p.loadLabel(pm) ?: app, app)
            }.sortedWith(compareBy({ it.app.lowercase() }, { it.label.lowercase() }))
        }
    }
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.Default.Close, stringResource(R.string.close)) }
                Text(stringResource(R.string.add_widget), style = MaterialTheme.typography.titleLarge)
            }
            LazyColumn {
                items(rows, key = { it.info.provider.flattenToString() }) { row ->
                    ListItem(
                        headlineContent = { Text(row.label) },
                        supportingContent = { Text(row.app) },
                        modifier = Modifier.clickable { onPick(row.info) },
                    )
                }
            }
        }
    }
}
