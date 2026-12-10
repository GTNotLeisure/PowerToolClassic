package com.powertoolclassic.client.itemdisplay;

import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

import net.minecraft.client.Minecraft;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.StatCollector;

import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.widgets.layout.Flow;
import com.powertoolclassic.client.mui.EditorScreen;
import com.powertoolclassic.client.mui.GhostItemSlot;
import com.powertoolclassic.client.panel.ClientMods;
import com.powertoolclassic.client.panel.PanelControls;
import com.powertoolclassic.client.panel.PanelEditor;
import com.powertoolclassic.itemdisplay.ItemCodec;
import com.powertoolclassic.itemdisplay.ItemDisplays;
import com.powertoolclassic.itemdisplay.PacketUpdateItemDisplay;
import com.powertoolclassic.itemdisplay.TileItemDisplay;
import com.powertoolclassic.itemdisplay.TileItemDisplay.ItemSettings;
import com.powertoolclassic.network.PowerToolClassicNetwork;
import com.powertoolclassic.panel.PacketOpenEditor;
import com.powertoolclassic.panel.PanelPlacement;
import com.powertoolclassic.panel.PlacementLimits;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
public class ItemDisplayGui extends PanelEditor {

    private static final String[] VIEW_KEYS = { "powertoolclassic.item_display.gui.view.icon",
        "powertoolclassic.item_display.gui.view.model", "powertoolclassic.item_display.gui.view.none" };

    private final TileItemDisplay display;
    private final ItemSettings settings;

    private ItemDisplayGui(TileItemDisplay display) {
        super(display);
        this.display = display;
        this.settings = display.settings.copy();
    }

    public static void open(TileItemDisplay display, PacketOpenEditor message) {
        final ItemDisplayGui gui = new ItemDisplayGui(display);
        EditorScreen.openWithRecipeViewer(gui.buildPanel(), gui);
    }

    private ModularPanel buildPanel() {
        final Flow content = column(COLUMN).child(
            Flow.row()
                .size(COLUMN, GhostItemSlot.SIZE)
                .childPadding(PanelControls.GAP)
                .crossAxisAlignment(Alignment.CrossAxis.CENTER)
                .child(new GhostItemSlot(() -> display.item, this::sendItem))
                .child(
                    PanelControls.label(COLUMN - GhostItemSlot.SIZE - PanelControls.GAP, IKey.dynamic(this::itemName))))
            .child(
                PanelControls.button(
                    COLUMN,
                    () -> PanelControls.translate("powertoolclassic.item_display.gui.clear"),
                    () -> sendItem(PacketUpdateItemDisplay.ITEM_CLEAR, null)))
            .child(
                PanelControls.toggle(
                    COLUMN,
                    () -> StatCollector.translateToLocalFormatted(
                        "powertoolclassic.item_display.gui.view",
                        PanelControls.translate(VIEW_KEYS[settings.itemView])),
                    () -> true,
                    () -> {
                        settings.itemView = (settings.itemView + 1) % VIEW_KEYS.length;
                        changed();
                    }))
            .child(
                PanelControls.pair(
                    COLUMN,
                    switchButton(
                        "powertoolclassic.item_display.gui.tooltip",
                        () -> settings.showTooltip,
                        v -> settings.showTooltip = v,
                        () -> settings.itemView != ItemSettings.VIEW_NONE),
                    PanelControls.toggle(
                        HALF,
                        () -> PanelControls.translate(
                            settings.tooltipOnLook ? "powertoolclassic.item_display.gui.tooltip.on_look"
                                : "powertoolclassic.item_display.gui.tooltip.always"),
                        () -> settings.showTooltip,
                        () -> {
                            settings.tooltipOnLook = !settings.tooltipOnLook;
                            changed();
                        })))
            .child(
                PanelControls.pair(
                    COLUMN,
                    switchButton(
                        "powertoolclassic.item_display.gui.advanced",
                        () -> settings.showAdvanced,
                        v -> settings.showAdvanced = v,
                        () -> settings.showTooltip),
                    switchButton(
                        "powertoolclassic.gui.base",
                        () -> settings.showBase,
                        v -> settings.showBase = v,
                        () -> !settings.isMounted())))
            .child(
                switchButton(
                    COLUMN,
                    "powertoolclassic.item_display.gui.spin",
                    () -> settings.spin,
                    v -> settings.spin = v,
                    () -> settings.itemView == ItemSettings.VIEW_MODEL))
            .child(
                controls.slider(
                    COLUMN,
                    PanelControls.translate("powertoolclassic.item_display.gui.item_scale"),
                    "%",
                    ItemSettings.MIN_ITEM_SCALE,
                    ItemSettings.MAX_ITEM_SCALE,
                    1,
                    () -> settings.itemScale,
                    value -> {
                        settings.itemScale = (int) Math.round(value);
                        changed();
                    },
                    () -> settings.itemView != ItemSettings.VIEW_NONE))
            .child(
                tooltipOffset(
                    "powertoolclassic.item_display.gui.tooltip_x",
                    () -> settings.tooltipOffsetX,
                    v -> settings.tooltipOffsetX = v))
            .child(
                tooltipOffset(
                    "powertoolclassic.item_display.gui.tooltip_y",
                    () -> settings.tooltipOffsetY,
                    v -> settings.tooltipOffsetY = v));
        final Flow placement = column(COLUMN);
        controls.placementRows(COLUMN, settings, PlacementLimits.ITEM_DISPLAY, this::changed)
            .forEach(placement::child);
        controls.screenRows(COLUMN, settings, this::changed)
            .forEach(placement::child);
        return twoColumns(
            "powertoolclassic_item_display",
            content,
            placement,
            PanelControls.label(INNER, IKey.str(ItemDisplays.block.getLocalizedName())));
    }

