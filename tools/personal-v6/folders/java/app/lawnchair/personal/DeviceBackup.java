package app.lawnchair.personal;

import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.UserManager;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.StringReader;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

/** Portable part of LauncherPrefs.device. Android owns the widget IDs.
 * Export never includes them, and restore never allocates, binds or releases them. */
public final class DeviceBackup {
    private DeviceBackup() {}

    private static final String FILE = "com.android.launcher3.device.prefs";
    private static final String PENDING = "personal_rebind:";
    private static final String WAIT_FRAME = "personal_frame_pending:";
    private static final String SPLIT = "dock_widgets_split";
    private static final String COMPONENT = "[A-Za-z_][A-Za-z0-9_.]*/[A-Za-z0-9_.$]+";
    private static final Pattern PROVIDER = Pattern.compile(COMPONENT);
    private static final Pattern TAP = Pattern.compile("double_widget:[0-9]{1,19}:" + COMPONENT + "(?::hold)?");
    private static final Pattern FAVORITE_SWIPE = Pattern.compile(
            "favorite_swipe:(?:-103|[0-9]{1,10}):[0-9]{1,10}:" + COMPONENT);
    private static final Pattern PEEK = Pattern.compile(
            "peek_v4:(folder:[0-9]{1,10}:[0-3]|icon:[0-9]{1,10}:[0-9]{1,10}:" + COMPONENT + ")");
    private static final Pattern QUICK = Pattern.compile("compact_widget:[0-7]:[0-5]");
    private static final Pattern ORDER = Pattern.compile("compact_widget:[0-7]:order");
    private static final int DOCK_HOST = 1029, PEEK_HOST = 3405;
    private static final int MAX_BYTES = 2 * 1024 * 1024;

    private enum Type { SPLIT, MODE, FAVORITE_SWIPE, ORDER, SIZE, SLOT }

    private static Type type(String key) {
        if (key.length() > 768) return null;
        if (SPLIT.equals(key)) return Type.SPLIT;
        if (FAVORITE_SWIPE.matcher(key).matches()) return Type.FAVORITE_SWIPE;
        if (ORDER.matcher(key).matches()) return Type.ORDER;
        if (key.endsWith(":size") && QUICK.matcher(key.substring(0, key.length()-5)).matches())
            return Type.SIZE;
        if (key.endsWith(":mode") && TAP.matcher(key.substring(0, key.length()-5)).matches())
            return Type.MODE;
        if (dock(key) || QUICK.matcher(key).matches() || TAP.matcher(key).matches()
                || PEEK.matcher(key).matches()) return Type.SLOT;
        return null;
    }

    private static boolean dock(String key) {
        return "dock_widget_first".equals(key) || "dock_widget_second".equals(key);
    }

    private static int host(String key) {
        if (dock(key)) return DOCK_HOST;
        if (PEEK.matcher(key).matches()) return PEEK_HOST;
        // The group ID is logical and stays with the host when the visible bar is reordered.
        return QuickWidgetGroup.hostId(key);
    }

    private static Object scalar(Type type, String key, String value) {
        switch (type) {
            case SPLIT:
                if ("true".equals(value) || "false".equals(value)) return Boolean.valueOf(value);
                break;
            case ORDER:
                if (!value.matches("[0-5]{1,6}")) return null;
                for (int i = 0; i < value.length(); i++)
                    if (value.indexOf(value.charAt(i)) != i) return null;
                return value;
            case SIZE:
                if (value.matches("[0-4]")) return Integer.valueOf(value);
                break;
            case MODE:
                if ("-1".equals(value)) return -1;
                if ("-2".equals(value) && !key.endsWith(":hold:mode")) return -2;
                break;
            case FAVORITE_SWIPE:
                // Only the gesture preference travels. People remain on the device.
                if ("true".equals(value)) return Boolean.TRUE;
                break;
            case SLOT:
                // Only the original dock row has built-in web and app search actions.
                if (dock(key) && ("-1".equals(value) || "-2".equals(value))) return Integer.valueOf(value);
                break;
        }
        return null;
    }

    private static String metadata(String serial, String component) {
        if (component.length() > 768 || !PROVIDER.matcher(component).matches()
                || !serial.matches("[0-9]{1,19}")) return null;
        try {
            return Long.parseLong(serial) + ":" + component;
        } catch (NumberFormatException invalid) {
            return null;
        }
    }

    private static final class Bindings {
        final Context context;
        final Map<Integer, Set<Integer>> ids = new HashMap<>();

        Bindings(Context context) { this.context = context; }

