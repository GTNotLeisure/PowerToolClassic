package com.powertoolclassic.recipe;

import java.util.regex.Pattern;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.AxisAlignedBB;

import com.powertoolclassic.panel.PanelPlacement;
import com.powertoolclassic.panel.SettingsCopy;
import com.powertoolclassic.panel.TileDisplay;

import cpw.mods.fml.common.network.ByteBufUtils;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import io.netty.buffer.ByteBuf;

public class TileRecipeDisplay extends TileDisplay<TileRecipeDisplay.RecipeSettings> {

    private static final double RENDER_REACH_BASE = 0.5, RENDER_REACH_PER_SCALE = 0.02, MIN_RENDER_REACH = 3;
    public static final int MAX_RECIPE_LENGTH = 32768;
    public static final int MAX_RECIPE_BYTES = 65535;

    private static final String TAG_RECIPE = "Recipe", TAG_ITEM_TOOLTIPS = "ItemTooltips",
        TAG_CLICK_LOOKUP = "ClickLookup", TAG_THEME = "Theme";

    public String recipe;

    public TileRecipeDisplay() {
        super(new RecipeSettings());
    }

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
    protected void writeDisplay(NBTTagCompound tag) {
        if (recipe != null) tag.setString(TAG_RECIPE, recipe);
        settings.write(tag);
    }

    @Override
    protected void readDisplay(NBTTagCompound tag) {
        recipe = tag.hasKey(TAG_RECIPE) ? tag.getString(TAG_RECIPE) : null;
        final RecipeSettings read = new RecipeSettings();
        read.read(tag);
        applySettings(read);
    }

    @Override
    @SideOnly(Side.CLIENT)
    protected AxisAlignedBB computeRenderBounds(RecipeSettings shown) {
        if (shown.isMounted())
            return AxisAlignedBB.getBoundingBox(xCoord, yCoord, zCoord, xCoord + 1, yCoord + 1, zCoord + 1);
        final double reach = Math.max(MIN_RENDER_REACH, RENDER_REACH_BASE + RENDER_REACH_PER_SCALE * shown.scale);
        final double centerX = xCoord + shown.centerX();
        final double centerY = yCoord + shown.centerY();
        final double centerZ = zCoord + shown.centerZ();
        return AxisAlignedBB.getBoundingBox(
            centerX - reach,
            centerY - reach,
            centerZ - reach,
            centerX + reach,
            centerY + reach,
            centerZ + reach);
    }

    public static class RecipeSettings extends PanelPlacement implements SettingsCopy<RecipeSettings> {

        public static final String DEFAULT_THEME = "nei_preview";
        private static final int MAX_THEME_LENGTH = 32;
        private static final Pattern THEME_ID = Pattern.compile("[a-z0-9_]+");

        public boolean itemTooltips = true;
        public boolean clickLookup = true;
        // Kept from the removed theme choice, so old saves and 0.1.3 clients still read and write it.
        public String theme = DEFAULT_THEME;

        public RecipeSettings() {
            lockDirection = true;
        }

        public static boolean isValidTheme(String id) {
            return id != null && id.length() <= MAX_THEME_LENGTH
                && THEME_ID.matcher(id)
                    .matches();
        }

        @Override
        public RecipeSettings copy() {
            final RecipeSettings copy = new RecipeSettings();
            copy.copyPlacement(this);
            copy.itemTooltips = itemTooltips;
            copy.clickLookup = clickLookup;
            copy.theme = theme;
            return copy;
        }

        @Override
        public void clamp() {
            clampPlacement(RecipeDisplays.LIMITS);
            if (!isValidTheme(theme)) theme = DEFAULT_THEME;
        }

        public boolean sameAs(RecipeSettings other) {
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

        public static RecipeSettings read(ByteBuf buf) {
            final RecipeSettings settings = new RecipeSettings();
            settings.readPlacement(buf);
            settings.itemTooltips = buf.readBoolean();
            settings.clickLookup = buf.readBoolean();
            settings.theme = ByteBufUtils.readUTF8String(buf);
            return settings;
        }

        @Override
        public void write(NBTTagCompound tag) {
            writePlacement(tag);
            tag.setBoolean(TAG_ITEM_TOOLTIPS, itemTooltips);
            tag.setBoolean(TAG_CLICK_LOOKUP, clickLookup);
            tag.setString(TAG_THEME, theme);
        }

        @Override
        public void read(NBTTagCompound tag) {
            readPlacement(tag);
            itemTooltips = readFlag(tag, TAG_ITEM_TOOLTIPS, itemTooltips);
            clickLookup = readFlag(tag, TAG_CLICK_LOOKUP, clickLookup);
            if (tag.hasKey(TAG_THEME)) theme = tag.getString(TAG_THEME);
        }
    }
}
