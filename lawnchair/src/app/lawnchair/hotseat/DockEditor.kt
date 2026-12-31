package app.lawnchair.hotseat

import android.graphics.Rect
import android.view.View
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.core.view.children
import app.lawnchair.LawnchairLauncher
import app.lawnchair.preferences.PreferenceManager
import app.lawnchair.preferences2.PreferenceManager2
import app.lawnchair.preferences2.firstCached
import app.lawnchair.ui.preferences.PreferenceActivity
import app.lawnchair.ui.preferences.navigation.Dock
import app.lawnchair.ui.preferences.navigation.Search
import app.lawnchair.views.ComposeBottomSheet
import com.android.launcher3.InvariantDeviceProfile
import com.android.launcher3.Launcher
import com.android.launcher3.LauncherSettings.Favorites.CONTAINER_HOTSEAT
import com.android.launcher3.LauncherSettings.Favorites.CONTAINER_HOTSEAT_PREDICTION
import com.android.launcher3.R
import com.android.launcher3.model.data.ItemInfo
import com.android.launcher3.model.data.ItemInfoWithIcon
import com.android.launcher3.popup.SystemShortcut
import com.patrykmichalik.opto.core.setBlocking

private data class DockDraft(
    val enabled: Boolean,
    val columns: Int,
    val rows: Int,
    val labels: Boolean,
    val mode: HotseatMode,
    val split: Boolean,
    val background: Boolean,
) {
    val hasSearch get() = mode == LawnchairHotseat || mode == GoogleSearchHotseat
}

object DockEditor {
    val factory = SystemShortcut.Factory<LawnchairLauncher> { launcher, item, view ->
        if ((item.container != CONTAINER_HOTSEAT && item.container != CONTAINER_HOTSEAT_PREDICTION) ||
            !canEdit(launcher)
        ) {
            return@Factory null
        }
        object : SystemShortcut<LawnchairLauncher>(R.drawable.ic_dock, R.string.dock_edit_title, launcher, item, view, false) {
            override fun onClick(v: View) = show(launcher)
        }
    }

    internal fun canEdit(launcher: Launcher) = !launcher.isFinishing && !launcher.isDestroyed &&
        !PreferenceManager2.getInstance(launcher).lockHomeScreen.firstCached()

    @JvmStatic
    fun tryShowInBounds(launcher: Launcher, x: Float, y: Float): Boolean {
        val dock = launcher.hotseat ?: return false
        if (!dock.isShown || dock.alpha == 0f || !canEdit(launcher)) return false
        if (!PreferenceManager2.getInstance(launcher).isHotseatEnabled.firstCached()) return false
        val bounds = Rect()
        launcher.dragLayer.getDescendantRectRelativeToSelf(dock, bounds)
        if (!bounds.contains(x.toInt(), y.toInt())) return false
        show(launcher)
        return true
    }

