package com.powertoolclassic.permission;

import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;

import com.powertoolclassic.Config;
import com.powertoolclassic.network.PowerToolClassicNetwork;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent.PlayerLoggedInEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent.PlayerLoggedOutEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.relauncher.Side;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;

public class EditPermission {

    public static final String GT_MODID = "gregtech";
    public static final int PACKET_RIGHTS = 40;
    public static Consumer<PacketEditRights> rightsHandler = message -> {};
    public static final double EDIT_RANGE_SQ = 8 * 8;

    private static final int SYNC_INTERVAL_TICKS = 100;
    private static final Map<UUID, PacketEditRights> SENT_RIGHTS = new Object2ObjectOpenHashMap<>();

    private static boolean gtLoaded;
    private static int ticks;

    private EditPermission() {}

    public static void preInit() {
        gtLoaded = Loader.isModLoaded(GT_MODID);
        PowerToolClassicNetwork.CHANNEL
            .registerMessage(PacketEditRights.Handler.class, PacketEditRights.class, PACKET_RIGHTS, Side.CLIENT);
        FMLCommonHandler.instance()
            .bus()
            .register(new EditPermission());
    }

    public static void onServerStopped() {
        SENT_RIGHTS.clear();
    }

    public static boolean isOperator(EntityPlayer player) {
        return player instanceof EntityPlayerMP && MinecraftServer.getServer()
            .getConfigurationManager()
            .func_152596_g(player.getGameProfile());
    }

    public static UUID teamOf(UUID player) {
        if (player == null) return null;
        return gtLoaded ? GtTeams.leaderOf(player) : player;
    }

    public static boolean canEdit(EntityPlayer player, UUID owner) {
        if (isOperator(player)) return true;
        if (!Config.placerCanEdit || owner == null) return false;
        final UUID self = player.getUniqueID();
        return owner.equals(self) || teamOf(owner).equals(teamOf(self));
    }

    public static boolean isInRange(EntityPlayer player, TileEntity tile) {
        return player.getDistanceSq(tile.xCoord + 0.5, tile.yCoord + 0.5, tile.zCoord + 0.5) <= EDIT_RANGE_SQ;
    }

    public static boolean canEditInRange(EntityPlayer player, TileEntity tile, UUID owner) {
        return isInRange(player, tile) && canEdit(player, owner);
    }

    public static void writeUuid(NBTTagCompound tag, String mostKey, String leastKey, UUID id) {
        if (id == null) return;
        tag.setLong(mostKey, id.getMostSignificantBits());
        tag.setLong(leastKey, id.getLeastSignificantBits());
    }

    public static UUID readUuid(NBTTagCompound tag, String mostKey, String leastKey) {
        return tag.hasKey(mostKey) ? new UUID(tag.getLong(mostKey), tag.getLong(leastKey)) : null;
    }

    private static PacketEditRights rightsOf(EntityPlayerMP player) {
        return new PacketEditRights(teamOf(player.getUniqueID()), isOperator(player), Config.placerCanEdit);
    }

    private static void sync(EntityPlayerMP player, boolean force) {
        final PacketEditRights rights = rightsOf(player);
        final PacketEditRights sent = SENT_RIGHTS.get(player.getUniqueID());
        if (!force && rights.equals(sent)) return;
        SENT_RIGHTS.put(player.getUniqueID(), rights);
        PowerToolClassicNetwork.CHANNEL.sendTo(rights, player);
    }

    @SubscribeEvent
    public void onLogin(PlayerLoggedInEvent event) {
        if (event.player instanceof EntityPlayerMP player) sync(player, true);
    }

    @SubscribeEvent
    public void onLogout(PlayerLoggedOutEvent event) {
        SENT_RIGHTS.remove(event.player.getUniqueID());
        EditGate.forget(event.player.getUniqueID());
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || ++ticks < SYNC_INTERVAL_TICKS) return;
        ticks = 0;
        for (Object player : MinecraftServer.getServer()
            .getConfigurationManager().playerEntityList) {
            sync((EntityPlayerMP) player, false);
        }
    }
}
