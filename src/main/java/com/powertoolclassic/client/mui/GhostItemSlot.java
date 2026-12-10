package com.powertoolclassic.client.mui;

import java.util.function.Consumer;
import java.util.function.Supplier;

import net.minecraft.item.ItemStack;

import com.cleanroommc.modularui.api.widget.Interactable;
import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.drawable.GuiTextures;
import com.cleanroommc.modularui.integration.recipeviewer.RecipeViewerGhostIngredientSlot;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.widget.Widget;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
public class GhostItemSlot extends Widget<GhostItemSlot>
    implements Interactable, RecipeViewerGhostIngredientSlot<ItemStack> {

    public static final int SIZE = 18;
    private static final int ITEM_SIZE = 16;

    private final Supplier<ItemStack> getter;
    private final Consumer<ItemStack> setter;

    public GhostItemSlot(Supplier<ItemStack> getter, Consumer<ItemStack> setter) {
        this.getter = getter;
        this.setter = setter;
        size(SIZE, SIZE);
        background(GuiTextures.SLOT_ITEM);
        tooltipDynamic(tooltip -> {
            final ItemStack stack = getter.get();
            if (stack != null) tooltip.addFromItem(stack);
        });
        tooltipAutoUpdate(true);
    }

    @Override
    public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetTheme) {
        final ItemStack stack = getter.get();
        if (stack == null || stack.getItem() == null) return;
        final int offset = (SIZE - ITEM_SIZE) / 2;
        GuiDraw.drawItem(stack, offset, offset, ITEM_SIZE, ITEM_SIZE, context.getCurrentDrawingZ());
    }

    @Override
    public Result onMousePressed(int mouseButton) {
        if (mouseButton != 1) return Result.IGNORE;
        setter.accept(null);
        return Result.SUCCESS;
    }

    @Override
    public boolean handleDragAndDrop(ItemStack draggedStack, int button) {
        setter.accept(draggedStack.copy());
        return true;
    }
}
