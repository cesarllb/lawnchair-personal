package app.lawnchair.personal;

import androidx.compose.runtime.MutableState;
import app.lawnchair.studio.Design;
import java.util.ArrayDeque;

/** Activity-local edits to the Studio draft. No images, views or persisted side effects. */
public final class StudioHistory {
    public interface Owner {
        StudioHistory studioHistory();
    }

    private final ArrayDeque<Design> before = new ArrayDeque<>(), after = new ArrayDeque<>();
    private MutableState<Design> state;
    private Design current;
    private Design dragStart;

    public void attach(MutableState<Design> draft) {
        if (state == draft) return;
        state = draft;
        current = state.getValue();
        before.clear();
        after.clear();
        dragStart = null;
    }

    boolean canUndo() { return !before.isEmpty(); }
    boolean canRedo() { return !after.isEmpty(); }

    // Record the beginning of a drag, including hue changes. Its duration
    // and the number of display frames do not affect the number of steps.
    void beginDrag() {
        observe(state.getValue());
        dragStart = current;
    }

    void endDrag() {
        if (dragStart == null) return;
        observe(state.getValue());
        dragStart = null;
    }

    void observe(Design next) {
        if (state == null || next.equals(current)) return;
        if (dragStart == null || current.equals(dragStart)) {
            if (before.size() == 40) before.removeFirst();
            before.addLast(current);
        }
        current = next;
        after.clear();
        if (current.equals(dragStart)) before.removeLast();
    }

    void move(boolean redo) {
        if (state == null || dragStart != null) return;
        observe(state.getValue());
        ArrayDeque<Design> from = redo ? after : before;
        if (from.isEmpty()) return;
        (redo ? before : after).addLast(current);
        current = from.removeLast();
        state.setValue(current);
    }
}
