package com.powertoolclassic.imagedisplay;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.Iterator;
import java.util.Locale;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

// Stored images are PNG, or an animation: "PTCA", version, width, height, frame count, one delay in ms per frame,
// then a PNG holding the frames stacked top to bottom.
public class ImageFormat {

    public static final String PNG = "png", JPEG = "jpeg", GIF = "gif", ANIMATION = "ptca";
    public static final int THUMBNAIL_SIDE = 128;
    public static final int MAX_THUMBNAIL_BYTES = 64 * 1024;
    // PNG, JPEG and GIF can declare huge sizes in a small file; past these the file is refused unread.
    public static final int MAX_SOURCE_SIDE = 16384;
    public static final long MAX_SOURCE_PIXELS = 64L * 1024 * 1024;
    // A GIF is played onto a full-size canvas, so its canvas is held to this many pixels.
    public static final long MAX_GIF_CANVAS_PIXELS = 16L * 1024 * 1024;
    public static final int MAX_SCANNED_FRAMES = 10000;
    public static final int MIN_FRAME_DELAY_CS = 1, DEFAULT_FRAME_DELAY_CS = 10;
    public static final int MAX_STORED_FRAMES = 1000;
    public static final byte ANIMATION_VERSION = 1;

    private static final byte[] ANIMATION_MAGIC = { 'P', 'T', 'C', 'A' };
    private static final int ANIMATION_HEADER = ANIMATION_MAGIC.length + 1 + Short.BYTES * 3;
    private static final int GIF_SCREEN = 6, GIF_PACKED = 10, GIF_BODY = 13;
    private static final int GIF_EXTENSION = 0x21, GIF_IMAGE = 0x2C, GIF_TRAILER = 0x3B;
    private static final int GIF_DESCRIPTOR = 9, COLOR_TABLE_FLAG = 0x80;

    public static class Info {

        public final String format;
        public final int width, height, frames;
        public int[] delaysMs;
        public int sheetOffset;

        public Info(String format, int width, int height, int frames) {
            this.format = format;
            this.width = width;
            this.height = height;
            this.frames = frames;
        }

        public boolean animated() {
            return frames > 1 && (GIF.equals(format) || ANIMATION.equals(format));
        }

        public long totalPixels() {
            return (long) width * height * Math.max(1, frames);
        }
    }

    private ImageFormat() {}

    public static Info inspect(byte[] data) {
        if (data == null || data.length < GIF_BODY) return null;
        if (data[0] == 'G' && data[1] == 'I' && data[2] == 'F' && data[3] == '8') return scanGif(data);
        if (startsWith(data, ANIMATION_MAGIC)) return readAnimation(data);
        return readHeader(data, 0, data.length);
    }

