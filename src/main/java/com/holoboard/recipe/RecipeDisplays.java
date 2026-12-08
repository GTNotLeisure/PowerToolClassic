package com.holoboard.recipe;

import java.util.function.Consumer;

import com.holoboard.HoloBoard;
import com.holoboard.network.HoloBoardNetwork;

import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;

public class RecipeDisplays {

    public static final String REGISTRY_NAME = "recipe_display";
    public static final int PACKET_UPDATE = 0, PACKET_OPEN_GUI = 1;

    public static BlockRecipeDisplay block;
    public static Consumer<PacketOpenRecipeDisplay> openGuiHandler = message -> {};

    private RecipeDisplays() {}

    public static void preInit() {
        block = new BlockRecipeDisplay();
        GameRegistry.registerBlock(block, REGISTRY_NAME);
        GameRegistry.registerTileEntity(TileRecipeDisplay.class, HoloBoard.MODID + ":" + REGISTRY_NAME);
        HoloBoardNetwork.CHANNEL.registerMessage(
            PacketUpdateRecipeDisplay.Handler.class,
            PacketUpdateRecipeDisplay.class,
            PACKET_UPDATE,
            Side.SERVER);
        HoloBoardNetwork.CHANNEL.registerMessage(
            PacketOpenRecipeDisplay.Handler.class,
            PacketOpenRecipeDisplay.class,
            PACKET_OPEN_GUI,
            Side.CLIENT);
    }
}
