package com.powertoolclassic.itemdisplay;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraftforge.common.config.Configuration;

import com.powertoolclassic.PowerToolClassic;
import com.powertoolclassic.network.PowerToolClassicNetwork;
import com.powertoolclassic.panel.PacketOpenEditor;
import com.powertoolclassic.panel.PlacementLimits;

import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;

public class ItemDisplays {

    public static final int PACKET_UPDATE = 60;
    public static final String REGISTRY_NAME = "item_display", CONFIG_CATEGORY = REGISTRY_NAME;
    public static final PlacementLimits LIMITS = PlacementLimits
        .register(3, CONFIG_CATEGORY, PlacementLimits.PANEL_MIN_SCALE);

    public static BlockItemDisplay block;
    public static final int DEFAULT_TOOLTIP_DISTANCE = 24;
    public static int tooltipDistance = DEFAULT_TOOLTIP_DISTANCE;

    private ItemDisplays() {}

    public static void preInit() {
        block = new BlockItemDisplay();
        GameRegistry.registerBlock(block, ItemBlockItemDisplay.class, REGISTRY_NAME);
        GameRegistry.registerTileEntity(TileItemDisplay.class, PowerToolClassic.MODID + ":" + REGISTRY_NAME);
        PowerToolClassicNetwork.CHANNEL.registerMessage(
            PacketUpdateItemDisplay.Handler.class,
            PacketUpdateItemDisplay.class,
            PACKET_UPDATE,
            Side.SERVER);
    }

    public static void loadConfig(Configuration configuration) {
        LIMITS.loadConfig(configuration);
        configuration.setCategoryComment(CONFIG_CATEGORY, "Item display");
        tooltipDistance = configuration.getInt(
            "tooltipDistance",
            CONFIG_CATEGORY,
            DEFAULT_TOOLTIP_DISTANCE,
            4,
            256,
            "Client only: how far (in blocks) the tooltip of an item display of normal size is drawn. Larger displays stretch it up to twice as far, like general.viewDistance, plus the tooltip offset. Farther away only the item shows.");
    }

    public static void openSettings(EntityPlayerMP player, TileItemDisplay display) {
        PacketOpenEditor.send(player, display, 0);
    }
}
