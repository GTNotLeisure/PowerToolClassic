package com.powertoolclassic.client.panel;

import java.util.List;
import java.util.function.LongSupplier;

import net.minecraft.client.Minecraft;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.Reference2LongMap;
import it.unimi.dsi.fastutil.objects.Reference2LongOpenHashMap;

public class VideoBudget {

    public interface Entry {

        /** When the entry was last drawn, in {@link Minecraft#getSystemTime()} milliseconds. */
        long lastUsed();

        /** Frees the entry's video memory; must end with {@link VideoBudget#remove}. */
        void free();
    }

    // An entry drawn within this time is on screen, so freeing it would only make it load again next frame.
    public static final long IN_USE_MS = 2000;

    // RGBA textures with mipmaps, which add a third on top of the full size.
    public static long textureBytes(int width, int height, int frames) {
        final long base = (long) width * height * frames * Integer.BYTES;
        return base + base / 3;
    }

    private final LongSupplier limitBytes;
    private final Reference2LongOpenHashMap<Entry> sizes = new Reference2LongOpenHashMap<>();
    public long usedBytes;

    public VideoBudget(LongSupplier limitBytes) {
        this.limitBytes = limitBytes;
    }

    public void add(Entry entry, long bytes) {
        usedBytes += bytes - sizes.put(entry, bytes);
    }

    public void remove(Entry entry) {
        if (sizes.containsKey(entry)) usedBytes -= sizes.removeLong(entry);
    }

    public int count() {
        return sizes.size();
    }

    // Whether makeRoom would succeed, without freeing anything.
    public boolean canMakeRoom(long needed, long now) {
        long left = usedBytes + needed - limitBytes.getAsLong();
        if (left <= 0) return true;
        for (Reference2LongMap.Entry<Entry> held : sizes.reference2LongEntrySet()) {
            if (now - held.getKey()
                .lastUsed() < IN_USE_MS) continue;
            left -= held.getLongValue();
            if (left <= 0) return true;
        }
        return false;
    }

    public boolean makeRoom(long needed) {
        final long limit = limitBytes.getAsLong();
        if (usedBytes + needed <= limit) return true;
        if (sizes.isEmpty()) return needed <= limit;
        final long now = Minecraft.getSystemTime();
        final List<Entry> oldestFirst = new ObjectArrayList<>(sizes.keySet());
        oldestFirst.sort((a, b) -> Long.compare(a.lastUsed(), b.lastUsed()));
        for (Entry oldest : oldestFirst) {
            if (usedBytes + needed <= limit) return true;
            if (now - oldest.lastUsed() < IN_USE_MS) return false;
            oldest.free();
        }
        return usedBytes + needed <= limit;
    }
}
