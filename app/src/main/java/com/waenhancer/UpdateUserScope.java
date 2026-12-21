package com.waenhancer;

final class UpdateUserScope {
    private UpdateUserScope() {}

    static int resolve(int appUid, int processUid) {
        // This updater runs only in the companion application itself.
        return appUid < 0 || appUid != processUid ? -1 : appUid / 100000;
    }

    static String quote(String path) {
        return "'" + path.replace("'", "'\"'\"'") + "'";
    }
}
