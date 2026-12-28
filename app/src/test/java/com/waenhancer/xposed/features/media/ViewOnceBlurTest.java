package com.waenhancer.xposed.features.media;

import static com.waenhancer.xposed.features.media.ViewOnceBlur.MODE_ALL;
import static com.waenhancer.xposed.features.media.ViewOnceBlur.MODE_CHAT;
import static com.waenhancer.xposed.features.media.ViewOnceBlur.MODE_OFF;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class ViewOnceBlurTest {
    private static final List<String> ANA = Arrays.asList("1@lid", "551@s.whatsapp.net");
    private static final List<String> BIA = Collections.singletonList("2@lid");

    private final Set<String> stored = new HashSet<>();
    private final ViewOnceBlur.Flags flags = new ViewOnceBlur.Flags() {
        @Override
        public boolean get(String key) {
            return stored.contains(key);
        }

        @Override
        public void set(String key, boolean value) {
            if (value) stored.add(key);
            else stored.remove(key);
        }
    };

    private boolean blurred(String mode, List<String> chat) {
        return ViewOnceBlur.isBlurred(mode, chat, flags);
    }

    @Test
    public void perConversationModeBlursOnlyChosenConversations() {
        assertTrue(ViewOnceBlur.setBlurred(MODE_CHAT, ANA, true, flags));
        assertTrue(blurred(MODE_CHAT, ANA));
        assertFalse(blurred(MODE_CHAT, BIA));
        assertFalse(blurred(MODE_OFF, ANA));
        ViewOnceBlur.setBlurred(MODE_CHAT, ANA, false, flags);
        assertFalse(blurred(MODE_CHAT, ANA));
        assertTrue(stored.isEmpty());
    }

    @Test
    public void allModeBlursEverythingExceptConversationsLeftClear() {
        assertTrue(blurred(MODE_ALL, BIA));
        assertTrue("an unidentified chat stays blurred", blurred(MODE_ALL, Collections.emptyList()));
        ViewOnceBlur.setBlurred(MODE_ALL, ANA, false, flags);
        assertFalse(blurred(MODE_ALL, ANA));
        assertTrue(blurred(MODE_ALL, BIA));
    }

    @Test
    public void eachModeKeepsItsOwnChoices() {
        ViewOnceBlur.setBlurred(MODE_CHAT, ANA, true, flags);
        ViewOnceBlur.setBlurred(MODE_ALL, ANA, false, flags);
        ViewOnceBlur.setBlurred(MODE_ALL, ANA, true, flags);
        assertTrue(blurred(MODE_CHAT, ANA));
        ViewOnceBlur.setBlurred(MODE_CHAT, ANA, false, flags);
        assertTrue(blurred(MODE_ALL, ANA));
    }

    @Test
    public void eitherJidFormFindsTheChoice() {
        ViewOnceBlur.setBlurred(MODE_CHAT, ANA, true, flags);
        assertTrue(blurred(MODE_CHAT, Collections.singletonList("1@lid")));
        assertTrue(blurred(MODE_CHAT, Collections.singletonList("551@s.whatsapp.net")));
    }

    @Test
    public void nothingIsStoredWithoutAConversationOrMode() {
        assertFalse(ViewOnceBlur.setBlurred(MODE_CHAT, Collections.emptyList(), true, flags));
        assertFalse(ViewOnceBlur.setBlurred(MODE_OFF, ANA, true, flags));
        assertTrue(stored.isEmpty());
    }

    @Test
    public void unknownModeReadsAsOff() {
        assertEquals(MODE_CHAT, ViewOnceBlur.mode(null));
        assertEquals(MODE_CHAT, ViewOnceBlur.mode("x"));
        assertEquals(MODE_OFF, ViewOnceBlur.mode(MODE_OFF));
        assertEquals(MODE_ALL, ViewOnceBlur.mode("all"));
    }
}
