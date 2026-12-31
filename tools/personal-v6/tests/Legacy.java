import android.app.Activity;
import android.graphics.*;
import android.view.View;
import android.os.Build;
import app.lawnchair.personal.LiveBackdrop;
import app.lawnchair.studio.*;
import java.util.*;
public class Legacy {
 public static void main(String[] args){
  for (int sdk: new int[]{26,30}) {
   Build.VERSION.SDK_INT=sdk;
   Activity c=new Activity(); c.prefs.data.put("home",2);c.prefs.data.put("dock",2);
   View root=new View(c);Canvas canvas=new Canvas();
   LiveBackdrop.resume(c);LiveBackdrop.refresh();
   LiveBackdrop.begin(root,canvas);LiveBackdrop.tint(0x55123456);
   LiveBackdrop.art(ArtRenderer.INSTANCE,canvas,new Scene(10,20,0,List.of()),new Design(),0f,null);
   LiveBackdrop.end(canvas);LiveBackdrop.overlay(root,canvas,"dock",new Path());
   assert canvas.trace.equals(List.of("art","tint55123456")):canvas.trace;
   Bitmap wallpaper=new Bitmap();assert LiveBackdrop.preview(c,wallpaper)==wallpaper;
   LiveBackdrop.sourceResult(true,20);assert c.window.radius==-1;
   assert LiveBackdrop.resume(c) && !LiveBackdrop.resume(c);
   System.out.println("PASS API "+sdk+" without RenderNode and RenderEffect classes");
  }
 }
}
