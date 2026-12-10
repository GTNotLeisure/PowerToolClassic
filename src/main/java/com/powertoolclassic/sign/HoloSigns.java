package com.powertoolclassic.sign;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Consumer;

import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.common.config.Property;

import com.powertoolclassic.PowerToolClassic;
import com.powertoolclassic.network.PowerToolClassicNetwork;

import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;

public class HoloSigns {

    public static final String CONFIG_CATEGORY = "holographic_sign";
    public static final String PLACEHOLDER_REFRESH_TICKS = "placeholderRefreshTicks";
    public static final int PACKET_INTERACT = 10, PACKET_UPDATE = 11;

    public static Consumer<PacketSignInteract> interactHandler = message -> {};
    public static final Map<SignType, BlockHoloSign> BLOCKS = new EnumMap<>(SignType.class);

    public static final int DEFAULT_MAX_LINES = 10;
    public static int maxLines = DEFAULT_MAX_LINES;
    public static final int DEFAULT_MAX_LINE_LENGTH = 256;
    public static int maxLineLength = DEFAULT_MAX_LINE_LENGTH;
    public static final int DEFAULT_PLACEHOLDER_REFRESH_TICKS = 20;
    public static int placeholderRefreshTicks = DEFAULT_PLACEHOLDER_REFRESH_TICKS;
    public static final boolean DEFAULT_ALLOW_CLICK_COMMANDS = true;
    public static boolean allowClickCommands = DEFAULT_ALLOW_CLICK_COMMANDS;
    public static final boolean DEFAULT_CLICK_COMMANDS_NEED_OPERATOR_EDITOR = true;
    public static boolean clickCommandsNeedOperatorEditor = DEFAULT_CLICK_COMMANDS_NEED_OPERATOR_EDITOR;
    public static final String DEFAULT_LINK_PREFIX = "";
    public static String linkPrefix = DEFAULT_LINK_PREFIX;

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
        configuration.setCategoryComment(CONFIG_CATEGORY, "Holographic signs");
        maxLines = configuration.getInt(
            "maxLines",
            CONFIG_CATEGORY,
            DEFAULT_MAX_LINES,
            1,
            64,
            "Maximum number of text lines on one holographic sign.");
        maxLineLength = configuration.getInt(
            "maxLineLength",
            CONFIG_CATEGORY,
            DEFAULT_MAX_LINE_LENGTH,
            16,
            1024,
            "Maximum characters per line on plain signs and for the hyperlink sign text.");
        placeholderRefreshTicks = configuration.getInt(
            PLACEHOLDER_REFRESH_TICKS,
            CONFIG_CATEGORY,
            DEFAULT_PLACEHOLDER_REFRESH_TICKS,
            5,
            1200,
            "Ticks between refreshes of {online} and {score:...} placeholders.");
        allowClickCommands = configuration.getBoolean(
            "allowClickCommands",
            CONFIG_CATEGORY,
            DEFAULT_ALLOW_CLICK_COMMANDS,
            "Whether run_command click events on raw JSON signs run when a player right-clicks the sign. The command always runs with the clicking player's own permissions.");
        clickCommandsNeedOperatorEditor = configuration.getBoolean(
            "clickCommandsNeedOperatorEditor",
            CONFIG_CATEGORY,
            DEFAULT_CLICK_COMMANDS_NEED_OPERATOR_EDITOR,
            "Only run click commands on signs that were last edited by an operator.");
        final Property prefix = configuration.get(
            CONFIG_CATEGORY,
            "linkPrefix",
            DEFAULT_LINK_PREFIX,
            "Text drawn in front of the text of hyperlink signs. Formatting codes with the section sign are allowed.");
        linkPrefix = prefix.setRequiresWorldRestart(true)
            .getString();
    }
}
