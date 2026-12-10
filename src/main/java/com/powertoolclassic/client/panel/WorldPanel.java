package com.powertoolclassic.client.panel;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;

import org.lwjgl.opengl.GL11;

import com.powertoolclassic.panel.PanelGeometry.Pose;

public class WorldPanel {

    private static final int FULL_BRIGHT = 240;
    private static final float ALPHA_CUTOFF = 0.1F;
    private static final float HALF_ALPHA = 0.5F;
    private static final int LABEL_COLOR = 0xFFFFFF;
    private static final float OVERLAY_DEPTH_OFFSET = -3;
    private static final int COLOR_MAX = 255;

    private WorldPanel() {}

    public static void applyPose(Pose pose) {
        GL11.glRotatef(180 - pose.yaw(), 0, 1, 0);
        GL11.glRotatef(pose.pitch(), 1, 0, 0);
        GL11.glRotatef(pose.roll(), 0, 0, 1);
    }

    public static void drawCanvas(OffscreenCanvas canvas, double x, double y, double z, Pose pose, float unit,
        float left, float top, float right, float bottom) {
        drawCanvas(canvas, x, y, z, pose, unit, left, top, right, bottom, false, false, false);
    }

    public static void drawCanvasOnPlate(OffscreenCanvas canvas, double x, double y, double z, Pose pose, float unit,
        float left, float top, float right, float bottom, boolean plateOpaque) {
        drawCanvas(canvas, x, y, z, pose, unit, left, top, right, bottom, true, plateOpaque, false);
    }

    public static void drawCanvasPremultiplied(OffscreenCanvas canvas, double x, double y, double z, Pose pose,
        float unit, float left, float top, float right, float bottom, boolean onPlate) {
        drawCanvas(canvas, x, y, z, pose, unit, left, top, right, bottom, onPlate, false, true);
    }

