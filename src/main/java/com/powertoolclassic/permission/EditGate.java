package com.powertoolclassic.permission;

import java.util.UUID;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.EnumChatFormatting;

import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;

public class EditGate {

    private static final long CONTENT_INTERVAL_MS = 250;
    // Editors send settings at most once a tick, but lag can deliver several in one server tick, so settings get a
    // budget per second instead of a fixed gap that would drop the last change.
    private static final long SETTINGS_WINDOW_MS = 1000;
    private static final int SETTINGS_PER_WINDOW = 40;
    private static final Object2LongOpenHashMap<UUID> LAST_CONTENT = new Object2LongOpenHashMap<>();
    private static final Object2LongOpenHashMap<UUID> SETTINGS_WINDOW = new Object2LongOpenHashMap<>();
    private static final Object2IntOpenHashMap<UUID> SETTINGS_COUNT = new Object2IntOpenHashMap<>();

    static {
        LAST_CONTENT.defaultReturnValue(Long.MIN_VALUE);
        SETTINGS_WINDOW.defaultReturnValue(Long.MIN_VALUE);
    }

    public static final String NO_PERMISSION = "powertoolclassic.gui.no_permission";

    private EditGate() {}

    // A refused edit sends the real state back, so the editor does not keep showing its own preview.
    public static boolean mayEdit(EntityPlayerMP player, TileEntity tile, UUID owner) {
        if (EditPermission.canEditInRange(player, tile, owner)) return true;
        resync(tile);
        return false;
    }

    public static boolean contentTooFast(EntityPlayerMP player, TileEntity tile) {
        if (!isTooFast(LAST_CONTENT, player, CONTENT_INTERVAL_MS)) return false;
        tell(player, "powertoolclassic.gui.too_fast");
        resync(tile);
        return true;
    }

    public static boolean settingsTooFast(EntityPlayerMP player, TileEntity tile) {
        final UUID id = player.getUniqueID();
        final long now = System.currentTimeMillis();
        if (now - SETTINGS_WINDOW.getLong(id) >= SETTINGS_WINDOW_MS) {
            SETTINGS_WINDOW.put(id, now);
            SETTINGS_COUNT.put(id, 0);
        }
        if (SETTINGS_COUNT.addTo(id, 1) < SETTINGS_PER_WINDOW) return false;
        resync(tile);
        return true;
    }

    public static void tell(EntityPlayerMP player, String key, Object... args) {
        final ChatComponentTranslation message = new ChatComponentTranslation(key, args);
        message.getChatStyle()
            .setColor(EnumChatFormatting.YELLOW);
        player.addChatMessage(message);
    }

    public static void resync(TileEntity tile) {
        if (tile.getWorldObj() != null) tile.getWorldObj()
            .markBlockForUpdate(tile.xCoord, tile.yCoord, tile.zCoord);
    }

    private static boolean isTooFast(Object2LongOpenHashMap<UUID> last, EntityPlayerMP player, long interval) {
        final long now = System.currentTimeMillis();
        final long before = last.put(player.getUniqueID(), now);
        return before != Long.MIN_VALUE && now - before < interval;
    }

    public static void onServerStopped() {
        LAST_CONTENT.clear();
        SETTINGS_WINDOW.clear();
        SETTINGS_COUNT.clear();
    }

    public static void forget(UUID player) {
        LAST_CONTENT.removeLong(player);
        SETTINGS_WINDOW.removeLong(player);
        SETTINGS_COUNT.removeInt(player);
    }
}
