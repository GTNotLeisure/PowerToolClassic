package com.powertoolclassic.sign;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;

import com.powertoolclassic.network.PowerToolClassicNetwork;
import com.powertoolclassic.panel.SyncSize;
import com.powertoolclassic.permission.EditGate;
import com.powertoolclassic.permission.EditPermission;

import cpw.mods.fml.common.network.ByteBufUtils;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

public class PacketUpdateSign implements IMessage {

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
        if (!EditGate.mayEdit(player, sign, sign.owner) || EditGate.contentTooFast(player, sign)) return;
        final boolean wasLit = sign.lit, wasByOp = sign.editedByOp;
        final NBTTagCompound before = sign.writeEditTag();
        sign.readEditTag(tag, true);
        sign.editedByOp = EditPermission.isOperator(player);
        sign.refreshShownLines();
        if (!SyncSize.fits(sign)) {
            sign.readEditTag(before, false);
            sign.editedByOp = wasByOp;
            sign.refreshShownLines();
            EditGate.tell(player, "powertoolclassic.gui.too_large");
            world.markBlockForUpdate(x, y, z);
            return;
        }
        if (wasLit != sign.lit) {
            world.setBlockMetadataWithNotify(x, y, z, sign.lit ? BlockHoloSign.META_LIT : BlockHoloSign.META_UNLIT, 3);
            world.func_147451_t(x, y, z);
        }
        sign.markDirty();
        world.markBlockForUpdate(x, y, z);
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
