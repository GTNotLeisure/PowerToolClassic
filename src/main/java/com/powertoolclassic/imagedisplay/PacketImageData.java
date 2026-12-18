package com.powertoolclassic.imagedisplay;

import java.util.function.Consumer;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

public class PacketImageData implements IMessage {

    public static final int DOWNLOAD_CHUNK_BYTES = 16 * 1024;
    public static final int MAX_TOTAL_BYTES = ImageDisplayConfig.MAX_FILE_MEGABYTES
        * (int) ImageDisplays.BYTES_PER_MEGABYTE;

    // Set by the client side; called on the network thread.
    public static Consumer<PacketImageData> handler = message -> {};

    public String hash;
    public int part, total, offset;
    public byte[] data;
    public boolean malformed;

    public PacketImageData() {}

    public PacketImageData(String hash, int part, int total, int offset, byte[] data) {
        this.hash = hash;
        this.part = part;
        this.total = total;
        this.offset = offset;
        this.data = data;
    }

    @Override
    public void toBytes(ByteBuf buf) {
        ImageHash.write(buf, hash);
        buf.writeByte(part);
        buf.writeInt(total);
        buf.writeInt(offset);
        buf.writeShort(data.length);
        buf.writeBytes(data);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        hash = ImageHash.read(buf);
        malformed = hash == null || buf.readableBytes() < 1 + Integer.BYTES * 2 + Short.BYTES;
        if (malformed) return;
        part = buf.readUnsignedByte();
        total = buf.readInt();
        offset = buf.readInt();
        final int length = buf.readUnsignedShort();
        malformed = !ImageParts.isValid(part) || total <= 0
            || total > MAX_TOTAL_BYTES
            || length > DOWNLOAD_CHUNK_BYTES
            || length > buf.readableBytes();
        if (malformed) return;
        data = new byte[length];
        buf.readBytes(data);
    }

    public static class Handler implements IMessageHandler<PacketImageData, IMessage> {

        @Override
        public IMessage onMessage(PacketImageData message, MessageContext context) {
            if (!message.malformed) handler.accept(message);
            return null;
        }
    }
}
