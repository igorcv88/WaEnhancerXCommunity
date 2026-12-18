package com.waenhancer.theme;

import java.util.Arrays;

/**
 * Independent OneMate material parameters for one layer (global or one surface).
 *
 * <p>Immutable. A {@code NaN} value means "not set here": the layer below decides, and when no
 * layer sets it the renderer keeps its own calibrated baseline for that surface. Missing values
 * therefore reproduce the previous material exactly, including after module updates.</p>
 *
 * <p>Ranges are engineering proposals for device calibration, not values measured from iOS.
 * {@link #with} clamps; NaN and infinities are treated as "not set".</p>
 */
public final class GlassMaterial {

    /** One adjustable property of the material. Stored values use the units shown. */
    public enum Param {
        /** Uniform backdrop Gaussian, dp in the existing miuix radius model. 0 = no body blur. */
        BLUR("blur", "Blur", 0f, 60f, Unit.DP),
        /** Requested depth of the refracting edge band, dp; still limited by the geometry. */
        EDGE_BAND("edge_band", "Edge refraction band", 0f, 32f, Unit.DP),
        /** Edge displacement as a share of the safe amplitude (0.55 × band). */
        EDGE_STRENGTH("edge_strength", "Edge refraction strength", 0f, 1f, Unit.PERCENT),
        /** Low-order dome magnification of the body, share of its safe amplitude. */
        CORE("core", "Core refraction", 0f, 1f, Unit.PERCENT),
        /** Literal alpha of the neutral body wash, independent of blur and lens. */
        TINT("tint", "Body tint (opacity)", 0f, 1f, Unit.PERCENT),
        /** Multiplicative tonal gain of the body; never adds a white veil. */
        BODY_LIGHT("body_light", "Body light", 0f, 1f, Unit.PERCENT),
        /** Persistent contour light, relative to the calibrated reference. */
        RIM("rim", "Rim light", 0f, 2f, Unit.PERCENT),
        /** Contour width, dp. */
        RIM_WIDTH("rim_width", "Rim width", 0f, 3f, Unit.DP),
        /** Directional and backdrop-luminance response, separate from the persistent contour. */
        DYNAMIC_LIGHT("dynamic_light", "Dynamic light", 0f, 2f, Unit.PERCENT),
        /** Penetrating bevel light inside the safe band. */
        BEVEL_LIGHT("bevel_light", "Bevel light", 0f, 1f, Unit.PERCENT),
        /** RGB separation in the edge band only; decays to zero in the body. */
        DISPERSION("dispersion", "Dispersion", 0f, 1f, Unit.PERCENT),
        /** Header-only gradient wash, alpha at the top edge (GlassPane limit 22%). */
        TOP_WASH("top_wash", "Top wash", 0f, 0.22f, Unit.PERCENT);

        public enum Unit { DP, PERCENT }

        public final String key;
        public final String label;
        public final float min, max;
        public final Unit unit;

        Param(String key, String label, float min, float max, Unit unit) {
            this.key = key;
            this.label = label;
            this.min = min;
            this.max = max;
            this.unit = unit;
        }

        /** Clamped value, or NaN when {@code value} is not a finite number. */
        public float clamp(float value) {
            return Float.isFinite(value) ? Math.max(min, Math.min(max, value)) : Float.NaN;
        }

        public String format(float value) {
            if (!Float.isFinite(value)) return "—";
            return unit == Unit.DP
                    ? String.format(java.util.Locale.ROOT, "%.1f dp", value)
                    : Math.round(value * 100f) + "%";
        }
    }

    private static final int COUNT = Param.values().length;

    /** Nothing set: every surface keeps its baseline. */
    public static final GlassMaterial INHERIT = new GlassMaterial(filled());

    private final float[] values;

    private GlassMaterial(float[] values) {
        this.values = values;
    }

    private static float[] filled() {
        float[] values = new float[COUNT];
        Arrays.fill(values, Float.NaN);
        return values;
    }

    /** The stored value, or NaN when this layer does not set it. */
    public float get(Param param) {
        return values[param.ordinal()];
    }

    public boolean has(Param param) {
        return Float.isFinite(values[param.ordinal()]);
    }

    public boolean isEmpty() {
        for (float value : values) if (Float.isFinite(value)) return false;
        return true;
    }

    /** A copy with {@code param} set (clamped) or cleared (NaN). */
    public GlassMaterial with(Param param, float value) {
        float next = param.clamp(value);
        float current = values[param.ordinal()];
        if (Float.compare(current, next) == 0) return this;
        float[] copy = values.clone();
        copy[param.ordinal()] = next;
        return new GlassMaterial(copy);
    }

    /** This layer over {@code below}: values set here win, the rest come from below. */
    public GlassMaterial over(GlassMaterial below) {
        if (below == null || below.isEmpty()) return this;
        if (isEmpty()) return below;
        float[] merged = values.clone();
        for (int i = 0; i < COUNT; i++) if (!Float.isFinite(merged[i])) merged[i] = below.values[i];
        return new GlassMaterial(merged);
    }

    /** Only the parameters {@code role} supports; the rest stay at the renderer's baseline. */
    public GlassMaterial restrictedTo(GlassRole role) {
        float[] copy = null;
        for (Param param : Param.values()) {
            if (role.supports(param) || !has(param)) continue;
            if (copy == null) copy = values.clone();
            copy[param.ordinal()] = Float.NaN;
        }
        return copy == null ? this : new GlassMaterial(copy);
    }

    @Override public boolean equals(Object other) {
        return other instanceof GlassMaterial && Arrays.equals(values, ((GlassMaterial) other).values);
    }

    @Override public int hashCode() {
        return Arrays.hashCode(values);
    }

    /** Stable identity for effect keys and diagnostics; never contains user content. */
    public String key() {
        if (isEmpty()) return "baseline";
        StringBuilder out = new StringBuilder();
        for (Param param : Param.values()) {
            if (!has(param)) continue;
            if (out.length() > 0) out.append(',');
            out.append(param.key).append('=').append(get(param));
        }
        return out.toString();
    }
}
