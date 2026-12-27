package com.powertoolclassic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import net.minecraftforge.common.config.ConfigCategory;
import net.minecraftforge.common.config.Property;

import org.apache.commons.io.IOUtils;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.powertoolclassic.sign.SignPlaceholder;
import com.powertoolclassic.sign.SignPlaceholder.Argument;

public class LangFilesTest {

    private static final String FOLDER = "/assets/powertoolclassic/lang/";
    private static final Pattern PLACEHOLDER = Pattern.compile("%(?:\\d+\\$)?[sd]");

    @TempDir
    public Path folder;

    private static Map<String, String> read(String name) throws IOException {
        final Map<String, String> entries = new LinkedHashMap<>();
        try (InputStream in = LangFilesTest.class.getResourceAsStream(FOLDER + name)) {
            for (String line : IOUtils.toString(in, StandardCharsets.UTF_8)
                .split("\n")) {
                final String trimmed = line.trim();
                final int equals = trimmed.indexOf('=');
                if (trimmed.isEmpty() || trimmed.startsWith("#") || equals < 0) continue;
                entries.put(trimmed.substring(0, equals), trimmed.substring(equals + 1));
            }
        }
        return entries;
    }

    private static int placeholders(String text) {
        final Matcher matcher = PLACEHOLDER.matcher(text.replace("%%", ""));
        int count = 0;
        while (matcher.find()) count++;
        return count;
    }

    @Test
    public void sameKeys() throws IOException {
        final Map<String, String> english = read("en_US.lang"), chinese = read("zh_CN.lang");
        assertEquals(
            new TreeSet<>(english.keySet()),
            new TreeSet<>(chinese.keySet()),
            "both languages have the same keys");
        final List<String> mismatched = new ArrayList<>();
        for (Map.Entry<String, String> entry : english.entrySet()) {
            final String other = chinese.get(entry.getKey());
            if (other != null && placeholders(entry.getValue()) != placeholders(other)) mismatched.add(entry.getKey());
        }
        assertTrue(mismatched.isEmpty(), "placeholder counts differ: " + mismatched);
    }

    @Test
    public void placeholderDescriptions() throws IOException {
        final Map<String, String> english = read("en_US.lang");
        final List<String> missing = new ArrayList<>();
        for (SignPlaceholder placeholder : SignPlaceholder.values()) {
            final String key = "powertoolclassic.sign.placeholder." + placeholder.written;
            if (!english.containsKey(key)) missing.add(key);
            final String argument = english.get(key + ".argument");
            final boolean typed = placeholder.argument == Argument.HOLDER_AND_OBJECTIVE
                || placeholder.argument == Argument.OPTIONAL_TEXTS;
            if (typed != (argument != null && placeholder.argument.accepts(argument))) missing.add(key + ".argument");
        }
        assertTrue(missing.isEmpty(), "sign placeholders the list cannot show: " + missing);
    }

    @Test
    public void configLabels() throws IOException, ReflectiveOperationException {
        GameFolder.use(folder);
        Config.load(
            folder.resolve("powertoolclassic.cfg")
                .toFile());
        final Map<String, String> english = read("en_US.lang");
        final List<String> missing = new ArrayList<>();
        for (String name : Config.CATEGORIES) {
            final ConfigCategory category = Config.configuration.getCategory(name);
            if (!english.containsKey(category.getLanguagekey())) missing.add(category.getLanguagekey());
            for (Property property : category.values()) {
                final String key = property.getLanguageKey();
                if (!english.containsKey(key)) missing.add(key);
                if (!english.containsKey(key + ".tooltip")) missing.add(key + ".tooltip");
            }
        }
        assertTrue(missing.isEmpty(), "config entries without a label or tooltip: " + missing);
    }
}
