import android.app.Activity;
import android.graphics.*;
import android.os.*;
import android.view.*;
import app.lawnchair.studio.*;
import app.lawnchair.personal.*;
import java.util.List;

public class CheckPerformance {
    static final StudioFrames clock = new StudioFrames();
    static final ArtRenderer renderer = ArtRenderer.INSTANCE;
    static final Activity ctx = new Activity();
    static final View root = new View(ctx);
    static final Scene scene = new Scene(1080,2400,0,List.of());
    static final Design design = new Design();

    static Canvas frame(Scene snapshot, float elapsed, Pulse pulse, boolean hardware) {
        Canvas canvas = new Canvas();
        canvas.accel = hardware;
        LiveBackdrop.begin(root,canvas);
        LiveBackdrop.tint(0x44223344);
        LiveBackdrop.art(renderer, canvas, snapshot, design, elapsed, pulse, clock.frame);
        LiveBackdrop.end(canvas);
        assert canvas.trace.size()==2 && canvas.trace.get(1).equals("tint44223344") : canvas.trace;
        assert canvas.depth==0;
        return canvas;
    }

    static int ticks(int initial, int duration, int down) {
        int before = renderer.calls;
        for (int i=0; i<duration; ++i) {
            // Simulate unrelated invalidations at 120 Hz.
            SystemClock.now=initial+(long)i*1000/120;
            long sample=clock.sample(design,down);
            frame(scene,sample/1000f,null,true);
        }
        return renderer.calls-before;
    }

    public static void main(String[] args) {
        PowerManager power = new PowerManager();
        assert StudioFrames.visible(root,power);
        power.interactive=false;
        assert !StudioFrames.visible(root,power);
        power.interactive=true; power.save=true;
        assert !StudioFrames.visible(root,power);
        power.save=false; root.shown=false;
        assert !StudioFrames.visible(root,power);
        root.shown=true; root.attached=false;
        assert !StudioFrames.visible(root,power);
        root.attached=true; root.alpha=0f;
        assert !StudioFrames.visible(root,null);
        root.alpha=1f;
        assert StudioFrames.visible(root,null);
        assert clock.press(new MotionEvent(100,0));
        for (int i=0;i<300;i++) {
            SystemClock.now=100+i*14;
            assert !clock.press(new MotionEvent(100,2));
        }
        for (int action : new int[]{5,6,1,3,0}) assert !clock.press(new MotionEvent(100,action));
        assert clock.press(new MotionEvent(5000,0));
        assert !clock.press(new MotionEvent(5000,1));
        SystemClock.now=5000;
        assert clock.sample(design,5000)==5000;
        SystemClock.now=6249;
        assert clock.sample(design,5000)==6249;
        SystemClock.now=6251;
        assert clock.sample(design,5000)==6251;
        clock.post(root,()->{});
        assert root.delay>25;
        SystemClock.now+=root.delay+2;
        clock.post(root,()->{});
        assert root.delay>25 : "expired pre-draw must not schedule a redundant next-vsync tick";
        clock.reset();
        System.out.println("PASS down, hold, 300 moves, second pointer, release, cancel, new press, pulse end and power gates");

        Build.VERSION.SDK_INT=26;
        assert frame(scene,1,null,true).nodes.isEmpty();
        Build.VERSION.SDK_INT=29;
        int idle=ticks(10000,120,-2000), active=ticks(12000,120,12000);
        assert idle>=20 && idle<=26 && active>idle && active<=61;
        design.art=Art.SPLATS;
        int heavy=ticks(14000,120,-2000);
        SplatRenderer.moving=true;
        int tilt=ticks(16000,120,-2000);
        SplatRenderer.moving=false;
        assert heavy>=18 && heavy<idle && tilt>heavy && tilt<=36;
        System.out.printf("PASS 120 unrelated draws/s, records per second idle=%d touch=%d 3D=%d tilt=%d%n",
                idle,active,heavy,tilt);
        clock.reset();
        RenderNode raw=frame(scene,2,null,true).nodes.get(0);
        assert raw==frame(scene,2,null,true).nodes.get(0) && raw.recordings==1;
        frame(scene,2,new Pulse(),true);
        assert raw.recordings==2;
        frame(scene,2,null,true);
        assert raw.recordings==3;
        frame(new Scene(1080,2400,1,List.of()),2,null,true);
        assert raw.recordings==4;
        raw.discardDisplayList();
        frame(scene,2,null,true);
        assert raw.recordings==5;
        assert frame(scene,2,null,false).nodes.isEmpty();

        Build.VERSION.SDK_INT=34;
        var prefs=ctx.prefs.data;
        prefs.put("home",2);prefs.put("dock",2);prefs.put("folders",2);
        LiveBackdrop.refresh();
        View dock=new View(ctx),popup=new View(ctx);
        dock.root=root;
        Canvas home=frame(scene,3,null,true);
        RenderNode blur=home.nodes.get(0);
        RenderNode image=blur.draw.nodes.get(0);
        assert image.recordings==1;
        for(int i=0;i<5;i++) {
            Canvas again=frame(scene,3,null,true);
            LiveBackdrop.overlay(dock,again,"dock",new Path());
            LiveBackdrop.popup(root,popup,again,"folders",new Path());
            assert again.nodes.size()==3 && again.depth==0 && image.recordings==1;
            for(RenderNode node:again.nodes) assert node==blur;
        }
        frame(scene,3.1f,null,true);
        assert image.recordings==2 && blur.recordings==1;
        clock.reset();
        frame(scene,3.1f,null,true);
        assert image.recordings==3;
        LiveBackdrop.refresh();
        assert !image.hasDisplayList();
        assert frame(scene,3.1f,null,true).nodes.get(0)!=blur;
        System.out.println("PASS cache invalidation, immediate touches, direct, Gaussian home, dock, popup and software");
    }
}
