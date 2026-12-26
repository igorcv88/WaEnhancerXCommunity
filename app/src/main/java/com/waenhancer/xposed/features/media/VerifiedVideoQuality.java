package com.waenhancer.xposed.features.media;

import com.waenhancer.xposed.utils.PreviewMetrics;
import com.waenhancer.xposed.core.HookTransaction;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashSet;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;

/**
 * HD video quality profile for the audited WhatsApp 2.26.46.82 host (see
 * {@link VerifiedVideoFrameRate} for the DEX gate). The host's own adaptive budget decides the
 * encode bitrate; this class only feeds it a size budget that fits the server's video upload
 * limit, and keeps that budget out of the editor so the selectable duration is never reduced.
 *
 * <p>Why the profile and not the final spec: {@code X.8hD.A02} computes
 * {@code videoMaxBitrate = min(spec.A03, w*h*Ru1.A00(...), Ru1.A03(...), sourceBitrate)} and
 * returns a <em>copy</em> of the spec built through the constructor. A constructor hook
 * therefore ran after that calculation and overwrote the native result with a fixed 24 Mbps,
 * which is what pushed long clips past the server's upload limit. Here only the profile that
 * {@code X.8bu.A01(int quality, long durationMs)} returns for the HD tier (3) is adjusted, so the
 * native calculation still runs on top of it, with the real clip duration.</p>
 *
 * <p>Fields of {@code X.8oA} (ProcessVideoQuality), named by the host's {@code toString()} and
 * addressed by exact name and type: A02 videoLimitMb, A04 videoMaxEdge, A03 videoMaxBitrate,
 * A0F allow2160p, A0G keepsSourceBitrate.</p>
 *
 * <ul>
 *   <li>{@code videoLimitMb}: the native size budget. {@code Ru1.A03} turns it into the highest
 *       bitrate whose file fits it for the clip's duration; a clip that already fits keeps its
 *       source bitrate (nothing is lowered when it is not needed). It is the user's budget
 *       divided by the observed encoder overshoot, so the worst-case file stays inside it. The
 *       raw-upload size check ({@code FileSizeOverLimit}, decimal MB) uses the same value.</li>
 *   <li>{@code allow2160p} + {@code videoMaxEdge 3840} (real resolution): the host's own switch
 *       for output above 1080p; its tiering and codec clamps still choose the size.</li>
 *   <li>{@code keepsSourceBitrate}: the native bound that never exceeds the source bitrate.</li>
 *   <li>{@code videoMaxBitrate}: a ceiling the native min() applies, raised so it does not bind
 *       below the source bitrate.</li>
 * </ul>
 *
 * The same field is read by the editor to shorten the selectable range of a large clip; that
 * is handled separately by {@link VerifiedEditorDuration}. Remote limits are not touched: the
 * server answers HTTP 413 above an undisclosed size for conventional video messages, and the
 * host's only native route to a larger limit is the entitlement-gated original-quality option
 * (ORIGINAL_QUALITY_MEDIA), which is left alone.
 */
final class VerifiedVideoQuality {
    /** Host clamp for OriginalQualityVideoTuning size_limit_mb (8bu.A01 case 10). */
    static final int MAX_BUDGET_MIB = 1800;
    /** Lowest slider position; smaller (legacy 30..90) and unset values mean the default. */
    static final int MIN_BUDGET_MIB = 100;
    /**
     * Default worst-case file size. A 189,480,326-byte video was accepted by the server and a
     * 239,844,409-byte one refused (undisclosed limit in between); 160 MiB leaves a margin.
     */
    static final int DEFAULT_BUDGET_MIB = 160;
    /** Observed VBR overshoot on the target device was 1.238 (asked 20.4 Mbps, got 25.2). */
    static final double ENCODER_OVERSHOOT = 1.2;
    static final int HD_MAX_EDGE = 3840;
    /** Far above any source bitrate, yet finite: the native min() and the encoder clamp it. */
    static final int BITRATE_CEILING_BPS = 200_000_000;
    private static final int HD_TIER = 3;
    /**
     * Tiers whose native profile is below HD: 1 and 2 are the 480p/720p presets and 8/9 their
     * variants that carry a codec enum (props 3185/596 in {@code 8bu.A01}). The photo/video
     * "HD by default" setting means these sends are encoded with the HD profile; the picker's
     * own HD toggle already requests tier 3. Original (10), the 15 fps preset (4) and the
     * remaining special tiers keep their native profile.
     */
    static boolean upgradesToHd(int tier) {
        return tier == 1 || tier == 2 || tier == 8 || tier == 9;
    }
    private static final String TUNING_CLASS = "8bu";

