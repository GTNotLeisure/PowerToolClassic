package com.powertoolclassic.sign;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import net.minecraft.event.HoverEvent;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.StatCollector;

// A translate key the game does not know is used as the text itself, and each "%1$s" in it repeats an argument, so a
// few nested components can expand to billions. The cost is worked out from the parsed tree, before it is expanded.
public class ComponentLimits {

    private static final int MAX_DEPTH = 16, MAX_INDEX_DIGITS = 4;
    // Without translate a line never costs more than the characters it was typed with.
    private static final long MAX_COST = 2L * TileHoloSignRawJson.MAX_JSON_LINE_LENGTH, TOO_MUCH = MAX_COST + 1;
    private static final Pattern FORMAT_PART = Pattern.compile("%(?:(\\d+)\\$)?([A-Za-z%])");

    private ComponentLimits() {}

    public static boolean canShow(IChatComponent component) {
        return canShow(component, 0);
    }

    private static boolean canShow(IChatComponent component, int depth) {
        if (cost(component, null, depth) > MAX_COST) return false;
        try {
            component.getUnformattedText();
            return true;
        } catch (RuntimeException e) {
            // Translate texts are only formatted when read, and a wrong format throws.
            return false;
        }
    }

    private static long cost(IChatComponent component, HoverEvent inheritedHover, int depth) {
        if (depth > MAX_DEPTH) return TOO_MUCH;
        final HoverEvent hover = component.getChatStyle()
            .getChatHoverEvent();
        if (hover != null && hover != inheritedHover && !canShow(hover.getValue(), depth + 1)) return TOO_MUCH;
        long cost = 1;
        for (Object sibling : component.getSiblings()) cost += cost((IChatComponent) sibling, hover, depth + 1);
        if (component instanceof ChatComponentTranslation translation) {
            final Object[] args = translation.getFormatArgs();
            final long[] argCosts = new long[args.length];
            for (int i = 0; i < args.length; i++) {
                argCosts[i] = args[i] instanceof IChatComponent part ? cost(part, hover, depth + 1)
                    : String.valueOf(args[i])
                        .length() + 1;
            }
            cost += Math.max(
                formatCost(StatCollector.translateToLocal(translation.getKey()), argCosts),
                formatCost(StatCollector.translateToFallback(translation.getKey()), argCosts));
        } else {
            cost += component.getUnformattedTextForChat()
                .length();
        }
        return Math.min(cost, TOO_MUCH);
    }

    // A placeholder the game cannot fill costs nothing here; canShow refuses it when the text is read.
    private static long formatCost(String format, long[] argCosts) {
        final Matcher parts = FORMAT_PART.matcher(format);
        long cost = format.length();
        int next = 0;
        while (parts.find()) {
            final String number = parts.group(1);
            if (number != null && number.length() > MAX_INDEX_DIGITS) return TOO_MUCH;
            if (!"s".equals(parts.group(2))) continue;
            final int index = number == null ? next++ : Integer.parseInt(number) - 1;
            if (index >= 0 && index < argCosts.length) cost += argCosts[index];
        }
        // The game hands any other "%" to String.format, where "%900000000% " asks for that many characters.
        if (parts.replaceAll("")
            .indexOf('%') >= 0) return TOO_MUCH;
        return cost;
    }
}
