package com.powertoolclassic.panel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.lang.reflect.Field;
import java.nio.file.Path;
import java.util.Arrays;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.common.config.Configuration;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.powertoolclassic.recipe.TileRecipeDisplay.DisplaySettings;

import cpw.mods.fml.relauncher.FMLInjectionData;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

public class PlacementLimitsTest {

    @TempDir
    public Path folder;

    @AfterEach
    public void reset() {
        for (PlacementLimits limits : Arrays
            .asList(PlacementLimits.SIGN, PlacementLimits.RECIPE_DISPLAY, PlacementLimits.MACHINE_STATUS)) {
            limits.maxScale = PlacementLimits.DEFAULT_MAX_SCALE;
            limits.maxOffset = PlacementLimits.DEFAULT_MAX_OFFSET;
        }
    }

    private static DisplaySettings settings(int scale, int offset) {
        final DisplaySettings settings = new DisplaySettings();
        settings.scale = scale;
        settings.offsetX = offset;
        settings.offsetY = -offset;
        settings.offsetZ = offset;
        settings.rotation = 1000;
        return settings;
    }

    @Test
    public void clampDefaults() {
        final DisplaySettings settings = settings(10000, 10000);
        settings.clamp();
        assertEquals(400, settings.scale, "the default scale limit is 4x");
        assertEquals(400, settings.offsetX, "the default offset limit is 4 blocks");
        assertEquals(-400, settings.offsetY, "negative offsets are limited too");
        assertEquals(180, settings.rotation, "rotation keeps its own limit");
        final DisplaySettings small = settings(1, 0);
        small.clamp();
        assertEquals(PanelPlacement.MIN_SCALE, small.scale, "the scale never drops below the minimum");
    }

    @Test
    public void clampConfigured() {
        PlacementLimits.RECIPE_DISPLAY.maxScale = 2;
        PlacementLimits.RECIPE_DISPLAY.maxOffset = 1.5;
        final DisplaySettings settings = settings(10000, 10000);
        settings.clamp();
        assertEquals(200, settings.scale, "a configured scale limit applies");
        assertEquals(150, settings.offsetZ, "a configured offset limit applies");
    }

    @Test
    public void configFile() throws ReflectiveOperationException {
        // Forge's Configuration reads the game folder, which only FML sets.
        final Field home = FMLInjectionData.class.getDeclaredField("minecraftHome");
        home.setAccessible(true);
        home.set(null, folder.toFile());
        final File file = folder.resolve("powertoolclassic.cfg")
            .toFile();
        final Configuration first = new Configuration(file);
        final PlacementLimits limits = new PlacementLimits();
        limits.loadConfig(first, "recipe_display", 0.25, true);
        first.save();
        assertEquals(PlacementLimits.DEFAULT_MAX_SCALE, limits.maxScale, "a new config gets the default scale");
        assertEquals(PlacementLimits.DEFAULT_MAX_OFFSET, limits.maxOffset, "a new config gets the default offset");
        final Configuration edited = new Configuration(file);
        edited.get("recipe_display", "maxScale", 0.0)
            .set(100000.0);
        edited.get("recipe_display", "maxOffset", 0.0)
            .set(-3.0);
        limits.loadConfig(edited, "recipe_display", 0.25, true);
        assertEquals(PlacementLimits.MAX_CONFIG_SCALE, limits.maxScale, "an oversized scale in the file is capped");
        assertEquals(0, limits.maxOffset, "a negative offset in the file becomes 0");
        limits.maxScale = 2;
        limits.loadConfig(edited, "recipe_display", 0.25, false);
        assertEquals(2, limits.maxScale, "a client on another server keeps the limits that server sent");
    }

    @Test
    public void fitsShort() {
        final DisplaySettings settings = settings(0, 0);
        PlacementLimits.RECIPE_DISPLAY.maxScale = PlacementLimits.MAX_CONFIG_SCALE;
        PlacementLimits.RECIPE_DISPLAY.maxOffset = PlacementLimits.MAX_CONFIG_OFFSET;
        settings.scale = Integer.MAX_VALUE;
        settings.offsetX = Integer.MAX_VALUE;
        settings.clamp();
        final ByteBuf buf = Unpooled.buffer();
        settings.write(buf);
        final DisplaySettings read = DisplaySettings.read(buf);
        assertEquals(settings.scale, read.scale, "the largest allowed scale survives the network short");
        assertEquals(settings.offsetX, read.offsetX, "the largest allowed offset survives the network short");
    }

    @Test
    public void roundTrip() {
        final DisplaySettings settings = settings(150, 123);
        settings.rotation = -45;
        settings.lockDirection = true;
        settings.doubleSided = false;
        settings.itemTooltips = false;
        final ByteBuf buf = Unpooled.buffer();
        settings.write(buf);
        assertTrue(settings.sameAs(DisplaySettings.read(buf)), "settings survive the network");
        final NBTTagCompound tag = new NBTTagCompound();
        settings.write(tag);
        final DisplaySettings loaded = new DisplaySettings();
        loaded.read(tag);
        assertTrue(settings.sameAs(loaded), "settings survive saving");
    }

    @Test
    public void limitsPacket() {
        PlacementLimits.SIGN.maxScale = 7;
        PlacementLimits.MACHINE_STATUS.maxOffset = 9;
        final PlacementLimits.Packet sent = new PlacementLimits.Packet();
        final ByteBuf buf = Unpooled.buffer();
        sent.toBytes(buf);
        PlacementLimits.SIGN.maxScale = 1;
        PlacementLimits.MACHINE_STATUS.maxOffset = 1;
        final PlacementLimits.Packet received = new PlacementLimits.Packet();
        received.fromBytes(buf);
        new PlacementLimits.Packet.Handler().onMessage(received, null);
        assertEquals(7, PlacementLimits.SIGN.maxScale, "the client takes the server's sign scale limit");
        assertEquals(9, PlacementLimits.MACHINE_STATUS.maxOffset, "the client takes the server's status offset limit");
        PlacementLimits.restoreConfigured();
        assertEquals(
            PlacementLimits.DEFAULT_MAX_SCALE,
            PlacementLimits.SIGN.maxScale,
            "a local server restores the config");
        assertEquals(
            PlacementLimits.DEFAULT_MAX_OFFSET,
            PlacementLimits.MACHINE_STATUS.maxOffset,
            "a local server restores the config");
    }
}
