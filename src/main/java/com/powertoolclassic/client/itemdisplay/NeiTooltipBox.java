package com.powertoolclassic.client.itemdisplay;

import java.awt.Dimension;
import java.util.List;

import net.minecraft.client.gui.FontRenderer;
import net.minecraft.item.ItemStack;

import org.lwjgl.opengl.GL11;

import com.powertoolclassic.client.recipe.nei.NeiTooltips;

import codechicken.lib.gui.GuiDraw;
import codechicken.nei.guihook.GuiContainerManager;

public class NeiTooltipBox implements ItemContent.TooltipBox {

    private final List<Object> lines;
    private final FontRenderer font;
    private final int boxWidth, boxHeight;

    public NeiTooltipBox(ItemStack stack, boolean advanced) {
        lines = NeiTooltips.collect(() -> NeiTooltips.finish(stack, NeiTooltips.base(stack, advanced), 0, 0));
        font = GuiContainerManager.getFontRenderer(stack);
        final Dimension text = NeiTooltips.measure(lines, font);
        boxWidth = text.width + NeiTooltips.PADDING * 2 - 1;
        boxHeight = text.height + NeiTooltips.PADDING * 2 - 1;
    }

    @Override
    public int getWidth() {
        return boxWidth + 1;
    }

    @Override
    public int getHeight() {
        return boxHeight + 1;
    }

    @Override
    public String getKey() {
        final StringBuilder key = new StringBuilder("nei");
        for (Object line : lines) {
            key.append('\n')
                .append(line instanceof String text ? text : "@" + System.identityHashCode(line));
        }
        return key.toString();
    }

    @Override
    public void draw(int x, int y) {
        NeiTooltips.withScreen(() -> {
            GL11.glPushAttrib(
                GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_LIGHTING_BIT | GL11.GL_DEPTH_BUFFER_BIT);
            try {
                GuiContainerManager.enable2DRender();
                GuiDraw.drawTooltipBox(x, y, boxWidth, boxHeight);
                NeiTooltips.drawLines(lines, font, x + NeiTooltips.PADDING, y + NeiTooltips.PADDING);
            } finally {
                GL11.glPopAttrib();
            }
        });
    }
}
