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

        private int endCorrection;

        Composer(int[] text, int[][] circles) { this.text = text; this.circles = circles; }
    }

    /**
     * Splits the committed composer pill around the native attach/camera buttons, which stay where
     * WhatsApp laid them out. {@code buttons} entries may be null (hidden); at least one is needed.
     */
    public static Composer composer(int width, int[] pill, int[][] buttons, int gap, float density, boolean rtl) {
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
        int diameter = Math.min(p[3] - p[1], Math.round(SEGMENT_DP * density));
        int[] centres = new int[buttons.length];
        for (int i = 0; i < b.length; i++) {
            if (b[i] != null) centres[i] = (b[i][0] + b[i][2]) / 2;
        }
        // Share the missing gutter between the two decorations. Keep native hit targets intact.
        if (b.length == 2 && b[0] != null && b[1] != null) {
            int spacing = centres[1] - centres[0];
            if (spacing < diameter / 2) return null;
            int extra = Math.max(0, diameter + gap - spacing);
            int rightShift = Math.min(extra / 2, Math.max(0, p[2] - centres[1] - diameter / 2));
            centres[1] += rightShift;
            centres[0] -= extra - rightShift;
        }
        if (diameter < Math.round(MIN_SEGMENT_DP * density)) return null;
        int cy = (p[1] + p[3]) / 2;
        // Preserve taller multiline fields and align the controls with their native row.
        int top = p[1], bottom = p[3];
        if (bottom - top <= Math.round(60f * density)) {
            top = cy - diameter / 2;
            bottom = top + diameter;
        } else {
            for (int[] button : b) if (button != null) {
                cy = Math.max(top + diameter / 2, Math.min(bottom - diameter / 2,
                        (button[1] + button[3]) / 2));
                break;
            }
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
        Composer result = new Composer(text, circles);
        if (b.length == 2 && b[1] != null) {
            int correction = (b[1][0] + b[1][2]) / 2 - centres[1];
            result.endCorrection = rtl ? -correction : correction;
        }
        return result;
    }

    /** Move the text edge and clip together; the fading camera contracts in the remaining space. */
    public static void followComposer(Composer c, float progress, boolean rtl) {
        if (progress <= 0f || c.circles.length != 2) return;
        int[] clip = c.circles[0], camera = c.circles[1];
        if (clip == null || camera == null) return;
        int shift = Math.round((camera[0] + c.endCorrection - clip[0]) * Math.min(1f, progress));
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
