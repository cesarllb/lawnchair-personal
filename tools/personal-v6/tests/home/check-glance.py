"""First-row layout, collision recovery and the Personal APK's Smartspace hooks."""
from pathlib import Path
import os
import shutil
import subprocess
import sys
import tempfile
import zipfile


root = Path(__file__).resolve().parents[4]
source = root / "lawnchair/src/app/lawnchair/personal/GlanceLayout.java"


def grid(test):
    # isRegionVacant may return true even for occupied cells when overlap is enabled.
    files = {
        "android.content.Context": """
    public static final int MODE_PRIVATE = 0;
    final SharedPreferences prefs = new SharedPreferences();
    public SharedPreferences getSharedPreferences(String file, int mode) {
        assert file.equals("home_effects_v5"); return prefs;
    }""",
        "android.content.SharedPreferences": """
    final java.util.Map<String,Boolean> saved = new java.util.HashMap<>();
    public boolean getBoolean(String k, boolean d) { return saved.getOrDefault(k, d); }
    public SharedPreferences edit() { return this; }
    public SharedPreferences putBoolean(String k, boolean v) { saved.put(k,v); return this; }
    public void apply() {}""",
        "android.view.View": """
    public android.content.Context context = new android.content.Context();
    public final com.android.launcher3.celllayout.CellLayoutLayoutParams lp =
        new com.android.launcher3.celllayout.CellLayoutLayoutParams();
    public int end, requests;
    public int getPaddingStart() { return 0; }
    public int getPaddingTop() { return 0; }
    public int getPaddingBottom() { return 0; }
    public int getPaddingEnd() { return end; }
    public int getWidth() { return 405; }
    public void setPaddingRelative(int a,int b,int c,int d) { end=c; }
    public interface Change {void run(View v,int a,int b,int c,int d,int e,int f,int g,int h);}
    public void addOnLayoutChangeListener(Change change) {}
    public android.content.Context getContext() { return context; }
    public Object getLayoutParams() { return lp; }
    public void requestLayout() { requests++; }""",
        "com.android.launcher3.celllayout.CellLayoutLayoutParams": "public int cellHSpan;",
        "com.android.launcher3.CellLayout": """
    public android.view.View[] cells;
    public CellLayout(int n) { cells = new android.view.View[n]; }
    public int getCountX() { return cells.length; }
    public android.view.View getChildAt(int x,int y) { assert y==0; return cells[x]; }
    public boolean isRegionVacant(int x, int y, int w, int h) { return true; }
    public void markCellsAsUnoccupiedForView(android.view.View v) {
        for (int i=0; i<v.lp.cellHSpan; i++) { assert cells[i]==v; cells[i]=null; }
    }
    public void markCellsAsOccupiedForView(android.view.View v) {
        for (int i=0; i<v.lp.cellHSpan; i++) { assert cells[i]==null; cells[i]=v; }
    }
    public void removeView(android.view.View v) { markCellsAsUnoccupiedForView(v); }""",
        "com.android.launcher3.MultipageCellLayout extends CellLayout": """
    public MultipageCellLayout(int columns) { super(columns * 2); }""",
        "app.lawnchair.personal.CheckGlance": """
    public static void main(String[] args) {
        for (int n=1;n<=20;n++) {
            android.view.View pin=new android.view.View(), app=new android.view.View();
            android.content.Context context=pin.getContext();
            com.android.launcher3.CellLayout page=new com.android.launcher3.CellLayout(n);
            pin.lp.cellHSpan=GlanceLayout.bind(pin,page);
            assert pin.lp.cellHSpan==n && GlanceLayout.transparent(pin);
            GlanceLayout.preferences(context).edit().putBoolean("glance_transparent",false).apply();
            assert !GlanceLayout.transparent(pin);
            page.markCellsAsOccupiedForView(pin);
            android.view.View sample=new android.view.View();
            sample.context=context;
            GlanceLayout.preview(sample);
            assert sample.end==0;
            int small=(n+1)/2;
            for(int rep=0;rep<10;rep++) {
                assert GlanceLayout.setHalf(context,true);
                assert sample.end==202 && GlanceLayout.span(context,n)==small;
                assert pin.lp.cellHSpan==small;
                for(int x=0;x<n;x++) assert page.cells[x]==(x<small ? pin : null);
                for(int x=small;x<n;x++) {
                    page.cells[x]=app;
                    assert !GlanceLayout.setHalf(context,false);
                    assert page.cells[x]==app && GlanceLayout.half(context);
                    page.cells[x]=null;
                }
                assert GlanceLayout.setHalf(context,false) && sample.end==0;
                for(android.view.View child:page.cells) assert child==pin;
            }
            assert GlanceLayout.beforeBind(pin,page,0,1)==pin;
            if(n>1) {
                assert GlanceLayout.beforeBind(pin,page,n-1,0)==pin;
                assert pin.lp.cellHSpan==small && page.cells[n-1]==null;
                assert GlanceLayout.half(context);
            }
            assert GlanceLayout.beforeBind(pin,page,0,0)==null;
            assert GlanceLayout.previewSpan(sample,page)==small;
            page.cells[0]=app;
            assert GlanceLayout.previewSpan(sample,page)==0 && page.cells[0]==app;
            com.android.launcher3.MultipageCellLayout two=new com.android.launcher3.MultipageCellLayout(n);
            two.cells[n]=app;
            pin.lp.cellHSpan=GlanceLayout.bind(pin,two);
            two.markCellsAsOccupiedForView(pin);
            assert GlanceLayout.setHalf(context,false);
            assert pin.lp.cellHSpan==n && two.cells[n]==app;
            assert GlanceLayout.setHalf(context,true);
            assert pin.lp.cellHSpan==small && two.cells[n]==app;
        }
        System.out.println("At a Glance: 1-20 columns, switches, preview, overlap, persistence and restore OK");
    }""",
    }
    for name, body in files.items():
        pkg, cls = name.rsplit(".", 1)
        (test / (cls.split()[0] + ".java")).write_text(f"package {pkg}; public class {cls} {{ {body} }}")
    subprocess.run(["javac", "--release", "8", "-Xlint:-options", "-d", test, source, *test.glob("*.java")], check=True)
    subprocess.run(["java", "-ea", "-cp", test, "app.lawnchair.personal.CheckGlance"], check=True)


