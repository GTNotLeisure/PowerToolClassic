package com.powertoolclassic.status.gregtech;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import java.util.function.Function;

import org.junit.jupiter.api.Test;

public class GtInfoDataTest {

    public static class CommonMachine {

        public String[] lines() {
            return new String[] { "common", state() };
        }

        public String state() {
            return "idle";
        }
    }

    public static class FamilyMachine extends CommonMachine {

        @Override
        public String[] lines() {
            final String[] common = super.lines();
            return new String[] { common[0], common[1], "family" };
        }
    }

    public static class OwnMachine extends FamilyMachine {

        @Override
        public String[] lines() {
            return new String[] { "own" };
        }

        @Override
        public String state() {
            return "running";
        }
    }

    @Test
    public void baseLines() throws ReflectiveOperationException {
        final Function<Object, String[]> common = GtInfoData.nonVirtual(CommonMachine.class, "lines", String[].class);
        final Function<Object, String[]> family = GtInfoData.nonVirtual(FamilyMachine.class, "lines", String[].class);
        final OwnMachine machine = new OwnMachine();
        assertArrayEquals(
            new String[] { "common", "running" },
            common.apply(machine),
            "the base class answers for itself with the machine's live values");
        assertArrayEquals(
            new String[] { "common", "running", "family" },
            family.apply(machine),
            "a base in the middle includes what it inherits");
    }
}
