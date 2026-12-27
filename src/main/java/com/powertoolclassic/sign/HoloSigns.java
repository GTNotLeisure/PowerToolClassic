package com.powertoolclassic.sign;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.common.config.Property;

import com.google.common.base.CharMatcher;
import com.powertoolclassic.PowerToolClassic;
import com.powertoolclassic.network.PowerToolClassicNetwork;
import com.powertoolclassic.panel.PlacementLimits;

import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;

public class HoloSigns {

    public static final String CONFIG_CATEGORY = "holographic_sign";
    public static final PlacementLimits LIMITS = PlacementLimits.register(0, CONFIG_CATEGORY, 0);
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
    public static Set<SignPlaceholder> disabledPlaceholders = EnumSet.noneOf(SignPlaceholder.class);
    public static final boolean DEFAULT_ALLOW_CLICK_COMMANDS = true;
    public static boolean allowClickCommands = DEFAULT_ALLOW_CLICK_COMMANDS;
    public static final boolean DEFAULT_CLICK_COMMANDS_NEED_OPERATOR_EDITOR = true;
    public static boolean clickCommandsNeedOperatorEditor = DEFAULT_CLICK_COMMANDS_NEED_OPERATOR_EDITOR;
    public static final String DEFAULT_LINK_PREFIX = "";
    public static String linkPrefix = DEFAULT_LINK_PREFIX;
    public static final int DEFAULT_TEXT_EFFECT_DISTANCE = 32;
    public static int textEffectDistance = DEFAULT_TEXT_EFFECT_DISTANCE;
    // The connected server's limits, 0 when it did not send them; the editor uses them so nothing is cut on save.
    public static int serverMaxLines, serverMaxLineLength;

    public static int editorMaxLines() {
        return serverMaxLines > 0 ? serverMaxLines : maxLines;
    }

    public static int editorMaxLineLength() {
        return serverMaxLineLength > 0 ? serverMaxLineLength : maxLineLength;
    }

    public static void forgetServer() {
        serverMaxLines = 0;
        serverMaxLineLength = 0;
    }

    private static final CharMatcher PLACEHOLDER_NAME_PADDING = CharMatcher.anyOf("{} ");

    private HoloSigns() {}

    public static void preInit() {
        SignValues.preInit();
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
        LIMITS.loadConfig(configuration);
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
            "Ticks between refreshes of the placeholders on a sign. Those that cost more or change slowly are read less often: {tps}, {mspt}, {wirelessEU} and {pollution} every 5 seconds, {lastSeen:...}, {playtime:...} and {activeTime:...} every minute.");
        final Set<SignPlaceholder> disabled = EnumSet.noneOf(SignPlaceholder.class);
        for (String name : configuration.getStringList(
            "disabledPlaceholders",
            CONFIG_CATEGORY,
            new String[0],
            "Placeholders signs do not fill in, one name per line, for example tps or wirelessEU. Signs show them as they were written. {player} always works.")) {
            final SignPlaceholder placeholder = SignPlaceholder.byName(PLACEHOLDER_NAME_PADDING.trimFrom(name));
            if (placeholder != null) disabled.add(placeholder);
            else PowerToolClassic.LOG.warn("disabledPlaceholders lists {}, which is no sign placeholder", name);
        }
        disabledPlaceholders = disabled;
        allowClickCommands = configuration.getBoolean(
            "allowClickCommands",
            CONFIG_CATEGORY,
            DEFAULT_ALLOW_CLICK_COMMANDS,
            "Whether run_command click events on raw JSON signs run when a player right-clicks the sign. The command always runs with the clicking player's own permissions.");
        clickCommandsNeedOperatorEditor = configuration.getBoolean(
            "clickCommandsNeedOperatorEditor",
            CONFIG_CATEGORY,
            DEFAULT_CLICK_COMMANDS_NEED_OPERATOR_EDITOR,
            "Only run click commands on signs whose content was last changed by an operator, until another player changes anything on them.");
        textEffectDistance = configuration.getInt(
            "textEffectDistance",
            CONFIG_CATEGORY,
            DEFAULT_TEXT_EFFECT_DISTANCE,
            0,
            256,
            "Client only. Distance in blocks within which normal-sized signs draw GTNLLib text effects; larger signs reach up to twice as far. Further away, and when GTNLLib is missing, the effect markup is hidden and the text is drawn plain. 0 turns effects off.");
        final Property prefix = configuration.get(
            CONFIG_CATEGORY,
            "linkPrefix",
            DEFAULT_LINK_PREFIX,
            "Text drawn in front of the text of hyperlink signs. Formatting codes with the section sign are allowed.");
        linkPrefix = prefix.setRequiresWorldRestart(true)
            .getString();
    }
}
