package com.powertoolclassic.panel;

import com.powertoolclassic.Config;

public class ViewDistance {

    public static final int DEFAULT = 64, MIN = 16, MAX = 256;
    private static final double MAX_SIZE_FACTOR = 2;

    private ViewDistance() {}

    public static double reach(double size, double offset) {
        return reach(Config.viewDistance, size, offset);
    }

    public static double reach(double base, double size, double offset) {
        return base * Math.max(1, Math.min(MAX_SIZE_FACTOR, size)) + offset;
    }

    public static double reachSquared(double size, double offset) {
        final double reach = reach(size, offset);
        return reach * reach;
    }

    public static double reachSquared(PanelPlacement placement) {
        return reachSquared(placement.viewSize(), placement.viewOffset());
    }
}
