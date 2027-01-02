package app.lawnchair.personal;

import android.app.WallpaperManager;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.util.Xml;
import app.lawnchair.ui.preferences.visual.SurfaceEffects;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Map;
import java.util.TreeMap;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;
import org.xmlpull.v1.XmlSerializer;

/** Studio designs, surface effects and the four recent images used by WallpaperService. */
public final class StudioBackup {
    private static final int LAYOUT = 1, WALLPAPER = 2, COUNT = 4;
    private static final String STUDIO = "wallpaper_studio", EFFECTS = "home_effects_v5";
    private static final String ID = "wallpaper_id";

    private StudioBackup() {}

    /** Prefer the full image. A missing wallpaper must not abort a layout backup. */
    public static Drawable drawable(Context context) {
        try {
            WallpaperManager manager = WallpaperManager.getInstance(context);
            if (manager.getWallpaperInfo() != null) return null;
            try {
                Drawable full = manager.getDrawable();
                if (full != null) return full;
            } catch (SecurityException unavailable) {
                // The gallery may still own a local copy of this exact wallpaper.
            }
            if (currentSource(context, manager) > 0) {
                Bitmap photo = SurfaceEffects.INSTANCE.readSource(context, 2048);
                if (photo != null) return new BitmapDrawable(context.getResources(), photo);
            }
        } catch (SecurityException denied) {
            // Permission may have changed since opening the backup picker.
        }
        return null;
    }

    public static void setWallpaper(Context context, Bitmap photo) throws IOException {
        if (photo == null || photo.isRecycled()) throw new IOException("Invalid wallpaper");
        int id = WallpaperManager.getInstance(context).setBitmap(photo, null, true,
                WallpaperManager.FLAG_SYSTEM);
        if (id <= 0) throw new IOException("Wallpaper not installed");
        // Android assigned a new ID. Rebuild the authorized local blur source for it.
        SurfaceEffects.rememberWallpaper(context, photo);
    }

    private static int currentSource(Context context, WallpaperManager manager) {
        int id = manager.getWallpaperId(WallpaperManager.FLAG_SYSTEM);
        Object saved = context.getSharedPreferences(EFFECTS, 0).getAll().get(ID);
        if (id <= 0 || !Integer.valueOf(id).equals(saved)) return -1;
        return new File(context.getNoBackupFilesDir(), "v5_wallpaper_small.jpg").isFile() ? id : -1;
    }

    private static String recent(int index) { return "wallpaper_recent_" + index + ".jpg"; }

    public static void files(Context c, Map<String, File> files, boolean restoring, int contents)
            throws IOException {
        if ((contents & LAYOUT) == 0) return;
        File prefs = new File(c.getApplicationInfo().dataDir, "shared_prefs");
        File temp = new File(c.getCacheDir(), "personal-export");
        for (String base : new String[]{STUDIO, EFFECTS}) {
            String name = base + ".xml";
            File target = new File(restoring ? prefs : temp, name);
            if (!restoring) {
                // SharedPreferences.apply() publishes in memory before its async disk write.
                if (!temp.isDirectory() && !temp.mkdirs()) throw new IOException("No export directory");
                Map<String, Object> values = new TreeMap<>(c.getSharedPreferences(base, 0).getAll());
                values.remove(ID);
                save(target, values);
            }
            files.put(name, target);
        }
        if (restoring) {
            if ((contents & WALLPAPER) != 0) {
                for (int i = 0; i < COUNT; ++i) files.put(recent(i), new File(directory(c), recent(i)));
            }
        } else {
            File db = new File(temp, "preferences");
            if (db.equals(files.get("preferences")) && db.isFile()) {
                history(c, db, temp, files, contents);
            }
        }
    }

