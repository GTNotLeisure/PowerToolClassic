package com.powertoolclassic.client.status;

import net.minecraft.client.Minecraft;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.StatCollector;

import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.factory.ClientGUI;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.value.StringValue;
import com.cleanroommc.modularui.widgets.layout.Flow;
import com.cleanroommc.modularui.widgets.textfield.TextFieldWidget;
import com.powertoolclassic.client.mui.EditorScreen;
import com.powertoolclassic.client.panel.PanelControls;
import com.powertoolclassic.client.panel.PanelEditor;
import com.powertoolclassic.network.PowerToolClassicNetwork;
import com.powertoolclassic.panel.PacketOpenEditor;
import com.powertoolclassic.panel.PlacementLimits;
import com.powertoolclassic.status.MachineStatus;
import com.powertoolclassic.status.PacketStatusAction;
import com.powertoolclassic.status.TileMachineStatus;
import com.powertoolclassic.status.TileMachineStatus.StatusSettings;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
public class MachineStatusGui extends PanelEditor {

    private static final int BIND_BUTTON_WIDTH = 64, COORDINATE_LENGTH = 9;

    private final TileMachineStatus display;
    private final boolean coordinatesAllowed;
    private final StatusSettings settings;
    private final String[] coordinates = new String[3];

    private MachineStatusGui(TileMachineStatus display, boolean coordinatesAllowed) {
        super(display);
        this.display = display;
        this.coordinatesAllowed = coordinatesAllowed;
        this.settings = display.settings.copy();
        coordinates[0] = String.valueOf(display.getTargetX());
        coordinates[1] = String.valueOf(display.getTargetY());
        coordinates[2] = String.valueOf(display.getTargetZ());
    }

    public static void open(TileMachineStatus display, PacketOpenEditor message) {
        final MachineStatusGui gui = new MachineStatusGui(
            display,
            message.hasOption(PacketOpenEditor.OPTION_COORDINATES));
        EditorScreen.open(gui.buildPanel(), gui);
    }

    private ModularPanel buildPanel() {
        final Flow placement = column(COLUMN);
        controls.placementRows(COLUMN, settings, PlacementLimits.MACHINE_STATUS, this::changed)
            .forEach(placement::child);
        controls.screenRows(COLUMN, settings, this::changed)
            .forEach(placement::child);
        final Flow content = column(COLUMN).child(
            PanelControls.pair(
                COLUMN,
                PanelControls.toggle(
                    HALF,
                    () -> StatCollector.translateToLocalFormatted(
                        "powertoolclassic.machine_status.gui.content",
                        PanelControls.translate(
                            settings.showsScanner() ? "powertoolclassic.machine_status.gui.content.scanner"
                                : "powertoolclassic.machine_status.gui.content.waila")),
                    () -> MachineStatus.gregtechLoaded,
                    () -> {
                        settings.contentMode = settings.showsScanner() ? StatusSettings.CONTENT_WAILA
                            : StatusSettings.CONTENT_SCANNER;
                        changed();
                    }),
                switchButton(
                    "powertoolclassic.machine_status.gui.hide_common",
                    () -> settings.hideCommonLines,
                    v -> settings.hideCommonLines = v,
                    settings::showsScanner)))
            .child(
                PanelControls.pair(
                    COLUMN,
                    switchButton(
                        "powertoolclassic.machine_status.gui.icon",
                        () -> settings.showIcon,
                        v -> settings.showIcon = v,
                        () -> true),
                    switchButton(
                        "powertoolclassic.machine_status.gui.head",
                        () -> settings.showHead,
                        v -> settings.showHead = v,
                        () -> true)))
            .child(
                PanelControls.pair(
                    COLUMN,
                    switchButton(
                        "powertoolclassic.machine_status.gui.body",
                        () -> settings.showBody,
                        v -> settings.showBody = v,
                        () -> !showsScannerContent()),
                    switchButton(
                        "powertoolclassic.machine_status.gui.tail",
                        () -> settings.showTail,
                        v -> settings.showTail = v,
                        () -> !showsScannerContent())))
            .child(
                PanelControls.pair(
                    COLUMN,
                    switchButton(
                        "powertoolclassic.machine_status.gui.advanced",
                        () -> settings.showAdvanced,
                        v -> settings.showAdvanced = v,
                        () -> settings.showBody && !showsScannerContent()),
                    switchButton(
                        "powertoolclassic.gui.base",
                        () -> settings.showBase,
                        v -> settings.showBase = v,
                        () -> !settings.isMounted())))
            .child(
                PanelControls.pair(
                    COLUMN,
                    PanelControls.button(
                        HALF,
                        () -> PanelControls.translate("powertoolclassic.machine_status.gui.rebind"),
                        () -> {
                            PowerToolClassicNetwork.CHANNEL
                                .sendToServer(PacketStatusAction.of(display, PacketStatusAction.ACTION_REBIND));
                            ClientGUI.close();
                        }),
                    PanelControls.button(
                        HALF,
                        () -> PanelControls.translate("powertoolclassic.machine_status.gui.unbind"),
                        () -> PowerToolClassicNetwork.CHANNEL
                            .sendToServer(PacketStatusAction.of(display, PacketStatusAction.ACTION_UNBIND)))));
        if (coordinatesAllowed) content.child(coordinateRow());
        return twoColumns(
            "powertoolclassic_machine_status",
            placement,
            content,
            PanelControls.label(INNER, IKey.str(MachineStatus.block.getLocalizedName())),
            PanelControls.label(INNER, IKey.dynamic(this::targetLine)));
    }

