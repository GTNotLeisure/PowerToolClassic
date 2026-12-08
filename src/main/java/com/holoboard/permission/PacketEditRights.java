package com.holoboard.permission;

import java.util.Objects;
import java.util.UUID;

import com.holoboard.client.permission.ClientEditPermission;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

public class PacketEditRights implements IMessage {

    private UUID team;
    private boolean operator;
    private boolean placerCanEdit;

    public PacketEditRights() {}

    public PacketEditRights(UUID team, boolean operator, boolean placerCanEdit) {
        this.team = team;
        this.operator = operator;
        this.placerCanEdit = placerCanEdit;
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeLong(team.getMostSignificantBits());
        buf.writeLong(team.getLeastSignificantBits());
        buf.writeBoolean(operator);
        buf.writeBoolean(placerCanEdit);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        team = new UUID(buf.readLong(), buf.readLong());
        operator = buf.readBoolean();
        placerCanEdit = buf.readBoolean();
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof PacketEditRights rights && rights.team.equals(team)
            && rights.operator == operator
            && rights.placerCanEdit == placerCanEdit;
    }

    @Override
    public int hashCode() {
        return Objects.hash(team, operator, placerCanEdit);
    }

    public static class Handler implements IMessageHandler<PacketEditRights, IMessage> {

        @Override
        public IMessage onMessage(PacketEditRights message, MessageContext context) {
            ClientEditPermission.update(message.team, message.operator, message.placerCanEdit);
            return null;
        }
    }
}
