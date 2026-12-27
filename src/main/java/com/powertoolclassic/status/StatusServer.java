package com.powertoolclassic.status;

import java.io.IOException;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.event.world.WorldEvent;

import com.powertoolclassic.PowerToolClassic;
import com.powertoolclassic.network.PowerToolClassicNetwork;
import com.powertoolclassic.panel.ViewDistance;
import com.powertoolclassic.permission.EditPermission;
import com.powertoolclassic.status.gregtech.GtInfoData;
import com.powertoolclassic.status.waila.WailaServerBridge;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ReferenceLinkedOpenHashSet;

public class StatusServer {

    private static final int MIN_REQUEST_INTERVAL_TICKS = MachineStatusConfig.MIN_REFRESH_TICKS;
    private static final int MAX_PENDING = 4096;
    private static final int PRUNE_INTERVAL_TICKS = 200;

    private static final ReferenceLinkedOpenHashSet<Request> PENDING = new ReferenceLinkedOpenHashSet<>();
    private static final Map<TargetKey, CacheEntry> CACHE = new Object2ObjectOpenHashMap<>();
    private static final Map<UUID, RequestWindow> REQUEST_WINDOWS = new Object2ObjectOpenHashMap<>();

    private static final FailureLog FAILURES = new FailureLog(
        "Reading the status of {} failed on a status display; later failures are not logged");

    private static long tick;
    // Whether a display is too far depends on the display, not the machine, so it is never cached per machine.
    private static final CacheEntry TOO_FAR = new CacheEntry(PacketStatusData.STATE_TOO_FAR, null);

    public static void onRequest(EntityPlayerMP player, IntArrayList displays) {
        final RequestWindow window = REQUEST_WINDOWS.computeIfAbsent(player.getUniqueID(), id -> new RequestWindow());
        if (tick - window.start >= MIN_REQUEST_INTERVAL_TICKS) {
            window.start = tick;
            window.count = 0;
        }
        final int count = Math.min(
            displays.size() / PacketStatusRequest.VALUES_PER_DISPLAY,
            PacketStatusRequest.MAX_DISPLAYS_PER_REFRESH - window.count);
        if (count <= 0) return;
        window.count += count;
        for (int i = 0; i < count; i++) {
            if (PENDING.size() >= MAX_PENDING) return;
            final int base = i * PacketStatusRequest.VALUES_PER_DISPLAY;
            PENDING.add(
                new Request(
                    player,
                    displays.getInt(base),
                    displays.getInt(base + 1),
                    displays.getInt(base + 2),
                    displays.getInt(base + 3)));
        }
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        tick++;
        if (tick % PRUNE_INTERVAL_TICKS == 0) prune();
        int collects = 0;
        while (!PENDING.isEmpty()) {
            final Request request = PENDING.first();
            final TileMachineStatus display = findDisplay(request);
            final TargetKey key = display == null ? null : TargetKey.of(display);
            final CacheEntry cached = key == null ? null : CACHE.get(key);
            final boolean needsCollect = display != null && (cached == null || isStale(cached));
            if (needsCollect && collects >= MachineStatusConfig.maxCollectsPerTick) return;
            PENDING.removeFirst();
            if (needsCollect) collects++;
            if (display == null) continue;
            try {
                answer(request, display, key, needsCollect ? null : cached);
            } catch (RuntimeException e) {
                PowerToolClassic.LOG
                    .error("Reading machine status for display at {} {} {} failed", request.x, request.y, request.z, e);
            }
        }
    }

    @SubscribeEvent
    public void onWorldUnload(WorldEvent.Unload event) {
        if (event.world.isRemote) return;
        final int dimension = event.world.provider.dimensionId;
        CACHE.keySet()
            .removeIf(key -> key.dimension == dimension);
        PENDING.removeIf(request -> request.player.worldObj == event.world);
    }

    public static void onServerStopped() {
        PENDING.clear();
        CACHE.clear();
        REQUEST_WINDOWS.clear();
    }

    private static void prune() {
        final long maxAge = MachineStatusConfig.refreshTicks * 4L;
        final Iterator<CacheEntry> iterator = CACHE.values()
            .iterator();
        while (iterator.hasNext()) {
            if (tick - iterator.next().createdAt > maxAge) iterator.remove();
        }
        REQUEST_WINDOWS.values()
            .removeIf(window -> tick - window.start > PRUNE_INTERVAL_TICKS);
    }

    private static TileMachineStatus findDisplay(Request request) {
        final EntityPlayerMP player = request.player;
        if (player.playerNetServerHandler == null || player.isDead) return null;
        final World world = player.worldObj;
        if (!world.blockExists(request.x, request.y, request.z)) return null;
        if (!(world.getTileEntity(request.x, request.y, request.z) instanceof TileMachineStatus display)) return null;
        if (player.getDistanceSq(request.x + 0.5, request.y + 0.5, request.z + 0.5)
            > ViewDistance.reachSquared(display.settings)) return null;
        return display.bound ? display : null;
    }

