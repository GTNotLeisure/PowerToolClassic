package com.powertoolclassic.status;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import it.unimi.dsi.fastutil.ints.IntArrayList;

public class StatusRequestTest {

    private static PacketStatusRequest roundTrip(PacketStatusRequest sent) {
        final ByteBuf buf = Unpooled.buffer();
        sent.toBytes(buf);
        final PacketStatusRequest received = new PacketStatusRequest();
        received.fromBytes(buf);
        return received;
    }

    @Test
    public void keepsHashes() {
        final IntArrayList displays = new IntArrayList(new int[] { 1, 2, 3, -77, -4, 5, -6, 123456 });
        final PacketStatusRequest received = roundTrip(new PacketStatusRequest(displays));
        assertEquals(displays, received.getDisplays(), "positions and known content hashes arrive unchanged");
    }

    @Test
    public void capsCount() {
        final IntArrayList displays = new IntArrayList();
        for (int i = 0; i < (PacketStatusRequest.MAX_DISPLAYS + 5) * PacketStatusRequest.VALUES_PER_DISPLAY; i++) {
            displays.add(i);
        }
        final PacketStatusRequest received = roundTrip(new PacketStatusRequest(displays));
        assertEquals(PacketStatusRequest.MAX_DISPLAYS, received.size(), "one packet carries at most MAX_DISPLAYS");
    }

    @Test
    public void truncatedIgnored() {
        final ByteBuf buf = Unpooled.buffer();
        buf.writeByte(2);
        buf.writeInt(1);
        buf.writeInt(2);
        final PacketStatusRequest received = new PacketStatusRequest();
        received.fromBytes(buf);
        assertTrue(
            received.getDisplays()
                .isEmpty(),
            "a packet shorter than its count is dropped");
    }

    @Test
    public void hashNeverUnknown() {
        assertNotEquals(
            PacketStatusData.UNKNOWN_CONTENT,
            PacketStatusData.contentHash(PacketStatusData.STATE_OK, null),
            "real content must differ from the client's nothing-yet marker, or it would never be sent");
        assertNotEquals(
            PacketStatusData.contentHash(PacketStatusData.STATE_OK, null),
            PacketStatusData.contentHash(PacketStatusData.STATE_REMOVED, null),
            "a state change is new content");
        assertNotEquals(
            PacketStatusData.contentHash(PacketStatusData.STATE_OK, new byte[] { 1, 2 }),
            PacketStatusData.contentHash(PacketStatusData.STATE_OK, new byte[] { 1, 3 }),
            "changed data is new content");
    }
}
