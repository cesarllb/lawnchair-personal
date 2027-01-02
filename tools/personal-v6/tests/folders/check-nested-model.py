"""Exercise the actual nested loader, migration and SQL cleanup without Android."""
from pathlib import Path
import runpy
import sqlite3
import subprocess
from tempfile import TemporaryDirectory

folders = Path(__file__).resolve().parents[2] / 'folders'
patch = runpy.run_path(str(folders / 'nested_model.py'))
db = sqlite3.connect(':memory:')
db.execute('CREATE TABLE favorites (_id INTEGER PRIMARY KEY, container INTEGER, itemType INTEGER)')
db.executemany('INSERT INTO favorites VALUES (?,?,?)', [
    (1, -100, 2), (2, 1, 2), (3, 2, 2), (4, 3, 0), (5, 1, 2),
    (6, -100, 2), (7, 99, 0), (8, 99, 2), (9, 8, 0)])
for _ in range(2):
    for rule in ('EMPTY', 'ORPHANS'):
        db.execute('DELETE FROM favorites WHERE ' + patch[rule])
assert [r[0] for r in db.execute('SELECT _id FROM favorites ORDER BY _id')] == [1, 2, 3, 4, 5, 8, 9]

with TemporaryDirectory() as tmp:
    def stub(name, body):
        path = Path(tmp, *name.split('.')).with_suffix('.java')
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text('package ' + name.rsplit('.', 1)[0] + ';\n' + body)

    model = 'com.android.launcher3.model.'
    stub(model + 'data.ItemInfo', '''
public class ItemInfo {
    public int id, container, rank, screenId, cellX, cellY, spanX, spanY;
}''')
    stub(model + 'data.FolderInfo', '''
public class FolderInfo extends ItemInfo {
    private final java.util.ArrayList<ItemInfo> list = new java.util.ArrayList<>();
    public FolderInfo(int id,int parent){ this.id=id; container=parent; }
    public java.util.ArrayList<ItemInfo> getContents(){ return list; }
}''')
    stub('android.util.SparseArray', '''
public class SparseArray<T> extends java.util.LinkedHashMap<Integer,T> {
    public T valueAt(int pos){return new java.util.ArrayList<T>(values()).get(pos);}
}''')
    stub('android.content.ContentValues', '''
public class ContentValues extends java.util.HashMap<String,Object>{
    public Integer getAsInteger(String key){return (Integer)get(key);}
}''')
    stub('android.net.Uri', 'public class Uri {public static String encode(String s){return s;}}')
    stub('android.database.Cursor', '''
import android.content.ContentValues;
public class Cursor implements AutoCloseable {
    final String[] keys={"_id","intent","itemType","title","options"};
    public final java.util.List<ContentValues> rows=new java.util.ArrayList<>();
    public ContentValues row;
    int next;
    public boolean moveToNext(){if(next==rows.size())return false; row=rows.get(next++);return true;}
    public int getInt(int i){return row.getAsInteger(keys[i]);}
    public String getString(int i){return (String)row.get(keys[i]);}
    public void close(){}
}''')
    stub('android.database.DatabaseUtils', '''
public class DatabaseUtils {
    public static void cursorRowToContentValues(Cursor c,android.content.ContentValues v){v.putAll(c.row);}
    public static long longForQuery(android.database.sqlite.SQLiteDatabase db,String query,String[] args){return 8;}
}''')
    stub('android.database.sqlite.SQLiteDatabase', '''
import android.content.ContentValues;
import android.database.Cursor;
public class SQLiteDatabase {
    public final java.util.List<ContentValues> src=new java.util.ArrayList<>(), dst=new java.util.ArrayList<>();
    public Cursor query(String table,String[] cols,String where,String[] args,String a,String b,String order){
        assert table.equals("src") && where.equals("container=?");
        Cursor c=new Cursor();
        for(ContentValues row:src) if(row.get("container").toString().equals(args[0]))c.rows.add(row);
        return c;
    }
    public long insertOrThrow(String table,String nullColumn,ContentValues row){
        assert table.equals("dst");
        dst.add(row); return row.getAsInteger("_id");
    }
    public int update(String table,ContentValues v,String where,String[] args) {
        assert where.contains("NOT EXISTS") && args[1].equals(args[2]);
        return args[1].equals("99") ? 1 : 0;
    }
}''')
    stub(model + 'DatabaseHelper', '''
import android.database.sqlite.SQLiteDatabase;
public class DatabaseHelper {
    private int count=20;
    public int generateNewItemId(){return ++count;}
    private final SQLiteDatabase db=new SQLiteDatabase();
    public SQLiteDatabase getWritableDatabase(){return db;}
}''')
    stub('test.Check', '''
import com.android.launcher3.model.DatabaseHelper;
import com.android.launcher3.model.data.*;
import app.lawnchair.personal.NestedModel;
import android.database.Cursor;
import android.content.ContentValues;
import android.util.SparseArray;
import java.util.*;
public class Check {
    static ContentValues row(int id,int type,int parent) {
        ContentValues v=new ContentValues();
        v.put("_id",id); v.put("itemType",type); v.put("container",parent);
        v.put("options",64); v.put("rank",2); v.put("title","folder");
        return v;
    }
    public static void main(String[] args) {
        DatabaseHelper helper=new DatabaseHelper();
        var db=helper.getWritableDatabase();
        for(boolean reverse:new boolean[]{false,true}) {
            FolderInfo a=new FolderInfo(1,-100), b=new FolderInfo(2,1), c=new FolderInfo(3,2);
            FolderInfo orphan=new FolderInfo(4,99), hidden=new FolderInfo(5,98);
            b.rank=6;
            c.getContents().add(new ItemInfo());
            SparseArray<ItemInfo> items=new SparseArray<>();
            List<FolderInfo> folders=Arrays.asList(a,b,c,orphan,hidden);
            if(reverse) Collections.reverse(folders);
            for(FolderInfo f:folders)items.put(f.id,f);
            NestedModel.link(items,db);
            NestedModel.link(items,db);
            assert a.getContents().equals(List.of(b)) && b.getContents().equals(List.of(c));
            assert c.getContents().size()==1 && b.rank==6;
            assert orphan.container==-100 && orphan.screenId==8 && hidden.container==98;
            assert !NestedModel.canNest(a,c) && !NestedModel.canNest(b,b);
            assert NestedModel.canNest(c,a);
            a.getContents().clear(); b.getContents().clear();
            a.container=2;
            NestedModel.link(items,db);
            assert !a.getContents().contains(b) || !b.getContents().contains(a);
        }
        ContentValues folder=row(2,2,1);
        db.src.add(row(3,2,2)); db.src.add(row(4,0,3)); db.src.add(row(5,10,3));
        db.src.add(row(6,0,5)); db.src.add(row(7,0,5));
        Cursor cursor=new Cursor(); cursor.row=folder;
        String before=NestedModel.migrationKey(db,"src",cursor);
        db.src.get(1).put("intent","changedApp");
        assert !before.equals(NestedModel.migrationKey(db,"src",cursor));
        folder.put("_id",16);
        NestedModel.copyBranch(helper,folder,2,"src","dst",List.of(21));
        assert db.dst.size()==5;
        int[] parents={16,22,22,24,24};
        for(int i=0;i<5;i++) {
            ContentValues v=db.dst.get(i);
            assert v.getAsInteger("container")==parents[i] && v.getAsInteger("_id")==22+i;
            assert v.getAsInteger("rank")==2 && v.getAsInteger("options")==64;
        }
        assert db.src.get(0).getAsInteger("container")==2;
        String filter="_id IN (1,2,5)";
        assert NestedModel.migrationRemoval("favorites_tmp",filter).equals(filter);
        System.out.println(NestedModel.migrationRemoval("favorites",filter));
    }
}''')
    subprocess.run(['javac', '-d', tmp, *Path(tmp).rglob('*.java'),
                    folders / 'java/app/lawnchair/personal/NestedModel.java'], check=True)
    clause = subprocess.check_output(['java', '-ea', '-cp', tmp, 'test.Check'], text=True)
    db.execute('DELETE FROM favorites WHERE ' + clause)
    assert list(db.execute('SELECT _id FROM favorites ORDER BY _id')) == [(8,), (9,)]
print('Nested folder loading, cycles, grid migration and cleanup passed')
