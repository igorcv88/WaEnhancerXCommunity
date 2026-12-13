package com.waenhancer.xposed.features.media;

import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.view.Menu;
import android.view.MenuItem;
import android.widget.Toast;

import androidx.annotation.NonNull;

import com.waenhancer.R;
import com.waenhancer.xposed.core.Feature;
import com.waenhancer.xposed.core.WppCore;
import com.waenhancer.xposed.core.components.WaContactWpp;
import com.waenhancer.xposed.core.devkit.Unobfuscator;
import com.waenhancer.xposed.utils.DesignUtils;
import com.waenhancer.xposed.utils.ReflectionUtils;
import com.waenhancer.xposed.utils.Utils;
import org.luckypray.dexkit.query.enums.StringMatchType;

import de.robv.android.xposed.XC_MethodHook;
import android.content.SharedPreferences;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

public class DownloadProfile extends Feature {

    public DownloadProfile(@NonNull ClassLoader classLoader, @NonNull SharedPreferences preferences) {
        super(classLoader, preferences);
    }

    private final java.util.concurrent.atomic.AtomicBoolean saving = new java.util.concurrent.atomic.AtomicBoolean();
    private static final int MENU_ID_DOWNLOAD = 0x7EAD0002;

    @Override
    public void doHook() throws Throwable {
        Class<?> profileClass;
        try {
            profileClass = Unobfuscator.findFirstClassUsingName(classLoader, StringMatchType.EndsWith, "ViewProfilePhoto");
            ;
        } catch (Exception e) {
            XposedBridge.log("[WAEX] DownloadProfile: ViewProfilePhoto class not found: " + e.getMessage());
            return;
        }

        XC_MethodHook hooker = new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                var menu = (Menu) param.args[0];
                if (menu.findItem(MENU_ID_DOWNLOAD) != null) return;

                var item = menu.add(0, MENU_ID_DOWNLOAD, 0, com.waenhancer.xposed.core.FeatureLoader.getModuleString(com.waenhancer.xposed.utils.Utils.getApplication(), com.waenhancer.R.string.download, "Download"));
                item.setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS);
                
                // Use DesignUtils.getDrawable to ensure drawable is loaded from module resources
                Drawable icon = DesignUtils.getDrawable(R.drawable.download);
                if (icon != null) {
                    item.setIcon(icon);
                }

                item.setOnMenuItemClickListener(menuItem -> {
                    try {
                        ;
                        Object fieldObj = null;
                        
                        // Strategy 1: Look for WaContactWpp.TYPE in fields of the activity and its superclasses
                        Class<?> current = param.thisObject.getClass();
                        while (current != null && current != Object.class && fieldObj == null) {
                            var field = com.waenhancer.xposed.utils.ReflectionUtils.findFieldUsingFilterIfExists(current, f -> 
                                f.getType() == WaContactWpp.TYPE || f.getType().getName().endsWith(".ContactInfo")
                            );
                            if (field != null) {
                                field.setAccessible(true);
                                fieldObj = field.get(param.thisObject);
                            }
                            current = current.getSuperclass();
                        }

                        if (fieldObj == null) {
                            ;
                            Utils.showToast("Error: Could not find contact information", 1);
                            return true;
                        }

                        var waContact = new WaContactWpp(fieldObj);
                        var userJid = waContact.getUserJid();
                        if (userJid == null || userJid.isNull()) return true;
                        var file = waContact.getProfilePhoto();
                        if (file == null || !file.isFile()) {
                            file = WppCore.getContactPhotoFile(userJid.getPhoneRawString());
                        }
                        if (file == null || !file.isFile() || file.length() == 0) {
                            Utils.showToast("Profile photo not available", Toast.LENGTH_SHORT);
                            return true;
                        }
                        final var selectedFile = file;
                        if (!saving.compareAndSet(false, true)) return true;
                        try {
                            Utils.getExecutor().execute(() -> {
                                try {
                                    String path = Utils.getDestination("Profile Photo");
                                    String name = Utils.generateName(userJid, "jpg");
                                    if (TextUtils.isEmpty(Utils.copyFile(selectedFile, path, name))) {
                                        Utils.showToast(com.waenhancer.xposed.core.FeatureLoader.getModuleString(
                                                Utils.getApplication(), R.string.saved_to, "Saved to: ") + path,
                                                Toast.LENGTH_LONG);
                                    } else {
                                        saveFailed();
                                    }
                                } catch (Exception failure) {
                                    saveFailed();
                                } finally {
                                    saving.set(false);
                                }
                            });
                        } catch (RuntimeException rejected) {
                            saving.set(false);
                            saveFailed();
                        }
                    } catch (Exception failure) {
                        saveFailed();
                    }
                    return true;
                });
            }
        };

        XposedHelpers.findAndHookMethod(profileClass, "onCreateOptionsMenu", Menu.class, hooker);
        XposedHelpers.findAndHookMethod(profileClass, "onPrepareOptionsMenu", Menu.class, hooker);
    }

    private static void saveFailed() {
        Utils.showToast(com.waenhancer.xposed.core.FeatureLoader.getModuleString(
                Utils.getApplication(), R.string.error_when_saving_try_again, "Error when saving, try again"),
                Toast.LENGTH_LONG);
    }

    @NonNull
    @Override
    public String getPluginName() {
        return "Download Profile Picture";
    }
}
