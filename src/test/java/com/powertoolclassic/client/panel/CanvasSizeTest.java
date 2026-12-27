package com.powertoolclassic.client.panel;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

public class CanvasSizeTest {

    private static final int MAX_SIDE = 16384;

    private static int[] size(int width, int height, int pixelsPerUnit) {
        final int[] size = OffscreenCanvas.pixelSize(width, height, pixelsPerUnit, MAX_SIDE);
        assertTrue(size[0] >= 1 && size[1] >= 1, "a canvas is never empty");
        assertTrue(size[0] <= MAX_SIDE && size[1] <= MAX_SIDE, "the graphics card takes the canvas");
        assertTrue((long) size[0] * size[1] <= ScreenPanel.MAX_CANVAS_PIXELS, "one canvas keeps to its share");
        return size;
    }

    @Test
    public void ordinaryContent() {
        assertArrayEquals(new int[] { 600, 360 }, size(200, 120, 3), "a tooltip keeps its full sharpness");
        assertArrayEquals(new int[] { 1024, 2048 }, size(1024, 2048, 1), "up to exactly the limit");
        assertArrayEquals(new int[] { 1, 1 }, size(0, 0, 3), "nothing to draw");
    }

    @Test
    public void hugeContent() {
        final int[] shrunk = size(2000, 8000, 1);
        assertEquals(0.25, shrunk[0] / (double) shrunk[1], 0.001, "a large picture keeps its shape");
        size(300, 1_750_000, 1);
        assertArrayEquals(
            new int[] { 1448, 1448 },
            size(Integer.MAX_VALUE, Integer.MAX_VALUE, 8),
            "a size beyond every limit is still square");
        assertArrayEquals(new int[] { 1, MAX_SIDE }, size(1, 1_000_000, 1), "a single column");
    }
}
