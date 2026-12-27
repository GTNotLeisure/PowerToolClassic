package com.powertoolclassic.sign;

import java.util.Map;

import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;

// What a sign can show in place of {name} or {name:argument}. Signs are saved as written, so the names cannot change.
public enum SignPlaceholder {

    PLAYER("player", Argument.NONE, SignPlaceholder.MINUTE),
    ONLINE("online", Argument.NONE, SignPlaceholder.EVERY_REFRESH),
    MAX_PLAYERS("maxPlayers", Argument.NONE, SignPlaceholder.EVERY_REFRESH),
    SCORE("score", Argument.HOLDER_AND_OBJECTIVE, SignPlaceholder.EVERY_REFRESH),
    WORLD_TIME("worldTime", Argument.NONE, SignPlaceholder.MINUTE),
    DAY("day", Argument.NONE, SignPlaceholder.MINUTE),
    TIME("time", Argument.NONE, SignPlaceholder.EVERY_REFRESH),
    DATE("date", Argument.NONE, SignPlaceholder.EVERY_REFRESH),
    REDSTONE("redstone", Argument.OPTIONAL_TEXTS, SignPlaceholder.EVERY_REFRESH),
    WIRELESS_EU("wirelessEU", Argument.NONE, SignPlaceholder.FIVE_SECONDS),
    POLLUTION("pollution", Argument.NONE, SignPlaceholder.FIVE_SECONDS),
    LAST_SEEN("lastSeen", Argument.PLAYER_NAME, SignPlaceholder.MINUTE),
    PLAYTIME("playtime", Argument.PLAYER_NAME, SignPlaceholder.MINUTE),
    ACTIVE_TIME("activeTime", Argument.PLAYER_NAME, SignPlaceholder.MINUTE),
    TPS("tps", Argument.NONE, SignPlaceholder.EVERY_REFRESH),
    MSPT("mspt", Argument.NONE, SignPlaceholder.EVERY_REFRESH),
    UPTIME("uptime", Argument.NONE, SignPlaceholder.EVERY_REFRESH),
    RESTART("restart", Argument.NONE, SignPlaceholder.EVERY_REFRESH);

    public enum Argument {

        NONE,
        PLAYER_NAME,
        HOLDER_AND_OBJECTIVE,
        OPTIONAL_TEXTS;

        public boolean accepts(String argument) {
            if (argument == null) return this == NONE || this == OPTIONAL_TEXTS;
            final int separator = argument.indexOf(SEPARATOR);
            return switch (this) {
                case NONE -> false;
                case PLAYER_NAME -> !argument.trim()
                    .isEmpty();
                case HOLDER_AND_OBJECTIVE -> separator > 0 && separator < argument.length() - 1;
                case OPTIONAL_TEXTS -> !argument.isEmpty();
            };
        }
    }

    public static final char SEPARATOR = ':';
    public static final int EVERY_REFRESH = 0, FIVE_SECONDS = 100, MINUTE = 1200;

    private static final Map<String, SignPlaceholder> BY_NAME = new Object2ObjectOpenHashMap<>();

    static {
        for (SignPlaceholder placeholder : values()) BY_NAME.put(placeholder.written, placeholder);
    }

    public final String written;
    public final Argument argument;
    public final int refreshTicks;

    SignPlaceholder(String written, Argument argument, int refreshTicks) {
        this.written = written;
        this.argument = argument;
        this.refreshTicks = refreshTicks;
    }

    public static SignPlaceholder byName(String name) {
        return BY_NAME.get(name);
    }

    // Signs from 0.3.1 and earlier rely on how these three treat a wrong argument and an ampersand in front.
    public boolean isOriginal() {
        return this == PLAYER || this == ONLINE || this == SCORE;
    }
}
