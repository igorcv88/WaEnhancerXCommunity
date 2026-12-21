package com.waenhancer.config;

import android.content.SharedPreferences;

import com.waenhancer.theme.GlassMaterial;
import com.waenhancer.theme.GlassMaterialSet;
import com.waenhancer.theme.GlassRole;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Stored OneMate material layers: one global layer and one optional override layer per
 * {@link GlassRole}, under {@code liquid_glass_material_<layer>_<param>} (FLOAT).
 *
 * <p>A missing key means "inherit": from the global layer, then from the renderer's calibrated
 * baseline. Nothing is written until the user changes a value, so existing installations keep
 * their exact material. Values are clamped and non-finite values ignored when read. The historical
 * opacity slider keeps its meaning; the literal body tint only applies where it is set.</p>
 *
 * <p>Every key is a public setting: the WhatsApp process reads them through the preference bridge,
 * once per resume (never per draw), and they are exported with the other settings.</p>
 */
public final class LiquidGlassMaterials {

    public static final String PREFIX = "liquid_glass_material_";
    public static final String GLOBAL = "global";
    /** Split conversation header/composer surfaces (iOS-inspired). Off until chosen. */
    public static final String SEGMENTED = "liquid_glass_segmented_chrome";
    /** Marker of the applied preset, so applying it twice keeps the original snapshot. */
    public static final String PROFILE = "liquid_glass_material_profile";
    /** Snapshot of every material key (and the segmented switch) before a preset was applied. */
    public static final String PREVIOUS = "liquid_glass_material_previous";
    public static final String PROFILE_CLEAR = "clear";

    private static final List<String> KEYS;
    static {
        List<String> keys = new ArrayList<>();
        for (GlassMaterial.Param param : GlassMaterial.Param.values()) keys.add(key(GLOBAL, param));
        for (GlassRole role : GlassRole.values())
            for (GlassMaterial.Param param : GlassMaterial.Param.values()) keys.add(key(role.key, param));
        KEYS = Collections.unmodifiableList(keys);
    }

    private LiquidGlassMaterials() { }

    public static String key(String layer, GlassMaterial.Param param) {
        return PREFIX + layer + "_" + param.key;
    }

    /** Every material key, for the preference schema, backup and restore. */
    public static List<String> allKeys() {
        return KEYS;
    }

    /** The material role of a theme surface; null where the surface has no material layer. */
    public static GlassRole role(LiquidGlassSettings.Surface surface) {
        if (surface == null) return null;
        switch (surface) {
            case TOOLBARS: return GlassRole.TOOLBARS;
            case CONVERSATION_HEADER: return GlassRole.CONVERSATION_HEADER;
            case SEARCH: return GlassRole.SEARCH;
            case FAB: return GlassRole.FAB;
            case COMPOSER: return GlassRole.COMPOSER;
            case QUOTES: return GlassRole.QUOTES;
            case CARDS: return GlassRole.CARDS;
            case PANELS: return GlassRole.PANELS;
            case BUBBLES: default: return null; // Bubbles resolve per side.
        }
    }

    public static GlassRole bubbleRole(boolean outgoing) {
        return outgoing ? GlassRole.BUBBLES_OUTGOING : GlassRole.BUBBLES_INCOMING;
    }

    /** One {@code getAll()} for the whole set. Never throws; unreadable values inherit. */
    public static GlassMaterialSet read(SharedPreferences prefs) {
        if (prefs == null) return GlassMaterialSet.BASELINE;
        Map<String, ?> all;
        try {
            all = prefs.getAll();
        } catch (Throwable unreadable) {
            return GlassMaterialSet.BASELINE;
        }
        return read(all);
    }

    public static GlassMaterialSet read(Map<String, ?> all) {
        if (all == null) return GlassMaterialSet.BASELINE;
        EnumMap<GlassRole, GlassMaterial> roles = new EnumMap<>(GlassRole.class);
        for (GlassRole role : GlassRole.values()) {
            GlassMaterial layer = layer(all, role.key);
            if (!layer.isEmpty()) roles.put(role, layer);
        }
        return new GlassMaterialSet(layer(all, GLOBAL), roles);
    }

    static GlassMaterial layer(Map<String, ?> all, String layer) {
        GlassMaterial material = GlassMaterial.INHERIT;
        for (GlassMaterial.Param param : GlassMaterial.Param.values()) {
            float value = number(all.get(key(layer, param)));
            if (Float.isFinite(value)) material = material.with(param, value);
        }
        return material;
    }

    private static float number(Object raw) {
        try {
            if (raw instanceof Number) return ((Number) raw).floatValue();
            if (raw instanceof String) return Float.parseFloat((String) raw);
        } catch (RuntimeException ignored) { }
        return Float.NaN;
    }

    /** Stores {@code value} (clamped) for one parameter of one layer; NaN removes the override. */
    public static void put(SharedPreferences.Editor editor, String layer, GlassMaterial.Param param, float value) {
        float clamped = param.clamp(value);
        if (Float.isFinite(clamped)) editor.putFloat(key(layer, param), clamped);
        else editor.remove(key(layer, param));
    }

