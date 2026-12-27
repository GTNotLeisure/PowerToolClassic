package com.powertoolclassic.client.imagedisplay;

import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.StatCollector;

import org.lwjgl.opengl.GL11;

import com.powertoolclassic.client.compat.ClientMods;
import com.powertoolclassic.client.panel.DisplayBeam;
import com.powertoolclassic.client.panel.OffscreenCanvas;
import com.powertoolclassic.client.panel.PanelDraw;
import com.powertoolclassic.client.panel.ScreenPanel;
import com.powertoolclassic.imagedisplay.ImageDisplayConfig;
import com.powertoolclassic.imagedisplay.TileImageDisplay;
import com.powertoolclassic.imagedisplay.TileImageDisplay.ImageSettings;
import com.powertoolclassic.panel.PanelGeometry;
import com.powertoolclassic.panel.PanelGeometry.Pose;
import com.powertoolclassic.panel.PanelPlacement;
import com.powertoolclassic.panel.ViewDistance;

public class ImageDisplayRenderer extends TileEntitySpecialRenderer {

    private static final float PLACEHOLDER_OPACITY = 0.75F;
    private static final float LABEL_WIDTH_SHARE = 0.8F, LABEL_HEIGHT_SHARE = 0.2F;
    private static final int FONT_HEIGHT = 8;
    // Render thread only; reused so drawing many displays does not allocate every frame.
    private static final Layout SHARED = new Layout();
    private static final Map<TileImageDisplay, Layout> MOUNTED = new WeakHashMap<>();

    @Override
    public void renderTileEntityAt(TileEntity tile, double x, double y, double z, float partialTicks) {
        if (!(tile instanceof TileImageDisplay display) || ClientMods.isShadowPass()) return;
        if (DisplayBeam.isBeamPass()) DisplayBeam.WIDE.draw(display, x, y, z);
        else render(display, x, y, z);
    }

    private static void render(TileImageDisplay display, double x, double y, double z) {
        final ImageSettings settings = display.settings;
        final int imageWidth = display.hasImage() ? display.imageWidth : 1;
        final int imageHeight = display.hasImage() ? display.imageHeight : 1;
        final Layout layout = settings.isMounted() ? mountedLayout(display, imageWidth, imageHeight, x, y, z)
            : layout(SHARED, settings, display.facing, imageWidth, imageHeight, x, y, z);
        if (layout == null) return;
        layout.y += display.hintLift(settings.centerY());
        String placeholder = null;
        ImageStore.Level level = null;
        if (!display.hasImage()) placeholder = "powertoolclassic.image_display.empty";
        else if (hiddenUploader(display)) placeholder = "powertoolclassic.image_display.hidden";
        else {
            final ImageStore.Picture picture = picture(display);
            if (picture == null) placeholder = linkPlaceholder(display);
            else if (picture.removed()) placeholder = "powertoolclassic.image_display.removed";
            else {
                level = choose(picture, settings, x * x + y * y + z * z);
                if (level == null) placeholder = picture.linkFailed() ? "powertoolclassic.image_display.link_failed"
                    : picture.full.state == ImageStore.FAILED && picture.thumbnail.state == ImageStore.FAILED
                        ? "powertoolclassic.image_display.failed"
                        : "powertoolclassic.image_display.loading";
            }
        }
        final boolean ready = level != null;
        final boolean plate = settings.backgroundOpacity > 0 || !ready;
        if (plate) PanelDraw.drawPlate(
            layout.x,
            layout.y,
            layout.z,
            layout.pose,
            1,
            layout.plate[0],
            layout.plate[1],
            layout.plate[2],
            layout.plate[3],
            layout.margin / 2,
            ScreenPanel.DEFAULT_FRAME,
            ready ? settings.opacity() : Math.max(settings.opacity(), PLACEHOLDER_OPACITY));
        if (!ready) {
            drawLabel(placeholder, layout);
            return;
        }
        if (display.isLink()) display.takeShape(level.width, level.height);
        final boolean nearest = settings.sharpPixels || display.isLink() && settings.pixelateSide > 0
            || Math.max(imageWidth, imageHeight) <= ImageImport.SMALL_SIDE;
        drawImage(level, layout, nearest, plate && settings.opacity() >= 1);
    }

    private static ImageStore.Picture picture(TileImageDisplay display) {
        if (!display.isLink()) return ImageStore.stored(display.imageHash);
        if (!ImageDisplayConfig.loadLinkImages) return null;
        final ImageLinkTable.Link link = ImageLinkTable.find(display);
        if (link == null || link.banned) return null;
        return ImageStore.linked(display.linkId, link.url, display.settings.pixelateSide);
    }

