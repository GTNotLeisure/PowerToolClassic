package com.powertoolclassic.recipe;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.Collections;

import net.minecraft.nbt.NBTTagByteArray;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagIntArray;
import net.minecraft.nbt.NBTTagList;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonParser;

import codechicken.nei.util.NBTJson;

public class RecipeJsonTest {

    private static String repeat(int count, String text) {
        return String.join("", Collections.nCopies(count, text));
    }

    private static String value(String json) {
        return "{\"result\":{\"a\":" + json + "}}";
    }

    private static String nested(int levels) {
        return repeat(levels - 1, "{\"tag\":") + "{}" + repeat(levels - 1, "}");
    }

    private static String empty(Class<?> type) {
        return "{\"__custom_type\":\"" + type.getName() + "\"}";
    }

    @Test
    public void ordinaryRecipe() {
        final StringBuilder item = new StringBuilder("{\"strId\":\"gregtech:gt.metaitem.01\",\"Damage\":32700");
        item.append(",\"eu\":\"")
            .append(Long.MIN_VALUE)
            .append("L\",\"heat\":\"")
            .append(-Double.MAX_VALUE)
            .append("D\",\"small\":\"")
            .append(Double.MIN_NORMAL)
            .append("D\",\"name\":\"5 级机器 \\\"x\\\" 0x12ab\",\"sha\":\"")
            .append(repeat(RecipeJson.MAX_DIGITS, "7"))
            .append("\",\"noItems\":")
            .append(empty(NBTTagList.class))
            .append(",\"noInts\":")
            .append(empty(NBTTagIntArray.class))
            .append(",\"noBytes\":")
            .append(empty(NBTTagByteArray.class))
            .append(",\"bag\":")
            .append(nested(20))
            .append(",\"lore\":[0");
        for (int i = 0; i < 600; i++) item.append(",\"line ")
            .append(i)
            .append(" of a book that is given away\"");
        final String json = value(
            item.append("]}")
                .toString());
        assertTrue(json.length() > 20_000, "the recipe is a large one");
        assertTrue(RecipeJson.isSafe(json), "what NEI writes for real items is accepted");
        assertTrue(RecipeJson.isSafe("{}"), "an empty recipe is harmless");
    }

    @Test
    public void nesting() {
        assertTrue(RecipeJson.isSafe(nested(RecipeJson.MAX_DEPTH)), "the deepest nesting allowed");
        assertFalse(RecipeJson.isSafe(nested(RecipeJson.MAX_DEPTH + 1)), "one level more");
        assertFalse(RecipeJson.isSafe(value(repeat(5000, "[") + repeat(5000, "]"))), "nested lists");
        assertFalse(
            RecipeJson.isSafe(value("[\"" + repeat(100, "]") + "\"," + repeat(100, "[") + repeat(101, "]"))),
            "brackets inside a text do not hide the nesting");
        assertFalse(
            RecipeJson.isSafe(value("/*\"*/" + repeat(100, "[") + repeat(100, "]") + "/*\"*/")),
            "comments, which the parser skips, do not hide it either");
    }

    @Test
    public void longNumbers() {
        final String longest = repeat(RecipeJson.MAX_DIGITS, "1");
        assertTrue(RecipeJson.isSafe(value("\"" + longest + "x\"")), "the longest number allowed");
        assertFalse(RecipeJson.isSafe(value("\"" + longest + "1x\"")), "one digit more in a text");
        assertFalse(RecipeJson.isSafe(value(longest + "1")), "one digit more in a number");
        assertFalse(RecipeJson.isSafe(value("'-1." + longest + "x'")), "digits after the point count too");
        assertFalse(RecipeJson.isSafe(value(longest + "EE1x")), "as do those after an exponent, without quotes");
        assertTrue(RecipeJson.isSafe(value("\"x" + repeat(5000, "1") + "\"")), "a text that starts with a letter");
        assertTrue(RecipeJson.isSafe(value("\"1x" + repeat(5000, "1") + "\"")), "or stops being a number early");
    }

    @Test
    public void classNames() {
        for (Class<?> type : new Class<?>[] { NBTTagList.class, NBTTagIntArray.class, NBTTagByteArray.class }) {
            assertTrue(RecipeJson.isSafe(value(empty(type))), "NEI writes " + type.getSimpleName() + " itself");
        }
        assertFalse(RecipeJson.isSafe(value(empty(Thread.class))), "any other class");
        assertFalse(RecipeJson.isSafe(value("{\"__custom_type\":[\"java.lang.Thread\"]}")), "one inside a list");
        assertFalse(
            RecipeJson.isSafe(value("{\"__custom_type\":{\"a\":\"java.lang.Thread\"}}")),
            "one inside an object");
        assertFalse(RecipeJson.isSafe(value("{\"__custom\\u005ftype\":\"java.lang.Thread\"}")), "an escaped key");
        assertFalse(
            RecipeJson.isSafe(
                value(
                    "{\"__custom_type\":\"java.lang.Thread\",\"__custom_type\":\"" + NBTTagList.class.getName()
                        + "\"}")),
            "one of two equal keys");
        assertTrue(RecipeJson.isSafe(value("\"__custom_type\"")), "the key as a plain text means nothing");
    }

    @Test
    public void brokenText() {
        for (String broken : new String[] { "", "x", "[]", "null", "{", "{\"a\"}", "{\"a\":1", "{}{}", "{\"a\":1]" }) {
            assertFalse(RecipeJson.isSafe(broken), "not a recipe: " + broken);
        }
    }

    @Test
    public void slowestAllowed() {
        final StringBuilder list = new StringBuilder("[0");
        final String number = ",\"" + repeat(RecipeJson.MAX_DIGITS, "1") + "x\"";
        while (list.length() + number.length() < TileRecipeDisplay.MAX_RECIPE_LENGTH - 30) list.append(number);
        final String recipe = value(
            list.append(']')
                .toString());
        assertTrue(RecipeJson.isSafe(recipe), "a recipe full of the longest numbers allowed");
        assertTimeoutPreemptively(
            Duration.ofSeconds(2),
            () -> assertEquals(
                1,
                ((NBTTagCompound) NBTJson.toNbt(new JsonParser().parse(recipe))).func_150296_c()
                    .size()),
            "NEI reads it without a noticeable wait");
    }
}
