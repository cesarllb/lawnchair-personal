package app.lawnchair.personal;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.util.Xml;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/** Adds Personal files to Lawnchair's layout option. Only the stock cold-start swap writes live files. */
public final class PersonalBackup {
    private static final String LIST = "personal-v1.list", DEVICE = "personal-device-v1.xml";
    private static final String DOCK = "dock_quick_v1.xml", SHELF = "folder_shelf_ui.xml";
    private static final String DB = "launcher.db", ROOM = "preferences";
    private static final String[] REQUIRED = {
        DB, DEVICE, DOCK, SHELF, "home_effects_v5.xml", "wallpaper_studio.xml"
    };
    private static final int LIMIT = 128 * 1024 * 1024;
    private PersonalBackup() {}

    public static Map<String, File> destinations(Context c, Map<String, File> original) throws IOException {
        Map<String, File> all = new LinkedHashMap<>(original);
        File prefs = new File(c.getDataDir(), "shared_prefs");
        all.put(DOCK, new File(prefs, DOCK));
        all.put(SHELF, new File(prefs, SHELF));
        all.put(DEVICE, new File(prefs, "com.android.launcher3.device.prefs.xml"));
        StudioBackup.files(c, all, true, 3);
        // Only for extraction. prepare() consumes the list before the ready marker.
        all.put(LIST, new File(c.getCacheDir(), LIST));
        return all;
    }

    public static void checkNew(File target) throws IOException {
        if (target.exists()) throw new IOException("Duplicate backup entry: " + target.getName());
    }

    public static long copy(InputStream input, OutputStream out) throws IOException {
        byte[] buffer = new byte[32768];
        int size = 0;
        for (int n; (n = input.read(buffer)) != -1;) {
            size += n;
            if (size > LIMIT) throw new IOException("Backup entry too large");
            out.write(buffer, 0, n);
        }
        return size;
    }

    private static void clean(File dir) throws IOException {
        File[] files = dir.listFiles();
        if (files != null) for (File file : files) Files.deleteIfExists(file.toPath());
        Files.deleteIfExists(dir.toPath());
    }

