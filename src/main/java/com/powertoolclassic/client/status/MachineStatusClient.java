package com.powertoolclassic.client.status;

import net.minecraft.client.Minecraft;

import com.powertoolclassic.client.compat.ClientMods;
import com.powertoolclassic.client.panel.PanelEditor;
import com.powertoolclassic.status.MachineStatus;
import com.powertoolclassic.status.TileMachineStatus;

import cpw.mods.fml.client.registry.ClientRegistry;

public class MachineStatusClient {

    private MachineStatusClient() {}

    public static void init() {
        ClientMods.registerChangingBounds(TileMachineStatus.class);
        ClientRegistry.bindTileEntitySpecialRenderer(TileMachineStatus.class, new StatusRenderer());
        MachineStatus.statusDataHandler = message -> Minecraft.getMinecraft()
            .func_152344_a(() -> StatusPanels.onStatusData(message));
        PanelEditor.register(TileMachineStatus.class, MachineStatusGui::open);
        StatusPanels.register();
    }
}
