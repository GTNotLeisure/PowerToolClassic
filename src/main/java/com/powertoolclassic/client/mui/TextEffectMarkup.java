package com.powertoolclassic.client.mui;

import java.util.regex.Pattern;

// GTNLLib text effect markup, known here so text can be shown with or without GTNLLib and edited as typed.
public class TextEffectMarkup {

    // Mirrors GTNLLib's EffectTextParser: inline &{..} or section-sign headers up to 512 characters, and the
    // invisible-separator scoped form it writes for code-built text. A doubled separator is an escaped one.
    private static final Pattern MARKUP = Pattern.compile(
        "\\x{2063}\\[/gtnl]\\x{2063}|\\x{2063}\\[gtnl:.{0,512}?]\\x{2063}|[&\\xA7]\\{[^}]{0,512}}",
        Pattern.DOTALL);
    private static final Pattern AMPERSAND_CODE = Pattern.compile("&([0-9a-fk-orA-FK-OR])");
    private static final char SEPARATOR = 0x2063, SECTION = 0xA7;
    private static final String SECTION_BRACE = SECTION + "{";

    private TextEffectMarkup() {}

    public static boolean contains(String text) {
        return text.indexOf(SEPARATOR) >= 0 || text.contains("&{") || text.contains(SECTION_BRACE);
    }

    public static String strip(String text) {
        if (!contains(text)) return text;
        final String separator = String.valueOf(SEPARATOR);
        return MARKUP.matcher(text)
            .replaceAll("")
            .replace(separator + separator, separator);
    }

    // GTNLLib turns &c into a colour on the lines it draws; doing it for every line keeps text the same with or
    // without GTNLLib.
    public static String colourCodes(String text) {
        return text.indexOf('&') < 0 ? text
            : AMPERSAND_CODE.matcher(text)
                .replaceAll(SECTION + "$1");
    }

    // GTNLLib turns any string holding markup into effect text, so an editor draws typed text in pieces that each
    // end before a brace or separator that could start markup.
    public static int nextPieceEnd(String text, int from) {
        for (int i = from + 1; i < text.length(); i++) {
            final char current = text.charAt(i), previous = text.charAt(i - 1);
            if (current == SEPARATOR || current == '{' && (previous == '&' || previous == SECTION)) return i;
        }
        return text.length();
    }
}
