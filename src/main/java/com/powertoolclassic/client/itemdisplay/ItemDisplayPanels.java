package com.powertoolclassic.client.itemdisplay;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.StatCollector;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;

import org.lwjgl.input.Keyboard;

import com.powertoolclassic.PowerToolClassic;
import com.powertoolclassic.client.compat.ClientMods;
import com.powertoolclassic.client.panel.ContentSurface;
import com.powertoolclassic.client.panel.ItemTooltips;
import com.powertoolclassic.client.panel.NeiTooltipBox;
import com.powertoolclassic.client.panel.OffscreenCanvas;
import com.powertoolclassic.client.panel.PanelCache;
import com.powertoolclassic.client.panel.PlainContent;
import com.powertoolclassic.client.panel.ScreenPanel;
import com.powertoolclassic.itemdisplay.TileItemDisplay;
import com.powertoolclassic.itemdisplay.TileItemDisplay.ItemSettings;
import com.powertoolclassic.panel.PanelGeometry;
import com.powertoolclassic.panel.PanelGeometry.Pose;
import com.powertoolclassic.panel.PanelPlacement;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

public class ItemDisplayPanels {

    private static final int MAX_PANELS = 48;
    private static final int MAX_BUILDS_PER_TICK = 8;
    private static final int HIDDEN_RELEASE_TICKS = 200;
    private static final double LOOK_RANGE = 8;
    private static final float FLOATING_ITEM_SIZE = 0.5F, MOUNTED_ITEM_SIZE = 0.8F, TOOLTIP_GAP = 0.05F;
    private static final float ICON_LIFT = 0.05F;
    private static final int SHIFT = 1, CONTROL = 1 << 1, ALT = 1 << 2;
    private static final String ERROR_KEY = "powertoolclassic.item_display.error";

    private static final PanelCache<TileItemDisplay, Panel> PANELS = new PanelCache<>(MAX_PANELS, Panel::new);
    private static final ItemDisplayPanels INSTANCE = new ItemDisplayPanels();

    private static boolean chromaticWorks;

    private ItemDisplayPanels() {}

    public static void register() {
        chromaticWorks = ClientMods.chromaticTooltipsLoaded;
        PANELS.register();
        FMLCommonHandler.instance()
            .bus()
            .register(INSTANCE);
    }

