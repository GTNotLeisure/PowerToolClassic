package com.powertoolclassic.sign;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigInteger;
import java.util.Collections;
import java.util.UUID;

import net.minecraft.util.StringTranslate;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

public class ViewerTextTest {

    private static final int HOUR = 60, DAY = 24 * HOUR;

    @BeforeAll
    public static void loadTexts() {
        StringTranslate.inject(ViewerTextTest.class.getResourceAsStream("/assets/powertoolclassic/lang/en_US.lang"));
    }

    private static String shown(String line) {
        return ViewerText.resolve(new TileHoloSignPlain(), line, "Alex");
    }

    @Test
    public void worldClock() {
        assertEquals("06:00", ViewerText.clock(0), "a world starts in the morning");
        assertEquals("07:30", ViewerText.clock(1500));
        assertEquals("00:00", ViewerText.clock(18000));
        assertEquals("05:59", ViewerText.clock(23999));
        assertEquals("06:00", ViewerText.clock(24000 * 5000L));
        assertEquals("05:59", ViewerText.clock(-1));
        assertEquals(1, ViewerText.dayOf(0), "counted like ServerUtilities does");
        assertEquals(1, ViewerText.dayOf(23999));
        assertEquals(238, ViewerText.dayOf(237 * 24000));
    }

    @Test
    public void durations() {
        assertEquals("<1m", shown(ViewerText.duration(0)));
        assertEquals("<1m", shown(ViewerText.duration(-5)));
        assertEquals("59m", shown(ViewerText.duration(59)));
        assertEquals("1h", shown(ViewerText.duration(HOUR)));
        assertEquals("2h 10m", shown(ViewerText.duration(2 * HOUR + 10)));
        assertEquals("2d 4h", shown(ViewerText.duration(2 * DAY + 4 * HOUR + 59)));
        assertEquals("3d", shown(ViewerText.duration(3 * DAY + 5)));
        assertEquals("120h", shown(ViewerText.hours(120 * HOUR + 59)), "play time is not split into days");
        assertEquals("35m", shown(ViewerText.hours(35)));
        assertEquals("3d 4h ago", shown(ViewerText.ago(3 * DAY + 4 * HOUR)));
        assertEquals("Online", shown(ViewerText.ONLINE));
        assertEquals("694444d 10h", shown(ViewerText.duration(Long.MAX_VALUE)), "a broken clock stays readable");
    }

    @Test
    public void markers() {
        assertEquals("Alex: 06:00, 1", shown("{player}: " + ViewerText.WORLD_TIME + ", " + ViewerText.DAY));
        assertEquals("{@nothing} {@", shown("{@nothing} {@"));
        assertTrue(ViewerText.showsWorldTime(Collections.singletonList("a " + ViewerText.DAY)));
        assertFalse(ViewerText.showsWorldTime(Collections.singletonList("{day} " + ViewerText.ONLINE)));
        final TileHoloSignRawJson json = new TileHoloSignRawJson();
        assertEquals("a\\\"b", ViewerText.resolve(json, "{player}", "a\"b"), "a name cannot end the JSON text");
    }

    @Test
    public void largeNumbers() {
        assertEquals("0", GtSignValues.shortNumber(BigInteger.ZERO));
        assertEquals("999999", GtSignValues.shortNumber(BigInteger.valueOf(999_999)));
        assertEquals("1.00e6", GtSignValues.shortNumber(BigInteger.valueOf(1_000_000)));
        assertEquals("1.23e15", GtSignValues.shortNumber(BigInteger.valueOf(1_234_000_000_000_000L)));
        assertEquals("1.00e100", GtSignValues.shortNumber(BigInteger.TEN.pow(100)));
        assertEquals(SignText.MISSING, GtSignValues.wirelessEu(null), "nobody placed the sign");
        final UUID player = new UUID(1, 2);
        assertEquals("0", GtSignValues.wirelessEu(player));
    }
}
