package com.powertoolclassic.permission;

import java.util.UUID;

import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;

public class EditBudget {

    public static final long WINDOW_MS = 1000;

    private final int perWindow;
    private final Object2LongOpenHashMap<UUID> windowStart = new Object2LongOpenHashMap<>();
    private final Object2IntOpenHashMap<UUID> used = new Object2IntOpenHashMap<>();

    public EditBudget(int perWindow) {
        this.perWindow = perWindow;
        windowStart.defaultReturnValue(Long.MIN_VALUE / 2);
    }

    public boolean take(UUID player, long now) {
        if (now - windowStart.getLong(player) >= WINDOW_MS) {
            windowStart.put(player, now);
            used.put(player, 0);
        }
        return used.addTo(player, 1) < perWindow;
    }

    public void forget(UUID player) {
        windowStart.removeLong(player);
        used.removeInt(player);
    }

    public void clear() {
        windowStart.clear();
        used.clear();
    }
}
