package com.powertoolclassic.itemdisplay;

import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

import com.powertoolclassic.panel.BlockDisplay;
import com.powertoolclassic.permission.EditGate;

public class BlockItemDisplay extends BlockDisplay<TileItemDisplay> {

    public BlockItemDisplay() {
        super(Material.iron, TileItemDisplay.class, true, "powertoolclassic.item_display.no_permission");
        setHardness(1.5F);
        setResistance(10.0F);
        setStepSound(soundTypeMetal);
        setBlockName("powertoolclassic.item_display");
        setBlockTextureName("powertoolclassic:item_display");
        setCreativeTab(CreativeTabs.tabDecorations);
    }

    @Override
    public TileEntity createNewTileEntity(World world, int meta) {
        return new TileItemDisplay();
    }

    @Override
    protected void onUse(EntityPlayerMP player, TileItemDisplay display) {
        final ItemStack held = player.getHeldItem();
        if (held == null) {
            ItemDisplays.openSettings(player, display);
        } else if (display.setItem(held)) {
            display.changed();
        } else {
            EditGate.tell(player, "powertoolclassic.item_display.too_large");
        }
    }
}
