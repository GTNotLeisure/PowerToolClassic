package com.powertoolclassic.client.status;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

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
import com.powertoolclassic.client.panel.EditorScreen;
import com.powertoolclassic.client.panel.PanelControls;
import com.powertoolclassic.network.PowerToolClassicNetwork;
import com.powertoolclassic.panel.PlacementLimits;
import com.powertoolclassic.permission.EditPermission;
import com.powertoolclassic.status.MachineStatus;
import com.powertoolclassic.status.PacketOpenStatusGui;
import com.powertoolclassic.status.PacketStatusAction;
import com.powertoolclassic.status.TileMachineStatus;
import com.powertoolclassic.status.TileMachineStatus.StatusSettings;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
public class MachineStatusGui implements EditorScreen.Listener {

    private static final int COLUMN = 200, COLUMN_GAP = 10, PADDING = 7;
    private static final int WIDTH = COLUMN * 2 + COLUMN_GAP + PADDING * 2, INNER = WIDTH - PADDING * 2;
    private static final int HALF = PanelControls.half(COLUMN);
    private static final int BIND_BUTTON_WIDTH = 64, COORDINATE_LENGTH = 9;
    private static final DecimalFormat BLOCKS = new DecimalFormat(
        "0.##",
        DecimalFormatSymbols.getInstance(Locale.ROOT));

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
        coordinates[0] = String.valueOf(display.getTargetX());
        coordinates[1] = String.valueOf(display.getTargetY());
        coordinates[2] = String.valueOf(display.getTargetZ());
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
        final Flow placement = column();
        controls.placementRows(COLUMN, settings, PlacementLimits.MACHINE_STATUS, this::changed)
            .forEach(placement::child);
        placement.child(
            PanelControls.toggle(
                COLUMN,
                () -> StatCollector.translateToLocalFormatted(
                    "powertoolclassic.machine_status.gui.size",
                    PanelControls.translate(
                        settings.hugsContent() ? "powertoolclassic.machine_status.gui.size.auto"
                            : "powertoolclassic.machine_status.gui.size.fixed")),
                settings::isMounted,
                () -> {
                    settings.sizeMode = settings.hugsContent() ? StatusSettings.SIZE_FIXED : StatusSettings.SIZE_AUTO;
                    changed();
                }))
            .child(
                mountSize(
                    "powertoolclassic.machine_status.gui.mount_width",
                    () -> settings.mountWidth,
                    v -> settings.mountWidth = v))
            .child(
                mountSize(
                    "powertoolclassic.machine_status.gui.mount_height",
                    () -> settings.mountHeight,
                    v -> settings.mountHeight = v))
            .child(
                controls.slider(
                    COLUMN,
                    () -> StatCollector.translateToLocalFormatted(
                        "powertoolclassic.machine_status.gui.background_opacity",
                        settings.backgroundOpacity),
                    0,
                    StatusSettings.MAX_OPACITY,
                    1,
                    () -> settings.backgroundOpacity,
                    value -> {
                        settings.backgroundOpacity = (int) Math.round(value);
                        changed();
                    },
                    () -> true));
        final Flow content = column().child(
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
                settingToggle(
                    "powertoolclassic.machine_status.gui.hide_common",
                    () -> settings.hideCommonLines,
                    v -> settings.hideCommonLines = v,
                    settings::showsScanner)))
            .child(
                PanelControls.pair(
                    COLUMN,
                    settingToggle(
                        "powertoolclassic.machine_status.gui.icon",
                        () -> settings.showIcon,
                        v -> settings.showIcon = v,
                        () -> true),
                    settingToggle(
                        "powertoolclassic.machine_status.gui.head",
                        () -> settings.showHead,
                        v -> settings.showHead = v,
                        () -> true)))
            .child(
                PanelControls.pair(
                    COLUMN,
                    settingToggle(
                        "powertoolclassic.machine_status.gui.body",
                        () -> settings.showBody,
                        v -> settings.showBody = v,
                        () -> !showsScannerContent()),
                    settingToggle(
                        "powertoolclassic.machine_status.gui.tail",
                        () -> settings.showTail,
                        v -> settings.showTail = v,
                        () -> !showsScannerContent())))
            .child(
                PanelControls.pair(
                    COLUMN,
                    settingToggle(
                        "powertoolclassic.machine_status.gui.advanced",
                        () -> settings.showAdvanced,
                        v -> settings.showAdvanced = v,
                        () -> settings.showBody && !showsScannerContent()),
                    settingToggle(
                        "powertoolclassic.machine_status.gui.base",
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
        return new ModularPanel("powertoolclassic_machine_status").width(WIDTH)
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

    private IWidget settingToggle(String key, BooleanSupplier getter, Consumer<Boolean> setter,
        BooleanSupplier available) {
        return PanelControls.toggle(
            HALF,
            () -> StatCollector.translateToLocalFormatted(
                key,
                PanelControls.translate(
                    getter.getAsBoolean() ? "powertoolclassic.machine_status.gui.on"
                        : "powertoolclassic.machine_status.gui.off")),
            available,
            () -> {
                setter.accept(!getter.getAsBoolean());
                changed();
            });
    }

    private IWidget mountSize(String key, IntSupplier getter, IntConsumer setter) {
        return controls.slider(
            COLUMN,
            () -> StatCollector.translateToLocalFormatted(
                key,
                getter.getAsInt(),
                BLOCKS.format(getter.getAsInt() / (double) StatusSettings.MOUNT_PIXELS_PER_BLOCK)),
            StatusSettings.MIN_MOUNT_PIXELS,
            StatusSettings.MAX_MOUNT_PIXELS,
            1,
            getter::getAsInt,
            value -> {
                setter.accept((int) Math.round(value));
                changed();
            },
            () -> settings.isMounted() && !settings.hugsContent());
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

    private void changed() {
        settings.clamp();
        display.applySettings(settings.copy());
        unsent = true;
    }

    private void sendPending() {
        if (!unsent) return;
        unsent = false;
        PowerToolClassicNetwork.CHANNEL.sendToServer(PacketStatusAction.settings(display, settings.copy()));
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
