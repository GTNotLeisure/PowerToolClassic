package com.powertoolclassic.client.imagedisplay;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;

import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

import com.google.common.util.concurrent.ThreadFactoryBuilder;
import com.powertoolclassic.PowerToolClassic;
import com.powertoolclassic.client.panel.VideoBudget;
import com.powertoolclassic.imagedisplay.ImageEncoding;
import com.powertoolclassic.imagedisplay.ImageFormat;
import com.powertoolclassic.imagedisplay.ImageHash;
import com.powertoolclassic.imagedisplay.ImageLimits;
import com.powertoolclassic.imagedisplay.ImageLinks;
import com.powertoolclassic.imagedisplay.ImageResample;
import com.powertoolclassic.network.WebLinks;

// Runs on the image worker thread.
public class ImageImport {

    public static final String IMAGES_FOLDER = PowerToolClassic.MODID + "/images";
    public static final List<String> EXTENSIONS = Arrays.asList(".png", ".jpg", ".jpeg", ".gif");
    public static final int[] PIXELATE_SIDES = { 0, 16, 32, 64, 128, 256 };
    public static final int SMALL_SIDE = 128;
    public static final long MAX_SOURCE_BYTES = 32L * 1024 * 1024;
    // A GIF is played onto a full-size canvas, so its canvas is held to this many pixels.
    public static final long MAX_GIF_CANVAS_PIXELS = 16L * 1024 * 1024;
    private static final int OVERSAMPLE = 2, SHRINK_TRIES = 4;
    private static final double SHRINK_STEP = 0.7;
    private static final int CONNECT_TIMEOUT_MS = 5000, READ_TIMEOUT_MS = 10000, MAX_REDIRECTS = 3;
    private static final long DOWNLOAD_DEADLINE_MS = 30_000;
    private static final int BUFFER_BYTES = 16 * 1024;
    private static final String USER_AGENT = "PowerToolClassic";
    private static final String KEY = "powertoolclassic.image_display.import.";
    // Downloads and shrinking get their own thread, so a slow link never holds up pictures loading in the world.
    private static final ExecutorService IMPORTER = Executors.newSingleThreadExecutor(
        new ThreadFactoryBuilder().setNameFormat("PowerToolClassic image import")
            .setDaemon(true)
            .setPriority(Thread.MIN_PRIORITY)
            .build());

    public static class Problem extends IOException {

        public final String key;
        public final Object[] args;

        public Problem(String key, Object... args) {
            super(key);
            this.key = key.startsWith(ImageLinks.KEY) ? key : KEY + key;
            this.args = args;
        }
    }

    public static class Prepared {

        public String hash;
        public byte[] image, thumbnail;
        public int width, height, frames = 1;
        public int sourceWidth, sourceHeight, sourceFrames = 1;
        public boolean nearest, pixelArt;

        public long videoBytes() {
            return VideoBudget.textureBytes(width, height, frames);
        }
    }

    private ImageImport() {}

    public static void submit(Runnable task) {
        try {
            IMPORTER.execute(task);
        } catch (RejectedExecutionException e) {
            PowerToolClassic.LOG.warn("The image importer refused a task", e);
        }
    }

    public static File imagesFolder(File gameDir) {
        return new File(gameDir, IMAGES_FOLDER);
    }

    public static boolean isImageName(String name) {
        final String lower = name.toLowerCase(Locale.ROOT);
        for (String extension : EXTENSIONS) {
            if (lower.endsWith(extension)) return true;
        }
        return false;
    }

    public static List<File> listImages(File folder) {
        final File[] files = folder.listFiles(file -> file.isFile() && isImageName(file.getName()));
        if (files == null) return Collections.emptyList();
        final List<File> sorted = new ArrayList<>(Arrays.asList(files));
        sorted.sort(
            (a, b) -> a.getName()
                .compareToIgnoreCase(b.getName()));
        return sorted;
    }

    public static File resolvePath(String typed, File imagesFolder) {
        String path = typed.trim();
        if (path.length() >= 2 && path.startsWith("\"") && path.endsWith("\"")) {
            path = path.substring(1, path.length() - 1)
                .trim();
        }
        if (path.isEmpty()) return null;
        final File file = new File(path);
        return file.isAbsolute() ? file : new File(imagesFolder, path);
    }

    public static byte[] readSource(File file) throws IOException {
        if (file == null || !file.isFile()) throw new Problem("missing");
        if (file.length() > MAX_SOURCE_BYTES) throw new Problem("source_too_large", MAX_SOURCE_BYTES >> 20);
        return Files.readAllBytes(file.toPath());
    }

