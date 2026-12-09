package com.powertoolclassic.client.status;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.powertoolclassic.client.panel.WorldPanel;
import com.powertoolclassic.status.TileMachineStatus.StatusSettings;

public class MountedCanvasTest {

    private static final long BYTES_PER_PIXEL = 8, CANVAS_BUDGET = 16L * 1024 * 1024;
    private static final float MAX_BLOCKS = StatusSettings.MAX_MOUNT_PIXELS
        / (float) StatusSettings.MOUNT_PIXELS_PER_BLOCK;

    @Test
    public void sharperWhenLarger() {
        assertEquals(
            3,
            StatusPanels.mountedPixelsPerUnit(300, 120, 1, 1, StatusPanels.MOUNT_MARGIN),
            "long text on one block stays coarse");
        assertEquals(
            6,
            StatusPanels.mountedPixelsPerUnit(300, 120, 4, 2, StatusPanels.MOUNT_MARGIN),
            "the same text on a wall gets more pixels");
        assertEquals(
            8,
            StatusPanels.mountedPixelsPerUnit(40, 20, 4, 4, StatusPanels.MOUNT_MARGIN),
            "short text stops at the sharpest setting");
        assertEquals(
            3,
            StatusPanels.mountedPixelsPerUnit(300, 120, 0.25F, 0.25F, StatusPanels.MOUNT_MARGIN),
            "an area smaller than a block keeps the coarsest setting");
        assertEquals(
            4,
            StatusPanels.mountedPixelsPerUnit(300, 120, 2.5F, 1, StatusPanels.MOUNT_MARGIN),
            "a part of a block adds its share of pixels");
    }

    @Test
    public void canvasBudget() {
        final int width = 400, height = 300;
        final long pixels = StatusPanels
            .mountedPixelsPerUnit(width, height, MAX_BLOCKS, MAX_BLOCKS, StatusPanels.MOUNT_MARGIN);
        assertTrue(
            width * pixels * height * pixels * BYTES_PER_PIXEL <= CANVAS_BUDGET,
            "a large panel on the largest area stays inside the canvas budget");
    }

    @Test
    public void hugBudget() {
        final int width = 400, height = 40;
        final float margin = StatusPanels.MOUNT_MARGIN * MAX_BLOCKS;
        final float[] span = WorldPanel.mountedHug(width, height, MAX_BLOCKS, margin);
        final long pixels = StatusPanels.mountedPixelsPerUnit(width, height, span[0], span[1], margin);
        assertEquals(8, pixels, "a self-sized screen at the largest scale gets the sharpest setting");
        assertTrue(
            width * pixels * height * pixels * BYTES_PER_PIXEL <= CANVAS_BUDGET,
            "a self-sized screen stays inside the canvas budget");
    }
}
