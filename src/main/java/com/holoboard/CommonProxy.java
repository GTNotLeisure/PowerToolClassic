package com.holoboard;

import com.holoboard.glass.ExamineGlass;
import com.holoboard.network.HoloBoardNetwork;
import com.holoboard.panel.PlacementLimits;
import com.holoboard.permission.EditPermission;
import com.holoboard.recipe.RecipeDisplays;
import com.holoboard.sign.HoloSigns;
import com.holoboard.sign.PacketUpdateSign;
import com.holoboard.status.MachineStatus;

import cpw.mods.fml.common.event.FMLPreInitializationEvent;

public class CommonProxy {

    public void preInit(FMLPreInitializationEvent event) {
        Config.load(event.getSuggestedConfigurationFile());
        HoloBoardNetwork.register();
        RecipeDisplays.preInit();
        EditPermission.preInit();
        HoloSigns.preInit();
        PlacementLimits.preInit();
        MachineStatus.preInit();
        ExamineGlass.preInit();
    }

    public void init() {
        MachineStatus.init();
    }

    public void serverAboutToStart() {
        PlacementLimits.restoreConfigured();
    }

    public void serverStopped() {
        HoloBoardNetwork.onServerStopped();
        EditPermission.onServerStopped();
        PacketUpdateSign.onServerStopped();
        MachineStatus.onServerStopped();
    }
}