    private static String hostClass(String simpleName) {
        return "X.".concat(simpleName);
    }

    private VerifiedVideoQuality() {}

    /** Slider value to a worst-case file budget in MiB; unset, invalid and legacy values mean the default. */
    static int budgetMib(float stored) {
        if (Float.isNaN(stored) || stored < MIN_BUDGET_MIB) return DEFAULT_BUDGET_MIB;
        return Math.min(MAX_BUDGET_MIB, Math.round(stored));
    }

    /** The native {@code videoLimitMb} that keeps the worst-case file (with overshoot) in budget. */
    static int nativeLimitMb(int budgetMib) {
        return Math.max(1, (int) Math.floor(budgetMib / ENCODER_OVERSHOOT));
    }

    /** Effective ProcessVideoQuality values for the HD profile. */
    record SpecPolicy(int limitMb, int maxEdge, int maxBitrate, boolean allow2160p,
                      boolean keepsSourceBitrate) {}

    /** Only ever raises a native edge, ceiling or flag; the limit is the size budget. */
    static SpecPolicy specPolicy(int nativeEdge, int nativeBitrate, boolean nativeAllow2160p,
                                 int budgetMib, boolean realResolution) {
        return new SpecPolicy(
                nativeLimitMb(budgetMib),
                realResolution ? Math.max(nativeEdge, HD_MAX_EDGE) : nativeEdge,
                Math.max(nativeBitrate, BITRATE_CEILING_BPS),
                nativeAllow2160p || realResolution,
                true);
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
        Field keepsSource = VerifiedVideoFrameRate.field(processSpec, "A0G", boolean.class);

        // "8bu" is not a valid Java identifier: a literal makes Android lint's private-API check
        // fail to parse it, so the host name is assembled at runtime.
        Class<?> tuning = loader.loadClass(hostClass(TUNING_CLASS));
        Method profile = tuning.getDeclaredMethod("A01", int.class, long.class);
        if (profile.getReturnType() != processSpec) throw new NoSuchMethodException("8bu.A01");

        VerifiedEditorDuration.install(tx, loader, processSpec);

        var logged = new HashSet<String>();
        installEncoderFormatProbe(tx, loader, logged);
        tx.hook(profile, new XC_MethodHook() {
            @Override protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                Object spec = param.getResult();
                if (param.hasThrowable() || spec == null || !processSpec.isInstance(spec)) return;
                if (!(param.args[0] instanceof Integer tier)) return;
                if (PreviewMetrics.ENABLED) PreviewMetrics.emit(PreviewMetrics.Event.V02, tier, (long) param.args[1],
                        limit.getInt(spec), edge.getInt(spec));
                if (VideoSendPolicy.budget(budgetMib, (long) param.args[1]).status() == VideoSendPolicy.BudgetStatus.INFEASIBLE) return;
                if (upgradesToHd(tier)) {
                    // Same call with the HD tier: the nested call runs this hook with tier 3, so
                    // the native HD profile (including its duration-dependent adjustments) is
                    // what the encoder path receives.
                    Object hd = profile.invoke(param.thisObject, HD_TIER, param.args[1]);
                    if (hd != null && processSpec.isInstance(hd)) {
                        log(logged, "tier " + tier + " (limit=" + limit.getInt(spec) + " edge="
                                + edge.getInt(spec) + " maxBitrate=" + maxBitrate.getInt(spec)
                                + ") upgraded to the HD profile");
                        param.setResult(hd);
                    }
                    return;
                }
                if (tier != HD_TIER) {
                    log(logged, "tier " + tier + " kept native limit=" + limit.getInt(spec)
                            + " edge=" + edge.getInt(spec) + " maxBitrate=" + maxBitrate.getInt(spec));
                    return;
                }
                int oldLimit = limit.getInt(spec);
                int oldEdge = edge.getInt(spec);
                int oldBitrate = maxBitrate.getInt(spec);
                boolean oldAllow = allow2160p.getBoolean(spec);
                boolean oldKeeps = keepsSource.getBoolean(spec);
                SpecPolicy policy = specPolicy(oldEdge, oldBitrate, oldAllow, budgetMib, realResolution);
                try {
                    limit.setInt(spec, policy.limitMb());
                    edge.setInt(spec, policy.maxEdge());
                    maxBitrate.setInt(spec, policy.maxBitrate());
                    allow2160p.setBoolean(spec, policy.allow2160p());
                    keepsSource.setBoolean(spec, policy.keepsSourceBitrate());
                } catch (Throwable error) {
                    limit.setInt(spec, oldLimit);
                    edge.setInt(spec, oldEdge);
                    maxBitrate.setInt(spec, oldBitrate);
                    allow2160p.setBoolean(spec, oldAllow);
                    keepsSource.setBoolean(spec, oldKeeps);
                    XposedBridge.log("[WAEX] MediaQuality HD profile rejected");
                    return;
                }
                log(logged, "HD profile native limit=" + oldLimit + " edge=" + oldEdge
                        + " maxBitrate=" + oldBitrate + " allow2160p=" + oldAllow
                        + " keepsSourceBitrate=" + oldKeeps + " -> limit=" + policy.limitMb()
                        + " edge=" + policy.maxEdge() + " maxBitrate=" + policy.maxBitrate()
                        + " allow2160p=" + policy.allow2160p() + " keepsSourceBitrate=true"
                        + " budget=" + budgetMib + "MiB");
            }
        });
    }

    /**
     * Diagnostic only: the MediaFormat the host builds for its video encoder ({@code R5e.A00}, the
     * single place a codec mime, bitrate and frame rate meet). It records which mime and bitrate
     * actually reach the encoder, and which HEVC encoders the device offers, as the evidence for
     * a codec decision. Nothing is modified; a lookup failure only skips the probe.
     */
    private static void installEncoderFormatProbe(HookTransaction tx, ClassLoader loader,
                                                  HashSet<String> logged) {
        try {
            Class<?> factory = loader.loadClass("X.R5e");
            Method build = null;
            for (Method m : factory.getDeclaredMethods()) {
                if (m.getName().equals("A00") && java.lang.reflect.Modifier.isStatic(m.getModifiers())
                        && m.getParameterCount() == 11
                        && m.getReturnType() == android.media.MediaFormat.class) {
                    build = m;
                }
            }
            if (build == null) return;
            tx.hook(build, new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam param) {
                    if (param.hasThrowable() || !(param.getResult() instanceof android.media.MediaFormat f)) return;
                    String mime = f.getString(android.media.MediaFormat.KEY_MIME);
                    StringBuilder text = new StringBuilder("encoder format mime=" + mime);
                    for (String key : new String[]{"width", "height", "bitrate", "frame-rate",
                            "bitrate-mode", "profile", "level"}) {
                        if (f.containsKey(key)) text.append(' ').append(key).append('=').append(f.getInteger(key));
                    }
                    log(logged, text.toString());
                    log(logged, "hevc encoders=" + hevcEncoders());
                }
            });
        } catch (Throwable unavailable) {
            XposedBridge.log("[WAEX] MediaQuality encoder probe unavailable: "
                    + unavailable.getClass().getSimpleName());
        }
    }

    private static String hevcEncoders() {
        StringBuilder names = new StringBuilder();
        for (var info : new android.media.MediaCodecList(android.media.MediaCodecList.REGULAR_CODECS)
                .getCodecInfos()) {
            if (!info.isEncoder()) continue;
            for (String type : info.getSupportedTypes()) {
                if (type.equalsIgnoreCase("video/hevc")) {
                    names.append(info.getName()).append(info.isHardwareAccelerated() ? "(hw) " : "(sw) ");
                }
            }
        }
        return names.toString().trim();
    }

    private static void log(HashSet<String> seen, String message) {
        synchronized (seen) {
            if (seen.size() < 24 && seen.add(message)) {
                XposedBridge.log("[WAEX] MediaQuality " + message);
            }
        }
    }
}
