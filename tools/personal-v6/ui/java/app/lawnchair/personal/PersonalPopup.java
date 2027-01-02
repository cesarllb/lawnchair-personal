package app.lawnchair.personal;

import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.os.Build;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckedTextView;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.Arrays;
import java.util.List;
import java.util.function.BiPredicate;
import java.util.function.IntConsumer;
import java.util.function.Predicate;

/** Keep the window, content and recycled rows on a single palette. In the
 * launcher, the activity's text colors can differ from the dialog's theme. */
public class PersonalPopup extends Dialog {
    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;
    final FolderTheme theme;
    final LinearLayout body;
    private final TextView heading;

    private PersonalPopup(Context context, String title) {
        super(context, FolderTheme.isDark(context) ? android.R.style.Theme_Material_Dialog
                : android.R.style.Theme_Material_Light_Dialog);
        Context c = getContext();
        theme = new FolderTheme(c);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        setTitle(title);
        setCanceledOnTouchOutside(true);
        Window window = getWindow();
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.setDimAmount(.42f);
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                | WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);

        heading = theme.text(title, 20, theme.ink, true);
        heading.setMaxLines(2);
        heading.setEllipsize(TextUtils.TruncateAt.END);
        heading.setPaddingRelative(dp(12), dp(8), dp(6), dp(8));
        if (Build.VERSION.SDK_INT >= 28) heading.setAccessibilityHeading(true);
        body = new LinearLayout(c) {
            @Override protected void onMeasure(int w, int h) {
                int cap = dp(Math.min(600, getResources().getConfiguration().screenHeightDp - 32));
                if (MeasureSpec.getMode(h) != MeasureSpec.UNSPECIFIED) cap = Math.min(cap, MeasureSpec.getSize(h));
                // Leave room for the first result with a landscape keyboard.
                if (PersonalPopup.this instanceof Search) heading.setVisibility(cap < dp(200) ? GONE : VISIBLE);
                super.onMeasure(w, MeasureSpec.makeMeasureSpec(Math.max(0, cap), MeasureSpec.AT_MOST));
            }
        };
        if (Build.VERSION.SDK_INT >= 29) body.setForceDarkAllowed(false);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setBackground(theme.box(theme.surface, 26));
        body.setPadding(dp(10), dp(8), dp(10), dp(8));
        body.setFocusableInTouchMode(true);
        setContentView(body, new ViewGroup.LayoutParams(MATCH, WRAP));
    }

    final int dp(int n) { return theme.dp(n); }

    final void present() {
        body.requestFocus();
        show();
        int width = getContext().getResources().getConfiguration().screenWidthDp;
        getWindow().setLayout(dp(Math.min(440, width - 32)), WRAP);
    }

    /** Use a bounded wrap-content list. A single match or an empty search
     * shouldn't reserve a full screen of blank rows. */
    final ListView choices(EditText input) {
        Context c = getContext();
        LinearLayout header = new LinearLayout(c);
        header.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout titles = new LinearLayout(c);
        titles.setOrientation(LinearLayout.VERTICAL);
        titles.addView(heading, MATCH, WRAP);
        if (input != null) titles.addView(input, MATCH, WRAP);
        header.addView(titles, new LinearLayout.LayoutParams(0, WRAP, 1));
        ImageButton close = new ImageButton(c);
        close.setContentDescription(c.getString(android.R.string.cancel));
        close.setBackgroundTintList(null);
        close.setImageTintList(null);
        close.setBackground(new InsetDrawable(theme.touch(theme.segment, 24), dp(5)));
        close.setImageDrawable(theme.symbol(FolderTheme.CLOSE, theme.ink, 21));
        close.setOnClickListener(v -> cancel());
        header.addView(close, dp(48), dp(48));
        header.setPadding(0, 0, 0, dp(4));
        body.addView(header, MATCH, WRAP);
        ListView list = new ListView(c);
        list.setBackground(null);
        list.setDivider(null);
        list.setSelector(theme.box(theme.segment, 16));
        list.setCacheColorHint(Color.TRANSPARENT);
        list.setDrawSelectorOnTop(false);
        body.addView(list, new LinearLayout.LayoutParams(MATCH, WRAP, 1));
        return list;
    }

    static Dialog choose(Context c, String title, String[] labels, int checked, IntConsumer action) {
        PersonalPopup box = new PersonalPopup(c, title);
        ListView list = box.choices(null);
        list.setAdapter(box.rows(Arrays.asList(labels), (item, i) -> i == checked));
        list.setOnItemClickListener((parent, row, i, id) -> {
            box.dismiss();
            action.accept(i);
        });
        box.present();
        if (checked > 0 && checked < labels.length) list.setSelection(checked);
        return box;
    }

    /** The original folder widget picker already supplies its own callback. */
    public static void widgets(Context context, int title, CharSequence[] labels,
            DialogInterface.OnClickListener action) {
        actions(context, context.getString(title), labels, action);
    }

    /** A list of actions, without the selection indicators used by choose(). */
    static Dialog actions(Context context, String title, CharSequence[] labels,
            DialogInterface.OnClickListener action) {
        PersonalPopup box = new PersonalPopup(context, title);
        ListView list = box.choices(null);
        list.setAdapter(box.rows(Arrays.asList(labels), null));
        list.setOnItemClickListener((parent, row, i, id) -> {
            box.dismiss();
            action.onClick(box, i);
        });
        box.present();
        return box;
    }

    static Dialog confirm(Context context, String title, String message, String positive, Runnable action) {
        PersonalPopup box = new PersonalPopup(context, title);
        Context c = box.getContext();
        FolderTheme t = box.theme;
        ScrollView scroll = new ScrollView(c);
        LinearLayout text = new LinearLayout(c);
        text.setOrientation(LinearLayout.VERTICAL);
        box.heading.setMaxLines(Integer.MAX_VALUE);
        text.addView(box.heading, MATCH, WRAP);
        TextView detail = t.text(message, 16, t.quiet, false);
        detail.setPadding(t.dp(12), t.dp(4), t.dp(12), t.dp(16));
        text.addView(detail, MATCH, WRAP);
        scroll.addView(text, MATCH, WRAP);
        box.body.addView(scroll, new LinearLayout.LayoutParams(MATCH, WRAP, 1));
        LinearLayout footer = new LinearLayout(c);
        Button cancel = t.button(c.getString(android.R.string.cancel), box::cancel);
        cancel.setTextColor(t.ink);
        cancel.setBackground(t.touch(Color.TRANSPARENT, 24));
        Button accept = t.button(positive, () -> {
            box.dismiss();
            action.run();
        });
        accept.setTextColor(t.onAccent);
        accept.setBackground(t.touch(t.accent, 24));
        for (Button button : new Button[]{cancel, accept}) {
            button.setPadding(t.dp(8), t.dp(6), t.dp(8), t.dp(6));
            footer.addView(button, new LinearLayout.LayoutParams(0, WRAP, 1));
        }
        box.body.addView(footer, MATCH, WRAP);
        box.present();
        return box;
    }

    static Search search(Context c, String title, String hint, String loading) {
        Search box = new Search(c, title, hint, loading);
        box.present();
        return box;
    }

    static final class Search extends PersonalPopup {
        final EditText search;
        final TextView status;
        final ListView list;

        private Search(Context c, String title, String hint, String loading) {
            super(c, title);
            search = new EditText(getContext());
            search.setSingleLine(true);
            search.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
            search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
            search.setTextSize(16);
            search.setHint(hint);
            search.setHintTextColor(theme.quiet);
            search.setTextColor(theme.ink);
            search.setHighlightColor(theme.selected);
            search.setBackgroundTintList(null);
            search.setBackground(theme.box(theme.card, 16));
            search.setPadding(dp(14), dp(8), dp(14), dp(8));
            search.setMinHeight(dp(48));
            search.setEnabled(false);
            list = choices(search);
            status = theme.text(loading, 15, theme.quiet, false);
            status.setPadding(dp(12), dp(12), dp(12), dp(12));
            status.setBackground(theme.touch(theme.card, 16));
            status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
            body.addView(status, MATCH, WRAP);
            list.setEmptyView(status);
        }

        <T> ArrayAdapter<T> adapter(List<T> entries, Predicate<T> selected) {
            return rows(entries, (item, i) -> selected.test(item));
        }
    }

    final <T> ArrayAdapter<T> rows(List<T> items, BiPredicate<T, Integer> selected) {
        return new ArrayAdapter<T>(getContext(), 0, items) {
            @Override public View getView(int position, View view, ViewGroup parent) {
                CheckedTextView row = (CheckedTextView) view;
                if (row == null) {
                    row = new CheckedTextView(getContext());
                    row.setTextSize(16);
                    row.setTextColor(theme.ink);
                    row.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
                    row.setMaxLines(2);
                    row.setEllipsize(TextUtils.TruncateAt.END);
                    row.setBackgroundTintList(null);
                    row.setPaddingRelative(dp(12), dp(9), dp(12), dp(9));
                    row.setCheckMarkTintList(null);
                    row.setCheckMarkDrawable(null);
                }
                boolean checked = selected != null && selected.test(getItem(position), position);
                if (view == null || row.isChecked() != checked) {
                    row.setChecked(checked);
                    row.setBackground(theme.touch(checked ? theme.selected : Color.TRANSPARENT, 16));
                    row.setTypeface(checked ? theme.medium : Typeface.DEFAULT);
                    if (selected != null) {
                        GradientDrawable mark = new GradientDrawable();
                        mark.setShape(GradientDrawable.OVAL);
                        mark.setSize(dp(20), dp(20));
                        mark.setStroke(dp(2), checked ? theme.accent : theme.quiet);
                        mark.setColor(checked ? theme.accent : Color.TRANSPARENT);
                        row.setCheckMarkDrawable(new InsetDrawable(mark, dp(6), 0, dp(6), 0));
                    }
                    // CheckedTextView resets its minimum when the mark changes.
                    row.setMinHeight(dp(50));
                }
                row.setText(getItem(position).toString());
                return row;
            }
        };
    }
}
