package com.powertoolclassic.status;

import java.util.List;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraftforge.common.util.Constants.NBT;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;

public class ScannerInfo {

    public static final int MAX_LINES = 64;

    private static final String TAG_LINES = "PowerToolScannerLines";

    private ScannerInfo() {}

    public static NBTTagCompound write(List<String> lines) {
        if (lines == null) return null;
        final NBTTagList list = new NBTTagList();
        for (String line : lines) {
            if (list.tagCount() >= MAX_LINES) break;
            if (line != null) list.appendTag(new NBTTagString(line));
        }
        final NBTTagCompound tag = new NBTTagCompound();
        tag.setTag(TAG_LINES, list);
        return tag;
    }

    public static List<String> withoutCommon(List<String> lines, List<String> common) {
        final List<String> hidden = new ObjectArrayList<>(common);
        final List<String> own = new ObjectArrayList<>(lines.size());
        for (String line : lines) {
            if (!hidden.remove(line)) own.add(line);
        }
        return own;
    }

    public static List<String> read(NBTTagCompound tag) {
        if (tag == null || !tag.hasKey(TAG_LINES, NBT.TAG_LIST)) return null;
        final NBTTagList list = tag.getTagList(TAG_LINES, NBT.TAG_STRING);
        final int count = Math.min(list.tagCount(), MAX_LINES);
        final List<String> lines = new ObjectArrayList<>(count);
        for (int i = 0; i < count; i++) {
            lines.add(list.getStringTagAt(i));
        }
        return lines;
    }
}
