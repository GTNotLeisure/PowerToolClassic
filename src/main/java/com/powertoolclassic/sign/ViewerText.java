package com.powertoolclassic.sign;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import net.minecraft.util.StatCollector;
import net.minecraft.world.World;

// Every viewer gets the same lines from the server, so what depends on the viewer's language or changes all the time
// travels as a marker and becomes text where the sign is shown.
public class ViewerText {

    public static final String WORLD_TIME = "{@worldTime}", DAY = "{@day}", ONLINE = "{@online}";

    private static final String MARKER_START = "{@";
    private static final Pattern MARKER = Pattern.compile("\\{@([a-zA-Z]+)(?::(\\d{1,9}))?}");
    private static final int MAX_MINUTES = 999_999_999;
    private static final int MINUTES_PER_HOUR = 60, HOURS_PER_DAY = 24;
    private static final int TICKS_PER_DAY = 24000, TICKS_PER_HOUR = 1000, TICKS_AT_MIDNIGHT = 18000;

    private ViewerText() {}

    public static String duration(long minutes) {
        return marker("duration", minutes);
    }

    public static String hours(long minutes) {
        return marker("hours", minutes);
    }

    public static String ago(long minutes) {
        return marker("ago", minutes);
    }

    private static String marker(String kind, long minutes) {
        return MARKER_START + kind + ":" + Math.max(0, Math.min(MAX_MINUTES, minutes)) + "}";
    }

    public static boolean showsWorldTime(List<String> lines) {
        for (String line : lines) {
            if (line.contains(WORLD_TIME) || line.contains(DAY)) return true;
        }
        return false;
    }

    // Changes whenever the text of a world time marker does.
    public static long worldMinute(World world) {
        return world == null ? 0 : Math.floorDiv(world.getWorldTime() * MINUTES_PER_HOUR, (long) TICKS_PER_HOUR);
    }

    public static String resolve(TileHoloSign sign, String line, String playerName) {
        String result = line;
        if (result.contains(TileHoloSign.PLAYER_PLACEHOLDER))
            result = result.replace(TileHoloSign.PLAYER_PLACEHOLDER, sign.escapeValue(playerName));
        if (!result.contains(MARKER_START)) return result;
        final Matcher matcher = MARKER.matcher(result);
        final StringBuffer buffer = new StringBuffer();
        while (matcher.find()) {
            final String text = textOf(matcher.group(1), matcher.group(2), sign.getWorldObj());
            matcher.appendReplacement(
                buffer,
                Matcher.quoteReplacement(text == null ? matcher.group() : sign.escapeValue(text)));
        }
        matcher.appendTail(buffer);
        return buffer.toString();
    }

    private static String textOf(String kind, String number, World world) {
        final int minutes = number == null ? 0 : Integer.parseInt(number);
        return switch (kind) {
            case "worldTime" -> clock(world == null ? 0 : world.getWorldTime());
            case "day" -> String.valueOf(dayOf(world == null ? 0 : world.getWorldTime()));
            case "online" -> StatCollector.translateToLocal("powertoolclassic.sign.online");
            case "duration" -> durationText(minutes);
            case "hours" -> minutes < MINUTES_PER_HOUR ? durationText(minutes)
                : translate("hours", minutes / MINUTES_PER_HOUR);
            case "ago" -> translate("ago", durationText(minutes));
            default -> null;
        };
    }

    public static String clock(long worldTime) {
        final int ticks = (int) Math.floorMod(worldTime - TICKS_AT_MIDNIGHT, (long) TICKS_PER_DAY);
        final int hour = ticks / TICKS_PER_HOUR, minute = ticks % TICKS_PER_HOUR * MINUTES_PER_HOUR / TICKS_PER_HOUR;
        return (hour < 10 ? "0" : "") + hour + (minute < 10 ? ":0" : ":") + minute;
    }

    public static long dayOf(long worldTime) {
        return Math.floorDiv(worldTime, (long) TICKS_PER_DAY) + 1;
    }

    private static String durationText(int minutes) {
        final int hours = minutes / MINUTES_PER_HOUR, days = hours / HOURS_PER_DAY;
        if (days > 0) return pair("days", days, "days_hours", hours % HOURS_PER_DAY);
        if (hours > 0) return pair("hours", hours, "hours_minutes", minutes % MINUTES_PER_HOUR);
        return minutes > 0 ? translate("minutes", minutes) : translate("under_minute");
    }

    private static String pair(String whole, int large, String both, int small) {
        return small == 0 ? translate(whole, large) : translate(both, large, small);
    }

    private static String translate(String name, Object... values) {
        return StatCollector.translateToLocalFormatted("powertoolclassic.duration." + name, values);
    }
}
