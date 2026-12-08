package com.holoboard.status;

import net.minecraft.block.BlockContainer;
import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

import com.holoboard.panel.PanelPlacement;
import com.holoboard.permission.EditPermission;

public class BlockMachineStatus extends BlockContainer {

    public static final float BASE_INSET = 0.125F, BASE_HEIGHT = 0.25F;

    public BlockMachineStatus() {
        super(Material.iron);
        setHardness(1.5F);
        setResistance(10.0F);
        setStepSound(soundTypeMetal);
        setBlockName("holoboard.machine_status");
        setBlockTextureName("holoboard:machine_status");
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
    public void onBlockPlacedBy(World world, int x, int y, int z, EntityLivingBase placer, ItemStack stack) {
        final TileEntity tile = world.getTileEntity(x, y, z);
        if (!(tile instanceof TileMachineStatus display)) return;
        display.facing = PanelPlacement.facingOf(placer);
        if (placer instanceof EntityPlayer player) display.owner = player.getUniqueID();
    }

    @Override
    public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player, int side, float hitX,
        float hitY, float hitZ) {
        if (world.isRemote) return true;
        final TileEntity tile = world.getTileEntity(x, y, z);
        if (!(tile instanceof TileMachineStatus display) || !(player instanceof EntityPlayerMP playerMP)) return true;
        if (EditPermission.canEdit(playerMP, display.owner)) {
            MachineStatus.openSettings(playerMP, display);
        } else {
            StatusBinding.tell(playerMP, "holoboard.machine_status.no_permission");
        }
        return true;
    }
}
