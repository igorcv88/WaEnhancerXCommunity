package com.waenhancer.xposed.utils;

import android.os.SystemClock;
import android.util.Log;
import com.waenhancer.BuildConfig;

/** Numeric-only counters for the PR preview. No arbitrary strings or host object identifiers. */
public final class PreviewMetrics {
    public static final boolean ENABLED = BuildConfig.VERSION_NAME.contains("+pr191.");
    private static long sequence;

    private PreviewMetrics() {}

    public enum Event {
        V01("budget", "real", "fps", "trial", "route"),
        V02("tier", "durationMs", "limit", "edge"),
        V03("durationMs", "fps", "edge", "bps", "allow", "budget"),
        V04("job", "known", "owned", "durationMs"),
        V05("job", "owned", "width", "height"),
        V06("job", "owned"),
        V07("job", "baseline", "request", "applied"),
        V08("job", "bytes", "budgetBytes", "fits"),
        V09("job", "returned", "fragmented"),
        S01("open", "width", "height"),
        S02("generation", "length", "source"),
        S03("generation", "length", "result"),
        C01("samples", "skips"),
        C02("progress1000", "diameter", "height", "rtl"),
        C03("samples", "skips", "placements", "fallbacks");

        final String[] keys;
        Event(String... keys) { this.keys = keys; }
    }

    static String format(Event event, long time, long seq, long... values) {
        if (event == null || values == null || event.keys.length != values.length) return null;
        StringBuilder out = new StringBuilder(event.name()).append(" t=").append(time).append(" seq=").append(seq);
        for (int i = 0; i < values.length; i++) out.append(' ').append(event.keys[i]).append('=').append(values[i]);
        return out.toString();
    }

    public static synchronized void emit(Event event, long... values) {
        if (!ENABLED) return;
        String line = format(event, SystemClock.elapsedRealtime(), sequence + 1, values);
        if (line != null) {
            sequence++;
            Log.i("WAEXDiag", line);
        }
    }
}
