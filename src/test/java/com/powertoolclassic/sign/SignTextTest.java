package com.powertoolclassic.sign;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;

import net.minecraftforge.common.config.Configuration;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.powertoolclassic.GameFolder;

public class SignTextTest {

    private static final char SECTION = 0xA7;

    @TempDir
    public Path folder;

    private int reads;

    @AfterEach
    public void reset() {
        HoloSigns.disabledPlaceholders = EnumSet.noneOf(SignPlaceholder.class);
    }

    private static String shown(String line) {
        final SignText text = new SignText(
            Collections.singletonList(line),
            (placeholder, sign, argument) -> argument == null ? "<" + placeholder.written + ">"
                : "<" + placeholder.written + "=" + argument + ">");
        return text.resolve(new TileHoloSignPlain(), 0)
            .get(0);
    }

    @Test
    public void names() {
        assertEquals("a <online>/<maxPlayers> b", shown("a {online}/{maxPlayers} b"));
        assertEquals("<lastSeen=Alex>", shown("{lastSeen:Alex}"));
        assertEquals("<redstone> <redstone=On:Off>", shown("{redstone} {redstone:On:Off}"));
        assertEquals("<redstone=:Off>", shown("{redstone::Off}"), "either text may be empty");
        for (String line : new String[] { "{Time}", "{nothing}", "{nothing:a}", "{ time }", "{time", "{}", "{:}" }) {
            assertEquals(line, shown(line), "an unknown name stays as written");
        }
    }

    @Test
    public void wrongArguments() {
        for (String line : new String[] { "{time:HH}", "{playtime}", "{playtime:}", "{playtime: }", "{redstone:}" }) {
            assertEquals(SignText.WRONG_ARGUMENT, shown(line), line);
        }
    }

    @Test
    public void linesOfOldSigns() {
        assertEquals("{<online>}", shown("{{online}}"));
        assertEquals("&<online>", shown("&{online}"), "an ampersand in front never mattered to the old names");
        assertEquals("&<score=*:kills>", shown("&{score:*:kills}"));
        assertEquals("<score=a:b:c>", shown("{score:a:b:c}"), "an objective may hold a colon");
        for (String line : new String[] { "{score}", "{score:a}", "{score::b}", "{score:a:}", "{online:1}" }) {
            assertEquals(line, shown(line), "the old names stay as written with a wrong argument");
        }
        final String json = "{\"text\":\"x\",\"extra\":[{text:y,color:red}]}";
        assertEquals(json, shown(json), "JSON is left alone");
    }

    @Test
    public void effectMarkup() {
        assertEquals("&{time}x", shown("&{time}x"), "braces after an ampersand are an effect");
        assertEquals(SECTION + "{day}x", shown(SECTION + "{day}x"));
        assertEquals("&a<time>", shown("&a{time}"), "a color code in front is none");
    }

    @Test
    public void disabled() {
        HoloSigns.disabledPlaceholders = EnumSet.of(SignPlaceholder.TPS, SignPlaceholder.PLAYTIME);
        assertEquals("{tps} {playtime:Alex} {playtime} <mspt>", shown("{tps} {playtime:Alex} {playtime} {mspt}"));
    }

    @Test
    public void disabledByConfig() throws ReflectiveOperationException {
        GameFolder.use(folder);
        final Configuration configuration = new Configuration(
            folder.resolve("test.cfg")
                .toFile());
        configuration
            .get(HoloSigns.CONFIG_CATEGORY, "disabledPlaceholders", new String[] { "tps", " {wirelessEU} ", "typo" });
        HoloSigns.loadConfig(configuration);
        assertEquals(EnumSet.of(SignPlaceholder.TPS, SignPlaceholder.WIRELESS_EU), HoloSigns.disabledPlaceholders);
    }

    private String at(SignText text, long now) {
        return text.resolve(new TileHoloSignPlain(), now)
            .get(0);
    }

    @Test
    public void refreshRates() {
        final SignText text = new SignText(
            Collections.singletonList("{online} {pollution} {lastSeen:Alex}"),
            (placeholder, sign, argument) -> String.valueOf(++reads));
        assertEquals("1 2 3", at(text, 1000));
        assertEquals("4 2 3", at(text, 1020), "only the cheap value is read at every refresh");
        assertEquals("5 6 3", at(text, 1100), "pollution every five seconds");
        assertEquals("7 8 9", at(text, 2200), "player times every minute");
        assertEquals("10 11 12", at(text, 5), "and all of them once the clock went back");
    }

    @Test
    public void missingValues() {
        final String[] value = { null };
        final SignText text = new SignText(
            Collections.singletonList("{playtime:Alex}"),
            (placeholder, sign, argument) -> {
                reads++;
                return value[0];
            });
        assertEquals(SignText.MISSING, at(text, 0), "nothing is known yet");
        value[0] = "5";
        assertEquals("5", at(text, 20), "so it is asked again at the next refresh");
        value[0] = null;
        assertEquals("5", at(text, 1220), "and what was known stays");
        assertEquals(3, reads);
        final SignText failing = new SignText(
            Collections.singletonList("a {tps}"),
            (placeholder, sign, argument) -> { throw new NoSuchMethodError("changed in an update"); });
        assertEquals("a " + SignText.MISSING, at(failing, 0), "a failing mod does not take the sign down");
    }

    @Test
    public void redstoneTexts() {
        assertEquals("7", SignValues.redstoneText(7, null));
        assertEquals("On", SignValues.redstoneText(1, "On:Off"));
        assertEquals("Off", SignValues.redstoneText(0, "On:Off"));
        assertEquals("Off: 1", SignValues.redstoneText(0, "On:Off: 1"));
        assertEquals("On", SignValues.redstoneText(15, "On"));
        assertEquals("", SignValues.redstoneText(0, "On"), "the second text may be left out");
    }

    @Test
    public void tickTimes() {
        assertEquals("20.0", SignValues.oneDecimal(SignValues.ticksPerSecond(0)));
        assertEquals("20.0", SignValues.oneDecimal(SignValues.ticksPerSecond(49)));
        assertEquals("10.0", SignValues.oneDecimal(SignValues.ticksPerSecond(100)));
    }

    // Three bytes each and hard to compress, so written twice they are too much for one packet.
    private static String letters(int length) {
        final Random random = new Random(1);
        final StringBuilder text = new StringBuilder();
        for (int i = 0; i < length; i++) text.append((char) (0x4E00 + random.nextInt(3000)));
        return text.toString();
    }

    @Test
    public void growingValues() {
        final TileHoloSignPlain sign = new TileHoloSignPlain();
        final String longText = letters(12000);
        sign.content = Collections.singletonList("{redstone:On:" + longText + "}");
        final List<String> on = Collections.singletonList("On"), off = Collections.singletonList(longText);
        assertTrue(sign.canShow(on), "the short text fits");
        assertFalse(sign.canShow(off), "the long one would disconnect everyone near");
        assertFalse(TileHoloSign.canSave(sign.writeEditTag()), "and such a sign is not saved in the first place");
        sign.content = Collections.singletonList("{redstone:On:Off}");
        assertTrue(sign.canShow(Collections.singletonList("Off")));
    }
}
