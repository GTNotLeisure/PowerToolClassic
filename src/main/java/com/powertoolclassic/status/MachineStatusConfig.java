package com.powertoolclassic.status;

import net.minecraftforge.common.config.Configuration;

public class MachineStatusConfig {

    public static final String CATEGORY = "machine_status";
    public static final String COORDINATES_OPS = "ops", COORDINATES_ALL = "all", COORDINATES_OFF = "off";
    public static final int MIN_REFRESH_TICKS = 5;

    public static int maxLinkDistance = 32;
    public static int refreshTicks = 20;
    public static int maxCollectsPerTick = 20;
    public static int viewDistance = 64;
    public static String coordinateInput = COORDINATES_OPS;
    public static boolean gtOwnerOnly = false;
    public static String[] providerBlacklist = { "squeek.wailaharvestability." };

    private MachineStatusConfig() {}

    public static void load(Configuration configuration) {
        configuration.setCategoryComment(CATEGORY, "Machine status display");
        maxLinkDistance = configuration.getInt(
            "maxLinkDistance",
            CATEGORY,
            maxLinkDistance,
            1,
            256,
            "How far (in blocks) a status display may be from the machine it shows. Same dimension only.");
        refreshTicks = configuration.getInt(
            "refreshTicks",
            CATEGORY,
            refreshTicks,
            MIN_REFRESH_TICKS,
            200,
            "How often (in ticks) a watched status display refreshes its data.");
        maxCollectsPerTick = configuration.getInt(
            "maxCollectsPerTick",
            CATEGORY,
            maxCollectsPerTick,
            1,
            1000,
            "Server budget: at most this many machines are read per tick, the rest wait for the next tick.");
        viewDistance = configuration.getInt(
            "viewDistance",
            CATEGORY,
            viewDistance,
            16,
            256,
            "How far (in blocks) status panels are drawn and how far a player may be from a display to receive data.");
        coordinateInput = configuration.getString(
            "coordinateInput",
            CATEGORY,
            coordinateInput,
            "Who may bind a display by typing coordinates. Typing skips claim protection. ops, all or off.",
            new String[] { COORDINATES_OPS, COORDINATES_ALL, COORDINATES_OFF });
        gtOwnerOnly = configuration.getBoolean(
            "gtOwnerOnly",
            CATEGORY,
            gtOwnerOnly,
            "Only the owner of a GregTech machine (and operators) may bind a display to it.");
        providerBlacklist = configuration.getStringList(
            "providerBlacklist",
            CATEGORY,
            providerBlacklist,
            "Waila providers whose class name starts with one of these are skipped on status panels.");
    }
}
