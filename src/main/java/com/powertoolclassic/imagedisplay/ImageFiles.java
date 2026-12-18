package com.powertoolclassic.imagedisplay;

import java.io.File;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

// File naming and writing shared by the server store and the client cache, kept apart so neither loads the other.
public class ImageFiles {

    public static final String IMAGE_SUFFIX = ".img", THUMBNAIL_SUFFIX = ".thumb";

    private ImageFiles() {}

    public static String name(String hash, int part) {
        return hash + (part == ImageParts.THUMBNAIL ? THUMBNAIL_SUFFIX : IMAGE_SUFFIX);
    }

    // Written whole under a temporary name, so a crash never leaves half a file under its final name.
    public static void writeAtomically(File target, byte[] data) throws IOException {
        final File parent = target.getParentFile();
        if (!parent.isDirectory() && !parent.mkdirs()) throw new IOException("Cannot create " + parent);
        final File temporary = new File(parent, target.getName() + ".tmp");
        Files.write(temporary.toPath(), data);
        try {
            Files.move(
                temporary.toPath(),
                target.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(temporary.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
