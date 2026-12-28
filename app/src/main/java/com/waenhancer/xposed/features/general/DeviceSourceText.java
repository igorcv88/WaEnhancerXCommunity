package com.waenhancer.xposed.features.general;

/**
 * Text side of the message device indicator. The timestamp carries an invisible marker, and a
 * {@link com.waenhancer.xposed.utils.TextGlyphSpan} over that marker draws the glyph. If another
 * feature copies the timestamp as a plain string, the marker renders as nothing.
 */
public final class DeviceSourceText {
    /** Invisible separator + word joiner: never part of a formatted time. */
    static final String MARKER = "\u2063\u2060";

    public static final int UNKNOWN = -1;
    public static final int PRIMARY = 0;
    static final int LINKED = 1;

    private DeviceSourceText() { }

    public static int kindOf(int deviceId) {
        if (deviceId == 0) return PRIMARY;
        return deviceId > 0 ? LINKED : UNKNOWN;
    }

    static String strip(CharSequence text) {
        return text == null ? "" : text.toString().replace(MARKER, "");
    }

    /** Whether the text already ends in its only marker (or has none when the kind is unknown). */
    static boolean isCurrent(CharSequence text, int kind) {
        String value = text == null ? "" : text.toString();
        return value.equals(strip(value) + (kind == UNKNOWN ? "" : MARKER));
    }
}
