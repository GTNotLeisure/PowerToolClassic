package com.powertoolclassic.client.compat;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;

import net.minecraft.client.gui.FontRenderer;

import com.powertoolclassic.PowerToolClassic;

public class AngelicaText {

    private static final String FONT_BATCHER = "angelica$getBatcher";
    private static final String TEXT_MESH = "com.gtnewhorizons.angelica.client.font.TextMesh";
    private static final String GLYPH_SETTINGS = "com.gtnewhorizons.angelica.client.font.GlyphSettings";

    private static Method fontBatcher, beginBatch, endBatch;
    private static Constructor<?> newMesh;
    private static Method freeMesh, meshAnimated, beginCapture, endCapture, replay, glyphSettings, fillRect;

    private AngelicaText() {}

    public static void init() {
        try {
            fontBatcher = FontRenderer.class.getMethod(FONT_BATCHER);
        } catch (NoSuchMethodException e) {
            return;
        } catch (LinkageError e) {
            PowerToolClassic.LOG.warn("Angelica changed its font batching, signs upload each line on its own", e);
            return;
        }
        final Class<?> batcher = fontBatcher.getReturnType();
        try {
            beginBatch = batcher.getMethod("beginDeferredBatch");
            endBatch = batcher.getMethod("endDeferredBatch");
        } catch (ReflectiveOperationException | LinkageError e) {
            fontBatcher = null;
            PowerToolClassic.LOG.warn("Angelica changed its font batching, signs upload each line on its own", e);
            return;
        }
        try {
            final Class<?> mesh = Class.forName(TEXT_MESH);
            final Class<?> settings = Class.forName(GLYPH_SETTINGS);
            newMesh = mesh.getConstructor();
            freeMesh = mesh.getMethod("free");
            meshAnimated = mesh.getMethod("isAnimated");
            beginCapture = batcher.getMethod("beginCapture", mesh);
            endCapture = batcher.getMethod("endCapture");
            replay = batcher.getMethod("replay", mesh, settings);
            glyphSettings = settings.getMethod("current");
            fillRect = batcher.getMethod("fillRect", float.class, float.class, float.class, float.class, int.class);
        } catch (ClassNotFoundException | NoSuchMethodException e) {
            newMesh = null;
        } catch (LinkageError e) {
            newMesh = null;
            PowerToolClassic.LOG.warn("Angelica changed its text meshes, signs lay out their text every frame", e);
        }
    }

    // Angelica uploads its text buffer whenever a batch closes past its size cap, and every drawString outside a
    // batch is a batch of its own; the deferred batch drains the buffer before the cap instead.
    public static Object beginBatch(FontRenderer font) {
        if (fontBatcher == null) return null;
        try {
            final Object batcher = fontBatcher.invoke(font);
            if (batcher != null) beginBatch.invoke(batcher);
            return batcher;
        } catch (ReflectiveOperationException | RuntimeException e) {
            fontBatcher = null;
            PowerToolClassic.LOG.warn("Starting an Angelica font batch failed", e);
            return null;
        }
    }

    public static void endBatch(Object batcher) {
        if (batcher == null) return;
        try {
            endBatch.invoke(batcher);
        } catch (ReflectiveOperationException | RuntimeException e) {
            fontBatcher = null;
            PowerToolClassic.LOG.warn("Ending an Angelica font batch failed", e);
        }
    }

    public static boolean meshesSupported() {
        return fontBatcher != null && newMesh != null;
    }

    public static Object newMesh() {
        if (!meshesSupported()) return null;
        try {
            return newMesh.newInstance();
        } catch (ReflectiveOperationException | RuntimeException e) {
            disableMeshes("Creating an Angelica text mesh failed", e);
            return null;
        }
    }

    public static boolean replay(FontRenderer font, Object mesh) {
        if (!meshesSupported() || mesh == null) return false;
        try {
            final Object batcher = fontBatcher.invoke(font);
            return batcher != null && (Boolean) replay.invoke(batcher, mesh, glyphSettings.invoke(null));
        } catch (ReflectiveOperationException | RuntimeException e) {
            disableMeshes("Replaying an Angelica text mesh failed", e);
            return false;
        }
    }

    // The text drawn between these two calls is shown this frame and recorded into the mesh.
    public static Object beginCapture(FontRenderer font, Object mesh) {
        if (!meshesSupported() || mesh == null) return null;
        try {
            final Object batcher = fontBatcher.invoke(font);
            if (batcher != null) {
                beginBatch.invoke(batcher);
                beginCapture.invoke(batcher, mesh);
            }
            return batcher;
        } catch (ReflectiveOperationException | RuntimeException e) {
            disableMeshes("Starting an Angelica text capture failed", e);
            return null;
        }
    }

    public static void endCapture(Object batcher) {
        if (batcher == null || endCapture == null) return;
        try {
            try {
                endCapture.invoke(batcher);
            } finally {
                endBatch.invoke(batcher);
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            disableMeshes("Ending an Angelica text capture failed", e);
        }
    }

    public static void fillRect(Object batcher, float left, float top, float right, float bottom, int argb) {
        if (batcher == null || fillRect == null) return;
        try {
            fillRect.invoke(batcher, left, top, right, bottom, argb);
        } catch (ReflectiveOperationException | RuntimeException e) {
            disableMeshes("Drawing an Angelica text background failed", e);
        }
    }

    public static boolean isAnimated(Object mesh) {
        if (mesh == null || meshAnimated == null) return false;
        try {
            return (Boolean) meshAnimated.invoke(mesh);
        } catch (ReflectiveOperationException | RuntimeException e) {
            disableMeshes("Reading an Angelica text mesh failed", e);
            return true;
        }
    }

    public static void free(Object mesh) {
        if (mesh == null || freeMesh == null) return;
        try {
            freeMesh.invoke(mesh);
        } catch (ReflectiveOperationException | RuntimeException e) {
            PowerToolClassic.LOG.warn("Freeing an Angelica text mesh failed", e);
        }
    }

    private static void disableMeshes(String message, Exception e) {
        newMesh = null;
        PowerToolClassic.LOG.warn(message, e);
    }
}
