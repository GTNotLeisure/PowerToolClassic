package com.powertoolclassic.itemdisplay;

import net.minecraft.block.Block;

import com.powertoolclassic.panel.ItemBlockDisplay;

// Forge builds item blocks from a class with a block-only constructor, and the class name is not saved.
public class ItemBlockItemDisplay extends ItemBlockDisplay {

    public ItemBlockItemDisplay(Block block) {
        super(block, "powertoolclassic.item_display.item.hint");
    }
}
