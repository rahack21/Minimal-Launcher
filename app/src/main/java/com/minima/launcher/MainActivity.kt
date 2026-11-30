package com.minima.launcher

import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.mutableIntStateOf
import androidx.lifecycle.lifecycleScope
import com.minima.launcher.ui.LauncherRoot
import com.minima.launcher.ui.LauncherViewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {
    private val vm: LauncherViewModel by viewModels()

    /** Incremented when the Home button is pressed while we're already in front. */
    private val homeTicks = mutableIntStateOf(0)
    private var pendingWidgetId = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        pendingWidgetId = savedInstanceState?.getInt(KEY_PENDING, -1) ?: -1

        // Incognito: block screenshots & hide launcher content from the recents preview
        lifecycleScope.launch {
            vm.state.map { it.settings.incognito }.distinctUntilChanged().collect { incognito ->
                if (incognito) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }

        setContent {
            LauncherRoot(vm = vm, homeTicks = homeTicks.intValue, onPickWidget = ::bindWidget)
        }
    }

    override fun onStart() {
        super.onStart()
        vm.onStart()
    }

    override fun onStop() {
        vm.onStop()
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) {
            homeTicks.intValue++
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_PENDING, pendingWidgetId)
    }

    // ---------- Widget binding / configuration flow ----------
    @Suppress("DEPRECATION")
    private fun bindWidget(provider: AppWidgetProviderInfo) {
        val id = vm.widgetHost.allocateId()
        if (vm.widgetHost.bindIfAllowed(id, provider)) {
            configureOrAdd(id)
        } else {
            pendingWidgetId = id
            startActivityForResult(vm.widgetHost.bindIntent(id, provider), REQ_BIND)
        }
    }

    private fun configureOrAdd(id: Int) {
        if (vm.widgetHost.needsConfigure(id)) {
            pendingWidgetId = id
            runCatching {
                vm.widgetHost.host.startAppWidgetConfigureActivityForResult(this, id, 0, REQ_CONFIGURE, null)
            }.onFailure {
                pendingWidgetId = -1
                vm.addWidget(id)
            }
        } else {
            vm.addWidget(id)
        }
    }

    @Deprecated("Widget host APIs still deliver results here")
    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val id = pendingWidgetId
        if (id == -1) return
        pendingWidgetId = -1
        when (requestCode) {
            REQ_BIND -> if (resultCode == RESULT_OK) configureOrAdd(id) else vm.widgetHost.delete(id)
            REQ_CONFIGURE -> if (resultCode == RESULT_OK) vm.addWidget(id) else vm.widgetHost.delete(id)
        }
    }

    private companion object {
        const val KEY_PENDING = "pending_widget"
        const val REQ_BIND = 101
        const val REQ_CONFIGURE = 102
    }
}
