package com.powertoolclassic.status;

import java.util.Arrays;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

public class PacketStatusData implements IMessage {

    public static final int STATE_OK = 0, STATE_NOT_LOADED = 1, STATE_REMOVED = 2, STATE_TOO_FAR = 3,
        STATE_TOO_LARGE = 4;
    public static final int MAX_DATA_BYTES = 32 * 1024;
    public static final int UNKNOWN_CONTENT = 0;

    private int x, y, z;
    private int state;
    private byte[] data;

    public PacketStatusData() {}

    public PacketStatusData(int x, int y, int z, int state, byte[] data) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.state = state;
        this.data = data;
    }

    public static int contentHash(int state, byte[] data) {
        final int hash = 31 * state + Arrays.hashCode(data);
        return hash == UNKNOWN_CONTENT ? 1 : hash;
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

    public int getState() {
        return state;
    }

    public byte[] getData() {
        return data;
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(x);
        buf.writeInt(y);
        buf.writeInt(z);
        buf.writeByte(state);
        buf.writeInt(data == null ? -1 : data.length);
        if (data != null) buf.writeBytes(data);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        x = buf.readInt();
        y = buf.readInt();
        z = buf.readInt();
        state = buf.readUnsignedByte();
        final int length = buf.readInt();
        if (length < 0 || length > MAX_DATA_BYTES || length > buf.readableBytes()) return;
        data = new byte[length];
        buf.readBytes(data);
    }

    public static class Handler implements IMessageHandler<PacketStatusData, IMessage> {

        @Override
        public IMessage onMessage(PacketStatusData message, MessageContext context) {
            MachineStatus.statusDataHandler.accept(message);
            return null;
        }
    }
}