    /** Removes every override of one layer: the surface goes back to the global material. */
    public static void clearLayer(SharedPreferences.Editor editor, String layer) {
        for (GlassMaterial.Param param : GlassMaterial.Param.values()) editor.remove(key(layer, param));
    }

    public static boolean segmented(SharedPreferences prefs) {
        if (prefs == null) return false;
        try {
            Object raw = prefs.getAll().get(SEGMENTED);
            if (raw instanceof Boolean) return (Boolean) raw;
            return raw instanceof String && Boolean.parseBoolean((String) raw);
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * Candidate values for the first device build of the "Clear / iOS-inspired" header and
     * composer. Proposals to calibrate on the device, not a measurement of iOS.
     */
    public static GlassMaterial clearProfile(boolean header) {
        GlassMaterial material = GlassMaterial.INHERIT
                .with(GlassMaterial.Param.BLUR, 20f)
                .with(GlassMaterial.Param.TINT, 0.05f)
                .with(GlassMaterial.Param.EDGE_BAND, 10f)
                .with(GlassMaterial.Param.EDGE_STRENGTH, 0.40f)
                .with(GlassMaterial.Param.CORE, 0.15f)
                .with(GlassMaterial.Param.BODY_LIGHT, 0f)
                .with(GlassMaterial.Param.RIM, 0.75f)
                .with(GlassMaterial.Param.RIM_WIDTH, 1.0f)
                .with(GlassMaterial.Param.DYNAMIC_LIGHT, 0.80f)
                .with(GlassMaterial.Param.BEVEL_LIGHT, 0.60f)
                .with(GlassMaterial.Param.DISPERSION, 0f);
        return header ? material.with(GlassMaterial.Param.TOP_WASH, 0f) : material;
    }

    public static boolean hasPrevious(SharedPreferences prefs) {
        try { return prefs != null && prefs.getString(PREVIOUS, null) != null; }
        catch (RuntimeException ignored) { return false; }
    }

    /**
     * Applies the Clear profile to the conversation header and composer only, and turns the
     * segmented chrome on. The state before the first application is kept for
     * {@link #restorePrevious}; other surfaces and the global layer are untouched.
     */
    public static void applyClearProfile(SharedPreferences prefs) {
        if (prefs == null) return;
        SharedPreferences.Editor editor = prefs.edit();
        if (!PROFILE_CLEAR.equals(safeString(prefs, PROFILE)) || !hasPrevious(prefs))
            editor.putString(PREVIOUS, snapshot(prefs));
        writeLayer(editor, GlassRole.CONVERSATION_HEADER.key, clearProfile(true));
        writeLayer(editor, GlassRole.COMPOSER.key, clearProfile(false));
        editor.putBoolean(SEGMENTED, true);
        editor.putString(PROFILE, PROFILE_CLEAR);
        editor.apply();
    }

    /** Puts back the material keys and segmented switch saved before the preset. */
    public static boolean restorePrevious(SharedPreferences prefs) {
        String saved = safeString(prefs, PREVIOUS);
        if (saved == null) return false;
        SharedPreferences.Editor editor = prefs.edit();
        for (String key : KEYS) editor.remove(key);
        editor.remove(SEGMENTED);
        for (Map.Entry<String, String> entry : parse(saved).entrySet()) {
            String key = entry.getKey();
            if (SEGMENTED.equals(key)) {
                editor.putBoolean(SEGMENTED, Boolean.parseBoolean(entry.getValue()));
            } else if (KEYS.contains(key)) {
                float value = number(entry.getValue());
                if (Float.isFinite(value)) editor.putFloat(key, value);
            }
        }
        editor.remove(PREVIOUS).remove(PROFILE).apply();
        return true;
    }

    private static void writeLayer(SharedPreferences.Editor editor, String layer, GlassMaterial material) {
        for (GlassMaterial.Param param : GlassMaterial.Param.values())
            put(editor, layer, param, material.get(param));
    }

    /** {@code key=value;...} of the material keys that are set, plus the segmented switch. */
    static String snapshot(SharedPreferences prefs) {
        StringBuilder out = new StringBuilder();
        Map<String, ?> all;
        try { all = prefs.getAll(); } catch (Throwable ignored) { all = Collections.emptyMap(); }
        for (String key : KEYS) {
            float value = number(all.get(key));
            if (!Float.isFinite(value)) continue;
            out.append(key).append('=').append(value).append(';');
        }
        Object segmented = all.get(SEGMENTED);
        if (segmented != null) out.append(SEGMENTED).append('=').append(segmented).append(';');
        return out.toString();
    }

    static Map<String, String> parse(String snapshot) {
        Map<String, String> values = new LinkedHashMap<>();
        if (snapshot == null) return values;
        for (String part : snapshot.split(";")) {
            int split = part.indexOf('=');
            if (split > 0) values.put(part.substring(0, split), part.substring(split + 1));
        }
        return values;
    }

    private static String safeString(SharedPreferences prefs, String key) {
        try {
            Object raw = prefs.getAll().get(key);
            return raw == null ? null : String.valueOf(raw);
        } catch (Throwable ignored) {
            return null;
        }
    }
}
