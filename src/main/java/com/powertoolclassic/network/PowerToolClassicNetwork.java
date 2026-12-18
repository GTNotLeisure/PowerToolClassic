package com.powertoolclassic.network;

import com.gtnewhorizon.gtnhlib.util.ServerThreadUtil;
import com.powertoolclassic.PowerToolClassic;

import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.network.simpleimpl.SimpleNetworkWrapper;

public class PowerToolClassicNetwork {

    public static final SimpleNetworkWrapper CHANNEL = NetworkRegistry.INSTANCE
        .newSimpleChannel(PowerToolClassic.MODID);

    private PowerToolClassicNetwork() {}

    // FML 1.7.10 runs packet handlers on the network thread; worker threads hand results back here too.
    public static void runOnServerThread(Runnable task) {
        try {
            ServerThreadUtil.addScheduledTask(task);
        } catch (IllegalStateException e) {
            PowerToolClassic.LOG.debug("Dropped a PowerToolClassic task that arrived while the server was stopping", e);
        }
    }
}
