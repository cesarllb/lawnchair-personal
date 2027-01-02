package app.lawnchair.personal;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

/** Keyboard and TalkBack alternatives to the two drag handles. Edits remain drafts. */
final class WidgetControls {
    private WidgetControls() {}

    static Dialog show(Context context, WidgetFrame frame, boolean es, Runnable update) {
        return show(context, frame, es, update, () -> {});
    }

    static Dialog show(Context context, WidgetFrame frame, boolean es, Runnable update, Runnable save) {
        Dialog dialog = new Dialog(context, FolderTheme.isDark(context) ? android.R.style.Theme_Material_Dialog
                : android.R.style.Theme_Material_Light_Dialog);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        dialog.setCanceledOnTouchOutside(true);
        FolderTheme t = new FolderTheme(dialog.getContext());
        LinearLayout body = new LinearLayout(t.context);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setBackground(t.box(t.surface, 24));
        body.setPadding(t.dp(16), t.dp(16), t.dp(16), t.dp(12));
        String title = es ? "Tamaño y posición" : "Size and position";
        dialog.setTitle(title);
        body.addView(t.text(title, 19, t.ink, true));
        String before = frame.encode();
        String[] labels = es ? new String[]{"Ancho", "Alto", "Horizontal", "Vertical"}
                : new String[]{"Width", "Height", "Horizontal", "Vertical"};
        String[] names = es ? new String[]{"Reducir ancho", "Aumentar ancho", "Reducir alto", "Aumentar alto",
                "Mover a la izquierda", "Mover a la derecha", "Mover arriba", "Mover abajo"}
                : new String[]{"Narrower", "Wider", "Shorter", "Taller", "Move left", "Move right", "Move up", "Move down"};
        String[] marks = {"−", "+", "−", "+", "←", "→", "↑", "↓"};
        TextView[] values = new TextView[4];
        Runnable refresh = () -> {
            update.run();
            int[] dims = {frame.width, frame.height, frame.left, frame.top};
            for (int i = 0; i < 4; i++) {
                String text = labels[i] + " · " + Math.round(dims[i] / t.density) + " dp";
                if (!text.contentEquals(values[i].getText())) values[i].setText(text);
            }
        };
        for (int i = 0; i < 4; i++) {
            int axis = i;
            LinearLayout row = new LinearLayout(t.context);
            row.setGravity(Gravity.CENTER_VERTICAL);
            values[i] = t.text("", 15, t.ink, false);
            values[i].setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
            row.addView(values[i], new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
            for (int j = 0; j < 2; j++) {
                int step = t.dp(j == 0 ? -12 : 12);
                int index = 2 * i + j;
                Button b = t.button(marks[index], () -> {
                    if (axis < 2) frame.resizeTo(frame.width + (axis == 0 ? step : 0),
                            frame.height + (axis == 1 ? step : 0));
                    else frame.moveTo(frame.left + (axis == 2 ? step : 0),
                            frame.top + (axis == 3 ? step : 0));
                    refresh.run();
                });
                b.setContentDescription(names[index]);
                b.setPadding(0, 0, 0, 0);
                b.setTextSize(20);
                b.setTextColor(t.accent);
                b.setBackground(t.touch(t.card, 20));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(t.dp(48), t.dp(48));
                lp.setMarginStart(t.dp(4));
                lp.topMargin = t.dp(5);
                row.addView(b, lp);
            }
            body.addView(row, MATCH_PARENT, WRAP_CONTENT);
        }
        refresh.run();
        Button reset = t.button(es ? "Restablecer" : "Reset", () -> {
            frame.restore(null);
            refresh.run();
        });
        reset.setTextColor(t.accent);
        body.addView(reset, MATCH_PARENT, WRAP_CONTENT);
        LinearLayout footer = new LinearLayout(t.context);
        Button cancel = t.button(es ? "Cancelar" : "Cancel", dialog::cancel);
        cancel.setTextColor(t.accent);
        Button accept = t.button(es ? "Aplicar" : "Apply", () -> {
            save.run();
            dialog.dismiss();
        });
        accept.setTextColor(t.onAccent);
        accept.setBackground(t.touch(t.accent, 24));
        footer.addView(cancel, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
        footer.addView(accept, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
        body.addView(footer, MATCH_PARENT, WRAP_CONTENT);
        ScrollView scroll = new ScrollView(t.context);
        scroll.addView(body, MATCH_PARENT, WRAP_CONTENT);
        dialog.setContentView(scroll);
        dialog.setOnCancelListener(d -> { frame.restore(before); update.run(); });
        dialog.show();
        int width = Math.max(1, Math.min(376, context.getResources().getConfiguration().screenWidthDp - 24));
        dialog.getWindow().setLayout(t.dp(width), WRAP_CONTENT);
        return dialog;
    }
}
