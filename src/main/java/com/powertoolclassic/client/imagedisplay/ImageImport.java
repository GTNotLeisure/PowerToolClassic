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
import java.util.Arrays;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;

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

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;

// Runs on the image worker thread.
public class ImageImport {

    public static final String IMAGES_FOLDER = PowerToolClassic.MODID + "/images";
    public static final List<String> EXTENSIONS = ObjectList.of(".png", ".jpg", ".jpeg", ".gif");
    public static final int[] PIXELATE_SIDES = { 0, 16, 32, 64, 128, 256 };
    public static final int SMALL_SIDE = 128;
    public static final long MAX_SOURCE_BYTES = 32L * 1024 * 1024;
    private static final int OVERSAMPLE = 2, SHRINK_TRIES = 4;
    private static final double SHRINK_STEP = 0.7;
    private static final int CONNECT_TIMEOUT_MS = 5000, READ_TIMEOUT_MS = 10000, MAX_REDIRECTS = 3;
    private static final long DOWNLOAD_DEADLINE_MS = 30_000, LINK_SHRINK_DEADLINE_MS = 30_000;
    private static final int BUFFER_BYTES = 16 * 1024;
    private static final String USER_AGENT = "PowerToolClassic";
    private static final String KEY = "powertoolclassic.image_display.import.";
    // Shrinking gets its own threads, so it never holds up pictures loading in the world. What this player imports does
    // not wait for the links other players placed.
    private static final ExecutorService IMPORTER = Executors
        .newSingleThreadExecutor(threads("PowerToolClassic image import"));
    private static final ExecutorService LINK_IMPORTER = Executors
        .newSingleThreadExecutor(threads("PowerToolClassic image links"));
    // A blocked read cannot be interrupted, so a download that misses its deadline is left behind on its own thread. A
    // site that sends one byte at a time can hold that thread for hours, hence the cap, and hence the separate threads
    // for links other players placed: those can use up their own cap but not this player's.
    private static final int MAX_DOWNLOADS = 8;
    private static final long IDLE_THREAD_MS = 10_000;
    private static final ExecutorService DOWNLOADS = downloads("PowerToolClassic image download");
    private static final ExecutorService LINK_DOWNLOADS = downloads("PowerToolClassic image link download");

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

    // What a download holds on to, so one that is left behind at its deadline can be freed of it.
    private static class Transfer {

        private final AtomicReference<HttpURLConnection> unanswered = new AtomicReference<>();
        private final AtomicReference<ByteArrayOutputStream> received = new AtomicReference<>(
            new ByteArrayOutputStream());

        private ByteArrayOutputStream received() throws Problem {
            final ByteArrayOutputStream out = received.get();
            if (out == null) throw new Problem("timed_out");
            return out;
        }

        // A method of its own, so the blocked read does not keep the bytes on its stack.
        private void append(byte[] data, int length, long maxBytes) throws Problem {
            final ByteArrayOutputStream out = received();
            if (out.size() + length > maxBytes) throw new Problem("source_too_large", maxBytes >> 20);
            out.write(data, 0, length);
        }
    }

    private ImageImport() {}

    private static ThreadFactory threads(String name) {
        return new ThreadFactoryBuilder().setNameFormat(name)
            .setDaemon(true)
            .setPriority(Thread.MIN_PRIORITY)
            .build();
    }

    private static ExecutorService downloads(String name) {
        return new ThreadPoolExecutor(
            0,
            MAX_DOWNLOADS,
            IDLE_THREAD_MS,
            TimeUnit.MILLISECONDS,
            new SynchronousQueue<>(),
            threads(name));
    }

    public static void submit(Runnable task) {
        submit(IMPORTER, task);
    }

    public static void submitLink(Runnable task) {
        submit(LINK_IMPORTER, task);
    }

