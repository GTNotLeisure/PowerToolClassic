package com.powertoolclassic.client.recipe.nei;

import java.awt.Dimension;
import java.lang.reflect.Field;
import java.util.List;
import java.util.function.Supplier;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumChatFormatting;

import org.lwjgl.opengl.GL11;

import com.powertoolclassic.PowerToolClassic;
import com.powertoolclassic.client.panel.ItemTooltips;

import codechicken.lib.colour.LocalizedColours;
import codechicken.lib.gui.GuiDraw;
import codechicken.lib.gui.GuiDraw.ITooltipLineHandler;
import codechicken.nei.guihook.GuiContainerManager;
import codechicken.nei.guihook.IContainerTooltipHandler;
import codechicken.nei.util.ItemUntranslator;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;

public class NeiTooltips {

    public static final int PADDING = 4, LINE_HEIGHT = 10, SPACED_LINE_HEIGHT = 12;

    private static final String TIP_LINE_REGISTRY = "tipLineHandlers";
    private static final GuiScreen STAND_IN_SCREEN = new GuiScreen();
    private static Field tipLineRegistryField;
    private static boolean tipLineRegistryMissing;

    private NeiTooltips() {}

    public static List<String> base(ItemStack stack, boolean advanced) {
        List<String> tooltip;
        try {
            tooltip = GuiContainerManager.itemDisplayNameMultiline(stack, null, true);
        } catch (RuntimeException e) {
            PowerToolClassic.LOG.debug("NEI item name handlers failed outside a screen", e);
            tooltip = ItemTooltips.plain(stack, advanced);
        }
        GuiContainerManager.applyItemCountDetails(tooltip, stack);
        return tooltip;
    }

    public static List<String> finish(ItemStack stack, List<String> tooltip, int mouseX, int mouseY) {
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

    // Text lines stay strings and handler lines become their handlers. NEI empties its handler registry only when it
    // draws a tooltip of its own, so the handlers added while building are dropped from it again.
    public static List<Object> collect(Supplier<List<String>> build) {
        final List<ITooltipLineHandler> registry = tipLineRegistry();
        final int registered = registry == null ? 0 : registry.size();
        try {
            final List<String> lines = build.get();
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
            return resolved;
        } finally {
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

    public static Dimension measure(List<Object> lines, FontRenderer font) {
        int width = 0, height = -2;
        for (int i = 0; i < lines.size(); i++) {
            final Object line = lines.get(i);
            if (line instanceof ITooltipLineHandler handler) {
                final Dimension size = handler.getSize();
                width = Math.max(width, size.width);
                height += size.height;
            } else {
                width = Math.max(width, font.getStringWidth((String) line));
                height += lineHeight((String) line, i + 1 < lines.size());
            }
        }
        return new Dimension(width, Math.max(0, height));
    }

    public static void drawLines(List<Object> lines, FontRenderer font, int x, int y) {
        for (int i = 0; i < lines.size(); i++) {
            final Object line = lines.get(i);
            if (line instanceof ITooltipLineHandler handler) {
                GL11.glColor4f(1, 1, 1, 1);
                handler.draw(x, y);
                GuiContainerManager.enable2DRender();
                y += handler.getSize().height;
            } else {
                font.drawStringWithShadow((String) line, x, y, LocalizedColours.TOOLTIP_TEXT);
                y += lineHeight((String) line, i + 1 < lines.size());
            }
        }
    }

    private static int lineHeight(String line, boolean followed) {
        return line.endsWith(GuiDraw.TOOLTIP_LINESPACE) && followed ? SPACED_LINE_HEIGHT : LINE_HEIGHT;
    }

    public static void withScreen(Runnable drawing) {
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
}
