package com.powertoolclassic.client.recipe.nei;

import java.awt.Dimension;
import java.util.Comparator;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.StatCollector;
import net.minecraft.util.Vec3;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.common.MinecraftForge;

import org.lwjgl.opengl.GL11;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.powertoolclassic.Config;
import com.powertoolclassic.PowerToolClassic;
import com.powertoolclassic.client.panel.OffscreenCanvas;
import com.powertoolclassic.client.panel.PanelDraw;
import com.powertoolclassic.client.panel.PanelStore;
import com.powertoolclassic.panel.PanelGeometry;
import com.powertoolclassic.panel.PanelGeometry.Pose;
import com.powertoolclassic.recipe.TileRecipeDisplay;
import com.powertoolclassic.recipe.TileRecipeDisplay.RecipeSettings;

import codechicken.nei.NEIClientConfig;
import codechicken.nei.recipe.GuiCraftingRecipe;
import codechicken.nei.recipe.GuiUsageRecipe;
import codechicken.nei.recipe.ICraftingHandler;
import codechicken.nei.recipe.Recipe.RecipeId;
import codechicken.nei.recipe.RecipeHandlerRef;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;

public class RecipePanels {

    private static final int PIXELS_PER_UNIT = 4;
    // Past twice the sharp distance mipmaps already show a panel at half size or less, so a half-size paint looks the
    // same and holds a quarter of the video memory.
    private static final int FAR_PIXELS_PER_UNIT = 2;
    private static final double MIN_FAR_PAINT_BLOCKS = 32, NEAR_RETURN_SHARE = 0.8;
    private static final double HOVER_RANGE_BLOCKS = 8;
    private static final double SMOOTH_ANIMATION_BLOCKS = 12;
    private static final int MAX_SMOOTH_PANELS = 3;
    private static final int MOUSE_KEY_OFFSET = 100;
    private static final String NEI_ITEM_ID = "item";
    private static final String UNRESOLVED_KEY = "powertoolclassic.recipe_display.unresolved";
    private static final int MAX_RENDERS_PER_FRAME = 4;
    private static final int MAX_RESOLVES_PER_FRAME = 1;
    private static final long RELEASE_AFTER_MS = 10_000, IDLE_AFTER_MS = 100;
    private static final int MAX_PANELS = 32;
    private static final float TOOLTIP_OFFSET_FACTOR = -1, TOOLTIP_OFFSET_UNITS = -10;

    private static final PanelStore<TileRecipeDisplay, Panel> PANELS = new PanelStore<>(
        MAX_PANELS,
        IDLE_AFTER_MS,
        RELEASE_AFTER_MS);
    private static final List<Panel> REDRAW_QUEUE = new ObjectArrayList<>();
    private static final List<Panel> VISIBLE = new ObjectArrayList<>();
    private static final Comparator<Panel> LONGEST_WAITING_FIRST = Comparator
        .comparingLong(panel -> panel.lastRedrawFrame);
    private static final Comparator<Panel> NEAREST_FIRST = Comparator
        .comparingDouble(panel -> panel.viewerDistanceSquared);
    private static final RecipePanels INSTANCE = new RecipePanels();

    private static long frame;
    private static int resolves;

    private RecipePanels() {}

    public static void register() {
        MinecraftForge.EVENT_BUS.register(INSTANCE);
        PANELS.register();
        FMLCommonHandler.instance()
            .bus()
            .register(INSTANCE);
    }

    public static String getRecipeName(TileRecipeDisplay display) {
        final Panel panel = PANELS.peek(display);
        if (panel == null || panel.surface == null || !panel.showsRecipe(display.recipe)) return null;
        return panel.surface.getRecipeName();
    }

