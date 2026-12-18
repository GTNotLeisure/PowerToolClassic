package com.powertoolclassic.imagedisplay;

import java.util.function.Consumer;

import com.powertoolclassic.network.PacketStrings;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

public class PacketImageStatus implements IMessage {

    public static final int SEND = 0, READY = 1, REFUSED = 2, REMOVED = 3, EXISTS = 4;
    private static final int MAX_TEXT_BYTES = 256, MAX_ARGS = 4;

    // Set by the client side; called on the network thread.
    public static Consumer<PacketImageStatus> handler = message -> {};

    public String hash;
    public int status;
    public String key = "";
    public String[] args = new String[0];
    public boolean malformed;

    public PacketImageStatus() {}

    public PacketImageStatus(String hash, int status) {
        this.hash = hash;
        this.status = status;
    }

    public static PacketImageStatus refused(String hash, ImageRefusal refusal) {
        final PacketImageStatus message = new PacketImageStatus(hash, REFUSED);
        message.key = refusal.key;
        final Object[] args = refusal.args;
        message.args = new String[Math.min(MAX_ARGS, args.length)];
        for (int i = 0; i < message.args.length; i++) message.args[i] = String.valueOf(args[i]);
        return message;
    }

    @Override
    public void toBytes(ByteBuf buf) {
        ImageHash.write(buf, hash);
        buf.writeByte(status);
        PacketStrings.write(buf, key, MAX_TEXT_BYTES);
        buf.writeByte(args.length);
        for (String arg : args) PacketStrings.write(buf, arg, MAX_TEXT_BYTES);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        hash = ImageHash.read(buf);
        malformed = hash == null || !buf.isReadable();
        if (malformed) return;
        status = buf.readUnsignedByte();
        key = PacketStrings.read(buf, MAX_TEXT_BYTES);
        final int count = buf.isReadable() ? buf.readUnsignedByte() : 0;
        malformed = key == null || count > MAX_ARGS;
        if (malformed) return;
        args = new String[count];
        for (int i = 0; i < count; i++) {
            args[i] = PacketStrings.read(buf, MAX_TEXT_BYTES);
            if (args[i] == null) malformed = true;
        }
    }

    public static class Handler implements IMessageHandler<PacketImageStatus, IMessage> {

        @Override
        public IMessage onMessage(PacketImageStatus message, MessageContext context) {
            if (!message.malformed) handler.accept(message);
            return null;
        }
    }
}
