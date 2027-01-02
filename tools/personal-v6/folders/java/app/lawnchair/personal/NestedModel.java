package app.lawnchair.personal;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.DatabaseUtils;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import android.util.SparseArray;

import com.android.launcher3.model.DatabaseHelper;
import com.android.launcher3.model.data.FolderInfo;
import com.android.launcher3.model.data.ItemInfo;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;

/** Folder rows keep their original id. Only their container, position and span change. */
public final class NestedModel {
    private static final int DESKTOP = -100, FOLDER = 2, PAIR = 10;

    private NestedModel() {}

    /** Check the loaded subtree, including descendants which have no desktop view. */
    public static boolean canNest(FolderInfo child, FolderInfo destination) {
        if (child == null || destination == null || child.id < 0 || destination.id < 0) {
            return false;
        }
        ArrayDeque<FolderInfo> queue = new ArrayDeque<>();
        HashSet<Integer> seen = new HashSet<>();
        queue.add(child);
        while (!queue.isEmpty()) {
            FolderInfo folder = queue.remove();
            if (folder.id == destination.id || !seen.add(folder.id)) return false;
            for (ItemInfo item : folder.getContents()) {
                if (item instanceof FolderInfo) queue.add((FolderInfo) item);
            }
        }
        return true;
    }

    /** Called after the cursor is exhausted and before native rank sorting and icon loading. */
    public static void link(SparseArray<ItemInfo> items, SQLiteDatabase db) {
        for (int i = 0; i < items.size(); i++) {
            ItemInfo item = items.valueAt(i);
            if (!(item instanceof FolderInfo) || item.id < 0 || item.container < 0) continue;
            ItemInfo parent = items.get(item.container);
            if (parent == null) {
                // A temporary profile filter, or an out-of-bounds dock item, can also
                // be absent from memory. Never move a child of a surviving row.
                recover(item, db);
            } else if (parent instanceof FolderInfo) {
                FolderInfo folder = (FolderInfo) parent;
                if (folder.getContents().contains(item)) continue;
                if (canNest((FolderInfo) item, folder)) folder.getContents().add(item);
            }
        }
    }

    private static void recover(ItemInfo item, SQLiteDatabase db) {
        int screen = (int) DatabaseUtils.longForQuery(db,
                "SELECT MAX(0, IFNULL(MAX(screen),0))+1 FROM favorites WHERE container=-100", null);
        ContentValues values = new ContentValues();
        values.put("container", DESKTOP);
        values.put("screen", screen);
        values.put("spanX", 1);
        values.put("spanY", 1);
        values.put("cellX", 0);
        values.put("cellY", 0);
        values.put("rank", 0);
        String parent = Integer.toString(item.container);
        if (db.update("favorites", values, "_id=? AND itemType=2 AND container=? " +
                "AND NOT EXISTS (SELECT 1 FROM favorites WHERE _id=?)",
                new String[]{Integer.toString(item.id), parent, parent}) == 1) {
            item.container = DESKTOP;
            item.screenId = screen;
            item.cellX = item.cellY = item.rank = 0;
            item.spanX = item.spanY = 1;
        }
    }

    // Grid migration compares folder contents by intent. A folder row has no
    // intent, so give it a stable, local comparison key, never a stored intent.
    private static final String[] COLUMNS = {"_id", "intent", "itemType", "title", "options"};

    public static String migrationKey(SQLiteDatabase db, String table, Cursor row) {
        if (row.getInt(2) != FOLDER) return row.getString(1);
        try {
            return branchKey(db, table, row);
        } catch (RuntimeException unavailable) {
            // DbReader deletes a row on exceptions. Force a fresh migration
            // instead of dropping the folder on a failed comparison query.
            return "lawnchair-nested:" + table + "/" + row.getInt(0);
        }
    }

    private static String branchKey(SQLiteDatabase db, String table, Cursor row) {
        StringBuilder key = new StringBuilder();
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        HashSet<Integer> seen = new HashSet<>();
        append(key, row);
        queue.add(row.getInt(0));
        while (!queue.isEmpty()) {
            int parent = queue.remove();
            if (!seen.add(parent)) continue;
            key.append('[');
            try (Cursor children = query(db, table, parent, COLUMNS)) {
                while (children.moveToNext()) {
                    append(key, children);
                    int type = children.getInt(2);
                    if (type == FOLDER || type == PAIR) queue.add(children.getInt(0));
                }
            }
            key.append(']');
        }
        return "lawnchair-nested:" + Uri.encode(key.toString());
    }

    private static void append(StringBuilder key, Cursor row) {
        key.append(row.getInt(2)).append('/').append(row.getInt(4)).append('/');
        String label = row.getInt(2) == FOLDER ? row.getString(3) : row.getString(1);
        key.append(label == null ? -1 : label.length()).append(':').append(label);
    }

    private static Cursor query(SQLiteDatabase db, String table, int parent, String[] columns) {
        return db.query(table, columns, "container=?", new String[]{Integer.toString(parent)},
                null, null, "rank, _id");
    }

    /** The destination may contain a previous version of this branch. Include
     * descendants only where the native diff selected BOTH a parent and its
     * child folder for replacement. Never expand a source-table deletion. */
    public static String migrationRemoval(String table, String selection) {
        if (!"favorites".equals(table)) return selection;
        return "_id IN (WITH RECURSIVE selected(id) AS (" +
                "SELECT _id FROM favorites WHERE " + selection + "), " +
                "branch(id) AS (SELECT _id FROM favorites WHERE itemType=2 " +
                "AND _id IN selected AND container IN selected UNION " +
                "SELECT f._id FROM favorites f JOIN branch ON f.container=branch.id) " +
                "SELECT id FROM selected UNION SELECT id FROM branch)";
    }

    /** Both native grid migrators copy just the root and its direct children.
     * Copy each nested branch under the new id, within their existing transaction. */
    public static void copyBranch(DatabaseHelper helper, ContentValues row, int oldId,
                                  String source, String target, List<Integer> reserved) {
        if (!Integer.valueOf(FOLDER).equals(row.getAsInteger("itemType"))) return;
        SQLiteDatabase db = helper.getWritableDatabase();
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        HashSet<Integer> seen = new HashSet<>();
        queue.add(new int[]{oldId, row.getAsInteger("_id")});
        while (!queue.isEmpty()) {
            int[] parent = queue.remove();
            if (!seen.add(parent[0])) continue;
            try (Cursor cursor = query(db, source, parent[0], null)) {
                while (cursor.moveToNext()) {
                    ContentValues child = new ContentValues();
                    DatabaseUtils.cursorRowToContentValues(cursor, child);
                    int newId;
                    do {
                        newId = helper.generateNewItemId();
                    } while (reserved.contains(newId));
                    int kind = child.getAsInteger("itemType");
                    if (kind == FOLDER || kind == PAIR) {
                        queue.add(new int[]{child.getAsInteger("_id"), newId});
                    }
                    child.put("_id", newId);
                    child.put("container", parent[1]);
                    db.insertOrThrow(target, null, child);
                }
            }
        }
    }
}
