package com.waenhancer.xposed.features.customization;

import androidx.annotation.NonNull;

import com.waenhancer.xposed.core.Feature;
import com.waenhancer.xposed.core.devkit.Unobfuscator;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

import de.robv.android.xposed.XC_MethodHook;
import android.content.SharedPreferences;
import de.robv.android.xposed.XSharedPreferences;
import de.robv.android.xposed.XposedBridge;

public class CustomTime extends Feature {

    public CustomTime(ClassLoader loader, SharedPreferences preferences) {
        super(loader, preferences);
    }

    @Override
    public void doHook() throws Exception {
        var secondsToTime = prefs.getBoolean("segundos", false);
        var ampm = prefs.getBoolean("ampm", false);
        var summary = prefs.getString("secondstotime", "");
        boolean hasSummary = summary != null && !summary.trim().isEmpty();

        if (!secondsToTime && !ampm && !hasSummary) {
            return;
        }

        var secondsToTimeMethod = Unobfuscator.loadTimeToSecondsMethod(classLoader);
        /* Log removed */

        XposedBridge.hookMethod(secondsToTimeMethod, new XC_MethodHook() {

            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                String original = (String) param.getResult();
                if (original != null) {
                    original = original.trim();
                    boolean isTime = original.contains(":");
                    if (!isTime && original.contains(".")) {
                        int dotCount = 0;
                        for (int i = 0; i < original.length(); i++) {
                            if (original.charAt(i) == '.') dotCount++;
                        }
                        if (dotCount == 1 && original.length() <= 8) {
                            isTime = true;
                        }
                    }
                    if (!isTime) {
                        return;
                    }
                }

                if (param.args.length != 2 || param.hasThrowable()) return;
                Object value = param.args[1];
                long timestamp;
                if (value instanceof Long millis) timestamp = millis;
                else if (value instanceof java.util.Calendar calendar) timestamp = calendar.getTimeInMillis();
                else return;
                param.setResult(format(timestamp, secondsToTime, ampm, prefs.getString("secondstotime", "")));
            }
        });
    }

    @NonNull
    @Override
    public String getPluginName() {
        return "Seconds To Time";
    }

    /** The user's custom message time, or {@code null} when WhatsApp's own format applies. */
    public static String formatOrNull(SharedPreferences prefs, long timestamp) {
        var seconds = prefs.getBoolean("segundos", false);
        var ampm = prefs.getBoolean("ampm", false);
        var suffix = prefs.getString("secondstotime", "");
        if (!seconds && !ampm && (suffix == null || suffix.trim().isEmpty())) return null;
        return format(timestamp, seconds, ampm, suffix).trim();
    }

    private static String format(long timestamp, boolean seconds, boolean ampm, String suffix) {
        var pattern = ampm ? (seconds ? "hh:mm:ss a" : "hh:mm a") : (seconds ? "HH:mm:ss" : "HH:mm");
        var time = new SimpleDateFormat(pattern, Locale.US).format(new Date(timestamp));
        return suffix == null ? time : time + " " + suffix;
    }
}
