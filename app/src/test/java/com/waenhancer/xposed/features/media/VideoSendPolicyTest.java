package com.waenhancer.xposed.features.media;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

public class VideoSendPolicyTest {
    private static final VideoSendPolicy.Support ANY = (w, h, fps) -> true;
    private static final VideoSendPolicy.Support UP_TO_1080P60 =
            (w, h, fps) -> Math.max(w, h) <= 1920 || fps <= 30;

    @Test public void observed72001BudgetsRemainReproducible() {
        // These are policy fixtures, not measurements of encoded bytes or receiver acceptance.
        assertEquals(80_644_382, VideoSendPolicy.videoBitrateBps(160, 16_278));
        assertEquals(65_035_791, VideoSendPolicy.encoderRequestCap(80_644_382, 80_644_382));
        assertEquals(3840, VideoSendPolicy.maxEdge(2160, 3840, 80_644_382, 119_944_357, 60, true, ANY));
        assertEquals(24_751_151, VideoSendPolicy.videoBitrateBps(160, 52_801));
        assertEquals(30_978_939, VideoSendPolicy.videoBitrateBps(200, 52_801));
        assertEquals(24_983_015, VideoSendPolicy.encoderRequestCap(30_978_939, 30_978_939));
        assertEquals(3840, VideoSendPolicy.maxEdge(2160, 3840, 30_978_939, 119_944_357, 60, true, ANY));
        // The 180 MiB case was simulated, not encoded on the device.
        assertEquals(27_865_045, VideoSendPolicy.videoBitrateBps(180, 52_801));
    }

    @Test public void uncertaintyBandKeepsAdjacentDurationsTogether() {
        int before = VideoSendPolicy.videoBitrateBps(160, 52_522);
        int after = VideoSendPolicy.videoBitrateBps(160, 52_523);
        assertEquals(24_883_481, before);
        assertEquals(24_883_004, after);
        assertEquals(3840, VideoSendPolicy.maxEdge(2160, 3840, before, 119_944_357, 60, true, ANY));
        assertEquals(1920, VideoSendPolicy.maxEdge(2160, 3840, after, 119_944_357, 60, true, ANY));
        assertEquals(3840, VideoSendPolicy.maxEdge(2160, 3840, after, 119_944_357, 60, true, ANY, true));
    }

    @Test public void nearThresholdRequiresAHostCandidateWithoutIncreasingBudget() {
        int rate = VideoSendPolicy.videoBitrateBps(160, 52_801);
        assertEquals(1920, VideoSendPolicy.maxEdge(2160, 3840, rate, 119_944_357, 60, true, ANY));
        assertEquals(3840, VideoSendPolicy.maxEdge(2160, 3840, rate, 119_944_357, 60, true, ANY, true));
        assertEquals(1920, VideoSendPolicy.maxEdge(2160, 3840, rate, 119_944_357, 60, true, UP_TO_1080P60, true));
        assertEquals(1920, VideoSendPolicy.maxEdge(2160, 3840, rate, 0, 60, true, ANY, true));
        assertEquals(209_715_200L, VideoSendPolicy.budgetBytes(200));
        assertEquals(0, VideoSendPolicy.effectiveDurationMs(5000, 4500, 4200));
        assertEquals(500, VideoSendPolicy.effectiveDurationMs(5000, 4500, 5500));
    }

    @Test public void copyCarriesTrimAcrossEqualButIndependentJobs() {
        var decisions = new VideoSendPolicy.Decisions();
        Object a = new String("same"), b = new String("same"), copy = new Object();
        decisions.put(a, 16278);
        decisions.put(b, 52801);
        decisions.copy(a, copy);
        decisions.put(a, 0);
        assertEquals(Long.valueOf(16278), decisions.get(copy));
        assertEquals(Long.valueOf(52801), decisions.get(b));
        assertEquals(Long.valueOf(0), decisions.get(a));
        assertEquals(null, decisions.get(new Object()));
    }

    @Test public void longDurationReportsInfeasibleRatherThanExceedingBudget() {
        assertEquals(15_186_327, VideoSendPolicy.videoBitrateBps(160, 85_710));
        assertEquals(0, VideoSendPolicy.videoBitrateBps(160, 1_500_000));
        assertEquals(0, VideoSendPolicy.videoBitrateBps(Integer.MAX_VALUE, 1));
        assertEquals(VideoSendPolicy.BudgetStatus.INFEASIBLE, VideoSendPolicy.budget(160, 1_500_000).status());
        assertEquals(VideoSendPolicy.BudgetStatus.INVALID, VideoSendPolicy.budget(160, 0).status());
        assertEquals(VideoSendPolicy.BudgetStatus.FEASIBLE, VideoSendPolicy.budget(160, 1_133_908).status());
        assertEquals(VideoSendPolicy.BudgetStatus.INFEASIBLE, VideoSendPolicy.budget(160, 1_133_909).status());
    }

