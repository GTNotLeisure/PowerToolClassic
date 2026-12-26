package com.powertoolclassic.imagedisplay;

import com.google.common.math.IntMath;

public class ImageResample {

    public static final int MIN_ANIMATED_SIDE = 128;
    private static final int CHANNELS = 4;
    private static final int BLEED_PASSES = 16;
    private static final int[][] NEIGHBOURS = { { -1, 0 }, { 1, 0 }, { 0, -1 }, { 0, 1 } };

    private ImageResample() {}

    public static int[] fitSize(int width, int height, int maxSide) {
        final int longest = Math.max(width, height);
        if (longest <= maxSide) return new int[] { width, height };
        return new int[] { Math.max(1, (int) Math.round(width * (double) maxSide / longest)),
            Math.max(1, (int) Math.round(height * (double) maxSide / longest)) };
    }

    // Each target pixel averages exactly the source area it covers. Colour is weighted by alpha while averaging,
    // otherwise the invisible colour of transparent pixels bleeds into the edges as a dark fringe.
    public static int[] downscale(int[] source, int width, int height, int targetWidth, int targetHeight) {
        if (targetWidth >= width && targetHeight >= height) return source.clone();
        final float[] rows = new float[targetWidth * height * CHANNELS];
        final float scaleX = (float) width / targetWidth, scaleY = (float) height / targetHeight;
        for (int y = 0; y < height; y++) {
            final int sourceRow = y * width, targetRow = y * targetWidth * CHANNELS;
            for (int x = 0; x < targetWidth; x++) {
                accumulate(source, sourceRow, x * scaleX, (x + 1) * scaleX, width, rows, targetRow + x * CHANNELS);
            }
        }
        final int[] result = new int[targetWidth * targetHeight];
        final float[] sum = new float[CHANNELS];
        for (int y = 0; y < targetHeight; y++) {
            final float top = y * scaleY, bottom = Math.min(height, (y + 1) * scaleY);
            for (int x = 0; x < targetWidth; x++) {
                sum[0] = sum[1] = sum[2] = sum[3] = 0;
                for (int row = (int) top; row < bottom; row++) {
                    final float weight = Math.min(bottom, row + 1) - Math.max(top, row);
                    final int at = (row * targetWidth + x) * CHANNELS;
                    for (int c = 0; c < CHANNELS; c++) sum[c] += rows[at + c] * weight;
                }
                result[y * targetWidth + x] = pack(sum, (bottom - top) * scaleX);
            }
        }
        return result;
    }

    private static void accumulate(int[] source, int sourceRow, float left, float right, int width, float[] rows,
        int at) {
        float alpha = 0, red = 0, green = 0, blue = 0;
        final float end = Math.min(width, right);
        for (int column = (int) left; column < end; column++) {
            final float weight = Math.min(end, column + 1) - Math.max(left, column);
            final int pixel = source[sourceRow + column];
            final float a = (pixel >>> 24) * weight;
            alpha += a;
            red += (pixel >> 16 & 0xFF) * a;
            green += (pixel >> 8 & 0xFF) * a;
            blue += (pixel & 0xFF) * a;
        }
        rows[at] = alpha;
        rows[at + 1] = red;
        rows[at + 2] = green;
        rows[at + 3] = blue;
    }

    private static int pack(float[] sum, float area) {
        final float alpha = sum[0];
        if (alpha <= 0) return 0;
        final int a = clamp(alpha / area), r = clamp(sum[1] / alpha), g = clamp(sum[2] / alpha),
            b = clamp(sum[3] / alpha);
        return a << 24 | r << 16 | g << 8 | b;
    }

    private static int clamp(float value) {
        return Math.max(0, Math.min(255, Math.round(value)));
    }

