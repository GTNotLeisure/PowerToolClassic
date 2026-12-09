package com.powertoolclassic.client.panel;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.shader.Framebuffer;

import org.lwjgl.opengl.GL11;

public class OffscreenCanvas {

    private static final float NEAR_PLANE = 1000, FAR_PLANE = 3000, DRAW_DEPTH = -2000;
    private static final float BEHIND_DRAWN = -900;
    private static final int RECT_VALUES = 4;
    private static final float COLOR_MAX = 255;

    private Framebuffer framebuffer;
    private int background;

    public void setBackground(int rgb) {
        background = rgb;
    }

    public static boolean isAvailable() {
        return OpenGlHelper.isFramebufferEnabled();
    }

    public boolean isReady() {
        return framebuffer != null;
    }

    public void paint(int widthUnits, int heightUnits, int pixelsPerUnit, Runnable painter) {
        final int width = widthUnits * pixelsPerUnit;
        final int height = heightUnits * pixelsPerUnit;
        if (framebuffer == null) {
            framebuffer = new Framebuffer(width, height, true);
        } else if (framebuffer.framebufferWidth != width || framebuffer.framebufferHeight != height) {
            framebuffer.createBindFramebuffer(width, height);
        }
        framebuffer.setFramebufferColor(
            (background >> 16 & 0xFF) / COLOR_MAX,
            (background >> 8 & 0xFF) / COLOR_MAX,
            (background & 0xFF) / COLOR_MAX,
            0);
        GL11.glPushAttrib(GL11.GL_DEPTH_BUFFER_BIT);
        GL11.glDepthMask(true);
        framebuffer.framebufferClear();
        GL11.glPopAttrib();
        framebuffer.bindFramebuffer(true);
        GL11.glMatrixMode(GL11.GL_PROJECTION);
        GL11.glPushMatrix();
        GL11.glLoadIdentity();
        GL11.glOrtho(0, widthUnits, heightUnits, 0, NEAR_PLANE, FAR_PLANE);
        GL11.glMatrixMode(GL11.GL_MODELVIEW);
        GL11.glPushMatrix();
        GL11.glLoadIdentity();
        GL11.glTranslatef(0, 0, DRAW_DEPTH);
        try {
            painter.run();
        } finally {
            GL11.glMatrixMode(GL11.GL_PROJECTION);
            GL11.glPopMatrix();
            GL11.glMatrixMode(GL11.GL_MODELVIEW);
            GL11.glPopMatrix();
            Minecraft.getMinecraft()
                .getFramebuffer()
                .bindFramebuffer(true);
        }
    }

    // Items and text blend their own alpha into the canvas, but the world quad is drawn as a cutout.
    public static void makeOpaque(int... rects) {
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_CURRENT_BIT);
        try {
            GL11.glColorMask(false, false, false, true);
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_BLEND);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glColor4f(1, 1, 1, 1);
            final Tessellator tessellator = Tessellator.instance;
            tessellator.startDrawingQuads();
            for (int i = 0; i + RECT_VALUES <= rects.length; i += RECT_VALUES) {
                final int left = rects[i], top = rects[i + 1], right = rects[i + 2], bottom = rects[i + 3];
                tessellator.addVertex(left, bottom, 0);
                tessellator.addVertex(right, bottom, 0);
                tessellator.addVertex(right, top, 0);
                tessellator.addVertex(left, top, 0);
            }
            tessellator.draw();
        } finally {
            GL11.glPopAttrib();
        }
    }

    // Item glint wipes the alpha it is drawn over, but every item leaves depth behind.
    public static void makeDrawnOpaque(int width, int height) {
        GL11.glPushAttrib(
            GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_CURRENT_BIT | GL11.GL_DEPTH_BUFFER_BIT);
        try {
            GL11.glColorMask(false, false, false, true);
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_BLEND);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            GL11.glDepthFunc(GL11.GL_GREATER);
            GL11.glDepthMask(false);
            GL11.glColor4f(1, 1, 1, 1);
            final Tessellator tessellator = Tessellator.instance;
            tessellator.startDrawingQuads();
            tessellator.addVertex(0, height, BEHIND_DRAWN);
            tessellator.addVertex(width, height, BEHIND_DRAWN);
            tessellator.addVertex(width, 0, BEHIND_DRAWN);
            tessellator.addVertex(0, 0, BEHIND_DRAWN);
            tessellator.draw();
        } finally {
            GL11.glPopAttrib();
        }
    }

    public float[] bindTexture() {
        if (framebuffer == null) return null;
        framebuffer.bindFramebufferTexture();
        return new float[] { framebuffer.framebufferWidth / (float) framebuffer.framebufferTextureWidth,
            framebuffer.framebufferHeight / (float) framebuffer.framebufferTextureHeight };
    }

    public void release() {
        if (framebuffer != null) {
            framebuffer.deleteFramebuffer();
            framebuffer = null;
        }
    }
}