    private IWidget tooltipOffset(String key, IntSupplier steps, IntConsumer setSteps) {
        final double max = PlacementLimits.ITEM_DISPLAY.maxOffset;
        return controls.slider(
            COLUMN,
            PanelControls.translate(key),
            "",
            -max,
            max,
            1 / PanelPlacement.OFFSET_STEPS_PER_BLOCK,
            () -> steps.getAsInt() / PanelPlacement.OFFSET_STEPS_PER_BLOCK,
            value -> {
                setSteps.accept((int) Math.round(value * PanelPlacement.OFFSET_STEPS_PER_BLOCK));
                changed();
            },
            () -> settings.showTooltip);
    }

    private String itemName() {
        if (display.item != null) return display.item.getDisplayName();
        return StatCollector.translateToLocal(
            ClientMods.neiLoaded ? "powertoolclassic.item_display.gui.none.nei"
                : "powertoolclassic.item_display.gui.none");
    }

    private void sendItem(ItemStack stack) {
        if (stack == null) {
            sendItem(PacketUpdateItemDisplay.ITEM_CLEAR, null);
            return;
        }
        final byte[] bytes = ItemCodec.encodeDisplay(stack);
        if (bytes == null) {
            Minecraft.getMinecraft().thePlayer
                .addChatMessage(new ChatComponentTranslation("powertoolclassic.item_display.too_large"));
            return;
        }
        sendItem(PacketUpdateItemDisplay.ITEM_SENT, bytes);
    }

    private void sendItem(int source, byte[] bytes) {
        markSent();
        PowerToolClassicNetwork.CHANNEL
            .sendToServer(new PacketUpdateItemDisplay(display, settings.copy(), source, bytes));
    }

    @Override
    protected void applyLocally() {
        settings.clamp();
        display.applySettings(settings);
    }

    @Override
    protected void send() {
        sendItem(PacketUpdateItemDisplay.ITEM_KEEP, null);
    }
}
