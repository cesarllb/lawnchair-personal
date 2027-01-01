package app.lawnchair.personal;

/**
 * A contour starting at the middle of the top edge. Parameterizing by arc length
 * keeps the spacing uniform on tall, wide and square folder plates.
 */
final class FolderContour {
    float halfWidth, halfHeight, radius, quarter, corner;
    float x, y;

    void set(float width, float height, float r) {
        halfWidth = width * .5f;
        halfHeight = height * .5f;
        radius = Math.max(0, Math.min(r, Math.min(halfWidth, halfHeight)));
        float arc = (float) (Math.PI * .5) * radius;
        quarter = halfWidth + halfHeight - 2 * radius + arc;
        corner = (halfWidth - radius + arc * .5f) / (4 * quarter);
    }

    void at(float progress) {
        double t = (progress - Math.floor(progress)) * 4;
        int quadrant = (int) t;
        float distance = (float) ((quadrant % 2 == 0 ? t - quadrant : quadrant + 1 - t) * quarter);
        float straight = halfWidth - radius;
        float end = quarter - (halfHeight - radius);
        if (distance <= straight) {
            x = distance;
            y = -halfHeight;
        } else if (distance >= end) {
            x = halfWidth;
            y = distance - quarter;
        } else {
            double angle = (distance - straight) / radius;
            x = straight + radius * (float) Math.sin(angle);
            y = -halfHeight + radius - radius * (float) Math.cos(angle);
        }
        if (quadrant == 1 || quadrant == 2) y = -y;
        if (quadrant >= 2) x = -x;
    }
}
