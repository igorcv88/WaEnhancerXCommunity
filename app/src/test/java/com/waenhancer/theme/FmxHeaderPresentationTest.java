package com.waenhancer.theme;

import static org.junit.Assert.assertEquals;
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

    @Test
    public void expandedAndCompactShareSideInset() {
        assertEquals(18, FmxHeaderPresentation.sideInset(1440, 18));
        assertEquals(9, FmxHeaderPresentation.sideInset(20, 18));
        assertEquals(0, FmxHeaderPresentation.sideInset(1, 18));
    }

    @Test
    public void expandedHeaderReservesTheBackAndActionAreas() {
        var original = new FmxHeaderPresentation.Padding(48, 0, 48, 12);
        assertEquals(new FmxHeaderPresentation.Padding(168, 24, 289, 12),
                original.reserve(144, 265, 24, 1440));
        assertEquals(original, original.reserve(144, 265, 24, 450));
        assertEquals(new FmxHeaderPresentation.Padding(168, 24, 48, 12),
                original.reserve(144, 0, 24, 1440));
    }

    @Test
    public void recordingHandoffKeepsBackingOnlyWithRecentLiveGlass() {
        assertFalse(FmxHeaderPresentation.holdBacking(false, -1, 100));
        assertTrue(FmxHeaderPresentation.holdBacking(true, -1, 100));
        assertTrue(FmxHeaderPresentation.holdBacking(false, 100, 260));
        assertFalse(FmxHeaderPresentation.holdBacking(false, 100, 261));
    }

    @Test
    public void progressiveRevealStartsAtCompactAndTracksNativeClipping() {
        assertEquals(0f, FmxHeaderPresentation.reveal(180, 180, 0f), 0f);
        assertEquals(0.25f, FmxHeaderPresentation.reveal(90, 180, 0.5f), 0.001f);
        assertEquals(168, FmxHeaderPresentation.interpolate(168, 467, 0f));
        assertEquals(318, FmxHeaderPresentation.interpolate(168, 467, 0.5f));
        assertEquals(467, FmxHeaderPresentation.interpolate(168, 467, 1f));
    }

    @Test
    public void titleReductionPreservesNativeFontScaling() {
        assertEquals(16.56f, FmxHeaderPresentation.titleSize(18f), 0.001f);
        assertEquals(24.84f, FmxHeaderPresentation.titleSize(27f), 0.001f);
    }

    @Test
    public void infoAndFirstChipUseTheSamePhotoColumn() {
        assertEquals(114, FmxHeaderPresentation.alignedStart(0, 48, 162, 1440, 48));
        assertEquals(132, FmxHeaderPresentation.alignedStart(0, 30, 162, 1440, 48));
        assertEquals(132, FmxHeaderPresentation.alignedStart(132, 162, 162, 1440, 48));
    }

    @Test
    public void topClearanceFollowsTheBottomGapWithoutChangingTheBottom() {
        assertEquals(48, FmxHeaderPresentation.topPadding(30, 48, 48));
        assertEquals(54, FmxHeaderPresentation.topPadding(30, 54, 48));
        assertEquals(48, FmxHeaderPresentation.topPadding(30, 0, 48));
    }

    @Test
    public void scrollingCannotRewriteTheRestingListReservation() {
        var reservation = new FmxHeaderPresentation.ListReservation();
        assertEquals(12, reservation.resolve(1440, 168, 101, false, 70, 12));
        assertEquals(24, reservation.resolve(1440, 168, 101, true, 24, 12));
        assertEquals(24, reservation.resolve(1440, 168, 101, true, 141, 24));
        assertEquals(24, reservation.resolve(1080, 168, 101, false, 90, 24));
        assertEquals(34, reservation.resolve(1080, 168, 101, true, 34, 24));
        reservation.reset();
        assertEquals(16, reservation.resolve(1080, 168, 101, true, 16, 34));
    }

    private static boolean expanded(boolean searching, float upperAlpha, float lowerAlpha,
                                    int lowerTop, int lowerBottom, int sharedWidth) {
        return FmxHeaderPresentation.isExpanded(searching, upperAlpha, lowerAlpha,
                101, 335, lowerTop, lowerBottom, sharedWidth);
    }
}
