package com.waenhancer.theme;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class FmxHeaderPresentationTest {
    @Test
    public void physicalExpandedGeometryAndDirectEntry() {
        assertTrue(expanded(false, 1f, 1f, 335, 568, 1440));
        // The top 27 pixels can be clipped by the native conversation root.
        assertTrue(FmxHeaderPresentation.isExpanded(false, 1f, 1f, 128, 335, 335, 568, 1440));
    }

    @Test
    public void inflatedButInvisibleOrClippedLowerBlockStaysCompact() {
        assertFalse(expanded(false, 1f, 0f, 335, 568, 1440));
        assertFalse(expanded(false, 0f, 1f, 335, 568, 1440));
        assertFalse(expanded(false, 1f, 1f, 335, 335, 1440));
        assertFalse(expanded(false, 1f, 1f, 335, 568, 0));
    }

    @Test
    public void lowerBlockBehindUpperBlockDoesNotCountAsExpanded() {
        assertFalse(expanded(false, 1f, 1f, 200, 335, 1440));
        assertFalse(expanded(false, 1f, 1f, 80, 350, 1440));
    }

    @Test
    public void interruptedAnimationAndSearchNeverLatchThePreviousState() {
        assertFalse(expanded(false, 1f, 0f, 335, 335, 1440));
        assertTrue(expanded(false, 0.6f, 0.2f, 335, 370, 1440));
        assertFalse(expanded(true, 0.6f, 0.2f, 335, 370, 1440));
        assertTrue(expanded(false, 1f, 0.1f, 330, 342, 1440));
        assertFalse(expanded(false, 1f, 0f, 335, 568, 1440));
        assertTrue(expanded(false, 1f, 1f, 335, 568, 1440));
    }

    private static boolean expanded(boolean searching, float upperAlpha, float lowerAlpha,
                                    int lowerTop, int lowerBottom, int sharedWidth) {
        return FmxHeaderPresentation.isExpanded(searching, upperAlpha, lowerAlpha,
                101, 335, lowerTop, lowerBottom, sharedWidth);
    }
}
