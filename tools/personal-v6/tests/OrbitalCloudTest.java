package app.lawnchair.personal;

import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Arrays;
import javax.imageio.ImageIO;

/** Check the exact projection and mesh fed to Canvas, with an optional CPU reference image. */
public class OrbitalCloudTest {
    private static int check(OrbitalCloud cloud, float time, float amount, float tilt) {
        int n = cloud.project(time, amount, .5f, tilt, tilt*.7f);
        assert n > 700 && n*4 < 32768;
        for (int p=0; p<n; p++) {
            if (p>0) assert cloud.depthAt(p-1) >= cloud.depthAt(p)-.00030f;
            int j = p*8;
            for (int k=j; k<j+8; k++) {
                assert Float.isFinite(cloud.xy[k]);
                assert cloud.uv[k] >= 0 && cloud.uv[k] < OrbitalCloud.SIDE;
            }
            float[] v = cloud.xy;
            float det = (v[j+2]-v[j])*(v[j+7]-v[j+1]) - (v[j+3]-v[j+1])*(v[j+6]-v[j]);
            assert det>0;
            for (int t=6*p; t<6*p+6; ++t) assert cloud.indices[t] >= 4*p && cloud.indices[t] < 4*p+4;
        }
        return n;
    }

    public static void main(String[] args) throws Exception {
        int[][] dimensions = {{450,900}, {800,450}, {1,1}, {1440,3200}, {2130,2034}};
        for (int[] dims:dimensions) {
            for (int density : new int[]{0,55,100}) {
                OrbitalCloud model = new OrbitalCloud(dims[0],dims[1],73,density,206);
                int n = check(model,0,0,0);
                float[] still=Arrays.copyOf(model.xy, n*8);
                assert n==check(model,210,0,-1);
                assert Arrays.equals(still,Arrays.copyOf(model.xy, n*8));
                check(model,0,1,1);
                assert !Arrays.equals(still,Arrays.copyOf(model.xy, n*8));
                for(int frame=0; frame<15; ++frame) check(model,frame*8.1f,1,frame/7f-1);
            }
        }
        OrbitalCloud cloud = new OrbitalCloud(450,900,73,55,206);
        int n=check(cloud,0,.5f,0);
        int[] atlas = cloud.atlas();
        assert (atlas[16*OrbitalCloud.SIDE+16]>>>24)>230;
        assert atlas[0]>>>24==0;
        System.out.println("PASS: ordered, bounded, positive Gaussian footprints across 15 profiles; visible="+n);
        var source=landscape();
        var relief=new OrbitalCloud(450,900,0,55,0,source);
        assert source.fromPhoto;
        assert !WallpaperField.colors(0,0xffffff,0x112233).fromPhoto;
        int[] solid={0xff195543};
        var one=new WallpaperField(1,1,solid);
        assert (one.palette[one.tile(one.sample(2,-1,1))]&0xffffff)==0x195543;
        assert source.depth(source.sample(.1f,.05f,1))>source.depth(source.sample(.6f,.98f,1));
        check(relief,0,0,0);
        check(relief,9,1,-1);
        for (int i=0;i<51;i++) {
            int seen=relief.projectDrawer(i*.1f,.8f,i*.02f,.5f,.8f,-.45f);
            assert seen>1000;
            for (int j=0;j<seen;j++) {
                assert Float.isFinite(relief.depthAt(j));
                if (j>0) assert relief.depthAt(j-1)>=relief.depthAt(j)-.00031f;
            }
        }
        // Reproduce the drawer setting of 40/50 at rest, with no Studio preset.
        int open=relief.projectDrawer(0,.8f,1,.5f,0,0);
        float[] resting=Arrays.copyOf(relief.xy,open*8);
        assert open>700;
        relief.projectDrawer(0,.8f,.25f,.5f,0,0);
        assert !Arrays.equals(resting,Arrays.copyOf(relief.xy,open*8));
        relief.projectDrawer(0,.02f,1,.5f,0,0);
        assert !Arrays.equals(resting,Arrays.copyOf(relief.xy,open*8));
        relief.projectDrawer(0,.8f,1,.5f,-.75f,1);
        assert !Arrays.equals(resting,Arrays.copyOf(relief.xy,open*8));
        assert open==relief.projectDrawer(0,.8f,1,.5f,0,0);
        assert Arrays.equals(resting,Arrays.copyOf(relief.xy,open*8));
        System.out.println("PASS: opening, depth and tilt change drawer projection independently; visible="+open);
        if (args.length>0) {
            renderMesh(relief,open,1f,0x99191821,args[0]+"/drawer.png");
            OrbitalCloud wide=new OrbitalCloud(960,540,0,55,0,source);
            renderMesh(wide,wide.projectDrawer(0,.8f,1,.5f,0,0),1f,0,args[0]+"/drawer-wide.png");
            renderMesh(wide,wide.projectDrawer(0,.8f,1,.5f,1,-1),1f,0,args[0]+"/drawer-angle.png");
            BufferedImage original=new BufferedImage(960,540,BufferedImage.TYPE_INT_RGB);
            original.setRGB(0,0,960,540,landscapePixels(960,800),960*130,960);
            ImageIO.write(original,"png",new File(args[0]+"/original-wide.png"));
            render(cloud,0,0,args[0]+"/orbit.png");
            render(cloud,2,1,args[0]+"/tilt.png");
            render(new OrbitalCloud(960,540,73,55,206),0,0,args[0]+"/wide.png");
        }
    }

