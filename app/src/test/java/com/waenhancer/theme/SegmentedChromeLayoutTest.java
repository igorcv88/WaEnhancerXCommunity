package com.waenhancer.theme;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Synthetic WhatsApp-like geometry at density 3 (1080 px wide), no device needed. */
public class SegmentedChromeLayoutTest {

    private static final float D = 3f;
    private static final int W = 1080, INSET = 18, GAP = 18;
    // Header band 60dp tall; arrow 48dp at x=0; avatar 40dp at 52dp; title from 104dp;
    // call, video and overflow icons in the last 144dp.
    private static final int[] ARROW = {0, 42, 144, 186};
    private static final int[] AVATAR = {156, 54, 276, 174};
    private static final int[] TITLE = {312, 60, 700, 120};
    private static final int[] ACTIONS = {648, 42, 1080, 186};

    @Test
    public void headerSplitsIntoThreeSurfacesThatDoNotOverlap() {
        SegmentedChromeLayout.Header h = SegmentedChromeLayout.header(W, 24, 204, INSET, GAP, D,
                ARROW, AVATAR, TITLE, ACTIONS, false);
        assertNotNull(h);
        assertEquals(h.back[2] - h.back[0], h.back[3] - h.back[1]); // a circle
        assertEquals(144, h.back[2] - h.back[0]);                   // 48dp
        assertEquals(INSET, h.back[0]);
        assertTrue(h.identity[0] >= h.back[2] + GAP);
        assertTrue(h.actions[0] >= h.identity[2] + GAP);
        assertEquals(W - INSET, h.actions[2]);
        // Arrow centred in its circle; avatar pushed just inside the capsule.
        assertEquals((h.back[0] + h.back[2]) / 2, (ARROW[0] + ARROW[2]) / 2 + h.arrowShift);
        assertEquals(h.identity[0] + 12, AVATAR[0] + h.contentShift);
        assertTrue(h.textEdge < h.identity[2]);
    }

    @Test
    public void singleActionIsACircle() {
        int[] one = {936, 42, 1080, 186};
        SegmentedChromeLayout.Header h = SegmentedChromeLayout.header(W, 24, 204, INSET, GAP, D,
                ARROW, AVATAR, TITLE, one, false);
        assertNotNull(h);
        assertEquals(h.actions[2] - h.actions[0], h.actions[3] - h.actions[1]);
    }

    @Test
    public void rtlMirrorsEverything() {
        SegmentedChromeLayout.Header ltr = SegmentedChromeLayout.header(W, 24, 204, INSET, GAP, D,
                ARROW, AVATAR, TITLE, ACTIONS, false);
        SegmentedChromeLayout.Header rtl = SegmentedChromeLayout.header(W, 24, 204, INSET, GAP, D,
                SegmentedChromeLayout.mirror(ARROW, W), SegmentedChromeLayout.mirror(AVATAR, W),
                SegmentedChromeLayout.mirror(TITLE, W), SegmentedChromeLayout.mirror(ACTIONS, W), true);
        assertNotNull(rtl);
        assertEquals(W - ltr.back[2], rtl.back[0]);
        assertEquals(W - ltr.identity[0], rtl.identity[2]);
        assertEquals(-ltr.arrowShift, rtl.arrowShift);
        assertEquals(-ltr.contentShift, rtl.contentShift);
        assertEquals(W - ltr.textEdge, rtl.textEdge);
    }

    @Test
    public void tooNarrowFallsBackToTheSingleCapsule() {
        int[] wideActions = {300, 42, 1080, 186};
        assertNull(SegmentedChromeLayout.header(W, 24, 204, INSET, GAP, D,
                ARROW, AVATAR, TITLE, wideActions, false));
        assertNull(SegmentedChromeLayout.header(W, 24, 120, INSET, GAP, D, // 32dp band
                ARROW, AVATAR, TITLE, ACTIONS, false));
        assertNull(SegmentedChromeLayout.header(W, 24, 204, INSET, GAP, D, null, AVATAR, TITLE, ACTIONS, false));
    }

