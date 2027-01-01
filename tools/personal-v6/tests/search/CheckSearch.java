import static android.view.KeyEvent.*;
import static android.view.inputmethod.EditorInfo.*;

import android.view.KeyEvent;
import android.view.View;
import com.android.launcher3.ExtendedEditText;
import com.android.launcher3.allapps.ActivityAllAppsContainerView;
import com.android.launcher3.allapps.BaseAllAppsAdapter.AdapterItem;
import com.android.launcher3.allapps.SearchRecyclerView;
import com.android.launcher3.allapps.search.AllAppsSearchBarController;
import com.android.launcher3.model.data.AppInfo;
import com.android.launcher3.search.SearchAlgorithm;
import com.android.launcher3.search.SearchCallback;
import java.util.ArrayList;

/** Drive the real controller through the listeners it installs on the search field. */
public final class CheckSearch {
    private static int checks;
    private final AllAppsSearchBarController controller = new AllAppsSearchBarController();
    private final ExtendedEditText input = new ExtendedEditText();
    private final ActivityAllAppsContainerView<?> apps = new ActivityAllAppsContainerView<>();
    private final SearchRecyclerView list = apps.mSearchRecyclerView;
    private final View first = row(1, new AppInfo());
    private final View second = row(2, new AppInfo());
    private final View market = row(0, new Object());

    private CheckSearch() {
        // A test delivers each result explicitly, possibly after the next keystroke.
        var algorithm = new SearchAlgorithm<AdapterItem>() {
            public void doSearch(String query, SearchCallback<AdapterItem> callback) {}
            public void cancel(boolean interrupt) {}
        };
        var callback = new SearchCallback<AdapterItem>() {
            public void onSearchResult(String query, ArrayList<AdapterItem> items) {}
            public void clearSearchResult() { controller.invalidateResults(); }
        };
        controller.initialize(algorithm, input, () -> apps, callback);
        // Attachment order can differ from adapter order after a RecyclerView update.
        list.views = new View[]{market, second, first};
    }

    private static View row(int position, Object tag) {
        View view = new View();
        view.position = position;
        view.tag = tag;
        return view;
    }

    private static void check(boolean condition, String description) {
        if (!condition) throw new AssertionError(description);
        System.out.println(++checks + " OK " + description);
    }

    private boolean ime(int action) {
        return input.editor.onEditorAction(input, action, null);
    }

    private boolean key(KeyEvent event) {
        return input.keyListener.onKey(input, event.getKeyCode(), event);
    }

    private void testImeActions() {
        apps.provider.highlighted = market;
        input.setText("  ");
        check(controller.acceptSearchResults("") && !ime(IME_ACTION_SEARCH)
                && market.clicks == 0 && first.clicks == 0, "Zero state and whitespace");
        input.setText("  ma ");
        check(!controller.acceptSearchResults("m"), "Late callback dropped");
        check(controller.acceptSearchResults("ma"), "Current trimmed callback accepted");
        check(ime(IME_ACTION_SEARCH) && first.clicks == 1 && second.clicks == 0
                && market.clicks == 0, "Search prefers first app by position over a store action");
        apps.provider.highlighted = second;
        check(ime(IME_ACTION_GO) && second.clicks == 1, "Go respects a highlighted visible app");
        apps.provider.highlighted = null;
        check(ime(IME_ACTION_DONE) && first.clicks == 2, "Done works after highlight cleared");
        check(!ime(IME_ACTION_NEXT) && first.clicks == 2, "Unrelated IME action passes through");
    }