    private static Info readHeader(byte[] data, int offset, int length) {
        try (ImageInputStream stream = ImageIO.createImageInputStream(new ByteArrayInputStream(data, offset, length))) {
            if (stream == null) return null;
            final Iterator<ImageReader> readers = ImageIO.getImageReaders(stream);
            if (!readers.hasNext()) return null;
            final ImageReader reader = readers.next();
            try {
                reader.setInput(stream, true, true);
                final String format = reader.getFormatName()
                    .toLowerCase(Locale.ROOT);
                if (!PNG.equals(format) && !JPEG.equals(format)) return null;
                return new Info(format, reader.getWidth(0), reader.getHeight(0), 1);
            } finally {
                reader.dispose();
            }
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    private static boolean startsWith(byte[] data, byte[] prefix) {
        if (data.length < prefix.length) return false;
        for (int i = 0; i < prefix.length; i++) {
            if (data[i] != prefix[i]) return false;
        }
        return true;
    }

    public static Info readAnimation(byte[] data) {
        if (data.length < ANIMATION_HEADER) return null;
        final ByteBuffer buffer = ByteBuffer.wrap(data);
        buffer.position(ANIMATION_MAGIC.length);
        if (buffer.get() != ANIMATION_VERSION) return null;
        final int width = buffer.getShort() & 0xFFFF, height = buffer.getShort() & 0xFFFF;
        final int frames = buffer.getShort() & 0xFFFF;
        if (frames < 1 || frames > MAX_STORED_FRAMES || buffer.remaining() < frames * Integer.BYTES) return null;
        final int[] delays = new int[frames];
        for (int i = 0; i < frames; i++) delays[i] = Math.max(1, buffer.getInt());
        final int sheetOffset = buffer.position();
        final Info sheet = readHeader(data, sheetOffset, data.length - sheetOffset);
        if (sheet == null || !PNG.equals(sheet.format)
            || sheet.width != width
            || (long) sheet.height != (long) height * frames) return null;
        final Info info = new Info(ANIMATION, width, height, frames);
        info.delaysMs = delays;
        info.sheetOffset = sheetOffset;
        return info;
    }

    public static byte[] writeAnimation(int width, int height, int[] delaysMs, byte[] sheetPng) throws IOException {
        final ByteArrayOutputStream bytes = new ByteArrayOutputStream(
            ANIMATION_HEADER + delaysMs.length * Integer.BYTES + sheetPng.length);
        try (DataOutputStream out = new DataOutputStream(bytes)) {
            out.write(ANIMATION_MAGIC);
            out.writeByte(ANIMATION_VERSION);
            out.writeShort(width);
            out.writeShort(height);
            out.writeShort(delaysMs.length);
            for (int delay : delaysMs) out.writeInt(delay);
            out.write(sheetPng);
        }
        return bytes.toByteArray();
    }

    public static Info scanGif(byte[] data) {
        if (data.length < GIF_BODY) return null;
        final int width = unsignedShort(data, GIF_SCREEN), height = unsignedShort(data, GIF_SCREEN + 2);
        int at = GIF_BODY + colorTableBytes(data[GIF_PACKED]);
        // A frame can claim to be far larger than the canvas it lands on, and the reader makes room for all of it.
        final long maxFramePixels = Math.max(MAX_GIF_CANVAS_PIXELS, (long) width * height);
        int frames = 0;
        while (at >= 0 && at < data.length && frames < MAX_SCANNED_FRAMES) {
            final int block = data[at] & 0xFF;
            if (block == GIF_TRAILER) break;
            if (block == GIF_EXTENSION) {
                at = skipSubBlocks(data, at + 2);
            } else if (block == GIF_IMAGE) {
                if (at + 1 + GIF_DESCRIPTOR > data.length) break;
                final int frameWidth = unsignedShort(data, at + 5), frameHeight = unsignedShort(data, at + 7);
                if (frameWidth > MAX_SOURCE_SIDE || frameHeight > MAX_SOURCE_SIDE
                    || (long) frameWidth * frameHeight > maxFramePixels) return null;
                at += 1 + GIF_DESCRIPTOR + colorTableBytes(data[at + GIF_DESCRIPTOR]);
                at = skipSubBlocks(data, at + 1);
                if (at < 0) break;
                frames++;
            } else {
                break;
            }
        }
        return frames == 0 ? null : new Info(GIF, width, height, frames);
    }

    private static int colorTableBytes(byte packed) {
        return (packed & COLOR_TABLE_FLAG) == 0 ? 0 : 3 * (1 << ((packed & 0x07) + 1));
    }

    private static int skipSubBlocks(byte[] data, int at) {
        while (at < data.length) {
            final int size = data[at] & 0xFF;
            at += 1 + size;
            if (size == 0) return at;
        }
        return -1;
    }

    private static int unsignedShort(byte[] data, int at) {
        return (data[at] & 0xFF) | (data[at + 1] & 0xFF) << 8;
    }

    public static boolean withinSource(Info info) {
        return info != null && info.width > 0
            && info.height > 0
            && info.width <= MAX_SOURCE_SIDE
            && info.height <= MAX_SOURCE_SIDE
            && (long) info.width * info.height <= MAX_SOURCE_PIXELS;
    }

    public static ImageRefusal storedProblem(Info info, long bytes) {
        if (bytes > ImageDisplayConfig.maxFileBytes()) return ImageRefusal.fileTooLarge();
        if (info == null || !withinSource(info)) return new ImageRefusal(ImageRefusal.INVALID);
        final boolean still = PNG.equals(info.format);
        if (!still && !ANIMATION.equals(info.format)) return new ImageRefusal(ImageRefusal.INVALID);
        final int maxSide = still ? ImageDisplayConfig.maxStaticSide : ImageDisplayConfig.maxAnimatedSide;
        if (Math.max(info.width, info.height) > maxSide) return new ImageRefusal(ImageRefusal.SIDE_TOO_LONG, maxSide);
        if (still) return null;
        if (info.frames > ImageDisplayConfig.maxFrames)
            return new ImageRefusal(ImageRefusal.TOO_MANY_FRAMES, ImageDisplayConfig.maxFrames);
        if (info.totalPixels() > ImageDisplayConfig.maxAnimatedPixels)
            return new ImageRefusal(ImageRefusal.TOO_MANY_PIXELS);
        return null;
    }

    public static boolean isThumbnail(Info info, long bytes) {
        return info != null && PNG.equals(info.format)
            && bytes <= MAX_THUMBNAIL_BYTES
            && info.width > 0
            && info.height > 0
            && info.width <= THUMBNAIL_SIDE
            && info.height <= THUMBNAIL_SIDE;
    }

    public static int frameDelayMs(int centiseconds) {
        return (centiseconds <= MIN_FRAME_DELAY_CS ? DEFAULT_FRAME_DELAY_CS : centiseconds) * 10;
    }
}
