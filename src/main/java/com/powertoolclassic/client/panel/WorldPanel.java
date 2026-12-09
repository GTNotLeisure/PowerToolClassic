package com.powertoolclassic.client.panel;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;

import org.lwjgl.opengl.GL11;

import com.powertoolclassic.panel.PanelMount;
import com.powertoolclassic.panel.PanelPlacement;

public class WorldPanel {

    private static final float BLOCKS_PER_UNIT = 0.01F;
    private static final int FULL_BRIGHT = 240;
    private static final float ALPHA_CUTOFF = 0.1F;
    private static final int LABEL_COLOR = 0xFFFFFF;
    private static final float OVERLAY_DEPTH_OFFSET = -3;
    private static final int COLOR_MAX = 255;

    private WorldPanel() {}

    public static float unit(PanelPlacement placement) {
        return BLOCKS_PER_UNIT * placement.scale / PanelPlacement.DEFAULT_SCALE;
    }

    public static float mountedUnit(float width, float height) {
        return mountedUnit(width, height, 1, 1, 0);
    }

    public static float mountedUnit(float width, float height, float spanWidth, float spanHeight, float margin) {
        return Math.min((spanWidth - 2 * margin) / width, (spanHeight - 2 * margin) / height);
    }

    // Left, top, right and bottom of the content in blocks from the area's centre, pinned to the top-left corner.
    public static float[] mountedContent(float width, float height, float spanWidth, float spanHeight, float margin) {
        final float unit = mountedUnit(width, height, spanWidth, spanHeight, margin);
        final float left = margin - spanWidth / 2, top = spanHeight / 2 - margin;
        return new float[] { left, top, left + width * unit, top - height * unit };
    }

    // Width and height in blocks of an area that fits the content with its margin, the longer one being longSide.
    public static float[] mountedHug(float width, float height, float longSide, float margin) {
        final float unit = (longSide - 2 * margin) / Math.max(width, height);
        return new float[] { width * unit + 2 * margin, height * unit + 2 * margin };
    }

    public static float yawToViewer(double relativeX, double relativeZ) {
        return (float) Math.toDegrees(Math.atan2(-relativeX, relativeZ));
    }

    public static class Pose {

        private final float yaw, pitch, roll;

        public Pose(float yaw, float pitch, float roll) {
            this.yaw = yaw;
            this.pitch = pitch;
            this.roll = roll;
        }

        public float yaw() {
            return yaw;
        }

        public float pitch() {
            return pitch;
        }

        public float roll() {
            return roll;
        }

        public static Pose ofYaw(float yaw) {
            return new Pose(yaw, 0, 0);
        }

        public static Pose mounted(int side, int facing, int rotation) {
            return new Pose(PanelMount.yaw(side, facing), PanelMount.pitch(side), rotation);
        }
    }

    public static Pose pose(PanelPlacement placement, int facing, double relativeX, double relativeZ) {
        if (placement.isMounted()) return Pose.mounted(placement.mountSide, facing, placement.rotation);
        return Pose.ofYaw(placement.lockDirection ? facing + placement.rotation : yawToViewer(relativeX, relativeZ));
    }

    public static double[] toLocal(Pose pose, double dx, double dy, double dz) {
        final double yawAngle = Math.toRadians(pose.yaw() - 180);
        final double yawCos = Math.cos(yawAngle), yawSin = Math.sin(yawAngle);
        final double yawedX = dx * yawCos + dz * yawSin, yawedZ = -dx * yawSin + dz * yawCos;
        final double pitchAngle = Math.toRadians(pose.pitch());
        final double pitchCos = Math.cos(pitchAngle), pitchSin = Math.sin(pitchAngle);
        final double pitchedY = dy * pitchCos + yawedZ * pitchSin, pitchedZ = -dy * pitchSin + yawedZ * pitchCos;
        final double rollAngle = Math.toRadians(pose.roll());
        final double rollCos = Math.cos(rollAngle), rollSin = Math.sin(rollAngle);
        return new double[] { yawedX * rollCos + pitchedY * rollSin, -yawedX * rollSin + pitchedY * rollCos, pitchedZ };
    }

    public static double[] toWorld(Pose pose, double localX, double localY, double localZ) {
        final double[] x = toLocal(pose, 1, 0, 0), y = toLocal(pose, 0, 1, 0), z = toLocal(pose, 0, 0, 1);
        return new double[] { x[0] * localX + x[1] * localY + x[2] * localZ,
            y[0] * localX + y[1] * localY + y[2] * localZ, z[0] * localX + z[1] * localY + z[2] * localZ };
    }

    // A mounted area starts at the top-left corner of its own block face and grows right and down, in blocks.
    // The offsets then move it right, up and away from the face, whatever its own rotation.
    public static double[] spanCenter(Pose face, float spanWidth, float spanHeight, double right, double up,
        double outward) {
        return toWorld(face, (spanWidth - 1) / 2.0 + right, (1 - spanHeight) / 2.0 + up, outward);
    }

    public static boolean isViewedFromBack(Pose pose, double relativeX, double relativeY, double relativeZ) {
        return toLocal(pose, -relativeX, -relativeY, -relativeZ)[2] < 0;
    }

    public static void applyPose(Pose pose) {
        GL11.glRotatef(180 - pose.yaw(), 0, 1, 0);
        GL11.glRotatef(pose.pitch(), 1, 0, 0);
        GL11.glRotatef(pose.roll(), 0, 0, 1);
    }

    public static void drawCanvas(OffscreenCanvas canvas, double x, double y, double z, Pose pose, float unit,
        float left, float top, float right, float bottom) {
        drawCanvas(canvas, x, y, z, pose, unit, left, top, right, bottom, false);
    }

    public static void drawCanvasOnPlate(OffscreenCanvas canvas, double x, double y, double z, Pose pose, float unit,
        float left, float top, float right, float bottom) {
        drawCanvas(canvas, x, y, z, pose, unit, left, top, right, bottom, true);
    }

    private static void drawCanvas(OffscreenCanvas canvas, double x, double y, double z, Pose pose, float unit,
        float left, float top, float right, float bottom, boolean onPlate) {
        final float[] uv = canvas.bindTexture();
        if (uv == null) return;
        GL11.glPushMatrix();
        GL11.glPushAttrib(
            GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT
                | GL11.GL_LIGHTING_BIT
                | GL11.GL_DEPTH_BUFFER_BIT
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
