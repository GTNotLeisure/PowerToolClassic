package com.powertoolclassic.imagedisplay;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

import com.powertoolclassic.imagedisplay.TileImageDisplay.ImageSettings;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

public class ImageEditTest {

    private static ImageSettings look(boolean sharpPixels, int pixelateSide) {
        final ImageSettings settings = new ImageSettings();
        settings.sharpPixels = sharpPixels;
        settings.pixelateSide = pixelateSide;
        return settings;
    }

    private static ImageSettings edit(ImageSettings sentBefore, boolean newImage, boolean accepted) {
        final TileImageDisplay display = new TileImageDisplay();
        display.applySettings(look(true, 64));
        final ImageSettings edited = look(false, 16);
        edited.rotation = 30;
        final PacketUpdateImageDisplay packet = new PacketUpdateImageDisplay(display, edited, sentBefore, 0, null);
        packet.applySettings(display, newImage, accepted);
        assertEquals(30, display.settings.rotation, "the other settings change either way");
        return display.settings;
    }

    @Test
    public void refusedImage() {
        for (ImageSettings sentBefore : Arrays.asList(null, look(true, 64), look(false, 16))) {
            final ImageSettings kept = edit(sentBefore, true, false);
            assertTrue(kept.sharpPixels, "the old image stays as sharp as it was");
            assertEquals(64, kept.pixelateSide, "and as pixelated");
            final ImageSettings changed = edit(sentBefore, true, true);
            assertFalse(changed.sharpPixels, "an accepted image brings its own sharpness");
            assertEquals(16, changed.pixelateSide, "and its own pixel size");
        }
        assertFalse(edit(null, false, false).sharpPixels, "without a new image the settings are a plain edit");
    }

    @Test
    public void missingLink() {
        final ImageIndex.LinkEntry known = new ImageIndex.LinkEntry();
        known.id = 4;
        known.url = "https://example.com/a.png";
        final ByteBuf buf = Unpooled.buffer();
        PacketImageLinks.table(Arrays.asList(known, PacketImageLinks.missing(7)))
            .toBytes(buf);
        final PacketImageLinks read = new PacketImageLinks();
        read.fromBytes(buf);
        assertFalse(read.malformed, "clients take the answer");
        assertArrayEquals(new int[] { 4, 7 }, read.ids, "both displays are answered");
        assertArrayEquals(new String[] { known.url, "" }, read.links, "the missing link has no address");
        assertArrayEquals(new boolean[] { false, true }, read.banned, "older clients show it as removed too");
    }

    private static void shape(int width, int height, int newWidth, int newHeight, boolean changes, String why) {
        final TileImageDisplay display = new TileImageDisplay();
        display.setLink(1, width, height, null);
        display.takeShape(newWidth, newHeight);
        assertEquals(changes ? newWidth : width, display.imageWidth, why);
        assertEquals(changes ? newHeight : height, display.imageHeight, why);
    }

    @Test
    public void changedShape() {
        shape(1000, 333, 1000, 333, false, "the picture the link was set with");
        shape(1000, 333, 128, 43, false, "its thumbnail");
        shape(333, 1000, 43, 128, false, "a tall one");
        shape(2048, 20, 128, 1, false, "a very flat one");
        shape(1000, 333, 128, 72, true, "the thumbnail of a picture the site put in its place");
        shape(1000, 333, 333, 1000, true, "a picture turned on its side");
        shape(64, 128, 200, 400, true, "the full picture after its thumbnail");
    }
}
