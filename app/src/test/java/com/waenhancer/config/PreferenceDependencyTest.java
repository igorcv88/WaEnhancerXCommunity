package com.waenhancer.config;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.regex.Pattern;

import org.junit.Test;

/**
 * Send Blue Ticks upon Reply locks "hideread" by disabling it, and AndroidX then disables every
 * dependent of a disabled preference, even when it is checked. Nothing may depend on it.
 */
public class PreferenceDependencyTest {
    private static String read(String path) throws IOException {
        return new String(Files.readAllBytes(Paths.get("src/main/res/" + path)), StandardCharsets.UTF_8);
    }

    @Test
    public void nothingDependsOnTheLockableHideReadSwitch() throws IOException {
        for (String xml : new String[]{"xml/fragment_privacy.xml", "xml/embedded_settings_privacy.xml"}) {
            assertTrue(xml, read(xml).contains("\"hide_seen_view\""));
            assertFalse(xml, read(xml).contains("app:dependency=\"hideread\""));
        }
        assertFalse(Pattern.compile("\"dep\"\\s*:\\s*\"hideread\"")
                .matcher(read("raw/waex_settings_map.json")).find());
    }
}
