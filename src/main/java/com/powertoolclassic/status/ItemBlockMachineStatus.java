package com.powertoolclassic.status;

import net.minecraft.block.Block;

import com.powertoolclassic.panel.ItemBlockDisplay;

// Forge builds item blocks from a class with a block-only constructor, and the class name is not saved.
public class ItemBlockMachineStatus extends ItemBlockDisplay {

    public ItemBlockMachineStatus(Block block) {
        super(block, "powertoolclassic.machine_status.item.hint");
    }
}
