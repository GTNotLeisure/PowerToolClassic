package com.powertoolclassic.itemdisplay;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import com.powertoolclassic.itemdisplay.TileItemDisplay.ItemSettings;
import com.powertoolclassic.network.PowerToolClassicNetwork;
import com.powertoolclassic.panel.DisplayEdits;
import com.powertoolclassic.permission.EditGate;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

public class PacketUpdateItemDisplay implements IMessage {

    public static final int ITEM_KEEP = 0, ITEM_CLEAR = 1, ITEM_SENT = 2;

    public int x, y, z;
    public ItemSettings settings = new ItemSettings(), sentBefore;
    public int itemSource;
    public byte[] itemBytes;
    public boolean malformed;

    public PacketUpdateItemDisplay() {}

    public PacketUpdateItemDisplay(TileItemDisplay display, ItemSettings settings, ItemSettings sentBefore,
        int itemSource, byte[] itemBytes) {
        x = display.xCoord;
        y = display.yCoord;
        z = display.zCoord;
        this.settings = settings;
        this.sentBefore = sentBefore;
        this.itemSource = itemSource;
        this.itemBytes = itemSource == ITEM_SENT ? itemBytes : null;
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(x);
        buf.writeInt(y);
        buf.writeInt(z);
        settings.write(buf);
        buf.writeByte(itemSource);
        if (itemSource == ITEM_SENT) {
            buf.writeShort(itemBytes == null ? 0 : itemBytes.length);
            if (itemBytes != null) buf.writeBytes(itemBytes);
        }
        if (sentBefore != null) sentBefore.write(buf);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        x = buf.readInt();
        y = buf.readInt();
        z = buf.readInt();
        settings = ItemSettings.read(buf);
        itemSource = buf.readUnsignedByte();
        if (itemSource > ITEM_SENT) malformed = true;
        else if (itemSource == ITEM_SENT) readItem(buf);
        if (!malformed && buf.isReadable()) sentBefore = ItemSettings.read(buf);
    }

    private void readItem(ByteBuf buf) {
        final int length = buf.readUnsignedShort();
        if (length > ItemCodec.MAX_ITEM_BYTES || length > buf.readableBytes()) {
            malformed = true;
            return;
        }
        itemBytes = new byte[length];
        buf.readBytes(itemBytes);
    }

    private void apply(EntityPlayerMP player) {
        final TileItemDisplay display = DisplayEdits
            .editable(player, x, y, z, TileItemDisplay.class, tile -> tile.owner, itemSource != ITEM_KEEP);
        if (display == null) return;
        if (itemSource != ITEM_KEEP) applyItem(player, display);
        display.applyEdit(settings, sentBefore);
        display.changed();
    }

    private void applyItem(EntityPlayerMP player, TileItemDisplay display) {
        switch (itemSource) {
            case ITEM_CLEAR -> display.setItem(null);
            case ITEM_SENT -> {
                final NBTTagCompound tag = ItemCodec.decode(itemBytes);
                final ItemStack stack = tag == null ? null : ItemStack.loadItemStackFromNBT(tag);
                if (stack != null && stack.getItem() != null && !display.setItem(stack)) {
                    EditGate.tell(player, "powertoolclassic.item_display.too_large");
                }
            }
            default -> {}
        }
    }

    public static class Handler implements IMessageHandler<PacketUpdateItemDisplay, IMessage> {

        @Override
        public IMessage onMessage(PacketUpdateItemDisplay message, MessageContext context) {
            if (message.malformed) return null;
            final EntityPlayerMP player = context.getServerHandler().playerEntity;
            PowerToolClassicNetwork.runOnServerThread(() -> message.apply(player));
            return null;
        }
    }
}
