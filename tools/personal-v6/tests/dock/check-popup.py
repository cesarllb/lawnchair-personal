"""Test live dock panel placement, drag lifecycle and optional APK wiring."""
from pathlib import Path
from subprocess import check_output, run
from tempfile import TemporaryDirectory
from zipfile import ZipFile
import sys


kit = Path(__file__).resolve().parents[2]
package = 'java/app/lawnchair/personal'
dock = kit / 'dock' / package
popup = (dock / 'DockPopup.java').read_text()
controls = (dock / 'QuickControlPanel.java').read_text()
board = (kit / 'folders' / package / 'WidgetBoard.java').read_text()


def body(source, beginning):
    start = source.index('    ' + beginning)
    return source[start:source.index('\n    }', start) + 6]


# Exercise the production gesture, settings and host-update paths with doubles
# for the Android-only types. Frame math runs directly from the source files.
fixture = r'''
package app.lawnchair.personal;
import java.util.*;
import java.util.function.BooleanSupplier;
class SharedPreferences {
    Map<String,String> values = new HashMap<>();
    int writes;
    String getString(String key, String fallback) { return values.getOrDefault(key, fallback); }
    Editor edit(){return new Editor();}
    class Editor {
        String k, v;
        void putString(String key, String value){k=key; v=value;}
        void remove(String key){k=key;}
        void apply(){writes++; if(v==null)values.remove(k);else values.put(k,v);}
    }
}
class View {
    int clicks;
    boolean visible=true;
    void performClick(){clicks++;}
    void setVisibility(int n){visible=n==0;}
    void requestFocus(){}
    void setDescendantFocusability(int n){}
    void setImportantForAccessibility(int n){}
    void dismiss(){}
}
class MotionEvent {
    static final int ACTION_DOWN=0,ACTION_MOVE=2,ACTION_UP=1,ACTION_CANCEL=3;
    int action,x,y,n;
    MotionEvent(int a,int x,int y,int n){action=a;this.x=x;this.y=y;this.n=n;}
    int getActionMasked(){return action;}
    int getPointerCount(){return n;}
    float getRawX(){return x;}
    float getRawY(){return y;}
}
class ViewConfiguration {
    static ViewConfiguration get(Object c){return new ViewConfiguration();}
    int getScaledTouchSlop(){return 8;}
}
interface OnTouchListener {boolean onTouch(View v, MotionEvent e);}
class Check {
    static final int GONE=8, focusMode=0, IMPORTANT_FOR_ACCESSIBILITY_AUTO=0;
    static SharedPreferences prefs=new SharedPreferences();
    View overlay=new View(), card=new View(), edit=new View(), controls, handle=new View();
    boolean resumeAfterLayout, locked;
    BooleanSupplier editable=() -> !locked;
    final DockPopupFrame placement;
    final WidgetFrame frame;
    Object getContext(){return this;}
    boolean editing(){return overlay.visible;}
    void requestLayout(){ layout(400,800); }
    void layout(int w,int h){
        placement.fit(w,h);
        if(frame.automatic()) placement.wrap(340);
    }
    Check(int slot,boolean widgets){
        placement=new DockPopupFrame(widgets,slot,1);
        frame=placement.frame;
        reload();
        requestLayout();
    }
''' + '\n'.join(body(popup, start) for start in [
    'private void reload()', 'private void save()', 'boolean cancelEdit()', 'private final class Drag ']) + r'''
    void drag(boolean size,int dx,int dy,int end,int fingers) {
        Drag drag=new Drag(size);
        assert drag.onTouch(handle,new MotionEvent(0,300,400,1));
        assert drag.onTouch(handle,new MotionEvent(2,300+dx,400+dy,1));
        assert drag.onTouch(handle,new MotionEvent(end,300+dx,400+dy,fingers));
    }
    void check() {
        assert frame.automatic() && frame.height==340;
        assert frame.top==(placement.widgets?460:230);
        assert frame.width==(placement.widgets?400:376);
        drag(true,2,4,1,1);
        assert handle.clicks==1 && frame.automatic();
        drag(true,-110,-88,3,1);
        assert frame.automatic() && frame.height==340;
        drag(true,-116,-68,1,2);
        assert frame.automatic();
        drag(true,-100,-110,1,1);
        assert frame.height==230 && frame.width==(placement.widgets?300:276);
        drag(false,62,-140,1,1);
        assert frame.left==(placement.widgets?62:74) && frame.top==(placement.widgets?320:90);
        int x=frame.left,y=frame.top;
        drag(false,-75,114,3,1);
        assert frame.left==x && frame.top==y;
        int writes=prefs.writes;
        String value=frame.encode();
        assert !prefs.values.containsKey(placement.key);
        save();
        assert !editing() && resumeAfterLayout && prefs.writes==writes+1;
        assert value.equals(prefs.values.get(placement.key));
        overlay.visible=true;
        drag(true,-800,-800,1,1);
        assert frame.height==200 && frame.width==240;
        drag(false,700,700,1,1);
        assert frame.left==160 && frame.top==600;
        assert cancelEdit() && !cancelEdit();
        assert value.equals(frame.encode()) && prefs.writes==writes+1;
        overlay.visible=true;
        drag(false,-42,-42,1,1);
        locked=true;
        save();
        assert value.equals(frame.encode()) && prefs.writes==writes+1;
        layout(160,140);
        assert frame.top==0 && frame.left==0 && frame.width==160 && frame.height==140;
        assert value.equals(frame.encode());
        layout(800,380);
        assert frame.left>=0 && frame.left+frame.width<=800;
        assert frame.top>=0 && frame.top+frame.height<=380;
        requestLayout();
        assert frame.left==x && frame.top==y;
    }
    public static void main(String[] args) {
        for (int i=0;i<8;i++) for(boolean widgets:new boolean[]{true,false}) {
            Check panel=new Check(i,widgets);
            panel.check();
            Check reopened=new Check(i,widgets);
            assert !reopened.frame.automatic() && reopened.frame.height==230;
            DockPopupFrame tablet=new DockPopupFrame(widgets,i,2);
            assert WidgetFrame.valid(reopened.frame.encode(), i+1);
            tablet.restore(reopened.frame.encode());
            tablet.fit(800,1600);
            assert tablet.frame.height==460;
            assert tablet.frame.left==2*reopened.frame.left && tablet.frame.top==2*reopened.frame.top;
            tablet.fit(1400,2100);
            assert tablet.naturalWidth()==(widgets?1120:832);
            tablet.restore("1:9:400:300:1234:0");
            assert tablet.frame.automatic();
        }
        assert prefs.values.size()==16;
        Check reset=new Check(3,true);
        reset.frame.restore(null);
        reset.save();
        assert new Check(3,true).frame.automatic();
        assert !new Check(3,false).frame.automatic();
        assert prefs.values.size()==15;
        new Hosts().check();
        new Controls().check();
        System.out.println("PASS dock popups: 16 placements, dp, clamping, pointer cancellation, lock, reset and host updates");
    }
}
class Controls {
    int columns=2, reflows=0;
    float density=2, fontScale=1;
    Controls context=this,theme=this;
    Controls getResources(){return this;}
    Controls getConfiguration(){return this;}
    List<Integer> pills=new ArrayList<>();
    void rows(){reflows++;}
''' + body(controls, 'void width(') + r'''
    void check(){
        width(480); // saved width can arrive before asynchronous control discovery
        assert columns==1 && reflows==0;
        pills.add(1);
        width(651);
        assert columns==1 && reflows==0;
        width(652);
        assert columns==2 && reflows==1;
        width(700);
        assert reflows==1;
        fontScale=1.5f;
        width(700);
        assert columns==1 && reflows==2;
        width(1000);
        assert columns==2 && reflows==3;
    }
}
class AppWidgetHostView {
    int w=240,h=160;
    boolean attached=true;
    int getWidth(){return w;}
    int getHeight(){return h;}
    boolean isAttachedToWindow(){return attached;}
}
class QuickWidgets {
    static int updates;
    static void updateSize(AppWidgetHostView view,Object theme){updates++;}
}
class Hosts {
    int[] sentWidths=new int[1],sentHeights=new int[1];
    AppWidgetHostView[] hosts={new AppWidgetHostView()};
    Object theme;
    boolean popupDraft;
''' + body(board, 'void pauseSizes(') + body(board, 'private void reportSize(') + r'''
    void check(){
        reportSize(0);
        pauseSizes(true);
        for(int i=0;i<100;i++){hosts[0].w=300+i;reportSize(0);}
        assert QuickWidgets.updates==1;
        hosts[0].w=240; // cancel, original size restored
        pauseSizes(false);
        assert QuickWidgets.updates==1;
        pauseSizes(true);
        hosts[0].w=380;
        reportSize(0);
        pauseSizes(false);
        reportSize(0);
        assert QuickWidgets.updates==2;
        hosts[0].attached=false;
        hosts[0].w=410;
        pauseSizes(false);
        assert QuickWidgets.updates==2;
    }
}
'''


