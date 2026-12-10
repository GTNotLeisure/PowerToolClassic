package com.powertoolclassic.panel;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

public class ViewDistanceTest {

    @Test
    public void scaledReach() {
        assertEquals(24, ViewDistance.reach(24, 1, 0), 1e-9, "normal size reaches the base distance");
        assertEquals(48, ViewDistance.reach(24, 3, 0), 1e-9, "a large panel stops at twice the base");
        assertEquals(26, ViewDistance.reach(24, 0.25, 2), 1e-9, "a small panel is not cut shorter, plus its offset");
        assertEquals(8, ViewDistance.reach(8, 1, 0), 1e-9, "a base below 16 is used as it is");
    }
}
