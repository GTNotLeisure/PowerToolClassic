package com.powertoolclassic.panel;

import net.minecraft.block.BlockContainer;
import net.minecraft.block.material.Material;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

import com.powertoolclassic.permission.EditGate;
import com.powertoolclassic.permission.EditPermission;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

public abstract class BlockDisplay<T extends TileDisplay<?>> extends BlockContainer {

    public static final float BASE_INSET = 0.125F, BASE_HEIGHT = 0.25F;

    public final Class<T> tileClass;
    public final boolean hasBase;
    public final String noPermissionKey;

    protected BlockDisplay(Material material, Class<T> tileClass, boolean hasBase, String noPermissionKey) {
        super(material);
        this.tileClass = tileClass;
        this.hasBase = hasBase;
        this.noPermissionKey = noPermissionKey;
        setBlockBoundsForItemRender();
    }

    /** Called on the server when a player who may edit the display right-clicks it. */
    protected abstract void onUse(EntityPlayerMP player, T display);

    @Override
    public boolean isOpaqueCube() {
        return false;
    }

    @Override
    public boolean renderAsNormalBlock() {
        return false;
    }

    @Override
    public void setBlockBoundsBasedOnState(IBlockAccess world, int x, int y, int z) {
        final int side = PanelMount.sideAt(world, x, y, z);
        if (PanelMount.isMounted(side)) PanelMount.setPlateBounds(this, side);
        else setBlockBoundsForItemRender();
    }

    @Override
    public void setBlockBoundsForItemRender() {
        if (hasBase) setBlockBounds(BASE_INSET, 0, BASE_INSET, 1 - BASE_INSET, BASE_HEIGHT, 1 - BASE_INSET);
        else setBlockBounds(0, 0, 0, 1, 1, 1);
    }

    @Override
    public AxisAlignedBB getCollisionBoundingBoxFromPool(World world, int x, int y, int z) {
        if (!hasBase || hidesBase(world, x, y, z)) return null;
        setBlockBoundsBasedOnState(world, x, y, z);
        return super.getCollisionBoundingBoxFromPool(world, x, y, z);
    }

    // The base model would cover the machine face of a mounted display.
    @Override
    @SideOnly(Side.CLIENT)
    public boolean shouldSideBeRendered(IBlockAccess world, int x, int y, int z, int side) {
        final ForgeDirection direction = ForgeDirection.getOrientation(side);
        if (hidesBase(world, x - direction.offsetX, y - direction.offsetY, z - direction.offsetZ)) return false;
        return super.shouldSideBeRendered(world, x, y, z, side);
    }

    private static boolean hidesBase(IBlockAccess world, int x, int y, int z) {
        return world.getTileEntity(x, y, z) instanceof TileDisplay<?>display && display.hidesBase();
    }

    @Override
    public void onBlockPlacedBy(World world, int x, int y, int z, EntityLivingBase placer, ItemStack stack) {
        if (!(world.getTileEntity(x, y, z) instanceof TileDisplay<?>display)) return;
        display.facing = PanelPlacement.facingOf(placer);
        if (placer instanceof EntityPlayer player) display.owner = player.getUniqueID();
    }

    @Override
    public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player, int side, float hitX,
        float hitY, float hitZ) {
        if (PanelMount.forwardClickToSupport(world, x, y, z, player, hitX, hitY, hitZ)) return true;
        if (world.isRemote || !(player instanceof EntityPlayerMP playerMP)) return true;
        final Object tile = world.getTileEntity(x, y, z);
        if (!tileClass.isInstance(tile)) return true;
        final T display = tileClass.cast(tile);
        if (EditPermission.canEdit(playerMP, display.owner)) onUse(playerMP, display);
        else EditGate.tell(playerMP, noPermissionKey);
        return true;
    }
}
