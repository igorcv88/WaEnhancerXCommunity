package com.waenhancer.theme;

/** Geometry of the native, clipped FMX blocks in window coordinates. */
public final class FmxHeaderPresentation {
    private FmxHeaderPresentation() {}

    public static boolean isExpanded(boolean searching, float upperAlpha, float lowerAlpha,
                                     int upperTop, int upperBottom, int lowerTop, int lowerBottom,
                                     int sharedWidth) {
        return !searching && upperAlpha > 0f && lowerAlpha > 0f && sharedWidth > 0
                && upperBottom > upperTop && lowerBottom > lowerTop
                && lowerTop >= upperTop && lowerBottom > upperBottom;
    }
}
