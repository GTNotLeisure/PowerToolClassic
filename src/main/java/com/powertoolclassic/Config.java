package com.powertoolclassic;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import net.minecraftforge.common.config.ConfigCategory;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.common.config.Property;

import com.powertoolclassic.itemdisplay.ItemDisplays;
import com.powertoolclassic.panel.PanelPlacement;
import com.powertoolclassic.panel.PlacementLimits;
import com.powertoolclassic.panel.ViewDistance;
import com.powertoolclassic.recipe.RecipeDisplays;
import com.powertoolclassic.sign.HoloSigns;
import com.powertoolclassic.status.MachineStatusConfig;

public class Config {

    public static final String LANG_PREFIX = PowerToolClassic.MODID + ".config.";
    public static final List<String> CATEGORIES = Arrays.asList(
        Configuration.CATEGORY_GENERAL,
        HoloSigns.CONFIG_CATEGORY,
        RecipeDisplays.CONFIG_CATEGORY,
        MachineStatusConfig.CONFIG_CATEGORY,
        ItemDisplays.CONFIG_CATEGORY);

    public static final boolean DEFAULT_PLACER_CAN_EDIT = true;
    public static boolean placerCanEdit = DEFAULT_PLACER_CAN_EDIT;
    public static final int DEFAULT_CANVAS_MEMORY_MEGABYTES = 128;
    public static int canvasMemoryMegabytes = DEFAULT_CANVAS_MEMORY_MEGABYTES;
    public static final int DEFAULT_VIEW_DISTANCE = ViewDistance.DEFAULT;
    public static int viewDistance = DEFAULT_VIEW_DISTANCE;
    public static final int DEFAULT_SHARP_DISTANCE = 16;
    public static int sharpDistance = DEFAULT_SHARP_DISTANCE;
    public static Configuration configuration;

    public static final String VIEW_DISTANCE = "viewDistance";
    public static final String OLD_SIGN_CATEGORY = "signs", OLD_PLACEHOLDER_INTERVAL = "placeholderInterval";
    public static final List<String> RETIRED_VIEW_DISTANCE_CATEGORIES = Arrays
        .asList(RecipeDisplays.CONFIG_CATEGORY, MachineStatusConfig.CONFIG_CATEGORY, ItemDisplays.CONFIG_CATEGORY);

    private static final double PANEL_MIN_SCALE = (double) PanelPlacement.MIN_SCALE / PanelPlacement.SCALE_PERCENT;

    private Config() {}

    public static void load(File file) {
        configuration = new Configuration(file);
        migrate(configuration);
        sync(true);
    }

    // 0.1.2 and earlier wrote these names; servers keep their values when they update.
    public static void migrate(Configuration configuration) {
        if (configuration.hasCategory(OLD_SIGN_CATEGORY)) {
            final ConfigCategory old = configuration.getCategory(OLD_SIGN_CATEGORY);
            final ConfigCategory signs = configuration.getCategory(HoloSigns.CONFIG_CATEGORY);
            for (String name : new ArrayList<>(old.keySet())) {
                if (!signs.containsKey(name)) configuration.moveProperty(OLD_SIGN_CATEGORY, name, signs.getName());
            }
            configuration.removeCategory(old);
        }
        if (configuration.hasCategory(HoloSigns.CONFIG_CATEGORY)) {
            final ConfigCategory signs = configuration.getCategory(HoloSigns.CONFIG_CATEGORY);
            final Property interval = signs.remove(OLD_PLACEHOLDER_INTERVAL);
            if (interval != null && !signs.containsKey(HoloSigns.PLACEHOLDER_REFRESH_TICKS)) configuration
                .get(signs.getName(), HoloSigns.PLACEHOLDER_REFRESH_TICKS, HoloSigns.DEFAULT_PLACEHOLDER_REFRESH_TICKS)
                .set(interval.getInt(HoloSigns.DEFAULT_PLACEHOLDER_REFRESH_TICKS));
        }
        for (String name : RETIRED_VIEW_DISTANCE_CATEGORIES) {
            if (configuration.hasCategory(name)) configuration.getCategory(name)
                .remove(VIEW_DISTANCE);
        }
    }

    // A client on another server keeps the placement limits that server sent instead of its own.
    public static void sync(boolean applyPlacementLimits) {
        placerCanEdit = configuration.getBoolean(
            "placerCanEdit",
            Configuration.CATEGORY_GENERAL,
            DEFAULT_PLACER_CAN_EDIT,
            "Whether the player who placed a display can edit it. Operators can always edit.");
        viewDistance = configuration.getInt(
            VIEW_DISTANCE,
            Configuration.CATEGORY_GENERAL,
            DEFAULT_VIEW_DISTANCE,
            ViewDistance.MIN,
            ViewDistance.MAX,
            "How far (in blocks) signs and displays of normal size are drawn. Larger ones are drawn up to twice as far, smaller ones just as far. On the server it also limits how far a player may be from a machine status display to receive its data.");
        sharpDistance = configuration.getInt(
            "sharpDistance",
            Configuration.CATEGORY_GENERAL,
            DEFAULT_SHARP_DISTANCE,
            0,
            64,
            "Client only: display pictures stay fully sharp up to this many blocks away and are smoothed beyond it. Larger values keep text crisp further out but let it flicker more in between. 0 smooths as soon as the picture is shrunk.");
        canvasMemoryMegabytes = configuration.getInt(
            "canvasMemoryMegabytes",
            Configuration.CATEGORY_GENERAL,
            DEFAULT_CANVAS_MEMORY_MEGABYTES,
            16,
            2048,
            "Client only: video memory (in MB) all display pictures may use together. When it runs out, pictures not seen for a while are dropped and drawn again when looked at.");
        CraftingRecipes.loadConfig(configuration);
        HoloSigns.loadConfig(configuration);
        RecipeDisplays.loadConfig(configuration);
        MachineStatusConfig.loadConfig(configuration);
        ItemDisplays.loadConfig(configuration);
        PlacementLimits.SIGN.loadConfig(configuration, HoloSigns.CONFIG_CATEGORY, 0, applyPlacementLimits);
        PlacementLimits.RECIPE_DISPLAY
            .loadConfig(configuration, RecipeDisplays.CONFIG_CATEGORY, PANEL_MIN_SCALE, applyPlacementLimits);
        PlacementLimits.MACHINE_STATUS
            .loadConfig(configuration, MachineStatusConfig.CONFIG_CATEGORY, PANEL_MIN_SCALE, applyPlacementLimits);
        PlacementLimits.ITEM_DISPLAY
            .loadConfig(configuration, ItemDisplays.CONFIG_CATEGORY, PANEL_MIN_SCALE, applyPlacementLimits);
        nameEntries();
        if (configuration.hasChanged()) configuration.save();
    }

    private static void nameEntries() {
        for (String name : CATEGORIES) {
            final ConfigCategory category = configuration.getCategory(name);
            category.setLanguageKey(LANG_PREFIX + name);
            for (Property property : category.values()) {
                property.setLanguageKey(LANG_PREFIX + name + "." + property.getName());
            }
        }
    }
}
