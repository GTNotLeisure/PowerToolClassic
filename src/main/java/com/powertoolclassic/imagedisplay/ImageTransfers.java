package com.powertoolclassic.imagedisplay;

import java.util.List;
import java.util.UUID;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;

import com.gtnewhorizon.gtnhlib.util.ServerPlayerUtils;
import com.powertoolclassic.network.PowerToolClassicNetwork;
import com.powertoolclassic.permission.EditPermission;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent.PlayerLoggedInEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent.PlayerLoggedOutEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ReferenceLinkedOpenHashSet;

// Server side of uploads and downloads; runs on the server thread. Stored files are read only when a transfer
// reaches the front of a queue, and all reads held at once stay under a fixed size.
public class ImageTransfers {

    public static final long MAX_HELD_BYTES = 64L * 1024 * 1024;
    private static final int UPLOAD_TIMEOUT_TICKS = 600, OFFER_INTERVAL_TICKS = 20;
    private static final int MAX_QUEUED_PER_PLAYER = 128;

    private static final Object2ObjectOpenHashMap<UUID, Upload> UPLOADS = new Object2ObjectOpenHashMap<>();
    private static final Object2LongOpenHashMap<UUID> LAST_OFFER = new Object2LongOpenHashMap<>();
    private static final Object2ObjectLinkedOpenHashMap<UUID, Queue> QUEUES = new Object2ObjectLinkedOpenHashMap<>();
    private static final Object2ObjectOpenHashMap<String, Shared> SHARED = new Object2ObjectOpenHashMap<>();
    private static final ImageTransfers INSTANCE = new ImageTransfers();

    private static long tick, heldBytes;
    private static int turn;

    private static class Upload {

        private final String hash;
        private final ImageAssembly image;
        private long lastActivity;
        private boolean storing;

        private Upload(String hash, int imageBytes) {
            this.hash = hash;
            image = new ImageAssembly(imageBytes);
        }
    }

    private static class Shared {

        private final String key;
        private final long reserved;
        private byte[] data;
        private boolean loaded;
        private int users;

        private Shared(String key, long reserved) {
            this.key = key;
            this.reserved = reserved;
        }
    }

    private static class Transfer {

        private final String hash;
        private final int part;
        private Shared shared;
        private int offset;

        private Transfer(String hash, int part) {
            this.hash = hash;
            this.part = part;
        }
    }

    // Thumbnails go first, so far displays fill in before any full image is sent.
    private static class Queue {

        private final ReferenceLinkedOpenHashSet<Transfer> thumbnails = new ReferenceLinkedOpenHashSet<>(),
            images = new ReferenceLinkedOpenHashSet<>();

        private ReferenceLinkedOpenHashSet<Transfer> of(int part) {
            return part == ImageParts.THUMBNAIL ? thumbnails : images;
        }

        private Transfer head() {
            return thumbnails.isEmpty() ? images.first() : thumbnails.first();
        }

        private void pop() {
            if (thumbnails.isEmpty()) images.removeFirst();
            else thumbnails.removeFirst();
        }

        private int size() {
            return thumbnails.size() + images.size();
        }
    }

    private ImageTransfers() {}

    public static void register() {
        FMLCommonHandler.instance()
            .bus()
            .register(INSTANCE);
    }

    public static void clear() {
        UPLOADS.clear();
        LAST_OFFER.clear();
        QUEUES.clear();
        SHARED.clear();
        heldBytes = 0;
    }

    private static void send(EntityPlayerMP player, PacketImageStatus message) {
        PowerToolClassicNetwork.CHANNEL.sendTo(message, player);
    }

    public static void offer(EntityPlayerMP player, PacketImageOffer message) {
        final String hash = message.hash;
        if (!ImageStorage.isStarted()) return;
        final UUID id = player.getUniqueID();
        if (tick - LAST_OFFER.getLong(id) < OFFER_INTERVAL_TICKS && LAST_OFFER.containsKey(id)) {
            send(player, PacketImageStatus.refused(hash, new ImageRefusal(ImageRefusal.BUSY)));
            return;
        }
        LAST_OFFER.put(id, tick);
        final ImageRefusal problem = offerProblem(
            ImageStorage.INDEX,
            id,
            EditPermission.isOperator(player),
            hash,
            message.imageBytes);
        if (problem != null) {
            send(player, PacketImageStatus.refused(hash, problem));
            return;
        }
        if (ImageStorage.INDEX.get(hash) != null) {
            send(player, new PacketImageStatus(hash, PacketImageStatus.READY));
            return;
        }
        final Upload upload = new Upload(hash, message.imageBytes);
        upload.lastActivity = tick;
        UPLOADS.put(id, upload);
        send(player, new PacketImageStatus(hash, PacketImageStatus.SEND));
    }

