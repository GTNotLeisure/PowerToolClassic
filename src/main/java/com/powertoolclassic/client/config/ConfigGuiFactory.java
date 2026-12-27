package com.powertoolclassic.client.config;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;

import com.gtnewhorizon.gtnhlib.config.SimpleGuiFactory;
import com.powertoolclassic.Config;
import com.powertoolclassic.PowerToolClassic;
import com.powertoolclassic.imagedisplay.ImageLimits;
import com.powertoolclassic.network.PowerToolClassicNetwork;
import com.powertoolclassic.panel.PacketLimits;

import cpw.mods.fml.client.event.ConfigChangedEvent.OnConfigChangedEvent;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;

public class ConfigGuiFactory implements SimpleGuiFactory {

    public static void register() {
        FMLCommonHandler.instance()
            .bus()
            .register(new ConfigGuiFactory());
    }

    @Override
    public Class<? extends GuiScreen> mainConfigGuiClass() {
        return ConfigScreen.class;
    }

    @SubscribeEvent
    public void onConfigChanged(OnConfigChangedEvent event) {
        if (!PowerToolClassic.MODID.equals(event.modID)) return;
        Config.sync();
        if (Minecraft.getMinecraft()
            .isIntegratedServerRunning()) PowerToolClassicNetwork.runOnServerThread(ConfigGuiFactory::sendLimits);
    }

    // Everyone in a world, its host included, goes by the limits its server sent on login.
    private static void sendLimits() {
        PacketLimits.sendToAll();
        ImageLimits.sendToAll();
    }
}
