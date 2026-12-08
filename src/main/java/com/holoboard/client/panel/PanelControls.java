package com.holoboard.client.panel;

import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;
import java.util.regex.Pattern;

import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;

import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.drawable.GuiTextures;
import com.cleanroommc.modularui.value.DoubleValue;
import com.cleanroommc.modularui.value.StringValue;
import com.cleanroommc.modularui.widgets.ButtonWidget;
import com.cleanroommc.modularui.widgets.SliderWidget;
import com.cleanroommc.modularui.widgets.TextWidget;
import com.cleanroommc.modularui.widgets.layout.Flow;
import com.cleanroommc.modularui.widgets.textfield.TextFieldWidget;
import com.holoboard.panel.PanelPlacement;
import com.holoboard.panel.PlacementLimits;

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
    private static final Pattern NUMBER = Pattern.compile("[-+0-9.,]*");
    private static final int NUMBER_LENGTH = 9, COARSE_SCROLL = 10;
    private static final double OFFSET_STEP = 1 / PanelPlacement.OFFSET_STEPS_PER_BLOCK;

    private final List<SliderWidget> sliders = new ObjectArrayList<>();

    public boolean isDragging() {
        for (SliderWidget slider : sliders) {
            if (slider.isDragging()) return true;
        }
        return false;
    }

    public IWidget slider(int width, String label, String suffix, double min, double max, double step,
        DoubleSupplier getter, DoubleConsumer setter, BooleanSupplier available) {
        final int decimals = step >= 1 ? 0 : 2;
        final DoubleConsumer snapped = value -> {
            if (available.getAsBoolean()) setter.accept(snap(value, min, max, step));
        };
        final SliderWidget slider = new SliderWidget().bounds(min, max)
            .scrollValues(step, COARSE_SCROLL, 1, 1)
            .value(new DoubleValue.Dynamic(getter, snapped))
            .background(GuiTextures.MC_BUTTON_DISABLED)
            .overlay(
                IKey.dynamic(
                    () -> (available.getAsBoolean() ? "" : SLIDER_UNAVAILABLE) + label
                        + " "
                        + format(getter.getAsDouble(), decimals)
                        + suffix)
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

    public IWidget rotation(int width, PanelPlacement placement, int maxRotation, Runnable changed) {
        return slider(
            width,
            translate("holoboard.gui.rotation"),
            DEGREE,
            -maxRotation,
            maxRotation,
            1,
            () -> placement.rotation,
            value -> {
                placement.rotation = (int) Math.round(value);
                changed.run();
            },
            () -> placement.lockDirection);
    }

    public IWidget scale(int width, PanelPlacement placement, PlacementLimits limits, Runnable changed) {
        return slider(
            width,
            translate("holoboard.gui.scale"),
            "%",
            PanelPlacement.MIN_SCALE,
            PanelPlacement.maxScalePercent(limits),
            1,
            () -> placement.scale,
            value -> {
                placement.scale = (int) Math.round(value);
                changed.run();
            },
            () -> true);
    }

    public IWidget offsetX(int width, PanelPlacement placement, PlacementLimits limits, Runnable changed) {
        return offset(
            width,
            limits,
            "holoboard.gui.offset_x",
            placement::offsetXBlocks,
            steps -> placement.offsetX = steps,
            changed);
    }

    public IWidget offsetY(int width, PanelPlacement placement, PlacementLimits limits, Runnable changed) {
        return offset(
            width,
            limits,
            "holoboard.gui.offset_y",
            placement::offsetYBlocks,
            steps -> placement.offsetY = steps,
            changed);
    }

    public IWidget offsetZ(int width, PanelPlacement placement, PlacementLimits limits, Runnable changed) {
        return offset(
            width,
            limits,
            "holoboard.gui.offset_z",
            placement::offsetZBlocks,
            steps -> placement.offsetZ = steps,
            changed);
    }

    private IWidget offset(int width, PlacementLimits limits, String key, DoubleSupplier blocks, StepSetter setter,
        Runnable changed) {
        return slider(width, translate(key), "", -limits.maxOffset, limits.maxOffset, OFFSET_STEP, blocks, value -> {
            setter.set((int) Math.round(value * PanelPlacement.OFFSET_STEPS_PER_BLOCK));
            changed.run();
        }, () -> true);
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

    public static TextWidget<?> label(int width, IKey key) {
        return key.asWidget()
            .size(width, LABEL_HEIGHT);
    }

    public static String lockLabel(boolean locked) {
        return translate(locked ? "holoboard.gui.direction.locked" : "holoboard.gui.direction.follow");
    }

    public static String doubleSidedLabel(boolean doubleSided) {
        return translate(doubleSided ? "holoboard.gui.double_sided.on" : "holoboard.gui.double_sided.off");
    }

    public static String translate(String key) {
        return StatCollector.translateToLocal(key);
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
