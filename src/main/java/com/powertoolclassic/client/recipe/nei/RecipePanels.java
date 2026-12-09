package com.powertoolclassic.client.recipe.nei;

import java.awt.Dimension;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.IReloadableResourceManager;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.StatCollector;
import net.minecraft.util.Vec3;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.WorldEvent;

import org.lwjgl.opengl.GL11;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.powertoolclassic.PowerToolClassic;
import com.powertoolclassic.client.panel.OffscreenCanvas;
import com.powertoolclassic.client.panel.WorldPanel;
import com.powertoolclassic.client.panel.WorldPanel.Pose;
import com.powertoolclassic.client.recipe.theme.RecipeThemes;
import com.powertoolclassic.recipe.TileRecipeDisplay;
import com.powertoolclassic.recipe.TileRecipeDisplay.DisplaySettings;

import codechicken.nei.recipe.GuiCraftingRecipe;
import codechicken.nei.recipe.GuiUsageRecipe;
import codechicken.nei.recipe.Recipe.RecipeId;
import codechicken.nei.recipe.RecipeHandlerRef;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;

public class RecipePanels {

    private static final int PIXELS_PER_UNIT = 4;
    private static final double HOVER_RANGE_BLOCKS = 8;
    private static final double SMOOTH_ANIMATION_BLOCKS = 12;
    private static final int MAX_SMOOTH_PANELS = 3;
    private static final int MOUSE_KEY_OFFSET = 100;
    private static final String NEI_ITEM_ID = "item";
    private static final String UNRESOLVED_KEY = "powertoolclassic.recipe_display.unresolved";
    private static final int MAX_RENDERS_PER_FRAME = 4;
    private static final int MAX_RESOLVES_PER_FRAME = 1;
    private static final long RELEASE_AFTER_MS = 60_000;
    private static final int MAX_PANELS = 32;
    private static final float TOOLTIP_OFFSET_FACTOR = -1, TOOLTIP_OFFSET_UNITS = -10;

    // A weak map would drop panels of unloaded tiles without deleting their framebuffers.
    private static final Map<TileRecipeDisplay, Panel> PANELS = new Reference2ObjectOpenHashMap<>();
    private static final List<Panel> REDRAW_QUEUE = new ObjectArrayList<>();
    private static final List<Panel> VISIBLE = new ObjectArrayList<>();
    private static final Comparator<Panel> NEAREST_FIRST = Comparator
        .comparingDouble(panel -> panel.viewerDistanceSquared);
    private static final RecipePanels INSTANCE = new RecipePanels();

    private static long frame;

    private RecipePanels() {}

    public static void register() {
        RecipeThemes.register(DisplaySettings.DEFAULT_THEME, new NeiPreviewTheme());
        MinecraftForge.EVENT_BUS.register(INSTANCE);
        ((IReloadableResourceManager) Minecraft.getMinecraft()
            .getResourceManager()).registerReloadListener(manager -> releaseAll());
        FMLCommonHandler.instance()
            .bus()
            .register(INSTANCE);
    }

    public static String getRecipeName(TileRecipeDisplay display) {
        final Panel panel = PANELS.get(display);
        if (panel == null || panel.surface == null || !panel.showsRecipe(display.recipe)) return null;
        return panel.surface.getRecipeName();
    }

