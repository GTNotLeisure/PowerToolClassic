package com.holoboard.client.recipe;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.StatCollector;

import com.holoboard.client.panel.WorldPanel;
import com.holoboard.client.recipe.nei.RecipePanels;
import com.holoboard.recipe.TileRecipeDisplay;
import com.holoboard.recipe.TileRecipeDisplay.DisplaySettings;

public class RecipeDisplayRenderer extends TileEntitySpecialRenderer {

    private static final float LABEL_SCALE = 0.025F;

    @Override
    public void renderTileEntityAt(TileEntity tile, double x, double y, double z, float partialTicks) {
        if (!(tile instanceof TileRecipeDisplay display)) return;
        final DisplaySettings settings = display.settings;
        final double relX = x + 0.5 + settings.offsetXBlocks();
        final double relY = y + 0.5 + settings.offsetYBlocks();
        final double relZ = z + 0.5 + settings.offsetZBlocks();
        final float yaw = WorldPanel.yaw(settings, display.facing, relX, relZ);
        final String problemKey;
        if (!RecipeDisplaysClient.neiLoaded) {
            problemKey = "holoboard.recipe_display.need_nei";
        } else if (display.recipe == null) {
            problemKey = "holoboard.recipe_display.unset";
        } else {
            problemKey = RecipePanels.renderOrGetProblemKey(display, relX, relY, relZ, yaw);
        }
        if (problemKey == null) return;
        final float labelYaw = WorldPanel.isViewedFromBack(yaw, relX, relZ) ? yaw + 180 : yaw;
        WorldPanel.drawLabel(
            StatCollector.translateToLocal(problemKey),
            relX,
            relY,
            relZ,
            labelYaw,
            LABEL_SCALE,
            -Minecraft.getMinecraft().fontRenderer.FONT_HEIGHT / 2);
    }
}
