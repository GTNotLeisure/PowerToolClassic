package com.powertoolclassic.client.panel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import org.junit.jupiter.api.Test;

import com.powertoolclassic.itemdisplay.TileItemDisplay;

public class DisplayBeamTest {

    private static final float TOLERANCE = 1.0E-3F;

    private static TileItemDisplay filled(int offsetY) {
        final TileItemDisplay display = new TileItemDisplay();
        display.item = new ItemStack(new Item());
        display.settings.showBase = true;
        display.settings.offsetY = offsetY;
        return display;
    }

    @Test
    public void heightFollowsContent() {
        assertEquals(4, DisplayBeam.height(filled(0)), TOLERANCE, "content in its usual place");
        assertEquals(12, DisplayBeam.height(filled(50)), TOLERANCE, "half a block up makes the beam 8 pixels taller");
        assertEquals(20, DisplayBeam.height(filled(100)), TOLERANCE, "a block up makes it 16 pixels taller");
    }

    @Test
    public void heightHasLimits() {
        assertEquals(2, DisplayBeam.height(filled(-300)), TOLERANCE, "content under the base leaves a low beam");
        assertEquals(24, DisplayBeam.height(filled(400)), TOLERANCE, "content far up does not make a pillar of light");
    }

    @Test
    public void emptyKeepsHeight() {
        final TileItemDisplay display = filled(200);
        display.item = null;
        assertEquals(4, DisplayBeam.height(display), TOLERANCE, "the symbol above an empty base does not move");
    }

    @Test
    public void topFitsContent() {
        assertEquals(7, DisplayBeam.topHalf(8, 4), TOLERANCE, "a low beam opens only as far as its slope allows");
        assertEquals(8, DisplayBeam.topHalf(8, 20), TOLERANCE, "a tall one stops at the width of the content");
        assertEquals(2, DisplayBeam.topHalf(2, 4), TOLERANCE, "it narrows towards small content");
        assertTrue(DisplayBeam.topHalf(2, 2) > 2, "but not more steeply than its slope");
    }
}
