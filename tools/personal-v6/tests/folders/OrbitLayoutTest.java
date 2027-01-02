package app.lawnchair.personal;

public class OrbitLayoutTest {
    public static void main(String[] args) {
        int scenarios = 0;
        assert !OrbitLayout.onRing(0,0,0);
        assert !OrbitLayout.onRing(40,0,-120);
        assert OrbitLayout.LIMIT == 7;
        for (int width = 80; width <= 1200; width += 5) {
            for (int i = 0; i < 360; i++) {
                float x = (float) Math.cos(Math.toRadians(i)) * width;
                float y = (float) Math.sin(Math.toRadians(i)) * width;
                assert !OrbitLayout.onRing(x*.13f, y*.13f, width);
                assert OrbitLayout.onRing(x*.22f, y*.22f, width);
                assert OrbitLayout.onRing(x*OrbitLayout.ORBIT, y*OrbitLayout.ORBIT, width);
                assert OrbitLayout.onRing(x*.49f, y*.49f, width);
                assert !OrbitLayout.onRing(x*.55f, y*.55f, width);
                scenarios++;
            }
        }
        System.out.println(scenarios + " radial touches, hub and workspace margins OK");
    }
}
