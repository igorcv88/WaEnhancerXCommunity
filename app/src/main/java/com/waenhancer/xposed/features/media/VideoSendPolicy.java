package com.waenhancer.xposed.features.media;

/**
 * Pure decisions for the final send spec on the audited WhatsApp 2.26.46.82 host (no Android or
 * host types, so every rule is unit-tested). {@link VerifiedSendSpec} applies them to the spec that
 * the transcode job actually carries.
 *
 * <p>Size: the file budget is spent on the clip's real (trimmed or full) duration. The bitrate it
 * yields is the <em>delivered</em> video bitrate; the encoder request is lowered by the measured
 * overshoot at configure time ({@link #encoderRequestCap}), so the file lands on the budget instead
 * of 24% above it.</p>
 *
 * <p>Resolution: {@code Ru1.A05} snaps the edge to the host classes 640/848/1280/1920/3840 (3840
 * only with allow2160p), so the choice is 1080p or 2160p. 2160p is used only when the selected
 * encoder can run it at the target frame rate (fluidity first) and the delivered bitrate still
 * gives enough bits per pixel; otherwise 1080p at the same bitrate looks better.</p>
 */
final class VideoSendPolicy {
    /** Observed on c2.qti.avc.encoder (VBR): requested 20.4 Mbps, delivered 25.2 Mbps. */
    static final double ENCODER_OVERSHOOT = 1.24;
    /** Reserved for the AAC track (host assumes 96 kbps; sources up to 160 kbps are kept). */
    static final int AUDIO_RESERVE_BPS = 160_000;
    /** MP4 container and index overhead. */
    static final double CONTAINER_HEADROOM = 0.98;
    static final int MIN_VIDEO_BPS = 1_000_000;
    static final int MAX_VIDEO_BPS = 200_000_000;
    static final int EDGE_1080P = 1920;
    static final int EDGE_2160P = 3840;
    /** Below this, 2160p is softer than 1080p at the same bitrate (AVC, bits per pixel per frame). */
    static final double MIN_BPP_2160P = 0.05;

    private VideoSendPolicy() {}

    // Host specs have mutable value equality. Keep provenance by identity, never by hashCode.
    static final class Decisions {
        private final java.util.ArrayList<Entry> entries = new java.util.ArrayList<>();
        private record Entry(java.lang.ref.WeakReference<Object> key, long duration) {}

        synchronized void put(Object key, long duration) {
            entries.removeIf(e -> e.key.get() == null || e.key.get() == key);
            entries.add(new Entry(new java.lang.ref.WeakReference<>(key), duration));
        }

        synchronized Long get(Object key) {
            if (key != null) for (Entry e : entries) if (e.key.get() == key) return e.duration;
            return null;
        }

        private long nextId;
        synchronized long id(Object key) {
            if (key == null) return 0;
            Long previous = get(key);
            if (previous != null) return previous;
            put(key, ++nextId);
            return nextId;
        }

        synchronized void copy(Object original, Object copy) {
            Long value = get(original);
            if (value != null && copy != null) put(copy, value);
        }
    }

    static long budgetBytes(int mib) {
        return mib > 0 && mib <= 1800 ? mib * 1_048_576L : 0;
    }

    /** Duration the encode covers, mirroring {@code 8hD.A02}: a trim range wins over the full clip. */
    static long effectiveDurationMs(long fullMs, long startMs, long endMs) {
        startMs = Math.max(0, startMs);
        if (fullMs > 0) endMs = Math.min(fullMs, endMs);
        if (endMs > 0 && endMs <= startMs) return 0;
        boolean trimmed = startMs > 0 || (endMs > 0 && (fullMs <= 0 || endMs < fullMs));
        if (!trimmed) return Math.max(0, fullMs);
        if (endMs > startMs) return endMs - startMs;
        return fullMs > startMs ? fullMs - startMs : 0;
    }

    enum BudgetStatus { FEASIBLE, INVALID, INFEASIBLE }
    record Budget(BudgetStatus status, int videoBps) {}