def packaged(apk, tmp):
    dexdump = shutil.which("dexdump") or Path(os.environ["ANDROID_HOME"]) / "build-tools/37.0.0/dexdump"

    def dump(index):
        path = apk.extract(f"classes{index}.dex", tmp)
        return subprocess.check_output([dexdump, "-d", path], encoding="utf8", errors="replace")

    def method(name, *items):
        start = code.index(name + ":(")
        body = code[start:code.index("      catches ", start)]
        offset = 0
        for item in items:
            i = body.find(item, offset)
            assert i != -1, (name, item)
            offset = i + len(item)
        return body

    code = dump(6)
    method("LauncherPreviewRenderer.bindCompleteModel", "GlanceLayout;.previewSpan:", "if-eqz", ".addViewToCellLayout:")
    code = dump(7)
    method("Workspace.bindAndInitFirstWorkspaceScreen", "GlanceLayout;.bind:", ".canReorder:", ".addViewToCellLayout:")
    method("Launcher.bindInflatedItems", ".fitGlanceForItem:", ".isOccupied:")
    method("Workspace.fitGlanceForItem", "GlanceLayout;.beforeBind:", ".mFirstPagePinnedItem:")
    code = dump(11)
    method("StudioRuntime.capture$add", ".search_container_workspace:", ".providerName:",
           "SmartspaceAppWidgetProvider;.componentName:", "GlanceLayout;.transparent:",
           "return-void", ".getVisibility:", ".measure$lawnchair$default:")
    code = dump(14)
    method("SmartspacePreferencesKt.SmartspacePreferences$lambda$0$1", ".SmartspacePreview:",
           "GlanceOptions;.FACTORY:", ".AndroidView:", "PreferenceGroupKt;.PreferenceGroup-")
    code = dump(16)
    loader = method("LoaderCursor.checkItemPlacement", ".isRegionVacant:", ".markCells:")
    assert ".numSearchContainerColumns:" not in loader
    for owner in ["GridSizeMigrationDBController", "GridSizeMigrationLogic"]:
        method(owner + ".solveGridPlacement", ".reserveSmartspace:")
    method("GridSizeMigrationDBController.reserveSmartspace", "GlanceLayout;.span:", ".markCells:")
    code = dump(25)
    method("GlanceLayout.resize", ".vacant:", ".markCellsAsUnoccupiedForView:",
           ".cellHSpan:", ".markCellsAsOccupiedForView:", ".requestLayout:")
    assert "glance_transparent" in code and "glance_half" in code
    print("APK: Smartspace settings, pin, wallpaper, binding, grid migration and preview OK")


with tempfile.TemporaryDirectory() as tmp:
    grid(Path(tmp))
    for path in sys.argv[1:]:
        with zipfile.ZipFile(path) as apk:
            packaged(apk, tmp)
