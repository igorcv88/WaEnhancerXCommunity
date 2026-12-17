package com.waenhancer.xposed.features.media;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class VerifiedVideoQualityTest {
    @Test public void unsetInvalidAndLegacySliderValuesMeanNoCeiling() {
        // Legacy positions (30..90) never had an effect: they must not turn into a 90 MiB cap.
        assertEquals(1800, VerifiedVideoQuality.limitMib(Float.NaN));
        assertEquals(1800, VerifiedVideoQuality.limitMib(0f));
        assertEquals(1800, VerifiedVideoQuality.limitMib(-5f));
        assertEquals(1800, VerifiedVideoQuality.limitMib(30f));
        assertEquals(1800, VerifiedVideoQuality.limitMib(60f));
        assertEquals(1800, VerifiedVideoQuality.limitMib(90f));
        assertEquals(1800, VerifiedVideoQuality.limitMib(99f));
    }

    @Test public void explicitCeilingIsHonoredUpToTheHostMaximum() {
        assertEquals(100, VerifiedVideoQuality.limitMib(100f));
        assertEquals(500, VerifiedVideoQuality.limitMib(500f));
        assertEquals(1800, VerifiedVideoQuality.limitMib(1800f));
        assertEquals(1800, VerifiedVideoQuality.limitMib(5000f));
    }

    @Test public void hdProfileKeepsSourceBitrateAndRaisesTheCeilingOnly() {
        var policy = VerifiedVideoQuality.specPolicy(1920, 5_000_000, false, 1800, false);
        assertTrue(policy.keepsSourceBitrate());
        assertEquals(1800, policy.limitMb());
        assertEquals(VerifiedVideoQuality.BITRATE_CEILING_BPS, policy.maxBitrate());
        // Real resolution off: the native edge and 1080p cap stay.
        assertEquals(1920, policy.maxEdge());
        assertFalse(policy.allow2160p());
    }

    @Test public void realResolutionLiftsTheEdgeAndAllow2160pWithoutLoweringNative() {
        var policy = VerifiedVideoQuality.specPolicy(1280, 5_000_000, false, 1800, true);
        assertEquals(VerifiedVideoQuality.HD_MAX_EDGE, policy.maxEdge());
        assertTrue(policy.allow2160p());
        var larger = VerifiedVideoQuality.specPolicy(4096, 400_000_000, true, 800, false);
        assertEquals(4096, larger.maxEdge());
        assertEquals(400_000_000, larger.maxBitrate());
        assertTrue(larger.allow2160p());
        assertEquals(800, larger.limitMb());
    }

    @Test public void noPolicyValueEverFallsBelowTheNativeOnesForResolutionAndBitrate() {
        for (int edge : new int[]{640, 1280, 1920, 3840, 4096}) {
            for (int bitrate : new int[]{655_000, 24_000_000, Integer.MAX_VALUE}) {
                for (boolean real : new boolean[]{false, true}) {
                    var policy = VerifiedVideoQuality.specPolicy(edge, bitrate, false, 1800, real);
                    assertTrue(policy.maxEdge() >= edge);
                    assertTrue(policy.maxBitrate() >= bitrate);
                }
            }
        }
    }
}
