package com.waenhancer.xposed.features.media;

import com.waenhancer.xposed.core.HookTransaction;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashSet;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;

/**
 * Size policy for HD video sends on the audited WhatsApp 2.26.46.82 host (see
 * {@link VerifiedVideoFrameRate} for the DEX gate). Two contracts are used, both named by the
 * host's own {@code toString()} and reached by exact field name and type, never by position:
 *
 * <ul>
 *   <li>{@code X.8oA} (ProcessVideoQuality): A02 videoLimitMb, A04 videoMaxEdge, A03
 *       videoMaxBitrate, A0F allow2160p. {@code allow2160p} is the host's own switch for output
 *       above 1080p (the native original-quality profile sets it); raising it lets the host's
 *       tiering and codec clamps choose the resolution, so no dimension math is duplicated here.</li>
 *   <li>{@code X.RlA} (transcode parameters), read right before the encoder is prepared: A01
 *       baseline and A04 mainHigh bitrate. {@code X.RkB} (source metadata) supplies durationMs
 *       (A08) and audio bitrate (A00). The encode bitrate is only ever lowered.</li>
 * </ul>
 *
 * Why the cap exists: the host uploads the transcoded file and the server answers HTTP 413
 * ({@code failed_too_large}) above an undisclosed size. A 24 Mbps target on an 85 s clip produced
 * about 273 MB, and the encoder's VBR overshot its request by about 24%. A 189 MB file was accepted
 * on the same route; 160 MiB (about 168 MB) keeps a margin. This is a conservative budget derived
 * from those observations, not a proven server limit.
 */
final class VerifiedVideoBudget {
    /** Lowest budget: the value every legacy slider position effectively produced. */
    static final int MIN_BUDGET_MIB = 90;
    /** Highest budget offered; below the 189,480,326-byte file the server accepted. */
    static final int MAX_BUDGET_MIB = 160;
    static final int HD_MAX_EDGE = 3840;
    static final int HD_MAX_BITRATE_BPS = 24_000_000;
    /** Host's Ru1.A03 constant: share of the budget usable by the stream, container overhead. */
    private static final double NATIVE_SIZE_FACTOR = 0.95;
    /** Host's Ru1.A03 constant: audio/mux allowance subtracted from the budget, in bps. */
    private static final long NATIVE_OVERHEAD_BPS = 96_000L;
    /** Observed VBR overshoot on the target device was 1.238; keep the request below it. */
    private static final double VBR_HEADROOM = 1.2;
    /** Host's RlA.A00 floor for a main/high-profile bitrate. */
    private static final int MIN_VIDEO_BPS = 655_000;

    private VerifiedVideoBudget() {}

    /** Slider value to a whole budget in MiB; unset or invalid values mean the maximum. */
    static int budgetMib(float stored) {
        if (Float.isNaN(stored) || stored <= 0f) return MAX_BUDGET_MIB;
        return Math.max(MIN_BUDGET_MIB, Math.min(MAX_BUDGET_MIB, Math.round(stored)));
    }

    /**
     * Highest video bitrate whose worst-case file still fits {@code budgetMib}, or 0 when the
     * duration is unknown (no cap is applied then). Long math throughout: no int overflow.
     */
    static int targetVideoBps(int budgetMib, long durationMs, long audioBps) {
        if (budgetMib <= 0 || durationMs <= 0) return 0;
        double total = budgetMib * 1048576.0 * 8.0 * NATIVE_SIZE_FACTOR * 1000.0 / durationMs;
        double video = (total - Math.max(audioBps, NATIVE_OVERHEAD_BPS)) / VBR_HEADROOM;
        if (video >= Integer.MAX_VALUE) return Integer.MAX_VALUE;
        return (int) Math.max(MIN_VIDEO_BPS, video);
    }

    /** Never raises a bitrate; leaves it alone when the target or the current value is unknown. */
    static int capBitrate(int current, int target) {
        if (target <= 0 || current <= 0) return current;
        return Math.min(current, target);
    }

    /** Effective ProcessVideoQuality values for the verified host. */
    record SpecPolicy(int limitMb, int maxEdge, int maxBitrate, boolean allow2160p) {}

    static SpecPolicy specPolicy(int nativeEdge, int nativeBitrate, boolean nativeAllow2160p,
                                 int budgetMib, boolean realResolution) {
        return new SpecPolicy(
                budgetMib,
                realResolution ? Math.max(nativeEdge, HD_MAX_EDGE) : nativeEdge,
                Math.max(nativeBitrate, HD_MAX_BITRATE_BPS),
                nativeAllow2160p || realResolution);
    }

