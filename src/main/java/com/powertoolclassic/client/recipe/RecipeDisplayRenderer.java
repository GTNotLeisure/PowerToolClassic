package com.powertoolclassic.client.recipe;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.StatCollector;

import com.powertoolclassic.client.panel.WorldPanel;
import com.powertoolclassic.client.panel.WorldPanel.Pose;
import com.powertoolclassic.client.recipe.nei.RecipePanels;
import com.powertoolclassic.recipe.TileRecipeDisplay;
import com.powertoolclassic.recipe.TileRecipeDisplay.DisplaySettings;

public class RecipeDisplayRenderer extends TileEntitySpecialRenderer {

    private static final float LABEL_SCALE = 0.025F, MOUNTED_LABEL_MAX_WIDTH = 0.9F;

    @Override
    public void renderTileEntityAt(TileEntity tile, double x, double y, double z, float partialTicks) {
        if (!(tile instanceof TileRecipeDisplay display)) return;
        final DisplaySettings settings = display.settings;
        final boolean mounted = settings.isMounted();
        final double relX = x + settings.centerX(), relY = y + settings.centerY(), relZ = z + settings.centerZ();
        final Pose pose = WorldPanel.pose(settings, display.facing, relX, relZ);
        final String problemKey;
        if (!RecipeDisplaysClient.neiLoaded) {
            problemKey = "powertoolclassic.recipe_display.need_nei";
        } else if (display.recipe == null) {
            problemKey = "powertoolclassic.recipe_display.unset";
        } else {
            problemKey = RecipePanels.renderOrGetProblemKey(display, relX, relY, relZ, pose);
        }
        if (problemKey == null) return;
        final boolean viewedFromBack = WorldPanel.isViewedFromBack(pose, relX, relY, relZ);
        if (mounted && viewedFromBack) return;
        final FontRenderer font = Minecraft.getMinecraft().fontRenderer;
        final String text = StatCollector.translateToLocal(problemKey);
        final float scale = mounted
            ? Math.min(LABEL_SCALE, MOUNTED_LABEL_MAX_WIDTH / Math.max(1, font.getStringWidth(text)))
            : LABEL_SCALE;
        final Pose labelPose = viewedFromBack ? Pose.ofYaw(pose.yaw() + 180) : pose;
        WorldPanel.drawLabel(text, relX, relY, relZ, labelPose, scale, -font.FONT_HEIGHT / 2);
    }
}
