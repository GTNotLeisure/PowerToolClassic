package com.powertoolclassic.client.itemdisplay;

import com.powertoolclassic.client.compat.ClientMods;
import com.powertoolclassic.client.panel.PanelEditor;
import com.powertoolclassic.itemdisplay.TileItemDisplay;

import cpw.mods.fml.client.registry.ClientRegistry;

public class ItemDisplaysClient {

    private ItemDisplaysClient() {}

    public static void init() {
        ClientMods.registerChangingBounds(TileItemDisplay.class);
        ClientRegistry.bindTileEntitySpecialRenderer(TileItemDisplay.class, new ItemDisplayRenderer());
        PanelEditor.register(TileItemDisplay.class, ItemDisplayGui::open);
        ItemDisplayPanels.register();
    }
}
