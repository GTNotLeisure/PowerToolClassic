package com.powertoolclassic.panel;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.File;
import java.nio.file.Path;

import net.minecraftforge.common.config.Configuration;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.powertoolclassic.GameFolder;
import com.powertoolclassic.imagedisplay.ImageDisplayConfig;
import com.powertoolclassic.itemdisplay.ItemDisplays;
import com.powertoolclassic.recipe.RecipeDisplays;
import com.powertoolclassic.recipe.RecipeSettingsTest;
import com.powertoolclassic.recipe.TileRecipeDisplay.RecipeSettings;
import com.powertoolclassic.sign.HoloSigns;
import com.powertoolclassic.status.MachineStatusConfig;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

public class PlacementLimitsTest {

    @TempDir
    public Path folder;

    @AfterEach
    public void reset() {
        PlacementLimits.forgetServer();
        HoloSigns.forgetServer();
        for (PlacementLimits limits : PlacementLimits.ALL) {
            if (limits == null) continue;
            limits.ownScale = PlacementLimits.DEFAULT_MAX_SCALE;
            limits.ownOffset = PlacementLimits.DEFAULT_MAX_OFFSET;
            limits.apply();
        }
    }

    @Test
    public void clampDefaults() {
        final RecipeSettings settings = RecipeSettingsTest.settings(10000, 10000);
        settings.clamp();
        assertEquals(400, settings.scale, "the default scale limit is 4x");
        assertEquals(400, settings.offsetX, "the default offset limit is 4 blocks");
        assertEquals(-400, settings.offsetY, "negative offsets are limited too");
        assertEquals(180, settings.rotation, "rotation keeps its own limit");
        final RecipeSettings small = RecipeSettingsTest.settings(1, 0);
        small.clamp();
        assertEquals(PanelPlacement.MIN_SCALE, small.scale, "the scale never drops below the minimum");
    }

    @Test
    public void clampConfigured() {
        RecipeDisplays.LIMITS.maxScale = 2;
        RecipeDisplays.LIMITS.maxOffset = 1.5;
        final RecipeSettings settings = RecipeSettingsTest.settings(10000, 10000);
        settings.clamp();
        assertEquals(200, settings.scale, "a configured scale limit applies");
        assertEquals(150, settings.offsetZ, "a configured offset limit applies");
    }

    @Test
    public void configFile() throws ReflectiveOperationException {
        GameFolder.use(folder);
        final File file = folder.resolve("powertoolclassic.cfg")
            .toFile();
        final Configuration first = new Configuration(file);
        final PlacementLimits limits = new PlacementLimits("recipe_display", 0.25);
        limits.loadConfig(first);
        first.save();
        assertEquals(PlacementLimits.DEFAULT_MAX_SCALE, limits.maxScale, "a new config gets the default scale");
        assertEquals(PlacementLimits.DEFAULT_MAX_OFFSET, limits.maxOffset, "a new config gets the default offset");
        final Configuration edited = new Configuration(file);
        edited.get("recipe_display", "maxScale", 0.0)
            .set(100000.0);
        edited.get("recipe_display", "maxOffset", 0.0)
            .set(-3.0);
        limits.loadConfig(edited);
        assertEquals(PlacementLimits.MAX_CONFIG_SCALE, limits.maxScale, "an oversized scale in the file is capped");
        assertEquals(0, limits.maxOffset, "a negative offset in the file becomes 0");
        limits.takeServer(2, 1);
        limits.loadConfig(edited);
        assertEquals(2, limits.maxScale, "a client on another server keeps the limits that server sent");
    }

    @Test
    public void limitsPacket() {
        HoloSigns.LIMITS.ownScale = 7;
        MachineStatusConfig.LIMITS.ownOffset = 9;
        HoloSigns.maxLines = 3;
        final ByteBuf buf = Unpooled.buffer();
        PacketLimits.ofThisSide()
            .toBytes(buf);
        HoloSigns.LIMITS.ownScale = 1;
        MachineStatusConfig.LIMITS.ownOffset = 1;
        HoloSigns.maxLines = HoloSigns.DEFAULT_MAX_LINES;
        final PacketLimits received = new PacketLimits();
        received.fromBytes(buf);
        received.apply();
        assertEquals(7, HoloSigns.LIMITS.maxScale, "the client takes the server's sign scale limit");
        assertEquals(9, MachineStatusConfig.LIMITS.maxOffset, "the client takes the server's status offset limit");
        assertEquals(3, HoloSigns.editorMaxLines(), "the sign editor takes the server's line limit");
        PlacementLimits.forgetServer();
        HoloSigns.forgetServer();
        assertEquals(1, HoloSigns.LIMITS.maxScale, "after leaving, this side's own config applies again");
        assertEquals(HoloSigns.DEFAULT_MAX_LINES, HoloSigns.editorMaxLines(), "after leaving, own line limit applies");
    }

    @Test
    public void shortPacket() {
        final ByteBuf buf = Unpooled.buffer();
        for (int i = 0; i < 8; i++) buf.writeDouble(i + 1);
        ImageDisplayConfig.LIMITS.ownScale = 2;
        ImageDisplayConfig.LIMITS.serverScale = 50;
        ImageDisplayConfig.LIMITS.apply();
        PlacementLimits.forgetServer();
        final PacketLimits received = new PacketLimits();
        received.fromBytes(buf);
        received.apply();
        assertEquals(4, received.placementCount, "a 0.1.3 server sends four kinds");
        assertEquals(7, ItemDisplays.LIMITS.maxScale, "the last kind it sends still applies");
        assertEquals(2, ImageDisplayConfig.LIMITS.maxScale, "a kind it does not send keeps this side's config");
        assertEquals(HoloSigns.DEFAULT_MAX_LINES, HoloSigns.editorMaxLines(), "a missing sign limit keeps this side's");
    }
}
