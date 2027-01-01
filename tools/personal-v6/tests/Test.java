import android.app.Activity;
import android.graphics.*;
import android.view.View;
import app.lawnchair.personal.LiveBackdrop;
import app.lawnchair.studio.*;
import java.util.*;
public class Test {
 static final Scene scene=new Scene(1080,2400,0,List.of());
 static final Design style=new Design();
 static final ArtRenderer renderer=ArtRenderer.INSTANCE;
 static final Activity ctx=new Activity();
 static final View root=new View(ctx), dock=new View(ctx);
 static void log(String s){System.out.println("PASS "+s);}
 static void expect(Canvas c,String... seq){assert c.trace.equals(Arrays.asList(seq)):c.trace; assert c.depth==0;}
 static Canvas frame(boolean hw,boolean drawArt) {
   Canvas c=new Canvas(); c.accel=hw;
   LiveBackdrop.begin(root,c); LiveBackdrop.tint(0x66334455);
   if(drawArt) LiveBackdrop.art(renderer,c,scene,style,0.4f,null);
   LiveBackdrop.end(c); LiveBackdrop.overlay(dock,c,"dock",new Path());return c;
 }
 public static void main(String[] args){
   assert LiveBackdrop.sampleEdge(1)==480 && LiveBackdrop.sampleEdge(50)==96;
   for (int i=1; i<=50; i++) {
     float sigma=i*LiveBackdrop.sampleEdge(i)/760f;
     assert sigma>0 && sigma<7;
   }
   log("bounded per-pixel kernel for all 50 strengths");
   dock.x=23; dock.y=2005; dock.root=root;
   LiveBackdrop.resume(ctx);
   Canvas regular=frame(true,true);
   expect(regular,"art","tint66334455");
   assert renderer.calls==1 && RenderNode.created==0;
   log("normal + one post-art tint, no GPU layers");
   var p=ctx.prefs.data; p.put("home",2);p.put("dock",2);
   LiveBackdrop.refresh();
   expect(frame(false,true),"art","tint66334455");
   assert RenderNode.created==0;
   log("software canvas with gaussian enabled");
   style.gradient=true;
   Canvas first=frame(true,true);
   expect(first,"Studio Gaussian","tint66334455","clip","move-20,-2000","Studio Gaussian");
   RenderNode filter=first.nodes.get(0);
   RenderNode raw=filter.draw.nodes.get(0);
   assert filter==first.nodes.get(1) && filter.effect.radius>0 && filter.recordings==1;
   assert raw.recordings==1 && renderer.calls==3;
   expect(raw.draw,"art");
   log("home and dock share one recording and one blur filter; no tint inside artwork");
   root.y=11;
   Canvas second=frame(true,true);
   expect(second,"Studio Gaussian","tint66334455","clip","move-20,-1994","Studio Gaussian");
   assert filter==second.nodes.get(0) && filter.recordings==1 && raw.recordings==2 && renderer.calls==4;
   log("new frame reuses filter, updates artwork and accounts for changed root position");
   expect(frame(true,false),"tint66334455");
   assert !raw.hasDisplayList();
   log("no art clears stale recording and still draws tint once");
   p.put("dock_radius",32); LiveBackdrop.refresh();
   Canvas alt=frame(true,true); RenderNode main=alt.nodes.get(0), section=alt.nodes.get(1);
   assert main!=section && main.draw.nodes.get(0)==section.draw.nodes.get(0);
   assert renderer.calls==5 && section.effect.radius!=main.effect.radius;
   log("different strengths, same raw recording");
   p.put("home",0);LiveBackdrop.refresh();
   assert !main.draw.nodes.get(0).hasDisplayList();
   expect(frame(true,true),"Studio artwork","tint66334455","clip","move-20,-1994","Studio Gaussian");
   log("dock only gaussian + refresh");
   Canvas isolated=new Canvas();
   LiveBackdrop.overlay(new View(ctx),isolated,"dock",new Path());LiveBackdrop.overlay(root,isolated,"home",null);
   expect(isolated);
   log("no home duplicate and no cross-window bleed");
   // No home effect yet. The launcher must leave the pre-existing window radius alone.
   LiveBackdrop.sourceResult(true,20);
   assert ctx.window.radius==-1;
   assert LiveBackdrop.resume(ctx) && !LiveBackdrop.resume(ctx);
   p.put("home",2);
   LiveBackdrop.sourceResult(true,32);assert ctx.window.radius==-1;
   LiveBackdrop.sourceResult(true,20);assert ctx.window.radius==60;
   LiveBackdrop.sourceResult(false,20);assert ctx.window.radius==0;
   assert LiveBackdrop.resume(ctx) && !LiveBackdrop.resume(ctx);
   LiveBackdrop.sourceResult(true,20);assert ctx.window.radius==60;
   p.put("home",0);ctx.wm.enabled=false;assert LiveBackdrop.resume(ctx) && ctx.window.radius==0;
   assert !LiveBackdrop.resume(ctx);
   log("source failure retries once per resume, matches home radius, clears fallback on success or mode change");
   Bitmap b=LiveBackdrop.preview(ctx,null);assert b.getHeight()==600 && b.getWidth()==270;
   StudioStore.INSTANCE.style.art=Art.OFF;
   assert LiveBackdrop.preview(ctx,b)==b;
   log("preview scales and respects disabled Studio");
   p.clear();
   p.put("drawer",2); p.put("drawer_3d",1);
   LiveBackdrop.refresh();
   int allocated=RenderNode.created;
   expect(frame(true,true),"art","tint66334455");
   assert allocated==RenderNode.created;
   p.put("drawer_3d",0);
   LiveBackdrop.refresh();
   expect(frame(true,true),"Studio artwork","tint66334455");
   assert allocated<RenderNode.created;
   log("3D drawer skips desktop recordings and the 2D opt-out restores them");
 }
}
