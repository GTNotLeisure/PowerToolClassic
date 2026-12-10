package com.powertoolclassic.panel;

import java.io.IOException;

import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S35PacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;

public class SyncSize {

    // The vanilla tile update packet writes the compressed tag length as a signed short and does not check it, so a
    // longer tag disconnects every player who loads the chunk. This leaves room for the packet header.
    public static final int MAX_COMPRESSED_BYTES = 30000;

    private SyncSize() {}

    public static boolean fits(TileEntity tile) {
        final Packet packet = tile.getDescriptionPacket();
        if (!(packet instanceof S35PacketUpdateTileEntity update)) return true;
        try {
            return CompressedStreamTools.compress(update.func_148857_g()).length <= MAX_COMPRESSED_BYTES;
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }
}
