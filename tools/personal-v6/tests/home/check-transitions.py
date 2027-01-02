"""Run the actual idle loader and transition guard against a deterministic UI queue."""
from pathlib import Path
import os, shutil, subprocess, sys, tempfile, zipfile

kit = Path(__file__).resolve().parents[2]
src = "java/app/lawnchair/personal"
with tempfile.TemporaryDirectory() as tmp:
    root = Path(tmp)

    def stub(name, code):
        pkg, _, cls = name.rpartition('.')
        path = root / (cls + '.java')
        path.write_text(f"package {pkg}; public " + code)

    stub('android.animation.AnimatorListenerAdapter', '''class AnimatorListenerAdapter {
        public void onAnimationStart(Animator a){}
        public void onAnimationCancel(Animator a){}
        public void onAnimationEnd(Animator a){}
    }''')
    stub('android.animation.Animator', '''class Animator {
        public AnimatorListenerAdapter callback;
        public void addListener(AnimatorListenerAdapter a){callback=a;}
    }''')
    stub('android.os.SystemClock', '''class SystemClock {
        public static long now;
        public static long uptimeMillis(){return now;}
    }''')
    stub('android.os.MessageQueue', '''class MessageQueue {
        public interface IdleHandler { boolean queueIdle(); }
        public IdleHandler idle;
        public void addIdleHandler(IdleHandler h){assert idle==null;idle=h;}
        public void pump(){IdleHandler h=idle;idle=null;assert !h.queueIdle();}
    }''')
    stub('android.os.Looper', '''class Looper {
        static MessageQueue queue=new MessageQueue();
        public static MessageQueue myQueue(){return queue;}
    }''')
    stub('android.view.View', '''class View {
        public View root=this;
        public boolean attached=true, focus=true;
        public int invalidations;
        public java.util.List<Runnable> pending=new java.util.ArrayList<>();
        public View getRootView(){return root;}
        public boolean isAttachedToWindow(){return attached;}
        public void postInvalidateOnAnimation(){invalidations++;}
        public boolean isShown(){return attached;}
        public boolean hasWindowFocus(){return focus;}
        public void removeCallbacks(Runnable r){pending.remove(r);}
        public void postDelayed(Runnable r,long delay){assert delay>0; pending.add(r);}
        public void tick(){pending.remove(0).run();}
    }''')
    stub('android.view.Window', '''class Window {
        public View decor=new View();
        public View peekDecorView(){return decor;}
    }''')
    stub('android.app.Activity', '''class Activity {
        public android.view.Window window=new android.view.Window();
        public boolean dead;
        public android.view.Window getWindow(){return window;}
        public boolean isDestroyed(){return dead;}
        public boolean isFinishing(){return false;}
    }''')
    stub('com.android.launcher3.util.ViewCache', '''class ViewCache {
        public int size;
        public boolean warmFolderIcon(int layout,android.app.Activity home,int count){
            assert layout==42;
            if(size!=count)return false;
            size++;return true;
        }
    }''')
    stub('app.lawnchair.personal.Probe', '''class Probe {
        public static void main(String[] args){
            android.app.Activity home=new android.app.Activity();
            android.view.View w=home.window.decor, folder=new android.view.View();
            android.animation.Animator a=new android.animation.Animator(),b=new android.animation.Animator();
            folder.root=w;
            TransitionFrames.watch(folder,a);TransitionFrames.watch(folder,b);
            assert !TransitionFrames.busy(w);
            a.callback.onAnimationStart(a);
            b.callback.onAnimationStart(b);
            assert TransitionFrames.busy(w);
            assert !TransitionFrames.busy(new android.view.View());
            folder.root=folder; // detached before closeComplete
            b.callback.onAnimationCancel(b);b.callback.onAnimationEnd(b);
            assert TransitionFrames.busy(w);
            TransitionFrames.drawer(home,.6f);
            a.callback.onAnimationEnd(a);
            assert TransitionFrames.busy(w);
            for(int i=0;i<200;i++){
                TransitionFrames.drawer(home,i%2==0?.4f:.7f);
                assert w.pending.size()==1;
            }
            TransitionFrames.drawer(home,1f);
            assert !TransitionFrames.busy(w)&&w.pending.isEmpty();
            TransitionFrames.drawer(home,.3f);
            TransitionFrames.drawer(home,0);
            assert !TransitionFrames.busy(w)&&w.pending.isEmpty();
            TransitionFrames.drawer(home,.22f);
            android.os.SystemClock.now=180;TransitionFrames.drawer(home,.17f);
            android.os.SystemClock.now=250;w.tick();assert TransitionFrames.busy(w);
            android.os.SystemClock.now=430;w.tick();assert !TransitionFrames.busy(w);
            assert w.invalidations==4;
            for(int n=1;n<50;n++)assert FolderWarmup.capacity(n)==Math.max(n,Math.min(32,2*n));
            com.android.launcher3.util.ViewCache cache=new com.android.launcher3.util.ViewCache();
            FolderWarmup.schedule(home,cache,42,16);
            for(int i=0;i<9;i++){
                w.tick();assert cache.size==i;
                android.os.Looper.myQueue().pump();assert cache.size==i+1;
            }
            assert w.pending.isEmpty();
            cache.size=0;FolderWarmup.schedule(home,cache,42,4);
            w.tick();android.os.Looper.myQueue().pump();cache.size=0;
            w.tick();android.os.Looper.myQueue().pump();assert cache.size==0&&w.pending.isEmpty();
            FolderWarmup.schedule(home,cache,42,4);
            w.focus=false;w.tick();android.os.Looper.myQueue().pump();
            assert cache.size==0&&w.pending.isEmpty();
            System.out.println("PASS folder/drawer overlap, reversal, cancellation, timeout, idle quota and reuse");
        }
    }''')
    subprocess.run(['javac','--release','8','-Xlint:-options','-d',root,*root.glob('*.java'),
                    kit/'ui'/src/'TransitionFrames.java',kit/'folders'/src/'FolderWarmup.java'],check=True)
    subprocess.run(['java','-ea','-cp',root,'app.lawnchair.personal.Probe'],check=True)
    if len(sys.argv) > 1:
        tool=shutil.which('dexdump') or Path(os.environ['ANDROID_HOME'])/'build-tools/37.0.0/dexdump'
        with zipfile.ZipFile(sys.argv[1]) as apk:
            for index,checks in {
                4:[('ViewCache.warmFolderIcon', '.mCurrentSize:', '.mMaxSize:', '.inflate:', '.setTag:', '.recycleView:')],
                7:[('ModelCallbacks.finishBindingItems','FolderWarmup;.capacity:', '.setCacheSize:', 'FolderWarmup;.schedule:')],
                11:[('StudioLayer.canAnimate','TransitionFrames;.busy:', '.hasWindowFocus:'),
                    ('StudioLayer.onPreDraw','.artScene:', 'TransitionFrames;.busy:', '.layoutKey:')],
                17:[('Folder.addAnimationStartListeners','TransitionFrames;.watch:', '.forEachVisibleWorkspacePage:'),
                    ('AllAppsTransitionController.setProgress','.onAllAppsTransition:', 'DrawerScene;.transition:', 'TransitionFrames;.drawer:')],
                25:[('FolderWarmup.queueIdle','.hasWindowFocus:', 'TransitionFrames;.busy:', '.warmFolderIcon:'),
                    ('FolderPopup.place','.withLayer:', '.start:'),
                    ('SplatRenderer.drawer','.drawerTime:', '.drawerProgress:', '.projectDrawer:', '.paint:')]
            }.items():
                dex=apk.extract(f'classes{index}.dex',tmp)
                code=subprocess.check_output([tool,'-d',dex],encoding='utf8',errors='replace')
                for method,*steps in checks:
                    start=code.index(method+':(')
                    end=code.index('      catches ',start)
                    for step in steps:
                        pos=code.find(step,start,end)
                        assert pos>=0,(method,step)
                        start=pos+len(step)
        print('PASS DEX 4/7/11/17/25 transition and cache hooks')
