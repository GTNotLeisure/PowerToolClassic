package com.powertoolclassic.client.imagedisplay;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicLong;

import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.WorldEvent;

import org.lwjgl.opengl.GL11;

import com.google.common.util.concurrent.ThreadFactoryBuilder;
import com.powertoolclassic.PowerToolClassic;
import com.powertoolclassic.client.panel.OffscreenCanvas;
import com.powertoolclassic.client.panel.VideoBudget;
import com.powertoolclassic.imagedisplay.ImageAssembly;
import com.powertoolclassic.imagedisplay.ImageDisplayConfig;
import com.powertoolclassic.imagedisplay.ImageDisplays;
import com.powertoolclassic.imagedisplay.ImageEncoding;
import com.powertoolclassic.imagedisplay.ImageFormat;
import com.powertoolclassic.imagedisplay.ImageHash;
import com.powertoolclassic.imagedisplay.ImageLinks;
import com.powertoolclassic.imagedisplay.ImageParts;
import com.powertoolclassic.imagedisplay.ImageResample;
import com.powertoolclassic.imagedisplay.PacketImageData;
import com.powertoolclassic.imagedisplay.PacketImageRequest;
import com.powertoolclassic.network.PowerToolClassicNetwork;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.network.FMLNetworkEvent;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;

// Pictures come from memory, then the disk cache, then the server or their link. Cache files are read, written and
// decoded on one background thread; textures are filled on the render thread a slice per frame. The maps are only
// touched on the client thread.
public class ImageStore {

    public static final int IDLE = 0, LOADING = 1, READY = 2, FAILED = 3;

    private static final long FULL_RELEASE_MS = 30_000, THUMBNAIL_RELEASE_MS = 300_000;
    private static final long RETRY_MS = 30_000, NO_ROOM_RETRY_MS = 5_000, REMOVED_FORGET_MS = 60_000;
    // A transfer only times out once the server has started it; a request still waiting in the server's queue gets
    // much longer.
    private static final long STALLED_MS = 60_000, QUEUED_MS = 600_000;
    private static final long LINK_RETRY_MS = 30_000, MAX_LINK_RETRY_MS = 600_000;
    private static final long THUMBNAIL_MEMORY_BYTES = 16L * 1024 * 1024;
    private static final int SWEEP_TICKS = 20;
    // The server silently drops requests past 128 per player, so the rest wait here until earlier ones are done.
    private static final int MAX_REQUESTED = 32;

    private static final Map<String, Picture> PICTURES = new Object2ObjectOpenHashMap<>();
    private static final Long2ObjectOpenHashMap<Picture> LINKED = new Long2ObjectOpenHashMap<>();
    // Links downloaded since this player joined; a cached picture of any other link may be out of date.
    private static final ObjectOpenHashSet<String> CHECKED_LINKS = new ObjectOpenHashSet<>();
    private static final Map<String, Download> DOWNLOADS = new Object2ObjectLinkedOpenHashMap<>();
    private static final ConcurrentLinkedQueue<Level> DECODED = new ConcurrentLinkedQueue<>();
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(
        new ThreadFactoryBuilder().setNameFormat("PowerToolClassic image loader")
            .setDaemon(true)
            .setPriority(Thread.MIN_PRIORITY)
            .build());
    public static final VideoBudget BUDGET = new VideoBudget(
        () -> ImageDisplayConfig.megabytes(ImageDisplayConfig.videoMemoryMegabytes));
    public static final VideoBudget THUMBNAIL_BUDGET = new VideoBudget(() -> THUMBNAIL_MEMORY_BYTES);
    private static final ImageStore INSTANCE = new ImageStore();

    private static final AtomicLong WAITING_BYTES = new AtomicLong();
    private static int ticks;

    public static class Picture {

        public final String key, url;
        public final int pixelateSide;
        public final Level full, thumbnail;
        public long removedAt;
        public boolean confirmed, checking, fetching, fetched;
        // Set once the picture is dropped, so a link still waiting for its turn is not downloaded for nothing.
        private volatile boolean released;
        public long linkFailedAt, linkRetryAt, linkRetryMs = LINK_RETRY_MS;

