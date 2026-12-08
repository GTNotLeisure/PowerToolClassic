package com.holoboard.sign;

import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

public class ItemBlockHoloSign extends ItemBlock {

    public ItemBlockHoloSign(Block block) {
        super(block);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, EntityPlayer player, List<String> tooltip, boolean advanced) {
        if (!(field_150939_a instanceof BlockHoloSign sign)) return;
        tooltip.add(StatCollector.translateToLocal("holoboard.sign.tooltip." + sign.type.registryName));
    }
}
