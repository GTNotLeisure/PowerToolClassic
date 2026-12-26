package com.powertoolclassic;

import com.powertoolclassic.client.compat.ClientMods;
import com.powertoolclassic.client.config.ConfigGuiFactory;
import com.powertoolclassic.client.config.ServerOptions;
import com.powertoolclassic.client.glass.ExamineGlassClient;
import com.powertoolclassic.client.imagedisplay.ImageDisplaysClient;
import com.powertoolclassic.client.itemdisplay.ItemDisplaysClient;
import com.powertoolclassic.client.panel.DisplayModels;
import com.powertoolclassic.client.permission.ClientEditPermission;
import com.powertoolclassic.client.recipe.RecipeDisplaysClient;
import com.powertoolclassic.client.sign.HoloSignsClient;
import com.powertoolclassic.client.status.MachineStatusClient;

import cpw.mods.fml.common.event.FMLPreInitializationEvent;

public class ClientProxy extends CommonProxy {

    @Override
    public void preInit(FMLPreInitializationEvent event) {
        super.preInit(event);
        DisplayModels.register();
    }

    @Override
    public void init() {
        super.init();
        ClientMods.init();
        ConfigGuiFactory.register();
        ServerOptions.init();
        RecipeDisplaysClient.init();
        HoloSignsClient.init();
        MachineStatusClient.init();
        ExamineGlassClient.init();
        ItemDisplaysClient.init();
        ImageDisplaysClient.init();
        ClientEditPermission.init();
    }
}
