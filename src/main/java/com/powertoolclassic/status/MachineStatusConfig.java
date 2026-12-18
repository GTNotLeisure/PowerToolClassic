package com.powertoolclassic.status;

import net.minecraftforge.common.config.Configuration;

import com.powertoolclassic.panel.PlacementLimits;

public class MachineStatusConfig {

    public static final String REGISTRY_NAME = "machine_status", CONFIG_CATEGORY = REGISTRY_NAME;
    public static final PlacementLimits LIMITS = PlacementLimits
        .register(2, CONFIG_CATEGORY, PlacementLimits.PANEL_MIN_SCALE);
    public static final String COORDINATES_OPS = "ops", COORDINATES_ALL = "all", COORDINATES_OFF = "off";
    public static final int MIN_REFRESH_TICKS = 5;

    public static final int DEFAULT_MAX_LINK_DISTANCE = 32;
    public static int maxLinkDistance = DEFAULT_MAX_LINK_DISTANCE;
    public static final int DEFAULT_REFRESH_TICKS = 20;
    public static int refreshTicks = DEFAULT_REFRESH_TICKS;
    public static final int DEFAULT_MAX_COLLECTS_PER_TICK = 20;
    public static int maxCollectsPerTick = DEFAULT_MAX_COLLECTS_PER_TICK;
    public static final String DEFAULT_COORDINATE_INPUT = COORDINATES_OPS;
    public static String coordinateInput = DEFAULT_COORDINATE_INPUT;
    public static final boolean DEFAULT_GT_OWNER_ONLY = false;
    public static boolean gtOwnerOnly = DEFAULT_GT_OWNER_ONLY;
    public static final String[] DEFAULT_PROVIDER_BLACKLIST = { "squeek.wailaharvestability." };
    public static String[] providerBlacklist = DEFAULT_PROVIDER_BLACKLIST;

    private MachineStatusConfig() {}

    public static void loadConfig(Configuration configuration) {
        LIMITS.loadConfig(configuration);
        configuration.setCategoryComment(CONFIG_CATEGORY, "Machine status display");
        maxLinkDistance = configuration.getInt(
            "maxLinkDistance",
            CONFIG_CATEGORY,
            DEFAULT_MAX_LINK_DISTANCE,
            1,
            256,
            "How far (in blocks) a status display may be from the machine it shows. Same dimension only.");
        refreshTicks = configuration.getInt(
            "refreshTicks",
            CONFIG_CATEGORY,
            DEFAULT_REFRESH_TICKS,
            MIN_REFRESH_TICKS,
            200,
            "How often (in ticks) a watched status display refreshes its data.");
        maxCollectsPerTick = configuration.getInt(
            "maxCollectsPerTick",
            CONFIG_CATEGORY,
            DEFAULT_MAX_COLLECTS_PER_TICK,
            1,
            1000,
            "Server budget: at most this many machines are read per tick, the rest wait for the next tick.");
        coordinateInput = configuration.getString(
            "coordinateInput",
            CONFIG_CATEGORY,
            DEFAULT_COORDINATE_INPUT,
            "Who may bind a display by typing coordinates. Typing skips claim protection. ops, all or off.",
            new String[] { COORDINATES_OPS, COORDINATES_ALL, COORDINATES_OFF });
        gtOwnerOnly = configuration.getBoolean(
            "gtOwnerOnly",
            CONFIG_CATEGORY,
            DEFAULT_GT_OWNER_ONLY,
            "Only the owner of a GregTech machine (and operators) may bind a display to it.");
        providerBlacklist = configuration.getStringList(
            "providerBlacklist",
            CONFIG_CATEGORY,
            DEFAULT_PROVIDER_BLACKLIST,
            "Waila providers whose class name starts with one of these are skipped on status panels.");
    }
}
