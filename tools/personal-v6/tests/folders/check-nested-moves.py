"""Drive the actual NestedFolders and NestedModel against a tiny launcher/Android model."""
from pathlib import Path
import subprocess
from tempfile import TemporaryDirectory

source = Path(__file__).resolve().parents[2] / 'folders/java/app/lawnchair/personal'


def stub(name, body):
    package, cls = name.rsplit('.', 1)
    path = root / (cls + '.java')
    path.write_text('package ' + package + ';\n' + imports + body)


imports = '''
import android.content.Context;
import android.view.View;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import com.android.launcher3.*;
import com.android.launcher3.folder.*;
import com.android.launcher3.model.*;
import com.android.launcher3.model.data.*;
import java.util.*;
'''


def framework():
    stub('android.content.Context', '''
public class Context {
    public Context getResources(){return this;}
    public Context getConfiguration(){return this;}
    public List<Locale> getLocales(){return List.of(Locale.ENGLISH);}
}''')
    stub('android.view.View', '''
public class View {
    public boolean attached=true;
    public Context context;
    public Object tag;
    public interface OnClickListener { void onClick(View v); }
    public interface OnLongClickListener { boolean onLongClick(View v); }
    OnClickListener click;
    OnLongClickListener hold;
    public void setOnClickListener(OnClickListener c){click=c;}
    public void setOnLongClickListener(OnLongClickListener l){hold=l;}
    public boolean performClick(){click.onClick(this);return true;}
    public boolean performLongClick(){return hold.onLongClick(this);}
    public void setAccessibilityDelegate(Object delegate){}
    public void setTag(Object value){tag=value;}
    public Object getTag(){return tag;}
    public Context getContext(){return context;}
    public boolean isAttachedToWindow(){return attached;}
}''')
    stub('android.widget.Toast', '''
public class Toast {
    public static final int LENGTH_SHORT=0;
    public static Toast makeText(Context c,CharSequence t,int duration){return new Toast();}
    public void show(){}
}''')
    stub('android.graphics.Bitmap', '''
public class Bitmap {
    public enum Config { ARGB_8888 }
    public static Bitmap createBitmap(int w,int h,Config c){return new Bitmap();}
}''')
    stub('android.graphics.Canvas', '''
public class Canvas {
    public Canvas(Bitmap b){}
    public void scale(float x,float y){}
    public void drawRoundRect(float a,float b,float c,float d,float e,float f,Paint p){}
}''')
    stub('android.graphics.Paint', '''
public class Paint {
    public static final int ANTI_ALIAS_FLAG=1;
    public Paint(int mode){}
    public void setColor(int color){}
}''')
    stub('android.graphics.drawable.Drawable', '''
public class Drawable {
    public void setBounds(int a,int b,int c,int d){}
    public void draw(Canvas canvas){}
}''')
    # Unused database methods referenced by the real NestedModel.
    stub('android.content.ContentValues', '''
public class ContentValues extends HashMap<String,Integer> {
    public Integer getAsInteger(String key){return get(key);}
}''')
    stub('android.net.Uri', 'public class Uri {public static String encode(String s){return s;}}')
    stub('android.util.SparseArray', '''
public abstract class SparseArray<T> {
    public abstract T get(int key);
    public abstract T valueAt(int index);
    public abstract int size();
}''')
    stub('android.database.Cursor', '''
public interface Cursor extends AutoCloseable {
    int getInt(int n); String getString(int n); boolean moveToNext(); void close();
}''')
    stub('android.database.DatabaseUtils', '''
public class DatabaseUtils {
    public static long longForQuery(Object db,String s,String[] args){throw new AssertionError();}
    public static void cursorRowToContentValues(Object c,Object values){throw new AssertionError();}
}''')
    stub('android.database.sqlite.SQLiteDatabase', '''
public abstract class SQLiteDatabase {
    public abstract android.database.Cursor query(Object... args);
    public abstract int update(Object... args);
    public abstract long insertOrThrow(Object... args);
}''')


