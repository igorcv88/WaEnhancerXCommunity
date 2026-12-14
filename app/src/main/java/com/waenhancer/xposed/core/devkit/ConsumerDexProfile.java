package com.waenhancer.xposed.core.devkit;

import java.io.IOException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.security.MessageDigest;
import java.util.zip.ZipFile;

/** Consumer 264608200 only. Each contract is scoped to the DEX containing the audited method. */
public final class ConsumerDexProfile {
    private static final String EDIT_SHA =
            "0473a176b7b3b2dd6be61b5f0676c59cf292d87c614ddd9ae7be5c66fe928be0";
    private static final String PUSH_SHA =
            "ea566b2f6883cc643481aa2dedd45890317a45051f59fee2ee73391871794c1c";

    private ConsumerDexProfile() {}

    static boolean matches(String apk, String entryName, String expected) throws Exception {
        if (apk == null) return false;
        try (ZipFile zip = new ZipFile(apk)) {
            var entry = zip.getEntry(entryName);
            if (entry == null) return false;
            var digest = MessageDigest.getInstance("SHA-256");
            try (var input = zip.getInputStream(entry)) {
                byte[] buffer = new byte[65536];
                for (int n; (n = input.read(buffer)) != -1;) digest.update(buffer, 0, n);
            }
            StringBuilder result = new StringBuilder(64);
            for (byte b : digest.digest()) {
                result.append(Character.forDigit((b >>> 4) & 15, 16));
                result.append(Character.forDigit(b & 15, 16));
            }
            return expected.contentEquals(result);
        } catch (IOException inaccessible) {
            return false;
        }
    }

    static boolean verifiedEdit(String apk, Method writer, Class<?> info) throws Exception {
        return "X.HGF".equals(info.getName()) && "X.1BY".equals(writer.getDeclaringClass().getName())
                && "A01".equals(writer.getName()) && writer.getReturnType() == void.class
                && writer.getParameterCount() == 1 && "X.1D4".equals(writer.getParameterTypes()[0].getName())
                && matches(apk, "classes.dex", EDIT_SHA);
    }

    public static Method incomingCallPush(String apk, ClassLoader loader) throws Exception {
        if (!matches(apk, "classes9.dex", PUSH_SHA)) return null;
        Class<?> owner = Class.forName("X.HQD", false, loader);
        Method method = owner.getDeclaredMethod("BjP", Class.forName("X.Ggm", false, loader),
                String.class, java.util.Map.class);
        return method.getReturnType() == void.class && !Modifier.isStatic(method.getModifiers())
                && !Modifier.isAbstract(method.getModifiers()) ? method : null;
    }
}
