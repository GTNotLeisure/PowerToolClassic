package com.powertoolclassic.imagedisplay;

import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

import com.powertoolclassic.network.PacketStrings;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

public class PacketImageLinks implements IMessage {

    // Set by the client side; called on the client thread.
    public static Consumer<PacketImageLinks> handler = message -> {};

    public int[] ids = new int[0];
    public String[] links = new String[0];
    public boolean[] banned = new boolean[0];
    public boolean malformed;

    public PacketImageLinks() {}

    // A display can outlast its link, for example when the link table was lost. An empty banned link says so, which
    // older clients show as a removed image as well.
    public static ImageIndex.LinkEntry missing(int id) {
        final ImageIndex.LinkEntry entry = new ImageIndex.LinkEntry();
        entry.id = id;
        entry.url = "";
        entry.banned = true;
        return entry;
    }

    public static PacketImageLinks table(ImageIndex.LinkEntry entry) {
        return table(Collections.singletonList(entry));
    }

    public static PacketImageLinks table(List<ImageIndex.LinkEntry> entries) {
        final PacketImageLinks message = new PacketImageLinks();
        final int count = Math.min(PacketImageLinkRequest.MAX_PLACES, entries.size());
        message.ids = new int[count];
        message.links = new String[count];
        message.banned = new boolean[count];
        for (int i = 0; i < count; i++) {
            final ImageIndex.LinkEntry entry = entries.get(i);
            message.ids[i] = entry.id;
            message.links[i] = entry.url;
            message.banned[i] = entry.banned;
        }
        return message;
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeByte(ids.length);
        for (int i = 0; i < ids.length; i++) {
            buf.writeInt(ids[i]);
            buf.writeBoolean(banned[i]);
            PacketStrings.write(buf, links[i], ImageLinks.MAX_LENGTH);
        }
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        final int count = buf.isReadable() ? buf.readUnsignedByte() : 0;
        malformed = count == 0 || count > PacketImageLinkRequest.MAX_PLACES;
        if (malformed) return;
        ids = new int[count];
        links = new String[count];
        banned = new boolean[count];
        for (int i = 0; i < count && !malformed; i++) {
            malformed = buf.readableBytes() < Integer.BYTES + 1;
            if (malformed) return;
            ids[i] = buf.readInt();
            banned[i] = buf.readBoolean();
            links[i] = PacketStrings.read(buf, ImageLinks.MAX_LENGTH);
            malformed = links[i] == null;
        }
    }

    public static class Handler implements IMessageHandler<PacketImageLinks, IMessage> {

        @Override
        public IMessage onMessage(PacketImageLinks message, MessageContext context) {
            if (!message.malformed) handler.accept(message);
            return null;
        }
    }
}
