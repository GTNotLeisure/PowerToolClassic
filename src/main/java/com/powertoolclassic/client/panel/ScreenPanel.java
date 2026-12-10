package com.powertoolclassic.client.panel;

import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.Vec3;

import com.powertoolclassic.panel.PanelGeometry;
import com.powertoolclassic.panel.PanelGeometry.Pose;
import com.powertoolclassic.panel.PanelPlacement;
import com.powertoolclassic.panel.ScreenPlacement;

public class ScreenPanel implements PanelStore.Entry {

    public static final float MOUNT_MARGIN = 1 / 64F;
    public static final int[] DEFAULT_FRAME = { 0xCC100010, 0x505000FF, 0x5028007F };

    private static final int PIXELS_PER_UNIT = 3;
    private static final int MOUNTED_PIXELS_PER_BLOCK = 512, MAX_PIXELS_PER_UNIT = 8;
    // Colour takes 4 bytes per pixel and mipmaps a third more, so this keeps one canvas under 12 MB.
    private static final int MAX_CANVAS_PIXELS = 2 * 1024 * 1024;
    private static final float FRAME_BORDER = 1;

    public final ContentSurface surface = new ContentSurface();
    public ContentSurface.Content content;
    public boolean dirty;
    public long lastSeenTick, lastRenderedTick;
    public boolean plateless;
    // The plateless background opacity is baked into the picture, so changing it paints the picture again.
    public float canvasFade = OffscreenCanvas.NO_FADE;
    public boolean centered;
    public boolean hidden;
    public float spanWidth, spanHeight, margin;
    public boolean placed, bothSides;
    public Pose pose;
    public double relX, relY, relZ, anchorX, anchorY, anchorZ;
    public float plateLeft, plateTop, plateRight, plateBottom;
    public ScreenPlacement layoutSettings;
    public ContentSurface.Content layoutContent;
    public int layoutFacing;
    public Pose fixedPose;
    // The unturned wall a mounted panel sits on; offsets follow it, not the panel's own rotation. Null when floating.
    public Pose facePose;
    public double mountShiftX, mountShiftY, mountShiftZ;

    public void setContent(ContentSurface.Content next) {
        if (content != null && content.getKey()
            .equals(next.getKey())) return;
        content = next;
        dirty = true;
    }

    private void setSpan(float width, float height, float contentMargin) {
        if (spanWidth == width && spanHeight == height && margin == contentMargin) return;
        spanWidth = width;
        spanHeight = height;
        margin = contentMargin;
        dirty = true;
    }

    public void render(TileEntity tile, ScreenPlacement settings, int facing, double x, double y, double z,
        double shiftRight, double shiftUp, int[] frameColors, long tick) {
        lastRenderedTick = tick;
        placed = false;
        final float fade = plateless ? Math.max(0, Math.min(1, settings.opacity())) : OffscreenCanvas.NO_FADE;
        if (fade != canvasFade) {
            canvasFade = fade;
            dirty = true;
        }
        final boolean mounted = settings.isMounted();
        final boolean sizeUnknown = mounted && settings.hugsContent() && content == null;
        layout(settings, facing);
        relX = x + settings.centerX() + mountShiftX;
        relY = y + settings.centerY() + mountShiftY;
        relZ = z + settings.centerZ() + mountShiftZ;
        pose = poseFor(settings, facing, relX - mountShiftX, relZ - mountShiftZ);
        if (shiftRight != 0 || shiftUp != 0) {
            final double[] lead = PanelGeometry.toWorld(pose, shiftRight, shiftUp, 0);
            relX += lead[0];
            relY += lead[1];
            relZ += lead[2];
        }
        final boolean viewedFromBack = PanelGeometry.isViewedFromBack(pose, relX, relY, relZ);
        bothSides = settings.showsBothSides();
        if (viewedFromBack && !bothSides) return;
        lastSeenTick = tick;
        anchorX = relX - x + tile.xCoord;
        anchorY = relY - y + tile.yCoord;
        anchorZ = relZ - z + tile.zCoord;
        final OffscreenCanvas canvas = surface.getCanvas();
        if (mounted) {
            if (sizeUnknown) return;
            setPlate(-spanWidth / 2, spanHeight / 2, spanWidth / 2, -spanHeight / 2);
            if (!plateless) WorldPanel.drawPlate(
                relX,
                relY,
                relZ,
                pose,
                1,
                plateLeft,
                plateTop,
                plateRight,
                plateBottom,
                margin / 2,
                frameColors,
                settings.opacity());
            if (!canvas.isReady()) return;
            final int width = surface.getCanvasWidth(), height = surface.getCanvasHeight();
            final float unit = PanelGeometry.mountedUnit(width, height, spanWidth, spanHeight, margin);
            final float[] area = PanelGeometry.mountedContent(width, height, spanWidth, spanHeight, margin);
            final float left = area[0] / unit, top = area[1] / unit;
            drawCanvas(canvas, unit, left, top, left + width, top - height, true, settings);
            return;
        }
        if (!canvas.isReady()) return;
        final float halfWidth = surface.getCanvasWidth() / 2F, top = surface.getCanvasHeight();
        final float left = viewedFromBack ? halfWidth : -halfWidth;
        final float unit = PanelGeometry.unit(settings);
        setPlate(-halfWidth * unit, top * unit, halfWidth * unit, 0);
        if (!plateless) WorldPanel.drawPlate(
            relX,
            relY,
            relZ,
            pose,
            unit,
            -halfWidth,
            top,
            halfWidth,
            0,
            FRAME_BORDER,
            frameColors,
            settings.opacity());
        drawCanvas(canvas, unit, left, top, -left, 0, !plateless, settings);
    }

