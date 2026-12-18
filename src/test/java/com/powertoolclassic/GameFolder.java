package com.powertoolclassic;

import java.lang.reflect.Field;
import java.nio.file.Path;

import cpw.mods.fml.relauncher.FMLInjectionData;

public class GameFolder {

    private GameFolder() {}

    // Forge's Configuration reads the game folder, which only FML sets.
    public static void use(Path folder) throws ReflectiveOperationException {
        final Field home = FMLInjectionData.class.getDeclaredField("minecraftHome");
        home.setAccessible(true);
        home.set(null, folder.toFile());
    }
}
