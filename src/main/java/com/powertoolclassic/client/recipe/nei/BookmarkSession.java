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
    private static BookmarkGrid knownGrid;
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
        learnGrid();
    }

    // NEI shows an empty grid until its first tick on a screen, and another grid for each bookmark page. The recipes a
    // grid holds when it comes up were bookmarked before, so only what is added to it later counts as new.
    private static void learnGrid() {
        knownGrid = ItemPanels.bookmarkPanel.getGrid();
        knownRecipes = recipesOf(knownGrid);
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || display == null) return;
        if (ItemPanels.bookmarkPanel.getGrid() != knownGrid) {
            applyNewBookmark();
            learnGrid();
        }
        if (!isSessionScreen(Minecraft.getMinecraft().currentScreen)) finish();
    }

    @SubscribeEvent
    public void onWorldUnload(WorldEvent.Unload event) {
        if (event.world.isRemote) {
            display = null;
            knownGrid = null;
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
        knownGrid = null;
        knownRecipes = null;
    }

    private static void applyNewBookmark() {
        final TileRecipeDisplay target = display.get();
        final Set<String> current = recipesOf(knownGrid);
        String newest = null;
        for (String recipe : current) {
            if (!knownRecipes.contains(recipe)) newest = recipe;
        }
        knownRecipes = current;
        if (newest == null || target == null || target.isInvalid()) return;
        final boolean fits = PacketUpdateRecipeDisplay.canSend(newest);
        if (fits) {
            PowerToolClassicNetwork.CHANNEL.sendToServer(new PacketUpdateRecipeDisplay(target, newest, null, null));
            target.recipe = newest;
        }
        final Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer != null) {
            mc.thePlayer.addChatMessage(
                new ChatComponentTranslation(
                    fits ? "powertoolclassic.recipe_display.recipe_set"
                        : "powertoolclassic.recipe_display.recipe_too_long"));
        }
    }

    private static Set<String> recipesOf(BookmarkGrid grid) {
        final Set<String> recipes = new ObjectLinkedOpenHashSet<>();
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
