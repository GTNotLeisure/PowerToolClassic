package com.powertoolclassic.client.itemdisplay;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.item.ItemStack;

import org.lwjgl.opengl.GL11;

import com.powertoolclassic.client.panel.ItemTooltips;
import com.powertoolclassic.client.panel.ScreenPanel;

public class PlainTooltipBox implements ItemContent.TooltipBox {

    private static final int PADDING = 4, LINE_HEIGHT = 10, TEXT_COLOR = 0xFFFFFF, BORDER = 1;

    private final List<String> lines;
    private final int textWidth;

    public PlainTooltipBox(ItemStack stack, boolean advanced) {
        lines = ItemTooltips.plain(stack, advanced);
        final FontRenderer font = Minecraft.getMinecraft().fontRenderer;
        int width = 0;
        for (String line : lines) width = Math.max(width, font.getStringWidth(line));
        textWidth = width;
    }

    @Override
    public int getWidth() {
        return textWidth + PADDING * 2;
    }

    @Override
    public int getHeight() {
        return lines.size() * LINE_HEIGHT - 2 + PADDING * 2;
    }

    @Override
    public String getKey() {
        return "plain|" + String.join("\n", lines);
    }

    @Override
    public void draw(int x, int y) {
        final int[] frame = ScreenPanel.DEFAULT_FRAME;
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT);
        try {
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            fill(x, y, x + getWidth(), y + getHeight(), frame[1]);
            fill(x + BORDER, y + BORDER, x + getWidth() - BORDER, y + getHeight() - BORDER, frame[0]);
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            GL11.glColor4f(1, 1, 1, 1);
        } finally {
            GL11.glPopAttrib();
        }
        final FontRenderer font = Minecraft.getMinecraft().fontRenderer;
        int lineY = y + PADDING;
        for (String line : lines) {
            font.drawStringWithShadow(line, x + PADDING, lineY, TEXT_COLOR);
            lineY += LINE_HEIGHT;
        }
    }

    private static void fill(int left, int top, int right, int bottom, int argb) {
        final Tessellator tessellator = Tessellator.instance;
        tessellator.startDrawingQuads();
        tessellator.setColorRGBA(argb >> 16 & 0xFF, argb >> 8 & 0xFF, argb & 0xFF, argb >>> 24);
        tessellator.addVertex(left, bottom, 0);
        tessellator.addVertex(right, bottom, 0);
        tessellator.addVertex(right, top, 0);
        tessellator.addVertex(left, top, 0);
        tessellator.draw();
    }
}
