package com.powertoolclassic.glass;

import com.powertoolclassic.network.PowerToolClassicNetwork;

import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;

public class ExamineGlass {

    public static final String REGISTRY_NAME = "examine_holo_glass";
    public static final int PACKET_SELECTION = 30;

    public static ItemExamineGlass item;

    private ExamineGlass() {}

    public static void preInit() {
        item = new ItemExamineGlass();
        GameRegistry.registerItem(item, REGISTRY_NAME);
        PowerToolClassicNetwork.CHANNEL.registerMessage(
            PacketGlassSelection.Handler.class,
            PacketGlassSelection.class,
            PACKET_SELECTION,
            Side.SERVER);
    }
}
