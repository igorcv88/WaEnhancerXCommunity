package com.waenhancer.xposed.features.general;

/** Only the proximity level can be replaced. Screen-only flags cannot accompany a partial lock. */
final class ProximityLockPolicy {
    private static final int LEVEL_MASK = 0xffff;
    private static final int PROXIMITY = 0x20;
    private static final int PARTIAL = 1;
    private static final int SCREEN_FLAGS = 0x10000000 | 0x20000000;

    private ProximityLockPolicy() {}

    static int withoutScreenOff(int flags) {
        if ((flags & LEVEL_MASK) != PROXIMITY || (flags & SCREEN_FLAGS) != 0) return flags;
        return (flags & ~LEVEL_MASK) | PARTIAL;
    }
}
