package com.powertoolclassic.client.panel;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import java.util.regex.Pattern;

import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;

import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.drawable.UITexture;
import com.cleanroommc.modularui.value.DoubleValue;
import com.cleanroommc.modularui.value.StringValue;
import com.cleanroommc.modularui.widgets.ButtonWidget;
import com.cleanroommc.modularui.widgets.SliderWidget;
import com.cleanroommc.modularui.widgets.TextWidget;
import com.cleanroommc.modularui.widgets.layout.Flow;
import com.cleanroommc.modularui.widgets.textfield.TextFieldWidget;
import com.powertoolclassic.panel.PanelMount;
import com.powertoolclassic.panel.PanelPlacement;
import com.powertoolclassic.panel.PlacementLimits;
import com.powertoolclassic.panel.ScreenPlacement;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;

@SideOnly(Side.CLIENT)
public class PanelControls {

    public static final String DEGREE = String.valueOf((char) 0xB0);
    public static final int ROW_HEIGHT = 18, GAP = 4, FIELD_WIDTH = 42, LABEL_HEIGHT = 11;

    private static final String UNAVAILABLE = EnumChatFormatting.DARK_GRAY.toString();
    private static final String SLIDER_UNAVAILABLE = EnumChatFormatting.GRAY.toString();
    private static final int SLIDER_TEXT = 0xFFE0E0E0;
    // The track of vanilla option sliders; resource packs draw it as one whole bar, so it must not be tiled.
    private static final UITexture SLIDER_TRACK = UITexture.builder()
        .location("minecraft", "gui/widgets")
        .imageSize(256, 256)
        .subAreaXYWH(0, 46, 200, 20)
        .adaptable(2)
        .build();
    private static final Pattern NUMBER = Pattern.compile("[-+0-9.,]*");
    private static final int NUMBER_LENGTH = 9, COARSE_SCROLL = 10;
    private static final int DEFAULT_MOUNT_SIDE = 1;
    private static final double OFFSET_STEP = 1 / PanelPlacement.OFFSET_STEPS_PER_BLOCK;
    private static final DecimalFormat BLOCKS = new DecimalFormat(
        "0.##",
        DecimalFormatSymbols.getInstance(Locale.ROOT));

    private final List<SliderWidget> sliders = new ObjectArrayList<>();

    public boolean isDragging() {
        for (SliderWidget slider : sliders) {
            if (slider.isDragging()) return true;
        }
        return false;
    }

    public IWidget slider(int width, String label, String suffix, double min, double max, double step,
        DoubleSupplier getter, DoubleConsumer setter, BooleanSupplier available) {
        final int decimals = decimals(step);
        return slider(
            width,
            () -> label + " " + format(getter.getAsDouble(), decimals) + suffix,
            min,
            max,
            step,
            getter,
            setter,
            available);
    }

    public IWidget slider(int width, Supplier<String> caption, double min, double max, double step,
        DoubleSupplier getter, DoubleConsumer setter, BooleanSupplier available) {
        final int decimals = decimals(step);
        final DoubleConsumer snapped = value -> {
            if (available.getAsBoolean()) setter.accept(snap(value, min, max, step));
        };
        final SliderWidget slider = new SliderWidget().bounds(min, max)
            .scrollValues(step, COARSE_SCROLL, 1, 1)
            .value(new DoubleValue.Dynamic(getter, snapped))
            .background(SLIDER_TRACK)
            .overlay(
                IKey.dynamic(() -> (available.getAsBoolean() ? "" : SLIDER_UNAVAILABLE) + caption.get())
                    .color(SLIDER_TEXT)
                    .shadow(true))
            .size(width - FIELD_WIDTH - GAP, ROW_HEIGHT);
        sliders.add(slider);
        final TextFieldWidget field = new TextFieldWidget().setPattern(NUMBER)
            .setMaxLength(NUMBER_LENGTH)
            .value(new StringValue.Dynamic(() -> format(getter.getAsDouble(), decimals), text -> {
                final Double value = parse(text);
                if (value != null) snapped.accept(value);
            }))
            .size(FIELD_WIDTH, ROW_HEIGHT);
        return Flow.row()
            .size(width, ROW_HEIGHT)
            .childPadding(GAP)
            .child(slider)
            .child(field);
    }

