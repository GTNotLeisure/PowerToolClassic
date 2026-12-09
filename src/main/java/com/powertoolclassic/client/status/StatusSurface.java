package com.powertoolclassic.client.status;

import net.minecraft.client.renderer.OpenGlHelper;

import org.lwjgl.opengl.GL11;

import com.powertoolclassic.client.panel.OffscreenCanvas;

public class StatusSurface {

    public interface Content {

        /** Panel width in GUI pixels, padding included. */
        int getWidth();

        /** Panel height in GUI pixels, padding included. */
        int getHeight();

        /** Two contents with equal keys draw the same picture, so the panel is not redrawn. */
        String getKey();

        /** Plain text of the first line, shown in the settings screen. May be empty. */
        String getTitle();

        /** Draws text and icons only, with the origin at the panel's top-left corner, into the bound framebuffer. */
        void draw();
    }

    private static final float ALPHA_CUTOFF = 0.1F;

    private final OffscreenCanvas canvas = new OffscreenCanvas();
    private int canvasWidth, canvasHeight;

    public OffscreenCanvas getCanvas() {
        return canvas;
    }

    public int getCanvasWidth() {
        return canvasWidth;
    }

    public int getCanvasHeight() {
        return canvasHeight;
    }

    public void render(Content content, int pixelsPerUnit, int background) {
        canvasWidth = Math.max(1, content.getWidth());
        canvasHeight = Math.max(1, content.getHeight());
        canvas.setBackground(background);
        canvas.paint(canvasWidth, canvasHeight, pixelsPerUnit, () -> {
            GL11.glPushAttrib(
                GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT
                    | GL11.GL_LIGHTING_BIT
                    | GL11.GL_DEPTH_BUFFER_BIT
                    | GL11.GL_CURRENT_BIT);
            try {
                GL11.glDisable(GL11.GL_LIGHTING);
                GL11.glDisable(GL11.GL_DEPTH_TEST);
                GL11.glEnable(GL11.GL_TEXTURE_2D);
                GL11.glEnable(GL11.GL_ALPHA_TEST);
                GL11.glAlphaFunc(GL11.GL_GREATER, ALPHA_CUTOFF);
                GL11.glEnable(GL11.GL_BLEND);
                OpenGlHelper.glBlendFunc(
                    GL11.GL_SRC_ALPHA,
                    GL11.GL_ONE_MINUS_SRC_ALPHA,
                    GL11.GL_ONE,
                    GL11.GL_ONE_MINUS_SRC_ALPHA);
                GL11.glColor4f(1, 1, 1, 1);
                content.draw();
                OffscreenCanvas.makeDrawnOpaque(canvasWidth, canvasHeight);
            } finally {
                GL11.glPopAttrib();
            }
        });
    }
}
