package com.waenhancer.xposed.features.media;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Resolve FPS from the host's actual labelled value, not positional DEX metadata. */
final class VerifiedVideoFrameRate {
    enum Outcome { APPLIED, ALREADY_SUFFICIENT, SOURCE_BELOW_TARGET, UNVERIFIED }

    private static final Pattern FRAME_RATE = Pattern.compile(
            "(?<![\\w])(?:\"frameRate\"|frameRate)\\s*[:=]\\s*(\\d+)(?![\\w.])");
    private static final int TARGET_FPS = 60;

    private VerifiedVideoFrameRate() {}

    private record Label(int value, int start, int end) {}

    private static Label label(String description) {
        Matcher matcher = FRAME_RATE.matcher(description);
        if (!matcher.find()) return null;
        int start = matcher.start(1);
        int end = matcher.end(1);
        int value = Integer.parseInt(matcher.group(1));
        if (matcher.find() || value < 1 || value > 240) return null;
        return new Label(value, start, end);
    }

    /**
     * Called on the transcode result before it is returned to its caller. Never
     * trust the old frameRate -> Field positional map. Require a unique matching
     * integer and verify that ONLY the labelled frameRate changes. If the host
     * layout cannot be verified, keep the original result.
     */
    static Outcome apply(Object result, Object source) {
        if (result == null) return Outcome.UNVERIFIED;
        if (source != null) {
            try {
                Label input = label(source.toString());
                if (input != null && input.value() < TARGET_FPS) {
                    return Outcome.SOURCE_BELOW_TARGET;
                }
            } catch (RuntimeException ignored) {
                // Source FPS metadata is optional; this is a target, not a claim
                // that the encoder will synthesize missing source frames.
            }
        }
        synchronized (result) {
            try {
                String before = result.toString();
                Label fps = label(before);
                if (fps == null) return Outcome.UNVERIFIED;
                if (fps.value() >= TARGET_FPS) return Outcome.ALREADY_SUFFICIENT;
                Field candidate = null;
                for (Class<?> type = result.getClass(); type != null && type != Object.class;
                        type = type.getSuperclass()) {
                    for (Field field : type.getDeclaredFields()) {
                        if (field.getType() != int.class || Modifier.isStatic(field.getModifiers())
                                || field.isSynthetic()) continue;
                        field.setAccessible(true);
                        if (field.getInt(result) != fps.value()) continue;
                        if (candidate != null) return Outcome.UNVERIFIED;
                        candidate = field;
                    }
                }
                if (candidate == null) return Outcome.UNVERIFIED;
                String expected = before.substring(0, fps.start()) + TARGET_FPS
                        + before.substring(fps.end());
                boolean committed = false;
                try {
                    candidate.setInt(result, TARGET_FPS);
                    if (candidate.getInt(result) == TARGET_FPS
                            && expected.equals(result.toString())) {
                        committed = true;
                        return Outcome.APPLIED;
                    }
                    return Outcome.UNVERIFIED;
                } finally {
                    if (!committed) candidate.setInt(result, fps.value());
                }
            } catch (ReflectiveOperationException | RuntimeException failure) {
                return Outcome.UNVERIFIED;
            }
        }
    }
}
