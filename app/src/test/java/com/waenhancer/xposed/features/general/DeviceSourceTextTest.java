package com.waenhancer.xposed.features.general;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class DeviceSourceTextTest {
    private static final String MARKED = "12:30" + DeviceSourceText.MARKER;

    @Test
    public void deviceIdsMapToPhoneLinkedOrUnknown() {
        assertEquals(DeviceSourceText.UNKNOWN, DeviceSourceText.kindOf(-1));
        assertEquals(DeviceSourceText.PRIMARY, DeviceSourceText.kindOf(0));
        assertEquals(DeviceSourceText.LINKED, DeviceSourceText.kindOf(7));
    }

    @Test
    public void stripRemovesTheMarkerWhereverItLanded() {
        assertEquals("12:30", DeviceSourceText.strip("12:30"));
        assertEquals("12:30", DeviceSourceText.strip(MARKED));
        assertEquals("Edited 12:30 x", DeviceSourceText.strip("Edited " + MARKED + " x"));
        assertEquals("", DeviceSourceText.strip(null));
    }

    @Test
    public void onlyOneTrailingMarkerIsCurrent() {
        assertTrue(DeviceSourceText.isCurrent(MARKED, DeviceSourceText.PRIMARY));
        assertFalse(DeviceSourceText.isCurrent("12:30", DeviceSourceText.LINKED));
        assertFalse(DeviceSourceText.isCurrent(MARKED + " x", DeviceSourceText.LINKED));
        assertFalse(DeviceSourceText.isCurrent(MARKED + DeviceSourceText.MARKER, DeviceSourceText.LINKED));
        // A recycled row whose new message has no known device must lose the old marker.
        assertFalse(DeviceSourceText.isCurrent(MARKED, DeviceSourceText.UNKNOWN));
        assertTrue(DeviceSourceText.isCurrent("12:30", DeviceSourceText.UNKNOWN));
    }
}