    private static void answer(Request request, TileMachineStatus display, TargetKey key, CacheEntry fresh) {
        final double maxDistance = MachineStatusConfig.maxLinkDistance;
        CacheEntry entry = display.distanceSqToTarget() > maxDistance * maxDistance ? TOO_FAR : fresh;
        if (entry == null) {
            entry = collect(request.player, display);
            CACHE.put(key, entry);
        }
        if (entry.contentHash == request.knownContentHash) return;
        PowerToolClassicNetwork.CHANNEL.sendTo(
            new PacketStatusData(display.xCoord, display.yCoord, display.zCoord, entry.state, entry.data),
            request.player);
    }

    // Clients ask on their own clock; a full refresh-long cache would skip every other request when TPS drops.
    private static boolean isStale(CacheEntry entry) {
        return tick - entry.createdAt >= Math.max(1, MachineStatusConfig.refreshTicks / 2);
    }

    private static CacheEntry collect(EntityPlayerMP player, TileMachineStatus display) {
        final World world = display.getWorldObj();
        final int x = display.getTargetX(), y = display.getTargetY(), z = display.getTargetZ();
        if (!world.blockExists(x, y, z)) return new CacheEntry(PacketStatusData.STATE_NOT_LOADED, null);
        if (world.getBlock(x, y, z)
            .isAir(world, x, y, z)) return new CacheEntry(PacketStatusData.STATE_REMOVED, null);
        final TileEntity tile = world.getTileEntity(x, y, z);
        if (tile == null) return new CacheEntry(PacketStatusData.STATE_OK, null);
        final byte[] data;
        try {
            data = read(player, display, tile);
        } catch (IOException | RuntimeException | LinkageError e) {
            // Kept like any other answer, so a machine that fails is not read again for every request.
            FAILURES.report(tile.getClass(), e);
            return new CacheEntry(PacketStatusData.STATE_OK, null);
        }
        if (data == null) return new CacheEntry(PacketStatusData.STATE_OK, null);
        if (data.length > PacketStatusData.MAX_DATA_BYTES)
            return new CacheEntry(PacketStatusData.STATE_TOO_LARGE, null);
        return new CacheEntry(PacketStatusData.STATE_OK, data);
    }

    private static byte[] read(EntityPlayerMP player, TileMachineStatus display, TileEntity tile) throws IOException {
        NBTTagCompound tag = null;
        if (display.settings.showsScanner() && EditPermission.gregtechLoaded) {
            tag = ScannerInfo.write(GtInfoData.collect(tile, display.settings.hidesCommonLines()));
        }
        if (tag == null && MachineStatus.wailaLoaded) {
            tag = WailaServerBridge.collect(
                player,
                display.getWorldObj(),
                tile,
                display.getTargetX(),
                display.getTargetY(),
                display.getTargetZ());
        }
        return tag == null ? null : CompressedStreamTools.compress(tag);
    }

    private static class Request {

        private final EntityPlayerMP player;
        private final int x, y, z, knownContentHash;

        private Request(EntityPlayerMP player, int x, int y, int z, int knownContentHash) {
            this.player = player;
            this.x = x;
            this.y = y;
            this.z = z;
            this.knownContentHash = knownContentHash;
        }
    }

    private static class RequestWindow {

        private long start = tick;
        private int count;
    }

    private static class CacheEntry {

        private final int state;
        private final byte[] data;
        private final int contentHash;
        private final long createdAt = tick;

        private CacheEntry(int state, byte[] data) {
            this.state = state;
            this.data = data;
            this.contentHash = PacketStatusData.contentHash(state, data);
        }
    }

    private static class TargetKey {

        private final int dimension, x, y, z;
        private final boolean scanner, hideCommonLines;

        private TargetKey(int dimension, int x, int y, int z, boolean scanner, boolean hideCommonLines) {
            this.dimension = dimension;
            this.x = x;
            this.y = y;
            this.z = z;
            this.scanner = scanner;
            this.hideCommonLines = hideCommonLines;
        }

        private static TargetKey of(TileMachineStatus display) {
            return new TargetKey(
                display.getWorldObj().provider.dimensionId,
                display.getTargetX(),
                display.getTargetY(),
                display.getTargetZ(),
                display.settings.showsScanner(),
                display.settings.hidesCommonLines());
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof TargetKey key && key.dimension == dimension
                && key.x == x
                && key.y == y
                && key.z == z
                && key.scanner == scanner
                && key.hideCommonLines == hideCommonLines;
        }

        @Override
        public int hashCode() {
            int hash = dimension;
            hash = hash * 31 + x;
            hash = hash * 31 + y;
            hash = hash * 31 + z;
            return hash * 4 + (scanner ? 2 : 0) + (hideCommonLines ? 1 : 0);
        }
    }
}
