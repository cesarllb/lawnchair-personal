package app.lawnchair.personal;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.TextView;
import com.android.launcher3.Launcher;
import com.android.launcher3.logging.StatsLogManager;
import com.android.launcher3.views.OptionsPopupView;
import java.util.ArrayList;
import kotlin.jvm.functions.Function1;

/** Both native entry points edit the very same draft. */
public final class SliderEntry {
    private static String title(Context c) {
        return QuickShortcuts.es(c) ? "Deslizador" : "Slider";
    }

    public static void add(Launcher home, ArrayList<OptionsPopupView.OptionItem> options) {
        FolderTheme theme = new FolderTheme(home);
        options.add(Math.min(2, options.size()), new OptionsPopupView.OptionItem(
                title(home), theme.symbol(FolderTheme.WIDE, theme.ink, 24),
                StatsLogManager.LauncherEvent.IGNORE, ignored -> {
                    SliderEditor.show(home.getDragLayer(), true);
                    return true;
                }));
    }

    public static Function1<Context, View> settings() {
        return c -> {
            FolderTheme theme = new FolderTheme(c);
            TextView row = theme.text(title(c), 16, theme.ink, true);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPaddingRelative(theme.dp(20), theme.dp(16), theme.dp(20), theme.dp(16));
            row.setCompoundDrawablePadding(theme.dp(16));
            row.setCompoundDrawablesRelativeWithIntrinsicBounds(
                    theme.symbol(FolderTheme.WIDE, theme.accent, 24), null,
                    theme.symbol(FolderTheme.NEXT, theme.quiet, 20), null);
            row.setBackground(theme.touch(theme.card, 20));
            row.setOnClickListener(view -> SliderEditor.show(view, false));
            row.setFocusable(true);
            return row;
        };
    }
}