    // Smooth filtering and smaller copies mix see-through pixels with their neighbours, so their hidden colour must
    // be the nearby visible colour, not black. Alpha stays 0.
    public static void bleedEdges(int[] pixels, int width, int height) {
        boolean[] known = new boolean[pixels.length];
        long red = 0, green = 0, blue = 0, count = 0;
        for (int i = 0; i < pixels.length; i++) {
            if (pixels[i] >>> 24 == 0) continue;
            known[i] = true;
            red += pixels[i] >> 16 & 0xFF;
            green += pixels[i] >> 8 & 0xFF;
            blue += pixels[i] & 0xFF;
            count++;
        }
        if (count == 0 || count == pixels.length) return;
        for (int pass = 0; pass < BLEED_PASSES; pass++) {
            final boolean[] next = known.clone();
            boolean changed = false;
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    final int at = y * width + x;
                    if (known[at]) continue;
                    int r = 0, g = 0, b = 0, found = 0;
                    for (int[] step : NEIGHBOURS) {
                        final int nx = x + step[0], ny = y + step[1];
                        if (nx < 0 || ny < 0 || nx >= width || ny >= height || !known[ny * width + nx]) continue;
                        final int pixel = pixels[ny * width + nx];
                        r += pixel >> 16 & 0xFF;
                        g += pixel >> 8 & 0xFF;
                        b += pixel & 0xFF;
                        found++;
                    }
                    if (found == 0) continue;
                    pixels[at] = (r / found) << 16 | (g / found) << 8 | b / found;
                    next[at] = true;
                    changed = true;
                }
            }
            known = next;
            if (!changed) break;
        }
        final int average = (int) (red / count) << 16 | (int) (green / count) << 8 | (int) (blue / count);
        for (int i = 0; i < pixels.length; i++) {
            if (!known[i]) pixels[i] = average;
        }
    }

    public static int pixelArtFactor(int[] pixels, int width, int height) {
        final int limit = IntMath.gcd(width, height);
        for (int factor = limit; factor >= 2; factor--) {
            if (limit % factor == 0 && uniformBlocks(pixels, width, height, factor)) return factor;
        }
        return 1;
    }

    private static boolean uniformBlocks(int[] pixels, int width, int height, int factor) {
        for (int y = 0; y < height; y++) {
            final int blockRow = y - y % factor;
            for (int x = 0; x < width; x++) {
                if (pixels[y * width + x] != pixels[blockRow * width + x - x % factor]) return false;
            }
        }
        return true;
    }

    public static int[] takeEvery(int[] pixels, int width, int height, int factor) {
        final int targetWidth = width / factor, targetHeight = height / factor;
        final int[] result = new int[targetWidth * targetHeight];
        for (int y = 0; y < targetHeight; y++) {
            for (int x = 0; x < targetWidth; x++) result[y * targetWidth + x] = pixels[y * factor * width + x * factor];
        }
        return result;
    }

    public static int[] keptFrames(int frames, int keep) {
        final int count = Math.max(1, Math.min(frames, keep));
        final int[] kept = new int[count];
        for (int i = 0; i < count; i++) kept[i] = (int) ((long) i * frames / count);
        return kept;
    }

    public static int[] slotOfFrames(int frames, int[] kept) {
        final int[] slots = new int[frames];
        int slot = 0;
        for (int frame = 0; frame < frames; frame++) {
            while (slot + 1 < kept.length && kept[slot + 1] <= frame) slot++;
            slots[frame] = slot;
        }
        return slots;
    }

    public static int[] mergeDelays(int[] delaysMs, int[] kept) {
        final int[] merged = new int[kept.length];
        final int[] slots = slotOfFrames(delaysMs.length, kept);
        for (int frame = 0; frame < delaysMs.length; frame++) merged[slots[frame]] += delaysMs[frame];
        return merged;
    }

    public static int[] planAnimation(int width, int height, int frames, int maxSide, int maxFrames, long maxPixels) {
        int keep = Math.min(frames, maxFrames);
        final int longest = Math.max(width, height);
        double scale = Math
            .min(1, Math.min((double) maxSide / longest, Math.sqrt(maxPixels / ((double) width * height * keep))));
        final double floor = Math.min(1, Math.min((double) maxSide / longest, (double) MIN_ANIMATED_SIDE / longest));
        final boolean dropsFrames = scale < floor;
        if (dropsFrames) scale = floor;
        int newWidth = Math.max(1, (int) Math.round(width * scale));
        int newHeight = Math.max(1, (int) Math.round(height * scale));
        if (!dropsFrames && (long) newWidth * newHeight * keep > maxPixels) {
            newWidth = Math.max(1, (int) (width * scale));
            newHeight = Math.max(1, (int) (height * scale));
        }
        keep = (int) Math.max(1, Math.min(keep, maxPixels / ((long) newWidth * newHeight)));
        return new int[] { newWidth, newHeight, keep };
    }
}
