package com.powertoolclassic.imagedisplay;

import java.util.UUID;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;

import com.powertoolclassic.panel.PanelGeometry;
import com.powertoolclassic.panel.ScreenPlacement;
import com.powertoolclassic.panel.SettingsCopy;
import com.powertoolclassic.panel.TileDisplay;
import com.powertoolclassic.permission.EditPermission;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import io.netty.buffer.ByteBuf;

public class TileImageDisplay extends TileDisplay<TileImageDisplay.ImageSettings> {

    private static final String TAG_HASH = "ImageHash", TAG_WIDTH = "ImageWidth", TAG_HEIGHT = "ImageHeight",
        TAG_FRAMES = "ImageFrames", TAG_ADDED_BY_MOST = "AddedByMost", TAG_ADDED_BY_LEAST = "AddedByLeast",
        TAG_FIT = "Fit", TAG_SHARP_PIXELS = "SharpPixels", TAG_PIXELATE_SIDE = "PixelateSide", TAG_LINK_ID = "LinkId";
    private static final double BOUNDS_MARGIN = 0.1;

    public String imageHash;
    public int linkId;
    public int imageWidth, imageHeight, imageFrames;
    public UUID addedBy;

    public TileImageDisplay() {
        super(new ImageSettings());
    }

    public static boolean isValidSize(int width, int height) {
        return width > 0 && height > 0
            && width <= ImageDisplayConfig.MAX_IMAGE_SIDE
            && height <= ImageDisplayConfig.MAX_IMAGE_SIDE;
    }

    public static boolean isValidImage(String hash, int width, int height) {
        return ImageHash.isValid(hash) && isValidSize(width, height);
    }

    public boolean setImage(String hash, int width, int height, int frames, UUID imageUploader) {
        if (!isValidImage(hash, width, height)) return false;
        imageHash = hash;
        linkId = 0;
        imageWidth = width;
        imageHeight = height;
        imageFrames = Math.max(1, frames);
        addedBy = imageUploader;
        return true;
    }

    public boolean setLink(int id, int width, int height, UUID linkAdder) {
        if (id <= 0 || !isValidSize(width, height)) return false;
        imageHash = null;
        linkId = id;
        imageWidth = width;
        imageHeight = height;
        imageFrames = 1;
        addedBy = linkAdder;
        return true;
    }

    // Client only: the site may have changed a linked picture to one of another shape since the link was set. The
    // shorter side of a thumbnail is rounded, so one pixel more or less is still the same shape. The full picture
    // follows its thumbnail, so its size counts in the end.
    public void takeShape(int width, int height) {
        final long off = Math.abs((long) width * imageHeight - (long) height * imageWidth);
        if (off <= Math.max(imageWidth, imageHeight) && width <= imageWidth) return;
        imageWidth = width;
        imageHeight = height;
    }

    public void clearImage() {
        imageHash = null;
        linkId = 0;
        imageWidth = imageHeight = imageFrames = 0;
        addedBy = null;
    }

    public boolean hasImage() {
        return imageHash != null || linkId > 0;
    }

    public boolean isLink() {
        return linkId > 0;
    }

    public ImageIndex.Place place() {
        return new ImageIndex.Place(worldObj == null ? 0 : worldObj.provider.dimensionId, xCoord, yCoord, zCoord);
    }

    // Server only: the index records which places show each image, so moves and copies cannot miscount.
    public void showStored(ImageIndex.Entry entry, EntityPlayer actor) {
        unbind(actor);
        if (entry != null) setImage(entry.hash, entry.width, entry.height, entry.frames, entry.uploader);
        else clearImage();
        bind(actor);
    }

    public void showLink(ImageIndex.LinkEntry entry, int width, int height, EntityPlayer actor) {
        unbind(actor);
        if (!setLink(entry.id, width, height, entry.addedBy)) clearImage();
        bind(actor);
    }

    private void unbind(EntityPlayer actor) {
        if (imageHash != null) ImageStorage.detach(imageHash, place(), actor);
        else if (linkId > 0) ImageStorage.detachLink(linkId, place(), actor);
    }

    private void bind(EntityPlayer actor) {
        if (imageHash != null) ImageStorage.attach(imageHash, place(), actor);
        else if (linkId > 0) ImageStorage.attachLink(linkId, place(), actor);
    }

    // Runs when the display loads with its chunk and when a moved copy is placed, so both are counted.
    @Override
    public void validate() {
        super.validate();
        if (worldObj != null && !worldObj.isRemote) bind(null);
    }

    public void removedByBreak() {
        unbind(null);
    }

