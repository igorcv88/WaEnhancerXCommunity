package com.waenhancer.xposed.features.media;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class VerifiedVideoQualityTest {
    @Test public void unsetInvalidAndLegacySliderValuesMeanTheDefaultBudget() {
        // Legacy positions (30..90) never had an effect: they must not turn into a 90 MiB cap.
        for (float legacy : new float[]{Float.NaN, 0f, -5f, 30f, 60f, 90f, 99f}) {
            assertEquals(160, VerifiedVideoQuality.budgetMib(legacy));
        }
    }

    @Test public void explicitBudgetIsHonoredUpToTheHostMaximum() {
        assertEquals(100, VerifiedVideoQuality.budgetMib(100f));
        assertEquals(500, VerifiedVideoQuality.budgetMib(500f));
        assertEquals(1800, VerifiedVideoQuality.budgetMib(1800f));
        assertEquals(1800, VerifiedVideoQuality.budgetMib(5000f));
    }

    @Test public void nativeLimitLeavesRoomForTheObservedEncoderOvershoot() {
        for (int budget = 100; budget <= 1800; budget += 20) {
            int limit = VerifiedVideoQuality.nativeLimitMb(budget);
            // Native formula fits 95% of the limit; the encoder was seen to overshoot by 23.8%.
            double worstCaseMib = limit * 0.95 * 1.238;
            assertTrue(budget + " -> " + limit, worstCaseMib <= budget);
        }
        assertEquals(133, VerifiedVideoQuality.nativeLimitMb(160));
        // The default stays below the 189,480,326-byte file the server accepted.
        double defaultBytes = VerifiedVideoQuality.nativeLimitMb(160) * 0.95 * 1.238 * 1048576;
        assertTrue(defaultBytes < 189_480_326L);
    }

    @Test public void hdProfileKeepsSourceBitrateAndRaisesTheCeilingOnly() {
        var policy = VerifiedVideoQuality.specPolicy(1920, 5_000_000, false, 160, false);
        assertTrue(policy.keepsSourceBitrate());
        assertEquals(133, policy.limitMb());
        assertEquals(VerifiedVideoQuality.BITRATE_CEILING_BPS, policy.maxBitrate());
        // Real resolution off: the native edge and 1080p cap stay.
        assertEquals(1920, policy.maxEdge());
        assertFalse(policy.allow2160p());
    }

    @Test public void realResolutionLiftsTheEdgeAndAllow2160pWithoutLoweringNative() {
        var policy = VerifiedVideoQuality.specPolicy(1280, 5_000_000, false, 160, true);
        assertEquals(VerifiedVideoQuality.HD_MAX_EDGE, policy.maxEdge());
        assertTrue(policy.allow2160p());
        var larger = VerifiedVideoQuality.specPolicy(4096, 400_000_000, true, 800, false);
        assertEquals(4096, larger.maxEdge());
        assertEquals(400_000_000, larger.maxBitrate());
        assertTrue(larger.allow2160p());
        assertEquals(666, larger.limitMb());
    }

    @Test public void noPolicyValueEverFallsBelowTheNativeOnesForResolutionAndBitrate() {
        for (int edge : new int[]{640, 1280, 1920, 3840, 4096}) {
            for (int bitrate : new int[]{655_000, 24_000_000, Integer.MAX_VALUE}) {
                for (boolean real : new boolean[]{false, true}) {
                    var policy = VerifiedVideoQuality.specPolicy(edge, bitrate, false, 160, real);
                    assertTrue(policy.maxEdge() >= edge);
                    assertTrue(policy.maxBitrate() >= bitrate);
                }
            }
        }
    }

    @Test public void onlyTheBelowHdPresetsAreUpgraded() {
        for (int tier : new int[]{1, 2, 8, 9}) assertTrue(VerifiedVideoQuality.upgradesToHd(tier));
        for (int tier : new int[]{0, 3, 4, 5, 6, 7, 10, 11, 13}) {
            assertFalse(tier + "", VerifiedVideoQuality.upgradesToHd(tier));
        }
    }
}
