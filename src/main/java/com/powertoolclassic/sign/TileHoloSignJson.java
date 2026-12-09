package com.powertoolclassic.sign;

import java.util.List;

import net.minecraft.event.ClickEvent;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.IChatComponent;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;

public class TileHoloSignJson extends TileHoloSign {

    public static final int MAX_JSON_LINE_LENGTH = 4096;

    public List<String> content = new ObjectArrayList<>();

    @Override
    public SignType getType() {
        return SignType.RAW_JSON;
    }

    @Override
    public List<String> getRawLines() {
        return content;
    }

    @Override
    protected boolean isJsonContent() {
        return true;
    }

    @Override
    protected void writeContent(NBTTagCompound tag) {
        tag.setTag(TAG_CONTENT, writeLines(content));
    }

    @Override
    protected void readContent(NBTTagCompound tag, boolean validate) {
        content = validate ? readLines(tag, TAG_CONTENT, HoloSigns.maxLines, MAX_JSON_LINE_LENGTH)
            : readLines(tag, TAG_CONTENT, Integer.MAX_VALUE, Integer.MAX_VALUE);
    }

    public static IChatComponent tryParse(String json) {
        if (json.trim()
            .isEmpty()) return null;
        try {
            return IChatComponent.Serializer.func_150699_a(json);
        } catch (RuntimeException e) {
            return null;
        }
    }

    public static IChatComponent parseOrText(String json) {
        final IChatComponent component = tryParse(json);
        return component != null ? component : new ChatComponentText(json);
    }

    public static ClickEvent findClickEvent(IChatComponent component) {
        for (Object part : component) {
            final ClickEvent event = ((IChatComponent) part).getChatStyle()
                .getChatClickEvent();
            if (event != null) return event;
        }
        return null;
    }

    public ClickEvent findClickEvent(String playerName) {
        for (String line : shownLines) {
            final IChatComponent component = tryParse(withPlayerName(line, playerName));
            if (component == null) continue;
            final ClickEvent event = findClickEvent(component);
            if (event != null) return event;
        }
        return null;
    }
}
