package com.powertoolclassic.client.recipe.nei;

import java.awt.Dimension;
import java.awt.Point;
import java.lang.reflect.Field;
import java.util.Collections;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumChatFormatting;

import org.lwjgl.opengl.GL11;

import com.powertoolclassic.PowerToolClassic;
import com.powertoolclassic.client.panel.OffscreenCanvas;
import com.powertoolclassic.client.recipe.theme.IRecipeTheme;

import codechicken.lib.colour.LocalizedColours;
import codechicken.lib.gui.GuiDraw;
import codechicken.lib.gui.GuiDraw.ITooltipLineHandler;
import codechicken.nei.NEIClientConfig;
import codechicken.nei.PositionedStack;
import codechicken.nei.guihook.GuiContainerManager;
import codechicken.nei.guihook.IContainerTooltipHandler;
import codechicken.nei.recipe.AcceptsFollowingTooltipLineHandler;
import codechicken.nei.recipe.Badge;
import codechicken.nei.recipe.GuiRecipeButton;
import codechicken.nei.recipe.RecipeHandlerRef;
import codechicken.nei.recipe.StackInfo;
import codechicken.nei.recipe.widget.RecipeWidget;
import codechicken.nei.util.ItemUntranslator;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;

public class RecipeSurface {

    public static final int NO_MOUSE = -10000;

