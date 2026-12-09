package com.powertoolclassic.status;

import java.util.UUID;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S35PacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;

import com.powertoolclassic.client.panel.WorldPanel;
import com.powertoolclassic.client.panel.WorldPanel.Pose;
import com.powertoolclassic.panel.PanelMount;
import com.powertoolclassic.panel.PanelPlacement;
import com.powertoolclassic.panel.PlacementLimits;
import com.powertoolclassic.permission.EditPermission;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import io.netty.buffer.ByteBuf;

public class TileMachineStatus extends TileEntity implements PanelMount.Mountable {

    private static final String TAG_BOUND = "Bound", TAG_TARGET_X = "TargetX", TAG_TARGET_Y = "TargetY",
        TAG_TARGET_Z = "TargetZ", TAG_FACING = "Facing", TAG_HEAD = "ShowHead", TAG_BODY = "ShowBody",
        TAG_TAIL = "ShowTail", TAG_ADVANCED = "ShowAdvanced", TAG_ICON = "ShowIcon", TAG_BASE = "ShowBase",
        TAG_OWNER_MOST = "OwnerMost", TAG_OWNER_LEAST = "OwnerLeast", TAG_FOLLOW_SUPPORT = "FollowSupport",
        TAG_MOUNT_WIDTH = "MountPixelsWide", TAG_MOUNT_HEIGHT = "MountPixelsHigh", TAG_CONTENT_MODE = "ContentMode",
        TAG_HIDE_COMMON = "HideCommonLines", TAG_OPACITY = "BackgroundOpacity", TAG_SIZE_MODE = "SizeMode";

    public boolean bound;
    private int targetX, targetY, targetZ;
    public boolean followSupport;
    public int facing;
    public StatusSettings settings = new StatusSettings();
    public UUID owner;

    public void bind(int x, int y, int z) {
        bound = true;
        followSupport = false;
        targetX = x;
        targetY = y;
        targetZ = z;
        changed();
    }

    // A display mounted on a machine shows that machine, even after the pair is moved together.
    public void bindToSupport() {
        if (!settings.isMounted()) return;
        final int side = settings.mountSide;
        bind(PanelMount.supportX(xCoord, side), PanelMount.supportY(yCoord, side), PanelMount.supportZ(zCoord, side));
        followSupport = true;
        changed();
    }

    public boolean isFollowingSupport() {
        return followSupport && settings.isMounted();
    }

    public int getTargetX() {
        return isFollowingSupport() ? PanelMount.supportX(xCoord, settings.mountSide) : targetX;
    }

    public int getTargetY() {
        return isFollowingSupport() ? PanelMount.supportY(yCoord, settings.mountSide) : targetY;
    }

    public int getTargetZ() {
        return isFollowingSupport() ? PanelMount.supportZ(zCoord, settings.mountSide) : targetZ;
    }

    public void unbind() {
        bound = false;
        changed();
    }

    @Override
    public int getMountSide() {
        return settings.mountSide;
    }

    public void applySettings(StatusSettings changed) {
        settings = changed.copy();
        settings.clamp();
    }

    public void changed() {
        markDirty();
        if (worldObj != null) worldObj.markBlockForUpdate(xCoord, yCoord, zCoord);
    }

    public double distanceSqToTarget() {
        final double dx = getTargetX() - xCoord, dy = getTargetY() - yCoord, dz = getTargetZ() - zCoord;
        return dx * dx + dy * dy + dz * dz;
    }

    @Override
    public boolean canUpdate() {
        return false;
    }

