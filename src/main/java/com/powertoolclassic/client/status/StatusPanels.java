package com.powertoolclassic.client.status;

import java.io.IOException;
import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.entity.EntityLivingBase;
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

import com.powertoolclassic.PowerToolClassic;
import com.powertoolclassic.client.panel.ContentSurface;
import com.powertoolclassic.client.panel.OffscreenCanvas;
import com.powertoolclassic.client.panel.PanelCache;
import com.powertoolclassic.client.panel.PlainContent;
import com.powertoolclassic.client.panel.ScreenPanel;
import com.powertoolclassic.client.status.waila.WailaPanelContent;
import com.powertoolclassic.network.PowerToolClassicNetwork;
import com.powertoolclassic.permission.EditPermission;
import com.powertoolclassic.status.FailureLog;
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

public class StatusPanels {

    private static final int STATE_UNKNOWN = -1;
    private static final int MAX_BUILDS_PER_TICK = 16;
    private static final FailureLog PICK_FAILURES = new FailureLog(
        "Picking the block {} for a status panel failed; later failures are not logged");
    private static final int MAX_PANELS = 48;
    private static final double FAR_DISTANCE = 24;
    private static final int FAR_REFRESH_FACTOR = 4;
    private static final IntArrayList REQUEST = new IntArrayList();
    private static final long MAX_NBT_BYTES = 2 * 1024 * 1024;
    private static final int MAX_SCANNER_LINE_WIDTH = 320;
    private static final String ELLIPSIS = "...";
    private static final String ERROR_KEY = "powertoolclassic.machine_status.error";

    private static final PanelCache<TileMachineStatus, Panel> PANELS = new PanelCache<>(MAX_PANELS, Panel::new);
    private static final StatusPanels INSTANCE = new StatusPanels();

    private static int requestRotation;
    private static boolean decodeFailureLogged;

    private StatusPanels() {}

    public static void register() {
        PANELS.register();
        FMLCommonHandler.instance()
            .bus()
            .register(INSTANCE);
    }

    public static String getTitle(TileMachineStatus display) {
        final Panel panel = PANELS.peek(display);
        return panel == null || panel.content == null ? "" : panel.content.getTitle();
    }

    public static boolean showsScannerContent(TileMachineStatus display) {
        final Panel panel = PANELS.peek(display);
        return panel != null && panel.showsScanner;
    }

    public static void onStatusData(PacketStatusData message) {
        final World world = Minecraft.getMinecraft().theWorld;
        if (world == null || !world.blockExists(message.x, message.y, message.z)) return;
        final TileEntity tile = world.getTileEntity(message.x, message.y, message.z);
        if (!(tile instanceof TileMachineStatus display)) return;
        final Panel panel = PANELS.get(display);
        panel.state = message.state;
        panel.remoteTag = decompress(panel, message.data);
        panel.contentHash = PacketStatusData.contentHash(message.state, message.data);
        panel.needsBuild = true;
    }

    private static NBTTagCompound decompress(Panel panel, byte[] data) {
        if (data == null) return null;
        try {
            return CompressedStreamTools.func_152457_a(data, new NBTSizeTracker(MAX_NBT_BYTES));
        } catch (IOException | RuntimeException e) {
            panel.logFailure("Reading machine status data failed", e);
            return null;
        }
    }

    public static void render(TileMachineStatus display, double x, double y, double z) {
        final double shiftUp = display.hintLift(display.settings.centerY());
        PANELS.get(display)
            .render(display, display.settings, display.facing, x, y, z, 0, shiftUp, frameColors(), PANELS.tick);
    }

    private static int[] frameColors() {
        return MachineStatus.wailaLoaded ? WailaPanelContent.frameColors() : ScreenPanel.DEFAULT_FRAME;
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        final Minecraft mc = Minecraft.getMinecraft();
        final World world = mc.theWorld;
        if (world == null || mc.thePlayer == null) return;
        final int refresh = Math.max(MachineStatusConfig.MIN_REFRESH_TICKS, MachineStatusConfig.refreshTicks);
        final EntityLivingBase viewer = mc.renderViewEntity == null ? mc.thePlayer : mc.renderViewEntity;
        final IntArrayList request = REQUEST;
        request.clear();
        final int[] builds = { 0 };
        PANELS.tick(world, (display, panel) -> {
            final long tick = PANELS.tick;
            final boolean far = viewer.getDistanceSq(display.xCoord + 0.5, display.yCoord + 0.5, display.zCoord + 0.5)
                > FAR_DISTANCE * FAR_DISTANCE;
            final int interval = far ? refresh * FAR_REFRESH_FACTOR : refresh;
            if (tick % interval == 0 && display.bound) {
                request.add(display.xCoord);
                request.add(display.yCoord);
                request.add(display.zCoord);
                request.add(panel.contentHash);
            }
            panel.checkTarget(display);
            final boolean due = panel.needsBuild || tick - panel.lastBuildTick >= interval
                || panel.builtSettings == null
                || !panel.builtSettings.sameContent(display.settings);
            if (due && builds[0] < MAX_BUILDS_PER_TICK) {
                builds[0]++;
                build(display, panel, world, mc.thePlayer);
            }
        });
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
        PANELS.paint(frameColors()[0], ERROR_KEY);
    }

    private static void build(TileMachineStatus display, Panel panel, World world, EntityPlayer player) {
        panel.needsBuild = false;
        panel.lastBuildTick = PANELS.tick;
        panel.builtSettings = display.settings.copy();
        ContentSurface.Content content;
        try {
            content = createContent(display, panel, world, player);
        } catch (RuntimeException e) {
            panel.logFailure("Building a machine status panel failed", e);
            content = PlainContent.message(StatCollector.translateToLocal(ERROR_KEY));
        }
        panel.setContent(content);
    }

    private static ContentSurface.Content createContent(TileMachineStatus display, Panel panel, World world,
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
            case PacketStatusData.STATE_TOO_LARGE:
                return message("powertoolclassic.machine_status.too_large");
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
            final ContentSurface.Content content = WailaPanelContent.build(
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
            final String text = EditPermission.gregtechLoaded ? decode(line) : line;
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

    public static ItemStack pickStack(Block block, MovingObjectPosition hit, World world, EntityPlayer player,
        int meta) {
        try {
            final ItemStack picked = block.getPickBlock(hit, world, hit.blockX, hit.blockY, hit.blockZ, player);
            if (picked != null && picked.getItem() != null) return picked;
        } catch (RuntimeException e) {
            PICK_FAILURES.report(block.getClass(), e);
        }
        return Item.getItemFromBlock(block) == null ? null : new ItemStack(block, 1, meta);
    }

    private static PlainContent message(String key) {
        return PlainContent.message(EnumChatFormatting.GRAY + StatCollector.translateToLocal(key));
    }

    private static PlainContent basicContent(World world, EntityPlayer player, Block block, int x, int y, int z,
        List<String> scannerLines) {
        final ItemStack stack = pickStack(
            block,
            new MovingObjectPosition(x, y, z, 1, Vec3.createVectorHelper(x + 0.5, y + 1, z + 0.5)),
            world,
            player,
            world.getBlockMetadata(x, y, z));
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

    private static class Panel extends ScreenPanel {

        private int state = STATE_UNKNOWN;
        private NBTTagCompound remoteTag;
        private int contentHash = PacketStatusData.UNKNOWN_CONTENT;
        private boolean needsBuild = true;
        private long lastBuildTick;
        private StatusSettings builtSettings;
        private boolean builtBound;
        private boolean showsScanner;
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