    private static void snapshot(File source, File target) throws IOException {
        Files.copy(source.toPath(), target.toPath());
        if (!DB.equals(target.getName()) && !ROOM.equals(target.getName())) return;
        // Copy committed WAL frames if still present. SQLite rebuilds the private
        // copy's shared-memory index. Never checkpoint, close or rename a live DB here.
        File wal = new File(source.getPath() + "-wal");
        if (wal.length() > 0) {
            Files.copy(wal.toPath(), new File(target.getPath() + "-wal").toPath());
        }
        try (SQLiteDatabase db = SQLiteDatabase.openDatabase(target.getPath(), null,
                SQLiteDatabase.OPEN_READWRITE | SQLiteDatabase.NO_LOCALIZED_COLLATORS)) {
            if (wal.length() > 0 || db.isWriteAheadLoggingEnabled()) {
                try (Cursor checkpoint = db.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null)) {
                    if (!checkpoint.moveToFirst() || checkpoint.getInt(0) != 0)
                        throw new IOException("Busy snapshot");
                }
            }
            try (Cursor check = db.rawQuery("PRAGMA quick_check(1)", null)) {
                if (!check.moveToFirst() || !"ok".equals(check.getString(0)))
                    throw new IOException("Inconsistent database snapshot");
            }
        }
    }

    private static void flush(Context c, String name) throws IOException {
        String base = name.substring(0, name.length() - 4);
        if (!c.getSharedPreferences(base, 0).edit().commit()) throw new IOException("Preferences busy");
    }

    public static synchronized void write(Context c, Map<String, File> original, int contents,
            ZipOutputStream zip) throws IOException {
        if ((contents & 1) == 0) return;
        File temp = new File(c.getCacheDir(), "personal-export");
        clean(temp);
        if (!temp.mkdir()) throw new IOException("Cannot create snapshot directory");
        try {
            Map<String, File> files = new TreeMap<>();
            for (Map.Entry<String, File> entry : original.entrySet()) {
                String name = entry.getKey();
                if (name.endsWith(".xml")) flush(c, name);
                if (!entry.getValue().isFile()) continue;
                File target = new File(temp, name);
                snapshot(entry.getValue(), target);
                files.put(name, target);
            }
            for (String name : new String[]{DOCK, SHELF}) {
                flush(c, name);
                File src = new File(c.getDataDir(), "shared_prefs/" + name);
                File file = new File(temp, name);
                if (src.isFile()) snapshot(src, file);
                else Files.write(file.toPath(), "<map/>".getBytes(StandardCharsets.UTF_8));
                files.put(name, file);
            }
            File device = new File(temp, DEVICE);
            DeviceBackup.export(c, device);
            files.put(DEVICE, device);
            StudioBackup.files(c, files, false, contents);
            byte[] list = manifest(files);
            for (Map.Entry<String, File> entry : files.entrySet()) {
                zip.putNextEntry(new ZipEntry(entry.getKey()));
                try (FileInputStream in = new FileInputStream(entry.getValue())) { copy(in, zip); }
                zip.closeEntry();
            }
            zip.putNextEntry(new ZipEntry(LIST));
            zip.write(list);
            zip.closeEntry();
        } finally {
            clean(temp);
        }
    }

    // The index is a corruption check, not authentication. The ZIP never supplies a destination path.
    private static byte[] manifest(Map<String, File> files) throws IOException {
        for (String name : REQUIRED)
            if (!files.containsKey(name)) throw new IOException("Missing backup entry: " + name);
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException error) {
            throw new IOException(error);
        }
        StringBuilder list = new StringBuilder();
        byte[] buffer = new byte[32768];
        for (Map.Entry<String, File> entry : files.entrySet()) {
            try (FileInputStream in = new FileInputStream(entry.getValue())) {
                for (int n; (n = in.read(buffer)) != -1;) digest.update(buffer, 0, n);
            }
            for (byte b : digest.digest()) {
                list.append(Character.forDigit((b >> 4) & 15, 16)).append(Character.forDigit(b & 15, 16));
            }
            list.append("  ").append(entry.getKey()).append('\n');
        }
        return list.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static void checkPreferences(File file) throws IOException {
        if (file.length() > 2 * 1024 * 1024) throw new IOException("Preferences too large");
        try (FileInputStream in = new FileInputStream(file)) {
            XmlPullParser p = Xml.newPullParser();
            p.setInput(in, "UTF-8");
            p.nextTag();
            p.require(XmlPullParser.START_TAG, null, "map");
            while (p.nextTag() == XmlPullParser.START_TAG) {
                String key = p.getAttributeValue(null, "name");
                if (key == null) throw new IOException("Missing preference key");
                if (SHELF.equals(file.getName()) && key.endsWith(":folded")) {
                    p.require(XmlPullParser.START_TAG, null, "boolean");
                    p.nextTag();
                    p.require(XmlPullParser.END_TAG, null, "boolean");
                } else {
                    p.require(XmlPullParser.START_TAG, null, "string");
                    p.nextText();
                }
            }
            p.require(XmlPullParser.END_TAG, null, "map");
            if (p.next() != XmlPullParser.END_DOCUMENT) throw new IOException("Invalid preference file");
        } catch (XmlPullParserException error) {
            throw new IOException("Invalid preferences", error);
        }
    }

    public static void prepare(Context c, File stage, int contents) throws IOException {
        if ((contents & 1) == 0) throw new IOException("Unexpected layout");
        File index = new File(stage, LIST);
        Map<String, File> files = new TreeMap<>();
        for (String name : destinations(c, new LinkedHashMap<>()).keySet()) {
            if (!index.isFile() && new File(stage, name).exists()) throw new IOException("Missing Personal index");
        }
        if (!new File(stage, DB).isFile()) throw new IOException("Missing home layout");
        if (!index.isFile()) return; // Native and pre-8.6 layouts have no Personal entries.
        File[] entries = stage.listFiles();
        if (entries == null) throw new IOException("No staging directory");
        for (File f : entries) if (!index.equals(f)) files.put(f.getName(), f);
        if (index.length() > 8192 || !Arrays.equals(manifest(files), Files.readAllBytes(index.toPath())))
            throw new IOException("Invalid backup index");
        checkPreferences(files.get(DOCK));
        checkPreferences(files.get(SHELF));
        File merged = new File(stage, "merged-device.tmp");
        DeviceBackup.merge(c, files.get(DEVICE), merged);
        Files.move(merged.toPath(), files.get(DEVICE).toPath(), StandardCopyOption.REPLACE_EXISTING);
        StudioBackup.prepare(c, stage, contents);
        Files.delete(index.toPath());
    }
}