    // Redirects are followed by hand so each hop is checked for http or https again.
    public static byte[] download(String address, long maxBytes, List<String> allowedHosts) throws IOException {
        final long deadline = System.currentTimeMillis() + DOWNLOAD_DEADLINE_MS;
        URL url = new URL(address.trim());
        for (int redirects = 0;; redirects++) {
            if (System.currentTimeMillis() > deadline) throw new Problem("timed_out");
            if (!WebLinks.isWebScheme(url.getProtocol()) || url.getHost()
                .isEmpty()) throw new Problem(ImageLinks.KEY + "bad_scheme");
            if (ImageLinks.isLocalHost(url.getHost(), allowedHosts)) throw new Problem("local_address");
            final HttpURLConnection connection = (HttpURLConnection) url.openConnection();
            try {
                connection.setInstanceFollowRedirects(false);
                connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
                connection.setReadTimeout(READ_TIMEOUT_MS);
                connection.setRequestProperty("User-Agent", USER_AGENT);
                final int code = connection.getResponseCode();
                if (code >= HttpURLConnection.HTTP_MULT_CHOICE && code < HttpURLConnection.HTTP_BAD_REQUEST) {
                    final String location = connection.getHeaderField("Location");
                    if (location == null || redirects >= MAX_REDIRECTS) throw new Problem("too_many_redirects");
                    url = new URL(url, location);
                    continue;
                }
                if (code != HttpURLConnection.HTTP_OK) throw new Problem("http_error", code);
                if (connection.getContentLengthLong() > maxBytes) throw new Problem("source_too_large", maxBytes >> 20);
                return readCapped(connection.getInputStream(), maxBytes, deadline);
            } finally {
                connection.disconnect();
            }
        }
    }

    private static byte[] readCapped(InputStream stream, long maxBytes, long deadline) throws IOException {
        try (InputStream in = stream) {
            final ByteArrayOutputStream out = new ByteArrayOutputStream();
            final byte[] buffer = new byte[BUFFER_BYTES];
            int read;
            while ((read = in.read(buffer)) > 0) {
                if (System.currentTimeMillis() > deadline) throw new Problem("timed_out");
                if (out.size() + read > maxBytes) throw new Problem("source_too_large", maxBytes >> 20);
                out.write(buffer, 0, read);
            }
            return out.toByteArray();
        }
    }

    public static Prepared prepareLink(String url, int pixelateSide) throws IOException {
        final ImageLimits limits = ImageLimits.forLinks();
        return prepare(download(url, MAX_SOURCE_BYTES, limits.linkAllowedHosts), pixelateSide, limits);
    }

    public static Prepared prepare(byte[] source, int pixelateSide, ImageLimits limits) throws IOException {
        final ImageFormat.Info info = ImageFormat.inspect(source);
        if (info == null || ImageFormat.ANIMATION.equals(info.format)) throw new Problem("not_an_image");
        if (!ImageFormat.withinSource(info)) throw new Problem("too_many_pixels", info.width, info.height);
        final Prepared prepared = info.animated() ? prepareAnimation(source, info, pixelateSide, limits)
            : prepareStill(source, info, pixelateSide, limits);
        prepared.sourceWidth = info.width;
        prepared.sourceHeight = info.height;
        prepared.sourceFrames = Math.max(1, info.frames);
        prepared.nearest = pixelateSide > 0 || prepared.pixelArt
            || Math.max(prepared.width, prepared.height) <= SMALL_SIDE;
        prepared.hash = ImageHash.of(prepared.image);
        return prepared;
    }

    private static Prepared prepareStill(byte[] source, ImageFormat.Info info, int pixelateSide, ImageLimits limits)
        throws IOException {
        int maxSide = pixelateSide > 0 ? Math.min(pixelateSide, limits.maxStaticSide) : limits.maxStaticSide;
        final BufferedImage decoded = decode(source, info, maxSide);
        int width = decoded.getWidth(), height = decoded.getHeight();
        int[] pixels = decoded.getRGB(0, 0, width, height, null, 0, width);
        final Prepared prepared = new Prepared();
        final int factor = ImageResample.pixelArtFactor(pixels, width, height);
        if (factor > 1) {
            pixels = ImageResample.takeEvery(pixels, width, height, factor);
            width /= factor;
            height /= factor;
            prepared.pixelArt = true;
        }
        for (int attempt = 0;; attempt++) {
            final int[] size = ImageResample.fitSize(width, height, maxSide);
            final int[] shrunk = ImageResample.downscale(pixels, width, height, size[0], size[1]);
            prepared.image = ImageEncoding.encodePng(shrunk, size[0], size[1]);
            prepared.width = size[0];
            prepared.height = size[1];
            if (prepared.image.length <= limits.maxFileBytes()) {
                prepared.thumbnail = ImageEncoding.thumbnail(shrunk, size[0], size[1]);
                return prepared;
            }
            if (attempt >= SHRINK_TRIES) throw new Problem("file_too_large", limits.maxFileMegabytes);
            maxSide = Math.max(1, (int) (Math.max(size[0], size[1]) * SHRINK_STEP));
        }
    }

