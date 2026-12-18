/*
 * Adapted from PowerTool's OutLineRender (TeaCon, GPL-3.0),
 * modified for Minecraft 1.7.10 starting 2026-12-08.
 */
package com.powertoolclassic.client.glass;

import java.util.Arrays;
import java.util.EnumSet;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityCommandBlock;
import net.minecraft.tileentity.TileEntityMobSpawner;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.client.event.RenderWorldLastEvent;

import org.lwjgl.opengl.GL11;

import com.powertoolclassic.PowerToolClassic;
import com.powertoolclassic.glass.GlassGroup;
import com.powertoolclassic.glass.ItemExamineGlass;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.registry.GameRegistry;
import it.unimi.dsi.fastutil.objects.Reference2BooleanOpenHashMap;

public class GlassOutlines {

    private static final int SCAN_INTERVAL_TICKS = 20;
    private static final int MIN_RADIUS_CHUNKS = 2, MAX_RADIUS_CHUNKS = 16;
    private static final int MAX_OUTLINES = 4096;
    private static final int OUTLINE_COLOR = 0x55FFFF, OUTLINE_ALPHA = 220;
    private static final float LINE_WIDTH = 2.0F;
    private static final double GROW = 0.002;
    private static final int BOX_VALUES = 6;

    private final Reference2BooleanOpenHashMap<Block> powerToolClassicBlocks = new Reference2BooleanOpenHashMap<>();
    private double[] boxes = new double[64 * BOX_VALUES], previousBoxes = new double[64 * BOX_VALUES];
    private int boxCount;
    private int ticksUntilScan;
    private int displayList = -1;
    private boolean listStale;
    private int originX, originY, originZ;
    private EnumSet<GlassGroup> lastGroups = EnumSet.noneOf(GlassGroup.class);

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        final Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld == null || mc.thePlayer == null) {
            boxCount = 0;
            return;
        }
        final EnumSet<GlassGroup> groups = activeGroups(mc.thePlayer);
        if (groups.isEmpty()) {
            boxCount = 0;
            lastGroups = groups;
            return;
        }
        if (groups.equals(lastGroups) && --ticksUntilScan > 0) return;
        lastGroups = groups;
        ticksUntilScan = SCAN_INTERVAL_TICKS;
        scan(mc.theWorld, mc.thePlayer, groups, mc.gameSettings.renderDistanceChunks);
    }

    private static EnumSet<GlassGroup> activeGroups(EntityPlayer player) {
        final EnumSet<GlassGroup> groups = EnumSet.noneOf(GlassGroup.class);
        addGroups(player.getHeldItem(), groups);
        addGroups(player.getCurrentArmor(ItemExamineGlass.HELMET_ARMOR_INDEX), groups);
        return groups;
    }

    private static void addGroups(ItemStack stack, EnumSet<GlassGroup> groups) {
        if (stack != null && stack.getItem() instanceof ItemExamineGlass) {
            groups.addAll(ItemExamineGlass.readGroups(stack));
        }
    }

    // Compiling the outline list is the costly part, so a rescan that finds the same boxes keeps the old list.
    private void scan(World world, EntityPlayer player, EnumSet<GlassGroup> groups, int renderDistance) {
        final double[] previous = boxes;
        final int previousCount = boxCount, previousX = originX, previousY = originY, previousZ = originZ;
        boxes = previousBoxes;
        previousBoxes = previous;
        collect(world, player, groups, renderDistance);
        final int values = boxCount * BOX_VALUES;
        if (listStale || boxCount != previousCount
            || originX != previousX
            || originY != previousY
            || originZ != previousZ
            || !sameStart(boxes, previous, values)) listStale = true;
    }

    private static boolean sameStart(double[] a, double[] b, int length) {
        for (int i = 0; i < length; i++) {
            if (a[i] != b[i]) return false;
        }
        return true;
    }

    private void collect(World world, EntityPlayer player, EnumSet<GlassGroup> groups, int renderDistance) {
        boxCount = 0;
        originX = MathHelper.floor_double(player.posX);
        originY = MathHelper.floor_double(player.posY);
        originZ = MathHelper.floor_double(player.posZ);
        final int radiusChunks = MathHelper.clamp_int(renderDistance, MIN_RADIUS_CHUNKS, MAX_RADIUS_CHUNKS);
        final double maxDistanceSq = (double) (radiusChunks * 16) * (radiusChunks * 16);
        final int centerX = MathHelper.floor_double(player.posX) >> 4;
        final int centerZ = MathHelper.floor_double(player.posZ) >> 4;
        for (int cx = centerX - radiusChunks; cx <= centerX + radiusChunks; cx++) {
            for (int cz = centerZ - radiusChunks; cz <= centerZ + radiusChunks; cz++) {
                final Chunk chunk = world.getChunkFromChunkCoords(cx, cz);
                if (chunk.isEmpty()) continue;
                for (TileEntity tile : chunk.chunkTileEntityMap.values()) {
                    if (tile.isInvalid()) continue;
                    final double dx = tile.xCoord + 0.5 - player.posX;
                    final double dz = tile.zCoord + 0.5 - player.posZ;
                    if (dx * dx + dz * dz > maxDistanceSq) continue;
                    final Block block = world.getBlock(tile.xCoord, tile.yCoord, tile.zCoord);
                    if (!matchesAny(groups, world, block, tile)) continue;
                    addBox(world, block, tile.xCoord, tile.yCoord, tile.zCoord);
                    if (boxCount >= MAX_OUTLINES) return;
                }
            }
        }
    }

    private boolean matchesAny(EnumSet<GlassGroup> groups, World world, Block block, TileEntity tile) {
        for (GlassGroup group : groups) {
            if (matches(group, world, block, tile)) return true;
        }
        return false;
    }

    private boolean matches(GlassGroup group, World world, Block block, TileEntity tile) {
        switch (group) {
            case POWERTOOL_CLASSIC:
                return isPowerToolClassicBlock(block);
            case INVISIBLE:
                return block.getRenderType() == -1 && !block.isAir(world, tile.xCoord, tile.yCoord, tile.zCoord);
            case COMMAND_BLOCK:
                return tile instanceof TileEntityCommandBlock;
            case SPAWNER:
                return tile instanceof TileEntityMobSpawner;
            default:
                return false;
        }
    }

    private boolean isPowerToolClassicBlock(Block block) {
        if (powerToolClassicBlocks.containsKey(block)) return powerToolClassicBlocks.getBoolean(block);
        final GameRegistry.UniqueIdentifier id = GameRegistry.findUniqueIdentifierFor(block);
        final boolean known = id != null && PowerToolClassic.MODID.equals(id.modId);
        powerToolClassicBlocks.put(block, known);
        return known;
    }

    private void addBox(World world, Block block, int x, int y, int z) {
        block.setBlockBoundsBasedOnState(world, x, y, z);
        AxisAlignedBB box = block.getSelectedBoundingBoxFromPool(world, x, y, z);
        if (box == null || box.maxX <= box.minX || box.maxY <= box.minY || box.maxZ <= box.minZ) {
            box = AxisAlignedBB.getBoundingBox(x, y, z, x + 1, y + 1, z + 1);
        }
        if ((boxCount + 1) * BOX_VALUES > boxes.length) boxes = Arrays.copyOf(boxes, boxes.length * 2);
        final int i = boxCount * BOX_VALUES;
        boxes[i] = box.minX - GROW - originX;
        boxes[i + 1] = box.minY - GROW - originY;
        boxes[i + 2] = box.minZ - GROW - originZ;
        boxes[i + 3] = box.maxX + GROW - originX;
        boxes[i + 4] = box.maxY + GROW - originY;
        boxes[i + 5] = box.maxZ + GROW - originZ;
        boxCount++;
    }

    @SubscribeEvent
    public void onRenderWorldLast(RenderWorldLastEvent event) {
        if (boxCount == 0) return;
        GL11.glPushAttrib(
            GL11.GL_ENABLE_BIT | GL11.GL_LINE_BIT
                | GL11.GL_DEPTH_BUFFER_BIT
                | GL11.GL_CURRENT_BIT
                | GL11.GL_COLOR_BUFFER_BIT);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glDepthMask(false);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glLineWidth(LINE_WIDTH);
        if (listStale) compileList();
        GL11.glPushMatrix();
        GL11.glTranslated(
            originX - RenderManager.renderPosX,
            originY - RenderManager.renderPosY,
            originZ - RenderManager.renderPosZ);
        GL11.glCallList(displayList);
        GL11.glPopMatrix();
        GL11.glPopAttrib();
    }

    private void compileList() {
        if (displayList < 0) displayList = GLAllocation.generateDisplayLists(1);
        GL11.glNewList(displayList, GL11.GL_COMPILE);
        final Tessellator tessellator = Tessellator.instance;
        tessellator.startDrawing(GL11.GL_LINES);
        tessellator.setColorRGBA_I(OUTLINE_COLOR, OUTLINE_ALPHA);
        for (int b = 0; b < boxCount; b++) {
            final int i = b * BOX_VALUES;
            addEdges(tessellator, boxes[i], boxes[i + 1], boxes[i + 2], boxes[i + 3], boxes[i + 4], boxes[i + 5]);
        }
        tessellator.draw();
        GL11.glEndList();
        listStale = false;
    }

    private static void addEdges(Tessellator t, double x0, double y0, double z0, double x1, double y1, double z1) {
        line(t, x0, y0, z0, x1, y0, z0);
        line(t, x1, y0, z0, x1, y0, z1);
        line(t, x1, y0, z1, x0, y0, z1);
        line(t, x0, y0, z1, x0, y0, z0);
        line(t, x0, y1, z0, x1, y1, z0);
        line(t, x1, y1, z0, x1, y1, z1);
        line(t, x1, y1, z1, x0, y1, z1);
        line(t, x0, y1, z1, x0, y1, z0);
        line(t, x0, y0, z0, x0, y1, z0);
        line(t, x1, y0, z0, x1, y1, z0);
        line(t, x1, y0, z1, x1, y1, z1);
        line(t, x0, y0, z1, x0, y1, z1);
    }

    private static void line(Tessellator t, double ax, double ay, double az, double bx, double by, double bz) {
        t.addVertex(ax, ay, az);
        t.addVertex(bx, by, bz);
    }
}