    // Bans are checked even when the image is already stored.
    public static ImageRefusal offerProblem(ImageIndex index, UUID uploader, boolean operator, String hash,
        int imageBytes) {
        if (index.bannedPlayers.contains(uploader)) return new ImageRefusal(ImageRefusal.BANNED_PLAYER);
        if (index.bannedImages.contains(hash)) return new ImageRefusal(ImageRefusal.BANNED_IMAGE);
        if (index.get(hash) != null) return null;
        if (ImageDisplayConfig.MODE_OFF.equals(ImageDisplayConfig.uploadMode))
            return new ImageRefusal(ImageRefusal.DISABLED);
        if (ImageDisplayConfig.MODE_OPS.equals(ImageDisplayConfig.uploadMode) && !operator)
            return new ImageRefusal(ImageRefusal.OPERATORS_ONLY);
        if (imageBytes <= 0) return new ImageRefusal(ImageRefusal.INVALID);
        if (imageBytes > ImageDisplayConfig.maxFileBytes()) return ImageRefusal.fileTooLarge();
        return spaceProblem(index, uploader, imageBytes);
    }

    public static ImageRefusal spaceProblem(ImageIndex index, UUID uploader, long bytes) {
        return spaceProblem(
            index,
            uploader,
            bytes,
            ImageDisplayConfig.megabytes(ImageDisplayConfig.playerQuotaMegabytes),
            ImageDisplayConfig.megabytes(ImageDisplayConfig.serverQuotaMegabytes));
    }

    public static ImageRefusal spaceProblem(ImageIndex index, UUID uploader, long bytes, long playerQuota,
        long serverQuota) {
        if (index.usedBy(uploader) + bytes > playerQuota) return ImageRefusal.quota();
        if (index.totalBytes + bytes > serverQuota) return ImageRefusal.serverFull();
        return null;
    }

    public static void chunk(EntityPlayerMP player, PacketImageChunk message) {
        final UUID id = player.getUniqueID();
        final Upload upload = UPLOADS.get(id);
        if (upload == null || upload.storing || !upload.hash.equals(message.hash)) return;
        upload.lastActivity = tick;
        if (!upload.image.accept(message.offset, message.data)) {
            UPLOADS.remove(id);
            send(player, PacketImageStatus.refused(upload.hash, new ImageRefusal(ImageRefusal.INVALID)));
            return;
        }
        if (!upload.image.complete()) return;
        upload.storing = true;
        final String name = player.getCommandSenderName();
        ImageStorage.store(upload.hash, upload.image.data(), (problem, info, bytes) -> {
            if (UPLOADS.get(id) == upload) UPLOADS.remove(id);
            ImageRefusal result = problem;
            final boolean known = ImageStorage.INDEX.get(upload.hash) != null;
            if (result == null && !known) {
                result = spaceProblem(ImageStorage.INDEX, id, bytes);
                if (result != null) ImageStorage.discard(upload.hash);
            }
            if (result == null && !known) {
                ImageStorage.INDEX.add(upload.hash, id, bytes, info, System.currentTimeMillis());
                ImageStorage.findLoadedDisplays(upload.hash);
                ImageStorage.audit(ImageAudit.UPLOAD, name, id, upload.hash, null);
            }
            final EntityPlayerMP online = findPlayer(id);
            if (online == null) return;
            send(
                online,
                result == null ? new PacketImageStatus(upload.hash, PacketImageStatus.READY)
                    : PacketImageStatus.refused(upload.hash, result));
        });
    }

    public static void request(EntityPlayerMP player, PacketImageRequest message) {
        if (!ImageStorage.isStarted()) return;
        final boolean stored = ImageStorage.INDEX.get(message.hash) != null
            && !ImageStorage.INDEX.bannedImages.contains(message.hash);
        if (!stored || message.part == PacketImageRequest.CHECK) {
            send(
                player,
                new PacketImageStatus(message.hash, stored ? PacketImageStatus.EXISTS : PacketImageStatus.REMOVED));
            return;
        }
        final Queue queue = QUEUES.computeIfAbsent(player.getUniqueID(), id -> new Queue());
        if (queue.size() >= MAX_QUEUED_PER_PLAYER) return;
        for (Transfer queued : queue.of(message.part)) {
            if (queued.hash.equals(message.hash)) return;
        }
        queue.of(message.part)
            .add(new Transfer(message.hash, message.part));
    }

