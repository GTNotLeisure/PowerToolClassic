package com.powertoolclassic.status;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTSizeTracker;
import net.minecraft.nbt.NBTTagCompound;

import org.junit.jupiter.api.Test;

public class ScannerInfoTest {

    @Test
    public void roundTrip() throws IOException {
        final List<String> lines = Arrays
            .asList("tt.infodata.eoh.internal_storage.header", "tt.infodata.eoh.success_chance\\\\§c97.5§r%");
        final byte[] sent = CompressedStreamTools.compress(ScannerInfo.write(lines));
        final NBTTagCompound received = CompressedStreamTools.func_152457_a(sent, NBTSizeTracker.field_152451_a);
        assertEquals(lines, ScannerInfo.read(received), "encoded lines arrive unchanged and in order");
    }

    @Test
    public void emptyInfo() {
        assertNull(ScannerInfo.write(null), "a block without scanner info sends no scanner tag");
        assertEquals(
            Collections.emptyList(),
            ScannerInfo.read(ScannerInfo.write(Collections.emptyList())),
            "a machine with no lines left still answers as scanner content");
        assertEquals(
            Collections.emptyList(),
            ScannerInfo.read(ScannerInfo.write(Arrays.asList(null, null))),
            "missing lines are dropped");
        assertNull(ScannerInfo.read(null), "no data is not scanner content");
        final NBTTagCompound waila = new NBTTagCompound();
        waila.setInteger("WailaX", 1);
        assertNull(ScannerInfo.read(waila), "Waila data is not scanner content");
    }

    @Test
    public void commonLines() {
        final List<String> lines = Arrays.asList("owner", "problems 0", "own", "problems 0", "run time", "own tail");
        assertEquals(
            Arrays.asList("own", "problems 0", "own tail"),
            ScannerInfo.withoutCommon(lines, Arrays.asList("owner", "problems 0", "run time")),
            "each common line hides one equal line and the rest keep their order");
        assertEquals(
            lines,
            ScannerInfo.withoutCommon(lines, Arrays.asList("Besitzer", "Probleme 0")),
            "a machine that writes its own list keeps every line");
        assertEquals(lines, ScannerInfo.withoutCommon(lines, Collections.emptyList()), "no common lines hide nothing");
    }

    @Test
    public void lineLimit() {
        final List<String> flood = Collections.nCopies(ScannerInfo.MAX_LINES * 3, "line");
        assertEquals(
            ScannerInfo.MAX_LINES,
            ScannerInfo.read(ScannerInfo.write(flood))
                .size(),
            "extra lines are dropped");
    }
}
