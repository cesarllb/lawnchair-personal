"""Exercise the real per-app shortcut. Optionally pass a Personal APK to check its DEX wiring."""
import os
from pathlib import Path
import shutil
import subprocess
import sys
from tempfile import TemporaryDirectory
import zipfile

HOME = Path(__file__).resolve().parents[2] / 'home'


def test_java(tmp):
    def stub(name, body):
        package, cls = name.rsplit('.', 1)
        (tmp / (cls + '.java')).write_text('package ' + package + ';\n' + body)

    base = 'com.android.launcher3.'
    stub('android.content.Context', '''
public class Context {
    public Context getResources(){ return this; }
    public Context getConfiguration(){ return this; }
    public java.util.List<java.util.Locale> getLocales(){
        return java.util.List.of(java.util.Locale.getDefault());
    }
}''')
    stub('android.view.View', '''
public class View {
    public interface OnClickListener { void onClick(View row); }
    public Object tag;
    public boolean attached=true;
    public String key;
    public android.content.Context getContext(){return new android.content.Context();}
    public Object getTag(){return tag;}
    public boolean isAttachedToWindow(){return attached;}
}''')
    stub('android.widget.TextView', '''
public class TextView extends android.view.View {
    public String label;
    public void setText(String title){label=title;}
}''')
    stub('android.widget.ImageView', '''
public class ImageView extends android.view.View {
    public String label;
    public void setContentDescription(String title){label=title;}
}''')
    stub('android.view.accessibility.AccessibilityNodeInfo', '''
public class AccessibilityNodeInfo {
    public static class AccessibilityAction {
        public final int id;
        public final String label;
        public AccessibilityAction(int id,String label){this.id=id; this.label=label;}
    }
}''')
    stub(base + 'views.ActivityContext', 'public interface ActivityContext {}')
    stub(base + 'Launcher', '''
public class Launcher extends android.content.Context implements com.android.launcher3.views.ActivityContext {
    public boolean locked;
}''')
    stub(base + 'model.data.ItemInfo', 'public class ItemInfo { public int container; }')
    stub(base + 'model.data.WorkspaceItemInfo', 'public class WorkspaceItemInfo extends ItemInfo {}')
    stub(base + 'popup.SystemShortcut', '''
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction;
import com.android.launcher3.model.data.ItemInfo;
import com.android.launcher3.views.ActivityContext;
public abstract class SystemShortcut implements View.OnClickListener {
    public interface Factory {
        SystemShortcut getShortcut(ActivityContext target, ItemInfo item, View icon);
    }
    final int label;
    public SystemShortcut(int icon,int label,ActivityContext target,ItemInfo item,View source,boolean collapse){
        assert (icon==7 && label==13 || icon==8 && label==14) && !collapse && source.getTag()==item;
        this.label=label;
    }
    public void setIconAndLabelFor(View icon,android.widget.TextView text){text.setText("Double tap");}
    public void setIconAndContentDescriptionFor(android.widget.ImageView icon){
        icon.setContentDescription("Double tap");
    }
    public AccessibilityAction createAccessibilityAction(android.content.Context c){
        return new AccessibilityAction(label,"Double tap");
    }
}''')
    stub('app.lawnchair.hotseat.DockEditor', '''
public class DockEditor {
    public static final DockEditor INSTANCE=new DockEditor();
    public boolean canEdit$lawnchair(com.android.launcher3.Launcher launcher){return !launcher.locked;}
}''')
    stub('app.lawnchair.personal.AppDoubleTap', '''
import android.view.View;
public class AppDoubleTap {
    public static int clicks;
    public static View edited;
    public static String key(View source){return source.key;}
    public static void edit(View source){edited=source; clicks++;}
}''')
    stub('app.lawnchair.personal.PhoneFavorites', '''
import android.view.View;
import com.android.launcher3.Launcher;
import com.android.launcher3.model.data.WorkspaceItemInfo;
public class PhoneFavorites {
    public static WorkspaceItemInfo dialer;
    public static int opened;
    public static View last;
    public static boolean isDialer(Launcher home,WorkspaceItemInfo item){return item==dialer;}
    public static boolean open(View source){opened++;last=source;return true;}
}''')
    stub('probe.Check', '''
import android.view.View;
import android.widget.*;
import app.lawnchair.personal.*;
import com.android.launcher3.Launcher;
import com.android.launcher3.model.data.*;
import java.util.Locale;
public class Check {
    public static void main(String[] args){
        var factory=TapMenu.factory(7,13);
        var phone=TapMenu.phone(8,14);
        Launcher launcher=new Launcher();
        WorkspaceItemInfo item=new WorkspaceItemInfo();
        View source=new View(), row=new View();
        source.key="person:one"; source.tag=item;
        PhoneFavorites.dialer=item;
        for(int container:new int[]{-102,0,35}){
            item.container=container;
            assert factory.getShortcut(launcher,item,source)==null;
            assert phone.getShortcut(launcher,item,source)==null;
        }
        item.container=-100;
        launcher.locked=true;
        assert factory.getShortcut(launcher,item,source)==null;
        assert phone.getShortcut(launcher,item,source)!=null;
        launcher.locked=false;
        ItemInfo folder=new ItemInfo(); folder.container=-100; source.tag=folder;
        assert factory.getShortcut(launcher,folder,source)==null;
        assert factory.getShortcut(launcher,item,source)==null;
        assert phone.getShortcut(launcher,folder,source)==null;
        assert phone.getShortcut(launcher,item,source)==null;
        source.tag=item; source.key=null;
        assert factory.getShortcut(launcher,item,source)==null;
        assert phone.getShortcut(launcher,item,source)==null;
        for(int container:new int[]{-100,-101,-103}) {
            item.container=container; source.key="work:two"; source.tag=item; source.attached=true;
            PhoneFavorites.dialer=null;
            assert phone.getShortcut(launcher,item,source)==null;
            var shortcut=factory.getShortcut(launcher,item,source);
            assert shortcut!=null;
            PhoneFavorites.dialer=item;
            var favorite=phone.getShortcut(launcher,item,source);
            assert favorite!=null && TapMenu.hasGestureRow(java.util.List.of(favorite));
            assert TapMenu.hasGestureRow(java.util.List.of(shortcut));
            assert !TapMenu.hasGestureRow(java.util.List.of(item));
            for(String lang:new String[]{"es-MX","es-ES","en-US"}){
                Locale.setDefault(Locale.forLanguageTag(lang));
                var text=new TextView(); var image=new ImageView();
                shortcut.setIconAndLabelFor(image,text);
                shortcut.setIconAndContentDescriptionFor(image);
                var action=shortcut.createAccessibilityAction(launcher);
                assert text.label.equals(lang.startsWith("es")?"Gestos de la app":"App gestures");
                assert action.id==13 && text.label.equals(action.label) && image.label.equals(action.label);
                favorite.setIconAndLabelFor(image,text);
                favorite.setIconAndContentDescriptionFor(image);
                var star=favorite.createAccessibilityAction(launcher);
                assert text.label.equals(lang.startsWith("es")?"Favoritos":"Favorites");
                assert star.id==14 && star.id!=action.id && text.label.equals(star.label)
                        && image.label.equals(star.label);
            }
            int before=AppDoubleTap.clicks;
            int opened=PhoneFavorites.opened;
            favorite.onClick(row);
            assert PhoneFavorites.opened==opened+1 && PhoneFavorites.last==source;
            assert AppDoubleTap.clicks==before;
            shortcut.onClick(row);
            assert AppDoubleTap.clicks==before+1 && AppDoubleTap.edited==source;
            source.tag=new WorkspaceItemInfo(); shortcut.onClick(row); favorite.onClick(row);
            source.tag=item; source.key="other"; shortcut.onClick(row); favorite.onClick(row);
            source.key="work:two"; source.attached=false; shortcut.onClick(row); favorite.onClick(row);
            assert factory.getShortcut(launcher,item,source)==null;
            assert phone.getShortcut(launcher,item,source)==null && PhoneFavorites.opened==opened+1;
            assert AppDoubleTap.clicks==before+1;
        }
    }
}''')
    menu = HOME / 'java/app/lawnchair/personal/TapMenu.java'
    subprocess.run(['javac', '-d', tmp, menu, *tmp.glob('*.java')], check=True)
    subprocess.run(['java', '-ea', '-cp', tmp, 'probe.Check'], check=True)
    print('App gestures and dialer-only favorites, locale, TalkBack, locks and recycled icons OK')


