import dalvik.system.InMemoryDexClassLoader;
import java.io.FileInputStream;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;

/** Ask ART to verify the editor from the assembled DEX files without installing a launcher. */
public final class StudioVerification {
    public static void main(String[] dex) {
        try {
            ByteBuffer[] buffers = new ByteBuffer[dex.length];
            for (int i = 0; i < dex.length; ++i) {
                try (FileInputStream file = new FileInputStream(dex[i])) {
                    FileChannel channel = file.getChannel();
                    buffers[i] = channel.map(FileChannel.MapMode.READ_ONLY, 0, channel.size());
                }
            }
            ClassLoader loader = new InMemoryDexClassLoader(buffers, StudioVerification.class.getClassLoader());
            for (String name : new String[]{"StudioActivity", "StudioCanvasKt", "StudioControlsKt"}) {
                Class<?> type = Class.forName("app.lawnchair.studio." + name, true, loader);
                System.out.println(name + " loaded by ART (" + type.getDeclaredMethods().length + " methods)");
            }
        } catch (Exception | LinkageError failure) {
            failure.printStackTrace();
            System.exit(1);
        }
    }
}
