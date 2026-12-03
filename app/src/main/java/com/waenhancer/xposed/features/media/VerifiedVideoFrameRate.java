package com.waenhancer.xposed.features.media;

import android.content.Context;
import android.media.MediaCodecInfo;
import android.media.MediaCodecList;
import com.waenhancer.xposed.core.HookTransaction;

import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.security.MessageDigest;
import java.util.Locale;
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

    private static Field field(Class<?> owner, String name, Class<?> type) throws Exception {
        Field field = owner.getDeclaredField(name);
        if (field.getType() != type || java.lang.reflect.Modifier.isStatic(field.getModifiers())) {
            throw new NoSuchFieldException(owner.getName() + "." + name);
        }
        field.setAccessible(true);
        return field;
    }

    static void install(HookTransaction tx, ClassLoader loader, String apkPath,
                        Class<?> processSpec, Method correctedResolution) throws Exception {
        try (ZipFile zip = new ZipFile(apkPath)) {
            if (!DEX6_SHA.equals(sha256(zip, "classes6.dex"))
                    || !DEX13_SHA.equals(sha256(zip, "classes13.dex"))) {
                throw new IllegalStateException("unverified video DEX profile");
            }
        }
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
        Field profile = field(params, "A0L", Class.forName("X.Rkt", false, loader));
        Field profileCodec = field(profile.getType(), "A03", Class.forName("X.QgU", false, loader));
        Field codecMime = field(profileCodec.getType(), "value", String.class);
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
        var logged = new java.util.HashSet<String>();
        for (String name : new String[]{"X.SKU", "X.SKW", "X.SKq", "X.SKr"}) {
            Method prepare = Class.forName(name, false, loader).getDeclaredMethod(
                    "Cwu", Context.class, metadata, params, qju, rno);
            if (prepare.getReturnType() != void.class) throw new NoSuchMethodException(name);
            tx.hook(prepare, new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    Object input = param.args[1];
                    Object result = param.args[2];
                    if (input == null || result == null) return;
                    int src = sourceFps.getInt(input);
                    int target = targetFps(src);
                    int oldFps = fps.getInt(result);
                    int oldBaseline = baseline.getInt(result);
                    int oldMain = mainHigh.getInt(result);
                    int w = width.getInt(result), h = height.getInt(result);
                    Object p = profile.get(result);
                    Object codec = p == null ? null : profileCodec.get(p);
                    String mime = codec == null ? null : (String) codecMime.get(codec);
                    // Hardware encoders: don't request a frame rate unsupported
                    // for the actual output size/codec. Software paths keep the
                    // source-aware target and the host's native bitrate.
                    if ((name.equals("X.SKU") || name.equals("X.SKW"))
                            && target > 30 && !supported(mime, w, h, target)) {
                        target = Math.min(target, 30);
                    }
                    fps.setInt(result, target);
                    String log = "source=" + src + " before=" + oldFps
                            + " target=" + target + " size=" + w + "x" + h
                            + " baseline=" + oldBaseline + " mainHigh=" + oldMain;
                    synchronized (logged) {
                        if (logged.size() < 32 && logged.add(log)) {
                            XposedBridge.log("[WAEX] MediaQuality verified FPS " + log);
                        }
                    }
                }
            });
        }
    }

    private static boolean supported(String mime, int w, int h, int fps) {
        if (mime == null || w <= 0 || h <= 0) return false;
        try {
            for (MediaCodecInfo codec : new MediaCodecList(MediaCodecList.REGULAR_CODECS).getCodecInfos()) {
                if (!codec.isEncoder()) continue;
                for (String type : codec.getSupportedTypes()) {
                    if (!type.equalsIgnoreCase(mime)) continue;
                    try {
                        var caps = codec.getCapabilitiesForType(type).getVideoCapabilities();
                        if (caps != null && caps.areSizeAndRateSupported(w, h, fps)) return true;
                    } catch (RuntimeException ignored) {}
                }
            }
        } catch (RuntimeException ignored) {}
        return false;
    }
}
