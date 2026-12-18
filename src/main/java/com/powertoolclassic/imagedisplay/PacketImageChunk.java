package com.powertoolclassic.imagedisplay;

import net.minecraft.entity.player.EntityPlayerMP;

import com.powertoolclassic.network.PowerToolClassicNetwork;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

// Uploads carry only the full image; the server makes the thumbnail itself.
public class PacketImageChunk implements IMessage {

    // A client may send the server at most 32767 bytes per packet, header included.
    public static final int UPLOAD_CHUNK_BYTES = 30000;

    public String hash;
    public int offset;
    public byte[] data;
    public boolean malformed;

    public PacketImageChunk() {}

    public PacketImageChunk(String hash, int offset, byte[] data) {
        this.hash = hash;
        this.offset = offset;
        this.data = data;
    }

    @Override
    public void toBytes(ByteBuf buf) {
        ImageHash.write(buf, hash);
        buf.writeInt(offset);
        buf.writeShort(data.length);
        buf.writeBytes(data);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        hash = ImageHash.read(buf);
        malformed = hash == null || buf.readableBytes() < Integer.BYTES + Short.BYTES;
        if (malformed) return;
        offset = buf.readInt();
        final int length = buf.readUnsignedShort();
        malformed = length > UPLOAD_CHUNK_BYTES || length > buf.readableBytes();
        if (malformed) return;
        data = new byte[length];
        buf.readBytes(data);
    }

    public static class Handler implements IMessageHandler<PacketImageChunk, IMessage> {

        @Override
        public IMessage onMessage(PacketImageChunk message, MessageContext context) {
            if (message.malformed) return null;
            final EntityPlayerMP player = context.getServerHandler().playerEntity;
            PowerToolClassicNetwork.runOnServerThread(() -> ImageTransfers.chunk(player, message));
            return null;
        }
    }
}