    private static String linkPlaceholder(TileImageDisplay display) {
        if (!ImageDisplayConfig.loadLinkImages) return "powertoolclassic.image_display.link_hidden";
        final ImageLinkTable.Link link = ImageLinkTable.find(display);
        return link != null && link.banned ? "powertoolclassic.image_display.removed"
            : "powertoolclassic.image_display.loading";
    }

    // Beyond the animation distance only the thumbnail is drawn. Close up the thumbnail is asked for first, so
    // something shows quickly, and the full image follows once the thumbnail is settled.
    private static ImageStore.Level choose(ImageStore.Picture picture, ImageSettings settings, double distanceSquared) {
        final double near = ViewDistance
            .reach(ImageDisplayConfig.fullImageDistance, settings.viewSize(), settings.viewOffset());
        final ImageStore.Level thumbnail = ImageStore.use(picture, false);
        if (distanceSquared <= near * near && (thumbnail.ready() || thumbnail.state == ImageStore.FAILED)) {
            final ImageStore.Level full = ImageStore.use(picture, true);
            if (full.ready()) return full;
        }
        return thumbnail.ready() ? thumbnail : null;
    }

    private static boolean hiddenUploader(TileImageDisplay display) {
        if (ImageDisplayConfig.loadOthersImages || display.addedBy == null) return false;
        final EntityPlayer player = Minecraft.getMinecraft().thePlayer;
        return player == null || !display.addedBy.equals(player.getUniqueID());
    }

    public static class Layout {

        public double x, y, z;
        public Pose pose;
        public float margin;
        public final float[] plate = new float[4], image = new float[4], uv = { 0, 0, 1, 1 };
        public ImageSettings mountedFor;
        public int mountedFacing, mountedWidth, mountedHeight;
        public double shiftX, shiftY, shiftZ;
    }

    public static Layout layout(ImageSettings settings, int facing, int imageWidth, int imageHeight, double x, double y,
        double z) {
        return layout(new Layout(), settings, facing, imageWidth, imageHeight, x, y, z);
    }

    // A mounted layout does not depend on the camera, so it is kept per display and only redone when the settings
    // object, facing or picture size change. Settings are replaced, never changed in place.
    private static Layout mountedLayout(TileImageDisplay display, int imageWidth, int imageHeight, double x, double y,
        double z) {
        final Layout layout = MOUNTED.computeIfAbsent(display, key -> new Layout());
        final ImageSettings settings = display.settings;
        if (layout.mountedFor != settings || layout.mountedFacing != display.facing
            || layout.mountedWidth != imageWidth
            || layout.mountedHeight != imageHeight) {
            placeMounted(layout, settings, display.facing, imageWidth, imageHeight);
        }
        layout.x = x + settings.centerX() + layout.shiftX;
        layout.y = y + settings.centerY() + layout.shiftY;
        layout.z = z + settings.centerZ() + layout.shiftZ;
        return layout;
    }

    private static void placeMounted(Layout layout, ImageSettings settings, int facing, int imageWidth,
        int imageHeight) {
        layout.mountedFor = settings;
        layout.mountedFacing = facing;
        layout.mountedWidth = imageWidth;
        layout.mountedHeight = imageHeight;
        setRect(layout.uv, 0, 0, 1, 1);
        final float margin = margin(settings);
        layout.margin = margin;
        final PanelGeometry.Mount mount = PanelGeometry.mount(settings, facing, imageWidth, imageHeight, margin, false);
        layout.shiftX = mount.shiftX;
        layout.shiftY = mount.shiftY;
        layout.shiftZ = mount.shiftZ;
        layout.pose = PanelGeometry.pose(settings, facing, 0, 0);
        setRect(layout.plate, -mount.width / 2, mount.height / 2, mount.width / 2, -mount.height / 2);
        fit(layout, settings.fit, imageWidth, imageHeight, mount.width - 2 * margin, mount.height - 2 * margin);
    }

    private static float margin(ImageSettings settings) {
        return settings.backgroundOpacity > 0 ? ScreenPanel.MOUNT_MARGIN * settings.scale / PanelPlacement.DEFAULT_SCALE
            : 0;
    }

