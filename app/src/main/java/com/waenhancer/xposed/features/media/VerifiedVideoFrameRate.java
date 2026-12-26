package com.waenhancer.xposed.features.media;

import android.content.Context;
import android.media.MediaCodec;
import android.media.MediaFormat;
import com.waenhancer.xposed.core.HookTransaction;

import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.security.MessageDigest;
import java.util.ArrayDeque;
import java.util.function.IntPredicate;
import java.util.zip.ZipFile;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;

/**
 * Exact DEX profile for WhatsApp 2.26.46.82 (264608200). Never infer a field
 * from the relative ordering of strings and fields in the host's toString().
 * Both DEX hashes must match the offline-audited host before any write.
 */
final class VerifiedVideoFrameRate {
    private static final int TARGET_FPS = 60;
    private static final String DEX6_SHA =
            "7e14bd116ffff9c8bf10f5fecebac75dd98f4cf0feec85ab95557b5df39c8d9a";
    private static final String DEX13_SHA =
            "edf3be561fb358ba077817f99dbf375ab312db8a74e46c76b4842a07ee352bab";

    private VerifiedVideoFrameRate() {}

    static int targetFps(Integer sourceFps) {
        // Unknown input: request 60, then reconcile with actual input metadata
        // at the encoder boundary. Do not manufacture frames for known input.
        if (sourceFps == null || sourceFps <= 0 || sourceFps > 240) return TARGET_FPS;
        return Math.min(sourceFps, TARGET_FPS);
    }

