package com.powertoolclassic.status;

import java.util.Map;
import java.util.UUID;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

import com.powertoolclassic.panel.PanelMount;
import com.powertoolclassic.permission.EditGate;
import com.powertoolclassic.permission.EditPermission;
import com.powertoolclassic.status.gregtech.GtInfoData;

import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;

public class StatusBinding {

    private static final int REBIND_TIMEOUT_TICKS = 30 * 20;
    private static final Map<UUID, PendingRebind> PENDING_REBINDS = new Object2ObjectOpenHashMap<>();

    public static boolean canEnterCoordinates(EntityPlayer player) {
        if (MachineStatusConfig.COORDINATES_ALL.equals(MachineStatusConfig.coordinateInput)) return true;
        return MachineStatusConfig.COORDINATES_OPS.equals(MachineStatusConfig.coordinateInput)
            && EditPermission.isOperator(player);
    }

    public static String checkTarget(EntityPlayerMP player, World world, int x, int y, int z) {
        if (!world.blockExists(x, y, z)) return "powertoolclassic.machine_status.bind.not_loaded";
        final Block block = world.getBlock(x, y, z);
        if (block.isAir(world, x, y, z)) return "powertoolclassic.machine_status.bind.empty";
        if (block instanceof BlockMachineStatus) return "powertoolclassic.machine_status.bind.self";
        if (MachineStatusConfig.gtOwnerOnly && !EditPermission.isOperator(player)
            && !ownsMachine(player, world.getTileEntity(x, y, z))) {
            return "powertoolclassic.machine_status.bind.not_owner";
        }
        return null;
    }

    private static String checkDistance(TileMachineStatus display, int x, int y, int z) {
        final double dx = x - display.xCoord, dy = y - display.yCoord, dz = z - display.zCoord;
        final double max = MachineStatusConfig.maxLinkDistance;
        return dx * dx + dy * dy + dz * dz > max * max ? "powertoolclassic.machine_status.bind.too_far" : null;
    }

    // Blocks that are not GT machines have no owner to check; a GT machine whose owner cannot be read is refused.
    private static boolean ownsMachine(EntityPlayerMP player, TileEntity tile) {
        if (tile == null || !EditPermission.gregtechLoaded) return true;
        return GtInfoData.isOwnedBy(tile, player.getUniqueID(), player.getCommandSenderName());
    }

    public static boolean isOwner(UUID ownerId, String ownerName, UUID playerId, String playerName) {
        if (ownerId != null) return ownerId.equals(playerId);
        return ownerName != null && !ownerName.isEmpty() && ownerName.equalsIgnoreCase(playerName);
    }

    public static void bindOnPlace(EntityPlayerMP player, TileMachineStatus display, int side) {
        final ForgeDirection direction = ForgeDirection.getOrientation(side);
        final int clickedX = display.xCoord - direction.offsetX, clickedY = display.yCoord - direction.offsetY,
            clickedZ = display.zCoord - direction.offsetZ;
        if (checkTarget(player, display.getWorldObj(), clickedX, clickedY, clickedZ) != null) return;
        bind(player, display, clickedX, clickedY, clickedZ, true, true);
    }

    // A display that follows its support would silently switch machines when turned to another face.
    public static void onMountSideChanged(EntityPlayerMP player, TileMachineStatus display) {
        if (!display.isFollowingSupport()) return;
        final int side = display.settings.mountSide;
        final int x = PanelMount.supportX(display.xCoord, side), y = PanelMount.supportY(display.yCoord, side),
            z = PanelMount.supportZ(display.zCoord, side);
        if (!bind(player, display, x, y, z, true, true)) display.followSupport = false;
    }

    public static boolean bind(EntityPlayerMP player, TileMachineStatus display, int x, int y, int z, boolean report) {
        return bind(player, display, x, y, z, report, false);
    }

    public static boolean bind(EntityPlayerMP player, TileMachineStatus display, int x, int y, int z, boolean report,
        boolean followsSupport) {
        String problem = checkDistance(display, x, y, z);
        if (problem == null) problem = checkTarget(player, display.getWorldObj(), x, y, z);
        if (problem != null) {
            if (report) EditGate.tell(player, problem);
            return false;
        }
        display.bind(x, y, z, followsSupport);
        if (report) EditGate.tell(player, "powertoolclassic.machine_status.bound", x, y, z);
        return true;
    }

    public static void startRebind(EntityPlayerMP player, TileMachineStatus display) {
        final PendingRebind pending = new PendingRebind();
        pending.dimension = display.getWorldObj().provider.dimensionId;
        pending.x = display.xCoord;
        pending.y = display.yCoord;
        pending.z = display.zCoord;
        final int now = MinecraftServer.getServer()
            .getTickCounter();
        pending.expiresAt = now + REBIND_TIMEOUT_TICKS;
        PENDING_REBINDS.values()
            .removeIf(old -> old.expiresAt < now);
        PENDING_REBINDS.put(player.getUniqueID(), pending);
        EditGate.tell(player, "powertoolclassic.machine_status.rebind.start");
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onInteract(PlayerInteractEvent event) {
        if (event.world.isRemote || event.action != PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK) return;
        if (!(event.entityPlayer instanceof EntityPlayerMP player) || !player.isSneaking()) return;
        final PendingRebind pending = PENDING_REBINDS.get(player.getUniqueID());
        if (pending == null) return;
        if (pending.expiresAt < MinecraftServer.getServer()
            .getTickCounter() || pending.dimension != event.world.provider.dimensionId) {
            PENDING_REBINDS.remove(player.getUniqueID());
            return;
        }
        event.setCanceled(true);
        final World world = event.world;
        if (!world.blockExists(pending.x, pending.y, pending.z)
            || !(world.getTileEntity(pending.x, pending.y, pending.z) instanceof TileMachineStatus display)) {
            PENDING_REBINDS.remove(player.getUniqueID());
            return;
        }
        if (bind(player, display, event.x, event.y, event.z, true)) PENDING_REBINDS.remove(player.getUniqueID());
    }

    public static void onServerStopped() {
        PENDING_REBINDS.clear();
    }

    private static class PendingRebind {

        private int dimension, x, y, z;
        private int expiresAt;
    }
}
