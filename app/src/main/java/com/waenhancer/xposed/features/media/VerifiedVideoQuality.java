package com.waenhancer.xposed.features.media;

import com.waenhancer.xposed.core.HookTransaction;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashSet;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;

/**
 * HD video quality profile for the audited WhatsApp 2.26.46.82 host (see
 * {@link VerifiedVideoFrameRate} for the DEX gate). It imposes no size, duration or bitrate cap:
 * the host's own adaptive budget decides the encode bitrate, fed with the most permissive inputs
 * the host itself defines for its original-quality profile.
 *
 * <p>Why the profile and not the final spec: {@code X.8hD.A02} computes
 * {@code videoMaxBitrate = min(spec.A03, w*h*Ru1.A00(...), Ru1.A03(...), sourceBitrate)} and
 * returns a <em>copy</em> of the spec built through the constructor. A constructor hook
 * therefore ran after that calculation and overwrote the native result with a fixed 24 Mbps,
 * which is what pushed long clips past the server's upload limit. Here only the profile that
 * {@code X.8bu.A01(int quality, long durationMs)} returns for the HD tier (3) is adjusted, so the
 * native calculation still runs on top of it.</p>
 *
 * <p>Fields of {@code X.8oA} (ProcessVideoQuality), named by the host's {@code toString()} and
 * addressed by exact name and type: A02 videoLimitMb, A04 videoMaxEdge, A03 videoMaxBitrate,
 * A0F allow2160p, A0G keepsSourceBitrate.</p>
 *
 * <ul>
 *   <li>{@code allow2160p} + {@code videoMaxEdge 3840} (real resolution): the host's own switch
 *       for output above 1080p; its tiering and codec clamps still choose the size.</li>
 *   <li>{@code keepsSourceBitrate}: the native bound that never exceeds the source bitrate, and
 *       skips the raw-upload bitrate check ({@code PlayableMediaProcessor}).</li>
 *   <li>{@code videoLimitMb}: the native budget input; also the raw-upload size check
 *       ({@code FileSizeOverLimit}, decimal MB). The default is the host's own maximum for its
 *       original-quality profile (1800).</li>
 *   <li>{@code videoMaxBitrate}: a ceiling the native min() applies, raised so it does not bind
 *       below the source bitrate.</li>
 * </ul>
 *
 * Remote limits are not touched. The server answers HTTP 413 above an undisclosed size for
 * conventional video messages; the host's only native route to a larger limit is the
 * entitlement-gated original-quality option (ORIGINAL_QUALITY_MEDIA), which is left alone.
 */
final class VerifiedVideoQuality {
    /** Host clamp for OriginalQualityVideoTuning size_limit_mb (8bu.A01 case 10). */
    static final int MAX_LIMIT_MIB = 1800;
    /** Legacy slider positions (30..90) never had an effect; below this they mean "no ceiling". */
    static final int MIN_USER_LIMIT_MIB = 100;
    static final int HD_MAX_EDGE = 3840;
    /** Far above any source bitrate, yet finite: the native min() and the encoder clamp it. */
    static final int BITRATE_CEILING_BPS = 200_000_000;
    private static final int HD_TIER = 3;
    private static final String TUNING_CLASS = "8bu";

    private static String hostClass(String simpleName) {
        return "X.".concat(simpleName);
    }

    private VerifiedVideoQuality() {}

    /** Slider value to a ceiling in MiB; unset, invalid and legacy values mean the host maximum. */
    static int limitMib(float stored) {
        if (Float.isNaN(stored) || stored < MIN_USER_LIMIT_MIB) return MAX_LIMIT_MIB;
        return Math.min(MAX_LIMIT_MIB, Math.round(stored));
    }

    /** Effective ProcessVideoQuality values for the HD profile. */
    record SpecPolicy(int limitMb, int maxEdge, int maxBitrate, boolean allow2160p,
                      boolean keepsSourceBitrate) {}

    /** Only ever raises a native edge, ceiling or flag; the limit is the user's explicit ceiling. */
    static SpecPolicy specPolicy(int nativeEdge, int nativeBitrate, boolean nativeAllow2160p,
                                 int limitMib, boolean realResolution) {
        return new SpecPolicy(
                limitMib,
                realResolution ? Math.max(nativeEdge, HD_MAX_EDGE) : nativeEdge,
                Math.max(nativeBitrate, BITRATE_CEILING_BPS),
                nativeAllow2160p || realResolution,
                true);
    }

    static void install(HookTransaction tx, ClassLoader loader, Class<?> processSpec,
                        int limitMib, boolean realResolution) throws Exception {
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

        var logged = new HashSet<String>();
        tx.hook(profile, new XC_MethodHook() {
            @Override protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                Object spec = param.getResult();
                if (param.hasThrowable() || spec == null || !processSpec.isInstance(spec)) return;
                if (!(param.args[0] instanceof Integer tier) || tier != HD_TIER) return;
                int oldLimit = limit.getInt(spec);
                int oldEdge = edge.getInt(spec);
                int oldBitrate = maxBitrate.getInt(spec);
                boolean oldAllow = allow2160p.getBoolean(spec);
                boolean oldKeeps = keepsSource.getBoolean(spec);
                SpecPolicy policy = specPolicy(oldEdge, oldBitrate, oldAllow, limitMib, realResolution);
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
                String log = "HD profile native limit=" + oldLimit + " edge=" + oldEdge
                        + " maxBitrate=" + oldBitrate + " allow2160p=" + oldAllow
                        + " keepsSourceBitrate=" + oldKeeps + " -> limit=" + policy.limitMb()
                        + " edge=" + policy.maxEdge() + " maxBitrate=" + policy.maxBitrate()
                        + " allow2160p=" + policy.allow2160p() + " keepsSourceBitrate=true";
                synchronized (logged) {
                    if (logged.size() < 16 && logged.add(log)) {
                        XposedBridge.log("[WAEX] MediaQuality " + log);
                    }
                }
            }
        });
    }
}
