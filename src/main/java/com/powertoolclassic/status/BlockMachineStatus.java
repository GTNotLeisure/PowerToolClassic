package com.powertoolclassic.status;

import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

import com.powertoolclassic.panel.BlockDisplay;

public class BlockMachineStatus extends BlockDisplay<TileMachineStatus> {

    public BlockMachineStatus() {
        super(Material.iron, TileMachineStatus.class, true, "powertoolclassic.machine_status.no_permission");
        setHardness(1.5F);
        setResistance(10.0F);
        setStepSound(soundTypeMetal);
        setBlockName("powertoolclassic.machine_status");
        setBlockTextureName("powertoolclassic:machine_status");
        setCreativeTab(CreativeTabs.tabDecorations);
    }

    @Override
    public TileEntity createNewTileEntity(World world, int meta) {
        return new TileMachineStatus();
    }

    @Override
    protected void onUse(EntityPlayerMP player, TileMachineStatus display) {
        MachineStatus.openSettings(player, display);
    }
}