    private static Prepared prepareAnimation(byte[] source, ImageFormat.Info info, int pixelateSide, ImageLimits limits)
        throws IOException {
        if ((long) info.width * info.height > MAX_GIF_CANVAS_PIXELS)
            throw new Problem("too_many_pixels", info.width, info.height);
        final int maxSide = pixelateSide > 0 ? Math.min(pixelateSide, limits.maxAnimatedSide) : limits.maxAnimatedSide;
        long budget = limits.maxAnimatedPixels;
        for (int attempt = 0;; attempt++) {
            final int[] plan = ImageResample
                .planAnimation(info.width, info.height, info.frames, maxSide, limits.maxFrames, budget);
            final Prepared prepared = buildAnimation(source, info, plan[0], plan[1], plan[2]);
            if (prepared.image.length <= limits.maxFileBytes()) return prepared;
            if (attempt >= SHRINK_TRIES) throw new Problem("file_too_large", limits.maxFileMegabytes);
            budget = (long) (budget * SHRINK_STEP * SHRINK_STEP);
        }
    }

    private static Prepared buildAnimation(byte[] source, ImageFormat.Info info, int width, int height, int keep)
        throws IOException {
        final int[] kept = ImageResample.keptFrames(info.frames, keep);
        final int[] sheet = new int[width * height * kept.length];
        final int[] delays = new int[info.frames];
        final int framePixels = width * height;
        final int[] next = { 0 };
        final int played = GifFrames.play(source, info.width, info.height, info.frames, (index, canvas, delayMs) -> {
            delays[index] = delayMs;
            if (next[0] < kept.length && kept[next[0]] == index) {
                final int[] frame = ImageResample.downscale(canvas, info.width, info.height, width, height);
                System.arraycopy(frame, 0, sheet, next[0] * framePixels, framePixels);
                next[0]++;
            }
        });
        if (next[0] == 0) throw new Problem("not_an_image");
        final int frames = next[0];
        final int[] merged = ImageResample.mergeDelays(Arrays.copyOf(delays, played), Arrays.copyOf(kept, frames));
        final Prepared prepared = new Prepared();
        prepared.width = width;
        prepared.height = height;
        prepared.frames = frames;
        if (frames == 1) {
            prepared.image = ImageEncoding.encodePng(Arrays.copyOf(sheet, framePixels), width, height);
        } else {
            final byte[] png = ImageEncoding
                .encodePng(Arrays.copyOf(sheet, framePixels * frames), width, height * frames);
            prepared.image = ImageFormat.writeAnimation(width, height, merged, png);
        }
        prepared.thumbnail = ImageEncoding.thumbnail(Arrays.copyOf(sheet, framePixels), width, height);
        return prepared;
    }

    // A picture far above the limit is decoded at every n-th pixel, so memory stays near the final size.
    private static BufferedImage decode(byte[] source, ImageFormat.Info info, int maxSide) throws IOException {
        try (ImageInputStream stream = ImageIO.createImageInputStream(new ByteArrayInputStream(source))) {
            final Iterator<ImageReader> readers = stream == null ? null : ImageIO.getImageReaders(stream);
            if (readers == null || !readers.hasNext()) throw new Problem("not_an_image");
            final ImageReader reader = readers.next();
            try {
                reader.setInput(stream, true, true);
                final ImageReadParam param = reader.getDefaultReadParam();
                final int step = Math.max(1, Math.max(info.width, info.height) / (maxSide * OVERSAMPLE));
                if (step > 1) param.setSourceSubsampling(step, step, 0, 0);
                final BufferedImage image = reader.read(0, param);
                if (image == null) throw new Problem("not_an_image");
                return image;
            } finally {
                reader.dispose();
            }
        }
    }

}
