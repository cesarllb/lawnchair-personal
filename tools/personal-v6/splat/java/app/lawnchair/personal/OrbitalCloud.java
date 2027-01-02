package app.lawnchair.personal;

import java.util.Random;

/**
 * A procedural 3D Gaussian scene. Each record contains a world-space centre,
 * the six independent entries of a symmetric covariance, and a material.
 * The rendering loop has no Android dependency or per-frame object allocation.
 */
final class OrbitalCloud {
    static final int TILE = 32, SIDE = 16 * TILE;
    private static final int STRIDE = 10;
    private static final double TAU = 2 * Math.PI;
    private static final float EXTENT = 3.1f;
    private final float[] cloud;
    private final float[] ellipses;
    private final int[] order, scratch, counts = new int[256];
    private final short[] depth;
    final float[] xy, uv;
    final short[] indices;
    private int size, background;
    private final float roll, inclination;
    final int width, height, seed, density;
    final int[] palette = new int[256];
    private final Random rng;
    final WallpaperField field;

    OrbitalCloud(int width, int height, int seed, int density, float hue) {
        this(width, height, seed, density, hue, null);
    }

    OrbitalCloud(int width, int height, int seed, int density, float hue, WallpaperField field) {
        this.field = field;
        this.width = width;
        this.height = height;
        this.seed = seed;
        this.density = density;
        rng = new Random(seed * 104729L + 15485863L);
        roll = -.36f + (rng.nextFloat() - .5f) * .24f;
        inclination = .32f + .11f * rng.nextFloat();
        int rows = 23 + density * 19 / 100;
        int count = 1150 + 24*density;
        int cols = Math.max(1, (int)Math.sqrt((double)count*width/height));
        int lines = Math.max(1, count/cols);
        int capacity = field == null ? 2 * rows * rows + 2600 : cols*lines;
        cloud = new float[STRIDE * capacity];
        ellipses = new float[7 * capacity];
        order = new int[capacity];
        scratch = new int[capacity];
        depth = new short[capacity];
        xy = new float[8 * capacity];
        uv = new float[8 * capacity];
        indices = new short[6 * capacity];
        for (int i = 0; i < capacity; ++i) {
            int t = 6 * i, j = 4 * i;
            indices[t] = (short) j;
            indices[t+1] = (short) (j+1);
            indices[t+2] = (short) (j+2);
            indices[t+3] = (short) j;
            indices[t+4] = (short) (j+2);
            indices[t+5] = (short) (j+3);
        }
        if (field != null) {
            relief(cols, lines);
            // Wallpaper parallax translates the camera parallel to the image.
            // The depth order is invariant under this motion, even during a
            // drawer swipe. Sort the complete field once and cull in that order.
            for (int p = 0; p < size; p++) {
                depth[p] = depthKey(6f + cloud[p*STRIDE+2]);
                scratch[p] = p;
            }
            sortPass(size, scratch, order, 0);
            sortPass(size, order, scratch, 8);
            return;
        }
        colors(hue);
        sky();
        background = size;
        sphere(0, 0, 0, 1, rows, false);
        rings();
        sphere(1.47, -.76, .67, .171, 11, true);
        sphere(-1.26, 1.23, -.64, .083, 8, true);
    }

    // Back-project a regular grid into a perspective camera at rest. A small
    // overscan and edge clamping prevent holes at the screen boundary.
    private void relief(int cols, int lines) {
        System.arraycopy(field.palette, 0, palette, 0, field.palette.length);
        float aspect = (float)width/height;
        for (int i=0; i<3; i++) {
            palette[229+i] = 0xff000000 | palette[field.tile(field.sample(.5f,i*.5f,aspect))];
        }
        double focal = Math.max(width,height)*1.4;
        for (int j=0; j<lines; ++j) for (int i=0; i<cols; ++i) {
            float u = ((i+.5f+((j&1)-.5f)*.45f)/cols-.5f)*1.19f+.5f;
            float v = ((j+.5f)/lines-.5f)*1.19f+.5f;
            int at = field.sample(u,v,aspect);
            double z = field.depth(at);
            double k = (6+z)/focal;
            double x = (u-.5)*width*k, y = (v-.5)*height*k;
            double sx = width*1.19*k/cols, sy = height*1.19*k/lines;
            add(x,y,z,1,0,0,0,1,0, .66*sx,.65*sy,.19*(sx+sy), field.tile(at));
        }
    }

