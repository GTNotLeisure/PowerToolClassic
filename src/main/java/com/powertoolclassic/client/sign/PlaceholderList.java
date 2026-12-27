package com.powertoolclassic.client.sign;

import java.util.function.Consumer;

import net.minecraft.client.Minecraft;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;

import com.cleanroommc.modularui.api.IPanelHandler;
import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.widgets.ButtonWidget;
import com.cleanroommc.modularui.widgets.ListWidget;
import com.powertoolclassic.client.mui.Widgets;
import com.powertoolclassic.sign.SignPlaceholder;
import com.powertoolclassic.sign.SignPlaceholder.Argument;

// The list of placeholders beside a sign editor; a click puts one into the text.
public class PlaceholderList {

    private static final int WIDTH = 214, PADDING = 7, SCROLLBAR = 6;
    private static final int ROW_WIDTH = WIDTH - PADDING * 2 - SCROLLBAR, ROW_HEIGHT = 32, TEXT_PADDING = 4;
    private static final String KEY = "powertoolclassic.sign.placeholder.";

    private PlaceholderList() {}

    public static IWidget button(ModularPanel editor, int width, Consumer<String> insert) {
        final IPanelHandler list = IPanelHandler.simple(editor, (parent, player) -> build(parent, insert), true);
        return Widgets.button(
            width,
            () -> StatCollector.translateToLocal("powertoolclassic.sign.gui.placeholders"),
            list::togglePanel);
    }

    private static ModularPanel build(ModularPanel editor, Consumer<String> insert) {
        // Not expanded() in a column: that shrinks to one row when the editor is laid out again.
        final ListWidget<IWidget, ?> rows = new ListWidget<>().left(PADDING)
            .right(PADDING)
            .top(PADDING + Widgets.ROW_HEIGHT)
            .bottom(PADDING);
        for (SignPlaceholder placeholder : SignPlaceholder.values()) rows.child(row(placeholder, insert));
        return new ModularPanel("powertoolclassic_sign_placeholders").relative(editor)
            .left(0)
            .top(0)
            .bottom(0)
            .width(WIDTH)
            .child(
                Widgets.label(ROW_WIDTH, IKey.lang("powertoolclassic.sign.gui.placeholders.hint"))
                    .pos(PADDING, PADDING))
            .child(rows)
            .child(ButtonWidget.panelCloseButton());
    }

    private static IWidget row(SignPlaceholder placeholder, Consumer<String> insert) {
        final String written = written(placeholder);
        return new ButtonWidget<>().size(ROW_WIDTH, ROW_HEIGHT)
            .overlay(
                IKey.str(
                    EnumChatFormatting.YELLOW + written
                        + "\n"
                        + EnumChatFormatting.WHITE
                        + StatCollector.translateToLocal(KEY + placeholder.written))
                    .alignment(Alignment.CenterLeft)
                    .asIcon()
                    .marginLeft(TEXT_PADDING)
                    .marginRight(TEXT_PADDING))
            .onMousePressed(mouseButton -> {
                if (mouseButton != 0) return false;
                insert.accept(written);
                return true;
            });
    }

    private static String written(SignPlaceholder placeholder) {
        if (placeholder.argument == Argument.NONE) return "{" + placeholder.written + "}";
        final String argument = placeholder.argument == Argument.PLAYER_NAME
            ? Minecraft.getMinecraft().thePlayer.getCommandSenderName()
            : StatCollector.translateToLocal(KEY + placeholder.written + ".argument");
        return "{" + placeholder.written + SignPlaceholder.SEPARATOR + argument + "}";
    }
}
