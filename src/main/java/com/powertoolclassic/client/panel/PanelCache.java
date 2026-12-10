package com.powertoolclassic.client.panel;

import java.util.function.BiConsumer;
import java.util.function.Supplier;

import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;

import com.powertoolclassic.PowerToolClassic;

public class PanelCache<K extends TileEntity, P extends ScreenPanel> extends PanelStore<K, P> {

    public static final int SEEN_TICKS = 5;
    private static final int RELEASE_AFTER_TICKS = 200;
    private static final int MAX_RENDERS_PER_FRAME = 4;

    private final Supplier<P> factory;
    private long tick;

    public PanelCache(int maxPanels, Supplier<P> factory) {
        super(maxPanels, SEEN_TICKS, RELEASE_AFTER_TICKS);
        this.factory = factory;
    }

    public long now() {
        return tick;
    }

    public P get(K key) {
        final P existing = panels.get(key);
        if (existing != null) return existing;
        final P panel = factory.get();
        panel.lastSeenTick = panel.lastRenderedTick = tick;
        panels.put(key, panel);
        return panel;
    }

    public boolean isSeen(P panel) {
        return tick - panel.lastSeenTick <= SEEN_TICKS;
    }

    public void tick(World world, BiConsumer<K, P> visitor) {
        tick++;
        sweep(world, tick, (key, panel) -> { if (isSeen(panel)) visitor.accept(key, panel); });
    }

    public void paint(int background, String errorKey) {
        int renders = 0;
        for (P panel : panels.values()) {
            if (renders >= MAX_RENDERS_PER_FRAME) return;
            if (!isSeen(panel) || panel.content == null || panel.hidden) continue;
            if (!panel.dirty && panel.surface.getCanvas()
                .isReady()) continue;
            renders++;
            try {
                panel.surface.render(panel.content, panel.pixelsPerUnit(), background, panel.canvasFade);
            } catch (RuntimeException e) {
                PowerToolClassic.LOG.error("Drawing a panel failed", e);
                panel.content = PlainContent.message(StatCollector.translateToLocal(errorKey));
                continue;
            }
            panel.dirty = false;
        }
    }

}
