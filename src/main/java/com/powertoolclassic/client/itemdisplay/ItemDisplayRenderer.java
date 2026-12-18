package com.powertoolclassic.client.itemdisplay;

import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.tileentity.TileEntity;

import com.powertoolclassic.client.compat.ClientMods;
import com.powertoolclassic.itemdisplay.TileItemDisplay;

public class ItemDisplayRenderer extends TileEntitySpecialRenderer {

    @Override
    public void renderTileEntityAt(TileEntity tile, double x, double y, double z, float partialTicks) {
        if (tile instanceof TileItemDisplay display && !ClientMods.isShadowPass())
            ItemDisplayPanels.render(display, x, y, z, partialTicks);
    }
}
