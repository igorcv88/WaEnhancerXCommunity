package com.waenhancer.library.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.waenhancer.library.core.BubbleTapPolicy.Gesture;
import com.waenhancer.library.core.BubbleTapPolicy.Verdict;

import org.junit.Test;

public class BubbleTapPolicyTest {
    private static Gesture lostTap() {
        Gesture gesture = new Gesture();
        gesture.tap = true;
        gesture.bubbleArea = 1_000_000;
        return gesture;
    }

    @Test
    public void aLostTapOpensTheCopyAndAHandledOneDoesNotOpenItTwice() {
        Gesture gesture = lostTap();
        assertEquals(Verdict.OPEN, BubbleTapPolicy.decide(gesture));
        gesture.opened = true;
        assertEquals(Verdict.OWN, BubbleTapPolicy.decide(gesture));
    }

    @Test
    public void onlyACoverMuchSmallerThanTheBubbleKeepsItsTap() {
        Gesture gesture = lostTap();
        gesture.coverArea = 20_000;
        assertEquals(Verdict.CONTROL, BubbleTapPolicy.decide(gesture));
        gesture.coverArea = 1_000_000;
        assertEquals(Verdict.OPEN, BubbleTapPolicy.decide(gesture));
    }

    @Test
    public void touchesThatBelongToSomethingElseAreLeftAlone() {
        Gesture moving = lostTap();
        moving.stillForMs = 16;
        assertEquals(Verdict.SCROLLING, BubbleTapPolicy.decide(moving));
        Gesture selecting = lostTap();
        selecting.selecting = true;
        assertEquals(Verdict.SELECTING, BubbleTapPolicy.decide(selecting));
        Gesture unreached = lostTap();
        unreached.reachedList = false;
        assertEquals(Verdict.OUTSIDE, BubbleTapPolicy.decide(unreached));
        Gesture outside = lostTap();
        outside.coveredOutsideList = true;
        assertEquals(Verdict.OUTSIDE, BubbleTapPolicy.decide(outside));
        Gesture left = lostTap();
        left.windowFocused = false;
        assertEquals(Verdict.LEFT, BubbleTapPolicy.decide(left));
    }

    @Test
    public void dragsLongPressesAndOtherMessagesAreNotTaps() {
        assertTrue(BubbleTapPolicy.isTap(true, false, false, 5, 24, 90, 400));
        assertFalse(BubbleTapPolicy.isTap(false, false, false, 5, 24, 90, 400));
        assertFalse(BubbleTapPolicy.isTap(true, true, false, 5, 24, 90, 400));
        assertFalse(BubbleTapPolicy.isTap(true, false, true, 5, 24, 90, 400));
        assertFalse(BubbleTapPolicy.isTap(true, false, false, 60, 24, 90, 400));
        assertFalse(BubbleTapPolicy.isTap(true, false, false, 5, 24, 400, 400));
        assertEquals(Verdict.NOT_A_TAP, BubbleTapPolicy.decide(new Gesture()));
    }
}
