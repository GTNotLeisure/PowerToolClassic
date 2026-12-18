package com.powertoolclassic.client.panel;

import java.awt.Dimension;
import java.util.List;

import net.minecraft.client.gui.FontRenderer;
import net.minecraft.item.ItemStack;

import org.lwjgl.opengl.GL11;

import codechicken.lib.gui.GuiDraw;
import codechicken.nei.guihook.GuiContainerManager;

// An NEI-style tooltip, measured once and drawn at the origin; item displays and recipe hovers share it.
public class NeiTooltipBox implements ContentSurface.Content {

    public final List<Object> lines;
    public final FontRenderer font;
    public final int boxWidth, boxHeight;

    public NeiTooltipBox(ItemStack stack, boolean advanced) {
        this(
            NeiTooltips.collect(() -> NeiTooltips.finish(stack, NeiTooltips.base(stack, advanced), 0, 0)),
            GuiContainerManager.getFontRenderer(stack));
    }

    public NeiTooltipBox(List<Object> lines, FontRenderer font) {
        this.lines = lines;
        this.font = font;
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
        final StringBuilder key = new StringBuilder("tooltip|nei");
        for (Object line : lines) {
            key.append('\n')
                .append(line instanceof String text ? text : "@" + System.identityHashCode(line));
        }
        return key.toString();
    }

    @Override
    public String getTitle() {
        return "";
    }

    @Override
    public void draw() {
        draw(() -> {});
    }

    // NEI reads the screen size while drawing, and its tooltip changes GL state the caller does not expect.
    public void draw(Runnable after) {
        NeiTooltips.withScreen(() -> {
            GL11.glPushAttrib(
                GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_LIGHTING_BIT | GL11.GL_DEPTH_BUFFER_BIT);
            try {
                GuiContainerManager.enable2DRender();
                GuiDraw.drawTooltipBox(0, 0, boxWidth, boxHeight);
                NeiTooltips.drawLines(lines, font, NeiTooltips.PADDING, NeiTooltips.PADDING);
                after.run();
            } finally {
                GL11.glPopAttrib();
            }
        });
    }
}
