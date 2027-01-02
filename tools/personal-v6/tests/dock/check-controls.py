"""Exercise real system-control readings and switch guards against API 26–37 doubles."""
from pathlib import Path
from tempfile import TemporaryDirectory
from zipfile import ZipFile
import sys
from subprocess import check_output, run

src = Path(__file__).resolve().parents[2] / 'dock/java/app/lawnchair/personal'
with TemporaryDirectory() as out:
    def stub(name, code):
        file = Path(out, *name.split('.')).with_suffix('.java')
        file.parent.mkdir(parents=True, exist_ok=True)
        package, cls = name.rsplit('.', 1)
        file.write_text('package ' + package + '; public class ' + cls + ' {\n' + code + '\n}')

    stub('android.Manifest', '''
public static class permission {
    public static final String ACCESS_FINE_LOCATION="fine", ACCESS_COARSE_LOCATION="coarse",
        CHANGE_WIFI_STATE="wifi", BLUETOOTH_ADMIN="admin", BLUETOOTH_CONNECT="connect";
}''')
    stub('android.content.Intent', '''
public static final int FLAG_ACTIVITY_NEW_TASK=0x10000000;
public final String action;
public String target;
public int flags;
public Intent(String action){this.action=action;}
public Intent setClassName(String pkg,String name){target=pkg+"/"+name;return this;}
public Intent addFlags(int value){flags|=value;return this;}''')
    stub('android.content.pm.ApplicationInfo', '''
public static final int FLAG_SYSTEM=1, FLAG_UPDATED_SYSTEM_APP=128, FLAG_SUSPENDED=0x40000000;
public int flags;
public boolean enabled=true;''')
    stub('android.content.pm.ActivityInfo', '''
public String name="SystemDialog",packageName="android.settings",permission;
public ApplicationInfo applicationInfo=new ApplicationInfo();
public boolean enabled=true,exported=true;''')
    stub('android.content.pm.ResolveInfo', 'public final ActivityInfo activityInfo=new ActivityInfo();')
    stub('android.content.pm.PackageManager', '''
public static final int PERMISSION_GRANTED=0,MATCH_SYSTEM_ONLY=0x100000,MATCH_DEFAULT_ONLY=0x10000;
public static final String FEATURE_WIFI="wifi",FEATURE_BLUETOOTH="bt",FEATURE_BLUETOOTH_LE="ble";
public final ResolveInfo handler=new ResolveInfo();
public boolean hasSystemFeature(String feature){return true;}
public java.util.List<ResolveInfo> queryIntentActivities(android.content.Intent intent,int flags){
    assert flags==(MATCH_DEFAULT_ONLY|MATCH_SYSTEM_ONLY);
    return java.util.Collections.singletonList(handler);
}''')
    stub('android.os.Build', 'public static class VERSION {public static int SDK_INT;}')
    stub('android.content.Context', '''
public final android.content.pm.PackageManager pm=new android.content.pm.PackageManager();
public android.content.pm.PackageManager getPackageManager(){return pm;}
public String getPackageName(){return "home";}
public Intent launched;
public void startActivity(Intent i){launched=i;}
public final java.util.Set<String> grants=new java.util.HashSet<>();
private final java.util.Map<Class<?>,Object> services=new java.util.HashMap<>();
public int checkSelfPermission(String key){return grants.contains(key)?0:-1;}
public Object getContentResolver(){return this;}
public <T>T getSystemService(Class<T> kind){
    try {
        if(!services.containsKey(kind)) services.put(kind,kind.newInstance());
        return kind.cast(services.get(kind));
    }catch(Exception e){throw new AssertionError(e);}
}''')
    stub('android.provider.Settings', '''
public static final String ACTION_WIFI_SETTINGS="wifi",ACTION_BLUETOOTH_SETTINGS="bt",
    ACTION_WIRELESS_SETTINGS="network",ACTION_SOUND_SETTINGS="sound",ACTION_DISPLAY_SETTINGS="display",
    ACTION_BATTERY_SAVER_SETTINGS="battery",ACTION_LOCATION_SOURCE_SETTINGS="location",
    ACTION_ALL_APPS_NOTIFICATION_SETTINGS="notifications";
public static class Panel {public static final String ACTION_WIFI="wifi-panel",ACTION_INTERNET_CONNECTIVITY="net-panel",ACTION_VOLUME="volume-panel";}
public static class System {
    public static final int SCREEN_BRIGHTNESS_MODE_AUTOMATIC=1, SCREEN_BRIGHTNESS_MODE_MANUAL=0;
    public static final String SCREEN_BRIGHTNESS_MODE="mode", SCREEN_BRIGHTNESS="brightness";
    public static int getInt(Object c,String k,int d){return k.equals("mode")?0:127;}
}
public static class Secure {
    public static final String LOCATION_MODE="mode";
    public static final int LOCATION_MODE_OFF=0;
    public static int getInt(Object c,String k,int d){return 0;}
}''')
    stub('android.net.ConnectivityManager', '''
public NetworkCapabilities net;
public Object getActiveNetwork(){return net;}
public NetworkCapabilities getNetworkCapabilities(Object n){return net;}''')
    stub('android.net.NetworkCapabilities', '''
public static final int NET_CAPABILITY_VALIDATED=1, NET_CAPABILITY_CAPTIVE_PORTAL=2;
public static final int TRANSPORT_WIFI=1, TRANSPORT_CELLULAR=2, TRANSPORT_VPN=3, TRANSPORT_ETHERNET=4;
public int transport=1, capability=1;
public boolean hasTransport(int type){return type==transport;}
public boolean hasCapability(int type){return type==capability;}''')
    stub('android.net.wifi.WifiManager', '''
public static final int WIFI_STATE_DISABLED=0,WIFI_STATE_ENABLED=1,WIFI_STATE_DISABLING=2,WIFI_STATE_ENABLING=3;
public int radio=1, writes, reads;
public boolean blocked;
public final WifiInfo info=new WifiInfo();
public int getWifiState(){return radio;}
public WifiInfo getConnectionInfo(){reads++;if(blocked)throw new SecurityException();return info;}
public boolean setWifiEnabled(boolean value){writes++;if(blocked)return false;radio=value?1:0;return true;}''')
    stub('android.net.wifi.WifiInfo', '''
public String name="Casa";
public SupplicantState getSupplicantState(){return SupplicantState.COMPLETED;}
public String getSSID(){return name;}''')
    stub('android.net.wifi.SupplicantState', 'public static final SupplicantState COMPLETED=new SupplicantState();')
    stub('android.bluetooth.BluetoothManager', '''
public final BluetoothAdapter adapter=new BluetoothAdapter();
public BluetoothAdapter getAdapter(){return adapter;}''')
    stub('android.bluetooth.BluetoothProfile', 'public static final int A2DP=1,HEADSET=2,STATE_CONNECTED=2;')
    stub('android.bluetooth.BluetoothAdapter', '''
public static final String ACTION_REQUEST_ENABLE="android.bluetooth.adapter.action.REQUEST_ENABLE";
public static final int STATE_OFF=0,STATE_ON=1,STATE_TURNING_ON=2,STATE_TURNING_OFF=3;
public int state=1, reads, writes;
public boolean denied;
public int getState(){if(denied)throw new SecurityException();return state;}
public int getProfileConnectionState(int kind){reads++;return 2;}
public boolean enable(){state=1;writes++;return true;}
public boolean disable(){state=0;writes++;return true;}''')
    stub('android.media.AudioManager', '''
public static final int STREAM_MUSIC=3,ADJUST_MUTE=-100,ADJUST_UNMUTE=100;
public boolean muted,fixed;
public int getStreamVolume(int s){return muted?0:5;}
public int getStreamMaxVolume(int s){return 10;}
public boolean isStreamMute(int stream){return muted;}
public boolean isVolumeFixed(){return fixed;}
public void adjustStreamVolume(int s,int action,int flags){assert s==STREAM_MUSIC;muted=action==ADJUST_MUTE;}''')
    stub('android.os.PowerManager', 'public boolean isPowerSaveMode(){return true;}')
    stub('android.os.BatteryManager', '''
public static final int BATTERY_PROPERTY_CAPACITY=4;
public int getIntProperty(int property){return 63;}''')
    stub('android.location.LocationManager', 'public boolean isLocationEnabled(){return true;}')
    stub('android.app.NotificationManager', '''
public static final int INTERRUPTION_FILTER_ALL=1,INTERRUPTION_FILTER_PRIORITY=2,
    INTERRUPTION_FILTER_ALARMS=3,INTERRUPTION_FILTER_NONE=4;
public int getCurrentInterruptionFilter(){return INTERRUPTION_FILTER_ALARMS;}''')
    (Path(out) / 'Check.java').write_text(r'''
package app.lawnchair.personal;
import android.content.Context;
import android.os.Build;
import android.bluetooth.*;
import android.net.*;
import android.net.wifi.*;
import android.media.AudioManager;
import static app.lawnchair.personal.QuickControl.*;
import static app.lawnchair.personal.QuickControlState.*;
public class Check {
    static void verify(int api){
        Build.VERSION.SDK_INT=api;
        Context c=new Context();
        c.grants.add("wifi"); c.grants.add("admin");
        WifiManager wifi=c.getSystemService(WifiManager.class);
        BluetoothAdapter bt=c.getSystemService(BluetoothManager.class).getAdapter();
        ConnectivityManager cm=c.getSystemService(ConnectivityManager.class);
        assert !read(c,INTERNET,true).active;
        cm.net=new NetworkCapabilities();
        assert read(c,INTERNET,true).text.equals("Wi-Fi");
        QuickControlState w=read(c,WIFI,true);
        assert w.active && w.permission && wifi.reads==0;
        assert w.direct==(api<29);
        c.grants.add("coarse");
        assert read(c,WIFI,true).permission==(api>=29);
        c.grants.add("fine");
        wifi.info.name="\"Red Azul\"";
        assert read(c,WIFI,true).text.equals("Red Azul");
        wifi.info.name="<unknown ssid>";
        assert read(c,WIFI,true).text.equals(api<28?"Ubicación apagada":"Conectado");
        wifi.blocked=true;
        assert !read(c,WIFI,true).change(c,WIFI);
        assert wifi.writes==(api<29?1:0);
        wifi.blocked=false;
        wifi.radio=0;
        assert w.change(c,WIFI)==(api<29);
        assert wifi.radio==0; // A stale tap must not undo an external change.
        assert read(c,WIFI,true).change(c,WIFI)==(api<29);
        assert wifi.radio==(api<29?1:0);
        wifi.radio=3;
        assert !read(c,WIFI,true).direct;
        QuickControlState b=read(c,BLUETOOTH,true);
        assert b.active && b.permission==(api>=31) && b.direct==(api<31);
        if(api>=31)assert bt.reads==0;
        bt.denied=true;
        assert !read(c,BLUETOOTH,true).direct;
        bt.denied=false;
        c.grants.add("connect");
        b=read(c,BLUETOOTH,true);
        assert b.text.equals("Audio conectado") && !b.permission;
        assert b.change(c,BLUETOOTH)==(api<=32);
        assert bt.writes==(api<=32?1:0) && !b.confirmEnable;
        bt.state=BluetoothAdapter.STATE_OFF;
        c.grants.remove("connect");
        b=read(c,BLUETOOTH,true);
        assert b.permission==(api>=31) && !b.confirmEnable;
        c.grants.add("connect");
        b=read(c,BLUETOOTH,true);
        assert b.confirmEnable==(api>=33);
        java.util.List<android.content.Intent> dialogs=new java.util.ArrayList<>();
        assert !b.requestEnable(c,dialogs::add); // untrusted resolver
        c.pm.handler.activityInfo.applicationInfo.flags=1;
        assert b.requestEnable(c,dialogs::add)==(api>=33);
        if(api>=33){
            assert dialogs.size()==1 && dialogs.get(0).flags==0 && c.launched==null;
            assert dialogs.get(0).action.equals(BluetoothAdapter.ACTION_REQUEST_ENABLE);
            assert dialogs.get(0).target.equals("android.settings/SystemDialog");
            assert bt.state==0 && bt.writes==0;
            assert !b.requestEnable(c,i->{throw new SecurityException();});
            c.grants.remove("connect");
            assert !b.requestEnable(c,dialogs::add);
            c.grants.add("connect");bt.state=BluetoothAdapter.STATE_ON;
            assert !b.requestEnable(c,dialogs::add) && dialogs.size()==1;
            assert BLUETOOTH.details(c) && c.launched.action.equals("bt");
        }
        assert read(c,SOUND,true).text.equals("Multimedia 50%");
        assert read(c,SOUND,true).change(c,SOUND) && !read(c,SOUND,true).active;
        assert read(c,SOUND,true).change(c,SOUND) && read(c,SOUND,true).active;
        c.getSystemService(AudioManager.class).fixed=true;
        assert !read(c,SOUND,true).change(c,SOUND);
        assert read(c,DISPLAY,true).text.equals("Brillo 50%");
        assert read(c,BATTERY,true).text.equals("63% · Ahorro");
        assert read(c,LOCATION,true).active==(api>=28);
        assert read(c,NOTICES,true).text.equals("Solo alarmas");
        cm.net.capability=2;
        assert read(c,INTERNET,false).text.equals("Sign in");
        cm.net.capability=0;
        assert !read(c,INTERNET,true).active;
    }
    public static void main(String[] args){
        for(String name:new String[]{"","0x","a\nb","x\u202ey","<unknown ssid>","\"<unknown ssid>\""})
            assert networkName(name)==null;
        for(int api:new int[]{26,28,29,30,31,32,33,35,37})verify(api);
        System.out.println("System controls OK: 9 APIs, SSID privacy, stale taps, Bluetooth consent, radio limits, media and 8 states");
    }
}
''')
    run(['javac', '--release', '8', '-Xlint:-options', '-d', out, src / 'QuickControlState.java', src / 'QuickControl.java',
         *Path(out).rglob('*.java')], check=True)
    run(['java', '-ea', '-cp', out, 'app.lawnchair.personal.Check'], check=True)

