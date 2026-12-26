package com.waenhancer.xposed.features.media;

import com.waenhancer.xposed.core.HookTransaction;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;

/**
 * Keeps the size budget out of the video editor's selectable duration (audited WhatsApp
 * 2.26.46.82 host, see {@link VerifiedVideoFrameRate}). The user can always select and send the
 * full clip; the encode bitrate, not the length, absorbs the size budget.
 *
 * <p>The editor derives the longest range it lets the user keep from the ProcessVideoQuality
 * size limit ({@code X.8oA.A02}) in three places, all by the same rule: when the source file is
 * larger than the limit, the range shrinks proportionally to {@code limit / fileSize}.</p>
 *
 * <ul>
 *   <li>{@code VideoComposerViewModel.A00(spec, viewModel, long fileBytes, long durationMs)}</li>
 *   <li>{@code X.8jc.A01(media, spec, long fileBytes, boolean x4)} returning the pair
 *       (range, flag)</li>
 *   <li>{@code X.8jc.A00(media, spec, double)}: the duration that fits the limit at the
 *       estimated bitrate, folded with {@code min()} into {@code X.8jc.A04}'s range</li>
 * </ul>
 *
 * <p>The first two receive a zero file size, so the proportional shrink never triggers; the
 * third reports no budget bound. Everything else in those methods (the status 30 s limit, the
 * server-side maximum durations, minimum range) stays native. Methods are located by their
 * exact shape (static, parameter and return types), never by position alone; if any shape
 * differs the whole install throws and the transaction rolls back to the native editor.</p>
 */
final class VerifiedEditorDuration {
    private static final String EDITOR_MODEL =
            "com.whatsapp.mediacomposer.ui.app.viewmodel.VideoComposerViewModel";
    private static final String ESTIMATOR = "8jc";
    private static final long NO_BOUND_MS = Long.MAX_VALUE / 4;

    private VerifiedEditorDuration() {}

    static void install(HookTransaction tx, ClassLoader loader, Class<?> spec) throws Exception {
        Class<?> model = loader.loadClass(EDITOR_MODEL);
        Method editorRange = unique(model, "A00", true, long.class,
                spec, model, long.class, long.class);
        Class<?> estimator = loader.loadClass("X.".concat(ESTIMATOR));
        Method budgetDuration = uniqueByTail(estimator, "A00", long.class, spec, double.class);
        Method scaledRange = uniqueByTail(estimator, "A01", null, spec, long.class,
                boolean.class, boolean.class, boolean.class, boolean.class);

        XC_MethodHook zeroFileSize = new XC_MethodHook() {
            @Override protected void beforeHookedMethod(MethodHookParam param) {
                param.args[2] = 0L;
            }
        };
        tx.hook(editorRange, zeroFileSize);
        tx.hook(scaledRange, zeroFileSize);
        tx.hook(budgetDuration, new XC_MethodHook() {
            @Override protected void afterHookedMethod(MethodHookParam param) {
                if (!param.hasThrowable()) param.setResult(NO_BOUND_MS);
            }
        });
        XposedBridge.log("[WAEX] MediaQuality editor duration decoupled from the size budget");
    }

    /** The only declared method with this name, static-ness, return type and exact parameters. */
    static Method unique(Class<?> owner, String name, boolean isStatic, Class<?> returns,
                                 Class<?>... params) throws NoSuchMethodException {
        Method found = null;
        for (Method m : owner.getDeclaredMethods()) {
            if (!m.getName().equals(name) || Modifier.isStatic(m.getModifiers()) != isStatic) continue;
            if (!java.util.Arrays.equals(m.getParameterTypes(), params)) continue;
            if (returns != null && m.getReturnType() != returns) continue;
            if (found != null) throw new NoSuchMethodException(owner.getName() + "." + name + " ambiguous");
            found = m;
        }
        if (found == null) throw new NoSuchMethodException(owner.getName() + "." + name);
        found.setAccessible(true);
        return found;
    }

    /**
     * Instance method whose parameters after the first (the media handle, a host type that is
     * not needed here) match {@code tail} exactly.
     */
    static Method uniqueByTail(Class<?> owner, String name, Class<?> returns,
                                       Class<?>... tail) throws NoSuchMethodException {
        Method found = null;
        for (Method m : owner.getDeclaredMethods()) {
            if (!m.getName().equals(name) || Modifier.isStatic(m.getModifiers())) continue;
            Class<?>[] params = m.getParameterTypes();
            if (params.length != tail.length + 1) continue;
            if (!java.util.Arrays.equals(java.util.Arrays.copyOfRange(params, 1, params.length), tail)) continue;
            if (returns != null && m.getReturnType() != returns) continue;
            if (found != null) throw new NoSuchMethodException(owner.getName() + "." + name + " ambiguous");
            found = m;
        }
        if (found == null) throw new NoSuchMethodException(owner.getName() + "." + name);
        found.setAccessible(true);
        return found;
    }
}
