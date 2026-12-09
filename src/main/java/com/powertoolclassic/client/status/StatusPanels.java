package com.powertoolclassic.client.status;

import java.io.IOException;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.IReloadableResourceManager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTSizeTracker;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.StatCollector;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.WorldEvent;

import com.powertoolclassic.PowerToolClassic;
import com.powertoolclassic.client.panel.OffscreenCanvas;
import com.powertoolclassic.client.panel.WorldPanel;
import com.powertoolclassic.client.panel.WorldPanel.Pose;
import com.powertoolclassic.client.status.waila.WailaPanelContent;
import com.powertoolclassic.network.PowerToolClassicNetwork;
import com.powertoolclassic.status.MachineStatus;
import com.powertoolclassic.status.MachineStatusConfig;
import com.powertoolclassic.status.PacketStatusData;
import com.powertoolclassic.status.PacketStatusRequest;
import com.powertoolclassic.status.TileMachineStatus;
import com.powertoolclassic.status.TileMachineStatus.StatusSettings;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;

public class StatusPanels {

    private static final int STATE_UNKNOWN = -1;
    private static final int PIXELS_PER_UNIT = 3;
    private static final int MOUNTED_TARGET_PIXELS = 512, MAX_PIXELS_PER_UNIT = 8;
    private static final int MAX_RENDERS_PER_FRAME = 4;
    private static final int MAX_BUILDS_PER_TICK = 16;
    private static final int SEEN_TICKS = 5;
    private static final int RELEASE_AFTER_TICKS = 1200;
    private static final int MAX_PANELS = 48;
    private static final long MAX_NBT_BYTES = 2 * 1024 * 1024;
    private static final int[] DEFAULT_FRAME = { 0xCC100010, 0x505000FF, 0x5028007F };

    private static final Map<TileMachineStatus, Panel> PANELS = new Reference2ObjectOpenHashMap<>();
    private static final StatusPanels INSTANCE = new StatusPanels();

    private static long tick;
    private static int requestRotation;

    private StatusPanels() {}

    public static void register() {
        MinecraftForge.EVENT_BUS.register(INSTANCE);
        ((IReloadableResourceManager) Minecraft.getMinecraft()
            .getResourceManager()).registerReloadListener(manager -> releaseAll());
        FMLCommonHandler.instance()
            .bus()
            .register(INSTANCE);
    }

    private static Panel getPanel(TileMachineStatus display) {
        return PANELS.computeIfAbsent(display, key -> new Panel());
    }

    public static String getTitle(TileMachineStatus display) {
        final Panel panel = PANELS.get(display);
        return panel == null || panel.content == null ? "" : panel.content.getTitle();
    }

    public static void onStatusData(PacketStatusData message) {
        final World world = Minecraft.getMinecraft().theWorld;
        if (world == null || !world.blockExists(message.getX(), message.getY(), message.getZ())) return;
        final TileEntity tile = world.getTileEntity(message.getX(), message.getY(), message.getZ());
        if (!(tile instanceof TileMachineStatus display)) return;
        final Panel panel = getPanel(display);
        panel.state = message.getState();
        panel.remoteTag = decompress(message.getData());
        panel.contentHash = PacketStatusData.contentHash(message.getState(), message.getData());
        panel.needsBuild = true;
    }

    private static NBTTagCompound decompress(byte[] data) {
        if (data == null) return null;
        try {
            return CompressedStreamTools.func_152457_a(data, new NBTSizeTracker(MAX_NBT_BYTES));
        } catch (IOException | RuntimeException e) {
            PowerToolClassic.LOG.warn("Reading machine status data failed", e);
            return null;
        }
    }

    public static void render(TileMachineStatus display, double x, double y, double z) {
        final Panel panel = getPanel(display);
        panel.lastRenderedTick = tick;
        final StatusSettings settings = display.settings;
        final boolean mounted = settings.isMounted();
        if (panel.mounted != mounted) {
            panel.mounted = mounted;
            panel.dirty = true;
        }
        final double relX = x + settings.centerX(), relY = y + settings.centerY(), relZ = z + settings.centerZ();
        final Pose pose = WorldPanel.pose(settings, display.facing, relX, relZ);
        final boolean viewedFromBack = WorldPanel.isViewedFromBack(pose, relX, relY, relZ);
        if (viewedFromBack && !settings.showsBothSides()) return;
        panel.lastSeenTick = tick;
        final StatusSurface surface = panel.surface;
        if (!surface.getCanvas()
            .isReady()) return;
        final float halfWidth = surface.getCanvasWidth() / 2F;
        final float left = viewedFromBack ? halfWidth : -halfWidth;
        final float unit = mounted ? WorldPanel.mountedUnit(surface.getCanvasWidth(), surface.getCanvasHeight())
            : WorldPanel.unit(settings);
        final float bottom = mounted ? -surface.getCanvasHeight() / 2F : 0;
        WorldPanel.drawCanvas(
            surface.getCanvas(),
            relX,
            relY,
            relZ,
            pose,
            unit,
            left,
            bottom + surface.getCanvasHeight(),
            -left,
            bottom);
    }

