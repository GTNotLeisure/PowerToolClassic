package com.powertoolclassic.client.panel;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumChatFormatting;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;

public class ItemTooltips {

    private ItemTooltips() {}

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
