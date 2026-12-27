package com.powertoolclassic.client.mui;

import java.util.List;
import java.util.function.Predicate;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiScreen;

import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;

import com.cleanroommc.modularui.ModularUI;
import com.cleanroommc.modularui.api.ITheme;
import com.cleanroommc.modularui.api.UpOrDown;
import com.cleanroommc.modularui.api.widget.IFocusedWidget;
import com.cleanroommc.modularui.api.widget.Interactable;
import com.cleanroommc.modularui.api.widget.ModernInteractable;
import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.drawable.Stencil;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.widget.Widget;

import it.unimi.dsi.fastutil.booleans.BooleanArrayList;
import me.eigenraven.lwjgl3ify.api.InputEvents;

public class MultiLineTextBox extends Widget<MultiLineTextBox>
    implements Interactable, IFocusedWidget, ModernInteractable {

    private static final int PADDING = 3, LINE_HEIGHT = 10, SCROLLBAR_WIDTH = 3, BLINK_TICKS = 6;
    private static final int TEXT_COLOR = 0xE0E0E0, INVALID_COLOR = 0xFF5555, NUMBER_COLOR = 0x707070;
    private static final int SELECTION_COLOR = 0x803366CC, CARET_COLOR = 0xFFE0E0E0;
    private static final int TRACK_COLOR = 0xFF303030, THUMB_COLOR = 0xFFA0A0A0;
    private static final int NEWLINE_MARK_WIDTH = 3;

    private final TextLines text;
    private final BooleanArrayList valid = new BooleanArrayList();
    private Predicate<String> lineCheck = line -> true;
    private Runnable onChange = () -> {};
    private int firstLine, scrollX, blink;
    private boolean selecting;

    public MultiLineTextBox(int maxLines, int maxLineLength) {
        this.text = new TextLines(maxLines, maxLineLength);
        valid.add(true);
    }

    public MultiLineTextBox text(List<String> lines) {
        text.setText(lines);
        firstLine = scrollX = 0;
        revalidate();
        return this;
    }

    public MultiLineTextBox lineCheck(Predicate<String> lineCheck) {
        this.lineCheck = lineCheck;
        revalidate();
        return this;
    }

    public MultiLineTextBox onChange(Runnable onChange) {
        this.onChange = onChange;
        return this;
    }

    public List<String> getLines() {
        return text.getLines();
    }

    public void insert(String inserted) {
        text.insert(inserted);
        changed();
    }

    @Override
    protected WidgetThemeEntry<?> getWidgetThemeInternal(ITheme theme) {
        return theme.getTextFieldTheme();
    }

    @Override
    public boolean isFocused() {
        return getContext().isFocused(this);
    }

    @Override
    public void onFocus(ModularGuiContext context) {
        blink = 0;
        if (ModularUI.Mods.LWJGL3IFY.isLoaded()) InputEvents.beginTextInput();
    }

    @Override
    public void onRemoveFocus(ModularGuiContext context) {
        selecting = false;
        text.setAnchor();
        if (ModularUI.Mods.LWJGL3IFY.isLoaded()) InputEvents.endTextInput();
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        blink = (blink + 1) % (BLINK_TICKS * 2);
    }

    @Override
    public Result onMousePressed(int mouseButton) {
        if (!isHovering()) return Result.IGNORE;
        if (mouseButton == 0) {
            moveCaretToMouse();
            if (!GuiScreen.isShiftKeyDown()) text.setAnchor();
            selecting = true;
        }
        return Result.SUCCESS;
    }

    @Override
    public void onMouseDrag(int mouseButton, long timeSinceClick) {
        if (selecting) moveCaretToMouse();
    }

    @Override
    public boolean onMouseRelease(int mouseButton) {
        selecting = false;
        return false;
    }

    @Override
    public boolean onMouseScroll(UpOrDown scrollDirection, int amount) {
        if (!isHovering()) return false;
        firstLine -= scrollDirection.modifier;
        clampScroll();
        return true;
    }

    @Override
    public Result onKeyPressed(char typedChar, int keyCode) {
        if (!isFocused()) return Result.IGNORE;
        blink = 0;
        final boolean shift = GuiScreen.isShiftKeyDown();
        if (isShortcut(keyCode) && handleShortcut(keyCode)) return Result.SUCCESS;
        final int line = text.getCaretLine(), column = text.getCaretColumn();
        switch (keyCode) {
            case Keyboard.KEY_ESCAPE -> {
                getContext().removeFocus();
                return Result.SUCCESS;
            }
            case Keyboard.KEY_TAB -> {
                return Result.IGNORE;
            }
            case Keyboard.KEY_RETURN, Keyboard.KEY_NUMPADENTER -> {
                text.insert("\n");
                changed();
            }
            case Keyboard.KEY_BACK -> {
                if (text.backspace()) changed();
            }
            case Keyboard.KEY_DELETE -> {
                if (text.deleteForward()) changed();
            }
            case Keyboard.KEY_LEFT -> move(() -> text.moveHorizontally(-1, shift));
            case Keyboard.KEY_RIGHT -> move(() -> text.moveHorizontally(1, shift));
            case Keyboard.KEY_UP -> move(() -> text.moveCaret(line - 1, column, shift));
            case Keyboard.KEY_DOWN -> move(() -> text.moveCaret(line + 1, column, shift));
            case Keyboard.KEY_PRIOR -> move(() -> text.moveCaret(line - visibleLines(), column, shift));
            case Keyboard.KEY_NEXT -> move(() -> text.moveCaret(line + visibleLines(), column, shift));
            case Keyboard.KEY_HOME -> move(() -> text.moveCaret(GuiScreen.isCtrlKeyDown() ? 0 : line, 0, shift));
            case Keyboard.KEY_END -> move(
                () -> text.moveCaret(GuiScreen.isCtrlKeyDown() ? text.size() - 1 : line, Integer.MAX_VALUE, shift));
            default -> {
                // With lwjgl3ify, typed text arrives through onTextInput instead.
                if (!ModularUI.Mods.LWJGL3IFY.isLoaded()) typed(String.valueOf(typedChar));
            }
        }
        return Result.SUCCESS;
    }

    // AltGr arrives as Ctrl+Alt, so a plain Ctrl check would eat characters on European layouts.
    private static boolean isShortcut(int keyCode) {
        return Interactable.isKeyComboCtrlA(keyCode) || Interactable.isKeyComboCtrlC(keyCode)
            || Interactable.isKeyComboCtrlX(keyCode)
            || Interactable.isKeyComboCtrlV(keyCode);
    }

    private boolean handleShortcut(int keyCode) {
        switch (keyCode) {
            case Keyboard.KEY_A -> text.selectAll();
            case Keyboard.KEY_C -> {
                if (text.hasSelection()) GuiScreen.setClipboardString(text.selectedText());
            }
            case Keyboard.KEY_X -> {
                if (!text.hasSelection()) return true;
                GuiScreen.setClipboardString(text.selectedText());
                text.deleteSelection();
                changed();
            }
            case Keyboard.KEY_V -> {
                text.insert(GuiScreen.getClipboardString());
                changed();
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    @Override
    public boolean onTextInput(InputEvents.TextEvent event) {
        if (!isFocused()) return false;
        blink = 0;
        typed(event.text);
        return true;
    }

    private void typed(String typed) {
        if (text.typed(typed)) changed();
    }

    private void move(Runnable movement) {
        movement.run();
        revealCaret();
    }

    private void moveCaretToMouse() {
        final int line = firstLine + (getContext().getMouseY() - PADDING) / LINE_HEIGHT;
        final int clampedLine = Math.max(0, Math.min(text.size() - 1, line));
        text.moveCaret(
            clampedLine,
            columnAt(text.get(clampedLine), getContext().getMouseX() - textLeft() + scrollX),
            true);
        revealCaret();
    }

    private static int columnAt(String line, int x) {
        final FontRenderer font = font();
        int low = 0, high = line.length();
        while (low < high) {
            final int middle = (low + high) >>> 1;
            final int left = rawWidth(font, line.substring(0, middle));
            final int right = rawWidth(font, line.substring(0, middle + 1));
            if (x < (left + right) / 2) {
                high = middle;
            } else {
                low = middle + 1;
            }
        }
        return low;
    }

    private void changed() {
        revalidate();
        revealCaret();
        onChange.run();
    }

    private void revalidate() {
        valid.clear();
        for (String line : text.getLines()) valid.add(line.isEmpty() || lineCheck.test(line));
    }

    private void revealCaret() {
        final int visible = visibleLines(), caretLine = text.getCaretLine();
        if (caretLine < firstLine) firstLine = caretLine;
        if (caretLine >= firstLine + visible) firstLine = caretLine - visible + 1;
        clampScroll();
        final int caretX = rawWidth(
            font(),
            text.get(caretLine)
                .substring(0, text.getCaretColumn()));
        final int width = textWidth();
        if (caretX - scrollX > width - 2) scrollX = caretX - width + 2;
        if (caretX < scrollX) scrollX = caretX;
    }

    private void clampScroll() {
        firstLine = Math.max(0, Math.min(firstLine, text.size() - visibleLines()));
    }

    private int visibleLines() {
        return Math.max(1, (getArea().h() - PADDING * 2) / LINE_HEIGHT);
    }

    private int gutterWidth() {
        return font().getStringWidth(String.valueOf(text.getMaxLines())) + 4;
    }

    private int textLeft() {
        return PADDING + gutterWidth();
    }

    private int textWidth() {
        return Math.max(1, getArea().w() - textLeft() - PADDING - SCROLLBAR_WIDTH);
    }

    private static FontRenderer font() {
        return Minecraft.getMinecraft().fontRenderer;
    }

    // Effect markup being typed must stay visible text, so it is drawn and measured in pieces; see TextEffectMarkup.
    private static int rawWidth(FontRenderer font, String text) {
        int width = 0, start = 0;
        for (int end = TextEffectMarkup.nextPieceEnd(text, 0); start
            < text.length(); start = end, end = TextEffectMarkup.nextPieceEnd(text, end)) {
            width += font.getStringWidth(text.substring(start, end));
        }
        return width;
    }

    private static void drawRaw(FontRenderer font, String text, int x, int y, int color) {
        int left = x, start = 0;
        for (int end = TextEffectMarkup.nextPieceEnd(text, 0); start
            < text.length(); start = end, end = TextEffectMarkup.nextPieceEnd(text, end)) {
            final String piece = text.substring(start, end);
            font.drawString(piece, left, y, color);
            left += font.getStringWidth(piece);
        }
    }

    @Override
    public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetTheme) {
        final FontRenderer font = font();
        final int width = getArea().w(), height = getArea().h();
        final int visible = visibleLines(), left = textLeft();
        clampScroll();
        Stencil.apply(1, 1, width - 2, height - 2, context);
        for (int i = 0; i < visible && firstLine + i < text.size(); i++) {
            final String number = String.valueOf(firstLine + i + 1);
            font.drawString(
                number,
                left - 4 - font.getStringWidth(number),
                PADDING + i * LINE_HEIGHT + 1,
                NUMBER_COLOR);
        }
        Stencil.apply(left, 1, textWidth(), height - 2, context);
        for (int i = 0; i < visible && firstLine + i < text.size(); i++) {
            final int index = firstLine + i, y = PADDING + i * LINE_HEIGHT;
            drawSelection(font, index, left - scrollX, y);
            drawRaw(font, text.get(index), left - scrollX, y + 1, valid.getBoolean(index) ? TEXT_COLOR : INVALID_COLOR);
        }
        final int caretLine = text.getCaretLine();
        if (isFocused() && blink < BLINK_TICKS && caretLine >= firstLine && caretLine < firstLine + visible) {
            final int x = left - scrollX
                + rawWidth(
                    font,
                    text.get(caretLine)
                        .substring(0, text.getCaretColumn()));
            GuiDraw.drawRect(x, PADDING + (caretLine - firstLine) * LINE_HEIGHT, 1, LINE_HEIGHT, CARET_COLOR);
        }
        Stencil.remove();
        Stencil.remove();
        drawScrollbar(width, height, visible);
        GL11.glColor4f(1, 1, 1, 1);
    }

    private void drawSelection(FontRenderer font, int index, int x, int y) {
        if (!text.hasSelection()) return;
        final int startLine = text.getSelectionStartLine(), endLine = text.getSelectionEndLine();
        if (index < startLine || index > endLine) return;
        final String line = text.get(index);
        final int from = index == startLine ? text.getSelectionStartColumn() : 0;
        final int to = index == endLine ? text.getSelectionEndColumn() : line.length();
        final int x0 = x + rawWidth(font, line.substring(0, from));
        final int x1 = x + rawWidth(font, line.substring(0, to)) + (index == endLine ? 0 : NEWLINE_MARK_WIDTH);
        GuiDraw.drawRect(x0, y, x1 - x0, LINE_HEIGHT, SELECTION_COLOR);
    }

    private void drawScrollbar(int width, int height, int visible) {
        final int count = text.size();
        if (count <= visible) return;
        final int x = width - PADDING - SCROLLBAR_WIDTH + 1, top = PADDING, trackHeight = height - PADDING * 2;
        final int thumbHeight = Math.max(SCROLLBAR_WIDTH, trackHeight * visible / count);
        final int thumbTop = top + (trackHeight - thumbHeight) * firstLine / (count - visible);
        GuiDraw.drawRect(x, top, SCROLLBAR_WIDTH, trackHeight, TRACK_COLOR);
        GuiDraw.drawRect(x, thumbTop, SCROLLBAR_WIDTH, thumbHeight, THUMB_COLOR);
    }
}
