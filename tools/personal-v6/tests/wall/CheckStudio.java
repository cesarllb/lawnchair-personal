package app.lawnchair.personal;

import android.graphics.*;
import app.lawnchair.studio.*;
import java.util.Arrays;
import java.util.List;

class CheckStudio {
    static final List<Target> home = List.of(new Target(1, Kind.ICON, new RectF(30, 30, 56, 56)),
            new Target(2, Kind.WIDGET, new RectF(178, 155, 312, 132)),
            new Target(3, Kind.FOLDER, new RectF(240, 480, 148, 160)));
    static final Design live = new Design(Motion.DYNAMIC, 70, 72, 86, 65, true);
    static final Design still = new Design(Motion.STATIC, 20, 42, 82, 85, true);

    static int hash(Canvas c) {
        return Arrays.hashCode(((java.awt.image.DataBufferInt)c.image.getRaster().getDataBuffer()).getData());
    }

    static Canvas frame(FlowArt f, float t, float progress, int w, int h) {
        int builds = Path.builds + LinearGradient.builds;
        Canvas c = new Canvas(w, h);
        f.draw(c, t, progress, 100, 200);
        assert Path.builds + LinearGradient.builds == builds;
        assert c.saves == 0 && c.calls >= 6 && c.calls <= 12;
        return c;
    }

    static void ornaments() {
        Scene scene = new Scene(home);
        StudioStore store = StudioStore.INSTANCE;
        DecorRenderer renderer = DecorRenderer.INSTANCE;
        for (int i = 0; i < 500; i++) PreviewOrnaments.draw(null, null, scene, live, i);
        assert store.reads == 3 && renderer.calls == 1000 && renderer.time == 499;
        PreviewOrnaments.draw(null, null, new Scene(home), still, 12);
        assert store.reads == 6 && renderer.time == 0 && renderer.calls == 1002;
        PreviewOrnaments.draw(null, null, scene, live, 0);
        store.empty = true;
        PreviewOrnaments.invalidate();
        PreviewOrnaments.draw(null, null, scene, live, 1);
        assert store.reads == 12 && renderer.calls == 1004;
    }

    public static void main(String[] args) throws Exception {
        ornaments();
        assert FlowCollection.ALL.length == 9;
        assert FlowCollection.selected(still) == -1;
        assert FlowCollection.ALL[0].design.equals(new Design(Art.FLOW,42,-12407849,31,65,38,Motion.INTERACTIVE,true,66));
        assert FlowCollection.ALL[1].design.equals(new Design(Art.FLOW,15,-1214373,16,88,0,Motion.STATIC,true,74));
        assert FlowCollection.ALL[2].design.equals(new Design(Art.FLOW,6,-7110150,74,63,23,Motion.DYNAMIC,true,75));
        for (int i = 0; i < FlowCollection.ALL.length; ++i) {
            Design d = FlowCollection.ALL[i].design;
            assert FlowCollection.selected(d) == i;
            Design edit = new Design(Art.FLOW,d.getSeed(),0xff30685f,45,28,15,Motion.STATIC,false,20);
            assert !edit.equals(d);
            assert FlowCollection.selected(edit) == i;
            assert FlowCollection.ALL[i].name.equals(FlowCollection.nameOf(edit));
            assert FlowCollection.withSettings(edit) == edit;
            // The headless test enum only includes FLOW. A different art with the same seed
            // must not keep the Flow badge, and adopting Flow must preserve every setting.
            Design other = new Design(null,d.getSeed(),0xff30685f,45,28,15,Motion.STATIC,false,20);
            assert FlowCollection.nameOf(other) == null;
            assert FlowCollection.withSettings(other).equals(edit);
            Design shuffled = new Design(Art.FLOW,0x03000456,0xff30685f,45,28,15,Motion.STATIC,false,20);
            assert FlowCollection.nameOf(shuffled) == null;
            for (int w : new int[]{360,780}) {
                FlowArt art = new FlowArt(w,1140-w,205,.8f,d,home);
                int initial = hash(frame(art,0,-1,w,1140-w));
                assert (initial != hash(frame(art,1.6f,.25f,w,1140-w))) == (d.getMotion() != Motion.STATIC);
                assert initial == hash(frame(art,0,-1,w,1140-w));
            }
        }
        System.out.println("9 native Flow presets: original LC1 values, selection, orientation and motion OK");
        for (int w : new int[]{360,780}) {
            int h = 1140 - w;
            for (Design design : new Design[]{still, live, new Design(Motion.INTERACTIVE,100,100,100,100,false),
                    new Design(Motion.DYNAMIC,0,0,100,0,true)}) {
                FlowArt f = new FlowArt(w,h,200,.8f,design,home);
                Canvas c = frame(f,0,-1,w,h);
                int signature = hash(c);
                assert signature != hash(new Canvas(w,h));
                assert signature == hash(frame(f,0,-1,w,h));
                boolean moving = design.getMotion()!=Motion.STATIC && design.getMovement()>0;
                assert (signature != hash(frame(f,5,-1,w,h))) == moving;
                assert (signature != hash(frame(f,0,.25f,w,h))) == moving;
                assert signature != hash(frame(new FlowArt(w,h,200,.8f,design,List.of()),0,-1,w,h));
                assert signature != hash(frame(new FlowArt(w,h,200,2,design,home),0,-1,w,h));
                if (args.length == 1 && w==360 && design == live) {
                    javax.imageio.ImageIO.write(c.image,"png",new java.io.File(args[0]));
                }
            }
            for (int n : new int[]{8, 31, 119, 326}) {
                StudioDust dust = new StudioDust(w,h,n,.81f,1,.73f,.4f,0xffe2ceff);
                Canvas a = new Canvas(w,h), b = new Canvas(w,h);
                dust.draw(a,0);
                dust.draw(b,1);
                assert a.saves==0 && a.stars==n && a.calls==8 && hash(a)!=hash(b);
            }
        }
        System.out.println("Flow, stars and preview cache OK (2 orientations, static, touch, dynamic and zero motion)");
    }
}
