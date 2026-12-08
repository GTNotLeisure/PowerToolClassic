package com.holoboard.client.recipe.nei;

import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.WorldEvent;

import org.lwjgl.opengl.GL11;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.holoboard.HoloBoard;
import com.holoboard.client.panel.OffscreenCanvas;
import com.holoboard.client.panel.WorldPanel;
import com.holoboard.recipe.TileRecipeDisplay;
import com.holoboard.recipe.TileRecipeDisplay.DisplaySettings;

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
    private static final int MAX_RENDERS_PER_FRAME = 4;
    private static final int MAX_RESOLVES_PER_FRAME = 1;
    private static final long RELEASE_AFTER_MS = 60_000;
    private static final float TOOLTIP_OFFSET_FACTOR = -1, TOOLTIP_OFFSET_UNITS = -10;

    // A weak map would drop panels of unloaded tiles without deleting their framebuffers.
    private static final Map<TileRecipeDisplay, Panel> PANELS = new Reference2ObjectOpenHashMap<>();
    private static final List<Panel> REDRAW_QUEUE = new ObjectArrayList<>();
    private static final RecipePanels INSTANCE = new RecipePanels();

    private static long frame;

    private RecipePanels() {}

    public static void register() {
        MinecraftForge.EVENT_BUS.register(INSTANCE);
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
        float yaw) {
        if (!OffscreenCanvas.isAvailable()) return "holoboard.recipe_display.no_framebuffer";
        Panel panel = PANELS.get(display);
        if (panel == null || !panel.showsRecipe(display.recipe)) {
            if (panel != null) panel.release();
            panel = new Panel(display.recipe);
            PANELS.put(display, panel);
        }
        final DisplaySettings settings = display.settings;
        final boolean viewedFromBack = WorldPanel.isViewedFromBack(yaw, relX, relZ);
        final boolean hidden = viewedFromBack && !settings.showsBothSides();
        panel.lastRenderedFrame = frame;
        panel.lastRenderedMillis = Minecraft.getSystemTime();
        if (!hidden) panel.lastSeenFrame = frame;
        panel.anchorX = display.xCoord + 0.5 + settings.offsetXBlocks();
        panel.anchorY = display.yCoord + 0.5 + settings.offsetYBlocks();
        panel.anchorZ = display.zCoord + 0.5 + settings.offsetZBlocks();
        panel.unit = WorldPanel.unit(settings);
        panel.yaw = yaw;
        panel.doubleSided = settings.showsBothSides();
        panel.itemTooltips = settings.itemTooltips;
        if (panel.failed) return "holoboard.recipe_display.unresolved";
        if (hidden || panel.surface == null || !panel.surface.isReady()) return null;
        final RecipeSurface surface = panel.surface;
        final float top = surface.getHeight() / 2F + surface.getMarginY();
        final float edge = surface.getWidth() / 2F + surface.getMarginX();
        final float left = viewedFromBack ? edge : -edge;
        final float right = viewedFromBack ? left - surface.getCanvasWidth() : left + surface.getCanvasWidth();
        WorldPanel.drawCanvas(
            surface.getCanvas(),
            relX,
            relY,
            relZ,
            yaw,
            panel.unit,
            left,
            top,
            right,
            top - surface.getCanvasHeight());
        if (surface.hasTooltip() && surface.getTooltipCanvas()
            .isReady()) drawTooltip(panel, relX, relY, relZ, yaw, viewedFromBack);
        return null;
    }

    private static void drawTooltip(Panel panel, double relX, double relY, double relZ, float yaw,
        boolean viewedFromBack) {
        final RecipeSurface surface = panel.surface;
        final float left = viewedFromBack ? surface.getWidth() / 2F - surface.getTooltipLeft()
            : surface.getTooltipLeft() - surface.getWidth() / 2F;
        final float right = viewedFromBack ? left - surface.getTooltipWidth() : left + surface.getTooltipWidth();
        final float top = surface.getHeight() / 2F - surface.getTooltipTop();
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
                yaw,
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
    public void onWorldUnload(WorldEvent.Unload event) {
        if (!event.world.isRemote) return;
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
        int resolves = 0;
        REDRAW_QUEUE.clear();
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
            if (unrenderedFrames > 1 || panel.failed) continue;
            if (panel.surface == null) {
                if (resolves++ < MAX_RESOLVES_PER_FRAME) panel.resolve();
                continue;
            }
            if (frame - panel.lastSeenFrame > 1) continue;
            try {
                updateHover(mc, panel, event.renderTickTime);
                if (panel.surface.stepAnimation(isSmooth(mc, panel))) panel.needsRedraw = true;
                if (panel.shownHoverX != panel.hoverX || panel.shownHoverY != panel.hoverY) panel.needsRedraw = true;
                if (panel.needsRedraw || !panel.surface.isReady()) REDRAW_QUEUE.add(panel);
                else if (panel.surface.isTooltipAnimated()) panel.paintTooltip();
            } catch (RuntimeException e) {
                panel.fail(e);
            }
        }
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

    private static boolean isSmooth(Minecraft mc, Panel panel) {
        if (panel.hoverX != RecipeSurface.NO_MOUSE) return true;
        final EntityLivingBase viewer = mc.renderViewEntity;
        final double dx = viewer.posX - panel.anchorX, dy = viewer.posY - panel.anchorY,
            dz = viewer.posZ - panel.anchorZ;
        return dx * dx + dy * dy + dz * dz <= SMOOTH_ANIMATION_BLOCKS * SMOOTH_ANIMATION_BLOCKS;
    }

    private static void updateHover(Minecraft mc, Panel panel, float partialTicks) {
        panel.hoverX = panel.hoverY = RecipeSurface.NO_MOUSE;
        if (!panel.itemTooltips) return;
        final EntityLivingBase viewer = mc.renderViewEntity;
        final Vec3 eye = viewer.getPosition(partialTicks);
        final Vec3 look = viewer.getLook(partialTicks);
        final double[] localEye = WorldPanel
            .toLocal(panel.yaw, eye.xCoord - panel.anchorX, eye.yCoord - panel.anchorY, eye.zCoord - panel.anchorZ);
        final double[] direction = WorldPanel.toLocal(panel.yaw, look.xCoord, look.yCoord, look.zCoord);
        final boolean viewedFromBack = localEye[2] < 0;
        if ((viewedFromBack && !panel.doubleSided) || Math.abs(direction[2]) < 1.0E-6) return;
        final double t = -localEye[2] / direction[2];
        if (t <= 0 || t > HOVER_RANGE_BLOCKS) return;
        final double hitX = (localEye[0] + direction[0] * t) / panel.unit;
        final double hitY = (localEye[1] + direction[1] * t) / panel.unit;
        final RecipeSurface surface = panel.surface;
        final double halfWidth = surface.getWidth() / 2.0;
        final double layoutX = viewedFromBack ? halfWidth - hitX : hitX + halfWidth;
        final double layoutY = surface.getHeight() / 2.0 - hitY;
        if (layoutX < 0 || layoutX > surface.getWidth() || layoutY < 0 || layoutY > surface.getHeight()) return;
        final Vec3 hit = Vec3.createVectorHelper(
            eye.xCoord + look.xCoord * t,
            eye.yCoord + look.yCoord * t,
            eye.zCoord + look.zCoord * t);
        final MovingObjectPosition blocked = mc.theWorld
            .func_147447_a(Vec3.createVectorHelper(eye.xCoord, eye.yCoord, eye.zCoord), hit, false, true, false);
        if (blocked != null && blocked.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK) return;
        panel.hoverX = (int) layoutX;
        panel.hoverY = (int) layoutY;
    }

    private static RecipeHandlerRef resolveRecipe(String json) {
        final JsonObject object;
        try {
            object = new JsonParser().parse(json)
                .getAsJsonObject();
        } catch (JsonParseException | IllegalStateException e) {
            HoloBoard.LOG.warn("Stored recipe id is not valid JSON: {}", json, e);
            return null;
        }
        final RecipeId id = RecipeId.of(object);
        return id == null ? null : RecipeHandlerRef.of(id);
    }

    private static class Panel {

        private String recipe;
        private RecipeSurface surface;
        private boolean failed;
        private boolean needsRedraw;
        private long lastRenderedFrame, lastSeenFrame, lastRedrawFrame;
        private long lastRenderedMillis = Minecraft.getSystemTime();
        private double anchorX, anchorY, anchorZ;
        private float unit, yaw;
        private boolean doubleSided, itemTooltips;
        private int hoverX = RecipeSurface.NO_MOUSE, hoverY = RecipeSurface.NO_MOUSE;
        private int shownHoverX = RecipeSurface.NO_MOUSE, shownHoverY = RecipeSurface.NO_MOUSE;
        private int tooltipFailedX = RecipeSurface.NO_MOUSE, tooltipFailedY = RecipeSurface.NO_MOUSE;

        // Each tile resync brings an equal but new string; adopting it keeps later checks to a reference compare.
        private boolean showsRecipe(String current) {
            if (recipe == current) return true;
            if (!recipe.equals(current)) return false;
            recipe = current;
            return true;
        }

        private Panel(String recipe) {
            this.recipe = recipe;
        }

        private void resolve() {
            try {
                final RecipeHandlerRef ref = resolveRecipe(recipe);
                if (ref == null) {
                    failed = true;
                    return;
                }
                surface = new RecipeSurface(ref);
            } catch (RuntimeException e) {
                HoloBoard.LOG.error("Rebuilding recipe {} failed", recipe, e);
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
                surface.updateTooltip(hoverX, hoverY);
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
            HoloBoard.LOG.warn("Item tooltip on recipe {} failed", recipe, e);
            surface.releaseTooltip();
            tooltipFailedX = hoverX;
            tooltipFailedY = hoverY;
        }

        private void fail(RuntimeException e) {
            HoloBoard.LOG.error("Drawing recipe {} failed", recipe, e);
            release();
            failed = true;
        }

        private void release() {
            if (surface != null) surface.release();
            surface = null;
        }
    }
}
