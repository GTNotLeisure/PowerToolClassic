package com.powertoolclassic.recipe;

import java.util.UUID;
import java.util.regex.Pattern;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S35PacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;

import com.powertoolclassic.panel.PanelMount;
import com.powertoolclassic.panel.PanelPlacement;
import com.powertoolclassic.panel.PlacementLimits;
import com.powertoolclassic.permission.EditPermission;

import cpw.mods.fml.common.network.ByteBufUtils;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import io.netty.buffer.ByteBuf;

public class TileRecipeDisplay extends TileEntity implements PanelMount.Mountable {

    private static final double RENDER_REACH_BASE = 0.5, RENDER_REACH_PER_SCALE = 0.02, MIN_RENDER_REACH = 3;
    private static final double MOUNTED_VIEW_SCALE = 0.6;
    public static final int MAX_RECIPE_LENGTH = 32768;
    public static final int MAX_RECIPE_BYTES = 65535;

    private static final String TAG_RECIPE = "Recipe", TAG_FACING = "Facing", TAG_ITEM_TOOLTIPS = "ItemTooltips",
        TAG_CLICK_LOOKUP = "ClickLookup", TAG_THEME = "Theme", TAG_OWNER_MOST = "OwnerMost",
        TAG_OWNER_LEAST = "OwnerLeast";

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

    @Override
    public int getMountSide() {
        return settings.mountSide;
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

    // Every drawn display holds a full-size canvas, however small it looks from far away.
    @Override
    @SideOnly(Side.CLIENT)
    public double getMaxRenderDistanceSquared() {
        final double viewScale = settings.isMounted() ? MOUNTED_VIEW_SCALE
            : (double) settings.scale / PanelPlacement.DEFAULT_SCALE;
        final double centerDistance = Math.max(
            Math.abs(settings.centerX() - 0.5),
            Math.max(Math.abs(settings.centerY() - 0.5), Math.abs(settings.centerZ() - 0.5)));
        final double reach = Math.max(RecipeDisplays.MIN_VIEW_DISTANCE, RecipeDisplays.viewDistance * viewScale)
            + centerDistance;
        return reach * reach;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public AxisAlignedBB getRenderBoundingBox() {
        if (settings.isMounted())
            return AxisAlignedBB.getBoundingBox(xCoord, yCoord, zCoord, xCoord + 1, yCoord + 1, zCoord + 1);
        final double reach = Math.max(MIN_RENDER_REACH, RENDER_REACH_BASE + RENDER_REACH_PER_SCALE * settings.scale);
        final double centerX = xCoord + settings.centerX();
        final double centerY = yCoord + settings.centerY();
        final double centerZ = zCoord + settings.centerZ();
        return AxisAlignedBB.getBoundingBox(
            centerX - reach,
            centerY - reach,
            centerZ - reach,
            centerX + reach,
            centerY + reach,
            centerZ + reach);
    }

    public static class DisplaySettings extends PanelPlacement {

        public static final String DEFAULT_THEME = "nei_preview";
        private static final int MAX_THEME_LENGTH = 32;
        private static final Pattern THEME_ID = Pattern.compile("[a-z0-9_]+");

        public boolean itemTooltips = true;
        public boolean clickLookup = true;
        public String theme = DEFAULT_THEME;

        public DisplaySettings() {
            lockDirection = true;
        }

        public static boolean isValidTheme(String id) {
            return id != null && id.length() <= MAX_THEME_LENGTH
                && THEME_ID.matcher(id)
                    .matches();
        }

        public DisplaySettings copy() {
            final DisplaySettings copy = new DisplaySettings();
            copy.copyPlacement(this);
            copy.itemTooltips = itemTooltips;
            copy.clickLookup = clickLookup;
            copy.theme = theme;
            return copy;
        }

        public void clamp() {
            clampPlacement(PlacementLimits.RECIPE_DISPLAY);
            if (!isValidTheme(theme)) theme = DEFAULT_THEME;
        }

        public boolean sameAs(DisplaySettings other) {
            return samePlacement(other) && itemTooltips == other.itemTooltips
                && clickLookup == other.clickLookup
                && theme.equals(other.theme);
        }

        public void write(ByteBuf buf) {
            writePlacement(buf);
            buf.writeBoolean(itemTooltips);
            buf.writeBoolean(clickLookup);
            ByteBufUtils.writeUTF8String(buf, theme);
        }

        public static DisplaySettings read(ByteBuf buf) {
            final DisplaySettings settings = new DisplaySettings();
            settings.readPlacement(buf);
            settings.itemTooltips = buf.readBoolean();
            settings.clickLookup = buf.readBoolean();
            settings.theme = ByteBufUtils.readUTF8String(buf);
            return settings;
        }

        public void write(NBTTagCompound tag) {
            writePlacement(tag);
            tag.setBoolean(TAG_ITEM_TOOLTIPS, itemTooltips);
            tag.setBoolean(TAG_CLICK_LOOKUP, clickLookup);
            tag.setString(TAG_THEME, theme);
        }

        public void read(NBTTagCompound tag) {
            readPlacement(tag);
            itemTooltips = readFlag(tag, TAG_ITEM_TOOLTIPS, itemTooltips);
            clickLookup = readFlag(tag, TAG_CLICK_LOOKUP, clickLookup);
            if (tag.hasKey(TAG_THEME)) theme = tag.getString(TAG_THEME);
        }
    }
}
