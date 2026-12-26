package com.powertoolclassic.status;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.nbt.NBTTagCompound;

import org.junit.jupiter.api.Test;

import com.powertoolclassic.status.TileMachineStatus.StatusSettings;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

public class StatusSettingsTest {

    @Test
    public void baseToggle() {
        assertFalse(new StatusSettings().showBase, "new displays hide the base");
        final StatusSettings shown = new StatusSettings();
        shown.showBase = true;
        final NBTTagCompound tag = new NBTTagCompound();
        shown.write(tag);
        final StatusSettings loaded = new StatusSettings();
        loaded.read(tag);
        assertTrue(loaded.showBase, "a shown base is saved");
        final ByteBuf buf = Unpooled.buffer();
        shown.write(buf);
        assertTrue(StatusSettings.read(buf).showBase, "a shown base crosses the network");
        assertFalse(shown.sameAs(new StatusSettings()), "toggling the base counts as a change to send");
    }

    @Test
    public void beamToggle() {
        assertFalse(new StatusSettings().showBeam, "new displays have no beam");
        final StatusSettings lit = new StatusSettings();
        lit.showBeam = true;
        final NBTTagCompound tag = new NBTTagCompound();
        lit.write(tag);
        final StatusSettings loaded = new StatusSettings();
        loaded.read(tag);
        assertTrue(loaded.showBeam, "a beam turned on is saved");
        final StatusSettings old = new StatusSettings();
        old.read(new NBTTagCompound());
        assertFalse(old.showBeam, "displays saved before the setting have no beam");
        final ByteBuf buf = Unpooled.buffer();
        lit.write(buf);
        final StatusSettings received = StatusSettings.read(buf);
        assertTrue(received.showBeam, "a beam turned on crosses the network");
        assertFalse(received.showBase, "without turning the base on");
        assertTrue(lit.copy().showBeam, "a copy keeps the beam");
        assertFalse(lit.sameAs(new StatusSettings()), "toggling the beam counts as a change to send");
    }

    @Test
    public void mountSize() {
        final StatusSettings wide = new StatusSettings();
        wide.mountWidth = 200;
        wide.mountHeight = 24;
        final ByteBuf buf = Unpooled.buffer();
        wide.write(buf);
        final StatusSettings received = StatusSettings.read(buf);
        assertEquals(200, received.mountWidth, "the mounted width crosses the network");
        assertEquals(24, received.mountHeight, "the mounted height crosses the network");
        final NBTTagCompound tag = new NBTTagCompound();
        wide.write(tag);
        final StatusSettings loaded = new StatusSettings();
        loaded.read(tag);
        assertEquals(200, loaded.mountWidth, "the mounted width is saved");
        assertEquals(24, loaded.mountHeight, "the mounted height is saved");
        assertEquals(200, wide.copy().mountWidth, "a copy keeps the mounted width");
        assertEquals(1.5F, wide.mountHeightBlocks(), "sixteen pixels make one block");
        assertFalse(wide.sameAs(new StatusSettings()), "resizing counts as a change to send");
        assertTrue(wide.sameContent(new StatusSettings()), "resizing does not rebuild the text");
    }

    @Test
    public void oldSave() {
        final StatusSettings old = new StatusSettings();
        old.mountWidth = 3;
        old.read(new NBTTagCompound());
        assertEquals(
            StatusSettings.MOUNT_PIXELS_PER_BLOCK,
            old.mountWidth,
            "displays saved before mounted sizes are one block wide");
        assertEquals(
            StatusSettings.MOUNT_PIXELS_PER_BLOCK,
            old.mountHeight,
            "displays saved before mounted sizes are one block high");
        assertEquals(1F, new StatusSettings().mountWidthBlocks(), "new displays cover exactly their block face");
    }

    @Test
    public void sizeLimits() {
        final StatusSettings forged = new StatusSettings();
        forged.mountWidth = 5000;
        forged.mountHeight = -5;
        forged.clamp();
        assertEquals(StatusSettings.MAX_MOUNT_PIXELS, forged.mountWidth, "an oversized width is cut to the limit");
        assertEquals(
            StatusSettings.MIN_MOUNT_PIXELS,
            forged.mountHeight,
            "a negative height becomes the smallest size");
    }

    @Test
    public void contentMode() {
        assertFalse(new StatusSettings().showsScanner(), "new displays show Waila content");
        final StatusSettings scanner = new StatusSettings();
        scanner.contentMode = StatusSettings.CONTENT_SCANNER;
        final ByteBuf buf = Unpooled.buffer();
        scanner.write(buf);
        assertTrue(
            StatusSettings.read(buf)
                .showsScanner(),
            "the scanner mode crosses the network");
        final NBTTagCompound tag = new NBTTagCompound();
        scanner.write(tag);
        final StatusSettings loaded = new StatusSettings();
        loaded.read(tag);
        assertTrue(loaded.showsScanner(), "the scanner mode is saved");
        assertTrue(
            scanner.copy()
                .showsScanner(),
            "a copy keeps the scanner mode");
        assertFalse(scanner.sameContent(new StatusSettings()), "switching the mode rebuilds the text");
        assertFalse(scanner.sameAs(new StatusSettings()), "switching the mode counts as a change to send");
    }