def packaged(apk, tmp):
    with ZipFile(apk) as archive:
        dex = archive.extract('classes25.dex', tmp)
        code = check_output(['dexdump', '-d', dex], encoding='utf-8', errors='replace')

    def require(name, *calls):
        start = code.index('] app.lawnchair.personal.' + name + ':(')
        method = code[start:code.index('      catches ', start)]
        for call in calls:
            assert call in method, (name, call)

    require('QuickShortcuts.open', 'QuickPanels;.controls:(Landroid/view/View;Ljava/util/concurrent/Executor;I)V',
            'QuickWidgets;.show:')
    require('QuickPanels.controls', 'QuickControlPanel;.<init>:', 'DockPopup;.onWidth:')
    require('QuickPanels.<init>', 'DockPopup;.<init>:', 'ScrollView;.addView:')
    require('QuickControlPanel.width', 'QuickControlPanel;.rows:')
    require('QuickControlPanel.rows', '.removeViews:', '.removeView:', '.addView:')
    require('QuickWidgets.<init>', 'DockPopup;.<init>:', 'DockPopup;.onPauseSizes:')
    require('QuickWidgets.canPull', 'DockPopup;.editing:')
    require('QuickWidgets.render', 'DockPopup;.contentEditor:')
    for dialog in ['QuickPanels', 'QuickWidgets']:
        require(dialog + '.cancel', 'DockPopup;.cancelEdit:', 'Dialog;.cancel:')
    require('DockPopup.<init>', 'QuickShortcuts;.prefs:', 'DockPopupFrame;.<init>:', '.setOnApplyWindowInsetsListener:')
    require('DockPopup.measureCard', 'DockPopupFrame;.fit:', 'DockPopupFrame;.wrap:')
    require('DockPopup.adjust', 'WidgetControls;.show:')
    require('DockPopup.begin', '.getAsBoolean:')
    require('DockPopup.save', '.getAsBoolean:', 'WidgetFrame;.encode:', '.remove:', '.putString:', '.apply:')
    require('DockPopup$Drag.onTouch', 'WidgetFrame;.moveTo:', 'WidgetFrame;.resizeTo:', 'WidgetFrame;.restore:')
    require('WidgetBoard.pauseSizes', 'WidgetBoard;.reportSize:')
    require('WidgetBoard.reportSize', '.popupDraft:', 'QuickWidgets;.updateSize:')
    print('PASS dock popups in APK: shortcut routes, layout, resizing, guarded save and host deferral')


if __name__ == '__main__':
    with TemporaryDirectory() as out:
        java = Path(out, 'Check.java')
        java.write_text(fixture)
        run(['javac', '--release', '8', '-Xlint:-options', '-d', out, java, dock / 'DockPopupFrame.java',
             kit / 'home' / package / 'WidgetFrame.java'], check=True)
        run(['java', '-ea', '-cp', out, 'app.lawnchair.personal.Check'], check=True)
        if len(sys.argv) > 1:
            packaged(sys.argv[1], out)
