package com.powertoolclassic.panel;

import java.io.IOException;

import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;

public class SyncSize {

    // The vanilla tile update packet writes the compressed tag length as a signed short and does not check it, so a
    // longer tag disconnects every player who loads the chunk. This leaves room for the packet header.
    public static final int MAX_COMPRESSED_BYTES = 30000;

    private SyncSize() {}

    // S35's NBT getter only exists on the client. Measure the tag before it goes into the packet.
    public static boolean fits(NBTTagCompound tag) {
        try {
            return CompressedStreamTools.compress(tag).length <= MAX_COMPRESSED_BYTES;
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }
}
