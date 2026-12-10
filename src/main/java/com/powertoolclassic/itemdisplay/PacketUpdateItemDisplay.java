package com.powertoolclassic.itemdisplay;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;

import com.powertoolclassic.itemdisplay.TileItemDisplay.ItemSettings;
import com.powertoolclassic.network.PowerToolClassicNetwork;
import com.powertoolclassic.permission.EditGate;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

public class PacketUpdateItemDisplay implements IMessage {

    public static final int ITEM_KEEP = 0, ITEM_CLEAR = 1, ITEM_SENT = 2;

    private int x, y, z;
    private ItemSettings settings = new ItemSettings();
    private int itemSource;
    private byte[] itemBytes;
    private boolean malformed;

    public PacketUpdateItemDisplay() {}

    public PacketUpdateItemDisplay(TileItemDisplay display, ItemSettings settings, int itemSource, byte[] itemBytes) {
        x = display.xCoord;
        y = display.yCoord;
        z = display.zCoord;
        this.settings = settings;
        this.itemSource = itemSource;
        this.itemBytes = itemSource == ITEM_SENT ? itemBytes : null;
    }

    public int getItemSource() {
        return itemSource;
    }

    public byte[] getItemBytes() {
        return itemBytes;
    }

    public ItemSettings getSettings() {
        return settings;
    }

    public boolean isMalformed() {
        return malformed;
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(x);
        buf.writeInt(y);
        buf.writeInt(z);
        settings.write(buf);
        buf.writeByte(itemSource);
        if (itemSource != ITEM_SENT) return;
        buf.writeShort(itemBytes == null ? 0 : itemBytes.length);
        if (itemBytes != null) buf.writeBytes(itemBytes);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        x = buf.readInt();
        y = buf.readInt();
        z = buf.readInt();
        settings = ItemSettings.read(buf);
        itemSource = buf.readUnsignedByte();
        if (itemSource > ITEM_SENT) {
            malformed = true;
            return;
        }
        if (itemSource != ITEM_SENT) return;
        final int length = buf.readUnsignedShort();
        if (length > ItemCodec.MAX_ITEM_BYTES || length > buf.readableBytes()) {
            malformed = true;
            return;
        }
        itemBytes = new byte[length];
        buf.readBytes(itemBytes);
    }

    private void apply(EntityPlayerMP player) {
        final World world = player.worldObj;
        if (!world.blockExists(x, y, z)) return;
        if (!(world.getTileEntity(x, y, z) instanceof TileItemDisplay display)) return;
        if (!EditGate.mayEdit(player, display, display.owner)) return;
        if (itemSource == ITEM_KEEP) {
            if (EditGate.settingsTooFast(player, display)) return;
        } else if (!EditGate.contentTooFast(player, display)) {
            applyItem(player, display);
        }
        display.applySettings(settings);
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
