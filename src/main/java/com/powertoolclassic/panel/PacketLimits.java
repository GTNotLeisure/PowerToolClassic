package com.powertoolclassic.panel;

import java.util.function.Consumer;

import net.minecraft.entity.player.EntityPlayerMP;

import com.powertoolclassic.network.PowerToolClassicNetwork;
import com.powertoolclassic.sign.HoloSigns;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent.PlayerLoggedInEvent;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import cpw.mods.fml.relauncher.Side;
import io.netty.buffer.ByteBuf;

// Server options the client needs to check edits the way the server will, sent on login. 0.1.3 sent only the
// placement limits; later fields are appended, so either side reads what it knows and skips the rest.
public class PacketLimits implements IMessage {

    public static final int PACKET_ID = 50;

    // Set by the client side, which moves the work to the client thread.
    public static Consumer<PacketLimits> handler = message -> {};

    public final double[] placement = new double[PlacementLimits.SLOTS * 2];
    public int placementCount;
    public int signMaxLines, signMaxLineLength;

    public static void register() {
        PowerToolClassicNetwork.CHANNEL.registerMessage(Handler.class, PacketLimits.class, PACKET_ID, Side.CLIENT);
        FMLCommonHandler.instance()
            .bus()
            .register(new PacketLimits());
    }

    public static PacketLimits ofThisSide() {
        final PacketLimits message = new PacketLimits();
        for (int i = 0; i < PlacementLimits.SLOTS; i++) {
            final PlacementLimits limits = PlacementLimits.ALL[i];
            message.placement[i * 2] = limits == null ? PlacementLimits.DEFAULT_MAX_SCALE : limits.ownScale;
            message.placement[i * 2 + 1] = limits == null ? PlacementLimits.DEFAULT_MAX_OFFSET : limits.ownOffset;
        }
        message.placementCount = PlacementLimits.SLOTS;
        message.signMaxLines = HoloSigns.maxLines;
        message.signMaxLineLength = HoloSigns.maxLineLength;
        return message;
    }

    @SubscribeEvent
    public void onLogin(PlayerLoggedInEvent event) {
        if (event.player instanceof EntityPlayerMP player) PowerToolClassicNetwork.CHANNEL.sendTo(ofThisSide(), player);
    }

    public static void sendToAll() {
        PowerToolClassicNetwork.CHANNEL.sendToAll(ofThisSide());
    }

    public void apply() {
        for (int i = 0; i < placementCount; i++) {
            final PlacementLimits limits = PlacementLimits.ALL[i];
            if (limits != null) limits.takeServer(placement[i * 2], placement[i * 2 + 1]);
        }
        HoloSigns.serverMaxLines = signMaxLines;
        HoloSigns.serverMaxLineLength = signMaxLineLength;
    }

    @Override
    public void toBytes(ByteBuf buf) {
        for (int i = 0; i < PlacementLimits.SLOTS * 2; i++) buf.writeDouble(placement[i]);
        buf.writeInt(signMaxLines);
        buf.writeInt(signMaxLineLength);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        int doubles = 0;
        while (doubles < placement.length && buf.readableBytes() >= Double.BYTES)
            placement[doubles++] = buf.readDouble();
        placementCount = doubles / 2;
        if (doubles < placement.length || buf.readableBytes() < Integer.BYTES * 2) return;
        signMaxLines = Math.max(0, buf.readInt());
        signMaxLineLength = Math.max(0, buf.readInt());
    }

    public static class Handler implements IMessageHandler<PacketLimits, IMessage> {

        @Override
        public IMessage onMessage(PacketLimits message, MessageContext context) {
            handler.accept(message);
            return null;
        }
    }
}
