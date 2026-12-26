package com.powertoolclassic.client.panel;

import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.MathHelper;
import net.minecraftforge.client.MinecraftForgeClient;

import org.lwjgl.opengl.GL11;

import com.powertoolclassic.panel.PanelPlacement;
import com.powertoolclassic.panel.TileDisplay;

public class DisplayBeam {

    public static final DisplayBeam NARROW = new DisplayBeam(2, 2), WIDE = new DisplayBeam(8, 1.5F);

    private static final float PIXEL = 1 / 16F;
    private static final float BOTTOM = 4, BOTTOM_HALF = 4, SPREAD_PER_HEIGHT = 0.75F;
    private static final float EMPTY_HEIGHT = 4, MIN_HEIGHT = 2, MAX_HEIGHT = 24;
    private static final int COLOR = 0xB7E4FE;
    // Why: shader packs such as BSL draw vertices with an alpha below 0.1 as solid, so these stay above it and the
    // fade towards the top comes from a texture.
    private static final int WALL_ALPHA = 116, CORNER_ALPHA = 180, CORE_ALPHA = 28;
    private static final int FADE_TEXELS = 32, FADE_START_ALPHA = 128;
    private static final float FADE_BOTTOM = 0.5F / FADE_TEXELS, FADE_TOP = 1 - FADE_BOTTOM;
    private static final float CORNER_SHARE = 0.045F;
    private static final float[] CORE_SIZES = { 0.8F, 0.6F, 0.4F, 0.2F };
    private static final int[] CORNER_X = { -1, 1, 1, -1 }, CORNER_Z = { 1, 1, -1, -1 };
    private static final int HALF_TURN = 180, QUARTER_TURN = 90;

    private static DynamicTexture fade;

    private final float contentHalfWidth, contentHalfDepth;

    private DisplayBeam(float contentHalfWidth, float contentHalfDepth) {
        this.contentHalfWidth = contentHalfWidth;
        this.contentHalfDepth = contentHalfDepth;
    }

    public static boolean isBeamPass() {
        return MinecraftForgeClient.getRenderPass() == TileDisplay.BEAM_PASS;
    }

    public static float height(TileDisplay<?> display) {
        if (display.showsSymbol()) return EMPTY_HEIGHT;
        final float reach = (float) display.settings.centerY() / PIXEL - BOTTOM;
        return MathHelper.clamp_float(reach, MIN_HEIGHT, MAX_HEIGHT);
    }

    public static float topHalf(float contentHalf, float height) {
        final float spread = height * SPREAD_PER_HEIGHT;
        return BOTTOM_HALF + MathHelper.clamp_float(contentHalf - BOTTOM_HALF, -spread, spread);
    }

    public void draw(TileDisplay<?> display, double x, double y, double z) {
        final float height = height(display);
        final float scale = display.showsSymbol() ? 1 : display.settings.scale / (float) PanelPlacement.DEFAULT_SCALE;
        final float topWidth = topHalf(contentHalfWidth * scale, height);
        final float topDepth = topHalf(contentHalfDepth * scale, height);
        GL11.glPushMatrix();
        GL11.glPushAttrib(
            GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT
                | GL11.GL_LIGHTING_BIT
                | GL11.GL_DEPTH_BUFFER_BIT
                | GL11.GL_CURRENT_BIT);
        try {
            GL11.glTranslated(x + 0.5, y + BOTTOM * PIXEL, z + 0.5);
            if (display.facing % HALF_TURN != 0) GL11.glRotatef(QUARTER_TURN, 0, 1, 0);
            GL11.glScalef(PIXEL, PIXEL * height, PIXEL);
            OpenGlHelper
                .setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, PanelDraw.FULL_BRIGHT, PanelDraw.FULL_BRIGHT);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            bindFade();
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            GL11.glDepthMask(false);
            GL11.glEnable(GL11.GL_BLEND);
            OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
            final Tessellator tessellator = Tessellator.instance;
            tessellator.startDrawingQuads();
            tessellator.setNormal(0, 1, 0);
            for (float size : CORE_SIZES) addWalls(tessellator, topWidth, topDepth, size, CORE_ALPHA, 0, 1);
            addWalls(tessellator, topWidth, topDepth, 1, WALL_ALPHA, 0, 1);
            addWalls(tessellator, topWidth, topDepth, 1, CORNER_ALPHA, 0, CORNER_SHARE);
            addWalls(tessellator, topWidth, topDepth, 1, CORNER_ALPHA, 1 - CORNER_SHARE, 1);
            tessellator.draw();
        } finally {
            GL11.glPopAttrib();
            GL11.glPopMatrix();
        }
    }

    private static void bindFade() {
        final boolean created = fade == null;
        if (created) {
            fade = new DynamicTexture(1, FADE_TEXELS);
            final int[] texels = fade.getTextureData();
            for (int i = 0; i < FADE_TEXELS; i++) {
                final float rise = i / (FADE_TEXELS - 1F);
                texels[i] = Math.round(FADE_START_ALPHA * (1 - rise * rise)) << 24 | 0xFFFFFF;
            }
            fade.updateDynamicTexture();
        }
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, fade.getGlTextureId());
        if (!created) return;
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
    }

    private static void addWalls(Tessellator tessellator, float topWidth, float topDepth, float size, int alpha,
        float from, float to) {
        tessellator.setColorRGBA_I(COLOR, alpha);
        for (int side = 0; side < CORNER_X.length; side++) {
            addVertex(tessellator, side, from, BOTTOM_HALF * size, BOTTOM_HALF * size, 0, FADE_BOTTOM);
            addVertex(tessellator, side, to, BOTTOM_HALF * size, BOTTOM_HALF * size, 0, FADE_BOTTOM);
            addVertex(tessellator, side, to, topWidth * size, topDepth * size, 1, FADE_TOP);
            addVertex(tessellator, side, from, topWidth * size, topDepth * size, 1, FADE_TOP);
        }
    }

    private static void addVertex(Tessellator tessellator, int side, float share, float halfWidth, float halfDepth,
        float rise, float fadeAt) {
        final int next = (side + 1) % CORNER_X.length;
        tessellator.addVertexWithUV(
            (CORNER_X[side] + (CORNER_X[next] - CORNER_X[side]) * share) * halfWidth,
            rise,
            (CORNER_Z[side] + (CORNER_Z[next] - CORNER_Z[side]) * share) * halfDepth,
            0.5,
            fadeAt);
    }
}
