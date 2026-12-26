package com.powertoolclassic.permission;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;

import org.junit.jupiter.api.Test;

public class EditBudgetTest {

    private static final UUID PLAYER = new UUID(1, 2), OTHER = new UUID(3, 4);

    @Test
    public void perSecond() {
        final EditBudget budget = new EditBudget(2);
        assertTrue(budget.take(PLAYER, 5000), "the first in a second passes");
        assertTrue(budget.take(PLAYER, 5100), "the second passes");
        assertFalse(budget.take(PLAYER, 5999), "the third in the same second does not");
        assertTrue(budget.take(OTHER, 5999), "another player has a budget of their own");
        assertTrue(budget.take(PLAYER, 5000 + EditBudget.WINDOW_MS), "a second later it starts again");
        assertTrue(budget.take(PLAYER, 6100), "with the whole budget");
        assertFalse(budget.take(PLAYER, 6200), "and the same limit");
        budget.forget(PLAYER);
        assertTrue(budget.take(PLAYER, 6300), "a player who left starts fresh");
    }
}
