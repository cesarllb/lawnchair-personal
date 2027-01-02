"""Run the production Studio renderers headlessly with a small Java2D Canvas."""
from pathlib import Path
from tempfile import TemporaryDirectory
from subprocess import run
import sys

here = Path(__file__).resolve().parent
wall = here.parents[1] / 'wall/java/app/lawnchair/personal'


def stub(name, body):
    package, cls = name.rsplit('.', 1)
    (out / (cls + '.java')).write_text(f'package {package};\npublic ' + body)


with TemporaryDirectory() as tmp:
    out = Path(tmp)
    studio = 'app.lawnchair.studio.'
    graphics = 'android.graphics.'
    stub('android.content.Context', 'class Context {}')
    stub(studio + 'Art', 'enum Art { FLOW }')
    stub(studio + 'Motion', 'enum Motion { STATIC, DYNAMIC, INTERACTIVE }')
    stub(studio + 'Kind', 'enum Kind { ICON, FOLDER, WIDGET }')
    stub(studio + 'Design', '''record Design(Art getArt, int getSeed, int getColor, int getDensity, int getShape,
            int getMovement, Motion getMotion, boolean getGradient, int getOpacity) {
        public Design(Motion motion, int density, int shape, int opacity, int movement, boolean gradient) {
            this(Art.FLOW, 0, 0, density, shape, movement, motion, gradient, opacity);
        }
    }''')
    stub(studio + 'Target', 'record Target(int getId, Kind getKind, android.graphics.RectF getRect) {}')
    stub(studio + 'Scene', 'record Scene(java.util.List<Target> getTargets) {}')
    stub(studio + 'Decor', 'record Decor(int id) {}')
    stub(studio + 'StudioStore', '''class StudioStore {
        public static StudioStore INSTANCE = new StudioStore();
        public int reads;
        public boolean empty;
        public Decor decor(android.content.Context context, int id, Kind kind) {
            reads++;
            return empty || kind == Kind.ICON ? null : new Decor(id);
        }
    }''')
    stub(studio + 'DecorRenderer', '''class DecorRenderer {
        public static DecorRenderer INSTANCE = new DecorRenderer();
        public int calls;
        public float time;
        public void draw(android.graphics.Canvas c, Target target, Decor decor, float t) {
            assert target.getId() == decor.id();
            calls++;
            time = t;
        }
    }''')
    stub(graphics + 'RectF', '''record RectF(float centerX, float centerY, float width, float height) {}''')
    stub(graphics + 'Color', '''class Color {
        public static int HSVToColor(int a, float[] hsv) {
            assert 0 <= a && a <= 255;
            return a << 24 | (java.awt.Color.HSBtoRGB(hsv[0]/360, hsv[1], hsv[2]) & 0xffffff);
        }
    }''')
    stub(graphics + 'Path', '''class Path extends java.awt.geom.Path2D.Float {
        public static int builds;
        public Path() { builds++; }
        public void set(Path path) { append(path, false); }
        public void close() { closePath(); }
    }''')
    stub(graphics + 'Shader', 'class Shader { public enum TileMode { CLAMP } }')
    stub(graphics + 'LinearGradient', '''class LinearGradient extends Shader {
        public static int builds;
        final java.awt.LinearGradientPaint paint;
        public LinearGradient(float x, float y, float x1, float y1, int[] c, float[] p, TileMode m) {
            builds++;
            java.awt.Color[] colors = new java.awt.Color[c.length];
            for (int i = 0; i < c.length; ++i) colors[i] = new java.awt.Color(c[i], true);
            paint = new java.awt.LinearGradientPaint(x,y,x1,y1,p == null ? new float[]{0,.5f,1} : p,colors);
        }
    }''')
    stub(graphics + 'Paint', '''class Paint {
        public static final int ANTI_ALIAS_FLAG = 1, DITHER_FLAG = 4;
        public enum Style { FILL, STROKE }
        public enum Cap { ROUND }
        int argb;
        float width;
        LinearGradient gradient;
        Style style = Style.FILL;
        public Paint(int flags) {}
        public void setStrokeCap(Cap cap) {}
        public void setStrokeWidth(float w) { width=w; }
        public void setStyle(Style s) { style=s; }
        public void setColor(int c) { argb=c; }
        public void setAlpha(int a) { assert a>=0 && a<=255; argb=(argb & 0xffffff) | (a << 24); }
        public void setShader(Shader s) { gradient = (LinearGradient) s; }
    }''')
    stub(graphics + 'Canvas', '''class Canvas {
        public final java.awt.image.BufferedImage image;
        public int saves, calls, stars;
        java.awt.Graphics2D g;
        public Canvas(int w, int h) {
            image = new java.awt.image.BufferedImage(w,h,java.awt.image.BufferedImage.TYPE_INT_ARGB);
        }
        public int save() {
            assert saves == 0;
            g = image.createGraphics();
            g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
            return ++saves;
        }
        public void restoreToCount(int n) { assert saves == n; --saves; g.dispose(); }
        public void translate(float x, float y) {
            assert Float.isFinite(x) && Float.isFinite(y) && Math.abs(x)<40;
            g.translate(x,y);
        }
        public void drawPath(Path p, Paint paint) {
            assert !p.getBounds2D().isEmpty();
            calls++;
            g.setPaint(paint.gradient.paint);
            if (paint.style == Paint.Style.FILL) g.fill(p);
            else { g.setStroke(new java.awt.BasicStroke(paint.width)); g.draw(p); }
        }
        public void drawPoints(float[] xy, Paint p) {
            stars += xy.length / 2;
            calls++;
            g.setColor(new java.awt.Color(p.argb,true));
            for (int j=0; j<xy.length; j+=2)
                g.fill(new java.awt.geom.Ellipse2D.Float(xy[j],xy[j+1],p.width,p.width));
        }
    }''')
    renderers = [wall/(name+'.java') for name in ('FlowArt', 'FlowCollection', 'StudioDust', 'PreviewOrnaments')]
    run(['javac', '-d', out, *out.glob('*.java'), *renderers, here/'CheckStudio.java'], check=True)
    run(['java', '-Djava.awt.headless=true', '-ea', '-cp', out, 'app.lawnchair.personal.CheckStudio', *sys.argv[1:]], check=True)
