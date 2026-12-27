package com.powertoolclassic.sign;

import net.minecraft.event.ClickEvent;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.IChatComponent;

public class TileHoloSignRawJson extends TileHoloSignLines {

    public static final int MAX_JSON_LINE_LENGTH = 4096;

    @Override
    public SignType getType() {
        return SignType.RAW_JSON;
    }

    @Override
    protected boolean isJsonContent() {
        return true;
    }

    @Override
    protected int maxLineLength() {
        return MAX_JSON_LINE_LENGTH;
    }

    public static IChatComponent tryParse(String json) {
        if (json.trim()
            .isEmpty()) return null;
        try {
            final IChatComponent component = IChatComponent.Serializer.func_150699_a(json);
            return component != null && ComponentLimits.canShow(component) ? component : null;
        } catch (RuntimeException | StackOverflowError e) {
            // On Java 8 a line of nested brackets is deeper than the parser's stack.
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
            final IChatComponent component = tryParse(ViewerText.resolve(this, line, playerName));
            if (component == null) continue;
            final ClickEvent event = findClickEvent(component);
            if (event != null) return event;
        }
        return null;
    }
}