    public static String renderOrGetProblemKey(TileRecipeDisplay display, double relX, double relY, double relZ,
        Pose pose) {
        if (!OffscreenCanvas.isAvailable()) return "powertoolclassic.gui.no_framebuffer";
        Panel panel = PANELS.peek(display);
        if (panel == null || !panel.showsRecipe(display.recipe)) {
            panel = new Panel(display.recipe);
            PANELS.put(display, panel);
        }
        final RecipeSettings settings = display.settings;
        final boolean viewedFromBack = PanelGeometry.isViewedFromBack(pose, relX, relY, relZ);
        final boolean mounted = settings.isMounted();
        final boolean hidden = viewedFromBack && !settings.showsBothSides();
        panel.lastRenderedFrame = frame;
        panel.lastRenderedMillis = Minecraft.getSystemTime();
        if (!hidden) panel.lastSeenFrame = frame;
        panel.anchorX = display.xCoord + settings.centerX();
        panel.anchorY = display.yCoord + settings.centerY();
        panel.anchorZ = display.zCoord + settings.centerZ();
        panel.pose = pose;
        panel.unit = PanelGeometry.unit(settings);
        panel.frameCenterOffset = 0;
        panel.showsBothSides = settings.showsBothSides();
        panel.itemTooltips = settings.itemTooltips;
        panel.clickLookup = settings.clickLookup;
        if (panel.failed) {
            if (!panel.fallbackCanvas.isReady()) return UNRESOLVED_KEY;
            if (hidden) return null;
            if (mounted) panel.unit = PanelGeometry.mountedUnit(panel.fallbackSize.width, panel.fallbackSize.height);
            drawFallback(panel, relX, relY, relZ, viewedFromBack);
            return null;
        }
        if (hidden || panel.surface == null || !panel.surface.isReady()) return null;
        final RecipeSurface surface = panel.surface;
        if (mounted) {
            panel.unit = PanelGeometry.mountedUnit(surface.getFrameWidth(), surface.getFrameHeight());
            panel.frameCenterOffset = surface.getFrameCenterOffset();
        }
        final float top = surface.getHeight() / 2F + surface.getMarginY() - panel.frameCenterOffset;
        final float edge = surface.getWidth() / 2F + surface.getMarginX();
        final float left = viewedFromBack ? edge : -edge;
        final float right = viewedFromBack ? left - surface.getCanvasWidth() : left + surface.getCanvasWidth();
        PanelDraw.drawCanvas(
            surface.canvas,
            relX,
            relY,
            relZ,
            pose,
            panel.unit,
            left,
            top,
            right,
            top - surface.getCanvasHeight());
        if (surface.hasTooltip() && surface.tooltipCanvas.isReady())
            drawTooltip(panel, relX, relY, relZ, viewedFromBack);
        return null;
    }

