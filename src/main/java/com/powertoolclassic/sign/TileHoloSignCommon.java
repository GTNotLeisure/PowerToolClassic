package com.powertoolclassic.sign;

import java.util.List;

import net.minecraft.nbt.NBTTagCompound;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;

public class TileHoloSignCommon extends TileHoloSign {

    public List<String> content = new ObjectArrayList<>();

    @Override
    public SignType getType() {
        return SignType.COMMON;
    }

    @Override
    public List<String> getRawLines() {
        return content;
    }

    @Override
    protected void writeContent(NBTTagCompound tag) {
        tag.setTag(TAG_CONTENT, writeLines(content));
    }

    @Override
    protected void readContent(NBTTagCompound tag, boolean validate) {
        content = validate ? readLines(tag, TAG_CONTENT, HoloSigns.maxLines, HoloSigns.maxLineLength)
            : readLines(tag, TAG_CONTENT, Integer.MAX_VALUE, Integer.MAX_VALUE);
    }
}