def launcher():
    pkg = 'com.android.launcher3.'
    stub(pkg + 'model.DatabaseHelper', '''
public abstract class DatabaseHelper {
    public abstract android.database.sqlite.SQLiteDatabase getWritableDatabase();
    public abstract int generateNewItemId();
}''')
    stub(pkg + 'model.data.ItemInfo', '''
public class ItemInfo {
    public int id,container=-100,rank,screenId,cellX,cellY,spanX=1,spanY=1;
    public CharSequence title;
}''')
    stub(pkg + 'model.data.FolderInfo', '''
public class FolderInfo extends ItemInfo {
    private final ArrayList<ItemInfo> entries=new ArrayList<>();
    public FolderInfo(int id){this.id=id;}
    public ArrayList<ItemInfo> getContents(){return entries;}
}''')
    stub(pkg + 'model.data.WorkspaceItemInfo', '''
public class WorkspaceItemInfo extends ItemInfo {public Drawable newIcon(Context c){return new Drawable();}}''')
    stub(pkg + 'icons.FastBitmapDrawable', '''
public class FastBitmapDrawable extends Drawable {public FastBitmapDrawable(Bitmap b){}}''')
    stub(pkg + 'BubbleTextView', '''
public class BubbleTextView extends View {
    public int getIconSize(){return 48;}
    public void setText(String t){}
    public void setContentDescription(String t){}
    public void setNestedIcon(Drawable d){}
}''')
    stub(pkg + 'model.ModelWriter', '''
public class ModelWriter {
    public List<ItemInfo> moved=new ArrayList<>(), updated=new ArrayList<>();
    public void notifyItemModified(ItemInfo i){updated.add(i);}
    public void modifyItemInDatabase(ItemInfo i,int parent,int page,int x,int y,int w,int h){
        i.container=parent; i.screenId=page; i.cellX=x; i.cellY=y; i.spanX=w; i.spanY=h;
        moved.add(i); notifyItemModified(i);
    }
}''')
    stub(pkg + 'Launcher', '''
public class Launcher extends Context {
    public boolean locked,destroyed,finishing,desktopEditable=true,dockEditable=true;
    public int noSpace,closed;
    public List<ItemInfo> bound=new ArrayList<>();
    public Workspace workspace=new Workspace();
    public ModelWriter writer=new ModelWriter();
    public static Launcher getLauncher(Context c){return (Launcher)c;}
    public boolean isDestroyed(){return destroyed;}
    public boolean isFinishing(){return finishing;}
    public boolean isWorkspaceLocked(){return locked;}
    public Workspace getWorkspace(){return workspace;}
    public ModelWriter getModelWriter(){return writer;}
    public void inflateAndBindItemWithAnimation(ItemInfo i){assert i.container==-100; bound.add(i);}
}''')
    stub(pkg + 'AbstractFloatingView', '''
public class AbstractFloatingView {
    public static void closeAllOpenViews(Launcher l,boolean animate){l.closed++;}
}''')
    stub(pkg + 'ShortcutAndWidgetContainer', '''
public class ShortcutAndWidgetContainer extends ArrayList<View> {
    public int getChildCount(){return size();}
    public View getChildAt(int i){return get(i);}
}''')
    stub(pkg + 'CellLayout', '''
public class CellLayout {
    public ShortcutAndWidgetContainer cells=new ShortcutAndWidgetContainer();
    public boolean vacant;
    public ShortcutAndWidgetContainer getShortcutsAndWidgets(){return cells;}
    public boolean findCellForSpan(int[] out,int w,int h){
        assert w==1 && h==1;
        out[0]=2; out[1]=3; return vacant;
    }
}''')
    stub(pkg + 'Workspace', '''
public class Workspace {
    public int[] ids={17,-201,34,58};
    public int next=2, freedCells;
    public Map<Integer,CellLayout> pages=Map.of(17,new CellLayout(),34,new CellLayout());
    public int getNextPage(){return next;}
    public int getPageCount(){return ids.length;}
    public int getScreenIdForPageIndex(int i){return ids[i];}
    public CellLayout getScreenWithId(int id){assert id>=0; return pages.get(id);}
    public void removeWorkspaceItem(View v){
        ItemInfo info=(ItemInfo)v.getTag();
        assert pages.get(info.screenId).cells.remove(v);
        freedCells+=info.spanX*info.spanY; v.attached=false;
    }
}''')
    stub(pkg + 'folder.FolderIcon', '''
public class FolderIcon extends View {
    public final FolderInfo mInfo;
    public Folder folder=new Folder(this);
    public int refreshed;
    public FolderIcon(Launcher home,FolderInfo info){context=home; mInfo=info; setTag(info);}
    public Folder getFolder(){return folder;}
    public void onItemsChanged(boolean animate){refreshed++;}
}''')
    stub(pkg + 'folder.Folder', '''
public class Folder {
    public boolean destroyed,open;
    public int refreshed,removed;
    final FolderIcon owner;
    Folder(FolderIcon owner){this.owner=owner;}
    public FolderIcon getFolderIcon(){return owner;}
    public boolean isOpen(){return open;}
    public boolean isDestroyed(){return destroyed;}
    public void reapplyItemInfo(){refreshed++;}
    public void removeFolderContent(boolean animate,ItemInfo... items){
        assert !animate && owner.mInfo.getContents().removeAll(Arrays.asList(items));
        Launcher.getLauncher(owner.context).writer.notifyItemModified(owner.mInfo);
        owner.onItemsChanged(false); removed++;
    }
}''')
    stub('app.lawnchair.gestures.folder.FolderResize', '''
public class FolderResize {
    public static final FolderResize INSTANCE=new FolderResize();
    public boolean canEdit(Launcher l, FolderIcon f){return l.desktopEditable && f.mInfo.container==-100;}
    public void noSpace(Launcher l){l.noSpace++;}
}''')
    stub('app.lawnchair.hotseat.DockEditor', '''
public class DockEditor {
    public static final DockEditor INSTANCE=new DockEditor();
    public boolean canEdit$lawnchair(Launcher l){return l.dockEditable;}
}''')
    stub('app.lawnchair.personal.NestedPanel', '''
class NestedPanel {
    static Map<FolderIcon,Integer> targets=new HashMap<>();
    static List<FolderInfo> opened=new ArrayList<>();
    NestedPanel(Launcher l, FolderIcon icon){}
    void destination(FolderIcon f,int page){targets.put(f,page);}
    void choose(){}
    void open(FolderInfo f){opened.add(f);}
}''')


