"""Keep v6's private manifest entry, shared host, stored IDs and desktop pager."""
from pathlib import Path
import sys

def editor_class(name):
    return (name.startswith("Lapp/lawnchair/stack/WidgetStackActivity$") or
            name.startswith("Lapp/lawnchair/stack/ComposableSingletons$WidgetStackActivityKt"))

def stack_picker(root):
    picker = root / "smali_classes7/com/android/launcher3/QuickstepWidgetPickerActivity.smali"
    code = picker.read_text()
    start = code.index('.method private synthetic lambda$refreshAndBindWidgets$5()V')
    end = code.index('.end method', start)
    method = code[start:end]
    anchor = 'invoke-direct {p0}, Lcom/android/launcher3/QuickstepWidgetPickerActivity;->openWidgetsSheet()V'
    assert method.count(anchor) == 1 and '.locals 6' in method
    assert method.index(anchor) < method.index('new-instance v2, Lcom/android/launcher3/model/WidgetPredictionsRequester;')
    # The stack needs the search sheet but no predictions. Their requester
    # implements AppPredictor.Callback, absent on Android 8 and 9. v2–v4
    # are free here and overwritten before use in the original continuation.
    guard = """

    invoke-virtual {p0}, Landroid/app/Activity;->getIntent()Landroid/content/Intent;
    move-result-object v2
    const-string v3, "stack_picker"
    const/4 v4, 0x0
    invoke-virtual {v2, v3, v4}, Landroid/content/Intent;->getBooleanExtra(Ljava/lang/String;Z)Z
    move-result v2
    if-eqz v2, :normal_predictions
    return-void

    :normal_predictions"""
    picker.write_text(code[:start] + method.replace(anchor, anchor + guard) + code[end:])

def install(root):
    stack_picker(root)
    directory = root / "smali_classes12/app/lawnchair/stack"
    activity = directory / "WidgetStackActivity.smali"
    original = activity.read_text()
    assert '.super Landroidx/activity/ComponentActivity;' in original
    assert '.method private final complete()V' in original
    assert 'Lapp/lawnchair/stack/WidgetStackActivity;' in (directory / "WidgetStacks.smali").read_text()
    # The old composables and their synthetic lambdas call the retired activity's
    # methods. Remove that entire private implementation from the build copy.
    for file in directory.glob("*.smali"):
        if editor_class('Lapp/lawnchair/stack/' + file.stem):
            file.unlink()
    activity.write_text(""".class public final Lapp/lawnchair/stack/WidgetStackActivity;
.super Lapp/lawnchair/personal/StackEditor;

.method public constructor <init>()V
    .locals 0
    invoke-direct {p0}, Lapp/lawnchair/personal/StackEditor;-><init>()V
    return-void
.end method
""")

def stubs(root):
    directory = root / "app/lawnchair/stack"
    directory.mkdir(parents=True, exist_ok=True)
    (directory / "WidgetStacks.java").write_text("""package app.lawnchair.stack;
import android.content.Context;
import java.util.List;
public final class WidgetStacks {
    public static final WidgetStacks INSTANCE = new WidgetStacks();
    public static final class StackHost extends android.appwidget.AppWidgetHost {
        public StackHost(Context c) { super(c,3404); }
        public native void release(int id);
    }
    public native StackHost host$lawnchair(Context c);
    public native List<Integer> members$lawnchair(Context c, int base);
    public native int selected$lawnchair(Context c, int base);
    public native void select$lawnchair(Context c, int base, int id);
    public native void save$lawnchair(Context c, int base, List<Integer> ids, int id);
}
""")

if __name__ == "__main__":
    if sys.argv[1] == '--stubs':
        stubs(Path(sys.argv[2]))
    else:
        install(Path(sys.argv[1]))
