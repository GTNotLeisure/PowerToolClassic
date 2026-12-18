package com.powertoolclassic.client.panel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.powertoolclassic.panel.PanelGeometry;
import com.powertoolclassic.status.TileMachineStatus.StatusSettings;

public class MountedCanvasTest {

    private static final float MAX_BLOCKS = StatusSettings.MAX_MOUNT_PIXELS
        / (float) StatusSettings.MOUNT_PIXELS_PER_BLOCK;

    @Test
    public void sharperWhenLarger() {
        assertEquals(
            3,
            ScreenPanel.mountedPixelsPerUnit(300, 120, 1, 1, ScreenPanel.MOUNT_MARGIN),
            "long text on one block stays coarse");
        assertEquals(
            6,
            ScreenPanel.mountedPixelsPerUnit(300, 120, 4, 2, ScreenPanel.MOUNT_MARGIN),
            "the same text on a wall gets more pixels");
        assertEquals(
            8,
            ScreenPanel.mountedPixelsPerUnit(40, 20, 4, 4, ScreenPanel.MOUNT_MARGIN),
            "short text stops at the sharpest setting");
        assertEquals(
            3,
            ScreenPanel.mountedPixelsPerUnit(300, 120, 0.25F, 0.25F, ScreenPanel.MOUNT_MARGIN),
            "an area smaller than a block keeps the coarsest setting");
        assertEquals(
            4,
            ScreenPanel.mountedPixelsPerUnit(300, 120, 2.5F, 1, ScreenPanel.MOUNT_MARGIN),
            "a part of a block adds its share of pixels");
    }

    @Test
    public void canvasBudget() {
        final int width = 400, height = 300;
        final long pixels = ScreenPanel
            .mountedPixelsPerUnit(width, height, MAX_BLOCKS, MAX_BLOCKS, ScreenPanel.MOUNT_MARGIN);
        assertTrue(
            (long) width * pixels * height * pixels <= ScreenPanel.MAX_CANVAS_PIXELS,
            "a large panel on the largest area stays inside the canvas budget");
    }

    @Test
    public void longTooltip() {
        final int width = 400, height = 1500;
        final long pixels = ScreenPanel
            .mountedPixelsPerUnit(width, height, MAX_BLOCKS, MAX_BLOCKS, ScreenPanel.MOUNT_MARGIN);
        assertTrue(
            (long) width * pixels * height * pixels <= ScreenPanel.MAX_CANVAS_PIXELS,
            "a very long tooltip drops below the usual sharpness to stay inside the canvas budget");
    }

    @Test
    public void hugBudget() {
        final int width = 400, height = 40;
        final float margin = ScreenPanel.MOUNT_MARGIN * MAX_BLOCKS;
        final float[] span = PanelGeometry.mountedHug(width, height, MAX_BLOCKS, margin);
        final long pixels = ScreenPanel.mountedPixelsPerUnit(width, height, span[0], span[1], margin);
        assertEquals(8, pixels, "a self-sized screen at the largest scale gets the sharpest setting");
        assertTrue(
            (long) width * pixels * height * pixels <= ScreenPanel.MAX_CANVAS_PIXELS,
            "a self-sized screen stays inside the canvas budget");
    }

    @Test
    public void borderTone() {
        assertEquals(0x100010, PanelDraw.mix(0x100010, 0x005000FF), "a clear border leaves the background");
        assertEquals(0x5000FF, PanelDraw.mix(0x100010, 0xFF5000FF), "a solid border hides the background");
        assertEquals(0x7F7F7F, PanelDraw.mix(0x000000, 0x80FEFEFE), "a half-clear border lands halfway");
    }
}