    @Override
    public void writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
        writeDisplay(tag);
        EditPermission.writeUuid(tag, TAG_OWNER_MOST, TAG_OWNER_LEAST, owner);
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        readDisplay(tag);
        owner = EditPermission.readUuid(tag, TAG_OWNER_MOST, TAG_OWNER_LEAST);
    }

    private void writeDisplay(NBTTagCompound tag) {
        tag.setBoolean(TAG_BOUND, bound);
        tag.setInteger(TAG_TARGET_X, targetX);
        tag.setInteger(TAG_TARGET_Y, targetY);
        tag.setInteger(TAG_TARGET_Z, targetZ);
        tag.setInteger(TAG_FACING, facing);
        tag.setBoolean(TAG_FOLLOW_SUPPORT, followSupport);
        settings.write(tag);
    }

    public boolean hidesBase() {
        return !settings.showBase || settings.isMounted();
    }

    private void readDisplay(NBTTagCompound tag) {
        final boolean hadBase = !hidesBase();
        bound = tag.getBoolean(TAG_BOUND);
        targetX = tag.getInteger(TAG_TARGET_X);
        targetY = tag.getInteger(TAG_TARGET_Y);
        targetZ = tag.getInteger(TAG_TARGET_Z);
        facing = tag.getInteger(TAG_FACING);
        followSupport = tag.getBoolean(TAG_FOLLOW_SUPPORT);
        final StatusSettings read = new StatusSettings();
        read.read(tag);
        applySettings(read);
        // The base model is baked into the chunk, so showing or hiding it has to redraw it.
        if (worldObj != null && worldObj.isRemote && hidesBase() == hadBase) {
            worldObj.markBlockRangeForRenderUpdate(xCoord, yCoord, zCoord, xCoord, yCoord, zCoord);
        }
    }

    @Override
    public Packet getDescriptionPacket() {
        final NBTTagCompound tag = new NBTTagCompound();
        writeDisplay(tag);
        return new S35PacketUpdateTileEntity(xCoord, yCoord, zCoord, 0, tag);
    }

    @Override
    public void onDataPacket(NetworkManager manager, S35PacketUpdateTileEntity packet) {
        readDisplay(packet.func_148857_g());
    }

    @Override
    @SideOnly(Side.CLIENT)
    public AxisAlignedBB getRenderBoundingBox() {
        if (settings.isMounted()) {
            final float width = settings.screenWidthBlocks(), height = settings.screenHeightBlocks();
            final double[] shift = WorldPanel.spanCenter(
                Pose.mounted(settings.mountSide, facing, 0),
                width,
                height,
                settings.offsetXBlocks(),
                settings.offsetYBlocks(),
                settings.offsetZBlocks());
            // A hugging screen turns around its own centre, which lies anywhere inside the square it fits in.
            final double reach = settings.hugsContent() ? width : Math.hypot(width, height) / 2;
            final double centerX = xCoord + settings.centerX() + shift[0];
            final double centerY = yCoord + settings.centerY() + shift[1];
            final double centerZ = zCoord + settings.centerZ() + shift[2];
            return AxisAlignedBB
                .getBoundingBox(
                    centerX - reach,
                    centerY - reach,
                    centerZ - reach,
                    centerX + reach,
                    centerY + reach,
                    centerZ + reach)
                .func_111270_a(
                    AxisAlignedBB.getBoundingBox(xCoord, yCoord, zCoord, xCoord + 1, yCoord + 1, zCoord + 1));
        }
        final double reach = 3 + settings.scale / 25.0;
        final double centerX = xCoord + settings.centerX();
        final double centerY = yCoord + settings.centerY();
        final double centerZ = zCoord + settings.centerZ();
        return AxisAlignedBB.getBoundingBox(
            centerX - reach,
            centerY - 1,
            centerZ - reach,
            centerX + reach,
            centerY + reach * 2,
            centerZ + reach);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public double getMaxRenderDistanceSquared() {
        return (double) MachineStatusConfig.viewDistance * MachineStatusConfig.viewDistance;
    }

    public static class StatusSettings extends PanelPlacement {

        public static final int MOUNT_PIXELS_PER_BLOCK = 16;
        public static final int MAX_SCREEN_BLOCKS = 16;
        public static final int MIN_MOUNT_PIXELS = 4, MAX_MOUNT_PIXELS = MAX_SCREEN_BLOCKS * MOUNT_PIXELS_PER_BLOCK;
        public static final int SIZE_AUTO = 0, SIZE_FIXED = 1;
        public static final int CONTENT_WAILA = 0, CONTENT_SCANNER = 1;
        public static final int MAX_OPACITY = 100;

        public boolean showHead = true, showBody = true, showTail = true, showAdvanced = true, showIcon = true;
        public boolean showBase;
        public int sizeMode = SIZE_AUTO;
        public int mountWidth = MOUNT_PIXELS_PER_BLOCK, mountHeight = MOUNT_PIXELS_PER_BLOCK;
        public int contentMode = CONTENT_WAILA;
        public boolean hideCommonLines;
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

        public boolean hidesCommonLines() {
            return hideCommonLines && showsScanner();
        }

        public boolean showsScanner() {
            return contentMode == CONTENT_SCANNER;
        }

        public StatusSettings copy() {
            final StatusSettings copy = new StatusSettings();
            copy.copyPlacement(this);
            copy.showHead = showHead;
            copy.showBody = showBody;
            copy.showTail = showTail;
            copy.showAdvanced = showAdvanced;
            copy.showIcon = showIcon;
            copy.showBase = showBase;
            copy.sizeMode = sizeMode;
            copy.mountWidth = mountWidth;
            copy.mountHeight = mountHeight;
            copy.contentMode = contentMode;
            copy.hideCommonLines = hideCommonLines;
            copy.backgroundOpacity = backgroundOpacity;
            return copy;
        }

        public void clamp() {
            clampPlacement(PlacementLimits.MACHINE_STATUS);
            mountWidth = MathHelper.clamp_int(mountWidth, MIN_MOUNT_PIXELS, MAX_MOUNT_PIXELS);
            mountHeight = MathHelper.clamp_int(mountHeight, MIN_MOUNT_PIXELS, MAX_MOUNT_PIXELS);
            sizeMode = MathHelper.clamp_int(sizeMode, SIZE_AUTO, SIZE_FIXED);
            if (isMounted()) scale = Math.min(scale, maxMountedScale());
            contentMode = MathHelper.clamp_int(contentMode, CONTENT_WAILA, CONTENT_SCANNER);
            backgroundOpacity = MathHelper.clamp_int(backgroundOpacity, 0, MAX_OPACITY);
        }

        public boolean sameAs(StatusSettings other) {
            return samePlacement(other) && showBase == other.showBase
                && sizeMode == other.sizeMode
                && mountWidth == other.mountWidth
                && mountHeight == other.mountHeight
                && backgroundOpacity == other.backgroundOpacity
                && sameContent(other);
        }

        public boolean sameContent(StatusSettings other) {
            return showHead == other.showHead && showBody == other.showBody
                && showTail == other.showTail
                && showAdvanced == other.showAdvanced
                && showIcon == other.showIcon
                && contentMode == other.contentMode
                && hideCommonLines == other.hideCommonLines;
        }

        public void write(ByteBuf buf) {
            writePlacement(buf);
            int flags = 0;
            if (showHead) flags |= 1;
            if (showBody) flags |= 1 << 1;
            if (showTail) flags |= 1 << 2;
            if (showAdvanced) flags |= 1 << 3;
            if (showIcon) flags |= 1 << 4;
            if (showBase) flags |= 1 << 5;
            if (hideCommonLines) flags |= 1 << 6;
            buf.writeByte(flags);
            buf.writeShort(mountWidth);
            buf.writeShort(mountHeight);
            buf.writeByte(contentMode);
            buf.writeByte(backgroundOpacity);
            buf.writeByte(sizeMode);
        }

        public static StatusSettings read(ByteBuf buf) {
            final StatusSettings settings = new StatusSettings();
            settings.readPlacement(buf);
            final int flags = buf.readUnsignedByte();
            settings.showHead = (flags & 1) != 0;
            settings.showBody = (flags & 1 << 1) != 0;
            settings.showTail = (flags & 1 << 2) != 0;
            settings.showAdvanced = (flags & 1 << 3) != 0;
            settings.showIcon = (flags & 1 << 4) != 0;
            settings.showBase = (flags & 1 << 5) != 0;
            settings.hideCommonLines = (flags & 1 << 6) != 0;
            settings.mountWidth = buf.readShort();
            settings.mountHeight = buf.readShort();
            settings.contentMode = buf.readByte();
            settings.backgroundOpacity = buf.readByte();
            settings.sizeMode = buf.readByte();
            return settings;
        }

        public void write(NBTTagCompound tag) {
            writePlacement(tag);
            tag.setBoolean(TAG_HEAD, showHead);
            tag.setBoolean(TAG_BODY, showBody);
            tag.setBoolean(TAG_TAIL, showTail);
            tag.setBoolean(TAG_ADVANCED, showAdvanced);
            tag.setBoolean(TAG_ICON, showIcon);
            tag.setBoolean(TAG_BASE, showBase);
            tag.setShort(TAG_MOUNT_WIDTH, (short) mountWidth);
            tag.setShort(TAG_MOUNT_HEIGHT, (short) mountHeight);
            tag.setByte(TAG_CONTENT_MODE, (byte) contentMode);
            tag.setBoolean(TAG_HIDE_COMMON, hideCommonLines);
            tag.setByte(TAG_OPACITY, (byte) backgroundOpacity);
            tag.setByte(TAG_SIZE_MODE, (byte) sizeMode);
        }

        public void read(NBTTagCompound tag) {
            readPlacement(tag);
            showHead = readFlag(tag, TAG_HEAD, showHead);
            showBody = readFlag(tag, TAG_BODY, showBody);
            showTail = readFlag(tag, TAG_TAIL, showTail);
            showAdvanced = readFlag(tag, TAG_ADVANCED, showAdvanced);
            showIcon = readFlag(tag, TAG_ICON, showIcon);
            showBase = readFlag(tag, TAG_BASE, showBase);
            mountWidth = tag.hasKey(TAG_MOUNT_WIDTH) ? tag.getShort(TAG_MOUNT_WIDTH) : MOUNT_PIXELS_PER_BLOCK;
            mountHeight = tag.hasKey(TAG_MOUNT_HEIGHT) ? tag.getShort(TAG_MOUNT_HEIGHT) : MOUNT_PIXELS_PER_BLOCK;
            contentMode = tag.getByte(TAG_CONTENT_MODE);
            hideCommonLines = tag.getBoolean(TAG_HIDE_COMMON);
            backgroundOpacity = tag.hasKey(TAG_OPACITY) ? tag.getByte(TAG_OPACITY) : MAX_OPACITY;
            sizeMode = tag.getByte(TAG_SIZE_MODE);
            // Saves from 0.1.1 hold a floating scale and offsets that mounted screens ignored back then.
            if (isMounted() && !tag.hasKey(TAG_MOUNT_WIDTH)) {
                scale = DEFAULT_SCALE;
                offsetX = offsetY = offsetZ = 0;
                rotation = PanelMount.snapRotation(rotation);
            }
        }
    }
}
