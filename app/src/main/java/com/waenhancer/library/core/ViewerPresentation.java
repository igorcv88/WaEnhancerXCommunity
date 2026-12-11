package com.waenhancer.library.core;

import java.util.Locale;

/**
 * Pure presentation logic for the media viewer and video thumbnails, kept independent of Android
 * so sizing, duration formatting, playback speeds, and sender display names are JVM-tested.
 */
public final class ViewerPresentation {
    public static final float[] PLAYBACK_SPEEDS = { 1.0f, 1.5f, 2.0f, 0.5f };

    private ViewerPresentation() { }

    /**
     * Scales {@code mediaWidth}×{@code mediaHeight} proportionally to fill as much of
     * {@code viewportWidth}×{@code viewportHeight} as possible without cropping or distortion.
     * Both small and large videos are scaled to fit the available viewport.
     */
    public static int[] fitSize(int mediaWidth, int mediaHeight, int viewportWidth, int viewportHeight) {
        if (mediaWidth <= 0 || mediaHeight <= 0 || viewportWidth <= 0 || viewportHeight <= 0) return null;
        double scale = Math.min(viewportWidth / (double) mediaWidth, viewportHeight / (double) mediaHeight);
        int width = Math.max(1, (int) Math.round(mediaWidth * scale));
        int height = Math.max(1, (int) Math.round(mediaHeight * scale));
        width = Math.min(width, viewportWidth);
        height = Math.min(height, viewportHeight);
        return new int[] { width, height };
    }

    /**
     * Compact thumbnail duration matching WhatsApp's native gallery format:
     * {@code 0:05}, {@code 0:25}, {@code 1:32}, {@code 1:02:15}. Empty string when unknown/zero.
     */
    public static String formatThumbDuration(long durationMs) {
        if (durationMs <= 0L) return "";
        long totalSeconds = Math.max(1L, (durationMs + 500L) / 1000L);
        long hours = totalSeconds / 3600L;
        long minutes = (totalSeconds % 3600L) / 60L;
        long seconds = totalSeconds % 60L;
        if (hours > 0L) {
            return String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds);
        }
        return String.format(Locale.ROOT, "%d:%02d", minutes, seconds);
    }

    /**
     * Player scrubber timestamp matching WhatsApp's native video player format:
     * {@code 00:03}, {@code 00:13}, {@code 01:32}, {@code 1:02:15}.
     */
    public static String formatPlayerTime(long positionMs) {
        long clamped = Math.max(0L, positionMs);
        long totalSeconds = clamped / 1000L;
        long hours = totalSeconds / 3600L;
        long minutes = (totalSeconds % 3600L) / 60L;
        long seconds = totalSeconds % 60L;
        if (hours > 0L) {
            return String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds);
        }
        return String.format(Locale.ROOT, "%02d:%02d", minutes, seconds);
    }

    /** Cycles through {@link #PLAYBACK_SPEEDS}: 1.0x -> 1.5x -> 2.0x -> 0.5x -> 1.0x. */
    public static float nextPlaybackSpeed(float current) {
        for (int i = 0; i < PLAYBACK_SPEEDS.length; i++) {
            if (Math.abs(PLAYBACK_SPEEDS[i] - current) < 0.05f) {
                return PLAYBACK_SPEEDS[(i + 1) % PLAYBACK_SPEEDS.length];
            }
        }
        return PLAYBACK_SPEEDS[0];
    }

    public static String formatSpeed(float speed) {
        return String.format(Locale.ROOT, "%.1fx", speed);
    }

    /**
     * Resolves a human-readable sender label for the viewer top bar:
     * <ul>
     *   <li>Own messages use WhatsApp's convention ({@code youLabel}, e.g. "You" / "Você").</li>
     *   <li>Direct chats prefer a valid display name ({@code chatTitle}) when available.</li>
     *   <li>Group chats ({@code @g.us}) never reuse the group's {@code chatTitle} as the sender;
     *   they resolve the sending participant from {@code senderJid}.</li>
     *   <li>Never exposes a raw JID suffix like {@code @s.whatsapp.net}, {@code @lid}, or
     *   {@code @g.us}.</li>
     * </ul>
     */
    public static String senderLabel(boolean fromMe, String chatTitle, String senderJid, String chatJid,
                                     String chatAltJid, String youLabel) {
        if (fromMe) {
            return youLabel != null && !youLabel.trim().isEmpty() ? youLabel.trim() : "You";
        }
        boolean isGroup = isGroupJid(chatJid) || isGroupJid(chatAltJid);
        if (isGroup) {
            String participant = extractReadablePhone(senderJid);
            return participant != null ? participant : "";
        }
        if (chatTitle != null && !chatTitle.trim().isEmpty() && !looksLikeRawJid(chatTitle.trim())) {
            return chatTitle.trim();
        }
        String phone = extractReadablePhone(senderJid);
        if (phone == null) phone = extractReadablePhone(chatAltJid);
        if (phone == null) phone = extractReadablePhone(chatJid);
        return phone != null ? phone : "";
    }

    private static boolean isGroupJid(String jid) {
        return jid != null && jid.endsWith("@g.us");
    }

    private static boolean looksLikeRawJid(String value) {
        return value.endsWith("@s.whatsapp.net") || value.endsWith("@lid")
                || value.endsWith("@g.us") || value.endsWith("@broadcast");
    }

    private static String extractReadablePhone(String jid) {
        if (jid == null || jid.isEmpty()) return null;
        if (jid.endsWith("@lid") || jid.endsWith("@g.us") || jid.endsWith("@broadcast")) return null;
        int at = jid.indexOf('@');
        String user = at > 0 ? jid.substring(0, at) : jid;
        int colon = user.indexOf(':');
        if (colon > 0) user = user.substring(0, colon);
        int dot = user.indexOf('.');
        if (dot > 0) user = user.substring(0, dot);
        if (user.isEmpty()) return null;
        boolean digitsOnly = true;
        for (int i = 0; i < user.length(); i++) {
            if (!Character.isDigit(user.charAt(i))) {
                digitsOnly = false;
                break;
            }
        }
        return digitsOnly ? "+" + user : user;
    }
}
