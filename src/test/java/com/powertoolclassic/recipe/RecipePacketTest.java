package com.powertoolclassic.recipe;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;

import net.minecraft.nbt.NBTTagCompound;

import org.junit.jupiter.api.Test;

import com.powertoolclassic.recipe.TileRecipeDisplay.RecipeSettings;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

public class RecipePacketTest {

    private static ByteBuf header() {
        final ByteBuf buf = Unpooled.buffer();
        buf.writeInt(1);
        buf.writeInt(2);
        buf.writeInt(3);
        buf.writeBoolean(true);
        new RecipeSettings().write(buf);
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
        final RecipeSettings settings = new RecipeSettings();
        settings.scale = 250;
        settings.clickLookup = false;
        final String recipe = "{\"handler\":\"配方\"}";
        final ByteBuf buf = Unpooled.buffer();
        new PacketUpdateRecipeDisplay(display, recipe, settings, null).toBytes(buf);
        final PacketUpdateRecipeDisplay packet = read(buf);
        assertFalse(packet.malformed, "a normal packet is accepted");
        assertEquals(recipe, packet.recipe, "the recipe text survives, including non-ASCII");
        assertTrue(settings.sameAs(packet.settings), "the settings survive");
        assertFalse(packet.settings.clickLookup, "a switched-off click lookup stays off");
        final ByteBuf recipeOnly = Unpooled.buffer();
        new PacketUpdateRecipeDisplay(display, recipe, null, null).toBytes(recipeOnly);
        final PacketUpdateRecipeDisplay bookmark = read(recipeOnly);
        assertEquals(recipe, bookmark.recipe, "a recipe-only packet still carries the recipe");
        assertNull(bookmark.settings, "a recipe-only packet leaves the settings alone");
    }

    @Test
    public void lookupFlag() {
        final RecipeSettings saved = new RecipeSettings();
        saved.clickLookup = false;
        final NBTTagCompound tag = new NBTTagCompound();
        saved.write(tag);
        final RecipeSettings loaded = new RecipeSettings();
        loaded.read(tag);
        assertFalse(loaded.clickLookup, "the click lookup switch is saved");
        final RecipeSettings old = new RecipeSettings();
        old.read(new NBTTagCompound());
        assertTrue(old.clickLookup, "displays saved before the switch existed get click lookup on");
    }

    @Test
    public void badLength() {
        final ByteBuf negative = header();
        negative.writeInt(-1);
        assertTrue(read(negative).malformed, "a negative length is refused");
        final ByteBuf huge = header();
        huge.writeInt(TileRecipeDisplay.MAX_RECIPE_BYTES + 1);
        assertTrue(read(huge).malformed, "a length above the limit is refused");
        final ByteBuf truncated = header();
        truncated.writeInt(10);
        truncated.writeBytes(new byte[3]);
        assertTrue(read(truncated).malformed, "a length beyond the packet end is refused");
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
