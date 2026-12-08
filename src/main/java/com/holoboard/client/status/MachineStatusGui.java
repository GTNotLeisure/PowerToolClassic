package com.holoboard.client.status;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import net.minecraft.client.Minecraft;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;

import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.factory.ClientGUI;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.value.StringValue;
import com.cleanroommc.modularui.widgets.layout.Flow;
import com.cleanroommc.modularui.widgets.textfield.TextFieldWidget;
import com.holoboard.client.panel.EditorScreen;
import com.holoboard.client.panel.PanelControls;
import com.holoboard.network.HoloBoardNetwork;
import com.holoboard.panel.PlacementLimits;
import com.holoboard.permission.EditPermission;
import com.holoboard.status.MachineStatus;
import com.holoboard.status.PacketOpenStatusGui;
import com.holoboard.status.PacketStatusAction;
import com.holoboard.status.TileMachineStatus;
import com.holoboard.status.TileMachineStatus.StatusSettings;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
public class MachineStatusGui implements EditorScreen.Listener {

    private static final int COLUMN = 200, COLUMN_GAP = 10, PADDING = 7;
    private static final int WIDTH = COLUMN * 2 + COLUMN_GAP + PADDING * 2, INNER = WIDTH - PADDING * 2;
    private static final int HALF = (COLUMN - PanelControls.GAP) / 2;
    private static final int BIND_BUTTON_WIDTH = 64, COORDINATE_LENGTH = 9;

    private final TileMachineStatus display;
    private final boolean coordinatesAllowed;
    private final StatusSettings settings;
    private final PanelControls controls = new PanelControls();
    private final String[] coordinates = new String[3];
    private boolean unsent;

    private MachineStatusGui(TileMachineStatus display, boolean coordinatesAllowed) {
        this.display = display;
        this.coordinatesAllowed = coordinatesAllowed;
        this.settings = display.settings.copy();
        coordinates[0] = String.valueOf(display.targetX);
        coordinates[1] = String.valueOf(display.targetY);
        coordinates[2] = String.valueOf(display.targetZ);
    }

    public static void open(PacketOpenStatusGui message) {
        final World world = Minecraft.getMinecraft().theWorld;
        if (world == null || !world.blockExists(message.getX(), message.getY(), message.getZ())) return;
        if (world.getTileEntity(message.getX(), message.getY(), message.getZ()) instanceof TileMachineStatus display) {
            final MachineStatusGui gui = new MachineStatusGui(display, message.isCoordinatesAllowed());
            EditorScreen.open(gui.buildPanel(), gui);
        }
    }

