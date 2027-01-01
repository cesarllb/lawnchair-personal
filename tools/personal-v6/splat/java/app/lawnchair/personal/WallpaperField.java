package app.lawnchair.personal;

import java.util.Arrays;

/**
 * Immutable, low-resolution wallpaper samples shared by the drawer and Studio.
 * Colour quantization runs once per source. The 3D relief is an artistic
 * displacement based on contrast and height, not a measured depth map.
 */
final class WallpaperField {
    private final int w, h;
    final boolean fromPhoto;
    final int[] palette = new int[224];
    private final byte[] indices;
    private final float[] relief;

    WallpaperField(int width, int height, int[] pixels) {
        this(width,height,pixels,true);
    }

    private WallpaperField(int width, int height, int[] pixels, boolean fromPhoto) {
        this.fromPhoto = fromPhoto;
        if (width <= 0 || height <= 0 || pixels.length != width*height) {
            throw new IllegalArgumentException("Invalid wallpaper dimensions");
        }
        w = width;
        h = height;
        indices = new byte[pixels.length];
        relief = new float[pixels.length];
        // Low-pass the sample before reducing it to a coarser 3D lattice.
        // Otherwise a diagonal boundary becomes a visible row of stair steps.
        int radius = Math.max(w,h)/76;
        if (fromPhoto && radius > 0) {
            pixels = Arrays.copyOf(pixels,pixels.length);
            int[] row = new int[pixels.length];
            for (int pass=0; pass<2; ++pass) {
                smooth(pixels,row,radius,1,0);
                smooth(row,pixels,radius,0,1);
            }
        }
        int[] order = new int[pixels.length];
        for (int i = 0; i < pixels.length; ++i) order[i] = i;
        partition(pixels, order, 0, order.length, 0, palette.length);

        // Smooth the depth independently of the albedo to limit cracks when tilted.
        int k = Math.max(1, Math.min(w,h)/22);
        for (int y = 0; y < h; ++y) for (int x = 0; x < w; ++x) {
            int index = y*w+x;
            float l = 0, chroma = 0;
            for (int j=-1; j<=1; ++j) for (int i=-1; i<=1; ++i) {
                int color = pixels[at(x+i*k,y+j*k)];
                int r = color>>16&255, g = color>>8&255, b = color&255;
                l += (.21f*r + .72f*g + .07f*b) / (9*255);
                chroma += (Math.max(r,Math.max(g,b))-Math.min(r,Math.min(g,b))) / (9f*255);
            }
            relief[index] = (l-.5f)*1.75f + (.5f-(y+.5f)/h)*1.75f - .63f*chroma;
        }
    }

    private void smooth(int[] in, int[] out, int radius, int dx, int dy) {
        int n=radius*2+1;
        for (int y=0; y<h; ++y) for (int x=0; x<w; ++x) {
            int r=0, g=0, b=0;
            for (int j=-radius; j<=radius; ++j) {
                int c=in[at(x+j*dx,y+j*dy)];
                r+=c>>16&255;
                g+=c>>8&255;
                b+=c&255;
            }
            out[y*w+x]=(r/n)<<16 | (g/n)<<8 | b/n;
        }
    }

    // Split on the widest channel. Partition the pixel indices in place so
    // the final material assignment needs no nearest-colour pass per pixel.
    private void partition(int[] pixels, int[] order, int start, int end, int lo, int hi) {
        int best = 0, channel = 0, pivot = 0;
        if (hi-lo > 1) {
            for (int shift = 0; shift <= 16; shift += 8) {
                int min = 255, max = 0;
                for (int i = start; i < end; ++i) {
                    int c = pixels[order[i]]>>shift & 255;
                    min = Math.min(min, c);
                    max = Math.max(max, c);
                }
                if (max-min > best) {
                    best = max-min;
                    channel = shift;
                    pivot = (min+max)/2;
                }
            }
        }
        if (best == 0) {
            long r = 0, g = 0, b = 0;
            int n = end-start;
            for (int i=start; i<end; ++i) {
                int c = pixels[order[i]];
                r += c>>16&255;
                g += c>>8&255;
                b += c&255;
                indices[order[i]] = (byte)lo;
            }
            int color = 0xf8000000 | (int)(r/n)<<16 | (int)(g/n)<<8 | (int)(b/n);
            Arrays.fill(palette, lo, hi, color);
            return;
        }
        int split = start;
        for (int i=start; i<end; ++i) {
            int index = order[i];
            if ((pixels[index]>>channel&255) <= pivot) {
                order[i] = order[split];
                order[split++] = index;
            }
        }
        int mid = lo + (hi-lo)/2;
        partition(pixels, order, start, split, lo, mid);
        partition(pixels, order, split, end, mid, hi);
    }

    private int at(int x, int y) {
        return Math.max(0,Math.min(h-1,y))*w + Math.max(0,Math.min(w-1,x));
    }

    int sample(float u, float v, float aspect) {
        float factor = aspect*h/w;
        float sx = .5f + (u-.5f)*Math.min(1f,factor);
        float sy = .5f + (v-.5f)*Math.min(1f,1f/factor);
        return at((int)(w*sx), (int)(h*sy));
    }

    int tile(int index) { return indices[index]&255; }
    float depth(int index) { return relief[index]; }

    // If Android only shares colours, build a continuous field from those colours.
    static WallpaperField colors(int top, int middle, int bottom) {
        int[] pixels = new int[96*96];
        for (int j=0; j<96; ++j) for (int i=0; i<96; ++i) {
            float x = i/95f, y = j/95f;
            float t = y + .14f*(float)Math.sin(4.6*x+3*y) - .12f*(x-.5f);
            float s = x - .28f*(float)Math.sin(y*5.5-x);
            pixels[j*96+i] = blend(blend(top,middle,s),bottom,t);
        }
        return new WallpaperField(96,96,pixels,false);
    }

    static int blend(int a, int b, float t) {
        t = Math.max(0,Math.min(1,t));
        return 0xff000000 | ((int)((a>>16&255)*(1-t)+(b>>16&255)*t)<<16)
                | ((int)((a>>8&255)*(1-t)+(b>>8&255)*t)<<8)
                | (int)((a&255)*(1-t)+(b&255)*t);
    }
}
