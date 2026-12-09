package com.powertoolclassic.status;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

public class PacketOpenStatusGui implements IMessage {

    private int x, y, z;
    private boolean coordinatesAllowed;

    public PacketOpenStatusGui() {}

    public PacketOpenStatusGui(TileMachineStatus display, boolean coordinatesAllowed) {
        this.x = display.xCoord;
        this.y = display.yCoord;
        this.z = display.zCoord;
        this.coordinatesAllowed = coordinatesAllowed;
    }

    public int getX() {
        return x;
    }

    public int getY() {
        return y;
    }

    public int getZ() {
        return z;
    }

    public boolean isCoordinatesAllowed() {
        return coordinatesAllowed;
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(x);
        buf.writeInt(y);
        buf.writeInt(z);
        buf.writeBoolean(coordinatesAllowed);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        x = buf.readInt();
        y = buf.readInt();
        z = buf.readInt();
        coordinatesAllowed = buf.readBoolean();
    }

    public static class Handler implements IMessageHandler<PacketOpenStatusGui, IMessage> {

        @Override
        public IMessage onMessage(PacketOpenStatusGui message, MessageContext context) {
            MachineStatus.openGuiHandler.accept(message);
            return null;
        }
    }
}
