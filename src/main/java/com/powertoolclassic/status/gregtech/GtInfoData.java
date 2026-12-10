package com.powertoolclassic.status.gregtech;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandleProxies;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodHandles.Lookup;
import java.lang.invoke.MethodType;
import java.lang.reflect.Constructor;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

import net.minecraft.tileentity.TileEntity;

import com.powertoolclassic.PowerToolClassic;
import com.powertoolclassic.status.ScannerInfo;
import com.powertoolclassic.status.StatusBinding;

import gregtech.api.interfaces.tileentity.IGregTechDeviceInformation;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.BaseMetaPipeEntity;
import gregtech.api.metatileentity.implementations.MTEMultiBlockBase;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import tectech.thing.metaTileEntity.multi.base.TTMultiblockBase;

public class GtInfoData {

    private static final String INFO_METHOD = "getInfoData";
    private static final ObjectOpenHashSet<String> FAILED_MACHINES = new ObjectOpenHashSet<>();

    private static List<CommonBase> commonBases;

    private GtInfoData() {}

    public static boolean isOwnedBy(TileEntity tile, UUID playerId, String playerName) {
        // GT pipes and cables keep no owner and report a stand-in name.
        if (!(tile instanceof IGregTechTileEntity machine) || tile instanceof BaseMetaPipeEntity) return true;
        return StatusBinding.isOwner(machine.getOwnerUuid(), machine.getOwnerName(), playerId, playerName);
    }

    public static List<String> collect(TileEntity tile, boolean hideCommonLines) {
        if (!(tile instanceof IGregTechDeviceInformation info)) return null;
        List<String> lines = new ObjectArrayList<>();
        try {
            if (!info.isGivingInformation()) return null;
            final String[] data = info.getInfoData();
            if (data != null) Collections.addAll(lines, data);
            if (hideCommonLines) lines = ScannerInfo.withoutCommon(lines, commonLines(tile));
            info.getExtraInfoData(lines);
        } catch (RuntimeException | LinkageError e) {
            logOnce(tile, e);
            return null;
        }
        return lines;
    }

    // Common lines may already be in the server language, so the base class is asked for them instead of matching text.
    private static List<String> commonLines(TileEntity tile) {
        if (!(tile instanceof IGregTechTileEntity machine) || !machine.canAccessData()) return Collections.emptyList();
        final Object meta = machine.getMetaTileEntity();
        for (CommonBase base : commonBases()) {
            if (!base.type.isInstance(meta)) continue;
            final String[] common = base.infoData.apply(meta);
            return common == null ? Collections.emptyList() : Arrays.asList(common);
        }
        return Collections.emptyList();
    }

    private static List<CommonBase> commonBases() {
        if (commonBases == null) {
            final List<CommonBase> bases = new ObjectArrayList<>();
            addCommonBase(bases, TTMultiblockBase.class);
            addCommonBase(bases, MTEMultiBlockBase.class);
            commonBases = bases;
        }
        return commonBases;
    }

    private static void addCommonBase(List<CommonBase> bases, Class<?> type) {
        try {
            bases.add(new CommonBase(type, nonVirtual(type, INFO_METHOD, String[].class)));
        } catch (ReflectiveOperationException | RuntimeException e) {
            PowerToolClassic.LOG
                .warn("Common scanner lines of {} cannot be told apart, so they stay visible", type.getName(), e);
        }
    }

    @SuppressWarnings("unchecked")
    public static <R> Function<Object, R> nonVirtual(Class<?> type, String method, Class<R> returnType)
        throws ReflectiveOperationException {
        final MethodHandle handle = privateLookup(type)
            .findSpecial(type, method, MethodType.methodType(returnType), type);
        return MethodHandleProxies.asInterfaceInstance(Function.class, handle);
    }

    private static Lookup privateLookup(Class<?> type) throws ReflectiveOperationException {
        try {
            return (Lookup) MethodHandles.class.getMethod("privateLookupIn", Class.class, Lookup.class)
                .invoke(null, type, MethodHandles.lookup());
        } catch (NoSuchMethodException e) {
            // Java 8 has no privateLookupIn; there the lookup constructor is still open to reflection.
            final Constructor<Lookup> constructor = Lookup.class.getDeclaredConstructor(Class.class, int.class);
            constructor.setAccessible(true);
            return constructor.newInstance(type, Lookup.PRIVATE);
        }
    }

    public static String decode(String line) {
        return IGregTechDeviceInformation.decode(line);
    }

    private static void logOnce(TileEntity tile, Throwable error) {
        final String name = tile.getClass()
            .getName();
        if (FAILED_MACHINES.add(name)) {
            PowerToolClassic.LOG.warn(
                "Reading scanner info of {} failed on a status display; later failures are not logged",
                name,
                error);
        }
    }

    private static class CommonBase {

        private final Class<?> type;
        private final Function<Object, String[]> infoData;

        private CommonBase(Class<?> type, Function<Object, String[]> infoData) {
            this.type = type;
            this.infoData = infoData;
        }
    }
}
