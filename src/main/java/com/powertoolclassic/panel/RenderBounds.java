package com.powertoolclassic.panel;

import net.minecraft.util.AxisAlignedBB;

// The render box of a display together with what it was computed from, swapped in one write so a reader on
// another thread never pairs new settings with an old box.
public class RenderBounds<S> {

    private final S settings;
    private final int facing;
    private final AxisAlignedBB box;

    public RenderBounds(S settings, int facing, AxisAlignedBB box) {
        this.settings = settings;
        this.facing = facing;
        this.box = box;
    }

    public boolean matches(S currentSettings, int currentFacing) {
        return settings == currentSettings && facing == currentFacing;
    }

    public AxisAlignedBB box() {
        return box;
    }
}