    private static String sha256(ZipFile zip, String name) throws Exception {
        var entry = zip.getEntry(name);
        if (entry == null) return "";
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream in = zip.getInputStream(entry)) {
            byte[] buf = new byte[65536];
            for (int n; (n = in.read(buf)) != -1;) digest.update(buf, 0, n);
        }
        StringBuilder hex = new StringBuilder(64);
        for (byte b : digest.digest()) {
            hex.append(Character.forDigit((b >>> 4) & 15, 16));
            hex.append(Character.forDigit(b & 15, 16));
        }
        return hex.toString();
    }

    static Field field(Class<?> owner, String name, Class<?> type) throws Exception {
        Field field = owner.getDeclaredField(name);
        if (field.getType() != type || java.lang.reflect.Modifier.isStatic(field.getModifiers())) {
            throw new NoSuchFieldException(owner.getName() + "." + name);
        }
        field.setAccessible(true);
        return field;
    }

    /** True only for the exact host DEX pair audited for this profile. */
    static boolean isVerifiedProfile(String dex6Sha, String dex13Sha) {
        return DEX6_SHA.equals(dex6Sha) && DEX13_SHA.equals(dex13Sha);
    }

    /** Throws unless {@code apkPath} is the audited host (both DEX hashes match). */
    static void verifyHost(String apkPath) throws Exception {
        try (ZipFile zip = new ZipFile(apkPath)) {
            if (!isVerifiedProfile(sha256(zip, "classes6.dex"), sha256(zip, "classes13.dex"))) {
                throw new IllegalStateException("unverified video DEX profile");
            }
        }
    }

    /** The four VideoLite encoder-preparation entry points that consume the transcode parameters. */
    static final String[] PREPARE_CLASSES = {"X.SKU", "X.SKW", "X.SKq", "X.SKr"};

    static Method prepareMethod(ClassLoader loader, String name) throws Exception {
        Method prepare = Class.forName(name, false, loader).getDeclaredMethod("Cwu", Context.class,
                Class.forName("X.RkB", false, loader), Class.forName("X.RlA", false, loader),
                Class.forName("X.Qju", false, loader), Class.forName("X.RNO", false, loader));
        if (prepare.getReturnType() != void.class) throw new NoSuchMethodException(name);
        return prepare;
    }

    static void install(HookTransaction tx, ClassLoader loader, String apkPath,
                        Class<?> processSpec, Method correctedResolution) throws Exception {
        verifyHost(apkPath);
        Class<?> params = Class.forName("X.RlA", false, loader);
        Class<?> metadata = Class.forName("X.RkB", false, loader);
        if (!processSpec.getName().equals("X.8oA")
                || !correctedResolution.getDeclaringClass().getName().equals("X.Ru1")
                || !correctedResolution.getName().equals("A05")
                || correctedResolution.getReturnType() != params) {
            throw new IllegalStateException("unverified media resolver shape");
        }
        // classes6: ProcessVideoQuality -> frameRate/maxFrameRate/sourceFrameRate
        Field specFps = field(processSpec, "A00", int.class);
        Field specMaxFps = field(processSpec, "A0C", Integer.class);
        Field specSourceFps = field(processSpec, "A0D", Integer.class);

        // classes13: RlA.toString: A02=frameRate; A01=baselineBitRate;
        // A04=mainHighBitRate. A02 is passed to R5e.A00 -> MediaFormat frame-rate.
        Field fps = field(params, "A02", int.class);
        Field baseline = field(params, "A01", int.class);
        Field mainHigh = field(params, "A04", int.class);
        Field width = field(params, "A0C", int.class);
        Field height = field(params, "A0A", int.class);
        // Rhf.A00 serializes RkB.A03 to the source's "fps" metadata key.
        Field sourceFps = field(metadata, "A03", int.class);

        tx.hookAllConstructors(processSpec, new XC_MethodHook() {
            @Override protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                if (param.hasThrowable()) return;
                Object spec = param.thisObject;
                int oldFps = specFps.getInt(spec);
                Integer oldCap = (Integer) specMaxFps.get(spec);
                int target = targetFps((Integer) specSourceFps.get(spec));
                try {
                    // Raise only a present restrictive cap; null remains native/no cap.
                    if (oldCap != null && oldCap > 0 && oldCap < target) specMaxFps.set(spec, target);
                    specFps.setInt(spec, target);
                } catch (Throwable error) {
                    specFps.setInt(spec, oldFps);
                    specMaxFps.set(spec, oldCap);
                    XposedBridge.log("[WAEX] MediaQuality FPS spec rejected");
                }
            }
        });

        tx.hook(correctedResolution, new XC_MethodHook() {
            @Override protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                if (param.hasThrowable() || param.getResult() == null) return;
                Object result = param.getResult();
                // The size helper does not receive source FPS. This target is later
                // reconciled by ProcessVideoQuality and the encoder's input metadata.
                if (fps.getInt(result) < TARGET_FPS) fps.setInt(result, TARGET_FPS);
            }
        });

        // These exact VideoLite encoder implementations consume RlA. Reconcile
        // before preparation, never hook all MediaCodec calls (calls/camera unaffected).
        Class<?> qju = Class.forName("X.Qju", false, loader);
        Class<?> rno = Class.forName("X.RNO", false, loader);
        // Both hardware preparation paths synchronously invoke Rud.A02 after
        // obtaining the actual codec (RZq.A01), before configuring it.
        Class<?> rud = Class.forName("X.Rud", false, loader);
        Class<?> rzq = Class.forName("X.RZq", false, loader);
        Class<?> rb8 = Class.forName("X.Rb8", false, loader);
        Class<?> qex = Class.forName("X.Qex", false, loader);
        Field selectedCodec = field(rzq, "A01", MediaCodec.class);
        Method configure = rud.getDeclaredMethod("A02", MediaFormat.class, rzq, qex, rb8, rud);
        if (configure.getReturnType() != Class.forName("X.Rag", false, loader)) {
            throw new NoSuchMethodException("Rud.A02");
        }
        ThreadLocal<ArrayDeque<HardwareScope>> active = new ThreadLocal<>();
        var logged = new java.util.HashSet<String>();
        tx.hook(configure, new XC_MethodHook() {
            @Override protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                var stack = active.get();
                if (stack == null || stack.isEmpty()) return;
                HardwareScope scope = stack.peek();
                if (scope.params() == null || !(param.args[0] instanceof MediaFormat format)) return;
                String mime = format.getString(MediaFormat.KEY_MIME);
                if (mime == null || !mime.startsWith("video/")) return;
                int target = scope.target();
                if (target <= 30) return;
                MediaCodec codec = (MediaCodec) selectedCodec.get(param.args[1]);
                int w = format.getInteger(MediaFormat.KEY_WIDTH);
                int h = format.getInteger(MediaFormat.KEY_HEIGHT);
                int chosen = 0;
                try {
                    var info = codec.getCodecInfo();
                    if (info.isEncoder()) {
                        var caps = info.getCapabilitiesForType(mime).getVideoCapabilities();
                        if (caps != null) {
                            chosen = selectSupportedRate(target,
                                    rate -> caps.areSizeAndRateSupported(w, h, rate));
                        }
                    }
                } catch (RuntimeException ignored) {
                    // Capability lookup failed: do not force a high frame rate.
                }
                // No verified candidate: restore the conservative native-rate
                // ceiling and let the host own configure/error cleanup.
                boolean verified = chosen > 0;
                if (!verified) chosen = Math.min(target, 30);
                // Keep encoder MediaFormat and host pacing/render parameters in sync.
                fps.setInt(scope.params(), chosen);
                format.setInteger(MediaFormat.KEY_FRAME_RATE, chosen);
                String log = "selected codec=" + (codec == null ? "unknown" : codec.getName())
                        + " size=" + w + "x" + h + " requested=" + target
                        + " applied=" + chosen + " verified=" + verified;
                synchronized (logged) {
                    if (logged.size() < 32 && logged.add(log)) {
                        XposedBridge.log("[WAEX] MediaQuality FPS " + log);
                    }
                }
            }
        });
        for (String name : PREPARE_CLASSES) {
            Method prepare = prepareMethod(loader, name);
            boolean hardware = name.equals("X.SKU") || name.equals("X.SKW");
            tx.hook(prepare, new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    if (hardware) {
                        var stack = active.get();
                        if (stack == null) {
                            stack = new ArrayDeque<>();
                            active.set(stack);
                        }
                        stack.push(new HardwareScope(null, 0));
                    }
                    Object input = param.args[1];
                    Object result = param.args[2];
                    if (input == null || result == null) return;
                    int src = sourceFps.getInt(input);
                    int target = targetFps(src);
                    int oldFps = fps.getInt(result);
                    int oldBaseline = baseline.getInt(result);
                    int oldMain = mainHigh.getInt(result);
                    int w = width.getInt(result), h = height.getInt(result);
                    fps.setInt(result, target);
                    if (hardware) {
                        var stack = active.get();
                        stack.pop();
                        stack.push(new HardwareScope(result, target));
                    }
                    String log = "source=" + src + " before=" + oldFps
                            + " target=" + target + " size=" + w + "x" + h
                            + " baseline=" + oldBaseline + " mainHigh=" + oldMain;
                    synchronized (logged) {
                        if (logged.size() < 32 && logged.add(log)) {
                            XposedBridge.log("[WAEX] MediaQuality verified FPS " + log);
                        }
                    }
                }

                @Override protected void afterHookedMethod(MethodHookParam param) {
                    if (!hardware) return;
                    var stack = active.get();
                    if (stack == null) return;
                    if (!stack.isEmpty()) stack.pop();
                    if (stack.isEmpty()) active.remove();
                }
            });
        }
    }

    private record HardwareScope(Object params, int target) {}

    /** Check only the selected encoder; retain native cleanup on no match. */
    static int selectSupportedRate(int target, IntPredicate supports) {
        if (target <= 0) return 0;
        if (supports.test(target)) return target;
        for (int rate : new int[]{50, 48, 30, 25, 24, 20, 15}) {
            if (rate < target && supports.test(rate)) return rate;
        }
        return 0;
    }
}
