package com.powertoolclassic.client.config;

import net.minecraft.client.Minecraft;

import com.powertoolclassic.imagedisplay.ImageLimits;
import com.powertoolclassic.panel.PacketLimits;
import com.powertoolclassic.panel.PlacementLimits;
import com.powertoolclassic.sign.HoloSigns;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.network.FMLNetworkEvent;

// The server's copies of its options live until disconnect, so the next server never inherits them.
public class ServerOptions {

    public static void init() {
        PacketLimits.handler = message -> Minecraft.getMinecraft()
            .func_152344_a(message::apply);
        FMLCommonHandler.instance()
            .bus()
            .register(new ServerOptions());
    }

    @SubscribeEvent
    public void onDisconnect(FMLNetworkEvent.ClientDisconnectionFromServerEvent event) {
        Minecraft.getMinecraft()
            .func_152344_a(() -> {
                PlacementLimits.forgetServer();
                HoloSigns.forgetServer();
                ImageLimits.forgetServer();
            });
    }
}
