"""Workspace stack visibility and retry tests. Optional argument: APK or DEX directory."""
from pathlib import Path
import os
import re
import shutil
import subprocess
import sys
import tempfile
import zipfile


def test_pages(tmp):
    source = Path(__file__).resolve().parents[2] / "home/java/app/lawnchair/personal/StackPagerPage.java"
    (tmp / "View.java").write_text("""package android.view;
public class View {
    public static final int VISIBLE=0;
    public int visibility=0;
    public int getVisibility() { return visibility; }
}
""")
    (tmp / "ViewGroup.java").write_text("""package android.view;
public class ViewGroup extends View {
    public View[] children;
    public int getChildCount() { return children.length; }
    public View getChildAt(int i) { return children[i]; }
}
""")
    (tmp / "AppWidgetHostView.java").write_text("""package android.appwidget;
public class AppWidgetHostView extends android.view.ViewGroup {
    public boolean attached=true;
    public int window=0;
    public final AppWidgetManager manager=new AppWidgetManager();
    public boolean isAttachedToWindow() { return attached; }
    public int getWindowVisibility() { return window; }
    public int getAppWidgetId() { return 123; }
    public AppWidgetManager getContext() { return manager; }
}
""")
    (tmp / "AppWidgetManager.java").write_text("""package android.appwidget;
public class AppWidgetManager {
    public static AppWidgetManager getInstance(AppWidgetManager context) { return context; }
    public java.util.List<Integer> checked=new java.util.ArrayList<>();
    public int available;
    public Object getAppWidgetInfo(int id) {
        checked.add(id);
        if (id==44) throw new SecurityException();
        return id==available ? this : null;
    }
}
""")
    (tmp / "Probe.java").write_text("""import android.appwidget.*;
import android.view.View;
import java.util.*;
import static app.lawnchair.personal.StackPagerPage.*;

class Probe {
    public static void main(String[] args) {
        AppWidgetHostView host=new AppWidgetHostView(), extra=new AppWidgetHostView();
        View base=new View();
        host.children=new View[]{base,extra};
        extra.visibility=4;
        assert visibleRoot(host)==base;
        base.visibility=4;
        extra.visibility=0;
        assert visibleRoot(host)==extra;
        // The platform can replace the base root after the extra was attached.
        host.children=new View[]{extra,base};
        assert visibleRoot(host)==extra;
        extra.visibility=4;
        assert visibleRoot(host)==null;
        base.visibility=0;
        assert visibleRoot(host)==base;

        List<Integer> ids=Arrays.asList(55,44,66);
        Map<Integer,View> pages=new LinkedHashMap<>();
        pages.put(55,extra);
        List<Integer> pending=missing(ids,pages);
        assert pending.equals(Arrays.asList(44,66));
        assert ids.equals(Arrays.asList(55,44,66)) && pages.size()==1;
        host.attached=false;
        assert !ready(host,123,pending);
        host.attached=true;
        host.window=4;
        assert !ready(host,123,pending);
        host.window=0;
        assert !ready(host,321,pending);
        assert host.manager.checked.isEmpty();
        assert !ready(host,123,pending);
        assert host.manager.checked.equals(pending);
        host.manager.available=66;
        assert ready(host,123,pending);
        host.manager.checked.clear();
        pages.put(44,new View());
        pages.put(66,new View());
        assert missing(ids,pages)==null;
        assert !ready(host,123,missing(ids,pages));
        assert host.manager.checked.isEmpty();
        assert missing(Collections.emptyList(),Collections.emptyMap())==null;
        System.out.println("Stack page isolation, binding guards and provider recovery OK");
    }
}
""")
    subprocess.run(["javac", "-d", tmp, source, *tmp.glob("*.java")], check=True)
    subprocess.run(["java", "-ea", "-cp", tmp, "Probe"], check=True)


def test_dex(tmp, path):
    dexdump = shutil.which("dexdump") or Path(os.environ["ANDROID_HOME"]) / "build-tools/37.0.0/dexdump"

    def dump(index):
        name = f"classes{index}.dex"
        if path.is_dir():
            dex = path / name
        else:
            with zipfile.ZipFile(path) as apk:
                dex = apk.extract(name, tmp)
        return subprocess.check_output([dexdump, "-d", dex], encoding="utf-8", errors="replace")

    def check(dex, method, *steps):
        i = dex.index(method + ":(")
        body = dex[i:dex.index("      catches ", i)]
        for step in steps:
            assert step in body, (method, step)
            body = body.split(step, 1)[1]

    widgets, stacks, helpers = dump(10), dump(12), dump(25)
    host = "com.android.launcher3.widget.LauncherAppWidgetHostView."
    pager = "app.lawnchair.stack.WidgetStackPager."
    check(widgets, host + "attachStackIfNeeded", ".mStackPager:", ".resumePages:", ".canStack:", ".attach:")
    check(widgets, host + "stackRoot", ".hasStack:", ".visibleRoot:")
    check(widgets, "com.android.launcher3.widget.RoundedCornerEnforcement.findBackground",
          ".stackRoot:", ".findViewsWithId:", ".findUndefinedBackground:", ".getChildAt:")
    check(stacks, pager + "reload", ".reset:", ".members$lawnchair:", ".acquire:", ".getAppWidgetInfo:",
          ".createView:", ".addView:", ".selected$lawnchair:", ".show:", ".missing:", ".missingPages:")
    check(stacks, pager + "onSharedPreferenceChanged", ".selection$lawnchair:", ".show:", ".requestLayout:", ".reload:")
    check(stacks, pager + "resumePages", ".missingPages:", ".ready:", ".reload:")
    check(stacks, pager + "reset", ".missingPages:", ".removeView:", ".detach:")
    links = set(re.findall(r"invoke-static .*?Lapp/lawnchair/personal/StackPagerPage;\.([^ ]+)", widgets + stacks))
    assert len(links) == 3
    for link in links:
        assert "app.lawnchair.personal.StackPagerPage." + link in helpers, link
    print("Desktop stack hooks, saved selection and helper links verified in DEX 10, 12 and 25")


if __name__ == "__main__":
    with tempfile.TemporaryDirectory() as folder:
        test_pages(Path(folder))
        if len(sys.argv) > 1:
            test_dex(Path(folder), Path(sys.argv[1]))
