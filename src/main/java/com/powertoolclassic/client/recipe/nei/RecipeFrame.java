package com.powertoolclassic.client.recipe.nei;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;

import org.lwjgl.opengl.GL11;

import com.powertoolclassic.PowerToolClassic;

import codechicken.lib.gui.GuiDraw;
import codechicken.nei.drawable.DrawableBuilder;
import codechicken.nei.drawable.DrawableResource;

// Drawn like the recipe preview of NEI bookmarks, so NEI themes and resource packs apply here too. NEI 2.8.177 and
// later draw it with a themed sprite that older NEI lacks, so that sprite is looked up by name. Sizes are GUI pixels
// of the recipe page; the bleed is how far the texture shadow reaches past the frame edge.
public class RecipeFrame {

    public static final RecipeFrame NEI_PREVIEW = new RecipeFrame();

    private static final String TEXTURE = "nei:textures/gui/recipebg.png";
    private static final int TEXTURE_WIDTH = 176, TEXTURE_HEIGHT = 166, TEXTURE_SHADOW = 4;
    private static final String SPRITES = "codechicken.nei.theme.UIRecipeTexture", SPRITE = "WIDGET",
        DRAWABLE = "codechicken.nei.drawable.Drawable", COLORS = "codechicken.nei.ColorUtils";
    private static final int SPRITE_SHADOW = 6;
    private static final int PADDING = 5, TITLE_HEIGHT = 12;
    private static final int TITLE_SHADE = 0x30000000, TITLE_COLOR = 0xFFFFFF, TEXT_COLOR = 0x404040;

    private DrawableResource texture;
    private boolean lookedUp;
    private int bleed = TEXTURE_SHADOW;
    private Object sprite, titleColor, titleShade;
    private Method spriteDraw, colorOf;

    public int getPadding() {
        return PADDING;
    }

    public int getBleed() {
        lookUp();
        return bleed;
    }

    public int getTitleHeight() {
        return TITLE_HEIGHT;
    }

    public void drawFrame(int left, int top, int right, int bottom) {
        lookUp();
        if (sprite != null) {
            try {
                spriteDraw.invoke(sprite, left, top, right - left, bottom - top);
                return;
            } catch (ReflectiveOperationException | RuntimeException e) {
                PowerToolClassic.LOG.warn("Drawing the NEI recipe frame failed, recipe displays use the old frame", e);
                sprite = null;
            }
        }
        texture().draw(
            left - TEXTURE_SHADOW,
            top - TEXTURE_SHADOW,
            right - left + TEXTURE_SHADOW * 2,
            bottom - top + TEXTURE_SHADOW * 2);
    }

    public void drawTitle(String title, int width) {
        GL11.glEnable(GL11.GL_ALPHA_TEST);
        GuiDraw.drawRect(0, -TITLE_HEIGHT, width, TITLE_HEIGHT, color(titleShade, TITLE_SHADE));
        final FontRenderer font = Minecraft.getMinecraft().fontRenderer;
        GuiDraw.drawStringC(
            font.trimStringToWidth(title, width),
            width / 2,
            2 - TITLE_HEIGHT,
            color(titleColor, TITLE_COLOR));
    }

    public int getTextColor() {
        return TEXT_COLOR;
    }

    private int color(Object themed, int fallback) {
        if (themed == null) return fallback;
        try {
            return (Integer) colorOf.invoke(themed);
        } catch (ReflectiveOperationException | RuntimeException e) {
            PowerToolClassic.LOG
                .warn("Reading NEI recipe title colours failed, recipe displays use the old colours", e);
            titleColor = null;
            titleShade = null;
            return fallback;
        }
    }

    private void lookUp() {
        if (lookedUp) return;
        lookedUp = true;
        try {
            final Object found = Class.forName(SPRITES)
                .getField(SPRITE)
                .get(null);
            spriteDraw = Class.forName(DRAWABLE)
                .getMethod("draw", int.class, int.class, int.class, int.class);
            sprite = found;
            bleed = SPRITE_SHADOW;
        } catch (ClassNotFoundException e) {
            return;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            PowerToolClassic.LOG.warn("NEI changed its recipe frame sprite, recipe displays use the old frame", e);
            return;
        }
        try {
            final Class<?> colors = Class.forName(COLORS);
            final Field color = colors.getField("recipeTitle"), shade = colors.getField("recipeTitleBG");
            colorOf = color.getType()
                .getMethod("getColor");
            titleColor = color.get(null);
            titleShade = shade.get(null);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            PowerToolClassic.LOG.debug("NEI has no theme colours for recipe titles", e);
        }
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