        String lookup(String key, int id) {
            if (id <= 0) return null;
            int owner = host(key);
            if (owner == 0) return null;
            try {
                Set<Integer> owned = ids.get(owner);
                if (owned == null) {
                    owned = new HashSet<>();
                    for (int value : new AppWidgetHost(context, owner).getAppWidgetIds()) owned.add(value);
                    ids.put(owner, owned);
                }
                if (!owned.contains(id)) return null;
                AppWidgetProviderInfo info = AppWidgetManager.getInstance(context).getAppWidgetInfo(id);
                if (info == null || info.provider == null || info.getProfile() == null) return null;
                long serial = context.getSystemService(UserManager.class).getSerialNumberForUser(info.getProfile());
                return metadata(Long.toString(serial), info.provider.flattenToString());
            } catch (RuntimeException unavailable) {
                return null;
            }
        }
    }

    // Carry only the rectangle on a verified slot. An archived Android ID must
    // never be accepted as a binding, even when the local number happens to match.
    private static boolean validFrame(String key, String value, int id) {
        if (QUICK.matcher(key).matches()) return WidgetGrid.decode(value, id) != null;
        return (TAP.matcher(key).matches() || PEEK.matcher(key).matches())
                && WidgetFrame.valid(value, id);
    }

    private static String bindFrame(String slot, String fields, int id) {
        String frame = "1:" + id + ":" + fields;
        return validFrame(slot, frame, id) ? frame : null;
    }

    // Called by the existing picker in the same edit as the successful new binding.
    public static void rebind(Context c, SharedPreferences prefs, SharedPreferences.Editor edit,
                              String key, int id) {
        String meta, pending;
        try {
            meta = prefs.getString(PENDING + key, null);
            if (meta == null) return;
            pending = prefs.getString(WAIT_FRAME + key, null);
        } catch (ClassCastException damaged) {
            return;
        }
        edit.remove(PENDING + key).remove(WAIT_FRAME + key);
        if (pending == null || id <= 0 || !meta.equals(new Bindings(c).lookup(key, id))) return;
        String frame = bindFrame(key, pending, id);
        if (frame != null) edit.putString(WidgetFrame.PREFIX + key, frame);
    }

    private static boolean frameKey(String key) {
        String prefix = key.startsWith(WAIT_FRAME) ? WAIT_FRAME : WidgetFrame.PREFIX;
        return key.startsWith(prefix) && type(key.substring(prefix.length())) == Type.SLOT;
    }

    public static void export(Context c, File target) throws IOException {
        Map<String, ?> data = new TreeMap<>(c.getSharedPreferences(FILE, Context.MODE_PRIVATE).getAll());
        Bindings bindings = new Bindings(c);
        Document doc = document(null, "device");
        Element root = doc.getDocumentElement();
        root.setAttribute("version", "1");
        for (Map.Entry<String, ?> entry : data.entrySet()) {
            String name = entry.getKey();
            boolean pending = name.startsWith(PENDING);
            String key = pending ? name.substring(PENDING.length()) : name;
            Type type = type(key);
            if (type == null) continue;
            Object value = entry.getValue();
            Element item = doc.createElement("item");
            item.setAttribute("key", key);
            String meta = null;
            if (pending) {
                if (type != Type.SLOT || data.containsKey(key) || !(value instanceof String)) continue;
                String[] fields = value.toString().split(":", 2);
                if (fields.length == 2) meta = metadata(fields[0], fields[1]);
            } else if (type == Type.SLOT && value instanceof Integer && (Integer) value > 0) {
                meta = bindings.lookup(key, (Integer) value);
            } else {
                if (value == null || !value.equals(scalar(type, key, value.toString()))) continue;
                item.setAttribute("value", value.toString());
            }
            if (type == Type.SLOT && !item.hasAttribute("value")) {
                if (meta == null) continue;
                int split = meta.indexOf(':');
                item.setAttribute("profile", meta.substring(0, split));
                item.setAttribute("provider", meta.substring(split + 1));
                Object raw = data.get((pending ? WAIT_FRAME : WidgetFrame.PREFIX) + key);
                if (raw instanceof String) {
                    String frame = (String) raw;
                    if (pending && bindFrame(key, frame, 1) != null) item.setAttribute("frame", frame);
                    if (!pending && validFrame(key, frame, (Integer) value))
                        item.setAttribute("frame", frame.substring(frame.indexOf(':', 2) + 1));
                }
            }
            root.appendChild(item);
        }
        write(doc, target);
    }

