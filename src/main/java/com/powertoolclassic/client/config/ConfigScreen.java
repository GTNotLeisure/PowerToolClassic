package com.powertoolclassic.client.config;

import java.util.List;

import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraftforge.common.config.ConfigElement;
import net.minecraftforge.common.config.Configuration;

import com.powertoolclassic.Config;
import com.powertoolclassic.PowerToolClassic;

import cpw.mods.fml.client.config.GuiConfig;
import cpw.mods.fml.client.config.IConfigElement;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;

@SuppressWarnings("rawtypes")
public class ConfigScreen extends GuiConfig {

    public ConfigScreen(GuiScreen parent) {
        super(parent, elements(), PowerToolClassic.MODID, false, false, I18n.format(Config.LANG_PREFIX + "title"));
    }

    private static List<IConfigElement> elements() {
        final Configuration configuration = Config.configuration;
        final List<IConfigElement> elements = new ObjectArrayList<>(
            new ConfigElement(configuration.getCategory(Configuration.CATEGORY_GENERAL)).getChildElements());
        for (String name : Config.CATEGORIES) {
            if (!name.equals(Configuration.CATEGORY_GENERAL))
                elements.add(new ConfigElement(configuration.getCategory(name)));
        }
        return elements;
    }
}
