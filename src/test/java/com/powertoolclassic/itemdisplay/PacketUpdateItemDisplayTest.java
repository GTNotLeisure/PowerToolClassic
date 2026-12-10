package com.powertoolclassic.itemdisplay;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.powertoolclassic.itemdisplay.TileItemDisplay.ItemSettings;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

public class PacketUpdateItemDisplayTest {

    private static PacketUpdateItemDisplay roundTrip(ByteBuf buf) {
        final PacketUpdateItemDisplay read = new PacketUpdateItemDisplay();
        read.fromBytes(buf);
        return read;
    }

    private static ByteBuf header(int source) {
        final ByteBuf buf = Unpooled.buffer();
        buf.writeInt(1);
        buf.writeInt(2);
        buf.writeInt(3);
        new ItemSettings().write(buf);
        buf.writeByte(source);
        return buf;
    }

    @Test
    public void sentItem() {
        final ItemSettings settings = new ItemSettings();
        settings.itemScale = 150;
        final byte[] bytes = { 4, 5, 6 };
        final ByteBuf buf = Unpooled.buffer();
        new PacketUpdateItemDisplay(new TileItemDisplay(), settings, PacketUpdateItemDisplay.ITEM_SENT, bytes)
            .toBytes(buf);
        final PacketUpdateItemDisplay read = roundTrip(buf);
        assertFalse(read.isMalformed(), "a well-formed packet is accepted");
        assertEquals(PacketUpdateItemDisplay.ITEM_SENT, read.getItemSource(), "the item source survives");
        assertArrayEquals(bytes, read.getItemBytes(), "the item bytes survive");
        assertEquals(150, read.getSettings().itemScale, "the settings survive");
    }

    @Test
    public void keepDropsBytes() {
        final ByteBuf buf = Unpooled.buffer();
        new PacketUpdateItemDisplay(
            new TileItemDisplay(),
            new ItemSettings(),
            PacketUpdateItemDisplay.ITEM_KEEP,
            new byte[] { 1 }).toBytes(buf);
        final PacketUpdateItemDisplay read = roundTrip(buf);
        assertFalse(read.isMalformed(), "a settings-only packet is accepted");
        assertNull(read.getItemBytes(), "a settings-only packet carries no item");
    }

    @Test
    public void unknownSource() {
        assertTrue(roundTrip(header(7)).isMalformed(), "an unknown item source is refused");
    }

    @Test
    public void lyingLength() {
        final ByteBuf buf = header(PacketUpdateItemDisplay.ITEM_SENT);
        buf.writeShort(100);
        buf.writeBytes(new byte[10]);
        assertTrue(roundTrip(buf).isMalformed(), "a length longer than the packet is refused");
    }

    @Test
    public void overLimit() {
        final ByteBuf buf = header(PacketUpdateItemDisplay.ITEM_SENT);
        final int length = ItemCodec.MAX_ITEM_BYTES + 1;
        buf.writeShort(length);
        buf.writeBytes(new byte[length]);
        assertTrue(roundTrip(buf).isMalformed(), "item bytes over the limit are refused");
    }
}
