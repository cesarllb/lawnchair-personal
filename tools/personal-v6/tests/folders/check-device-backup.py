"""Run the real per-device snapshot and pre-launch merge against a fake Android widget service."""
from pathlib import Path
import subprocess
from tempfile import TemporaryDirectory

kit = Path(__file__).resolve().parents[2]
src = kit / 'folders/java/app/lawnchair/personal'
stubs = {
    'android.content.SharedPreferences': '''
public class SharedPreferences {
    public final java.util.Map<String,Object> entries = new java.util.HashMap<>();
    public java.util.Map<String,?> getAll(){return new java.util.HashMap<>(entries);}
    public int getInt(String key,int value){return (Integer)entries.getOrDefault(key,value);}
    public String getString(String key,String value){return (String)entries.getOrDefault(key,value);}
    public Editor edit(){throw new AssertionError("no live writes");}
    public static class Editor {
        public Editor remove(String k){return this;}
        public Editor putString(String k,String v){return this;}
        public Editor putInt(String k,int v){return this;}
        public void apply(){throw new AssertionError("no live writes");}
    }
}''',
    'android.content.Context': '''
public class Context {
    public static final int MODE_PRIVATE=0;
    public SharedPreferences prefs=new SharedPreferences();
    public boolean cold;
    public java.io.File getDataDir(){return new java.io.File(".");}
    public <T> T getSystemService(Class<T> t){return t.cast(new android.os.UserManager());}
    public SharedPreferences getSharedPreferences(String name,int mode){
        assert name.equals("com.android.launcher3.device.prefs") && !cold;
        return prefs;
    }
}''',
    'android.os.UserHandle': 'public record UserHandle(long serial) {}',
    'android.os.UserManager': '''
public class UserManager {
    public long getSerialNumberForUser(UserHandle user){return user.serial();}
}''',
    'android.os.Build': 'public class Build { public static class VERSION { public static int SDK_INT=35; } }',
    'android.content.ComponentName': '''
public record ComponentName(String flattened) {
    public String flattenToString(){return flattened;}
}''',
    'android.appwidget.AppWidgetHost': '''
public class AppWidgetHost {
    public static final java.util.Map<Integer,int[]> owned=new java.util.HashMap<>();
    final int owner;
    public AppWidgetHost(android.content.Context c,int host){owner=host;}
    public int[] getAppWidgetIds(){return owned.getOrDefault(owner,new int[0]);}
}''',
    'android.appwidget.AppWidgetProviderInfo': '''
public class AppWidgetProviderInfo {
    public static final int RESIZE_VERTICAL=2;
    public int minHeight,resizeMode,minResizeHeight,maxResizeHeight,targetCellHeight;
    public android.content.ComponentName provider;
    public android.os.UserHandle user;
    public android.os.UserHandle getProfile(){return user;}
    public AppWidgetProviderInfo(String name,long serial){
        provider=new android.content.ComponentName(name);user=new android.os.UserHandle(serial);
    }
}''',
    'android.appwidget.AppWidgetManager': '''
public class AppWidgetManager {
    public static final java.util.Map<Integer,AppWidgetProviderInfo> providers=new java.util.HashMap<>();
    public static AppWidgetManager getInstance(android.content.Context c){return new AppWidgetManager();}
    public AppWidgetProviderInfo getAppWidgetInfo(int id){
        if(id==9999)throw new SecurityException();
        return providers.get(id);
    }
}''',
}

