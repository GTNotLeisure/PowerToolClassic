package com.powertoolclassic.sign;

import java.util.List;

import net.minecraft.nbt.NBTTagCompound;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;

// Signs whose content is a list of lines. Each kind keeps its own registered class, since the name is saved.
public abstract class TileHoloSignLines extends TileHoloSign {

    public List<String> content = new ObjectArrayList<>();

    /** Longest line the server accepts for this kind of sign. */
    protected abstract int maxLineLength();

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
        content = validate ? readLines(tag, TAG_CONTENT, HoloSigns.maxLines, maxLineLength())
            : readLines(tag, TAG_CONTENT, Integer.MAX_VALUE, Integer.MAX_VALUE);
    }
}
