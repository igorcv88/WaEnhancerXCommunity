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
    @Test public void selectedEncoderDeterminesSupportedRate() {
        // The unrelated 60-fps encoder must never influence a selected 30-fps codec.
        assertEquals(30, VerifiedVideoFrameRate.selectSupportedRate(60, fps -> fps <= 30));
        assertEquals(60, VerifiedVideoFrameRate.selectSupportedRate(60, fps -> fps <= 60));
        assertEquals(50, VerifiedVideoFrameRate.selectSupportedRate(60, fps -> fps <= 50));
        assertEquals(24, VerifiedVideoFrameRate.selectSupportedRate(60, fps -> fps <= 24));
        assertEquals(0, VerifiedVideoFrameRate.selectSupportedRate(60, fps -> false));
        assertEquals(24, VerifiedVideoFrameRate.selectSupportedRate(24, fps -> fps <= 60));
    }
}
