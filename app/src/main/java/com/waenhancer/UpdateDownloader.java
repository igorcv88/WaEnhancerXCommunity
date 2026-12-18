package com.waenhancer;
import com.waenhancer.ui.helpers.BottomSheetHelper;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

public class UpdateDownloader {

    private static Activity getActivity(Context context) {
        while (context instanceof android.content.ContextWrapper) {
            if (context instanceof Activity) {
                return (Activity) context;
            }
            context = ((android.content.ContextWrapper) context).getBaseContext();
        }
        return null;
    }

    public interface DownloadCallback {
        void onProgress(int progress, long currentBytes, long totalBytes);
        void onSuccess(File apkFile);
        void onFailure(Exception e);
    }

    public static Call downloadApk(Context context, String url, String versionName, DownloadCallback callback) {
        String fileName = null;
        try {
            android.net.Uri uri = android.net.Uri.parse(url);
            fileName = uri.getLastPathSegment();
        } catch (Exception ignored) {}

        if (fileName == null || !fileName.endsWith(".apk")) {
            String safeVersion = versionName.replaceAll("[^a-zA-Z0-9.-]", "_");
            fileName = "WaEnhancer X_" + safeVersion + ".apk";
        }

        File cacheDir = context.getCacheDir();
        File apkFile = new File(cacheDir, fileName);

        if (apkFile.exists()) {
            callback.onSuccess(apkFile);
            return null;
        }

        OkHttpClient client = new OkHttpClient();
        Request request = new Request.Builder()
                .url(url)
                .build();

        Call call = client.newCall(request);
        call.enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                if (call.isCanceled()) return;
                callback.onFailure(e);
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (!response.isSuccessful()) {
                    callback.onFailure(new IOException("Unexpected code " + response));
                    return;
                }

                File tmpFile = new File(cacheDir, apkFile.getName() + ".tmp");

                try (InputStream is = response.body().byteStream();
                     FileOutputStream fos = new FileOutputStream(tmpFile)) {

                    long totalBytes = response.body().contentLength();
                    byte[] buffer = new byte[8192];
                    int read;
                    long currentBytes = 0;

                    while ((read = is.read(buffer)) != -1) {
                        fos.write(buffer, 0, read);
                        currentBytes += read;
                        int progress = (int) (currentBytes * 100 / (totalBytes > 0 ? totalBytes : 1));
                        callback.onProgress(progress, currentBytes, totalBytes);
                    }
                    fos.flush();
                    
                    if (tmpFile.renameTo(apkFile)) {
                        callback.onSuccess(apkFile);
                    } else {
                        callback.onFailure(new IOException("Failed to rename temporary file"));
                    }
                } catch (Exception e) {
                    if (call.isCanceled()) return;
                    callback.onFailure(e);
                } finally {
                    if (tmpFile.exists() && !apkFile.exists()) {
                        tmpFile.delete();
                    }
                }
            }
        });
        return call;
    }

    public static void installApk(Context context, File apkFile) {
        Activity activity = getActivity(context);
        if (activity == null) return;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (!activity.getPackageManager().canRequestPackageInstalls()) {
                Intent intent = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES);
                intent.setData(Uri.parse("package:" + activity.getPackageName()));
                activity.startActivity(intent);
                Toast.makeText(activity, "Please allow WaEnhancer X to install apps", Toast.LENGTH_LONG).show();
                return;
            }
        }

        Uri apkUri = FileProvider.getUriForFile(activity, activity.getPackageName() + ".fileprovider", apkFile);
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setDataAndType(apkUri, "application/vnd.android.package-archive");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        activity.startActivity(intent);
    }

    private static void installApkWithRoot(Context context, File apkFile) {
        Activity activity = getActivity(context);
        if (activity == null) return;

        int user = UpdateUserScope.resolve(activity.getApplicationInfo().uid, android.os.Process.myUid());
        if (user < 0) {
            Toast.makeText(activity, "Update cancelled: application and process identities differ.",
                    Toast.LENGTH_LONG).show();
            return;
        }
        new Thread(() -> {
            String apkPath = apkFile.getAbsolutePath();
            String tmpPath = "/data/local/tmp/wa_update_" + java.util.UUID.randomUUID() + ".apk";
            String copyCmd = "umask 077 && cat " + UpdateUserScope.quote(apkPath)
                    + " > " + tmpPath + " && chmod 644 " + tmpPath + " && echo staged";
            String staged = com.waenhancer.utils.RootUtils.runRootCommand(copyCmd);

            // Validate that file exists and is not empty
            String sizeResult = com.waenhancer.utils.RootUtils.runRootCommand("wc -c < " + tmpPath);
            long bytes = 0;
            try {
                if (sizeResult != null) {
                    bytes = Long.parseLong(sizeResult.trim());
                }
            } catch (Exception ignored) {}

            boolean successVal = false;
            String resultVal = "";
            if ("staged".equals(staged) && bytes > 1000 && bytes == apkFile.length()) {
                // -r: replace existing application
                // Restrict the update to the calling profile.
                // -d is deliberately absent: allowing a version-code downgrade by default let a
                // stale or crafted APK silently replace a newer install. A downgrade is an
                // explicit user action, not something the updater does on its own.
                String cmd = "pm install -r --user " + user + " " + tmpPath;
                resultVal = com.waenhancer.utils.RootUtils.runRootCommand(cmd);
                successVal = resultVal != null && "Success".equalsIgnoreCase(resultVal.trim());
            } else {
                resultVal = "Failed to copy APK file to /data/local/tmp. Check root permissions.";
            }
            
            // Cleanup
            com.waenhancer.utils.RootUtils.runRootCommand("rm -f " + tmpPath);
            
            final boolean finalSuccess = successVal;
            final String finalResult = resultVal;
            activity.runOnUiThread(() -> {
                if (finalSuccess) {
                    Toast.makeText(activity, "Installation successful. Restarting...", Toast.LENGTH_LONG).show();
                    new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
                        android.os.Process.killProcess(android.os.Process.myPid());
                        System.exit(0);
                    }, 2000);
                } else {
                    String error = (finalResult != null && !finalResult.isEmpty()) ? finalResult.trim() : "Unknown error";
                    Toast.makeText(activity, "Root installation failed: " + error, Toast.LENGTH_LONG).show();
                }
            });
        }).start();
    }

    public static void showDownloadDialog(Context context, String url, String version) {
        showDownloadDialog(context, url, version, false, false, null);
    }

    /**
     * @param expectedSha256 digest published with the release, from
     *                       {@link com.waenhancer.security.UpdateVerifier#extractSha256(String)}.
     *                       A {@code null} here is not a bypass: verification refuses the install.
     * @param useRoot        installs through {@code pm install}, which is also the only path on
     *                       which a downgrade is permitted
     */
    public static void showDownloadDialog(Context context, String url, String version,
                                          boolean useRoot, String expectedSha256) {
        showDownloadDialog(context, url, version, useRoot, false, expectedSha256);
    }

    public static void showDownloadDialog(Context context, String url, String version,
                                          boolean useRoot, boolean reinstallRequested,
                                          String expectedSha256) {
        Activity activity = getActivity(context);
        if (activity == null) return;

        // For Xposed: Need to get resources from WaEnhancerX package if running in e.g. WhatsApp
        Context modContext = activity;
        boolean isXposed = !BuildConfig.APPLICATION_ID.equals(activity.getPackageName());
        
        if (isXposed) {
            try {
                modContext = activity.createPackageContext(BuildConfig.APPLICATION_ID, Context.CONTEXT_IGNORE_SECURITY);
            } catch (Exception e) {
                de.robv.android.xposed.XposedBridge.log("[WAEX] Error creating package context: " + e.getMessage());
            }
        }

        // Dynamically get resource IDs for layout and views
        int layoutId = isXposed ? modContext.getResources().getIdentifier("bottom_sheet_update_progress", "layout", BuildConfig.APPLICATION_ID) : R.layout.bottom_sheet_update_progress;
        int progressBarId = isXposed ? modContext.getResources().getIdentifier("update_progress_bar", "id", BuildConfig.APPLICATION_ID) : R.id.update_progress_bar;
        int statusTextId = isXposed ? modContext.getResources().getIdentifier("update_status_text", "id", BuildConfig.APPLICATION_ID) : R.id.update_status_text;
        int cancelBtnId = isXposed ? modContext.getResources().getIdentifier("bs_cancel_btn", "id", BuildConfig.APPLICATION_ID) : R.id.bs_cancel_btn;

        if (layoutId == 0) {
            Toast.makeText(activity, "Error: Could not load update layout", Toast.LENGTH_SHORT).show();
            return;
        }

        android.view.View dialogView = android.view.LayoutInflater.from(modContext).inflate(layoutId, null);
        var progressBar = (com.google.android.material.progressindicator.LinearProgressIndicator) dialogView.findViewById(progressBarId);
        var statusText = (com.google.android.material.textview.MaterialTextView) dialogView.findViewById(statusTextId);
        var cancelBtn = (com.google.android.material.button.MaterialButton) dialogView.findViewById(cancelBtnId);

        // Final references for inner class
        final Call[] currentCall = {null};

        var dialog = BottomSheetHelper.createStyledDialog(activity);
        dialog.setContentView(dialogView);
        dialog.setCanceledOnTouchOutside(false);

        if (cancelBtn != null) {
            cancelBtn.setOnClickListener(v -> {
                if (currentCall[0] != null) currentCall[0].cancel();
                dialog.dismiss();
            });
        }

        dialog.show();

        currentCall[0] = downloadApk(activity, url, version, new DownloadCallback() {
            @Override
            public void onProgress(int progress, long currentBytes, long totalBytes) {
                activity.runOnUiThread(() -> {
                    if (progressBar != null) progressBar.setProgress(progress);
                    String sizeInfo = String.format(java.util.Locale.US, "%.1f MB / %.1f MB", 
                        currentBytes / (1024.0 * 1024.0), totalBytes / (1024.0 * 1024.0));
                    if (statusText != null) statusText.setText(sizeInfo + " (" + progress + "%)");
                });
            }

            @Override
            public void onSuccess(File apkFile) {
                // Still on the download thread here: hash and parse the archive before anything
                // touches the installer. Every failure is a refusal, never a warning.
                final com.waenhancer.security.UpdateVerifier.Result verdict =
                        com.waenhancer.security.UpdateVerifier.verify(
                                activity, apkFile, expectedSha256, useRoot, reinstallRequested);

                activity.runOnUiThread(() -> {
                    if (dialog.isShowing()) dialog.dismiss();
                    if (!verdict.ok) {
                        //noinspection ResultOfMethodCallIgnored
                        apkFile.delete();
                        Toast.makeText(activity, verdict.detail, Toast.LENGTH_LONG).show();
                        return;
                    }
                    if (useRoot) {
                        installApkWithRoot(activity, apkFile);
                    } else {
                        installApk(activity, apkFile);
                    }
                });
            }

            @Override
            public void onFailure(Exception e) {
                activity.runOnUiThread(() -> {
                    if (dialog.isShowing()) dialog.dismiss();
                    Toast.makeText(activity, "Download failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
            }
        });
    }
}
