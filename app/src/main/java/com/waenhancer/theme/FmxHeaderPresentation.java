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

    public static float reveal(int visibleLowerHeight, int fullLowerHeight, float lowerAlpha) {
        if (fullLowerHeight <= 0) return 0f;
        return Math.max(0f, Math.min(1f, visibleLowerHeight / (float) fullLowerHeight)
                * Math.min(1f, lowerAlpha));
    }

    public static int interpolate(int compact, int expanded, float reveal) {
        return Math.round(compact + (expanded - compact) * reveal);
    }

    public static int avatarDiameter(int compactDiameter, float compactTextSize,
                                     float expandedTextSize, int nativeExpandedDiameter) {
        if (compactDiameter <= 0 || compactTextSize <= 0f || expandedTextSize <= 0f)
            return nativeExpandedDiameter;
        return Math.min(nativeExpandedDiameter, Math.max(1,
                Math.round(compactDiameter * expandedTextSize / compactTextSize)));
    }

    public static int alignedStart(int padding, int rowStart, int photoStart, int width, int endPadding) {
        return Math.max(0, Math.min(width - endPadding - 1, padding + photoStart - rowStart));
    }

    public static int sideInset(int width, int preferred) {
        return Math.min(preferred, Math.max(0, (width - 1) / 2));
    }

    /** Bridge brief recording gaps during a native backing handoff. */
    public static boolean holdBacking(boolean live, long lastLiveFrame, long now) {
        return live || lastLiveFrame >= 0L && now - lastLiveFrame <= 160L;
    }

    public record Padding(int start, int top, int end, int bottom) {
        public Padding reserve(int backWidth, int actionsWidth, int gap, int cardWidth) {
            int nextStart = Math.max(start, backWidth + gap);
            int nextEnd = actionsWidth > 0 ? Math.max(end, actionsWidth + gap) : end;
            if (nextStart + nextEnd >= cardWidth) return this;
            return new Padding(nextStart, Math.max(top, gap), nextEnd, bottom);
        }
    }
}
