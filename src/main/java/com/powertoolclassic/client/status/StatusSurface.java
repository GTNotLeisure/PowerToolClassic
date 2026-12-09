package com.powertoolclassic.client.status;

import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;

import org.lwjgl.opengl.GL11;

import com.powertoolclassic.client.panel.OffscreenCanvas;

public class StatusSurface {

    public interface Content {

        /** Panel width in GUI pixels, frame included. */
        int getWidth();

        /** Panel height in GUI pixels, frame included. */
        int getHeight();

        /** Two contents with equal keys draw the same picture, so the panel is not redrawn. */
        String getKey();

        /** Plain text of the first line, shown in the settings screen. May be empty. */
        String getTitle();

        /** Draws inside the frame with the origin at the panel's top-left corner, into the bound framebuffer. */
        void draw();
    }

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

    public void render(Content content, int pixelsPerUnit, int[] frameColors) {
        canvasWidth = Math.max(1, content.getWidth());
        canvasHeight = Math.max(1, content.getHeight());
        canvas.paint(canvasWidth, canvasHeight, pixelsPerUnit, () -> {
            GL11.glPushAttrib(
                GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT
                    | GL11.GL_LIGHTING_BIT
                    | GL11.GL_DEPTH_BUFFER_BIT
                    | GL11.GL_CURRENT_BIT);
            try {
                GL11.glDisable(GL11.GL_LIGHTING);
                GL11.glDisable(GL11.GL_DEPTH_TEST);
                drawFrame(frameColors);
                GL11.glEnable(GL11.GL_TEXTURE_2D);
                GL11.glColor4f(1, 1, 1, 1);
                content.draw();
                OffscreenCanvas.makeOpaque(0, 0, canvasWidth, canvasHeight);
            } finally {
                GL11.glPopAttrib();
            }
        });
    }

    private void drawFrame(int[] colors) {
        final int background = colors[0], borderTop = colors[1], borderBottom = colors[2];
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glDisable(GL11.GL_BLEND);
        GL11.glShadeModel(GL11.GL_SMOOTH);
        final Tessellator tessellator = Tessellator.instance;
        tessellator.startDrawingQuads();
        quad(tessellator, 0, 0, canvasWidth, canvasHeight, background, background);
        tessellator.draw();
        GL11.glEnable(GL11.GL_BLEND);
        OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
        tessellator.startDrawingQuads();
        quad(tessellator, 1, 1, canvasWidth - 1, 2, borderTop, borderTop);
        quad(tessellator, 1, canvasHeight - 2, canvasWidth - 1, canvasHeight - 1, borderBottom, borderBottom);
        quad(tessellator, 1, 2, 2, canvasHeight - 2, borderTop, borderBottom);
        quad(tessellator, canvasWidth - 2, 2, canvasWidth - 1, canvasHeight - 2, borderTop, borderBottom);
        tessellator.draw();
        GL11.glShadeModel(GL11.GL_FLAT);
    }

    private static void quad(Tessellator tessellator, int left, int top, int right, int bottom, int topColor,
        int bottomColor) {
        tessellator.setColorRGBA_I(topColor & 0xFFFFFF, topColor >>> 24);
        tessellator.addVertex(right, top, 0);
        tessellator.addVertex(left, top, 0);
        tessellator.setColorRGBA_I(bottomColor & 0xFFFFFF, bottomColor >>> 24);
        tessellator.addVertex(left, bottom, 0);
        tessellator.addVertex(right, bottom, 0);
    }
}
