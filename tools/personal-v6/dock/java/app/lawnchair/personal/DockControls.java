package app.lawnchair.personal;

import android.content.Context;
import androidx.compose.runtime.Composer;
import androidx.compose.ui.platform.AndroidCompositionLocals_androidKt;
import app.lawnchair.preferences.PreferenceAdapter;
import app.lawnchair.preferences.PreferenceAdapterImpl;
import app.lawnchair.ui.preferences.components.controls.ListPreferenceEntry;
import app.lawnchair.ui.preferences.components.controls.ListPreferenceKt;
import app.lawnchair.ui.preferences.components.controls.SliderPreferenceKt;
import app.lawnchair.ui.preferences.components.controls.SwitchPreferenceKt;
import app.lawnchair.ui.preferences.visual.SurfaceEffects;
import java.util.Arrays;
import java.util.Collection;
import kotlin.Unit;
import kotlin.jvm.functions.Function0;
import kotlin.ranges.IntRange;

/** Bind the original Compose controls to one persisted appearance per dock. */
public final class DockControls {
    private DockControls() {}

    private interface Write<T> { void set(T value); }

    private static Context context(Composer composer) {
        return (Context) composer.consume(AndroidCompositionLocals_androidKt.getLocalContext());
    }

    private static boolean spanish(Composer composer) {
        return "es".equals(context(composer).getResources().getConfiguration()
                .getLocales().get(0).getLanguage());
    }

    private static <T> PreferenceAdapter<T> adapter(Composer composer, int key,
            Function0<T> read, Write<T> write) {
        composer.startReplaceGroup(key);
        Object cached = composer.rememberedValue();
        if (!(cached instanceof PreferenceAdapterImpl)) {
            cached = new PreferenceAdapterImpl<>(read, value -> {
                write.set(value);
                return Unit.INSTANCE;
            });
            composer.updateRememberedValue(cached);
        }
        composer.endReplaceGroup();
        @SuppressWarnings("unchecked") PreferenceAdapter<T> result = (PreferenceAdapter<T>) cached;
        return result;
    }

    public static PreferenceAdapter<Boolean> enabled(Composer composer) {
        DockStyle style = new DockStyle(context(composer));
        return adapter(composer, 0x6498d01, style::enabled, style::enable);
    }

    public static String title(Composer composer) {
        return spanish(composer) ? "Fondo del dock" : "Dock background";
    }

    // Some versions of v6 only have English strings here. Distinguish the
    // two search-bar sliders from the background of the entire dock.
    public static String label(int id, Composer composer) {
        Context ctx = context(composer);
        String name = ctx.getResources().getResourceEntryName(id);
        String language = ctx.getResources().getConfiguration().getLocales().get(0).getLanguage();
        if ("es".equals(language)) {
            switch (name) {
                case "hotseat_background": return "Mostrar fondo";
                case "hotseat_bg_corner_radius": return "Radio de las esquinas del dock";
                case "hotseat_bg_horizontal_inset_left": return "Margen izquierdo";
                case "hotseat_bg_horizontal_inset_right": return "Margen derecho";
                case "hotseat_bg_vertical_inset_top": return "Margen superior";
                case "hotseat_bg_vertical_inset_bottom": return "Margen inferior";
                case "corner_radius_label": return "Radio de las esquinas del buscador";
                case "qsb_hotseat_background_transparency": return "Opacidad del buscador";
            }
        } else if ("en".equals(language)) {
            if ("corner_radius_label".equals(name)) return "Search bar corner radius";
            if ("qsb_hotseat_background_transparency".equals(name)) return "Search bar opacity";
        }
        return ctx.getString(id);
    }

    public static void shape(Composer composer) {
        boolean es = spanish(composer);
        DockStyle style = new DockStyle(context(composer));
        PreferenceAdapter<Boolean> floating = adapter(composer, 0x6498d02, style::floating, style::floating);
        ListPreferenceKt.ListPreference(floating, Arrays.asList(
                new ListPreferenceEntry<>(true, true, null, (c, i) -> es ? "Flotante" : "Floating"),
                new ListPreferenceEntry<>(false, true, null, (c, i) -> es ? "Desde abajo" : "Bottom panel")),
                es ? "Forma del dock" : "Dock shape", null, true, null, null, composer, 0, 0x78);
    }

    public static void effects(Composer composer) {
        boolean es = spanish(composer);
        DockStyle style = new DockStyle(context(composer));
        PreferenceAdapter<Integer> tint = adapter(composer, 0x6498d03, style::tint, style::tint);
        PreferenceAdapter<Boolean> blur = adapter(composer, 0x6498d04, style::blur, style::blur);
        PreferenceAdapter<Integer> strength = adapter(composer, 0x6498d05, style::strength, style::strength);
        SliderPreferenceKt.SliderPreference(es ? "Opacidad del color" : "Tint opacity", tint,
                new IntRange(0, 100), 1, false, "%", true, composer, 0, 0x50);
        boolean gaussian = blur.getState().getValue();
        String hint = null;
        if (gaussian) {
            if (tint.getState().getValue() == 100) {
                hint = es ? "Baja la opacidad para ver el desenfoque."
                        : "Lower the opacity to see the blur.";
            } else {
                hint = es ? "Si Android restringe el fondo, elige una imagen en la galería de Lawnchair."
                        : "If Android restricts wallpaper access, choose an image in Lawnchair’s gallery.";
            }
        }
        SwitchPreferenceKt.SwitchPreference(blur, es ? "Desenfoque gaussiano" : "Gaussian blur",
                null, hint, true, null, composer, 0, 0x34);
        composer.startReplaceGroup(gaussian ? 0x6498d06 : 0x6498d07);
        if (gaussian) {
            SliderPreferenceKt.SliderPreference(es ? "Intensidad del desenfoque" : "Blur strength",
                    strength, new IntRange(1, 50), 1, false, "", true, composer, 0, 0x50);
        }
        composer.endReplaceGroup();
    }

    // Compose rebuilds the dummy launcher when a member of the preview key changes.
    public static void preview(Composer composer, Collection<Object> keys) {
        Context ctx = context(composer);
        DockStyle.ensureMigrated(ctx);
        keys.add(SurfaceEffects.INSTANCE.current(DockStyle.AREA, composer, 54));
        keys.add(ctx.getSharedPreferences(DockStyle.FILE, 0).getBoolean(DockStyle.FLOATING, false));
    }
}
