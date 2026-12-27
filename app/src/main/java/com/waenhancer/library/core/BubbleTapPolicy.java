package com.waenhancer.library.core;

/**
 * Decides whether a finished gesture over a view-once bubble was a tap that the bubble missed, so
 * that the module opens the kept copy itself. Independent of Android so it can be tested.
 */
public final class BubbleTapPolicy {
    /** The list has to have been still for this long: a touch on a moving list only stops it. */
    public static final long SETTLED_MS = 100L;

    public enum Verdict {
        /** The bubble's own listener handled the tap. */
        OWN,
        /** The tap was lost on its way: open the copy. */
        OPEN,
        NOT_A_TAP,
        /** The list was moving when it was touched. */
        SCROLLING,
        /** Messages are being selected; the tap belongs to the selection. */
        SELECTING,
        /** A smaller control lies on the bubble at this point (reaction, share button). */
        CONTROL,
        /** Something outside the message list took the touch. */
        OUTSIDE,
        /** The tap already led to another screen or dialog. */
        LEFT
    }

    /** What is known about one gesture. */
    public static final class Gesture {
        /** It ended over the message it started on, within the slop and before a long press. */
        public boolean tap;
        public boolean opened;
        public long stillForMs = Long.MAX_VALUE;
        public boolean selecting;
        /** {@code false} only when the touch is known not to have reached the message list. */
        public boolean reachedList = true;
        public boolean coveredOutsideList;
        /** Area of the clickable view over the touched point inside the list; 0 when none. */
        public long coverArea;
        public long bubbleArea;
        public boolean windowFocused = true;
    }

    private BubbleTapPolicy() {
    }

    public static boolean isTap(boolean sameMessage, boolean cancelled, boolean multiTouch, float distance, float slop,
                                long durationMs, long longPressMs) {
        return sameMessage && !cancelled && !multiTouch && distance <= slop && durationMs < longPressMs;
    }

    public static Verdict decide(Gesture gesture) {
        if (gesture.opened) return Verdict.OWN;
        if (!gesture.tap) return Verdict.NOT_A_TAP;
        if (gesture.stillForMs < SETTLED_MS) return Verdict.SCROLLING;
        if (gesture.selecting) return Verdict.SELECTING;
        if (!gesture.reachedList || gesture.coveredOutsideList) return Verdict.OUTSIDE;
        // A cover as large as the bubble hides it from touches; a smaller one is a real control.
        if (gesture.coverArea > 0 && gesture.coverArea * 2 < gesture.bubbleArea) return Verdict.CONTROL;
        if (!gesture.windowFocused) return Verdict.LEFT;
        return Verdict.OPEN;
    }
}
