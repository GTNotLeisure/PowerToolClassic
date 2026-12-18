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