    public static void render(TileItemDisplay display, double x, double y, double z, float partialTicks) {
        final Panel panel = PANELS.get(display);
        final ItemSettings settings = display.settings;
        final long tick = PANELS.tick;
        panel.lastRenderedTick = tick;
        panel.lastSeenTick = tick;
        final boolean mounted = settings.isMounted();
        final float cell = settings.scale / (float) PanelPlacement.DEFAULT_SCALE;
        final ItemStack item = display.item;
        final boolean model = item != null && settings.showsModel();
        final boolean icon = item != null && settings.showsIcon();
        final boolean spin = model && settings.spin;
        final float size = model || icon
            ? (mounted ? MOUNTED_ITEM_SIZE : FLOATING_ITEM_SIZE) * cell
                * settings.itemScale
                / PanelPlacement.DEFAULT_SCALE
            : 0;
        final float swing = spin ? size * ItemModel.bobShare(item) : 0;
        panel.layout(settings, display.facing);
        if (panel.content != null && !panel.hidden && OffscreenCanvas.isAvailable()) {
            double shiftUp = settings.tooltipOffsetYBlocks();
            if (size > 0) shiftUp += size / 2 + swing + TOOLTIP_GAP * cell;
            if (mounted) shiftUp += panel.spanHeight / 2;
            shiftUp += display.hintLift(settings.centerY() + shiftUp);
            panel.render(
                display,
                settings,
                display.facing,
                x,
                y,
                z,
                settings.tooltipOffsetXBlocks(),
                shiftUp,
                ScreenPanel.DEFAULT_FRAME,
                tick);
        }
        panel.itemRadius = size / 2 + swing;
        if (size <= 0) return;
        double relX = x + settings.centerX(), relY = y + settings.centerY(), relZ = z + settings.centerZ();
        final Pose pose = panel.poseFor(settings, display.facing, relX, relZ);
        if (mounted) {
            final double[] lift = PanelGeometry.toWorld(
                panel.facePose,
                settings.offsetXBlocks(),
                settings.offsetYBlocks(),
                settings.offsetZBlocks() + size * (model ? 0.5F : ICON_LIFT));
            relX += lift[0];
            relY += lift[1];
            relZ += lift[2];
        }
        panel.itemX = relX - x + display.xCoord;
        panel.itemY = relY - y + display.yCoord;
        panel.itemZ = relZ - z + display.zCoord;
        if (panel.drawFailed == display.revision) return;
        try {
            if (icon) {
                final boolean mirrored = !mounted && PanelGeometry.isViewedFromBack(pose, relX, relY, relZ);
                ItemModel.drawIcon(item, relX, relY, relZ, pose, size, mirrored);
            } else {
                ItemModel.draw(
                    panel.entity(display),
                    relX,
                    relY,
                    relZ,
                    pose,
                    size,
                    spin,
                    display.getWorldObj()
                        .getTotalWorldTime(),
                    partialTicks);
            }
        } catch (RuntimeException e) {
            panel.drawFailed = display.revision;
            PowerToolClassic.LOG.error("Drawing the item of an item display failed", e);
        }
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        final Minecraft mc = Minecraft.getMinecraft();
        final World world = mc.theWorld;
        if (world == null || mc.thePlayer == null) return;
        final EntityLivingBase viewer = mc.renderViewEntity == null ? mc.thePlayer : mc.renderViewEntity;
        final Vec3 eye = viewer.getPosition(1), look = viewer.getLook(1);
        final int pressed = heldModifiers();
        final boolean playing = mc.currentScreen == null;
        final int guiScale = new ScaledResolution(mc, mc.displayWidth, mc.displayHeight).getScaleFactor();
        final int[] builds = { 0 };
        PANELS.tick(world, (display, panel) -> {
            final ItemSettings settings = display.settings;
            final ItemStack item = display.item;
            final boolean text = item == null || settings.showTooltip;
            if (!text) {
                if (panel.content != null) {
                    panel.content = null;
                    panel.release();
                }
                panel.hidden = false;
                panel.builtRevision = -1;
                return;
            }
            final double reach = settings.tooltipReach();
            final boolean near = eye.squareDistanceTo(display.xCoord + 0.5, display.yCoord + 0.5, display.zCoord + 0.5)
                <= reach * reach;
            final boolean looked = near && isDisplayLookedAt(mc, display, panel, eye, look);
            final boolean shown = near && (item == null || !settings.tooltipOnLook || looked);
            panel.hidden = !shown;
            if (!shown) {
                if (++panel.hiddenTicks > HIDDEN_RELEASE_TICKS && panel.content != null) {
                    panel.content = null;
                    panel.release();
                    panel.builtRevision = -1;
                }
                return;
            }
            panel.hiddenTicks = 0;
            final int physical = item == null ? 0 : pressed;
            final int wanted = playing && physical != 0 && (looked || panel.isLookedAt(eye, look, LOOK_RANGE))
                ? physical
                : 0;
            final boolean due = panel.builtRevision != display.revision || panel.builtAdvanced != settings.showAdvanced
                || panel.builtScale != guiScale
                || panel.builtKeys != wanted;
            // Tooltips read the keyboard while they are built, so wait until the keys match what should show.
            if (!due || wanted != physical && panel.content != null || builds[0] >= MAX_BUILDS_PER_TICK) return;
            builds[0]++;
            panel.builtRevision = display.revision;
            panel.builtAdvanced = settings.showAdvanced;
            panel.builtScale = guiScale;
            panel.builtKeys = physical;
            build(display, panel, mc.gameSettings);
        });
    }

