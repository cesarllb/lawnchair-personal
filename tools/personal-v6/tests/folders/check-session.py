"""Run the real folder editor draft and flag logic on the JVM, without Android."""
from pathlib import Path
from subprocess import run
from tempfile import TemporaryDirectory

source = Path(__file__).resolve().parents[2] / 'folders/java/app/lawnchair/personal'

with TemporaryDirectory() as out:
    def stub(name, body):
        file = Path(out, *name.split('.')).with_suffix('.java')
        file.parent.mkdir(parents=True, exist_ok=True)
        file.write_text('package ' + name.rsplit('.', 1)[0] + ';\n' + body, encoding='utf-8')

    base = 'com.android.launcher3.'
    studio = 'app.lawnchair.studio.'
    visual = 'app.lawnchair.ui.preferences.visual.'
    stub('android.content.Context', 'public class Context {}')
    stub('android.view.View', '''
public class View {
    public Object tag;
    public boolean attached = true;
    public Object getTag() { return tag; }
    public boolean isAttachedToWindow() { return attached; }
}''')
    stub(base + 'model.ModelWriter', '''
public class ModelWriter { public int names, flags; }''')
    stub(base + 'model.data.WorkspaceItemInfo', 'public class WorkspaceItemInfo {}')
    stub(base + 'model.data.FolderInfo', '''
import com.android.launcher3.model.ModelWriter;
import java.util.ArrayList;
public class FolderInfo {
    public int id = 32, spanX = 1, spanY = 1, container = -100, options = 0x193;
    public CharSequence title = "Mapas";
    private final ArrayList<Object> items = new ArrayList<>();
    public ArrayList<Object> getContents() { return items; }
    public boolean hasOption(int flag) { return (options & flag) != 0; }
    public void setOption(int flag, boolean on, ModelWriter writer) {
        writer.flags++;
        options = on ? options | flag : options & ~flag;
    }
    public void setTitle(CharSequence name, ModelWriter writer) {
        writer.names++;
        title = name;
    }
}''')
    stub(base + 'folder.Folder', '''
public class Folder {
    public int refreshes;
    public void reapplyItemInfo() { refreshes++; }
}''')
    stub(base + 'folder.FolderIcon', '''
import com.android.launcher3.model.data.FolderInfo;
public class FolderIcon extends android.view.View {
    public FolderInfo mInfo = new FolderInfo();
    public Folder folder = new Folder();
    public int updates;
    public CharSequence label;
    public FolderIcon() { tag = mInfo; }
    public Folder getFolder() { return folder; }
    public void onTitleChanged(CharSequence name) { label = name; }
    public void onItemsChanged(boolean animate) { updates++; }
}''')
    stub(base + 'Launcher', '''
import com.android.launcher3.model.ModelWriter;
import app.lawnchair.studio.Decor;
import app.lawnchair.ui.preferences.visual.Finish;
public class Launcher {
    public boolean finishing, destroyed, locked, loading, full, all;
    public int resizes, effects, ornaments;
    public Decor decor;
    public Finish finish = new Finish(1, 36, 15);
    public final ModelWriter writer = new ModelWriter();
    public ModelWriter getModelWriter() { return writer; }
    public boolean isFinishing() { return finishing; }
    public boolean isDestroyed() { return destroyed; }
    public boolean isWorkspaceLocked() { return loading; }
}''')
    stub('app.lawnchair.gestures.folder.FolderResize', '''
import com.android.launcher3.Launcher;
import com.android.launcher3.folder.FolderIcon;
public class FolderResize {
    public static final FolderResize INSTANCE = new FolderResize();
    public boolean canEdit(Launcher l, FolderIcon i) {
        return i.attached && i.mInfo.container == -100 && !l.locked && !l.isWorkspaceLocked();
    }
    public boolean fits(Launcher l, FolderIcon i, int w, int h) {
        return canEdit(l,i) && !l.full && w >= 1 && w <= 3 && h >= 1 && h <= 3;
    }
    public boolean resizeTo(Launcher l, FolderIcon i, int w, int h) {
        if (!fits(l,i,w,h)) return false;
        i.mInfo.spanX = w;
        i.mInfo.spanY = h;
        l.resizes++;
        return true;
    }
}''')
    stub('app.lawnchair.hotseat.DockEditor', '''
import com.android.launcher3.Launcher;
public class DockEditor {
    public static final DockEditor INSTANCE = new DockEditor();
    public boolean canEdit$lawnchair(Launcher l) {
        return !l.isFinishing() && !l.isDestroyed() && !l.locked;
    }
}''')
    stub(visual + 'Finish', '''
public class Finish {
    private final int mode, opacity, radius;
    public Finish(int m,int o,int r) { mode=m; opacity=o; radius=r; }
    public int getMode() { return mode; }
    public int getOpacity() { return opacity; }
    public int getRadius() { return radius; }
}''')
    stub(visual + 'SurfaceEffects', '''
import com.android.launcher3.Launcher;
public class SurfaceEffects {
    public static final SurfaceEffects INSTANCE = new SurfaceEffects();
    public static Finish style(Launcher l, String area) {
        assert "folders".equals(area);
        return l.finish;
    }
    public void save(Launcher l, java.util.Map<String,Finish> map) {
        assert map.size() == 1 && map.containsKey("folders");
        l.finish = map.get("folders");
        l.effects++;
    }
}''')
    stub(studio + 'Kind', 'public enum Kind { FOLDER }')
    stub(studio + 'Ornament', 'public enum Ornament { NONE, HALO, STARS }')
    stub(studio + 'Decor', '''
public class Decor {
    private final Ornament type;
    private final int color, intensity, spacing;
    private final boolean animate;
    public Decor(Ornament t,int c,int i,int s,boolean a) {
        type=t; color=c; intensity=i; spacing=s; animate=a;
    }
    public Ornament getType() { return type; }
    public int getColor() { return color; }
    public int getIntensity() { return intensity; }
    public int getSpacing() { return spacing; }
    public boolean getAnimate() { return animate; }
    public boolean equals(Object other) {
        if (!(other instanceof Decor)) return false;
        Decor d = (Decor)other;
        return type == d.type && color == d.color && intensity == d.intensity
                && spacing == d.spacing && animate == d.animate;
    }
}''')
    stub(studio + 'StudioStore', '''
import com.android.launcher3.Launcher;
public class StudioStore {
    public static final StudioStore INSTANCE = new StudioStore();
    public Decor decor(Launcher l, int id, Kind kind) {
        assert kind == Kind.FOLDER;
        return id < 0 ? null : l.decor;
    }
    public void setDecor(Launcher l, int id, Kind kind, Decor value, boolean all) {
        assert id == 32 && kind == Kind.FOLDER;
        l.ornaments++;
        l.decor = value;
        l.all = all;
    }
}''')
    stub('app.lawnchair.personal.CheckSession', '''
import app.lawnchair.studio.*;
import com.android.launcher3.Launcher;
import com.android.launcher3.folder.FolderIcon;
import com.android.launcher3.model.data.*;
import static app.lawnchair.personal.FolderSession.*;
import static app.lawnchair.personal.FolderSession.Result.*;

public class CheckSession {
    final Launcher l = new Launcher();
    final FolderIcon icon = new FolderIcon();
    final FolderInfo info = icon.mInfo;

    FolderSession open() { return new FolderSession(l,icon); }

    void pristine() {
        assert l.writer.flags == 0 && l.writer.names == 0 && l.resizes == 0;
        assert info.options == 0x193 && info.spanX == 1 && info.spanY == 1;
        assert "Mapas".equals(info.title) && icon.label == null && icon.updates == 0;
        assert l.ornaments == 0 && l.effects == 0;
    }

    void dimensions(int w, int h) {
        FolderSession s = open();
        assert s.editable() && s.available(SIZE) && s.available(STYLE) && s.available(BACKGROUND);
        assert s.available(DECOR) && s.available(WIDGETS) && !s.available(-1);
        assert s.fits(w,h) && !s.fits(0,h) && !s.fits(w,4);
        assert !s.canCover();
        info.getContents().add(new WorkspaceItemInfo());
        assert s.canCover();
        s.width = w;
        s.height = h;
        s.pattern = FolderPattern.ONE_UI;
        boolean large = w == h && (w == 2 || w == 3);
        assert s.large() == large && s.canCover() == (w == 1 && h == 1);
        pristine();
        assert s.apply(s.initialName) == SAVED;
        assert info.spanX == w && info.spanY == h;
        assert l.resizes == (w == 1 && h == 1 ? 0 : 1);
        assert FolderLook.large(icon) == large;
        assert (info.options & ~0x60) == 0x193 && l.writer.names == 0 && "Mapas".equals(info.title);
        assert l.ornaments == 0 && l.effects == 0;
        s = open();
        s.pattern = FolderPattern.CLASSIC;
        assert s.apply(s.initialName) == SAVED;
        assert info.options == 0x193 && !FolderLook.large(icon);
    }

    void reject(int reason) {
        FolderSession s = open();
        s.width = 2;
        s.height = 3;
        s.pattern = FolderPattern.RADIAL;
        s.cover = false;
        s.mode = 2;
        s.ornament = Ornament.HALO;
        assert s.fits(2,3);
        switch (reason) {
            case 0: l.full = true; assert !s.fits(2,3); break;
            case 1: icon.mInfo = new FolderInfo(); break;
            case 2: icon.tag = new FolderInfo(); break;
            case 3: info.id++; break;
            case 4: icon.attached = false; break;
            case 5: l.locked = true; break;
            case 6: l.loading = true; break;
            case 7: l.finishing = true; break;
            case 8: l.destroyed = true; break;
            case 9: info.container = -101; break;
        }
        assert s.apply("Viajes") == (reason == 0 ? NO_SPACE : STALE) : reason;
        pristine();
        if (reason == 0) {
            l.full = false;
            assert s.apply("Viajes") == SAVED;
            assert l.resizes == 1 && info.spanX == 2 && info.spanY == 3;
            assert l.writer.names == 1 && "Viajes".equals(info.title) && "Viajes".equals(icon.label);
            assert icon.folder.refreshes == 1 && info.options == (0x183 | 0x40);
            assert l.ornaments == 1 && l.effects == 1;
        }
    }

    void preferences() {
        info.title = null;
        l.decor = new Decor(Ornament.HALO, 0xff663311, 64, 35, false);
        FolderSession s = open();
        assert s.initialName.isEmpty() && !s.surfaceChanged();
        assert s.apply("") == SAVED;
        assert l.writer.names == 0 && info.title == null && l.writer.flags == 0;
        assert l.effects == 0 && l.ornaments == 0;
        s = open();
        s.blur++;
        assert s.surfaceChanged() && s.apply("") == SAVED;
        assert l.effects == 1 && l.ornaments == 0;
        assert l.finish.getMode() == 1 && l.finish.getOpacity() == 36 && l.finish.getRadius() == 16;
        s = open();
        s.ornament = Ornament.STARS;
        assert s.apply("") == SAVED && l.ornaments == 1 && !l.all;
        assert l.decor.equals(new Decor(Ornament.STARS, 0xff663311, 64, 35, false));
        s = open();
        s.all = true; // Unchanged local value, explicitly different scope.
        assert s.apply("") == SAVED && l.ornaments == 2 && l.all;
        s = open();
        s.ornament = Ornament.NONE;
        assert s.apply("") == SAVED && l.ornaments == 3 && l.decor == null;
        assert open().apply("") == SAVED && l.ornaments == 3 && l.effects == 1;
    }

    void dock() {
        info.container = -101;
        FolderSession s = open();
        assert s.editable() && !s.available(SIZE) && !s.available(WIDGETS);
        assert s.available(STYLE) && s.available(BACKGROUND) && s.available(DECOR);
        assert !s.fits(1,1);
        l.locked = true;
        assert s.apply("Dock") == STALE;
        pristine();
        l.locked = false;
        l.loading = true;
        assert s.apply("Dock") == STALE;
        pristine();
        l.loading = false;
        s.cover = false;
        s.width = s.height = 2;
        s.pattern = FolderPattern.ONE_UI;
        assert !s.large() && s.apply("Dock") == SAVED;
        assert info.options == 0x183 && l.resizes == 0 && info.spanX == 1 && info.spanY == 1;
        assert "Dock".equals(info.title) && !FolderLook.large(icon);
        info.container = -100;
        assert s.apply("Otro") == STALE;
        info.id = -1;
        s = open();
        assert !s.available(DECOR) && !s.available(WIDGETS);
    }

    void patterns() {
        for (int i = 0; i < 2; ++i) info.getContents().add(new WorkspaceItemInfo());
        FolderSession s = open();
        assert s.format() == FolderPattern.CLASSIC;
        s.width = s.height = 2;
        assert !s.supports(FolderPattern.TRIANGLE) && !s.supports(FolderPattern.CIRCLE);
        assert s.supports(FolderPattern.HERO) && s.supports(FolderPattern.ONE_UI);
        info.getContents().add(new WorkspaceItemInfo());
        for (int kind : FolderPattern.CHOICES) {
            for (int w=1; w<=3; ++w) for (int h=1; h<=3; ++h) {
                s = open();
                s.pattern = kind;
                s.width = w;
                s.height = h;
                boolean fits = kind == 0 || (kind == FolderPattern.ONE_UI && w == h && (w == 2 || w == 3))
                        || (kind == FolderPattern.HERO && w >= 2 && h >= 2)
                        || (kind == FolderPattern.CAPSULE && Math.min(w,h)==1 && w!=h)
                        || ((kind == FolderPattern.ARC || kind == FolderPattern.STACK) && w>=2 && (w==h || h==1))
                        || ((kind == FolderPattern.RADIAL || kind == FolderPattern.HONEYCOMB ||
                              kind == FolderPattern.HEART || kind == FolderPattern.DIAMOND ||
                              kind == FolderPattern.FEATURE) && w == h && w >= 2)
                        || ((kind == FolderPattern.TRIANGLE || kind == FolderPattern.CIRCLE) && w==h && w>1);
                assert s.supports(kind) == fits;
                assert s.apply(s.initialName) == SAVED;
                assert open().pattern == kind;
                assert FolderLook.format(info) == (fits ? kind : 0);
                assert (info.options & 0x193) == 0x193;
            }
        }
        s = open();
        s.pattern = FolderPattern.TRIANGLE;
        assert s.apply(s.initialName) == SAVED;
        assert FolderLook.format(info) == FolderPattern.TRIANGLE;
        info.getContents().remove(0);
        assert FolderLook.format(info) == 0 && open().pattern == FolderPattern.TRIANGLE;
        info.getContents().add(new Object());
        assert FolderLook.format(info) == 0;
        info.getContents().set(2, new WorkspaceItemInfo());
        assert FolderLook.format(info) == FolderPattern.TRIANGLE;
        info.spanX = 1;
        assert FolderLook.format(info) == 0;
        info.spanX = 3;
        assert FolderLook.format(info) == FolderPattern.TRIANGLE;
        info.container = -101;
        assert FolderLook.format(info) == 0;
    }

    void migrate() {
        info.options |= 0x40;
        info.getContents().add(new WorkspaceItemInfo());
        info.getContents().add(new FolderInfo());
        assert open().pattern == FolderPattern.RADIAL && FolderLook.format(info) == FolderPattern.CLASSIC;
        info.spanX = info.spanY = 2;
        assert FolderLook.format(info) == FolderPattern.RADIAL;
        info.options |= FolderPattern.HEART;
        assert FolderLook.format(info) == FolderPattern.HEART;
        assert open().apply("Mapas") == SAVED && !info.hasOption(0x40);
        FolderSession s = open();
        s.pattern = FolderPattern.RADIAL;
        assert s.apply("Mapas") == SAVED && info.options == (0x193 | 0x40);
        assert FolderLook.format(info) == FolderPattern.RADIAL;
    }

    void presentation() {
        info.options |= 1 << 29;
        int base = info.options;
        assert open().popup == 0 && !open().continuous && !open().contextual;
        for (int shape : FolderPattern.CHOICES) for (int motion=0; motion<3; motion++) {
            FolderSession s = open();
            assert s.available(POPUP);
            s.popup = shape;
            s.entrance = motion;
            s.contextual = motion == 2;
            s.continuous = motion == 1;
            assert s.apply("Mapas") == SAVED;
            FolderSession saved = open();
            assert saved.popup == shape && saved.entrance == motion;
            assert saved.contextual == s.contextual && saved.continuous == s.continuous;
            assert (info.options & ~FolderPresentation.MASK) == base && l.resizes == 0;
            int writes = l.writer.flags;
            assert saved.apply("Mapas") == SAVED && writes == l.writer.flags;
        }
        FolderSession stale = open();
        stale.popup = FolderPattern.ARC;
        icon.attached = false;
        assert stale.apply("Mapas") == STALE && open().popup == FolderPattern.CLASSIC;
    }

    public static void main(String[] args) {
        new CheckSession().presentation();
        new CheckSession().migrate();
        new CheckSession().patterns();
        for (int w=1; w<=3; w++) for (int h=1; h<=3; h++) new CheckSession().dimensions(w,h);
        for (int reason=0; reason<10; reason++) new CheckSession().reject(reason);
        new CheckSession().preferences();
        new CheckSession().dock();
        System.out.println("Folder session: 9 sizes, flags, stale/blocked saves, retry, stores and dock OK");
    }
}''')
    run(['javac', '--release', '8', '-Xlint:-options', '-encoding', 'UTF-8', '-d', out,
         *Path(out).rglob('*.java'), source / 'FolderLook.java', source / 'FolderPattern.java', source / 'FolderPresentation.java', source / 'FolderSession.java'], check=True)
    run(['java', '-ea', '-cp', out, 'app.lawnchair.personal.CheckSession'], check=True)
