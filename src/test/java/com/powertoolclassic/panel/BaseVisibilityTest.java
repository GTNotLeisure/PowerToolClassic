package com.powertoolclassic.panel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.AxisAlignedBB;

import org.junit.jupiter.api.Test;

import com.powertoolclassic.imagedisplay.ImageHash;
import com.powertoolclassic.imagedisplay.TileImageDisplay;
import com.powertoolclassic.itemdisplay.TileItemDisplay;
import com.powertoolclassic.recipe.TileRecipeDisplay;
import com.powertoolclassic.status.TileMachineStatus;

public class BaseVisibilityTest {

    private static final int FLOOR_SIDE = 1;

    @Test
    public void itemDisplay() {
        final TileItemDisplay display = new TileItemDisplay();
        assertFalse(display.hidesBase(), "an item display without an item shows its base");
        assertTrue(display.showsSymbol(), "and the symbol above it");
        assertFalse(display.showsBeam(), "without a beam, which starts turned off");
        display.settings.showBeam = true;
        assertTrue(display.showsBeam(), "a beam turned on shows on an empty display too");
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
        settings.showBeam = true;
        assertFalse(filled.showsBeam(), "a hidden base has no beam");
        settings.showBase = true;
        assertFalse(filled.hidesBase(), "a base turned on by the player stays with content");
        assertFalse(filled.showsSymbol(), "the symbol above the base never covers content");
        assertTrue(filled.showsBeam(), "the beam stays with the base");
        assertTrue(filled.shouldRenderInPass(TileDisplay.BEAM_PASS), "so the display is drawn in the beam's pass too");
        settings.showBeam = false;
        assertFalse(filled.showsBeam(), "a beam turned off is gone");
        assertFalse(filled.hidesBase(), "while its base stays");
        assertFalse(filled.shouldRenderInPass(TileDisplay.BEAM_PASS), "and the display is only drawn once");
        settings.showBeam = true;
        settings.mountSide = FLOOR_SIDE;
        assertTrue(filled.hidesBase(), "a mounted display never shows its base");
        assertFalse(filled.showsBeam(), "nor a beam");
        assertFalse(filled.shouldRenderInPass(TileDisplay.BEAM_PASS), "so it is only drawn once");
        assertTrue(filled.shouldRenderInPass(0), "its content is still drawn");
    }

    @Test
    public void recipeDisplay() {
        assertFalse(new TileRecipeDisplay().showsBeam(), "a recipe display has no base and no beam");
    }

    @Test
    public void baseInRenderBox() {
        final TileItemDisplay display = new TileItemDisplay();
        display.xCoord = 10;
        display.yCoord = 64;
        display.settings.offsetY = 1000;
        final AxisAlignedBB box = PanelGeometry.renderBounds(display, display.settings, 0, 0);
        assertTrue(box.minY <= 64 && box.maxY >= 74, "the render box holds both the base and content moved far away");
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