    private static void submit(ExecutorService importer, Runnable task) {
        try {
            importer.execute(task);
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
        final List<File> sorted = new ObjectArrayList<>(files);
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

    public static byte[] download(String address, long maxBytes, List<String> allowedHosts, boolean ownImport)
        throws IOException {
        return download(address, maxBytes, allowedHosts, DOWNLOAD_DEADLINE_MS, ownImport);
    }

    public static byte[] download(String address, long maxBytes, List<String> allowedHosts, long timeLimitMs,
        boolean ownImport) throws IOException {
        final long deadline = System.currentTimeMillis() + timeLimitMs;
        final Transfer transfer = new Transfer();
        try {
            return (ownImport ? DOWNLOADS : LINK_DOWNLOADS)
                .submit(() -> fetch(address, maxBytes, allowedHosts, deadline, transfer))
                .get(timeLimitMs, TimeUnit.MILLISECONDS);
        } catch (RejectedExecutionException e) {
            throw new Problem("too_many_downloads");
        } catch (TimeoutException | InterruptedException e) {
            transfer.received.set(null);
            // Once the answer has begun, disconnecting waits for the blocked read and would block this thread as well.
            final HttpURLConnection connection = transfer.unanswered.getAndSet(null);
            if (connection != null) connection.disconnect();
            throw new Problem("timed_out");
        } catch (ExecutionException e) {
            if (e.getCause() instanceof IOException problem) throw problem;
            throw new IOException(e.getCause());
        }
    }

    // Redirects are followed by hand so each hop is checked for http or https again.
    private static byte[] fetch(String address, long maxBytes, List<String> allowedHosts, long deadline,
        Transfer transfer) throws IOException {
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
                transfer.unanswered.set(connection);
                if (System.currentTimeMillis() > deadline) throw new Problem("timed_out");
                final int code = connection.getResponseCode();
                transfer.unanswered.set(null);
                if (code >= HttpURLConnection.HTTP_MULT_CHOICE && code < HttpURLConnection.HTTP_BAD_REQUEST) {
                    final String location = connection.getHeaderField("Location");
                    if (location == null || redirects >= MAX_REDIRECTS) throw new Problem("too_many_redirects");
                    url = new URL(url, location);
                    continue;
                }
                if (code != HttpURLConnection.HTTP_OK) throw new Problem("http_error", code);
                if (connection.getContentLengthLong() > maxBytes) throw new Problem("source_too_large", maxBytes >> 20);
                return readCapped(connection.getInputStream(), maxBytes, deadline, transfer);
            } finally {
                connection.disconnect();
            }
        }
    }

    private static byte[] readCapped(InputStream stream, long maxBytes, long deadline, Transfer transfer)
        throws IOException {
        try (InputStream in = stream) {
            final byte[] buffer = new byte[BUFFER_BYTES];
            int read;
            while ((read = in.read(buffer)) > 0) {
                if (System.currentTimeMillis() > deadline) throw new Problem("timed_out");
                transfer.append(buffer, read, maxBytes);
            }
            return transfer.received()
                .toByteArray();
        }
    }

    public static Prepared prepareLink(String url, int pixelateSide, boolean ownImport) throws IOException {
        final ImageLimits limits = ImageLimits.forLinks();
        final byte[] source = download(url, MAX_SOURCE_BYTES, limits.linkAllowedHosts, ownImport);
        return prepare(source, pixelateSide, limits, System.currentTimeMillis() + LINK_SHRINK_DEADLINE_MS);
    }

    public static Prepared prepare(byte[] source, int pixelateSide, ImageLimits limits) throws IOException {
        return prepare(source, pixelateSide, limits, Long.MAX_VALUE);
    }

