package com.waenhancer.theme;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class StickyDatePositionTest {
    @Test public void stripBehindTheHeaderMovesBelowItAndStaysThere() {
        // Owner capture 2026-12-30: strip at 128, header 131..299.
        StickyDatePosition strip = new StickyDatePosition();
        assertEquals(185f, strip.place(0f, 128f, 299f, 0f, 14f), 0f);
        assertEquals(185f, strip.place(185f, 128f, 299f, 0f, 14f), 0f);
        assertEquals(0f, strip.restore(185f), 0f);
    }

    @Test public void stripAlreadyBelowTheHeaderIsLeftAlone() {
        assertEquals(0f, new StickyDatePosition().place(0f, 320f, 299f, 0f, 14f), 0f);
    }

    @Test public void nativeAnimationKeepsItsOwnOffset() {
        StickyDatePosition strip = new StickyDatePosition();
        strip.place(0f, 128f, 299f, 0f, 14f);
        assertEquals(145f, strip.place(-40f, 128f, 299f, 0f, 14f), 0f);
        assertEquals(-40f, strip.restore(145f), 0f);
    }
}