        private Picture(String key, String url, int pixelateSide) {
            this.key = key;
            this.url = url;
            this.pixelateSide = pixelateSide;
            full = new Level(this, ImageParts.FULL);
            thumbnail = new Level(this, ImageParts.THUMBNAIL);
            confirmed = url != null;
        }

        public boolean removed() {
            return removedAt != 0;
        }

        public boolean linkFailed() {
            return url != null && linkFailedAt != 0;
        }

        private boolean awaitsLink() {
            return full.awaitsLink || thumbnail.awaitsLink;
        }
    }

    public static class Level implements VideoBudget.Entry {

        public final Picture picture;
        public final int part;
        public volatile int state = IDLE;
        public int width, height;
        public int[] textures = new int[0];
        public int[] delaysMs = new int[0];
        public int totalMs;
        public boolean translucent, mipmapped;
        public int magFilter = -1;
        public float lodBias;
        public long lastDrawn;
        // Not in the disk cache, so it is loaded once the link has been downloaded.
        private boolean awaitsLink;
        public volatile long failedAt, retryMs = RETRY_MS;
        // Video memory a decoded picture found no room for; it is decoded again only once that much can be had.
        private volatile long missingBytes;
        // Decoded frames waiting for upload, and how far the upload got; only the render thread uploads.
        public volatile int[][] pending;
        public int uploadedFrames, uploadedRows;

        private Level(Picture picture, int part) {
            this.picture = picture;
            this.part = part;
        }

        public boolean ready() {
            return state == READY;
        }

        public VideoBudget budget() {
            return part == ImageParts.THUMBNAIL ? THUMBNAIL_BUDGET : BUDGET;
        }

        public boolean bind() {
            if (state != READY || textures.length == 0) return false;
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, textures[frameAt(Minecraft.getSystemTime())]);
            return true;
        }

        private int frameAt(long now) {
            if (textures.length == 1 || totalMs <= 0) return 0;
            long time = now % totalMs;
            for (int i = 0; i < delaysMs.length; i++) {
                time -= delaysMs[i];
                if (time < 0) return i;
            }
            return 0;
        }

        public void fail(long retry) {
            failedAt = Minecraft.getSystemTime();
            retryMs = retry;
            missingBytes = 0;
            state = FAILED;
        }

        public void waitForRoom(long bytes) {
            fail(NO_ROOM_RETRY_MS);
            missingBytes = bytes;
        }

        @Override
        public long lastUsed() {
            return lastDrawn;
        }

