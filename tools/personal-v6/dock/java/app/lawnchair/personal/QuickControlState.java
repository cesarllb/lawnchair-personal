package app.lawnchair.personal;

import android.Manifest;
import android.app.NotificationManager;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothProfile;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.LocationManager;
import android.media.AudioManager;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.net.wifi.SupplicantState;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.BatteryManager;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;
import java.util.function.Consumer;

/** An ephemeral reading, obtained off the UI thread. No device names or network history. */
@SuppressWarnings("deprecation") // Legacy radio switches are only used on Android versions that support them.
final class QuickControlState {
    final String text;
    final boolean active, direct, permission, confirmEnable;

    private QuickControlState(String text, boolean active, boolean direct, boolean permission) {
        this(text, active, direct, permission, false);
    }

    private QuickControlState(String text, boolean active, boolean direct, boolean permission,
                              boolean confirmEnable) {
        this.confirmEnable = confirmEnable;
        this.text = text;
        this.active = active;
        this.direct = direct;
        this.permission = permission;
    }

    private static QuickControlState status(String text, boolean active) {
        return new QuickControlState(text, active, false, false);
    }

    private static String onOff(boolean es, boolean on) {
        return es ? (on ? "Activado" : "Desactivado") : (on ? "On" : "Off");
    }

    private static boolean granted(Context c, String permission) {
        return c.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
    }

    static boolean canReadName(Context c) {
        return granted(c, Manifest.permission.ACCESS_FINE_LOCATION)
                || (Build.VERSION.SDK_INT <= 28 && granted(c, Manifest.permission.ACCESS_COARSE_LOCATION));
    }

    static boolean canConnect(Context c) {
        return Build.VERSION.SDK_INT < 31 || granted(c, Manifest.permission.BLUETOOTH_CONNECT);
    }

    static QuickControlState read(Context c, QuickControl item, boolean es) {
        try {
            switch (item) {
                case WIFI: return wifi(c, es);
                case BLUETOOTH: return bluetooth(c, es);
                case INTERNET: return internet(network(c), es);
                case SOUND: {
                    AudioManager audio = c.getSystemService(AudioManager.class);
                    int stream = AudioManager.STREAM_MUSIC;
                    int level = audio.getStreamVolume(stream), max = audio.getStreamMaxVolume(stream);
                    if (max <= 0 || level < 0 || level > max) break;
                    boolean muted = audio.isStreamMute(stream);
                    String value = muted ? (es ? "Multimedia en silencio" : "Media muted")
                            : (es ? "Multimedia " : "Media ") + Math.round(100f * level / max) + "%";
                    // Don't raise a volume explicitly set to zero.
                    return new QuickControlState(value, !muted && level > 0,
                            !audio.isVolumeFixed() && (muted || level > 0), false);
                }
                case DISPLAY: {
                    int mode = Settings.System.getInt(c.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS_MODE, -1);
                    if (mode == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC)
                        return status(es ? "Brillo automático" : "Auto brightness", true);
                    if (mode != Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL) break;
                    int value = Settings.System.getInt(c.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, -1);
                    if (value >= 0 && value <= 255)
                        return status((es ? "Brillo " : "Brightness ") + Math.round(value * 100f / 255) + "%", false);
                    return status(es ? "Brillo manual" : "Manual brightness", false);
                }
                case BATTERY: {
                    boolean saving = c.getSystemService(PowerManager.class).isPowerSaveMode();
                    int level = c.getSystemService(BatteryManager.class).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
                    String percent = level >= 0 && level <= 100 ? level + "%" : "";
                    if (saving) return status(percent + (percent.isEmpty() ? "" : " · ") + (es ? "Ahorro" : "Saver"), true);
                    return status(percent.isEmpty() ? (es ? "Sin ahorro" : "Saver off") : percent, false);
                }
                case LOCATION: {
                    Boolean enabled = location(c);
                    if (enabled == null) break;
                    return status(es ? (enabled ? "Activada" : "Desactivada") : onOff(false, enabled), enabled);
                }
                case NOTICES:
                    switch (c.getSystemService(NotificationManager.class).getCurrentInterruptionFilter()) {
                        case NotificationManager.INTERRUPTION_FILTER_ALL:
                            return status(es ? "Sin filtro" : "No filter", false);
                        case NotificationManager.INTERRUPTION_FILTER_PRIORITY:
                            return status(es ? "Prioridad" : "Priority only", true);
                        case NotificationManager.INTERRUPTION_FILTER_ALARMS:
                            return status(es ? "Solo alarmas" : "Alarms only", true);
                        case NotificationManager.INTERRUPTION_FILTER_NONE:
                            return status(es ? "Silencio total" : "Total silence", true);
                    }
            }
        } catch (RuntimeException inaccessible) {
            // Managed profiles and OEM services can refuse even read-only requests.
        }
        return status(es ? "Ver en Ajustes" : "Open settings", false);
    }

    private static Boolean location(Context c) {
        if (Build.VERSION.SDK_INT >= 28) return c.getSystemService(LocationManager.class).isLocationEnabled();
        int mode = Settings.Secure.getInt(c.getContentResolver(), Settings.Secure.LOCATION_MODE, -1);
        if (mode < 0) return null;
        return mode != Settings.Secure.LOCATION_MODE_OFF;
    }

    private static NetworkCapabilities network(Context c) {
        ConnectivityManager cm = c.getSystemService(ConnectivityManager.class);
        return cm.getNetworkCapabilities(cm.getActiveNetwork());
    }

