package com.powertoolclassic.sign;

import java.util.UUID;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;

import com.powertoolclassic.network.PowerToolClassicNetwork;
import com.powertoolclassic.permission.EditPermission;

import cpw.mods.fml.common.network.ByteBufUtils;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;

public class PacketUpdateSign implements IMessage {

    private static final long MIN_UPDATE_INTERVAL_MS = 250;
    private static final Object2LongOpenHashMap<UUID> LAST_UPDATE = new Object2LongOpenHashMap<>();

    private int x, y, z;
    private NBTTagCompound tag;

    public PacketUpdateSign() {}

    public PacketUpdateSign(TileHoloSign sign, NBTTagCompound tag) {
        this.x = sign.xCoord;
        this.y = sign.yCoord;
        this.z = sign.zCoord;
        this.tag = tag;
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(x);
        buf.writeInt(y);
        buf.writeInt(z);
        ByteBufUtils.writeTag(buf, tag);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        x = buf.readInt();
        y = buf.readInt();
        z = buf.readInt();
        tag = ByteBufUtils.readTag(buf);
    }

    private void apply(EntityPlayerMP player) {
        final World world = player.worldObj;
        if (tag == null || !world.blockExists(x, y, z)) return;
        if (!(world.getTileEntity(x, y, z) instanceof TileHoloSign sign)) return;
        if (!EditPermission.canEditInRange(player, sign, sign.owner) || isTooFast(player)) {
            world.markBlockForUpdate(x, y, z);
            return;
        }
        final boolean wasLit = sign.lit;
        sign.readEditTag(tag, true);
        sign.editedByOp = EditPermission.isOperator(player);
        sign.refreshShownLines();
        if (wasLit != sign.lit) {
            world.setBlockMetadataWithNotify(x, y, z, sign.lit ? BlockHoloSign.META_LIT : BlockHoloSign.META_UNLIT, 3);
            world.func_147451_t(x, y, z);
        }
        sign.markDirty();
        world.markBlockForUpdate(x, y, z);
    }

    public static void onServerStopped() {
        LAST_UPDATE.clear();
    }

    private static boolean isTooFast(EntityPlayerMP player) {
        final long now = System.currentTimeMillis();
        final boolean known = LAST_UPDATE.containsKey(player.getUniqueID());
        final long last = LAST_UPDATE.put(player.getUniqueID(), now);
        return known && now - last < MIN_UPDATE_INTERVAL_MS;
    }

    public static class Handler implements IMessageHandler<PacketUpdateSign, IMessage> {

        @Override
        public IMessage onMessage(PacketUpdateSign message, MessageContext context) {
            final EntityPlayerMP player = context.getServerHandler().playerEntity;
            PowerToolClassicNetwork.runOnServerThread(() -> message.apply(player));
            return null;
        }
    }
}
