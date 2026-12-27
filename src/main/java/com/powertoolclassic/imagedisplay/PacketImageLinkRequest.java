package com.powertoolclassic.imagedisplay;

import java.util.List;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.world.World;

import com.powertoolclassic.network.PowerToolClassicNetwork;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;

// Asks which links the displays at these places show. Only loaded places near the player are answered, so a client
// cannot make the server load chunks or read links from far away.
public class PacketImageLinkRequest implements IMessage {

    public static final int MAX_PLACES = 32;
    public static final double MAX_DISTANCE = 256;

    public int[] places = new int[0];
    public boolean malformed;

    public PacketImageLinkRequest() {}

    public PacketImageLinkRequest(int[] places) {
        this.places = places;
    }

    @Override
    public void toBytes(ByteBuf buf) {
        final int count = Math.min(MAX_PLACES, places.length / 3);
        buf.writeByte(count);
        for (int i = 0; i < count * 3; i++) buf.writeInt(places[i]);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        final int count = buf.isReadable() ? buf.readUnsignedByte() : 0;
        malformed = count > MAX_PLACES || buf.readableBytes() < count * 3 * Integer.BYTES;
        if (malformed) return;
        places = new int[count * 3];
        for (int i = 0; i < places.length; i++) places[i] = buf.readInt();
    }

    private void apply(EntityPlayerMP player) {
        if (!ImageStorage.isStarted()) return;
        final World world = player.worldObj;
        final List<ImageIndex.LinkEntry> found = new ObjectArrayList<>();
        final IntOpenHashSet asked = new IntOpenHashSet();
        for (int i = 0; i + 2 < places.length; i += 3) {
            final int x = places[i], y = places[i + 1], z = places[i + 2];
            if (player.getDistanceSq(x + 0.5, y + 0.5, z + 0.5) > MAX_DISTANCE * MAX_DISTANCE) continue;
            if (!world.blockExists(x, y, z)) continue;
            if (!(world.getTileEntity(x, y, z) instanceof TileImageDisplay display) || !display.isLink()) continue;
            final int id = display.linkId;
            if (!asked.add(id)) continue;
            final ImageIndex.LinkEntry entry = ImageStorage.INDEX.link(id);
            found.add(entry == null ? PacketImageLinks.missing(id) : entry);
        }
        if (!found.isEmpty()) PowerToolClassicNetwork.CHANNEL.sendTo(PacketImageLinks.table(found), player);
    }

    public static class Handler implements IMessageHandler<PacketImageLinkRequest, IMessage> {

        @Override
        public IMessage onMessage(PacketImageLinkRequest message, MessageContext context) {
            if (message.malformed) return null;
            final EntityPlayerMP player = context.getServerHandler().playerEntity;
            PowerToolClassicNetwork.runOnServerThread(() -> message.apply(player));
            return null;
        }
    }
}