    @Test public void independentConcurrentCalculationsDoNotShareABudget() throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(4);
        try {
            List<Callable<Integer>> tasks = new ArrayList<>();
            for (int i = 0; i < 100; i++) {
                final int budget = (i % 2 == 0) ? 160 : 200;
                tasks.add(() -> VideoSendPolicy.videoBitrateBps(budget, 52_801));
            }
            List<Future<Integer>> results = executor.invokeAll(tasks);
            for (int i = 0; i < results.size(); i++) {
                assertEquals(i % 2 == 0 ? 24_751_151 : 30_978_939, (int) results.get(i).get());
            }
        } finally {
            executor.shutdownNow();
        }
    }

    @Test public void fullClipUsesTheWholeDurationAndATrimUsesItsRange() {
        assertEquals(85_710, VideoSendPolicy.effectiveDurationMs(85_710, 0, 0));
        assertEquals(85_710, VideoSendPolicy.effectiveDurationMs(85_710, 0, 85_710));
        assertEquals(20_000, VideoSendPolicy.effectiveDurationMs(85_710, 10_000, 30_000));
        assertEquals(30_000, VideoSendPolicy.effectiveDurationMs(85_710, 0, 30_000));
        assertEquals(75_710, VideoSendPolicy.effectiveDurationMs(85_710, 10_000, 0));
        assertEquals(0, VideoSendPolicy.effectiveDurationMs(0, 0, 0));
    }

    @Test public void deliveredFileStaysInsideTheBudgetForEveryDurationAndSlider() {
        for (int budget = 100; budget <= 1800; budget += 20) {
            for (long ms : new long[]{3_000, 15_000, 85_710, 180_000, 600_000}) {
                int video = VideoSendPolicy.videoBitrateBps(budget, ms);
                if (video == 0) continue;
                double bytes = (video + VideoSendPolicy.AUDIO_RESERVE_BPS) * (ms / 1000.0) / 8.0;
                assertTrue(budget + "/" + ms, bytes <= budget * 1048576.0);
            }
        }
    }

    @Test public void defaultBudgetOnTheTestClipGivesAbout15MbpsAndFitsTheAcceptedSize() {
        int video = VideoSendPolicy.videoBitrateBps(160, 85_710);
        assertTrue(video > 15_000_000 && video < 16_000_000);
        double bytes = (video + VideoSendPolicy.AUDIO_RESERVE_BPS) * 85.71 / 8.0;
        assertTrue(bytes < 189_480_326L);
    }

    @Test public void unknownDurationLeavesTheHostBitrate() {
        assertEquals(0, VideoSendPolicy.videoBitrateBps(160, 0));
        assertEquals(0, VideoSendPolicy.videoBitrateBps(160, -1));
    }

    @Test public void rawUploadLimitIsTheBudgetInDecimalMegabytes() {
        assertEquals(167, VideoSendPolicy.limitMb(160));
        assertEquals(104, VideoSendPolicy.limitMb(100));
    }

    @Test public void longClipAtTheDefaultBudgetGoes1080pBecause2160pWouldBeStarved() {
        int video = VideoSendPolicy.videoBitrateBps(160, 85_710);
        assertEquals(1920, VideoSendPolicy.maxEdge(2160, 3840, video, 120_000_000, 60, true, ANY));
    }

    @Test public void shortClipWithEnoughBitsGoes2160pWhenTheEncoderRunsItAt60() {
        int video = VideoSendPolicy.videoBitrateBps(160, 20_000);
        assertEquals(3840, VideoSendPolicy.maxEdge(2160, 3840, video, 120_000_000, 60, true, ANY));
        // Fluidity first: an encoder without 2160p60 keeps 1080p60.
        assertEquals(1920, VideoSendPolicy.maxEdge(2160, 3840, video, 120_000_000, 60, true, UP_TO_1080P60));
    }

    @Test public void sourceBitrateBoundsTheBitsPerPixelEstimate() {
        int video = VideoSendPolicy.videoBitrateBps(160, 20_000);
        assertEquals(1920, VideoSendPolicy.maxEdge(2160, 3840, video, 8_000_000, 60, true, ANY));
    }

    @Test public void realResolutionOffNeverGoesAbove1080pAndSmallSourcesKeepTheirEdge() {
        assertEquals(1920, VideoSendPolicy.maxEdge(2160, 3840, 100_000_000, 0, 30, false, ANY));
        assertEquals(1280, VideoSendPolicy.maxEdge(720, 1280, 100_000_000, 0, 30, true, ANY));
        assertEquals(1920, VideoSendPolicy.maxEdge(0, 0, 100_000_000, 0, 30, true, ANY));
    }

    @Test public void encoderRequestDeliversTheBaselineAndNeverRaisesTheHostRequest() {
        assertEquals(12_096_774, VideoSendPolicy.encoderRequestCap(15_000_000, 12_750_000));
        assertEquals(1_000_000, VideoSendPolicy.encoderRequestCap(15_000_000, 1_000_000));
        assertEquals(5_000_000, VideoSendPolicy.encoderRequestCap(0, 5_000_000));
    }

    @Test public void localOutputBoundaryAndJobIdentityAreIndependent() {
        assertEquals(-1, VideoSendPolicy.fits(0, 200));
        assertEquals(1, VideoSendPolicy.fits(208_000_000, 200));
        assertEquals(1, VideoSendPolicy.fits(209_715_200, 200));
        assertEquals(0, VideoSendPolicy.fits(209_715_201, 200));
        assertEquals(0, VideoSendPolicy.fits(226_000_000, 200));
        var jobs = new VideoSendPolicy.Decisions();
        Object a = new String("x"), b = new String("x");
        assertEquals(1L, jobs.id(a));
        assertEquals(2L, jobs.id(b));
        assertEquals(1L, jobs.id(a));
    }
}
