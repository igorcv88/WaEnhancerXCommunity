package com.waenhancer.xposed.features.media;

import com.waenhancer.xposed.utils.PreviewMetrics;
import android.media.MediaCodecInfo;
import android.media.MediaCodecList;
import android.media.MediaFormat;

import com.waenhancer.xposed.core.HookTransaction;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayDeque;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;

/**
 * Applies {@link VideoSendPolicy} to the spec the transcoder really consumes (WhatsApp 2.26.46.82,
 * gated by the DEX hashes in {@link VerifiedVideoFrameRate}).
 *
 * <p>Why here: {@code PlayableMediaProcessor} builds the encoder parameters ({@code RlA}) from the
 * job's final spec, {@code 7nl.A06()}: {@code Ru1.A05(maxEdge=A04, shortEdge=A05,
 * allow2160p=A0F)} picks the size and {@code baseline = A03} (bounded by the source bitrate when
 * {@code A0G}). That spec is not the tier profile of {@code 8bu.A01}: the Jarvis quality selector
 * inside {@code 8hD.A02} builds {@code new 8oA(...)} from its own ladder (the 478x850/1.6 Mbps
 * encode, forced through {@code videoShortEdge}), and the tier-7 shortcut {@code 8hD.A01} returns a
 * native profile (720x1280/3 Mbps). The copy helper {@code 8oA.A00} always carries limit, edge,
 * short edge, allow2160p and keepsSourceBitrate over from that base spec.</p>
 *
 * <ul>
 *   <li>{@code 8hD.A02} (after): the final spec with the real (trimmed) duration.</li>
 *   <li>Transcode job constructors ({@code 7nj}, {@code 7nk}, {@code 7ni}): backstop for specs that
 *       did not pass through {@code 8hD.A02}; full source duration (smaller, never larger).</li>
 *   <li>Encoder configure ({@code Rud.A02}, inside {@code SKU/SKW.Cwu}): the request is lowered by
 *       the measured overshoot so the delivered bitrate is the baseline.</li>
 * </ul>
 * Original-quality specs ({@code videoMaxBitrate == Integer.MAX_VALUE}) are left native.
 */
final class VerifiedSendSpec {
    private static final int MAX_LOG_LINES = 96;
    private static final java.util.Set<String> SEEN = new java.util.HashSet<>();

    private VerifiedSendSpec() {}

    private static String host(String simpleName) {
        // Names such as "8hD" are not Java identifiers; lint's private-API check cannot parse them.
        return "X.".concat(simpleName);
    }