    private ModularPanel buildPanel() {
        final Runnable changed = this::changed;
        final Flow placement = column()
            .child(controls.rotation(COLUMN, settings, TileMachineStatus.MAX_ROTATION, changed))
            .child(controls.scale(COLUMN, settings, PlacementLimits.MACHINE_STATUS, changed))
            .child(controls.offsetX(COLUMN, settings, PlacementLimits.MACHINE_STATUS, changed))
            .child(controls.offsetY(COLUMN, settings, PlacementLimits.MACHINE_STATUS, changed))
            .child(controls.offsetZ(COLUMN, settings, PlacementLimits.MACHINE_STATUS, changed))
            .child(
                pair(
                    PanelControls
                        .toggle(HALF, () -> PanelControls.lockLabel(settings.lockDirection), () -> true, () -> {
                            settings.lockDirection = !settings.lockDirection;
                            changed();
                        }),
                    PanelControls.toggle(
                        HALF,
                        () -> PanelControls.doubleSidedLabel(settings.doubleSided),
                        () -> settings.lockDirection,
                        () -> {
                            settings.doubleSided = !settings.doubleSided;
                            changed();
                        })));
        final Flow content = column()
            .child(
                pair(
                    contentToggle(
                        "holoboard.machine_status.gui.icon",
                        () -> settings.showIcon,
                        v -> settings.showIcon = v,
                        () -> true),
                    contentToggle(
                        "holoboard.machine_status.gui.head",
                        () -> settings.showHead,
                        v -> settings.showHead = v,
                        () -> true)))
            .child(
                pair(
                    contentToggle(
                        "holoboard.machine_status.gui.body",
                        () -> settings.showBody,
                        v -> settings.showBody = v,
                        () -> true),
                    contentToggle(
                        "holoboard.machine_status.gui.tail",
                        () -> settings.showTail,
                        v -> settings.showTail = v,
                        () -> true)))
            .child(
                contentToggle(
                    "holoboard.machine_status.gui.advanced",
                    () -> settings.showAdvanced,
                    v -> settings.showAdvanced = v,
                    () -> settings.showBody))
            .child(
                pair(
                    PanelControls
                        .button(HALF, () -> PanelControls.translate("holoboard.machine_status.gui.rebind"), () -> {
                            HoloBoardNetwork.CHANNEL
                                .sendToServer(PacketStatusAction.of(display, PacketStatusAction.ACTION_REBIND));
                            ClientGUI.close();
                        }),
                    PanelControls.button(
                        HALF,
                        () -> PanelControls.translate("holoboard.machine_status.gui.unbind"),
                        () -> HoloBoardNetwork.CHANNEL
                            .sendToServer(PacketStatusAction.of(display, PacketStatusAction.ACTION_UNBIND)))));
        if (coordinatesAllowed) content.child(coordinateRow());
        return new ModularPanel("holoboard_machine_status").width(WIDTH)
            .coverChildrenHeight()
            .padding(PADDING)
            .child(
                column().width(INNER)
                    .child(PanelControls.label(INNER, IKey.str(MachineStatus.block.getLocalizedName())))
                    .child(PanelControls.label(INNER, IKey.dynamic(this::targetLine)))
                    .child(
                        Flow.row()
                            .coverChildren()
                            .crossAxisAlignment(Alignment.CrossAxis.START)
                            .childPadding(COLUMN_GAP)
                            .child(placement)
                            .child(content)));
    }

    private static Flow column() {
        return Flow.column()
            .width(COLUMN)
            .coverChildrenHeight()
            .crossAxisAlignment(Alignment.CrossAxis.START)
            .childPadding(PanelControls.GAP);
    }

    private static IWidget pair(IWidget left, IWidget right) {
        return Flow.row()
            .size(COLUMN, PanelControls.ROW_HEIGHT)
            .childPadding(PanelControls.GAP)
            .child(left)
            .child(right);
    }

    private IWidget contentToggle(String key, BooleanSupplier getter, Consumer<Boolean> setter,
        BooleanSupplier available) {
        return PanelControls.toggle(
            HALF,
            () -> StatCollector.translateToLocalFormatted(
                key,
                PanelControls.translate(
                    getter.getAsBoolean() ? "holoboard.machine_status.gui.on" : "holoboard.machine_status.gui.off")),
            available,
            () -> {
                setter.accept(!getter.getAsBoolean());
                changed();
            });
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
                () -> PanelControls.translate("holoboard.machine_status.gui.bind"),
                this::sendCoordinates));
    }

    private void sendCoordinates() {
        try {
            final int x = Integer.parseInt(coordinates[0].trim());
            final int y = Integer.parseInt(coordinates[1].trim());
            final int z = Integer.parseInt(coordinates[2].trim());
            HoloBoardNetwork.CHANNEL.sendToServer(PacketStatusAction.coordinates(display, x, y, z));
        } catch (NumberFormatException e) {
            Minecraft.getMinecraft().thePlayer
                .addChatMessage(new ChatComponentTranslation("holoboard.machine_status.gui.bad_coordinates"));
        }
    }

    private String targetLine() {
        if (!display.bound) return StatCollector.translateToLocal("holoboard.machine_status.gui.target.none");
        return StatCollector.translateToLocalFormatted(
            "holoboard.machine_status.gui.target",
            display.targetX,
            display.targetY,
            display.targetZ,
            StatusPanels.getTitle(display));
    }

    private void changed() {
        display.applySettings(settings.copy());
        unsent = true;
    }

    private void sendPending() {
        if (!unsent) return;
        unsent = false;
        HoloBoardNetwork.CHANNEL.sendToServer(PacketStatusAction.settings(display, settings.copy()));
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
    public void opened() {}

    @Override
    public void closed() {
        sendPending();
    }
}
