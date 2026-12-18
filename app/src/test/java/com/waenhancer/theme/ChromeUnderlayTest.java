package com.waenhancer.theme;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

/**
 * The header and composer panes record the wallpaper the screen shows. The floated chrome lies
 * partly outside WhatsApp's conversation_background view; recording only that view let the black
 * window substrate into the glass (a dark veil at 0% tint). Device report 2026-12-18.
 */
public class ChromeUnderlayTest {

    private static String read(String path) throws IOException {
        return new String(Files.readAllBytes(Paths.get(path)), StandardCharsets.UTF_8);
    }

    @Test public void panesRecordTheFullWindowWallpaperLayerFirst() throws IOException {
        String src = read("src/main/java/com/waenhancer/xposed/features/customization/ConversationGlassPanes.java");
        int start = src.indexOf("private static List<View> wallpaperOf(Screen screen)");
        assertTrue(start > 0);
        String body = src.substring(start, src.indexOf("return wallpaper == null", start));
        assertTrue("the continuity layer is preferred", body.contains("return Collections.singletonList(band);"));
        assertTrue("only once laid out", body.contains("band.getWidth() > 0 && band.getHeight() > 0"));
    }
}
