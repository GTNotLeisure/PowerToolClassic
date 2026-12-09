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

    private WorldPanel() {}

    public static float unit(PanelPlacement placement) {
        return BLOCKS_PER_UNIT * placement.scale / PanelPlacement.DEFAULT_SCALE;
    }

    public static float mountedUnit(float width, float height) {
        return 1F / Math.max(width, height);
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
        final float[] uv = canvas.bindTexture();
        if (uv == null) return;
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
