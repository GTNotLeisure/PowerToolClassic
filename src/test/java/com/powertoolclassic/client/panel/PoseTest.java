package com.powertoolclassic.client.panel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.powertoolclassic.client.panel.WorldPanel.Pose;

public class PoseTest {

    private static final double TOLERANCE = 1e-9;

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

    @Test
    public void spanDirection() {
        final Pose northFace = Pose.mounted(2, 0, 0);
        final double[] north = WorldPanel.spanCenter(northFace, 3, 2, 0, 0, 0);
        assertEquals(-1, north[0], TOLERANCE, "a north-facing panel grows to the reader's right, west");
        assertEquals(-0.5, north[1], TOLERANCE, "a wall panel grows downward");
        assertEquals(0, north[2], TOLERANCE, "a wall panel stays on its face");
        final double[] floor = WorldPanel.spanCenter(Pose.mounted(1, 0, 0), 1, 3, 0, 0, 0);
        assertEquals(0, floor[1], TOLERANCE, "a floor panel stays on the floor");
        assertEquals(-1, floor[2], TOLERANCE, "a floor panel grows toward the bottom of its text");
        final double[] small = WorldPanel.spanCenter(northFace, 0.25F, 0.5F, 0, 0, 0);
        assertEquals(0.375, small[0], TOLERANCE, "an area narrower than a block stays at the left edge of the face");
        assertEquals(0.25, small[1], TOLERANCE, "an area lower than a block stays at the top edge of the face");
        final double[] exact = WorldPanel.spanCenter(northFace, 1, 1, 0, 0, 0);
        assertEquals(0, exact[0], TOLERANCE, "a one-block area is centred on the face");
        assertEquals(0, exact[1], TOLERANCE, "a one-block area covers the face from top to bottom");
    }

    @Test
    public void faceOffsets() {
        final double[] north = WorldPanel.spanCenter(Pose.mounted(2, 0, 0), 1, 1, 0.5, 0.25, 0.125);
        assertEquals(-0.5, north[0], TOLERANCE, "offset X moves a north-facing screen to the reader's right, west");
        assertEquals(0.25, north[1], TOLERANCE, "offset Y moves a wall screen up");
        assertEquals(-0.125, north[2], TOLERANCE, "offset Z moves a north-facing screen out of the wall");
        final double[] east = WorldPanel.spanCenter(Pose.mounted(5, 0, 0), 1, 1, 0, 0, 0.125);
        assertEquals(0.125, east[0], TOLERANCE, "offset Z moves an east-facing screen east");
        final double[] floor = WorldPanel.spanCenter(Pose.mounted(1, 0, 0), 1, 1, 0, 0.5, 0.125);
        assertEquals(0.125, floor[1], TOLERANCE, "offset Z lifts a floor screen");
        assertEquals(0.5, floor[2], TOLERANCE, "offset Y moves a floor screen toward the top of its text");
    }

    @Test
    public void turnsInPlace() {
        final Pose turned = Pose.mounted(2, 0, 37);
        final double[] corner = WorldPanel.toWorld(turned, 1.5, 1, 0);
        assertEquals(Math.hypot(1.5, 1), Math.hypot(corner[0], corner[1]), TOLERANCE, "turning keeps the screen size");
        assertEquals(0, corner[2], TOLERANCE, "a turned screen stays flat on its face");
        final double[] center = WorldPanel.toWorld(turned, 0, 0, 0);
        assertEquals(0, Math.hypot(center[0], center[1]), TOLERANCE, "a screen turns around its own centre");
        assertTrue(
            !WorldPanel.isViewedFromBack(turned, 0, 0, 2),
            "a turned north-facing screen is still read from the north");
        final double[] quarter = WorldPanel.toLocal(Pose.mounted(2, 0, 90), 0, 1, 0);
        assertEquals(1, Math.abs(quarter[0]), TOLERANCE, "a quarter turn lays the text along the vertical");
    }

