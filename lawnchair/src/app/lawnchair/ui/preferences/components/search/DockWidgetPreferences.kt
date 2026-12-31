package app.lawnchair.ui.preferences.components.search

import android.appwidget.AppWidgetProviderInfo
import android.content.SharedPreferences
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import app.lawnchair.hotseat.DockAction
import app.lawnchair.hotseat.DockWidgetPickerActivity
import app.lawnchair.hotseat.DockWidgets
import app.lawnchair.ui.preferences.components.controls.SwitchPreference
import app.lawnchair.ui.preferences.components.layout.PreferenceGroup
import app.lawnchair.ui.preferences.components.layout.PreferenceTemplate
import com.android.launcher3.R
import com.google.accompanist.drawablepainter.rememberDrawablePainter

@Composable
fun DockWidgetPreferences() {
    val context = LocalContext.current
    val prefs = remember(context) { DockWidgets.prefs(context) }
    var revision by remember { mutableIntStateOf(0) }
    DisposableEffect(prefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            when (key) {
                null, DockWidgets.FIRST, DockWidgets.SECOND, DockWidgets.SPLIT -> revision++
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    val split = remember(prefs, revision) { prefs.getBoolean(DockWidgets.SPLIT, false) }
    PreferenceGroup(
        heading = stringResource(R.string.dock_widget_mode),
        description = stringResource(R.string.dock_widget_sizes),
    ) {
        SwitchPreference(
            checked = split,
            onCheckedChange = { prefs.edit { putBoolean(DockWidgets.SPLIT, it) } },
            label = stringResource(R.string.dock_widget_split),
        )
        for (slot in DockWidgets.slots(split)) {
            val action = DockAction.fromId(prefs.getInt(slot, 0))
            val provider = remember(context, revision, slot) { DockWidgets.info(context, slot) }
            val label = action?.let { stringResource(it.title) }
                ?: remember(context, provider) { DockWidgets.labelForProvider(context, provider)?.toString() }
                ?: stringResource(R.string.dock_widget_add)
            PreferenceTemplate(
                title = { Text(stringResource(DockWidgets.label(slot, split))) },
                description = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                startWidget = { DockWidgetIcon(provider, action) },
                onClick = { DockWidgetPickerActivity.open(context, slot) },
            )
        }
    }
}

@Composable
internal fun DockWidgetIcon(provider: AppWidgetProviderInfo?, action: DockAction?) {
    val context = LocalContext.current
    val tint = MaterialTheme.colorScheme.primary.toArgb()
    val icon = remember(context, provider, action, tint) {
        if (action != null) {
            context.getDrawable(action.provider.icon)?.mutate()?.apply {
                if (action == DockAction.APPS) setTint(tint)
            }
        } else {
            runCatching { provider?.loadIcon(context, 0) }.getOrNull()
        }
    }
    if (icon != null) {
        Image(rememberDrawablePainter(icon), null, Modifier.size(28.dp))
    } else {
        Icon(painterResource(R.drawable.ic_plus), null, Modifier.size(28.dp), MaterialTheme.colorScheme.primary)
    }
}