test = r'''
package app.lawnchair.personal;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.*;
import android.content.Context;
import android.appwidget.*;
import static android.appwidget.AppWidgetHost.owned;
import static android.appwidget.AppWidgetManager.providers;

public class Check {
    static Context c=new Context();
    static File incoming=new File("personal-device-v1.xml"), output=new File("replacement.xml");
    static Path local=Path.of("shared_prefs/com.android.launcher3.device.prefs.xml");
    static String tap="double_widget:42:example.work/example.work.Home", hold=tap+":hold";
    static String phone="double_widget:0:dial/dial.Home", swipe="favorite_swipe:7:0:dial/dial.Home";
    static String prediction="favorite_swipe:-103:10:dial/dial.Home";
    static String group="compact_widget:7:", slot=group+"2", icon="peek_v4:icon:54:10:pkg/pkg.Main";
    static String folder="peek_v4:folder:125:0", first="dock_widget_first", second="dock_widget_second";
    static String split="dock_widgets_split", prefix="personal_rebind:";
    static String binding(String key,int id){return "<int name='"+key+"' value='"+id+"'/>";}
    static void export() throws Exception {
        c.cold=false;
        DeviceBackup.export(c,incoming);
        c.cold=true;
    }
    static Map<String,String> merge() throws Exception {
        DeviceBackup.merge(c,incoming,output);
        Map<String,String> result=new HashMap<>();
        Element root=DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(output).getDocumentElement();
        assert root.getTagName().equals("map");
        for(Node n=root.getFirstChild();n!=null;n=n.getNextSibling()){
            if(!(n instanceof Element item))continue;
            String key=item.getAttribute("name");
            String value=item.hasAttribute("value")?item.getAttribute("value"):item.getTextContent();
            assert result.put(key,item.getTagName()+":"+value)==null:key;
        }
        return result;
    }
    static void invalid(String bad) throws Exception{
        Files.writeString(incoming.toPath(),bad);
        String before=Files.readString(output.toPath());
        try { merge();throw new AssertionError("invalid snapshot"); } catch(IOException expected){}
        assert Files.readString(output.toPath()).equals(before);
    }
    public static void main(String[] args) throws Exception {
        Map<String,Object> store=c.prefs.entries;
        store.put("private_device_token","not-exported");
        store.put("compact_widget:8:2",8011);
        store.put("double_widget:bad:mode",-1);
        store.put("compact_widget:6:order","0144");
        store.put("compact_widget:0:1:size",8);
        store.put("peek_v4:folder:1:4",8012);
        store.put("unrelated_boolean",true);
        store.put(first,-2);store.put(second,8013);store.put(split,true);
        store.put(tap+":mode",-1);store.put(hold,8014);
        store.put(phone+":mode",-2);store.put(phone+":hold:mode",-2);
        store.put(swipe,true);store.put(prediction,true);
        store.put("favorite_swipe:8:0:dial/dial.Home",false);
        store.put("favorite_swipe:-102:0:dial/dial.Home",true);
        store.put("favorite_swipe:3:0:dial/dial.Home","true");
        store.put(swipe+":person","local-only");
        store.put("favorite_direct_call:7:0:dial/dial.Home",true);
        store.put("double_widget:0:pkg/pkg.Main:hold:mode",-1);
        store.put(group+"order","20");store.put(slot+":size",4);
        store.put(slot,8015);store.put(group+"0",8016);
        store.put(folder,8017);store.put(icon,8018);
        String frame="widget_frame:", waiting="personal_frame_pending:";
        store.put(frame+slot,"1:8015:6:32:6:168");
        store.put(frame+hold,"1:8014:256:314:1800:3250");
        store.put(frame+icon,"1:8018:288:192:10000:0");
        store.put(frame+group+"0","1:9025:6:0:6:200"); // stale
        store.put(frame+folder,"1:8017:192:192:10001:0"); // invalid position
        owned.put(QuickWidgetGroup.TAP_HOST,new int[]{8014});
        owned.put(0x517407,new int[]{8015,8016});
        owned.put(3405,new int[]{8017,8018});
        owned.put(1029,new int[]{8013});
        for(int i=8013;i<=8018;i++)providers.put(i,new AppWidgetProviderInfo("weather/.Card",42));
        export();
        String xml=Files.readString(incoming.toPath());
        assert !xml.contains("801") && !xml.contains("private_device_token") && !xml.contains("not-exported");
        assert !xml.contains("bad:mode") && !xml.contains(":6:order") && !xml.contains(":0:1:size");
        assert !xml.contains(phone+":hold:mode") && !xml.contains("favorite_swipe:8:");
        assert !xml.contains("favorite_swipe:-102:") && !xml.contains("favorite_swipe:3:");
        assert !xml.contains("local-only") && !xml.contains("favorite_direct_call");
        assert xml.contains("weather/.Card") && xml.contains("profile=\"42\"");
        // Fresh installation: numeric ID matches in another host are not evidence.
        Map<String,String> fields=merge();
        assert !fields.containsKey(hold) && !fields.containsKey(slot) && !fields.containsKey(second);
        assert fields.get(prefix+slot).equals("string:42:weather/.Card");
        assert fields.get(prefix+hold).equals("string:42:weather/.Card");
        assert fields.get("double_widget:0:pkg/pkg.Main:hold:mode").equals("int:-1");
        assert fields.get(tap+":mode").equals("int:-1") && fields.get(first).equals("int:-2");
        assert fields.get(phone+":mode").equals("int:-2") && !fields.containsKey(phone+":hold:mode");
        assert fields.get(swipe).equals("boolean:true") && fields.get(prediction).equals("boolean:true");
        assert fields.get(split).equals("boolean:true") && fields.get(group+"order").equals("string:20");
        assert fields.get(slot+":size").equals("int:4");
        assert fields.get(waiting+slot).equals("string:6:32:6:168");
        assert fields.get(waiting+icon).equals("string:288:192:10000:0");
        assert !fields.containsKey(frame+slot) && !fields.containsKey(waiting+folder);
        assert !fields.containsKey(waiting+group+"0");
        // Existing logical slots survive visual reordering. Native local values stay intact.
        String current="<map><long name='private_device_token' value='784'/>"
            +"<set name='native'><string>one &amp; two</string><string>three</string></set>"
            +binding(second,8013)+binding(hold,8014)+binding(slot,8015)+binding(group+"0",8016)
            +binding(folder,8017)+binding(icon,8018)+binding("compact_widget:6:1:size",3)+"</map>";
        Files.createDirectories(local.getParent());
        Files.writeString(local,current);
        fields=merge();
        assert fields.get("private_device_token").equals("long:784");
        assert fields.get(frame+slot).equals("string:1:8015:6:32:6:168");
        assert fields.get(frame+hold).equals("string:1:8014:256:314:1800:3250");
        assert fields.get("native").equals("set:one & twothree");
        assert !fields.containsKey("compact_widget:6:1:size");
        for (String k:List.of(slot,group+"0",icon,folder,hold,second)) {
            assert fields.get(k).startsWith("int:80") && !fields.containsKey(prefix+k);
        }
        // An ID replaced on this installation is reused only for the same slot,
        // provider and profile. A copied number is never used.
        String changed=current.replace("8018","8118").replace("8017","9999");
        Path bak=Path.of(local.toString()+".bak");
        Files.writeString(bak,changed);
        providers.put(8118,new AppWidgetProviderInfo("weather/.Card",42));
        owned.put(3405,new int[]{8118,9999});
        owned.remove(1029);
        providers.put(8014,new AppWidgetProviderInfo("weather/.Card",0));
        providers.put(8015,new AppWidgetProviderInfo("other/.Card",42));
        providers.remove(8016);
        fields=merge();
        assert fields.get(icon).equals("int:8118");
        assert fields.get(frame+icon).equals("string:1:8118:288:192:10000:0");
        assert !fields.containsKey(frame+hold) && !fields.containsKey(frame+slot);
        for(String k:List.of(slot,group+"0",folder,hold,second)){
            assert !fields.containsKey(k) && fields.containsKey(prefix+k):k;
        }
        assert Files.readString(local).equals(current) && Files.readString(bak).equals(changed);
        // No raw widget ID or native setting may be injected through the archive.
        String start="<device version='1'>";
        Files.writeString(incoming.toPath(),start+"<item key='"+slot+"' value='8015'/>"
            +"<item key='private_device_token' value='0'/><item key='"+first+"' value='-1'/>"
            +"<item key='"+phone+":hold:mode' value='-2'/><item key='"+swipe+"' value='false'/>"
            +"<item key='"+prediction+"' value='1'/><item key='"+swipe+":person' value='true'/>"
            +"<item key='"+tap+":mode' value='5'/></device>");
        fields=merge();
        assert !fields.containsKey(slot) && !fields.containsKey(tap+":mode");
        assert !fields.containsKey(phone+":hold:mode") && !fields.containsKey(swipe);
        assert !fields.containsKey(prediction) && !fields.containsKey(swipe+":person");
        assert fields.get(first).equals("int:-1") && fields.get("private_device_token").equals("long:784");
        invalid("<device version='2'/>");
        invalid(start+"<item key='"+first+"'/><item key='"+first+"'/></device>");
        invalid("<!DOCTYPE device><device version='1'/>");
        store.clear();store.put(prefix+slot,"42:weather/.Card");
        store.put(waiting+slot,"6:32:6:168");
        export();
        assert merge().get(prefix+slot).equals("string:42:weather/.Card");
        assert merge().get(waiting+slot).equals("string:6:32:6:168");
        class Edit extends android.content.SharedPreferences.Editor {
            String value;
            public Edit putString(String key, String v){assert key.equals(frame+slot);value=v;return this;}
        }
        Edit draft=new Edit();
        DeviceBackup.rebind(c,c.prefs,draft,slot,8015);
        assert draft.value==null; // Different provider
        providers.put(8015,new AppWidgetProviderInfo("weather/.Card",42));
        DeviceBackup.rebind(c,c.prefs,draft,slot,8015);
        assert "1:8015:6:32:6:168".equals(draft.value);
        System.out.println("DeviceBackup OK: allowlist, host/profile ownership, offline merge, .bak, pending rebind and invalid snapshots");
    }
}
'''

with TemporaryDirectory(prefix='personal-device-backup-') as folder:
    tmp = Path(folder)
    for fullname, text in stubs.items():
        package, name = fullname.rsplit('.', 1)
        (tmp / (name + '.java')).write_text('package ' + package + ';\n' + text)
    (tmp / 'Check.java').write_text(test)
    subprocess.run(['javac', '-d', tmp, *tmp.glob('*.java'), src / 'DeviceBackup.java',
                    src / 'QuickWidgetGroup.java', src / 'WidgetGrid.java',
                    kit / 'home/java/app/lawnchair/personal/WidgetFrame.java', kit / 'dock/java/app/lawnchair/personal/QuickAction.java'],
                   check=True)
    subprocess.run(['java', '-ea', '-cp', tmp, 'app.lawnchair.personal.Check'], cwd=tmp, check=True)