    @Test
    public void spanFit() {
        assertEquals(1 / 200F, WorldPanel.mountedUnit(200, 50), "one block fits the longer side");
        assertEquals(1 / 50F, WorldPanel.mountedUnit(200, 50, 4, 1, 0), "a wide area lets wide text grow");
        assertEquals(1 / 100F, WorldPanel.mountedUnit(200, 50, 2, 4, 0), "the tighter side limits the size");
        assertEquals(1.5F / 200, WorldPanel.mountedUnit(200, 50, 1.5F, 1, 0), "a part of a block counts");
        assertEquals(0.75F / 50, WorldPanel.mountedUnit(200, 50, 4, 1, 0.125F), "the margin is kept on both sides");
    }

    @Test
    public void topLeft() {
        final float margin = 0.125F;
        final float[] narrow = WorldPanel.mountedContent(100, 300, 1, 2, margin);
        final float[] wide = WorldPanel.mountedContent(100, 300, 4, 2, margin);
        final Pose face = Pose.mounted(2, 0, 0);
        final double[] first = WorldPanel.spanCenter(face, 1, 2, 0, 0, 0);
        final double[] moved = WorldPanel.spanCenter(face, 4, 2, 0, 0, 0);
        final double shift = WorldPanel.toLocal(face, moved[0] - first[0], moved[1] - first[1], moved[2] - first[2])[0];
        assertEquals(1.5, shift, TOLERANCE, "widening by three blocks moves the centre by half of that");
        assertEquals(narrow[0], wide[0] + shift, 1e-6, "widening a tall panel keeps its text where it was");
        assertEquals(narrow[1], wide[1], "widening does not move the text vertically");
        assertEquals(
            wide[2] - wide[0],
            narrow[2] - narrow[0],
            1e-6,
            "text limited by height does not grow when widened");
        assertEquals(-0.5F + margin, narrow[0], "content starts one margin from the left edge");
        assertEquals(1 - margin, narrow[1], "content starts one margin below the top edge");
        assertEquals(-1 + margin, narrow[3], 1e-6, "content limited by height ends one margin above the bottom edge");
        assertTrue(narrow[2] <= 0.5F - margin, "content limited by height stays inside the right margin");
        final float[] low = WorldPanel.mountedContent(300, 100, 2, 4, margin);
        assertEquals(1 - margin, low[2], 1e-6, "content limited by width ends one margin before the right edge");
        assertTrue(low[3] > -2 + margin, "content limited by width leaves the rest of the area below it");
    }

    @Test
    public void hugsContent() {
        final float margin = 0.125F;
        final float[] wide = WorldPanel.mountedHug(300, 100, 2, margin);
        assertEquals(2F, wide[0], 1e-6, "the longer side of wide content takes the whole length");
        assertEquals(1.75F / 3 + 2 * margin, wide[1], 1e-6, "the shorter side follows the content");
        assertEquals(
            1.75F / 300,
            WorldPanel.mountedUnit(300, 100, wide[0], wide[1], margin),
            1e-6,
            "the content fills the area up to its margin");
        final float[] area = WorldPanel.mountedContent(300, 100, wide[0], wide[1], margin);
        assertEquals(-wide[1] / 2 + margin, area[3], 1e-6, "no empty area is left under the content");
        final float[] tall = WorldPanel.mountedHug(50, 200, 1, 0);
        assertEquals(0.25F, tall[0], 1e-6, "tall content gets a narrow area");
        assertEquals(1F, tall[1], 1e-6, "the longer side of tall content takes the whole length");
    }

    @Test
    public void borderTone() {
        assertEquals(0x100010, WorldPanel.mix(0x100010, 0x005000FF), "a clear border leaves the background");
        assertEquals(0x5000FF, WorldPanel.mix(0x100010, 0xFF5000FF), "a solid border hides the background");
        assertEquals(0x7F7F7F, WorldPanel.mix(0x000000, 0x80FEFEFE), "a half-clear border lands halfway");
    }
}