    @Test
    public void composerCirclesSitAroundTheNativeButtons() {
        int[] pill = {18, 12, 870, 186};             // 58dp tall
        int[] attach = {594, 27, 738, 171};          // 48dp each, adjacent
        int[] camera = {738, 27, 882 - 30, 171};
        SegmentedChromeLayout.Composer c = SegmentedChromeLayout.composer(W, pill,
                new int[][]{attach, camera}, GAP, D, false);
        assertNotNull(c);
        assertEquals(pill[0], c.text[0]);
        assertTrue(c.text[2] <= c.circles[0][0] - GAP);
        assertTrue(c.circles[1][0] >= c.circles[0][2]);
        assertEquals(666, (c.circles[0][0] + c.circles[0][2]) / 2);
        assertEquals(795, (c.circles[1][0] + c.circles[1][2]) / 2);
        for (int[] circle : c.circles) assertEquals(circle[2] - circle[0], circle[3] - circle[1]);
    }

    @Test
    public void composerWithHiddenCameraAndRtl() {
        int[] pill = {18, 12, 870, 186};
        int[] attach = {700, 27, 844, 171};
        SegmentedChromeLayout.Composer ltr = SegmentedChromeLayout.composer(W, pill,
                new int[][]{attach, null}, GAP, D, false);
        assertNotNull(ltr);
        assertNull(ltr.circles[1]);
        SegmentedChromeLayout.Composer rtl = SegmentedChromeLayout.composer(W, SegmentedChromeLayout.mirror(pill, W),
                new int[][]{SegmentedChromeLayout.mirror(attach, W), null}, GAP, D, true);
        assertNotNull(rtl);
        assertEquals(W - ltr.text[0], rtl.text[2]);
        assertEquals(W - ltr.circles[0][2], rtl.circles[0][0]);
    }

    @Test
    public void composerRejectsButtonsOutsideThePill() {
        int[] pill = {18, 12, 870, 186};
        int[] send = {900, 27, 1044, 171};
        assertNull(SegmentedChromeLayout.composer(W, pill, new int[][]{send, null}, GAP, D, false));
        assertNull(SegmentedChromeLayout.composer(W, pill, new int[][]{null, null}, GAP, D, false));
    }

    @Test
    public void composerKeepsSizeAndFollowsClipBothWays() {
        for (boolean rtl : new boolean[]{false, true}) {
            int[] pill = {18, 12, 900, 180}, a = {594, 24, 738, 168}, b = {738, 24, 882, 168};
            if (rtl) {
                pill = SegmentedChromeLayout.mirror(pill, W);
                a = SegmentedChromeLayout.mirror(a, W);
                b = SegmentedChromeLayout.mirror(b, W);
            }
            for (float progress : new float[]{0f, .5f, 1f, .5f, 0f}) {
                SegmentedChromeLayout.Composer c = SegmentedChromeLayout.composer(W, pill,
                        new int[][]{a, b}, GAP, D, rtl);
                int original = c.circles[0][0], target = b[0];
                SegmentedChromeLayout.followComposer(c, progress, rtl);
                int[] clip = c.circles[0];
                assertEquals(144, c.text[3] - c.text[1]);
                assertEquals(144, clip[2] - clip[0]);
                assertEquals(original + Math.round((target - original) * progress), clip[0]);
                assertEquals(GAP, rtl ? c.text[0] - clip[2] : clip[0] - c.text[2]);
                if (progress == 1f) assertNull(c.circles[1]);
            }
        }
    }

    @Test
    public void multilineKeepsHeightAndAlignsWithNativeRow() {
        SegmentedChromeLayout.Composer c = SegmentedChromeLayout.composer(W,
                new int[]{18, 12, 900, 300}, new int[][]{{738, 144, 882, 288}, null}, GAP, D, false);
        assertEquals(288, c.text[3] - c.text[1]);
        assertEquals(144, c.circles[0][1]);
        assertEquals(144, c.circles[0][2] - c.circles[0][0]);
    }

