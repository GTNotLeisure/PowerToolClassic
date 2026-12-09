package com.powertoolclassic.sign;

import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;

import com.powertoolclassic.panel.PanelMount;
import com.powertoolclassic.panel.PanelPlacement;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

public class ItemBlockHoloSign extends ItemBlock {

    public ItemBlockHoloSign(Block block) {
        super(block);
    }

    @Override
    public boolean placeBlockAt(ItemStack stack, EntityPlayer player, World world, int x, int y, int z, int side,
        float hitX, float hitY, float hitZ, int metadata) {
        if (!super.placeBlockAt(stack, player, world, x, y, z, side, hitX, hitY, hitZ, metadata)) return false;
        if (world.getTileEntity(x, y, z) instanceof TileHoloSign sign) {
            sign.mountSide = PanelMount.mountSideOnPlace(player, world, x, y, z, side);
            sign.facing = PanelPlacement.facingOf(player);
            world.markBlockForUpdate(x, y, z);
        }
        return true;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, EntityPlayer player, List<String> tooltip, boolean advanced) {
        if (!(field_150939_a instanceof BlockHoloSign sign)) return;
        tooltip.add(StatCollector.translateToLocal("powertoolclassic.sign.tooltip." + sign.type.registryName));
        tooltip.add(StatCollector.translateToLocal("powertoolclassic.item.mount.hint"));
    }
}
