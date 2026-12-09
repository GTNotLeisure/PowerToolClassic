package com.powertoolclassic.client.status;

import java.io.IOException;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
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
import com.powertoolclassic.panel.PanelPlacement;
import com.powertoolclassic.status.MachineStatus;
import com.powertoolclassic.status.MachineStatusConfig;
import com.powertoolclassic.status.PacketStatusData;
import com.powertoolclassic.status.PacketStatusRequest;
import com.powertoolclassic.status.ScannerInfo;
import com.powertoolclassic.status.TileMachineStatus;
import com.powertoolclassic.status.TileMachineStatus.StatusSettings;
import com.powertoolclassic.status.gregtech.GtInfoData;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;

public class StatusPanels {

    private static final int STATE_UNKNOWN = -1;
    private static final int PIXELS_PER_UNIT = 3;
    private static final int MOUNTED_PIXELS_PER_BLOCK = 512, MAX_PIXELS_PER_UNIT = 8;
    // Colour and depth take 8 bytes per pixel, so this keeps one mounted canvas under 16 MB.
    private static final int MAX_MOUNTED_CANVAS_PIXELS = 2 * 1024 * 1024;
    private static final int MAX_RENDERS_PER_FRAME = 4;
    private static final int MAX_BUILDS_PER_TICK = 16;
    private static final int SEEN_TICKS = 5;
    private static final int RELEASE_AFTER_TICKS = 1200;
    private static final int MAX_PANELS = 48;
    private static final long MAX_NBT_BYTES = 2 * 1024 * 1024;
    private static final int MAX_SCANNER_LINE_WIDTH = 320;
    private static final String ELLIPSIS = "...";
    private static final int[] DEFAULT_FRAME = { 0xCC100010, 0x505000FF, 0x5028007F };
    private static final float FRAME_BORDER = 1;
    // The plate border takes the outer half of the margin, in blocks at normal scale.
    public static final float MOUNT_MARGIN = 1 / 64F;

    private static final Map<TileMachineStatus, Panel> PANELS = new Reference2ObjectOpenHashMap<>();
    private static final StatusPanels INSTANCE = new StatusPanels();

    private static long tick;
    private static int requestRotation;
    private static boolean decodeFailureLogged;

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

    public static boolean showsScannerContent(TileMachineStatus display) {
        final Panel panel = PANELS.get(display);
        return panel != null && panel.showsScanner;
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
        final float margin = mounted ? MOUNT_MARGIN * settings.scale / PanelPlacement.DEFAULT_SCALE : 0;
        final boolean sizeUnknown = mounted && settings.hugsContent() && panel.content == null;
        final float[] span = span(settings, panel.content, margin);
        final float spanWidth = span[0], spanHeight = span[1];
        panel.setSpan(spanWidth, spanHeight, margin);
        double relX = x + settings.centerX(), relY = y + settings.centerY(), relZ = z + settings.centerZ();
        final Pose pose = WorldPanel.pose(settings, display.facing, relX, relZ);
        if (mounted) {
            final double[] shift = WorldPanel.spanCenter(
                Pose.mounted(settings.mountSide, display.facing, 0),
                spanWidth,
                spanHeight,
                settings.offsetXBlocks(),
                settings.offsetYBlocks(),
                settings.offsetZBlocks());
            relX += shift[0];
            relY += shift[1];
            relZ += shift[2];
        }
        final boolean viewedFromBack = WorldPanel.isViewedFromBack(pose, relX, relY, relZ);
        if (viewedFromBack && !settings.showsBothSides()) return;
        panel.lastSeenTick = tick;
        final StatusSurface surface = panel.surface;
        final OffscreenCanvas canvas = surface.getCanvas();
        final float opacity = settings.backgroundOpacity / (float) StatusSettings.MAX_OPACITY;
        if (mounted) {
            if (sizeUnknown) return;
            WorldPanel.drawPlate(
                relX,
                relY,
                relZ,
                pose,
                1,
                -spanWidth / 2,
                spanHeight / 2,
                spanWidth / 2,
                -spanHeight / 2,
                margin / 2,
                frameColors(),
                opacity);
            if (!canvas.isReady()) return;
            final int width = surface.getCanvasWidth(), height = surface.getCanvasHeight();
            final float unit = WorldPanel.mountedUnit(width, height, spanWidth, spanHeight, margin);
            final float[] area = WorldPanel.mountedContent(width, height, spanWidth, spanHeight, margin);
            final float left = area[0] / unit, top = area[1] / unit;
            WorldPanel.drawCanvasOnPlate(canvas, relX, relY, relZ, pose, unit, left, top, left + width, top - height);
            return;
        }
        if (!canvas.isReady()) return;
        final float halfWidth = surface.getCanvasWidth() / 2F, top = surface.getCanvasHeight();
        final float left = viewedFromBack ? halfWidth : -halfWidth;
        final float unit = WorldPanel.unit(settings);
        WorldPanel.drawPlate(
            relX,
            relY,
            relZ,
            pose,
            unit,
            -halfWidth,
            top,
            halfWidth,
            0,
            FRAME_BORDER,
            frameColors(),
            opacity);
        WorldPanel.drawCanvasOnPlate(canvas, relX, relY, relZ, pose, unit, left, top, -left, 0);
    }

