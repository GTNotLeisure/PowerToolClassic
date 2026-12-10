package com.powertoolclassic.status;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;

import com.powertoolclassic.panel.PanelGeometry;
import com.powertoolclassic.panel.PanelMount;
import com.powertoolclassic.panel.PlacementLimits;
import com.powertoolclassic.panel.ScreenPlacement;
import com.powertoolclassic.panel.TileDisplay;
import com.powertoolclassic.panel.ViewDistance;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import io.netty.buffer.ByteBuf;

public class TileMachineStatus extends TileDisplay<TileMachineStatus.StatusSettings> {

    private static final String TAG_BOUND = "Bound", TAG_TARGET_X = "TargetX", TAG_TARGET_Y = "TargetY",
        TAG_TARGET_Z = "TargetZ", TAG_HEAD = "ShowHead", TAG_BODY = "ShowBody", TAG_TAIL = "ShowTail",
        TAG_ADVANCED = "ShowAdvanced", TAG_ICON = "ShowIcon", TAG_FOLLOW_SUPPORT = "FollowSupport",
        TAG_CONTENT_MODE = "ContentMode", TAG_HIDE_COMMON = "HideCommonLines";

    public boolean bound;
    private int targetX, targetY, targetZ;
    public boolean followSupport;

    public TileMachineStatus() {
        super(new StatusSettings());
    }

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
    protected StatusSettings sanitized(StatusSettings changed) {
        final StatusSettings copy = changed.copy();
        copy.clamp();
        return copy;
    }

    public double distanceSqToTarget() {
        final double dx = getTargetX() - xCoord, dy = getTargetY() - yCoord, dz = getTargetZ() - zCoord;
        return dx * dx + dy * dy + dz * dz;
    }

    @Override
    protected void writeDisplay(NBTTagCompound tag) {
        tag.setBoolean(TAG_BOUND, bound);
        tag.setInteger(TAG_TARGET_X, targetX);
        tag.setInteger(TAG_TARGET_Y, targetY);
        tag.setInteger(TAG_TARGET_Z, targetZ);
        tag.setBoolean(TAG_FOLLOW_SUPPORT, followSupport);
        settings.write(tag);
    }

    @Override
    public boolean hidesBase() {
        return !settings.showBase || settings.isMounted();
    }

    @Override
    protected void readDisplay(NBTTagCompound tag) {
        bound = tag.getBoolean(TAG_BOUND);
        targetX = tag.getInteger(TAG_TARGET_X);
        targetY = tag.getInteger(TAG_TARGET_Y);
        targetZ = tag.getInteger(TAG_TARGET_Z);
        followSupport = tag.getBoolean(TAG_FOLLOW_SUPPORT);
        final StatusSettings read = new StatusSettings();
        read.read(tag);
        applySettings(read);
    }

    @Override
    @SideOnly(Side.CLIENT)
    protected AxisAlignedBB computeRenderBounds(StatusSettings current) {
        return PanelGeometry.renderBounds(this, current, facing, 0);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public double getMaxRenderDistanceSquared() {
        return ViewDistance.reachSquared(settings);
    }

    public static class StatusSettings extends ScreenPlacement {

        public static final int CONTENT_WAILA = 0, CONTENT_SCANNER = 1;

        public boolean showHead = true, showBody = true, showTail = true, showAdvanced = true, showIcon = true;
        public int contentMode = CONTENT_WAILA;
        public boolean hideCommonLines;

        public boolean hidesCommonLines() {
            return hideCommonLines && showsScanner();
        }

        public boolean showsScanner() {
            return contentMode == CONTENT_SCANNER;
        }

        public StatusSettings copy() {
            final StatusSettings copy = new StatusSettings();
            copy.copyScreen(this);
            copy.showHead = showHead;
            copy.showBody = showBody;
            copy.showTail = showTail;
            copy.showAdvanced = showAdvanced;
            copy.showIcon = showIcon;
            copy.contentMode = contentMode;
            copy.hideCommonLines = hideCommonLines;
            return copy;
        }

        public void clamp() {
            clampScreen(PlacementLimits.MACHINE_STATUS);
            contentMode = MathHelper.clamp_int(contentMode, CONTENT_WAILA, CONTENT_SCANNER);
        }

        public boolean sameAs(StatusSettings other) {
            return sameScreen(other) && sameContent(other);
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
            writeScreen(buf);
            int flags = 0;
            if (showHead) flags |= 1;
            if (showBody) flags |= 1 << 1;
            if (showTail) flags |= 1 << 2;
            if (showAdvanced) flags |= 1 << 3;
            if (showIcon) flags |= 1 << 4;
            if (hideCommonLines) flags |= 1 << 5;
            buf.writeByte(flags);
            buf.writeByte(contentMode);
        }

        public static StatusSettings read(ByteBuf buf) {
            final StatusSettings settings = new StatusSettings();
            settings.readScreen(buf);
            final int flags = buf.readUnsignedByte();
            settings.showHead = (flags & 1) != 0;
            settings.showBody = (flags & 1 << 1) != 0;
            settings.showTail = (flags & 1 << 2) != 0;
            settings.showAdvanced = (flags & 1 << 3) != 0;
            settings.showIcon = (flags & 1 << 4) != 0;
            settings.hideCommonLines = (flags & 1 << 5) != 0;
            settings.contentMode = buf.readByte();
            return settings;
        }

        public void write(NBTTagCompound tag) {
            writeScreen(tag);
            tag.setBoolean(TAG_HEAD, showHead);
            tag.setBoolean(TAG_BODY, showBody);
            tag.setBoolean(TAG_TAIL, showTail);
            tag.setBoolean(TAG_ADVANCED, showAdvanced);
            tag.setBoolean(TAG_ICON, showIcon);
            tag.setByte(TAG_CONTENT_MODE, (byte) contentMode);
            tag.setBoolean(TAG_HIDE_COMMON, hideCommonLines);
        }

        public void read(NBTTagCompound tag) {
            readScreen(tag);
            showHead = readFlag(tag, TAG_HEAD, showHead);
            showBody = readFlag(tag, TAG_BODY, showBody);
            showTail = readFlag(tag, TAG_TAIL, showTail);
            showAdvanced = readFlag(tag, TAG_ADVANCED, showAdvanced);
            showIcon = readFlag(tag, TAG_ICON, showIcon);
            contentMode = tag.getByte(TAG_CONTENT_MODE);
            hideCommonLines = tag.getBoolean(TAG_HIDE_COMMON);
            // Saves from 0.1.1 hold a floating scale and offsets that mounted screens ignored back then.
            if (isMounted() && !tag.hasKey(TAG_MOUNT_WIDTH)) {
                scale = DEFAULT_SCALE;
                offsetX = offsetY = offsetZ = 0;
                rotation = PanelMount.snapRotation(rotation);
            }
        }
    }
}
