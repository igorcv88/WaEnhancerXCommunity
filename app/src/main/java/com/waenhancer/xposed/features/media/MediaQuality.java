package com.waenhancer.xposed.features.media;

import com.waenhancer.xposed.utils.PreviewMetrics;
import android.graphics.Bitmap;
import android.graphics.RecordingCanvas;
import android.media.MediaCodecInfo;
import android.media.MediaCodecList;
import android.os.Build;
import android.util.Pair;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.waenhancer.xposed.compat.HostArgCompat;
import com.waenhancer.xposed.core.Feature;
import com.waenhancer.xposed.core.HookTransaction;
import com.waenhancer.xposed.core.devkit.Unobfuscator;
import com.waenhancer.xposed.features.general.Others;
import com.waenhancer.xposed.utils.ReflectionUtils;

import org.json.JSONObject;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XC_MethodReplacement;
import android.content.SharedPreferences;
import de.robv.android.xposed.XSharedPreferences;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

public class MediaQuality extends Feature {

    private static final String VIDEO_MIME_AVC = "video/avc";
    private static final String VIDEO_MIME_HEVC = "video/hevc";
    private static final int SAFE_MAX_HD_BITRATE_KBPS = 16000;
    private static final int SAFE_MAX_NON_HD_BITRATE_KBPS = 10000;
    private static final int MIN_HD_NON_HD_BITRATE_GAP_KBPS = 2000;
    private static final int SAFE_MIN_VIDEO_DIMENSION = 2;
    private static final int SAFE_MAX_VIDEO_EDGE = 3840;
    private static final int FALLBACK_LANDSCAPE_WIDTH = 1280;
    private static final int FALLBACK_LANDSCAPE_HEIGHT = 720;

    public MediaQuality(ClassLoader loader, SharedPreferences preferences) {
        super(loader, preferences);
    }