    public static String renderOrGetProblemKey(TileRecipeDisplay display, double relX, double relY, double relZ,
        Pose pose) {
        if (!OffscreenCanvas.isAvailable()) return "powertoolclassic.recipe_display.no_framebuffer";
        Panel panel = PANELS.get(display);
        if (panel == null || !panel.showsRecipe(display.recipe) || !panel.theme.equals(display.settings.theme)) {
            if (panel != null) panel.release();
            panel = new Panel(display.recipe, display.settings.theme);
            PANELS.put(display, panel);
        }
        final DisplaySettings settings = display.settings;
        final boolean viewedFromBack = WorldPanel.isViewedFromBack(pose, relX, relY, relZ);
        final boolean mounted = settings.isMounted();
        final boolean hidden = viewedFromBack && !settings.showsBothSides();
        panel.lastRenderedFrame = frame;
        panel.lastRenderedMillis = Minecraft.getSystemTime();
        if (!hidden) panel.lastSeenFrame = frame;
        panel.anchorX = display.xCoord + settings.centerX();
        panel.anchorY = display.yCoord + settings.centerY();
        panel.anchorZ = display.zCoord + settings.centerZ();
        panel.pose = pose;
        panel.unit = WorldPanel.unit(settings);
        panel.frameCenterOffset = 0;
        panel.showsBothSides = settings.showsBothSides();
        panel.itemTooltips = settings.itemTooltips;
        panel.clickLookup = settings.clickLookup;
        if (panel.failed) {
            if (!panel.fallbackCanvas.isReady()) return UNRESOLVED_KEY;
            if (hidden) return null;
            if (mounted) panel.unit = WorldPanel.mountedUnit(panel.fallbackSize.width, panel.fallbackSize.height);
            drawFallback(panel, relX, relY, relZ, viewedFromBack);
            return null;
        }
        if (hidden || panel.surface == null || !panel.surface.isReady()) return null;
        final RecipeSurface surface = panel.surface;
        if (mounted) {
            panel.unit = WorldPanel.mountedUnit(surface.getFrameWidth(), surface.getFrameHeight());
            panel.frameCenterOffset = surface.getFrameCenterOffset();
        }
        final float top = surface.getHeight() / 2F + surface.getMarginY() - panel.frameCenterOffset;
        final float edge = surface.getWidth() / 2F + surface.getMarginX();
        final float left = viewedFromBack ? edge : -edge;
        final float right = viewedFromBack ? left - surface.getCanvasWidth() : left + surface.getCanvasWidth();
        WorldPanel.drawCanvas(
            surface.getCanvas(),
            relX,
            relY,
            relZ,
            pose,
            panel.unit,
            left,
            top,
            right,
            top - surface.getCanvasHeight());
        if (surface.hasTooltip() && surface.getTooltipCanvas()
            .isReady()) drawTooltip(panel, relX, relY, relZ, viewedFromBack);
        return null;
    }

    private static void drawFallback(Panel panel, double relX, double relY, double relZ, boolean viewedFromBack) {
        final float halfWidth = panel.fallbackSize.width / 2F, halfHeight = panel.fallbackSize.height / 2F;
        final float left = viewedFromBack ? halfWidth : -halfWidth;
        WorldPanel.drawCanvas(
            panel.fallbackCanvas,
            relX,
            relY,
            relZ,
            panel.pose,
            panel.unit,
            left,
            halfHeight,
            -left,
            -halfHeight);
    }

    private static void drawTooltip(Panel panel, double relX, double relY, double relZ, boolean viewedFromBack) {
        final RecipeSurface surface = panel.surface;
        final float left = viewedFromBack ? surface.getWidth() / 2F - surface.getTooltipLeft()
            : surface.getTooltipLeft() - surface.getWidth() / 2F;
        final float right = viewedFromBack ? left - surface.getTooltipWidth() : left + surface.getTooltipWidth();
        final float top = surface.getHeight() / 2F - surface.getTooltipTop() - panel.frameCenterOffset;
        GL11.glPushAttrib(GL11.GL_POLYGON_BIT);
        try {
            // Lifts the tooltip off the panel quad it shares a plane with.
            GL11.glEnable(GL11.GL_POLYGON_OFFSET_FILL);
            GL11.glPolygonOffset(TOOLTIP_OFFSET_FACTOR, TOOLTIP_OFFSET_UNITS);
            WorldPanel.drawCanvas(
                surface.getTooltipCanvas(),
                relX,
                relY,
                relZ,
                panel.pose,
                panel.unit,
                left,
                top,
                right,
                top - surface.getTooltipHeight());
        } finally {
            GL11.glPopAttrib();
        }
    }

    @SubscribeEvent
    public void onMouseClick(MouseEvent event) {
        final Minecraft mc = Minecraft.getMinecraft();
        if (!event.buttonstate || mc.currentScreen != null || mc.thePlayer == null) return;
        if (event.button - MOUSE_KEY_OFFSET != mc.gameSettings.keyBindUseItem.getKeyCode()) return;
        final Panel panel = nearestHoveredPanel();
        if (panel == null || isClickTakenByCrosshairTarget(mc, panel)) return;
        final ItemStack stack = panel.surface.getStackAt(panel.hoverX, panel.hoverY);
        if (stack == null) return;
        final ItemStack query = stack.copy();
        final boolean opened = mc.thePlayer.isSneaking() ? GuiUsageRecipe.openRecipeGui(NEI_ITEM_ID, query)
            : GuiCraftingRecipe.openRecipeGui(NEI_ITEM_ID, query);
        if (opened) event.setCanceled(true);
    }

