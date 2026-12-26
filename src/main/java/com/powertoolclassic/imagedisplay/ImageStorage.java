package com.powertoolclassic.imagedisplay;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Consumer;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.DimensionManager;

import com.google.common.util.concurrent.ThreadFactoryBuilder;
import com.powertoolclassic.PowerToolClassic;
import com.powertoolclassic.network.PowerToolClassicNetwork;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;

// File work, hashing and the audit log run on one background thread; the index and every callback run on the server
// thread, which drains the finished work each tick.
public class ImageStorage {

    public static final String FOLDER = PowerToolClassic.MODID + "/images", INDEX_FILE = "index.dat",
        BACKUP_SUFFIX = ".bak", BANS_AND_LINKS_FILE = "bans_and_links.dat";
    private static final int SAVE_TICKS = 200, EXPIRE_TICKS = 1200;
    private static final long MS_PER_HOUR = 3_600_000L, STOP_WAIT_SECONDS = 10;
    public static final String LINK_PREFIX = "#";

    public interface StoreDone {

        /** Called on the server thread; problem is a lang key or null when the image was written. */
        void done(ImageRefusal problem, ImageFormat.Info info, long bytes);
    }

    private static class PendingPlace {

        private final String hash;
        private final int linkId;
        private final ImageIndex.Place place;

        private PendingPlace(String hash, int linkId, ImageIndex.Place place) {
            this.hash = hash;
            this.linkId = linkId;
            this.place = place;
        }

        private boolean is(String otherHash, int otherLinkId, ImageIndex.Place otherPlace) {
            return linkId == otherLinkId && Objects.equals(hash, otherHash) && place.equals(otherPlace);
        }
    }

    public static final ImageIndex INDEX = new ImageIndex();
    private static final List<PendingPlace> PENDING = new ObjectArrayList<>();
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(
        new ThreadFactoryBuilder().setNameFormat("PowerToolClassic image storage")
            .setDaemon(true)
            .build());

    private static File folder;
    private static int generation, ticks;
    // Set on the storage thread; the next save then writes everything again.
    private static volatile boolean saveFailed;

    private ImageStorage() {}

    public static boolean isStarted() {
        return folder != null;
    }

    public static void start(MinecraftServer server) {
        generation++;
        load(
            new File(
                server.worldServerForDimension(0)
                    .getSaveHandler()
                    .getWorldDirectory(),
                FOLDER));
        for (PendingPlace pending : PENDING) {
            if (pending.hash == null) INDEX.attachLink(pending.linkId, pending.place);
            else INDEX.attach(pending.hash, pending.place);
        }
        PENDING.clear();
    }

    // The backup misses the last changes and the image files know nothing about bans and links, so both take those from
    // their own file. A lost link id would later be given to another address, and old displays would show that.
    public static void load(File from) {
        folder = from;
        saveFailed = false;
        final boolean hasIndex = read(INDEX_FILE, INDEX::read);
        final boolean hasBackup = !hasIndex && read(INDEX_FILE + BACKUP_SUFFIX, INDEX::read);
        if (!hasIndex && !hasBackup) INDEX.read(new NBTTagCompound());
        read(BANS_AND_LINKS_FILE, root -> INDEX.readNewerBansAndLinks(root, hasIndex));
        for (String hash : INDEX.bannedImages) INDEX.remove(hash);
        if (!hasIndex && !hasBackup) rebuildIndex();
        INDEX.bansOrLinksChanged();
    }

    private static boolean read(String name, Consumer<NBTTagCompound> reader) {
        final File file = new File(folder, name);
        if (!file.isFile()) return false;
        try {
            reader.accept(
                CompressedStreamTools.readCompressed(new ByteArrayInputStream(Files.readAllBytes(file.toPath()))));
            return true;
        } catch (IOException | RuntimeException e) {
            PowerToolClassic.LOG.error("Could not read {}", file, e);
            return false;
        }
    }

