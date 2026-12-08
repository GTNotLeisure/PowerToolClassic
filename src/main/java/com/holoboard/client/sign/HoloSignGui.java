/*
 * Adapted from PowerTool's BaseHolographicSignEditingScreen and its common, link and raw JSON subclasses
 * (TeaCon, GPL-3.0), modified for Minecraft 1.7.10 starting 2026-12-08.
 */
package com.holoboard.client.sign;

import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.regex.Pattern;

import net.minecraft.client.Minecraft;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.util.StatCollector;
import net.minecraftforge.common.util.Constants;

import com.cleanroommc.modularui.api.drawable.IDrawable;
import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.factory.ClientGUI;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.value.StringValue;
import com.cleanroommc.modularui.widgets.layout.Flow;
import com.cleanroommc.modularui.widgets.textfield.TextFieldWidget;
import com.holoboard.client.panel.EditorScreen;
import com.holoboard.client.panel.MultiLineTextBox;
import com.holoboard.client.panel.PanelControls;
import com.holoboard.network.HoloBoardNetwork;
import com.holoboard.sign.HoloSigns;
import com.holoboard.sign.PacketUpdateSign;
import com.holoboard.sign.TileHoloSign;
import com.holoboard.sign.TileHoloSignJson;
import com.holoboard.sign.TileHoloSignLink;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;

@SideOnly(Side.CLIENT)
public class HoloSignGui implements EditorScreen.Listener {

    private static final int LEFT_WIDTH = 200, RIGHT_WIDTH = 216, COLUMN_GAP = 10, PADDING = 7;
    private static final int ROW = PanelControls.ROW_HEIGHT, GAP = PanelControls.GAP;
    private static final int HALF = (LEFT_WIDTH - GAP) / 2;
    private static final int LEFT_ROWS = 11, COLUMN_HEIGHT = LEFT_ROWS * ROW + (LEFT_ROWS - 1) * GAP;
    private static final int WIDTH = LEFT_WIDTH + COLUMN_GAP + RIGHT_WIDTH + PADDING * 2;
    private static final int BORDER_COLOR = 0xFF606060, INVALID_COLOR = 0xFFFF5555;
    private static final int SWATCH_WIDTH = 16, COLOR_LENGTH = 8;
    private static final double DECIMAL_STEP = 0.01;
    private static final Pattern HEX_COLOR = Pattern.compile("[0-9a-fA-F]{6}|[0-9a-fA-F]{8}");
    private static final Pattern HEX_INPUT = Pattern.compile("[0-9a-fA-F]*");

    private final TileHoloSign sign;
    private final NBTTagCompound state;
    private final PanelControls controls = new PanelControls();
    private String colorText;
    private boolean closed;

    private HoloSignGui(TileHoloSign sign) {
        this.sign = sign;
        this.state = sign.writeEditTag();
        this.colorText = String.format(Locale.ROOT, "%08X", state.getInteger(TileHoloSign.TAG_COLOR));
    }

    public static void open(TileHoloSign sign) {
        final HoloSignGui gui = new HoloSignGui(sign);
        sign.clientEditing = true;
        EditorScreen.open(gui.buildPanel(), gui);
    }

    private ModularPanel buildPanel() {
        return new ModularPanel("holoboard_holo_sign").width(WIDTH)
            .coverChildrenHeight()
            .padding(PADDING)
            .child(
                Flow.column()
                    .widthRel(1f)
                    .coverChildrenHeight()
                    .crossAxisAlignment(Alignment.CrossAxis.START)
                    .childPadding(GAP)
                    .child(
                        PanelControls.label(
                            WIDTH - PADDING * 2,
                            IKey.lang("holoboard.sign.gui.title." + sign.getType().registryName)))
                    .child(
                        Flow.row()
                            .coverChildren()
                            .crossAxisAlignment(Alignment.CrossAxis.START)
                            .childPadding(COLUMN_GAP)
                            .child(styleColumn())
                            .child(contentColumn())));
    }

    private IWidget styleColumn() {
        final BooleanSupplier locked = () -> state.getBoolean(TileHoloSign.TAG_LOCK);
        return Flow.column()
            .size(LEFT_WIDTH, COLUMN_HEIGHT)
            .childPadding(GAP)
            .child(floatSlider("scale", "", 0, TileHoloSign.maxScale(), TileHoloSign.TAG_SCALE, () -> true))
            .child(intSlider("x_rotation", TileHoloSign.TAG_X_ROTATE, locked))
            .child(intSlider("y_rotation", TileHoloSign.TAG_Y_ROTATE, locked))
            .child(offsetSlider("x_offset", TileHoloSign.TAG_X_OFFSET))
            .child(offsetSlider("y_offset", TileHoloSign.TAG_Y_OFFSET))
            .child(offsetSlider("z_offset", TileHoloSign.TAG_Z_OFFSET))
            .child(pair(PanelControls.button(HALF, this::alignLabel, () -> {
                state.setInteger(
                    TileHoloSign.TAG_ALIGN,
                    TileHoloSign.Align.byIndex(state.getInteger(TileHoloSign.TAG_ALIGN))
                        .next()
                        .ordinal());
                preview();
            }), toggle("shadow", TileHoloSign.TAG_SHADOW, () -> true)))
            .child(
                pair(
                    toggle("background", TileHoloSign.TAG_BACKGROUND, () -> true),
                    toggle("lock", TileHoloSign.TAG_LOCK, () -> true)))
            .child(
                pair(
                    toggle("bidirectional", TileHoloSign.TAG_BIDIRECTIONAL, locked),
                    toggle("lit", TileHoloSign.TAG_LIT, () -> true)))
            .child(colorRow())
            .child(
                PanelControls.button(LEFT_WIDTH, () -> StatCollector.translateToLocal("gui.done"), ClientGUI::close));
    }

