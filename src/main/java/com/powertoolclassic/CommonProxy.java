package com.powertoolclassic;

import com.powertoolclassic.glass.ExamineGlass;
import com.powertoolclassic.panel.PlacementLimits;
import com.powertoolclassic.permission.EditPermission;
import com.powertoolclassic.recipe.RecipeDisplays;
import com.powertoolclassic.sign.HoloSigns;
import com.powertoolclassic.sign.PacketUpdateSign;
import com.powertoolclassic.status.MachineStatus;

import cpw.mods.fml.common.event.FMLPreInitializationEvent;

public class CommonProxy {

    public void preInit(FMLPreInitializationEvent event) {
        Config.load(event.getSuggestedConfigurationFile());
        RecipeDisplays.preInit();
        EditPermission.preInit();
        HoloSigns.preInit();
        PlacementLimits.preInit();
        MachineStatus.preInit();
        ExamineGlass.preInit();
    }

    public void init() {
        MachineStatus.init();
        CraftingRecipes.register();
    }

    public void serverAboutToStart() {
        PlacementLimits.restoreConfigured();
    }

    public void serverStopped() {
        EditPermission.onServerStopped();
        PacketUpdateSign.onServerStopped();
        MachineStatus.onServerStopped();
    }
}
