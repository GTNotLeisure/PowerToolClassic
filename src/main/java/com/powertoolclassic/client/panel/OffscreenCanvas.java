package com.powertoolclassic.client.panel;

import java.nio.ByteBuffer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.shader.Framebuffer;

import org.lwjgl.opengl.ARBFramebufferObject;
import org.lwjgl.opengl.ContextCapabilities;
import org.lwjgl.opengl.EXTFramebufferObject;
import org.lwjgl.opengl.EXTTextureFilterAnisotropic;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GLContext;

import com.cleanroommc.modularui.utils.Color;
import com.powertoolclassic.Config;
import com.powertoolclassic.PowerToolClassic;

public class OffscreenCanvas implements VideoBudget.Entry {

    private static final float NEAR_PLANE = 1000, FAR_PLANE = 3000, DRAW_DEPTH = -2000;
    private static final float BEHIND_DRAWN = -900;
    private static final int RECT_VALUES = 4;
    private static final int BYTES_PER_PIXEL = 4;
    private static final long BYTES_PER_MEGABYTE = 1024 * 1024;
    private static final int MAX_SHARED_SCRATCH_PIXELS = 4 * 1024 * 1024;
    private static final float MAX_ANISOTROPY = 8;
    private static final float MIN_LOD_BIAS = -4, LOD_BIAS_STEP = 0.05F;
    private static final double LN2 = Math.log(2);
    public static final float FAINT_ALPHA = 0.004F;
    private static final float SOLID_ALPHA = 0.99F;
    public static final float NO_FADE = -1;

    public static final VideoBudget BUDGET = new VideoBudget(() -> Config.canvasMemoryMegabytes * BYTES_PER_MEGABYTE);
    private static Framebuffer scratch;
    private static int maxTextureSize;
    private static boolean capabilitiesRead, anisotropySupported;
    private static MipmapCall mipmapCall;

    private int texture = -1, width, height;
    private long lastUsed;
    private float lodBias;
    private int background;

    private interface MipmapCall {

        /** Builds the smaller levels of the bound 2D texture from its full-size level. */
        void generate();
    }

    public void setBackground(int rgb) {
        background = rgb;
    }

    public static boolean isAvailable() {
        return OpenGlHelper.isFramebufferEnabled();
    }

    // With mipmaps a distant canvas averages its texels, so text edges come out partly transparent.
    public static boolean smoothsDistance() {
        readCapabilities();
        return mipmapCall != null;
    }

    public static int maxTextureSize() {
        readCapabilities();
        return maxTextureSize;
    }

    public boolean isReady() {
        return texture >= 0;
    }

    public void paint(int widthUnits, int heightUnits, int pixelsPerUnit, Runnable painter) {
        paint(widthUnits, heightUnits, pixelsPerUnit, NO_FADE, painter);
    }

