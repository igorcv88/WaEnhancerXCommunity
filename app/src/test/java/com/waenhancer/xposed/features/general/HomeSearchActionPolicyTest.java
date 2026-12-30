package com.waenhancer.xposed.features.general;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class HomeSearchActionPolicyTest {
    @Test public void firstActionIsAlwaysAccepted() {
        assertFalse(HomeSearchActionPolicy.isDuplicate(1000, -1));
    }

    @Test public void repeatedCallbackFromSameTapIsIgnored() {
        assertTrue(HomeSearchActionPolicy.isDuplicate(1000, 1000));
        assertTrue(HomeSearchActionPolicy.isDuplicate(1174, 1000));
    }

    @Test public void laterTapCanCollapseTheBar() {
        assertFalse(HomeSearchActionPolicy.isDuplicate(1175, 1000));
        assertFalse(HomeSearchActionPolicy.isDuplicate(1450, 1000));
        assertFalse(HomeSearchActionPolicy.isDuplicate(800, 1000));
    }

    @Test public void pillRisesToTheCentreOfTheHeader() {
        // Header 128..296, pill 308..452, page starting at the header's top.
        assertEquals(168, HomeSearchActionPolicy.raiseDistance(308, 144, 128, 168, 128));
    }

    @Test public void pillNeverRisesPastTheEdgeThatClipsIt() {
        assertEquals(108, HomeSearchActionPolicy.raiseDistance(308, 144, 128, 168, 200));
        assertEquals(0, HomeSearchActionPolicy.raiseDistance(308, 144, 128, 168, 308));
    }

    @Test public void unknownGeometryKeepsThePillInPlace() {
        assertEquals(0, HomeSearchActionPolicy.raiseDistance(308, 0, 128, 168, 128));
        assertEquals(0, HomeSearchActionPolicy.raiseDistance(308, 144, 128, 0, 128));
        assertEquals(0, HomeSearchActionPolicy.raiseDistance(100, 144, 128, 168, 0));
        assertEquals(0, HomeSearchActionPolicy.raiseDistance(1800, 144, 128, 168, 128));
    }
}
