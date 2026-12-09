package com.powertoolclassic.recipe;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

public class PacketOpenRecipeDisplay implements IMessage {

    private int x, y, z;

    public PacketOpenRecipeDisplay() {}

    public PacketOpenRecipeDisplay(TileRecipeDisplay display) {
        this.x = display.xCoord;
        this.y = display.yCoord;
        this.z = display.zCoord;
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

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(x);
        buf.writeInt(y);
        buf.writeInt(z);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        x = buf.readInt();
        y = buf.readInt();
        z = buf.readInt();
    }

    public static class Handler implements IMessageHandler<PacketOpenRecipeDisplay, IMessage> {

        @Override
        public IMessage onMessage(PacketOpenRecipeDisplay message, MessageContext context) {
            RecipeDisplays.openGuiHandler.accept(message);
            return null;
        }
    }
}
