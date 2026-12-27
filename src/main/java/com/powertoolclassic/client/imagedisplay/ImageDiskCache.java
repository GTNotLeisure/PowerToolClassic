package com.powertoolclassic.client.imagedisplay;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Arrays;

import net.minecraft.client.Minecraft;

import com.powertoolclassic.PowerToolClassic;
import com.powertoolclassic.imagedisplay.ImageDisplayConfig;
import com.powertoolclassic.imagedisplay.ImageFiles;
import com.powertoolclassic.imagedisplay.ImageHash;

// Downloaded and prepared pictures kept on disk between sessions. Everything except the folder path runs on the
// image loader thread only, which is what keeps the running size total consistent.
public class ImageDiskCache {

    public static final String FOLDER = PowerToolClassic.MODID + "/image_cache";
    private static final double TRIM_SHARE = 0.9;

    // -1 until the folder is first measured.
    private static long bytes = -1;

    private ImageDiskCache() {}

    public static File folder() {
        return new File(Minecraft.getMinecraft().mcDataDir, FOLDER);
    }

    public static File file(String key, int part) {
        if (!ImageHash.isValid(key)) return null;
        return new File(folder(), ImageFiles.name(key, part));
    }

    public static void delete(File file) {
        if (file == null || !file.isFile()) return;
        final long length = file.length();
        if (file.delete() && bytes >= 0) bytes -= length;
    }

    // Whether the file exists with other content.
    public static boolean differs(File file, byte[] data) {
        if (file == null || !file.isFile()) return false;
        try {
            return !Arrays.equals(Files.readAllBytes(file.toPath()), data);
        } catch (IOException e) {
            return true;
        }
    }

    public static boolean write(File file, byte[] data) {
        if (file == null) return false;
        try {
            if (bytes < 0) bytes = measure();
            final long replaced = file.isFile() ? file.length() : 0;
            ImageFiles.writeAtomically(file, data);
            bytes += data.length - replaced;
            if (bytes > ImageDisplayConfig.megabytes(ImageDisplayConfig.diskCacheMegabytes)) trim();
            return true;
        } catch (IOException e) {
            PowerToolClassic.LOG.warn("Could not cache the image {}", file, e);
            return false;
        }
    }

    private static long measure() {
        final File[] files = folder().listFiles(File::isFile);
        long total = 0;
        if (files != null) for (File file : files) total += file.length();
        return total;
    }

    private static void trim() {
        final File[] files = folder().listFiles(File::isFile);
        if (files == null) return;
        final long limit = ImageDisplayConfig.megabytes(ImageDisplayConfig.diskCacheMegabytes);
        Arrays.sort(files, (a, b) -> Long.compare(a.lastModified(), b.lastModified()));
        for (File file : files) {
            if (bytes <= limit * TRIM_SHARE) return;
            delete(file);
        }
    }
}