    private static int mix(int a, int b, float t) {
        float u = 1f-t;
        int r = (int) ((a >> 16 & 255)*u + (b >> 16 & 255)*t);
        int g = (int) ((a >> 8 & 255)*u + (b >> 8 & 255)*t);
        int v = (int) ((a & 255)*u + (b & 255)*t);
        return (r << 16) | (g << 8) | v;
    }

    private static int hue(float h) {
        float v = ((h % 360 + 360) % 360) / 60f;
        int[] cycle = {0xff0000,0xffff00,0x00ff00,0x00ffff,0x0000ff,0xff00ff,0xff0000};
        int step = Math.min(5, (int)v);
        return mix(cycle[step], cycle[step+1], v-step);
    }

    private void colors(float h) {
        int primary = mix(hue(h), 0xf6f8ff, .30f);
        int dusk = mix(hue(h + 63), 0xffadbf, .40f);
        int pearl = mix(hue(h+163), 0xffedcc, .72f);
        int shadow = mix(0x0b1027, hue(h+32), .09f);
        int[] mid = {primary, mix(primary, dusk, .45f), dusk, mix(dusk,pearl,.65f), 0xb1bdde};
        for (int band=0; band<5; band++) {
            for (int shade=0; shade<32; shade++) {
                float s = shade/31f;
                int col = s < .60f ? mix(shadow, mid[band], s/.60f)
                        : mix(mid[band], band == 4 ? 0xf5f3ff : 0xfff3dd, (s-.6f)/.4f);
                palette[band*32+shade] = 0xf0000000 | col;
            }
        }
        for (int i=0; i<32; i++) {
            float t=i/31f;
            int ring = t < .5f ? mix(shadow, pearl, t*2) : mix(pearl, 0xfff3e1, 2*t-1);
            palette[160+i] = 0xe7000000 | ring;
            palette[192+i] = ((55 + i*6)<<24) | mix(primary, 0xfffafa, t);
        }
        palette[224] = 0x2a000000 | primary;
        palette[225] = 0x1d000000 | dusk;
        palette[226] = 0x26000000 | pearl;
        palette[227] = 0x57000000 | pearl;
        palette[228] = 0x76000000 | primary;
        palette[229] = 0xff000000 | mix(0x030518, hue(h+26), .038f);
        palette[230] = 0xff000000 | mix(0x100e2a, hue(h-8), .17f);
        palette[231] = 0xff000000 | mix(0x08061a, hue(h+70), .055f);
    }

    /** Pre-coloured RGBA kernels avoid a draw and shader change for each splat. */
    int[] atlas() {
        int[] pixels = new int[SIDE*SIDE];
        for (int y=0; y<TILE; ++y) for (int x=0; x<TILE; ++x) {
            double dx = EXTENT*(2.0*x/(TILE-1)-1), dy = EXTENT*(2.0*y/(TILE-1)-1);
            double falloff = Math.exp(-.5*(dx*dx+dy*dy));
            if (x==0 || y==0 || x==TILE-1 || y==TILE-1) falloff=0;
            for (int k=0; k<229; k++) {
                int a = (int)Math.round((palette[k]>>>24)*falloff);
                pixels[((k>>4)*TILE+y)*SIDE + (k&15)*TILE+x] = a<<24 | (palette[k]&0xffffff);
            }
        }
        return pixels;
    }

