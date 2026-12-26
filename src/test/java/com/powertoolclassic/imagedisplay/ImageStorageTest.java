package com.powertoolclassic.imagedisplay;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import javax.imageio.ImageIO;

import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

public class ImageStorageTest {

    private static final UUID PLAYER = new UUID(1, 2);
    private static final String FIRST = "https://example.com/a.png", SECOND = "https://example.com/b.png",
        THIRD = "https://example.com/c.png", BACKUP = ImageStorage.INDEX_FILE + ImageStorage.BACKUP_SUFFIX;
    private static final ImageIndex.Place PLACE = new ImageIndex.Place(0, 1, 2, 3);

    @TempDir
    public Path folder;

    @AfterEach
    public void stop() {
        ImageStorage.stop();
    }

    private static void save() throws Exception {
        ImageStorage.save()
            .get();
    }

    private void ruin(String name) throws IOException {
        Files.write(folder.resolve(name), new byte[20]);
    }

    private String storeImage(int width) throws IOException {
        final ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(width, 2, BufferedImage.TYPE_INT_ARGB), ImageFormat.PNG, png);
        final String hash = ImageHash.of(png.toByteArray());
        Files.write(folder.resolve(hash + ImageFiles.IMAGE_SUFFIX), png.toByteArray());
        return hash;
    }

    @Test
    public void rebuild() throws Exception {
        final File from = folder.toFile();
        ImageStorage.load(from);
        final ImageIndex index = ImageStorage.INDEX;
        final String image = storeImage(3), banned = storeImage(4);
        final int first = index.linkFor(FIRST, PLAYER, 5).id;
        final ImageIndex.LinkEntry second = index.linkFor(SECOND, PLAYER, 6);
        second.banned = true;
        index.bannedImages.add(banned);
        index.bannedPlayers.add(PLAYER);
        index.bansOrLinksChanged();
        save();
        index.attachLink(first, PLACE);
        save();
        ruin(ImageStorage.INDEX_FILE);
        ruin(BACKUP);
        final String noFile = ImageHash.of(new byte[1]);
        index.add(noFile, PLAYER, 1, new ImageFormat.Info(ImageFormat.PNG, 1, 1, 1), 5);
        ImageStorage.load(from);
        assertNull(index.get(noFile), "nothing is left from the world loaded before");
        assertNotNull(index.get(image), "stored images are listed again from their files");
        assertNull(index.get(banned), "the leftover file of a banned image is not");
        assertTrue(index.bannedImages.contains(banned), "banned images stay banned");
        assertTrue(index.bannedPlayers.contains(PLAYER), "banned players stay banned");
        assertEquals(FIRST, index.link(first).url, "displays still find their link by its id");
        assertTrue(index.link(first).places.contains(PLACE), "a link keeps the displays added after it was made");
        assertTrue(index.link(second.id).banned, "banned links stay banned");
        assertTrue(index.linkFor(THIRD, PLAYER, 7).id > second.id, "ids are not given out twice");
    }

    @Test
    public void backup() throws Exception {
        final File from = folder.toFile();
        ImageStorage.load(from);
        final ImageIndex index = ImageStorage.INDEX;
        index.linkFor(FIRST, PLAYER, 5);
        save();
        final int second = index.linkFor(SECOND, PLAYER, 6).id;
        save();
        ruin(ImageStorage.INDEX_FILE);
        ImageStorage.load(from);
        assertNotNull(index.link(second), "a link the backup misses is known from the separate file");
        assertTrue(index.linkFor(THIRD, PLAYER, 7).id > second, "its id does not go to another address");
    }

    @Test
    public void newerSeparateFile() throws Exception {
        final File from = folder.toFile();
        final Path indexFile = folder.resolve(ImageStorage.INDEX_FILE);
        ImageStorage.load(from);
        final ImageIndex index = ImageStorage.INDEX;
        final String image = storeImage(3);
        index.add(image, PLAYER, 1, new ImageFormat.Info(ImageFormat.PNG, 3, 2, 1), 5);
        index.linkFor(FIRST, PLAYER, 5);
        save();
        final byte[] older = Files.readAllBytes(indexFile);
        final int second = index.linkFor(SECOND, PLAYER, 6).id;
        index.bannedPlayers.add(PLAYER);
        index.bannedImages.add(image);
        index.bansOrLinksChanged();
        save();
        Files.write(indexFile, older);
        ImageStorage.load(from);
        assertNotNull(index.link(second), "a link only the separate file has is kept");
        assertTrue(index.bannedPlayers.contains(PLAYER), "and so is a ban");
        assertNull(index.get(image), "an image banned meanwhile is not listed");
        assertTrue(index.linkFor(THIRD, PLAYER, 7).id > second, "ids are not given out twice");
    }

    @Test
    public void olderSeparateFile() throws Exception {
        final File from = folder.toFile();
        final Path indexFile = folder.resolve(ImageStorage.INDEX_FILE),
            separate = folder.resolve(ImageStorage.BANS_AND_LINKS_FILE);
        ImageStorage.load(from);
        final ImageIndex index = ImageStorage.INDEX;
        index.linkFor(FIRST, PLAYER, 5);
        save();
        final byte[] older = Files.readAllBytes(separate);
        final int second = index.linkFor(SECOND, PLAYER, 6).id;
        save();
        Files.write(separate, older);
        ImageStorage.load(from);
        assertNotNull(index.link(second), "an older separate file does not take links away");
        final NBTTagCompound unnumbered = index.write();
        unnumbered.removeTag("Revision");
        try (OutputStream out = Files.newOutputStream(indexFile)) {
            CompressedStreamTools.writeCompressed(unnumbered, out);
        }
        ImageStorage.load(from);
        assertNotNull(index.link(second), "nor from an index written by an older version of the mod");
        final int saved = index.revision;
        save();
        assertTrue(index.revision > saved && saved > 0, "numbering goes on above both files");
    }

    @Test
    public void failedSave() throws Exception {
        final File from = folder.toFile();
        ImageStorage.load(from);
        final File separate = new File(from, ImageStorage.BANS_AND_LINKS_FILE),
            blocker = new File(separate, "in the way");
        assertTrue(blocker.mkdirs());
        final int link = ImageStorage.INDEX.linkFor(FIRST, PLAYER, 5).id;
        save();
        assertTrue(
            new File(from, ImageStorage.INDEX_FILE).isFile(),
            "the index is written even if the other file fails");
        assertTrue(blocker.delete() && separate.delete());
        save();
        assertTrue(separate.isFile(), "the next save writes the missed file although nothing changed since");
        ruin(ImageStorage.INDEX_FILE);
        ruin(BACKUP);
        ImageStorage.load(from);
        assertNotNull(ImageStorage.INDEX.link(link), "with everything in it");
    }

    @Test
    public void separateFile() throws Exception {
        final File from = folder.toFile(), separate = new File(from, ImageStorage.BANS_AND_LINKS_FILE);
        ImageStorage.load(from);
        save();
        assertTrue(separate.isFile(), "a world from before the separate file gets one");
        assertTrue(separate.delete());
        ImageStorage.INDEX.dirty = true;
        save();
        assertFalse(separate.isFile(), "it is only written when a ban or link changed, not with every save");
        ImageStorage.INDEX.linkFor(FIRST, PLAYER, 5);
        save();
        assertTrue(separate.isFile(), "a new link is written");
    }
}
