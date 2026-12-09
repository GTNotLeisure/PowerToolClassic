package com.powertoolclassic;

import java.io.File;

import net.minecraftforge.common.config.Configuration;

import com.powertoolclassic.panel.PanelPlacement;
import com.powertoolclassic.panel.PlacementLimits;
import com.powertoolclassic.recipe.RecipeDisplays;
import com.powertoolclassic.sign.HoloSigns;
import com.powertoolclassic.status.MachineStatusConfig;

public class Config {

    public static boolean placerCanEdit = true;

    private static final double PANEL_MIN_SCALE = (double) PanelPlacement.MIN_SCALE / PanelPlacement.SCALE_PERCENT;

    private Config() {}

    public static void load(File file) {
        final Configuration configuration = new Configuration(file);
        placerCanEdit = configuration.getBoolean(
            "placerCanEdit",
            Configuration.CATEGORY_GENERAL,
            placerCanEdit,
            "Whether the player who placed a display can edit it. Operators can always edit.");
        CraftingRecipes.loadConfig(configuration);
        HoloSigns.loadConfig(configuration);
        RecipeDisplays.loadConfig(configuration);
        MachineStatusConfig.load(configuration);
        PlacementLimits.SIGN.load(configuration, HoloSigns.CONFIG_CATEGORY, 0);
        PlacementLimits.RECIPE_DISPLAY.load(configuration, RecipeDisplays.CONFIG_CATEGORY, PANEL_MIN_SCALE);
        PlacementLimits.MACHINE_STATUS.load(configuration, MachineStatusConfig.CATEGORY, PANEL_MIN_SCALE);
        if (configuration.hasChanged()) configuration.save();
    }
}
