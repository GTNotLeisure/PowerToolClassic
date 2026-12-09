package com.powertoolclassic.client.panel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

public class TextLinesTest {

    private static TextLines lines(int maxLines, int maxLength, String... text) {
        final TextLines lines = new TextLines(maxLines, maxLength);
        lines.setText(Arrays.asList(text));
        return lines;
    }

    @Test
    public void pasteMidLine() {
        final TextLines lines = lines(10, 50, "abcd");
        lines.moveCaret(0, 2, false);
        lines.insert("1\r\n2\n3");
        assertEquals(
            Arrays.asList("ab1", "2", "3cd"),
            lines.getLines(),
            "a multi-line paste splits the line at the caret");
        assertEquals(2, lines.getCaretLine(), "the caret ends on the last pasted line");
        assertEquals(1, lines.getCaretColumn(), "the caret ends after the last pasted text");
    }

    @Test
    public void pasteLineLimit() {
        final TextLines lines = lines(3, 50, "a", "b");
        lines.moveCaret(1, 1, false);
        lines.insert("1\n2\n3\n4");
        assertEquals(Arrays.asList("a", "b1", "2"), lines.getLines(), "pasted lines beyond the line limit are dropped");
    }

    @Test
    public void pasteLengthLimit() {
        final TextLines lines = lines(10, 5, "abcd");
        lines.moveCaret(0, 4, false);
        lines.insert("xyz");
        assertEquals("abcdx", lines.get(0), "a paste is cut to what still fits in the line");
        lines.insert("\n123456789");
        assertEquals("12345", lines.get(1), "each pasted line is cut to the line length");
    }

    @Test
    public void deleteAcrossLines() {
        final TextLines lines = lines(10, 50, "hello", "middle", "world");
        lines.moveCaret(2, 2, false);
        lines.moveCaret(0, 3, true);
        assertEquals("lo\nmiddle\nwo", lines.selectedText(), "selected text joins lines with newlines");
        assertTrue(lines.deleteSelection(), "a selection can be deleted");
        assertEquals(Arrays.asList("helrld"), lines.getLines(), "deleting the selection joins its ends");
        assertEquals(3, lines.getCaretColumn(), "the caret goes to the selection start");
        assertFalse(lines.hasSelection(), "nothing stays selected after deleting");
    }

    @Test
    public void joinTooLong() {
        final TextLines lines = lines(10, 6, "abcd", "efg");
        lines.moveCaret(1, 0, false);
        assertFalse(lines.backspace(), "backspace refuses to join lines past the length limit");
        assertEquals(2, lines.size(), "both lines stay");
        lines.moveCaret(0, 4, false);
        assertFalse(lines.deleteForward(), "delete refuses to join lines past the length limit");
        lines.setText(Arrays.asList("ab", "cd"));
        lines.moveCaret(1, 0, false);
        assertTrue(lines.backspace(), "backspace joins lines that fit");
        assertEquals(Arrays.asList("abcd"), lines.getLines(), "the joined line holds both parts");
    }

    @Test
    public void arrowCollapses() {
        final TextLines lines = lines(10, 50, "abcdef");
        lines.moveCaret(0, 4, false);
        lines.moveCaret(0, 1, true);
        lines.moveHorizontally(1, false);
        assertEquals(4, lines.getCaretColumn(), "right arrow without shift goes to the selection end");
        assertFalse(lines.hasSelection(), "the selection collapses");
        lines.moveHorizontally(1, false);
        lines.moveHorizontally(1, false);
        lines.moveHorizontally(1, false);
        assertEquals(6, lines.getCaretColumn(), "the caret stops at the end of the last line");
    }

    @Test
    public void typedFilters() {
        final TextLines lines = lines(10, 50, "");
        assertFalse(lines.typed("\u0007"), "control characters are not typed");
        assertTrue(lines.typed("你好"), "text from an input method is typed");
        assertEquals("你好", lines.get(0), "Chinese text is kept");
    }
}