    /** Staging only. SharedPreferences and DB replacement belong to Lawnchair's startup swap. */
    public static void prepare(Context c, File stage, int contents) throws IOException {
        if ((contents & LAYOUT) == 0) return;
        for (String base : new String[]{STUDIO, EFFECTS}) {
            File source = new File(stage, base + ".xml");
            if (!source.isFile()) continue; // native/older archive
            Map<String, Object> values = load(source, STUDIO.equals(base));
            if (EFFECTS.equals(base)) {
                values.remove(ID);
                try {
                    int id = currentSource(c, WallpaperManager.getInstance(c));
                    if (id > 0) values.put(ID, id);
                } catch (SecurityException ignored) {
                    // No cache key is safer than using a previous device's wallpaper ID.
                }
            }
            save(source, values);
        }
        history(c, new File(stage, "preferences"), stage, null, contents);
    }

    private static void save(File file, Map<String, Object> values) throws IOException {
        try (FileOutputStream out = new FileOutputStream(file)) {
            XmlSerializer xml = Xml.newSerializer();
            xml.setOutput(out, "UTF-8");
            xml.startDocument("UTF-8", true);
            xml.startTag(null, "map");
            for (Map.Entry<String, Object> e : values.entrySet()) {
                Object value = e.getValue();
                String tag = value instanceof String ? "string" : value instanceof Integer ? "int" :
                        value instanceof Boolean ? "boolean" : null;
                if (tag == null) throw new IOException("Unexpected Studio preference type");
                xml.startTag(null, tag).attribute(null, "name", e.getKey());
                if (value instanceof String) xml.text((String) value);
                else xml.attribute(null, "value", value.toString());
                xml.endTag(null, tag);
            }
            xml.endTag(null, "map");
            xml.endDocument();
        }
    }

