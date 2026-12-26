package com.powertoolclassic.client.itemdisplay;

import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.tileentity.TileEntity;

import com.powertoolclassic.client.compat.ClientMods;
import com.powertoolclassic.client.panel.DisplayBeam;
import com.powertoolclassic.itemdisplay.TileItemDisplay;

public class ItemDisplayRenderer extends TileEntitySpecialRenderer {

    @Override
    public void renderTileEntityAt(TileEntity tile, double x, double y, double z, float partialTicks) {
        if (!(tile instanceof TileItemDisplay display) || ClientMods.isShadowPass()) return;
        if (DisplayBeam.isBeamPass()) DisplayBeam.NARROW.draw(display, x, y, z);
        else ItemDisplayPanels.render(display, x, y, z, partialTicks);
    }
}
