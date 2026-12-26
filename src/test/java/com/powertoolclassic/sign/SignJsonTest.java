package com.powertoolclassic.sign;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import java.time.Duration;
import java.util.Collections;
import java.util.concurrent.atomic.AtomicReference;

import net.minecraft.event.ClickEvent;

import org.junit.jupiter.api.Test;

public class SignJsonTest {

    private static final Duration QUICK = Duration.ofSeconds(2);

    private static String repeat(String text, int count) {
        return String.join("", Collections.nCopies(count, text));
    }

    private static String repeatingTranslate(int depth, String innermost) {
        String json = innermost;
        for (int i = 0; i < depth; i++) {
            json = "{\"translate\":\"" + repeat("%1$s", 10) + "\",\"with\":[" + json + "]}";
        }
        return json;
    }

    private static void refused(String json, String why) {
        assertTimeoutPreemptively(QUICK, () -> assertNull(TileHoloSignRawJson.tryParse(json), why), why);
        assertEquals(
            json,
            TileHoloSignRawJson.parseOrText(json)
                .getUnformattedText(),
            "a refused line shows as it was typed");
    }

    private static String shown(String json) {
        assertNotNull(TileHoloSignRawJson.tryParse(json), json);
        return TileHoloSignRawJson.parseOrText(json)
            .getUnformattedText();
    }

    @Test
    public void ordinaryLines() {
        assertEquals("Hello", shown("{\"text\":\"Hello\",\"color\":\"gold\"}"));
        assertEquals("a and b", shown("{\"translate\":\"%s and %s\",\"with\":[\"a\",{\"text\":\"b\",\"bold\":true}]}"));
        assertEquals("b a b", shown("{\"translate\":\"%2$s %1$s %2$s\",\"with\":[\"a\",\"b\"]}"));
        assertEquals("100%", shown("{\"translate\":\"%s%%\",\"with\":[\"100\"]}"));
        String nested = "\"x\"";
        for (int i = 0; i < 6; i++)
            nested = "{\"translate\":\"%s %s %s %s\",\"with\":[" + nested + ",\"x\",\"x\",\"x\"]}";
        assertEquals("x" + repeat(" x", 18), shown(nested), "translates that name each argument once stay small");
        final String letters = repeat(",{\"text\":\"x\",\"color\":\"red\"}", 120);
        assertEquals(repeat("x", 120), shown("[\"\"" + letters + "]"), "a line may be coloured letter by letter");
        final String longest = "\"" + repeat("x", TileHoloSignRawJson.MAX_JSON_LINE_LENGTH - 2) + "\"";
        assertEquals(TileHoloSignRawJson.MAX_JSON_LINE_LENGTH - 2, shown(longest).length(), "a full line is allowed");
    }

    @Test
    public void expandingLines() {
        assertNotNull(
            TileHoloSignRawJson.tryParse(repeatingTranslate(2, "{\"text\":\"x\"}")),
            "a small one still fits");
        refused(repeatingTranslate(12, "{\"text\":\"x\"}"), "nested translate arguments");
        refused(repeatingTranslate(12, "{\"translate\":\"\"}"), "arguments that expand to no text at all");
        refused("{\"translate\":\"%900000000% \"}", "a percent sign padded to a huge width");
        refused(
            repeatingTranslate(12, "{\"text\":\"x\"}").replace("%1$s", "%00001$s"),
            "an argument number with leading zeros");
        refused("[\"x\"," + repeatingTranslate(12, "\"x\"") + "]", "nested below another component");
        refused(
            "{\"text\":\"x\",\"hoverEvent\":{\"action\":\"show_text\",\"value\":" + repeatingTranslate(12, "\"x\"")
                + "}}",
            "in the hover text");
    }

    @Test
    public void deepLines() {
        refused(repeat("[\"\",", 60) + "\"x\"" + repeat("]", 60), "nested siblings");
    }

    @Test
    public void smallStack() throws InterruptedException {
        final int most = TileHoloSignRawJson.MAX_JSON_LINE_LENGTH / 2 - 2;
        final String brackets = repeat("[", most) + "\"x\"" + repeat("]", most);
        assertEquals("x", shown("[[[\"x\"]]]"), "a few brackets are harmless");
        final AtomicReference<Throwable> thrown = new AtomicReference<>();
        final Thread thread = new Thread(null, () -> TileHoloSignRawJson.tryParse(brackets), "small stack", 160 * 1024);
        thread.setUncaughtExceptionHandler((failed, error) -> thrown.set(error));
        thread.start();
        thread.join();
        assertNull(thrown.get(), "a line of brackets must not overflow the stack");
    }

    @Test
    public void brokenTranslate() {
        for (String format : new String[] { "%d", "50% off", "%s", "%2$s", "%0$s", "%99999999999$s", "%" }) {
            refused("{\"translate\":\"" + format + "\"}", "translate text " + format);
        }
        refused(
            "{\"text\":\"x\",\"hoverEvent\":{\"action\":\"show_text\",\"value\":{\"translate\":\"%d\"}}}",
            "a broken format in the hover text");
    }

    @Test
    public void clickEvent() {
        final TileHoloSignRawJson sign = new TileHoloSignRawJson();
        sign.shownLines = Collections.singletonList(
            "{\"text\":\"x\",\"clickEvent\":{\"action\":\"run_command\",\"value\":\"/spawn {player}\"}}");
        final ClickEvent event = sign.findClickEvent("Alex");
        assertEquals("/spawn Alex", event.getValue(), "ordinary click events still work");
        sign.shownLines = Collections.singletonList("{\"translate\":\"%d\"}");
        assertNull(sign.findClickEvent("Alex"), "a click on a broken line does nothing");
    }
}
