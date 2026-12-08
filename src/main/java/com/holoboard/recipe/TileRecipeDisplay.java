package com.holoboard.recipe;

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

public class TileRecipeDisplay extends TileEntity {

    public static final int MAX_ROTATION = 90;
    private static final double RENDER_REACH_BASE = 0.5, RENDER_REACH_PER_SCALE = 0.02, MIN_RENDER_REACH = 3;
    public static final int MAX_RECIPE_LENGTH = 32768;
    public static final int MAX_RECIPE_BYTES = 65535;

    private static final String TAG_RECIPE = "Recipe", TAG_FACING = "Facing", TAG_ITEM_TOOLTIPS = "ItemTooltips",
        TAG_OWNER_MOST = "OwnerMost", TAG_OWNER_LEAST = "OwnerLeast";

    public String recipe;
    public int facing;
    public DisplaySettings settings = new DisplaySettings();
    public UUID owner;

    // NBT strings go through DataOutput.writeUTF, which throws above 65535 encoded bytes.
    public static boolean isStorableRecipe(String recipe) {
        if (recipe.length() > MAX_RECIPE_LENGTH) return false;
        int bytes = 0;
        for (int i = 0; i < recipe.length(); i++) {
            final char c = recipe.charAt(i);
            bytes += c >= 0x0001 && c <= 0x007F ? 1 : c <= 0x07FF ? 2 : 3;
        }
        return bytes <= MAX_RECIPE_BYTES;
    }

    public void applySettings(DisplaySettings changed) {
        settings = changed.copy();
        settings.clamp();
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
        if (recipe != null) tag.setString(TAG_RECIPE, recipe);
        tag.setInteger(TAG_FACING, facing);
        settings.write(tag);
    }

    private void readDisplay(NBTTagCompound tag) {
        recipe = tag.hasKey(TAG_RECIPE) ? tag.getString(TAG_RECIPE) : null;
        facing = tag.getInteger(TAG_FACING);
        final DisplaySettings read = new DisplaySettings();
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
        final double reach = Math.max(MIN_RENDER_REACH, RENDER_REACH_BASE + RENDER_REACH_PER_SCALE * settings.scale);
        final double centerX = xCoord + 0.5 + settings.offsetXBlocks();
        final double centerY = yCoord + 0.5 + settings.offsetYBlocks();
        final double centerZ = zCoord + 0.5 + settings.offsetZBlocks();
        return AxisAlignedBB.getBoundingBox(
            centerX - reach,
            centerY - reach,
            centerZ - reach,
            centerX + reach,
            centerY + reach,
            centerZ + reach);
    }

    public static class DisplaySettings extends PanelPlacement {

        public boolean itemTooltips = true;

        public DisplaySettings() {
            lockDirection = true;
        }

        public DisplaySettings copy() {
            final DisplaySettings copy = new DisplaySettings();
            copy.copyPlacement(this);
            copy.itemTooltips = itemTooltips;
            return copy;
        }

        public void clamp() {
            clampPlacement(MAX_ROTATION, PlacementLimits.RECIPE_DISPLAY);
        }

        public boolean sameAs(DisplaySettings other) {
            return samePlacement(other) && itemTooltips == other.itemTooltips;
        }

        public void write(ByteBuf buf) {
            writePlacement(buf);
            buf.writeBoolean(itemTooltips);
        }

        public static DisplaySettings read(ByteBuf buf) {
            final DisplaySettings settings = new DisplaySettings();
            settings.readPlacement(buf);
            settings.itemTooltips = buf.readBoolean();
            return settings;
        }

        public void write(NBTTagCompound tag) {
            writePlacement(tag);
            tag.setBoolean(TAG_ITEM_TOOLTIPS, itemTooltips);
        }

        public void read(NBTTagCompound tag) {
            readPlacement(tag);
            itemTooltips = readFlag(tag, TAG_ITEM_TOOLTIPS, itemTooltips);
        }
    }
}