    private static int pixelsPerUnit(Panel panel) {
        if (!panel.mounted) return PIXELS_PER_UNIT;
        final int size = Math.max(1, Math.max(panel.content.getWidth(), panel.content.getHeight()));
        return Math.max(PIXELS_PER_UNIT, Math.min(MAX_PIXELS_PER_UNIT, MOUNTED_TARGET_PIXELS / size));
    }

    private static void evictOverflow() {
        int excess = PANELS.size() - MAX_PANELS;
        if (excess <= 0) return;
        final List<TileMachineStatus> idle = new ObjectArrayList<>();
        for (Map.Entry<TileMachineStatus, Panel> entry : PANELS.entrySet()) {
            if (tick - entry.getValue().lastRenderedTick > SEEN_TICKS) idle.add(entry.getKey());
        }
        idle.sort(Comparator.comparingLong(display -> PANELS.get(display).lastRenderedTick));
        for (int i = 0; i < idle.size() && excess > 0; i++, excess--) {
            PANELS.remove(idle.get(i)).surface.getCanvas()
                .release();
        }
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        tick++;
        final Minecraft mc = Minecraft.getMinecraft();
        final World world = mc.theWorld;
        if (world == null || mc.thePlayer == null) return;
        evictOverflow();
        final int refresh = Math.max(MachineStatusConfig.MIN_REFRESH_TICKS, MachineStatusConfig.refreshTicks);
        final boolean requestNow = tick % refresh == 0;
        final IntArrayList request = new IntArrayList();
        int builds = 0;
        final Iterator<Map.Entry<TileMachineStatus, Panel>> iterator = PANELS.entrySet()
            .iterator();
        while (iterator.hasNext()) {
            final Map.Entry<TileMachineStatus, Panel> entry = iterator.next();
            final TileMachineStatus display = entry.getKey();
            final Panel panel = entry.getValue();
            final long unseen = tick - panel.lastSeenTick;
            if (tick - panel.lastRenderedTick > RELEASE_AFTER_TICKS || display.isInvalid()
                || display.getWorldObj() != world) {
                panel.surface.getCanvas()
                    .release();
                iterator.remove();
                continue;
            }
            if (unseen > SEEN_TICKS) continue;
            if (requestNow && display.bound) {
                request.addElements(
                    request.size(),
                    new int[] { display.xCoord, display.yCoord, display.zCoord, panel.contentHash });
            }
            panel.checkTarget(display);
            final boolean due = panel.needsBuild || tick - panel.lastBuildTick >= refresh
                || panel.builtSettings == null
                || !panel.builtSettings.sameContent(display.settings);
            if (due && builds < MAX_BUILDS_PER_TICK) {
                builds++;
                build(display, panel, world, mc.thePlayer);
            }
        }
        sendRequests(request);
    }

    // The server answers a limited number per refresh, so the start rotates to give every display its turn.
    private static void sendRequests(IntArrayList request) {
        final int values = PacketStatusRequest.VALUES_PER_DISPLAY;
        final int displays = request.size() / values;
        if (displays == 0) return;
        final int start = requestRotation % displays;
        requestRotation = start + PacketStatusRequest.MAX_DISPLAYS_PER_REFRESH;
        final IntArrayList chunk = new IntArrayList();
        for (int i = 0; i < displays; i++) {
            chunk.addElements(chunk.size(), request.elements(), (start + i) % displays * values, values);
            if (chunk.size() >= PacketStatusRequest.MAX_DISPLAYS * values) {
                PowerToolClassicNetwork.CHANNEL.sendToServer(new PacketStatusRequest(chunk));
                chunk.clear();
            }
        }
        if (!chunk.isEmpty()) PowerToolClassicNetwork.CHANNEL.sendToServer(new PacketStatusRequest(chunk));
    }

