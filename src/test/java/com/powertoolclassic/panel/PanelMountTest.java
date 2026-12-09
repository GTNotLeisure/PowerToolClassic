package com.powertoolclassic.panel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.nbt.NBTTagCompound;

import org.junit.jupiter.api.Test;

import com.powertoolclassic.recipe.TileRecipeDisplay.DisplaySettings;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

public class PanelMountTest {

    @Test
    public void savesSide() {
        final DisplaySettings saved = new DisplaySettings();
        saved.mountSide = 3;
        final NBTTagCompound tag = new NBTTagCompound();
        saved.write(tag);
        final DisplaySettings loaded = new DisplaySettings();
        loaded.read(tag);
        assertEquals(3, loaded.mountSide, "the mounted face is saved");
        final DisplaySettings old = new DisplaySettings();
        old.read(new NBTTagCompound());
        assertFalse(old.isMounted(), "displays saved before mounting existed stay floating");
    }

    @Test
    public void packetSide() {
        final DisplaySettings sent = new DisplaySettings();
        sent.mountSide = 5;
        final ByteBuf buf = Unpooled.buffer();
        sent.write(buf);
        assertEquals(5, DisplaySettings.read(buf).mountSide, "the mounted face crosses the network");
        final ByteBuf bad = Unpooled.buffer();
        final DisplaySettings forged = new DisplaySettings();
        forged.mountSide = 42;
        forged.write(bad);
        assertFalse(
            DisplaySettings.read(bad)
                .isMounted(),
            "an unknown face reads as floating");
    }

    @Test
    public void mountedRules() {
        final DisplaySettings settings = new DisplaySettings();
        settings.mountSide = 1;
        settings.rotation = 100;
        settings.clamp();
        assertEquals(90, settings.rotation, "a mounted panel turns in quarter steps");
        assertFalse(settings.showsBothSides(), "a mounted panel shows only its front");
        settings.rotation = 180;
        settings.clamp();
        assertEquals(180, settings.rotation, "a mounted recipe display can turn upside down");
    }

    @Test
    public void panelPosition() {
        assertEquals(PanelMount.FACE_GAP, PanelMount.centerY(1), 1e-9, "a panel on a floor lies just above it");
        assertEquals(
            1 - PanelMount.FACE_GAP,
            PanelMount.centerZ(2),
            1e-9,
            "a north-facing panel hugs the block behind");
        assertEquals(0.5, PanelMount.centerX(2), 1e-9, "a wall panel is centered across the face");
        assertEquals(11, PanelMount.supportZ(10, 2), "the support of a north-facing panel is south of it");
        assertTrue(PanelMount.isMounted(0) && !PanelMount.isMounted(PanelMount.FLOATING), "face ids are 0 to 5");
    }

    @Test
    public void placementCenter() {
        final DisplaySettings settings = new DisplaySettings();
        settings.offsetY = 150;
        assertEquals(2.0, settings.centerY(), 1e-9, "a floating panel sits at the block center plus its offset");
        settings.mountSide = 1;
        assertEquals(PanelMount.FACE_GAP, settings.centerY(), 1e-9, "a mounted panel ignores its offset");
    }
}
