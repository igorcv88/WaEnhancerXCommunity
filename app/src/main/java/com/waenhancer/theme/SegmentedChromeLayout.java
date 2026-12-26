package com.waenhancer.theme;

/**
 * Geometry of the segmented (iOS-inspired) conversation chrome: a circular Back button, a contact
 * capsule and an actions capsule in the header; the text capsule and circular attach/camera
 * buttons in the composer. Pure arithmetic over measured native rectangles ({left, top, right,
 * bottom} in the host's coordinates), so it is unit-tested without a device.
 *
 * <p>RTL is handled by mirroring the inputs, solving the LTR layout and mirroring the result.
 * Every method returns {@code null} when the measured layout does not leave room for a clean
 * split; callers then keep the single capsule.</p>
 */
public final class SegmentedChromeLayout {

    private SegmentedChromeLayout() { }

    /** Segment height ceiling (the Back circle's diameter) and the smallest acceptable one. */
    public static final float SEGMENT_DP = 48f, MIN_SEGMENT_DP = 36f;
    /** Avatar inset from the contact capsule's leading edge. */
    public static final float AVATAR_PAD_DP = 4f;
    /** Text inset when the contact has no avatar view. */
    public static final float TEXT_PAD_DP = 14f;
    /** Gap kept between the contact text and the end of its capsule. */
    public static final float TEXT_END_DP = 12f;
    /** Padding of the actions capsule around the native action icons. */
    public static final float ACTIONS_PAD_DP = 4f;

    public static final class Header {
        /** Back circle, contact capsule, actions capsule (null when there is no action). */
        public final int[] back, identity, actions;
        /** Horizontal translations for the Back arrow and for the avatar/title content. */
        public final int arrowShift, contentShift;
        /** The x the contact text must not cross (its right edge in LTR, its left edge in RTL). */
        public final int textEdge;

        Header(int[] back, int[] identity, int[] actions, int arrowShift, int contentShift, int textEdge) {
            this.back = back; this.identity = identity; this.actions = actions;
            this.arrowShift = arrowShift; this.contentShift = contentShift; this.textEdge = textEdge;
        }
    }

    /**
     * @param arrow   the Back arrow's untranslated bounds (required)
     * @param avatar  the contact photo's untranslated bounds, or null
     * @param title   the contact title's untranslated bounds, or null (one of avatar/title required)
     * @param actions union of the visible action icons, or null
     */
    public static Header header(int width, int bandTop, int bandBottom, int inset, int gap, float density,
                                int[] arrow, int[] avatar, int[] title, int[] actions, boolean rtl) {
        if (width <= 0 || bandBottom <= bandTop || arrow == null || (avatar == null && title == null)) return null;
        if (rtl) {
            arrow = mirror(arrow, width); avatar = mirror(avatar, width);
            title = mirror(title, width); actions = mirror(actions, width);
        }
        int segment = Math.min(bandBottom - bandTop, Math.round(SEGMENT_DP * density));
        if (segment < Math.round(MIN_SEGMENT_DP * density)) return null;
        int top = (bandTop + bandBottom) / 2 - segment / 2, bottom = top + segment;
        int[] back = {inset, top, inset + segment, bottom};
        int arrowShift = (inset + segment / 2) - (arrow[0] + arrow[2]) / 2;

        int identityLeft = back[2] + gap;
        int anchor = avatar != null ? avatar[0] : title[0];
        int pad = Math.round((avatar != null ? AVATAR_PAD_DP : TEXT_PAD_DP) * density);
        int contentShift = Math.max(0, identityLeft + pad - anchor);

        int[] actionRect = null;
        int identityRight = width - inset;
        if (actions != null && actions[2] > actions[0]) {
            int actionsPad = Math.round(ACTIONS_PAD_DP * density);
            if (actions[2] - actions[0] <= segment + Math.round(8f * density)) {
                actionRect = new int[]{width - inset - segment, top, width - inset, bottom};
            } else {
                actionRect = new int[]{Math.max(identityLeft, actions[0] - actionsPad), top, width - inset, bottom};
            }
            identityRight = actionRect[0] - gap;
        }
        if (identityRight - identityLeft < 2 * segment) return null;
        int[] identity = {identityLeft, top, identityRight, bottom};
        int textEdge = identityRight - Math.round(TEXT_END_DP * density);
        if (rtl) {
            return new Header(mirror(back, width), mirror(identity, width), mirror(actionRect, width),
                    -arrowShift, -contentShift, width - textEdge);
        }
        return new Header(back, identity, actionRect, arrowShift, contentShift, textEdge);
    }

    public static final class Composer {
        /** The text capsule and one circle per native button (same order as the inputs). */
        public final int[] text;
        public final int[][] circles;



        Composer(int[] text, int[][] circles) { this.text = text; this.circles = circles; }
    }

    /**
     * Splits the committed composer pill around the native attach/camera buttons, which stay where
     * WhatsApp laid them out. {@code buttons} entries may be null (hidden); at least one is needed.
     */
    public static Composer composer(int width, int[] pill, int[][] buttons, int gap, float density, boolean rtl) {
        return composer(width, pill, buttons, gap, density, rtl, Math.round(SEGMENT_DP * density));
    }

    public static Composer composer(int width, int[] pill, int[][] buttons, int gap, float density,
                                     boolean rtl, int actionDiameter) {
        boolean multiline = pill != null && pill[3] - pill[1] > actionDiameter + Math.round(16f * density);
        return composer(width, pill, buttons, gap, density, rtl, actionDiameter, multiline);
    }

