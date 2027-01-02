package app.lawnchair.personal;

/** Reversible card poses. All coordinates are local to the widget, never to the workspace. */
final class StackMotion {
    static final float FRONT = .88f;

    static final class Card {
        int index;
        float x, angle, scale, shade;

        void set(int page, float offset, float rotation, float zoom, float depth) {
            index = page;
            x = offset;
            angle = rotation;
            scale = zoom;
            shade = depth;
        }
    }

    final Card[] cards = {new Card(), new Card(), new Card()};
    private float width, tilt;

    void size(int w, int h) {
        width = w;
        // Leave the corners inside the cell, even for a one-row music or weather widget.
        float aspect = Math.max(1, w) / (float) Math.max(1, h);
        tilt = Math.min(7f, Math.min(8f / aspect, 4.7f * aspect));
    }

    private static float blend(float a, float b, float t) { return a + (b - a) * t; }

    private static float ease(float t) {
        t = Math.min(1f, Math.max(0f, t));
        return t * t * (3f - 2f * t);
    }

    private void rest(Card card, int index, float depth) {
        card.set(index, -.015f * width * depth, -.5f * tilt * depth, FRONT - .01f * depth, depth);
    }

    /** Back to front. Running the same path in reverse also reverses the hand-off. */
    void frame(int count, int start, float progress, boolean rtl) {
        int front = Math.min(3, count) - 1;
        if (count <= 1 || progress <= 0f || progress >= 1f) {
            if (progress >= 1f) start++;
            for (int i = 0; i <= front; i++) rest(cards[front - i], (start + i) % count, i);
            return;
        }
        int next = (start + 1) % count;
        boolean swapped = progress >= .5f;
        float side = rtl ? -1f : 1f;
        float spread = ease(2f * (swapped ? 1f - progress : progress));
        Card incoming = cards[swapped ? front : front - 1];
        Card outgoing = cards[swapped ? front - 1 : front];
        // Change order only at full separation. Both cards slow at the ends of the arc.
        incoming.set(next, width * blend(swapped ? 0 : -.015f, .39f * side, spread),
                blend(swapped ? 0 : -.5f * tilt, 3f * side, spread),
                swapped ? FRONT : blend(.87f, FRONT, spread), swapped ? 0 : 1f - spread);
        if (count == 2) {
            outgoing.set(start, width * blend(swapped ? -.015f : 0, -.55f * side, spread),
                    blend(swapped ? -.5f * tilt : 0, -9f * side, spread),
                    blend(swapped ? .87f : FRONT, .82f, spread), swapped ? 1f : spread);
            return;
        }

        int middle = (start + 2) % count;
        if (progress < .86f) {
            rest(cards[0], middle, 2f - ease(progress / .86f));
            float travel = swapped ? 1f - ease((progress - .5f) / .36f) : spread;
            outgoing.set(start, -.55f * side * width * travel, -9f * side * travel,
                    blend(swapped ? .76f : FRONT, .82f, travel), swapped ? 1f : travel);
        } else {
            // The departing card is now fully under the front one. Fan out the
            // last card from behind the middle one without a fourth live layer.
            rest(cards[1], middle, 1);
            rest(cards[0], (start + 3) % count, 1f + ease((progress - .86f) / .14f));
        }
    }
}
