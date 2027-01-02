"""Exercise the real widget recovery helper. Pass an APK to also check DEX wiring."""
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
import tempfile
import zipfile


def test_java(tmp):
    source = Path(__file__).resolve().parents[2] / 'home/java/app/lawnchair/personal/WidgetUpdates.java'
    (tmp / 'View.java').write_text('package android.view; public class View { public static final int VISIBLE=0; }')
    (tmp / 'SystemClock.java').write_text('''package android.os;
public class SystemClock {
    public static long now;
    public static long uptimeMillis() { return now; }
}''')
    (tmp / 'AppWidgetHostView.java').write_text('''package android.appwidget;
import static android.os.SystemClock.now;
public class AppWidgetHostView extends android.view.View {
    public int id=7, visibility=0;
    public boolean attached=true;
    public Runnable callback;
    public long due;
    public int getAppWidgetId() { return id; }
    public boolean isAttachedToWindow() { return attached; }
    public int getWindowVisibility() { return visibility; }
    public boolean postDelayed(Runnable task,long delay) {
        assert callback==null && attached && visibility==0 && delay>=0;
        callback=task;
        due=now+delay;
        return true;
    }
    public boolean removeCallbacks(Runnable task) {
        assert callback==task;
        callback=null;
        return true;
    }
    public void advance(long ms) {
        now+=ms;
        if (callback!=null && due<=now) {
            Runnable task=callback;
            callback=null;
            task.run();
            assert callback==null;
        }
    }
}''')
    (tmp / 'Probe.java').write_text('''
import static android.os.SystemClock.now;
import app.lawnchair.personal.WidgetUpdates;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

public class Probe extends android.appwidget.AppWidgetHostView implements WidgetUpdates.Target {
    final WidgetUpdates updates=new WidgetUpdates(this);
    final List<String> delivered=new ArrayList<>();
    long until;
    String latest;
    boolean deferred;
    void begin() {
        until=now+1000;
        updates.extend(until);
    }
    void receive(String content) {
        latest=content;
        deferred=now<until;
        if(deferred) updates.pending(until);
        else { updates.cancel(); delivered.add(content); }
    }
    public void endDeferringUpdates() {
        updates.cancel();
        until=0;
        if(deferred) receive(latest);
    }
    void transitions() {
        begin();
        assert callback==null;
        receive("old track");
        advance(700);
        receive("new track");
        advance(299);
        assert delivered.isEmpty();
        advance(1); // no animation completion or further provider updates
        assert delivered.equals(Arrays.asList("new track"));
        endDeferringUpdates();
        begin();
        receive("paused");
        endDeferringUpdates();
        advance(2000);
        assert delivered.equals(Arrays.asList("new track","paused")) && callback==null;

        begin();
        receive("cover");
        advance(800);
        begin();
        receive(null); // explicit reset supersedes pending cover
        advance(200);
        assert delivered.size()==2;
        advance(800);
        assert delivered.size()==3 && delivered.get(2)==null;

        begin();
        receive("stale");
        now+=1001; // a newer direct update wins before the posted callback runs
        receive("direct");
        advance(0);
        assert delivered.size()==4 && callback==null;
        begin();
        receive("detached");
        attached=false;
        updates.pause();
        advance(1500);
        assert delivered.size()==4 && callback==null;
        attached=true;
        visibility=4;
        updates.resume();
        assert callback==null;
        visibility=0;
        updates.resume();
        updates.resume();
        advance(0);
        assert delivered.size()==5 && delivered.get(4).equals("detached");
        begin();
        receive("wrong binding");
        id++;
        advance(1000);
        assert delivered.size()==5;
        updates.cancel();
        assert callback==null;
    }

    static class Holder implements WidgetUpdates.Listener {
        final AtomicInteger flags=new AtomicInteger(15);
        final Queue<Runnable> worker=new ArrayDeque<>();
        int starts, stops;
        public boolean wantsWidgetUpdates(int value) { return (value&14)==14; }
        public void startListening() { flags.getAndUpdate(v -> v|1); starts++; }
        public void stopListening() { flags.getAndUpdate(v -> v&~1); stops++; }
        void state(int lifecycle, boolean fixed) {
            int value=flags.updateAndGet(v -> (v&1)|lifecycle);
            if(fixed) WidgetUpdates.reconcile(worker::add,flags,this);
            else if((value&1)==0 && wantsWidgetUpdates(value)) worker.add(this::startListening);
            else if((value&1)!=0 && (value&4)==0) worker.add(this::stopListening);
        }
        void drain() { while(!worker.isEmpty()) worker.remove().run(); }
        void backgroundAndReturn(boolean fixed) {
            for(int value:new int[]{6,2,6,14}) state(value,fixed);
            drain();
        }
    }
    public static void main(String[] args) {
        new Probe().transitions();
        Holder legacy=new Holder();
        legacy.backgroundAndReturn(false);
        assert legacy.flags.get()==14; // resumed but no longer listening
        Holder h=new Holder();
        h.backgroundAndReturn(true);
        assert h.flags.get()==15 && h.stops==0 && h.starts==0;
        h.state(2,true); h.drain();
        assert h.stops==1 && h.flags.get()==2;
        h.state(6,true); h.drain();
        assert h.starts==0;
        h.state(14,true); h.state(14,true); h.drain();
        assert h.flags.get()==15 && h.starts==1;
        h.state(12,true); h.drain();
        assert h.flags.get()==13 && h.stops==1;
        System.out.println("Widget expiry, null reset, latest update, reattach and listener races OK");
    }
}''')
    subprocess.run(['javac', '-d', tmp, source, *tmp.glob('*.java')], check=True)
    subprocess.run(['java', '-ea', '-cp', tmp, 'Probe'], check=True)


