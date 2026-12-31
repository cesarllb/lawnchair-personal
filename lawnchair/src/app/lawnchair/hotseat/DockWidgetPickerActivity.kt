package app.lawnchair.hotseat

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.os.bundleOf
import app.lawnchair.smartspace.SmartspaceAppWidgetProvider
import app.lawnchair.ui.preferences.components.layout.PreferenceGroupHeading
import app.lawnchair.ui.preferences.components.layout.PreferenceTemplate
import app.lawnchair.ui.preferences.components.search.DockWidgetIcon
import app.lawnchair.ui.theme.EdgeToEdge
import app.lawnchair.ui.theme.LawnchairTheme
import com.android.launcher3.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class DockWidgetPickerActivity : ComponentActivity() {
    private val host by lazy { AppWidgetHost(this, DockWidgets.HOST_ID) }
    private val manager by lazy { AppWidgetManager.getInstance(this) }
    private val slot by lazy { intent.getStringExtra(EXTRA_SLOT) ?: DockWidgets.FIRST }
    private var pending = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (slot !in DockWidgets.slots(true)) {
            finish()
            return
        }
        pending = savedInstanceState?.getInt(PENDING_ID) ?: 0
        val prefs = DockWidgets.prefs(this)
        val split = prefs.getBoolean(DockWidgets.SPLIT, false)
        val current = prefs.getInt(slot, 0)
        setContent {
            LawnchairTheme {
                EdgeToEdge()
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.safeDrawingPadding().imePadding().padding(horizontal = 12.dp)) {
                        Header(split, current != 0)
                        ProviderList(current)
                    }
                }
            }
        }
    }

    @Composable
    private fun Header(split: Boolean, hasWidget: Boolean) {
        var confirm by rememberSaveable { mutableStateOf(false) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { finish() }) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(android.R.string.cancel))
            }
            Text(
                stringResource(DockWidgets.label(slot, split)),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (hasWidget) {
                IconButton(onClick = { confirm = true }) {
                    Icon(Icons.Rounded.Delete, stringResource(R.string.dock_widget_remove))
                }
            }
        }
        if (confirm) {
            AlertDialog(
                onDismissRequest = { confirm = false },
                title = { Text(stringResource(R.string.dock_widget_remove)) },
                text = { Text(stringResource(R.string.dock_widget_remove_prompt)) },
                confirmButton = {
                    TextButton(onClick = { replace(0) }) { Text(stringResource(R.string.dock_widget_remove)) }
                },
                dismissButton = {
                    TextButton(onClick = { confirm = false }) { Text(stringResource(android.R.string.cancel)) }
                },
            )
        }
    }

    @Composable
    private fun ProviderList(current: Int) {
        var search by rememberSaveable { mutableStateOf("") }
        var retry by remember { mutableIntStateOf(0) }
        val selected = remember(current) { DockWidgets.info(this, slot)?.provider }
        val providers by produceState<Result<List<Provider>>?>(null, retry) {
            value = null
            value = withContext(Dispatchers.IO) { runCatching { installedWidgets() } }
        }
        TextField(
            value = search,
            onValueChange = { search = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(stringResource(R.string.dock_widget_search)) },
            leadingIcon = { Icon(Icons.Rounded.Search, null) },
            trailingIcon = {
                if (search.isNotEmpty()) {
                    IconButton(onClick = { search = "" }) {
                        Icon(Icons.Rounded.Clear, stringResource(R.string.dock_widget_clear))
                    }
                }
            },
            singleLine = true,
            shape = MaterialTheme.shapes.extraLarge,
        )
        val query = search.trim()
        val actions = DockAction.entries.filter {
            getString(it.title).contains(query, true) || getString(it.hint).contains(query, true)
        }
        val rows = providers?.getOrNull()?.filter {
            it.name.contains(query, true) || it.app.contains(query, true)
        }
        LazyColumn(Modifier.fillMaxWidth()) {
            if (actions.isNotEmpty()) {
                item { PreferenceGroupHeading(stringResource(R.string.dock_widget_shortcuts)) }
                items(actions, key = { it.id }) { action ->
                    PreferenceTemplate(
                        title = { Text(stringResource(action.title)) },
                        description = { Text(stringResource(action.hint)) },
                        startWidget = { DockWidgetIcon(null, action) },
                        endWidget = { if (current == action.id) CurrentIcon() },
                        onClick = { replace(action.id) },
                    )
                }
            }
            when {
                providers == null -> item { CircularProgressIndicator(Modifier.padding(16.dp)) }
                rows == null -> item {
                    TextButton(onClick = { retry++ }) { Text(stringResource(R.string.dock_widget_retry)) }
                }
                rows.isNotEmpty() -> {
                    item { PreferenceGroupHeading(stringResource(R.string.dock_widget_installed)) }
                    items(rows, key = { it.info.provider.flattenToString() }) { provider ->
                        PreferenceTemplate(
                            title = { Text(provider.name) },
                            description = {
                                val warning = if (provider.tall) stringResource(R.string.dock_widget_tall) else null
                                Text(listOfNotNull(provider.app, provider.dimensions, warning).joinToString(" · "))
                            },
                            startWidget = { DockWidgetIcon(provider.info, null) },
                            endWidget = { if (provider.info.provider == selected) CurrentIcon() },
                            onClick = { select(provider.info) },
                        )
                    }
                }
                actions.isEmpty() -> item {
                    Text(stringResource(R.string.dock_widget_empty), Modifier.padding(16.dp))
                }
            }
        }
    }

    @Composable
    private fun CurrentIcon() {
        Icon(
            Icons.Rounded.CheckCircle,
            stringResource(R.string.dock_widget_current),
            tint = MaterialTheme.colorScheme.primary,
        )
    }

    private data class Provider(
        val info: AppWidgetProviderInfo,
        val name: String,
        val app: String,
        val dimensions: String?,
        val tall: Boolean,
    )

    private fun installedWidgets(): List<Provider> {
        val pm = packageManager
        val maxHeight = resources.getDimensionPixelSize(R.dimen.qsb_widget_height)
        return manager.installedProviders.mapNotNull { info ->
            if (info.provider == SmartspaceAppWidgetProvider.componentName) return@mapNotNull null
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
                info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_HIDE_FROM_PICKER != 0
            ) return@mapNotNull null
            runCatching {
                val app = pm.getApplicationLabel(pm.getApplicationInfo(info.provider.packageName, 0)).toString()
                val name = info.loadLabel(pm)?.takeIf { it.isNotBlank() } ?: app
                val size = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    info.targetCellWidth > 0 && info.targetCellHeight > 0
                ) {
                    "${info.targetCellWidth} × ${info.targetCellHeight}"
                } else {
                    null
                }
                val height = if (info.resizeMode and AppWidgetProviderInfo.RESIZE_VERTICAL != 0 && info.minResizeHeight > 0) {
                    minOf(info.minResizeHeight, info.minHeight)
                } else {
                    info.minHeight
                }
                Provider(info, name, app, size, height > maxHeight)
            }.getOrNull()
        }.distinctBy { it.info.provider }
            .sortedWith(compareBy({ it.tall }, { it.app.lowercase() }, { it.name.lowercase() }))
    }

    @Suppress("DEPRECATION")
    private fun select(info: AppWidgetProviderInfo) {
        if (pending > 0) return
        try {
            pending = host.allocateAppWidgetId()
            check(pending > 0)
            val options = bundleOf(AppWidgetManager.OPTION_APPWIDGET_HOST_CATEGORY to AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN)
            if (manager.bindAppWidgetIdIfAllowed(pending, info.profile, info.provider, options)) {
                configure()
            } else {
                val permission = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pending)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, info.profile)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_OPTIONS, options)
                startActivityForResult(permission, BIND)
            }
        } catch (e: RuntimeException) {
            cancelPending(e)
        }
    }

    private fun configure() {
        val info = checkNotNull(manager.getAppWidgetInfo(pending))
        if (info.configure != null) {
            host.startAppWidgetConfigureActivityForResult(this, pending, 0, CONFIGURE, null)
        } else {
            complete()
        }
    }

    private fun complete() {
        checkNotNull(manager.getAppWidgetInfo(pending))
        replace(pending)
        pending = 0
    }

    private fun replace(id: Int) {
        DockWidgets.replace(this, host, slot, id)
        finish()
    }

    @Deprecated("The system widget host uses request codes for configuration")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode != BIND && requestCode != CONFIGURE) {
            super.onActivityResult(requestCode, resultCode, data)
            return
        }
        if (pending <= 0) return
        try {
            when {
                resultCode != RESULT_OK -> cancelPending()
                requestCode == BIND -> configure()
                else -> complete()
            }
        } catch (e: RuntimeException) {
            cancelPending(e)
        }
    }

    private fun cancelPending(error: RuntimeException? = null) {
        if (pending > 0) DockWidgets.release(host, pending)
        pending = 0
        if (error != null) {
            Log.w("DockWidgets", "Widget setup failed", error)
            Toast.makeText(this, R.string.dock_widget_failed, Toast.LENGTH_LONG).show()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt(PENDING_ID, pending)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        if (isFinishing) cancelPending()
        super.onDestroy()
    }

    companion object {
        private const val BIND = 1
        private const val CONFIGURE = 2
        private const val EXTRA_SLOT = "slot"
        private const val PENDING_ID = "pendingId"

        internal fun open(context: Context, slot: String) {
            context.startActivity(Intent(context, DockWidgetPickerActivity::class.java).putExtra(EXTRA_SLOT, slot))
        }
    }
}
