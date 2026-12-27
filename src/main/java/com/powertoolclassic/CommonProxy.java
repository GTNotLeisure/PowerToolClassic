package com.powertoolclassic;

import com.powertoolclassic.glass.ExamineGlass;
import com.powertoolclassic.imagedisplay.ImageDisplays;
import com.powertoolclassic.imagedisplay.ImageStorage;
import com.powertoolclassic.imagedisplay.ImageTransfers;
import com.powertoolclassic.itemdisplay.ItemDisplays;
import com.powertoolclassic.panel.PacketLimits;
import com.powertoolclassic.panel.PacketOpenEditor;
import com.powertoolclassic.panel.PlacementLimits;
import com.powertoolclassic.permission.EditGate;
import com.powertoolclassic.permission.EditPermission;
import com.powertoolclassic.recipe.RecipeDisplays;
import com.powertoolclassic.sign.HoloSigns;
import com.powertoolclassic.sign.SignScores;
import com.powertoolclassic.sign.SignValues;
import com.powertoolclassic.status.MachineStatus;

import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.event.FMLServerStartingEvent;

public class CommonProxy {

    public void preInit(FMLPreInitializationEvent event) {
        Config.load(event.getSuggestedConfigurationFile());
        RecipeDisplays.preInit();
        EditPermission.preInit();
        HoloSigns.preInit();
        PacketLimits.register();
        PacketOpenEditor.register();
        MachineStatus.preInit();
        ExamineGlass.preInit();
        ItemDisplays.preInit();
        ImageDisplays.preInit();
    }

    public void init() {
        MachineStatus.init();
        CraftingRecipes.register();
    }

    public void serverAboutToStart() {
        PlacementLimits.forgetServer();
        HoloSigns.forgetServer();
    }

    public void serverStarting(FMLServerStartingEvent event) {
        event.registerServerCommand(new PtcCommand());
        ImageStorage.start(event.getServer());
        SignValues.onServerStarting();
    }

    public void serverStopped() {
        ImageStorage.stop();
        ImageTransfers.clear();
        EditPermission.onServerStopped();
        EditGate.onServerStopped();
        MachineStatus.onServerStopped();
        SignValues.onServerStopped();
        SignScores.onServerStopped();
    }
}
