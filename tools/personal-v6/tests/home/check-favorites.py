"""Run the address/intent policy with fake recipients. Optionally audit the signed APK."""
from pathlib import Path
import os
import shutil
import subprocess
import sys
import tempfile
import zipfile

source = Path(__file__).resolve().parents[2] / "home/java/app/lawnchair/personal"


def exercise(tmp):
    dialog = (source / 'FavoritesDialog.java').read_text()
    actions = dialog[dialog.index('    private void act('):dialog.index('    private boolean launch(')]
    java = tmp / 'Probe.java'
    java.write_text('''package app.lawnchair.personal;
import java.util.*;
class Probe {
    static final String CALL="CALL_PHONE", READ="READ_CONTACTS";
    static class WidgetSymbol {static final int CALL=13,SMS=14,CHAT=15;}
    static class PhoneNumberUtils {
        static String normalizeNumber(String n){return n.replace(" ","");}
    }
    static class Uri {
        final String value; Uri(String value){this.value=value;}
        static Uri fromParts(String scheme,String n,String unused){return new Uri(scheme+":"+n);}
        static Uri parse(String uri){return new Uri(uri);}
    }
    static class Intent {
        static final String ACTION_CALL="call",ACTION_DIAL="dial",ACTION_SENDTO="text",ACTION_VIEW="view";
        String action,uri,pkg;
        Intent(String action,Uri uri){this.action=action; this.uri=uri.value;}
        Intent setPackage(String p){pkg=p;return this;}
    }
    boolean permission, enabled, es, revoked, needsRead, failed;
    Probe direct=this;
    List<Intent> sent=new ArrayList<>();
    boolean granted(String name){return name.equals(READ)?!revoked:permission;}
    boolean isChecked(){return enabled;}
    void refresh(){needsRead=true;}
    void toast(String message){failed=true;}
    void unavailable(){failed=true;}
    boolean launch(Intent i){
        sent.add(i);
        return !i.action.equals("call")&&!"com.whatsapp".equals(i.pkg);
    }
''' + actions + '''
    void run(){
        var person=new FavoriteContact(" Ada ", "+1 2025550123", "+12025550123");
        assert person.name.equals("Ada");
        assert new FavoriteContact(" ", "1234",null).name.equals("1234");
        var set=new FavoriteContact.Unique();
        assert set.add(1,"2025550123",person.international);
        assert !set.add(1,"+12025550123",person.international);
        assert set.add(1,"+12025550124",null)&&set.add(2,"+12025550123",person.international);
        for(String bad:List.of("", "12", "*123#", "1;234", "++1234","1234567890123456","xx"))
            assert !set.add(3,bad,null);
        assert FavoriteContact.international("+0123456789","8965234")==null;
        assert FavoriteContact.international(null, person.international).equals(person.international);
        assert FavoriteContact.international(person.international, "2025550123").equals(person.international);
        permission=true; act(person,13);
        assert sent.size()==1&&sent.get(0).action.equals("dial")&&sent.get(0).uri.equals("tel:+12025550123");
        permission=false; enabled=true; act(person,13);
        assert sent.size()==2&&sent.get(1).action.equals("dial");
        permission=true; act(person,13);
        assert sent.size()==4&&sent.get(2).action.equals("call")&&sent.get(3).action.equals("dial");
        act(person,14);
        assert sent.get(4).action.equals("text")&&sent.get(4).uri.equals("smsto:+12025550123");
        act(person,15);
        assert sent.size()==7&&sent.get(5).uri.equals("https://wa.me/12025550123");
        assert sent.get(5).pkg.equals("com.whatsapp")&&sent.get(6).pkg.equals("com.whatsapp.w4b");
        assert !failed;
        act(new FavoriteContact("B", "2025550123",null),15);
        assert failed&&sent.size()==7;
        revoked=true;act(person,13);assert needsRead&&sent.size()==7;
    }
    public static void main(String[] args){new Probe().run();}
}
''')
    subprocess.run(['javac', '-d', tmp, source / 'FavoriteContact.java', java], check=True)
    subprocess.run(['java', '-ea', '-cp', tmp, 'app.lawnchair.personal.Probe'], check=True)
    print('Favorites OK: distinct numbers, consent, dial fallback, SMS, WhatsApp and revocation')


def verify(tmp, path):
    tool = shutil.which('dexdump') or Path(os.environ['ANDROID_HOME']) / 'build-tools/37.0.0/dexdump'
    with zipfile.ZipFile(path) as apk:
        dex = apk.extract('classes25.dex', tmp)
    data = subprocess.check_output([tool, '-d', dex], encoding='utf-8', errors='replace')
    def body(name):
        start = data.index('] app.lawnchair.personal.' + name + ':(')
        return data[start:data.index('      catches ', start)]
    role = body('PhoneFavorites.isDialer')
    assert 'Process;.myUserHandle:' in role and 'TelecomManager;.getDefaultDialerPackage:' in role
    show = body('PhoneFavorites.open')
    assert show.index('PhoneFavorites;.isDialer:') < show.index('FavoritesDialog;.<init>:')
    assert 'PhoneFavorites;.swipeEnabled:' in body('PhoneFavorites.showSwipe')
    assert 'PhoneFavorites;.isDialer:' in body('HoldStrip.populate')
    assert 'ContentResolver;.query:' in body('FavoritesDialog.read')
    assert 'starred=1' in body('FavoritesDialog.read')
    assert 'THREAD_POOL_EXECUTOR' in body('FavoritesDialog.refresh')
    assert 'CancellationSignal;.cancel:' in body('FavoritesDialog.onStop')
    assert 'requestPermissions:' in body('FavoritesDialog.request')
    for text in ('android.intent.action.DIAL', 'android.intent.action.CALL', 'android.intent.action.SENDTO',
                 'com.whatsapp.w4b', 'https://wa.me/'):
        assert text in body('FavoritesDialog.act')
    print('Favorites DEX OK: phone role, profile, starred-only read, cancellation and intent routing')


if __name__ == '__main__':
    with tempfile.TemporaryDirectory() as folder:
        exercise(Path(folder))
        if len(sys.argv) > 1:
            verify(Path(folder), sys.argv[1])
