package com.powertoolclassic.itemdisplay;

import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;

import com.powertoolclassic.panel.PanelMount;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

public class ItemBlockItemDisplay extends ItemBlock {

    public ItemBlockItemDisplay(Block block) {
        super(block);
    }

    @Override
    public boolean placeBlockAt(ItemStack stack, EntityPlayer player, World world, int x, int y, int z, int side,
        float hitX, float hitY, float hitZ, int metadata) {
        if (!super.placeBlockAt(stack, player, world, x, y, z, side, hitX, hitY, hitZ, metadata)) return false;
        if (!(world.getTileEntity(x, y, z) instanceof TileItemDisplay display)) return true;
        final TileItemDisplay.ItemSettings placed = display.settings.copy();
        placed.mountSide = PanelMount.mountSideOnPlace(player, world, x, y, z, side);
        display.applySettings(placed);
        display.changed();
        return true;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, EntityPlayer player, List<String> tooltip, boolean advanced) {
        tooltip
            .add(EnumChatFormatting.GRAY + StatCollector.translateToLocal("powertoolclassic.item_display.item.hint"));
    }
}
