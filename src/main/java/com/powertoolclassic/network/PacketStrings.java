package com.powertoolclassic.network;

import java.nio.charset.StandardCharsets;

import io.netty.buffer.ByteBuf;

// Length-capped UTF-8 strings for packets in either direction; a reader never trusts the sender's length.
public class PacketStrings {

    private PacketStrings() {}

    public static void write(ByteBuf buf, String text, int maxBytes) {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        if (bytes.length > maxBytes) bytes = new byte[0];
        buf.writeShort(bytes.length);
        buf.writeBytes(bytes);
    }

    /** Returns null when the string is cut short or longer than maxBytes. */
    public static String read(ByteBuf buf, int maxBytes) {
        if (buf.readableBytes() < Short.BYTES) return null;
        final int length = buf.readUnsignedShort();
        if (length > maxBytes || length > buf.readableBytes()) return null;
        final byte[] bytes = new byte[length];
        buf.readBytes(bytes);
        return new String(bytes, StandardCharsets.UTF_8);
    }
}
