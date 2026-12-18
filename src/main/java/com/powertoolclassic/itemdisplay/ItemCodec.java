package com.powertoolclassic.itemdisplay;

import java.io.IOException;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTSizeTracker;
import net.minecraft.nbt.NBTTagCompound;

import com.gtnewhorizon.gtnhlib.util.ItemUtil;

public class ItemCodec {

    // The vanilla tile update packet stores the compressed tag length in a short, so items stay well under 32 KB.
    public static final int MAX_ITEM_BYTES = 16 * 1024;
    public static final long MAX_ITEM_NBT_BYTES = 1024 * 1024;

    private ItemCodec() {}

    public static byte[] encode(NBTTagCompound tag) {
        try {
            final byte[] bytes = CompressedStreamTools.compress(tag);
            return bytes.length > MAX_ITEM_BYTES ? null : bytes;
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    public static NBTTagCompound decode(byte[] bytes) {
        if (bytes == null || bytes.length > MAX_ITEM_BYTES) return null;
        try {
            return CompressedStreamTools.func_152457_a(bytes, new NBTSizeTracker(MAX_ITEM_NBT_BYTES));
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    public static ItemStack displayCopy(ItemStack stack) {
        final ItemStack copy = single(stack);
        return copy == null || encode(copy.writeToNBT(new NBTTagCompound())) == null ? null : copy;
    }

    public static byte[] encodeDisplay(ItemStack stack) {
        final ItemStack copy = single(stack);
        return copy == null ? null : encode(copy.writeToNBT(new NBTTagCompound()));
    }

    private static ItemStack single(ItemStack stack) {
        if (stack == null || stack.getItem() == null) return null;
        return ItemUtil.copyAmount(1, stack);
    }
}
