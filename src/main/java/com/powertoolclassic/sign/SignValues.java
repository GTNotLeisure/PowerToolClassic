package com.powertoolclassic.sign;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import net.minecraft.scoreboard.Score;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import com.powertoolclassic.permission.EditPermission;

import cpw.mods.fml.common.Loader;

// Reads placeholder values on the server thread.
public class SignValues {

    public static final String SERVER_UTILITIES_MODID = "serverutilities";

    private static final String ANY_HOLDER = "*";
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.ROOT);
    private static final int MAX_TICKS_PER_SECOND = 20, MILLIS_PER_SECOND = 1000;
    private static final double MILLIS_PER_NANO = 1.0E-6;
    private static final long NANOS_PER_MINUTE = 60_000_000_000L;
    // A solid neighbor passes on the power of the block behind it.
    private static final int REDSTONE_REACH = 2;

    private static boolean serverUtilitiesLoaded;
    private static long startedNanos;
    private static double tickMillis;
    private static int tickMillisReadAt;

    private SignValues() {}

    public static void preInit() {
        serverUtilitiesLoaded = Loader.isModLoaded(SERVER_UTILITIES_MODID);
    }

    public static void onServerStarting() {
        startedNanos = System.nanoTime();
        tickMillisReadAt = Integer.MIN_VALUE;
    }

    public static void onServerStopped() {
        if (serverUtilitiesLoaded) ServerUtilitiesValues.onServerStopped();
    }

    public static String read(SignPlaceholder placeholder, TileHoloSign sign, String argument) {
        return switch (placeholder) {
            case PLAYER -> TileHoloSign.PLAYER_PLACEHOLDER;
            case WORLD_TIME -> ViewerText.WORLD_TIME;
            case DAY -> ViewerText.DAY;
            case ONLINE -> String.valueOf(server().getCurrentPlayerCount());
            case MAX_PLAYERS -> String.valueOf(server().getMaxPlayers());
            case SCORE -> sign.escapeValue(score(sign.getWorldObj(), argument));
            case TIME -> TIME.format(LocalDateTime.now());
            case DATE -> DATE.format(LocalDateTime.now());
            case REDSTONE -> redstone(sign, argument);
            case WIRELESS_EU -> EditPermission.gregtechLoaded ? GtSignValues.wirelessEu(sign.owner) : SignText.MISSING;
            case POLLUTION -> EditPermission.gregtechLoaded
                ? GtSignValues.pollution(sign.getWorldObj(), sign.xCoord, sign.zCoord)
                : SignText.MISSING;
            case LAST_SEEN, PLAYTIME, ACTIVE_TIME -> serverUtilitiesLoaded
                ? ServerUtilitiesValues.ofPlayer(placeholder, sign.owner, argument.trim())
                : SignText.MISSING;
            case TPS -> oneDecimal(ticksPerSecond(tickMillis()));
            case MSPT -> oneDecimal(tickMillis());
            case UPTIME -> ViewerText.duration((System.nanoTime() - startedNanos) / NANOS_PER_MINUTE);
            case RESTART -> serverUtilitiesLoaded ? ServerUtilitiesValues.restart() : SignText.MISSING;
        };
    }

    private static MinecraftServer server() {
        return MinecraftServer.getServer();
    }

    private static String score(World world, String argument) {
        final int separator = argument.indexOf(SignPlaceholder.SEPARATOR);
        final String holder = argument.substring(0, separator);
        final Scoreboard scoreboard = world.getScoreboard();
        final ScoreObjective objective = scoreboard.getObjective(argument.substring(separator + 1));
        if (objective == null) return SignText.WRONG_ARGUMENT;
        if (ANY_HOLDER.equals(holder)) {
            Integer best = null;
            for (Score score : scoreboard.func_96534_i(objective)) {
                if (best == null || score.getScorePoints() > best) best = score.getScorePoints();
            }
            return best == null ? SignText.MISSING : String.valueOf(best);
        }
        final Score score = scoreboard.func_96510_d(holder)
            .get(objective);
        return score == null ? SignText.MISSING : String.valueOf(score.getScorePoints());
    }

    private static String redstone(TileHoloSign sign, String argument) {
        final World world = sign.getWorldObj();
        final int x = sign.xCoord, y = sign.yCoord, z = sign.zCoord;
        if (!world
            .checkChunksExist(x - REDSTONE_REACH, y, z - REDSTONE_REACH, x + REDSTONE_REACH, y, z + REDSTONE_REACH))
            return null;
        return redstoneText(world.getStrongestIndirectPower(x, y, z), argument);
    }

    // The texts are part of the line the player wrote, so on a JSON sign they are escaped already.
    public static String redstoneText(int power, String texts) {
        if (texts == null) return String.valueOf(power);
        final int separator = texts.indexOf(SignPlaceholder.SEPARATOR);
        if (separator < 0) return power > 0 ? texts : "";
        return power > 0 ? texts.substring(0, separator) : texts.substring(separator + 1);
    }

    // Measured once for all signs, so they agree with each other.
    private static double tickMillis() {
        final int now = server().getTickCounter();
        if (tickMillisReadAt == Integer.MIN_VALUE || now - tickMillisReadAt >= SignPlaceholder.FIVE_SECONDS) {
            tickMillis = MathHelper.average(server().tickTimeArray) * MILLIS_PER_NANO;
            tickMillisReadAt = now;
        }
        return tickMillis;
    }

    public static double ticksPerSecond(double tickMillis) {
        return Math.min(MAX_TICKS_PER_SECOND, MILLIS_PER_SECOND / tickMillis);
    }

    public static String oneDecimal(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }
}
