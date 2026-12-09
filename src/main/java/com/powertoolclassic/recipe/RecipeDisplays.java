package com.powertoolclassic.recipe;

import java.util.function.Consumer;

import net.minecraftforge.common.config.Configuration;

import com.powertoolclassic.PowerToolClassic;
import com.powertoolclassic.network.PowerToolClassicNetwork;

import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;

public class RecipeDisplays {

    public static final String REGISTRY_NAME = "recipe_display";
    public static final String CONFIG_CATEGORY = "recipe_display";
    public static final int MIN_VIEW_DISTANCE = 16;
    public static final int PACKET_UPDATE = 0, PACKET_OPEN_GUI = 1;

    public static BlockRecipeDisplay block;
    public static Consumer<PacketOpenRecipeDisplay> openGuiHandler = message -> {};
    public static int viewDistance = 32;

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
        PowerToolClassicNetwork.CHANNEL.registerMessage(
            PacketOpenRecipeDisplay.Handler.class,
            PacketOpenRecipeDisplay.class,
            PACKET_OPEN_GUI,
            Side.CLIENT);
    }

    public static void loadConfig(Configuration configuration) {
        viewDistance = configuration.getInt(
            "viewDistance",
            CONFIG_CATEGORY,
            viewDistance,
            MIN_VIEW_DISTANCE,
            256,
            "Client: how far (in blocks) a recipe display at scale 1 is drawn. The distance grows and shrinks with the scale of the display. Every drawn display holds a few MB of video memory.");
    }
}
