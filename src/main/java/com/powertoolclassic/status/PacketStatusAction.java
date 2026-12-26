package com.powertoolclassic.status;

import net.minecraft.entity.player.EntityPlayerMP;

import com.powertoolclassic.network.PowerToolClassicNetwork;
import com.powertoolclassic.panel.DisplayEdits;
import com.powertoolclassic.status.TileMachineStatus.StatusSettings;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

public class PacketStatusAction implements IMessage {

    public static final int ACTION_SETTINGS = 0, ACTION_REBIND = 1, ACTION_UNBIND = 2, ACTION_COORDINATES = 3;

    private int x, y, z;
    private int action;
    private StatusSettings settings = new StatusSettings(), sentBefore;
    private int targetX, targetY, targetZ;

    public PacketStatusAction() {}

    public static PacketStatusAction settings(TileMachineStatus display, StatusSettings settings,
        StatusSettings sentBefore) {
        final PacketStatusAction packet = of(display, ACTION_SETTINGS);
        packet.settings = settings.copy();
        packet.sentBefore = sentBefore;
        return packet;
    }

    public static PacketStatusAction coordinates(TileMachineStatus display, int x, int y, int z) {
        final PacketStatusAction packet = of(display, ACTION_COORDINATES);
        packet.targetX = x;
        packet.targetY = y;
        packet.targetZ = z;
        return packet;
    }

    public static PacketStatusAction of(TileMachineStatus display, int action) {
        final PacketStatusAction packet = new PacketStatusAction();
        packet.x = display.xCoord;
        packet.y = display.yCoord;
        packet.z = display.zCoord;
        packet.action = action;
        packet.settings = display.settings;
        return packet;
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(x);
        buf.writeInt(y);
        buf.writeInt(z);
        buf.writeByte(action);
        settings.write(buf);
        buf.writeInt(targetX);
        buf.writeInt(targetY);
        buf.writeInt(targetZ);
        if (sentBefore != null) sentBefore.write(buf);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        x = buf.readInt();
        y = buf.readInt();
        z = buf.readInt();
        action = buf.readUnsignedByte();
        settings = StatusSettings.read(buf);
        targetX = buf.readInt();
        targetY = buf.readInt();
        targetZ = buf.readInt();
        if (buf.isReadable()) sentBefore = StatusSettings.read(buf);
    }

    private void apply(EntityPlayerMP player) {
        final TileMachineStatus display = DisplayEdits
            .editable(player, x, y, z, TileMachineStatus.class, tile -> tile.owner, action != ACTION_SETTINGS);
        if (display == null) return;
        switch (action) {
            case ACTION_SETTINGS -> {
                final int oldSide = display.settings.mountSide;
                display.applyEdit(settings, sentBefore);
                if (display.settings.mountSide != oldSide) StatusBinding.onMountSideChanged(player, display);
                display.changed();
            }
            case ACTION_REBIND -> StatusBinding.startRebind(player, display);
            case ACTION_UNBIND -> display.unbind();
            case ACTION_COORDINATES -> {
                if (StatusBinding.canEnterCoordinates(player)) {
                    StatusBinding.bind(player, display, targetX, targetY, targetZ, true);
                }
            }
            default -> {}
        }
    }

    public static class Handler implements IMessageHandler<PacketStatusAction, IMessage> {

        @Override
        public IMessage onMessage(PacketStatusAction message, MessageContext context) {
            final EntityPlayerMP player = context.getServerHandler().playerEntity;
            PowerToolClassicNetwork.runOnServerThread(() -> message.apply(player));
            return null;
        }
    }
}
