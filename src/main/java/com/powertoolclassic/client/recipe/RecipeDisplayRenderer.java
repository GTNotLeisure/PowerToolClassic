package com.powertoolclassic.client.recipe;

import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.StatCollector;

import com.powertoolclassic.client.compat.ClientMods;
import com.powertoolclassic.client.panel.PanelDraw;
import com.powertoolclassic.client.recipe.nei.RecipePanels;
import com.powertoolclassic.panel.PanelGeometry;
import com.powertoolclassic.panel.PanelGeometry.Pose;
import com.powertoolclassic.recipe.TileRecipeDisplay;
import com.powertoolclassic.recipe.TileRecipeDisplay.RecipeSettings;

public class RecipeDisplayRenderer extends TileEntitySpecialRenderer {

    private static final float LABEL_SCALE = 0.025F, MOUNTED_LABEL_MAX_WIDTH = 0.9F;
    private static final Map<TileRecipeDisplay, FixedPose> FIXED_POSES = new WeakHashMap<>();

    private static class FixedPose {

        private RecipeSettings settings;
        private int facing;
        private Pose pose;
    }

    private static Pose fixedPose(TileRecipeDisplay display) {
        final FixedPose fixed = FIXED_POSES.computeIfAbsent(display, key -> new FixedPose());
        if (fixed.settings != display.settings || fixed.facing != display.facing || fixed.pose == null) {
            fixed.settings = display.settings;
            fixed.facing = display.facing;
            fixed.pose = PanelGeometry.pose(display.settings, display.facing, 0, 0);
        }
        return fixed.pose;
    }

    @Override
    public void renderTileEntityAt(TileEntity tile, double x, double y, double z, float partialTicks) {
        if (!(tile instanceof TileRecipeDisplay display) || ClientMods.isShadowPass()) return;
        final RecipeSettings settings = display.settings;
        final boolean mounted = settings.isMounted();
        final double relX = x + settings.centerX(), relY = y + settings.centerY(), relZ = z + settings.centerZ();
        final Pose pose = mounted || settings.lockDirection ? fixedPose(display)
            : PanelGeometry.pose(settings, display.facing, relX, relZ);
        final String problemKey;
        if (!ClientMods.neiLoaded) {
            problemKey = "powertoolclassic.recipe_display.need_nei";
        } else if (display.recipe == null) {
            problemKey = "powertoolclassic.recipe_display.unset";
        } else {
            problemKey = RecipePanels.renderOrGetProblemKey(display, relX, relY, relZ, pose);
        }
        if (problemKey == null) return;
        final boolean viewedFromBack = PanelGeometry.isViewedFromBack(pose, relX, relY, relZ);
        if (mounted && viewedFromBack) return;
        final FontRenderer font = Minecraft.getMinecraft().fontRenderer;
        final String text = StatCollector.translateToLocal(problemKey);
        final float scale = mounted
            ? Math.min(LABEL_SCALE, MOUNTED_LABEL_MAX_WIDTH / Math.max(1, font.getStringWidth(text)))
            : LABEL_SCALE;
        final Pose labelPose = viewedFromBack ? Pose.ofYaw(pose.yaw + 180) : pose;
        PanelDraw.drawLabel(text, relX, relY, relZ, labelPose, scale, -font.FONT_HEIGHT / 2);
    }
}