    // Without a readable index the stored files are listed again, so images are not lost; uploaders are unknown.
    private static void rebuildIndex() {
        final File[] images = folder.listFiles((dir, name) -> name.endsWith(ImageFiles.IMAGE_SUFFIX));
        if (images == null || images.length == 0) return;
        final long now = System.currentTimeMillis();
        for (File file : images) {
            final String hash = file.getName()
                .substring(
                    0,
                    file.getName()
                        .length() - ImageFiles.IMAGE_SUFFIX.length());
            if (!ImageHash.isValid(hash) || INDEX.bannedImages.contains(hash)) continue;
            try {
                final ImageFormat.Info info = ImageFormat.inspect(Files.readAllBytes(file.toPath()));
                if (info == null) continue;
                INDEX.add(hash, null, file.length() + thumbnailFile(hash).length(), info, now);
            } catch (IOException e) {
                PowerToolClassic.LOG.warn("Could not read the stored image {}", file, e);
            }
        }
        PowerToolClassic.LOG.warn("Rebuilt the image index from {} stored files", INDEX.entries.size());
    }

    public static void stop() {
        if (folder != null) {
            final Future<?> saved = save();
            try {
                if (saved != null) saved.get(STOP_WAIT_SECONDS, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread()
                    .interrupt();
            } catch (ExecutionException | TimeoutException e) {
                PowerToolClassic.LOG.error("Could not save the image index in time", e);
            }
        }
        folder = null;
        generation++;
        PENDING.clear();
        INDEX.read(new NBTTagCompound());
    }

    public static File imageFile(String hash) {
        return new File(folder, hash + ImageFiles.IMAGE_SUFFIX);
    }

    public static File thumbnailFile(String hash) {
        return new File(folder, hash + ImageFiles.THUMBNAIL_SUFFIX);
    }

    public static void attach(String hash, ImageIndex.Place place, EntityPlayer actor) {
        if (!isStarted()) {
            PENDING.add(new PendingPlace(hash, 0, place));
            return;
        }
        if (INDEX.attach(hash, place) && actor != null) audit(ImageAudit.BIND, actor, hash, place);
    }

    public static void detach(String hash, ImageIndex.Place place, EntityPlayer actor) {
        if (!isStarted()) {
            PENDING.removeIf(pending -> pending.is(hash, 0, place));
            return;
        }
        if (INDEX.detach(hash, place, System.currentTimeMillis()) && actor != null)
            audit(ImageAudit.UNBIND, actor, hash, place);
    }

    public static void attachLink(int id, ImageIndex.Place place, EntityPlayer actor) {
        if (!isStarted()) {
            PENDING.add(new PendingPlace(null, id, place));
            return;
        }
        if (INDEX.attachLink(id, place) && actor != null) audit(ImageAudit.BIND, actor, linkText(id), place);
    }

    public static void detachLink(int id, ImageIndex.Place place, EntityPlayer actor) {
        if (!isStarted()) {
            PENDING.removeIf(pending -> pending.is(null, id, place));
            return;
        }
        if (INDEX.detachLink(id, place, System.currentTimeMillis()) && actor != null)
            audit(ImageAudit.UNBIND, actor, linkText(id), place);
    }

    public static String linkText(int id) {
        final ImageIndex.LinkEntry entry = INDEX.link(id);
        return LINK_PREFIX + id + (entry == null ? "" : " " + entry.url);
    }

    public static void banLink(ImageIndex.LinkEntry entry, EntityPlayer actor) {
        entry.banned = true;
        INDEX.bansOrLinksChanged();
        PowerToolClassicNetwork.CHANNEL.sendToAll(PacketImageLinks.table(entry));
        audit(ImageAudit.BAN, actor, linkText(entry.id), null);
    }

    public static boolean unbanLink(ImageIndex.LinkEntry entry, EntityPlayer actor) {
        if (!entry.banned) return false;
        entry.banned = false;
        INDEX.bansOrLinksChanged();
        PowerToolClassicNetwork.CHANNEL.sendToAll(PacketImageLinks.table(entry));
        audit(ImageAudit.UNBAN, actor, linkText(entry.id), null);
        return true;
    }

    private static boolean stillShowsLink(int id, ImageIndex.Place place) {
        final WorldServer world = DimensionManager.getWorld(place.dimension);
        if (world == null || !world.blockExists(place.x, place.y, place.z)) return true;
        final TileEntity tile = world.getTileEntity(place.x, place.y, place.z);
        return tile instanceof TileImageDisplay display && display.linkId == id;
    }

    public static void audit(String action, EntityPlayer actor, String hash, ImageIndex.Place place) {
        audit(action, ImageAudit.nameOf(actor), ImageAudit.idOf(actor), hash, place);
    }

    public static void audit(String action, String name, UUID id, String hash, ImageIndex.Place place) {
        if (!isStarted()) return;
        final String line = ImageAudit.line(System.currentTimeMillis(), action, name, id, hash, place);
        final File target = folder;
        work(() -> {
            try {
                ImageAudit.append(target, line);
            } catch (IOException e) {
                PowerToolClassic.LOG.warn("Could not write the image audit log", e);
            }
        });
    }

    private static Future<?> work(Runnable task) {
        try {
            return WORKER.submit(task);
        } catch (RejectedExecutionException e) {
            PowerToolClassic.LOG.warn("The image storage refused a task", e);
            return null;
        }
    }

    private static void finish(int startedIn, Runnable task) {
        PowerToolClassicNetwork.runOnServerThread(() -> { if (startedIn == generation) task.run(); });
    }

    // The thumbnail is made here from the full image, so near and far always show the same picture.
    public static void store(String hash, byte[] image, StoreDone done) {
        final int startedIn = generation;
        final File target = folder;
        work(() -> {
            ImageRefusal problem = null;
            ImageFormat.Info info = null;
            long bytes = 0;
            if (!hash.equals(ImageHash.of(image))) {
                problem = new ImageRefusal(ImageRefusal.INVALID);
            } else {
                info = ImageFormat.inspect(image);
                problem = ImageFormat.storedProblem(info, image.length);
            }
            if (problem == null) {
                try {
                    final byte[] thumbnail = ImageEncoding.thumbnailOf(image);
                    ImageFiles.writeAtomically(new File(target, hash + ImageFiles.THUMBNAIL_SUFFIX), thumbnail);
                    ImageFiles.writeAtomically(new File(target, hash + ImageFiles.IMAGE_SUFFIX), image);
                    bytes = (long) image.length + thumbnail.length;
                } catch (IOException | RuntimeException e) {
                    PowerToolClassic.LOG.error("Could not store the image {}", hash, e);
                    problem = new ImageRefusal(ImageRefusal.STORAGE);
                }
            }
            final ImageRefusal result = problem;
            final ImageFormat.Info checked = info;
            final long stored = bytes;
            finish(startedIn, () -> done.done(result, checked, stored));
        });
    }

    public static void discard(String hash) {
        if (INDEX.get(hash) != null) return;
        deleteFiles(hash);
    }

    private static void deleteFiles(String hash) {
        final File image = imageFile(hash), thumbnail = thumbnailFile(hash);
        work(() -> {
            if (!image.delete() && image.exists()) PowerToolClassic.LOG.warn("Could not delete {}", image);
            if (!thumbnail.delete() && thumbnail.exists()) PowerToolClassic.LOG.warn("Could not delete {}", thumbnail);
        });
    }

    public static void read(String hash, int part, Consumer<byte[]> done) {
        final int startedIn = generation;
        final File file = new File(folder, ImageFiles.name(hash, part));
        work(() -> {
            byte[] bytes = null;
            try {
                if (file.isFile() && file.length() <= PacketImageData.MAX_TOTAL_BYTES)
                    bytes = Files.readAllBytes(file.toPath());
            } catch (IOException e) {
                PowerToolClassic.LOG.warn("Could not read the stored image {}", file, e);
            }
            final byte[] result = bytes;
            finish(startedIn, () -> done.accept(result));
        });
    }

    public static boolean delete(String hash, EntityPlayer actor, String action) {
        final ImageIndex.Entry entry = INDEX.remove(hash);
        if (entry == null) return false;
        deleteFiles(hash);
        ImageTransfers.forget(hash);
        PowerToolClassicNetwork.CHANNEL.sendToAll(new PacketImageStatus(hash, PacketImageStatus.REMOVED));
        audit(action, actor, hash, null);
        return true;
    }

    public static void ban(String hash, EntityPlayer actor) {
        INDEX.bannedImages.add(hash);
        INDEX.bansOrLinksChanged();
        if (!delete(hash, actor, ImageAudit.BAN)) {
            PowerToolClassicNetwork.CHANNEL.sendToAll(new PacketImageStatus(hash, PacketImageStatus.REMOVED));
            audit(ImageAudit.BAN, actor, hash, null);
        }
    }

    public static boolean unban(String hash, EntityPlayer actor) {
        if (!INDEX.bannedImages.remove(hash)) return false;
        INDEX.bansOrLinksChanged();
        audit(ImageAudit.UNBAN, actor, hash, null);
        return true;
    }

    public static boolean banPlayer(UUID id, String name, EntityPlayer actor, boolean banned) {
        if (banned ? !INDEX.bannedPlayers.add(id) : !INDEX.bannedPlayers.remove(id)) return false;
        INDEX.bansOrLinksChanged();
        audit(
            banned ? ImageAudit.BAN_PLAYER : ImageAudit.UNBAN_PLAYER,
            ImageAudit.nameOf(actor),
            ImageAudit.idOf(actor),
            name + " " + id,
            null);
        return true;
    }

    public static int purge(boolean all, EntityPlayer actor) {
        final List<ImageIndex.Entry> expired = INDEX
            .expired(System.currentTimeMillis(), unusedMs(), all, ImageStorage::stillShows);
        for (ImageIndex.Entry entry : expired) delete(entry.hash, actor, ImageAudit.PURGE);
        return expired.size()
            + INDEX.expireLinks(System.currentTimeMillis(), all ? 0 : unusedMs(), ImageStorage::stillShowsLink);
    }

    // A place in an unloaded chunk cannot be checked without loading it, so it counts as still showing the image.
    private static boolean stillShows(String hash, ImageIndex.Place place) {
        final WorldServer world = DimensionManager.getWorld(place.dimension);
        if (world == null || !world.blockExists(place.x, place.y, place.z)) return true;
        final TileEntity tile = world.getTileEntity(place.x, place.y, place.z);
        return tile instanceof TileImageDisplay display && hash.equals(display.imageHash);
    }

    // Displays already loaded will not load again, so they are counted here when an image is stored again.
    public static void findLoadedDisplays(String hash) {
        for (WorldServer world : DimensionManager.getWorlds()) {
            for (Object tile : world.loadedTileEntityList) {
                if (tile instanceof TileImageDisplay display && hash.equals(display.imageHash))
                    INDEX.attach(hash, display.place());
            }
        }
    }

    private static long unusedMs() {
        return ImageDisplayConfig.unusedDeleteHours * MS_PER_HOUR;
    }

    public static void tick() {
        if (!isStarted()) return;
        ticks++;
        if (ticks % SAVE_TICKS == 0 && (INDEX.dirty || saveFailed)) save();
        if (ticks % EXPIRE_TICKS == 0) purge(false, null);
    }

    // The tags are built here and written on the storage thread; the previous index is kept as a backup.
    public static Future<?> save() {
        if (INDEX.bansOrLinksDirty) INDEX.revision++;
        final NBTTagCompound bansAndLinks = INDEX.bansOrLinksDirty || saveFailed ? INDEX.writeBansAndLinks() : null;
        INDEX.dirty = false;
        INDEX.bansOrLinksDirty = false;
        final NBTTagCompound root = INDEX.write();
        final File target = folder;
        return work(() -> {
            final File index = new File(target, INDEX_FILE);
            boolean saved = bansAndLinks == null || write(new File(target, BANS_AND_LINKS_FILE), bansAndLinks);
            if (index.isFile()) saved &= backUp(index);
            saved &= write(index, root);
            saveFailed = !saved || saveFailed && bansAndLinks == null;
        });
    }

    private static boolean write(File file, NBTTagCompound tag) {
        try {
            final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            CompressedStreamTools.writeCompressed(tag, bytes);
            ImageFiles.writeAtomically(file, bytes.toByteArray());
            return true;
        } catch (IOException | RuntimeException e) {
            return couldNotSave(file, e);
        }
    }

    private static boolean backUp(File index) {
        final File backup = new File(index.getParentFile(), INDEX_FILE + BACKUP_SUFFIX);
        try {
            Files.copy(index.toPath(), backup.toPath(), StandardCopyOption.REPLACE_EXISTING);
            return true;
        } catch (IOException | RuntimeException e) {
            return couldNotSave(backup, e);
        }
    }

    // Logged once, since a full disk fails every save until there is room again.
    private static boolean couldNotSave(File file, Exception error) {
        if (!saveFailed) PowerToolClassic.LOG.error("Could not save {}", file, error);
        return false;
    }

}
