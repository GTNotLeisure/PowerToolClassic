package com.powertoolclassic.client.compat;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import net.minecraft.tileentity.TileEntity;

import com.powertoolclassic.PowerToolClassic;

import cpw.mods.fml.common.Loader;

public class ClientMods {

    public static final String NEI_MODID = "NotEnoughItems", CHROMATIC_TOOLTIPS_MODID = "chromatictooltips",
        GTNLLIB_MODID = "gtnllib";
    private static final String ANGELICA_BOUNDS_REGISTRY = "com.gtnewhorizons.angelica.rendering.TileEntityRenderBoundsRegistry";
    private static final String ANGELICA_SHADOW_RENDERER = "net.coderbot.iris.pipeline.ShadowRenderer";

    public static boolean neiLoaded, chromaticTooltipsLoaded, gtnlLibLoaded;
    private static Field shadowPass;

    private ClientMods() {}

    public static void init() {
        neiLoaded = Loader.isModLoaded(NEI_MODID);
        chromaticTooltipsLoaded = Loader.isModLoaded(CHROMATIC_TOOLTIPS_MODID);
        gtnlLibLoaded = Loader.isModLoaded(GTNLLIB_MODID);
        shadowPass = findShadowPassFlag();
        AngelicaText.init();
    }

    private static Field findShadowPassFlag() {
        try {
            return Class.forName(ANGELICA_SHADOW_RENDERER)
                .getField("ACTIVE");
        } catch (ClassNotFoundException e) {
            return null;
        } catch (ReflectiveOperationException | LinkageError e) {
            PowerToolClassic.LOG.warn("Angelica changed its shadow pass flag, displays are drawn into shadows too", e);
            return null;
        }
    }

    // Shader packs draw every tile entity again from the sun; displays cast no useful shadow and would also count
    // as seen from there, so they skip that pass.
    public static boolean isShadowPass() {
        final Field flag = shadowPass;
        if (flag == null) return false;
        try {
            return flag.getBoolean(null);
        } catch (IllegalAccessException | RuntimeException e) {
            shadowPass = null;
            PowerToolClassic.LOG.warn("Reading the Angelica shadow pass flag failed", e);
            return false;
        }
    }

    // Angelica bakes the render box and distance of a tile entity into its chunk section and keeps them until the
    // section is rebuilt; a display whose settings change its size must be read fresh every frame instead.
    @SafeVarargs
    public static void registerChangingBounds(Class<? extends TileEntity>... types) {
        final Method register;
        try {
            register = Class.forName(ANGELICA_BOUNDS_REGISTRY)
                .getMethod("registerDynamicClass", String.class);
        } catch (ClassNotFoundException e) {
            return;
        } catch (ReflectiveOperationException | LinkageError e) {
            PowerToolClassic.LOG
                .warn("Angelica changed its render bounds registry, displays may vanish at screen edges", e);
            return;
        }
        try {
            for (Class<? extends TileEntity> type : types) register.invoke(null, type.getName());
        } catch (ReflectiveOperationException | RuntimeException e) {
            PowerToolClassic.LOG.warn("Registering display render bounds with Angelica failed", e);
        }
    }
}
