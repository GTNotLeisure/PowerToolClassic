package com.powertoolclassic.panel;

import java.util.UUID;
import java.util.function.Function;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

import com.powertoolclassic.permission.EditGate;

// Every edit packet goes through here, so a packet that is refused or comes too fast changes nothing at all.
public class DisplayEdits {

    private DisplayEdits() {}

    public static <T extends TileEntity> T editable(EntityPlayerMP player, int x, int y, int z, Class<T> type,
        Function<T, UUID> owner, boolean content) {
        final World world = player.worldObj;
        if (!world.blockExists(x, y, z)) return null;
        final TileEntity tile = world.getTileEntity(x, y, z);
        if (!type.isInstance(tile)) return null;
        final T found = type.cast(tile);
        if (!EditGate.mayEdit(player, found, owner.apply(found))) return null;
        if (content ? EditGate.contentTooFast(player, found) : EditGate.settingsTooFast(player, found)) return null;
        return found;
    }
}