    // With a fade of 0 to 1 the picture is stored premultiplied: everything drawn becomes a box of that opacity,
    // and only solid text and icons keep their full colour.
    public void paint(int widthUnits, int heightUnits, int pixelsPerUnit, float fade, Runnable painter) {
        readCapabilities();
        final int[] pixels = pixelSize(widthUnits, heightUnits, pixelsPerUnit, maxTextureSize);
        final int pixelsWide = pixels[0], pixelsHigh = pixels[1];
        prepareScratch(pixelsWide, pixelsHigh);
        scratch
            .setFramebufferColor(Color.getRedF(background), Color.getGreenF(background), Color.getBlueF(background), 0);
        GL11.glPushAttrib(GL11.GL_DEPTH_BUFFER_BIT);
        GL11.glDepthMask(true);
        scratch.framebufferClear();
        GL11.glPopAttrib();
        scratch.bindFramebuffer(false);
        GL11.glViewport(0, 0, pixelsWide, pixelsHigh);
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
            final int previous = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
            try {
                keep(pixelsWide, pixelsHigh, fade);
            } finally {
                GL11.glBindTexture(GL11.GL_TEXTURE_2D, previous);
                Minecraft.getMinecraft()
                    .getFramebuffer()
                    .bindFramebuffer(true);
            }
        }
    }

    // The content decides the size of a canvas, and an item can come with a tooltip of any length. A canvas that would
    // be too large is made smaller; the whole content still fits, less sharply.
    public static int[] pixelSize(int widthUnits, int heightUnits, int pixelsPerUnit, int maxSide) {
        final long wide = Math.max(1, Math.min(maxSide, (long) widthUnits * pixelsPerUnit));
        final long high = Math.max(1, Math.min(maxSide, (long) heightUnits * pixelsPerUnit));
        final double shrink = Math.min(1, Math.sqrt((double) ScreenPanel.MAX_CANVAS_PIXELS / (wide * high)));
        return new int[] { Math.max(1, (int) (wide * shrink)), Math.max(1, (int) (high * shrink)) };
    }

    private static void prepareScratch(int pixelsWide, int pixelsHigh) {
        if (scratch == null) {
            scratch = new Framebuffer(pixelsWide, pixelsHigh, true);
            return;
        }
        if (scratch.framebufferWidth >= pixelsWide && scratch.framebufferHeight >= pixelsHigh) return;
        int wide = Math.max(pixelsWide, scratch.framebufferWidth);
        int high = Math.max(pixelsHigh, scratch.framebufferHeight);
        if ((long) wide * high > MAX_SHARED_SCRATCH_PIXELS) {
            wide = pixelsWide;
            high = pixelsHigh;
        }
        scratch.createBindFramebuffer(wide, high);
    }

    // Copies the drawn area out of the scratch buffer, which is still bound for reading.
    private void keep(int pixelsWide, int pixelsHigh, float fade) {
        if (texture < 0 || width != pixelsWide || height != pixelsHigh) {
            final long levels = mipmapCall != null ? 4 : 3;
            final long needed = (long) pixelsWide * pixelsHigh * BYTES_PER_PIXEL * levels / 3;
            free();
            BUDGET.makeRoom(needed);
            texture = GL11.glGenTextures();
            width = pixelsWide;
            height = pixelsHigh;
            BUDGET.add(this, needed);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
            GL11.glTexImage2D(
                GL11.GL_TEXTURE_2D,
                0,
                GL11.GL_RGBA8,
                width,
                height,
                0,
                GL11.GL_RGBA,
                GL11.GL_UNSIGNED_BYTE,
                (ByteBuffer) null);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
            if (anisotropySupported) GL11.glTexParameterf(
                GL11.GL_TEXTURE_2D,
                EXTTextureFilterAnisotropic.GL_TEXTURE_MAX_ANISOTROPY_EXT,
                Math.min(MAX_ANISOTROPY, OpenGlHelper.anisotropicFilteringMax));
            lodBias = 0;
        } else {
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
        }
        GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, width, height);
        if (fade >= 0) {
            bakeFade(fade);
            GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, width, height);
        }
        if (mipmapCall != null) {
            mipmapCall.generate();
            // A mipmap filter on a texture without its smaller levels samples nothing, so it waits for them.
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR_MIPMAP_LINEAR);
        }
        lastUsed = Minecraft.getSystemTime();
    }

    // Font, item and tooltip drawing overwrite or square the alpha they draw over, so the alpha of the first copy
    // only tells what was drawn. The bound texture is drawn back into the scratch buffer one texel per pixel.
    private static void bakeFade(float fade) {
        GL11.glPushAttrib(
            GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT
                | GL11.GL_DEPTH_BUFFER_BIT
                | GL11.GL_CURRENT_BIT
                | GL11.GL_LIGHTING_BIT
                | GL11.GL_TEXTURE_BIT);
        GL11.glMatrixMode(GL11.GL_PROJECTION);
        GL11.glPushMatrix();
        GL11.glLoadIdentity();
        GL11.glOrtho(0, 1, 0, 1, -1, 1);
        GL11.glMatrixMode(GL11.GL_MODELVIEW);
        GL11.glPushMatrix();
        GL11.glLoadIdentity();
        try {
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
            GL11.glClearColor(0, 0, 0, 0);
            GL11.glDepthMask(true);
            GL11.glClear(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);
            GL11.glDisable(GL11.GL_BLEND);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            GL11.glEnable(GL11.GL_ALPHA_TEST);
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            GL11.glDepthFunc(GL11.GL_ALWAYS);
            GL11.glAlphaFunc(GL11.GL_GREATER, FAINT_ALPHA);
            GL11.glColor4f(fade, fade, fade, 1);
            fullQuad();
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDepthMask(false);
            GL11.glDepthFunc(GL11.GL_EQUAL);
            GL11.glColorMask(false, false, false, true);
            GL11.glColor4f(1, 1, 1, fade);
            fullQuad();
            GL11.glColorMask(true, true, true, true);
            GL11.glDepthFunc(GL11.GL_ALWAYS);
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            GL11.glEnable(GL11.GL_ALPHA_TEST);
            GL11.glAlphaFunc(GL11.GL_GREATER, SOLID_ALPHA);
            GL11.glColor4f(1, 1, 1, 1);
            fullQuad();
        } finally {
            GL11.glMatrixMode(GL11.GL_PROJECTION);
            GL11.glPopMatrix();
            GL11.glMatrixMode(GL11.GL_MODELVIEW);
            GL11.glPopMatrix();
            GL11.glPopAttrib();
        }
    }

    private static void fullQuad() {
        final Tessellator tessellator = Tessellator.instance;
        tessellator.startDrawingQuads();
        tessellator.addVertexWithUV(0, 0, 0, 0, 0);
        tessellator.addVertexWithUV(1, 0, 0, 1, 0);
        tessellator.addVertexWithUV(1, 1, 0, 1, 1);
        tessellator.addVertexWithUV(0, 1, 0, 0, 1);
        tessellator.draw();
    }

    // Render thread only: LWJGL 2 answers from the calling thread's GL context and throws where there is none.
    private static void readCapabilities() {
        if (capabilitiesRead) return;
        capabilitiesRead = true;
        maxTextureSize = Minecraft.getGLMaximumTextureSize();
        final ContextCapabilities capabilities = GLContext.getCapabilities();
        final boolean anySize = capabilities.OpenGL20 || capabilities.GL_ARB_texture_non_power_of_two;
        if (anySize && capabilities.OpenGL30) mipmapCall = () -> GL30.glGenerateMipmap(GL11.GL_TEXTURE_2D);
        else if (anySize && capabilities.GL_ARB_framebuffer_object)
            mipmapCall = () -> ARBFramebufferObject.glGenerateMipmap(GL11.GL_TEXTURE_2D);
        else if (anySize && capabilities.GL_EXT_framebuffer_object)
            mipmapCall = () -> EXTFramebufferObject.glGenerateMipmapEXT(GL11.GL_TEXTURE_2D);
        anisotropySupported = OpenGlHelper.anisotropicFilteringSupported;
        if (mipmapCall == null) PowerToolClassic.LOG.info("No mipmap support, distant panel text may shimmer");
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

    public boolean bindTexture() {
        if (texture < 0) return false;
        lastUsed = Minecraft.getSystemTime();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
        return true;
    }

    public int pixelWidth() {
        return width;
    }

    // Mipmaps take over once a texel is smaller than a screen pixel. The bias moves that point out to
    // Config.sharpDistance for this picture, whose texels are texelBlocks wide. Call it with the texture bound.
    public void keepSharpWithin(float texelBlocks) {
        if (mipmapCall == null || texture < 0) return;
        lodBias = applySharpBias(texelBlocks, lodBias);
    }

    public static float applySharpBias(float texelBlocks, float currentBias) {
        float bias = 0;
        if (Config.sharpDistance > 0 && texelBlocks > 0) {
            final Minecraft mc = Minecraft.getMinecraft();
            final double pixelBlocks = Config.sharpDistance * 2
                * Math.tan(Math.toRadians(mc.gameSettings.fovSetting) / 2)
                / Math.max(1, mc.displayHeight);
            bias = (float) Math.max(MIN_LOD_BIAS, Math.min(0, -Math.log(pixelBlocks / texelBlocks) / LN2));
        }
        if (Math.abs(bias - currentBias) < LOD_BIAS_STEP) return currentBias;
        GL11.glTexParameterf(GL11.GL_TEXTURE_2D, GL14.GL_TEXTURE_LOD_BIAS, bias);
        return bias;
    }

    public static boolean buildMipmaps() {
        readCapabilities();
        if (mipmapCall == null) return false;
        mipmapCall.generate();
        return true;
    }

    @Override
    public long lastUsed() {
        return lastUsed;
    }

    @Override
    public void free() {
        if (texture < 0) return;
        GL11.glDeleteTextures(texture);
        texture = -1;
        BUDGET.remove(this);
    }
}
