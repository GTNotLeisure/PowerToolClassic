package com.powertoolclassic.panel;

import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.Vec3;

public class PanelGeometry {

    private static final float BLOCKS_PER_UNIT = 0.01F;
    private static final double PARALLEL = 1.0E-6;
    private static final double FLOATING_REACH = 3, FLOATING_REACH_PER_SCALE = 25;

    private PanelGeometry() {}

    public static float unit(PanelPlacement placement) {
        return BLOCKS_PER_UNIT * placement.scale / PanelPlacement.DEFAULT_SCALE;
    }

    public static float mountedUnit(float width, float height) {
        return mountedUnit(width, height, 1, 1, 0);
    }

    public static float mountedUnit(float width, float height, float spanWidth, float spanHeight, float margin) {
        return Math.min((spanWidth - 2 * margin) / width, (spanHeight - 2 * margin) / height);
    }

    public static float[] mountedContent(float width, float height, float spanWidth, float spanHeight, float margin) {
        final float unit = mountedUnit(width, height, spanWidth, spanHeight, margin);
        final float left = margin - spanWidth / 2, top = spanHeight / 2 - margin;
        return new float[] { left, top, left + width * unit, top - height * unit };
    }

    public static float[] mountedHug(float width, float height, float longSide, float margin) {
        final float unit = (longSide - 2 * margin) / Math.max(width, height);
        return new float[] { width * unit + 2 * margin, height * unit + 2 * margin };
    }

    public static float yawToViewer(double relativeX, double relativeZ) {
        return (float) Math.toDegrees(Math.atan2(-relativeX, relativeZ));
    }

    public static class Pose {

        public final float yaw, pitch, roll;
        private final double yawCos, yawSin, pitchCos, pitchSin, rollCos, rollSin;

        public Pose(float yaw, float pitch, float roll) {
            this.yaw = yaw;
            this.pitch = pitch;
            this.roll = roll;
            final double yawAngle = Math.toRadians(yaw - 180);
            yawCos = Math.cos(yawAngle);
            yawSin = Math.sin(yawAngle);
            final double pitchAngle = Math.toRadians(pitch);
            pitchCos = Math.cos(pitchAngle);
            pitchSin = Math.sin(pitchAngle);
            final double rollAngle = Math.toRadians(roll);
            rollCos = Math.cos(rollAngle);
            rollSin = Math.sin(rollAngle);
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
        final double yawedX = dx * pose.yawCos + dz * pose.yawSin, yawedZ = -dx * pose.yawSin + dz * pose.yawCos;
        final double pitchedY = dy * pose.pitchCos + yawedZ * pose.pitchSin;
        final double pitchedZ = -dy * pose.pitchSin + yawedZ * pose.pitchCos;
        return new double[] { yawedX * pose.rollCos + pitchedY * pose.rollSin,
            -yawedX * pose.rollSin + pitchedY * pose.rollCos, pitchedZ };
    }

    public static double[] toWorld(Pose pose, double localX, double localY, double localZ) {
        final double yawedX = localX * pose.rollCos - localY * pose.rollSin;
        final double pitchedY = localX * pose.rollSin + localY * pose.rollCos;
        final double worldY = pitchedY * pose.pitchCos - localZ * pose.pitchSin;
        final double yawedZ = pitchedY * pose.pitchSin + localZ * pose.pitchCos;
        return new double[] { yawedX * pose.yawCos - yawedZ * pose.yawSin, worldY,
            yawedX * pose.yawSin + yawedZ * pose.yawCos };
    }

    public static double[] spanCenter(Pose face, float spanWidth, float spanHeight, double right, double up,
        double outward) {
        return toWorld(face, (spanWidth - 1) / 2.0 + right, (1 - spanHeight) / 2.0 + up, outward);
    }

    public static class Mount {

        public float width, height;
        public Pose face;
        public double shiftX, shiftY, shiftZ;
    }

    // Shared by the renderers and the render bounds so the drawn screen and its bounds cannot drift apart. A zero
    // content size means it is not known yet; a hugging screen then takes its full size.
    public static Mount mount(ScreenPlacement settings, int facing, float contentWidth, float contentHeight,
        float margin, boolean centered) {
        final Mount mount = new Mount();
        mount.width = settings.screenWidthBlocks();
        mount.height = settings.screenHeightBlocks();
        if (settings.hugsContent() && contentWidth > 0 && contentHeight > 0) {
            final float[] hug = mountedHug(contentWidth, contentHeight, mount.width, margin);
            mount.width = hug[0];
            mount.height = hug[1];
        }
        mount.face = Pose.mounted(settings.mountSide, facing, 0);
        final double right = settings.offsetXBlocks(), up = settings.offsetYBlocks(), out = settings.offsetZBlocks();
        final double[] shift = centered ? toWorld(mount.face, right, up, out)
            : spanCenter(mount.face, mount.width, mount.height, right, up, out);
        mount.shiftX = shift[0];
        mount.shiftY = shift[1];
        mount.shiftZ = shift[2];
        return mount;
    }

    public static double[] lookPoint(Pose pose, double anchorX, double anchorY, double anchorZ, Vec3 eye, Vec3 look,
        double range) {
        final double[] localEye = toLocal(pose, eye.xCoord - anchorX, eye.yCoord - anchorY, eye.zCoord - anchorZ);
        final double[] direction = toLocal(pose, look.xCoord, look.yCoord, look.zCoord);
        if (Math.abs(direction[2]) < PARALLEL) return null;
        final double t = -localEye[2] / direction[2];
        if (t <= 0 || t > range) return null;
        return new double[] { localEye[0] + direction[0] * t, localEye[1] + direction[1] * t, localEye[2] < 0 ? 1 : 0,
            t };
    }

    public static boolean isViewedFromBack(Pose pose, double relativeX, double relativeY, double relativeZ) {
        final double yawedZ = relativeX * pose.yawSin - relativeZ * pose.yawCos;
        return relativeY * pose.pitchSin + yawedZ * pose.pitchCos < 0;
    }

    public static AxisAlignedBB renderBounds(TileEntity tile, ScreenPlacement settings, int facing, double extra) {
        final AxisAlignedBB block = AxisAlignedBB
            .getBoundingBox(tile.xCoord, tile.yCoord, tile.zCoord, tile.xCoord + 1, tile.yCoord + 1, tile.zCoord + 1);
        if (settings.isMounted()) {
            final Mount mount = mount(settings, facing, 0, 0, 0, false);
            final double reach = (settings.hugsContent() ? mount.width : Math.hypot(mount.width, mount.height) / 2)
                + extra;
            final double centerX = tile.xCoord + settings.centerX() + mount.shiftX;
            final double centerY = tile.yCoord + settings.centerY() + mount.shiftY;
            final double centerZ = tile.zCoord + settings.centerZ() + mount.shiftZ;
            return AxisAlignedBB
                .getBoundingBox(
                    centerX - reach,
                    centerY - reach,
                    centerZ - reach,
                    centerX + reach,
                    centerY + reach,
                    centerZ + reach)
                .func_111270_a(block);
        }
        final double reach = FLOATING_REACH + settings.scale / FLOATING_REACH_PER_SCALE + extra;
        final double centerX = tile.xCoord + settings.centerX();
        final double centerY = tile.yCoord + settings.centerY();
        final double centerZ = tile.zCoord + settings.centerZ();
        return AxisAlignedBB
            .getBoundingBox(
                centerX - reach,
                centerY - 1 - extra,
                centerZ - reach,
                centerX + reach,
                centerY + reach * 2,
                centerZ + reach)
            .func_111270_a(block);
    }
}