    private static void drawCanvas(OffscreenCanvas canvas, double x, double y, double z, Pose pose, float unit,
        float left, float top, float right, float bottom, boolean onPlate, boolean plateOpaque, boolean premultiplied) {
        if (!canvas.bindTexture()) return;
        canvas.keepSharpWithin(Math.abs(right - left) * unit / Math.max(1, canvas.pixelWidth()));
        GL11.glPushMatrix();
        GL11.glPushAttrib(
            GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT
                | GL11.GL_LIGHTING_BIT
                | GL11.GL_DEPTH_BUFFER_BIT
                | GL11.GL_CURRENT_BIT
                | (onPlate ? GL11.GL_POLYGON_BIT : 0));
        try {
            if (onPlate) {
                // The plate lies in the same plane; pushing it back instead would sink it into the wall it hangs on.
                GL11.glEnable(GL11.GL_POLYGON_OFFSET_FILL);
                GL11.glPolygonOffset(OVERLAY_DEPTH_OFFSET, OVERLAY_DEPTH_OFFSET);
            }
            GL11.glTranslated(x, y, z);
            applyPose(pose);
            GL11.glScalef(unit, unit, unit);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, FULL_BRIGHT, FULL_BRIGHT);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            GL11.glEnable(GL11.GL_ALPHA_TEST);
            if (premultiplied) drawPremultiplied(left, top, right, bottom);
            else if (!OffscreenCanvas.smoothsDistance()) drawSharp(left, top, right, bottom);
            else if (plateOpaque) drawOverOpaque(left, top, right, bottom);
            else drawStraight(left, top, right, bottom);
        } finally {
            GL11.glPopAttrib();
            GL11.glPopMatrix();
        }
    }

    private static void drawSharp(float left, float top, float right, float bottom) {
        GL11.glDepthMask(true);
        GL11.glAlphaFunc(GL11.GL_GREATER, ALPHA_CUTOFF);
        // Items blended into the texture leave alpha below 1, so draw it as cutout like PowerTool.
        GL11.glDisable(GL11.GL_BLEND);
        GL11.glColor4f(1, 1, 1, 1);
        canvasQuad(left, top, right, bottom);
    }

    private static void drawOverOpaque(float left, float top, float right, float bottom) {
        GL11.glDisable(GL11.GL_BLEND);
        GL11.glDepthMask(true);
        GL11.glAlphaFunc(GL11.GL_GREATER, OffscreenCanvas.FAINT_ALPHA);
        GL11.glColor4f(1, 1, 1, 1);
        canvasQuad(left, top, right, bottom);
    }

    private static void drawStraight(float left, float top, float right, float bottom) {
        GL11.glEnable(GL11.GL_BLEND);
        OpenGlHelper
            .glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glColor4f(1, 1, 1, 1);
        softPass(left, top, right, bottom);
        depthPass(left, top, right, bottom, HALF_ALPHA);
    }

    private static void drawPremultiplied(float left, float top, float right, float bottom) {
        GL11.glEnable(GL11.GL_BLEND);
        OpenGlHelper.glBlendFunc(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glColor4f(1, 1, 1, 1);
        softPass(left, top, right, bottom);
        depthPass(left, top, right, bottom, HALF_ALPHA);
    }

    private static void softPass(float left, float top, float right, float bottom) {
        GL11.glDepthMask(false);
        GL11.glAlphaFunc(GL11.GL_GREATER, OffscreenCanvas.FAINT_ALPHA);
        canvasQuad(left, top, right, bottom);
    }

    private static void depthPass(float left, float top, float right, float bottom, float cutoff) {
        GL11.glDepthMask(true);
        GL11.glColorMask(false, false, false, false);
        GL11.glAlphaFunc(GL11.GL_GREATER, cutoff);
        GL11.glColor4f(1, 1, 1, 1);
        canvasQuad(left, top, right, bottom);
        GL11.glColorMask(true, true, true, true);
    }

    private static void canvasQuad(float left, float top, float right, float bottom) {
        final Tessellator tessellator = Tessellator.instance;
        tessellator.startDrawingQuads();
        tessellator.addVertexWithUV(left, top, 0, 0, 1);
        tessellator.addVertexWithUV(left, bottom, 0, 0, 0);
        tessellator.addVertexWithUV(right, bottom, 0, 1, 0);
        tessellator.addVertexWithUV(right, top, 0, 1, 1);
        tessellator.draw();
    }

    public static void drawPlate(double x, double y, double z, Pose pose, float unit, float left, float top,
        float right, float bottom, float border, int[] colors, float opacity) {
        final int alpha = Math.min(COLOR_MAX, Math.round(opacity * COLOR_MAX));
        if (alpha <= 0) return;
        final int background = colors[0] & 0xFFFFFF;
        final int borderTop = mix(background, colors[1]), borderBottom = mix(background, colors[2]);
        GL11.glPushMatrix();
        GL11.glPushAttrib(
            GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_LIGHTING_BIT | GL11.GL_DEPTH_BUFFER_BIT);
        try {
            GL11.glTranslated(x, y, z);
            applyPose(pose);
            GL11.glScalef(unit, unit, unit);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, FULL_BRIGHT, FULL_BRIGHT);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            GL11.glDepthMask(alpha == COLOR_MAX);
            GL11.glEnable(GL11.GL_BLEND);
            OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
            GL11.glShadeModel(GL11.GL_SMOOTH);
            final float innerLeft = left + border, innerRight = right - border;
            final float innerTop = top - border, innerBottom = bottom + border;
            final float coreLeft = innerLeft + border, coreRight = innerRight - border;
            final float coreTop = innerTop - border, coreBottom = innerBottom + border;
            final Tessellator tessellator = Tessellator.instance;
            tessellator.startDrawingQuads();
            // The pieces do not overlap, so a see-through plate keeps one even tone.
            quad(tessellator, left, top, right, innerTop, background, background, alpha);
            quad(tessellator, left, innerBottom, right, bottom, background, background, alpha);
            quad(tessellator, left, innerTop, innerLeft, innerBottom, background, background, alpha);
            quad(tessellator, innerRight, innerTop, right, innerBottom, background, background, alpha);
            quad(tessellator, coreLeft, coreTop, coreRight, coreBottom, background, background, alpha);
            quad(tessellator, innerLeft, innerTop, innerRight, coreTop, borderTop, borderTop, alpha);
            quad(tessellator, innerLeft, coreBottom, innerRight, innerBottom, borderBottom, borderBottom, alpha);
            quad(tessellator, innerLeft, coreTop, coreLeft, coreBottom, borderTop, borderBottom, alpha);
            quad(tessellator, coreRight, coreTop, innerRight, coreBottom, borderTop, borderBottom, alpha);
            tessellator.draw();
        } finally {
            GL11.glPopAttrib();
            GL11.glPopMatrix();
        }
    }

    private static void quad(Tessellator tessellator, float left, float top, float right, float bottom, int topColor,
        int bottomColor, int alpha) {
        tessellator.setColorRGBA_I(topColor, alpha);
        tessellator.addVertex(right, top, 0);
        tessellator.addVertex(left, top, 0);
        tessellator.setColorRGBA_I(bottomColor, alpha);
        tessellator.addVertex(left, bottom, 0);
        tessellator.addVertex(right, bottom, 0);
    }

    public static int mix(int base, int overlay) {
        final int strength = overlay >>> 24;
        int mixed = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            final int under = base >> shift & COLOR_MAX, over = overlay >> shift & COLOR_MAX;
            mixed |= under + (over - under) * strength / COLOR_MAX << shift;
        }
        return mixed;
    }

    public static void drawLabel(String text, double x, double y, double z, Pose pose, float scale, int textTop) {
        final FontRenderer font = Minecraft.getMinecraft().fontRenderer;
        GL11.glPushMatrix();
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_LIGHTING_BIT);
        try {
            GL11.glTranslated(x, y, z);
            applyPose(pose);
            GL11.glScalef(scale, -scale, scale);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, FULL_BRIGHT, FULL_BRIGHT);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_CULL_FACE);
            font.drawString(text, -font.getStringWidth(text) / 2, textTop, LABEL_COLOR);
        } finally {
            GL11.glPopAttrib();
            GL11.glPopMatrix();
        }
    }
}
