package com.powertoolclassic.client.permission;

import java.util.UUID;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;

import com.powertoolclassic.permission.EditPermission;

public class ClientEditPermission {

    private static volatile UUID team;
    private static volatile boolean operator;
    private static volatile boolean placerCanEdit = true;

    private ClientEditPermission() {}

    public static void init() {
        EditPermission.rightsHandler = message -> update(message.team, message.operator, message.placerCanEdit);
    }

    public static void update(UUID newTeam, boolean newOperator, boolean newPlacerCanEdit) {
        team = newTeam;
        operator = newOperator;
        placerCanEdit = newPlacerCanEdit;
    }

    public static boolean canEdit(UUID owner, UUID ownerTeam) {
        final EntityPlayer player = Minecraft.getMinecraft().thePlayer;
        if (player == null) return false;
        if (operator) return true;
        if (!placerCanEdit || owner == null) return false;
        return owner.equals(player.getUniqueID()) || ownerTeam != null && ownerTeam.equals(team);
    }
}
