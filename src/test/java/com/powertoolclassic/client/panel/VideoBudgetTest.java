package com.powertoolclassic.client.panel;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

public class VideoBudgetTest {

    private static final long NOW = 100_000;

    private static class Held implements VideoBudget.Entry {

        private final long lastUsed;

        private Held(long lastUsed) {
            this.lastUsed = lastUsed;
        }

        @Override
        public long lastUsed() {
            return lastUsed;
        }

        @Override
        public void free() {}
    }

    @Test
    public void canMakeRoom() {
        final VideoBudget budget = new VideoBudget(() -> 100);
        budget.add(new Held(NOW), 60);
        assertTrue(budget.canMakeRoom(40, NOW), "the free part is enough");
        assertFalse(budget.canMakeRoom(41, NOW), "a picture on screen is not freed");
        assertTrue(budget.canMakeRoom(41, NOW + VideoBudget.IN_USE_MS), "an unseen picture can be freed");
        assertFalse(budget.canMakeRoom(101, NOW + VideoBudget.IN_USE_MS), "more than the limit never fits");
    }
}
