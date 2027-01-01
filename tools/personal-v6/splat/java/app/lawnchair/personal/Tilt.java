package app.lawnchair.personal;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.view.Display;
import android.view.Surface;
import android.view.WindowManager;

/** One screen-relative sensor, shared during the transition from Home to All Apps. */
public final class Tilt implements SensorEventListener {
    private static final int PERIOD_US = 40_000;
    private static volatile Tilt active;
    private static boolean home, drawer;

    private final SensorManager sensors;
    private final Display display;
    private int rotation = -1;
    private float neutralX, neutralY, neutralZ;
    private long lastTime;
    private volatile long movingUntil;
    private volatile float x, y;

    private Tilt(SensorManager sensors, Display display) {
        this.sensors = sensors;
        this.display = display;
    }

    public static void start(Context context) {
        home = context != null;
        connect(context);
    }

    static void drawer(Context context, boolean open) {
        drawer = open;
        if (open) connect(context);
        else if (!home) disconnect();
    }

    @SuppressWarnings("deprecation")
    private static void connect(Context context) {
        if (active != null || context == null) return;
        try {
            SensorManager sensors = context.getApplicationContext().getSystemService(SensorManager.class);
            WindowManager windows = context.getSystemService(WindowManager.class);
            if (sensors == null || windows == null) return;
            Display display = windows.getDefaultDisplay();
            if (display == null) return;
            Tilt listener = new Tilt(sensors, display);
            // Prefer the accelerometer to avoid powering a gyro for sensor fusion.
            if (listener.register(Sensor.TYPE_ACCELEROMETER) || listener.register(Sensor.TYPE_GRAVITY)) {
                active = listener;
            }
        } catch (RuntimeException unavailable) {
            // Motion is optional, including on devices with sensors disabled by policy.
        }
    }

    private boolean register(int type) {
        Sensor sensor = sensors.getDefaultSensor(type, false);
        return sensor != null && sensors.registerListener(this, sensor, PERIOD_US);
    }

    public static void stop() {
        home = false;
        if (!drawer) disconnect();
    }

    private static void disconnect() {
        Tilt listener = active;
        active = null;
        if (listener != null) {
            try {
                listener.sensors.unregisterListener(listener);
            } catch (RuntimeException unavailable) {
                // A late callback cannot update a new session.
            }
        }
    }

    public static float x() {
        Tilt listener = active;
        return listener == null ? 0f : listener.x;
    }

    public static float y() {
        Tilt listener = active;
        return listener == null ? 0f : listener.y;
    }

    public static boolean isMoving() {
        Tilt listener = active;
        return listener != null && listener.movingUntil - System.nanoTime() > 0;
    }

    @Override public void onSensorChanged(SensorEvent event) {
        if (active != this) return;
        float a = event.values[0], b = event.values[1], z = event.values[2];
        float magnitude = (float) Math.sqrt(a * a + b * b + z * z);
        // Reject free fall, sharp jolts and invalid readings, including NaN.
        if (!(magnitude >= 7f && magnitude <= 13f)) return;
        int orientation = display.getRotation();
        float right, up;
        switch (orientation) {
            case Surface.ROTATION_90:  right = -b; up = a; break;
            case Surface.ROTATION_180: right = -a; up = -b; break;
            case Surface.ROTATION_270: right = b; up = -a; break;
            default: right = a; up = b;
        }
        right /= magnitude;
        up /= magnitude;
        z /= magnitude;
        if (orientation != rotation) {
            rotation = orientation;
            neutralX = right;
            neutralY = up;
            neutralZ = z;
            x = y = 0f;
            lastTime = event.timestamp;
            return;
        }
        if (event.timestamp <= lastTime) return;
        // A time-based low pass keeps the response consistent across sensor rates.
        float alpha = (float) (1 - Math.exp(-(event.timestamp - lastTime) / 140_000_000.0));
        lastTime = event.timestamp;
        float dx = alpha * (axis(neutralX - right) - x);
        // Use sin(pitch - initial pitch) to retain sensitivity with the phone upright.
        float dy = alpha * (axis(up * neutralZ - z * neutralY) - y);
        x += dx;
        y += dy;
        if (dx*dx + dy*dy > .0001f) movingUntil = System.nanoTime() + 220_000_000L;
    }

    private static float axis(float displacement) {
        // Half-degree dead band, reaching full travel at about 20 degrees.
        return Math.copySign(Math.min(1f, Math.max(0f, Math.abs(displacement) - .009f) * 3f), displacement);
    }

    @Override public void onAccuracyChanged(Sensor sensor, int accuracy) {}
}