    // An original, synthetic input for the camera and colour tests.
    private static WallpaperField landscape() {
        return new WallpaperField(192,160,landscapePixels(192,160));
    }

    private static int[] landscapePixels(int w, int h) {
        int[] rgb=new int[w*h];
        for (int j=0;j<h;j++) for (int i=0;i<w;i++) {
            double x=(double)i/w,y=(double)j/h;
            int c=mix(0x534791,0xffc080,(float)Math.min(1, y*1.95));
            if (Math.hypot((x-.66)*w/h,y-.38)<.092) c=0xffedb5;
            if (y>.47+.085*Math.cos(x*6-3)) c=0xe3675a;
            if (y>.55+.09*Math.sin(x*5.7-2)) c=0xb23e61;
            if (y>.61+.087*Math.cos(x*5.4-.2)) c=0x66295a;
            if (y>.735+.086*Math.cos(x*7-5)) c=0x242247;
            rgb[j*w+i]=c;
        }
        return rgb;
    }

    private static int mix(int a, int b, float f) {
        int r=(int)((a>>16&255)*(1-f)+(b>>16&255)*f);
        int g=(int)((a>>8&255)*(1-f)+(b>>8&255)*f);
        int s=(int)((a&255)*(1-f)+(b&255)*f);
        return (r<<16)|(g<<8)|s;
    }

    private static void render(OrbitalCloud model, float time, float tilt, String path) throws Exception {
        int n=check(model,time,.5f,tilt);
        renderMesh(model,n,.85f,0,path);
    }

    private static void renderMesh(OrbitalCloud model, int n, float alpha, int tint, String path) throws Exception {
        int w=model.width,h=model.height;
        int[] pixels=new int[w*h], atlas=model.atlas();
        float[] v=model.xy;
        for(int y=0;y<h;y++) for(int x=0;x<w;x++) {
            float dx=w*.64f;
            float t=Math.max(0,Math.min(1, ((x-w*.16f)*dx+y*h)/(dx*dx+h*h)));
            pixels[y*w+x]= t<.51f ? mix(model.palette[229],model.palette[230],t/.51f)
                    : mix(model.palette[230],model.palette[231],(t-.51f)/.49f);
        }
        for(int j=0;j<8*n;j+=8) {
            float ux=v[j+2]-v[j],uy=v[j+3]-v[j+1],vx=v[j+6]-v[j],vy=v[j+7]-v[j+1];
            float det=ux*vy-uy*vx;
            float cx=v[j]+(ux+vx)/2,cy=v[j+1]+(uy+vy)/2;
            float rx=(Math.abs(ux)+Math.abs(vx))/2, ry=(Math.abs(uy)+Math.abs(vy))/2;
            for (int y=Math.max(0,(int)(cy-ry)); y<Math.min(h,cy+ry); ++y)
                for (int x=Math.max(0,(int)(cx-rx)); x<Math.min(w,cx+rx); ++x) {
                    float px=x+.5f-v[j],py=y+.5f-v[j+1];
                    float u=(px*vy-py*vx)/det, t=(py*ux-px*uy)/det;
                    if (u<0 || u>=1 || t<0 || t>=1) continue;
                    int ix=(int)(model.uv[j]+31*u), iy=(int)(model.uv[j+1]+31*t);
                    int c=atlas[iy*OrbitalCloud.SIDE+ix];
                    pixels[y*w+x]=mix(pixels[y*w+x],c,alpha*(c>>>24)/255f);
                }
        }
        if (tint!=0) for (int i=0; i<pixels.length; i++) pixels[i]=mix(pixels[i],tint,(tint>>>24)/255f);
        BufferedImage img=new BufferedImage(w,h, BufferedImage.TYPE_INT_RGB);
        img.setRGB(0,0,w,h,pixels,0,w);
        ImageIO.write(img,"png",new File(path));
    }
}
