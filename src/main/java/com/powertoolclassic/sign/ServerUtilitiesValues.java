package com.powertoolclassic.sign;

import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import net.minecraft.stats.StatBase;
import net.minecraft.stats.StatList;

import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import serverutils.ServerUtilitiesPermissions;
import serverutils.ServerUtilitiesStats;
import serverutils.lib.data.ForgePlayer;
import serverutils.lib.data.Universe;
import serverutils.task.ShutdownTask;

// Only loaded when ServerUtilities is present.
public class ServerUtilitiesValues {

    private static final String LAST_SEEN_BOARD = "last_seen", ACTIVE_TIME_BOARD = "time_active";
    private static final long TICKS_PER_MINUTE = 1200, MILLIS_PER_MINUTE = 60_000;
    // The statistics of a player who is offline are read from disk the first time.
    private static final int STATISTICS_PER_TICK = 10;

    private static final Map<String, UUID> IDS = new Object2ObjectOpenHashMap<>();
    private static long namesReadAt = Long.MIN_VALUE, statisticsTick;
    private static int statisticsLeft;

    private ServerUtilitiesValues() {}

    public static void onServerStopped() {
        IDS.clear();
        namesReadAt = Long.MIN_VALUE;
    }

    public static String restart() {
        final long left = ShutdownTask.shutdownTime - System.currentTimeMillis();
        return left <= 0 ? SignText.MISSING : ViewerText.duration((left + MILLIS_PER_MINUTE - 1) / MILLIS_PER_MINUTE);
    }

    // A sign shows its placer what the ServerUtilities leaderboards would.
    public static String ofPlayer(SignPlaceholder placeholder, UUID placer, String name) {
        final Universe universe = Universe.getNullable();
        final ForgePlayer viewer = universe == null || placer == null ? null : universe.getPlayer(placer);
        if (viewer == null || !viewer.hasPermission(ServerUtilitiesPermissions.LEADERBOARD_PREFIX + board(placeholder)))
            return SignText.MISSING;
        final long now = universe.world.getTotalWorldTime();
        final ForgePlayer player = find(universe, now, name);
        if (player == null) return SignText.WRONG_ARGUMENT;
        if (placeholder == SignPlaceholder.LAST_SEEN) return lastSeen(player, now);
        if (!mayReadStatistics(now)) return null;
        long ticks = player.stats()
            .writeStat(StatList.minutesPlayedStat);
        if (placeholder == SignPlaceholder.ACTIVE_TIME) ticks -= player.stats()
            .writeStat(ServerUtilitiesStats.AFK_TIME);
        return ViewerText.hours(ticks / TICKS_PER_MINUTE);
    }

    private static String board(SignPlaceholder placeholder) {
        final StatBase played = StatList.minutesPlayedStat;
        return switch (placeholder) {
            case LAST_SEEN -> LAST_SEEN_BOARD;
            case ACTIVE_TIME -> ACTIVE_TIME_BOARD;
            default -> played.statId;
        };
    }

    private static String lastSeen(ForgePlayer player, long now) {
        if (player.isOnline() && !player.isVanished()) return ViewerText.ONLINE;
        return player.lastTimeSeen <= 0 ? SignText.MISSING
            : ViewerText.ago((now - player.lastTimeSeen) / TICKS_PER_MINUTE);
    }

    // Universe.getPlayer(name) walks through every player and also takes part of a name.
    private static ForgePlayer find(Universe universe, long now, String name) {
        if (now < namesReadAt || now - namesReadAt >= TICKS_PER_MINUTE || namesReadAt == Long.MIN_VALUE) {
            namesReadAt = now;
            IDS.clear();
            for (ForgePlayer player : universe.getPlayers()) {
                if (player.getName() != null) IDS.put(
                    player.getName()
                        .toLowerCase(Locale.ROOT),
                    player.getId());
            }
        }
        final UUID id = IDS.get(name.toLowerCase(Locale.ROOT));
        return id == null ? null : universe.getPlayer(id);
    }

    private static boolean mayReadStatistics(long now) {
        if (now != statisticsTick) {
            statisticsTick = now;
            statisticsLeft = STATISTICS_PER_TICK;
        }
        return statisticsLeft-- > 0;
    }
}