    // Levers, buttons and entities in front of the display keep the click; the hover ray ignores them.
    private static boolean isClickTakenByCrosshairTarget(Minecraft mc, Panel panel) {
        final MovingObjectPosition target = mc.objectMouseOver;
        if (target == null || target.typeOfHit == MovingObjectPosition.MovingObjectType.MISS) return false;
        if (target.typeOfHit == MovingObjectPosition.MovingObjectType.ENTITY) return true;
        if (mc.theWorld.getTileEntity(target.blockX, target.blockY, target.blockZ) instanceof TileRecipeDisplay) {
            return false;
        }
        return target.hitVec.distanceTo(mc.renderViewEntity.getPosition(1F)) < panel.hoverDistance;
    }

    private static Panel nearestHoveredPanel() {
        Panel nearest = null;
        for (Panel panel : PANELS.values()) {
            if (!panel.clickLookup || panel.failed || panel.surface == null) continue;
            if (panel.hoverX == RecipeSurface.NO_MOUSE || frame - panel.lastSeenFrame > 1) continue;
            if (nearest == null || panel.hoverDistance < nearest.hoverDistance) nearest = panel;
        }
        return nearest;
    }

    @SubscribeEvent
    public void onWorldUnload(WorldEvent.Unload event) {
        if (event.world.isRemote) releaseAll();
    }

    // Also runs after a language or resource pack change, so every page is drawn again with the new text.
    private static void releaseAll() {
        for (Panel panel : PANELS.values()) {
            panel.release();
        }
        PANELS.clear();
    }

