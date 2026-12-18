package com.powertoolclassic.imagedisplay;

import net.minecraft.entity.player.EntityPlayerMP;

import com.powertoolclassic.PowerToolClassic;
import com.powertoolclassic.PtcCommand;
import com.powertoolclassic.network.PowerToolClassicNetwork;
import com.powertoolclassic.panel.PacketOpenEditor;

import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;

public class ImageDisplays {

    public static final int PACKET_UPDATE = 70, PACKET_OFFER = 71, PACKET_CHUNK = 72, PACKET_STATUS = 73,
        PACKET_REQUEST = 74, PACKET_DATA = 75, PACKET_LIMITS = 76, PACKET_LINK_REQUEST = 77, PACKET_LINKS = 78;
    public static final long BYTES_PER_MEGABYTE = 1024 * 1024, BYTES_PER_KILOBYTE = 1024;

    public static BlockImageDisplay block;

    private ImageDisplays() {}

    public static void preInit() {
        block = new BlockImageDisplay();
        PtcCommand.SUBCOMMANDS.put("image", new ImageCommand());
        GameRegistry.registerBlock(block, ItemBlockImageDisplay.class, ImageDisplayConfig.REGISTRY_NAME);
        GameRegistry.registerTileEntity(
            TileImageDisplay.class,
            PowerToolClassic.MODID + ":" + ImageDisplayConfig.REGISTRY_NAME);
        PowerToolClassicNetwork.CHANNEL.registerMessage(
            PacketUpdateImageDisplay.Handler.class,
            PacketUpdateImageDisplay.class,
            PACKET_UPDATE,
            Side.SERVER);
        PowerToolClassicNetwork.CHANNEL
            .registerMessage(PacketImageOffer.Handler.class, PacketImageOffer.class, PACKET_OFFER, Side.SERVER);
        PowerToolClassicNetwork.CHANNEL
            .registerMessage(PacketImageChunk.Handler.class, PacketImageChunk.class, PACKET_CHUNK, Side.SERVER);
        PowerToolClassicNetwork.CHANNEL
            .registerMessage(PacketImageStatus.Handler.class, PacketImageStatus.class, PACKET_STATUS, Side.CLIENT);
        PowerToolClassicNetwork.CHANNEL
            .registerMessage(PacketImageRequest.Handler.class, PacketImageRequest.class, PACKET_REQUEST, Side.SERVER);
        PowerToolClassicNetwork.CHANNEL
            .registerMessage(PacketImageData.Handler.class, PacketImageData.class, PACKET_DATA, Side.CLIENT);
        PowerToolClassicNetwork.CHANNEL
            .registerMessage(ImageLimits.Handler.class, ImageLimits.class, PACKET_LIMITS, Side.CLIENT);
        PowerToolClassicNetwork.CHANNEL.registerMessage(
            PacketImageLinkRequest.Handler.class,
            PacketImageLinkRequest.class,
            PACKET_LINK_REQUEST,
            Side.SERVER);
        PowerToolClassicNetwork.CHANNEL
            .registerMessage(PacketImageLinks.Handler.class, PacketImageLinks.class, PACKET_LINKS, Side.CLIENT);
        ImageTransfers.register();
    }

    public static void openSettings(EntityPlayerMP player, TileImageDisplay display) {
        PacketOpenEditor.send(player, display, 0);
    }
}
