package com.waenhancer.xposed.features.media;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class VerifiedVideoBudgetTest {
    /** Largest file the server accepted on the observed route (bytes). */
    private static final long ACCEPTED_BYTES = 189_480_326L;
    /** Worst encoder overshoot of its requested bitrate observed on the device. */
    private static final double OBSERVED_OVERSHOOT = 1.238;

    private static double worstCaseBytes(int budgetMib, long durationMs, long audioBps) {
        int video = VerifiedVideoBudget.targetVideoBps(budgetMib, durationMs, audioBps);
        return (video * OBSERVED_OVERSHOOT + audioBps) * durationMs / 8000.0;
    }

    @Test public void storedSliderValuesMapToTheEffectiveBudget() {
        // Every legacy position (30..90) produced 90, so none may regress below it.
        assertEquals(90, VerifiedVideoBudget.budgetMib(30f));
        assertEquals(90, VerifiedVideoBudget.budgetMib(60f));
        assertEquals(90, VerifiedVideoBudget.budgetMib(90f));
        assertEquals(120, VerifiedVideoBudget.budgetMib(120f));
        assertEquals(160, VerifiedVideoBudget.budgetMib(160f));
        assertEquals(160, VerifiedVideoBudget.budgetMib(500f));
    }

    @Test public void unsetOrInvalidSliderMeansTheMaximumBudget() {
        assertEquals(160, VerifiedVideoBudget.budgetMib(Float.NaN));
        assertEquals(160, VerifiedVideoBudget.budgetMib(0f));
        assertEquals(160, VerifiedVideoBudget.budgetMib(-5f));
    }

    @Test public void unknownDurationAppliesNoCap() {
        assertEquals(0, VerifiedVideoBudget.targetVideoBps(160, 0, 256_000));
        assertEquals(0, VerifiedVideoBudget.targetVideoBps(160, -1, 256_000));
        assertEquals(0, VerifiedVideoBudget.targetVideoBps(0, 85_713, 256_000));
        assertEquals(20_400_000, VerifiedVideoBudget.capBitrate(20_400_000, 0));
    }

    @Test public void referenceClipFitsUnderTheAcceptedSize() {
        // 85.713 s, AAC 256 kbps: the clip that returned HTTP 413 at about 273 MB.
        int target = VerifiedVideoBudget.targetVideoBps(160, 85_713, 255_951);
        assertTrue("target " + target, target > 10_000_000 && target < 13_000_000);
        assertTrue(worstCaseBytes(160, 85_713, 255_951) < ACCEPTED_BYTES);
        // The previous request (24 Mbps ceiling -> 20.4 Mbps) was far over.
        assertTrue(target < 20_400_000);
    }

    @Test public void everyBudgetKeepsTheWorstCaseUnderTheAcceptedSize() {
        for (int mib = 90; mib <= 160; mib += 10) {
            for (long seconds : new long[]{20, 45, 60, 85, 120, 300, 900}) {
                assertTrue(mib + " MiB / " + seconds + " s",
                        worstCaseBytes(mib, seconds * 1000, 256_000) < ACCEPTED_BYTES);
            }
        }
    }

    @Test public void shortClipsAreNotConstrainedBelowTheHdCeiling() {
        // 10 s at 160 MiB allows far more than the 24 Mbps ceiling: the cap must not bind.
        int target = VerifiedVideoBudget.targetVideoBps(160, 10_000, 128_000);
        assertTrue(target > VerifiedVideoBudget.HD_MAX_BITRATE_BPS);
    }

    @Test public void veryLongVideosKeepTheHostBitrateFloorWithoutOverflow() {
        assertEquals(655_000, VerifiedVideoBudget.targetVideoBps(90, 4L * 3600 * 1000, 128_000));
        assertEquals(Integer.MAX_VALUE, VerifiedVideoBudget.targetVideoBps(160, 1, 0));
        // Long math: 160 MiB * 8 * 1000 would overflow an int by a wide margin.
        assertTrue(VerifiedVideoBudget.targetVideoBps(160, Long.MAX_VALUE, 0) > 0);
    }

    @Test public void audioAllowanceNeverDropsBelowTheHostConstant() {
        assertEquals(VerifiedVideoBudget.targetVideoBps(160, 60_000, 96_000),
                VerifiedVideoBudget.targetVideoBps(160, 60_000, 0));
        assertTrue(VerifiedVideoBudget.targetVideoBps(160, 60_000, 512_000)
                < VerifiedVideoBudget.targetVideoBps(160, 60_000, 96_000));
    }

    @Test public void bitrateIsOnlyEverLowered() {
        assertEquals(11_000_000, VerifiedVideoBudget.capBitrate(20_400_000, 11_000_000));
        assertEquals(8_000_000, VerifiedVideoBudget.capBitrate(8_000_000, 11_000_000));
        assertEquals(-1, VerifiedVideoBudget.capBitrate(-1, 11_000_000));
    }

    @Test public void realResolutionOffKeepsTheNativeEdgeAndAllow2160p() {
        var policy = VerifiedVideoBudget.specPolicy(1920, 5_000_000, false, 160, false);
        assertEquals(160, policy.limitMb());
        assertEquals(1920, policy.maxEdge());
        assertFalse(policy.allow2160p());
        assertEquals(VerifiedVideoBudget.HD_MAX_BITRATE_BPS, policy.maxBitrate());
    }

    @Test public void realResolutionLiftsTheEdgeAndAllow2160pWithoutLoweringNative() {
        var policy = VerifiedVideoBudget.specPolicy(1280, 5_000_000, false, 160, true);
        assertEquals(VerifiedVideoBudget.HD_MAX_EDGE, policy.maxEdge());
        assertTrue(policy.allow2160p());
        // A larger native edge or ceiling and an already-true flag are never reduced.
        var native2160 = VerifiedVideoBudget.specPolicy(4096, 40_000_000, true, 120, false);
        assertEquals(4096, native2160.maxEdge());
        assertEquals(40_000_000, native2160.maxBitrate());
        assertTrue(native2160.allow2160p());
        assertEquals(120, native2160.limitMb());
    }
}
