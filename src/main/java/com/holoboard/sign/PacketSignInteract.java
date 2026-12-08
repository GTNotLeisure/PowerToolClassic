package com.holoboard.sign;

import com.holoboard.client.sign.HoloSignsClient;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

public class PacketSignInteract implements IMessage {

    public static final int ACTION_EDIT = 0, ACTION_USE = 1;

    private int x, y, z;
    private int action;

    public PacketSignInteract() {}

    public PacketSignInteract(TileHoloSign sign, int action) {
        this.x = sign.xCoord;
        this.y = sign.yCoord;
        this.z = sign.zCoord;
        this.action = action;
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(x);
        buf.writeInt(y);
        buf.writeInt(z);
        buf.writeByte(action);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        x = buf.readInt();
        y = buf.readInt();
        z = buf.readInt();
        action = buf.readByte();
    }

    public static class Handler implements IMessageHandler<PacketSignInteract, IMessage> {

        @Override
        public IMessage onMessage(PacketSignInteract message, MessageContext context) {
            HoloSignsClient.handleInteract(message.x, message.y, message.z, message.action == ACTION_EDIT);
            return null;
        }
    }
}