    static void install(HookTransaction tx, ClassLoader loader, Class<?> spec, int budgetMib,
                        boolean realResolution, boolean maxFps, boolean uhdTrial) throws Exception {
        Field limit = VerifiedVideoFrameRate.field(spec, "A02", int.class);
        Field bitrate = VerifiedVideoFrameRate.field(spec, "A03", int.class);
        Field edge = VerifiedVideoFrameRate.field(spec, "A04", int.class);
        Field shortEdge = VerifiedVideoFrameRate.field(spec, "A05", int.class);
        Field allow2160p = VerifiedVideoFrameRate.field(spec, "A0F", boolean.class);
        Field keepsSource = VerifiedVideoFrameRate.field(spec, "A0G", boolean.class);
        Field sourceFps = VerifiedVideoFrameRate.field(spec, "A0D", Integer.class);

        Class<?> media = loader.loadClass(host("9ZA"));
        Method width = media.getMethod("Bdi");
        Method height = media.getMethod("AzT");
        Method rotation = media.getMethod("BNK");
        if (width.getReturnType() != int.class || height.getReturnType() != int.class
                || rotation.getReturnType() != int.class) {
            throw new NoSuchMethodException("9ZA size");
        }
        Class<?> mediaInfo = loader.loadClass(host("8fk"));
        Method sourceBitrate = staticOneArg(mediaInfo, "A00", int.class);
        Method durationMs = staticOneArg(mediaInfo, "A01", long.class);

        Class<?> builder = loader.loadClass(host("8hD"));
        Method finalSpec = null;
        for (Method m : builder.getDeclaredMethods()) {
            Class<?>[] p = m.getParameterTypes();
            if (m.getName().equals("A02") && m.getReturnType() == spec && p.length == 12
                    && p[2] == media && p[5] == int.class && p[6] == long.class && p[7] == long.class) {
                finalSpec = m;
            }
        }
        if (finalSpec == null) throw new NoSuchMethodException("8hD.A02");

        int limitMb = VideoSendPolicy.limitMb(budgetMib);
        var support = new AvcSupport();

        var decisions = new VideoSendPolicy.Decisions();
        var ownedParams = new VideoSendPolicy.Decisions();
        var jobs = new VideoSendPolicy.Decisions();
        var processing = new ThreadLocal<ArrayDeque<Long>>();
        for (Method copy : spec.getDeclaredMethods()) {
            if (!copy.getName().equals("A00") || copy.getReturnType() != spec
                    || copy.getParameterCount() != 15 || copy.getParameterTypes()[1] != spec) continue;
            tx.hook(copy, new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam param) {
                    if (!param.hasThrowable()) decisions.copy(param.args[1], param.getResult());
                }
            });
        }

        class Applier {
            void apply(String path, Object s, Object m, long ms) {
                try {
                    decisions.put(s, 0);
                    if (bitrate.getInt(s) == Integer.MAX_VALUE) {
                        log(path + " original quality kept native");
                        return;
                    }
                    VideoSendPolicy.Budget budget = VideoSendPolicy.budget(budgetMib, ms);
                    int videoBps = budget.videoBps();
                    if (budget.status() != VideoSendPolicy.BudgetStatus.FEASIBLE) {
                        log(path + " budget=" + budget.status() + "; current spec kept");
                        return;
                    }
                    int w = (int) width.invoke(m), h = (int) height.invoke(m);
                    int rot = (int) rotation.invoke(m);
                    if (rot == 90 || rot == 270) { int t = w; w = h; h = t; }
                    long srcBps = 0;
                    try { srcBps = (int) sourceBitrate.invoke(null, m); } catch (Throwable ignored) { }
                    int fps = maxFps ? VerifiedVideoFrameRate.targetFps((Integer) sourceFps.get(s)) : 30;
                    int newEdge = VideoSendPolicy.maxEdge(w, h, videoBps, srcBps, fps, realResolution, support, uhdTrial);

                    String before = "limit=" + limit.getInt(s) + " edge=" + edge.getInt(s)
                            + " short=" + shortEdge.getInt(s) + " bitrate=" + bitrate.getInt(s)
                            + " 2160p=" + allow2160p.getBoolean(s) + " keeps=" + keepsSource.getBoolean(s);
                    limit.setInt(s, limitMb);
                    bitrate.setInt(s, videoBps);
                    edge.setInt(s, newEdge);
                    shortEdge.setInt(s, 0);
                    allow2160p.setBoolean(s, newEdge > VideoSendPolicy.EDGE_1080P);
                    keepsSource.setBoolean(s, true);
                    if (PreviewMetrics.ENABLED) PreviewMetrics.emit(PreviewMetrics.Event.V03, ms, fps, newEdge,
                            videoBps, newEdge > VideoSendPolicy.EDGE_1080P ? 1 : 0, budgetMib);
                    decisions.put(s, ms);
                    log(path + " source=" + w + "x" + h + " srcBitrate=" + srcBps
                            + " durationMs=" + ms + " fps=" + fps + " | " + before + " -> limit=" + limitMb
                            + " edge=" + newEdge + " short=0 bitrate=" + videoBps
                            + " 2160p=" + (newEdge > VideoSendPolicy.EDGE_1080P) + " keeps=true budget="
                            + budgetMib + "MiB");
                } catch (Throwable error) {
                    log(path + " policy skipped: " + error.getClass().getSimpleName());
                }
            }
        }
        var applier = new Applier();

        tx.hook(finalSpec, new XC_MethodHook() {
            @Override protected void afterHookedMethod(MethodHookParam param) {
                Object s = param.getResult();
                if (param.hasThrowable() || !spec.isInstance(s) || !media.isInstance(param.args[2])) return;
                long full = 0;
                try { full = (long) durationMs.invoke(null, param.args[2]); } catch (Throwable ignored) { }
                long ms = VideoSendPolicy.effectiveDurationMs(full, (long) param.args[6], (long) param.args[7]);
                applier.apply("final spec quality=" + param.args[5], s, param.args[2], ms);
            }
        });

        for (String job : new String[]{"7nj", "7nk", "7ni"}) {
            Class<?> type = loader.loadClass(host(job));
            Constructor<?> ctor = null;
            for (Constructor<?> c : type.getDeclaredConstructors()) {
                Class<?>[] p = c.getParameterTypes();
                if (p.length > 3 && p[2] == spec && media.isAssignableFrom(p[0])) ctor = c;
            }
            if (ctor == null) throw new NoSuchMethodException(job + ".<init>");
            tx.hook(ctor, new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    Object s = param.args[2], m = param.args[0];
                    if (!spec.isInstance(s) || !media.isInstance(m)) return;
                    Long selected = decisions.get(s);
                    if (selected != null) {
                        if (selected > 0) applier.apply("job " + job + " selected", s, m, selected);
                        return;
                    }
                    long full = 0;
                    try { full = (long) durationMs.invoke(null, m); } catch (Throwable ignored) { }
                    applier.apply("job " + job + " backstop", s, m, full);
                }
            });
        }

        // A04 can resume on another thread. Scope the actual A06 read to each synchronous
        // invocation, then follow the returned RlA by identity across the encoder handoff.
        Class<?> jobClass = loader.loadClass(host("7nl"));
        Class<?> processor = loader.loadClass(
                "com.whatsapp.media.transcoder.playablemediaprocessor.PlayableMediaProcessor");
        Method process = null;
        for (Method candidate : processor.getDeclaredMethods()) {
            if (candidate.getName().equals("A04") && candidate.getParameterCount() == 5
                    && candidate.getParameterTypes()[0] == jobClass
                    && candidate.getParameterTypes()[1] == processor) process = candidate;
        }
        if (process == null) throw new NoSuchMethodException("PlayableMediaProcessor.A04");
        tx.hook(process, new XC_MethodHook() {
            @Override protected void beforeHookedMethod(MethodHookParam param) {
                var stack = processing.get();
                if (stack == null) processing.set(stack = new ArrayDeque<>());
                stack.push(0L);
            }
            @Override protected void afterHookedMethod(MethodHookParam param) {
                var stack = processing.get();
                if (stack != null && !stack.isEmpty()) stack.pop();
                if (stack != null && stack.isEmpty()) processing.remove();
            }
        });
        tx.hook(jobClass.getDeclaredMethod("A06"), new XC_MethodHook() {
            @Override protected void afterHookedMethod(MethodHookParam param) {
                var stack = processing.get();
                if (stack == null || stack.isEmpty()) return;
                Long selected = decisions.get(param.getResult());
                long job = jobs.id(param.thisObject);
                if (PreviewMetrics.ENABLED) PreviewMetrics.emit(PreviewMetrics.Event.V04, job,
                        selected == null ? 0 : 1, selected != null && selected > 0 ? 1 : 0, selected == null ? -1 : selected);
                stack.pop();
                stack.push(selected != null && selected > 0 ? job : 0L);
            }
        });
        installEncoderBudget(tx, loader, ownedParams);
        installResolutionProbe(tx, loader, processing, ownedParams);
        if (PreviewMetrics.ENABLED) observeValidation(tx, loader, jobClass, jobs, budgetMib);
    }

    // 93O.DTB reads 8d3.A03().length() in this validator. No paths, payloads or
    // network identifiers are recorded. A normal return is only a local observation.
    private static void observeValidation(HookTransaction tx, ClassLoader loader, Class<?> jobClass,
                                          VideoSendPolicy.Decisions jobs, int budgetMib) {
        try {
            Method output = loader.loadClass(host("8d3")).getDeclaredMethod("A03");
            if (output.getReturnType() != java.io.File.class) return;
            output.setAccessible(true);
            Method validation = loader.loadClass(host("8O9")).getDeclaredMethod("A00", jobClass, boolean.class);
            tx.hook(validation, new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam param) {
                    long job = jobs.id(param.args[0]);
                    long bytes = -1;
                    try {
                        if (android.os.Looper.myLooper() != android.os.Looper.getMainLooper()
                                && output.invoke(param.args[0]) instanceof java.io.File file) bytes = file.length();
                    } catch (Throwable unreadable) { /* Leave measurement unknown. */ }
                    PreviewMetrics.emit(PreviewMetrics.Event.V08, job, bytes, VideoSendPolicy.budgetBytes(budgetMib),
                            VideoSendPolicy.fits(bytes, budgetMib));
                    PreviewMetrics.emit(PreviewMetrics.Event.V09, job, param.hasThrowable() ? 0 : 1,
                            Boolean.TRUE.equals(param.args[1]) ? 1 : 0);
                }
            });
        } catch (Throwable unavailable) {
            log("local output measurement unavailable");
        }
    }

    private static Method staticOneArg(Class<?> owner, String name, Class<?> returns) throws Exception {
        for (Method m : owner.getDeclaredMethods()) {
            if (m.getName().equals(name) && Modifier.isStatic(m.getModifiers())
                    && m.getParameterCount() == 1 && m.getReturnType() == returns) {
                m.setAccessible(true);
                return m;
            }
        }
        throw new NoSuchMethodException(owner.getName() + "." + name);
    }

    /** Lowers the hardware encoder request so the delivered bitrate is the job's baseline. */
    private static void installEncoderBudget(HookTransaction tx, ClassLoader loader, VideoSendPolicy.Decisions ownedParams) throws Exception {
        Class<?> params = Class.forName(host("RlA"), false, loader);
        Field baseline = VerifiedVideoFrameRate.field(params, "A01", int.class);
        Class<?> rzq = Class.forName(host("RZq"), false, loader);
        Class<?> rud = Class.forName(host("Rud"), false, loader);
        Method configure = rud.getDeclaredMethod("A02", MediaFormat.class, rzq,
                Class.forName(host("Qex"), false, loader), Class.forName(host("Rb8"), false, loader), rud);
        ThreadLocal<ArrayDeque<Object>> active = new ThreadLocal<>();
        for (String name : new String[]{host("SKU"), host("SKW")}) {
            tx.hook(VerifiedVideoFrameRate.prepareMethod(loader, name), new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam param) {
                    var stack = active.get();
                    if (stack == null) active.set(stack = new ArrayDeque<>());
                    if (PreviewMetrics.ENABLED) {
                        Long job = ownedParams.get(param.args[2]);
                        PreviewMetrics.emit(PreviewMetrics.Event.V06, job == null ? 0 : job, job != null && job > 0 ? 1 : 0);
                    }
                    stack.push(param.args[2] == null ? Boolean.FALSE : param.args[2]);
                }

                @Override protected void afterHookedMethod(MethodHookParam param) {
                    var stack = active.get();
                    if (stack == null) return;
                    if (!stack.isEmpty()) stack.pop();
                    if (stack.isEmpty()) active.remove();
                }
            });
        }
        tx.hook(configure, new XC_MethodHook() {
            @Override protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                var stack = active.get();
                if (stack == null || stack.isEmpty() || !params.isInstance(stack.peek())) return;
                if (!(param.args[0] instanceof MediaFormat format)) return;
                String mime = format.getString(MediaFormat.KEY_MIME);
                if (mime == null || !mime.startsWith("video/") || !format.containsKey(MediaFormat.KEY_BIT_RATE)) return;
                Long job = ownedParams.get(stack.peek());
                if (job == null || job <= 0) return;
                int base = baseline.getInt(stack.peek());
                int request = format.getInteger(MediaFormat.KEY_BIT_RATE);
                int capped = VideoSendPolicy.encoderRequestCap(base, request);
                if (capped != request) format.setInteger(MediaFormat.KEY_BIT_RATE, capped);
                if (PreviewMetrics.ENABLED) PreviewMetrics.emit(PreviewMetrics.Event.V07, job, base, request, capped);
                log("encoder " + mime + " " + format.getInteger(MediaFormat.KEY_WIDTH) + "x"
                        + format.getInteger(MediaFormat.KEY_HEIGHT) + " baseline=" + base
                        + " request=" + request + " -> " + capped + " (overshoot "
                        + VideoSendPolicy.ENCODER_OVERSHOOT + ")");
            }
        });
    }

    /** Associate the selected job with the size {@code Ru1.A05} derives from the edge, short edge and 2160p switch. */
    private static void installResolutionProbe(HookTransaction tx, ClassLoader loader,
            ThreadLocal<ArrayDeque<Long>> processing, VideoSendPolicy.Decisions ownedParams) throws Exception {
        boolean installed = false;
        Class<?> resolver = Class.forName(host("Ru1"), false, loader);
        Class<?> params = Class.forName(host("RlA"), false, loader);
        Field w = VerifiedVideoFrameRate.field(params, "A0C", int.class);
        Field h = VerifiedVideoFrameRate.field(params, "A0A", int.class);
        for (Method m : resolver.getDeclaredMethods()) {
            if (!m.getName().equals("A05") || m.getReturnType() != params || m.getParameterCount() != 9) continue;
            tx.hook(m, new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    Object r = param.getResult();
                    if (param.hasThrowable() || r == null) return;
                    var stack = processing.get();
                    long job = stack != null && !stack.isEmpty() ? stack.peek() : 0;
                    ownedParams.put(r, job);
                    if (PreviewMetrics.ENABLED) PreviewMetrics.emit(PreviewMetrics.Event.V05,
                            job, job > 0 ? 1 : 0, w.getInt(r), h.getInt(r));
                    log("resolution src=" + param.args[3] + "x" + param.args[4] + " rot="
                            + param.args[5] + " edge=" + param.args[6] + " short=" + param.args[7]
                            + " 2160p=" + param.args[8] + " -> " + w.getInt(r) + "x" + h.getInt(r));
                }
            });
            installed = true;
        }
        if (!installed) throw new NoSuchMethodException("Ru1.A05");
    }

    /** Hardware AVC encoder capabilities (the spec codec on this host); null-safe. */
    private static final class AvcSupport implements VideoSendPolicy.Support {
        private volatile MediaCodecInfo.VideoCapabilities caps;
        private volatile boolean probed;

        @Override public boolean confirmed(int width, int height, int fps) {
            return supports(width, height, fps) && caps != null;
        }

        @Override public synchronized boolean supports(int width, int height, int fps) {
            if (!probed) {
                probed = true;
                try {
                    for (var info : new MediaCodecList(MediaCodecList.REGULAR_CODECS).getCodecInfos()) {
                        if (!info.isEncoder() || !info.isHardwareAccelerated()) continue;
                        for (String type : info.getSupportedTypes()) {
                            if (type.equalsIgnoreCase(MediaFormat.MIMETYPE_VIDEO_AVC) && caps == null) {
                                caps = info.getCapabilitiesForType(type).getVideoCapabilities();
                            }
                        }
                    }
                } catch (RuntimeException ignored) {
                    // No capability data: let the host's own checks and the FPS guard decide.
                }
            }
            var c = caps;
            if (c == null) return true;
            try {
                int w = (width + 15) / 16 * 16, h = (height + 15) / 16 * 16;
                return c.areSizeAndRateSupported(w, h, fps) || c.areSizeAndRateSupported(width, height, fps);
            } catch (RuntimeException e) {
                return false;
            }
        }
    }

    private static void log(String message) {
        synchronized (SEEN) {
            if (SEEN.size() >= MAX_LOG_LINES || !SEEN.add(message)) return;
        }
        XposedBridge.log("[WAEX] MediaQuality " + message);
    }
}
