package com.powertoolclassic.client.recipe;

import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.StatCollector;

import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.widgets.layout.Flow;
import com.powertoolclassic.client.compat.ClientMods;
import com.powertoolclassic.client.mui.EditorScreen;
import com.powertoolclassic.client.mui.Widgets;
import com.powertoolclassic.client.panel.PanelControls;
import com.powertoolclassic.client.panel.PanelEditor;
import com.powertoolclassic.client.recipe.nei.BookmarkSession;
import com.powertoolclassic.client.recipe.nei.RecipePanels;
import com.powertoolclassic.network.PowerToolClassicNetwork;
import com.powertoolclassic.panel.PacketOpenEditor;
import com.powertoolclassic.recipe.PacketUpdateRecipeDisplay;
import com.powertoolclassic.recipe.RecipeDisplays;
import com.powertoolclassic.recipe.TileRecipeDisplay;
import com.powertoolclassic.recipe.TileRecipeDisplay.RecipeSettings;

public class RecipeDisplayGui extends PanelEditor {

    private static final int WIDTH = 220, CONTENT = WIDTH - PADDING * 2;
    private static final int CONTENT_HALF = PanelControls.half(CONTENT);

    private final TileRecipeDisplay display;
    private final RecipeSettings settings;

    private RecipeDisplayGui(TileRecipeDisplay display) {
        super(display);
        this.display = display;
        this.settings = display.settings.copy();
    }

    public static void open(TileRecipeDisplay display, PacketOpenEditor message) {
        final RecipeDisplayGui gui = new RecipeDisplayGui(display);
        EditorScreen.openWithRecipeViewer(gui.buildPanel(), gui);
    }

    public static boolean isOpen(GuiScreen screen) {
        return EditorScreen.listenerOf(screen) instanceof RecipeDisplayGui;
    }

    private ModularPanel buildPanel() {
        final Flow column = Flow.column()
            .widthRel(1f)
            .coverChildrenHeight()
            .crossAxisAlignment(Alignment.CrossAxis.START)
            .childPadding(Widgets.GAP)
            .child(Widgets.label(CONTENT, IKey.str(RecipeDisplays.block.getLocalizedName())))
            .child(Widgets.label(CONTENT, IKey.dynamic(this::recipeLine)))
            .child(
                IKey.lang("powertoolclassic.gui.hint")
                    .asWidget()
                    .width(CONTENT)
                    .alignment(Alignment.CenterLeft));
        controls.placementRows(CONTENT, settings, RecipeDisplays.LIMITS, this::changed)
            .forEach(column::child);
        column.child(
            PanelControls.pair(CONTENT, PanelControls.toggle(CONTENT_HALF, this::itemTooltipsLabel, () -> true, () -> {
                settings.itemTooltips = !settings.itemTooltips;
                changed();
            }), PanelControls.toggle(CONTENT_HALF, this::clickLookupLabel, () -> true, () -> {
                settings.clickLookup = !settings.clickLookup;
                changed();
            })));
        return new ModularPanel("powertoolclassic_recipe_display").width(WIDTH)
            .coverChildrenHeight()
            .padding(PADDING)
            .child(column);
    }

    private String itemTooltipsLabel() {
        return PanelControls.translate(
            settings.itemTooltips ? "powertoolclassic.gui.item_tooltips.on" : "powertoolclassic.gui.item_tooltips.off");
    }

    private String clickLookupLabel() {
        return PanelControls.translate(
            settings.clickLookup ? "powertoolclassic.gui.click_lookup.on" : "powertoolclassic.gui.click_lookup.off");
    }

    private String recipeLine() {
        if (!ClientMods.neiLoaded) return StatCollector.translateToLocal("powertoolclassic.recipe_display.need_nei");
        if (display.recipe == null) return StatCollector.translateToLocal("powertoolclassic.gui.recipe.unset");
        final String name = RecipePanels.getRecipeName(display);
        if (name == null) return StatCollector.translateToLocal("powertoolclassic.gui.recipe.unknown");
        return StatCollector.translateToLocalFormatted("powertoolclassic.gui.recipe", name);
    }

    @Override
    protected void applyLocally() {
        display.applySettings(settings);
    }

    @Override
    protected void send() {
        PowerToolClassicNetwork.CHANNEL.sendToServer(new PacketUpdateRecipeDisplay(display, null, settings.copy()));
    }

    @Override
    public void opened() {
        if (ClientMods.neiLoaded) BookmarkSession.onDisplayOpened(display);
    }
}