    @SubscribeEvent
    public void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        if (Minecraft.getMinecraft().theWorld == null || !OffscreenCanvas.isAvailable()) return;
        final int[] frame = MachineStatus.wailaLoaded ? WailaPanelContent.frameColors() : DEFAULT_FRAME;
        int renders = 0;
        for (Panel panel : PANELS.values()) {
            if (renders >= MAX_RENDERS_PER_FRAME) return;
            if (tick - panel.lastSeenTick > SEEN_TICKS || panel.content == null) continue;
            if (!panel.dirty && panel.surface.getCanvas()
                .isReady()) continue;
            renders++;
            try {
                panel.surface.render(panel.content, pixelsPerUnit(panel), frame);
            } catch (RuntimeException e) {
                PowerToolClassic.LOG.error("Drawing a machine status panel failed", e);
                panel.content = PlainContent
                    .message(StatCollector.translateToLocal("powertoolclassic.machine_status.error"));
                continue;
            }
            panel.dirty = false;
        }
    }

    @SubscribeEvent
    public void onWorldUnload(WorldEvent.Unload event) {
        if (event.world.isRemote) releaseAll();
    }

    // Also runs after a language or resource pack change, so every panel is rebuilt with the new text.
    private static void releaseAll() {
        for (Panel panel : PANELS.values()) {
            panel.surface.getCanvas()
                .release();
        }
        PANELS.clear();
    }

    private static void build(TileMachineStatus display, Panel panel, World world, EntityPlayer player) {
        panel.needsBuild = false;
        panel.lastBuildTick = tick;
        panel.builtSettings = display.settings.copy();
        StatusSurface.Content content;
        try {
            content = createContent(display, panel, world, player);
        } catch (RuntimeException e) {
            PowerToolClassic.LOG.error("Building a machine status panel failed", e);
            content = PlainContent.message(StatCollector.translateToLocal("powertoolclassic.machine_status.error"));
        }
        if (panel.content == null || !panel.content.getKey()
            .equals(content.getKey())) {
            panel.content = content;
            panel.dirty = true;
        }
    }

    private static StatusSurface.Content createContent(TileMachineStatus display, Panel panel, World world,
        EntityPlayer player) {
        if (!display.bound) return message("powertoolclassic.machine_status.unbound");
        final int x = display.getTargetX(), y = display.getTargetY(), z = display.getTargetZ();
        if (!world.blockExists(x, y, z)) return message("powertoolclassic.machine_status.out_of_view");
        switch (panel.state) {
            case PacketStatusData.STATE_NOT_LOADED:
                return message("powertoolclassic.machine_status.not_loaded");
            case PacketStatusData.STATE_TOO_FAR:
                return message("powertoolclassic.machine_status.too_far");
            default:
                break;
        }
        final Block block = world.getBlock(x, y, z);
        if (panel.state == PacketStatusData.STATE_REMOVED || block.isAir(world, x, y, z)) {
            return PlainContent.message(
                EnumChatFormatting.RED
                    + StatCollector.translateToLocalFormatted("powertoolclassic.machine_status.removed", x, y, z));
        }
        final NBTTagCompound remoteTag = panel.state == PacketStatusData.STATE_OK ? panel.remoteTag : null;
        if (MachineStatus.wailaLoaded) {
            final StatusSurface.Content content = WailaPanelContent
                .build(world, player, display, remoteTag, MachineStatusConfig.providerBlacklist);
            if (content != null) return content;
        }
        return basicContent(world, player, block, x, y, z);
    }

    private static PlainContent message(String key) {
        return PlainContent.message(EnumChatFormatting.GRAY + StatCollector.translateToLocal(key));
    }

    private static PlainContent basicContent(World world, EntityPlayer player, Block block, int x, int y, int z) {
        ItemStack stack = null;
        try {
            stack = block.getPickBlock(
                new MovingObjectPosition(x, y, z, 1, Vec3.createVectorHelper(x + 0.5, y + 1, z + 0.5)),
                world,
                x,
                y,
                z,
                player);
        } catch (RuntimeException e) {
            PowerToolClassic.LOG.debug("Picking the block of a status panel failed", e);
        }
        if ((stack == null || stack.getItem() == null) && Item.getItemFromBlock(block) != null) {
            stack = new ItemStack(block, 1, world.getBlockMetadata(x, y, z));
        }
        final List<String> lines = new ObjectArrayList<>();
        lines.add(stack != null && stack.getItem() != null ? stack.getDisplayName() : block.getLocalizedName());
        lines.add(
            EnumChatFormatting.GRAY
                + StatCollector.translateToLocalFormatted("powertoolclassic.machine_status.position", x, y, z));
        if (!MachineStatus.wailaLoaded) {
            lines.add(
                EnumChatFormatting.DARK_GRAY
                    + StatCollector.translateToLocal("powertoolclassic.machine_status.need_waila"));
        }
        return new PlainContent(lines, stack);
    }

    private static class Panel {

        private final StatusSurface surface = new StatusSurface();
        private StatusSurface.Content content;
        private boolean dirty;
        private boolean mounted;
        private int state = STATE_UNKNOWN;
        private NBTTagCompound remoteTag;
        private int contentHash = PacketStatusData.UNKNOWN_CONTENT;
        private boolean needsBuild = true;
        private long lastBuildTick;
        private long lastSeenTick = tick, lastRenderedTick = tick;
        private StatusSettings builtSettings;
        private boolean builtBound;
        private int builtX, builtY, builtZ;

        private void checkTarget(TileMachineStatus display) {
            if (builtBound == display.bound && builtX == display.getTargetX()
                && builtY == display.getTargetY()
                && builtZ == display.getTargetZ()) {
                return;
            }
            builtBound = display.bound;
            builtX = display.getTargetX();
            builtY = display.getTargetY();
            builtZ = display.getTargetZ();
            state = STATE_UNKNOWN;
            remoteTag = null;
            contentHash = PacketStatusData.UNKNOWN_CONTENT;
            needsBuild = true;
        }
    }
}
