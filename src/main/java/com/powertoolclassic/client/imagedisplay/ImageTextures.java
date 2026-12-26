package com.powertoolclassic.client.imagedisplay;

import java.nio.IntBuffer;

import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import com.powertoolclassic.client.panel.OffscreenCanvas;
import com.powertoolclassic.client.panel.VideoBudget;

import it.unimi.dsi.fastutil.objects.ReferenceLinkedOpenHashSet;

// Moves decoded pictures into textures a slice at a time. Everything here runs on the render thread only.
public class ImageTextures {

    // About 1 MB of pixels per frame keeps a screen full of new pictures from stalling a single frame.
    private static final int UPLOAD_PIXELS_PER_FRAME = 256 * 1024;

    private static final ReferenceLinkedOpenHashSet<ImageStore.Level> UPLOADING = new ReferenceLinkedOpenHashSet<>();
    private static IntBuffer uploadBuffer;

    private ImageTextures() {}

    public static void queue(ImageStore.Level level) {
        UPLOADING.add(level);
    }

    public static void forget(ImageStore.Level level) {
        UPLOADING.remove(level);
    }

    public static void clear() {
        UPLOADING.clear();
    }

    public static void upload() {
        if (UPLOADING.isEmpty()) return;
        final int previous = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        try {
            int budget = UPLOAD_PIXELS_PER_FRAME;
            while (budget > 0 && !UPLOADING.isEmpty()) {
                final ImageStore.Level level = UPLOADING.first();
                if (level.pending == null || level.state != ImageStore.LOADING) {
                    UPLOADING.remove(level);
                    continue;
                }
                final int frames = level.pending.length;
                if (level.uploadedFrames == 0 && level.uploadedRows == 0 && !allocate(level, frames)) {
                    UPLOADING.remove(level);
                    ImageStore.dropPending(level);
                    level.waitForRoom(VideoBudget.textureBytes(level.width, level.height, frames));
                    continue;
                }
                budget -= uploadSlice(level, budget);
                if (level.uploadedFrames >= level.pending.length) {
                    UPLOADING.remove(level);
                    ImageStore.dropPending(level);
                    level.state = ImageStore.READY;
                }
            }
        } finally {
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, previous);
        }
    }

    public static void delete(ImageStore.Level level) {
        UPLOADING.remove(level);
        if (level.textures.length == 0) return;
        for (int texture : level.textures) GL11.glDeleteTextures(texture);
        level.textures = new int[0];
    }

    private static int uploadSlice(ImageStore.Level level, int budget) {
        final int[][] frames = level.pending;
        final int frame = level.uploadedFrames;
        final int rows = Math.max(1, Math.min(level.height - level.uploadedRows, budget / Math.max(1, level.width)));
        final int count = rows * level.width;
        if (uploadBuffer == null || uploadBuffer.capacity() < count) uploadBuffer = BufferUtils.createIntBuffer(count);
        uploadBuffer.clear();
        uploadBuffer.put(frames[frame], level.uploadedRows * level.width, count)
            .flip();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, level.textures[frame]);
        GL11.glTexSubImage2D(
            GL11.GL_TEXTURE_2D,
            0,
            0,
            level.uploadedRows,
            level.width,
            rows,
            GL12.GL_BGRA,
            GL12.GL_UNSIGNED_INT_8_8_8_8_REV,
            uploadBuffer);
        level.uploadedRows += rows;
        if (level.uploadedRows >= level.height) {
            level.mipmapped = OffscreenCanvas.buildMipmaps();
            GL11.glTexParameteri(
                GL11.GL_TEXTURE_2D,
                GL11.GL_TEXTURE_MIN_FILTER,
                level.mipmapped ? GL11.GL_LINEAR_MIPMAP_LINEAR : GL11.GL_LINEAR);
            level.uploadedRows = 0;
            level.uploadedFrames++;
        }
        return count;
    }

    // The budget is a hard cap: when nothing unseen can be freed the full image is not loaded and the thumbnail
    // stays on screen.
    private static boolean allocate(ImageStore.Level level, int frames) {
        final long bytes = VideoBudget.textureBytes(level.width, level.height, frames);
        if (!level.budget()
            .makeRoom(bytes)) return false;
        level.textures = new int[frames];
        for (int i = 0; i < frames; i++) {
            final int texture = GL11.glGenTextures();
            level.textures[i] = texture;
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
            GL11.glTexImage2D(
                GL11.GL_TEXTURE_2D,
                0,
                GL11.GL_RGBA8,
                level.width,
                level.height,
                0,
                GL12.GL_BGRA,
                GL12.GL_UNSIGNED_INT_8_8_8_8_REV,
                (IntBuffer) null);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        }
        level.magFilter = GL11.GL_LINEAR;
        level.lodBias = 0;
        level.mipmapped = false;
        level.budget()
            .add(level, bytes);
        return true;
    }
}
