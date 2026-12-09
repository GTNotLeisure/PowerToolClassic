package com.powertoolclassic.status.waila;

import java.util.HashSet;
import java.util.List;
import java.util.Map;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

import com.powertoolclassic.PowerToolClassic;

import cpw.mods.fml.relauncher.ReflectionHelper;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import mcp.mobius.waila.api.IWailaDataProvider;
import mcp.mobius.waila.api.impl.ModuleRegistrar;
import mcp.mobius.waila.utils.AccessHelper;
import mcp.mobius.waila.utils.NBTUtil;

public class WailaServerBridge {

    public static final String TAG_X = "WailaX", TAG_Y = "WailaY", TAG_Z = "WailaZ", TAG_ID = "WailaID";

    private static final ObjectOpenHashSet<String> FAILED_PROVIDERS = new ObjectOpenHashSet<>();
    private static Map<Class<?>, String> tileNames;

    private WailaServerBridge() {}

    @SuppressWarnings({ "deprecation", "unchecked" })
    public static NBTTagCompound collect(EntityPlayerMP player, World world, TileEntity tile, int x, int y, int z) {
        final ModuleRegistrar registrar = ModuleRegistrar.instance();
        final Block block = world.getBlock(x, y, z);
        final boolean blockProviders = registrar.hasNBTProviders(block);
        final boolean tileProviders = registrar.hasNBTProviders(tile);
        final String tileName = getTileName(tile);
        NBTTagCompound tag = new NBTTagCompound();
        if (blockProviders || tileProviders) {
            tag.setInteger("x", x);
            tag.setInteger("y", y);
            tag.setInteger("z", z);
            if (tileName != null) tag.setString("id", tileName);
            tag = applyProviders(registrar.getNBTProviders(block), player, tile, tag, world, x, y, z);
            tag = applyProviders(registrar.getNBTProviders(tile), player, tile, tag, world, x, y, z);
        } else {
            // Waila takes a HashSet here.
            final HashSet<String> keys = new HashSet<>();
            if (registrar.hasSyncedNBTKeys(block)) keys.addAll(registrar.getSyncedNBTKeys(block));
            if (registrar.hasSyncedNBTKeys(tile)) keys.addAll(registrar.getSyncedNBTKeys(tile));
            if (keys.isEmpty()) return null;
            final NBTTagCompound full = new NBTTagCompound();
            tile.writeToNBT(full);
            tag = NBTUtil.createTag(full, keys);
        }
        if (tag == null) return null;
        tag.setInteger(TAG_X, x);
        tag.setInteger(TAG_Y, y);
        tag.setInteger(TAG_Z, z);
        if (tileName != null) tag.setString(TAG_ID, tileName);
        return tag;
    }

    private static NBTTagCompound applyProviders(Map<Integer, List<IWailaDataProvider>> providers,
        EntityPlayerMP player, TileEntity tile, NBTTagCompound tag, World world, int x, int y, int z) {
        NBTTagCompound result = tag;
        for (List<IWailaDataProvider> list : providers.values()) {
            if (list == null) continue;
            for (IWailaDataProvider provider : list) {
                try {
                    result = callProvider(provider, player, tile, result, world, x, y, z);
                } catch (RuntimeException | LinkageError e) {
                    logOnce(provider, e);
                }
                if (result == null) result = new NBTTagCompound();
            }
        }
        return result;
    }

    private static NBTTagCompound callProvider(IWailaDataProvider provider, EntityPlayerMP player, TileEntity tile,
        NBTTagCompound tag, World world, int x, int y, int z) {
        try {
            return provider.getNBTData(player, tile, tag, world, x, y, z);
        } catch (AbstractMethodError | NoSuchMethodError e) {
            try {
                return AccessHelper.getNBTData(provider, tile, tag, world, x, y, z);
            } catch (ReflectiveOperationException | SecurityException | IllegalArgumentException legacy) {
                logOnce(provider, legacy);
                return tag;
            }
        }
    }

    private static void logOnce(IWailaDataProvider provider, Throwable error) {
        if (FAILED_PROVIDERS.add(
            provider.getClass()
                .getName())) {
            PowerToolClassic.LOG.warn(
                "Waila NBT provider {} failed on a status display; later failures are not logged",
                provider.getClass()
                    .getName(),
                error);
        }
    }

    @SuppressWarnings("unchecked")
    private static String getTileName(TileEntity tile) {
        if (tileNames == null) {
            try {
                tileNames = ReflectionHelper
                    .getPrivateValue(TileEntity.class, null, "classToNameMap", "field_145853_j");
            } catch (RuntimeException e) {
                PowerToolClassic.LOG.warn("Reading the tile entity name map failed", e);
                return null;
            }
        }
        return tileNames == null ? null : tileNames.get(tile.getClass());
    }
}
