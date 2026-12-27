package com.powertoolclassic.sign;

import net.minecraft.scoreboard.Score;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.Scoreboard;

import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;

// The text {score:...} stands for. Finding the best score of an objective takes a look at every score holder, so it is
// done once per tick for all signs that show it. Server thread only.
public class SignScores {

    public static final String MISSING_SCORE = "-", MISSING_OBJECTIVE = "?", ANY_HOLDER = "*";

    private static final Object2ObjectOpenHashMap<String, String> BEST = new Object2ObjectOpenHashMap<>();
    private static int bestTick;

    private SignScores() {}

    public static String text(Scoreboard scoreboard, String holder, String objectiveName, int tick) {
        final ScoreObjective objective = scoreboard.getObjective(objectiveName);
        if (objective == null) return MISSING_OBJECTIVE;
        if (!ANY_HOLDER.equals(holder)) return textOf(scoreOf(scoreboard, holder, objective));
        if (tick != bestTick) {
            BEST.clear();
            bestTick = tick;
        }
        return BEST.computeIfAbsent(objectiveName, name -> textOf(best(scoreboard, objective)));
    }

    // Scoreboard.func_96534_i would sort all scores of the objective on every call.
    private static Score best(Scoreboard scoreboard, ScoreObjective objective) {
        Score best = null;
        for (String holder : scoreboard.getObjectiveNames()) {
            final Score score = scoreOf(scoreboard, holder, objective);
            if (score != null && (best == null || score.getScorePoints() > best.getScorePoints())) best = score;
        }
        return best;
    }

    // The map is declared with String keys but holds the scores of one holder by objective.
    private static Score scoreOf(Scoreboard scoreboard, String holder, ScoreObjective objective) {
        return scoreboard.func_96510_d(holder)
            .get(objective);
    }

    private static String textOf(Score score) {
        return score == null ? MISSING_SCORE : String.valueOf(score.getScorePoints());
    }

    public static void onServerStopped() {
        BEST.clear();
    }
}