    private static Map<String, Object> load(File file, boolean studio) throws IOException {
        Map<String, Object> values = new TreeMap<>();
        try (FileInputStream input = new FileInputStream(file)) {
            XmlPullParser xml = Xml.newPullParser();
            if (xml.getFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL)) {
                xml.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false);
            }
            xml.setInput(input, "UTF-8");
            xml.nextTag();
            xml.require(XmlPullParser.START_TAG, null, "map");
            while (xml.nextTag() == XmlPullParser.START_TAG) {
                String key = xml.getAttributeValue(null, "name");
                String type = xml.getName();
                if (key == null || values.containsKey(key)) throw new IOException("Invalid Studio key");
                if (studio && "string".equals(type)) {
                    values.put(key, xml.nextText());
                    continue;
                }
                String value = xml.getAttributeValue(null, "value");
                boolean flag = "drawer_3d".equals(key) || "dock_floating".equals(key)
                        || "dock_paused_blur".equals(key) || "glance_half".equals(key)
                        || "glance_transparent".equals(key);
                if (!studio && flag && "boolean".equals(type) &&
                        ("true".equals(value) || "false".equals(value))) {
                    values.put(key, Boolean.valueOf(value));
                } else if (!studio && !flag && "int".equals(type)) {
                    values.put(key, Integer.valueOf(value));
                } else throw new IOException("Invalid Studio preference");
                xml.nextTag();
                xml.require(XmlPullParser.END_TAG, null, type);
            }
            xml.require(XmlPullParser.END_TAG, null, "map");
            if (xml.next() != XmlPullParser.END_DOCUMENT) throw new IOException("Trailing Studio data");
        } catch (XmlPullParserException | NumberFormatException e) {
            throw new IOException("Invalid Studio XML", e);
        }
        return values;
    }

    private static File directory(Context c) {
        return new File(c.getFilesDir(), "wallpapers");
    }

    private static boolean image(File file) {
        if (!file.isFile() || Files.isSymbolicLink(file.toPath())
                || file.length() == 0 || file.length() > 12L * 1024 * 1024) return false;
        // WallpaperService saves PNG bytes even though its filenames use .jpg.
        BitmapFactory.Options info = new BitmapFactory.Options();
        info.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file.getPath(), info);
        return ("image/jpeg".equals(info.outMimeType) || "image/png".equals(info.outMimeType))
                && info.outWidth > 0 && info.outHeight > 0
                && info.outWidth <= 8192 && info.outHeight <= 8192
                && (long) info.outWidth * info.outHeight <= 24000000;
    }

    /** Only follow names WallpaperService could have generated in this installation. */
    private static File local(File dir, String path) throws IOException {
        if (path == null) return null;
        String name = new File(path).getName();
        if (!name.matches("wallpaper_(-?[0-9]{1,10}|recent_[0-3])\\.jpg")) return null;
        File file = new File(dir, name);
        // Android itself may alias /data/user/0 and /data/data. Only the children
        // below Context.getFilesDir() must be direct, private files.
        return file.getPath().equals(path) && !Files.isSymbolicLink(dir.toPath())
                && image(file) ? file : null;
    }

    /** Rebase the Room index in a private copy. Never open an archived path as a destination. */
    private static void history(Context c, File db, File stage, Map<String, File> export,
            int contents) throws IOException {
        boolean[] used = new boolean[COUNT];
        if (db.isFile()) {
            if (Files.isSymbolicLink(db.toPath()) || Files.isSymbolicLink(stage.toPath())) {
                throw new IOException("Unexpected database path");
            }
            try (SQLiteDatabase copy = SQLiteDatabase.openDatabase(db.getPath(), null,
                    SQLiteDatabase.OPEN_READWRITE | SQLiteDatabase.NO_LOCALIZED_COLLATORS)) {
                boolean indexed = false;
                try (Cursor tables = copy.rawQuery("SELECT type FROM sqlite_master WHERE " +
                        "name='Wallpapers' COLLATE NOCASE OR type='trigger'", null)) {
                    while (tables.moveToNext()) {
                        if (!"table".equals(tables.getString(0))) throw new IOException("Invalid wallpaper table");
                        indexed = true;
                    }
                }
                if (indexed) rebase(copy, directory(c), stage, export, used, (contents & WALLPAPER) != 0);
            } catch (RuntimeException failure) {
                throw new IOException("Cannot read wallpaper history", failure);
            }
        }
        if (export == null) {
            for (int i = 0; i < COUNT; ++i) {
                if (!used[i]) Files.deleteIfExists(new File(stage, recent(i)).toPath());
            }
        }
    }

    private static void rebase(SQLiteDatabase db, File dir, File stage, Map<String, File> export,
            boolean[] used, boolean include) throws IOException {
        long[] ids = new long[COUNT];
        String[] paths = new String[COUNT];
        int count = 0;
        try (Cursor rows = db.rawQuery("SELECT id,imagePath FROM Wallpapers " +
                "ORDER BY timestamp DESC,id DESC LIMIT 4", null)) {
            while (rows.moveToNext()) {
                ids[count] = rows.getLong(0);
                paths[count++] = rows.getString(1);
            }
        }
        // Remove invalid and excess rows without deleting any of the user's files.
        db.execSQL("DELETE FROM Wallpapers WHERE id NOT IN (SELECT id FROM Wallpapers " +
                "ORDER BY timestamp DESC,id DESC LIMIT 4)");
        int emitted = 0;
        for (int i = 0; i < count; ++i) {
            String name = recent(export == null ? i : emitted), replacement = null;
            if (export != null && include) {
                File image = local(dir, paths[i]);
                if (image != null) {
                    File snapshot = new File(stage, name);
                    Files.copy(image.toPath(), snapshot.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                    export.put(name, snapshot);
                    emitted++;
                    replacement = name;
                }
            } else if (export == null) {
                if (include && name.equals(paths[i])) {
                    if (!image(new File(stage, name))) throw new IOException("Invalid recent wallpaper");
                    used[i] = true;
                    replacement = new File(dir, name).getPath();
                } else if (local(dir, paths[i]) != null) {
                    replacement = paths[i]; // old native backup on the same device
                }
            }
            if (replacement == null) db.execSQL("DELETE FROM Wallpapers WHERE id=?", new Object[]{ids[i]});
            else db.execSQL("UPDATE Wallpapers SET imagePath=? WHERE id=?", new Object[]{replacement, ids[i]});
        }
    }
}
