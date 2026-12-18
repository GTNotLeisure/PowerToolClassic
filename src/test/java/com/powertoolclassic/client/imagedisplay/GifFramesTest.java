package com.powertoolclassic.client.imagedisplay;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.powertoolclassic.imagedisplay.ImageSamples;

public class GifFramesTest {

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
}