    @SubscribeEvent
    public void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        frame++;
        final Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld == null || mc.renderViewEntity == null || !OffscreenCanvas.isAvailable()) return;
        evictOverflow();
        int resolves = 0;
        REDRAW_QUEUE.clear();
        VISIBLE.clear();
        final Iterator<Map.Entry<TileRecipeDisplay, Panel>> iterator = PANELS.entrySet()
            .iterator();
        while (iterator.hasNext()) {
            final Map.Entry<TileRecipeDisplay, Panel> entry = iterator.next();
            final TileRecipeDisplay display = entry.getKey();
            final Panel panel = entry.getValue();
            final long unrenderedFrames = frame - panel.lastRenderedFrame;
            if (Minecraft.getSystemTime() - panel.lastRenderedMillis > RELEASE_AFTER_MS || display.isInvalid()
                || display.getWorldObj() != mc.theWorld) {
                panel.release();
                iterator.remove();
                continue;
            }
            if (unrenderedFrames > 1) continue;
            if (panel.failed) {
                panel.paintFallback();
                continue;
            }
            if (panel.surface == null) {
                if (resolves++ < MAX_RESOLVES_PER_FRAME) panel.resolve();
                continue;
            }
            if (frame - panel.lastSeenFrame > 1) continue;
            panel.viewerDistanceSquared = mc.renderViewEntity
                .getDistanceSq(panel.anchorX, panel.anchorY, panel.anchorZ);
            VISIBLE.add(panel);
        }
        if (VISIBLE.size() > MAX_SMOOTH_PANELS) VISIBLE.sort(NEAREST_FIRST);
        for (int i = 0; i < VISIBLE.size(); i++) {
            final Panel panel = VISIBLE.get(i);
            try {
                updateHover(mc, panel, event.renderTickTime);
                final boolean smooth = panel.hoverX != RecipeSurface.NO_MOUSE || i < MAX_SMOOTH_PANELS
                    && panel.viewerDistanceSquared <= SMOOTH_ANIMATION_BLOCKS * SMOOTH_ANIMATION_BLOCKS;
                if (panel.surface.stepAnimation(smooth)) panel.needsRedraw = true;
                if (panel.shownHoverX != panel.hoverX || panel.shownHoverY != panel.hoverY) panel.needsRedraw = true;
                if (panel.needsRedraw || !panel.surface.isReady()) REDRAW_QUEUE.add(panel);
                else if (panel.surface.isTooltipAnimated()) panel.paintTooltip();
            } catch (RuntimeException e) {
                panel.fail(e);
            }
        }
        VISIBLE.clear();
        // Panels past the budget keep their request, and the longest waiting ones go first on the next frame.
        if (REDRAW_QUEUE.size() > MAX_RENDERS_PER_FRAME) {
            REDRAW_QUEUE.sort(Comparator.comparingLong(panel -> panel.lastRedrawFrame));
        }
        for (int i = 0; i < REDRAW_QUEUE.size() && i < MAX_RENDERS_PER_FRAME; i++) {
            REDRAW_QUEUE.get(i)
                .redraw();
        }
        REDRAW_QUEUE.clear();
    }

    private static void evictOverflow() {
        int excess = PANELS.size() - MAX_PANELS;
        if (excess <= 0) return;
        final List<TileRecipeDisplay> idle = new ObjectArrayList<>();
        for (Map.Entry<TileRecipeDisplay, Panel> entry : PANELS.entrySet()) {
            if (frame - entry.getValue().lastRenderedFrame > 1) idle.add(entry.getKey());
        }
        idle.sort(Comparator.comparingLong(display -> PANELS.get(display).lastRenderedMillis));
        for (int i = 0; i < idle.size() && excess > 0; i++, excess--) {
            PANELS.remove(idle.get(i))
                .release();
        }
    }

    private static void updateHover(Minecraft mc, Panel panel, float partialTicks) {
        panel.hoverX = panel.hoverY = RecipeSurface.NO_MOUSE;
        if (!panel.itemTooltips && !panel.clickLookup) return;
        final EntityLivingBase viewer = mc.renderViewEntity;
        final Vec3 eye = viewer.getPosition(partialTicks);
        final Vec3 look = viewer.getLook(partialTicks);
        final double[] localEye = WorldPanel
            .toLocal(panel.pose, eye.xCoord - panel.anchorX, eye.yCoord - panel.anchorY, eye.zCoord - panel.anchorZ);
        final double[] direction = WorldPanel.toLocal(panel.pose, look.xCoord, look.yCoord, look.zCoord);
        final boolean viewedFromBack = localEye[2] < 0;
        if ((viewedFromBack && !panel.showsBothSides) || Math.abs(direction[2]) < 1.0E-6) return;
        final double t = -localEye[2] / direction[2];
        if (t <= 0 || t > HOVER_RANGE_BLOCKS) return;
        final double hitX = (localEye[0] + direction[0] * t) / panel.unit;
        final double hitY = (localEye[1] + direction[1] * t) / panel.unit;
        final RecipeSurface surface = panel.surface;
        final double halfWidth = surface.getWidth() / 2.0;
        final double layoutX = viewedFromBack ? halfWidth - hitX : hitX + halfWidth;
        final double layoutY = surface.getHeight() / 2.0 - panel.frameCenterOffset - hitY;
        if (layoutX < 0 || layoutX > surface.getWidth() || layoutY < 0 || layoutY > surface.getHeight()) return;
        final Vec3 hit = Vec3.createVectorHelper(
            eye.xCoord + look.xCoord * t,
            eye.yCoord + look.yCoord * t,
            eye.zCoord + look.zCoord * t);
        final MovingObjectPosition blocked = mc.theWorld
            .func_147447_a(Vec3.createVectorHelper(eye.xCoord, eye.yCoord, eye.zCoord), hit, false, true, false);
        if (blocked != null && blocked.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK) return;
        panel.hoverDistance = t;
        panel.hoverX = (int) layoutX;
        panel.hoverY = (int) layoutY;
    }

    private static RecipeHandlerRef resolveRecipe(String json) {
        final RecipeId id = parseRecipeId(json);
        return id == null ? null : RecipeHandlerRef.of(id);
    }

    private static RecipeId parseRecipeId(String json) {
        final JsonObject object;
        try {
            object = new JsonParser().parse(json)
                .getAsJsonObject();
        } catch (JsonParseException | IllegalStateException e) {
            PowerToolClassic.LOG.warn("Stored recipe id is not valid JSON: {}", json, e);
            return null;
        }
        return RecipeId.of(object);
    }

    private static ItemStack storedResult(String json) {
        final RecipeId id = parseRecipeId(json);
        final ItemStack result = id == null ? null : id.getResult();
        if (result == null || result.getItem() == null) return null;
        final ItemStack single = result.copy();
        single.stackSize = 1;
        return single;
    }

    private static class Panel {

        private String recipe;
        private final String theme;
        private RecipeSurface surface;
        private boolean failed;
        private boolean needsRedraw;
        private long lastRenderedFrame, lastSeenFrame, lastRedrawFrame;
        private long lastRenderedMillis = Minecraft.getSystemTime();
        private double anchorX, anchorY, anchorZ, viewerDistanceSquared;
        private float unit, frameCenterOffset;
        private Pose pose = Pose.ofYaw(0);
        private boolean showsBothSides, itemTooltips, clickLookup;
        private double hoverDistance;
        private int hoverX = RecipeSurface.NO_MOUSE, hoverY = RecipeSurface.NO_MOUSE;
        private int shownHoverX = RecipeSurface.NO_MOUSE, shownHoverY = RecipeSurface.NO_MOUSE;
        private int tooltipFailedX = RecipeSurface.NO_MOUSE, tooltipFailedY = RecipeSurface.NO_MOUSE;
        private final OffscreenCanvas fallbackCanvas = new OffscreenCanvas();
        private Dimension fallbackSize;
        private boolean fallbackAttempted;

        // Each tile resync brings an equal but new string; adopting it keeps later checks to a reference compare.
        private boolean showsRecipe(String current) {
            if (recipe == current) return true;
            if (!recipe.equals(current)) return false;
            recipe = current;
            return true;
        }

        private Panel(String recipe, String theme) {
            this.recipe = recipe;
            this.theme = theme;
        }

        private void resolve() {
            try {
                final RecipeHandlerRef ref = resolveRecipe(recipe);
                if (ref == null) {
                    failed = true;
                    return;
                }
                surface = new RecipeSurface(ref, RecipeThemes.get(theme));
            } catch (RuntimeException e) {
                PowerToolClassic.LOG.error("Rebuilding recipe {} failed", recipe, e);
                failed = true;
            }
        }

        private void redraw() {
            try {
                surface.redraw(PIXELS_PER_UNIT, hoverX, hoverY);
                updateTooltip();
                shownHoverX = hoverX;
                shownHoverY = hoverY;
                needsRedraw = false;
                lastRedrawFrame = frame;
            } catch (RuntimeException e) {
                fail(e);
            }
        }

        // A broken tooltip only hides itself; the page keeps drawing.
        private void updateTooltip() {
            if (hoverX != RecipeSurface.NO_MOUSE && hoverX == tooltipFailedX && hoverY == tooltipFailedY) return;
            try {
                if (itemTooltips) surface.updateTooltip(hoverX, hoverY);
                else surface.updateTooltip(RecipeSurface.NO_MOUSE, RecipeSurface.NO_MOUSE);
                surface.paintTooltip(PIXELS_PER_UNIT);
            } catch (RuntimeException e) {
                tooltipFailed(e);
            }
        }

        private void paintTooltip() {
            try {
                surface.paintTooltip(PIXELS_PER_UNIT);
            } catch (RuntimeException e) {
                tooltipFailed(e);
            }
        }

        private void tooltipFailed(RuntimeException e) {
            PowerToolClassic.LOG.warn("Item tooltip on recipe {} failed", recipe, e);
            surface.releaseTooltip();
            tooltipFailedX = hoverX;
            tooltipFailedY = hoverY;
        }

        private void fail(RuntimeException e) {
            PowerToolClassic.LOG.error("Drawing recipe {} failed", recipe, e);
            release();
            failed = true;
        }

        private void paintFallback() {
            if (fallbackAttempted) return;
            fallbackAttempted = true;
            try {
                final ItemStack result = storedResult(recipe);
                if (result == null) return;
                fallbackSize = RecipeSurface.paintFallback(
                    fallbackCanvas,
                    RecipeThemes.get(theme),
                    result,
                    StatCollector.translateToLocal(UNRESOLVED_KEY),
                    PIXELS_PER_UNIT);
            } catch (RuntimeException e) {
                PowerToolClassic.LOG.warn("Drawing the stored result of recipe {} failed", recipe, e);
                fallbackCanvas.release();
            }
        }

        private void release() {
            if (surface != null) surface.release();
            surface = null;
            fallbackCanvas.release();
            fallbackAttempted = false;
        }
    }
}
