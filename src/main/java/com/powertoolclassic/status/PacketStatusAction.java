package com.powertoolclassic.status;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.world.World;

import com.powertoolclassic.network.PowerToolClassicNetwork;
import com.powertoolclassic.permission.EditGate;
import com.powertoolclassic.status.TileMachineStatus.StatusSettings;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

public class PacketStatusAction implements IMessage {

    public static final int ACTION_SETTINGS = 0, ACTION_REBIND = 1, ACTION_UNBIND = 2, ACTION_COORDINATES = 3;

    private int x, y, z;
    private int action;
    private StatusSettings settings = new StatusSettings();
    private int targetX, targetY, targetZ;

    public PacketStatusAction() {}

    public static PacketStatusAction settings(TileMachineStatus display, StatusSettings settings) {
        final PacketStatusAction packet = of(display, ACTION_SETTINGS);
        packet.settings = settings.copy();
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
        packet.settings = display.settings.copy();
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
    }

    private void apply(EntityPlayerMP player) {
        final World world = player.worldObj;
        if (!world.blockExists(x, y, z)) return;
        if (!(world.getTileEntity(x, y, z) instanceof TileMachineStatus display)
            || !EditGate.mayEdit(player, display, display.owner)) {
            return;
        }
        if (action == ACTION_SETTINGS ? EditGate.settingsTooFast(player, display)
            : EditGate.contentTooFast(player, display)) return;
        switch (action) {
            case ACTION_SETTINGS -> {
                final int oldSide = display.settings.mountSide;
                display.applySettings(settings);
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
