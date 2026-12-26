package com.powertoolclassic.imagedisplay;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageTypeSpecifier;
import javax.imageio.ImageWriter;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.metadata.IIOMetadataNode;
import javax.imageio.stream.ImageOutputStream;

public class ImageSamples {

    public static final int RED = 0xFFFF0000, BLUE = 0xFF0000FF;
    private static final String FORMAT = "javax_imageio_gif_image_1.0";

    private ImageSamples() {}

    public static byte[] redThenBlueCornerGif() throws IOException {
        final Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("gif");
        final ImageWriter writer = writers.next();
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ImageOutputStream stream = ImageIO.createImageOutputStream(out)) {
            writer.setOutput(stream);
            writer.prepareWriteSequence(null);
            writer.writeToSequence(frame(writer, filled(4, 4, RED), 0, 0, 5), null);
            writer.writeToSequence(frame(writer, filled(2, 2, BLUE), 2, 2, 7), null);
            writer.endWriteSequence();
        } finally {
            writer.dispose();
        }
        return out.toByteArray();
    }

    // Frames that hold no pixels: the size a frame claims costs the file nothing.
    public static byte[] emptyGif(int width, int height, int[]... frames) {
        final ByteArrayOutputStream out = gifHeader(width, height);
        for (int[] frame : frames) emptyFrame(out, frame[0], frame[1]);
        out.write(0x3B);
        return out.toByteArray();
    }

    // The control block gives a length that covers the first frame, but Java's reader takes every control block for 4
    // bytes long and so reads that frame.
    public static byte[] hiddenFrameGif(int hiddenWidth, int hiddenHeight, int shownFrames) {
        final ByteArrayOutputStream hidden = new ByteArrayOutputStream();
        for (int i = 0; i < 5; i++) hidden.write(0);
        emptyFrame(hidden, hiddenWidth, hiddenHeight);
        final ByteArrayOutputStream out = gifHeader(1, 1);
        out.write(0x21);
        out.write(0xF9);
        out.write(hidden.size());
        out.write(hidden.toByteArray(), 0, hidden.size());
        out.write(0);
        for (int i = 0; i < shownFrames; i++) emptyFrame(out, 1, 1);
        out.write(0x3B);
        return out.toByteArray();
    }

    private static ByteArrayOutputStream gifHeader(int width, int height) {
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (char letter : "GIF89a".toCharArray()) out.write(letter);
        writeShort(out, width);
        writeShort(out, height);
        for (int i = 0; i < 3; i++) out.write(0);
        return out;
    }

    private static void emptyFrame(ByteArrayOutputStream out, int width, int height) {
        out.write(0x2C);
        writeShort(out, 0);
        writeShort(out, 0);
        writeShort(out, width);
        writeShort(out, height);
        for (int part : new int[] { 0, 2, 1, 0x2C, 0 }) out.write(part);
    }

    private static void writeShort(ByteArrayOutputStream out, int value) {
        out.write(value & 0xFF);
        out.write(value >> 8);
    }

    private static BufferedImage filled(int width, int height, int color) {
        final BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) image.setRGB(x, y, color);
        }
        return image;
    }

    private static IIOImage frame(ImageWriter writer, BufferedImage image, int left, int top, int delayCs)
        throws IOException {
        final IIOMetadata metadata = writer
            .getDefaultImageMetadata(ImageTypeSpecifier.createFromRenderedImage(image), null);
        final IIOMetadataNode root = (IIOMetadataNode) metadata.getAsTree(FORMAT);
        final IIOMetadataNode descriptor = (IIOMetadataNode) root.getElementsByTagName("ImageDescriptor")
            .item(0);
        descriptor.setAttribute("imageLeftPosition", String.valueOf(left));
        descriptor.setAttribute("imageTopPosition", String.valueOf(top));
        final IIOMetadataNode control = (IIOMetadataNode) root.getElementsByTagName("GraphicControlExtension")
            .item(0);
        control.setAttribute("delayTime", String.valueOf(delayCs));
        control.setAttribute("disposalMethod", "none");
        metadata.setFromTree(FORMAT, root);
        return new IIOImage(image, null, metadata);
    }
}
