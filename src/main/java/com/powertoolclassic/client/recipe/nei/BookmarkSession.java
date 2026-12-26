package com.powertoolclassic.client.recipe.nei;

import java.lang.ref.WeakReference;
import java.util.Set;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.WorldEvent;

import com.powertoolclassic.client.recipe.RecipeDisplayGui;
import com.powertoolclassic.network.PowerToolClassicNetwork;
import com.powertoolclassic.recipe.PacketUpdateRecipeDisplay;
import com.powertoolclassic.recipe.TileRecipeDisplay;

import codechicken.nei.ItemPanels;
import codechicken.nei.bookmark.BookmarkGrid;
import codechicken.nei.bookmark.BookmarkItem;
import codechicken.nei.recipe.GuiRecipe;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;

public class BookmarkSession {

    private static final BookmarkSession INSTANCE = new BookmarkSession();

    private static WeakReference<TileRecipeDisplay> display;
    private static Set<String> knownRecipes;

    private BookmarkSession() {}

    public static void register() {
        MinecraftForge.EVENT_BUS.register(INSTANCE);
        FMLCommonHandler.instance()
            .bus()
            .register(INSTANCE);
    }

    public static void onDisplayOpened(TileRecipeDisplay opened) {
        if (display != null && display.get() == opened) {
            applyNewBookmark();
            return;
        }
        finish();
        display = new WeakReference<>(opened);
        knownRecipes = snapshot();
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || display == null) return;
        if (!isSessionScreen(Minecraft.getMinecraft().currentScreen)) finish();
    }

    @SubscribeEvent
    public void onWorldUnload(WorldEvent.Unload event) {
        if (event.world.isRemote) {
            display = null;
            knownRecipes = null;
        }
    }

    private static boolean isSessionScreen(GuiScreen screen) {
        if (RecipeDisplayGui.isOpen(screen)) return true;
        return screen instanceof GuiRecipe<?>recipeScreen && RecipeDisplayGui.isOpen(recipeScreen.firstGui);
    }

    private static void finish() {
        if (display == null) return;
        applyNewBookmark();
        display = null;
        knownRecipes = null;
    }

    private static void applyNewBookmark() {
        final TileRecipeDisplay target = display.get();
        final Set<String> current = snapshot();
        String newest = null;
        for (String recipe : current) {
            if (!knownRecipes.contains(recipe)) newest = recipe;
        }
        knownRecipes = current;
        if (newest == null || target == null || target.isInvalid()) return;
        final boolean storable = TileRecipeDisplay.isStorableRecipe(newest);
        if (storable) {
            PowerToolClassicNetwork.CHANNEL.sendToServer(new PacketUpdateRecipeDisplay(target, newest, null, null));
            target.recipe = newest;
        }
        final Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer != null) {
            mc.thePlayer.addChatMessage(
                new ChatComponentTranslation(
                    storable ? "powertoolclassic.recipe_display.recipe_set"
                        : "powertoolclassic.recipe_display.recipe_too_long"));
        }
    }

    private static Set<String> snapshot() {
        final Set<String> recipes = new ObjectLinkedOpenHashSet<>();
        final BookmarkGrid grid = ItemPanels.bookmarkPanel.getGrid();
        for (int i = 0; i < grid.size(); i++) {
            final BookmarkItem item = grid.getBookmarkItem(i);
            if (item != null && item.recipeId != null) {
                recipes.add(
                    item.recipeId.toJsonObject()
                        .toString());
            }
        }
        return recipes;
    }
}
