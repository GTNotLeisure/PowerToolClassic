package com.powertoolclassic.client.recipe.nei;

import java.awt.Dimension;
import java.awt.Point;
import java.lang.reflect.Field;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.item.ItemStack;

import org.lwjgl.opengl.GL11;

import com.powertoolclassic.PowerToolClassic;
import com.powertoolclassic.client.panel.NeiTooltipBox;
import com.powertoolclassic.client.panel.NeiTooltips;
import com.powertoolclassic.client.panel.OffscreenCanvas;

import codechicken.lib.gui.GuiDraw;
import codechicken.lib.gui.GuiDraw.ITooltipLineHandler;
import codechicken.nei.NEIClientConfig;
import codechicken.nei.PositionedStack;
import codechicken.nei.guihook.GuiContainerManager;
import codechicken.nei.recipe.AcceptsFollowingTooltipLineHandler;
import codechicken.nei.recipe.Badge;
import codechicken.nei.recipe.GuiRecipeButton;
import codechicken.nei.recipe.RecipeHandlerRef;
import codechicken.nei.recipe.StackInfo;
import codechicken.nei.recipe.widget.RecipeWidget;

public class RecipeSurface {

    public static final int NO_MOUSE = -10000;

    private static final long ANIMATION_STEP_MS = 50;
    // NEI caches one handler per recipe, so displays showing the same recipe share it and must step it once.
    private static final Map<Object, Long> HANDLER_STEPS = new WeakHashMap<>();
    private static final int TOOLTIP_OFFSET = 12, TOOLTIP_PADDING = NeiTooltips.PADDING;
    private static final int TOOLTIP_LINE_HEIGHT = NeiTooltips.LINE_HEIGHT;
    private static final int FRAME_CORNER = 3;
    private static final int ICON_SIZE = 16, ICON_GAP = 4;
    private static final int FALLBACK_NOTICE_COLOR = 0xAA0000;

    private final RecipeHandlerRef ref;
    private final RecipeFrame frame;
    private final DisplayRecipeWidget widget;
    private final boolean rotating;
    public final OffscreenCanvas canvas = new OffscreenCanvas();
    public final OffscreenCanvas tooltipCanvas = new OffscreenCanvas();
    private List<Object> tooltipLines = Collections.emptyList();
    private FontRenderer tooltipFont;
    public int tooltipLeft, tooltipTop, tooltipWidth, tooltipHeight;
    private long lastAnimationStep;

    public RecipeSurface(RecipeHandlerRef ref, RecipeFrame frame) {
        this.ref = ref;
        this.frame = frame;
        this.widget = new DisplayRecipeWidget(ref);
        this.widget.showAsWidget(true);
        this.widget.update();
        this.widget.setLocation(0, 0);
        this.rotating = hasPermutations(ref.handler.getIngredientStacks(ref.recipeIndex))
            || hasPermutations(ref.handler.getAuxiliaryStacks(ref.recipeIndex))
            || hasPermutations(ref.handler.getResultStacks(ref.recipeIndex));
    }

    private static boolean hasPermutations(List<PositionedStack> stacks) {
        for (PositionedStack stack : stacks) {
            if (stack != null && stack.items.length > 1) return true;
        }
        return false;
    }

    public ItemStack getStackAt(int mouseX, int mouseY) {
        return widget.getStackMouseOver(mouseX, mouseY);
    }

    public int getWidth() {
        return widget.w;
    }

    public int getHeight() {
        return widget.h;
    }

    public int getMarginX() {
        return frame.getPadding() + frame.getBleed();
    }

    public int getMarginY() {
        return getMarginX() + frame.getTitleHeight();
    }

    public int getCanvasWidth() {
        return getWidth() + getMarginX() * 2;
    }

    public int getCanvasHeight() {
        return getHeight() + getMarginY() * 2;
    }

    public int getFrameWidth() {
        return getWidth() + frame.getPadding() * 2;
    }

    public int getFrameHeight() {
        return getHeight() + frame.getPadding() * 2 + frame.getTitleHeight();
    }