    private void testPhysicalKeys() {
        input.setText("ma");
        controller.acceptSearchResults("ma");
        check(!key(new KeyEvent(KEYCODE_A, ACTION_DOWN, 0)) && first.clicks == 0,
                "Ordinary character passes through");
        key(new KeyEvent(KEYCODE_ENTER, ACTION_DOWN, 0));
        key(new KeyEvent(KEYCODE_ENTER, ACTION_DOWN, 1));
        key(new KeyEvent(KEYCODE_ENTER, ACTION_UP, 0));
        check(first.clicks == 1, "Enter down, repeat and release launch once");
        key(new KeyEvent(KEYCODE_NUMPAD_ENTER, ACTION_DOWN, 0));
        check(first.clicks == 2, "Numeric keypad Enter");
        var modified = new KeyEvent(KEYCODE_ENTER, ACTION_DOWN, 0);
        modified.modified = true;
        check(!key(modified) && first.clicks == 2, "Modified Enter passes through");
        var canceled = new KeyEvent(KEYCODE_ENTER, ACTION_DOWN, 0);
        canceled.canceled = true;
        key(canceled);
        check(first.clicks == 2, "Canceled Enter ignored");
    }

    private void testVisibleRows() {
        input.setText("ma");
        controller.acceptSearchResults("ma");
        apps.provider.highlighted = first;
        first.visible = false;
        ime(IME_ACTION_SEARCH);
        check(first.clicks == 0 && second.clicks == 1, "Off-screen highlight ignored");
        first.visible = true;
        first.position = -1;
        ime(IME_ACTION_SEARCH);
        check(first.clicks == 0 && second.clicks == 2, "Removed row ignored");
        first.position = 1;
        var placeholder = new AppInfo();
        placeholder.intent = null;
        var empty = row(0, placeholder);
        list.views = new View[]{market, empty};
        ime(IME_ACTION_SEARCH);
        check(market.clicks == 0 && empty.clicks == 0 && first.clicks == 0,
                "Detached highlight, store action and empty placeholder ignored");
    }

    private void testDelayedResults() {
        list.views = new View[]{first};
        input.setText("calc");
        ime(IME_ACTION_SEARCH);
        input.frame(16);
        check(first.clicks == 0 && input.next != null, "Rapid submit waits for results");
        controller.acceptSearchResults("calc");
        list.pending = true;
        input.frame(16);
        check(first.clicks == 0 && input.next != null, "Wait for RecyclerView updates");
        list.pending = false;
        list.views = new View[]{second};
        input.frame(16);
        check(first.clicks == 0 && second.clicks == 1 && input.next == null,
                "Newly rendered result opens once");
        input.setText("camera");
        ime(IME_ACTION_GO);
        input.setText("calls");
        controller.acceptSearchResults("calls");
        input.frame(16);
        check(second.clicks == 1 && input.next == null, "Editing cancels previous Enter");
        input.setText("settings");
        ime(IME_ACTION_SEARCH);
        controller.acceptSearchResults("settings");
        input.frame(501);
        check(second.clicks == 1 && input.next == null, "Expired submit ignored");
        input.setText("mail");
        ime(IME_ACTION_SEARCH);
        controller.acceptSearchResults("mail");
        input.window = false;
        input.frame(16);
        check(second.clicks == 1 && input.next == null, "Window focus loss cancels launch");
        input.window = true;
        input.focused = false;
        ime(IME_ACTION_SEARCH);
        check(second.clicks == 1, "Unfocused input ignored");
        input.focused = true;
        second.alpha = 0f;
        ime(IME_ACTION_SEARCH);
        check(second.clicks == 1 && input.next != null, "Transparent first frame skipped");
        second.alpha = 1f;
        input.frame(16);
        check(second.clicks == 2 && input.next == null, "Visible app opens after fade-in");
        input.setText("maps");
        ime(IME_ACTION_SEARCH);
        controller.reset();
        input.frame(16);
        check(second.clicks == 2 && input.next == null && !controller.acceptSearchResults("maps"),
                "Closing search invalidates request and callback");
    }

    public static void main(String[] args) {
        new CheckSearch().testImeActions();
        new CheckSearch().testPhysicalKeys();
        new CheckSearch().testVisibleRows();
        new CheckSearch().testDelayedResults();
        System.out.println("Passed " + checks + " search checks.");
    }
}