    @Override
    public void doHook() throws Exception {
        var videoQuality = prefs.getBoolean("videoquality", false);
        var imageQuality = prefs.getBoolean("imagequality", false);
        var limitMib = VerifiedVideoQuality.budgetMib(
                prefs.getFloat("video_limit_size", VerifiedVideoQuality.DEFAULT_BUDGET_MIB));
        var realResolution = prefs.getBoolean("video_real_resolution", false);

        hostPropsOrDegraded();

        // Enable Media Quality selection for Stories with dual fallback
        enableMediaQualityForStories();

        java.util.List<Throwable> failures = new java.util.ArrayList<>();
        int registeredHooks = 0;
        if (videoQuality) {
            HookTransaction video = new HookTransaction();
            try {
                // 5549 only feeds the status HD option; 14447 selects the host's native profile
                // path (8hD.A02). Both stay inside the video gate so that turning HD off restores
                // the native behavior of every other feature.
                var previousCalculation = Others.propsBoolean.put(14447, false);
                video.onRollback(() -> {
                    if (previousCalculation == null) Others.propsBoolean.remove(14447, false);
                    else Others.propsBoolean.replace(14447, false, previousCalculation);
                });
                Others.propsBoolean.put(5549, true);
                video.onRollback(() -> Others.propsBoolean.remove(5549));

                var ProcessVideoQualityClass = Unobfuscator.loadProcessVideoQualityClass(classLoader);
                var videoMethod = Unobfuscator.loadMediaQualityVideoMethod2(classLoader);
                final String apkPath = com.waenhancer.xposed.utils.Utils.getApplication()
                        .getApplicationInfo().sourceDir;

                if (isVerifiedVideoHost(apkPath)) {
                    // A contract mismatch on the audited host keeps the native HD profile.
                    HookTransaction profileHooks = new HookTransaction();
                    try {
                        VerifiedVideoQuality.install(profileHooks, classLoader, ProcessVideoQualityClass,
                                limitMib, realResolution);
                        // The tier profile above only feeds the picker and estimates; the encode
                        // reads the job's final spec, which this policy sets (see VerifiedSendSpec).
                        VerifiedSendSpec.install(profileHooks, classLoader, ProcessVideoQualityClass,
                                limitMib, realResolution, prefs.getBoolean("video_maxfps", false),
                                prefs.getBoolean("video_uhd_trial", false));
                        if (PreviewMetrics.ENABLED) PreviewMetrics.emit(PreviewMetrics.Event.V01, limitMib, realResolution ? 1 : 0,
                                prefs.getBoolean("video_maxfps", false) ? 1 : 0, prefs.getBoolean("video_uhd_trial", false) ? 1 : 0, 1);
                        video.adopt(profileHooks);
                        XposedBridge.log("[WAEX] MediaQuality verified HD profile installed limit="
                                + limitMib + "MiB (native " + VerifiedVideoQuality.nativeLimitMb(limitMib)
                                + ") realResolution=" + realResolution);
                    } catch (Throwable failure) {
                        if (PreviewMetrics.ENABLED) PreviewMetrics.emit(PreviewMetrics.Event.V01, limitMib, realResolution ? 1 : 0,
                                prefs.getBoolean("video_maxfps", false) ? 1 : 0, prefs.getBoolean("video_uhd_trial", false) ? 1 : 0, -1);
                        profileHooks.rollback();
                        diagnosticDegraded();
                        XposedBridge.log("[WAEX] MediaQuality HD profile unavailable: "
                                + failure.getClass().getSimpleName() + ": " + failure.getMessage());
                    }
                } else {
                    if (PreviewMetrics.ENABLED) PreviewMetrics.emit(PreviewMetrics.Event.V01, limitMib, realResolution ? 1 : 0,
                            prefs.getBoolean("video_maxfps", false) ? 1 : 0, prefs.getBoolean("video_uhd_trial", false) ? 1 : 0, 0);
                    installLegacyVideoPolicy(video, ProcessVideoQualityClass, videoMethod, realResolution);
                }
                if (prefs.getBoolean("video_maxfps", false)) {
                    HookTransaction fpsHooks = new HookTransaction();
                    try {
                        VerifiedVideoFrameRate.install(fpsHooks, classLoader, apkPath,
                                ProcessVideoQualityClass, videoMethod);
                        video.adopt(fpsHooks);
                        XposedBridge.log("[WAEX] MediaQuality verified FPS profile installed");
                    } catch (Throwable failure) {
                        fpsHooks.rollback();
                        diagnosticDegraded();
                        XposedBridge.log("[WAEX] MediaQuality FPS profile unavailable: "
                                + failure.getClass().getSimpleName() + ": " + failure.getMessage());
                    }
                }
                registeredHooks += video.size();
                video.commit();
            } catch (Throwable failure) {
                // Video quality is independent of image quality: remove only its own hooks.
                video.rollback();
                failures.add(failure);
            }
        }

        if (imageQuality) {
            HookTransaction image = new HookTransaction();
            try {

                var processImageQualityClass = Unobfuscator.loadProcessImageQualityClass(classLoader);
                var fieldsProcessImageQuality = Unobfuscator.getAllMapFields(processImageQualityClass);

                image.hookAllConstructors(processImageQualityClass, new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                        var processImageQuality = param.thisObject;
                        var fieldimageMaxSize = fieldsProcessImageQuality.get("maxKb");
                        var fieldimageMaxQuality = fieldsProcessImageQuality.get("quality");
                        var fieldimageMaxEdge = fieldsProcessImageQuality.get("maxEdge");
                        if (fieldimageMaxSize != null) {
                            fieldimageMaxSize.setInt(processImageQuality, 50 * 1024);
                        }
                        if (fieldimageMaxQuality != null) {
                            fieldimageMaxQuality.setInt(processImageQuality, 100);
                        }
                        if (fieldimageMaxEdge != null) {
                            fieldimageMaxEdge.setInt(processImageQuality, 6000);
                        }
                    }
                });

                // Prevent crashes in Media preview
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    image.hook(XposedHelpers.findMethodExact(RecordingCanvas.class, "throwIfCannotDraw", Bitmap.class),
                            XC_MethodReplacement.DO_NOTHING);
                }

