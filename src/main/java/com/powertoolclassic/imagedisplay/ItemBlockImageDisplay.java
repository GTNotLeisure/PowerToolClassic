package com.powertoolclassic.imagedisplay;

import net.minecraft.block.Block;

import com.powertoolclassic.panel.ItemBlockDisplay;

// Forge builds item blocks from a class with a block-only constructor, and the class name is not saved.
public class ItemBlockImageDisplay extends ItemBlockDisplay {

    public ItemBlockImageDisplay(Block block) {
        super(block, "powertoolclassic.image_display.item.hint");
    }
}