    public static void forget(String hash) {
        for (Queue queue : QUEUES.values()) {
            queue.thumbnails.removeIf(transfer -> dropIf(transfer, hash));
            queue.images.removeIf(transfer -> dropIf(transfer, hash));
        }
    }

    private static boolean dropIf(Transfer transfer, String hash) {
        if (!transfer.hash.equals(hash)) return false;
        finished(transfer);
        return true;
    }

    // A read starts only for the transfer at the front of a queue, and only while the held total has room.
    private static boolean startRead(Transfer transfer) {
        final String key = transfer.hash + transfer.part;
        Shared shared = SHARED.get(key);
        if (shared == null) {
            final ImageIndex.Entry entry = ImageStorage.INDEX.get(transfer.hash);
            final long reserve = entry == null ? 0 : entry.bytes;
            if (heldBytes > 0 && heldBytes + reserve > MAX_HELD_BYTES) return false;
            final Shared loading = new Shared(key, reserve);
            shared = loading;
            SHARED.put(key, loading);
            heldBytes += reserve;
            ImageStorage.read(transfer.hash, transfer.part, bytes -> {
                loading.data = bytes;
                loading.loaded = true;
            });
        }
        shared.users++;
        transfer.shared = shared;
        return true;
    }

    private static void finished(Transfer transfer) {
        final Shared shared = transfer.shared;
        transfer.shared = null;
        if (shared == null || --shared.users > 0) return;
        if (SHARED.remove(shared.key) == shared) heldBytes -= shared.reserved;
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        tick++;
        ImageStorage.tick();
        UPLOADS.values()
            .removeIf(upload -> !upload.storing && tick - upload.lastActivity > UPLOAD_TIMEOUT_TICKS);
        if (!QUEUES.isEmpty()) sendDownloads();
    }

    private static void sendDownloads() {
        long serverBudget = Math.max(1, ImageDisplayConfig.serverSendKilobytes) * ImageDisplays.BYTES_PER_KILOBYTE;
        final long playerLimit = Math.max(1, ImageDisplayConfig.playerSendKilobytes) * ImageDisplays.BYTES_PER_KILOBYTE;
        final List<UUID> players = new ObjectArrayList<>(QUEUES.keySet());
        final int count = players.size();
        turn = (turn + 1) % Math.max(1, count);
        for (int i = 0; i < count && serverBudget > 0; i++) {
            final UUID id = players.get((turn + i) % count);
            final Queue queue = QUEUES.get(id);
            final EntityPlayerMP player = findPlayer(id);
            if (player == null || queue.size() == 0) {
                dropQueue(id);
                continue;
            }
            long budget = Math.min(playerLimit, serverBudget);
            while (budget > 0 && queue.size() > 0) {
                final Transfer transfer = queue.head();
                if (transfer.shared == null && !startRead(transfer)) break;
                if (!transfer.shared.loaded) break;
                final byte[] data = transfer.shared.data;
                if (data == null) {
                    queue.pop();
                    finished(transfer);
                    send(player, new PacketImageStatus(transfer.hash, PacketImageStatus.REMOVED));
                    continue;
                }
                final int length = (int) Math
                    .min(Math.min(PacketImageData.DOWNLOAD_CHUNK_BYTES, budget), data.length - transfer.offset);
                final byte[] chunk = new byte[length];
                System.arraycopy(data, transfer.offset, chunk, 0, length);
                PowerToolClassicNetwork.CHANNEL.sendTo(
                    new PacketImageData(transfer.hash, transfer.part, data.length, transfer.offset, chunk),
                    player);
                transfer.offset += length;
                budget -= length;
                serverBudget -= length;
                if (transfer.offset >= data.length) {
                    queue.pop();
                    finished(transfer);
                }
            }
        }
    }

    private static void dropQueue(UUID id) {
        final Queue queue = QUEUES.remove(id);
        if (queue == null) return;
        for (Transfer transfer : queue.thumbnails) finished(transfer);
        for (Transfer transfer : queue.images) finished(transfer);
    }

    private static EntityPlayerMP findPlayer(UUID id) {
        return MinecraftServer.getServer() == null ? null
            : ServerPlayerUtils.getOnlinePlayers()
                .get(id);
    }

    @SubscribeEvent
    public void onLogin(PlayerLoggedInEvent event) {
        if (event.player instanceof EntityPlayerMP player) ImageLimits.sendTo(player);
    }

    @SubscribeEvent
    public void onLogout(PlayerLoggedOutEvent event) {
        final UUID id = event.player.getUniqueID();
        UPLOADS.remove(id);
        LAST_OFFER.removeLong(id);
        dropQueue(id);
    }
}
