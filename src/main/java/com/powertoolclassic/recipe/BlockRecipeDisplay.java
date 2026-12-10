package com.powertoolclassic.recipe;

import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

import com.powertoolclassic.panel.BlockDisplay;
import com.powertoolclassic.panel.PacketOpenEditor;

public class BlockRecipeDisplay extends BlockDisplay<TileRecipeDisplay> {

    public BlockRecipeDisplay() {
        super(Material.glass, TileRecipeDisplay.class, false, "powertoolclassic.recipe_display.no_permission");
        setHardness(1.0F);
        setBlockName("powertoolclassic." + RecipeDisplays.REGISTRY_NAME);
        setBlockTextureName("powertoolclassic:" + RecipeDisplays.REGISTRY_NAME);
        setCreativeTab(CreativeTabs.tabDecorations);
    }

    @Override
    public TileEntity createNewTileEntity(World world, int meta) {
        return new TileRecipeDisplay();
    }

    @Override
    public int getRenderType() {
        return -1;
    }

    @Override
    protected void onUse(EntityPlayerMP player, TileRecipeDisplay display) {
        PacketOpenEditor.send(player, display, 0);
    }
}
