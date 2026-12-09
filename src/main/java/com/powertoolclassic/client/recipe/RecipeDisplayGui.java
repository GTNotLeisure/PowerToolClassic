package com.powertoolclassic.client.recipe;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;

import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.factory.ClientGUI;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.widgets.layout.Flow;
import com.powertoolclassic.client.panel.EditorScreen;
import com.powertoolclassic.client.panel.PanelControls;
import com.powertoolclassic.client.recipe.nei.BookmarkSession;
import com.powertoolclassic.client.recipe.nei.RecipePanels;
import com.powertoolclassic.client.recipe.theme.RecipeThemes;
import com.powertoolclassic.network.PowerToolClassicNetwork;
import com.powertoolclassic.panel.PlacementLimits;
import com.powertoolclassic.permission.EditPermission;
import com.powertoolclassic.recipe.PacketOpenRecipeDisplay;
import com.powertoolclassic.recipe.PacketUpdateRecipeDisplay;
import com.powertoolclassic.recipe.RecipeDisplays;
import com.powertoolclassic.recipe.TileRecipeDisplay;
import com.powertoolclassic.recipe.TileRecipeDisplay.DisplaySettings;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
public class RecipeDisplayGui implements EditorScreen.Listener {

    private static final int WIDTH = 220, PADDING = 7, INNER = WIDTH - PADDING * 2;
    private static final int HALF = PanelControls.half(INNER);

    private final TileRecipeDisplay display;
    private final DisplaySettings settings;
    private final PanelControls controls = new PanelControls();
    private boolean unsent;

    private RecipeDisplayGui(TileRecipeDisplay display) {
        this.display = display;
        this.settings = display.settings.copy();
    }

    public static void open(PacketOpenRecipeDisplay message) {
        final World world = Minecraft.getMinecraft().theWorld;
        if (world == null || !world.blockExists(message.getX(), message.getY(), message.getZ())) return;
        if (world.getTileEntity(message.getX(), message.getY(), message.getZ()) instanceof TileRecipeDisplay display) {
            final RecipeDisplayGui gui = new RecipeDisplayGui(display);
            EditorScreen.openWithRecipeViewer(gui.buildPanel(), gui);
        }
    }

    public static boolean isOpen(GuiScreen screen) {
        return EditorScreen.listenerOf(screen) instanceof RecipeDisplayGui;
    }

    private ModularPanel buildPanel() {
        final Flow column = Flow.column()
            .widthRel(1f)
            .coverChildrenHeight()
            .crossAxisAlignment(Alignment.CrossAxis.START)
            .childPadding(PanelControls.GAP)
            .child(PanelControls.label(INNER, IKey.str(RecipeDisplays.block.getLocalizedName())))
            .child(PanelControls.label(INNER, IKey.dynamic(this::recipeLine)))
            .child(
                IKey.lang("powertoolclassic.gui.hint")
                    .asWidget()
                    .width(INNER)
                    .alignment(Alignment.CenterLeft));
        controls.placementRows(INNER, settings, PlacementLimits.RECIPE_DISPLAY, this::changed)
            .forEach(column::child);
        column.child(PanelControls.pair(INNER, PanelControls.toggle(HALF, this::itemTooltipsLabel, () -> true, () -> {
            settings.itemTooltips = !settings.itemTooltips;
            changed();
        }), PanelControls.toggle(HALF, this::clickLookupLabel, () -> true, () -> {
            settings.clickLookup = !settings.clickLookup;
            changed();
        })));
        if (RecipeThemes.ids()
            .size() > 1) column.child(PanelControls.toggle(INNER, this::themeLabel, () -> true, () -> {
                settings.theme = RecipeThemes.next(settings.theme);
                changed();
            }));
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

    private String themeLabel() {
        return StatCollector.translateToLocalFormatted(
            "powertoolclassic.gui.theme",
            PanelControls.translate(RecipeThemes.nameKey(settings.theme)));
    }

    private String recipeLine() {
        if (!RecipeDisplaysClient.neiLoaded)
            return StatCollector.translateToLocal("powertoolclassic.recipe_display.need_nei");
        if (display.recipe == null) return StatCollector.translateToLocal("powertoolclassic.gui.recipe.unset");
        final String name = RecipePanels.getRecipeName(display);
        if (name == null) return StatCollector.translateToLocal("powertoolclassic.gui.recipe.unknown");
        return StatCollector.translateToLocalFormatted("powertoolclassic.gui.recipe", name);
    }

    private void changed() {
        display.applySettings(settings.copy());
        unsent = true;
    }

    private void sendPending() {
        if (!unsent) return;
        unsent = false;
        PowerToolClassicNetwork.CHANNEL.sendToServer(new PacketUpdateRecipeDisplay(display, null, settings.copy()));
    }

    @Override
    public void update() {
        final Minecraft mc = Minecraft.getMinecraft();
        if (display.isInvalid() || mc.thePlayer == null || !EditPermission.isInRange(mc.thePlayer, display)) {
            ClientGUI.close();
            return;
        }
        if (!controls.isDragging()) sendPending();
    }

    @Override
    public void opened() {
        if (RecipeDisplaysClient.neiLoaded) BookmarkSession.onDisplayOpened(display);
    }

    @Override
    public void closed() {
        sendPending();
    }
}
