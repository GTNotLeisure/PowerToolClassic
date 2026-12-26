package com.powertoolclassic.client.itemdisplay;

import java.nio.FloatBuffer;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.entity.RenderItem;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IIcon;
import net.minecraftforge.client.IItemRenderer.ItemRenderType;
import net.minecraftforge.client.MinecraftForgeClient;

import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.util.vector.Matrix4f;

import com.powertoolclassic.client.panel.PanelDraw;
import com.powertoolclassic.panel.PanelGeometry.Pose;

public class ItemModel extends RenderItem {

    private static final float BLOCK_SIZE = 0.25F, FLAT_SIZE = 0.5F, FLAT_LIFT = 0.125F;
    private static final float BOB_MIDDLE = 0.1F;
    private static final int AGE_WRAP = 1 << 20;
    private static final int ITEM_STATE = GL11.GL_ENABLE_BIT | GL11.GL_LIGHTING_BIT
        | GL11.GL_CURRENT_BIT
        | GL11.GL_DEPTH_BUFFER_BIT
        | GL11.GL_COLOR_BUFFER_BIT;
    private static final ItemModel INSTANCE = new ItemModel();
    private static final RenderItem ICON_RENDERER = new IconRenderer();
    private static final int ICON_SIZE = 16, GLINT_BORDER = 2;
    private static final float GUI_ITEM_LIFT = 50;
    private static final float ICON_DEPTH = 0.01F;
    private static final FloatBuffer MATRIX = BufferUtils.createFloatBuffer(16);
    private static final Matrix4f PLACE = new Matrix4f(), BACK = new Matrix4f(), EYE_SQUASH = new Matrix4f();
    private static final Matrix4f SQUASH = new Matrix4f();

    static {
        SQUASH.m22 = ICON_DEPTH;
    }

    private boolean bob;

    private ItemModel() {
        setRenderManager(RenderManager.instance);
    }

    @Override
    public boolean shouldBob() {
        return bob;
    }

    @Override
    public boolean shouldSpreadItems() {
        return false;
    }

    public static float bobShare(ItemStack stack) {
        return BOB_MIDDLE / (isBlock(stack) ? BLOCK_SIZE : FLAT_SIZE);
    }

    public static void draw(EntityItem entity, double x, double y, double z, Pose pose, float size, boolean spin,
        long worldTime, float partialTicks) {
        final boolean block = isBlock(entity.getEntityItem());
        final float scale = size / (block ? BLOCK_SIZE : FLAT_SIZE);
        entity.age = spin ? (int) (worldTime % AGE_WRAP) : 0;
        GL11.glPushMatrix();
        GL11.glPushAttrib(ITEM_STATE);
        final boolean wasInFrame = RenderItem.renderInFrame;
        try {
            GL11.glTranslated(x, y, z);
            if (!spin) PanelDraw.applyPose(pose);
            GL11.glScalef(scale, scale, scale);
            GL11.glTranslatef(0, -(block ? 0 : FLAT_LIFT) - (spin ? BOB_MIDDLE : 0), 0);
            OpenGlHelper
                .setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, PanelDraw.FULL_BRIGHT, PanelDraw.FULL_BRIGHT);
            RenderHelper.enableStandardItemLighting();
            GL11.glColor4f(1, 1, 1, 1);
            RenderItem.renderInFrame = false;
            INSTANCE.bob = spin;
            INSTANCE.doRender(entity, 0, 0, 0, 0, spin ? partialTicks : 0);
        } finally {
            RenderItem.renderInFrame = wasInFrame;
            GL11.glPopAttrib();
            GL11.glPopMatrix();
        }
    }

    // Draws the inventory icon every frame, so animated icons keep moving.
    public static void drawIcon(ItemStack stack, double x, double y, double z, Pose pose, float size,
        boolean mirrored) {
        final boolean flat = !hasDepth(stack);
        final float scale = size / (flat ? ICON_SIZE + 2 * GLINT_BORDER : ICON_SIZE);
        final Minecraft mc = Minecraft.getMinecraft();
        boolean squashed = false;
        GL11.glPushMatrix();
        GL11.glPushAttrib(ITEM_STATE);
        try {
            GL11.glTranslated(x, y, z);
            PanelDraw.applyPose(pose);
            squashed = !flat && squashDepth();
            GL11.glScalef(mirrored ? -scale : scale, -scale, mirrored ? -scale : scale);
            GL11.glTranslatef(-ICON_SIZE / 2F, -ICON_SIZE / 2F, 0);
            OpenGlHelper
                .setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, PanelDraw.FULL_BRIGHT, PanelDraw.FULL_BRIGHT);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            GL11.glDepthMask(true);
            GL11.glEnable(GL11.GL_ALPHA_TEST);
            GL11.glEnable(GL12.GL_RESCALE_NORMAL);
            GL11.glColor4f(1, 1, 1, 1);
            RenderHelper.enableGUIStandardItemLighting();
            // Why: renderItemAndEffectIntoGUI adds 50 pixels of height, which would lift the icon blocks off its
            // display.
            ICON_RENDERER.zLevel = -GUI_ITEM_LIFT;
            ICON_RENDERER.renderItemAndEffectIntoGUI(mc.fontRenderer, mc.getTextureManager(), stack, 0, 0);
        } finally {
            ICON_RENDERER.zLevel = 0;
            if (squashed) {
                GL11.glMatrixMode(GL11.GL_PROJECTION);
                GL11.glPopMatrix();
                GL11.glMatrixMode(GL11.GL_MODELVIEW);
            }
            GL11.glPopAttrib();
            GL11.glPopMatrix();
        }
    }

    // Flattens along the icon's own depth in the projection, so lighting still sees the unflattened block.
    private static boolean squashDepth() {
        MATRIX.clear();
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, MATRIX);
        PLACE.load(MATRIX);
        if (Matrix4f.invert(PLACE, BACK) == null) return false;
        Matrix4f.mul(Matrix4f.mul(PLACE, SQUASH, EYE_SQUASH), BACK, EYE_SQUASH);
        MATRIX.clear();
        EYE_SQUASH.store(MATRIX);
        MATRIX.flip();
        GL11.glMatrixMode(GL11.GL_PROJECTION);
        GL11.glPushMatrix();
        GL11.glMultMatrix(MATRIX);
        GL11.glMatrixMode(GL11.GL_MODELVIEW);
        return true;
    }

    // Flat icons have no depth to flatten, unless another mod draws them its own way.
    private static boolean hasDepth(ItemStack stack) {
        return isBlock(stack) || MinecraftForgeClient.getItemRenderer(stack, ItemRenderType.INVENTORY) != null;
    }

    private static boolean isBlock(ItemStack stack) {
        return stack.getItemSpriteNumber() == 0 && stack.getItem() instanceof ItemBlock
            && RenderBlocks.renderItemIn3d(
                Block.getBlockFromItem(stack.getItem())
                    .getRenderType());
    }

    public static class IconRenderer extends RenderItem {

        // Why: the glint is a larger square that only shows at equal depth, which in perspective needs equal corners.
        @Override
        public void renderIcon(int x, int y, IIcon icon, int width, int height) {
            super.renderIcon(
                x - GLINT_BORDER,
                y - GLINT_BORDER,
                icon,
                width + 2 * GLINT_BORDER,
                height + 2 * GLINT_BORDER);
        }
    }
}
