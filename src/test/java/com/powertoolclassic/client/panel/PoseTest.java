package com.powertoolclassic.client.panel;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.powertoolclassic.client.panel.WorldPanel.Pose;

public class PoseTest {

    private static boolean facesViewer(int side, double dx, double dy, double dz) {
        return !WorldPanel.isViewedFromBack(Pose.mounted(side, 0, 0), -dx, -dy, -dz);
    }

    @Test
    public void frontsOutward() {
        assertTrue(facesViewer(1, 0, 2, 0), "a floor panel is read from above");
        assertTrue(facesViewer(0, 0, -2, 0), "a ceiling panel is read from below");
        assertTrue(facesViewer(2, 0, 0, -2), "a north-facing panel is read from the north");
        assertTrue(facesViewer(3, 0, 0, 2), "a south-facing panel is read from the south");
        assertTrue(facesViewer(4, -2, 0, 0), "a west-facing panel is read from the west");
        assertTrue(facesViewer(5, 2, 0, 0), "an east-facing panel is read from the east");
        assertTrue(!facesViewer(5, -2, 0, 0), "a mounted panel is hidden from behind");
    }

    @Test
    public void floorTop() {
        final double[] ahead = WorldPanel.toLocal(Pose.mounted(1, 0, 0), 0, 0, 1);
        assertTrue(ahead[1] > 0.99, "text on a floor panel points the way the placer looked");
    }
}
