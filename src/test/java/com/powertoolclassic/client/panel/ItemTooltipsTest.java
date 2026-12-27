package com.powertoolclassic.client.panel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.Arrays;

import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;

import org.junit.jupiter.api.Test;

public class ItemTooltipsTest {

    private static NBTTagList lore(int lines, int length) {
        final char[] text = new char[length];
        Arrays.fill(text, 'a');
        final NBTTagList lore = new NBTTagList();
        for (int i = 0; i < lines; i++) lore.appendTag(new NBTTagString(i + new String(text)));
        return lore;
    }

    @Test
    public void shortLore() {
        for (NBTTagList whole : Arrays.asList(new NBTTagList(), lore(200, 10), lore(1, 19_999)))
            assertSame(whole, ItemTooltips.shortLore(whole), "ordinary lore stays as it is");
        final NBTTagList many = ItemTooltips.shortLore(lore(100_000, 0));
        assertEquals(201, many.tagCount(), "the first 200 lines and the mark");
        assertEquals("199", many.getStringTagAt(199), "in their order");
        assertEquals("...", many.getStringTagAt(200), "the mark shows that something is missing");
        assertEquals(
            3,
            ItemTooltips.shortLore(lore(100, 9000))
                .tagCount(),
            "long lines count by their length");
        assertEquals(
            1,
            ItemTooltips.shortLore(lore(1, 60_000))
                .tagCount(),
            "one endless line is left out");
    }
}
