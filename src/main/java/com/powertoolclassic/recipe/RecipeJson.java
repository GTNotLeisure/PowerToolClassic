package com.powertoolclassic.recipe;

import java.io.IOException;
import java.io.StringReader;

import net.minecraft.nbt.NBTTagByteArray;
import net.minecraft.nbt.NBTTagIntArray;
import net.minecraft.nbt.NBTTagList;

import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;

import it.unimi.dsi.fastutil.objects.ObjectSet;

// NEI trusts the recipe ids it reads: it creates an object of any class they name, goes one call deeper for every
// level of nesting, and matches each value against a number pattern that takes minutes on a few thousand digits. A
// changed client can store any text on a display, so it is checked before it is stored and again before NEI reads it.
public class RecipeJson {

    public static final int MAX_DEPTH = 64, MAX_DIGITS = 64;
    // How NEI writes empty lists and arrays, whose type it could not tell from the content.
    private static final String CLASS_KEY = "__custom_type";
    private static final ObjectSet<String> CLASSES = ObjectSet
        .of(NBTTagList.class.getName(), NBTTagIntArray.class.getName(), NBTTagByteArray.class.getName());
    private static final String NUMBER_SIGNS = "+-.E";

    private RecipeJson() {}

    public static boolean isSafe(String json) {
        final JsonReader reader = new JsonReader(new StringReader(json));
        // As lenient as the parser that reads the recipe later, so both see the same values.
        reader.setLenient(true);
        try {
            if (reader.peek() != JsonToken.BEGIN_OBJECT) return false;
            boolean namesClass = false;
            int depth = 0;
            do {
                final JsonToken token = reader.peek();
                if (namesClass && token != JsonToken.STRING) return false;
                switch (token) {
                    case BEGIN_OBJECT -> {
                        reader.beginObject();
                        depth++;
                    }
                    case BEGIN_ARRAY -> {
                        reader.beginArray();
                        depth++;
                    }
                    case END_OBJECT -> {
                        reader.endObject();
                        depth--;
                    }
                    case END_ARRAY -> {
                        reader.endArray();
                        depth--;
                    }
                    case NAME -> namesClass = CLASS_KEY.equals(reader.nextName());
                    case STRING, NUMBER -> {
                        final String value = reader.nextString();
                        if (namesClass ? !CLASSES.contains(value) : hasTooManyDigits(value)) return false;
                        namesClass = false;
                    }
                    default -> reader.skipValue();
                }
                if (depth > MAX_DEPTH) return false;
            } while (depth > 0);
            return reader.peek() == JsonToken.END_DOCUMENT;
        } catch (IOException | IllegalStateException | NumberFormatException e) {
            return false;
        }
    }

    // The pattern gives up at the first character that no number has, so only what comes before it costs time.
    private static boolean hasTooManyDigits(String value) {
        int digits = 0;
        for (int i = 0; i < value.length(); i++) {
            final char c = value.charAt(i);
            if (c >= '0' && c <= '9') digits++;
            else if (NUMBER_SIGNS.indexOf(c) < 0) return false;
            if (digits > MAX_DIGITS) return true;
        }
        return false;
    }
}
