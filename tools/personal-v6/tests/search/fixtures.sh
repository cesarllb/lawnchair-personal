#!/usr/bin/env bash
# Minimal Android and launcher doubles for the controller test. All sources
# live under the temporary directory supplied by check-search.sh.
set -euo pipefail
root=${1:?missing temporary source directory}

test_double() {
    local name=$1 file="$root/${1//.//}.java"
    mkdir -p "${file%/*}"
    printf 'package %s;\n' "${name%.*}" > "$file"
    cat >> "$file"
}

test_double android.graphics.Rect <<'JAVA'
public class Rect {}
JAVA

test_double android.content.Intent <<'JAVA'
public class Intent {}
JAVA

test_double android.os.SystemClock <<'JAVA'
public class SystemClock {
    public static long now = 1;
    public static long uptimeMillis() { return now; }
}
JAVA

test_double android.text.Editable <<'JAVA'
public interface Editable extends CharSequence {}
JAVA

test_double android.text.SpannableStringBuilder <<'JAVA'
public class SpannableStringBuilder implements Editable {
    private final String text;
    public SpannableStringBuilder(String value) { text = value; }
    public int length() { return text.length(); }
    public char charAt(int i) { return text.charAt(i); }
    public String toString() { return text; }
    public CharSequence subSequence(int i, int j) { return text.subSequence(i, j); }
    public <T> T[] getSpans(int i, int j, Class<T> type) { return null; }
    public void removeSpan(Object span) {}
}
JAVA

test_double android.text.TextUtils <<'JAVA'
public class TextUtils {
    public static boolean isEmpty(CharSequence s) { return s == null || s.length() == 0; }
}
JAVA

test_double android.text.TextWatcher <<'JAVA'
public interface TextWatcher {
    void beforeTextChanged(CharSequence s, int start, int count, int after);
    void onTextChanged(CharSequence s, int start, int before, int count);
    void afterTextChanged(Editable text);
}
JAVA

test_double android.text.style.SuggestionSpan <<'JAVA'
public class SuggestionSpan {
    public String[] getSuggestions() { return null; }
}
JAVA

test_double android.view.KeyEvent <<'JAVA'
public class KeyEvent {
    public static final int KEYCODE_ENTER = 66, KEYCODE_NUMPAD_ENTER = 160, KEYCODE_A = 29;
    public static final int ACTION_DOWN = 0, ACTION_UP = 1;
    private final int key, action, repeat;
    public boolean canceled, modified;

    public KeyEvent(int key, int action, int repeat) {
        this.key = key;
        this.action = action;
        this.repeat = repeat;
    }
    public int getKeyCode() { return key; }
    public int getAction() { return action; }
    public int getRepeatCount() { return repeat; }
    public boolean hasNoModifiers() { return !modified; }
    public boolean isCanceled() { return canceled; }
}
JAVA

test_double android.view.inputmethod.EditorInfo <<'JAVA'
public class EditorInfo {
    public static final int IME_NULL = 0, IME_ACTION_GO = 2, IME_ACTION_SEARCH = 3;
    public static final int IME_ACTION_NEXT = 5, IME_ACTION_DONE = 6;
}
JAVA

test_double android.view.View <<'JAVA'
public class View {
    public interface OnKeyListener { boolean onKey(View view, int key, KeyEvent event); }
    public OnKeyListener keyListener;
    public int position, clicks;
    public Object tag;
    public Runnable next;
    public float alpha = 1f;
    public boolean visible = true, enabled = true, clickable = true, shown = true;
    public boolean focused = true, window = true;

    public Object getTag() { return tag; }
    public void setOnKeyListener(OnKeyListener listener) { keyListener = listener; }
    public boolean isFocused() { return focused; }
    public boolean isShown() { return shown; }
    public void setVisibility(int flag) { shown = flag == 0; }
    public boolean isEnabled() { return enabled; }
    public boolean hasWindowFocus() { return window; }
    public float getAlpha() { return alpha; }
    public boolean isClickable() { return clickable; }
    public boolean getGlobalVisibleRect(android.graphics.Rect rect) { return visible; }
    public boolean performClick() { clicks++; return true; }

