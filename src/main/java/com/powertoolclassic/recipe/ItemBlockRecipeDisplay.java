package com.powertoolclassic.recipe;

import net.minecraft.block.Block;

import com.powertoolclassic.panel.ItemBlockDisplay;

// Forge builds item blocks from a class with a block-only constructor, and the class name is not saved.
public class ItemBlockRecipeDisplay extends ItemBlockDisplay {

    public ItemBlockRecipeDisplay(Block block) {
        super(block, "powertoolclassic.item.mount.hint");
    }
}