    @JvmStatic
    fun show(launcher: Launcher) {
        if (!canEdit(launcher)) {
            Toast.makeText(launcher, R.string.home_screen_locked, Toast.LENGTH_SHORT).show()
            return
        }
        val prefs = PreferenceManager.getInstance(launcher)
        val settings = PreferenceManager2.getInstance(launcher)
        val local = DockWidgets.prefs(launcher)
        val unfolded = launcher.deviceProfile.deviceProperties.isTwoPanels
        val columns = if (unfolded) prefs.hotseatColumnsUnfolded else prefs.hotseatColumns
        val range = when {
            unfolded -> prefs.hotseatColumns.get().coerceIn(3, 10)..10
            InvariantDeviceProfile.deviceType == InvariantDeviceProfile.TYPE_MULTI_DISPLAY ->
                3..prefs.hotseatColumnsUnfolded.get().coerceIn(3, 10)
            else -> 3..10
        }
        val before = DockDraft(
            enabled = settings.isHotseatEnabled.firstCached(),
            columns = columns.get(),
            rows = prefs.hotseatRows.get(),
            labels = settings.enableLabelInDock.firstCached(),
            mode = settings.hotseatMode.firstCached(),
            split = local.getBoolean(DockWidgets.SPLIT, false),
            background = prefs.hotseatBG.get(),
        )

        fun save(draft: DockDraft) {
            // Hiding the dock must not also reset its layout or remove any widget IDs.
            if (!draft.enabled) {
                if (before.enabled) settings.isHotseatEnabled.setBlocking(false)
                return
            }
            if (draft.mode == WidgetHotseat && before.split != draft.split) {
                local.edit { putBoolean(DockWidgets.SPLIT, draft.split) }
            }
            prefs.batchEdit {
                if (before.rows != draft.rows) prefs.hotseatRows.set(draft.rows)
                if (before.columns != draft.columns) columns.set(draft.columns)
                if (before.background != draft.background) prefs.hotseatBG.set(draft.background)
            }
            if (before.labels != draft.labels) settings.enableLabelInDock.setBlocking(draft.labels)
            if (!before.enabled) settings.isHotseatEnabled.setBlocking(true)
            if (before.mode != draft.mode) settings.hotseatMode.setBlocking(draft.mode)
        }

        ComposeBottomSheet.show(launcher) {
            var draft by remember { mutableStateOf(before) }
            val items = remember {
                launcher.hotseat.pageLayouts
                    .flatMap { page -> page.shortcutsAndWidgets.children.mapNotNull { it.tag as? ItemInfo }.toList() }
                    .associateBy { it.screenId }
            }
            val page = remember { launcher.hotseat.pagedView.nextPage.coerceAtLeast(0) }
            val pages = remember { prefs.dockPages.get().coerceIn(1, 5) }
            val changed = draft != before

            fun finish(next: (() -> Unit)? = null) {
                if (!canEdit(launcher)) return
                val selected = draft
                close(false)
                if (selected != before) save(selected)
                next?.invoke()
            }

            Column(
                modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                Text(stringResource(R.string.dock_edit_title), style = MaterialTheme.typography.titleLarge)
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    Toggle(stringResource(R.string.show_hotseat_title), draft.enabled) { draft = draft.copy(enabled = it) }
                    if (draft.enabled) {
                        Diagram(launcher, draft, items, page)
                        Count(stringResource(R.string.dock_edit_columns), draft.columns, range) { draft = draft.copy(columns = it) }
                        Count(stringResource(R.string.dock_rows), draft.rows, 1..2) { draft = draft.copy(rows = it) }
                        if (items.keys.any { it >= draft.columns * draft.rows * pages }) {
                            Text(
                                stringResource(R.string.dock_edit_overflow),
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        Toggle(stringResource(R.string.show_labels), draft.labels) { draft = draft.copy(labels = it) }
                        Toggle(stringResource(R.string.hotseat_background), draft.background) { draft = draft.copy(background = it) }
                        BarOptions(
                            launcher = launcher,
                            draft = draft,
                            changed = changed,
                            update = { draft = it },
                            pick = { slot -> finish { DockWidgetPickerActivity.open(launcher, slot) } },
                            search = { finish { launcher.startActivity(PreferenceActivity.createIntent(launcher, Search())) } },
                        )
                    } else {
                        Text(stringResource(R.string.dock_edit_hidden), style = MaterialTheme.typography.bodyMedium)
                    }
                    TextButton(onClick = { finish { launcher.startActivity(PreferenceActivity.createIntent(launcher, Dock)) } }) {
                        Text(stringResource(R.string.dock_edit_more))
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TextButton(onClick = { close(true) }, modifier = Modifier.weight(1f)) {
                        Text(stringResource(android.R.string.cancel))
                    }
                    Button(onClick = { finish() }, modifier = Modifier.weight(1.6f)) {
                        Text(stringResource(if (changed) R.string.dock_edit_apply else R.string.dock_edit_done))
                    }
                }
            }
        }
    }

    @Composable
    private fun BarOptions(
        launcher: Launcher,
        draft: DockDraft,
        changed: Boolean,
        update: (DockDraft) -> Unit,
        pick: (String) -> Unit,
        search: () -> Unit,
    ) {
        Text(stringResource(R.string.dock_edit_bar), style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = draft.mode == DisabledHotseat,
                onClick = { update(draft.copy(mode = DisabledHotseat)) },
                label = { Text(stringResource(R.string.dock_edit_no_bar)) },
                modifier = Modifier.weight(1f),
            )
            FilterChip(
                selected = draft.hasSearch,
                onClick = { if (!draft.hasSearch) update(draft.copy(mode = LawnchairHotseat)) },
                label = { Text(stringResource(R.string.dock_edit_search)) },
                modifier = Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (split in listOf(false, true)) {
                FilterChip(
                    selected = draft.mode == WidgetHotseat && draft.split == split,
                    onClick = { update(draft.copy(mode = WidgetHotseat, split = split)) },
                    label = { Text(stringResource(if (split) R.string.dock_edit_pair else R.string.dock_widget_wide)) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        when (draft.mode) {
            DisabledHotseat -> Text(stringResource(R.string.dock_edit_only_icons), style = MaterialTheme.typography.bodySmall)
            WidgetHotseat -> {
                Text(
                    stringResource(if (changed) R.string.dock_edit_apply_pick else R.string.dock_edit_pick),
                    style = MaterialTheme.typography.bodySmall,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (slot in DockWidgets.slots(draft.split)) {
                        FilledTonalButton(onClick = { pick(slot) }, modifier = Modifier.weight(1f)) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(stringResource(DockWidgets.label(slot, draft.split)), style = MaterialTheme.typography.labelSmall)
                                Text(slotTitle(launcher, slot), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
            GoogleSearchHotseat, LawnchairHotseat -> {
                if (remember(launcher) { GoogleSearchHotseat.isAvailable(launcher) }) {
                    Toggle(stringResource(R.string.hotseat_mode_google_search), draft.mode == GoogleSearchHotseat) {
                        update(draft.copy(mode = if (it) GoogleSearchHotseat else LawnchairHotseat))
                    }
                }
                if (draft.mode == LawnchairHotseat) {
                    FilledTonalButton(onClick = search, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(if (changed) R.string.dock_edit_apply_search else R.string.dock_edit_customize_search))
                    }
                }
            }
        }
    }

    @Composable
    private fun slotTitle(launcher: Launcher, slot: String): String = remember(launcher, slot) {
        val id = DockWidgets.prefs(launcher).getInt(slot, 0)
        DockAction.fromId(id)?.let { launcher.getString(it.title) }
            ?: DockWidgets.labelForProvider(launcher, DockWidgets.info(launcher, slot))?.toString()
            ?: launcher.getString(R.string.dock_widget_add)
    }

    @Composable
    private fun Toggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(checked, role = Role.Switch, onValueChange = onChange),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, Modifier.weight(1f))
            Switch(checked = checked, onCheckedChange = null)
        }
    }

    @Composable
    private fun Count(label: String, value: Int, range: IntRange, onChange: (Int) -> Unit) {
        val decrease = stringResource(R.string.dock_edit_decrease, label)
        val increase = stringResource(R.string.dock_edit_increase, label)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f))
            IconButton(
                onClick = { onChange((value - 1).coerceIn(range)) },
                enabled = value > range.first,
                modifier = Modifier.semantics { contentDescription = decrease },
            ) { Text("−", style = MaterialTheme.typography.titleLarge) }
            Text(value.toString(), style = MaterialTheme.typography.titleMedium)
            IconButton(
                onClick = { onChange((value + 1).coerceIn(range)) },
                enabled = value < range.last,
                modifier = Modifier.semantics { contentDescription = increase },
            ) { Text("+", style = MaterialTheme.typography.titleLarge) }
        }
    }

    @Composable
    private fun Diagram(launcher: Launcher, draft: DockDraft, items: Map<Int, ItemInfo>, page: Int) {
        val colors = MaterialTheme.colorScheme
        val shape = MaterialTheme.shapes.large
        val columns = draft.columns.coerceIn(3, 10)
        Column(
            Modifier.fillMaxWidth()
                .background(if (draft.background) colors.secondaryContainer else colors.surfaceContainer, shape)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            repeat(draft.rows.coerceIn(1, 2)) { row ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    repeat(columns) { column ->
                        val item = items[(page * draft.rows + row) * columns + column]
                        val icon = (item as? ItemInfoWithIcon)?.bitmap?.icon
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            if (icon != null && !icon.isRecycled) {
                                Image(icon.asImageBitmap(), item?.title?.toString(), Modifier.size(32.dp))
                            } else {
                                Box(
                                    Modifier.size(28.dp).background(colors.surfaceVariant, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(item?.title?.take(1)?.toString().orEmpty())
                                }
                            }
                            if (draft.labels) {
                                Text(
                                    item?.title?.toString().orEmpty(),
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
            if (draft.mode != DisabledHotseat) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (slot in DockWidgets.slots(draft.mode == WidgetHotseat && draft.split)) {
                        Text(
                            if (draft.hasSearch) stringResource(R.string.dock_edit_search) else slotTitle(launcher, slot),
                            modifier = Modifier.weight(1f).background(colors.surface, CircleShape).padding(6.dp),
                            style = MaterialTheme.typography.labelMedium,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
