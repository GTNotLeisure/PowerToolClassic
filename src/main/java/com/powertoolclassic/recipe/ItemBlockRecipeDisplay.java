package com.powertoolclassic.recipe;

import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;

import com.powertoolclassic.panel.PanelMount;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

public class ItemBlockRecipeDisplay extends ItemBlock {

    public ItemBlockRecipeDisplay(Block block) {
        super(block);
    }

    @Override
    public boolean placeBlockAt(ItemStack stack, EntityPlayer player, World world, int x, int y, int z, int side,
        float hitX, float hitY, float hitZ, int metadata) {
        if (!super.placeBlockAt(stack, player, world, x, y, z, side, hitX, hitY, hitZ, metadata)) return false;
        if (world.getTileEntity(x, y, z) instanceof TileRecipeDisplay display) {
            final TileRecipeDisplay.DisplaySettings placed = display.settings.copy();
            placed.mountSide = PanelMount.mountSideOnPlace(player, world, x, y, z, side);
            display.applySettings(placed);
            world.markBlockForUpdate(x, y, z);
        }
        return true;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, EntityPlayer player, List<String> tooltip, boolean advanced) {
        tooltip.add(StatCollector.translateToLocal("powertoolclassic.item.mount.hint"));
    }
}
