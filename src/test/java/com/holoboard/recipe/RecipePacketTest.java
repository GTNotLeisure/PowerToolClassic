package com.holoboard.recipe;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;

import org.junit.jupiter.api.Test;

import com.holoboard.recipe.TileRecipeDisplay.DisplaySettings;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

public class RecipePacketTest {

    private static ByteBuf header() {
        final ByteBuf buf = Unpooled.buffer();
        buf.writeInt(1);
        buf.writeInt(2);
        buf.writeInt(3);
        buf.writeBoolean(true);
        new DisplaySettings().write(buf);
        buf.writeBoolean(true);
        return buf;
    }

    private static PacketUpdateRecipeDisplay read(ByteBuf buf) {
        final PacketUpdateRecipeDisplay packet = new PacketUpdateRecipeDisplay();
        packet.fromBytes(buf);
        return packet;
    }

    @Test
    public void roundTrip() {
        final TileRecipeDisplay display = new TileRecipeDisplay();
        final DisplaySettings settings = new DisplaySettings();
        settings.scale = 250;
        final String recipe = "{\"handler\":\"配方\"}";
        final ByteBuf buf = Unpooled.buffer();
        new PacketUpdateRecipeDisplay(display, recipe, settings).toBytes(buf);
        final PacketUpdateRecipeDisplay packet = read(buf);
        assertFalse(packet.isMalformed(), "a normal packet is accepted");
        assertEquals(recipe, packet.getRecipe(), "the recipe text survives, including non-ASCII");
        assertTrue(settings.sameAs(packet.getSettings()), "the settings survive");
        final ByteBuf recipeOnly = Unpooled.buffer();
        new PacketUpdateRecipeDisplay(display, recipe, null).toBytes(recipeOnly);
        final PacketUpdateRecipeDisplay bookmark = read(recipeOnly);
        assertEquals(recipe, bookmark.getRecipe(), "a recipe-only packet still carries the recipe");
        assertNull(bookmark.getSettings(), "a recipe-only packet leaves the settings alone");
    }

    @Test
    public void badLength() {
        final ByteBuf negative = header();
        negative.writeInt(-1);
        assertTrue(read(negative).isMalformed(), "a negative length is refused");
        final ByteBuf huge = header();
        huge.writeInt(TileRecipeDisplay.MAX_RECIPE_BYTES + 1);
        assertTrue(read(huge).isMalformed(), "a length above the limit is refused");
        final ByteBuf truncated = header();
        truncated.writeInt(10);
        truncated.writeBytes(new byte[3]);
        assertTrue(read(truncated).isMalformed(), "a length beyond the packet end is refused");
    }

    @Test
    public void storableBytes() {
        final String ascii = String.join("", Collections.nCopies(TileRecipeDisplay.MAX_RECIPE_LENGTH, "a"));
        assertTrue(TileRecipeDisplay.isStorableRecipe(ascii), "a recipe at the character limit fits");
        assertFalse(TileRecipeDisplay.isStorableRecipe(ascii + "a"), "one character more does not");
        final String wide = String.join("", Collections.nCopies(TileRecipeDisplay.MAX_RECIPE_BYTES / 3 + 1, "配"));
        assertFalse(TileRecipeDisplay.isStorableRecipe(wide), "three-byte characters count by encoded size");
        assertTrue(TileRecipeDisplay.isStorableRecipe("\u0000"), "a NUL counts as two bytes and still fits");
    }
}
