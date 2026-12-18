package com.powertoolclassic.imagedisplay;

import net.minecraft.entity.player.EntityPlayerMP;

import com.powertoolclassic.network.PowerToolClassicNetwork;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

public class PacketImageOffer implements IMessage {

    public String hash;
    public int imageBytes;
    public boolean malformed;

    public PacketImageOffer() {}

    public PacketImageOffer(String hash, int imageBytes) {
        this.hash = hash;
        this.imageBytes = imageBytes;
    }

    @Override
    public void toBytes(ByteBuf buf) {
        ImageHash.write(buf, hash);
        buf.writeInt(imageBytes);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        hash = ImageHash.read(buf);
        malformed = hash == null || buf.readableBytes() < Integer.BYTES;
        if (!malformed) imageBytes = buf.readInt();
    }

    public static class Handler implements IMessageHandler<PacketImageOffer, IMessage> {

        @Override
        public IMessage onMessage(PacketImageOffer message, MessageContext context) {
            if (message.malformed) return null;
            final EntityPlayerMP player = context.getServerHandler().playerEntity;
            PowerToolClassicNetwork.runOnServerThread(() -> ImageTransfers.offer(player, message));
            return null;
        }
    }
}
