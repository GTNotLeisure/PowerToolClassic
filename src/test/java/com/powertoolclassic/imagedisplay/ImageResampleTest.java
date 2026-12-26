package com.powertoolclassic.imagedisplay;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Random;

import org.junit.jupiter.api.Test;

public class ImageResampleTest {

    @Test
    public void transparentEdge() {
        final int[] source = { 0xFFFF0000, 0x00000000, 0xFFFF0000, 0x00000000 };
        final int[] shrunk = ImageResample.downscale(source, 2, 2, 1, 1);
        assertEquals(0x7F, (shrunk[0] >>> 24) & 0xFF, 0x01, "half the area is see-through");
        assertEquals(0xFF0000, shrunk[0] & 0xFFFFFF, "see-through black does not darken the red edge");
    }

    @Test
    public void bleedEdges() {
        final int red = 0xFFFF0000;
        final int[] pixels = { red, 0, 0, 0 };
        ImageResample.bleedEdges(pixels, 2, 2);
        for (int i = 1; i < pixels.length; i++) {
            assertEquals(0, pixels[i] >>> 24, "see-through pixels stay see-through");
            assertEquals(0xFF0000, pixels[i] & 0xFFFFFF, "their hidden colour is the nearby visible colour");
        }
        assertEquals(red, pixels[0], "visible pixels are untouched");
    }

    @Test
    public void areaAverage() {
        final int[] source = new int[9];
        for (int i = 0; i < source.length; i++) source[i] = i == 4 ? 0xFFFFFFFF : 0xFF000000;
        final int[] shrunk = ImageResample.downscale(source, 3, 3, 1, 1);
        assertEquals(0xFF, shrunk[0] >>> 24, "solid stays solid");
        assertEquals(Math.round(255F / 9), shrunk[0] & 0xFF, "every source pixel counts, not just four");
    }

    @Test
    public void frameDurations() {
        final int[] delays = { 10, 20, 30, 40, 50, 60, 70 };
        final int[] kept = ImageResample.keptFrames(delays.length, 3);
        assertEquals(3, kept.length, "three frames are kept");
        assertEquals(0, kept[0], "the first frame is kept");
        final int[] merged = ImageResample.mergeDelays(delays, kept);
        int before = 0, after = 0;
        for (int delay : delays) before += delay;
        for (int delay : merged) after += delay;
        assertEquals(before, after, "dropping frames keeps the total duration");
    }

    @Test
    public void animationPlan() {
        final int[] plan = ImageResample.planAnimation(1000, 1000, 400, 512, 150, 4_000_000);
        assertTrue(plan[2] <= 150, "the frame cap holds");
        assertTrue((long) plan[0] * plan[1] * plan[2] <= 4_000_000, "the pixel budget holds");
        assertTrue(
            Math.max(plan[0], plan[1]) >= ImageResample.MIN_ANIMATED_SIDE,
            "frames drop before the side goes under 128");
        final int[] small = ImageResample.planAnimation(100, 50, 10, 512, 150, 4_000_000);
        assertArrayEquals(new int[] { 100, 50, 10 }, small, "a small animation is left alone");
    }

    @Test
    public void animationBudget() {
        final int[] rounded = ImageResample.planAnimation(500, 281, 100, 512, 150, 4_000_000);
        assertArrayEquals(new int[] { 266, 149, 100 }, rounded, "rounding up must not cost a frame or the budget");
        final Random random = new Random(1);
        for (int i = 0; i < 100_000; i++) {
            final int width = 1 + random.nextInt(2000), height = 1 + random.nextInt(2000);
            final int frames = 2 + random.nextInt(400), budget = 200_000 + random.nextInt(4_000_000);
            final int[] plan = ImageResample.planAnimation(width, height, frames, 512, 150, budget);
            final String what = width + "x"
                + height
                + ", "
                + frames
                + " frames, budget "
                + budget
                + ": "
                + Arrays.toString(plan);
            assertTrue(plan[0] >= 1 && plan[1] >= 1 && plan[2] >= 1, what);
            assertTrue((long) plan[0] * plan[1] * plan[2] <= budget, "over the budget: " + what);
            assertTrue(Math.max(plan[0], plan[1]) <= 512 && plan[2] <= 150, "the other limits hold: " + what);
        }
    }

    @Test
    public void pixelArt() {
        final int factor = 4, width = 3 * factor, height = 2 * factor;
        final int[] small = { 0xFF000001, 0xFF000002, 0xFF000003, 0xFF000004, 0xFF000005, 0xFF000006 };
        final int[] big = new int[width * height];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) big[y * width + x] = small[(y / factor) * 3 + x / factor];
        }
        assertEquals(factor, ImageResample.pixelArtFactor(big, width, height), "the block size is found");
        assertArrayEquals(small, ImageResample.takeEvery(big, width, height, factor), "the true picture comes back");
        big[5] = 0xFFFFFFFF;
        assertEquals(1, ImageResample.pixelArtFactor(big, width, height), "one odd pixel means not pixel art");
    }
}
