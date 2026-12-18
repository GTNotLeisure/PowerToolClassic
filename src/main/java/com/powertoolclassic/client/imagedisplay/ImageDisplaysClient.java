package com.powertoolclassic.client.imagedisplay;

import net.minecraft.client.Minecraft;

import com.powertoolclassic.client.compat.ClientMods;
import com.powertoolclassic.client.panel.PanelEditor;
import com.powertoolclassic.imagedisplay.PacketImageData;
import com.powertoolclassic.imagedisplay.PacketImageLinks;
import com.powertoolclassic.imagedisplay.PacketImageStatus;
import com.powertoolclassic.imagedisplay.TileImageDisplay;

import cpw.mods.fml.client.registry.ClientRegistry;

public class ImageDisplaysClient {

    private ImageDisplaysClient() {}

    public static void init() {
        ClientMods.registerChangingBounds(TileImageDisplay.class);
        ClientRegistry.bindTileEntitySpecialRenderer(TileImageDisplay.class, new ImageDisplayRenderer());
        PanelEditor.register(TileImageDisplay.class, ImageDisplayGui::open);
        ImageStore.register();
        ImageUploads.register();
        ImageLinkTable.register();
        // Packets arrive on the network thread; every hook moves the work to the client thread.
        PacketImageStatus.handler = message -> Minecraft.getMinecraft()
            .func_152344_a(() -> onStatus(message));
        PacketImageData.handler = message -> Minecraft.getMinecraft()
            .func_152344_a(() -> ImageStore.receive(message));
        PacketImageLinks.handler = message -> Minecraft.getMinecraft()
            .func_152344_a(() -> ImageLinkTable.receive(message));
    }

    private static void onStatus(PacketImageStatus message) {
        switch (message.status) {
            case PacketImageStatus.REMOVED -> ImageStore.removed(message.hash);
            case PacketImageStatus.EXISTS -> ImageStore.confirmed(message.hash);
            default -> ImageUploads.onStatus(message);
        }
    }
}
