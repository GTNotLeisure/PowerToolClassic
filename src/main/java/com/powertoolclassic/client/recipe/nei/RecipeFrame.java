package com.powertoolclassic.client.recipe.nei;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;

import org.lwjgl.opengl.GL11;

import codechicken.lib.gui.GuiDraw;
import codechicken.nei.drawable.DrawableBuilder;
import codechicken.nei.drawable.DrawableResource;

// Drawn like the recipe preview of NEI bookmarks, so resource packs that retexture NEI apply here too. Sizes are GUI
// pixels of the recipe page; the bleed is how far the texture shadow reaches past the frame edge.
public class RecipeFrame {

    public static final RecipeFrame NEI_PREVIEW = new RecipeFrame();

    private static final String TEXTURE = "nei:textures/gui/recipebg.png";
    private static final int TEXTURE_WIDTH = 176, TEXTURE_HEIGHT = 166, TEXTURE_SHADOW = 4;
    private static final int PADDING = 5, TITLE_HEIGHT = 12;
    private static final int TITLE_SHADE = 0x30000000, TITLE_COLOR = 0xFFFFFF, TEXT_COLOR = 0x404040;

    private DrawableResource texture;

    public int getPadding() {
        return PADDING;
    }

    public int getBleed() {
        return TEXTURE_SHADOW;
    }

    public int getTitleHeight() {
        return TITLE_HEIGHT;
    }

    public void drawFrame(int left, int top, int right, int bottom) {
        texture().draw(
            left - TEXTURE_SHADOW,
            top - TEXTURE_SHADOW,
            right - left + TEXTURE_SHADOW * 2,
            bottom - top + TEXTURE_SHADOW * 2);
    }

    public void drawTitle(String title, int width) {
        GL11.glEnable(GL11.GL_ALPHA_TEST);
        GuiDraw.drawRect(0, -TITLE_HEIGHT, width, TITLE_HEIGHT, TITLE_SHADE);
        final FontRenderer font = Minecraft.getMinecraft().fontRenderer;
        GuiDraw.drawStringC(font.trimStringToWidth(title, width), width / 2, 2 - TITLE_HEIGHT, TITLE_COLOR);
    }

    public int getTextColor() {
        return TEXT_COLOR;
    }

    private DrawableResource texture() {
        if (texture == null) {
            final int slice = PADDING + TEXTURE_SHADOW;
            texture = new DrawableBuilder(
                TEXTURE,
                0,
                0,
                TEXTURE_WIDTH + TEXTURE_SHADOW * 2,
                TEXTURE_HEIGHT + TEXTURE_SHADOW * 2).setSlices(slice, slice, slice, slice)
                    .build();
        }
        return texture;
    }
}