    private boolean showsScannerContent() {
        return settings.showsScanner() && StatusPanels.showsScannerContent(display);
    }

    private IWidget coordinateRow() {
        final int fieldWidth = (COLUMN - BIND_BUTTON_WIDTH - PanelControls.GAP * 3) / 3;
        final Flow row = Flow.row()
            .size(COLUMN, PanelControls.ROW_HEIGHT)
            .childPadding(PanelControls.GAP);
        for (int i = 0; i < coordinates.length; i++) {
            final int axis = i;
            row.child(
                new TextFieldWidget().setMaxLength(COORDINATE_LENGTH)
                    .setPattern(TextFieldWidget.WHOLE_NUMS)
                    .value(new StringValue.Dynamic(() -> coordinates[axis], text -> coordinates[axis] = text))
                    .autoUpdateOnChange(true)
                    .size(fieldWidth, PanelControls.ROW_HEIGHT));
        }
        return row.child(
            PanelControls.button(
                BIND_BUTTON_WIDTH,
                () -> PanelControls.translate("powertoolclassic.machine_status.gui.bind"),
                this::sendCoordinates));
    }

    private void sendCoordinates() {
        try {
            final int x = Integer.parseInt(coordinates[0].trim());
            final int y = Integer.parseInt(coordinates[1].trim());
            final int z = Integer.parseInt(coordinates[2].trim());
            PowerToolClassicNetwork.CHANNEL.sendToServer(PacketStatusAction.coordinates(display, x, y, z));
        } catch (NumberFormatException e) {
            Minecraft.getMinecraft().thePlayer
                .addChatMessage(new ChatComponentTranslation("powertoolclassic.machine_status.gui.bad_coordinates"));
        }
    }

    private String targetLine() {
        if (!display.bound) return StatCollector.translateToLocal("powertoolclassic.machine_status.gui.target.none");
        return StatCollector.translateToLocalFormatted(
            "powertoolclassic.machine_status.gui.target",
            display.getTargetX(),
            display.getTargetY(),
            display.getTargetZ(),
            StatusPanels.getTitle(display));
    }

    @Override
    protected void applyLocally() {
        settings.clamp();
        display.applySettings(settings.copy());
    }

    @Override
    protected void send() {
        PowerToolClassicNetwork.CHANNEL.sendToServer(PacketStatusAction.settings(display, settings.copy()));
    }
}
