package com.powertoolclassic.itemdisplay;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;

import com.powertoolclassic.panel.PanelGeometry;
import com.powertoolclassic.panel.PlacementLimits;
import com.powertoolclassic.panel.ScreenPlacement;
import com.powertoolclassic.panel.TileDisplay;
import com.powertoolclassic.panel.ViewDistance;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import io.netty.buffer.ByteBuf;

public class TileItemDisplay extends TileDisplay<TileItemDisplay.ItemSettings> {

    private static final String TAG_ITEM = "Item", TAG_ITEM_VIEW = "ItemView", TAG_TOOLTIP = "ShowTooltip",
        TAG_TOOLTIP_ON_LOOK = "TooltipOnLook", TAG_ADVANCED = "ShowAdvanced", TAG_SPIN = "Spin",
        TAG_TOOLTIP_X = "TooltipOffsetX", TAG_TOOLTIP_Y = "TooltipOffsetY", TAG_ITEM_SCALE = "ItemScale";
    private static final double MODEL_REACH = 1;

    public ItemStack item;
    public int revision;

    public TileItemDisplay() {
        super(new ItemSettings());
    }

    public boolean setItem(ItemStack stack) {
        if (stack == null) {
            item = null;
            return true;
        }
        final ItemStack copy = ItemCodec.displayCopy(stack);
        if (copy == null) return false;
        item = copy;
        return true;
    }

    @Override
    protected ItemSettings sanitized(ItemSettings changed) {
        final ItemSettings copy = changed.copy();
        copy.clamp();
        return copy;
    }

    @Override
    public boolean hidesBase() {
        return !settings.showBase || settings.isMounted();
    }

    @Override
    protected void writeDisplay(NBTTagCompound tag) {
        if (item != null) tag.setTag(TAG_ITEM, item.writeToNBT(new NBTTagCompound()));
        settings.write(tag);
    }

    @Override
    protected void readDisplay(NBTTagCompound tag) {
        item = tag.hasKey(TAG_ITEM) ? ItemStack.loadItemStackFromNBT(tag.getCompoundTag(TAG_ITEM)) : null;
        if (item != null && item.getItem() == null) item = null;
        final ItemSettings read = new ItemSettings();
        read.read(tag);
        applySettings(read);
        revision++;
    }

