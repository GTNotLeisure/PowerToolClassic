package com.powertoolclassic.imagedisplay;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;

import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

public class ImageEncoding {

    // Decoding holds every frame as ints at once, so anything past this is refused before decoding.
    public static final long MAX_DECODE_PIXELS = ImageDisplayConfig.MAX_ANIMATED_PIXELS;
    private static final int MIN_THUMBNAIL_SIDE = 16;

    public static class Decoded {

        public int width, height;
        public int[][] frames;
        public int[] delaysMs;
    }

    private ImageEncoding() {}

    public static boolean isOpaque(int[] pixels) {
        for (int pixel : pixels) {
            if (pixel >>> 24 != 0xFF) return false;
        }
        return true;
    }

    public static byte[] encodePng(int[] pixels, int width, int height) throws IOException {
        final BufferedImage image = new BufferedImage(
            width,
            height,
            isOpaque(pixels) ? BufferedImage.TYPE_INT_RGB : BufferedImage.TYPE_INT_ARGB);
        image.setRGB(0, 0, width, height, pixels, 0, width);
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        if (!ImageIO.write(image, ImageFormat.PNG, out)) throw new IOException("No PNG writer");
        return out.toByteArray();
    }

    public static byte[] thumbnail(int[] pixels, int width, int height) throws IOException {
        int side = ImageFormat.THUMBNAIL_SIDE;
        while (true) {
            final int[] size = ImageResample.fitSize(width, height, side);
            final byte[] png = encodePng(
                ImageResample.downscale(pixels, width, height, size[0], size[1]),
                size[0],
                size[1]);
            if (png.length <= ImageFormat.MAX_THUMBNAIL_BYTES || side <= MIN_THUMBNAIL_SIDE) return png;
            side /= 2;
        }
    }

    public static byte[] thumbnailOf(byte[] stored) throws IOException {
        final ImageFormat.Info info = ImageFormat.inspect(stored);
        if (info == null) throw new IOException("Not a stored image");
        final int offset = ImageFormat.ANIMATION.equals(info.format) ? info.sheetOffset : 0;
        final BufferedImage first = readRegion(stored, offset, info.width, info.height);
        return thumbnail(first.getRGB(0, 0, info.width, info.height, null, 0, info.width), info.width, info.height);
    }

    private static BufferedImage readRegion(byte[] data, int offset, int width, int height) throws IOException {
        try (ImageInputStream stream = ImageIO
            .createImageInputStream(new ByteArrayInputStream(data, offset, data.length - offset))) {
            final Iterator<ImageReader> readers = stream == null ? null : ImageIO.getImageReaders(stream);
            if (readers == null || !readers.hasNext()) throw new IOException("No reader");
            final ImageReader reader = readers.next();
            try {
                reader.setInput(stream, true, true);
                final ImageReadParam param = reader.getDefaultReadParam();
                param.setSourceRegion(new Rectangle(0, 0, width, height));
                final BufferedImage image = reader.read(0, param);
                if (image == null || image.getWidth() != width || image.getHeight() != height)
                    throw new IOException("Wrong size");
                return image;
            } finally {
                reader.dispose();
            }
        }
    }

    public static Decoded decodeStored(byte[] data) throws IOException {
        final ImageFormat.Info info = ImageFormat.inspect(data);
        if (info == null || Math.max(info.width, info.height) > ImageDisplayConfig.MAX_IMAGE_SIDE
            || info.totalPixels() > MAX_DECODE_PIXELS) return null;
        final Decoded decoded = new Decoded();
        decoded.width = info.width;
        decoded.height = info.height;
        if (ImageFormat.PNG.equals(info.format)) {
            final BufferedImage image = ImageIO.read(new ByteArrayInputStream(data));
            if (image == null || image.getWidth() != info.width || image.getHeight() != info.height) return null;
            decoded.frames = new int[][] { image.getRGB(0, 0, info.width, info.height, null, 0, info.width) };
            decoded.delaysMs = new int[] { 1 };
            return decoded;
        }
        if (!ImageFormat.ANIMATION.equals(info.format)) return null;
        final BufferedImage sheet = ImageIO
            .read(new ByteArrayInputStream(data, info.sheetOffset, data.length - info.sheetOffset));
        if (sheet == null || sheet.getWidth() != info.width || sheet.getHeight() != info.height * info.frames)
            return null;
        decoded.frames = new int[info.frames][];
        for (int i = 0; i < info.frames; i++) {
            decoded.frames[i] = sheet.getRGB(0, i * info.height, info.width, info.height, null, 0, info.width);
        }
        decoded.delaysMs = info.delaysMs;
        return decoded;
    }
}