def test_dex(tmp, apk):
    tool = shutil.which('dexdump') or Path(os.environ['ANDROID_HOME']) / 'build-tools/37.0.0/dexdump'

    def dump(index):
        dex = apk.extract(f'classes{index}.dex', tmp)
        return subprocess.check_output([tool, '-d', dex], encoding='utf-8', errors='replace')

    native = dump(17)
    start = native.index('app.lawnchair.LawnchairLauncher.getSupportedShortcuts:(I)')
    method = native[start:native.index('      catches ', start)]
    factory = 'factory:(II)Lcom/android/launcher3/popup/SystemShortcut$Factory;'
    phone = 'phone:(II)Lcom/android/launcher3/popup/SystemShortcut$Factory;'
    assert method.count('Lapp/lawnchair/personal/TapMenu;.' + factory) == 1
    assert method.count('Lapp/lawnchair/personal/TapMenu;.' + phone) == 1
    for token in ('R$drawable;.ic_touch:I', 'R$string;.gesture_double_tap:I',
                  'R$drawable;.ic_phone:I', 'R$string;.all_apps_search_result_contacts_from_device:I',
                  'DesktopIconActions;.getFactory:', 'DecorEditor;.getFactory:', 'DockEditor;.getFactory:'):
        assert token in method, token
    popup = dump(7)
    start = popup.index('com.android.launcher3.popup.PopupContainerWithArrow.addAllShortcuts:(I')
    method = popup[start:popup.index('      catches ', start)]
    assert method.index('TapMenu;.hasGestureRow:') < method.index(';.collapseEligibleSystemShortcutsIfOverThreshold:')
    peek = dump(14)
    for name in ('configureIcon', 'hasSwipeWidget'):
        start = peek.index('app.lawnchair.peek.PeekWidgets.' + name + ':(')
        method = peek[start:peek.index('      catches ', start)]
        assert 'if-ltz' in method and '-100 ' in method and '-101 ' in method
    helpers = dump(25)
    assert 'app.lawnchair.personal.TapMenu.hasGestureRow:(Ljava/util/List;)Z' in helpers
    assert 'app.lawnchair.personal.TapMenu.' + factory in helpers
    assert 'app.lawnchair.personal.TapMenu.' + phone in helpers
    start = helpers.index('app.lawnchair.personal.TapMenu.onClick:(Landroid/view/View;)V')
    click = helpers[start:helpers.index('      catches ', start)]
    assert 'PhoneFavorites;.open:(Landroid/view/View;)Z' in click
    assert 'app.lawnchair.personal.PhoneFavorites.open:(Landroid/view/View;)Z' in helpers
    for signature in ('key:(Landroid/view/View;)Ljava/lang/String;', 'edit:(Landroid/view/View;)V'):
        assert 'Lapp/lawnchair/personal/AppDoubleTap;.' + signature in click
        assert 'app.lawnchair.personal.AppDoubleTap.' + signature in helpers
    print('Double tap popup linkage verified in DEX 7, 14, 17 and 25')


if __name__ == '__main__':
    with TemporaryDirectory() as tmp:
        test_java(Path(tmp))
        if len(sys.argv) > 1:
            with zipfile.ZipFile(sys.argv[1]) as apk:
                test_dex(Path(tmp), apk)
