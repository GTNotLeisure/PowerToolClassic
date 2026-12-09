package com.powertoolclassic;

import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.oredict.ShapedOreRecipe;
import net.minecraftforge.oredict.ShapelessOreRecipe;

import com.powertoolclassic.glass.ExamineGlass;
import com.powertoolclassic.recipe.RecipeDisplays;
import com.powertoolclassic.sign.HoloSigns;
import com.powertoolclassic.sign.SignType;
import com.powertoolclassic.status.MachineStatus;

import cpw.mods.fml.common.registry.GameRegistry;

public class CraftingRecipes {

    private static final String GLASS_PANE = "paneGlass", GLOWSTONE = "dustGlowstone", IRON_INGOT = "ingotIron",
        LAPIS = "gemLapis", REDSTONE = "dustRedstone";

    public static boolean enabled = true;

    private CraftingRecipes() {}

    public static void loadConfig(Configuration configuration) {
        enabled = configuration.getBoolean(
            "enableCraftingRecipes",
            Configuration.CATEGORY_GENERAL,
            enabled,
            "Whether PowerToolClassic adds its crafting table recipes. Turn off to supply your own, for example with CraftTweaker.");
    }

    public static void register() {
        if (!enabled) return;
        final ItemStack sign = new ItemStack(HoloSigns.BLOCKS.get(SignType.COMMON));
        GameRegistry.addRecipe(
            new ShapedOreRecipe(sign.copy(), " D ", "PSP", 'D', GLOWSTONE, 'P', GLASS_PANE, 'S', Items.sign));
        GameRegistry
            .addRecipe(new ShapelessOreRecipe(new ItemStack(HoloSigns.BLOCKS.get(SignType.LINK)), sign.copy(), LAPIS));
        GameRegistry.addRecipe(
            new ShapelessOreRecipe(new ItemStack(HoloSigns.BLOCKS.get(SignType.RAW_JSON)), sign.copy(), REDSTONE));
        GameRegistry.addRecipe(
            new ShapedOreRecipe(
                new ItemStack(RecipeDisplays.block),
                "PDP",
                "PCP",
                'D',
                GLOWSTONE,
                'P',
                GLASS_PANE,
                'C',
                Blocks.crafting_table));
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
    }
}