    public static Prepared prepare(byte[] source, int pixelateSide, ImageLimits limits, long deadline)
        throws IOException {
        final ImageFormat.Info info = ImageFormat.inspect(source);
        if (info == null || ImageFormat.ANIMATION.equals(info.format)) throw new Problem("not_an_image");
        if (!ImageFormat.withinSource(info)) throw new Problem("too_many_pixels", info.width, info.height);
        final Prepared prepared = info.animated() ? prepareAnimation(source, info, pixelateSide, limits, deadline)
            : prepareStill(source, pixelateSide, limits);
        prepared.sourceWidth = info.width;
        prepared.sourceHeight = info.height;
        prepared.sourceFrames = Math.max(1, info.frames);
        prepared.nearest = pixelateSide > 0 || prepared.pixelArt
            || Math.max(prepared.width, prepared.height) <= SMALL_SIDE;
        prepared.hash = ImageHash.of(prepared.image);
        return prepared;
    }

    private static Prepared prepareStill(byte[] source, int pixelateSide, ImageLimits limits) throws IOException {
        int maxSide = pixelateSide > 0 ? Math.min(pixelateSide, limits.maxStaticSide) : limits.maxStaticSide;
        final BufferedImage decoded = decode(source, maxSide);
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

    private static Prepared prepareAnimation(byte[] source, ImageFormat.Info info, int pixelateSide, ImageLimits limits,
        long deadline) throws IOException {
        if ((long) info.width * info.height > ImageFormat.MAX_GIF_CANVAS_PIXELS)
            throw new Problem("too_many_pixels", info.width, info.height);
        final int maxSide = pixelateSide > 0 ? Math.min(pixelateSide, limits.maxAnimatedSide) : limits.maxAnimatedSide;
        long budget = limits.maxAnimatedPixels;
        for (int attempt = 0;; attempt++) {
            final int[] plan = ImageResample
                .planAnimation(info.width, info.height, info.frames, maxSide, limits.maxFrames, budget);
            final Prepared prepared = buildAnimation(source, info, plan[0], plan[1], plan[2], deadline);
            if (prepared.image.length <= limits.maxFileBytes()) return prepared;
            if (attempt >= SHRINK_TRIES) throw new Problem("file_too_large", limits.maxFileMegabytes);
            budget = (long) (budget * SHRINK_STEP * SHRINK_STEP);
        }
    }

    private static Prepared buildAnimation(byte[] source, ImageFormat.Info info, int width, int height, int keep,
        long deadline) throws IOException {
        final int[] kept = ImageResample.keptFrames(info.frames, keep);
        final int[] sheet = new int[width * height * kept.length];
        final int[] delays = new int[info.frames];
        final int framePixels = width * height;
        final int[] next = { 0 };
        final int played = GifFrames.play(source, info.width, info.height, info.frames, (index, canvas, delayMs) -> {
            if (System.currentTimeMillis() > deadline) throw new Problem("too_slow");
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

    // The reader makes room for the whole frame, and a crafted GIF can hold frames that ImageFormat.scanGif never saw.
    public static void checkFrame(ImageReader reader, int index, long maxPixels) throws IOException {
        final int width = reader.getWidth(index), height = reader.getHeight(index);
        if ((long) width * height > maxPixels) throw new Problem("too_many_pixels", width, height);
    }

    // A picture far above the limit is decoded at every n-th pixel, so memory stays near the final size.
    private static BufferedImage decode(byte[] source, int maxSide) throws IOException {
        try (ImageInputStream stream = ImageIO.createImageInputStream(new ByteArrayInputStream(source))) {
            final Iterator<ImageReader> readers = stream == null ? null : ImageIO.getImageReaders(stream);
            if (readers == null || !readers.hasNext()) throw new Problem("not_an_image");
            final ImageReader reader = readers.next();
            try {
                reader.setInput(stream, true, true);
                checkFrame(reader, 0, ImageFormat.MAX_SOURCE_PIXELS);
                final ImageReadParam param = reader.getDefaultReadParam();
                final int longest = Math.max(reader.getWidth(0), reader.getHeight(0));
                final int step = Math.max(1, longest / (maxSide * OVERSAMPLE));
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
