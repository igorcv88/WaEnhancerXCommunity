package com.waenhancer.xposed.features.media;

import android.graphics.Bitmap;
import android.util.LruCache;

import com.waenhancer.xposed.core.WppCore;

import java.util.List;

/**
 * Which conversations show view-once previews blurred, and the blurred bitmaps themselves.
 *
 * <p>The global mode is a public module setting. The per-conversation choice is made inside
 * WhatsApp and stays in its private preferences. Each mode keeps its own choices, so using "all
 * conversations" for a while does not lose the conversations chosen one by one.
 */
final class ViewOnceBlur {
    static final String PREFERENCE = "media_library_view_once_blur";
    static final String MODE_OFF = "off";
    static final String MODE_CHAT = "chat";
    static final String MODE_ALL = "all";

    /** Conversations blurred while the mode is {@link #MODE_CHAT}. */
    private static final String KEY_BLURRED = "waex_view_once_blurred:";
    /** Conversations left clear while the mode is {@link #MODE_ALL}. */
    private static final String KEY_CLEAR = "waex_view_once_clear:";
    private static final int UNAVAILABLE_COLOR = 0xFF3B4A54;
    private static final int MAX_SAMPLE = 256;

    /** Boolean flags by key; WhatsApp's private preferences in production. */
    interface Flags {
        boolean get(String key);

        void set(String key, boolean value);
    }

    static final Flags STORE = new Flags() {
        @Override
        public boolean get(String key) {
            return WppCore.getPrivBoolean(key, false);
        }

        @Override
        public void set(String key, boolean value) {
            if (value) WppCore.setPrivBoolean(key, true);
            else WppCore.removePrivKey(key);
        }
    };

    /** Small images (about 120 px); keyed like the clear thumbnails. */
    private static final LruCache<String, Bitmap> BLURRED = new LruCache<>(128);

    private ViewOnceBlur() { }

    /**
     * Missing or unknown values read as per conversation: nothing is blurred until the user picks a
     * conversation, and the menu item that does so is there without visiting the settings first.
     */
    static String mode(String preference) {
        return MODE_OFF.equals(preference) || MODE_ALL.equals(preference) ? preference : MODE_CHAT;
    }

    /** @param chat every known JID of the conversation (LID and phone form); may be empty */
    static boolean isBlurred(String mode, List<String> chat, Flags flags) {
        if (MODE_ALL.equals(mode)) return !any(KEY_CLEAR, chat, flags);
        return MODE_CHAT.equals(mode) && any(KEY_BLURRED, chat, flags);
    }

    /** @return whether the choice could be stored */
    static boolean setBlurred(String mode, List<String> chat, boolean blurred, Flags flags) {
        if (chat.isEmpty() || !MODE_ALL.equals(mode) && !MODE_CHAT.equals(mode)) return false;
        boolean all = MODE_ALL.equals(mode);
        for (String jid : chat) flags.set((all ? KEY_CLEAR : KEY_BLURRED) + jid, all != blurred);
        return true;
    }

    private static boolean any(String prefix, List<String> chat, Flags flags) {
        for (String jid : chat) {
            if (flags.get(prefix + jid)) return true;
        }
        return false;
    }

    /** The blurred form of a thumbnail; a plain colour when it cannot be made, never the photo. */
    static Bitmap blurred(String key, Bitmap clear) {
        Bitmap cached = BLURRED.get(key);
        if (cached != null) return cached;
        try {
            float scale = Math.min(1f, MAX_SAMPLE / (float) Math.max(clear.getWidth(), clear.getHeight()));
            Bitmap sample = scale == 1f ? clear : Bitmap.createScaledBitmap(clear,
                    Math.max(1, Math.round(clear.getWidth() * scale)),
                    Math.max(1, Math.round(clear.getHeight() * scale)), true);
            int width = sample.getWidth(), height = sample.getHeight();
            int[] pixels = new int[width * height];
            sample.getPixels(pixels, 0, width, 0, 0, width, height);
            if (sample != clear) sample.recycle();
            PreviewVeil veil = PreviewVeil.render(pixels, width, height);
            if (veil != null) {
                Bitmap result = Bitmap.createBitmap(veil.pixels, veil.width, veil.height, Bitmap.Config.ARGB_8888);
                BLURRED.put(key, result);
                return result;
            }
        } catch (Throwable failure) {
            MediaLibraryHook.STAGES.hit("view_once_blur_failed_" + failure.getClass().getSimpleName());
        }
        return Bitmap.createBitmap(new int[] { UNAVAILABLE_COLOR }, 1, 1, Bitmap.Config.ARGB_8888);
    }
}