    private static int heldModifiers() {
        int keys = 0;
        if (Keyboard.isKeyDown(Keyboard.KEY_LSHIFT) || Keyboard.isKeyDown(Keyboard.KEY_RSHIFT)) keys |= SHIFT;
        if (Keyboard.isKeyDown(Keyboard.KEY_LCONTROL) || Keyboard.isKeyDown(Keyboard.KEY_RCONTROL)) keys |= CONTROL;
        if (Keyboard.isKeyDown(Keyboard.KEY_LMENU) || Keyboard.isKeyDown(Keyboard.KEY_RMENU)) keys |= ALT;
        return keys;
    }

    private static boolean isDisplayLookedAt(Minecraft mc, TileItemDisplay display, Panel panel, Vec3 eye, Vec3 look) {
        final MovingObjectPosition hit = mc.objectMouseOver;
        final boolean hitSomething = hit != null && hit.typeOfHit != MovingObjectPosition.MovingObjectType.MISS;
        if (hitSomething && hit.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK
            && hit.blockX == display.xCoord
            && hit.blockY == display.yCoord
            && hit.blockZ == display.zCoord) {
            return true;
        }
        if (panel.itemRadius <= 0) return false;
        final double dx = panel.itemX - eye.xCoord, dy = panel.itemY - eye.yCoord, dz = panel.itemZ - eye.zCoord;
        final double along = dx * look.xCoord + dy * look.yCoord + dz * look.zCoord;
        if (along <= 0 || along > LOOK_RANGE) return false;
        final double off = dx * dx + dy * dy + dz * dz - along * along;
        if (off > panel.itemRadius * panel.itemRadius) return false;
        final double front = along - panel.itemRadius;
        return !hitSomething || hit.hitVec == null || hit.hitVec.squareDistanceTo(eye) >= front * front;
    }

    private static void build(TileItemDisplay display, Panel panel, GameSettings gameSettings) {
        final ItemStack item = display.item;
        if (item == null) {
            panel.setContent(
                PlainContent.message(
                    EnumChatFormatting.GRAY + StatCollector.translateToLocal("powertoolclassic.item_display.empty")));
            return;
        }
        try {
            panel.setContent(tooltipBox(ItemTooltips.withShortLore(item), display.settings.showAdvanced, gameSettings));
        } catch (RuntimeException e) {
            panel.logFailure("Building an item display tooltip failed", e);
            panel.setContent(PlainContent.message(StatCollector.translateToLocal(ERROR_KEY)));
        }
    }

    // ChromaticTooltips and NEI read the advanced flag from the game settings while they build.
    private static ContentSurface.Content tooltipBox(ItemStack item, boolean advanced, GameSettings gameSettings) {
        final boolean before = gameSettings.advancedItemTooltips;
        gameSettings.advancedItemTooltips = advanced;
        try {
            if (chromaticWorks) {
                try {
                    final ContentSurface.Content box = ChromaticTooltipBox.create(item);
                    if (box != null) return box;
                } catch (RuntimeException | LinkageError e) {
                    chromaticWorks = false;
                    PowerToolClassic.LOG
                        .error("ChromaticTooltips failed, item displays use plain tooltips from now", e);
                }
            }
            return ClientMods.neiLoaded ? new NeiTooltipBox(item, advanced) : new PlainTooltipBox(item, advanced);
        } finally {
            gameSettings.advancedItemTooltips = before;
        }
    }

    @SubscribeEvent
    public void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        if (Minecraft.getMinecraft().theWorld == null || !OffscreenCanvas.isAvailable()) return;
        PANELS.paint(0, ERROR_KEY);
    }

    private static class Panel extends ScreenPanel {

        private int builtRevision = -1, builtScale, builtKeys, hiddenTicks;
        private boolean builtAdvanced;
        private int drawFailed = -1;
        private double itemX, itemY, itemZ, itemRadius;
        private EntityItem entity;
        private ItemStack entityItem;

        private Panel() {
            plateless = true;
            centered = true;
        }

        private EntityItem entity(TileItemDisplay display) {
            if (entity == null || entityItem != display.item || entity.worldObj != display.getWorldObj()) {
                entityItem = display.item;
                entity = new EntityItem(display.getWorldObj(), 0, 0, 0, display.item);
                entity.hoverStart = 0;
            }
            return entity;
        }
    }
}
