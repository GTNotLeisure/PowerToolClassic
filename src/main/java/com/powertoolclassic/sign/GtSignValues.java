package com.powertoolclassic.sign;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.Locale;
import java.util.UUID;

import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;

import gregtech.common.misc.WirelessNetworkManager;
import gregtech.common.misc.spaceprojects.SpaceProjectManager;
import gregtech.common.pollution.Pollution;

// Only loaded when GregTech is present.
public class GtSignValues {

    private static final BigInteger LARGEST_IN_FULL = BigInteger.valueOf(999_999);

    private GtSignValues() {}

    // Reading the network of a player without a team would create one; such a player never stored anything.
    public static String wirelessEu(UUID owner) {
        if (owner == null) return SignText.MISSING;
        return shortNumber(
            SpaceProjectManager.spaceTeams.containsKey(owner) ? WirelessNetworkManager.getUserEU(owner)
                : BigInteger.ZERO);
    }

    public static String shortNumber(BigInteger value) {
        if (value.abs()
            .compareTo(LARGEST_IN_FULL) <= 0) return value.toString();
        return String.format(Locale.ROOT, "%.2e", new BigDecimal(value))
            .replaceFirst("e\\+0?", "e");
    }

    public static String pollution(World world, int x, int z) {
        final Chunk chunk = world.getChunkFromBlockCoords(x, z);
        return String.valueOf(Pollution.hasPollution(chunk) ? Pollution.getPollution(chunk) : 0);
    }
}
