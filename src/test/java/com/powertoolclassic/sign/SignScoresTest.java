package com.powertoolclassic.sign;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.scoreboard.IScoreObjectiveCriteria;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.Scoreboard;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

public class SignScoresTest {

    private final Scoreboard scoreboard = new Scoreboard();
    private int tick = 1;

    @AfterEach
    public void reset() {
        SignScores.onServerStopped();
    }

    private ScoreObjective objective(String name) {
        return scoreboard.addScoreObjective(name, IScoreObjectiveCriteria.field_96641_b);
    }

    private void score(String holder, ScoreObjective objective, int points) {
        scoreboard.func_96529_a(holder, objective)
            .setScorePoints(points);
    }

    private String best(String objective) {
        return SignScores.text(scoreboard, "*", objective, tick);
    }

    @Test
    public void best() {
        final ScoreObjective coins = objective("coins"), deaths = objective("deaths");
        assertEquals("-", best("coins"), "nobody has a score yet");
        score("a", coins, -7);
        score("b", coins, -3);
        score("c", coins, -5);
        score("a", deaths, 90);
        assertEquals("-3", SignScores.text(scoreboard, "*", "coins", ++tick), "the highest score, below zero too");
        assertEquals("90", best("deaths"), "each objective has its own");
        assertEquals("?", best("none"), "an objective that does not exist");
    }

    @Test
    public void oncePerTick() {
        final ScoreObjective coins = objective("coins");
        score("a", coins, 1);
        assertEquals("1", best("coins"), "the first sign looks it up");
        score("b", coins, 2);
        assertEquals("1", best("coins"), "other signs of the same tick share the answer");
        tick++;
        assertEquals("2", best("coins"), "the next tick looks again");
        score("b", coins, 3);
        SignScores.onServerStopped();
        assertEquals("3", best("coins"), "another world starts without old answers");
    }

    @Test
    public void oneHolder() {
        final ScoreObjective coins = objective("coins");
        score("a", coins, 1);
        assertEquals("1", SignScores.text(scoreboard, "a", "coins", tick), "one player's score");
        score("a", coins, 2);
        assertEquals("2", SignScores.text(scoreboard, "a", "coins", tick), "is always current");
        assertEquals("-", SignScores.text(scoreboard, "b", "coins", tick), "a player without one");
    }
}
