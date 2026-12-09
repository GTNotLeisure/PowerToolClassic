package com.powertoolclassic.status;

import net.minecraft.entity.player.EntityPlayerMP;

import com.powertoolclassic.network.PowerToolClassicNetwork;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;
import it.unimi.dsi.fastutil.ints.IntArrayList;

public class PacketStatusRequest implements IMessage {

    public static final int MAX_DISPLAYS = 64;
    public static final int MAX_DISPLAYS_PER_REFRESH = 256;
    public static final int VALUES_PER_DISPLAY = 4;
    private static final int BYTES_PER_DISPLAY = VALUES_PER_DISPLAY * Integer.BYTES;

    // Each display is x, y, z and the content hash the client already shows.
    private final IntArrayList displays = new IntArrayList();

    public PacketStatusRequest() {}

    public PacketStatusRequest(IntArrayList displays) {
        this.displays.addAll(displays);
    }

    public IntArrayList getDisplays() {
        return displays;
    }

    public int size() {
        return displays.size() / VALUES_PER_DISPLAY;
    }

    @Override
    public void toBytes(ByteBuf buf) {
        final int count = Math.min(size(), MAX_DISPLAYS);
        buf.writeByte(count);
        for (int i = 0; i < count * VALUES_PER_DISPLAY; i++) {
            buf.writeInt(displays.getInt(i));
        }
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        final int count = Math.min(buf.readUnsignedByte(), MAX_DISPLAYS);
        if (buf.readableBytes() < count * BYTES_PER_DISPLAY) return;
        for (int i = 0; i < count * VALUES_PER_DISPLAY; i++) {
            displays.add(buf.readInt());
        }
    }

    public static class Handler implements IMessageHandler<PacketStatusRequest, IMessage> {

        @Override
        public IMessage onMessage(PacketStatusRequest message, MessageContext context) {
            if (message.displays.isEmpty()) return null;
            final EntityPlayerMP player = context.getServerHandler().playerEntity;
            PowerToolClassicNetwork.runOnServerThread(() -> StatusServer.onRequest(player, message.displays));
            return null;
        }
    }
}
