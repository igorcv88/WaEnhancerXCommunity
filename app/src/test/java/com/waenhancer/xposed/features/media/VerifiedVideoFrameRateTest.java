package com.waenhancer.xposed.features.media;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class VerifiedVideoFrameRateTest {
    @Test public void preservesSourceFrameRateUpTo60() {
        assertEquals(24, VerifiedVideoFrameRate.targetFps(24));
        assertEquals(30, VerifiedVideoFrameRate.targetFps(30));
        assertEquals(50, VerifiedVideoFrameRate.targetFps(50));
        assertEquals(59, VerifiedVideoFrameRate.targetFps(59));
        assertEquals(60, VerifiedVideoFrameRate.targetFps(60));
        assertEquals(60, VerifiedVideoFrameRate.targetFps(120));
    }

    @Test public void requests60WhenSourceMetadataIsMissingOrInvalid() {
        assertEquals(60, VerifiedVideoFrameRate.targetFps(null));
        assertEquals(60, VerifiedVideoFrameRate.targetFps(0));
        assertEquals(60, VerifiedVideoFrameRate.targetFps(-1));
        assertEquals(60, VerifiedVideoFrameRate.targetFps(241));
    }
}
