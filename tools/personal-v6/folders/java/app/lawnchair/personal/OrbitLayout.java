package app.lawnchair.personal;

/** One ring inside the folder content bounds, independent of display size or insets. */
final class OrbitLayout {
    static final int LIMIT = 7;
    static final float HUB = .077f;
    static final float INNER = .18f;
    static final float ORBIT = .357f;

    static boolean onRing(float x, float y, float side) {
        float squared = x * x + y * y;
        return side > 0 && squared >= side * side * INNER * INNER && squared <= side * side * .285f;
    }

    private OrbitLayout() {}
}
