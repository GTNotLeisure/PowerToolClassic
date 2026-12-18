package com.powertoolclassic.imagedisplay;

import net.minecraft.entity.player.EntityPlayerMP;

import com.powertoolclassic.network.PowerToolClassicNetwork;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

// Asks for one part of a stored image, or with CHECK only whether the server still has it.
public class PacketImageRequest implements IMessage {

    public static final int CHECK = 2;

    public String hash;
    public int part;
    public boolean malformed;

    public PacketImageRequest() {}

    public PacketImageRequest(String hash, int part) {
        this.hash = hash;
        this.part = part;
    }

    @Override
    public void toBytes(ByteBuf buf) {
        ImageHash.write(buf, hash);
        buf.writeByte(part);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        hash = ImageHash.read(buf);
        part = buf.isReadable() ? buf.readUnsignedByte() : -1;
        malformed = hash == null || !ImageParts.isValid(part) && part != CHECK;
    }

    public static class Handler implements IMessageHandler<PacketImageRequest, IMessage> {

        @Override
        public IMessage onMessage(PacketImageRequest message, MessageContext context) {
            if (message.malformed) return null;
            final EntityPlayerMP player = context.getServerHandler().playerEntity;
            PowerToolClassicNetwork.runOnServerThread(() -> ImageTransfers.request(player, message));
            return null;
        }
    }
}