    @Test
    public void hideCommon() {
        assertFalse(new StatusSettings().hideCommonLines, "new displays show every scanner line");
        final StatusSettings hiding = new StatusSettings();
        hiding.hideCommonLines = true;
        assertFalse(hiding.hidesCommonLines(), "common lines are only hidden in scanner mode");
        hiding.contentMode = StatusSettings.CONTENT_SCANNER;
        assertTrue(hiding.hidesCommonLines(), "scanner mode hides common lines when asked");
        final ByteBuf buf = Unpooled.buffer();
        hiding.write(buf);
        final StatusSettings received = StatusSettings.read(buf);
        assertTrue(received.hideCommonLines, "hiding common lines crosses the network");
        assertFalse(received.showBase, "the hide flag does not leak into its neighbour");
        final NBTTagCompound tag = new NBTTagCompound();
        hiding.write(tag);
        final StatusSettings loaded = new StatusSettings();
        loaded.read(tag);
        assertTrue(loaded.hideCommonLines, "hiding common lines is saved");
        assertTrue(hiding.copy().hideCommonLines, "a copy keeps hiding common lines");
        final StatusSettings showing = hiding.copy();
        showing.hideCommonLines = false;
        assertFalse(hiding.sameContent(showing), "hiding common lines rebuilds the text");
        assertFalse(hiding.sameAs(showing), "hiding common lines counts as a change to send");
        loaded.read(new NBTTagCompound());
        assertFalse(loaded.hideCommonLines, "displays saved before the setting show every line");
    }

    @Test
    public void oldMode() {
        final StatusSettings old = new StatusSettings();
        old.contentMode = StatusSettings.CONTENT_SCANNER;
        old.read(new NBTTagCompound());
        assertFalse(old.showsScanner(), "displays saved before the scanner mode show Waila content");
        final StatusSettings forged = new StatusSettings();
        forged.contentMode = 9;
        forged.clamp();
        assertTrue(forged.showsScanner(), "an unknown mode is cut to the last known one");
        forged.contentMode = -3;
        forged.clamp();
        assertFalse(forged.showsScanner(), "a negative mode becomes Waila content");
    }

    @Test
    public void opacity() {
        assertEquals(StatusSettings.MAX_OPACITY, new StatusSettings().backgroundOpacity, "new displays are solid");
        final StatusSettings faint = new StatusSettings();
        faint.backgroundOpacity = 35;
        final ByteBuf buf = Unpooled.buffer();
        faint.write(buf);
        assertEquals(35, StatusSettings.read(buf).backgroundOpacity, "the opacity crosses the network");
        final NBTTagCompound tag = new NBTTagCompound();
        faint.write(tag);
        final StatusSettings loaded = new StatusSettings();
        loaded.read(tag);
        assertEquals(35, loaded.backgroundOpacity, "the opacity is saved");
        assertEquals(35, faint.copy().backgroundOpacity, "a copy keeps the opacity");
        assertFalse(faint.sameAs(new StatusSettings()), "changing the opacity counts as a change to send");
        assertTrue(faint.sameContent(new StatusSettings()), "changing the opacity does not rebuild the text");
        loaded.read(new NBTTagCompound());
        assertEquals(
            StatusSettings.MAX_OPACITY,
            loaded.backgroundOpacity,
            "displays saved before the setting are solid");
        final StatusSettings clear = new StatusSettings();
        clear.backgroundOpacity = 0;
        final NBTTagCompound clearTag = new NBTTagCompound();
        clear.write(clearTag);
        loaded.read(clearTag);
        assertEquals(0, loaded.backgroundOpacity, "a fully clear background is saved");
        final StatusSettings forged = new StatusSettings();
        forged.backgroundOpacity = 120;
        forged.clamp();
        assertEquals(StatusSettings.MAX_OPACITY, forged.backgroundOpacity, "an opacity above the limit is cut");
        forged.backgroundOpacity = -1;
        forged.clamp();
        assertEquals(0, forged.backgroundOpacity, "a negative opacity becomes clear");
    }

    @Test
    public void mountedPlacement() {
        final StatusSettings mounted = new StatusSettings();
        mounted.mountSide = 2;
        mounted.rotation = 37;
        mounted.offsetX = 25;
        mounted.scale = 200;
        mounted.sizeMode = StatusSettings.SIZE_FIXED;
        mounted.mountWidth = 24;
        mounted.clamp();
        assertEquals(37, mounted.rotation, "a mounted status screen turns freely");
        assertEquals(25, mounted.offsetX, "a mounted status screen keeps its offset");
        assertEquals(3F, mounted.screenWidthBlocks(), "the scale multiplies the mounted size");
        assertEquals(2F, mounted.screenHeightBlocks(), "the scale multiplies both sides");
        assertEquals(1.5F, mounted.mountWidthBlocks(), "the set size itself is not scaled");
    }

