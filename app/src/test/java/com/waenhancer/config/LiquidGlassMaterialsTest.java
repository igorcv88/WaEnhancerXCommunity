package com.waenhancer.config;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import com.waenhancer.testing.FakeSharedPreferences;
import com.waenhancer.theme.GlassMaterial;
import com.waenhancer.theme.GlassMaterial.Param;
import com.waenhancer.theme.GlassMaterialSet;
import com.waenhancer.theme.GlassRole;

import org.junit.Test;

import java.util.HashSet;
import java.util.Set;

/**
 * Material layers: nothing stored is the current material, overrides inherit global → baseline,
 * surfaces are independent, values are clamped, and the Clear profile is reversible.
 */
public class LiquidGlassMaterialsTest {

    @Test
    public void emptyStoreIsTheBaseline() {
        GlassMaterialSet set = LiquidGlassMaterials.read(new FakeSharedPreferences());
        assertEquals(GlassMaterialSet.BASELINE, set);
        for (GlassRole role : GlassRole.values()) assertTrue(role.key, set.effective(role).isEmpty());
    }

    @Test
    public void surfaceOverridesGlobalAndGlobalFillsTheRest() {
        FakeSharedPreferences prefs = new FakeSharedPreferences();
        prefs.edit()
                .putFloat(LiquidGlassMaterials.key(LiquidGlassMaterials.GLOBAL, Param.BLUR), 24f)
                .putFloat(LiquidGlassMaterials.key(LiquidGlassMaterials.GLOBAL, Param.RIM), 0.5f)
                .putFloat(LiquidGlassMaterials.key(GlassRole.COMPOSER.key, Param.BLUR), 12f)
                .apply();
        GlassMaterialSet set = LiquidGlassMaterials.read(prefs);
        GlassMaterial composer = set.effective(GlassRole.COMPOSER);
        assertEquals(12f, composer.get(Param.BLUR), 0f);
        assertEquals(0.5f, composer.get(Param.RIM), 0f);
        GlassMaterial header = set.effective(GlassRole.CONVERSATION_HEADER);
        assertEquals(24f, header.get(Param.BLUR), 0f);
        assertFalse(header.has(Param.CORE));
        assertTrue(set.own(GlassRole.COMPOSER).has(Param.BLUR));
        assertFalse(set.own(GlassRole.CONVERSATION_HEADER).has(Param.BLUR));
    }

    @Test
    public void bubblesNeverTakeBlurAndOnlyTheHeaderTakesTopWash() {
        FakeSharedPreferences prefs = new FakeSharedPreferences();
        prefs.edit()
                .putFloat(LiquidGlassMaterials.key(LiquidGlassMaterials.GLOBAL, Param.BLUR), 40f)
                .putFloat(LiquidGlassMaterials.key(LiquidGlassMaterials.GLOBAL, Param.TOP_WASH), 0.2f)
                .apply();
        GlassMaterialSet set = LiquidGlassMaterials.read(prefs);
        assertFalse(set.effective(GlassRole.BUBBLES_OUTGOING).has(Param.BLUR));
        assertFalse(set.effective(GlassRole.BUBBLES_INCOMING).has(Param.BLUR));
        assertFalse(set.effective(GlassRole.COMPOSER).has(Param.TOP_WASH));
        assertTrue(set.effective(GlassRole.CONVERSATION_HEADER).has(Param.TOP_WASH));
    }

    @Test
    public void valuesAreClampedAndGarbageInherits() {
        FakeSharedPreferences prefs = new FakeSharedPreferences();
        prefs.edit()
                .putFloat(LiquidGlassMaterials.key(LiquidGlassMaterials.GLOBAL, Param.BLUR), 500f)
                .putFloat(LiquidGlassMaterials.key(LiquidGlassMaterials.GLOBAL, Param.RIM), Float.NaN)
                .putString(LiquidGlassMaterials.key(LiquidGlassMaterials.GLOBAL, Param.CORE), "not a number")
                .putFloat(LiquidGlassMaterials.key(LiquidGlassMaterials.GLOBAL, Param.TOP_WASH), 9f)
                .apply();
        GlassMaterial global = LiquidGlassMaterials.read(prefs).global();
        assertEquals(60f, global.get(Param.BLUR), 0f);
        assertEquals(0.22f, global.get(Param.TOP_WASH), 0f);
        assertFalse(global.has(Param.RIM));
        assertFalse(global.has(Param.CORE));
    }

