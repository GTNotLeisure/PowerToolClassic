/*
 * Adapted from PowerTool's BaseHolographicSignEditingScreen and its common, link and raw JSON subclasses
 * (TeaCon, GPL-3.0), modified for Minecraft 1.7.10 starting 2026-12-08.
 */
package com.powertoolclassic.client.sign;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.Function;
import java.util.regex.Pattern;

import net.minecraft.client.Minecraft;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;

import com.cleanroommc.modularui.api.drawable.IDrawable;
import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.factory.ClientGUI;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.value.StringValue;
import com.cleanroommc.modularui.widgets.layout.Flow;
import com.cleanroommc.modularui.widgets.textfield.TextFieldWidget;
import com.powertoolclassic.client.mui.EditorScreen;
import com.powertoolclassic.client.mui.MultiLineTextBox;
import com.powertoolclassic.client.mui.Widgets;
import com.powertoolclassic.client.panel.PanelControls;
import com.powertoolclassic.network.PowerToolClassicNetwork;
import com.powertoolclassic.panel.PanelMount;
import com.powertoolclassic.panel.PanelPlacement;
import com.powertoolclassic.permission.EditPermission;
import com.powertoolclassic.sign.HoloSigns;
import com.powertoolclassic.sign.PacketUpdateSign;
import com.powertoolclassic.sign.TileHoloSign;
import com.powertoolclassic.sign.TileHoloSignLink;
import com.powertoolclassic.sign.TileHoloSignRawJson;

import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectList;

public class HoloSignGui implements EditorScreen.Listener {

    private static final int LEFT_WIDTH = 200, RIGHT_WIDTH = 216, COLUMN_GAP = 10, PADDING = 7;
    private static final int ROW = Widgets.ROW_HEIGHT, GAP = Widgets.GAP;
    private static final int HALF = PanelControls.half(LEFT_WIDTH);
    private static final int LEFT_ROWS = 12, COLUMN_HEIGHT = LEFT_ROWS * ROW + (LEFT_ROWS - 1) * GAP;
    private static final int WIDTH = LEFT_WIDTH + COLUMN_GAP + RIGHT_WIDTH + PADDING * 2;
    private static final int BORDER_COLOR = 0xFF606060, INVALID_COLOR = 0xFFFF5555;
    private static final int SWATCH_WIDTH = 16, COLOR_LENGTH = 8;
    private static final double DECIMAL_STEP = 0.01;
    private static final Pattern HEX_COLOR = Pattern.compile("[0-9a-fA-F]{6}|[0-9a-fA-F]{8}");
    private static final Pattern HEX_INPUT = Pattern.compile("[0-9a-fA-F]*");

    // What the player typed when an editor had to close without saving, by sign; the next editor there starts with it.
    // Not kept on the sign, which is gone once its chunk unloads.
    private static final Map<World, Map<List<Object>, NBTTagCompound>> DRAFTS = new WeakHashMap<>();

    private final TileHoloSign sign;
    private final NBTTagCompound original, state;
    private final List<String> originalShown;
    private final PanelControls controls = new PanelControls();
    private String colorText;
    private boolean closed;

    private HoloSignGui(TileHoloSign sign) {
        this.sign = sign;
        this.original = sign.writeEditTag();
        this.originalShown = sign.shownLines;
        final NBTTagCompound draft = drafts(sign).remove(keyOf(sign));
        this.state = draft != null ? TileHoloSign.continueEdit(draft, original) : (NBTTagCompound) original.copy();
        this.colorText = String.format(Locale.ROOT, "%08X", state.getInteger(TileHoloSign.TAG_COLOR));
    }

    private static Map<List<Object>, NBTTagCompound> drafts(TileHoloSign sign) {
        return DRAFTS.computeIfAbsent(sign.getWorldObj(), world -> new Object2ObjectOpenHashMap<>());
    }

    private static List<Object> keyOf(TileHoloSign sign) {
        return ObjectList.of(sign.getClass(), sign.xCoord, sign.yCoord, sign.zCoord);
    }

    public static void open(TileHoloSign sign) {
        // With a slow connection, holding the button asks for the editor again before it shows.
        if (EditorScreen.listenerOf(Minecraft.getMinecraft().currentScreen) instanceof HoloSignGui open
            && open.sign == sign) return;
        final HoloSignGui gui = new HoloSignGui(sign);
        sign.startClientEdit();
        EditorScreen.open(gui.buildPanel(), gui);
        if (gui.state.equals(gui.original)) return;
        gui.preview();
        sign.showRawLinesForPreview();
    }

