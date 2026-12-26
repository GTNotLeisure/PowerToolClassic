package com.powertoolclassic.imagedisplay;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import javax.imageio.ImageIO;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.powertoolclassic.imagedisplay.TileImageDisplay.ImageSettings;
import com.powertoolclassic.panel.SyncSize;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

public class ImageDataTest {

    private static final String HASH = ImageHash.of("abc".getBytes(StandardCharsets.UTF_8));
    private static final UUID PLAYER = new UUID(1, 2), OTHER = new UUID(3, 4);

    @BeforeAll
    public static void registerTile() {
        TileEntity.addMapping(TileImageDisplay.class, "powertoolclassic_test:image_display");
    }

    @Test
    public void hashNames() {
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            HASH,
            "the hash is lowercase SHA-256 hex");
        assertTrue(ImageHash.isValid(HASH), "a real hash is a valid file name");
        assertFalse(ImageHash.isValid(HASH.toUpperCase()), "uppercase hex is refused");
        assertFalse(ImageHash.isValid("../" + HASH.substring(3)), "a path cannot pass as a hash");
        final ByteBuf buf = Unpooled.buffer();
        ImageHash.write(buf, HASH);
        assertEquals(ImageHash.BYTES, buf.readableBytes(), "a hash crosses the network as 32 bytes");
        assertEquals(HASH, ImageHash.read(buf), "the hash reads back");
        assertNull(ImageHash.read(Unpooled.buffer()), "a short buffer gives no hash");
    }

    @Test
    public void tileRoundTrip() {
        final TileImageDisplay display = new TileImageDisplay();
        assertTrue(display.setImage(HASH, 640, 360, 12, PLAYER), "a valid image is accepted");
        final ImageSettings settings = new ImageSettings();
        settings.fit = ImageSettings.FIT_COVER;
        settings.sharpPixels = true;
        display.applySettings(settings);
        final NBTTagCompound tag = new NBTTagCompound();
        display.writeToNBT(tag);
        final TileImageDisplay loaded = new TileImageDisplay();
        loaded.readFromNBT(tag);
        assertEquals(HASH, loaded.imageHash, "the hash is saved");
        assertEquals(640, loaded.imageWidth, "the width is saved");
        assertEquals(360, loaded.imageHeight, "the height is saved");
        assertEquals(12, loaded.imageFrames, "the frame count is saved");
        assertEquals(PLAYER, loaded.addedBy, "who added the image is saved");
        assertTrue(settings.sameAs(loaded.settings), "the settings are saved");
        assertTrue(SyncSize.fits(loaded.writeSyncTag()), "the display syncs in one small packet");
        tag.setString("ImageHash", "not a hash");
        final TileImageDisplay broken = new TileImageDisplay();
        broken.readFromNBT(tag);
        assertFalse(broken.hasImage(), "a bad hash loads as no image");
    }

    @Test
    public void linkTile() {
        final TileImageDisplay display = new TileImageDisplay();
        assertTrue(display.setLink(7, 300, 200, PLAYER), "a link id is accepted");
        assertFalse(new TileImageDisplay().setLink(0, 300, 200, PLAYER), "id 0 means no link");
        final ImageSettings settings = new ImageSettings();
        settings.pixelateSide = 64;
        display.applySettings(settings);
        final NBTTagCompound tag = new NBTTagCompound();
        display.writeToNBT(tag);
        assertFalse(tag.hasKey("ImageHash"), "a link display saves no hash");
        final TileImageDisplay loaded = new TileImageDisplay();
        loaded.readFromNBT(tag);
        assertTrue(loaded.isLink(), "it loads as a link");
        assertEquals(7, loaded.linkId, "the link id is saved");
        assertEquals(PLAYER, loaded.addedBy, "who added the link is saved");
        assertEquals(300, loaded.imageWidth, "the shape is saved");
        assertEquals(64, loaded.settings.pixelateSide, "the pixelateSide size is saved");
        assertTrue(display.setImage(HASH, 10, 10, 1, PLAYER), "switching back to a stored image works");
        assertFalse(display.isLink(), "a stored image clears the link");
    }

    @Test
    public void updatePacket() {
        final TileImageDisplay display = new TileImageDisplay();
        final ByteBuf buf = Unpooled.buffer();
        new PacketUpdateImageDisplay(display, new ImageSettings(), null, PacketUpdateImageDisplay.IMAGE_SET, HASH)
            .toBytes(buf);
        final PacketUpdateImageDisplay read = new PacketUpdateImageDisplay();
        read.fromBytes(buf.copy());
        assertFalse(read.malformed, "a full packet reads");
        assertEquals(HASH, read.hash, "the hash crosses the network");
        final PacketUpdateImageDisplay cut = new PacketUpdateImageDisplay();
        cut.fromBytes(buf.copy(0, buf.writerIndex() - 1));
        assertTrue(cut.malformed, "a cut hash is refused");
        final ByteBuf linkBuf = Unpooled.buffer();
        PacketUpdateImageDisplay.link(display, new ImageSettings(), null, "https://example.com/a.png", 30, 20)
            .toBytes(linkBuf);
        final PacketUpdateImageDisplay link = new PacketUpdateImageDisplay();
        link.fromBytes(linkBuf);
        assertFalse(link.malformed, "a link packet reads");
        assertEquals("https://example.com/a.png", link.url, "the link crosses the network");
        assertEquals(30, link.width, "the link shape crosses the network");
    }

    @Test
    public void chunkAssembly() {
        final ImageAssembly assembly = new ImageAssembly(5);
        assertTrue(assembly.accept(0, new byte[] { 1, 2 }), "the first chunk fits");
        assertTrue(assembly.accept(2, new byte[] { 3, 4, 5 }), "the next chunk follows on");
        assertTrue(assembly.complete(), "all bytes arrived");
        assertArrayEquals(new byte[] { 1, 2, 3, 4, 5 }, assembly.data(), "bytes keep their order");
        final ImageAssembly large = new ImageAssembly(1 << 20);
        assertTrue(large.accept(0, new byte[] { 9 }), "a large transfer starts small");
        assertEquals(1, large.data().length, "the buffer grows only with what arrived");
        final ImageAssembly gap = new ImageAssembly(5);
        assertFalse(gap.accept(2, new byte[] { 1 }), "a gap is refused");
        assertFalse(gap.accept(0, new byte[] { 1 }), "a broken transfer stays broken");
        final ImageAssembly overflow = new ImageAssembly(2);
        assertFalse(overflow.accept(0, new byte[] { 1, 2, 3 }), "too many bytes are refused");
    }

    @Test
    public void indexPlaces() {
        final ImageIndex index = new ImageIndex();
        final ImageFormat.Info info = new ImageFormat.Info(ImageFormat.PNG, 10, 20, 1);
        index.add(HASH, PLAYER, 1000, info, 5);
        assertEquals(1000, index.usedBy(PLAYER), "the uploader is charged");
        assertEquals(
            ImageRefusal.QUOTA,
            ImageTransfers.spaceProblem(index, PLAYER, 100, 1050, 10_000).key,
            "the player quota holds");
        assertEquals(
            ImageRefusal.SERVER_FULL,
            ImageTransfers.spaceProblem(index, OTHER, 100, 10_000, 1050).key,
            "a full server is not reported as the player quota");
        assertNull(ImageTransfers.spaceProblem(index, OTHER, 100, 10_000, 10_000), "another player has room");
        final ImageIndex.Place here = new ImageIndex.Place(0, 1, 2, 3), moved = new ImageIndex.Place(0, 9, 2, 3);
        assertTrue(index.attach(HASH, here), "the first display is counted");
        assertFalse(index.attach(HASH, here), "the same place loading again is not counted twice");
        index.attach(HASH, moved);
        index.detach(HASH, here, 100);
        assertEquals(
            1,
            index.get(HASH)
                .refs(),
            "a moved display keeps one reference");
        assertTrue(
            index.expired(10_000, 1, false, (hash, place) -> true)
                .isEmpty(),
            "a shown image is kept");
        assertEquals(
            1,
            index.expired(10_000, 1, true, (hash, place) -> false)
                .size(),
            "a place that no longer shows it is dropped");
        index.attach(HASH, here);
        index.detach(HASH, here, 100);
        assertTrue(
            index.expired(150, 100, false, (hash, place) -> true)
                .isEmpty(),
            "a recently freed image waits");
        assertEquals(
            1,
            index.expired(200, 100, false, (hash, place) -> true)
                .size(),
            "an unused image expires");
        index.attach(HASH, moved);
        final ImageIndex loaded = new ImageIndex();
        loaded.read(index.write());
        final ImageIndex.Entry entry = loaded.get(HASH);
        assertNotNull(entry, "the index is saved");
        assertTrue(entry.places.contains(moved), "the places are saved");
        assertEquals(PLAYER, entry.uploader, "the uploader is saved");
        assertEquals(1000, loaded.usedBy(PLAYER), "usage is rebuilt on load");
        loaded.remove(HASH);
        assertEquals(0, loaded.totalBytes, "removing frees the space");
        assertEquals(0, loaded.usedBy(PLAYER), "removing frees the player's space");
    }

    @Test
    public void bansSaved() {
        final ImageIndex index = new ImageIndex();
        index.bannedImages.add(HASH);
        index.bannedPlayers.add(OTHER);
        final ImageIndex.LinkEntry link = index.linkFor("https://example.com/a.png", PLAYER, 5);
        link.banned = true;
        final ImageIndex loaded = new ImageIndex();
        loaded.read(index.write());
        assertTrue(loaded.bannedImages.contains(HASH), "banned hashes are saved");
        assertTrue(loaded.bannedPlayers.contains(OTHER), "banned players are saved");
        assertTrue(loaded.findLink("https://example.com/a.png").banned, "banned links are saved");
    }

    @Test
    public void offerRefusals() {
        final ImageIndex index = new ImageIndex();
        index.bannedImages.add(HASH);
        assertEquals(
            ImageRefusal.BANNED_IMAGE,
            ImageTransfers.offerProblem(index, PLAYER, true, HASH, 100).key,
            "a banned image is refused");
        index.bannedPlayers.add(OTHER);
        assertEquals(
            ImageRefusal.BANNED_PLAYER,
            ImageTransfers.offerProblem(index, OTHER, true, HASH, 100).key,
            "a banned player hears about the player ban first");
        index.add(HASH, PLAYER, 100, new ImageFormat.Info(ImageFormat.PNG, 1, 1, 1), 0);
        assertNotNull(
            ImageTransfers.offerProblem(index, PLAYER, true, HASH, 100),
            "a stored but banned image stays refused");
    }

    @Test
    public void offerOrder() {
        final String mode = ImageDisplayConfig.uploadMode;
        try {
            final ImageIndex index = new ImageIndex();
            ImageDisplayConfig.uploadMode = ImageDisplayConfig.MODE_OPS;
            assertEquals(
                ImageRefusal.OPERATORS_ONLY,
                ImageTransfers.offerProblem(index, PLAYER, false, HASH, 100).key,
                "only operators upload in ops mode");
            assertNull(ImageTransfers.offerProblem(index, PLAYER, true, HASH, 100), "an operator may upload");
            assertEquals(
                ImageRefusal.INVALID,
                ImageTransfers.offerProblem(index, PLAYER, true, HASH, 0).key,
                "an empty file is refused");
            assertEquals(
                ImageRefusal.FILE_TOO_LARGE,
                ImageTransfers.offerProblem(index, PLAYER, true, HASH, Integer.MAX_VALUE).key,
                "an oversized file is refused");
            index.add(HASH, OTHER, 100, new ImageFormat.Info(ImageFormat.PNG, 1, 1, 1), 0);
            ImageDisplayConfig.uploadMode = ImageDisplayConfig.MODE_OFF;
            assertNull(
                ImageTransfers.offerProblem(index, PLAYER, false, HASH, 100),
                "a picture the server already has can be reused while uploads are off");
            assertEquals(
                ImageRefusal.DISABLED,
                ImageTransfers.offerProblem(index, PLAYER, true, "ab" + HASH.substring(2), 100).key,
                "a new picture is refused while uploads are off");
        } finally {
            ImageDisplayConfig.uploadMode = mode;
        }
    }

    @Test
    public void stricterLimits() {
        final ImageLimits remote = ImageLimits.configured();
        remote.maxStaticSide = 64;
        remote.maxFrames = Integer.MAX_VALUE;
        remote.linkAllowedHosts = Collections.singletonList("example.org");
        ImageLimits.takeServer(remote);
        try {
            final ImageLimits effective = ImageLimits.effective();
            assertEquals(64, effective.maxStaticSide, "a stricter server limit wins");
            assertEquals(ImageDisplayConfig.maxFrames, effective.maxFrames, "a stricter own limit wins");
            assertEquals(remote.linkAllowedHosts, effective.linkAllowedHosts, "link hosts come from the server");
            assertEquals(
                ImageDisplayConfig.maxStaticSide,
                ImageLimits.forLinks().maxStaticSide,
                "links shrink to the viewer's own limits");
            assertEquals(
                remote.linkAllowedHosts,
                ImageLimits.forLinks().linkAllowedHosts,
                "but use the server's hosts");
        } finally {
            ImageLimits.forgetServer();
        }
    }

    @Test
    public void auditLine() {
        assertEquals(
            "1970-01-01T00:00:01Z\tban\tSteve\t" + PLAYER + "\t" + HASH + "\t0 1 2 3\n",
            ImageAudit.line(1000, ImageAudit.BAN, "Steve", PLAYER, HASH, new ImageIndex.Place(0, 1, 2, 3)),
            "one tab-separated line in UTC");
        assertEquals(
            "1970-01-01T00:00:00Z\tpurge\t-\t-\t-\t-\n",
            ImageAudit.line(0, ImageAudit.PURGE, null, null, null, null),
            "missing parts are dashes");
        assertEquals(
            "1970-01-01T00:00:00Z\tbind\tA B\t-\t-\t-\n",
            ImageAudit.line(0, ImageAudit.BIND, "A\tB", null, null, null),
            "a tab in a name cannot add a column");
    }

    @Test
    public void linkChecks() {
        assertNull(ImageLinks.problem("https://example.com/a.png"), "an https link is fine");
        assertEquals(
            "powertoolclassic.image_display.link.bad_scheme",
            ImageLinks.problem("ftp://example.com/a.png"),
            "other schemes are refused");
        assertEquals(
            "powertoolclassic.image_display.link.bad_scheme",
            ImageLinks.problem("file:///etc/passwd"),
            "local files are refused");
        final StringBuilder longUrl = new StringBuilder("https://example.com/");
        while (longUrl.length() <= ImageLinks.MAX_LENGTH) longUrl.append('a');
        assertEquals(
            "powertoolclassic.image_display.link.too_long",
            ImageLinks.problem(longUrl.toString()),
            "a link over 512 characters is refused");
        assertNotNull(ImageLinks.problem("https://exa mple.com/"), "spaces are refused");
        final List<String> allowed = Arrays.asList("imgur.com");
        assertNull(ImageLinks.problem("https://i.imgur.com/a.png", allowed), "a subdomain of an allowed site passes");
        assertNull(ImageLinks.problem("https://imgur.com/a.png", allowed), "the allowed site itself passes");
        assertEquals(
            "powertoolclassic.image_display.link.not_allowed",
            ImageLinks.problem("https://evilimgur.com/a.png", allowed),
            "a look-alike site is refused");
        assertNull(
            ImageLinks.problem("https://any.site/a.png", Collections.emptyList()),
            "an empty list allows any site");
    }

    private static boolean isLocal(String address) throws IOException {
        return ImageLinks.isLocalAddress(InetAddress.getByName(address));
    }

    @Test
    public void localAddresses() throws IOException {
        for (String local : Arrays.asList(
            "127.0.0.1",
            "10.1.2.3",
            "192.168.1.1",
            "169.254.169.254",
            "0.0.0.0",
            "100.64.0.0",
            "100.127.255.255",
            "::1",
            "fd00::1",
            "::ffff:100.64.0.1")) {
            assertTrue(isLocal(local), local + " is refused");
        }
        for (String open : Arrays.asList("1.1.1.1", "100.63.255.255", "100.128.0.0", "101.64.0.1", "2606:4700::1111")) {
            assertFalse(isLocal(open), open + " is allowed");
        }
    }

    @Test
    public void linkTable() {
        final ImageIndex index = new ImageIndex();
        final ImageIndex.LinkEntry first = index.linkFor("https://example.com/a.png", PLAYER, 5);
        assertEquals(first, index.linkFor("https://example.com/a.png", OTHER, 6), "the same link keeps one id");
        final ImageIndex.LinkEntry second = index.linkFor("https://example.com/b.png", OTHER, 7);
        assertFalse(first.id == second.id, "a new link gets a new id");
        index.attachLink(second.id, new ImageIndex.Place(0, 1, 2, 3));
        final ImageIndex loaded = new ImageIndex();
        loaded.read(index.write());
        assertEquals("https://example.com/b.png", loaded.link(second.id).url, "links are saved by id");
        assertEquals(OTHER, loaded.link(second.id).addedBy, "the addedBy is saved");
        assertEquals(1, loaded.link(second.id).places.size(), "link places are saved");
        final ImageIndex.LinkEntry third = loaded.linkFor("https://example.com/c.png", PLAYER, 8);
        assertTrue(third.id > second.id, "ids are not reused after loading");
        assertEquals(2, loaded.expireLinks(1000, 10, (id, place) -> true), "unused links are forgotten");
        assertNotNull(loaded.link(second.id), "a link still shown stays");
    }

    @Test
    public void linkLimits() {
        final ImageIndex index = new ImageIndex();
        index.linkFor("https://example.com/a.png", PLAYER, 5);
        index.linkFor("https://example.com/b.png", OTHER, 5);
        final ImageIndex.LinkEntry second = index.linkFor("https://example.com/c.png", PLAYER, 5);
        assertNull(ImageLinks.limitProblem(index, PLAYER, 3, 4), "below both limits");
        final ImageRefusal quota = ImageLinks.limitProblem(index, PLAYER, 2, 4);
        assertEquals(ImageRefusal.LINK_QUOTA, quota.key, "a player's own links run out");
        assertEquals(2, quota.args[0], "the player is told the limit");
        assertNull(ImageLinks.limitProblem(index, OTHER, 2, 4), "which does not stop another player");
        assertEquals(
            ImageRefusal.LINKS_FULL,
            ImageLinks.limitProblem(index, OTHER, 2, 3).key,
            "the world's links run out for everybody");
        second.banned = true;
        assertNull(ImageLinks.limitProblem(index, PLAYER, 2, 3), "a banned link takes up no space");
    }

    @Test
    public void cacheKeys() {
        final String key = ImageLinks.cacheKey("https://example.com/a.png", 0);
        assertTrue(ImageHash.isValid(key), "a link's cache name is a safe file name");
        assertFalse(
            key.equals(ImageLinks.cacheKey("https://example.com/a.png", 64)),
            "each pixelateSide size has its own cached copy");
    }

    @Test
    public void hugeHeader() {
        final byte[] png = { (byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10, 0, 0, 0, 13, 'I', 'H', 'D', 'R', 0, 1,
            (byte) 0x86, (byte) 0xA0, 0, 1, (byte) 0x86, (byte) 0xA0, 8, 6, 0, 0, 0, 0, 0, 0, 0 };
        final ImageFormat.Info info = ImageFormat.inspect(png);
        assertNotNull(info, "the size is read from the header alone");
        assertEquals(100_000, info.width, "the declared width is read");
        assertFalse(ImageFormat.withinSource(info), "a huge declared size is refused before decoding");
    }

    @Test
    public void gifFrames() throws IOException {
        final byte[] gif = ImageSamples.redThenBlueCornerGif();
        final ImageFormat.Info info = ImageFormat.scanGif(gif);
        assertNotNull(info, "the GIF is recognised");
        assertEquals(2, info.frames, "frames are counted without decoding");
        assertEquals(4, info.width, "the canvas width is read");
        assertTrue(info.animated(), "two frames make an animation");
    }

    @Test
    public void storedAnimation() throws IOException {
        final BufferedImage sheet = new BufferedImage(3, 6, BufferedImage.TYPE_INT_ARGB);
        final ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(sheet, ImageFormat.PNG, png);
        final byte[] stored = ImageFormat.writeAnimation(3, 2, new int[] { 40, 50, 60 }, png.toByteArray());
        final ImageFormat.Info info = ImageFormat.inspect(stored);
        assertNotNull(info, "the frame sheet is recognised");
        assertEquals(ImageFormat.ANIMATION, info.format, "it is read as an animation");
        assertEquals(3, info.frames, "the frame count is read");
        assertEquals(2, info.height, "the frame height is read");
        assertArrayEquals(new int[] { 40, 50, 60 }, info.delaysMs, "the frame times are read");
        final byte[] wrongSize = ImageFormat.writeAnimation(3, 3, new int[] { 40, 50, 60 }, png.toByteArray());
        assertNull(ImageFormat.inspect(wrongSize), "a sheet that does not match the frames is refused");
    }

    @Test
    public void frameDelay() {
        assertEquals(100, ImageFormat.frameDelayMs(0), "a zero delay plays at 10 frames a second");
        assertEquals(100, ImageFormat.frameDelayMs(1), "a 1/100 s delay is treated as unset");
        assertEquals(70, ImageFormat.frameDelayMs(7), "other delays are kept");
    }
}