    public float getFrameCenterOffset() {
        return frame.getTitleHeight() / 2F;
    }

    public String getRecipeName() {
        return ref.handler.getRecipeName()
            .trim();
    }

    // Without smooth animation the page is redrawn only when an ingredient rotates, so a page without
    // alternatives stays as first drawn.
    public boolean stepAnimation(boolean smooth) {
        final long now = System.currentTimeMillis();
        if (now - lastAnimationStep < ANIMATION_STEP_MS) return false;
        lastAnimationStep = now;
        final Long handlerStep = HANDLER_STEPS.get(ref.handler);
        if (handlerStep == null || now - handlerStep >= ANIMATION_STEP_MS) {
            HANDLER_STEPS.put(ref.handler, now);
            ref.handler.onUpdate();
        }
        if (!smooth && !(rotating && widget.isRotationDue())) {
            widget.skipStep();
            return false;
        }
        widget.update();
        return true;
    }

    public void updateTooltip(int mouseX, int mouseY) {
        final ItemStack stack = mouseX == NO_MOUSE ? null : widget.getStackMouseOver(mouseX, mouseY);
        if (stack == null) {
            releaseTooltip();
            return;
        }
        tooltipLines = NeiTooltips.collect(() -> widget.itemTooltip(stack, mouseX, mouseY));
        tooltipFont = GuiContainerManager.getFontRenderer(stack);
        tooltipLeft = mouseX + TOOLTIP_OFFSET - TOOLTIP_PADDING;
        tooltipTop = mouseY - TOOLTIP_OFFSET - TOOLTIP_PADDING;
    }

    public boolean hasTooltip() {
        return !tooltipLines.isEmpty();
    }

    public boolean isTooltipAnimated() {
        for (Object line : tooltipLines) {
            if (line instanceof ITooltipLineHandler) return true;
        }
        return false;
    }

    public void paintTooltip(int pixelsPerUnit) {
        if (tooltipLines.isEmpty()) return;
        final NeiTooltipBox box = new NeiTooltipBox(tooltipLines, tooltipFont);
        tooltipWidth = box.getWidth();
        tooltipHeight = box.getHeight();
        tooltipCanvas.paint(
            tooltipWidth,
            tooltipHeight,
            pixelsPerUnit,
            () -> box.draw(() -> OffscreenCanvas.makeOpaque(1, 1, box.boxWidth, box.boxHeight)));
    }

    public void releaseTooltip() {
        tooltipLines = Collections.emptyList();
        tooltipCanvas.free();
    }

    private void drawLayout(int mouseX, int mouseY) {
        NeiTooltips.withScreen(() -> {
            GL11.glPushAttrib(
                GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_LIGHTING_BIT | GL11.GL_DEPTH_BUFFER_BIT);
            try {
                GuiContainerManager.enable2DRender();
                GL11.glColor4f(1, 1, 1, 1);
                drawFrame();
                GL11.glColor4f(1, 1, 1, 1);
                widget.draw(mouseX, mouseY);
                makeBoxOpaque();
            } finally {
                GL11.glPopAttrib();
            }
        });
    }

    private void drawFrame() {
        final int padding = frame.getPadding();
        frame.drawFrame(-padding, -padding - frame.getTitleHeight(), getWidth() + padding, getHeight() + padding);
        frame.drawTitle(getRecipeName(), getWidth());
    }

