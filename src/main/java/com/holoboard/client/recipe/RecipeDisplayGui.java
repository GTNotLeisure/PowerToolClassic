package com.holoboard.client.recipe;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;

import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.factory.ClientGUI;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.widgets.layout.Flow;
import com.holoboard.client.panel.EditorScreen;
import com.holoboard.client.panel.PanelControls;
import com.holoboard.client.recipe.nei.BookmarkSession;
import com.holoboard.client.recipe.nei.RecipePanels;
import com.holoboard.network.HoloBoardNetwork;
import com.holoboard.panel.PlacementLimits;
import com.holoboard.permission.EditPermission;
import com.holoboard.recipe.PacketOpenRecipeDisplay;
import com.holoboard.recipe.PacketUpdateRecipeDisplay;
import com.holoboard.recipe.RecipeDisplays;
import com.holoboard.recipe.TileRecipeDisplay;
import com.holoboard.recipe.TileRecipeDisplay.DisplaySettings;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
public class RecipeDisplayGui implements EditorScreen.Listener {

    private static final int WIDTH = 220, PADDING = 7, INNER = WIDTH - PADDING * 2;
    private static final int HALF = (INNER - PanelControls.GAP) / 2;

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
        final Runnable changed = this::changed;
        return new ModularPanel("holoboard_recipe_display").width(WIDTH)
            .coverChildrenHeight()
            .padding(PADDING)
            .child(
                Flow.column()
                    .widthRel(1f)
                    .coverChildrenHeight()
                    .crossAxisAlignment(Alignment.CrossAxis.START)
                    .childPadding(PanelControls.GAP)
                    .child(PanelControls.label(INNER, IKey.str(RecipeDisplays.block.getLocalizedName())))
                    .child(PanelControls.label(INNER, IKey.dynamic(this::recipeLine)))
                    .child(
                        IKey.lang("holoboard.gui.hint")
                            .asWidget()
                            .width(INNER)
                            .alignment(Alignment.CenterLeft))
                    .child(controls.rotation(INNER, settings, TileRecipeDisplay.MAX_ROTATION, changed))
                    .child(controls.scale(INNER, settings, PlacementLimits.RECIPE_DISPLAY, changed))
                    .child(controls.offsetX(INNER, settings, PlacementLimits.RECIPE_DISPLAY, changed))
                    .child(controls.offsetY(INNER, settings, PlacementLimits.RECIPE_DISPLAY, changed))
                    .child(controls.offsetZ(INNER, settings, PlacementLimits.RECIPE_DISPLAY, changed))
                    .child(
                        Flow.row()
                            .size(INNER, PanelControls.ROW_HEIGHT)
                            .childPadding(PanelControls.GAP)
                            .child(
                                PanelControls.toggle(
                                    HALF,
                                    () -> PanelControls.lockLabel(settings.lockDirection),
                                    () -> true,
                                    () -> {
                                        settings.lockDirection = !settings.lockDirection;
                                        changed();
                                    }))
                            .child(
                                PanelControls.toggle(
                                    HALF,
                                    () -> PanelControls.doubleSidedLabel(settings.doubleSided),
                                    () -> settings.lockDirection,
                                    () -> {
                                        settings.doubleSided = !settings.doubleSided;
                                        changed();
                                    })))
                    .child(PanelControls.toggle(HALF, this::itemTooltipsLabel, () -> true, () -> {
                        settings.itemTooltips = !settings.itemTooltips;
                        changed();
                    })));
    }

    private String itemTooltipsLabel() {
        return PanelControls
            .translate(settings.itemTooltips ? "holoboard.gui.item_tooltips.on" : "holoboard.gui.item_tooltips.off");
    }

    private String recipeLine() {
        if (!RecipeDisplaysClient.neiLoaded) return StatCollector.translateToLocal("holoboard.recipe_display.need_nei");
        if (display.recipe == null) return StatCollector.translateToLocal("holoboard.gui.recipe.unset");
        final String name = RecipePanels.getRecipeName(display);
        if (name == null) return StatCollector.translateToLocal("holoboard.gui.recipe.unknown");
        return StatCollector.translateToLocalFormatted("holoboard.gui.recipe", name);
    }

    private void changed() {
        display.applySettings(settings.copy());
        unsent = true;
    }

    private void sendPending() {
        if (!unsent) return;
        unsent = false;
        HoloBoardNetwork.CHANNEL.sendToServer(new PacketUpdateRecipeDisplay(display, null, settings.copy()));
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
