package com.powertoolclassic.client.status;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.StatCollector;

import com.powertoolclassic.client.panel.ClientMods;
import com.powertoolclassic.client.panel.OffscreenCanvas;
import com.powertoolclassic.client.panel.WorldPanel;
import com.powertoolclassic.panel.PanelGeometry;
import com.powertoolclassic.panel.PanelGeometry.Pose;
import com.powertoolclassic.status.TileMachineStatus;

public class StatusRenderer extends TileEntitySpecialRenderer {

    private static final float LABEL_SCALE = 0.02F;
    private static final double LABEL_HEIGHT = 0.75;

    @Override
    public void renderTileEntityAt(TileEntity tile, double x, double y, double z, float partialTicks) {
        if (!(tile instanceof TileMachineStatus display) || ClientMods.isShadowPass()) return;
        if (OffscreenCanvas.isAvailable()) {
            StatusPanels.render(display, x, y, z);
            return;
        }
        final double relX = x + 0.5, relZ = z + 0.5;
        WorldPanel.drawLabel(
            StatCollector.translateToLocal("powertoolclassic.machine_status.no_framebuffer"),
            relX,
            y + LABEL_HEIGHT,
            relZ,
            Pose.ofYaw(PanelGeometry.yawToViewer(relX, relZ)),
            LABEL_SCALE,
            -Minecraft.getMinecraft().fontRenderer.FONT_HEIGHT);
    }
}
