package com.waenhancer.xposed.bridge.client;

import android.content.Context;
import android.net.Uri;
import android.os.Bundle;
import android.os.RemoteException;

import com.waenhancer.BuildConfig;

/** A provider restart must not take the host down. Never replay a possibly committed write. */
public final class HookProviderIpc {
    private static final Uri URI = Uri.parse("content://" + BuildConfig.APPLICATION_ID + ".hookprovider");

    private HookProviderIpc() {}

    public static Bundle call(Context context, String method, Bundle extras) {
        try (var client = context.getContentResolver().acquireUnstableContentProviderClient(URI)) {
            return client == null ? null : client.call(method, null, extras);
        } catch (RemoteException | RuntimeException unavailable) {
            return null;
        }
    }

    public static boolean writeBoolean(Context context, String key, boolean value) {
        Bundle request = new Bundle();
        request.putString("key", key);
        request.putString("type", "boolean");
        request.putBoolean("value", value);
        if (call(context, "put_preference", request) == null) return false;
        Bundle query = new Bundle();
        query.putString("key", key);
        Bundle response = call(context, "get_preference", query);
        return response != null && Boolean.valueOf(value).equals(response.get("value"));
    }
}
