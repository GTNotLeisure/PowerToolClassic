package com.holoboard.status;

import java.util.UUID;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S35PacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;

import com.holoboard.panel.PanelPlacement;
import com.holoboard.panel.PlacementLimits;
import com.holoboard.permission.EditPermission;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import io.netty.buffer.ByteBuf;

public class TileMachineStatus extends TileEntity {

    public static final int MAX_ROTATION = 180;

    private static final String TAG_BOUND = "Bound", TAG_TARGET_X = "TargetX", TAG_TARGET_Y = "TargetY",
        TAG_TARGET_Z = "TargetZ", TAG_FACING = "Facing", TAG_HEAD = "ShowHead", TAG_BODY = "ShowBody",
        TAG_TAIL = "ShowTail", TAG_ADVANCED = "ShowAdvanced", TAG_ICON = "ShowIcon", TAG_OWNER_MOST = "OwnerMost",
        TAG_OWNER_LEAST = "OwnerLeast";

    public boolean bound;
    public int targetX, targetY, targetZ;
    public int facing;
    public StatusSettings settings = new StatusSettings();
    public UUID owner;

    public void bind(int x, int y, int z) {
        bound = true;
        targetX = x;
        targetY = y;
        targetZ = z;
        changed();
    }

    public void unbind() {
        bound = false;
        changed();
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
        final double dx = targetX - xCoord, dy = targetY - yCoord, dz = targetZ - zCoord;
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
        settings.write(tag);
    }

    private void readDisplay(NBTTagCompound tag) {
        bound = tag.getBoolean(TAG_BOUND);
        targetX = tag.getInteger(TAG_TARGET_X);
        targetY = tag.getInteger(TAG_TARGET_Y);
        targetZ = tag.getInteger(TAG_TARGET_Z);
        facing = tag.getInteger(TAG_FACING);
        final StatusSettings read = new StatusSettings();
        read.read(tag);
        applySettings(read);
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
        final double reach = 3 + settings.scale / 25.0;
        final double centerX = xCoord + 0.5 + settings.offsetXBlocks();
        final double centerY = yCoord + 0.5 + settings.offsetYBlocks();
        final double centerZ = zCoord + 0.5 + settings.offsetZBlocks();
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

        public boolean showHead = true, showBody = true, showTail = true, showAdvanced = true, showIcon = true;

        public StatusSettings copy() {
            final StatusSettings copy = new StatusSettings();
            copy.copyPlacement(this);
            copy.showHead = showHead;
            copy.showBody = showBody;
            copy.showTail = showTail;
            copy.showAdvanced = showAdvanced;
            copy.showIcon = showIcon;
            return copy;
        }

        public void clamp() {
            clampPlacement(MAX_ROTATION, PlacementLimits.MACHINE_STATUS);
        }

        public boolean sameAs(StatusSettings other) {
            return samePlacement(other) && sameContent(other);
        }

        public boolean sameContent(StatusSettings other) {
            return showHead == other.showHead && showBody == other.showBody
                && showTail == other.showTail
                && showAdvanced == other.showAdvanced
                && showIcon == other.showIcon;
        }

        public void write(ByteBuf buf) {
            writePlacement(buf);
            int flags = 0;
            if (showHead) flags |= 1;
            if (showBody) flags |= 1 << 1;
            if (showTail) flags |= 1 << 2;
            if (showAdvanced) flags |= 1 << 3;
            if (showIcon) flags |= 1 << 4;
            buf.writeByte(flags);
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
            return settings;
        }

        public void write(NBTTagCompound tag) {
            writePlacement(tag);
            tag.setBoolean(TAG_HEAD, showHead);
            tag.setBoolean(TAG_BODY, showBody);
            tag.setBoolean(TAG_TAIL, showTail);
            tag.setBoolean(TAG_ADVANCED, showAdvanced);
            tag.setBoolean(TAG_ICON, showIcon);
        }

        public void read(NBTTagCompound tag) {
            readPlacement(tag);
            showHead = readFlag(tag, TAG_HEAD, showHead);
            showBody = readFlag(tag, TAG_BODY, showBody);
            showTail = readFlag(tag, TAG_TAIL, showTail);
            showAdvanced = readFlag(tag, TAG_ADVANCED, showAdvanced);
            showIcon = readFlag(tag, TAG_ICON, showIcon);
        }
    }
}
