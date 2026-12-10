package com.powertoolclassic.client.recipe.nei;

import java.awt.Dimension;
import java.awt.Point;
import java.util.Collections;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.item.ItemStack;

import org.lwjgl.opengl.GL11;

import com.powertoolclassic.PowerToolClassic;
import com.powertoolclassic.client.panel.OffscreenCanvas;
import com.powertoolclassic.client.recipe.theme.IRecipeTheme;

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
    private static final int TOOLTIP_OFFSET = 12, TOOLTIP_PADDING = NeiTooltips.PADDING;
    private static final int TOOLTIP_LINE_HEIGHT = NeiTooltips.LINE_HEIGHT;
    private static final int FRAME_CORNER = 3;
    private static final int ICON_SIZE = 16, ICON_GAP = 4;
    private static final int FALLBACK_NOTICE_COLOR = 0xAA0000;

    private final RecipeHandlerRef ref;
    private final IRecipeTheme theme;
    private final DisplayRecipeWidget widget;
    private final boolean rotating;
    private final OffscreenCanvas canvas = new OffscreenCanvas();
    private final OffscreenCanvas tooltipCanvas = new OffscreenCanvas();
    private List<Object> tooltipLines = Collections.emptyList();
    private FontRenderer tooltipFont;
    private int tooltipLeft, tooltipTop, tooltipWidth, tooltipHeight;
    private long lastAnimationStep;

    public RecipeSurface(RecipeHandlerRef ref, IRecipeTheme theme) {
        this.ref = ref;
        this.theme = theme;
        this.widget = new DisplayRecipeWidget(ref);
        this.widget.showAsWidget(true);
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
        return theme.getPadding() + theme.getBleed();
    }

    public int getMarginY() {
        return getMarginX() + theme.getTitleHeight();
    }

    public int getCanvasWidth() {
        return getWidth() + getMarginX() * 2;
    }

    public int getCanvasHeight() {
        return getHeight() + getMarginY() * 2;
    }

    public int getFrameWidth() {
        return getWidth() + theme.getPadding() * 2;
    }

    public int getFrameHeight() {
        return getHeight() + theme.getPadding() * 2 + theme.getTitleHeight();
    }

    public float getFrameCenterOffset() {
        return theme.getTitleHeight() / 2F;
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
        ref.handler.onUpdate();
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

    public int getTooltipLeft() {
        return tooltipLeft;
    }

    public int getTooltipTop() {
        return tooltipTop;
    }

    public int getTooltipWidth() {
        return tooltipWidth;
    }

    public int getTooltipHeight() {
        return tooltipHeight;
    }

    public OffscreenCanvas getTooltipCanvas() {
        return tooltipCanvas;
    }

    public void paintTooltip(int pixelsPerUnit) {
        if (tooltipLines.isEmpty()) return;
        final FontRenderer font = tooltipFont;
        final Dimension text = NeiTooltips.measure(tooltipLines, font);
        final int textWidth = text.width, textHeight = text.height;
        final int boxWidth = textWidth + TOOLTIP_PADDING * 2 - 1, boxHeight = textHeight + TOOLTIP_PADDING * 2 - 1;
        tooltipWidth = boxWidth + 1;
        tooltipHeight = boxHeight + 1;
        tooltipCanvas.paint(
            tooltipWidth,
            tooltipHeight,
            pixelsPerUnit,
            () -> NeiTooltips.withScreen(() -> drawTooltipLines(font, boxWidth, boxHeight)));
    }

    private void drawTooltipLines(FontRenderer font, int boxWidth, int boxHeight) {
        GL11.glPushAttrib(
            GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_LIGHTING_BIT | GL11.GL_DEPTH_BUFFER_BIT);
        try {
            GuiContainerManager.enable2DRender();
            GuiDraw.drawTooltipBox(0, 0, boxWidth, boxHeight);
            NeiTooltips.drawLines(tooltipLines, font, TOOLTIP_PADDING, TOOLTIP_PADDING);
            OffscreenCanvas.makeOpaque(1, 1, boxWidth, boxHeight);
        } finally {
            GL11.glPopAttrib();
        }
    }

    public void releaseTooltip() {
        tooltipLines = Collections.emptyList();
        tooltipCanvas.release();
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
        final int padding = theme.getPadding();
        theme.drawFrame(-padding, -padding - theme.getTitleHeight(), getWidth() + padding, getHeight() + padding);
        theme.drawTitle(getRecipeName(), getWidth());
    }

    public static Dimension paintFallback(OffscreenCanvas canvas, IRecipeTheme theme, ItemStack result, String notice,
        int pixelsPerUnit) {
        final int bleed = theme.getBleed(), inset = theme.getPadding() + bleed;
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
                theme.drawFrame(bleed, bleed, width - bleed, height - bleed);
                GuiContainerManager.drawItem(inset, iconY, result);
                GuiContainerManager.enable2DRender();
                font.drawString(notice, textX, inset, FALLBACK_NOTICE_COLOR);
                font.drawString(name, textX, inset + TOOLTIP_LINE_HEIGHT, theme.getTextColor());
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
        final int padding = theme.getPadding();
        OffscreenCanvas.makeOpaque(
            -padding + FRAME_CORNER,
            -padding - theme.getTitleHeight() + FRAME_CORNER,
            getWidth() + padding - FRAME_CORNER,
            getHeight() + padding - FRAME_CORNER);
    }

    public boolean isReady() {
        return canvas.isReady();
    }

    public OffscreenCanvas getCanvas() {
        return canvas;
    }

    public void redraw(int pixelsPerUnit, int mouseX, int mouseY) {
        canvas.paint(getCanvasWidth(), getCanvasHeight(), pixelsPerUnit, () -> {
            GL11.glTranslatef(getMarginX(), getMarginY(), 0);
            drawLayout(mouseX, mouseY);
        });
    }

    public void release() {
        canvas.release();
        releaseTooltip();
    }

    // The overlay button marks ingredients the viewer lacks, which means nothing on a display.
    private static class DisplayRecipeWidget extends RecipeWidget {

        private DisplayRecipeWidget(RecipeHandlerRef ref) {
            super(ref);
        }

        @Override
        public List<GuiRecipeButton> getRecipeButtons() {
            return Collections.emptyList();
        }

        // NEI counts rotation steps while drawing; a skipped redraw counts its step here to keep the pace.
        private boolean isRotationDue() {
            return lastcycle == -1 || cycleticks / TICKS_PER_CYCLE != lastcycle;
        }

        private void skipStep() {
            cycleticks++;
        }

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
