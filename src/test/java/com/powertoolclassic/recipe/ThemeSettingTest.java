package com.powertoolclassic.recipe;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import net.minecraft.nbt.NBTTagCompound;

import org.junit.jupiter.api.Test;

import com.powertoolclassic.recipe.TileRecipeDisplay.RecipeSettings;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

public class ThemeSettingTest {

    @Test
    public void themeRoundTrip() {
        final RecipeSettings sent = new RecipeSettings();
        sent.theme = "glass";
        final ByteBuf buf = Unpooled.buffer();
        sent.write(buf);
        assertEquals("glass", RecipeSettings.read(buf).theme, "the theme crosses the network");
        final NBTTagCompound tag = new NBTTagCompound();
        sent.write(tag);
        final RecipeSettings loaded = new RecipeSettings();
        loaded.read(tag);
        assertEquals("glass", loaded.theme, "the theme is saved");
        final RecipeSettings old = new RecipeSettings();
        old.read(new NBTTagCompound());
        assertEquals(RecipeSettings.DEFAULT_THEME, old.theme, "displays saved before themes use the default");
        assertFalse(sent.sameAs(old), "changing the theme counts as a change to send");
    }

    @Test
    public void badTheme() {
        final RecipeSettings forged = new RecipeSettings();
        forged.theme = "../../Evil Theme";
        forged.clamp();
        assertEquals(RecipeSettings.DEFAULT_THEME, forged.theme, "a malformed theme id falls back to the default");
    }
}
