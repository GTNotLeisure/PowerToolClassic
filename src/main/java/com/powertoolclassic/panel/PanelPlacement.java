package com.powertoolclassic.panel;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.MathHelper;

import io.netty.buffer.ByteBuf;

public class PanelPlacement {

    public static final int MIN_SCALE = 25, DEFAULT_SCALE = 100, SCALE_PERCENT = 100;
    public static final int MAX_ROTATION = 180;
    public static final double OFFSET_STEPS_PER_BLOCK = 100.0;

    private static final String TAG_ROTATION = "Rotation", TAG_SCALE = "Scale", TAG_OFFSET_X = "OffsetX",
        TAG_OFFSET_Y = "OffsetY", TAG_OFFSET_Z = "OffsetZ", TAG_LOCK = "LockDirection",
        TAG_DOUBLE_SIDED = "DoubleSided", TAG_MOUNT_SIDE = "MountSide";

    public int rotation;
    public int scale = DEFAULT_SCALE;
    public int offsetX, offsetY, offsetZ;
    public boolean lockDirection;
    public boolean doubleSided = true;
    public int mountSide = PanelMount.FLOATING;

    public static int facingOf(EntityLivingBase placer) {
        return Math.floorMod(MathHelper.floor_double(placer.rotationYaw / 90.0 + 0.5) * 90, 360);
    }

    public double offsetXBlocks() {
        return offsetX / OFFSET_STEPS_PER_BLOCK;
    }

    public double offsetYBlocks() {
        return offsetY / OFFSET_STEPS_PER_BLOCK;
    }

    public double offsetZBlocks() {
        return offsetZ / OFFSET_STEPS_PER_BLOCK;
    }

    public double centerX() {
        return isMounted() ? PanelMount.centerX(mountSide) : 0.5 + offsetXBlocks();
    }

    public double centerY() {
        return isMounted() ? PanelMount.centerY(mountSide) : 0.5 + offsetYBlocks();
    }

    public double centerZ() {
        return isMounted() ? PanelMount.centerZ(mountSide) : 0.5 + offsetZBlocks();
    }

    public double viewSize() {
        return isMounted() ? 1 : (double) scale / DEFAULT_SCALE;
    }

    public double viewOffset() {
        if (isMounted() && !adjustsWhenMounted()) return 0;
        return Math.max(Math.abs(offsetXBlocks()), Math.max(Math.abs(offsetYBlocks()), Math.abs(offsetZBlocks())));
    }

    public boolean isMounted() {
        return PanelMount.isMounted(mountSide);
    }

    public boolean adjustsWhenMounted() {
        return false;
    }

    public boolean isAdjustable() {
        return !isMounted() || adjustsWhenMounted();
    }

    public boolean showsBothSides() {
        return !isMounted() && (doubleSided || !lockDirection);
    }

    protected void copyPlacement(PanelPlacement other) {
        rotation = other.rotation;
        scale = other.scale;
        offsetX = other.offsetX;
        offsetY = other.offsetY;
        offsetZ = other.offsetZ;
        lockDirection = other.lockDirection;
        doubleSided = other.doubleSided;
        mountSide = other.mountSide;
    }

    public static int maxScalePercent(PlacementLimits limits) {
        return Math.max(MIN_SCALE, (int) Math.round(limits.maxScale * SCALE_PERCENT));
    }

    public static int maxOffsetSteps(PlacementLimits limits) {
        return (int) Math.round(limits.maxOffset * OFFSET_STEPS_PER_BLOCK);
    }

    protected void clampPlacement(PlacementLimits limits) {
        final int maxOffset = maxOffsetSteps(limits);
        mountSide = PanelMount.sanitizeSide(mountSide);
        rotation = MathHelper.clamp_int(rotation, -MAX_ROTATION, MAX_ROTATION);
        scale = MathHelper.clamp_int(scale, MIN_SCALE, maxScalePercent(limits));
        offsetX = MathHelper.clamp_int(offsetX, -maxOffset, maxOffset);
        offsetY = MathHelper.clamp_int(offsetY, -maxOffset, maxOffset);
        offsetZ = MathHelper.clamp_int(offsetZ, -maxOffset, maxOffset);
        if (!isAdjustable()) rotation = PanelMount.snapRotation(rotation);
    }

    protected boolean samePlacement(PanelPlacement other) {
        return rotation == other.rotation && scale == other.scale
            && offsetX == other.offsetX
            && offsetY == other.offsetY
            && offsetZ == other.offsetZ
            && lockDirection == other.lockDirection
            && doubleSided == other.doubleSided
            && mountSide == other.mountSide;
    }

    protected void writePlacement(ByteBuf buf) {
        buf.writeShort(rotation);
        buf.writeShort(scale);
        buf.writeShort(offsetX);
        buf.writeShort(offsetY);
        buf.writeShort(offsetZ);
        buf.writeBoolean(lockDirection);
        buf.writeBoolean(doubleSided);
        buf.writeByte(mountSide);
    }

    protected void readPlacement(ByteBuf buf) {
        rotation = buf.readShort();
        scale = buf.readShort();
        offsetX = buf.readShort();
        offsetY = buf.readShort();
        offsetZ = buf.readShort();
        lockDirection = buf.readBoolean();
        doubleSided = buf.readBoolean();
        mountSide = PanelMount.sanitizeSide(buf.readByte());
    }

    protected void writePlacement(NBTTagCompound tag) {
        tag.setInteger(TAG_ROTATION, rotation);
        tag.setInteger(TAG_SCALE, scale);
        tag.setInteger(TAG_OFFSET_X, offsetX);
        tag.setInteger(TAG_OFFSET_Y, offsetY);
        tag.setInteger(TAG_OFFSET_Z, offsetZ);
        tag.setBoolean(TAG_LOCK, lockDirection);
        tag.setBoolean(TAG_DOUBLE_SIDED, doubleSided);
        tag.setByte(TAG_MOUNT_SIDE, (byte) mountSide);
    }

    protected void readPlacement(NBTTagCompound tag) {
        rotation = tag.getInteger(TAG_ROTATION);
        if (tag.hasKey(TAG_SCALE)) scale = tag.getInteger(TAG_SCALE);
        offsetX = tag.getInteger(TAG_OFFSET_X);
        offsetY = tag.getInteger(TAG_OFFSET_Y);
        offsetZ = tag.getInteger(TAG_OFFSET_Z);
        lockDirection = readFlag(tag, TAG_LOCK, lockDirection);
        doubleSided = readFlag(tag, TAG_DOUBLE_SIDED, doubleSided);
        mountSide = tag.hasKey(TAG_MOUNT_SIDE) ? PanelMount.sanitizeSide(tag.getByte(TAG_MOUNT_SIDE))
            : PanelMount.FLOATING;
    }

    protected static boolean readFlag(NBTTagCompound tag, String key, boolean fallback) {
        return tag.hasKey(key) ? tag.getBoolean(key) : fallback;
    }
}
