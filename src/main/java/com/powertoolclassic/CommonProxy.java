package com.powertoolclassic;

import com.powertoolclassic.glass.ExamineGlass;
import com.powertoolclassic.itemdisplay.ItemDisplays;
import com.powertoolclassic.panel.PacketOpenEditor;
import com.powertoolclassic.panel.PlacementLimits;
import com.powertoolclassic.permission.EditGate;
import com.powertoolclassic.permission.EditPermission;
import com.powertoolclassic.recipe.RecipeDisplays;
import com.powertoolclassic.sign.HoloSigns;
import com.powertoolclassic.status.MachineStatus;

import cpw.mods.fml.common.event.FMLPreInitializationEvent;

public class CommonProxy {

    public void preInit(FMLPreInitializationEvent event) {
        Config.load(event.getSuggestedConfigurationFile());
        RecipeDisplays.preInit();
        EditPermission.preInit();
        HoloSigns.preInit();
        PlacementLimits.preInit();
        PacketOpenEditor.register();
        MachineStatus.preInit();
        ExamineGlass.preInit();
        ItemDisplays.preInit();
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
        EditGate.onServerStopped();
        MachineStatus.onServerStopped();
    }
}
