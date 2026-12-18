package com.powertoolclassic.client.mui;

import java.util.function.Supplier;

import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.widgets.ButtonWidget;
import com.cleanroommc.modularui.widgets.TextWidget;

// Plain buttons and labels in the sizes every screen of the mod uses.
public class Widgets {

    public static final int ROW_HEIGHT = 18, GAP = 4, LABEL_HEIGHT = 11;

    private Widgets() {}

    public static ButtonWidget<?> button(int width, Supplier<String> text, Runnable action) {
        return new ButtonWidget<>().size(width, ROW_HEIGHT)
            .overlay(IKey.dynamic(text))
            .onMousePressed(mouseButton -> {
                if (mouseButton != 0) return false;
                action.run();
                return true;
            });
    }

    public static TextWidget<?> label(int width, IKey key) {
        return key.asWidget()
            .size(width, LABEL_HEIGHT);
    }
}
