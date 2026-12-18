package com.powertoolclassic.recipe;

import net.minecraftforge.common.config.Configuration;

import com.powertoolclassic.PowerToolClassic;
import com.powertoolclassic.network.PowerToolClassicNetwork;
import com.powertoolclassic.panel.PlacementLimits;

import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;

public class RecipeDisplays {

    public static final String REGISTRY_NAME = "recipe_display";
    public static final String CONFIG_CATEGORY = REGISTRY_NAME;
    public static final PlacementLimits LIMITS = PlacementLimits
        .register(1, CONFIG_CATEGORY, PlacementLimits.PANEL_MIN_SCALE);
    public static final int PACKET_UPDATE = 0;

    public static BlockRecipeDisplay block;

    private RecipeDisplays() {}

    public static void preInit() {
        block = new BlockRecipeDisplay();
        GameRegistry.registerBlock(block, ItemBlockRecipeDisplay.class, REGISTRY_NAME);
        GameRegistry.registerTileEntity(TileRecipeDisplay.class, PowerToolClassic.MODID + ":" + REGISTRY_NAME);
        PowerToolClassicNetwork.CHANNEL.registerMessage(
            PacketUpdateRecipeDisplay.Handler.class,
            PacketUpdateRecipeDisplay.class,
            PACKET_UPDATE,
            Side.SERVER);
    }

    public static void loadConfig(Configuration configuration) {
        LIMITS.loadConfig(configuration);
        configuration.setCategoryComment(CONFIG_CATEGORY, "Recipe display");
    }
}