    // Orthogonal principal directions u,v and their cross product w.
    // Store C = sw² I + (su²-sw²) uuᵀ + (sv²-sw²) vvᵀ.
    private void add(double x, double y, double z, double ux, double uy, double uz,
                     double vx, double vy, double vz, double su, double sv, double sw, int material) {
        int i = size++ * STRIDE;
        double c = sw*sw, a = su*su-c, b = sv*sv-c;
        cloud[i] = (float)x; cloud[i+1] = (float)y; cloud[i+2] = (float)z;
        cloud[i+3] = (float)(c+a*ux*ux+b*vx*vx);
        cloud[i+4] = (float)(a*ux*uy+b*vx*vy);
        cloud[i+5] = (float)(a*ux*uz+b*vx*vz);
        cloud[i+6] = (float)(c+a*uy*uy+b*vy*vy);
        cloud[i+7] = (float)(a*uy*uz+b*vy*vz);
        cloud[i+8] = (float)(c+a*uz*uz+b*vz*vz);
        cloud[i+9] = material;
    }

    private void sky() {
        for (int i=0; i<19; i++) {
            double x = rng.nextGaussian()*2.6, y = 1.4-x*.68+rng.nextGaussian()*1.2;
            add(x,y,4+rng.nextDouble(), .8,-.6,0,.6,.8,0,
                    1.1+rng.nextDouble(),.45+rng.nextDouble()*.45,.42,224+i%2);
        }
        for (int i=0; i<240+density*2; i++) {
            double z = 1.8 + rng.nextFloat()*6, f = (6+z)/1.34;
            double x = (rng.nextFloat()-.5)*f*1.6*width/Math.min(width,height);
            double y = (rng.nextFloat()-.47)*f*1.6*height/Math.min(width,height);
            double s = f*(.00045+.0019*Math.pow(rng.nextFloat(),4));
            add(x,y,z,1,0,0,0,1,0,s,s,s,192+rng.nextInt(32));
            if (s/f>.0019) add(x,y,z+.01,1,0,0,0,1,0,4*s,4*s,s,224+i%3);
        }
    }

    private void sphere(double ox, double oy, double oz, double r, int rows, boolean moon) {
        double phase = rng.nextDouble()*TAU;
        for (int j=0; j<rows; j++) {
            double lat = Math.PI*((j+.5)/rows-.5), sl = Math.sin(lat), cl = Math.cos(lat);
            int n = Math.max(4, (int)Math.round(1.70*rows*cl));
            double start = rng.nextDouble();
            for (int i=0; i<n; i++) {
                double lon=TAU*(i+start)/n, u=Math.cos(lon), v=Math.sin(lon);
                double x=cl*u, y=sl, z=cl*v;
                double ridge = lat + .034*Math.sin(3*lon+lat*6+phase) + .016*Math.cos(lon*7-lat*4);
                double value = Math.sin(13*ridge+phase) + .4*Math.sin(37*ridge-lon) + .12*rng.nextGaussian();
                int band = moon ? 4 : value<-.72 ? 0 : value<.17 ? 1 : value<.82 ? 2 : 3;
                double light = -.49*x - .77*y - .405*z;
                double shade = .125+.77*Math.max(0,light) + .12*value + .055*rng.nextDouble();
                if (moon) shade = .21+.72*Math.max(0,light)+.065*rng.nextGaussian();
                int material = 32*band+Math.max(0, Math.min(31,(int)(32*shade)));
                add(ox+r*x,oy+r*y,oz+r*z, -v,0,u, -sl*u,cl,-sl*v,
                        r*TAU*cl/n*.93, r*Math.PI/rows*.69,r*.33/rows,material);
            }
        }
    }

