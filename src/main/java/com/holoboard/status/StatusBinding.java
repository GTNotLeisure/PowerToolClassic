package com.holoboard.status;

import java.util.Map;
import java.util.UUID;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

import com.holoboard.HoloBoard;
import com.holoboard.permission.EditPermission;

import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;

public class StatusBinding {

    private static final int REBIND_TIMEOUT_TICKS = 30 * 20;
    public static final String GT_OWNER_UUID = "mOwnerUuid", GT_OWNER_NAME = "mOwnerName";
    private static final Map<UUID, PendingRebind> PENDING_REBINDS = new Object2ObjectOpenHashMap<>();

    public static boolean canEnterCoordinates(EntityPlayer player) {
        if (MachineStatusConfig.COORDINATES_ALL.equals(MachineStatusConfig.coordinateInput)) return true;
        return MachineStatusConfig.COORDINATES_OPS.equals(MachineStatusConfig.coordinateInput)
            && EditPermission.isOperator(player);
    }

    public static void tell(EntityPlayerMP player, String key, Object... args) {
        final ChatComponentTranslation message = new ChatComponentTranslation(key, args);
        message.getChatStyle()
            .setColor(EnumChatFormatting.YELLOW);
        player.addChatMessage(message);
    }

    public static String checkTarget(EntityPlayerMP player, World world, int x, int y, int z) {
        if (!world.blockExists(x, y, z)) return "holoboard.machine_status.bind.not_loaded";
        final Block block = world.getBlock(x, y, z);
        if (block.isAir(world, x, y, z)) return "holoboard.machine_status.bind.empty";
        if (block instanceof BlockMachineStatus) return "holoboard.machine_status.bind.self";
        if (MachineStatusConfig.gtOwnerOnly && !EditPermission.isOperator(player)
            && !ownsMachine(player, world.getTileEntity(x, y, z))) {
            return "holoboard.machine_status.bind.not_owner";
        }
        return null;
    }

    private static String checkDistance(TileMachineStatus display, int x, int y, int z) {
        final double dx = x - display.xCoord, dy = y - display.yCoord, dz = z - display.zCoord;
        final double max = MachineStatusConfig.maxLinkDistance;
        return dx * dx + dy * dy + dz * dz > max * max ? "holoboard.machine_status.bind.too_far" : null;
    }

    // Blocks that are not GT machines have no owner to check; a GT machine whose owner cannot be read is refused.
    private static boolean ownsMachine(EntityPlayerMP player, TileEntity tile) {
        if (tile == null) return true;
        final NBTTagCompound tag = new NBTTagCompound();
        try {
            tile.writeToNBT(tag);
        } catch (RuntimeException e) {
            HoloBoard.LOG.warn("Reading the owner of {} failed", tile, e);
            return false;
        }
        return isOwnerInTag(tag, player.getUniqueID(), player.getCommandSenderName());
    }

    public static boolean isOwnerInTag(NBTTagCompound tag, UUID playerId, String playerName) {
        if (!tag.hasKey(GT_OWNER_UUID) && !tag.hasKey(GT_OWNER_NAME)) return true;
        final String uuid = tag.getString(GT_OWNER_UUID);
        if (!uuid.isEmpty()) return uuid.equalsIgnoreCase(playerId.toString());
        final String name = tag.getString(GT_OWNER_NAME);
        return !name.isEmpty() && name.equalsIgnoreCase(playerName);
    }

    public static void recordTarget(ItemStack stack, EntityPlayerMP player, World world, int x, int y, int z) {
        final String problem = checkTarget(player, world, x, y, z);
        if (problem != null) {
            tell(player, problem);
            return;
        }
        ItemBlockMachineStatus.recordTarget(stack, world.provider.dimensionId, x, y, z);
        player.inventoryContainer.detectAndSendChanges();
        tell(player, "holoboard.machine_status.recorded", x, y, z);
    }

    public static void bindOnPlace(ItemStack stack, EntityPlayerMP player, World world, int x, int y, int z, int side) {
        if (!(world.getTileEntity(x, y, z) instanceof TileMachineStatus display)) return;
        final NBTTagCompound recorded = ItemBlockMachineStatus.getRecordedTarget(stack);
        if (recorded != null) {
            if (recorded.getInteger(ItemBlockMachineStatus.TAG_DIMENSION) != world.provider.dimensionId) {
                tell(player, "holoboard.machine_status.bind.other_dimension");
                return;
            }
            bind(
                player,
                display,
                recorded.getInteger(ItemBlockMachineStatus.TAG_X),
                recorded.getInteger(ItemBlockMachineStatus.TAG_Y),
                recorded.getInteger(ItemBlockMachineStatus.TAG_Z),
                true);
            return;
        }
        final ForgeDirection direction = ForgeDirection.getOrientation(side);
        final int clickedX = x - direction.offsetX, clickedY = y - direction.offsetY, clickedZ = z - direction.offsetZ;
        if (checkTarget(player, world, clickedX, clickedY, clickedZ) != null) return;
        bind(player, display, clickedX, clickedY, clickedZ, true);
    }

    public static boolean bind(EntityPlayerMP player, TileMachineStatus display, int x, int y, int z, boolean report) {
        String problem = checkDistance(display, x, y, z);
        if (problem == null) problem = checkTarget(player, display.getWorldObj(), x, y, z);
        if (problem != null) {
            if (report) tell(player, problem);
            return false;
        }
        display.bind(x, y, z);
        if (report) tell(player, "holoboard.machine_status.bound", x, y, z);
        return true;
    }

    public static void startRebind(EntityPlayerMP player, TileMachineStatus display) {
        final PendingRebind pending = new PendingRebind();
        pending.dimension = display.getWorldObj().provider.dimensionId;
        pending.x = display.xCoord;
        pending.y = display.yCoord;
        pending.z = display.zCoord;
        pending.expiresAt = MinecraftServer.getServer()
            .getTickCounter() + REBIND_TIMEOUT_TICKS;
        PENDING_REBINDS.put(player.getUniqueID(), pending);
        tell(player, "holoboard.machine_status.rebind.start");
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