# Optionally check the actual packaged manifest and radio calls as well.
if len(sys.argv) > 1:
    apk = sys.argv[1]
    permissions = check_output(['aapt2', 'dump', 'permissions', apk], text=True)
    for name, limit in [('ACCESS_NETWORK_STATE', None), ('ACCESS_WIFI_STATE', None),
                        ('CHANGE_WIFI_STATE', 28), ('BLUETOOTH', 30), ('BLUETOOTH_ADMIN', 30),
                        ('BLUETOOTH_CONNECT', None), ('ACCESS_FINE_LOCATION', None),
                        ('ACCESS_COARSE_LOCATION', None)]:
        entry = "uses-permission: name='android.permission." + name + "'"
        if limit:
            entry += f" maxSdkVersion='{limit}'"
        assert entry in permissions.splitlines(), entry
    with ZipFile(apk) as package, TemporaryDirectory() as tmp:
        dex = package.extract('classes25.dex', tmp)
        code = check_output(['dexdump', '-d', dex], encoding='utf-8', errors='replace')
    controls = ''.join(block for block in code.split('Class descriptor  : ')
                       if block.startswith(("'Lapp/lawnchair/personal/QuickControl",
                                            "'Lapp/lawnchair/personal/QuickPanels")))
    for call in ('QuickControlPanel;.focus:', 'QuickControl;.details:', 'QuickControl;.open:',
                 'PersonalPopup;.confirm:', 'Activity;.requestPermissions:', 'WifiInfo;.getSSID:',
                 'BluetoothAdapter;.getProfileConnectionState:', 'AudioManager;.adjustStreamVolume:',
                 'android.bluetooth.adapter.action.REQUEST_ENABLE', 'Activity;.startActivityForResult:'):
        assert call in controls, call
    for call in ('.startScan:', '.getScanResults:', '.requestLocationUpdates:', '.getLastKnownLocation:',
                 '.getBondedDevices:', '.startDiscovery:', '.getSharedPreferences:'):
        assert call not in controls, call
    print("Packaged system controls: manifest, routes, status readings and permission flow OK")
