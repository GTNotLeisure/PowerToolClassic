package com.powertoolclassic.client.recipe;

import net.minecraft.client.Minecraft;

import com.powertoolclassic.PowerToolClassic;
import com.powertoolclassic.client.recipe.nei.BookmarkSession;
import com.powertoolclassic.client.recipe.nei.RecipePanels;
import com.powertoolclassic.recipe.RecipeDisplays;
import com.powertoolclassic.recipe.TileRecipeDisplay;

import cpw.mods.fml.client.registry.ClientRegistry;
import cpw.mods.fml.common.Loader;

public class RecipeDisplaysClient {

    public static final String NEI_MODID = "NotEnoughItems";

    public static boolean neiLoaded;

    private RecipeDisplaysClient() {}

    public static void init() {
        ClientRegistry.bindTileEntitySpecialRenderer(TileRecipeDisplay.class, new RecipeDisplayRenderer());
        RecipeDisplays.openGuiHandler = message -> Minecraft.getMinecraft()
            .func_152344_a(() -> RecipeDisplayGui.open(message));
        neiLoaded = Loader.isModLoaded(NEI_MODID);
        if (neiLoaded) {
            RecipePanels.register();
            BookmarkSession.register();
        } else {
            PowerToolClassic.LOG.warn("NotEnoughItems is not installed, recipe displays stay empty");
        }
    }
}
