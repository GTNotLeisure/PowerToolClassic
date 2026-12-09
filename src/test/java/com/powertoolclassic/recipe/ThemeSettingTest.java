package com.powertoolclassic.recipe;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import net.minecraft.nbt.NBTTagCompound;

import org.junit.jupiter.api.Test;

import com.powertoolclassic.recipe.TileRecipeDisplay.DisplaySettings;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

public class ThemeSettingTest {

    @Test
    public void themeRoundTrip() {
        final DisplaySettings sent = new DisplaySettings();
        sent.theme = "glass";
        final ByteBuf buf = Unpooled.buffer();
        sent.write(buf);
        assertEquals("glass", DisplaySettings.read(buf).theme, "the theme crosses the network");
        final NBTTagCompound tag = new NBTTagCompound();
        sent.write(tag);
        final DisplaySettings loaded = new DisplaySettings();
        loaded.read(tag);
        assertEquals("glass", loaded.theme, "the theme is saved");
        final DisplaySettings old = new DisplaySettings();
        old.read(new NBTTagCompound());
        assertEquals(DisplaySettings.DEFAULT_THEME, old.theme, "displays saved before themes use the default");
        assertFalse(sent.sameAs(old), "changing the theme counts as a change to send");
    }

    @Test
    public void badTheme() {
        final DisplaySettings forged = new DisplaySettings();
        forged.theme = "../../Evil Theme";
        forged.clamp();
        assertEquals(DisplaySettings.DEFAULT_THEME, forged.theme, "a malformed theme id falls back to the default");
    }
}
