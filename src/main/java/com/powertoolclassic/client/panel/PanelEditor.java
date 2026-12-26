package com.powertoolclassic.client.panel;

import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;

import net.minecraft.client.Minecraft;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;

import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.factory.ClientGUI;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.widgets.layout.Flow;
import com.powertoolclassic.client.mui.EditorScreen;
import com.powertoolclassic.client.mui.Widgets;
import com.powertoolclassic.panel.PacketOpenEditor;
import com.powertoolclassic.panel.PanelPlacement;
import com.powertoolclassic.panel.ScreenPlacement;
import com.powertoolclassic.panel.SettingsCopy;
import com.powertoolclassic.panel.TileDisplay;
import com.powertoolclassic.permission.EditPermission;

import it.unimi.dsi.fastutil.booleans.BooleanConsumer;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;

public abstract class PanelEditor<S extends PanelPlacement & SettingsCopy<S>> implements EditorScreen.Listener {

    public static final int COLUMN = 200, COLUMN_GAP = 10, PADDING = 7;
    public static final int TWO_COLUMNS = COLUMN * 2 + COLUMN_GAP + PADDING * 2, INNER = TWO_COLUMNS - PADDING * 2;
    public static final int HALF = PanelControls.half(COLUMN);

    private static final Reference2ObjectOpenHashMap<Class<?>, BiConsumer<TileEntity, PacketOpenEditor>> OPENERS = new Reference2ObjectOpenHashMap<>();

    protected final PanelControls controls = new PanelControls();
    public final TileDisplay<S> tile;
    public boolean unsent;
    protected final S settings;
    private S sent;

    protected PanelEditor(TileDisplay<S> tile) {
        this.tile = tile;
        this.settings = tile.settings.copy();
        this.sent = settings.copy();
    }

    @SuppressWarnings("unchecked")
    public static <T extends TileEntity> void register(Class<T> type, BiConsumer<T, PacketOpenEditor> opener) {
        OPENERS.put(type, (tile, message) -> opener.accept((T) tile, message));
        PacketOpenEditor.openHandler = message -> Minecraft.getMinecraft()
            .func_152344_a(() -> open(message));
    }

    private static void open(PacketOpenEditor message) {
        final World world = Minecraft.getMinecraft().theWorld;
        if (world == null || !world.blockExists(message.x, message.y, message.z)) return;
        final TileEntity tile = world.getTileEntity(message.x, message.y, message.z);
        final BiConsumer<TileEntity, PacketOpenEditor> opener = tile == null ? null : OPENERS.get(tile.getClass());
        if (opener != null) opener.accept(tile, message);
    }

    /** Copies the edited settings, clamped, into the client tile so the change shows at once. */
    protected abstract void applyLocally();

    /** Sends the edited settings to the server, with those {@link #markSent} returns. */
    protected abstract void send();

    protected void changed() {
        applyLocally();
        unsent = true;
    }

    // Returns the settings sent before, by which the server knows what was changed since.
    protected S markSent() {
        final S before = sent;
        sent = settings.copy();
        unsent = false;
        return before;
    }

    private void sendPending() {
        if (unsent) send();
    }

    public static Flow column(int width) {
        return Flow.column()
            .width(width)
            .coverChildrenHeight()
            .crossAxisAlignment(Alignment.CrossAxis.START)
            .childPadding(Widgets.GAP);
    }

    public static ModularPanel twoColumns(String name, Flow left, Flow right, IWidget... header) {
        final Flow body = column(INNER);
        for (IWidget line : header) body.child(line);
        return new ModularPanel(name).width(TWO_COLUMNS)
            .coverChildrenHeight()
            .padding(PADDING)
            .child(
                body.child(
                    Flow.row()
                        .coverChildren()
                        .crossAxisAlignment(Alignment.CrossAxis.START)
                        .childPadding(COLUMN_GAP)
                        .child(left)
                        .child(right)));
    }

    // A half-width On/Off button; the key is a format with one %s for the state.
    protected IWidget switchButton(String key, BooleanSupplier getter, BooleanConsumer setter,
        BooleanSupplier available) {
        return switchButton(HALF, key, getter, setter, available);
    }

    protected IWidget switchButton(int width, String key, BooleanSupplier getter, BooleanConsumer setter,
        BooleanSupplier available) {
        return PanelControls.toggle(
            width,
            () -> StatCollector.translateToLocalFormatted(
                key,
                PanelControls
                    .translate(getter.getAsBoolean() ? "powertoolclassic.gui.on" : "powertoolclassic.gui.off")),
            available,
            () -> {
                setter.accept(!getter.getAsBoolean());
                changed();
            });
    }

    protected IWidget baseRow(ScreenPlacement screen) {
        return PanelControls.pair(
            COLUMN,
            switchButton(
                "powertoolclassic.gui.base",
                () -> screen.showBase,
                v -> screen.showBase = v,
                () -> !screen.isMounted()),
            switchButton(
                "powertoolclassic.gui.beam",
                () -> screen.showBeam,
                v -> screen.showBeam = v,
                () -> !tile.hidesBase()));
    }

    @Override
    public void update() {
        final Minecraft mc = Minecraft.getMinecraft();
        if (tile.isInvalid() || mc.thePlayer == null || !EditPermission.isInRange(mc.thePlayer, tile)) {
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