    public static Layout layout(Layout layout, ImageSettings settings, int facing, int imageWidth, int imageHeight,
        double x, double y, double z) {
        if (settings.isMounted()) {
            placeMounted(layout, settings, facing, imageWidth, imageHeight);
            layout.x = x + settings.centerX() + layout.shiftX;
            layout.y = y + settings.centerY() + layout.shiftY;
            layout.z = z + settings.centerZ() + layout.shiftZ;
            return layout;
        }
        layout.mountedFor = null;
        setRect(layout.uv, 0, 0, 1, 1);
        final float margin = margin(settings);
        layout.margin = margin;
        layout.x = x + settings.centerX();
        layout.y = y + settings.centerY();
        layout.z = z + settings.centerZ();
        layout.pose = PanelGeometry.pose(settings, facing, layout.x, layout.z);
        final float longest = (float) settings.scale / PanelPlacement.DEFAULT_SCALE;
        final float width = longest * imageWidth / Math.max(imageWidth, imageHeight);
        final float height = longest * imageHeight / Math.max(imageWidth, imageHeight);
        final boolean fromBack = PanelGeometry.isViewedFromBack(layout.pose, layout.x, layout.y, layout.z);
        if (fromBack && !settings.showsBothSides()) return null;
        setRect(layout.image, -width / 2, height + margin, width / 2, margin);
        setRect(layout.plate, -width / 2 - margin, height + 2 * margin, width / 2 + margin, 0);
        if (fromBack) setRect(layout.uv, 1, 0, 0, 1);
        return layout;
    }

    public static void fit(Layout layout, int fit, int imageWidth, int imageHeight, float areaWidth, float areaHeight) {
        final float imageAspect = (float) imageWidth / imageHeight, areaAspect = areaWidth / areaHeight;
        float width = areaWidth, height = areaHeight;
        if (fit == ImageSettings.FIT_CONTAIN) {
            if (areaAspect > imageAspect) width = areaHeight * imageAspect;
            else height = areaWidth / imageAspect;
        } else if (fit == ImageSettings.FIT_COVER) {
            if (areaAspect > imageAspect) {
                final float shown = imageAspect / areaAspect;
                setRect(layout.uv, 0, (1 - shown) / 2, 1, (1 + shown) / 2);
            } else {
                final float shown = areaAspect / imageAspect;
                setRect(layout.uv, (1 - shown) / 2, 0, (1 + shown) / 2, 1);
            }
        }
        setRect(layout.image, -width / 2, height / 2, width / 2, -height / 2);
    }

    private static void setRect(float[] rect, float left, float top, float right, float bottom) {
        rect[0] = left;
        rect[1] = top;
        rect[2] = right;
        rect[3] = bottom;
    }

    private static void drawImage(ImageStore.Level level, Layout layout, boolean sharpPixels, boolean onPlate) {
        if (!level.bind()) return;
        applyFilter(level, layout, sharpPixels);
        PanelDraw.drawTexture(
            layout.x,
            layout.y,
            layout.z,
            layout.pose,
            1,
            layout.image,
            layout.uv,
            level.translucent ? PanelDraw.BLEND_STRAIGHT : PanelDraw.BLEND_NONE,
            PanelDraw.HALF_ALPHA,
            onPlate);
    }

    // The texture is shared by every display showing the picture, so its filter follows whoever draws it. Animations
    // have one texture per frame, so their filter is set on every draw.
    private static void applyFilter(ImageStore.Level level, Layout layout, boolean sharpPixels) {
        final int magFilter = sharpPixels ? GL11.GL_NEAREST : GL11.GL_LINEAR;
        final boolean animated = level.textures.length > 1;
        if (animated || level.magFilter != magFilter) {
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, magFilter);
            level.magFilter = magFilter;
        }
        if (!level.mipmapped) return;
        final float shownTexels = Math.max(1, Math.abs(layout.uv[2] - layout.uv[0]) * level.width);
        final float texelBlocks = Math.abs(layout.image[2] - layout.image[0]) / shownTexels;
        level.lodBias = OffscreenCanvas.applySharpBias(texelBlocks, animated ? Float.NaN : level.lodBias);
    }

    private static void drawLabel(String key, Layout layout) {
        final String text = StatCollector.translateToLocal(key);
        final int textWidth = Math.max(1, Minecraft.getMinecraft().fontRenderer.getStringWidth(text));
        final float width = layout.plate[2] - layout.plate[0], height = layout.plate[1] - layout.plate[3];
        final float scale = Math.min(width * LABEL_WIDTH_SHARE / textWidth, height * LABEL_HEIGHT_SHARE / FONT_HEIGHT);
        final double[] center = PanelGeometry
            .toWorld(layout.pose, (layout.plate[0] + layout.plate[2]) / 2, (layout.plate[1] + layout.plate[3]) / 2, 0);
        PanelDraw.drawLabel(
            text,
            layout.x + center[0],
            layout.y + center[1],
            layout.z + center[2],
            layout.pose,
            scale,
            -FONT_HEIGHT / 2);
    }
}