    @Test
    public void clearProfileTouchesOnlyHeaderAndComposerAndRestoresExactly() {
        FakeSharedPreferences prefs = new FakeSharedPreferences();
        String composerRim = LiquidGlassMaterials.key(GlassRole.COMPOSER.key, Param.RIM);
        String fabBlur = LiquidGlassMaterials.key(GlassRole.FAB.key, Param.BLUR);
        prefs.edit().putFloat(composerRim, 1.4f).putFloat(fabBlur, 18f).apply();

        LiquidGlassMaterials.applyClearProfile(prefs);
        GlassMaterialSet set = LiquidGlassMaterials.read(prefs);
        GlassMaterial header = set.effective(GlassRole.CONVERSATION_HEADER);
        assertEquals(20f, header.get(Param.BLUR), 0f);
        assertEquals(0.05f, header.get(Param.TINT), 1e-6f);
        assertEquals(0f, header.get(Param.TOP_WASH), 0f);
        assertEquals(0f, header.get(Param.DISPERSION), 0f);
        assertEquals(0f, header.get(Param.BODY_LIGHT), 0f);
        assertTrue(header.get(Param.EDGE_BAND) >= 8f && header.get(Param.EDGE_BAND) <= 12f);
        assertTrue(header.get(Param.CORE) >= 0.10f && header.get(Param.CORE) <= 0.20f);
        assertTrue(header.get(Param.RIM) < 1f);
        assertEquals(20f, set.effective(GlassRole.COMPOSER).get(Param.BLUR), 0f);
        assertEquals(18f, set.effective(GlassRole.FAB).get(Param.BLUR), 0f);
        assertTrue(LiquidGlassMaterials.segmented(prefs));
        assertTrue(LiquidGlassMaterials.hasPrevious(prefs));

        // A second application keeps the first snapshot.
        LiquidGlassMaterials.applyClearProfile(prefs);
        assertTrue(LiquidGlassMaterials.restorePrevious(prefs));
        GlassMaterialSet restored = LiquidGlassMaterials.read(prefs);
        assertEquals(1.4f, restored.effective(GlassRole.COMPOSER).get(Param.RIM), 1e-6f);
        assertFalse(restored.effective(GlassRole.COMPOSER).has(Param.BLUR));
        assertTrue(restored.effective(GlassRole.CONVERSATION_HEADER).isEmpty());
        assertEquals(18f, restored.effective(GlassRole.FAB).get(Param.BLUR), 0f);
        assertFalse(LiquidGlassMaterials.segmented(prefs));
        assertFalse(LiquidGlassMaterials.hasPrevious(prefs));
    }

    @Test
    public void everyKeyCrossesTheBridgeAndIsExported() {
        Set<String> keys = new HashSet<>(LiquidGlassMaterials.allKeys());
        assertEquals((GlassRole.values().length + 1) * Param.values().length, keys.size());
        keys.add(LiquidGlassMaterials.SEGMENTED);
        keys.add(LiquidGlassMaterials.PROFILE);
        keys.add(LiquidGlassMaterials.PREVIOUS);
        for (String key : keys) {
            PreferenceSchema.Entry entry = PreferenceSchema.entry(key);
            assertNotNull(key + " missing from the schema", entry);
            assertEquals(key, PreferenceSchema.Store.PUBLIC, entry.store);
            assertTrue(key + " must be exportable", PreferenceSchema.isExportable(key));
        }
        // The schema spells the keys out; nothing extra under the material prefix either.
        for (String key : PreferenceSchema.all().keySet()) {
            if (key.startsWith(LiquidGlassMaterials.PREFIX)) assertTrue(key + " is not a material key", keys.contains(key));
        }
    }

    @Test
    public void materialKeyChangesWithEveryParameter() {
        GlassMaterial base = GlassMaterial.INHERIT;
        Set<String> seen = new HashSet<>();
        seen.add(base.key());
        for (Param param : Param.values()) {
            String key = base.with(param, param.max).key();
            assertNotEquals(param.key, base.key(), key);
            assertTrue(param.key + " collides", seen.add(key));
        }
    }

    @Test
    public void everySurfaceHasARole() {
        for (LiquidGlassSettings.Surface surface : LiquidGlassSettings.Surface.values()) {
            if (surface == LiquidGlassSettings.Surface.BUBBLES) continue;
            assertNotNull(surface.name(), LiquidGlassMaterials.role(surface));
        }
    }
}