    public static Dimension paintFallback(OffscreenCanvas canvas, RecipeFrame frame, ItemStack result, String notice,
        int pixelsPerUnit) {
        final int bleed = frame.getBleed(), inset = frame.getPadding() + bleed;
        final FontRenderer font = Minecraft.getMinecraft().fontRenderer;
        final String name = result.getDisplayName();
        final int textX = inset + ICON_SIZE + ICON_GAP;
        final int width = textX + Math.max(font.getStringWidth(notice), font.getStringWidth(name)) + inset;
        final int height = inset * 2 + Math.max(ICON_SIZE, TOOLTIP_LINE_HEIGHT * 2 - 2);
        final int iconY = (height - ICON_SIZE) / 2;
        canvas.paint(width, height, pixelsPerUnit, () -> NeiTooltips.withScreen(() -> {
            GL11.glPushAttrib(
                GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_LIGHTING_BIT | GL11.GL_DEPTH_BUFFER_BIT);
            try {
                GuiContainerManager.enable2DRender();
                GL11.glColor4f(1, 1, 1, 1);
                frame.drawFrame(bleed, bleed, width - bleed, height - bleed);
                GuiContainerManager.drawItem(inset, iconY, result);
                GuiContainerManager.enable2DRender();
                font.drawString(notice, textX, inset, FALLBACK_NOTICE_COLOR);
                font.drawString(name, textX, inset + TOOLTIP_LINE_HEIGHT, frame.getTextColor());
                GL11.glColor4f(1, 1, 1, 1);
                OffscreenCanvas.makeOpaque(
                    bleed + FRAME_CORNER,
                    bleed + FRAME_CORNER,
                    width - bleed - FRAME_CORNER,
                    height - bleed - FRAME_CORNER);
            } finally {
                GL11.glPopAttrib();
            }
        }));
        return new Dimension(width, height);
    }

    // Font, item and NEI drawing overwrite or square the canvas alpha, but everything inside the frame lies on its
    // solid background, so the whole box is set opaque. The rounded corners stay as drawn.
    private void makeBoxOpaque() {
        final int padding = frame.getPadding();
        OffscreenCanvas.makeOpaque(
            -padding + FRAME_CORNER,
            -padding - frame.getTitleHeight() + FRAME_CORNER,
            getWidth() + padding - FRAME_CORNER,
            getHeight() + padding - FRAME_CORNER);
    }

    public boolean isReady() {
        return canvas.isReady();
    }

    public void redraw(int pixelsPerUnit, int mouseX, int mouseY) {
        canvas.paint(getCanvasWidth(), getCanvasHeight(), pixelsPerUnit, () -> {
            GL11.glTranslatef(getMarginX(), getMarginY(), 0);
            drawLayout(mouseX, mouseY);
        });
    }

    public void release() {
        canvas.free();
        releaseTooltip();
    }

    // The overlay button marks ingredients the viewer lacks, which means nothing on a display.
    private static class DisplayRecipeWidget extends RecipeWidget {

        private static final String CYCLE_TICKS = "cycleticks", VIEW_STATE = "state";
        private static Field cycleTicks, cycleState;
        private static boolean cycleTicksLookedUp;

        private DisplayRecipeWidget(RecipeHandlerRef ref) {
            super(ref);
        }

        @Override
        public List<GuiRecipeButton> getRecipeButtons() {
            return Collections.emptyList();
        }

        // NEI counts rotation steps while drawing; a skipped redraw counts its step here to keep the pace.
        private boolean isRotationDue() {
            if (lastcycle == -1 || !findCycleTicks()) return true;
            try {
                return cycleTicks.getInt(cycleHolder()) / TICKS_PER_CYCLE != lastcycle;
            } catch (IllegalAccessException | RuntimeException e) {
                loseCycleTicks(e);
                return true;
            }
        }

        private void skipStep() {
            if (!findCycleTicks()) return;
            try {
                final Object holder = cycleHolder();
                cycleTicks.setInt(holder, cycleTicks.getInt(holder) + 1);
            } catch (IllegalAccessException | RuntimeException e) {
                loseCycleTicks(e);
            }
        }

        private Object cycleHolder() throws IllegalAccessException {
            return cycleState == null ? this : cycleState.get(this);
        }

        // NEI 2.8.177 moved the rotation counter from the widget into its ViewState.
        private static boolean findCycleTicks() {
            if (cycleTicksLookedUp) return cycleTicks != null;
            cycleTicksLookedUp = true;
            try {
                Field state = null, ticks;
                try {
                    ticks = RecipeWidget.class.getDeclaredField(CYCLE_TICKS);
                } catch (NoSuchFieldException e) {
                    state = RecipeWidget.class.getDeclaredField(VIEW_STATE);
                    state.setAccessible(true);
                    ticks = state.getType()
                        .getDeclaredField(CYCLE_TICKS);
                }
                ticks.setAccessible(true);
                cycleState = state;
                cycleTicks = ticks;
                return true;
            } catch (NoSuchFieldException | RuntimeException e) {
                loseCycleTicks(e);
                return false;
            }
        }

