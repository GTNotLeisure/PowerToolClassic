package com.powertoolclassic.panel;

import net.minecraftforge.common.config.Configuration;

// Each display kind registers its own limits. The limits packet lists them by slot, so the slots are part of the
// network format: sign 0, recipe 1, status 2, item 3, image 4.
public class PlacementLimits {

    public static final double DEFAULT_MAX_SCALE = 4, DEFAULT_MAX_OFFSET = 4;
    // Placements travel as shorts in hundredths.
    public static final double MAX_CONFIG_SCALE = 300, MAX_CONFIG_OFFSET = 300;
    public static final double PANEL_MIN_SCALE = (double) PanelPlacement.MIN_SCALE / PanelPlacement.SCALE_PERCENT;
    public static final int SLOTS = 5;
    public static final String SCALE_LABEL = "powertoolclassic.config.placement.maxScale",
        OFFSET_LABEL = "powertoolclassic.config.placement.maxOffset";
    public static final PlacementLimits[] ALL = new PlacementLimits[SLOTS];

    public final String category;
    public final double minScale;
    public double maxScale = DEFAULT_MAX_SCALE, maxOffset = DEFAULT_MAX_OFFSET;
    public double ownScale = DEFAULT_MAX_SCALE, ownOffset = DEFAULT_MAX_OFFSET;
    public double serverScale = Double.NaN, serverOffset = Double.NaN;

    public PlacementLimits(String category, double minScale) {
        this.category = category;
        this.minScale = minScale;
    }

    public static PlacementLimits register(int slot, String category, double minScale) {
        final PlacementLimits limits = new PlacementLimits(category, minScale);
        ALL[slot] = limits;
        return limits;
    }

    public void loadConfig(Configuration configuration) {
        ownScale = clamp(
            configuration
                .get(
                    category,
                    "maxScale",
                    DEFAULT_MAX_SCALE,
                    "Largest scale a player may set (1 = normal size).",
                    minScale,
                    MAX_CONFIG_SCALE)
                .setLanguageKey(SCALE_LABEL)
                .getDouble(),
            minScale,
            MAX_CONFIG_SCALE);
        ownOffset = clamp(
            configuration
                .get(
                    category,
                    "maxOffset",
                    DEFAULT_MAX_OFFSET,
                    "Largest offset (in blocks) a player may set on each axis.",
                    0,
                    MAX_CONFIG_OFFSET)
                .setLanguageKey(OFFSET_LABEL)
                .getDouble(),
            0,
            MAX_CONFIG_OFFSET);
        apply();
    }

    public void takeServer(double scale, double offset) {
        serverScale = clamp(scale, 0, MAX_CONFIG_SCALE);
        serverOffset = clamp(offset, 0, MAX_CONFIG_OFFSET);
        apply();
    }

    // A server that does not send a kind leaves this side's own config in charge of it.
    public void apply() {
        maxScale = Double.isNaN(serverScale) ? ownScale : serverScale;
        maxOffset = Double.isNaN(serverOffset) ? ownOffset : serverOffset;
    }

    public static void forgetServer() {
        for (PlacementLimits limits : ALL) {
            if (limits == null) continue;
            limits.serverScale = Double.NaN;
            limits.serverOffset = Double.NaN;
            limits.apply();
        }
    }

    public static double clamp(double value, double min, double max) {
        return Double.isNaN(value) ? min : Math.max(min, Math.min(max, value));
    }
}
