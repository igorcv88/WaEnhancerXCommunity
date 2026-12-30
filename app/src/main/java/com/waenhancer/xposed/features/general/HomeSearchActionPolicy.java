package com.waenhancer.xposed.features.general;

/** Pure decisions of the home search: toggle de-duplication and the raise of the pill. */
public final class HomeSearchActionPolicy {
    private HomeSearchActionPolicy() { }

    public static boolean isDuplicate(long nowMs, long previousMs) {
        return previousMs >= 0 && nowMs >= previousMs && nowMs - previousMs < 175;
    }

    /**
     * How far the pill travels up to sit centred on the header bar; 0 keeps it in place. All
     * values are window coordinates. The pill is a child of a page that clips at
     * {@code containerTop}, so it may not rise past that edge.
     */
    public static int raiseDistance(int pillTop, int pillHeight, int barTop, int barHeight, int containerTop) {
        if (pillHeight <= 0 || barHeight <= 0 || pillTop < barTop) return 0;
        int target = Math.max(containerTop, barTop + (barHeight - pillHeight) / 2);
        int distance = pillTop - target;
        // The pill rests right below the header; anything farther is an unknown layout.
        return distance > 0 && distance <= 3 * Math.max(pillHeight, barHeight) ? distance : 0;
    }
}