    private void rings() {
        double[] radii={1.15,1.24,1.30,1.36,1.41,1.47,1.54,1.66,1.70,1.77,1.91,2.06};
        int[] brightness={7,11,23,28,15,12,6,24,30,16,11,5};
        for(int j=0; j<radii.length; j++) {
            int n = 54 + density/2;
            double r = radii[j], start = rng.nextDouble();
            for (int i=0; i<n; i++) {
                double t=TAU*(i+start)/n, u=Math.cos(t), v=Math.sin(t);
                double width = j%4==0 ? .012 : .024;
                int l = brightness[j]+rng.nextInt(4)-2;
                if (u>.21 && v>.32) l/=2;
                add(r*u, .006*rng.nextGaussian(), r*v, -v,0,u, u,0,v,
                        r*TAU/n*.85, width, .008,160+Math.max(0,Math.min(31,l)));
            }
        }
        for(int i=0; i<94+density; i++) {
            double t=TAU*rng.nextDouble(),r=1.15+1.03*rng.nextDouble(),s=.0025+.009*rng.nextFloat();
            add(r*Math.cos(t),.044*rng.nextGaussian(),r*Math.sin(t),1,0,0,0,1,0,s,s,s,192+16+rng.nextInt(16));
        }
    }

    private final float[] rotation = new float[9];

    // Post-multiply a camera basis by a rotation in the selected pair of axes.
    private void rotate(int a, int b, float angle) {
        float c = (float)Math.cos(angle), s = (float)Math.sin(angle);
        for(int i=0; i<9; i+=3) {
            float x=rotation[i+a], y=rotation[i+b];
            rotation[i+a] = x*c+y*s;
            rotation[i+b] = y*c-x*s;
        }
    }

    // A reversed swipe follows the same camera path. Depth also controls
    // framing and viewing angle when the device has reduced motion enabled.
    int projectDrawer(float time, float depth, float progress, float size, float x, float y) {
        float travel = 1f - progress;
        float framing = .78f*size + .22f*depth - .24f*travel;
        return project(time, .1f + .9f*depth, framing, x + .85f*travel,
                y - .78f*travel + .45f*depth);
    }