probe = '''
import static app.lawnchair.personal.NestedFolders.*;

public class Moves {
    final Launcher home=new Launcher();
    final Workspace workspace=home.workspace;
    final FolderInfo child=new FolderInfo(23), parent=new FolderInfo(37);
    final FolderIcon source=new FolderIcon(home,child), target=new FolderIcon(home,parent);
    final WorkspaceItemInfo shortcut=new WorkspaceItemInfo();
    final List<ItemInfo> original=List.of(new WorkspaceItemInfo(),new WorkspaceItemInfo());

    Moves(){
        child.spanX=3; child.spanY=2; child.screenId=17;
        child.getContents().add(shortcut);
        shortcut.container=child.id;
        parent.screenId=34;
        parent.getContents().addAll(original);
        workspace.pages.get(17).cells.add(source);
        workspace.pages.get(34).cells.add(target);
    }
    void unchanged(){
        assert child.spanX==3 && child.spanY==2 && child.screenId==17;
        assert child.id==23 && child.container==-100 && shortcut.container==23;
        assert parent.getContents().equals(original);
        assert workspace.freedCells==0 && home.writer.updated.isEmpty() && home.bound.isEmpty();
        assert workspace.pages.get(17).cells.contains(source);
    }
    void cancelled(){
        assert !containsFolder(child) && !containsFolder(shortcut) && !containsFolder(null);
        assert !hover(target,shortcut) && !hover(target,null) && !hover(target,new FolderInfo(37));
        assert !hover(source,child) && hover(target,child);
        new NestedFolders(home,source).onLongClick(source);
        assert NestedPanel.targets.equals(Map.of(target,3));
        unchanged(); // closing the chooser without picking a destination
        NestedPanel.targets.clear();
        home.desktopEditable=false;
        new NestedFolders(home,source).onLongClick(source);
        assert NestedPanel.targets.isEmpty();
        assert !drop(source,target,child);
        home.desktopEditable=true;
        assert !drop(new View(),target,child) && !drop(source,target,new FolderInfo(24));
        child.container=-101; assert !hover(target,child); child.container=-100;
        parent.container=-101; assert !hover(target,child); parent.container=-100;
        target.folder.open=true; assert !hover(target,child); target.folder.open=false;
        source.folder.open=true; assert !drop(source,target,child); source.folder.open=false;
        target.folder.destroyed=true; assert !drop(source,target,child); target.folder.destroyed=false;
        home.locked=true; assert !drop(source,target,child); home.locked=false;
        home.finishing=true; assert !drop(source,target,child); home.finishing=false;
        source.attached=false; assert !drop(source,target,child); source.attached=true;
        source.tag=null; assert !drop(source,target,child); source.tag=child;
        source.context=new Launcher(); assert !drop(source,target,child); source.context=home;
        child.getContents().add(new FolderInfo(parent.id));
        assert !drop(source,target,child); // a cycle even with a distinct Java instance
        unchanged();
    }
    void nest(){
        FolderInfo dragCopy=new FolderInfo(child.id);
        assert drop(source,target,dragCopy);
        assert child.container==37 && child.id==23 && shortcut.container==23;
        assert child.getContents().get(0)==shortcut && dragCopy.container==-100;
        assert child.spanX==1 && child.spanY==1 && child.rank==2 && child.screenId==0;
        assert parent.getContents().get(2)==child && containsFolder(parent);
        assert workspace.freedCells==6 && !source.attached;
        assert home.writer.moved.equals(List.of(child)) && home.writer.updated.contains(parent);
        assert target.refreshed>0 && target.folder.refreshed>0;
        assert !drop(source,target,dragCopy) && parent.getContents().size()==3;
        target.folder.open=true;
    }
    void split(boolean dock){
        nest();
        BubbleTextView cell=new BubbleTextView();
        cell.context=home;
        NestedPanel.opened.clear();
        bind(cell,target.folder,child);
        assert cell.tag==child && cell.performClick() && cell.performLongClick();
        assert NestedPanel.opened.equals(List.of(child,child));
        if(dock) parent.container=-101;
        assert !extract(home,target,parent,child) && home.noSpace==1;
        workspace.pages.get(17).vacant=true;
        workspace.pages.get(34).vacant=dock;
        home.desktopEditable=dock; home.dockEditable=!dock;
        assert !extract(home,target,parent,child);
        home.desktopEditable=!dock; home.dockEditable=dock;
        home.locked=true; assert !extract(home,target,parent,child); home.locked=false;
        target.attached=false; assert !extract(home,target,parent,child); target.attached=true;
        assert !extract(home,target,parent,new FolderInfo(23));
        assert child.container==37 && parent.getContents().get(2)==child;
        assert home.bound.isEmpty() && home.writer.moved.size()==1 && target.folder.removed==0;
        assert extract(home,target,parent,child);
        assert child.id==23 && child.container==-100 && child.rank==0;
        assert child.screenId==(dock?34:17) && child.cellX==2 && child.cellY==3;
        assert child.spanX==1 && child.spanY==1 && child.getContents().get(0)==shortcut;
        assert target.folder.removed==1 && parent.getContents().equals(original);
        assert home.bound.equals(List.of(child)) && home.writer.moved.equals(List.of(child,child));
        assert !containsFolder(parent) && !extract(home,target,parent,child);
        cell.performClick();
        assert NestedPanel.opened.size()==2; // stale cell
    }
    void deep(){
        nest();
        FolderInfo grandchild=new FolderInfo(70);
        grandchild.container=child.id;
        child.getContents().add(grandchild);
        workspace.pages.get(34).vacant=true;
        assert !extract(home,target,parent,grandchild);
        int redraws=target.refreshed;
        assert extract(home,target,child,grandchild);
        assert home.bound.equals(List.of(grandchild)) && grandchild.container==-100;
        assert !containsFolder(child) && containsFolder(parent) && child.container==37;
        assert target.folder.removed==0 && target.refreshed>redraws;
        assert home.writer.updated.get(home.writer.updated.size()-1)==child;
    }
    public static void main(String[] args){
        new Moves().cancelled();
        new Moves().split(false);
        new Moves().split(true);
        new Moves().deep();
        System.out.println("Nested folder moves OK: identity, guard rails, cancel, cycles, full home, dock and deep extraction");
    }
}
'''

with TemporaryDirectory(prefix='nested-moves-') as tmp:
    root = Path(tmp)
    framework()
    launcher()
    stub('app.lawnchair.personal.Moves', probe)
    subprocess.run(['javac', '-encoding', 'UTF-8', '-d', root, *root.glob('*.java'),
                    source / 'NestedFolders.java', source / 'NestedModel.java'], check=True)
    subprocess.run(['java', '-ea', '-cp', root, 'app.lawnchair.personal.Moves'], check=True)
