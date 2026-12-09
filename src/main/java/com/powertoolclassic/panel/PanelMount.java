package com.powertoolclassic.panel;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.MathHelper;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

import cpw.mods.fml.common.eventhandler.Event;

public class PanelMount {

    public static final int FLOATING = -1;
    public static final double FACE_GAP = 1 / 64.0, PLATE_THICKNESS = 1 / 16.0;
    public static final int ROTATION_STEP = 90;
    private static final int SIDE_COUNT = 6;

    private PanelMount() {}

    public interface Mountable {

        /** The block face the panel lies on, or {@link PanelMount#FLOATING}. */
        int getMountSide();
    }

    public static int sideAt(IBlockAccess world, int x, int y, int z) {
        return world.getTileEntity(x, y, z) instanceof Mountable mountable ? mountable.getMountSide() : FLOATING;
    }

    public static boolean isMounted(int side) {
        return side >= 0 && side < SIDE_COUNT;
    }

    public static int sanitizeSide(int side) {
        return isMounted(side) ? side : FLOATING;
    }

    public static int mountSideOnPlace(EntityPlayer player, World world, int x, int y, int z, int side) {
        if (!player.isSneaking() || !isMounted(side)) return FLOATING;
        // Placing into grass or vines keeps the clicked side, so the block behind can be air.
        final int supportX = supportX(x, side), supportY = supportY(y, side), supportZ = supportZ(z, side);
        return world.isAirBlock(supportX, supportY, supportZ) ? FLOATING : side;
    }

    public static int nextSide(int side) {
        return (sanitizeSide(side) + 1) % SIDE_COUNT;
    }

    public static int snapRotation(int rotation) {
        return Math.round(rotation / (float) ROTATION_STEP) * ROTATION_STEP;
    }

    public static int supportX(int x, int side) {
        return x - ForgeDirection.getOrientation(side).offsetX;
    }

    public static int supportY(int y, int side) {
        return y - ForgeDirection.getOrientation(side).offsetY;
    }

    public static int supportZ(int z, int side) {
        return z - ForgeDirection.getOrientation(side).offsetZ;
    }

    public static double centerX(int side) {
        return panelCenter(ForgeDirection.getOrientation(side).offsetX);
    }

    public static double centerY(int side) {
        return panelCenter(ForgeDirection.getOrientation(side).offsetY);
    }

    public static double centerZ(int side) {
        return panelCenter(ForgeDirection.getOrientation(side).offsetZ);
    }

    private static double panelCenter(int offset) {
        if (offset == 0) return 0.5;
        return offset > 0 ? FACE_GAP : 1 - FACE_GAP;
    }

    public static float yaw(int side, int facing) {
        return switch (ForgeDirection.getOrientation(side)) {
            case NORTH -> 0;
            case SOUTH -> 180;
            case WEST -> 270;
            case EAST -> 90;
            default -> facing;
        };
    }

    public static float pitch(int side) {
        return switch (ForgeDirection.getOrientation(side)) {
            case UP -> -90;
            case DOWN -> 90;
            default -> 0;
        };
    }

    public static void setPlateBounds(Block block, int side) {
        final ForgeDirection direction = ForgeDirection.getOrientation(side);
        block.setBlockBounds(
            (float) plateMin(direction.offsetX),
            (float) plateMin(direction.offsetY),
            (float) plateMin(direction.offsetZ),
            (float) plateMax(direction.offsetX),
            (float) plateMax(direction.offsetY),
            (float) plateMax(direction.offsetZ));
    }

    private static double plateMin(int offset) {
        return offset < 0 ? 1 - PLATE_THICKNESS : 0;
    }

    private static double plateMax(int offset) {
        return offset > 0 ? PLATE_THICKNESS : 1;
    }

    public static boolean forwardClickToSupport(World world, int x, int y, int z, EntityPlayer player, float hitX,
        float hitY, float hitZ) {
        final int side = sideAt(world, x, y, z);
        if (!isMounted(side) || player.isSneaking()) return false;
        final int supportX = supportX(x, side), supportY = supportY(y, side), supportZ = supportZ(z, side);
        if (!world.blockExists(supportX, supportY, supportZ)) return false;
        final Block support = world.getBlock(supportX, supportY, supportZ);
        if (support.isAir(world, supportX, supportY, supportZ)) return false;
        // Two displays mounted on each other would hand the click back and forth forever.
        if (world.getTileEntity(supportX, supportY, supportZ) instanceof Mountable) return false;
        // Claim mods only saw the click on the display, so the support block gets its own check.
        final PlayerInteractEvent event = ForgeEventFactory.onPlayerInteract(
            player,
            PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK,
            supportX,
            supportY,
            supportZ,
            side,
            world);
        if (event.isCanceled() || event.useBlock == Event.Result.DENY) return false;
        final ForgeDirection direction = ForgeDirection.getOrientation(side);
        return support.onBlockActivated(
            world,
            supportX,
            supportY,
            supportZ,
            player,
            side,
            clampHit(hitX + direction.offsetX),
            clampHit(hitY + direction.offsetY),
            clampHit(hitZ + direction.offsetZ));
    }

    private static float clampHit(float value) {
        return MathHelper.clamp_float(value, 0, 1);
    }
}
