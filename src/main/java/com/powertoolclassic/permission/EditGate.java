package com.powertoolclassic.permission;

import java.util.UUID;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.Packet;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.world.WorldServer;

import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;

public class EditGate {

    private static final long CONTENT_INTERVAL_MS = 250;
    // Editors send settings at most once a tick, but lag can deliver several in one server tick, so settings get a
    // budget per second instead of a fixed gap that would drop the last change.
    private static final int SETTINGS_PER_WINDOW = 40;
    private static final EditBudget SETTINGS = new EditBudget(SETTINGS_PER_WINDOW);
    private static final EditBudget RESYNCS = new EditBudget(SETTINGS_PER_WINDOW);
    private static final Object2LongOpenHashMap<UUID> LAST_CONTENT = new Object2LongOpenHashMap<>();

    static {
        LAST_CONTENT.defaultReturnValue(Long.MIN_VALUE);
    }

    public static final String NO_PERMISSION = "powertoolclassic.gui.no_permission";

    private EditGate() {}

    // A refused edit sends the real state back, so the editor does not keep showing its own preview.
    public static boolean mayEdit(EntityPlayerMP player, TileEntity tile, UUID owner) {
        if (EditPermission.canEditInRange(player, tile, owner)) return true;
        resync(player, tile);
        return false;
    }

    public static boolean contentTooFast(EntityPlayerMP player, TileEntity tile) {
        if (!isTooFast(LAST_CONTENT, player, CONTENT_INTERVAL_MS)) return false;
        tell(player, "powertoolclassic.gui.too_fast");
        resync(player, tile);
        return true;
    }

    public static boolean settingsTooFast(EntityPlayerMP player, TileEntity tile) {
        if (SETTINGS.take(player.getUniqueID(), System.currentTimeMillis())) return false;
        resync(player, tile);
        return true;
    }

    public static void tell(EntityPlayerMP player, String key, Object... args) {
        final ChatComponentTranslation message = new ChatComponentTranslation(key, args);
        message.getChatStyle()
            .setColor(EnumChatFormatting.YELLOW);
        player.addChatMessage(message);
    }

    // Only the refused player previewed the edit, so nobody else is sent the tile again. The packet can name any loaded
    // tile, so a player who does not have its chunk gets nothing.
    public static void resync(EntityPlayerMP player, TileEntity tile) {
        if (!(tile.getWorldObj() instanceof WorldServer world) || !world.getPlayerManager()
            .isPlayerWatchingChunk(player, tile.xCoord >> 4, tile.zCoord >> 4)
            || !RESYNCS.take(player.getUniqueID(), System.currentTimeMillis())) return;
        final Packet packet = tile.getDescriptionPacket();
        if (packet != null) player.playerNetServerHandler.sendPacket(packet);
    }

    private static boolean isTooFast(Object2LongOpenHashMap<UUID> last, EntityPlayerMP player, long interval) {
        final long now = System.currentTimeMillis();
        final long before = last.put(player.getUniqueID(), now);
        return before != Long.MIN_VALUE && now - before < interval;
    }

    public static void onServerStopped() {
        LAST_CONTENT.clear();
        SETTINGS.clear();
        RESYNCS.clear();
    }

    public static void forget(UUID player) {
        LAST_CONTENT.removeLong(player);
        SETTINGS.forget(player);
        RESYNCS.forget(player);
    }
}