                registeredHooks += image.size();
                image.commit();
            } catch (Throwable failure) {
                image.rollback();
                failures.add(failure);
            }
        }

        if (failures.isEmpty()) diagnosticRegistered(registeredHooks);
        if (!failures.isEmpty()) {
            Throwable first = failures.get(0);
            for (int i = 1; i < failures.size(); i++) first.addSuppressed(failures.get(i));
            throw first instanceof Exception ? (Exception) first : new IllegalStateException(first);
        }
    }

    private boolean isVerifiedVideoHost(String apkPath) {
        try {
            VerifiedVideoFrameRate.verifyHost(apkPath);
            return true;
        } catch (Throwable unverified) {
            XposedBridge.log("[WAEX] MediaQuality: host DEX profile not verified; using the legacy "
                    + "size policy (" + unverified.getMessage() + ")");
            return false;
        }
    }

    /**
     * Pre-2.26.46.82 behavior for hosts without an audited profile: names are mapped from the
     * host's toString() and the size limit stays at its historical effective value. No bitrate
     * mode is forced: the encoder choice and its CBR support are the host's to decide.
     */
    private void installLegacyVideoPolicy(HookTransaction video, Class<?> processVideoQualityClass,
                                          Method videoMethod, boolean realResolution) throws Exception {
        final int legacyLimitMb = 90;
        EncoderVideoCapabilities encoderVideoCapabilities = getPreferredEncoderCapabilities(VIDEO_MIME_AVC);
        if (encoderVideoCapabilities == null) {
            encoderVideoCapabilities = getPreferredEncoderCapabilities(VIDEO_MIME_HEVC);
        }
        final EncoderVideoCapabilities finalEncoderVideoCapabilities = encoderVideoCapabilities;
        var processVideoQualityFields = Unobfuscator.getAllMapFields(processVideoQualityClass);

        video.hookAllConstructors(processVideoQualityClass, new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                var processVideoQuality = param.thisObject;
                var fieldvideoMaxBitrate = processVideoQualityFields.get("videoMaxBitrate");
                var fieldvideoMaxEdge = processVideoQualityFields.get("videoMaxEdge");
                var fieldvideoLimitMb = processVideoQualityFields.get("videoLimitMb");
                if (fieldvideoLimitMb != null) {
                    fieldvideoLimitMb.setInt(processVideoQuality, legacyLimitMb);
                }
                if (fieldvideoMaxEdge != null) {
                    fieldvideoMaxEdge.setInt(processVideoQuality, 3840);
                }
                if (fieldvideoMaxBitrate != null) {
                    fieldvideoMaxBitrate.setInt(processVideoQuality, 24000 * 1000);
                }
            }
        });

        var mediaFields = Unobfuscator.loadMediaQualityOriginalVideoFields(classLoader);
        var mediaTranscodeParams = Unobfuscator.loadMediaQualityVideoFields(classLoader);
        video.hook(videoMethod, new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                if (param.hasThrowable()) return;
                var resizeVideo = param.getResult();
                if (resizeVideo == null) return;
                boolean isHighResolution;
                boolean isEnum = false;
                var enumObj = ReflectionUtils.getArg(param.args, Enum.class, 0);
                var intParams = ReflectionUtils.findInstancesOfType(param.args, Integer.class);
                if (enumObj != null) {
                    isEnum = true;
                    var hightResolution = Enum.valueOf((Class<Enum>) enumObj.getClass(), "RESOLUTION_1080P");
                    isHighResolution = hightResolution == enumObj;
                } else {
                    // 2.26.33 can move the resolution slot; never auto-unbox a fixed index.
                    Integer resolutionArg = HostArgCompat.numberAt(param.args, 1) instanceof Integer
                            ? (Integer) param.args[1]
                            : (intParams.isEmpty() ? null : intParams.get(0).second);
                    if (resolutionArg == null) return;
                    isHighResolution = resolutionArg == 3;
                }
                if (isHighResolution && realResolution) {
                    int width;
                    int height;
                    int rotationAngle;

                    if (mediaFields.isEmpty()) {
                        if (isEnum) {
                            width = intParams.get(intParams.size() - 3).second;
                            height = intParams.get(intParams.size() - 2).second;
                            rotationAngle = intParams.get(intParams.size() - 1).second;
                        } else {
                            JSONObject mediaFields = (JSONObject) XposedHelpers.callMethod(param.args[0], "A00");
                            width = mediaFields.getInt("widthPx");
                            height = mediaFields.getInt("heightPx");
                            rotationAngle = mediaFields.getInt("rotationAngle");
                        }
                    } else {
                        width = mediaFields.get("widthPx").getInt(param.args[0]);
                        height = mediaFields.get("heightPx").getInt(param.args[0]);
                        rotationAngle = mediaFields.get("rotationAngle").getInt(param.args[0]);
                    }
                    var targetWidthField = mediaTranscodeParams.get("targetWidth");
                    var targetHeightField = mediaTranscodeParams.get("targetHeight");
                    var inverted = rotationAngle == 90 || rotationAngle == 270;
                    int targetWidth = inverted ? height : width;
                    int targetHeight = inverted ? width : height;
                    var sanitizedTargetSize = sanitizeVideoSize(targetWidth, targetHeight, finalEncoderVideoCapabilities);
                    if (sanitizedTargetSize != null) {
                        if (targetWidthField != null) {
                            targetWidthField.setInt(resizeVideo, sanitizedTargetSize.first);
                        }
                        if (targetHeightField != null) {
                            targetHeightField.setInt(resizeVideo, sanitizedTargetSize.second);
                        }
                    }
                }
            }
        });
    }

    @Nullable
    private EncoderVideoCapabilities getPreferredEncoderCapabilities(@NonNull String mimeType) {
        MediaCodecList codecList = new MediaCodecList(MediaCodecList.REGULAR_CODECS);
        MediaCodecInfo[] codecInfos = codecList.getCodecInfos();

        EncoderVideoCapabilities fallback = null;
        for (MediaCodecInfo info : codecInfos) {
            if (!info.isEncoder()) {
                continue;
            }

            for (String type : info.getSupportedTypes()) {
                if (!type.equalsIgnoreCase(mimeType)) {
                    continue;
                }

                try {
                    MediaCodecInfo.CodecCapabilities caps = info.getCapabilitiesForType(type);
                    MediaCodecInfo.VideoCapabilities videoCaps = caps.getVideoCapabilities();
                    if (videoCaps == null) {
                        continue;
                    }

                    int minWidth = Math.max(SAFE_MIN_VIDEO_DIMENSION, videoCaps.getSupportedWidths().getLower());
                    int maxWidth = Math.max(minWidth, videoCaps.getSupportedWidths().getUpper());
                    int minHeight = Math.max(SAFE_MIN_VIDEO_DIMENSION, videoCaps.getSupportedHeights().getLower());
                    int maxHeight = Math.max(minHeight, videoCaps.getSupportedHeights().getUpper());
                    int widthAlignment = Math.max(2, videoCaps.getWidthAlignment());
                    int heightAlignment = Math.max(2, videoCaps.getHeightAlignment());
                    int maxBitrateKbps = Math.max(2000, videoCaps.getBitrateRange().getUpper() / 1000);

                    MediaCodecInfo.EncoderCapabilities encoderCaps = caps.getEncoderCapabilities();
                    boolean supportsCBR = encoderCaps != null && encoderCaps.isBitrateModeSupported(MediaCodecInfo.EncoderCapabilities.BITRATE_MODE_CBR);

                    EncoderVideoCapabilities candidate = new EncoderVideoCapabilities(
                            info.getName(),
                            minWidth,
                            maxWidth,
                            minHeight,
                            maxHeight,
                            widthAlignment,
                            heightAlignment,
                            maxBitrateKbps,
                            videoCaps,
                            supportsCBR
                    );

                    if (fallback == null) {
                        fallback = candidate;
                    }

                    if (!isSoftwareCodec(info.getName())) {
                        return candidate;
                    }
                } catch (Exception e) {
                    logDebug("Failed to read encoder capabilities", e);
                }
                break;
            }
        }

        return fallback;
    }

    private boolean isSoftwareCodec(@Nullable String codecName) {
        if (codecName == null || codecName.isEmpty()) {
            return true;
        }
        String lowerName = codecName.toLowerCase();
        return lowerName.startsWith("omx.google.")
                || lowerName.startsWith("c2.android.")
                || lowerName.contains("software")
                || lowerName.contains(".sw.");
    }

    private record EncoderVideoCapabilities(
            @NonNull String codecName,
            int minWidth,
            int maxWidth,
            int minHeight,
            int maxHeight,
            int widthAlignment,
            int heightAlignment,
            int maxBitrateKbps,
            @NonNull MediaCodecInfo.VideoCapabilities videoCapabilities,
            boolean supportsCBR
    ) {
    }

    private int clampInt(int value, int min, int max) {
        return Math.max(min, Math.min(value, max));
    }

    @Nullable
    private Pair<Integer, Integer> sanitizeVideoSize(int width, int height, @Nullable EncoderVideoCapabilities encoderVideoCapabilities) {
        if (width <= 0 || height <= 0) {
            return null;
        }

        Pair<Integer, Integer> boundedSize = fitToMaxEdge(width, height, SAFE_MAX_VIDEO_EDGE);
        width = boundedSize.first;
        height = boundedSize.second;

        if (encoderVideoCapabilities == null) {
            int safeWidth = makeEven(width);
            int safeHeight = makeEven(height);
            return new Pair<>(Math.max(SAFE_MIN_VIDEO_DIMENSION, safeWidth), Math.max(SAFE_MIN_VIDEO_DIMENSION, safeHeight));
        }

        int safeWidth = clampInt(width, encoderVideoCapabilities.minWidth, encoderVideoCapabilities.maxWidth);
        int safeHeight = clampInt(height, encoderVideoCapabilities.minHeight, encoderVideoCapabilities.maxHeight);

        safeWidth = alignToNearest(safeWidth, encoderVideoCapabilities.widthAlignment, encoderVideoCapabilities.minWidth, encoderVideoCapabilities.maxWidth);
        safeHeight = alignToNearest(safeHeight, encoderVideoCapabilities.heightAlignment, encoderVideoCapabilities.minHeight, encoderVideoCapabilities.maxHeight);

        Pair<Integer, Integer> supportedSize = findSupportedSize(safeWidth, safeHeight, encoderVideoCapabilities);
        if (supportedSize != null) {
            return supportedSize;
        }

        int fallbackWidth = alignToNearest(
                clampInt(Math.min(width, 1280), encoderVideoCapabilities.minWidth, encoderVideoCapabilities.maxWidth),
                encoderVideoCapabilities.widthAlignment,
                encoderVideoCapabilities.minWidth,
                encoderVideoCapabilities.maxWidth
        );
        int fallbackHeight = alignToNearest(
                clampInt(Math.min(height, 720), encoderVideoCapabilities.minHeight, encoderVideoCapabilities.maxHeight),
                encoderVideoCapabilities.heightAlignment,
                encoderVideoCapabilities.minHeight,
                encoderVideoCapabilities.maxHeight
        );

        if (isSizeSupported(encoderVideoCapabilities, fallbackWidth, fallbackHeight)) {
            return new Pair<>(fallbackWidth, fallbackHeight);
        }

        boolean isLandscape = width >= height;
        int conservativeWidth = isLandscape ? FALLBACK_LANDSCAPE_WIDTH : FALLBACK_LANDSCAPE_HEIGHT;
        int conservativeHeight = isLandscape ? FALLBACK_LANDSCAPE_HEIGHT : FALLBACK_LANDSCAPE_WIDTH;

        conservativeWidth = alignToNearest(
                clampInt(conservativeWidth, encoderVideoCapabilities.minWidth, encoderVideoCapabilities.maxWidth),
                encoderVideoCapabilities.widthAlignment,
                encoderVideoCapabilities.minWidth,
                encoderVideoCapabilities.maxWidth
        );
        conservativeHeight = alignToNearest(
                clampInt(conservativeHeight, encoderVideoCapabilities.minHeight, encoderVideoCapabilities.maxHeight),
                encoderVideoCapabilities.heightAlignment,
                encoderVideoCapabilities.minHeight,
                encoderVideoCapabilities.maxHeight
        );

        return new Pair<>(conservativeWidth, conservativeHeight);
    }

    @Nullable
    private Pair<Integer, Integer> findSupportedSize(int width, int height, @NonNull EncoderVideoCapabilities encoderVideoCapabilities) {
        if (isSizeSupported(encoderVideoCapabilities, width, height)) {
            return new Pair<>(width, height);
        }

        float aspectRatio = (float) width / (float) height;
        int currentWidth = width;
        int currentHeight = height;

        for (int attempt = 0; attempt < 80; attempt++) {
            if (currentWidth >= currentHeight) {
                currentWidth = alignDown(currentWidth - encoderVideoCapabilities.widthAlignment, encoderVideoCapabilities.widthAlignment);
                if (currentWidth < encoderVideoCapabilities.minWidth) {
                    break;
                }
                int scaledHeight = Math.round(currentWidth / aspectRatio);
                currentHeight = alignToNearest(
                        clampInt(scaledHeight, encoderVideoCapabilities.minHeight, encoderVideoCapabilities.maxHeight),
                        encoderVideoCapabilities.heightAlignment,
                        encoderVideoCapabilities.minHeight,
                        encoderVideoCapabilities.maxHeight
                );
            } else {
                currentHeight = alignDown(currentHeight - encoderVideoCapabilities.heightAlignment, encoderVideoCapabilities.heightAlignment);
                if (currentHeight < encoderVideoCapabilities.minHeight) {
                    break;
                }
                int scaledWidth = Math.round(currentHeight * aspectRatio);
                currentWidth = alignToNearest(
                        clampInt(scaledWidth, encoderVideoCapabilities.minWidth, encoderVideoCapabilities.maxWidth),
                        encoderVideoCapabilities.widthAlignment,
                        encoderVideoCapabilities.minWidth,
                        encoderVideoCapabilities.maxWidth
                );
            }

            if (isSizeSupported(encoderVideoCapabilities, currentWidth, currentHeight)) {
                return new Pair<>(currentWidth, currentHeight);
            }
        }

        return null;
    }

    private boolean isSizeSupported(@NonNull EncoderVideoCapabilities encoderVideoCapabilities, int width, int height) {
        try {
            return encoderVideoCapabilities.videoCapabilities.isSizeSupported(width, height);
        } catch (Exception ignored) {
            return false;
        }
    }

    private int alignToNearest(int value, int alignment, int min, int max) {
        if (alignment <= 1) {
            return clampInt(value, min, max);
        }

        int minAligned = ((min + alignment - 1) / alignment) * alignment;
        int maxAligned = (max / alignment) * alignment;
        if (minAligned > maxAligned) {
            return clampInt(value, min, max);
        }

        int clamped = clampInt(value, minAligned, maxAligned);
        int down = alignDown(clamped, alignment);
        int up = Math.min(maxAligned, down + alignment);
        if (down == up) {
            return down;
        }
        return (clamped - down < up - clamped) ? down : up;
    }

    private int alignDown(int value, int alignment) {
        if (alignment <= 1) {
            return value;
        }
        if (value <= 0) {
            return 0;
        }
        return (value / alignment) * alignment;
    }

    private int makeEven(int value) {
        return (value & 1) == 0 ? value : value + 1;
    }

    @NonNull
    private Pair<Integer, Integer> fitToMaxEdge(int width, int height, int maxEdge) {
        int longestEdge = Math.max(width, height);
        if (longestEdge <= maxEdge || maxEdge <= 0) {
            return new Pair<>(width, height);
        }

        float scale = (float) maxEdge / (float) longestEdge;
        int scaledWidth = Math.max(SAFE_MIN_VIDEO_DIMENSION, Math.round(width * scale));
        int scaledHeight = Math.max(SAFE_MIN_VIDEO_DIMENSION, Math.round(height * scale));
        return new Pair<>(scaledWidth, scaledHeight);
    }


    private void enableMediaQualityForStories() {
        boolean legacyHooked = false;
        try {
            Method hookMediaQualitySelection = Unobfuscator.loadMediaQualitySelectionMethod(classLoader);
            XposedBridge.hookMethod(hookMediaQualitySelection, XC_MethodReplacement.returnConstant(true));
            legacyHooked = true;
        } catch (Throwable t) {
            XposedBridge.log("[WAEX] loadMediaQualitySelectionMethod failed, trying BottomBarConfig: " + t.getMessage());
        }

        if (!legacyHooked) {
            try {
                Class<?> bottomBarConfigClass = Unobfuscator.loadBottomBarConfigClass(classLoader);
                var fieldsBottomBarConfig = Unobfuscator.getAllMapFields(bottomBarConfigClass);
                XposedBridge.hookAllConstructors(bottomBarConfigClass, new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                        Field supportsHdQuality = fieldsBottomBarConfig.get("supportsHdQuality");
                        if (supportsHdQuality != null) {
                            supportsHdQuality.set(param.thisObject, true);
                        }
                    }
                });
            } catch (Throwable t) {
                XposedBridge.log("[WAEX] loadBottomBarConfigClass failed: " + t.getMessage());
            }
        }
    }

    @NonNull
    @Override
    public String getPluginName() {
        return "Media Quality";
    }

}
