package com.powertoolclassic.client.status;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.entity.RenderItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumChatFormatting;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;

public class PlainContent implements StatusSurface.Content {

    private static final int PADDING = 5, LINE_HEIGHT = 10, ICON_SIZE = 16, ICON_GAP = 4;
    private static final int TEXT_COLOR = 0xFFFFFF;
    private static final int WRAP_WIDTH = 200;
    private static final RenderItem ITEM_RENDERER = new RenderItem();

    private final List<String> lines;
    private final ItemStack icon;
    private final int textWidth;

    public PlainContent(List<String> lines, ItemStack icon) {
        this.lines = new ObjectArrayList<>(lines);
        this.icon = icon != null && icon.getItem() != null ? icon : null;
        final FontRenderer font = Minecraft.getMinecraft().fontRenderer;
        int width = 0;
        for (String line : this.lines) {
            width = Math.max(width, font.getStringWidth(line));
        }
        this.textWidth = width;
    }

    public static PlainContent message(String text) {
        final FontRenderer font = Minecraft.getMinecraft().fontRenderer;
        @SuppressWarnings("unchecked")
        final List<String> wrapped = font.listFormattedStringToWidth(text, WRAP_WIDTH);
        return new PlainContent(wrapped, null);
    }

    private int iconSpace() {
        return icon == null ? 0 : ICON_SIZE + ICON_GAP;
    }

    private int textHeight() {
        return Math.max(0, lines.size() * LINE_HEIGHT - 2);
    }

    @Override
    public int getWidth() {
        return PADDING * 2 + iconSpace() + textWidth;
    }

    @Override
    public int getHeight() {
        return PADDING * 2 + Math.max(icon == null ? 0 : ICON_SIZE, textHeight());
    }

    @Override
    public String getKey() {
        final String iconKey = icon == null ? "-" : Item.getIdFromItem(icon.getItem()) + ":" + icon.getItemDamage();
        return "plain|" + iconKey + "|" + String.join("\n", lines);
    }

    @Override
    public String getTitle() {
        if (lines.isEmpty()) return "";
        final String title = EnumChatFormatting.getTextWithoutFormattingCodes(lines.get(0));
        return title == null ? "" : title;
    }

    @Override
    public void draw() {
        final Minecraft mc = Minecraft.getMinecraft();
        final FontRenderer font = mc.fontRenderer;
        final int textTop = (getHeight() - textHeight()) / 2;
        int y = textTop;
        for (String line : lines) {
            font.drawStringWithShadow(line, PADDING + iconSpace(), y, TEXT_COLOR);
            y += LINE_HEIGHT;
        }
        if (icon == null) return;
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_LIGHTING_BIT | GL11.GL_CURRENT_BIT);
        try {
            GL11.glColor4f(1, 1, 1, 1);
            RenderHelper.enableGUIStandardItemLighting();
            GL11.glEnable(GL12.GL_RESCALE_NORMAL);
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            ITEM_RENDERER
                .renderItemAndEffectIntoGUI(font, mc.getTextureManager(), icon, PADDING, (getHeight() - ICON_SIZE) / 2);
        } finally {
            RenderHelper.disableStandardItemLighting();
            GL11.glPopAttrib();
        }
    }
}