    private static float[] span(StatusSettings settings, StatusSurface.Content content, float margin) {
        if (!settings.isMounted()) return new float[2];
        final float width = settings.screenWidthBlocks(), height = settings.screenHeightBlocks();
        if (!settings.hugsContent() || content == null) return new float[] { width, height };
        return WorldPanel.mountedHug(Math.max(1, content.getWidth()), Math.max(1, content.getHeight()), width, margin);
    }

    private static int[] frameColors() {
        return MachineStatus.wailaLoaded ? WailaPanelContent.frameColors() : DEFAULT_FRAME;
    }

    private static int pixelsPerUnit(Panel panel) {
        if (panel.spanWidth == 0) return PIXELS_PER_UNIT;
        return mountedPixelsPerUnit(
            panel.content.getWidth(),
            panel.content.getHeight(),
            panel.spanWidth,
            panel.spanHeight,
            panel.margin);
    }

    public static int mountedPixelsPerUnit(int width, int height, float spanWidth, float spanHeight, float margin) {
        final int unitsWide = Math.max(1, width), unitsHigh = Math.max(1, height);
        final int sharp = (int) (MOUNTED_PIXELS_PER_BLOCK
            * WorldPanel.mountedUnit(unitsWide, unitsHigh, spanWidth, spanHeight, margin));
        final int affordable = (int) Math.sqrt(MAX_MOUNTED_CANVAS_PIXELS / ((double) unitsWide * unitsHigh));
        return Math.max(PIXELS_PER_UNIT, Math.min(MAX_PIXELS_PER_UNIT, Math.min(sharp, affordable)));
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
        final int background = frameColors()[0];
        int renders = 0;
        for (Panel panel : PANELS.values()) {
            if (renders >= MAX_RENDERS_PER_FRAME) return;
            if (tick - panel.lastSeenTick > SEEN_TICKS || panel.content == null) continue;
            if (!panel.dirty && panel.surface.getCanvas()
                .isReady()) continue;
            renders++;
            try {
                panel.surface.render(panel.content, pixelsPerUnit(panel), background);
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
        panel.showsScanner = false;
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
        final List<String> received = ScannerInfo.read(remoteTag);
        final List<String> scannerLines = received != null && display.settings.showsScanner() ? localize(received)
            : null;
        panel.showsScanner = scannerLines != null;
        if (scannerLines != null && scannerLines.isEmpty()) {
            scannerLines.add(
                EnumChatFormatting.GRAY
                    + StatCollector.translateToLocal("powertoolclassic.machine_status.scanner.empty"));
        }
        if (MachineStatus.wailaLoaded) {
            final StatusSurface.Content content = WailaPanelContent.build(
                world,
                player,
                display,
                received == null ? remoteTag : null,
                scannerLines,
                MachineStatusConfig.providerBlacklist);
            if (content != null) return content;
        }
        return basicContent(world, player, block, x, y, z, scannerLines);
    }

    private static List<String> localize(List<String> encoded) {
        final FontRenderer font = Minecraft.getMinecraft().fontRenderer;
        final List<String> lines = new ObjectArrayList<>(encoded.size());
        for (String line : encoded) {
            final String text = MachineStatus.gregtechLoaded ? decode(line) : line;
            lines.add(
                font.getStringWidth(text) <= MAX_SCANNER_LINE_WIDTH ? text
                    : font.trimStringToWidth(text, MAX_SCANNER_LINE_WIDTH) + EnumChatFormatting.RESET + ELLIPSIS);
        }
        return lines;
    }

    private static String decode(String line) {
        try {
            return GtInfoData.decode(line);
        } catch (RuntimeException | LinkageError e) {
            if (!decodeFailureLogged) {
                decodeFailureLogged = true;
                PowerToolClassic.LOG.warn("Translating scanner lines failed, so they are shown as sent", e);
            }
            return line;
        }
    }

    private static PlainContent message(String key) {
        return PlainContent.message(EnumChatFormatting.GRAY + StatCollector.translateToLocal(key));
    }

    private static PlainContent basicContent(World world, EntityPlayer player, Block block, int x, int y, int z,
        List<String> scannerLines) {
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
        if (scannerLines != null) {
            lines.addAll(scannerLines);
            return new PlainContent(lines, stack);
        }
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
        private float spanWidth, spanHeight, margin;
        private int state = STATE_UNKNOWN;
        private NBTTagCompound remoteTag;
        private int contentHash = PacketStatusData.UNKNOWN_CONTENT;
        private boolean needsBuild = true;
        private long lastBuildTick;
        private long lastSeenTick = tick, lastRenderedTick = tick;
        private StatusSettings builtSettings;
        private boolean builtBound;
        private boolean showsScanner;
        private int builtX, builtY, builtZ;

        private void setSpan(float width, float height, float contentMargin) {
            if (spanWidth == width && spanHeight == height && margin == contentMargin) return;
            spanWidth = width;
            spanHeight = height;
            margin = contentMargin;
            dirty = true;
        }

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
