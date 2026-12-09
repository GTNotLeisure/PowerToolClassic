package com.powertoolclassic.client.status;

import net.minecraft.client.Minecraft;

import com.powertoolclassic.status.MachineStatus;
import com.powertoolclassic.status.TileMachineStatus;

import cpw.mods.fml.client.registry.ClientRegistry;

public class MachineStatusClient {

    private MachineStatusClient() {}

    public static void init() {
        ClientRegistry.bindTileEntitySpecialRenderer(TileMachineStatus.class, new StatusRenderer());
        MachineStatus.statusDataHandler = message -> Minecraft.getMinecraft()
            .func_152344_a(() -> StatusPanels.onStatusData(message));
        MachineStatus.openGuiHandler = message -> Minecraft.getMinecraft()
            .func_152344_a(() -> MachineStatusGui.open(message));
        StatusPanels.register();
    }
}
