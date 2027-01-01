package app.lawnchair.personal;

public final class FolderSizesTest {
    public static void main(String[] args) {
        int cases = 0;
        for (int mask = 0; mask < 512; ++mask) {
            FolderSizes sizes = new FolderSizes(mask);
            for (boolean width : new boolean[]{true, false}) {
                assert sizes.companion(width, 0, 1) == 0;
                assert sizes.companion(width, 4, 2) == 0;
                for (int n = 1; n <= 3; n++) for (int old = 1; old <= 3; old++) {
                    int other = sizes.companion(width, n, old);
                    int best = 4;
                    for (int candidate = 1; candidate <= 3; ++candidate) {
                        int x = width ? n : candidate;
                        int y = width ? candidate : n;
                        if ((mask & (1 << (x-1 + 3*(y-1)))) != 0)
                            best = Math.min(best, Math.abs(old - candidate));
                    }
                    if (best == 4) assert other == 0;
                    else {
                        assert Math.abs(old - other) == best && other >= 1 && other <= 3;
                        int legal = width ? FolderSizes.bit(n, other) : FolderSizes.bit(other, n);
                        assert (mask & legal) != 0;
                    }
                    cases++;
                }
            }
        }
        System.out.println("Size selection OK for " + cases + " combinations of occupancy and previous size");
    }
}