    @Test
    public void sizeMode() {
        assertTrue(new StatusSettings().hugsContent(), "new displays size themselves");
        final StatusSettings fixed = new StatusSettings();
        fixed.sizeMode = StatusSettings.SIZE_FIXED;
        final ByteBuf buf = Unpooled.buffer();
        fixed.write(buf);
        assertFalse(
            StatusSettings.read(buf)
                .hugsContent(),
            "the fixed size mode crosses the network");
        final NBTTagCompound tag = new NBTTagCompound();
        fixed.write(tag);
        final StatusSettings loaded = new StatusSettings();
        loaded.read(tag);
        assertFalse(loaded.hugsContent(), "the fixed size mode is saved");
        assertFalse(
            fixed.copy()
                .hugsContent(),
            "a copy keeps the size mode");
        assertFalse(fixed.sameAs(new StatusSettings()), "switching the size mode counts as a change to send");
        assertTrue(fixed.sameContent(new StatusSettings()), "switching the size mode does not rebuild the text");
        loaded.read(new NBTTagCompound());
        assertTrue(loaded.hugsContent(), "displays saved before the setting size themselves");
        final StatusSettings forged = new StatusSettings();
        forged.sizeMode = 7;
        forged.clamp();
        assertFalse(forged.hugsContent(), "an unknown size mode is cut to the last known one");
        final StatusSettings hugging = new StatusSettings();
        hugging.mountWidth = 64;
        hugging.scale = 150;
        assertEquals(1.5F, hugging.screenWidthBlocks(), "a self-sized screen fits one block times its scale");
        assertEquals(1.5F, hugging.screenHeightBlocks(), "a self-sized screen ignores the set size");
    }

    @Test
    public void oldMounted() {
        final StatusSettings saved = new StatusSettings();
        saved.mountSide = 3;
        saved.scale = 250;
        saved.offsetX = 40;
        saved.offsetY = -30;
        saved.offsetZ = 120;
        saved.rotation = 90;
        final NBTTagCompound current = new NBTTagCompound();
        saved.write(current);
        final StatusSettings kept = new StatusSettings();
        kept.read(current);
        assertTrue(kept.sameAs(saved), "a current mounted screen keeps its scale, offsets and rotation");
        final NBTTagCompound old = (NBTTagCompound) current.copy();
        old.removeTag("MountPixelsWide");
        old.removeTag("MountPixelsHigh");
        old.removeTag("SizeMode");
        final StatusSettings loaded = new StatusSettings();
        loaded.read(old);
        assertEquals(StatusSettings.DEFAULT_SCALE, loaded.scale, "an old mounted screen drops its unused scale");
        assertEquals(0, loaded.offsetX, "an old mounted screen drops its unused offset X");
        assertEquals(0, loaded.offsetY, "an old mounted screen drops its unused offset Y");
        assertEquals(0, loaded.offsetZ, "an old mounted screen drops its unused offset Z");
        assertEquals(90, loaded.rotation, "an old mounted screen keeps its quarter turn");
        old.setByte("MountSide", (byte) -1);
        loaded.read(old);
        assertEquals(250, loaded.scale, "an old floating display keeps its scale");
        assertEquals(40, loaded.offsetX, "an old floating display keeps its offset");
    }

    @Test
    public void screenCap() {
        final StatusSettings huge = new StatusSettings();
        huge.mountSide = 2;
        huge.sizeMode = StatusSettings.SIZE_FIXED;
        huge.mountWidth = StatusSettings.MAX_MOUNT_PIXELS;
        huge.mountHeight = 32;
        huge.scale = 400;
        huge.clamp();
        assertEquals(
            (float) StatusSettings.MAX_SCREEN_BLOCKS,
            huge.screenWidthBlocks(),
            "the longer side of a mounted screen stops at the limit after scaling");
        huge.mountWidth = 96;
        huge.mountHeight = 100;
        huge.scale = 400;
        huge.clamp();
        assertTrue(
            huge.screenHeightBlocks() <= StatusSettings.MAX_SCREEN_BLOCKS,
            "a size that does not divide the limit stays under it");
        assertTrue(huge.scale >= 250, "the scale is only cut as far as needed");
        final StatusSettings small = new StatusSettings();
        small.mountSide = 2;
        small.scale = 400;
        small.clamp();
        assertEquals(400, small.scale, "a self-sized screen keeps any allowed scale");
        final StatusSettings floating = huge.copy();
        floating.mountSide = -1;
        floating.mountWidth = StatusSettings.MAX_MOUNT_PIXELS;
        floating.scale = 400;
        floating.clamp();
        assertEquals(400, floating.scale, "a floating display is not limited by its mounted size");
    }
}