    @Test
    public void attachmentIsIntegratedAfterCameraDisappearsInBothDirections() {
        for (boolean rtl : new boolean[]{false, true}) {
            int[] pill = {18, 12, 900, 180}, attach = {738, 24, 882, 168};
            if (rtl) {
                pill = SegmentedChromeLayout.mirror(pill, W);
                attach = SegmentedChromeLayout.mirror(attach, W);
            }
            SegmentedChromeLayout.Composer c = SegmentedChromeLayout.composer(W, pill,
                    new int[][]{attach, null}, GAP, D, rtl);
            assertNotNull(c);
            int edge = rtl ? c.circles[0][0] : c.circles[0][2];
            SegmentedChromeLayout.integrateAttachment(c, rtl);
            assertNull(c.circles[0]);
            assertTrue(rtl ? c.text[0] <= edge : c.text[2] >= edge);
            SegmentedChromeLayout.integrateAttachment(c, rtl);
            assertEquals(edge, rtl ? c.text[0] : c.text[2]);

            int[] first = {594, 24, 738, 168}, camera = {738, 24, 882, 168};
            if (rtl) {
                first = SegmentedChromeLayout.mirror(first, W);
                camera = SegmentedChromeLayout.mirror(camera, W);
            }
            SegmentedChromeLayout.Composer transitioning = SegmentedChromeLayout.composer(W, pill,
                    new int[][]{first, camera}, GAP, D, rtl);
            assertNotNull(transitioning);
            SegmentedChromeLayout.followComposer(transitioning, 1f, rtl);
            SegmentedChromeLayout.integrateAttachment(transitioning, rtl);
            assertNull(transitioning.circles[0]);
            assertNull(transitioning.circles[1]);
        }
    }

    @Test public void replacementClockReversesWithoutJumping() {
        SegmentedChromeLayout.Motion m = new SegmentedChromeLayout.Motion();
        assertEquals(.75f, m.sample(1, true, .75f), .001f);
        assertEquals(.75f, m.sample(2, false, 0f), .001f);
        assertEquals(.375f, m.sample(2, false, .5f), .001f);
        assertEquals(.375f, m.sample(3, true, 0f), .001f);
        assertEquals(1f, m.sample(3, true, 1f), .001f);
        m.reset();
        assertEquals(1f, m.sample(4, false, 0f), .001f);
    }

    @Test public void nativeDiameterAndContinuousMergeAreMirrored() {
        for (boolean rtl : new boolean[]{false,true}) {
            int prev = 0;
            for (int i = 0; i <= 100; i++) {
                int[] p = {18,12,900,180}, a = {594,24,738,168}, b = {738,24,882,168};
                if (rtl) {
                    p = SegmentedChromeLayout.mirror(p,W);
                    a = SegmentedChromeLayout.mirror(a,W);
                    b = SegmentedChromeLayout.mirror(b,W);
                }
                SegmentedChromeLayout.Composer c = SegmentedChromeLayout.composer(W,p,new int[][]{a,b},GAP,2.75f,rtl,132);
                assertNotNull(c);
                SegmentedChromeLayout.animateComposer(c,i / 100f,rtl);
                int width = c.text[2] - c.text[0];
                assertEquals(132,c.text[3] - c.text[1]);
                assertTrue(width >= prev && (i == 0 || width - prev <= 5));
                prev = width;
                if (i == 100) {
                    assertNull(c.circles[0]);
                    assertNull(c.circles[1]);
                }
            }
        }
    }

    @Test public void measuredLinesOverrideBandHeight() {
        for (boolean multiline : new boolean[]{false,true}) {
            SegmentedChromeLayout.Composer c = SegmentedChromeLayout.composer(W,
                    new int[]{18,12,900,180},new int[][]{{738,24,882,168},null},GAP,2.75f,false,132,multiline);
            assertNotNull(c);
            assertEquals(multiline ? 168 : 132, c.text[3] - c.text[1]);
        }
    }
}
