package com.powertoolclassic.recipe;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.nbt.NBTTagCompound;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.powertoolclassic.panel.PlacementLimits;
import com.powertoolclassic.recipe.TileRecipeDisplay.RecipeSettings;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

public class RecipeSettingsTest {

    @AfterEach
    public void reset() {
        RecipeDisplays.LIMITS.apply();
    }

    public static RecipeSettings settings(int scale, int offset) {
        final RecipeSettings settings = new RecipeSettings();
        settings.scale = scale;
        settings.offsetX = offset;
        settings.offsetY = -offset;
        settings.offsetZ = offset;
        settings.rotation = 1000;
        return settings;
    }

    @Test
    public void fitsShort() {
        final RecipeSettings settings = settings(0, 0);
        RecipeDisplays.LIMITS.maxScale = PlacementLimits.MAX_CONFIG_SCALE;
        RecipeDisplays.LIMITS.maxOffset = PlacementLimits.MAX_CONFIG_OFFSET;
        settings.scale = Integer.MAX_VALUE;
        settings.offsetX = Integer.MAX_VALUE;
        settings.clamp();
        final ByteBuf buf = Unpooled.buffer();
        settings.write(buf);
        final RecipeSettings read = RecipeSettings.read(buf);
        assertEquals(settings.scale, read.scale, "the largest allowed scale survives the network short");
        assertEquals(settings.offsetX, read.offsetX, "the largest allowed offset survives the network short");
    }

    @Test
    public void roundTrip() {
        final RecipeSettings settings = settings(150, 123);
        settings.rotation = -45;
        settings.lockDirection = true;
        settings.doubleSided = false;
        settings.itemTooltips = false;
        final ByteBuf buf = Unpooled.buffer();
        settings.write(buf);
        assertTrue(settings.sameAs(RecipeSettings.read(buf)), "settings survive the network");
        final NBTTagCompound tag = new NBTTagCompound();
        settings.write(tag);
        final RecipeSettings loaded = new RecipeSettings();
        loaded.read(tag);
        assertTrue(settings.sameAs(loaded), "settings survive saving");
    }
}
