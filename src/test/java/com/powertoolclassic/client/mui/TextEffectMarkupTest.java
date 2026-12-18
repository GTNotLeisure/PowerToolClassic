package com.powertoolclassic.client.mui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;

import org.junit.jupiter.api.Test;

public class TextEffectMarkupTest {

    private static final String SEPARATOR = String.valueOf((char) 0x2063), SECTION = String.valueOf((char) 0xA7);

    @Test
    public void stripInline() {
        assertEquals("Hello world", TextEffectMarkup.strip("&{rainbow}Hello &{p;0.5}world"), "ampersand headers");
        assertEquals(
            SECTION + "cRed glow",
            TextEffectMarkup.strip(SECTION + "cRed " + SECTION + "{glow;#f00}glow"),
            "section headers keep colour codes");
        assertEquals("a {b} c", TextEffectMarkup.strip("a {b} c"), "plain braces stay");
    }

    @Test
    public void stripScoped() {
        final String text = SEPARATOR + "[gtnl:wave;s=2]" + SEPARATOR + "Hi" + SEPARATOR + "[/gtnl]" + SEPARATOR;
        assertEquals("Hi", TextEffectMarkup.strip(text), "scoped open and close markers");
        assertEquals(
            "x" + SEPARATOR + "y",
            TextEffectMarkup.strip("x" + SEPARATOR + SEPARATOR + "y"),
            "an escaped separator becomes one");
    }

    @Test
    public void plainUntouched() {
        final String text = SECTION + "lBold & normal";
        assertFalse(TextEffectMarkup.contains(text), "no markup found");
        assertSame(text, TextEffectMarkup.strip(text), "plain text is returned as is");
        assertEquals("&{unclosed", TextEffectMarkup.strip("&{unclosed"), "an unclosed header stays visible");
    }

    @Test
    public void colourCodes() {
        assertEquals(
            SECTION + "cRed " + SECTION + "lbold",
            TextEffectMarkup.colourCodes("&cRed &lbold"),
            "codes convert");
        assertEquals("&{rainbow}x &z", TextEffectMarkup.colourCodes("&{rainbow}x &z"), "markup and non-codes stay");
    }

    @Test
    public void editorPieces() {
        final String text = "a&{b}" + SEPARATOR + "[gtnl:x]" + SEPARATOR + "c";
        assertEquals(2, TextEffectMarkup.nextPieceEnd(text, 0), "a piece ends before an ampersand brace");
        assertEquals(5, TextEffectMarkup.nextPieceEnd(text, 2), "and before a separator");
        assertEquals(14, TextEffectMarkup.nextPieceEnd(text, 5), "so no piece holds a whole scoped marker");
        assertEquals(text.length(), TextEffectMarkup.nextPieceEnd(text, 14), "the last piece runs to the end");
    }
}