    public static void merge(Context c, File incoming, File output) throws IOException {
        Element snapshot = document(incoming, "device").getDocumentElement();
        if (!"1".equals(snapshot.getAttribute("version"))) throw new IOException("Unknown device backup version");
        File live = new File(c.getDataDir(), "shared_prefs/" + FILE + ".xml");
        File bak = new File(live.getPath() + ".bak");
        // Never instantiate SharedPreferences during startup. Android would cache
        // the pre-restore state and write it back over the file installed by the swap.
        Document doc = document(bak.exists() ? bak : live.exists() ? live : null, "map");
        Element root = doc.getDocumentElement();
        Map<String, Integer> local = new HashMap<>();
        for (Node n = root.getFirstChild(), next; n != null; n = next) {
            next = n.getNextSibling();
            if (!(n instanceof Element)) continue;
            Element item = (Element) n;
            String key = item.getAttribute("name");
            Type type = type(key);
            if (type == null && !frameKey(key) && !(key.startsWith(PENDING)
                    && type(key.substring(PENDING.length())) == Type.SLOT)) continue;
            if (type == Type.SLOT && "int".equals(item.getTagName())) {
                try {
                    int id = Integer.parseInt(item.getAttribute("value"));
                    if (id > 0) local.put(key, id);
                } catch (NumberFormatException stale) { /* Not a usable binding. */ }
            }
            root.removeChild(item);
        }

        Bindings bindings = new Bindings(c);
        Set<String> keys = new HashSet<>();
        Set<Integer> used = new HashSet<>();
        for (Node n = snapshot.getFirstChild(); n != null; n = n.getNextSibling()) {
            if (!(n instanceof Element)) continue;
            Element item = (Element) n;
            if (!"item".equals(item.getTagName())) continue;
            String key = item.getAttribute("key");
            Type type = type(key);
            if (type == null) continue;
            if (!keys.add(key)) throw new IOException("Duplicate device setting");
            Object value = scalar(type, key, item.getAttribute("value"));
            if (type == Type.SLOT && !item.hasAttribute("value")) {
                String meta = metadata(item.getAttribute("profile"), item.getAttribute("provider"));
                if (meta == null) continue;
                Integer id = local.get(key);
                boolean bound = id != null && meta.equals(bindings.lookup(key, id)) && used.add(id);
                String fields = item.getAttribute("frame");
                String frame = bindFrame(key, fields, bound ? id : 1);
                if (frame != null) {
                    Element geometry = doc.createElement("string");
                    geometry.setAttribute("name", (bound ? WidgetFrame.PREFIX : WAIT_FRAME) + key);
                    geometry.appendChild(doc.createTextNode(bound ? frame : fields));
                    root.appendChild(geometry);
                }
                if (bound) {
                    value = id;
                } else {
                    // Not an active slot. Keep the identity for a subsequent user-authorized
                    // rebind; never copy an ID from a backup or start a provider on boot.
                    key = PENDING + key;
                    value = meta;
                }
            }
            if (value == null) continue;
            Element result = doc.createElement(value instanceof Boolean ? "boolean"
                    : value instanceof Integer ? "int" : "string");
            result.setAttribute("name", key);
            if (value instanceof String) result.appendChild(doc.createTextNode((String) value));
            else result.setAttribute("value", value.toString());
            root.appendChild(result);
        }
        write(doc, output);
    }

    private static Document document(File input, String tag) throws IOException {
        try {
            DocumentBuilder builder = DocumentBuilderFactory.newInstance().newDocumentBuilder();
            if (input == null) {
                Document doc = builder.newDocument();
                doc.appendChild(doc.createElement(tag));
                return doc;
            }
            builder.setEntityResolver((publicId, systemId) -> { throw new SAXException("External XML"); });
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            try (FileInputStream in = new FileInputStream(input)) {
                byte[] buf = new byte[8192];
                int count;
                while ((count = in.read(buf)) != -1) {
                    if (bytes.size() + count > MAX_BYTES) throw new IOException("Device preferences too large");
                    bytes.write(buf, 0, count);
                }
            }
            String xml = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes.toByteArray())).toString();
            if (xml.contains("<!")) throw new IOException("XML declarations not allowed");
            Document doc = builder.parse(new InputSource(new StringReader(xml)));
            if (!tag.equals(doc.getDocumentElement().getTagName())) throw new IOException("Unexpected root");
            return doc;
        } catch (IOException error) {
            throw error;
        } catch (Exception error) {
            throw new IOException("Invalid device preferences", error);
        }
    }

    private static void write(Document doc, File target) throws IOException {
        try (FileOutputStream out = new FileOutputStream(target)) {
            Transformer writer = TransformerFactory.newInstance().newTransformer();
            writer.setOutputProperty(OutputKeys.ENCODING, "UTF-8");
            writer.transform(new DOMSource(doc), new StreamResult(out));
        } catch (Exception error) {
            throw new IOException("Cannot write device preferences", error);
        }
    }
}