    private IWidget contentColumn() {
        final Flow column = Flow.column()
            .size(RIGHT_WIDTH, COLUMN_HEIGHT)
            .crossAxisAlignment(Alignment.CrossAxis.START)
            .childPadding(GAP);
        if (sign instanceof TileHoloSignLink) {
            return column.child(PanelControls.label(RIGHT_WIDTH, IKey.lang("holoboard.sign.gui.link_text")))
                .child(linkField(TileHoloSignLink.TAG_TEXT, HoloSigns.maxLineLength).size(RIGHT_WIDTH, ROW))
                .child(PanelControls.label(RIGHT_WIDTH, IKey.lang("holoboard.sign.gui.link_url")))
                .child(linkField(TileHoloSignLink.TAG_URL, TileHoloSignLink.MAX_URL_LENGTH).size(RIGHT_WIDTH, ROW));
        }
        final boolean json = sign instanceof TileHoloSignJson;
        final MultiLineTextBox box = new MultiLineTextBox(
            HoloSigns.maxLines,
            json ? TileHoloSignJson.MAX_JSON_LINE_LENGTH : HoloSigns.maxLineLength).text(storedLines());
        if (json) box.lineCheck(line -> TileHoloSignJson.tryParse(line) != null);
        box.onChange(() -> saveLines(box.getLines()));
        return column
            .child(
                PanelControls
                    .label(RIGHT_WIDTH, IKey.lang(json ? "holoboard.sign.gui.json_lines" : "holoboard.sign.gui.lines")))
            .child(
                box.width(RIGHT_WIDTH)
                    .expanded())
            .child(
                IKey.lang("holoboard.sign.gui.placeholders")
                    .asWidget()
                    .width(RIGHT_WIDTH)
                    .alignment(Alignment.CenterLeft));
    }

    private TextFieldWidget linkField(String tag, int maxLength) {
        return new TextFieldWidget().setMaxLength(maxLength)
            .autoUpdateOnChange(true)
            .value(new StringValue.Dynamic(() -> state.getString(tag), text -> {
                state.setString(tag, text);
                preview();
            }));
    }

    private List<String> storedLines() {
        final NBTTagList stored = state.getTagList(TileHoloSign.TAG_CONTENT, Constants.NBT.TAG_STRING);
        final List<String> lines = new ObjectArrayList<>();
        for (int i = 0; i < stored.tagCount(); i++) lines.add(stored.getStringTagAt(i));
        return lines;
    }

    private void saveLines(List<String> lines) {
        int count = lines.size();
        while (count > 0 && lines.get(count - 1)
            .isEmpty()) count--;
        final NBTTagList list = new NBTTagList();
        for (int i = 0; i < count; i++) list.appendTag(new NBTTagString(lines.get(i)));
        state.setTag(TileHoloSign.TAG_CONTENT, list);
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
                PanelControls.label(labelWidth, IKey.lang("holoboard.sign.gui.color"))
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

    private IWidget offsetSlider(String name, String tag) {
        return floatSlider(name, "", -TileHoloSign.maxOffset(), TileHoloSign.maxOffset(), tag, () -> true);
    }

    private IWidget intSlider(String name, String tag, BooleanSupplier available) {
        return slider(name, PanelControls.DEGREE, -180, 180, 1, () -> state.getInteger(tag), value -> {
            state.setInteger(tag, (int) Math.round(value));
            preview();
        }, available);
    }

    private IWidget slider(String name, String suffix, double min, double max, double step, DoubleSupplier getter,
        DoubleConsumer setter, BooleanSupplier available) {
        return controls.slider(
            LEFT_WIDTH,
            StatCollector.translateToLocal("holoboard.sign.gui." + name),
            suffix,
            min,
            max,
            step,
            getter,
            setter,
            available);
    }

    private static IWidget pair(IWidget left, IWidget right) {
        return Flow.row()
            .size(LEFT_WIDTH, ROW)
            .childPadding(GAP)
            .child(left)
            .child(right);
    }

    private IWidget toggle(String name, String tag, BooleanSupplier available) {
        return PanelControls.toggle(
            HALF,
            () -> StatCollector
                .translateToLocal("holoboard.sign.gui." + name + (state.getBoolean(tag) ? ".on" : ".off")),
            available,
            () -> {
                state.setBoolean(tag, !state.getBoolean(tag));
                preview();
            });
    }

    private String alignLabel() {
        return StatCollector.translateToLocal(
            "holoboard.sign.gui.align." + TileHoloSign.Align.byIndex(state.getInteger(TileHoloSign.TAG_ALIGN))
                .name()
                .toLowerCase(Locale.ROOT));
    }

    private void preview() {
        sign.readEditTag(state, false);
    }

    @Override
    public void update() {
        final Minecraft mc = Minecraft.getMinecraft();
        if (sign.isInvalid() || mc.theWorld == null
            || mc.theWorld.getTileEntity(sign.xCoord, sign.yCoord, sign.zCoord) != sign) {
            closed = true;
            sign.clientEditing = false;
            ClientGUI.close();
        }
    }

    @Override
    public void opened() {}

    @Override
    public void closed() {
        sign.clientEditing = false;
        if (closed) return;
        closed = true;
        preview();
        HoloBoardNetwork.CHANNEL.sendToServer(new PacketUpdateSign(sign, state));
    }
}
