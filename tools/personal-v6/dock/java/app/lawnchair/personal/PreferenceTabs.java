package app.lawnchair.personal;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.content.res.Configuration;
import androidx.compose.runtime.Composer;
import androidx.compose.runtime.EffectsKt;
import androidx.compose.runtime.MutableIntState;
import androidx.compose.runtime.SnapshotIntStateKt;
import androidx.compose.runtime.saveable.RememberSaveableKt;
import androidx.compose.ui.platform.AndroidCompositionLocals_androidKt;
import app.lawnchair.ui.preferences.destinations.DockPreferencesKt;
import kotlin.Unit;

/** Material tabs for the two original settings screens. Only the selected
 * index is UI state. The existing controls own all preference values. */
public final class PreferenceTabs {
    private static final String FROM_EFFECTS = "app.lawnchair.personal.dock.BACKGROUND";
    private static final String[] DOCK_ES = {"Diseño", "Fondo", "Buscar"};
    private static final String[] DOCK_EN = {"Layout", "Style", "Search"};
    private static final String[] FOLDERS_ES = {"Estilo", "Diseño"};
    private static final String[] FOLDERS_EN = {"Style", "Layout"};

    private PreferenceTabs() {}

    public static void fromEffects(Intent intent) {
        intent.putExtra(FROM_EFFECTS, true);
    }

    private static Intent intent(Context context) {
        while (context instanceof ContextWrapper) {
            if (context instanceof Activity) return ((Activity) context).getIntent();
            context = ((ContextWrapper) context).getBaseContext();
        }
        return null;
    }

    public static int dock(Composer composer) {
        // The effects editor launches a new PreferenceActivity. Consume the
        // hint once, after successful composition, without touching its route.
        Intent source = intent((Context) composer.consume(AndroidCompositionLocals_androidKt.getLocalContext()));
        boolean background = source != null && source.getBooleanExtra(FROM_EFFECTS, false);
        composer.startReplaceGroup(0x64b70ff);
        if (background) {
            EffectsKt.SideEffect(() -> {
                source.removeExtra(FROM_EFFECTS);
                return Unit.INSTANCE;
            }, composer, 0);
        }
        composer.endReplaceGroup();
        return row(composer, 0x64b7000, DOCK_ES, DOCK_EN, background ? 1 : 0);
    }

    public static int folders(Composer composer) {
        return row(composer, 0x64b7100, FOLDERS_ES, FOLDERS_EN, 0);
    }

    private static int row(Composer composer, int key, String[] spanish, String[] english, int initial) {
        composer.startReplaceGroup(key);
        Configuration config = (Configuration) composer.consume(
                AndroidCompositionLocals_androidKt.getLocalConfiguration());
        String[] names = "es".equals(config.getLocales().get(0).getLanguage()) ? spanish : english;
        MutableIntState selection = RememberSaveableKt.rememberSaveable(new Object[0],
                () -> SnapshotIntStateKt.mutableIntStateOf(initial), composer, 0);
        int current = selection.getIntValue();
        int active = current >= 0 && current < names.length ? current : 0;
        DockPreferencesKt.preferenceTabRow(active, (row, flags) -> {
            for (int i = 0; i < names.length; i++) {
                final int index = i;
                row.startReplaceGroup(key + 1 + index);
                DockPreferencesKt.preferenceTab(active == index, () -> {
                    selection.setIntValue(index);
                    return Unit.INSTANCE;
                }, (text, ignored) -> {
                    DockPreferencesKt.preferenceTabText(names[index], text);
                    return Unit.INSTANCE;
                }, row);
                row.endReplaceGroup();
            }
            return Unit.INSTANCE;
        }, composer);
        composer.endReplaceGroup();
        return active;
    }
}