    // Versions up to 0.2.1 saved links without their adder or with the one of an earlier image; the link table has it.
    @Override
    public NBTTagCompound writeSyncTag() {
        final ImageIndex.LinkEntry entry = isLink() ? ImageStorage.INDEX.link(linkId) : null;
        if (entry != null) addedBy = entry.addedBy;
        return super.writeSyncTag();
    }

    @Override
    protected boolean hasContent() {
        return hasImage();
    }

    @Override
    protected void writeDisplay(NBTTagCompound tag) {
        if (hasImage()) {
            if (imageHash != null) tag.setString(TAG_HASH, imageHash);
            else tag.setInteger(TAG_LINK_ID, linkId);
            tag.setShort(TAG_WIDTH, (short) imageWidth);
            tag.setShort(TAG_HEIGHT, (short) imageHeight);
            tag.setShort(TAG_FRAMES, (short) imageFrames);
            EditPermission.writeUuid(tag, TAG_ADDED_BY_MOST, TAG_ADDED_BY_LEAST, addedBy);
        }
        settings.write(tag);
    }

    @Override
    protected void readDisplay(NBTTagCompound tag) {
        final UUID readUploader = EditPermission.readUuid(tag, TAG_ADDED_BY_MOST, TAG_ADDED_BY_LEAST);
        final int width = tag.getShort(TAG_WIDTH), height = tag.getShort(TAG_HEIGHT);
        final boolean valid = tag.hasKey(TAG_LINK_ID)
            ? setLink(tag.getInteger(TAG_LINK_ID), width, height, readUploader)
            : setImage(tag.getString(TAG_HASH), width, height, tag.getShort(TAG_FRAMES), readUploader);
        if (!valid) clearImage();
        final ImageSettings read = new ImageSettings();
        read.read(tag);
        applySettings(read);
    }

    @Override
    @SideOnly(Side.CLIENT)
    protected AxisAlignedBB computeRenderBounds(ImageSettings current) {
        return PanelGeometry.renderBounds(this, current, facing, BOUNDS_MARGIN);
    }

    public static class ImageSettings extends ScreenPlacement implements SettingsCopy<ImageSettings> {

        public static final int FIT_CONTAIN = 0, FIT_COVER = 1, FIT_STRETCH = 2;
        public static final int MAX_PIXELATE = 1024;

        public int fit = FIT_CONTAIN;
        public boolean sharpPixels;
        // Longest side each viewer shrinks a linked image to; 0 keeps it as it comes.
        public int pixelateSide;

        public ImageSettings() {
            backgroundOpacity = 0;
        }

        @Override
        public ImageSettings copy() {
            final ImageSettings copy = new ImageSettings();
            copy.copyScreen(this);
            copy.fit = fit;
            copy.sharpPixels = sharpPixels;
            copy.pixelateSide = pixelateSide;
            return copy;
        }

        @Override
        public void clamp() {
            clampScreen(ImageDisplayConfig.LIMITS);
            fit = MathHelper.clamp_int(fit, FIT_CONTAIN, FIT_STRETCH);
            pixelateSide = MathHelper.clamp_int(pixelateSide, 0, MAX_PIXELATE);
        }

        public boolean sameAs(ImageSettings other) {
            return sameScreen(other) && fit == other.fit
                && sharpPixels == other.sharpPixels
                && pixelateSide == other.pixelateSide;
        }

        public void write(ByteBuf buf) {
            writeScreen(buf);
            buf.writeByte(fit);
            buf.writeBoolean(sharpPixels);
            buf.writeShort(pixelateSide);
        }

        public static ImageSettings read(ByteBuf buf) {
            final ImageSettings settings = new ImageSettings();
            settings.readScreen(buf);
            settings.fit = buf.readByte();
            settings.sharpPixels = buf.readBoolean();
            settings.pixelateSide = buf.readUnsignedShort();
            return settings;
        }

        @Override
        public void write(NBTTagCompound tag) {
            writeScreen(tag);
            tag.setByte(TAG_FIT, (byte) fit);
            tag.setBoolean(TAG_SHARP_PIXELS, sharpPixels);
            tag.setShort(TAG_PIXELATE_SIDE, (short) pixelateSide);
        }

        @Override
        public void read(NBTTagCompound tag) {
            readScreen(tag);
            fit = tag.getByte(TAG_FIT);
            sharpPixels = tag.getBoolean(TAG_SHARP_PIXELS);
            pixelateSide = tag.getShort(TAG_PIXELATE_SIDE);
        }
    }
}
