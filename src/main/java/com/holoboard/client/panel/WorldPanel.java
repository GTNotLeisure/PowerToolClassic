package com.holoboard.client.panel;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;

import org.lwjgl.opengl.GL11;

import com.holoboard.panel.PanelPlacement;

public class WorldPanel {

    private static final float BLOCKS_PER_UNIT = 0.01F;
    private static final int FULL_BRIGHT = 240;
    private static final float ALPHA_CUTOFF = 0.1F;
    private static final int LABEL_COLOR = 0xFFFFFF;

    private WorldPanel() {}

    public static float unit(PanelPlacement placement) {
        return BLOCKS_PER_UNIT * placement.scale / PanelPlacement.DEFAULT_SCALE;
    }

    public static float yawToViewer(double relativeX, double relativeZ) {
        return (float) Math.toDegrees(Math.atan2(-relativeX, relativeZ));
    }

    public static float yaw(PanelPlacement placement, int facing, double relativeX, double relativeZ) {
        return placement.lockDirection ? facing + placement.rotation : yawToViewer(relativeX, relativeZ);
    }

    public static double[] toLocal(float yaw, double dx, double dy, double dz) {
        final double angle = Math.toRadians(yaw - 180);
        final double cos = Math.cos(angle), sin = Math.sin(angle);
        return new double[] { dx * cos + dz * sin, dy, -dx * sin + dz * cos };
    }

    public static boolean isViewedFromBack(float yaw, double relativeX, double relativeZ) {
        return toLocal(yaw, -relativeX, 0, -relativeZ)[2] < 0;
    }

    public static void drawCanvas(OffscreenCanvas canvas, double x, double y, double z, float yaw, float unit,
        float left, float top, float right, float bottom) {
        final float[] uv = canvas.bindTexture();
        if (uv == null) return;
        GL11.glPushMatrix();
        GL11.glPushAttrib(
            GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_LIGHTING_BIT | GL11.GL_DEPTH_BUFFER_BIT);
        try {
            GL11.glTranslated(x, y, z);
            GL11.glRotatef(180 - yaw, 0, 1, 0);
            GL11.glScalef(unit, unit, unit);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, FULL_BRIGHT, FULL_BRIGHT);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            GL11.glDepthMask(true);
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            GL11.glEnable(GL11.GL_ALPHA_TEST);
            GL11.glAlphaFunc(GL11.GL_GREATER, ALPHA_CUTOFF);
            // Items blended into the texture leave alpha below 1, so draw it as cutout like PowerTool.
            GL11.glDisable(GL11.GL_BLEND);
            GL11.glColor4f(1, 1, 1, 1);
            final Tessellator tessellator = Tessellator.instance;
            tessellator.startDrawingQuads();
            tessellator.addVertexWithUV(left, top, 0, 0, uv[1]);
            tessellator.addVertexWithUV(left, bottom, 0, 0, 0);
            tessellator.addVertexWithUV(right, bottom, 0, uv[0], 0);
            tessellator.addVertexWithUV(right, top, 0, uv[0], uv[1]);
            tessellator.draw();
        } finally {
            GL11.glPopAttrib();
            GL11.glPopMatrix();
        }
    }

    public static void drawLabel(String text, double x, double y, double z, float yaw, float scale, int textTop) {
        final FontRenderer font = Minecraft.getMinecraft().fontRenderer;
        GL11.glPushMatrix();
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_LIGHTING_BIT);
        try {
            GL11.glTranslated(x, y, z);
            GL11.glRotatef(180 - yaw, 0, 1, 0);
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
