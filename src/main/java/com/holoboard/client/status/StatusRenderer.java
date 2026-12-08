package com.holoboard.client.status;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.StatCollector;

import com.holoboard.client.panel.OffscreenCanvas;
import com.holoboard.client.panel.WorldPanel;
import com.holoboard.status.TileMachineStatus;

public class StatusRenderer extends TileEntitySpecialRenderer {

    private static final float LABEL_SCALE = 0.02F;
    private static final double LABEL_HEIGHT = 0.75;

    @Override
    public void renderTileEntityAt(TileEntity tile, double x, double y, double z, float partialTicks) {
        if (!(tile instanceof TileMachineStatus display)) return;
        if (OffscreenCanvas.isAvailable()) {
            StatusPanels.render(display, x, y, z);
            return;
        }
        final double relX = x + 0.5, relZ = z + 0.5;
        WorldPanel.drawLabel(
            StatCollector.translateToLocal("holoboard.machine_status.no_framebuffer"),
            relX,
            y + LABEL_HEIGHT,
            relZ,
            WorldPanel.yawToViewer(relX, relZ),
            LABEL_SCALE,
            -Minecraft.getMinecraft().fontRenderer.FONT_HEIGHT);
    }
}
