package com.powertoolclassic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import net.minecraftforge.common.config.Configuration;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.powertoolclassic.recipe.RecipeDisplays;
import com.powertoolclassic.sign.HoloSigns;

import cpw.mods.fml.relauncher.FMLInjectionData;

public class ConfigMigrationTest {

    @TempDir
    public Path folder;

    @Test
    public void oldNames() throws IOException, ReflectiveOperationException {
        // Forge's Configuration reads the game folder, which only FML sets.
        final Field home = FMLInjectionData.class.getDeclaredField("minecraftHome");
        home.setAccessible(true);
        home.set(null, folder.toFile());
        final File file = folder.resolve("powertoolclassic.cfg")
            .toFile();
        Files
            .write(
                file.toPath(),
                ("signs {\n    B:allowClickCommands=false\n    I:placeholderInterval=60\n}\n"
                    + "recipe_display {\n    I:viewDistance=40\n    D:maxScale=2.0\n}\n")
                        .getBytes(StandardCharsets.UTF_8));
        final Configuration configuration = new Configuration(file);
        Config.migrate(configuration);
        assertFalse(configuration.hasCategory(Config.OLD_SIGN_CATEGORY), "the old sign category is gone");
        assertFalse(
            configuration.get(HoloSigns.CONFIG_CATEGORY, "allowClickCommands", true)
                .getBoolean(),
            "a turned-off click command switch stays off");
        assertEquals(
            60,
            configuration.get(HoloSigns.CONFIG_CATEGORY, HoloSigns.PLACEHOLDER_REFRESH_TICKS, 0)
                .getInt(),
            "the placeholder interval keeps its value under the new name");
        assertFalse(
            configuration.getCategory(HoloSigns.CONFIG_CATEGORY)
                .containsKey(Config.OLD_PLACEHOLDER_INTERVAL),
            "the old placeholder key is gone");
        assertFalse(
            configuration.getCategory(RecipeDisplays.CONFIG_CATEGORY)
                .containsKey(Config.VIEW_DISTANCE),
            "the per-kind view distance is dropped");
        assertEquals(
            2.0,
            configuration.get(RecipeDisplays.CONFIG_CATEGORY, "maxScale", 0.0)
                .getDouble(),
            "other recipe settings stay");
    }
}