    private ModularPanel buildPanel() {
        final ModularPanel panel = new ModularPanel("powertoolclassic_holo_sign");
        return panel.width(WIDTH)
            .coverChildrenHeight()
            .padding(PADDING)
            .child(
                Flow.column()
                    .widthRel(1f)
                    .coverChildrenHeight()
                    .crossAxisAlignment(Alignment.CrossAxis.START)
                    .childPadding(GAP)
                    .child(
                        Widgets.label(
                            WIDTH - PADDING * 2,
                            IKey.lang("powertoolclassic.sign.gui.title." + sign.getType().registryName)))
                    .child(
                        Flow.row()
                            .coverChildren()
                            .crossAxisAlignment(Alignment.CrossAxis.START)
                            .childPadding(COLUMN_GAP)
                            .child(styleColumn())
                            .child(contentColumn(panel))));
    }

    private IWidget styleColumn() {
        final BooleanSupplier mounted = () -> PanelMount.isMounted(state.getByte(TileHoloSign.TAG_MOUNT_SIDE));
        final BooleanSupplier floating = () -> !mounted.getAsBoolean();
        final BooleanSupplier lockedFloating = () -> state.getBoolean(TileHoloSign.TAG_LOCK) && floating.getAsBoolean();
        return Flow.column()
            .size(LEFT_WIDTH, COLUMN_HEIGHT)
            .childPadding(GAP)
            .child(PanelControls.mount(LEFT_WIDTH, () -> state.getByte(TileHoloSign.TAG_MOUNT_SIDE), side -> {
                state.setByte(TileHoloSign.TAG_MOUNT_SIDE, (byte) side);
                if (PanelMount.isMounted(side)) snapRotation();
            }, this::preview))
            .child(floatSlider("scale", "", 0, TileHoloSign.maxScale(), TileHoloSign.TAG_SCALE, floating))
            .child(rotationSlider("x_rotation", TileHoloSign.TAG_X_ROTATE, lockedFloating))
            .child(
                rotationSlider(
                    "y_rotation",
                    TileHoloSign.TAG_Y_ROTATE,
                    () -> lockedFloating.getAsBoolean() || mounted.getAsBoolean()))
            .child(offsetSlider("x_offset", TileHoloSign.TAG_X_OFFSET, floating))
            .child(offsetSlider("y_offset", TileHoloSign.TAG_Y_OFFSET, floating))
            .child(offsetSlider("z_offset", TileHoloSign.TAG_Z_OFFSET, floating))
            .child(PanelControls.pair(LEFT_WIDTH, Widgets.button(HALF, this::alignLabel, () -> {
                state.setInteger(
                    TileHoloSign.TAG_ALIGN,
                    TileHoloSign.Align.byIndex(state.getInteger(TileHoloSign.TAG_ALIGN))
                        .next()
                        .ordinal());
                preview();
            }), toggle("shadow", TileHoloSign.TAG_SHADOW, () -> true)))
            .child(
                PanelControls.pair(
                    LEFT_WIDTH,
                    toggle("background", TileHoloSign.TAG_BACKGROUND, () -> true),
                    toggle(PanelControls::lockLabel, TileHoloSign.TAG_LOCK, floating)))
            .child(
                PanelControls.pair(
                    LEFT_WIDTH,
                    toggle(PanelControls::doubleSidedLabel, TileHoloSign.TAG_BIDIRECTIONAL, lockedFloating),
                    toggle("lit", TileHoloSign.TAG_LIT, () -> true)))
            .child(colorRow())
            .child(Widgets.button(LEFT_WIDTH, () -> StatCollector.translateToLocal("gui.done"), ClientGUI::close));
    }