    // Advance only when the test requests a frame, with no sleeps.
    public void postOnAnimation(Runnable callback) {
        if (next != null) throw new AssertionError("Duplicate pending submit");
        next = callback;
    }
    public boolean removeCallbacks(Runnable callback) {
        if (next == callback) next = null;
        return true;
    }
    public void frame(int millis) {
        android.os.SystemClock.now += millis;
        Runnable callback = next;
        next = null;
        if (callback != null) callback.run();
    }
}
JAVA

test_double android.view.ViewGroup <<'JAVA'
public class ViewGroup extends View {
    public View[] views = {};
    public int getChildCount() { return views.length; }
    public View getChildAt(int index) { return views[index]; }
}
JAVA

test_double android.widget.TextView <<'JAVA'
import android.text.*;
import android.view.*;

public class TextView extends View {
    public interface OnEditorActionListener {
        boolean onEditorAction(TextView view, int action, KeyEvent event);
    }
    public OnEditorActionListener editor;
    private TextWatcher watcher;
    private Editable text = new SpannableStringBuilder("");
    public void setOnEditorActionListener(OnEditorActionListener listener) { editor = listener; }
    public void addTextChangedListener(TextWatcher listener) { watcher = listener; }
    public CharSequence getText() { return text; }
    public Editable getEditableText() { return text; }
    public void setText(String value) {
        text = new SpannableStringBuilder(value);
        watcher.afterTextChanged(text);
    }
}
JAVA

test_double androidx.recyclerview.widget.RecyclerView <<'JAVA'
public class RecyclerView extends android.view.ViewGroup {
    public boolean pending;
    public boolean hasPendingAdapterUpdates() { return pending; }
    public int getChildAdapterPosition(android.view.View child) { return child.position; }
}
JAVA

test_double com.android.launcher3.Utilities <<'JAVA'
public class Utilities {
    public static String trim(CharSequence s) { return s.toString().trim(); }
}
JAVA

test_double com.android.launcher3.ExtendedEditText <<'JAVA'
public class ExtendedEditText extends android.widget.TextView {
    public interface OnBackKeyListener { boolean onBackKey(); }
    public void setOnBackKeyListener(OnBackKeyListener listener) {}
    public void reset() { setText(""); }
    public void hideKeyboard() {}
    public void clearFocus() { focused = false; }
    public void showKeyboard() { focused = true; }
}
JAVA

test_double com.android.launcher3.model.data.AppInfo <<'JAVA'
import android.content.Intent;
public class AppInfo {
    public Intent intent = new Intent();
    public Intent getIntent() { return intent; }
}
JAVA

test_double com.android.launcher3.views.ActivityContext <<'JAVA'
public interface ActivityContext {
    com.android.launcher3.allapps.ActivityAllAppsContainerView<?> getAppsView();
}
JAVA

test_double com.android.launcher3.allapps.BaseAllAppsAdapter <<'JAVA'
public class BaseAllAppsAdapter { public static class AdapterItem {} }
JAVA

test_double com.android.launcher3.allapps.ActivityAllAppsContainerView <<'JAVA'
import com.android.launcher3.allapps.search.SearchAdapterProvider;
public class ActivityAllAppsContainerView<T> {
    public SearchRecyclerView mSearchRecyclerView = new SearchRecyclerView();
    public SearchAdapterProvider<?> provider = new SearchAdapterProvider<>();
    public SearchAdapterProvider<?> getMainAdapterProvider() { return provider; }
}
JAVA

test_double com.android.launcher3.allapps.search.SearchAdapterProvider <<'JAVA'
public class SearchAdapterProvider<T> {
    public android.view.View highlighted;
    public android.view.View getHighlightedItem() { return highlighted; }
}
JAVA

test_double com.android.launcher3.allapps.SearchRecyclerView <<'JAVA'
public class SearchRecyclerView extends androidx.recyclerview.widget.RecyclerView {}
JAVA
