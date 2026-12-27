package com.powertoolclassic.client.panel;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.util.EnumChatFormatting;
import net.minecraftforge.common.util.Constants;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;

public class ItemTooltips {

    private static final int MAX_LORE_LINES = 200, MAX_LORE_LENGTH = 20_000;
    private static final String TAG_DISPLAY = "display", TAG_LORE = "Lore", CUT = "...";

    private ItemTooltips() {}

    // An item can carry any amount of lore, and laying out more than a hundred thousand lines freezes the game for
    // seconds. A display does that to everyone who comes near, not only to the one who holds the item.
    public static ItemStack withShortLore(ItemStack stack) {
        if (!stack.hasTagCompound()) return stack;
        final NBTTagList lore = stack.getTagCompound()
            .getCompoundTag(TAG_DISPLAY)
            .getTagList(TAG_LORE, Constants.NBT.TAG_STRING);
        final NBTTagList kept = shortLore(lore);
        if (kept == lore) return stack;
        final ItemStack shown = stack.copy();
        shown.getTagCompound()
            .getCompoundTag(TAG_DISPLAY)
            .setTag(TAG_LORE, kept);
        return shown;
    }

    public static NBTTagList shortLore(NBTTagList lore) {
        int kept = 0, length = 0;
        while (kept < lore.tagCount() && kept < MAX_LORE_LINES) {
            length += lore.getStringTagAt(kept)
                .length();
            if (length > MAX_LORE_LENGTH) break;
            kept++;
        }
        if (kept == lore.tagCount()) return lore;
        final NBTTagList cut = new NBTTagList();
        for (int i = 0; i < kept; i++) cut.appendTag(new NBTTagString(lore.getStringTagAt(i)));
        cut.appendTag(new NBTTagString(CUT));
        return cut;
    }

    public static List<String> plain(ItemStack stack, boolean advanced) {
        final Minecraft mc = Minecraft.getMinecraft();
        @SuppressWarnings("unchecked")
        final List<String> lines = new ObjectArrayList<>(stack.getTooltip(mc.thePlayer, advanced));
        if (lines.isEmpty()) lines.add(stack.getDisplayName());
        lines.set(0, stack.getRarity().rarityColor + lines.get(0));
        for (int i = 1; i < lines.size(); i++) lines.set(i, EnumChatFormatting.GRAY + lines.get(i));
        return lines;
    }
}