    private static final long ANIMATION_STEP_MS = 50;
    private static final int TOOLTIP_OFFSET = 12, TOOLTIP_PADDING = 4;
    private static final int TOOLTIP_LINE_HEIGHT = 10, TOOLTIP_SPACED_LINE_HEIGHT = 12;
    private static final String TIP_LINE_REGISTRY = "tipLineHandlers";
    private static Field tipLineRegistryField;
    private static boolean tipLineRegistryMissing;
    private static final GuiScreen STAND_IN_SCREEN = new GuiScreen();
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
        final List<ITooltipLineHandler> registry = tipLineRegistry();
        final int registered = registry == null ? 0 : registry.size();
        try {
            final List<String> lines = widget.itemTooltip(stack, mouseX, mouseY);
            final List<Object> resolved = new ObjectArrayList<>(lines.size());
            for (String line : lines) {
                if (line == null) continue;
                if (line.startsWith(GuiDraw.TOOLTIP_HANDLER)) {
                    final ITooltipLineHandler handler = GuiDraw.getTipLine(line);
                    if (handler != null) resolved.add(handler);
                } else {
                    resolved.add(line);
                }
            }
            tooltipLines = resolved;
            tooltipFont = GuiContainerManager.getFontRenderer(stack);
            tooltipLeft = mouseX + TOOLTIP_OFFSET - TOOLTIP_PADDING;
            tooltipTop = mouseY - TOOLTIP_OFFSET - TOOLTIP_PADDING;
        } finally {
            // NEI empties its line handler registry only when it draws a tooltip of its own.
            if (registry != null) {
                while (registry.size() > registered) registry.remove(registry.size() - 1);
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static List<ITooltipLineHandler> tipLineRegistry() {
        if (tipLineRegistryField == null && !tipLineRegistryMissing) {
            try {
                tipLineRegistryField = GuiDraw.class.getDeclaredField(TIP_LINE_REGISTRY);
                tipLineRegistryField.setAccessible(true);
            } catch (ReflectiveOperationException | RuntimeException e) {
                PowerToolClassic.LOG
                    .warn("NEI tooltip line registry not found; item grids in board tooltips may pile up", e);
                tipLineRegistryMissing = true;
            }
        }
        if (tipLineRegistryField == null) return null;
        try {
            return (List<ITooltipLineHandler>) tipLineRegistryField.get(null);
        } catch (IllegalAccessException e) {
            return null;
        }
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
        int textWidth = 0, textHeight = -2;
        for (int i = 0; i < tooltipLines.size(); i++) {
            final Object line = tooltipLines.get(i);
            if (line instanceof ITooltipLineHandler handler) {
                final Dimension size = handler.getSize();
                textWidth = Math.max(textWidth, size.width);
                textHeight += size.height;
            } else {
                textWidth = Math.max(textWidth, font.getStringWidth((String) line));
                textHeight += lineHeight((String) line, i + 1 < tooltipLines.size());
            }
        }
        final int boxWidth = textWidth + TOOLTIP_PADDING * 2 - 1, boxHeight = textHeight + TOOLTIP_PADDING * 2 - 1;
        tooltipWidth = boxWidth + 1;
        tooltipHeight = boxHeight + 1;
        tooltipCanvas.paint(
            tooltipWidth,
            tooltipHeight,
            pixelsPerUnit,
            () -> withScreen(() -> drawTooltipLines(font, boxWidth, boxHeight)));
    }

    private static int lineHeight(String line, boolean followed) {
        return line.endsWith(GuiDraw.TOOLTIP_LINESPACE) && followed ? TOOLTIP_SPACED_LINE_HEIGHT : TOOLTIP_LINE_HEIGHT;
    }

    private void drawTooltipLines(FontRenderer font, int boxWidth, int boxHeight) {
        GL11.glPushAttrib(
            GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_LIGHTING_BIT | GL11.GL_DEPTH_BUFFER_BIT);
        try {
            GuiContainerManager.enable2DRender();
            GuiDraw.drawTooltipBox(0, 0, boxWidth, boxHeight);
            final int x = TOOLTIP_PADDING;
            int y = TOOLTIP_PADDING;
            for (int i = 0; i < tooltipLines.size(); i++) {
                final Object line = tooltipLines.get(i);
                if (line instanceof ITooltipLineHandler handler) {
                    GL11.glColor4f(1, 1, 1, 1);
                    handler.draw(x, y);
                    GuiContainerManager.enable2DRender();
                    y += handler.getSize().height;
                } else {
                    font.drawStringWithShadow((String) line, x, y, LocalizedColours.TOOLTIP_TEXT);
                    y += lineHeight((String) line, i + 1 < tooltipLines.size());
                }
            }
            OffscreenCanvas.makeOpaque(1, 1, boxWidth, boxHeight);
        } finally {
            GL11.glPopAttrib();
        }
    }

    public void releaseTooltip() {
        tooltipLines = Collections.emptyList();
        tooltipCanvas.release();
    }

    private static void withScreen(Runnable drawing) {
        final Minecraft mc = Minecraft.getMinecraft();
        final boolean standIn = mc.currentScreen == null;
        if (standIn) {
            // NEI badges and item grids read currentScreen.width to size their text.
            final ScaledResolution resolution = new ScaledResolution(mc, mc.displayWidth, mc.displayHeight);
            STAND_IN_SCREEN.width = resolution.getScaledWidth();
            STAND_IN_SCREEN.height = resolution.getScaledHeight();
            mc.currentScreen = STAND_IN_SCREEN;
        }
        try {
            drawing.run();
        } finally {
            if (standIn && mc.currentScreen == STAND_IN_SCREEN) mc.currentScreen = null;
        }
    }

    private void drawLayout(int mouseX, int mouseY) {
        withScreen(() -> {
            GL11.glPushAttrib(
                GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_LIGHTING_BIT | GL11.GL_DEPTH_BUFFER_BIT);
            try {
                GuiContainerManager.enable2DRender();
                GL11.glColor4f(1, 1, 1, 1);
                drawFrame();
                GL11.glColor4f(1, 1, 1, 1);
                widget.draw(mouseX, mouseY);
                makeStacksOpaque();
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
        canvas.paint(width, height, pixelsPerUnit, () -> withScreen(() -> {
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
                OffscreenCanvas.makeOpaque(inset, iconY, inset + ICON_SIZE, iconY + ICON_SIZE);
            } finally {
                GL11.glPopAttrib();
            }
        }));
        return new Dimension(width, height);
    }

    // Some item renderers blend with a separate alpha factor that copies the icon alpha into the canvas.
    private void makeStacksOpaque() {
        final int recipeIndex = ref.recipeIndex;
        final List<PositionedStack> stacks = new ObjectArrayList<>(ref.handler.getIngredientStacks(recipeIndex));
        stacks.addAll(ref.handler.getOtherStacks(recipeIndex));
        stacks.addAll(ref.handler.getResultStacks(recipeIndex));
        final int yShift = widget.getHandlerInfo()
            .getYShift();
        final int[] rects = new int[stacks.size() * 4];
        int i = 0;
        for (PositionedStack stack : stacks) {
            if (stack == null) continue;
            rects[i++] = stack.relx;
            rects[i++] = stack.rely + yShift;
            rects[i++] = stack.relx + stack.width;
            rects[i++] = stack.rely + yShift + stack.height;
        }
        OffscreenCanvas.makeOpaque(rects);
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
            List<String> tooltip;
            try {
                tooltip = GuiContainerManager.itemDisplayNameMultiline(stack, null, true);
            } catch (RuntimeException e) {
                PowerToolClassic.LOG.debug("NEI item name handlers failed outside a screen", e);
                tooltip = plainTooltip(stack);
            }
            GuiContainerManager.applyItemCountDetails(tooltip, stack);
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
            for (IContainerTooltipHandler global : GuiContainerManager.tooltipHandlers) {
                try {
                    tooltip = global.handleItemTooltip(null, stack, mouseX, mouseY, tooltip);
                } catch (RuntimeException e) {
                    PowerToolClassic.LOG.debug("NEI tooltip handler {} failed outside a screen", global.getClass(), e);
                }
            }
            if (tooltip.isEmpty()) return tooltip;
            final String untranslated = ItemUntranslator.getInstance()
                .getItemStackDisplayName(stack);
            if (!untranslated.isEmpty()) {
                tooltip.add(1, EnumChatFormatting.DARK_GRAY + untranslated + GuiDraw.TOOLTIP_LINESPACE);
            } else if (!tooltip.get(0)
                .startsWith(GuiDraw.TOOLTIP_HANDLER)) {
                    tooltip.set(0, tooltip.get(0) + GuiDraw.TOOLTIP_LINESPACE);
                }
            return tooltip;
        }

        private static List<String> plainTooltip(ItemStack stack) {
            final Minecraft mc = Minecraft.getMinecraft();
            @SuppressWarnings("unchecked")
            final List<String> lines = stack.getTooltip(mc.thePlayer, mc.gameSettings.advancedItemTooltips);
            if (lines.isEmpty()) lines.add(stack.getDisplayName());
            lines.set(0, stack.getRarity().rarityColor + lines.get(0));
            for (int i = 1; i < lines.size(); i++) {
                lines.set(i, EnumChatFormatting.GRAY + lines.get(i));
            }
            return lines;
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
