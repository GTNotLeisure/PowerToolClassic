package com.powertoolclassic.sign;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Consumer;

import net.minecraftforge.common.config.Configuration;

import com.powertoolclassic.PowerToolClassic;
import com.powertoolclassic.network.PowerToolClassicNetwork;

import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;

public class HoloSigns {

    public static final String CONFIG_CATEGORY = "signs";
    public static final int PACKET_INTERACT = 10, PACKET_UPDATE = 11;

    public static Consumer<PacketSignInteract> interactHandler = message -> {};
    public static final Map<SignType, BlockHoloSign> BLOCKS = new EnumMap<>(SignType.class);

    public static int maxLines = 10;
    public static int maxLineLength = 256;
    public static int placeholderInterval = 20;
    public static boolean allowClickCommands = true;
    public static boolean clickCommandsNeedOperatorEditor = true;
    public static String linkPrefix = "";

    private HoloSigns() {}

    public static void preInit() {
        for (SignType type : SignType.values()) {
            final BlockHoloSign block = new BlockHoloSign(type);
            GameRegistry.registerBlock(block, ItemBlockHoloSign.class, type.registryName);
            GameRegistry.registerTileEntity(
                type.createTile()
                    .getClass(),
                PowerToolClassic.MODID + ":" + type.registryName);
            BLOCKS.put(type, block);
        }
        PowerToolClassicNetwork.CHANNEL
            .registerMessage(PacketSignInteract.Handler.class, PacketSignInteract.class, PACKET_INTERACT, Side.CLIENT);
        PowerToolClassicNetwork.CHANNEL
            .registerMessage(PacketUpdateSign.Handler.class, PacketUpdateSign.class, PACKET_UPDATE, Side.SERVER);
    }

    public static void loadConfig(Configuration configuration) {
        maxLines = configuration.getInt(
            "maxLines",
            CONFIG_CATEGORY,
            maxLines,
            1,
            64,
            "Maximum number of text lines on one holographic sign.");
        maxLineLength = configuration.getInt(
            "maxLineLength",
            CONFIG_CATEGORY,
            maxLineLength,
            16,
            1024,
            "Maximum characters per line on plain signs and for the hyperlink sign text.");
        placeholderInterval = configuration.getInt(
            "placeholderInterval",
            CONFIG_CATEGORY,
            placeholderInterval,
            5,
            1200,
            "Ticks between refreshes of {online} and {score:...} placeholders.");
        allowClickCommands = configuration.getBoolean(
            "allowClickCommands",
            CONFIG_CATEGORY,
            allowClickCommands,
            "Whether run_command click events on raw JSON signs run when a player right-clicks the sign. The command always runs with the clicking player's own permissions.");
        clickCommandsNeedOperatorEditor = configuration.getBoolean(
            "clickCommandsNeedOperatorEditor",
            CONFIG_CATEGORY,
            clickCommandsNeedOperatorEditor,
            "Only run click commands on signs that were last edited by an operator.");
        linkPrefix = configuration.getString(
            "linkPrefix",
            CONFIG_CATEGORY,
            linkPrefix,
            "Text drawn in front of the text of hyperlink signs. Formatting codes with the section sign are allowed.");
    }
}