    private IWidget contentColumn(ModularPanel panel) {
        final Flow column = Flow.column()
            .size(RIGHT_WIDTH, COLUMN_HEIGHT)
            .crossAxisAlignment(Alignment.CrossAxis.START)
            .childPadding(GAP);
        if (sign instanceof TileHoloSignLink) {
            final CaretField text = linkField(TileHoloSignLink.TAG_TEXT, HoloSigns.editorMaxLineLength());
            return column.child(Widgets.label(RIGHT_WIDTH, IKey.lang("powertoolclassic.sign.gui.link_text")))
                .child(text.size(RIGHT_WIDTH, ROW))
                .child(Widgets.label(RIGHT_WIDTH, IKey.lang("powertoolclassic.sign.gui.link_url")))
                .child(linkField(TileHoloSignLink.TAG_URL, TileHoloSignLink.MAX_URL_LENGTH).size(RIGHT_WIDTH, ROW))
                .child(PlaceholderList.button(panel, RIGHT_WIDTH, text::insertAtCaret));
        }
        final boolean json = sign instanceof TileHoloSignRawJson;
        final MultiLineTextBox box = new MultiLineTextBox(
            HoloSigns.editorMaxLines(),
            json ? TileHoloSignRawJson.MAX_JSON_LINE_LENGTH : HoloSigns.editorMaxLineLength())
                .text(TileHoloSign.readLines(state, TileHoloSign.TAG_CONTENT, Integer.MAX_VALUE, Integer.MAX_VALUE));
        if (json) box.lineCheck(line -> TileHoloSignRawJson.tryParse(line) != null);
        box.onChange(() -> saveLines(box.getLines()));
        return column
            .child(
                Widgets.label(
                    RIGHT_WIDTH,
                    IKey.lang(json ? "powertoolclassic.sign.gui.json_lines" : "powertoolclassic.sign.gui.lines")))
            .child(
                box.width(RIGHT_WIDTH)
                    .expanded())
            .child(PlaceholderList.button(panel, RIGHT_WIDTH, box::insert));
    }

    private CaretField linkField(String tag, int maxLength) {
        final CaretField field = new CaretField(maxLength);
        field.autoUpdateOnChange(true)
            .value(new StringValue.Dynamic(() -> state.getString(tag), text -> {
                state.setString(tag, text);
                preview();
            }));
        return field;
    }

    // The field forgets its caret when a button takes the focus away.
    private static class CaretField extends TextFieldWidget {

        private final int maxLength;
        private int caret = Integer.MAX_VALUE;

        private CaretField(int maxLength) {
            this.maxLength = maxLength;
            setMaxLength(maxLength);
        }

        @Override
        public void onRemoveFocus(ModularGuiContext context) {
            caret = handler.getMainCursor().x;
            super.onRemoveFocus(context);
        }

        private void insertAtCaret(String inserted) {
            if (isFocused()) getContext().removeFocus();
            final String text = getText();
            if (text.length() + inserted.length() > maxLength) return;
            final int at = Math.min(caret, text.length());
            getStringValue().setStringValue(text.substring(0, at) + inserted + text.substring(at));
            caret = at + inserted.length();
        }
    }

    private void saveLines(List<String> lines) {
        state.setTag(TileHoloSign.TAG_CONTENT, TileHoloSign.writeLines(lines));
        preview();
        sign.showRawLinesForPreview();
    }

    private IWidget colorRow() {
        final IDrawable swatch = (context, x, y, width, height, theme) -> {
            GuiDraw.drawRect(x, y, width, height, BORDER_COLOR);
            GuiDraw.drawRect(
                x + 1,
                y + 1,
                width - 2,
                height - 2,
                parseColor(colorText) == null ? INVALID_COLOR : state.getInteger(TileHoloSign.TAG_COLOR));
        };
        final int labelWidth = HALF;
        return Flow.row()
            .size(LEFT_WIDTH, ROW)
            .childPadding(GAP)
            .child(
                Widgets.label(labelWidth, IKey.lang("powertoolclassic.sign.gui.color"))
                    .height(ROW))
            .child(
                new TextFieldWidget().setPattern(HEX_INPUT)
                    .setMaxLength(COLOR_LENGTH)
                    .autoUpdateOnChange(true)
                    .value(new StringValue.Dynamic(() -> colorText, this::onColorChanged))
                    .size(LEFT_WIDTH - labelWidth - SWATCH_WIDTH - GAP * 2, ROW))
            .child(
                swatch.asWidget()
                    .size(SWATCH_WIDTH, ROW));
    }

    private void onColorChanged(String text) {
        colorText = text;
        final Integer color = parseColor(text);
        if (color == null) return;
        state.setInteger(TileHoloSign.TAG_COLOR, color);
        preview();
    }