    private static void drawFallback(Panel panel, double relX, double relY, double relZ, boolean viewedFromBack) {
        final float halfWidth = panel.fallbackSize.width / 2F, halfHeight = panel.fallbackSize.height / 2F;
        final float left = viewedFromBack ? halfWidth : -halfWidth;
        PanelDraw.drawCanvas(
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
        final float left = viewedFromBack ? surface.getWidth() / 2F - surface.tooltipLeft
            : surface.tooltipLeft - surface.getWidth() / 2F;
        final float right = viewedFromBack ? left - surface.tooltipWidth : left + surface.tooltipWidth;
        final float top = surface.getHeight() / 2F - surface.tooltipTop - panel.frameCenterOffset;
        GL11.glPushAttrib(GL11.GL_POLYGON_BIT);
        try {
            // Lifts the tooltip off the panel quad it shares a plane with.
            GL11.glEnable(GL11.GL_POLYGON_OFFSET_FILL);
            GL11.glPolygonOffset(TOOLTIP_OFFSET_FACTOR, TOOLTIP_OFFSET_UNITS);
            PanelDraw.drawCanvas(
                surface.tooltipCanvas,
                relX,
                relY,
                relZ,
                panel.pose,
                panel.unit,
                left,
                top,
                right,
                top - surface.tooltipHeight);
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
    public void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        frame++;
        final Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld == null || mc.renderViewEntity == null || !OffscreenCanvas.isAvailable()) return;
        resolves = 0;
        REDRAW_QUEUE.clear();
        VISIBLE.clear();
        PANELS.sweep(mc.theWorld, Minecraft.getSystemTime(), RecipePanels::visit);
        if (VISIBLE.size() > MAX_SMOOTH_PANELS) VISIBLE.sort(NEAREST_FIRST);
        final Vec3 eye = mc.renderViewEntity.getPosition(event.renderTickTime);
        final Vec3 look = mc.renderViewEntity.getLook(event.renderTickTime);
        for (int i = 0; i < VISIBLE.size(); i++) {
            final Panel panel = VISIBLE.get(i);
            try {
                updateHover(mc, panel, eye, look);
                final boolean smooth = panel.hoverX != RecipeSurface.NO_MOUSE || i < MAX_SMOOTH_PANELS
                    && panel.viewerDistanceSquared <= SMOOTH_ANIMATION_BLOCKS * SMOOTH_ANIMATION_BLOCKS;
                if (panel.surface.stepAnimation(smooth)) panel.needsRedraw = true;
                if (panel.shownHoverX != panel.hoverX || panel.shownHoverY != panel.hoverY) panel.needsRedraw = true;
                if (panel.wantedPixels() != panel.paintedPixels) panel.needsRedraw = true;
                if (panel.needsRedraw || !panel.surface.isReady()) REDRAW_QUEUE.add(panel);
                else if (panel.surface.isTooltipAnimated()) panel.paintTooltip();
            } catch (RuntimeException e) {
                panel.fail(e);
            }
        }
        VISIBLE.clear();
        // Panels past the budget keep their request, and the longest waiting ones go first on the next frame.
        if (REDRAW_QUEUE.size() > MAX_RENDERS_PER_FRAME) {
            REDRAW_QUEUE.sort(LONGEST_WAITING_FIRST);
        }
        for (int i = 0; i < REDRAW_QUEUE.size() && i < MAX_RENDERS_PER_FRAME; i++) {
            REDRAW_QUEUE.get(i)
                .redraw();
        }
        REDRAW_QUEUE.clear();
    }

    private static void visit(TileRecipeDisplay display, Panel panel) {
        if (frame - panel.lastRenderedFrame > 1) return;
        if (panel.failed) {
            panel.paintFallback();
            return;
        }
        if (panel.surface == null) {
            // NEI fills its handler list on its own thread after the first world join; until then nothing is found.
            if (NEIClientConfig.isLoaded() && resolves++ < MAX_RESOLVES_PER_FRAME) panel.resolve();
            return;
        }
        if (frame - panel.lastSeenFrame > 1) return;
        panel.viewerDistanceSquared = Minecraft.getMinecraft().renderViewEntity
            .getDistanceSq(panel.anchorX, panel.anchorY, panel.anchorZ);
        VISIBLE.add(panel);
    }

    private static void updateHover(Minecraft mc, Panel panel, Vec3 eye, Vec3 look) {
        panel.hoverX = panel.hoverY = RecipeSurface.NO_MOUSE;
        if (!panel.itemTooltips && !panel.clickLookup) return;
        final double[] point = PanelGeometry
            .lookPoint(panel.pose, panel.anchorX, panel.anchorY, panel.anchorZ, eye, look, HOVER_RANGE_BLOCKS);
        if (point == null) return;
        final boolean viewedFromBack = point[2] != 0;
        if (viewedFromBack && !panel.showsBothSides) return;
        final double t = point[3];
        final double hitX = point[0] / panel.unit;
        final double hitY = point[1] / panel.unit;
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

    // Not RecipeHandlerRef.of(RecipeId): its cache is a plain map that NEI also fills from its loading threads, and a
    // clash there breaks our lookup or makes NEI drop a saved favorite.
    private static RecipeHandlerRef resolveRecipe(String json) {
        for (Panel panel : PANELS.values()) {
            if (panel.surface != null && panel.recipe.equals(json)) return panel.surface.ref;
        }
        final RecipeId id = parseRecipeId(json);
        if (id == null || id.getResult() == null
            || id.getIngredients()
                .isEmpty())
            return null;
        for (ICraftingHandler handler : GuiCraftingRecipe.getCraftingHandlers("recipeId", id.getResult(), id)) {
            for (int i = 0; i < handler.numRecipes(); i++) {
                if (id.equalsIngredients(handler.getIngredientStacks(i))) return RecipeHandlerRef.of(handler, i);
            }
        }
        return null;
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

    private static class Panel implements PanelStore.StoredPanel {

        private String recipe;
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
        private int paintedPixels = PIXELS_PER_UNIT;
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
                surface = new RecipeSurface(ref, RecipeFrame.NEI_PREVIEW);
            } catch (RuntimeException e) {
                PowerToolClassic.LOG.error("Rebuilding recipe {} failed", recipe, e);
                failed = true;
            }
        }

        private int wantedPixels() {
            final double far = Math.max(MIN_FAR_PAINT_BLOCKS, 2.0 * Config.sharpDistance);
            final double edge = paintedPixels == PIXELS_PER_UNIT ? far : far * NEAR_RETURN_SHARE;
            return viewerDistanceSquared > edge * edge ? FAR_PIXELS_PER_UNIT : PIXELS_PER_UNIT;
        }

        private void redraw() {
            try {
                paintedPixels = wantedPixels();
                surface.redraw(paintedPixels, hoverX, hoverY);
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
                    RecipeFrame.NEI_PREVIEW,
                    result,
                    StatCollector.translateToLocal(UNRESOLVED_KEY),
                    PIXELS_PER_UNIT);
            } catch (RuntimeException e) {
                PowerToolClassic.LOG.warn("Drawing the stored result of recipe {} failed", recipe, e);
                fallbackCanvas.free();
            }
        }

        @Override
        public long lastUsed() {
            return lastRenderedMillis;
        }

        @Override
        public void release() {
            if (surface != null) surface.release();
            surface = null;
            fallbackCanvas.free();
            fallbackAttempted = false;
        }
    }
}
