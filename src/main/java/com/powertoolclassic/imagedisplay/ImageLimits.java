package com.powertoolclassic.imagedisplay;

import java.util.List;

import net.minecraft.entity.player.EntityPlayerMP;

import com.powertoolclassic.network.PacketStrings;
import com.powertoolclassic.network.PowerToolClassicNetwork;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;

// The uploader shrinks pictures to the stricter of its own and the server's limits, which the server sends on login.
// Viewers also need the server's allowed link sites, since those may point to local addresses.
public class ImageLimits implements IMessage {

    private static final int MAX_HOSTS = 64, MAX_HOST_BYTES = 255;

    private static volatile ImageLimits server;

    public int maxFileMegabytes, maxStaticSide, maxAnimatedSide, maxFrames, maxAnimatedPixels;
    public List<String> linkAllowedHosts = new ObjectArrayList<>();
    public boolean malformed;

    public ImageLimits() {}

    public static ImageLimits configured() {
        final ImageLimits limits = new ImageLimits();
        limits.maxFileMegabytes = ImageDisplayConfig.maxFileMegabytes;
        limits.maxStaticSide = ImageDisplayConfig.maxStaticSide;
        limits.maxAnimatedSide = ImageDisplayConfig.maxAnimatedSide;
        limits.maxFrames = ImageDisplayConfig.maxFrames;
        limits.maxAnimatedPixels = ImageDisplayConfig.maxAnimatedPixels;
        limits.linkAllowedHosts = new ObjectArrayList<>(ImageDisplayConfig.linkAllowedHosts);
        return limits;
    }

    public static void sendTo(EntityPlayerMP player) {
        PowerToolClassicNetwork.CHANNEL.sendTo(configured(), player);
    }

    public static void sendToAll() {
        PowerToolClassicNetwork.CHANNEL.sendToAll(configured());
    }

    public static void takeServer(ImageLimits limits) {
        server = limits;
    }

    public static void forgetServer() {
        server = null;
    }

    /** The stricter of this game's limits and the connected server's; link sites come from the server. */
    public static ImageLimits effective() {
        final ImageLimits own = configured(), remote = server;
        if (remote == null) return own;
        own.maxFileMegabytes = Math.min(own.maxFileMegabytes, remote.maxFileMegabytes);
        own.maxStaticSide = Math.min(own.maxStaticSide, remote.maxStaticSide);
        own.maxAnimatedSide = Math.min(own.maxAnimatedSide, remote.maxAnimatedSide);
        own.maxFrames = Math.min(own.maxFrames, remote.maxFrames);
        own.maxAnimatedPixels = Math.min(own.maxAnimatedPixels, remote.maxAnimatedPixels);
        own.linkAllowedHosts = remote.linkAllowedHosts;
        return own;
    }

    // Each viewer shrinks a linked picture to its own limits, so the result matches what its cache holds.
    public static ImageLimits forLinks() {
        final ImageLimits own = configured(), remote = server;
        if (remote != null) own.linkAllowedHosts = remote.linkAllowedHosts;
        return own;
    }

    public long maxFileBytes() {
        return ImageDisplayConfig.megabytes(maxFileMegabytes);
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeShort(maxFileMegabytes);
        buf.writeShort(maxStaticSide);
        buf.writeShort(maxAnimatedSide);
        buf.writeShort(maxFrames);
        buf.writeInt(maxAnimatedPixels);
        final int hosts = Math.min(MAX_HOSTS, linkAllowedHosts.size());
        buf.writeByte(hosts);
        for (int i = 0; i < hosts; i++) PacketStrings.write(buf, linkAllowedHosts.get(i), MAX_HOST_BYTES);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        malformed = buf.readableBytes() < Short.BYTES * 4 + Integer.BYTES + 1;
        if (malformed) return;
        maxFileMegabytes = Math.max(1, buf.readUnsignedShort());
        maxStaticSide = Math.max(1, buf.readUnsignedShort());
        maxAnimatedSide = Math.max(1, buf.readUnsignedShort());
        maxFrames = Math.max(1, buf.readUnsignedShort());
        maxAnimatedPixels = Math.max(1, buf.readInt());
        final int hosts = buf.readUnsignedByte();
        malformed = hosts > MAX_HOSTS;
        for (int i = 0; i < hosts && !malformed; i++) {
            final String host = PacketStrings.read(buf, MAX_HOST_BYTES);
            if (host == null) malformed = true;
            else linkAllowedHosts.add(host);
        }
    }

    public static class Handler implements IMessageHandler<ImageLimits, IMessage> {

        @Override
        public IMessage onMessage(ImageLimits message, MessageContext context) {
            if (!message.malformed) takeServer(message);
            return null;
        }
    }
}
