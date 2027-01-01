package app.lawnchair.personal;

import static app.lawnchair.personal.FolderLook.CIRCULAR;
import static app.lawnchair.personal.FolderLook.ONE_UI;

import android.app.AlertDialog;
import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import app.lawnchair.gestures.folder.FolderResize;
import com.android.launcher3.Launcher;
import com.android.launcher3.folder.FolderIcon;
import com.android.launcher3.model.data.FolderInfo;

/** The two flags belong to the folder's database row, including when it moves. */
public final class FolderOptions implements View.OnLongClickListener {
    private static final int COVER = 0x10;

    private final Launcher launcher;
    private final FolderIcon icon;
    private final FolderInfo info;

    public FolderOptions(Launcher launcher, FolderIcon icon) {
        this.launcher = launcher;
        this.icon = icon;
        info = icon.mInfo;
    }

    private static boolean spanish(Context context) {
        return "es".equals(context.getResources().getConfiguration().getLocales().get(0).getLanguage());
    }

    public static String title(Context context) {
        return spanish(context) ? "Estilo y apertura" : "Style and opening";
    }

    private boolean editable() {
        return !launcher.isFinishing() && !launcher.isDestroyed() && icon.mInfo == info
                && FolderResize.INSTANCE.canEdit(launcher, icon);
    }

    @Override public boolean onLongClick(View view) {
        if (!editable()) return true;
        AlertDialog.Builder builder = new AlertDialog.Builder(launcher);
        Context context = builder.getContext();
        boolean es = spanish(context);
        int margin = dp(context, 24);
        ScrollView scroll = new ScrollView(context);
        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(margin, margin / 2, margin, margin / 2);
        scroll.addView(content, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);

        RadioGroup sizes = new RadioGroup(context);
        sizes.setOrientation(LinearLayout.VERTICAL);
        content.addView(sizes);
        boolean small = info.spanX == 1 && info.spanY == 1;
        boolean large = info.spanX == 2 && info.spanY == 2;
        boolean oneUi = info.hasOption(ONE_UI);
        if (!small && !large) {
            choice(sizes, (es ? "Conservar " : "Keep ") + info.spanX + " × " + info.spanY, true);
        }
        RadioButton normal = choice(sizes, es ? "1 × 1 · Normal" : "1 × 1 · Standard", small);
        RadioButton classic = choice(sizes, es ? "2 × 2 · Clásica" : "2 × 2 · Classic", large && !oneUi);
        RadioButton direct = choice(sizes, es ? "2 × 2 · Estilo One UI" : "2 × 2 · One UI style", large && oneUi);
        note(content, es
                ? "En el estilo One UI, toca un icono para abrir la app. Toca el fondo o las miniaturas para abrir la carpeta."
                : "In One UI style, tap an icon to launch the app. Tap the background or thumbnails to open the folder.");

        Switch circular = new Switch(context);
        circular.setText(es ? "Apertura circular" : "Circular opening");
        circular.setTextSize(16);
        circular.setMinHeight(dp(context, 48));
        circular.setSwitchPadding(dp(context, 12));
        circular.setChecked(info.hasOption(CIRCULAR));
        content.addView(circular);
        note(content, es
                ? "Gira con el dedo para recorrer las apps. Toca la rueda para frenarla o el centro para ver la carpeta completa y sus widgets."
                : "Spin with your finger to browse apps. Tap the wheel to stop it or tap the center to open the full folder and its widgets.");
        if (info.hasOption(COVER)) {
            note(content, es
                    ? "En 1 × 1 con portada, toca para abrir la primera app y desliza hacia arriba para abrir la carpeta."
                    : "With a 1 × 1 cover, tap to launch the first app and swipe up to open the folder.");
        }

        AlertDialog dialog = builder.setTitle(title(context)).setView(scroll)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(es ? "Aplicar" : "Apply", null).show();
        // Keep the dialog open if the new footprint is obstructed. This also
        // lets the user choose the current size and only change how it opens.
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(button -> {
            int side = normal.isChecked() ? 1 : (classic.isChecked() || direct.isChecked() ? 2 : 0);
            if (apply(side, direct.isChecked(), circular.isChecked())) dialog.dismiss();
        });
        return true;
    }

    private boolean apply(int side, boolean oneUi, boolean circular) {
        if (!editable()) return true;
        if (side > 0 && (info.spanX != side || info.spanY != side)
                && !FolderResize.INSTANCE.resizeSquare(launcher, icon, side)) {
            FolderResize.INSTANCE.noSpace(launcher);
            return false;
        }
        // Other sizes remember their previous 2 × 2 style. Never change the
        // cover bit, the folder ID, widget slots or the user's folder title.
        boolean restyle = side == 2 && info.hasOption(ONE_UI) != oneUi;
        if (restyle) info.setOption(ONE_UI, oneUi, launcher.getModelWriter());
        info.setOption(CIRCULAR, circular, launcher.getModelWriter());
        // Resizing already refreshes the preview. A switch between 2 × 2
        // styles needs its own rebuild, a change to circular opening doesn't.
        if (restyle) icon.onItemsChanged(false);
        return true;
    }

    private static RadioButton choice(RadioGroup group, String name, boolean checked) {
        RadioButton option = new RadioButton(group.getContext());
        option.setId(View.generateViewId());
        option.setText(name);
        option.setTextSize(16);
        option.setMinHeight(dp(group.getContext(), 48));
        group.addView(option, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        if (checked) group.check(option.getId());
        return option;
    }

    private static void note(LinearLayout content, String text) {
        TextView note = new TextView(content.getContext());
        note.setText(text);
        note.setTextSize(14);
        note.setPadding(0, 0, 0, dp(content.getContext(), 12));
        content.addView(note);
    }

    private static int dp(Context context, int value) {
        return Math.round(context.getResources().getDisplayMetrics().density * value);
    }
}
