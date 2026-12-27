package com.powertoolclassic.client.imagedisplay;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

public class ImageDiskCacheTest {

    @TempDir
    public Path folder;

    @Test
    public void differs() throws IOException {
        final File file = folder.resolve("a.img")
            .toFile();
        assertFalse(ImageDiskCache.differs(file, new byte[] { 1 }), "nothing cached yet");
        assertFalse(ImageDiskCache.differs(null, new byte[] { 1 }), "a picture that cannot be cached");
        Files.write(file.toPath(), new byte[] { 1, 2 });
        assertFalse(ImageDiskCache.differs(file, new byte[] { 1, 2 }), "the same picture");
        assertTrue(ImageDiskCache.differs(file, new byte[] { 1, 3 }), "a changed picture");
        assertTrue(ImageDiskCache.differs(file, new byte[] { 1 }), "a shorter one");
    }
}