        @Override
        public void free() {
            freeLevel(this);
        }
    }

    private static class Download {

        private final Level level;
        private boolean requested;
        private long requestedAt;
        private ImageAssembly assembly;
        private long lastData;

        private Download(Level level) {
            this.level = level;
        }
    }

    private ImageStore() {}

    public static void register() {
        FMLCommonHandler.instance()
            .bus()
            .register(INSTANCE);
        MinecraftForge.EVENT_BUS.register(INSTANCE);
    }

    public static void submit(Runnable task) {
        try {
            WORKER.execute(task);
        } catch (RejectedExecutionException e) {
            PowerToolClassic.LOG.warn("The image loader refused a task", e);
        }
    }

    public static Picture stored(String hash) {
        return PICTURES.computeIfAbsent(hash, key -> new Picture(key, null, 0));
    }

    // The cache key is a SHA-256, too slow to work out for every display every frame, so pictures are also kept by
    // link id. The id table is cleared whenever the pictures are.
    public static Picture linked(int linkId, String url, int pixelateSide) {
        final long id = (long) linkId << Integer.SIZE | pixelateSide;
        final Picture known = LINKED.get(id);
        if (known != null) return known;
        final Picture picture = PICTURES
            .computeIfAbsent(ImageLinks.cacheKey(url, pixelateSide), key -> new Picture(key, url, pixelateSide));
        LINKED.put(id, picture);
        return picture;
    }

    public static Level use(Picture picture, boolean full) {
        final Level level = full ? picture.full : picture.thumbnail;
        level.lastDrawn = Minecraft.getSystemTime();
        if (level.state != IDLE || picture.removed()) return level;
        if (!picture.confirmed) {
            confirm(picture);
            return level;
        }
        load(level);
        return level;
    }

    // A cached copy of a server image is shown only after the server says it still has it, so deleted images do
    // not come back from the cache.
    private static void confirm(Picture picture) {
        if (picture.checking) return;
        picture.checking = true;
        PowerToolClassicNetwork.CHANNEL.sendToServer(new PacketImageRequest(picture.key, PacketImageRequest.CHECK));
    }

    public static void confirmed(String hash) {
        final Picture picture = PICTURES.get(hash);
        if (picture == null) return;
        picture.confirmed = true;
        picture.checking = false;
    }

    private static void load(Level level) {
        level.state = LOADING;
        final File file = ImageDiskCache.file(level.picture.key, level.part);
        submit(() -> {
            if (file != null && file.isFile()) {
                try {
                    final byte[] data = Files.readAllBytes(file.toPath());
                    file.setLastModified(System.currentTimeMillis());
                    if (accepts(level, data)) {
                        if (decode(level, data)) return;
                        // A cached server image matches its hash, so the server would only send the same bytes again.
                        // Nothing vouches for a thumbnail, so that one is asked for again.
                        if (level.picture.url == null && level.part == ImageParts.FULL) {
                            level.fail(RETRY_MS);
                            return;
                        }
                    }
                    ImageDiskCache.delete(file);
                } catch (IOException e) {
                    PowerToolClassic.LOG.warn("Could not read the cached image {}", file, e);
                }
            }
            Minecraft.getMinecraft()
                .func_152344_a(() -> fetch(level));
        });
    }

    private static boolean accepts(Level level, byte[] data) {
        if (level.part == ImageParts.THUMBNAIL) return ImageFormat.isThumbnail(ImageFormat.inspect(data), data.length);
        return level.picture.url != null || ImageHash.of(data)
            .equals(level.picture.key);
    }

    private static void fetch(Level level) {
        final Picture picture = level.picture;
        if (PICTURES.get(picture.key) != picture || level.state != LOADING) return;
        if (picture.url != null) fetchLink(level);
        else requestDownload(level);
    }

    private static void requestDownload(Level level) {
        DOWNLOADS.putIfAbsent(level.picture.key + level.part, new Download(level));
    }

    private static void sendRequests() {
        int free = MAX_REQUESTED;
        for (Download download : DOWNLOADS.values()) {
            if (download.requested) free--;
        }
        sendRequests(ImageParts.FULL, sendRequests(ImageParts.THUMBNAIL, free));
    }

    private static int sendRequests(int part, int free) {
        for (Download download : DOWNLOADS.values()) {
            if (free <= 0) return 0;
            final Level level = download.level;
            if (download.requested || level.part != part) continue;
            download.requested = true;
            download.requestedAt = Minecraft.getSystemTime();
            PowerToolClassicNetwork.CHANNEL.sendToServer(new PacketImageRequest(level.picture.key, part));
            free--;
        }
        return free;
    }

    // A link is downloaded and shrunk on the import thread; the result is cached like a server image, and both levels
    // then load from the cache.
    private static void fetchLink(Level level) {
        final Picture picture = level.picture;
        level.awaitsLink = true;
        if (picture.fetching) return;
        final long now = Minecraft.getSystemTime();
        if (picture.linkFailedAt != 0 && now < picture.linkRetryAt) {
            stopWaiting(level, picture.linkRetryAt - now);
            return;
        }
        if (picture.fetched) {
            linkFailed(picture);
            return;
        }
        download(picture);
    }

    // The cached picture of a link is shown at once, but the site may have changed it, so it is downloaded again once
    // after joining. One at a time and only while no other link loads, so this never holds up new pictures.
    private static void refreshNextLink(long now) {
        Picture next = null;
        for (Picture picture : PICTURES.values()) {
            if (picture.fetching) return;
            if (next == null && picture.url != null
                && (picture.full.ready() || picture.thumbnail.ready())
                && now - picture.thumbnail.lastDrawn < VideoBudget.IN_USE_MS
                && !CHECKED_LINKS.contains(picture.key)) next = picture;
        }
        if (next != null) download(next);
    }

    private static void download(Picture picture) {
        picture.fetching = true;
        ImageImport.submitLink(() -> {
            if (picture.released) return;
            boolean ok = false;
            try {
                final ImageImport.Prepared prepared = ImageImport.prepareLink(picture.url, picture.pixelateSide, false);
                submit(() -> {
                    final boolean changed = differs(picture.key, prepared), stored = store(picture.key, prepared);
                    Minecraft.getMinecraft()
                        .func_152344_a(() -> {
                            if (!downloadEnded(picture)) return;
                            picture.fetched = picture.awaitsLink();
                            cached(picture, stored, changed);
                        });
                });
                ok = true;
            } catch (IOException | RuntimeException | OutOfMemoryError e) {
                PowerToolClassic.LOG.info("Could not load the image link {}: {}", picture.url, e.getMessage());
            }
            if (!ok) Minecraft.getMinecraft()
                .func_152344_a(() -> { if (downloadEnded(picture) && picture.awaitsLink()) linkFailed(picture); });
        });
    }

    // False when the picture was dropped meanwhile. One loaded anew since may still show the old file, so its link is
    // not counted as checked.
    private static boolean downloadEnded(Picture picture) {
        picture.fetching = false;
        if (PICTURES.get(picture.key) != picture) return false;
        CHECKED_LINKS.add(picture.key);
        return true;
    }

    private static boolean differs(String key, ImageImport.Prepared prepared) {
        return ImageDiskCache.differs(ImageDiskCache.file(key, ImageParts.FULL), prepared.image)
            || ImageDiskCache.differs(ImageDiskCache.file(key, ImageParts.THUMBNAIL), prepared.thumbnail);
    }

    private static boolean store(String key, ImageImport.Prepared prepared) {
        final boolean image = ImageDiskCache.write(ImageDiskCache.file(key, ImageParts.FULL), prepared.image);
        return ImageDiskCache.write(ImageDiskCache.file(key, ImageParts.THUMBNAIL), prepared.thumbnail) && image;
    }

    // A picture the cache cannot keep has to be downloaded again, so its retries go on getting further apart.
    private static void cached(Picture picture, boolean stored, boolean changed) {
        if (stored && changed) {
            // Its levels may be decoding the old file right now. The next frame starts anew with the new one.
            drop(picture);
            LINKED.values()
                .removeIf(linked -> linked == picture);
            return;
        }
        picture.linkFailedAt = 0;
        if (stored) picture.linkRetryMs = LINK_RETRY_MS;
        reload(picture.full);
        reload(picture.thumbnail);
    }

    private static void reload(Level level) {
        if (level.state == FAILED || level.awaitsLink && level.state == LOADING) level.state = IDLE;
        level.awaitsLink = false;
    }

    // A level that is shown or still being read from the cache does not need the link, so it stays.
    private static void linkFailed(Picture picture) {
        picture.linkFailedAt = Minecraft.getSystemTime();
        picture.linkRetryAt = picture.linkFailedAt + picture.linkRetryMs;
        stopWaiting(picture.full, picture.linkRetryMs);
        stopWaiting(picture.thumbnail, picture.linkRetryMs);
        picture.fetched = false;
        picture.linkRetryMs = Math.min(MAX_LINK_RETRY_MS, picture.linkRetryMs * 2);
    }

    private static void stopWaiting(Level level, long retryMs) {
        if (level.awaitsLink && level.state == LOADING) level.fail(retryMs);
        level.awaitsLink = false;
    }

    public static void receive(PacketImageData message) {
        final Download download = DOWNLOADS.get(message.hash + message.part);
        if (download == null) return;
        download.lastData = Minecraft.getSystemTime();
        if (download.assembly == null) {
            if (message.total <= 0 || message.total > PacketImageData.MAX_TOTAL_BYTES) {
                failDownload(download);
                return;
            }
            download.assembly = new ImageAssembly(message.total);
        }
        if (download.assembly.total != message.total || !download.assembly.accept(message.offset, message.data)) {
            failDownload(download);
            return;
        }
        if (!download.assembly.complete()) return;
        DOWNLOADS.remove(message.hash + message.part);
        final Level level = download.level;
        final byte[] data = download.assembly.data();
        submit(() -> {
            if (!accepts(level, data)) {
                level.fail(RETRY_MS);
                return;
            }
            ImageDiskCache.write(ImageDiskCache.file(level.picture.key, level.part), data);
            if (!decode(level, data)) level.fail(RETRY_MS);
        });
    }

    private static void failDownload(Download download) {
        DOWNLOADS.remove(download.level.picture.key + download.level.part);
        download.level.fail(RETRY_MS);
    }

    public static void removed(String hash) {
        final Picture picture = PICTURES.get(hash);
        if (picture != null) {
            picture.removedAt = Minecraft.getSystemTime();
            picture.confirmed = false;
            picture.checking = false;
            freeLevel(picture.full);
            freeLevel(picture.thumbnail);
        }
        DOWNLOADS.remove(hash + ImageParts.FULL);
        DOWNLOADS.remove(hash + ImageParts.THUMBNAIL);
        final File image = ImageDiskCache.file(hash, ImageParts.FULL),
            thumbnail = ImageDiskCache.file(hash, ImageParts.THUMBNAIL);
        submit(() -> {
            ImageDiskCache.delete(image);
            ImageDiskCache.delete(thumbnail);
        });
    }

    // Saves a picture this player prepared under its cache key, so it is not downloaded back. Displays that failed to
    // show it try again at once.
    public static void cacheOwn(String key, ImageImport.Prepared prepared) {
        submit(() -> {
            final boolean changed = differs(key, prepared);
            if (!store(key, prepared)) return;
            Minecraft.getMinecraft()
                .func_152344_a(() -> {
                    CHECKED_LINKS.add(key);
                    final Picture picture = PICTURES.get(key);
                    if (picture != null) cached(picture, true, changed);
                });
        });
    }

    // False means the bytes are no picture; running out of memory says nothing about them.
    private static boolean decode(Level level, byte[] data) {
        try {
            final ImageEncoding.Decoded decoded = ImageEncoding.decodeStored(data);
            if (decoded == null) return false;
            boolean translucent = false;
            for (int[] frame : decoded.frames) {
                boolean clear = false;
                for (int pixel : frame) {
                    final int alpha = pixel >>> 24;
                    if (alpha != 0xFF) clear = true;
                    if (alpha != 0 && alpha != 0xFF) translucent = true;
                }
                if (clear) ImageResample.bleedEdges(frame, decoded.width, decoded.height);
            }
            level.width = decoded.width;
            level.height = decoded.height;
            level.translucent = translucent;
            level.delaysMs = decoded.delaysMs;
            int total = 0;
            for (int delay : decoded.delaysMs) total += delay;
            level.totalMs = total;
            level.pending = decoded.frames;
            WAITING_BYTES.addAndGet((long) decoded.width * decoded.height * decoded.frames.length * Integer.BYTES);
            DECODED.add(level);
            return true;
        } catch (IOException | RuntimeException e) {
            PowerToolClassic.LOG.warn("Could not decode the image {}", level.picture.key, e);
            return false;
        } catch (OutOfMemoryError e) {
            PowerToolClassic.LOG.warn("Not enough memory to decode the image {}", level.picture.key);
            level.fail(RETRY_MS);
            return true;
        }
    }

    @SubscribeEvent
    public void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        Level decoded;
        while ((decoded = DECODED.poll()) != null) {
            if (PICTURES.get(decoded.picture.key) != decoded.picture || decoded.state != LOADING) {
                dropPending(decoded);
            } else if (Math.max(decoded.width, decoded.height) > OffscreenCanvas.maxTextureSize()) {
                dropPending(decoded);
                decoded.fail(RETRY_MS);
            } else {
                ImageTextures.queue(decoded);
            }
        }
        ImageTextures.upload();
    }

    public static void dropPending(Level level) {
        final int[][] pending = level.pending;
        if (pending == null) return;
        level.pending = null;
        WAITING_BYTES.addAndGet(-(long) level.width * level.height * pending.length * Integer.BYTES);
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (!DOWNLOADS.isEmpty()) sendRequests();
        if (++ticks < SWEEP_TICKS) return;
        ticks = 0;
        final long now = Minecraft.getSystemTime();
        DOWNLOADS.values()
            .removeIf(download -> {
                if (!download.requested) return false;
                final boolean stale = download.lastData > 0 ? now - download.lastData > STALLED_MS
                    : now - download.requestedAt > QUEUED_MS;
                if (stale) download.level.fail(RETRY_MS);
                return stale;
            });
        PICTURES.values()
            .removeIf(picture -> {
                if (picture.removed() && now - picture.removedAt > REMOVED_FORGET_MS) picture.removedAt = 0;
                sweep(picture.full, now, FULL_RELEASE_MS);
                sweep(picture.thumbnail, now, THUMBNAIL_RELEASE_MS);
                return !picture.removed() && !picture.fetching
                    && !picture.checking
                    && picture.full.state == IDLE
                    && picture.thumbnail.state == IDLE
                    && picture.url == null;
            });
        refreshNextLink(now);
    }

    private static void sweep(Level level, long now, long releaseMs) {
        if (level.state == FAILED) {
            final boolean wait = level.missingBytes > 0 && now - level.lastDrawn <= releaseMs
                && !level.budget()
                    .canMakeRoom(level.missingBytes, now);
            if (!wait && now - level.failedAt > level.retryMs) level.state = IDLE;
        } else if (level.state == READY && now - level.lastDrawn > releaseMs) freeLevel(level);
    }

    private static void freeLevel(Level level) {
        dropPending(level);
        ImageTextures.delete(level);
        level.uploadedFrames = level.uploadedRows = 0;
        level.budget()
            .remove(level);
        level.awaitsLink = false;
        if (level.state != FAILED) level.state = IDLE;
    }

    @SubscribeEvent
    public void onDebugText(RenderGameOverlayEvent.Text event) {
        if (!Minecraft.getMinecraft().gameSettings.showDebugInfo || PICTURES.isEmpty()) return;
        event.left.add(
            String.format(
                Locale.ROOT,
                "PTC images: %d loaded, %.1f MB video (+%.1f MB thumbnails), %.1f MB waiting, %d downloading",
                BUDGET.count() + THUMBNAIL_BUDGET.count(),
                BUDGET.usedBytes / (double) ImageDisplays.BYTES_PER_MEGABYTE,
                THUMBNAIL_BUDGET.usedBytes / (double) ImageDisplays.BYTES_PER_MEGABYTE,
                WAITING_BYTES.get() / (double) ImageDisplays.BYTES_PER_MEGABYTE,
                DOWNLOADS.size()));
    }

    @SubscribeEvent
    public void onJoin(FMLNetworkEvent.ClientConnectedToServerEvent event) {
        Minecraft.getMinecraft()
            .func_152344_a(CHECKED_LINKS::clear);
    }

    @SubscribeEvent
    public void onWorldUnload(WorldEvent.Unload event) {
        if (!event.world.isRemote) return;
        releaseAll();
        ImageLinkTable.clear();
    }

    public static void releaseLink(int linkId) {
        final List<Picture> pictures = new ObjectArrayList<>();
        LINKED.long2ObjectEntrySet()
            .removeIf(entry -> {
                if (entry.getLongKey() >>> Integer.SIZE != linkId) return false;
                pictures.add(entry.getValue());
                return true;
            });
        for (Picture picture : pictures) drop(picture);
        LINKED.values()
            .removeIf(pictures::contains);
    }

    private static void drop(Picture picture) {
        picture.released = true;
        freeLevel(picture.full);
        freeLevel(picture.thumbnail);
        PICTURES.remove(picture.key);
        DOWNLOADS.remove(picture.key + ImageParts.FULL);
        DOWNLOADS.remove(picture.key + ImageParts.THUMBNAIL);
    }

    public static void releaseAll() {
        for (Picture picture : PICTURES.values()) {
            picture.released = true;
            freeLevel(picture.full);
            freeLevel(picture.thumbnail);
        }
        PICTURES.clear();
        LINKED.clear();
        DOWNLOADS.clear();
        ImageTextures.clear();
    }
}