    @Override
    @SideOnly(Side.CLIENT)
    protected AxisAlignedBB computeRenderBounds(ItemSettings current) {
        final double extra = MODEL_REACH * current.scale
            / ItemSettings.DEFAULT_SCALE
            * current.itemScale
            / ItemSettings.DEFAULT_SCALE + current.screenHeightBlocks()
            + current.screenWidthBlocks()
            + Math.abs(current.tooltipOffsetXBlocks())
            + Math.abs(current.tooltipOffsetYBlocks());
        return PanelGeometry.renderBounds(this, current, facing, extra);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public double getMaxRenderDistanceSquared() {
        return ViewDistance.reachSquared(settings.viewSize(), settings.tooltipViewOffset());
    }

    public static class ItemSettings extends ScreenPlacement {

        public static final int VIEW_ICON = 0, VIEW_MODEL = 1, VIEW_NONE = 2;
        public static final int MIN_ITEM_SCALE = 10, MAX_ITEM_SCALE = 400;

        public int itemView = VIEW_ICON;
        public boolean showTooltip = true;
        public boolean tooltipOnLook;
        public boolean showAdvanced;
        public boolean spin = true;
        public int tooltipOffsetX, tooltipOffsetY;
        public int itemScale = DEFAULT_SCALE;

        public double tooltipOffsetXBlocks() {
            return tooltipOffsetX / OFFSET_STEPS_PER_BLOCK;
        }

        public double tooltipOffsetYBlocks() {
            return tooltipOffsetY / OFFSET_STEPS_PER_BLOCK;
        }

        public double tooltipViewOffset() {
            return viewOffset() + Math.max(Math.abs(tooltipOffsetXBlocks()), Math.abs(tooltipOffsetYBlocks()));
        }

        public double tooltipReach() {
            return ViewDistance.reach(ItemDisplays.tooltipDistance, viewSize(), tooltipViewOffset());
        }

        public boolean showsIcon() {
            return itemView == VIEW_ICON;
        }

        public boolean showsModel() {
            return itemView == VIEW_MODEL;
        }

        public ItemSettings copy() {
            final ItemSettings copy = new ItemSettings();
            copy.copyScreen(this);
            copy.itemView = itemView;
            copy.showTooltip = showTooltip;
            copy.tooltipOnLook = tooltipOnLook;
            copy.showAdvanced = showAdvanced;
            copy.spin = spin;
            copy.tooltipOffsetX = tooltipOffsetX;
            copy.tooltipOffsetY = tooltipOffsetY;
            copy.itemScale = itemScale;
            return copy;
        }

        public void clamp() {
            clampScreen(PlacementLimits.ITEM_DISPLAY);
            itemView = MathHelper.clamp_int(itemView, VIEW_ICON, VIEW_NONE);
            if (itemView == VIEW_NONE) showTooltip = true;
            final int maxOffset = maxOffsetSteps(PlacementLimits.ITEM_DISPLAY);
            tooltipOffsetX = MathHelper.clamp_int(tooltipOffsetX, -maxOffset, maxOffset);
            tooltipOffsetY = MathHelper.clamp_int(tooltipOffsetY, -maxOffset, maxOffset);
            itemScale = MathHelper.clamp_int(itemScale, MIN_ITEM_SCALE, MAX_ITEM_SCALE);
        }

        public boolean sameAs(ItemSettings other) {
            return sameScreen(other) && sameContent(other)
                && spin == other.spin
                && tooltipOffsetX == other.tooltipOffsetX
                && tooltipOffsetY == other.tooltipOffsetY
                && itemScale == other.itemScale;
        }

        public boolean sameContent(ItemSettings other) {
            return itemView == other.itemView && showTooltip == other.showTooltip
                && tooltipOnLook == other.tooltipOnLook
                && showAdvanced == other.showAdvanced;
        }

        public void write(ByteBuf buf) {
            writeScreen(buf);
            buf.writeByte(itemView);
            int flags = 0;
            if (showTooltip) flags |= 1;
            if (tooltipOnLook) flags |= 1 << 1;
            if (showAdvanced) flags |= 1 << 2;
            if (spin) flags |= 1 << 3;
            buf.writeByte(flags);
            buf.writeShort(tooltipOffsetX);
            buf.writeShort(tooltipOffsetY);
            buf.writeShort(itemScale);
        }

        public static ItemSettings read(ByteBuf buf) {
            final ItemSettings settings = new ItemSettings();
            settings.readScreen(buf);
            settings.itemView = buf.readByte();
            final int flags = buf.readUnsignedByte();
            settings.showTooltip = (flags & 1) != 0;
            settings.tooltipOnLook = (flags & 1 << 1) != 0;
            settings.showAdvanced = (flags & 1 << 2) != 0;
            settings.spin = (flags & 1 << 3) != 0;
            settings.tooltipOffsetX = buf.readShort();
            settings.tooltipOffsetY = buf.readShort();
            settings.itemScale = buf.readShort();
            return settings;
        }

        public void write(NBTTagCompound tag) {
            writeScreen(tag);
            tag.setByte(TAG_ITEM_VIEW, (byte) itemView);
            tag.setBoolean(TAG_TOOLTIP, showTooltip);
            tag.setBoolean(TAG_TOOLTIP_ON_LOOK, tooltipOnLook);
            tag.setBoolean(TAG_ADVANCED, showAdvanced);
            tag.setBoolean(TAG_SPIN, spin);
            tag.setShort(TAG_TOOLTIP_X, (short) tooltipOffsetX);
            tag.setShort(TAG_TOOLTIP_Y, (short) tooltipOffsetY);
            tag.setShort(TAG_ITEM_SCALE, (short) itemScale);
        }

        public void read(NBTTagCompound tag) {
            readScreen(tag);
            itemView = tag.getByte(TAG_ITEM_VIEW);
            showTooltip = readFlag(tag, TAG_TOOLTIP, showTooltip);
            tooltipOnLook = tag.getBoolean(TAG_TOOLTIP_ON_LOOK);
            showAdvanced = tag.getBoolean(TAG_ADVANCED);
            spin = readFlag(tag, TAG_SPIN, spin);
            tooltipOffsetX = tag.getShort(TAG_TOOLTIP_X);
            tooltipOffsetY = tag.getShort(TAG_TOOLTIP_Y);
            if (tag.hasKey(TAG_ITEM_SCALE)) itemScale = tag.getShort(TAG_ITEM_SCALE);
        }
    }
}
