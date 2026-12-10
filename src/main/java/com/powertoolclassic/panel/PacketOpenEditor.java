package com.powertoolclassic.panel;

import java.util.function.Consumer;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.tileentity.TileEntity;

import com.powertoolclassic.network.PowerToolClassicNetwork;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import cpw.mods.fml.relauncher.Side;
import io.netty.buffer.ByteBuf;

public class PacketOpenEditor implements IMessage {

    public static final int PACKET_ID = 51;
    public static final int OPTION_COORDINATES = 1;
    public static Consumer<PacketOpenEditor> openHandler = message -> {};

    private int x, y, z, options;

    public PacketOpenEditor() {}

    public PacketOpenEditor(TileEntity tile, int options) {
        x = tile.xCoord;
        y = tile.yCoord;
        z = tile.zCoord;
        this.options = options;
    }

    public static void register() {
        PowerToolClassicNetwork.CHANNEL.registerMessage(Handler.class, PacketOpenEditor.class, PACKET_ID, Side.CLIENT);
    }

    public static void send(EntityPlayerMP player, TileEntity tile, int options) {
        PowerToolClassicNetwork.CHANNEL.sendTo(new PacketOpenEditor(tile, options), player);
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

    public boolean hasOption(int option) {
        return (options & option) != 0;
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(x);
        buf.writeInt(y);
        buf.writeInt(z);
        buf.writeByte(options);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        x = buf.readInt();
        y = buf.readInt();
        z = buf.readInt();
        options = buf.readUnsignedByte();
    }

    public static class Handler implements IMessageHandler<PacketOpenEditor, IMessage> {

        @Override
        public IMessage onMessage(PacketOpenEditor message, MessageContext context) {
            openHandler.accept(message);
            return null;
        }
    }
}
