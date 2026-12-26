package com.powertoolclassic.client.imagedisplay;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.powertoolclassic.imagedisplay.ImageFormat;
import com.powertoolclassic.imagedisplay.ImageLimits;
import com.powertoolclassic.imagedisplay.ImageSamples;

public class GifFramesTest {

    private static final String KEY = "powertoolclassic.image_display.import.";

    @Test
    public void gifCompositing() throws IOException {
        final List<int[]> frames = new ArrayList<>();
        final List<Integer> delays = new ArrayList<>();
        final int played = GifFrames.play(ImageSamples.redThenBlueCornerGif(), 4, 4, 10, (index, canvas, delayMs) -> {
            frames.add(canvas.clone());
            delays.add(delayMs);
        });
        assertEquals(2, played, "both frames play");
        assertEquals(ImageSamples.RED, frames.get(1)[0], "the second frame keeps the first frame's corner");
        assertEquals(ImageSamples.BLUE, frames.get(1)[15], "the second frame draws at its offset");
        assertEquals(50, delays.get(0), "the first delay is read");
        assertEquals(70, delays.get(1), "the second delay is read");
    }

    @Test
    public void oversizedFrames() {
        final int side = ImageFormat.MAX_SOURCE_SIDE;
        assertNull(
            ImageFormat.scanGif(ImageSamples.emptyGif(1, 1, new int[] { side, side }, new int[] { 1, 1 })),
            "a frame far larger than its canvas is refused by its header");
        assertNotNull(
            ImageFormat.scanGif(ImageSamples.emptyGif(8000, 8000, new int[] { 8000, 8000 })),
            "one large picture is fine when its canvas says so");
        for (int frames = 1; frames <= 2; frames++) {
            final byte[] hidden = ImageSamples.hiddenFrameGif(side, side, frames);
            assertEquals(frames, ImageFormat.scanGif(hidden).frames, "the scan does not see the hidden frame");
            assertEquals(
                KEY + "too_many_pixels",
                assertThrows(
                    ImageImport.Problem.class,
                    () -> ImageImport.prepare(hidden, 0, ImageLimits.configured())).key,
                "but it is refused before it is read");
        }
    }

    @Test
    public void slowAnimation() throws IOException {
        final byte[] gif = ImageSamples.redThenBlueCornerGif();
        final ImageLimits limits = ImageLimits.configured();
        assertEquals(2, ImageImport.prepare(gif, 0, limits, Long.MAX_VALUE).frames, "without a deadline it is read");
        assertEquals(
            KEY + "too_slow",
            assertThrows(ImageImport.Problem.class, () -> ImageImport.prepare(gif, 0, limits, 0)).key,
            "past its deadline an animation from a link is given up");
    }
}