    static void install(HookTransaction tx, ClassLoader loader, Class<?> processSpec,
                        int budgetMib, boolean realResolution) throws Exception {
        if (!processSpec.getName().equals("X.8oA")) {
            throw new IllegalStateException("unverified media spec shape");
        }
        Field limit = VerifiedVideoFrameRate.field(processSpec, "A02", int.class);
        Field edge = VerifiedVideoFrameRate.field(processSpec, "A04", int.class);
        Field maxBitrate = VerifiedVideoFrameRate.field(processSpec, "A03", int.class);
        Field allow2160p = VerifiedVideoFrameRate.field(processSpec, "A0F", boolean.class);

        Class<?> params = Class.forName("X.RlA", false, loader);
        Class<?> metadata = Class.forName("X.RkB", false, loader);
        Field baseline = VerifiedVideoFrameRate.field(params, "A01", int.class);
        Field mainHigh = VerifiedVideoFrameRate.field(params, "A04", int.class);
        Field width = VerifiedVideoFrameRate.field(params, "A0C", int.class);
        Field height = VerifiedVideoFrameRate.field(params, "A0A", int.class);
        Field durationMs = VerifiedVideoFrameRate.field(metadata, "A08", long.class);
        Field audioBps = VerifiedVideoFrameRate.field(metadata, "A00", int.class);
        // RlA.A00() is the bitrate the encoder is configured with (it picks baseline or main/high
        // by profile level and caches A04), so the cap is measured on exactly that value.
        Method effective = params.getDeclaredMethod("A00");
        if (effective.getReturnType() != int.class) throw new NoSuchMethodException("RlA.A00");
        effective.setAccessible(true);

        var logged = new HashSet<String>();

        tx.hookAllConstructors(processSpec, new XC_MethodHook() {
            @Override protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                if (param.hasThrowable()) return;
                Object spec = param.thisObject;
                int oldLimit = limit.getInt(spec);
                int oldEdge = edge.getInt(spec);
                int oldBitrate = maxBitrate.getInt(spec);
                boolean oldAllow = allow2160p.getBoolean(spec);
                SpecPolicy policy = specPolicy(oldEdge, oldBitrate, oldAllow, budgetMib, realResolution);
                try {
                    limit.setInt(spec, policy.limitMb());
                    edge.setInt(spec, policy.maxEdge());
                    maxBitrate.setInt(spec, policy.maxBitrate());
                    allow2160p.setBoolean(spec, policy.allow2160p());
                } catch (Throwable error) {
                    limit.setInt(spec, oldLimit);
                    edge.setInt(spec, oldEdge);
                    maxBitrate.setInt(spec, oldBitrate);
                    allow2160p.setBoolean(spec, oldAllow);
                    XposedBridge.log("[WAEX] MediaQuality spec rejected");
                    return;
                }
                log(logged, "spec native limit=" + oldLimit + " edge=" + oldEdge + " maxBitrate="
                        + oldBitrate + " allow2160p=" + oldAllow + " -> limit=" + policy.limitMb()
                        + " edge=" + policy.maxEdge() + " maxBitrate=" + policy.maxBitrate()
                        + " allow2160p=" + policy.allow2160p());
            }
        });

        for (String name : VerifiedVideoFrameRate.PREPARE_CLASSES) {
            tx.hook(VerifiedVideoFrameRate.prepareMethod(loader, name), new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    Object input = param.args[1];
                    Object result = param.args[2];
                    if (input == null || result == null) return;
                    long duration = durationMs.getLong(input);
                    int target = targetVideoBps(budgetMib, duration, audioBps.getInt(input));
                    if (target <= 0) return;
                    int before = (Integer) effective.invoke(result);
                    int base = baseline.getInt(result);
                    int main = mainHigh.getInt(result);
                    boolean capped = before > target;
                    if (capped) {
                        // Both branches of RlA.A00() then return the target.
                        baseline.setInt(result, capBitrate(base, target));
                        mainHigh.setInt(result, target);
                    }
                    long bytes = ((long) (capped ? target : before) + Math.max(audioBps.getInt(input),
                            NATIVE_OVERHEAD_BPS)) * duration / 8000L;
                    log(logged, "budget=" + budgetMib + "MiB durationMs=" + duration
                            + " size=" + width.getInt(result) + "x" + height.getInt(result)
                            + " bitrate " + before + (capped ? "->" + target : " kept")
                            + " (cap " + target + ") nominalBytes~" + bytes);
                }
            });
        }
    }

    private static void log(HashSet<String> seen, String message) {
        synchronized (seen) {
            if (seen.size() < 32 && seen.add(message)) {
                XposedBridge.log("[WAEX] MediaQuality " + message);
            }
        }
    }
}
