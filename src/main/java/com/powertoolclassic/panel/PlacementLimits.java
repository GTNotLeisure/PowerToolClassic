package com.powertoolclassic.panel;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraftforge.common.config.Configuration;

import com.powertoolclassic.network.PowerToolClassicNetwork;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent.PlayerLoggedInEvent;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import cpw.mods.fml.relauncher.Side;
import io.netty.buffer.ByteBuf;

public class PlacementLimits {

    public static final int PACKET_LIMITS = 50;
    public static final double DEFAULT_MAX_SCALE = 4, DEFAULT_MAX_OFFSET = 4;
    // Recipe and status placements travel as shorts in hundredths.
    public static final double MAX_CONFIG_SCALE = 300, MAX_CONFIG_OFFSET = 300;

    public static final PlacementLimits SIGN = new PlacementLimits();
    public static final PlacementLimits RECIPE_DISPLAY = new PlacementLimits();
    public static final PlacementLimits MACHINE_STATUS = new PlacementLimits();
    public static final PlacementLimits ITEM_DISPLAY = new PlacementLimits();
    private static final PlacementLimits[] ALL = { SIGN, RECIPE_DISPLAY, MACHINE_STATUS, ITEM_DISPLAY };

    public double maxScale = DEFAULT_MAX_SCALE;
    public double maxOffset = DEFAULT_MAX_OFFSET;
    private double configuredScale = DEFAULT_MAX_SCALE, configuredOffset = DEFAULT_MAX_OFFSET;

    public static void preInit() {
        PowerToolClassicNetwork.CHANNEL.registerMessage(Packet.Handler.class, Packet.class, PACKET_LIMITS, Side.CLIENT);
        FMLCommonHandler.instance()
            .bus()
            .register(new PlacementLimits());
    }

    public void loadConfig(Configuration configuration, String category, double minScale, boolean apply) {
        configuredScale = configuration
            .get(
                category,
                "maxScale",
                DEFAULT_MAX_SCALE,
                "Largest scale a player may set (1 = normal size).",
                minScale,
                MAX_CONFIG_SCALE)
            .getDouble();
        configuredOffset = configuration
            .get(
                category,
                "maxOffset",
                DEFAULT_MAX_OFFSET,
                "Largest offset (in blocks) a player may set on each axis.",
                0,
                MAX_CONFIG_OFFSET)
            .getDouble();
        configuredScale = clamp(configuredScale, minScale, MAX_CONFIG_SCALE);
        configuredOffset = clamp(configuredOffset, 0, MAX_CONFIG_OFFSET);
        if (!apply) return;
        maxScale = configuredScale;
        maxOffset = configuredOffset;
    }

    public static double clamp(double value, double min, double max) {
        return Double.isNaN(value) ? min : Math.max(min, Math.min(max, value));
    }

    // A client that joined another server holds that server's limits in the same fields.
    public static void restoreConfigured() {
        for (PlacementLimits limits : ALL) {
            limits.maxScale = limits.configuredScale;
            limits.maxOffset = limits.configuredOffset;
        }
    }

    @SubscribeEvent
    public void onLogin(PlayerLoggedInEvent event) {
        if (event.player instanceof EntityPlayerMP player) PowerToolClassicNetwork.CHANNEL.sendTo(new Packet(), player);
    }

    public static class Packet implements IMessage {

        private final double[] values = new double[ALL.length * 2];

        public Packet() {
            for (int i = 0; i < ALL.length; i++) {
                values[i * 2] = ALL[i].maxScale;
                values[i * 2 + 1] = ALL[i].maxOffset;
            }
        }

        @Override
        public void toBytes(ByteBuf buf) {
            for (double value : values) {
                buf.writeDouble(value);
            }
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            // A server with fewer display kinds sends fewer limits; the rest keep this side's own values.
            for (int i = 0; i < values.length && buf.readableBytes() >= Double.BYTES; i++) {
                values[i] = buf.readDouble();
            }
        }

        public static class Handler implements IMessageHandler<Packet, Packet> {

            @Override
            public Packet onMessage(Packet message, MessageContext context) {
                for (int i = 0; i < ALL.length; i++) {
                    ALL[i].maxScale = clamp(message.values[i * 2], 0, MAX_CONFIG_SCALE);
                    ALL[i].maxOffset = clamp(message.values[i * 2 + 1], 0, MAX_CONFIG_OFFSET);
                }
                return null;
            }
        }
    }
}