        private static void loseCycleTicks(Exception e) {
            PowerToolClassic.LOG.warn("NEI changed its recipe rotation counter, recipe displays redraw every step", e);
            cycleTicks = null;
            cycleState = null;
        }

        // NEI adds badge and per-stack lines in its recipe screen code, which needs an open GuiRecipe, so the
        // display assembles the same lines itself.
        private List<String> itemTooltip(ItemStack stack, int mouseX, int mouseY) {
            List<String> tooltip = NeiTooltips.base(stack, Minecraft.getMinecraft().gameSettings.advancedItemTooltips);
            try {
                tooltip = handler.handleItemTooltip(null, stack, tooltip, getRecipeIndex());
            } catch (RuntimeException e) {
                PowerToolClassic.LOG.debug("Recipe handler tooltip failed outside the recipe screen", e);
            }
            final PositionedStack cycling = stackAt(getCyclingStacks(), mouseX, mouseY);
            final PositionedStack hovered = cycling != null ? cycling : stackAt(getOutputs(), mouseX, mouseY);
            if (hovered != null) {
                if (handlerInfo.getShowBadge()) {
                    for (Badge badge : badges(hovered, cycling != null)) {
                        if (badge.getTooltip() != null) tooltip.addAll(badge.getTooltip());
                    }
                }
                final List<String> custom = hovered.getTooltip();
                if (custom != null) tooltip.addAll(custom);
            }
            updateAccepts(cycling);
            if (acceptsTooltip != null) tooltip.add(GuiDraw.TOOLTIP_HANDLER + GuiDraw.getTipLineId(acceptsTooltip));
            return NeiTooltips.finish(stack, tooltip, mouseX, mouseY);
        }

        private void updateAccepts(PositionedStack cycling) {
            final Point slot = cycling == null ? null : group.getSlotKey(cycling);
            if (slot == null || !NEIClientConfig.showCycledIngredientsTooltip()
                || group.getPermutations(slot)
                    .size() <= 1) {
                acceptsTooltip = null;
            } else if (acceptsTooltip == null || !slot.equals(acceptsTooltip.tooltipGUID)) {
                acceptsTooltip = AcceptsFollowingTooltipLineHandler.of(slot, group.getPermutations(slot), cycling.item);
                if (acceptsTooltip != null && cycling.getAcceptsLabel() != null) {
                    acceptsTooltip.setLabel(cycling.getAcceptsLabel());
                }
            }
        }

        private List<Badge> badges(PositionedStack stack, boolean input) {
            return badgeCache.computeIfAbsent(stack, key -> {
                final List<Badge> own = key.getBadges();
                if (own != null) return own;
                final int chance = key.getChance();
                if (input) {
                    if (StackInfo.getAmount(key.item) == 0) return Collections.singletonList(Badge.notConsumed());
                    if (chance == 0) return Collections.singletonList(Badge.notConsumedParallel());
                    if (chance != PositionedStack.CHANCE_FULL) return Collections
                        .singletonList(Badge.consumeChance(chance / (float) PositionedStack.CHANCE_FULL));
                } else if (chance != PositionedStack.CHANCE_FULL) {
                    return Collections.singletonList(Badge.outputChance(chance / (float) PositionedStack.CHANCE_FULL));
                }
                return Collections.emptyList();
            });
        }

        private PositionedStack stackAt(List<PositionedStack> stacks, int mouseX, int mouseY) {
            final int yShift = handlerInfo.getYShift();
            for (PositionedStack stack : stacks) {
                if (stack.contains(mouseX - x, mouseY - y - yShift)) return stack;
            }
            return null;
        }
    }
}
