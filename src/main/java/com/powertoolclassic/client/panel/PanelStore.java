package com.powertoolclassic.client.panel;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.function.BiConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.IReloadableResourceManager;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.WorldEvent;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import it.unimi.dsi.fastutil.objects.Reference2ObjectMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;

// Client-side panels of display tiles. A weak map would drop panels of unloaded tiles without freeing their
// video memory, so panels are released here once their tile is gone, idle too long, or over the count limit.
public class PanelStore<K extends TileEntity, P extends PanelStore.StoredPanel> {

    public interface StoredPanel {

        /** When the panel was last drawn, in the store's own time unit. */
        long lastUsed();

        /** Frees the panel's video memory. */
        void release();
    }

    protected final Reference2ObjectOpenHashMap<K, P> panels = new Reference2ObjectOpenHashMap<>();
    public final int maxPanels;
    public final long idleAfter, releaseAfter;
    private final List<K> idle = new ObjectArrayList<>();

    public PanelStore(int maxPanels, long idleAfter, long releaseAfter) {
        this.maxPanels = maxPanels;
        this.idleAfter = idleAfter;
        this.releaseAfter = releaseAfter;
    }

    // Also releases every panel after a language or resource pack change, so the text is drawn again.
    public void register() {
        MinecraftForge.EVENT_BUS.register(this);
        ((IReloadableResourceManager) Minecraft.getMinecraft()
            .getResourceManager()).registerReloadListener(manager -> releaseAll());
    }

    public P peek(K key) {
        return panels.get(key);
    }

    public void put(K key, P panel) {
        final P old = panels.put(key, panel);
        if (old != null && old != panel) old.release();
    }

    public Collection<P> values() {
        return panels.values();
    }

    public void sweep(World world, long now, BiConsumer<K, P> visitor) {
        evictOverflow(now);
        final ObjectIterator<Reference2ObjectMap.Entry<K, P>> iterator = panels.reference2ObjectEntrySet()
            .fastIterator();
        while (iterator.hasNext()) {
            final Reference2ObjectMap.Entry<K, P> entry = iterator.next();
            final K key = entry.getKey();
            final P panel = entry.getValue();
            if (now - panel.lastUsed() > releaseAfter || key.isInvalid() || key.getWorldObj() != world) {
                panel.release();
                iterator.remove();
                continue;
            }
            visitor.accept(key, panel);
        }
    }

    private void evictOverflow(long now) {
        int excess = panels.size() - maxPanels;
        if (excess <= 0) return;
        idle.clear();
        final ObjectIterator<Reference2ObjectMap.Entry<K, P>> iterator = panels.reference2ObjectEntrySet()
            .fastIterator();
        while (iterator.hasNext()) {
            final Reference2ObjectMap.Entry<K, P> entry = iterator.next();
            if (now - entry.getValue()
                .lastUsed() > idleAfter) idle.add(entry.getKey());
        }
        idle.sort(
            Comparator.comparingLong(
                key -> panels.get(key)
                    .lastUsed()));
        for (int i = 0; i < idle.size() && excess > 0; i++, excess--) {
            panels.remove(idle.get(i))
                .release();
        }
        idle.clear();
    }

    @SubscribeEvent
    public void onWorldUnload(WorldEvent.Unload event) {
        if (event.world.isRemote) releaseAll();
    }

    public void releaseAll() {
        for (P panel : panels.values()) panel.release();
        panels.clear();
    }
}
