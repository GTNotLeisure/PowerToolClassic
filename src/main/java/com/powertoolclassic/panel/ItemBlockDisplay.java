package com.powertoolclassic.panel;

import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

// A display placed against a block mounts on that face when the player sneaks.
public class ItemBlockDisplay extends ItemBlock {

    public final String hintKey;

    public ItemBlockDisplay(Block block, String hintKey) {
        super(block);
        this.hintKey = hintKey;
    }

    @Override
    public boolean placeBlockAt(ItemStack stack, EntityPlayer player, World world, int x, int y, int z, int side,
        float hitX, float hitY, float hitZ, int metadata) {
        if (!super.placeBlockAt(stack, player, world, x, y, z, side, hitX, hitY, hitZ, metadata)) return false;
        if (world.getTileEntity(x, y, z) instanceof TileDisplay<?>display) {
            placed(display, player, world, x, y, z, side);
            display.changed();
        }
        return true;
    }

    private static <S extends PanelPlacement & SettingsCopy<S>> void placed(TileDisplay<S> display, EntityPlayer player,
        World world, int x, int y, int z, int side) {
        final S placed = display.sanitized(display.settings);
        placed.mountSide = PanelMount.mountSideOnPlace(player, world, x, y, z, side);
        display.applySettings(placed);
        display.onPlaced(player, side);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, EntityPlayer player, List<String> tooltip, boolean advanced) {
        tooltip.add(EnumChatFormatting.GRAY + StatCollector.translateToLocal(hintKey));
    }
}