    private static QuickControlState internet(NetworkCapabilities net, boolean es) {
        if (net == null) return status(es ? "Sin conexión" : "Offline", false);
        if (net.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL))
            return status(es ? "Inicia sesión" : "Sign in", false);
        if (!net.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED))
            return status(es ? "Sin verificar" : "Unverified", false);
        if (net.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) return status("VPN", true);
        if (net.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return status("Wi-Fi", true);
        if (net.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR))
            return status(es ? "Datos móviles" : "Mobile data", true);
        if (net.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) return status("Ethernet", true);
        return status(es ? "Con conexión" : "Online", true);
    }

    private static QuickControlState wifi(Context c, boolean es) {
        WifiManager manager = c.getSystemService(WifiManager.class);
        int radio = manager.getWifiState();
        if (radio == WifiManager.WIFI_STATE_ENABLING) return status(es ? "Activando…" : "Turning on…", false);
        if (radio == WifiManager.WIFI_STATE_DISABLING) return status(es ? "Desactivando…" : "Turning off…", false);
        if (radio != WifiManager.WIFI_STATE_ENABLED && radio != WifiManager.WIFI_STATE_DISABLED)
            return status(es ? "Ver en Ajustes" : "Open settings", false);
        boolean on = radio == WifiManager.WIFI_STATE_ENABLED;
        boolean direct = Build.VERSION.SDK_INT < 29 && granted(c, Manifest.permission.CHANGE_WIFI_STATE);
        String value = onOff(es, on);
        boolean ask = false;
        if (on) {
            try {
                NetworkCapabilities net = network(c);
                if (net != null && net.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                    value = es ? "Conectado" : "Connected";
                    ask = !canReadName(c);
                    if (!ask) {
                        WifiInfo info = manager.getConnectionInfo();
                        if (info != null && info.getSupplicantState() == SupplicantState.COMPLETED) {
                            String name = networkName(info.getSSID());
                            if (name != null) value = name;
                            else if (Boolean.FALSE.equals(location(c)))
                                value = es ? "Ubicación apagada" : "Location off";
                        }
                    }
                }
            } catch (RuntimeException privateNetwork) {
                // An SSID may be redacted even when the Wi-Fi state is public.
            }
        }
        return new QuickControlState(value, on, direct, ask);
    }

    static String networkName(String raw) {
        if (raw == null) return null;
        if (raw.length() >= 2 && raw.startsWith("\"") && raw.endsWith("\""))
            raw = raw.substring(1, raw.length() - 1);
        raw = raw.trim();
        if (raw.isEmpty() || raw.length() > 32 || "<unknown ssid>".equalsIgnoreCase(raw)
                || "0x".equalsIgnoreCase(raw)) return null;
        for (int i = 0; i < raw.length(); i++) {
            char ch = raw.charAt(i);
            if (Character.isISOControl(ch) || Character.getType(ch) == Character.FORMAT) return null;
        }
        return raw;
    }

    private static QuickControlState bluetooth(Context c, boolean es) {
        boolean allowed = canConnect(c);
        try {
            BluetoothAdapter adapter = c.getSystemService(BluetoothManager.class).getAdapter();
            int radio = adapter.getState();
            if (radio == BluetoothAdapter.STATE_TURNING_ON) return status(es ? "Activando…" : "Turning on…", false);
            if (radio == BluetoothAdapter.STATE_TURNING_OFF) return status(es ? "Desactivando…" : "Turning off…", false);
            if (radio != BluetoothAdapter.STATE_ON && radio != BluetoothAdapter.STATE_OFF)
                return status(es ? "Ver en Ajustes" : "Open settings", false);
            boolean on = radio == BluetoothAdapter.STATE_ON;
            boolean direct = Build.VERSION.SDK_INT <= 32 && (Build.VERSION.SDK_INT >= 31 ? allowed
                    : granted(c, Manifest.permission.BLUETOOTH_ADMIN));
            String text = onOff(es, on);
            if (on && allowed) {
                try {
                    if (adapter.getProfileConnectionState(BluetoothProfile.A2DP) == BluetoothProfile.STATE_CONNECTED
                            || adapter.getProfileConnectionState(BluetoothProfile.HEADSET) == BluetoothProfile.STATE_CONNECTED)
                        text = es ? "Audio conectado" : "Audio connected";
                } catch (RuntimeException unavailable) {
                    // Keep only the radio state if profile access is restricted.
                }
            }
            return new QuickControlState(text, on, direct, !allowed,
                    !on && allowed && Build.VERSION.SDK_INT >= 33);
        } catch (SecurityException denied) {
            return new QuickControlState(es ? "Ver en Ajustes" : "Open settings", false, false, !allowed);
        }
    }

    /** Android 13+ can ask the user to turn Bluetooth on. There is no matching public off action. */
    boolean requestEnable(Context c, Consumer<Intent> prompt) {
        if (!confirmEnable || !read(c, QuickControl.BLUETOOTH, false).confirmEnable) return false;
        return QuickControl.BLUETOOTH.confirmation(c, BluetoothAdapter.ACTION_REQUEST_ENABLE, prompt);
    }

    /** Check the displayed state again so stale taps never invert someone else's change. */
    boolean change(Context c, QuickControl item) {
        if (!direct) return false;
        QuickControlState current = read(c, item, false);
        if (!current.direct) return false;
        if (current.active != active) return true;
        try {
            switch (item) {
                case WIFI: return c.getSystemService(WifiManager.class).setWifiEnabled(!active);
                case BLUETOOTH:
                    BluetoothAdapter bt = c.getSystemService(BluetoothManager.class).getAdapter();
                    return active ? bt.disable() : bt.enable();
                case SOUND:
                    c.getSystemService(AudioManager.class).adjustStreamVolume(AudioManager.STREAM_MUSIC,
                            active ? AudioManager.ADJUST_MUTE : AudioManager.ADJUST_UNMUTE, 0);
                    return true;
                default: return false;
            }
        } catch (RuntimeException refused) {
            return false;
        }
    }
}
