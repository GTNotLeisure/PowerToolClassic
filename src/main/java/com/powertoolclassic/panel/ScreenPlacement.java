package com.powertoolclassic.panel;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.MathHelper;

import io.netty.buffer.ByteBuf;

public class ScreenPlacement extends PanelPlacement {

    public static final int MOUNT_PIXELS_PER_BLOCK = 16;
    public static final int MAX_SCREEN_BLOCKS = 16;
    public static final int MIN_MOUNT_PIXELS = 4, MAX_MOUNT_PIXELS = MAX_SCREEN_BLOCKS * MOUNT_PIXELS_PER_BLOCK;
    public static final int SIZE_AUTO = 0, SIZE_FIXED = 1;
    public static final int MAX_OPACITY = 100;

    protected static final String TAG_BASE = "ShowBase", TAG_BEAM = "ShowBeam", TAG_MOUNT_WIDTH = "MountPixelsWide",
        TAG_MOUNT_HEIGHT = "MountPixelsHigh", TAG_OPACITY = "BackgroundOpacity", TAG_SIZE_MODE = "SizeMode";

    public boolean showBase, showBeam;
    public int sizeMode = SIZE_AUTO;
    public int mountWidth = MOUNT_PIXELS_PER_BLOCK, mountHeight = MOUNT_PIXELS_PER_BLOCK;
    public int backgroundOpacity = MAX_OPACITY;

    @Override
    public boolean adjustsWhenMounted() {
        return true;
    }

    public boolean hugsContent() {
        return sizeMode == SIZE_AUTO;
    }

    public float screenWidthBlocks() {
        return (hugsContent() ? 1 : mountWidthBlocks()) * scale / DEFAULT_SCALE;
    }

    public float screenHeightBlocks() {
        return (hugsContent() ? 1 : mountHeightBlocks()) * scale / DEFAULT_SCALE;
    }

    public int maxMountedScale() {
        final int longerSide = hugsContent() ? MOUNT_PIXELS_PER_BLOCK : Math.max(mountWidth, mountHeight);
        return MAX_SCREEN_BLOCKS * MOUNT_PIXELS_PER_BLOCK * DEFAULT_SCALE / longerSide;
    }

    public float mountWidthBlocks() {
        return mountWidth / (float) MOUNT_PIXELS_PER_BLOCK;
    }

    public float mountHeightBlocks() {
        return mountHeight / (float) MOUNT_PIXELS_PER_BLOCK;
    }

    @Override
    public double viewSize() {
        if (!isMounted()) return super.viewSize();
        return longestSideBlocks();
    }

    @Override
    public double viewOffset() {
        if (!isMounted()) return super.viewOffset();
        return super.viewOffset() + Math.max(0, longestSideBlocks() - 1);
    }

    public double longestSideBlocks() {
        return Math.max(screenWidthBlocks(), screenHeightBlocks());
    }

    public float opacity() {
        return backgroundOpacity / (float) MAX_OPACITY;
    }

    protected void copyScreen(ScreenPlacement other) {
        copyPlacement(other);
        showBase = other.showBase;
        showBeam = other.showBeam;
        sizeMode = other.sizeMode;
        mountWidth = other.mountWidth;
        mountHeight = other.mountHeight;
        backgroundOpacity = other.backgroundOpacity;
    }

    protected void clampScreen(PlacementLimits limits) {
        clampPlacement(limits);
        mountWidth = MathHelper.clamp_int(mountWidth, MIN_MOUNT_PIXELS, MAX_MOUNT_PIXELS);
        mountHeight = MathHelper.clamp_int(mountHeight, MIN_MOUNT_PIXELS, MAX_MOUNT_PIXELS);
        sizeMode = MathHelper.clamp_int(sizeMode, SIZE_AUTO, SIZE_FIXED);
        if (isMounted()) scale = Math.min(scale, maxMountedScale());
        backgroundOpacity = MathHelper.clamp_int(backgroundOpacity, 0, MAX_OPACITY);
    }

    protected boolean sameScreen(ScreenPlacement other) {
        return samePlacement(other) && showBase == other.showBase
            && showBeam == other.showBeam
            && sizeMode == other.sizeMode
            && mountWidth == other.mountWidth
            && mountHeight == other.mountHeight
            && backgroundOpacity == other.backgroundOpacity;
    }

    protected void writeScreen(ByteBuf buf) {
        writePlacement(buf);
        buf.writeBoolean(showBase);
        buf.writeShort(mountWidth);
        buf.writeShort(mountHeight);
        buf.writeByte(backgroundOpacity);
        buf.writeByte(sizeMode);
        buf.writeBoolean(showBeam);
    }

    protected void readScreen(ByteBuf buf) {
        readPlacement(buf);
        showBase = buf.readBoolean();
        mountWidth = buf.readShort();
        mountHeight = buf.readShort();
        backgroundOpacity = buf.readByte();
        sizeMode = buf.readByte();
        showBeam = buf.readBoolean();
    }

    protected void writeScreen(NBTTagCompound tag) {
        writePlacement(tag);
        tag.setBoolean(TAG_BASE, showBase);
        tag.setBoolean(TAG_BEAM, showBeam);
        tag.setShort(TAG_MOUNT_WIDTH, (short) mountWidth);
        tag.setShort(TAG_MOUNT_HEIGHT, (short) mountHeight);
        tag.setByte(TAG_OPACITY, (byte) backgroundOpacity);
        tag.setByte(TAG_SIZE_MODE, (byte) sizeMode);
    }

    protected void readScreen(NBTTagCompound tag) {
        readPlacement(tag);
        showBase = readFlag(tag, TAG_BASE, showBase);
        showBeam = readFlag(tag, TAG_BEAM, showBeam);
        mountWidth = tag.hasKey(TAG_MOUNT_WIDTH) ? tag.getShort(TAG_MOUNT_WIDTH) : MOUNT_PIXELS_PER_BLOCK;
        mountHeight = tag.hasKey(TAG_MOUNT_HEIGHT) ? tag.getShort(TAG_MOUNT_HEIGHT) : MOUNT_PIXELS_PER_BLOCK;
        backgroundOpacity = tag.hasKey(TAG_OPACITY) ? tag.getByte(TAG_OPACITY) : MAX_OPACITY;
        sizeMode = tag.getByte(TAG_SIZE_MODE);
    }
}
