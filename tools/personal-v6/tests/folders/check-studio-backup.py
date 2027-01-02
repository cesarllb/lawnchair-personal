"""JVM layout and Studio restore round-trip using SQLite and KXml from Gradle's local cache."""
from pathlib import Path
from subprocess import run
from tempfile import TemporaryDirectory
import os

source = Path(__file__).resolve().parents[2] / 'folders/java/app/lawnchair/personal/StudioBackup.java'
cache = Path(os.environ.get('GRADLE_USER_HOME', Path.home() / '.gradle')) / 'caches/modules-2/files-2.1'


def jar(group, artifact):
    matches = sorted((cache / group / artifact).glob('*/*/' + artifact + '-[0-9]*.jar'))
    return next(str(p) for p in matches if not p.name.endswith(('-sources.jar', '-javadoc.jar')))


classpath = os.pathsep.join([jar('org.xerial', 'sqlite-jdbc'), jar('net.sf.kxml', 'kxml2')])
with TemporaryDirectory() as tmp:
    def java(name, body):
        path = Path(tmp, *name.split('.')).with_suffix('.java')
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text('package ' + name.rsplit('.', 1)[0] + ';\n' + body)

    java('android.content.Context', '''
import java.io.File;
import java.util.*;
public class Context {
    public String dataDir;
    public final Map<String,Context> prefs = new HashMap<>();
    public final Map<String,Object> data = new HashMap<>();
    public Context getApplicationInfo(){return this;}
    public File getDataDir(){return new File(dataDir);}
    public Context edit(){return this;}
    public boolean commit(){return true;}
    public Context getSharedPreferences(String name,int mode){return prefs.computeIfAbsent(name,n->new Context());}
    public Map<String,?> getAll(){return data;}
    public File getFilesDir(){return new File(dataDir,"files");}
    public File getCacheDir(){return new File(dataDir,"cache");}
    public File getNoBackupFilesDir(){return new File(dataDir,"no_backup");}
    public Object getResources(){return null;}
}''')
    java('android.graphics.Bitmap', 'public class Bitmap {public boolean isRecycled(){return false;}}')
    java('android.graphics.BitmapFactory', '''
public class BitmapFactory {
    public static class Options {public boolean inJustDecodeBounds; public String outMimeType; public int outWidth,outHeight;}
    public static void decodeFile(String path,Options o){
        assert o.inJustDecodeBounds;
        try {
            java.awt.image.BufferedImage i=javax.imageio.ImageIO.read(new java.io.File(path));
            if(i!=null){o.outWidth=i.getWidth();o.outHeight=i.getHeight();o.outMimeType="image/png";}
        }catch(java.io.IOException e){throw new AssertionError(e);}
    }
}''')
    java('android.graphics.drawable.Drawable', 'public class Drawable {}')
    java('android.graphics.drawable.BitmapDrawable', '''
public class BitmapDrawable extends Drawable {public BitmapDrawable(Object r,android.graphics.Bitmap image){}}
''')
    java('android.app.WallpaperManager', '''
import android.graphics.drawable.Drawable;
public class WallpaperManager {
    public static final int FLAG_SYSTEM=1;
    static final WallpaperManager instance=new WallpaperManager();
    public static WallpaperManager getInstance(Object context){return instance;}
    public boolean denied,live;
    public int id=13;
    public Object getWallpaperInfo(){return live?this:null;}
    public int getWallpaperId(int which){return id;}
    public Drawable getDrawable(){if(denied)throw new SecurityException();return new Drawable();}
    public int setBitmap(android.graphics.Bitmap photo,Object crop,boolean backup,int target){
        assert target==FLAG_SYSTEM;
        return ++id;
    }
}''')
    java('app.lawnchair.ui.preferences.visual.SurfaceEffects', '''
import android.content.Context;
import android.graphics.Bitmap;
public class SurfaceEffects {
    public static final SurfaceEffects INSTANCE=new SurfaceEffects();
    public Bitmap readSource(Context c,int edge){return new Bitmap();}
    public static void rememberWallpaper(Context c,Bitmap b){
        int id=android.app.WallpaperManager.getInstance(c).id;
        c.getSharedPreferences("home_effects_v5",0).data.put("wallpaper_id",id);
        c.getNoBackupFilesDir().mkdirs();
        try{new java.io.File(c.getNoBackupFilesDir(),"v5_wallpaper_small.jpg").createNewFile();}
        catch(Exception e){throw new AssertionError(e);}
    }
}''')
    java('android.util.Xml', '''
public class Xml {
    public static org.xmlpull.v1.XmlPullParser newPullParser(){return new org.kxml2.io.KXmlParser();}
    public static org.xmlpull.v1.XmlSerializer newSerializer(){return new org.kxml2.io.KXmlSerializer();}
}''')
    java('android.database.Cursor', '''
import java.sql.*;
public class Cursor implements AutoCloseable {
    final ResultSet rows;
    public Cursor(ResultSet rows){this.rows=rows;}
    public boolean moveToFirst(){return moveToNext();}
    public int getInt(int i){return (int)getLong(i);}
    public boolean moveToNext(){try{return rows.next();}catch(SQLException e){throw new IllegalStateException(e);}}
    public String getString(int i){try{return rows.getString(i+1);}catch(SQLException e){throw new IllegalStateException(e);}}
    public long getLong(int i){try{return rows.getLong(i+1);}catch(SQLException e){throw new IllegalStateException(e);}}
    public void close(){try{rows.getStatement().close();}catch(SQLException e){throw new IllegalStateException(e);}}
}''')
    java('android.database.sqlite.SQLiteDatabase', '''
import java.sql.*;
import android.database.Cursor;
public class SQLiteDatabase implements AutoCloseable {
    public static final int OPEN_READWRITE=0, NO_LOCALIZED_COLLATORS=16;
    Connection db;
    public static SQLiteDatabase openDatabase(String path,Object factory,int flags){
        SQLiteDatabase handle=new SQLiteDatabase();
        try{handle.db=DriverManager.getConnection("jdbc:sqlite:"+path);return handle;}
        catch(SQLException e){throw new IllegalStateException(e);}
    }
    public Cursor rawQuery(String sql,String[] args){
        try{return new Cursor(db.createStatement().executeQuery(sql));}
        catch(SQLException e){throw new IllegalStateException(e);}
    }
    public boolean isWriteAheadLoggingEnabled(){
        try(Cursor c=rawQuery("PRAGMA journal_mode",null)){return c.moveToFirst() && "wal".equals(c.getString(0));}
    }
    public void execSQL(String sql){execSQL(sql,new Object[0]);}
    public void execSQL(String sql,Object[] args){
        try(PreparedStatement s=db.prepareStatement(sql)){
            for(int i=0;i<args.length;i++)s.setObject(i+1,args[i]);
            s.executeUpdate();
        }catch(SQLException e){throw new IllegalStateException(e);}
    }
    public void close(){try{db.close();}catch(SQLException e){throw new IllegalStateException(e);}}
}''')
    java('app.lawnchair.personal.DeviceBackup', '''
import android.content.Context;
import java.io.*;
import java.nio.file.Files;
class DeviceBackup {
    static void export(Context c, File f)throws IOException{Files.write(f.toPath(),"<map/>".getBytes());}
    static void merge(Context c, File in, File out)throws IOException{Files.copy(in.toPath(),out.toPath());}
}''')
    java('app.lawnchair.personal.CheckStudioBackup', '''
import android.app.WallpaperManager;
import android.content.Context;
import android.graphics.Bitmap;
import java.io.*;
import java.nio.file.Files;
import java.sql.*;
import java.util.*;
import java.util.zip.*;
import static app.lawnchair.personal.StudioBackup.*;
public class CheckStudioBackup {
    static final String FX="home_effects_v5", ST="wallpaper_studio", IMAGE="wallpaper_recent_0.jpg";
    static String text(File file)throws IOException{return new String(Files.readAllBytes(file.toPath()),"UTF-8");}
    static void copy(Map<String,File> sources,File target)throws Exception {
        target.mkdirs();
        for(String key:sources.keySet())Files.copy(sources.get(key).toPath(),new File(target,key).toPath());
    }
    static String reference(File db)throws Exception{
        try(Connection conn=DriverManager.getConnection("jdbc:sqlite:"+db);
                ResultSet rows=conn.createStatement().executeQuery("SELECT imagePath FROM Wallpapers")){
            if(!rows.next())return null;
            String value=rows.getString(1);assert !rows.next();return value;
        }
    }
    static File archive(Context c, Map<String,File> original, int flags, String label)throws Exception {
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        try(ZipOutputStream zip=new ZipOutputStream(bytes)){
            // The stock coroutine writes this entry separately.
            if((flags&2)!=0){zip.putNextEntry(new ZipEntry("wallpaper.png"));zip.write(1);zip.closeEntry();}
            PersonalBackup.write(c,original,flags,zip);
        }
        File stage=new File(c.dataDir,label);assert stage.mkdir();
        Map<String,File> known=PersonalBackup.destinations(c,original);
        boolean wallpaper=false;
        try(ZipInputStream in=new ZipInputStream(new ByteArrayInputStream(bytes.toByteArray()))){
            for(ZipEntry e;(e=in.getNextEntry())!=null;){
                if(e.getName().equals("wallpaper.png")){wallpaper=true;continue;}
                assert known.containsKey(e.getName()):e.getName();
                File entry=new File(stage,e.getName());PersonalBackup.checkNew(entry);
                try(FileOutputStream out=new FileOutputStream(entry)){PersonalBackup.copy(in,out);}
            }
        }
        assert wallpaper==((flags&2)!=0);
        return stage;
    }
    static void layouts(Context c, File room, File localImage)throws Exception {
        Map<String,File> original=new TreeMap<>();
        for(String key:new String[]{"launcher.db","preferences","preferences.preferences_pb","com.android.launcher3.prefs.xml"})
            original.put(key,new File(c.getDataDir(),key));
        Files.copy(room.toPath(),original.get("preferences").toPath());
        Files.write(original.get("preferences.preferences_pb").toPath(),new byte[]{8,1});
        Files.write(original.get("com.android.launcher3.prefs.xml").toPath(),"<map/>".getBytes());
        try(Connection r=DriverManager.getConnection("jdbc:sqlite:"+original.get("preferences"))){
            r.createStatement().execute("INSERT INTO Wallpapers VALUES (1,'"+localImage+"',2)");
        }
        String list="personal-v1.list";
        try(Connection home=DriverManager.getConnection("jdbc:sqlite:"+original.get("launcher.db"))){
            Statement s=home.createStatement();s.execute("PRAGMA journal_mode=WAL");
            s.execute("CREATE TABLE favorites(_id INTEGER)");s.execute("INSERT INTO favorites VALUES(77)");
            assert archive(c,original,2,"photo").list().length==0;
            File layout=archive(c,original,1,"layout"), all=archive(c,original,3,"all");
            assert !new File(layout,IMAGE).exists() && new File(all,IMAGE).isFile();
            assert reference(new File(layout,"preferences"))==null;
            assert localImage.getPath().equals(reference(original.get("preferences")));
            for(String key:original.keySet())assert text(new File(all,list)).contains("  "+key+"\\n");
            // Restore a full archive with only the layout option selected.
            File partial=archive(c,original,3,"partial");PersonalBackup.prepare(c,partial,1);
            assert !new File(partial,IMAGE).exists() && reference(new File(partial,"preferences"))==null;
            for(String key:new String[]{list,"launcher.db","dock_quick_v1.xml","preferences.preferences_pb",IMAGE}){
                File damaged=archive(c,original,3,"missing-"+key);
                Files.delete(new File(damaged,key).toPath());
                reject(c,damaged);
            }
            File corrupt=archive(c,original,1,"corrupt-design");
            Files.write(new File(corrupt,ST+".xml").toPath(),"<map/>".getBytes());reject(c,corrupt);
            File badList=archive(c,original,1,"corrupt-list");
            Files.write(new File(badList,list).toPath(),new byte[]{0});reject(c,badList);
            try{PersonalBackup.checkNew(new File(layout,list));throw new AssertionError();}catch(IOException expected){}
            PersonalBackup.prepare(c,layout,1);
            assert !new File(layout,list).exists() && text(new File(layout,ST+".xml")).contains("SPLATS");
            PersonalBackup.prepare(c,all,3);
            assert !new File(all,list).exists() && new File(all,IMAGE).exists();
            try(Connection copy=DriverManager.getConnection("jdbc:sqlite:"+new File(all,"launcher.db"))){
                ResultSet rows=copy.createStatement().executeQuery("SELECT _id FROM favorites");
                assert rows.next() && rows.getInt(1)==77; // committed WAL frame, not just the main file
            }
            File legacy=new File(c.dataDir,"native");assert legacy.mkdir();
            Files.copy(new File(all,"launcher.db").toPath(),new File(legacy,"launcher.db").toPath());
            PersonalBackup.prepare(c,legacy,1);assert legacy.list().length==1;
        }
        System.out.println("Personal ZIP selections, native layout, WAL, missing and corrupt entries OK");
    }
    static void reject(Context c, File stage)throws Exception {
        File ready=new File(stage,"ready");
        try{PersonalBackup.prepare(c,stage,3);ready.createNewFile();}
        catch(IOException expected){assert !ready.exists();return;}
        throw new AssertionError("Accepted corrupt backup "+stage);
    }
    public static void main(String[] args)throws Exception{
        Context c=new Context();
        c.dataDir=args[0];
        Map<String,File> map=new HashMap<>();
        files(c,map,false,2);
        assert map.isEmpty();
        files(c,map,false,1);
        assert map.size()==2 && text(map.get(ST+".xml")).contains("<map");
        c.getSharedPreferences(ST,0).data.put("preset:Azul & sol","<FLOW>");
        c.getSharedPreferences(ST,0).data.put("active","SPLATS");
        c.getSharedPreferences(ST,0).data.put("decor:FOLDER:54","halo");
        c.getSharedPreferences(ST,0).data.put("decor:ICON:*","line");
        c.getSharedPreferences(FX,0).data.put("drawer_3d",true);
        c.getSharedPreferences(FX,0).data.put("dock_floating",false);
        c.getSharedPreferences(FX,0).data.put("glance_half",true);
        c.getSharedPreferences(FX,0).data.put("glance_transparent",false);
        c.getSharedPreferences(FX,0).data.put("home_radius",25);
        c.getSharedPreferences(FX,0).data.put("wallpaper_id",19);
        WallpaperManager wm=WallpaperManager.getInstance(c);
        assert drawable(c)!=null;
        wm.live=true;assert drawable(c)==null;
        wm.live=false;wm.denied=true;assert drawable(c)==null;

        File db=new File(c.getCacheDir(),"personal-export/preferences");
        File dir=new File(c.getFilesDir(),"wallpapers");dir.mkdirs();
        File image=new File(dir,"wallpaper_-100.jpg");
        javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(8,8,1),"PNG",image);
        try(Connection conn=DriverManager.getConnection("jdbc:sqlite:"+db)){
            Statement sql=conn.createStatement();
            sql.execute("CREATE TABLE Wallpapers(id INTEGER PRIMARY KEY, imagePath TEXT, timestamp INTEGER)");
            sql.execute("INSERT INTO Wallpapers VALUES (1,'/other/files/wallpaper_5.jpg',3)");
            sql.execute("INSERT INTO Wallpapers VALUES (2,'"+image+"',2)");
            sql.execute("INSERT INTO Wallpapers VALUES (3,'"+dir+"/../private.jpg',1)");
        }
        map.put("preferences",db);
        files(c,map,false,3);
        assert map.size()==4 && map.get(IMAGE).isFile();
        assert IMAGE.equals(reference(db));
        assert !text(map.get(FX+".xml")).contains("wallpaper_id");
        Map<String,File> destinations=new HashMap<>();
        files(c,destinations,true,3);
        assert destinations.size()==6;
        assert destinations.get(ST+".xml").equals(new File(c.dataDir,"shared_prefs/"+ST+".xml"));
        assert destinations.get(IMAGE).equals(new File(dir,IMAGE));

        File stage=new File(c.dataDir,"full");
        copy(map,stage);
        setWallpaper(c,new Bitmap());
        assert wm.id==14 && drawable(c)!=null;
        prepare(c,stage,3);
        String effects=text(new File(stage,FX+".xml"));
        String studio=text(new File(stage,ST+".xml"));
        assert effects.contains("14") && effects.contains("drawer_3d") && effects.contains("dock_floating");
        assert effects.contains("glance_half") && effects.contains("glance_transparent");
        assert studio.contains("SPLATS") && studio.contains("decor:ICON:*") && studio.contains("decor:FOLDER:54");
        assert studio.contains("Azul &amp; sol") && studio.contains("&lt;FLOW");
        assert new File(dir,IMAGE).getPath().equals(reference(new File(stage,"preferences")));
        assert !new File(dir,IMAGE).exists() && image.isFile();
        stage=new File(c.dataDir,"no-image");copy(map,stage);
        prepare(c,stage,1);
        assert !new File(stage,IMAGE).exists() && reference(new File(stage,"preferences"))==null;
        assert image.isFile();
        stage=new File(c.dataDir,"corrupt");copy(map,stage);
        Files.write(new File(stage,IMAGE).toPath(),new byte[]{1});
        try{prepare(c,stage,3);throw new AssertionError();}catch(IOException expected){}
        // Excluding the wallpaper at export also drops the copied image index.
        map.clear();
        map.put("preferences",db);
        files(c,map,false,1);
        assert map.size()==3 && !map.containsKey(IMAGE) && reference(db)==null;
        assert image.isFile();
        stage=new File(c.dataDir,"old");stage.mkdirs();
        prepare(c,stage,3);assert stage.list().length==0;
        Files.write(new File(stage,ST+".xml").toPath(),"<map><int name='active' value='4'/></map>".getBytes());
        try{prepare(c,stage,1);throw new AssertionError();}catch(IOException expected){}
        layouts(c,db,image);
        System.out.println("Studio presets, decorations, effects, cache rebinding and SQLite wallpaper history OK");
    }
}''')
    run(['javac', '--release', '8', '-Xlint:-options', '-cp', classpath, '-d', tmp, source,
         source.with_name('PersonalBackup.java'), *Path(tmp).rglob('*.java')], check=True)
    run(['java', '-ea', '-cp', tmp + os.pathsep + classpath,
         'app.lawnchair.personal.CheckStudioBackup', tmp], check=True)
