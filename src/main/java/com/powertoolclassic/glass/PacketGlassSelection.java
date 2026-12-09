package com.powertoolclassic.glass;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.item.ItemStack;

import com.powertoolclassic.network.PowerToolClassicNetwork;

import cpw.mods.fml.common.network.ByteBufUtils;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;

public class PacketGlassSelection implements IMessage {

    private int slot;
    private final List<String> groupIds = new ObjectArrayList<>();

    public PacketGlassSelection() {}

    public PacketGlassSelection(int slot, Set<GlassGroup> groups) {
        this.slot = slot;
        for (GlassGroup group : groups) {
            groupIds.add(group.id);
        }
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeByte(slot);
        buf.writeByte(groupIds.size());
        for (String id : groupIds) {
            ByteBufUtils.writeUTF8String(buf, id);
        }
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        slot = buf.readUnsignedByte();
        final int count = Math.min(buf.readUnsignedByte(), GlassGroup.values().length);
        for (int i = 0; i < count; i++) {
            groupIds.add(ByteBufUtils.readUTF8String(buf));
        }
    }

    private void apply(EntityPlayerMP player) {
        if (slot >= InventoryPlayer.getHotbarSize()) return;
        final ItemStack stack = player.inventory.getStackInSlot(slot);
        if (stack == null || !(stack.getItem() instanceof ItemExamineGlass)) return;
        final EnumSet<GlassGroup> groups = EnumSet.noneOf(GlassGroup.class);
        for (String id : groupIds) {
            final GlassGroup group = GlassGroup.byId(id);
            if (group != null) groups.add(group);
        }
        ItemExamineGlass.writeGroups(stack, groups);
    }

    public static class Handler implements IMessageHandler<PacketGlassSelection, IMessage> {

        @Override
        public IMessage onMessage(PacketGlassSelection message, MessageContext context) {
            final EntityPlayerMP player = context.getServerHandler().playerEntity;
            PowerToolClassicNetwork.runOnServerThread(() -> message.apply(player));
            return null;
        }
    }
}
