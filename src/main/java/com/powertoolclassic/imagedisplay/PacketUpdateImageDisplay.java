package com.powertoolclassic.imagedisplay;

import net.minecraft.entity.player.EntityPlayerMP;

import com.powertoolclassic.imagedisplay.TileImageDisplay.ImageSettings;
import com.powertoolclassic.network.PacketStrings;
import com.powertoolclassic.network.PowerToolClassicNetwork;
import com.powertoolclassic.panel.DisplayEdits;
import com.powertoolclassic.permission.EditGate;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

public class PacketUpdateImageDisplay implements IMessage {

    public static final int IMAGE_KEEP = 0, IMAGE_CLEAR = 1, IMAGE_SET = 2, IMAGE_LINK = 3;

    public int x, y, z;
    public ImageSettings settings = new ImageSettings(), sentBefore;
    public int imageSource;
    public String hash, url;
    public int width, height;
    public boolean malformed;

    public PacketUpdateImageDisplay() {}

    public PacketUpdateImageDisplay(TileImageDisplay display, ImageSettings settings, ImageSettings sentBefore,
        int imageSource, String hash) {
        x = display.xCoord;
        y = display.yCoord;
        z = display.zCoord;
        this.settings = settings;
        this.sentBefore = sentBefore;
        this.imageSource = imageSource;
        this.hash = hash;
    }

    public static PacketUpdateImageDisplay link(TileImageDisplay display, ImageSettings settings,
        ImageSettings sentBefore, String url, int width, int height) {
        final PacketUpdateImageDisplay message = new PacketUpdateImageDisplay(
            display,
            settings,
            sentBefore,
            IMAGE_LINK,
            null);
        message.url = url;
        message.width = width;
        message.height = height;
        return message;
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(x);
        buf.writeInt(y);
        buf.writeInt(z);
        settings.write(buf);
        buf.writeByte(imageSource);
        if (imageSource == IMAGE_SET) ImageHash.write(buf, hash);
        if (imageSource == IMAGE_LINK) {
            PacketStrings.write(buf, url, ImageLinks.MAX_LENGTH);
            buf.writeShort(width);
            buf.writeShort(height);
        }
        if (sentBefore != null) sentBefore.write(buf);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        x = buf.readInt();
        y = buf.readInt();
        z = buf.readInt();
        settings = ImageSettings.read(buf);
        imageSource = buf.readUnsignedByte();
        if (imageSource > IMAGE_LINK) malformed = true;
        else if (imageSource == IMAGE_SET) {
            hash = ImageHash.read(buf);
            malformed = hash == null;
        } else if (imageSource == IMAGE_LINK) {
            url = PacketStrings.read(buf, ImageLinks.MAX_LENGTH);
            if (url == null || buf.readableBytes() < Short.BYTES * 2) {
                malformed = true;
                return;
            }
            width = buf.readUnsignedShort();
            height = buf.readUnsignedShort();
        }
        if (!malformed && buf.isReadable()) sentBefore = ImageSettings.read(buf);
    }

    private void apply(EntityPlayerMP player) {
        final TileImageDisplay display = DisplayEdits
            .editable(player, x, y, z, TileImageDisplay.class, tile -> tile.owner, imageSource != IMAGE_KEEP);
        if (display == null) return;
        if (imageSource == IMAGE_CLEAR) display.showStored(null, player);
        final boolean newImage = imageSource == IMAGE_SET || imageSource == IMAGE_LINK;
        applySettings(display, newImage, newImage && applyImage(player, display));
        display.changed();
    }

    // How sharp and how small an image is drawn belongs to the image, changed in this editor or not: it comes with a
    // new image, and stays as it is when that one is refused.
    public void applySettings(TileImageDisplay display, boolean newImage, boolean accepted) {
        final ImageSettings before = display.settings;
        display.applyEdit(settings, sentBefore);
        if (!newImage) return;
        final ImageSettings imageLook = accepted ? settings : before;
        final ImageSettings shown = display.settings.copy();
        shown.sharpPixels = imageLook.sharpPixels;
        shown.pixelateSide = imageLook.pixelateSide;
        display.applySettings(shown);
    }

    private boolean applyImage(EntityPlayerMP player, TileImageDisplay display) {
        if (imageSource == IMAGE_LINK) return applyLink(player, display);
        final ImageIndex.Entry entry = ImageStorage.INDEX.get(hash);
        if (ImageStorage.INDEX.bannedPlayers.contains(player.getUniqueID())) {
            EditGate.tell(player, ImageRefusal.BANNED_PLAYER);
        } else if (ImageStorage.INDEX.bannedImages.contains(hash)) {
            EditGate.tell(player, ImageRefusal.BANNED_IMAGE);
        } else if (entry == null) {
            EditGate.tell(player, "powertoolclassic.image_display.not_on_server");
        } else {
            display.showStored(entry, player);
            return true;
        }
        return false;
    }

    private boolean applyLink(EntityPlayerMP player, TileImageDisplay display) {
        final String problem = linkProblem(player);
        if (problem != null) {
            EditGate.tell(player, problem);
            return false;
        }
        final boolean known = ImageStorage.INDEX.findLink(url) != null;
        final ImageRefusal full = known ? null
            : ImageLinks.limitProblem(
                ImageStorage.INDEX,
                player.getUniqueID(),
                ImageDisplayConfig.playerLinkLimit,
                ImageDisplayConfig.serverLinkLimit);
        if (full != null) {
            EditGate.tell(player, full.key, full.args);
            return false;
        }
        final ImageIndex.LinkEntry entry = ImageStorage.INDEX
            .linkFor(url, player.getUniqueID(), System.currentTimeMillis());
        display.showLink(entry, width, height, player);
        if (known) return true;
        ImageStorage.audit(ImageAudit.SET_LINK, player, ImageStorage.linkText(entry.id), display.place());
        // Were the server killed before the next save, the id would go to another address and this display show that.
        ImageStorage.save();
        return true;
    }

    private String linkProblem(EntityPlayerMP player) {
        if (ImageStorage.INDEX.bannedPlayers.contains(player.getUniqueID())) return ImageRefusal.BANNED_PLAYER;
        if (ImageDisplayConfig.MODE_OFF.equals(ImageDisplayConfig.linkMode)) return ImageLinks.KEY + "disabled";
        if (!ImageDisplayConfig.allows(ImageDisplayConfig.linkMode, player)) return ImageLinks.KEY + "operators_only";
        if (!TileImageDisplay.isValidSize(width, height)) return ImageLinks.KEY + "bad";
        final String problem = ImageLinks.problem(url, ImageDisplayConfig.linkAllowedHosts);
        if (problem != null) return problem;
        final ImageIndex.LinkEntry known = ImageStorage.INDEX.findLink(url);
        return known != null && known.banned ? ImageRefusal.BANNED_IMAGE : null;
    }

    public static class Handler implements IMessageHandler<PacketUpdateImageDisplay, IMessage> {

        @Override
        public IMessage onMessage(PacketUpdateImageDisplay message, MessageContext context) {
            if (message.malformed) return null;
            final EntityPlayerMP player = context.getServerHandler().playerEntity;
            PowerToolClassicNetwork.runOnServerThread(() -> message.apply(player));
            return null;
        }
    }
}