    public List<IWidget> placementRows(int width, PanelPlacement placement, PlacementLimits limits, Runnable changed) {
        final BooleanSupplier floating = () -> !placement.isMounted();
        final List<IWidget> rows = new ObjectArrayList<>();
        rows.add(mount(width, placement, changed));
        rows.add(rotation(width, placement, changed));
        rows.add(scale(width, placement, limits, changed));
        rows.add(
            offset(
                width,
                limits,
                "powertoolclassic.gui.offset_x",
                placement::offsetXBlocks,
                steps -> placement.offsetX = steps,
                placement::isAdjustable,
                changed));
        rows.add(
            offset(
                width,
                limits,
                "powertoolclassic.gui.offset_y",
                placement::offsetYBlocks,
                steps -> placement.offsetY = steps,
                placement::isAdjustable,
                changed));
        rows.add(
            offset(
                width,
                limits,
                "powertoolclassic.gui.offset_z",
                placement::offsetZBlocks,
                steps -> placement.offsetZ = steps,
                placement::isAdjustable,
                changed));
        rows.add(pair(width, toggle(half(width), () -> lockLabel(placement.lockDirection), floating, () -> {
            placement.lockDirection = !placement.lockDirection;
            changed.run();
        }),
            toggle(
                half(width),
                () -> doubleSidedLabel(placement.doubleSided),
                () -> placement.lockDirection && !placement.isMounted(),
                () -> {
                    placement.doubleSided = !placement.doubleSided;
                    changed.run();
                })));
        return rows;
    }

    private IWidget rotation(int width, PanelPlacement placement, Runnable changed) {
        return slider(
            width,
            translate("powertoolclassic.gui.rotation"),
            DEGREE,
            -PanelPlacement.MAX_ROTATION,
            PanelPlacement.MAX_ROTATION,
            1,
            () -> placement.rotation,
            value -> {
                final int degrees = (int) Math.round(value);
                placement.rotation = placement.isAdjustable() ? degrees : PanelMount.snapRotation(degrees);
                changed.run();
            },
            () -> placement.lockDirection || placement.isMounted());
    }

    private IWidget scale(int width, PanelPlacement placement, PlacementLimits limits, Runnable changed) {
        return slider(
            width,
            translate("powertoolclassic.gui.scale"),
            "%",
            PanelPlacement.MIN_SCALE,
            PanelPlacement.maxScalePercent(limits),
            1,
            () -> placement.scale,
            value -> {
                placement.scale = (int) Math.round(value);
                changed.run();
            },
            placement::isAdjustable);
    }

    private IWidget offset(int width, PlacementLimits limits, String key, DoubleSupplier blocks, StepSetter setter,
        BooleanSupplier available, Runnable changed) {
        return slider(width, translate(key), "", -limits.maxOffset, limits.maxOffset, OFFSET_STEP, blocks, value -> {
            setter.set((int) Math.round(value * PanelPlacement.OFFSET_STEPS_PER_BLOCK));
            changed.run();
        }, available);
    }

    public List<IWidget> screenRows(int width, ScreenPlacement screen, Runnable changed) {
        final List<IWidget> rows = new ObjectArrayList<>();
        rows.add(
            toggle(
                width,
                () -> StatCollector.translateToLocalFormatted(
                    "powertoolclassic.gui.size",
                    translate(
                        screen.hugsContent() ? "powertoolclassic.gui.size.auto" : "powertoolclassic.gui.size.fixed")),
                screen::isMounted,
                () -> {
                    screen.sizeMode = screen.hugsContent() ? ScreenPlacement.SIZE_FIXED : ScreenPlacement.SIZE_AUTO;
                    changed.run();
                }));
        rows.add(
            mountSize(
                width,
                screen,
                "powertoolclassic.gui.mount_width",
                () -> screen.mountWidth,
                v -> screen.mountWidth = v,
                changed));
        rows.add(
            mountSize(
                width,
                screen,
                "powertoolclassic.gui.mount_height",
                () -> screen.mountHeight,
                v -> screen.mountHeight = v,
                changed));
        rows.add(
            slider(
                width,
                () -> StatCollector
                    .translateToLocalFormatted("powertoolclassic.gui.background_opacity", screen.backgroundOpacity),
                0,
                ScreenPlacement.MAX_OPACITY,
                1,
                () -> screen.backgroundOpacity,
                value -> {
                    screen.backgroundOpacity = (int) Math.round(value);
                    changed.run();
                },
                () -> true));
        return rows;
    }

