package com.holoboard.network;

import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

import com.holoboard.HoloBoard;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.network.simpleimpl.SimpleNetworkWrapper;

public class HoloBoardNetwork {

    public static final SimpleNetworkWrapper CHANNEL = NetworkRegistry.INSTANCE.newSimpleChannel(HoloBoard.MODID);

    private static final Queue<Runnable> SERVER_TASKS = new ConcurrentLinkedQueue<>();

    private HoloBoardNetwork() {}

    public static void register() {
        FMLCommonHandler.instance()
            .bus()
            .register(new HoloBoardNetwork());
    }

    // FML 1.7.10 runs packet handlers on the network thread.
    public static void runOnServerThread(Runnable task) {
        SERVER_TASKS.add(task);
    }

    public static void onServerStopped() {
        SERVER_TASKS.clear();
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        Runnable task;
        while ((task = SERVER_TASKS.poll()) != null) {
            try {
                task.run();
            } catch (RuntimeException e) {
                HoloBoard.LOG.error("A HoloBoard packet failed on the server", e);
            }
        }
    }
}
