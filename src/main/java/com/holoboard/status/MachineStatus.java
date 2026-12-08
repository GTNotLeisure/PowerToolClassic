package com.holoboard.status;

import java.util.function.Consumer;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraftforge.common.MinecraftForge;

import com.holoboard.HoloBoard;
import com.holoboard.network.HoloBoardNetwork;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;

public class MachineStatus {

    public static final String WAILA_MODID = "Waila";
    public static final int PACKET_REQUEST = 20, PACKET_DATA = 21, PACKET_ACTION = 22, PACKET_OPEN_GUI = 23;

    public static BlockMachineStatus block;
    public static boolean wailaLoaded;
    public static Consumer<PacketStatusData> statusDataHandler = message -> {};
    public static Consumer<PacketOpenStatusGui> openGuiHandler = message -> {};

    private MachineStatus() {}

    public static void preInit() {
        block = new BlockMachineStatus();
        GameRegistry.registerBlock(block, ItemBlockMachineStatus.class, "machine_status");
        GameRegistry.registerTileEntity(TileMachineStatus.class, HoloBoard.MODID + ":machine_status");
        HoloBoardNetwork.CHANNEL
            .registerMessage(PacketStatusRequest.Handler.class, PacketStatusRequest.class, PACKET_REQUEST, Side.SERVER);
        HoloBoardNetwork.CHANNEL
            .registerMessage(PacketStatusData.Handler.class, PacketStatusData.class, PACKET_DATA, Side.CLIENT);
        HoloBoardNetwork.CHANNEL
            .registerMessage(PacketStatusAction.Handler.class, PacketStatusAction.class, PACKET_ACTION, Side.SERVER);
        HoloBoardNetwork.CHANNEL.registerMessage(
            PacketOpenStatusGui.Handler.class,
            PacketOpenStatusGui.class,
            PACKET_OPEN_GUI,
            Side.CLIENT);
    }

    public static void init() {
        wailaLoaded = Loader.isModLoaded(WAILA_MODID);
        final StatusServer server = new StatusServer();
        FMLCommonHandler.instance()
            .bus()
            .register(server);
        MinecraftForge.EVENT_BUS.register(server);
        MinecraftForge.EVENT_BUS.register(new StatusBinding());
        if (!wailaLoaded) HoloBoard.LOG.info("Waila is not installed, status displays show only basic information");
    }

    public static void onServerStopped() {
        StatusServer.onServerStopped();
        StatusBinding.onServerStopped();
    }

    public static void openSettings(EntityPlayerMP player, TileMachineStatus display) {
        HoloBoardNetwork.CHANNEL
            .sendTo(new PacketOpenStatusGui(display, StatusBinding.canEnterCoordinates(player)), player);
    }
}
