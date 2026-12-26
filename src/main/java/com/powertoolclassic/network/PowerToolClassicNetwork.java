package com.powertoolclassic.network;

import com.gtnewhorizon.gtnhlib.util.ServerThreadUtil;
import com.powertoolclassic.PowerToolClassic;

import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.network.simpleimpl.SimpleNetworkWrapper;

public class PowerToolClassicNetwork {

    public static final SimpleNetworkWrapper CHANNEL = NetworkRegistry.INSTANCE
        .newSimpleChannel(PowerToolClassic.MODID);

    private PowerToolClassicNetwork() {}

    // Packet handlers already run on the server thread in FML 1.7.10; worker threads hand their results back here.
    public static void runOnServerThread(Runnable task) {
        try {
            ServerThreadUtil.addScheduledTask(task);
        } catch (IllegalStateException e) {
            PowerToolClassic.LOG.debug("Dropped a PowerToolClassic task that arrived while the server was stopping", e);
        }
    }
}