    public void layout(ScreenPlacement settings, int facing) {
        if (settings == layoutSettings && content == layoutContent && facing == layoutFacing) return;
        layoutSettings = settings;
        layoutContent = content;
        layoutFacing = facing;
        final boolean mounted = settings.isMounted();
        final float contentMargin = mounted ? MOUNT_MARGIN * settings.scale / PanelPlacement.DEFAULT_SCALE : 0;
        final float[] span = span(settings, content, contentMargin);
        setSpan(span[0], span[1], contentMargin);
        fixedPose = mounted || settings.lockDirection ? PanelGeometry.pose(settings, facing, 0, 0) : null;
        mountShiftX = mountShiftY = mountShiftZ = 0;
        facePose = null;
        if (!mounted) return;
        final Pose face = Pose.mounted(settings.mountSide, facing, 0);
        facePose = face;
        final double right = settings.offsetXBlocks(), up = settings.offsetYBlocks(), out = settings.offsetZBlocks();
        final double[] shift = centered ? PanelGeometry.toWorld(face, right, up, out)
            : PanelGeometry.spanCenter(face, spanWidth, spanHeight, right, up, out);
        mountShiftX = shift[0];
        mountShiftY = shift[1];
        mountShiftZ = shift[2];
    }

    // Call layout first. A panel that turns to the viewer gets a new pose every frame.
    public Pose poseFor(ScreenPlacement settings, int facing, double relativeX, double relativeZ) {
        return fixedPose != null ? fixedPose : PanelGeometry.pose(settings, facing, relativeX, relativeZ);
    }

    private void drawCanvas(OffscreenCanvas canvas, float unit, float left, float top, float right, float bottom,
        boolean onPlate, ScreenPlacement settings) {
        if (plateless) {
            WorldPanel.drawCanvasPremultiplied(canvas, relX, relY, relZ, pose, unit, left, top, right, bottom, onPlate);
        } else {
            WorldPanel.drawCanvasOnPlate(
                canvas,
                relX,
                relY,
                relZ,
                pose,
                unit,
                left,
                top,
                right,
                bottom,
                settings.opacity() >= 1);
        }
    }

    private void setPlate(float left, float top, float right, float bottom) {
        placed = true;
        plateLeft = left;
        plateTop = top;
        plateRight = right;
        plateBottom = bottom;
    }

    public boolean isLookedAt(Vec3 eye, Vec3 look, double range) {
        if (!placed) return false;
        final double[] hit = PanelGeometry.lookPoint(pose, anchorX, anchorY, anchorZ, eye, look, range);
        if (hit == null || hit[2] != 0 && !bothSides) return false;
        return hit[0] >= plateLeft && hit[0] <= plateRight && hit[1] >= plateBottom && hit[1] <= plateTop;
    }

    public int pixelsPerUnit() {
        if (content == null) return PIXELS_PER_UNIT;
        final int width = content.getWidth(), height = content.getHeight();
        final int wanted = spanWidth == 0 ? Math.max(1, Math.min(PIXELS_PER_UNIT, affordable(width, height)))
            : mountedPixelsPerUnit(width, height, spanWidth, spanHeight, margin);
        final int fits = OffscreenCanvas.maxTextureSize() / Math.max(1, Math.max(width, height));
        return Math.max(1, Math.min(wanted, fits));
    }

    @Override
    public long lastUsed() {
        return lastRenderedTick;
    }

    @Override
    public void release() {
        surface.getCanvas()
            .release();
    }

    public static float[] span(ScreenPlacement settings, ContentSurface.Content content, float margin) {
        if (!settings.isMounted()) return new float[2];
        final float width = settings.screenWidthBlocks(), height = settings.screenHeightBlocks();
        if (!settings.hugsContent() || content == null) return new float[] { width, height };
        return PanelGeometry
            .mountedHug(Math.max(1, content.getWidth()), Math.max(1, content.getHeight()), width, margin);
    }

    public static int mountedPixelsPerUnit(int width, int height, float spanWidth, float spanHeight, float margin) {
        final int unitsWide = Math.max(1, width), unitsHigh = Math.max(1, height);
        final int sharp = (int) (MOUNTED_PIXELS_PER_BLOCK
            * PanelGeometry.mountedUnit(unitsWide, unitsHigh, spanWidth, spanHeight, margin));
        final int affordable = affordable(unitsWide, unitsHigh);
        final int floor = Math.max(1, Math.min(PIXELS_PER_UNIT, affordable));
        return Math.max(floor, Math.min(MAX_PIXELS_PER_UNIT, Math.min(sharp, affordable)));
    }

    private static int affordable(int width, int height) {
        return (int) Math.sqrt(MAX_CANVAS_PIXELS / ((double) Math.max(1, width) * Math.max(1, height)));
    }
}
