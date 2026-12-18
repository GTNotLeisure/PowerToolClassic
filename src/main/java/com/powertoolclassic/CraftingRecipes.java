package com.powertoolclassic;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.common.config.Property;
import net.minecraftforge.oredict.ShapedOreRecipe;
import net.minecraftforge.oredict.ShapelessOreRecipe;

import com.powertoolclassic.glass.ExamineGlass;
import com.powertoolclassic.imagedisplay.ImageDisplays;
import com.powertoolclassic.itemdisplay.ItemDisplays;
import com.powertoolclassic.recipe.RecipeDisplays;
import com.powertoolclassic.sign.HoloSigns;
import com.powertoolclassic.sign.SignType;
import com.powertoolclassic.status.MachineStatus;

import cpw.mods.fml.common.registry.GameRegistry;

public class CraftingRecipes {

    private static final String GLASS_PANE = "paneGlass", GLOWSTONE = "dustGlowstone", IRON_INGOT = "ingotIron",
        LAPIS = "gemLapis", REDSTONE = "dustRedstone";

    public static final boolean DEFAULT_ENABLE_CRAFTING_RECIPES = true;
    public static boolean enableCraftingRecipes = DEFAULT_ENABLE_CRAFTING_RECIPES;

    private CraftingRecipes() {}

    public static void loadConfig(Configuration configuration) {
        final Property property = configuration.get(
            Configuration.CATEGORY_GENERAL,
            "enableCraftingRecipes",
            DEFAULT_ENABLE_CRAFTING_RECIPES,
            "Whether PowerToolClassic adds its crafting table recipes. Turn off to supply your own, for example with CraftTweaker.");
        enableCraftingRecipes = property.setRequiresMcRestart(true)
            .getBoolean();
    }

    public static void register() {
        if (!enableCraftingRecipes) return;
        final ItemStack sign = new ItemStack(HoloSigns.BLOCKS.get(SignType.PLAIN));
        GameRegistry.addRecipe(
            new ShapedOreRecipe(sign.copy(), " D ", "PSP", 'D', GLOWSTONE, 'P', GLASS_PANE, 'S', Items.sign));
        GameRegistry
            .addRecipe(new ShapelessOreRecipe(new ItemStack(HoloSigns.BLOCKS.get(SignType.LINK)), sign.copy(), LAPIS));
        GameRegistry.addRecipe(
            new ShapelessOreRecipe(new ItemStack(HoloSigns.BLOCKS.get(SignType.RAW_JSON)), sign.copy(), REDSTONE));
        addPanel(RecipeDisplays.block, Blocks.crafting_table);
        GameRegistry.addRecipe(
            new ShapedOreRecipe(
                new ItemStack(MachineStatus.block),
                "PDP",
                "PRP",
                "III",
                'D',
                GLOWSTONE,
                'P',
                GLASS_PANE,
                'R',
                Items.comparator,
                'I',
                IRON_INGOT));
        GameRegistry.addRecipe(
            new ShapedOreRecipe(
                new ItemStack(ExamineGlass.item),
                "I I",
                "PDP",
                'I',
                IRON_INGOT,
                'P',
                GLASS_PANE,
                'D',
                GLOWSTONE));
        addPanel(ItemDisplays.block, Items.item_frame);
        addPanel(ImageDisplays.block, Items.painting);
    }

    private static void addPanel(Block result, Object center) {
        GameRegistry.addRecipe(
            new ShapedOreRecipe(new ItemStack(result), "PDP", "PCP", 'D', GLOWSTONE, 'P', GLASS_PANE, 'C', center));
    }
}
