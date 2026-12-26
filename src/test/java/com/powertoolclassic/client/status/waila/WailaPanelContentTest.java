package com.powertoolclassic.client.status.waila;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.powertoolclassic.client.status.waila.WailaPanelContent.Layout;

public class WailaPanelContentTest {

    private static final int LINE = 10, TEXT_WIDTH = 100;

    @Test
    public void matchesWailaPadding() {
        assertEquals(new Layout(130, 25, 24, 8, 4), Layout.of(TEXT_WIDTH, LINE, true), "one line with an icon");
        assertEquals(new Layout(130, 49, 24, 5, 16), Layout.of(TEXT_WIDTH, 4 * LINE, true), "four lines with an icon");
        assertEquals(new Layout(114, 19, 6, 5, 1), Layout.of(TEXT_WIDTH, LINE, false), "one line without an icon");
        assertEquals(new Layout(114, 49, 6, 5, 16), Layout.of(TEXT_WIDTH, 4 * LINE, false), "four lines, no icon");
    }

    @Test
    public void iconStaysClearOfTextAndFrame() {
        for (int lines = 1; lines <= 20; lines++) {
            final Layout layout = Layout.of(TEXT_WIDTH, lines * LINE, true);
            final int iconRight = Layout.ICON_LEFT + Layout.ICON_SIZE;
            assertTrue(layout.textLeft() - iconRight >= 3, "gap between icon and text at " + lines + " lines");
            assertTrue(layout.iconTop() >= 4, "gap above the icon at " + lines + " lines");
            final int iconBottom = layout.iconTop() + Layout.ICON_SIZE;
            assertTrue(layout.height() - iconBottom >= 4, "gap below the icon at " + lines + " lines");
        }
    }

    @Test
    public void textStaysClearOfFrame() {
        for (boolean hasIcon : new boolean[] { true, false }) {
            for (int lines = 1; lines <= 20; lines++) {
                final Layout layout = Layout.of(TEXT_WIDTH, lines * LINE, hasIcon);
                final String where = " at " + lines + " lines, icon " + hasIcon;
                assertTrue(layout.textTop() >= 5, "gap above the text" + where);
                assertTrue(layout.height() - layout.textTop() - lines * LINE >= 4, "gap below the text" + where);
                assertTrue(layout.width() - layout.textLeft() - TEXT_WIDTH >= 6, "gap right of the text" + where);
            }
        }
    }
}
