package app.lawnchair.personal;

public class OrbitLayoutTest {
    public static void main(String[] args) {
        int scenarios = 0;
        assert OrbitLayout.fit(1, 1, 390, 820, 0, 0) == null;
        assert OrbitLayout.fit(9, 1, 390, 820, 0, 0) == null;
        assert OrbitLayout.fit(8, 1, 200, 180, 0, 0) == null;
        for (int n = 2; n <= OrbitLayout.LIMIT; n++) {
            for (float d : new float[]{.75f, 1f, 1.5f, 2f, 2.625f, 3f, 3.5f, 4f}) {
                for (int[] dp : new int[][]{{224,480}, {320,480}, {360,780}, {860,290}, {960,800}}) {
                    int width = Math.round(dp[0] * d), height = Math.round(dp[1] * d);
                    for (int x : new int[]{-1, 0, width / 2, width, width + 1}) {
                        for (int y : new int[]{-1, 0, height / 2, height, height + 1}) {
                            OrbitLayout ring = OrbitLayout.fit(n, d, width, height, x, y);
                            assert ring != null;
                            int side = ring.size;
                            assert side >= Math.round(48 * d);
                            for (int i = 0; i <= n; i++) {
                                assert ring.left[i] >= 0 && ring.left[i] + side <= width;
                                assert ring.top[i] >= 0 && ring.top[i] + side <= height;
                                for (int j = 0; j < i; j++) {
                                    assert Math.abs(ring.left[i] - ring.left[j]) >= side
                                            || Math.abs(ring.top[i] - ring.top[j]) >= side
                                            : "Overlapping targets " + i + " and " + j + " with " + n + " apps";
                                }
                            }
                            scenarios++;
                        }
                    }
                }
            }
        }
        System.out.println(scenarios + " radial layouts OK");
    }
}
