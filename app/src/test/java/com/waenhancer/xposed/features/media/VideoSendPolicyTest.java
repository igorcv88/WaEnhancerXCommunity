package com.waenhancer.xposed.features.media;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class VideoSendPolicyTest {
    private static final VideoSendPolicy.Support ANY = (w, h, fps) -> true;
    private static final VideoSendPolicy.Support UP_TO_1080P60 =
            (w, h, fps) -> Math.max(w, h) <= 1920 || fps <= 30;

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
                if (video == VideoSendPolicy.MIN_VIDEO_BPS || video == VideoSendPolicy.MAX_VIDEO_BPS) continue;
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
}
