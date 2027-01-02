"""Run the group store against delayed preference commits and separate host IDs."""
from pathlib import Path
import subprocess
import tempfile


source = Path(__file__).resolve().parents[2] / 'folders/java/app/lawnchair/personal/QuickWidgetGroup.java'
dock = Path(__file__).resolve().parents[2] / 'dock/java/app/lawnchair/personal'
tmp = tempfile.TemporaryDirectory()
root = Path(tmp.name)


def stub(name, body):
    file = root / (name.replace('.', '/') + '.java')
    file.parent.mkdir(parents=True, exist_ok=True)
    package, cls = name.rsplit('.', 1)
    file.write_text(f'package {package}; public class {cls} ' + '{' + body + '}')


stub('android.os.Build', 'public static class VERSION {public static int SDK_INT=31;}')
stub('android.appwidget.AppWidgetProviderInfo', '''
    public static final int RESIZE_VERTICAL=2;
    public int minHeight, minResizeHeight, maxResizeHeight, targetCellHeight, resizeMode;
''')
stub('android.appwidget.AppWidgetHost', '''
    public int[] ids;
    public AppWidgetHost(int... values){ids=values;}
    public int[] getAppWidgetIds(){if(ids==null)throw new SecurityException();return ids;}
''')
stub('android.content.SharedPreferences', '''
    final java.util.Map<String,Object> data = new java.util.HashMap<>();
    public int getInt(String k, int d){return (int)data.getOrDefault(k, d);}
    public String getString(String k,String d){return (String)data.getOrDefault(k,d);}
    public java.util.Map<String,?> getAll(){return new java.util.HashMap<>(data);}
    public Editor edit(){return new Editor();}
    public class Editor {
        final java.util.Map<String,Object> writes = new java.util.HashMap<>();
        public Editor putInt(String k,int v){writes.put(k,v);return this;}
        public Editor putString(String k,String v){writes.put(k,v);return this;}
        public Editor remove(String k){writes.put(k,null);return this;}
        public void apply(){writes.forEach((k,v)->{if(v==null)data.remove(k);else data.put(k,v);});}
    }
''')
(root / 'Check.java').write_text('''package app.lawnchair.personal;
import android.content.SharedPreferences;
import android.appwidget.*;
import java.util.*;
class Check {
    static SharedPreferences prefs=new SharedPreferences();
    static void replace(QuickWidgetGroup g,int index,int id,boolean commit) {
        String key=g.key(index);
        int old=g.id(index);
        SharedPreferences.Editor edit=prefs.edit();
        if(id>0)edit.putInt(key,id);
        else edit.remove(key);
        QuickWidgetGroup.prepare(prefs,edit,key,id);
        assert g.id(index)==old;
        if(commit)edit.apply();
    }
    static void order(QuickWidgetGroup group,Integer... expected){
        assert group.items().equals(Arrays.asList(expected)):group.items();
    }
    public static void main(String[] args){
        Set<Integer> hosts=new HashSet<>(Arrays.asList(1029,3405));
        Set<String> keys=new HashSet<>();
        assert QuickAction.SLOTS==8;
        for(int slot=0;slot<QuickAction.SLOTS;slot++){
            QuickWidgetGroup group=new QuickWidgetGroup(prefs,slot);
            assert group.hostId()==0x517400+slot && hosts.add(group.hostId());
            for(int i=0;i<6;i++){
                String key=group.key(i);
                assert keys.add(key) && QuickWidgetGroup.hostId(key)==group.hostId();
                assert group.empty()==i;
                replace(group,i,100+10*slot+i,true);
            }
            assert group.empty()==-1;
            order(group,0,1,2,3,4,5);
        }
        for(String key:new String[]{"dock_widget_first","peek:7","compact_widget:0:order",
            "compact_widget:0:1:size","compact_widget:0:6","compact_widget:8:0","compact_widget:3-2","compact_widget:10:0"})
            assert QuickWidgetGroup.hostId(key)==0;
        assert hosts.size()==10 && keys.size()==48;
        // Per-profile tap widgets share a dedicated host. Cancelling preserves floating mode.
        String tap=QuickWidgetGroup.TAP_PREFIX+"0:org.sample/.Main";
        String work=QuickWidgetGroup.TAP_PREFIX+"10:org.sample/.Main";
        assert hosts.add(QuickWidgetGroup.hostId(tap)) && QuickWidgetGroup.hostId(work)==QuickWidgetGroup.TAP_HOST;
        prefs.edit().putInt(tap+":mode",1).putInt(work+":mode",1).apply();
        SharedPreferences.Editor choose=prefs.edit().putInt(tap,733);
        QuickWidgetGroup.prepare(prefs,choose,tap,733);
        assert prefs.getInt(tap+":mode",0)==1 && prefs.getInt(tap,0)==0;
        choose.apply();
        assert prefs.getInt(tap+":mode",0)==0 && prefs.getInt(tap,0)==733;
        assert prefs.getInt(work+":mode",0)==1 && prefs.getInt(work,0)==0;
        AppWidgetHost taps=new AppWidgetHost(733,734);
        assert !QuickWidgetGroup.canRelease(prefs,taps,work,733);
        assert !QuickWidgetGroup.canRelease(prefs,taps,tap,101);
        prefs.edit().remove(tap).apply();
        assert QuickWidgetGroup.canRelease(prefs,taps,tap,733);
        // A legacy widget moves one visible position right to make room for Google.
        Map<String,String> shortcuts=new HashMap<>();
        shortcuts.put(QuickDraft.ORDER,"3102");
        QuickDraft draft=new QuickDraft(shortcuts::get,4);
        assert draft.at(4).kind==QuickAction.Kind.WIDGETS && draft.group(4)==2;
        draft.moveTo(0);
        assert draft.group(0)==2 && new QuickWidgetGroup(prefs,draft.group(0)).id(5)==125;
        draft.resize(8);
        draft.select(7);
        draft.assign(QuickAction.of(QuickAction.Kind.WIDGETS));
        draft.moveTo(1);
        QuickWidgetGroup last=new QuickWidgetGroup(prefs,draft.group(1));
        last.resize(3,4);
        draft.resize(1);
        shortcuts.put(QuickDraft.ORDER,draft.order());
        shortcuts.put(QuickDraft.COUNT,"1");
        shortcuts.put(QuickDraft.key(last.hostId()-0x517400),"WIDGETS");
        draft=new QuickDraft(shortcuts::get,0);
        draft.resize(8);
        assert draft.group(1)==7 && draft.at(1).kind==QuickAction.Kind.WIDGETS;
        assert last.id(3)==173 && last.size(3)==4 && !QuickWidgetGroup.canRelease(
                prefs,new AppWidgetHost(173),last.key(3),173);
        for(int pos=0;pos<8;pos++){
            QuickWidgetGroup group=new QuickWidgetGroup(prefs,draft.group(pos));
            for(int i=0;i<6;i++)assert group.id(i)==100+10*draft.group(pos)+i;
        }
        QuickWidgetGroup g=new QuickWidgetGroup(prefs,1);
        int[] ids={110,111,112,113,114,115};
        String[] frames={"a","b","c","d","e","f"};
        assert g.place(g.items(),ids,frames) && g.frame(4).equals("e");
        int[] stale=ids.clone();
        stale[5]=441;
        assert !g.place(g.items(),stale,new String[6]) && g.frame(0).equals("a");
        g.resize(4,3);
        g.move(4,-1);g.move(0,-1);
        order(g,0,1,2,4,3,5);
        replace(g,4,500,false); // picker cancelled
        assert g.id(4)==114 && g.size(4)==3 && g.frame(4).equals("e");
        replace(g,4,500,true);
        assert g.id(4)==500 && g.size(4)==0 && g.frame(4).isEmpty() && g.frame(5).equals("f");
        order(new QuickWidgetGroup(prefs,1),0,1,2,4,3,5);
        replace(g,1,0,true);
        assert g.empty()==1;
        replace(g,1,510,true);
        order(g,0,2,4,3,5,1);
        order(new QuickWidgetGroup(prefs,0),0,1,2,3,4,5);
        AppWidgetHost host=new AppWidgetHost(110,111,114,500);
        assert QuickWidgetGroup.canRelease(prefs,host,g.key(4),114);
        assert !QuickWidgetGroup.canRelease(prefs,host,g.key(4),500);
        assert !QuickWidgetGroup.canRelease(prefs,host,g.key(4),100);
        host.ids=null;
        assert !QuickWidgetGroup.canRelease(prefs,host,g.key(1),111);
        assert QuickWidgetGroup.canRelease(prefs,host,"dock_widget_first",7);
        prefs.edit().putString("compact_widget:1:order","22x0").apply();
        order(g,2,0,1,3,4,5);
        for(int i=0;i<6;i++)replace(g,i,0,true);
        assert g.items().isEmpty() && g.empty()==0;
        assert prefs.getString("compact_widget:1:order",null)==null;

        AppWidgetProviderInfo p=new AppWidgetProviderInfo();
        p.minHeight=900;p.minResizeHeight=360;p.resizeMode=2;p.targetCellHeight=5;
        assert QuickWidgetGroup.heightDp(p,3,0)==396;
        assert QuickWidgetGroup.heightDp(p,3,1)==144;
        p.maxResizeHeight=1200;
        assert QuickWidgetGroup.heightDp(p,3,4)==416;
        android.os.Build.VERSION.SDK_INT=26;
        assert QuickWidgetGroup.heightDp(p,3,0)==316;
        p.resizeMode=0;
        assert QuickWidgetGroup.heightDp(p,3,1)==316;
        p.minHeight=Integer.MAX_VALUE;
        assert QuickWidgetGroup.heightDp(p,1,0)<=816;
        System.out.println("Eight widget hosts, legacy migration, hidden groups, picker cancellation, release guards and sizes OK");
    }
}''')
subprocess.run(['javac', '-d', root, *root.rglob('*.java'), source,
                dock / 'QuickAction.java', dock / 'QuickDraft.java'], check=True)
subprocess.run(['java', '-ea', '-cp', root, 'app.lawnchair.personal.Check'], check=True)
