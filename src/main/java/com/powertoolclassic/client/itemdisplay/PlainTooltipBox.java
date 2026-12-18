package com.powertoolclassic.client.itemdisplay;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.item.ItemStack;

import org.lwjgl.opengl.GL11;

import com.powertoolclassic.client.panel.ContentSurface;
import com.powertoolclassic.client.panel.ItemTooltips;
import com.powertoolclassic.client.panel.ScreenPanel;

public class PlainTooltipBox implements ContentSurface.Content {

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
        return "tooltip|plain|" + String.join("\n", lines);
    }

    @Override
    public String getTitle() {
        return "";
    }

    @Override
    public void draw() {
        final int[] frame = ScreenPanel.DEFAULT_FRAME;
        Gui.drawRect(0, 0, getWidth(), getHeight(), frame[1]);
        Gui.drawRect(BORDER, BORDER, getWidth() - BORDER, getHeight() - BORDER, frame[0]);
        GL11.glColor4f(1, 1, 1, 1);
        final FontRenderer font = Minecraft.getMinecraft().fontRenderer;
        int lineY = PADDING;
        for (String line : lines) {
            font.drawStringWithShadow(line, PADDING, lineY, TEXT_COLOR);
            lineY += LINE_HEIGHT;
        }
    }
}