    /** Project all ellipsoids and return the number of visible quads, far to near. */
    int project(float time, float motion, float sizeControl, float panX, float panY) {
        float phase = time*(.065f+motion*.12f);
        float yaw = motion*(.29f*panX+.155f*(float)Math.sin(phase));
        float pitch = motion*(.20f*panY+.071f*(float)Math.sin(phase*1.36f));
        float cx = width*(.5f+.033f*motion*panX);
        float cy = height*(height>width ? .435f : .50f)+.032f*Math.min(width,height)*motion*panY;
        float focal = Math.min(width,height)*(1.03f+.66f*sizeControl);
        float shiftX=0f, shiftY=0f;
        if (field != null) {
            // Parallel camera travel with the focus plane fixed at z=0.
            // Different distances move by different amounts, even with no orbit.
            float longSide = Math.max(width,height);
            shiftX = (.58f*panX+.18f*(float)Math.sin(phase))*motion*width/longSide;
            shiftY = (.55f*panY+.14f*(float)Math.sin(phase*1.34f))*motion*height/longSide;
            focal = longSide*(1.4f+.14f*sizeControl);
            cx = width*.5f - shiftX*focal/6;
            cy = height*.5f - shiftY*focal/6;
            yaw = pitch = 0;
        }
        float[] r = rotation;
        r[0]=r[4]=r[8]=1; r[1]=r[2]=r[3]=r[5]=r[6]=r[7]=0;
        rotate(1,2,pitch);
        rotate(2,0,yaw);
        int count=0;
        for (int point=0; point<size; point++) {
            int p = field == null ? point : scratch[point];
            if (field == null && p==background) {
                rotate(0,1,roll);
                rotate(1,2,inclination);
                rotate(2,0,.46f*motion*(float)Math.sin(phase*.77f));
            }
            int i=p*STRIDE;
            float x=cloud[i], y=cloud[i+1], z=cloud[i+2];
            float a,b,c,d,u,v;
            if (field != null) {
                // Relief kernels are axis-aligned. With no camera rotation,
                // the zero cross terms of A C A^T drop out exactly.
                d=6+z;
                if (d<=.1f) continue;
                float k=focal/d;
                u=(x+shiftX)/d;
                v=(y+shiftY)/d;
                float az=-k*u, bz=-k*v, zz=cloud[i+8];
                a=k*cloud[i+3]*k+az*zz*az+.30f;
                b=az*zz*bz;
                c=k*(k*cloud[i+6])+bz*(bz*zz)+.30f;
            } else {
                d=6+r[6]*x+r[7]*y+r[8]*z;
                if (d<=.1f) continue;
                float k=focal/d;
                u=(r[0]*x+r[1]*y+r[2]*z)/d;
                v=(r[3]*x+r[4]*y+r[5]*z)/d;
                // A = J(camera point) * R. Screen covariance is A C A^T.
                float ax=k*(r[0]-u*r[6]), ay=k*(r[1]-u*r[7]), az=k*(r[2]-u*r[8]);
                float bx=k*(r[3]-v*r[6]), by=k*(r[4]-v*r[7]), bz=k*(r[5]-v*r[8]);
                float xx=cloud[i+3],xy0=cloud[i+4],xz=cloud[i+5],yy=cloud[i+6],yz=cloud[i+7],zz=cloud[i+8];
                float qx=ax*xx+ay*xy0+az*xz, qy=ax*xy0+ay*yy+az*yz, qz=ax*xz+ay*yz+az*zz;
                a=qx*ax+qy*ay+qz*az+.30f;
                b=qx*bx+qy*by+qz*bz;
                c=bx*(bx*xx+by*xy0+bz*xz)+by*(bx*xy0+by*yy+bz*yz)+bz*(bx*xz+by*yz+bz*zz)+.30f;
            }
            float sx=cx+focal*u, sy=cy+focal*v;
            // Symmetric square root of the filtered 2x2 covariance.
            float det=(float)Math.sqrt(Math.max(0f,a*c-b*b));
            float scale=EXTENT/(float)Math.sqrt(a+c+2*det);
            float dx=(a+det)*scale, skew=b*scale, dy=(c+det)*scale;
            float ex=dx+Math.abs(skew), ey=dy+Math.abs(skew);
            if(sx+ex<0 || sx-ex>width || sy+ey<0 || sy-ey>height) continue;
            int q=count*7;
            ellipses[q]=sx; ellipses[q+1]=sy;
            ellipses[q+2]=dx; ellipses[q+3]=skew; ellipses[q+4]=dy;
            ellipses[q+5]=cloud[i+9]; ellipses[q+6]=d;
            if (field == null) depth[count]=depthKey(d);
            order[count]=count;
            count++;
        }
        if (field == null) {
            sortPass(count, order, scratch, 0);
            sortPass(count, scratch, order, 8);
        }
        for(int i=0; i<count; ++i) {
            int q=7*order[i], f=8*i;
            float x=ellipses[q],y=ellipses[q+1],a=ellipses[q+2],b=ellipses[q+3],c=ellipses[q+4];
            xy[f]=x-a-b;   xy[f+1]=y-b-c;
            xy[f+2]=x+a-b; xy[f+3]=y+b-c;
            xy[f+4]=x+a+b; xy[f+5]=y+b+c;
            xy[f+6]=x-a+b; xy[f+7]=y-b+c;
            int tile=(int)ellipses[q+5];
            float tx=(tile&15)*TILE+.5f, ty=(tile>>4)*TILE+.5f;
            uv[f]=uv[f+6]=tx; uv[f+1]=uv[f+3]=ty;
            uv[f+2]=uv[f+4]=tx+TILE-1; uv[f+5]=uv[f+7]=ty+TILE-1;
        }
        return count;
    }

    float depthAt(int n) { return ellipses[7*order[n]+6]; }

    private static short depthKey(float distance) {
        return (short)(65535-Math.min(65535,(int)(distance*3500f)));
    }

    private void sortPass(int n, int[] src, int[] dst, int shift) {
        java.util.Arrays.fill(counts,0);
        for (int i=0; i<n; i++) counts[(depth[src[i]]>>shift)&255]++;
        int offset=0;
        for (int i=0; i<256; i++) {
            int count=counts[i]; counts[i]=offset; offset+=count;
        }
        for (int i=0; i<n; i++) {
            int p=src[i];
            dst[counts[(depth[p]>>shift)&255]++]=p;
        }
    }
}