def test_dex(tmp, apk):
    tool = shutil.which('dexdump') or Path(os.environ['ANDROID_HOME']) / 'build-tools/37.0.0/dexdump'

    def dump(index):
        dex = apk.extract(f'classes{index}.dex', tmp)
        return subprocess.check_output([tool, '-d', dex], encoding='utf-8', errors='replace')

    native, helpers = dump(10), dump(25)

    def method(name, *steps):
        i = native.index('com.android.launcher3.widget.Launcher' + name + ':(')
        body = native[i:native.index('      catches ', i)]
        for step in steps:
            assert step in body, (name, step)
            body = body.split(step, 1)[1]

    host = 'AppWidgetHostView.'
    method(host+'updateAppWidget', '.mLastRemoteViews:', '.isDeferringUpdates:', 'if-eqz',
           'WidgetUpdates;.pending:(J)V', 'return-void', 'WidgetUpdates;.cancel:', 'invoke-super')
    method(host+'beginDeferringUpdates', '.mDeferUpdatesUntilMillis:', 'WidgetUpdates;.extend:')
    method(host+'endDeferringUpdates', 'WidgetUpdates;.cancel:', '.mReapplyOnResumeUpdates:', '.updateAppWidget:')
    method(host+'onAttachedToWindow', 'WidgetUpdates;.resume:')
    method(host+'onDetachedFromWindow', 'WidgetUpdates;.pause:')
    method(host+'onWindowVisibilityChanged', 'WidgetUpdates;.resume:', 'WidgetUpdates;.pause:')
    method(host+'setAppWidget', 'WidgetUpdates;.cancel:', '.mLastRemoteViews:', '.mReapplyOnResumeUpdates:', 'invoke-super')
    method('WidgetHolder.setShouldListenFlag', '.updateAndGet:', '.getWidgetHolderExecutor:', 'WidgetUpdates;.reconcile:')
    method('WidgetHolder.wantsWidgetUpdates', '.shouldListen:')
    links = set(re.findall(r'invoke-\w+ .*?Lapp/lawnchair/personal/WidgetUpdates;\.([^ ]+)', native))
    assert len(links) == 7
    for link in links:
        assert 'app.lawnchair.personal.WidgetUpdates.' + link in helpers, link
    print('Widget recovery hooks and links verified in DEX 10 and 25')


if __name__ == '__main__':
    with tempfile.TemporaryDirectory() as folder:
        test_java(Path(folder))
        if len(sys.argv) > 1:
            with zipfile.ZipFile(sys.argv[1]) as apk:
                test_dex(Path(folder), apk)
