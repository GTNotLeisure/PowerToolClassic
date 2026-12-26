package com.powertoolclassic.panel;

import java.util.UUID;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S35PacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;

import com.github.bsideup.jabel.Desugar;
import com.powertoolclassic.permission.EditPermission;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

public abstract class TileDisplay<S extends PanelPlacement & SettingsCopy<S>> extends TileEntity
    implements PanelMount.Mountable {

    private static final String TAG_FACING = "Facing", TAG_OWNER_MOST = "OwnerMost", TAG_OWNER_LEAST = "OwnerLeast";
    private static final double HINT_BOTTOM = 1.05;
    public static final int BEAM_PASS = 1;

    public int facing;
    public UUID owner;
    public S settings;
    public RenderBounds<S> bounds;

    protected TileDisplay(S settings) {
        this.settings = settings;
    }

    protected S sanitized(S changed) {
        final S copy = changed.copy();
        copy.clamp();
        return copy;
    }

    /** Writes everything other players need to draw the display. */
    protected abstract void writeDisplay(NBTTagCompound tag);

    /** Reads what {@link #writeDisplay} wrote, from the save or from the server. */
    protected abstract void readDisplay(NBTTagCompound tag);

    /** Returns the box the display is drawn in with these settings. Called on the client only. */
    @SideOnly(Side.CLIENT)
    protected abstract AxisAlignedBB computeRenderBounds(S shown);

    /** Called on both sides after the item placed this display and its mount side was set. */
    public void onPlaced(EntityPlayer player, int side) {}

    public boolean hidesBase() {
        return settings instanceof ScreenPlacement screen && (screen.isMounted() || !screen.showBase && hasContent());
    }

    public boolean showsSymbol() {
        return !hidesBase() && !hasContent();
    }

    public boolean showsBeam() {
        return settings instanceof ScreenPlacement screen && screen.showBeam && !hidesBase();
    }

    protected boolean hasContent() {
        return true;
    }

    // Why: light drawn before water and glass would hide them, so the beam waits for the pass after them.
    @Override
    public boolean shouldRenderInPass(int pass) {
        return super.shouldRenderInPass(pass) || pass == BEAM_PASS && showsBeam();
    }

    public double hintLift(double bottom) {
        return showsSymbol() ? Math.max(0, HINT_BOTTOM - bottom) : 0;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public double getMaxRenderDistanceSquared() {
        return ViewDistance.reachSquared(settings);
    }

    // Render caches compare settings by reference, so settings are always replaced, never changed in place.
    public void applySettings(S changed) {
        final Look before = look();
        settings = sanitized(changed);
        redrawIfChanged(before);
    }

    private Look look() {
        return new Look(hidesBase(), showsSymbol(), facing);
    }

    // Why: the base model is baked into the chunk, so showing, hiding or turning it has to redraw it.
    private void redrawIfChanged(Look before) {
        if (worldObj != null && worldObj.isRemote && !look().equals(before)) {
            worldObj.markBlockRangeForRenderUpdate(xCoord, yCoord, zCoord, xCoord, yCoord, zCoord);
        }
    }

    // An editor sends all its settings, next to those it sent before. Only what differs was changed in it; the rest
    // may be out of date, since another player can have the same display open.
    public void applyEdit(S edited, S sentBefore) {
        if (sentBefore == null) {
            applySettings(edited);
            return;
        }
        final NBTTagCompound merged = new NBTTagCompound(), before = new NBTTagCompound(), after = new NBTTagCompound();
        settings.write(merged);
        sentBefore.write(before);
        edited.write(after);
        for (String key : after.func_150296_c()) {
            final NBTBase value = after.getTag(key);
            if (!value.equals(before.getTag(key))) merged.setTag(key, value);
        }
        final S result = settings.copy();
        result.read(merged);
        applySettings(result);
    }

    public void changed() {
        markDirty();
        if (worldObj != null) worldObj.markBlockForUpdate(xCoord, yCoord, zCoord);
    }

    @Override
    public int getMountSide() {
        return settings.mountSide;
    }

    @Override
    public boolean canUpdate() {
        return false;
    }

    @Override
    public void writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
        writeDescription(tag);
        EditPermission.writeUuid(tag, TAG_OWNER_MOST, TAG_OWNER_LEAST, owner);
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        readDescription(tag);
        owner = EditPermission.readUuid(tag, TAG_OWNER_MOST, TAG_OWNER_LEAST);
    }

    private void writeDescription(NBTTagCompound tag) {
        tag.setInteger(TAG_FACING, facing);
        writeDisplay(tag);
    }

    private void readDescription(NBTTagCompound tag) {
        final Look before = look();
        facing = tag.getInteger(TAG_FACING);
        readDisplay(tag);
        redrawIfChanged(before);
    }

    public NBTTagCompound writeSyncTag() {
        final NBTTagCompound tag = new NBTTagCompound();
        writeDescription(tag);
        return tag;
    }

    @Override
    public Packet getDescriptionPacket() {
        return new S35PacketUpdateTileEntity(xCoord, yCoord, zCoord, 0, writeSyncTag());
    }

    @Override
    public void onDataPacket(NetworkManager manager, S35PacketUpdateTileEntity packet) {
        readDescription(packet.func_148857_g());
    }

    @Override
    @SideOnly(Side.CLIENT)
    public AxisAlignedBB getRenderBoundingBox() {
        final S current = settings;
        final RenderBounds<S> cached = bounds;
        if (cached != null && cached.matches(current, facing)) return cached.box();
        final AxisAlignedBB box = computeRenderBounds(current);
        bounds = new RenderBounds<>(current, facing, box);
        return box;
    }

    @Desugar
    private record Look(boolean hidesBase, boolean showsSymbol, int facing) {}
}