    private IWidget mountSize(int width, ScreenPlacement screen, String key, IntSupplier getter, IntConsumer setter,
        Runnable changed) {
        return slider(
            width,
            () -> StatCollector.translateToLocalFormatted(
                key,
                getter.getAsInt(),
                BLOCKS.format(getter.getAsInt() / (double) ScreenPlacement.MOUNT_PIXELS_PER_BLOCK)),
            ScreenPlacement.MIN_MOUNT_PIXELS,
            ScreenPlacement.MAX_MOUNT_PIXELS,
            1,
            getter::getAsInt,
            value -> {
                setter.accept((int) Math.round(value));
                changed.run();
            },
            () -> screen.isMounted() && !screen.hugsContent());
    }

    private interface StepSetter {

        void set(int steps);
    }

    public static ButtonWidget<?> button(int width, Supplier<String> text, Runnable action) {
        return new ButtonWidget<>().size(width, ROW_HEIGHT)
            .overlay(IKey.dynamic(text))
            .onMousePressed(mouseButton -> {
                if (mouseButton != 0) return false;
                action.run();
                return true;
            });
    }

    public static ButtonWidget<?> toggle(int width, Supplier<String> text, BooleanSupplier available, Runnable action) {
        return button(
            width,
            () -> (available.getAsBoolean() ? "" : UNAVAILABLE) + text.get(),
            () -> { if (available.getAsBoolean()) action.run(); });
    }

    public static int half(int width) {
        return (width - GAP) / 2;
    }

    public static IWidget pair(int width, IWidget left, IWidget right) {
        return Flow.row()
            .size(width, ROW_HEIGHT)
            .childPadding(GAP)
            .child(left)
            .child(right);
    }

    public static IWidget mount(int width, IntSupplier side, IntConsumer setSide, Runnable changed) {
        return pair(width, toggle(half(width), () -> mountLabel(side.getAsInt()), () -> true, () -> {
            setSide.accept(PanelMount.isMounted(side.getAsInt()) ? PanelMount.FLOATING : DEFAULT_MOUNT_SIDE);
            changed.run();
        }), toggle(half(width), () -> sideLabel(side.getAsInt()), () -> PanelMount.isMounted(side.getAsInt()), () -> {
            setSide.accept(PanelMount.nextSide(side.getAsInt()));
            changed.run();
        }));
    }

    private static IWidget mount(int width, PanelPlacement placement, Runnable changed) {
        return mount(width, () -> placement.mountSide, side -> {
            placement.mountSide = side;
            if (!placement.isAdjustable()) placement.rotation = PanelMount.snapRotation(placement.rotation);
        }, changed);
    }

    private static String mountLabel(int side) {
        return translate(
            PanelMount.isMounted(side) ? "powertoolclassic.gui.mount.mounted" : "powertoolclassic.gui.mount.floating");
    }

    private static String sideLabel(int side) {
        final String sideName = PanelMount.isMounted(side) ? translate("powertoolclassic.gui.mount.side." + side) : "-";
        return StatCollector.translateToLocalFormatted("powertoolclassic.gui.mount.side", sideName);
    }

    public static TextWidget<?> label(int width, IKey key) {
        return key.asWidget()
            .size(width, LABEL_HEIGHT);
    }

    private static String lockLabel(boolean locked) {
        return translate(locked ? "powertoolclassic.gui.direction.locked" : "powertoolclassic.gui.direction.follow");
    }

    private static String doubleSidedLabel(boolean doubleSided) {
        return translate(
            doubleSided ? "powertoolclassic.gui.double_sided.on" : "powertoolclassic.gui.double_sided.off");
    }

    public static String translate(String key) {
        return StatCollector.translateToLocal(key);
    }

    private static int decimals(double step) {
        return step >= 1 ? 0 : 2;
    }

    public static double snap(double value, double min, double max, double step) {
        final double snapped = Math.round(value / step) * step;
        return Math.max(min, Math.min(max, snapped));
    }

    public static String format(double value, int decimals) {
        if (decimals == 0) return String.valueOf(Math.round(value));
        return String.format(Locale.ROOT, "%." + decimals + "f", value);
    }

    public static Double parse(String text) {
        try {
            return Double.parseDouble(
                text.replace(',', '.')
                    .trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