    /** Estimated delivered video bitrate, with invalid inputs distinct from an infeasible floor. */
    static Budget budget(int budgetMib, long durationMs) {
        if (budgetMib <= 0 || budgetMib > 1800 || durationMs <= 0
                || durationMs > 24L * 3600_000L) return new Budget(BudgetStatus.INVALID, 0);
        long bytes = budgetBytes(budgetMib);
        // Keep the multiplication in long and reserve 2% before audio. Bounds above and the
        // slider bounds keep this product below Long.MAX_VALUE.
        long totalBps = bytes * 8L * 98L * 10L / durationMs;
        long video = totalBps - AUDIO_RESERVE_BPS;
        if (video < MIN_VIDEO_BPS) return new Budget(BudgetStatus.INFEASIBLE, 0);
        return new Budget(BudgetStatus.FEASIBLE, (int) Math.min(MAX_VIDEO_BPS, video));
    }

    static int videoBitrateBps(int budgetMib, long durationMs) {
        return budget(budgetMib, durationMs).videoBps();
    }

    /** Unknown or empty output is not evidence of success. */
    static int fits(long bytes, int mib) {
        long ceiling = budgetBytes(mib);
        return bytes <= 0 || ceiling == 0 ? -1 : bytes <= ceiling ? 1 : 0;
    }

    /** Raw-upload size check ({@code fileBytes / 1e6 > limit}): the budget in decimal MB. */
    static int limitMb(int budgetMib) {
        long mb = budgetBytes(budgetMib) / 1_000_000L;
        return (int) Math.max(1, Math.min(Integer.MAX_VALUE, mb));
    }

    /** Video encoder support for a displayed size at a frame rate. */
    interface Support {
        boolean supports(int width, int height, int fps);
        default boolean confirmed(int width, int height, int fps) { return supports(width, height, fps); }
    }

    /**
     * Max edge for {@code Ru1.A05}. {@code width}/{@code height} are the displayed (rotated) source
     * size; {@code sourceBps} is 0 when unknown.
     */
    static int maxEdge(int width, int height, int videoBps, long sourceBps, int fps,
                       boolean realResolution, Support support) {
        return maxEdge(width, height, videoBps, sourceBps, fps, realResolution, support, false);
    }

    static int maxEdge(int width, int height, int videoBps, long sourceBps, int fps,
                       boolean realResolution, Support support, boolean uhdTrial) {
        int longEdge = Math.max(width, height);
        if (longEdge <= 0) return EDGE_1080P;
        if (realResolution && longEdge > EDGE_1080P && fps > 0) {
            double scale = Math.min(1.0, (double) EDGE_2160P / longEdge);
            int w = even(width * scale), h = even(height * scale);
            long delivered = sourceBps > 0 ? Math.min(videoBps, sourceBps) : videoBps;
            double bpp = delivered / ((double) w * h * fps);
            // In the uncertainty band of the mux estimate, prefer a supported full-size
            // source. Never spend the reserved bytes or increase the bitrate request.
            boolean near = uhdTrial && bpp > 0 && bpp < MIN_BPP_2160P && bpp >= MIN_BPP_2160P * CONTAINER_HEADROOM
                    && sourceBps >= MIN_BPP_2160P * w * h * fps
                    && longEdge <= EDGE_2160P && support != null && support.confirmed(w, h, fps);
            if ((bpp >= MIN_BPP_2160P || near) && (support == null || support.supports(w, h, fps))) {
                return Math.min(longEdge, EDGE_2160P);
            }
        }
        return Math.min(longEdge, EDGE_1080P);
    }

    /** Encoder request that delivers {@code baselineBps}; never raises the host's request. */
    static int encoderRequestCap(int baselineBps, int hostRequestBps) {
        if (baselineBps <= 0 || hostRequestBps <= 0) return hostRequestBps;
        return Math.min(hostRequestBps, (int) (baselineBps / ENCODER_OVERSHOOT));
    }

    private static int even(double value) {
        int v = (int) Math.round(value);
        return Math.max(2, v - (v & 1));
    }
}