    private static Integer parseColor(String text) {
        if (!HEX_COLOR.matcher(text)
            .matches()) return null;
        final long value = Long.parseLong(text, 16);
        return text.length() == 6 ? (int) (value | 0xFF000000L) : (int) value;
    }

    private IWidget floatSlider(String name, String suffix, double min, double max, String tag,
        BooleanSupplier available) {
        return slider(name, suffix, min, max, DECIMAL_STEP, () -> state.getFloat(tag), value -> {
            state.setFloat(tag, (float) value);
            preview();
        }, available);
    }

    private IWidget offsetSlider(String name, String tag, BooleanSupplier available) {
        return floatSlider(name, "", -TileHoloSign.maxOffset(), TileHoloSign.maxOffset(), tag, available);
    }

    private void snapRotation() {
        state.setInteger(
            TileHoloSign.TAG_Y_ROTATE,
            PanelMount.snapRotation(state.getInteger(TileHoloSign.TAG_Y_ROTATE)));
    }

    private IWidget rotationSlider(String name, String tag, BooleanSupplier available) {
        return slider(
            name,
            PanelControls.DEGREE,
            -PanelPlacement.MAX_ROTATION,
            PanelPlacement.MAX_ROTATION,
            1,
            () -> state.getInteger(tag),
            value -> {
                state.setInteger(tag, (int) Math.round(value));
                if (PanelMount.isMounted(state.getByte(TileHoloSign.TAG_MOUNT_SIDE))) snapRotation();
                preview();
            },
            available);
    }

    private IWidget slider(String name, String suffix, double min, double max, double step, DoubleSupplier getter,
        DoubleConsumer setter, BooleanSupplier available) {
        return controls.slider(
            LEFT_WIDTH,
            StatCollector.translateToLocal("powertoolclassic.sign.gui." + name),
            suffix,
            min,
            max,
            step,
            getter,
            setter,
            available);
    }

    private IWidget toggle(String name, String tag, BooleanSupplier available) {
        return toggle(
            on -> StatCollector.translateToLocal("powertoolclassic.sign.gui." + name + (on ? ".on" : ".off")),
            tag,
            available);
    }

    private IWidget toggle(Function<Boolean, String> label, String tag, BooleanSupplier available) {
        return PanelControls.toggle(HALF, () -> label.apply(state.getBoolean(tag)), available, () -> {
            state.setBoolean(tag, !state.getBoolean(tag));
            preview();
        });
    }

    private String alignLabel() {
        return StatCollector.translateToLocal(
            "powertoolclassic.sign.gui.align." + TileHoloSign.Align.byIndex(state.getInteger(TileHoloSign.TAG_ALIGN))
                .name()
                .toLowerCase(Locale.ROOT));
    }

    private void preview() {
        sign.readEditTag(state, false);
    }

    private boolean isPresent(Minecraft mc) {
        return !sign.isInvalid() && mc.theWorld != null
            && mc.thePlayer != null
            && mc.theWorld.getTileEntity(sign.xCoord, sign.yCoord, sign.zCoord) == sign;
    }

    @Override
    public void update() {
        final Minecraft mc = Minecraft.getMinecraft();
        if (!isPresent(mc) || !EditPermission.isInRange(mc.thePlayer, sign)) ClientGUI.close();
    }

    @Override
    public void opened() {}

    @Override
    public void closed() {
        if (closed) return;
        closed = true;
        final Minecraft mc = Minecraft.getMinecraft();
        final boolean changed = !state.equals(original);
        final NBTTagCompound changes = TileHoloSign.changes(state, original);
        final boolean reachable = isPresent(mc) && EditPermission.isInRange(mc.thePlayer, sign);
        if (changed && reachable && TileHoloSign.canSave(state)) {
            sign.clientEditing = false;
            preview();
            PowerToolClassicNetwork.CHANNEL.sendToServer(new PacketUpdateSign(sign, changes));
            return;
        }
        sign.cancelClientEdit(original, originalShown);
        // A sign that is only out of sight, or got too much text, can be opened again; a broken one or one of another
        // world cannot.
        if (!changed || sign.isInvalid() || mc.thePlayer == null || sign.getWorldObj() != mc.theWorld) return;
        drafts(sign).put(keyOf(sign), changes);
        mc.thePlayer.addChatMessage(
            new ChatComponentTranslation(
                reachable ? "powertoolclassic.sign.too_large_kept" : "powertoolclassic.sign.draft_kept"));
    }
}
