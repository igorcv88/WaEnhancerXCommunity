package com.waenhancer.xposed.features.general;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class ProximityLockPolicyTest {
    @Test public void changesOnlyCompatibleProximityLocks() {
        assertEquals(1, ProximityLockPolicy.withoutScreenOff(32));
        assertEquals(0x40000001, ProximityLockPolicy.withoutScreenOff(0x40000020));
        for (int flags : new int[]{0, 1, 6, 10, 26, 64, 0x10000020, 0x20000020}) {
            assertEquals(flags, ProximityLockPolicy.withoutScreenOff(flags));
        }
    }
}