    public static Composer composer(int width, int[] pill, int[][] buttons, int gap, float density,
                                     boolean rtl, int actionDiameter, boolean multiline) {
        if (pill == null || pill[2] <= pill[0] || pill[3] <= pill[1] || buttons == null) return null;
        int count = 0;
        for (int[] button : buttons) if (button != null && button[2] > button[0] && button[3] > button[1]) count++;
        if (count == 0) return null;
        int[] p = rtl ? mirror(pill, width) : pill;
        int[][] b = new int[buttons.length][];
        for (int i = 0; i < buttons.length; i++) {
            int[] button = buttons[i];
            if (button == null || button[2] <= button[0] || button[3] <= button[1]) continue;
            b[i] = rtl ? mirror(button, width) : button;
            // Buttons must sit inside the pill's trailing part; anything else is not this layout.
            int cx = (b[i][0] + b[i][2]) / 2, cy = (b[i][1] + b[i][3]) / 2;
            if (cx <= p[0] || cx >= p[2] || cy <= p[1] || cy >= p[3]) return null;
        }
        int diameter = Math.min(p[3] - p[1], actionDiameter);
        int[] centres = new int[buttons.length];
        for (int i = 0; i < b.length; i++) {
            if (b[i] != null) centres[i] = (b[i][0] + b[i][2]) / 2;
        }
        // Never slide decoration away from the corresponding native touch target.
        if (b.length == 2 && b[0] != null && b[1] != null) {
            diameter = Math.min(diameter, centres[1] - centres[0]);
        }
        int cy = -1;
        for (int i = 0; i < b.length; i++) if (b[i] != null) {
            diameter = Math.min(diameter, 2 * Math.min(centres[i] - p[0], p[2] - centres[i]));
            if (cy < 0) cy = (b[i][1] + b[i][3]) / 2;
        }
        if (diameter < Math.round(MIN_SEGMENT_DP * density)) return null;
        int top = p[1], bottom = p[3];
        cy = Math.max(top + diameter / 2, Math.min(bottom - (diameter + 1) / 2, cy));
        if (!multiline) {
            top = cy - diameter / 2;
            bottom = top + diameter;
        }
        int[][] circles = new int[buttons.length][];
        int firstLeft = Integer.MAX_VALUE;
        for (int i = 0; i < b.length; i++) {
            if (b[i] == null) continue;
            int left = centres[i] - diameter / 2;
            circles[i] = new int[]{left, cy - diameter / 2, left + diameter, cy - diameter / 2 + diameter};
            firstLeft = Math.min(firstLeft, left);
        }
        int[] text = {p[0], top, firstLeft - gap, bottom};
        if (text[2] - text[0] < 3 * diameter) return null;
        if (rtl) {
            text = mirror(text, width);
            for (int i = 0; i < circles.length; i++) circles[i] = mirror(circles[i], width);
        }
        return new Composer(text, circles);
    }

    /** One clock per screen. A replacement or reversed legacy animation starts where the last frame ended. */
    public static final class Motion {
        private float position, origin;
        private boolean known, forward;
        private long epoch;
        public void reset() { known = false; }
        public float nativePosition(float value) {
            known = true;
            epoch = Long.MIN_VALUE;
            position = Math.max(0f, Math.min(1f, value));
            return position;
        }
        public float sample(long id, boolean typing, float fraction) {
            if (!known || id != epoch || typing != forward) {
                origin = known ? position : (typing ? 0f : 1f);
                forward = typing;
                epoch = id;
                known = true;
            }
            float t = Math.max(0f, Math.min(1f, fraction));
            position = origin + ((typing ? 1f : 0f) - origin) * t;
            return position;
        }
    }

    /** Operate once on a fresh resting layout, never on the previous frame. */
    public static void animateComposer(Composer c, float progress, boolean rtl) {
        if (c == null || c.circles.length == 0 || c.circles[0] == null || progress <= 0f) return;
        followComposer(c, progress, rtl);
        if (progress >= 1f) {
            integrateAttachment(c, rtl);
            return;
        }
        int edge = rtl ? 0 : 2;
        c.text[edge] += Math.round((c.circles[0][edge] - c.text[edge]) * progress);
    }

    /** Move the text edge and clip together; the fading camera contracts in the remaining space. */
    public static void followComposer(Composer c, float progress, boolean rtl) {
        if (progress <= 0f || c.circles.length != 2) return;
        int[] clip = c.circles[0], camera = c.circles[1];
        if (clip == null || camera == null) return;
        int shift = Math.round((camera[0] - clip[0]) * Math.min(1f, progress));
        clip[0] += shift;
        clip[2] += shift;
        c.text[rtl ? 0 : 2] += shift;
        int shrink = Math.abs(shift);
        if (shrink >= camera[2] - camera[0]) {
            c.circles[1] = null;
            return;
        }
        if (rtl) camera[2] -= shrink;
        else camera[0] += shrink;
        camera[1] += shrink / 2;
        camera[3] -= shrink - shrink / 2;
    }

    /** Finish the typing state with the attachment inside the text capsule. */
    public static void integrateAttachment(Composer c, boolean rtl) {
        if (c == null || c.circles.length == 0 || c.circles[0] == null) return;
        int[] attach = c.circles[0];
        if (rtl) c.text[0] = Math.min(c.text[0], attach[0]);
        else c.text[2] = Math.max(c.text[2], attach[2]);
        c.circles[0] = null;
        if (c.circles.length > 1) c.circles[1] = null;
    }

    static int[] mirror(int[] r, int width) {
        return r == null ? null : new int[]{width - r[2], r[1], width - r[0], r[3]};
    }
}
