package com.powertoolclassic.panel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import org.junit.jupiter.api.Test;

import com.powertoolclassic.imagedisplay.ImageHash;
import com.powertoolclassic.imagedisplay.TileImageDisplay;
import com.powertoolclassic.itemdisplay.TileItemDisplay;
import com.powertoolclassic.status.TileMachineStatus;

public class BaseVisibilityTest {

    private static final int FLOOR_SIDE = 1;

    @Test
    public void itemDisplay() {
        final TileItemDisplay display = new TileItemDisplay();
        assertFalse(display.hidesBase(), "an item display without an item shows its base");
        assertTrue(display.showsSymbol(), "and the symbol above it");
        display.item = new ItemStack(new Item());
        assertTrue(display.hidesBase(), "an item display with an item hides its base");
        checkSetting(display, display.settings);
    }

    @Test
    public void machineStatus() {
        final TileMachineStatus display = new TileMachineStatus();
        assertFalse(display.hidesBase(), "an unbound machine status display shows its base");
        display.bound = true;
        assertTrue(display.hidesBase(), "a bound machine status display hides its base");
        checkSetting(display, display.settings);
    }

    @Test
    public void imageDisplay() {
        final TileImageDisplay display = new TileImageDisplay();
        assertFalse(display.hidesBase(), "an image display without an image shows its base");
        assertTrue(display.setLink(1, 16, 16, null), "the link is accepted");
        assertTrue(display.hidesBase(), "an image display with a link hides its base");
        display.clearImage();
        assertFalse(display.hidesBase(), "a cleared image display shows its base again");
        assertTrue(display.setImage(ImageHash.of(new byte[0]), 16, 16, 1, null), "the image is accepted");
        assertTrue(display.hidesBase(), "an image display with an image hides its base");
        checkSetting(display, display.settings);
    }

    private static void checkSetting(TileDisplay<?> filled, ScreenPlacement settings) {
        settings.showBase = true;
        assertFalse(filled.hidesBase(), "a base turned on by the player stays with content");
        assertFalse(filled.showsSymbol(), "the symbol above the base never covers content");
        settings.mountSide = FLOOR_SIDE;
        assertTrue(filled.hidesBase(), "a mounted display never shows its base");
    }

    @Test
    public void hintAboveModel() {
        final TileItemDisplay display = new TileItemDisplay();
        final double bottom = display.settings.centerY();
        assertTrue(bottom + display.hintLift(bottom) > 1, "the hint of an empty display starts above the model");
        assertEquals(0, display.hintLift(2), "a hint already above the model stays where the player put it");
        display.item = new ItemStack(new Item());
        assertEquals(0, display.hintLift(bottom), "content is not moved");
        display.settings.showBase = true;
        assertEquals(0, display.hintLift(bottom), "content is not moved with the base turned on either");
        display.item = null;
        display.settings.mountSide = FLOOR_SIDE;
        assertEquals(
            0,
            display.hintLift(display.settings.centerY()),
            "the hint of a mounted display stays on its face");
    }

    @Test
    public void emptyMounted() {
        final TileItemDisplay display = new TileItemDisplay();
        display.settings.mountSide = FLOOR_SIDE;
        assertTrue(display.hidesBase(), "a mounted display without content has no base either");
        assertFalse(display.showsSymbol(), "and no symbol");
    }
}
