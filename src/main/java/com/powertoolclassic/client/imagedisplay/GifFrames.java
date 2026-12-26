package com.powertoolclassic.client.imagedisplay;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Iterator;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.stream.ImageInputStream;

import org.w3c.dom.Node;

import com.powertoolclassic.imagedisplay.ImageFormat;

public class GifFrames {

    private static final String METADATA_FORMAT = "javax_imageio_gif_image_1.0";
    private static final String RESTORE_BACKGROUND = "restoreToBackgroundColor", RESTORE_PREVIOUS = "restoreToPrevious";

    public interface FrameSink {

        /**
         * Receives each finished frame in order. The canvas array is reused for the next frame, so copy what you
         * keep.
         */
        void frame(int index, int[] canvas, int delayMs) throws IOException;
    }

    private GifFrames() {}

    public static int play(byte[] gif, int width, int height, int maxFrames, FrameSink sink) throws IOException {
        try (ImageInputStream stream = ImageIO.createImageInputStream(new ByteArrayInputStream(gif))) {
            final Iterator<ImageReader> readers = ImageIO.getImageReadersByFormatName(ImageFormat.GIF);
            if (stream == null || !readers.hasNext()) throw new IOException("No GIF reader");
            final ImageReader reader = readers.next();
            try {
                reader.setInput(stream, false, false);
                final int[] canvas = new int[width * height];
                int[] saved = null;
                int played = 0;
                for (; played < maxFrames; played++) {
                    final BufferedImage part;
                    final IIOMetadata metadata;
                    try {
                        ImageImport.checkFrame(reader, played, ImageFormat.MAX_GIF_CANVAS_PIXELS);
                        part = reader.read(played);
                        metadata = reader.getImageMetadata(played);
                    } catch (IndexOutOfBoundsException e) {
                        break;
                    }
                    final Node root = metadata.getAsTree(METADATA_FORMAT);
                    final Node descriptor = child(root, "ImageDescriptor"),
                        control = child(root, "GraphicControlExtension");
                    final int left = number(descriptor, "imageLeftPosition"),
                        top = number(descriptor, "imageTopPosition");
                    final String disposal = control == null ? "none" : attribute(control, "disposalMethod");
                    final int delayMs = ImageFormat.frameDelayMs(control == null ? 0 : number(control, "delayTime"));
                    if (RESTORE_PREVIOUS.equals(disposal)) saved = canvas.clone();
                    final int partWidth = part.getWidth(), partHeight = part.getHeight();
                    final int[] pixels = part.getRGB(0, 0, partWidth, partHeight, null, 0, partWidth);
                    draw(canvas, width, height, pixels, partWidth, partHeight, left, top);
                    sink.frame(played, canvas, delayMs);
                    if (RESTORE_BACKGROUND.equals(disposal))
                        clear(canvas, width, height, partWidth, partHeight, left, top);
                    else if (RESTORE_PREVIOUS.equals(disposal) && saved != null)
                        System.arraycopy(saved, 0, canvas, 0, canvas.length);
                }
                return played;
            } finally {
                reader.dispose();
            }
        }
    }

    // GIF pixels are either fully see-through or solid, so a frame simply overwrites where it is not see-through.
    private static void draw(int[] canvas, int width, int height, int[] pixels, int partWidth, int partHeight, int left,
        int top) {
        for (int y = 0; y < partHeight; y++) {
            final int canvasY = top + y;
            if (canvasY < 0 || canvasY >= height) continue;
            for (int x = 0; x < partWidth; x++) {
                final int canvasX = left + x;
                if (canvasX < 0 || canvasX >= width) continue;
                final int pixel = pixels[y * partWidth + x];
                if (pixel >>> 24 != 0) canvas[canvasY * width + canvasX] = pixel;
            }
        }
    }

    private static void clear(int[] canvas, int width, int height, int partWidth, int partHeight, int left, int top) {
        for (int y = Math.max(0, top); y < Math.min(height, top + partHeight); y++) {
            for (int x = Math.max(0, left); x < Math.min(width, left + partWidth); x++) canvas[y * width + x] = 0;
        }
    }

    private static Node child(Node parent, String name) {
        for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (name.equals(node.getNodeName())) return node;
        }
        return null;
    }

    private static String attribute(Node node, String name) {
        final Node value = node.getAttributes()
            .getNamedItem(name);
        return value == null ? "" : value.getNodeValue();
    }

    private static int number(Node node, String name) {
        if (node == null) return 0;
        try {
            return Integer.parseInt(attribute(node, name));
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
