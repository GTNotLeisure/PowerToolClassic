package com.powertoolclassic.client.recipe;

import com.powertoolclassic.PowerToolClassic;
import com.powertoolclassic.client.compat.ClientMods;
import com.powertoolclassic.client.panel.PanelEditor;
import com.powertoolclassic.client.recipe.nei.BookmarkSession;
import com.powertoolclassic.client.recipe.nei.RecipePanels;
import com.powertoolclassic.recipe.TileRecipeDisplay;

import cpw.mods.fml.client.registry.ClientRegistry;

public class RecipeDisplaysClient {

    private RecipeDisplaysClient() {}

    public static void init() {
        ClientMods.registerChangingBounds(TileRecipeDisplay.class);
        ClientRegistry.bindTileEntitySpecialRenderer(TileRecipeDisplay.class, new RecipeDisplayRenderer());
        PanelEditor.register(TileRecipeDisplay.class, RecipeDisplayGui::open);
        if (ClientMods.neiLoaded) {
            RecipePanels.register();
            BookmarkSession.register();
        } else {
            PowerToolClassic.LOG.warn("NotEnoughItems is not installed, recipe displays stay empty");
        }
    }
}
