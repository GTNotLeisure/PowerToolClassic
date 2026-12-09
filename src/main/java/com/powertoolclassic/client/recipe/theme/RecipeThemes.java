package com.powertoolclassic.client.recipe.theme;

import java.util.List;
import java.util.Map;

import com.powertoolclassic.recipe.TileRecipeDisplay.DisplaySettings;

import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;

public class RecipeThemes {

    private static final String NAME_KEY_PREFIX = "powertoolclassic.recipe_theme.";
    private static final Map<String, IRecipeTheme> THEMES = new Object2ObjectLinkedOpenHashMap<>();

    private RecipeThemes() {}

    public static void register(String id, IRecipeTheme theme) {
        if (!DisplaySettings.isValidTheme(id)) throw new IllegalArgumentException("Bad recipe theme id: " + id);
        THEMES.put(id, theme);
    }

    public static IRecipeTheme get(String id) {
        final IRecipeTheme theme = THEMES.get(id);
        return theme != null ? theme : THEMES.get(DisplaySettings.DEFAULT_THEME);
    }

    public static List<String> ids() {
        return new ObjectArrayList<>(THEMES.keySet());
    }

    public static String next(String id) {
        final List<String> ids = ids();
        if (ids.isEmpty()) return id;
        return ids.get((ids.indexOf(id) + 1) % ids.size());
    }

    public static String nameKey(String id) {
        return NAME_KEY_PREFIX + (THEMES.containsKey(id) ? id : DisplaySettings.DEFAULT_THEME);
    }
}
