package com.powertoolclassic.imagedisplay;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

import com.powertoolclassic.panel.BlockDisplay;

public class BlockImageDisplay extends BlockDisplay<TileImageDisplay> {

    public BlockImageDisplay() {
        super(Material.iron, TileImageDisplay.class, true);
        setHardness(1.5F);
        setResistance(10.0F);
        setStepSound(soundTypeMetal);
        setBlockName("powertoolclassic.image_display");
        setBlockTextureName("powertoolclassic:display_base_side");
        setCreativeTab(CreativeTabs.tabDecorations);
    }

    @Override
    public TileEntity createNewTileEntity(World world, int meta) {
        return new TileImageDisplay();
    }

    @Override
    protected void onUse(EntityPlayerMP player, TileImageDisplay display) {
        ImageDisplays.openSettings(player, display);
    }

    @Override
    public void breakBlock(World world, int x, int y, int z, Block block, int meta) {
        if (!world.isRemote && world.getTileEntity(x, y, z) instanceof TileImageDisplay display) {
            display.removedByBreak();
        }
        super.breakBlock(world, x, y, z, block, meta);
    }
}
