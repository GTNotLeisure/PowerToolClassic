package com.powertoolclassic.status;

import net.minecraft.block.BlockContainer;
import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

import com.powertoolclassic.panel.PanelMount;
import com.powertoolclassic.panel.PanelPlacement;
import com.powertoolclassic.permission.EditPermission;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

public class BlockMachineStatus extends BlockContainer {

    public static final float BASE_INSET = 0.125F, BASE_HEIGHT = 0.25F;

    public BlockMachineStatus() {
        super(Material.iron);
        setHardness(1.5F);
        setResistance(10.0F);
        setStepSound(soundTypeMetal);
        setBlockName("powertoolclassic.machine_status");
        setBlockTextureName("powertoolclassic:machine_status");
        setCreativeTab(CreativeTabs.tabDecorations);
        setBlockBounds(BASE_INSET, 0, BASE_INSET, 1 - BASE_INSET, BASE_HEIGHT, 1 - BASE_INSET);
    }

    @Override
    public TileEntity createNewTileEntity(World world, int meta) {
        return new TileMachineStatus();
    }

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
        setBlockBounds(BASE_INSET, 0, BASE_INSET, 1 - BASE_INSET, BASE_HEIGHT, 1 - BASE_INSET);
    }

    @Override
    public AxisAlignedBB getCollisionBoundingBoxFromPool(World world, int x, int y, int z) {
        if (hidesBase(world, x, y, z)) return null;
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
        return world.getTileEntity(x, y, z) instanceof TileMachineStatus display && display.hidesBase();
    }

    @Override
    public void onBlockPlacedBy(World world, int x, int y, int z, EntityLivingBase placer, ItemStack stack) {
        final TileEntity tile = world.getTileEntity(x, y, z);
        if (!(tile instanceof TileMachineStatus display)) return;
        display.facing = PanelPlacement.facingOf(placer);
        if (placer instanceof EntityPlayer player) display.owner = player.getUniqueID();
    }

    @Override
    public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player, int side, float hitX,
        float hitY, float hitZ) {
        if (PanelMount.forwardClickToSupport(world, x, y, z, player, hitX, hitY, hitZ)) return true;
        if (world.isRemote) return true;
        final TileEntity tile = world.getTileEntity(x, y, z);
        if (!(tile instanceof TileMachineStatus display) || !(player instanceof EntityPlayerMP playerMP)) return true;
        if (EditPermission.canEdit(playerMP, display.owner)) {
            MachineStatus.openSettings(playerMP, display);
        } else {
            StatusBinding.tell(playerMP, "powertoolclassic.machine_status.no_permission");
        }
        return true;
    }
}
