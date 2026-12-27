package com.waenhancer.xposed.features.media;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.util.LruCache;
import android.view.Gravity;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AbsListView;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;

import com.waenhancer.BuildConfig;
import com.waenhancer.R;
import com.waenhancer.library.core.ImportPolicy;
import com.waenhancer.library.core.ImportRequest;
import com.waenhancer.library.core.InitialImport;
import com.waenhancer.library.core.InlineBinder;
import com.waenhancer.library.core.MediaLibrary;
import com.waenhancer.library.core.InlinePresentation;
import com.waenhancer.library.core.WhatsAppRestore;
import com.waenhancer.xposed.core.Feature;
import com.waenhancer.xposed.core.FeatureLoader;
import com.waenhancer.xposed.core.WppCore;
import com.waenhancer.xposed.core.components.FMessageWpp;
import com.waenhancer.xposed.core.devkit.Beta10Resolvers;
import com.waenhancer.xposed.core.devkit.Unobfuscator;
import com.waenhancer.xposed.features.customization.CustomTime;
import com.waenhancer.xposed.features.customization.HideSeenView;
import com.waenhancer.xposed.features.general.DeviceSourceText;
import com.waenhancer.xposed.features.general.Others;
import com.waenhancer.xposed.features.general.SeenTick;
import com.waenhancer.xposed.features.listeners.ConversationItemListener;
import com.waenhancer.xposed.utils.ReflectionUtils;
import com.waenhancer.xposed.utils.DesignUtils;
import com.waenhancer.xposed.utils.Utils;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

/**
 * WhatsApp side of the persistent media library.
 *
 * <ul>
 *   <li>Media viewer menu: <b>Keep in library</b>, an explicit per-item user action. The file is
 *   opened here (WhatsApp owns it) and only its read-only descriptor crosses to the module.</li>
 *   <li>Conversation menu: <b>Media library</b> opens the module's private gallery for this chat.</li>
 *   <li>Rows: when WhatsApp no longer has a message's file but the library holds an intact copy,
 *   the copy is drawn as a {@link android.view.ViewOverlay} on WhatsApp's own thumbnail view.
 *   Nothing in the row (type, layout, background, listeners) is changed, so touch, scrolling,
 *   recycling and the Liquid Glass bubble renderer keep their native behaviour; the overlay is
 *   removed when the row is rebound.</li>
 * </ul>
 *
 * <p>Received view-once media and other people's status posts are excluded everywhere: they get
 * neither the menu item nor an overlay, and the module refuses them independently.</p>
 */
public class MediaLibraryHook extends Feature {
    private static final int MENU_ID_KEEP = 0x7EAD0010;
    private static final int MENU_ID_GALLERY = 0x7EAD0011;
    private static final int MENU_ID_BLUR = 0x7EAD0012;
    private static final String AUTHORITY = BuildConfig.APPLICATION_ID + ".medialibrary";
    static final Uri PROVIDER = Uri.parse("content://" + AUTHORITY);
    private static final String GALLERY_ALIAS = "com.waenhancer.library.ui.ChatMediaGallery";
    private static final String TAG_OVERLAY = "waex_library_overlay";
    private static final String TAG_CHIP = "waex_library_chip";
    private static final String TAG_BUBBLE = "waex_library_bubble";
    private static final String TAG_BUBBLE_ROOT = "waex_library_bubble_root";
    private static final String TAG_SHOWN = "waex_library_shown";
    private static final long NEGATIVE_TTL_MS = 60_000L;
    private static final String TAG_CLICK = "waex_library_click";
    private static final int SWEEP_LIMIT = 300;

    /** Owner switch "Keep received view-once" (also enforced again by the module). */
    private static volatile boolean keepViewOnce;
    /** Separate owner switch "Restore into WhatsApp" (on by default; owner decision 2026-11-26). */
    private static volatile boolean restoreToWhatsApp;
    /** Owner setting for blurred view-once previews ({@link ViewOnceBlur}). */
    private static volatile String blurMode = ViewOnceBlur.MODE_OFF;
    private static volatile boolean showDeviceSource;
    /** Messages already sent for automatic keeping in this process. */
    private static final java.util.Set<String> AUTO_ATTEMPTED =
            java.util.Collections.newSetFromMap(new java.util.concurrent.ConcurrentHashMap<>());
    /** Messages whose file was already restored into WhatsApp in this process. */
    private static final java.util.Set<String> RESTORE_ATTEMPTED =
            java.util.Collections.newSetFromMap(new java.util.concurrent.ConcurrentHashMap<>());

    static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "waex-media-library");
        thread.setDaemon(true);
        return thread;
    });
    static final Handler MAIN = new Handler(Looper.getMainLooper());
    /** Row tokens + account-scoped, state-keyed lookup cache (see {@link InlineBinder}). */
    private static final InlineBinder<ViewGroup> BINDER = new InlineBinder<>();
    /** Per-stage result codes of the bubble pipeline (row -> ref -> lookup -> thumbnail -> shown). */
    static final com.waenhancer.xposed.core.StageCounter STAGES =
            com.waenhancer.xposed.core.StageCounter.xposed("MediaLibraryRows");
    /** Keyed by package + account + item + content hash ({@link InlineBinder#thumbnailKey}). */
    /** Decoded copies; an eighth of the heap (at least 12 MiB), so rows can be presented again synchronously. */
    private static final LruCache<String, Bitmap> THUMBNAILS = new LruCache<String, Bitmap>(
            (int) Math.max(12L * 1024 * 1024, Math.min(Integer.MAX_VALUE, Runtime.getRuntime().maxMemory() / 8))) {
        @Override
        protected int sizeOf(String key, Bitmap value) {
            return value.getByteCount();
        }
    };

    public MediaLibraryHook(@NonNull ClassLoader loader, @NonNull SharedPreferences preferences) {
        super(loader, preferences);
    }

    @Override
    public void doHook() throws Throwable {
        if (!prefs.getBoolean("media_library", false)) return;
        keepViewOnce = prefs.getBoolean("media_library_keep_view_once", true);
        restoreToWhatsApp = prefs.getBoolean("media_library_restore_to_whatsapp", true);
        blurMode = ViewOnceBlur.mode(prefs.getString(ViewOnceBlur.PREFERENCE, ViewOnceBlur.MODE_CHAT));
        showDeviceSource = prefs.getBoolean("message_device_source", true);
        // Clean temporary/partial files of a restore interrupted by a killed process.
        WORKER.execute(() -> {
            try {
                Context app = Utils.getApplication();
                if (app == null) return;
                WhatsAppRestore.Recovery recovery = WhatsAppRestore.recover(restoreJournal(app));
                if (recovery.journals > 0) {
                    XposedBridge.log("[WAEX] MediaLibrary restore recovery: journals=" + recovery.journals
                            + " temps=" + recovery.tempsRemoved + " partial=" + recovery.partialTargetsRemoved
                            + " kept=" + recovery.completeTargetsKept);
                }
            } catch (Throwable ignored) {
            }
        });
        // Each part fails closed on its own; one unresolved hook never disables the others.
        try {
            hookMediaViewerMenu();
        } catch (Throwable failure) {
            XposedBridge.log("[WAEX] MediaLibrary viewer menu unavailable: " + failure);
        }
        try {
            hookConversationMenu();
        } catch (Throwable failure) {
            XposedBridge.log("[WAEX] MediaLibrary conversation menu unavailable: " + failure);
        }
        ConversationItemListener.conversationListeners.add(new ConversationItemListener.OnConversationItemListener() {
            @Override
            public void onItemBind(FMessageWpp fMessage, ViewGroup row) {
                bindRow(fMessage, row);
            }
        });
        try {
            ViewOnceGalleryTab.install();
        } catch (Throwable failure) {
            XposedBridge.log("[WAEX] MediaLibrary view-once tab unavailable: " + failure);
        }
        if (keepViewOnce) {
            try {
                hookViewOnceViewer();
            } catch (Throwable failure) {
                XposedBridge.log("[WAEX] MediaLibrary view-once viewer trigger unavailable: " + failure);
            }
            // Received view-once media must be copied before WhatsApp expires it, including
            // chats the user does not open: one bounded pass over WhatsApp's own database.
            MAIN.postDelayed(() -> WORKER.execute(MediaLibraryHook::runViewOnceImport), 20_000L);
        }
    }

    // ------------------------------------------------------------------ automatic view-once keep

    private static boolean isReceivedViewOnce(FMessageWpp message, FMessageWpp.Key key) {
        return key != null && !key.isFromMe && message.isViewOnce();
    }

    /** Silent automatic copy of a received view-once whose file WhatsApp still has. */
    private static void autoKeep(FMessageWpp message) {
        FMessageWpp.Key key = message.getKey();
        if (!keepViewOnce || !isReceivedViewOnce(message, key) || key.messageID == null) return;
        if (!AUTO_ATTEMPTED.add(lookupKey(key))) return;
        File file = message.getMediaFile();
        if (file == null || !file.isFile() || file.length() == 0) {
            AUTO_ATTEMPTED.remove(lookupKey(key)); // try again once WhatsApp has the file
            return;
        }
        String own = ownJid();
        if (own == null) {
            AUTO_ATTEMPTED.remove(lookupKey(key));
            return;
        }
        Bundle extras = identity(key, own);
        extras.putBoolean("view_once", true);
        extras.putBoolean("user_initiated", false);
        extras.putLong("message_timestamp", message.getTimestamp());
        if (key.participant != null) extras.putString("sender_jid", raw(key.participant));
        String caption = captionOf(message);
        if (caption != null) extras.putString("caption", caption);
        String status = importFile(file, extras);
        if ("CREATED".equals(status) || "DEDUPLICATED".equals(status) || "REPAIRED".equals(status)
                || "RESTORED_FROM_TRASH".equals(status) || "ALREADY_PRESENT".equals(status)) {
            forget(key);
        } else if ("ERROR".equals(status)) {
            AUTO_ATTEMPTED.remove(lookupKey(key));
        }
    }

    /** The view-once viewer: the file certainly exists while it is shown. */
    private void hookViewOnceViewer() throws Exception {
        XposedHelpers.findAndHookMethod(WppCore.getViewOnceViewerActivityClass(classLoader), "onCreateOptionsMenu",
                Menu.class, new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        try {
                            var field = ReflectionUtils.getFieldByType(param.thisObject.getClass(), FMessageWpp.Key.TYPE);
                            Object rawKey = ReflectionUtils.getObjectField(field, param.thisObject);
                            if (rawKey == null) return;
                            FMessageWpp message = new FMessageWpp.Key(rawKey).getFMessage();
                            if (message != null) WORKER.execute(() -> autoKeep(message));
                        } catch (Throwable ignored) {
                            // Fail closed: the row and sweep triggers still apply.
                        }
                    }
                });
    }

    private static final long SWEEP_INTERVAL_MS = 10L * 60L * 1000L;
    private static final int SWEEP_PAGE = 100;

    /**
     * First-run and incremental import of every view-once photo/video WhatsApp still has
     * ({@link InitialImport}): the first run for an account imports all of them, oldest first and
     * resumable; later runs only take newer messages. Reads WhatsApp's database, never writes it.
     */
    private static void runViewOnceImport() {
        try {
            if (!keepViewOnce) return;
            String own = ownJid();
            Context context = Utils.getApplication();
            if (own == null || context == null) return;
            android.database.sqlite.SQLiteDatabase db = com.waenhancer.xposed.core.db.MessageStore.getInstance().getDatabase();
            if (db == null) return;
            List<String> roots = mediaRoots(context);
            InitialImport.Report report = InitialImport.run(new WhatsAppViewOnceCandidates(db, roots),
                    candidate -> importCandidate(own, candidate), sweepProgress(context, own), SWEEP_PAGE, () -> false);
            XposedBridge.log("[WAEX] MediaLibrary view-once import: initial=" + report.initialRun + " completed="
                    + report.completed + " scanned=" + report.scanned + " imported=" + report.imported + " present="
                    + report.alreadyPresent + " without_file=" + report.withoutFile + " refused=" + report.refused
                    + " ambiguous=" + report.ambiguous + " failed=" + report.failed + " reset=" + report.watermarkReset);
            if (report.imported > 0) ConversationItemListener.notifyDataSetChanged();
            if (report.initialRun && report.completed && report.imported > 0) {
                Utils.showToast(String.format(java.util.Locale.ROOT, text(R.string.media_library_initial_import_done,
                        "Media library: %1$d view-once items kept"), report.imported), Toast.LENGTH_LONG);
            }
        } catch (Throwable failure) {
            XposedBridge.log("[WAEX] MediaLibrary view-once import skipped: " + failure.getClass().getSimpleName());
        } finally {
            MAIN.postDelayed(() -> WORKER.execute(MediaLibraryHook::runViewOnceImport), SWEEP_INTERVAL_MS);
        }
    }

    private static InitialImport.Settled importCandidate(String own, InitialImport.Candidate candidate) throws java.io.IOException {
        Bundle extras = new Bundle();
        extras.putString("own_jid", own);
        extras.putString("chat_jid", candidate.chatJid);
        if (candidate.chatAltJid != null) extras.putString("chat_alt_jid", candidate.chatAltJid);
        extras.putString("message_key", candidate.messageKey);
        extras.putBoolean("from_me", candidate.fromMe);
        extras.putBoolean("view_once", true);
        extras.putBoolean("user_initiated", false);
        extras.putLong("message_timestamp", candidate.timestamp);
        String caption = ImportRequest.clampCaption(candidate.caption);
        if (caption != null) extras.putString("caption", caption);
        Bundle result = importCall(candidate.file, extras);
        String status = result == null ? "ERROR" : result.getString("status", "ERROR");
        String error = result == null ? "IO" : result.getString("error", "IO");
        switch (status) {
            case "CREATED":
            case "DEDUPLICATED":
            case "REPAIRED":
            case "RESTORED_FROM_TRASH":
                return InitialImport.Settled.IMPORTED;
            case "ALREADY_PRESENT":
                return InitialImport.Settled.ALREADY_PRESENT;
            default:
                switch (error) {
                    case "AMBIGUOUS": return InitialImport.Settled.AMBIGUOUS;
                    case "NOT_AUTHORIZED":
                    case "INCOMPLETE_MEDIA":
                    case "UNSUPPORTED_MEDIA":
                    case "TOO_LARGE":
                    case "INVALID_REQUEST": return InitialImport.Settled.REFUSED;
                    default: throw new java.io.IOException("retry later: " + error); // busy, full, unreachable
                }
        }
    }

    private static InitialImport.Progress sweepProgress(Context context, String own) {
        return new InitialImport.Progress() {
            @Override
            public MediaLibrary.SweepState load() throws java.io.IOException {
                return sweepCall(context, own, null);
            }

            @Override
            public void save(MediaLibrary.SweepState state) throws java.io.IOException {
                sweepCall(context, own, state);
            }
        };
    }

    private static MediaLibrary.SweepState sweepCall(Context context, String own, MediaLibrary.SweepState save)
            throws java.io.IOException {
        Bundle extras = new Bundle();
        extras.putString("own_jid", own);
        if (save != null) {
            extras.putLong("watermark", save.watermark);
            extras.putBoolean("initial_done", save.initialDone);
            extras.putLong("imported", save.imported);
        }
        Bundle result;
        try {
            result = context.getContentResolver().call(PROVIDER, save == null ? "sweep_state" : "sweep_save", null, extras);
        } catch (Throwable failure) {
            result = null;
        }
        if (result == null) throw new java.io.IOException("library unreachable");
        return new MediaLibrary.SweepState(result.getLong("watermark"), result.getBoolean("initial_done"),
                result.getLong("imported"));
    }

    /** View-once rows of WhatsApp's database (read-only), with the phone JID of a LID chat when known. */
    private static final class WhatsAppViewOnceCandidates implements InitialImport.Candidates {
        private static final String WITH_MAP = "SELECT m._id, m.key_id, m.timestamp, m.from_me, mm.file_path, "
                + "j.raw_string AS chat, pj.raw_string AS alt, m.text_data FROM message m "
                + "LEFT JOIN message_media mm ON mm.message_row_id = m._id "
                + "JOIN chat c ON c._id = m.chat_row_id JOIN jid j ON j._id = c.jid_row_id "
                + "LEFT JOIN jid_map jm ON jm.lid_row_id = j._id LEFT JOIN jid pj ON pj._id = jm.jid_row_id "
                + "WHERE m.message_type IN (42, 43) AND m._id > ? ORDER BY m._id LIMIT ?";
        private static final String PLAIN = "SELECT m._id, m.key_id, m.timestamp, m.from_me, mm.file_path, "
                + "j.raw_string AS chat, NULL AS alt, m.text_data FROM message m "
                + "LEFT JOIN message_media mm ON mm.message_row_id = m._id "
                + "JOIN chat c ON c._id = m.chat_row_id JOIN jid j ON j._id = c.jid_row_id "
                + "WHERE m.message_type IN (42, 43) AND m._id > ? ORDER BY m._id LIMIT ?";
        private final android.database.sqlite.SQLiteDatabase db;
        private final List<String> roots;
        private boolean mapUnavailable;

        WhatsAppViewOnceCandidates(android.database.sqlite.SQLiteDatabase db, List<String> roots) {
            this.db = db;
            this.roots = roots;
        }

        @Override
        public List<InitialImport.Candidate> page(long afterRowId, int limit) {
            String[] args = { String.valueOf(afterRowId), String.valueOf(limit) };
            android.database.Cursor cursor;
            if (!mapUnavailable) {
                try {
                    cursor = db.rawQuery(WITH_MAP, args);
                } catch (RuntimeException noJidMap) {
                    mapUnavailable = true; // older schema: no jid_map table
                    cursor = db.rawQuery(PLAIN, args);
                }
            } else {
                cursor = db.rawQuery(PLAIN, args);
            }
            List<InitialImport.Candidate> page = new ArrayList<>();
            try (android.database.Cursor rows = cursor) {
                while (rows.moveToNext()) {
                    String key = rows.getString(1);
                    String chat = rows.getString(5);
                    if (key == null || chat == null) continue;
                    File file = null;
                    for (String path : com.waenhancer.library.core.WhatsAppMediaPaths.candidates(rows.getString(4), roots)) {
                        File probe = new File(path);
                        if (probe.isFile() && probe.length() > 0) {
                            file = probe;
                            break;
                        }
                    }
                    String alt = rows.getString(6);
                    String caption = rows.getString(7);
                    page.add(new InitialImport.Candidate(rows.getLong(0), chat,
                            alt != null && !alt.equals(chat) ? alt : null, key, rows.getInt(3) != 0, rows.getLong(2),
                            file, caption));
                }
            }
            return page;
        }

        @Override
        public long maxRowId() {
            try (android.database.Cursor cursor = db.rawQuery("SELECT MAX(_id) FROM message", null)) {
                return cursor.moveToFirst() ? cursor.getLong(0) : 0;
            }
        }
    }

    /** WhatsApp's own media roots (its scoped external media dir and its private data). */
    private static List<String> mediaRoots(Context context) {
        List<String> roots = new ArrayList<>();
        String pkg = context.getPackageName();
        File external = android.os.Environment.getExternalStorageDirectory();
        for (File root : new File[] {
                new File(external, "Android/media/" + pkg + "/WhatsApp"),
                new File(external, "Android/media/" + pkg + "/WhatsApp Business"),
                new File(external, "Android/media/" + pkg),
                context.getFilesDir(),
                context.getDataDir() }) {
            try {
                if (root != null) roots.add(root.getCanonicalPath());
            } catch (java.io.IOException ignored) {
            }
        }
        return roots;
    }

    // ------------------------------------------------------------------ explicit import

    private void hookMediaViewerMenu() throws Exception {
        var menuMethod = Beta10Resolvers.loadViewOnceDownloadMenuMethod(classLoader);
        XposedBridge.hookMethod(menuMethod, new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                Menu menu = ReflectionUtils.getArg(param.args, Menu.class, 0);
                if (menu == null || menu.findItem(MENU_ID_KEEP) != null) return;
                FMessageWpp message = messageOf(param.thisObject, param.args);
                if (message == null || !message.isMediaFile() || !eligible(message)) return;
                diagnosticTriggered();
                MenuItem item = menu.add(0, MENU_ID_KEEP, 0, text(R.string.media_library_keep, "Keep in library"));
                item.setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER);
                item.setOnMenuItemClickListener(clicked -> {
                    WORKER.execute(() -> keep(message));
                    return true;
                });
            }
        });
    }

    private static FMessageWpp messageOf(Object owner, Object[] args) throws Exception {
        Object raw = ReflectionUtils.getArg(args, FMessageWpp.TYPE, 0);
        if (raw == null && owner != null) {
            for (var field : ReflectionUtils.getFieldsByExtendType(owner.getClass(), FMessageWpp.TYPE)) {
                raw = field.get(owner);
                if (raw != null) break;
            }
        }
        if (raw == null && owner != null) {
            for (var field : ReflectionUtils.getFieldsByExtendType(owner.getClass(), FMessageWpp.Key.TYPE)) {
                Object key = field.get(owner);
                if (key != null && (raw = WppCore.getFMessageFromKey(key)) != null) break;
            }
        }
        return raw == null ? null : new FMessageWpp(raw);
    }

    /** Mirror of {@link ImportPolicy}; the module enforces it again with its own switch. */
    private static boolean eligible(FMessageWpp message) {
        FMessageWpp.Key key = message.getKey();
        if (key == null) return false;
        boolean status = key.remoteJid != null && key.remoteJid.isStatus();
        try {
            ImportPolicy.authorize(new ImportPolicy.Facts(key.isFromMe, message.isViewOnce(), status, true, keepViewOnce));
            return true;
        } catch (Exception refused) {
            return false;
        }
    }

    private void keep(FMessageWpp message) {
        Context context = Utils.getApplication();
        FMessageWpp.Key key = message.getKey();
        File file = message.getMediaFile();
        if (key == null || file == null || !file.isFile() || file.length() == 0) {
            toast(R.string.media_library_no_file, "Download the media first");
            return;
        }
        String own = ownJid();
        if (own == null) {
            toast(R.string.media_library_no_account, "Account could not be identified");
            return;
        }
        Bundle extras = identity(key, own);
        extras.putBoolean("view_once", message.isViewOnce());
        extras.putBoolean("status_broadcast", key.remoteJid != null && key.remoteJid.isStatus());
        extras.putBoolean("user_initiated", true);
        extras.putLong("message_timestamp", message.getTimestamp());
        if (key.participant != null) extras.putString("sender_jid", raw(key.participant));
        String caption = captionOf(message);
        if (caption != null) extras.putString("caption", caption);
        Bundle result = importCall(file, extras);
        String status = result == null ? "ERROR" : result.getString("status", "ERROR");
        String error = result == null ? "IO" : result.getString("error", "");
        forget(key);
        switch (status) {
            case "CREATED":
            case "DEDUPLICATED":
            case "RESTORED_FROM_TRASH":
                toast(R.string.media_library_kept, "Kept in the media library");
                ConversationItemListener.notifyDataSetChanged();
                break;
            case "ALREADY_PRESENT":
                toast(R.string.media_library_already_kept, "Already in the media library");
                break;
            case "REPAIRED":
                toast(R.string.media_library_repaired, "Kept copy repaired");
                break;
            default:
                if ("NOT_AUTHORIZED".equals(error)) toast(R.string.media_library_not_allowed, "Not allowed");
                else if ("QUOTA_EXCEEDED".equals(error) || "INSUFFICIENT_STORAGE".equals(error)) {
                    toast(R.string.media_library_full, "The media library is full");
                } else toast(R.string.media_library_failed, "Could not keep this media");
        }
    }

    /** Sends a WhatsApp-opened read-only descriptor to the module; returns the status string. */
    private static String importFile(File file, Bundle extras) {
        Bundle result = importCall(file, extras);
        return result == null ? "ERROR" : result.getString("status", "ERROR");
    }

    private static Bundle importCall(File file, Bundle extras) {
        Context context = Utils.getApplication();
        if (context == null) return null;
        try (ParcelFileDescriptor descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)) {
            extras.putParcelable("media", descriptor);
            return context.getContentResolver().call(PROVIDER, "import", null, extras);
        } catch (Throwable failure) {
            XposedBridge.log("[WAEX] MediaLibrary import call failed: " + failure.getClass().getSimpleName());
            return null;
        }
    }

    // ------------------------------------------------------------------ gallery

    private void hookConversationMenu() throws Exception {
        var method = Unobfuscator.loadBlueOnReplayCreateMenuConversationMethod(classLoader);
        XposedBridge.hookMethod(method, new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                if (param.args == null || param.args.length == 0 || !(param.args[0] instanceof Menu)) return;
                Menu menu = (Menu) param.args[0];
                addBlurItem(menu);
                if (menu.findItem(MENU_ID_GALLERY) != null) return;
                menu.add(0, MENU_ID_GALLERY, 0, text(R.string.media_library, "Media library"))
                        .setOnMenuItemClickListener(item -> {
                            Activity activity = WppCore.getCurrentConversation();
                            FMessageWpp.UserJid chat = WppCore.getCurrentUserJid();
                            if (activity != null && chat != null && !chat.isNull()) {
                                WORKER.execute(() -> openGallery(activity, chat, null));
                            }
                            return true;
                        });
            }
        });
    }

    /**
     * The per-conversation blur choice. A tap does what the label says even if the menu outlived a
     * switch to another conversation, because the menu may be built once and reused.
     */
    private static void addBlurItem(Menu menu) {
        if (ViewOnceBlur.MODE_OFF.equals(blurMode) || menu.findItem(MENU_ID_BLUR) != null) return;
        boolean[] offered = { !ViewOnceBlur.isBlurred(blurMode, jidsOf(WppCore.getCurrentUserJid()), ViewOnceBlur.STORE) };
        menu.add(0, MENU_ID_BLUR, 0, blurLabel(offered[0])).setOnMenuItemClickListener(item -> {
            boolean blur = offered[0];
            if (!ViewOnceBlur.setBlurred(blurMode, jidsOf(WppCore.getCurrentUserJid()), blur, ViewOnceBlur.STORE)) {
                toast(R.string.media_library_action_failed, "The action could not be completed");
                return true;
            }
            offered[0] = !blur;
            item.setTitle(blurLabel(!blur));
            ConversationItemListener.notifyDataSetChanged();
            return true;
        });
    }

    private static String blurLabel(boolean blur) {
        return blur ? text(R.string.view_once_blur_chat_on, "Blur view-once photos")
                : text(R.string.view_once_blur_chat_off, "Show view-once photos");
    }

    /** Every known form of a chat's JID, so a choice survives a LID/phone mapping change. */
    private static List<String> jidsOf(FMessageWpp.UserJid chat) {
        List<String> result = new ArrayList<>(2);
        if (chat == null || chat.isNull()) return result;
        String user = chat.getUserRawString(), phone = chat.getPhoneRawString();
        if (user != null) result.add(user);
        if (phone != null && !phone.equals(user)) result.add(phone);
        return result;
    }

    private static boolean isBlurred(InlineBinder.Ref ref) {
        List<String> chat = new ArrayList<>(2);
        chat.add(ref.chatJid);
        if (ref.chatAltJid != null) chat.add(ref.chatAltJid);
        return ViewOnceBlur.isBlurred(blurMode, chat, ViewOnceBlur.STORE);
    }

    private static void openGallery(Activity activity, FMessageWpp.UserJid chat, String openUuid) {
        String primary = chat.getUserRawString() != null ? chat.getUserRawString() : chat.getPhoneRawString();
        String alt = chat.getPhoneRawString();
        String title = null;
        try {
            title = WppCore.getContactName(chat);
        } catch (Throwable ignored) {
        }
        openGallery(activity, primary, alt != null && !alt.equals(primary) ? alt : null, title, openUuid);
    }

    /**
     * Opens the module gallery (or one item) for a chat given by raw JIDs.
     *
     * @return whether the module accepted the request
     */
    static boolean openGallery(Activity activity, String chatJid, String chatAltJid, String title, String openUuid) {
        String own = ownJid();
        if (own == null) {
            toast(R.string.media_library_no_account, "Account could not be identified");
            return false;
        }
        Bundle extras = new Bundle();
        extras.putString("own_jid", own);
        extras.putString("chat_jid", chatJid);
        if (chatAltJid != null) extras.putString("chat_alt_jid", chatAltJid);
        if (openUuid != null) extras.putString("open_uuid", openUuid);
        if (title != null) extras.putString("title", title);
        Bundle result;
        try {
            result = activity.getContentResolver().call(PROVIDER, "gallery_token", null, extras);
        } catch (Throwable failure) {
            result = null;
        }
        String token = result == null ? null : result.getString("token");
        if (token == null) {
            toast(R.string.media_library_unavailable, "The media library could not be opened");
            return false;
        }
        MAIN.post(() -> {
            try {
                Intent intent = new Intent().setComponent(new ComponentName(BuildConfig.APPLICATION_ID, GALLERY_ALIAS))
                        .putExtra("token", token);
                activity.startActivity(intent);
            } catch (Throwable failure) {
                toast(R.string.media_library_unavailable, "The media library could not be opened");
            }
        });
        return true;
    }

    // ------------------------------------------------------------------ inline presentation

    private void bindRow(FMessageWpp message, ViewGroup row) {
        clearOverlay(row);
        // Every bind issues a new token, even for a message without media, so work started for
        // the row's previous message can never decorate it.
        InlineBinder.Task<ViewGroup> task = BINDER.bind(row, refFor(message));
        if (task == null) return; // refFor counted why
        boolean rowViewOnce = message.isViewOnce();
        STAGES.hit(rowViewOnce ? "row_view_once" : "row_media");
        FMessageWpp.Key key = message.getKey();
        boolean fromMe = key != null && key.isFromMe;
        long rowTimestamp = message.getTimestamp();
        // A message shown before is presented again within this bind, before WhatsApp measures
        // the row: the row keeps its media size (including caption if any) instead of shrinking
        // to the native pill and growing again after the lookup, which moved the list
        // (scroll-to-bottom after sending used the small height). The lookup below still confirms
        // or withdraws it.
        Shown shown = SHOWN.get(task.ref.cacheKey());
        Bitmap cached = shown == null ? null : THUMBNAILS.get(shown.thumbnailKey);
        if (cached != null) attachOverlay(row, cached, shown, message, task.ref, false);
        boolean receivedViewOnce = isReceivedViewOnce(message, key);
        Context context = row.getContext();
        WORKER.execute(() -> {
            if (!BINDER.isCurrent(task)) return;
            // Own media imported before schema 2 may have an unknown view-once flag; settle it once.
            if (fromMe && ORIGIN_CONFIRMED.add(task.ref.scope() + '|' + task.ref.chatJid + '|' + task.ref.messageKey)) {
                confirmOrigin(context, task.ref, rowViewOnce);
            }
            File nativeFile;
            try {
                nativeFile = message.getMediaFile();
            } catch (Throwable ignored) {
                nativeFile = null;
            }
            boolean nativeAvailable = nativeFile != null && nativeFile.isFile() && nativeFile.length() > 0;
            // Copy a received view-once now, while WhatsApp still has it (autoKeep forgets the
            // row's cached answer, so the lookup below sees the new copy).
            if (nativeAvailable && receivedViewOnce) autoKeep(message);
            // Normal media: native first. View-once: the kept copy is shown whenever it exists.
            if (!InlinePresentation.lookUpKeptCopy(rowViewOnce, nativeAvailable)) {
                STAGES.hit("native_shown");
                withdraw(task, row);
                return;
            }
            InlineBinder.Answer answer = BINDER.resolve(task, source(context), System.currentTimeMillis());
            if (answer == null) STAGES.hit(rowViewOnce ? "view_once_not_kept" : "media_not_kept");
            if (!InlinePresentation.presentKeptCopy(rowViewOnce, nativeAvailable, answer != null)
                    || !BINDER.isCurrent(task)) {
                withdraw(task, row);
                return;
            }
            // Normal media: put the kept bytes back where WhatsApp expects them, so its own
            // bubble, viewer and "Media, links and docs" work again; msgstore.db is untouched.
            if (!rowViewOnce && restoreIntoWhatsApp(context, message, nativeFile, task.ref, answer)) {
                withdraw(task, row);
                ConversationItemListener.notifyDataSetChanged();
                return;
            }
            Bitmap bitmap = thumbnail(context, task.ref, answer);
            if (bitmap == null) {
                STAGES.hit("thumbnail_unavailable");
                withdraw(task, row);
                return;
            }
            String liveCaption = answer.caption == null && rowViewOnce ? captionOf(message) : null;
            String caption = InlinePresentation.resolveCaption(answer.caption, liveCaption);
            long timestamp = InlinePresentation.resolveMessageTimestamp(answer.messageTimestamp, rowTimestamp);
            boolean showBadge = InlinePresentation.showViewOnceBadge(rowViewOnce, answer.viewOnce, answer.viewOnceKnown);
            boolean isVideo = answer.isVideo() || message.getMediaType() == 43;
            int deviceKind = rowViewOnce && showDeviceSource
                    ? deviceKindOf(task.ref.messageKey, message) : DeviceSourceText.UNKNOWN;
            Shown next = new Shown(InlineBinder.thumbnailKey(task.ref, answer), answer.uuid,
                    rowViewOnce, isVideo, caption, timestamp, showBadge, deviceKind);
            MAIN.post(() -> {
                if (!BINDER.isCurrent(task)) return;
                // Already presented synchronously with the exact same item & metadata: leave untouched.
                if (next.signature().equals(XposedHelpers.getAdditionalInstanceField(row, TAG_SHOWN))) return;
                clearOverlay(row);
                attachOverlay(row, bitmap, next, message, task.ref, true);
                STAGES.hit(rowViewOnce ? "view_once_presented" : "media_presented");
            });
        });
    }

    /** A failed device lookup only costs the glyph, never the preview. */
    private static int deviceKindOf(String messageKey, FMessageWpp message) {
        try {
            return DeviceSourceText.kindOf(Others.resolveMessageDeviceId(messageKey, message));
        } catch (Throwable failure) {
            STAGES.hit("device_lookup_failed_" + failure.getClass().getSimpleName());
            return DeviceSourceText.UNKNOWN;
        }
    }

    /** What a message last showed, to present it again synchronously on the next bind. */
    private static final class Shown {
        /** Key into {@link #THUMBNAILS}; the bitmap is not held here, so memory stays bounded. */
        final String thumbnailKey;
        final String uuid;
        final boolean viewOnce;
        final boolean isVideo;
        final String caption;
        final long messageTimestamp;
        final boolean viewOnceBadge;
        final int deviceKind;

        Shown(String thumbnailKey, String uuid, boolean viewOnce, boolean isVideo,
              String caption, long messageTimestamp, boolean viewOnceBadge, int deviceKind) {
            this.thumbnailKey = thumbnailKey;
            this.uuid = uuid;
            this.viewOnce = viewOnce;
            this.isVideo = isVideo;
            this.caption = caption;
            this.messageTimestamp = messageTimestamp;
            this.viewOnceBadge = viewOnceBadge;
            this.deviceKind = deviceKind;
        }

        String signature() {
            return uuid + '|' + thumbnailKey + '|' + (isVideo ? 'v' : 'i') + '|'
                    + (viewOnceBadge ? '1' : '0') + '|' + deviceKind + '|' + messageTimestamp + '|'
                    + (caption == null ? "" : caption.hashCode() + ":" + caption.length());
        }
    }

    /** Main thread only; keys are {@link InlineBinder.Ref#cacheKey()} (package + account + message). */
    private static final LruCache<String, Shown> SHOWN = new LruCache<>(256);

    /** The lookup no longer supports what the row shows (deleted, restored natively, …): undo it. */
    private static void withdraw(InlineBinder.Task<ViewGroup> task, ViewGroup row) {
        MAIN.post(() -> {
            SHOWN.remove(task.ref.cacheKey());
            if (BINDER.isCurrent(task) && XposedHelpers.getAdditionalInstanceField(row, TAG_SHOWN) != null) {
                clearOverlay(row);
            }
        });
    }

    /** The scoped identity of an eligible media message, or {@code null} (row stays native). */
    private static InlineBinder.Ref refFor(FMessageWpp message) {
        try {
            if (message == null || !message.isMediaFile()) return null; // text rows: not counted
            FMessageWpp.Key key = message.getKey();
            if (key == null || key.messageID == null) {
                STAGES.hit("ref_no_key");
                return null;
            }
            if (!key.isFromMe && key.remoteJid != null && key.remoteJid.isStatus()) return null;
            if (isReceivedViewOnce(message, key) && !keepViewOnce) {
                STAGES.hit("ref_view_once_disabled");
                return null;
            }
            InlineBinder.Ref ref = refOf(key);
            if (ref == null) STAGES.hit("ref_no_identity");
            return ref;
        } catch (Throwable failure) {
            STAGES.hit("ref_failed_" + failure.getClass().getSimpleName());
            return null;
        }
    }

    private static InlineBinder.Ref refOf(FMessageWpp.Key key) {
        String own = ownJid();
        Context context = Utils.getApplication();
        if (own == null || context == null || key == null) return null;
        String primary = raw(key.remoteJid);
        if (primary == null) return null;
        String alt = key.remoteJid.getPhoneRawString();
        return new InlineBinder.Ref(context.getPackageName(), own, primary,
                alt != null && !alt.equals(primary) ? alt : null, key.messageID, key.isFromMe);
    }

    private static void forget(FMessageWpp.Key key) {
        InlineBinder.Ref ref = refOf(key);
        if (ref != null) BINDER.forget(ref);
    }

    /** The provider as an {@link InlineBinder.Source}; every call states the active account. */
    private static InlineBinder.Source source(Context context) {
        return new InlineBinder.Source() {
            @Override
            public String stateToken() {
                try {
                    Bundle result = context.getContentResolver().call(PROVIDER, "state", null, new Bundle());
                    String state = result == null ? null : result.getString("state");
                    if (state == null) STAGES.hit("library_state_unavailable");
                    return state;
                } catch (Throwable failure) {
                    STAGES.hit("library_unreachable_" + failure.getClass().getSimpleName());
                    return null;
                }
            }

            @Override
            public InlineBinder.Answer lookup(InlineBinder.Ref ref) {
                Bundle extras = new Bundle();
                extras.putString("own_jid", ref.ownJid);
                extras.putString("chat_jid", ref.chatJid);
                if (ref.chatAltJid != null) extras.putString("chat_alt_jid", ref.chatAltJid);
                extras.putStringArray("message_keys", new String[] { ref.messageKey });
                extras.putBooleanArray("from_me", new boolean[] { ref.fromMe });
                try {
                    Bundle result = context.getContentResolver().call(PROVIDER, "lookup", null, extras);
                    String[] uuids = result == null ? null : result.getStringArray("uuids");
                    String[] hashes = result == null ? null : result.getStringArray("sha256");
                    if (uuids == null || hashes == null || uuids.length != 1 || hashes.length != 1) {
                        STAGES.hit("lookup_malformed");
                        return null;
                    }
                    String[] kinds = result.getStringArray("kinds");
                    String[] captions = result.getStringArray("captions");
                    long[] timestamps = result.getLongArray("timestamps");
                    boolean[] viewOnce = result.getBooleanArray("view_once");
                    boolean[] viewOnceKnown = result.getBooleanArray("view_once_known");
                    String kind = kinds != null && kinds.length == 1 ? kinds[0] : null;
                    String caption = captions != null && captions.length == 1 ? captions[0] : null;
                    long timestamp = timestamps != null && timestamps.length == 1 ? timestamps[0] : 0L;
                    boolean vo = viewOnce != null && viewOnce.length == 1 && viewOnce[0];
                    boolean voKnown = viewOnceKnown != null && viewOnceKnown.length == 1 && viewOnceKnown[0];
                    return new InlineBinder.Answer(uuids[0], hashes[0], kind, caption, timestamp, vo, voKnown);
                } catch (Throwable failure) {
                    STAGES.hit("lookup_failed_" + failure.getClass().getSimpleName());
                    return null;
                }
            }
        };
    }

    private static Uri itemUri(InlineBinder.Ref ref, String uuid) {
        return Uri.parse("content://" + AUTHORITY + "/item/" + uuid).buildUpon()
                .appendQueryParameter("account", ref.ownJid).build();
    }

    /**
     * Optional "Restore into WhatsApp" (separate switch, on by default): writes a kept normal
     * copy back to the path WhatsApp records for the message. Rules in {@link WhatsAppRestore}.
     */
    private static boolean restoreIntoWhatsApp(Context context, FMessageWpp message, File recorded,
                                               InlineBinder.Ref ref, InlineBinder.Answer answer) {
        if (!restoreToWhatsApp) return false;
        if (!RESTORE_ATTEMPTED.add(ref.scope() + '|' + ref.chatJid + '|' + ref.messageKey + '|' + answer.sha256)) return false;
        try {
            File target = recorded;
            List<String> roots = mediaRoots(context);
            if (target == null) {
                String stored = com.waenhancer.xposed.core.db.MessageStore.getInstance().getMediaFromID(message.getRowId());
                List<String> candidates = com.waenhancer.library.core.WhatsAppMediaPaths.candidates(stored, roots);
                if (candidates.isEmpty()) return false;
                target = new File(candidates.get(0));
            }
            Uri uri = itemUri(ref, answer.uuid);
            // userCleared: WhatsApp gives no reliable signal for a deliberate "delete media" on
            // this build; the owner chose on by default and can turn it off.
            WhatsAppRestore.Outcome outcome = WhatsAppRestore.restore(true, message.isViewOnce(), false, target, roots,
                    restoreJournal(context),
                    () -> context.getContentResolver().openInputStream(uri));
            if (outcome == WhatsAppRestore.Outcome.RESTORED) {
                toast(R.string.media_library_restored_to_whatsapp, "Restored from the media library");
                return true;
            }
            return false;
        } catch (Throwable failure) {
            XposedBridge.log("[WAEX] MediaLibrary restore into WhatsApp skipped: " + failure.getClass().getSimpleName());
            return false;
        }
    }

    private static final java.util.Set<String> ORIGIN_CONFIRMED =
            java.util.Collections.newSetFromMap(new java.util.concurrent.ConcurrentHashMap<>());

    private static void confirmOrigin(Context context, InlineBinder.Ref ref, boolean viewOnce) {
        Bundle extras = new Bundle();
        extras.putString("own_jid", ref.ownJid);
        extras.putString("chat_jid", ref.chatJid);
        if (ref.chatAltJid != null) extras.putString("chat_alt_jid", ref.chatAltJid);
        extras.putString("message_key", ref.messageKey);
        extras.putBoolean("from_me", ref.fromMe);
        extras.putBoolean("view_once", viewOnce);
        try {
            context.getContentResolver().call(PROVIDER, "confirm_origin", null, extras);
        } catch (Throwable ignored) {
        }
    }

    /** Journal of in-flight restores, in WhatsApp's private files (not the clearable cache). */
    private static File restoreJournal(Context context) {
        return new File(context.getFilesDir(), "waex/restore-journal");
    }

    /** Package + active account + message; used for the per-process attempt sets. */
    private static String lookupKey(FMessageWpp.Key key) {
        Context context = Utils.getApplication();
        return (context == null ? "" : context.getPackageName()) + '|' + ownJid() + '|' + raw(key.remoteJid)
                + '|' + key.messageID + '|' + key.isFromMe;
    }

    static Bitmap thumbnail(Context context, InlineBinder.Ref ref, InlineBinder.Answer answer) {
        return thumbnail(context, ref, answer, null);
    }

    /**
     * Decodes a scaled thumbnail for {@code answer}. When {@code outDurationMs} is provided
     * (length &gt;= 1) and the item is a video decoded via {@link MediaMetadataRetriever}, its
     * duration in milliseconds is written to {@code outDurationMs[0]} in the same pass.
     */
    static Bitmap thumbnail(Context context, InlineBinder.Ref ref, InlineBinder.Answer answer, long[] outDurationMs) {
        String cacheKey = InlineBinder.thumbnailKey(ref, answer);
        Bitmap cached = THUMBNAILS.get(cacheKey);
        if (cached != null && outDurationMs == null) return cached;
        Uri uri = itemUri(ref, answer.uuid);
        Bitmap bitmap = cached;
        try (ParcelFileDescriptor fd = context.getContentResolver().openFileDescriptor(uri, "r")) {
            if (fd == null) return bitmap;
            if (bitmap == null) {
                BitmapFactory.Options bounds = new BitmapFactory.Options();
                bounds.inJustDecodeBounds = true;
                BitmapFactory.decodeFileDescriptor(fd.getFileDescriptor(), null, bounds);
                if (bounds.outWidth > 0) {
                    BitmapFactory.Options options = new BitmapFactory.Options();
                    options.inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, 720);
                    bitmap = BitmapFactory.decodeFileDescriptor(fd.getFileDescriptor(), null, options);
                } else {
                    MediaMetadataRetriever retriever = new MediaMetadataRetriever();
                    try {
                        retriever.setDataSource(fd.getFileDescriptor());
                        if (outDurationMs != null && outDurationMs.length > 0) {
                            String dur = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
                            if (dur != null) {
                                try {
                                    outDurationMs[0] = Math.max(0L, Long.parseLong(dur));
                                } catch (NumberFormatException ignored) {
                                }
                            }
                        }
                        bitmap = retriever.getScaledFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 720, 720);
                    } finally {
                        try {
                            retriever.release();
                        } catch (Throwable ignored) {
                        }
                    }
                }
            } else if (outDurationMs != null && outDurationMs.length > 0) {
                MediaMetadataRetriever retriever = new MediaMetadataRetriever();
                try {
                    retriever.setDataSource(fd.getFileDescriptor());
                    String dur = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
                    if (dur != null) {
                        try {
                            outDurationMs[0] = Math.max(0L, Long.parseLong(dur));
                        } catch (NumberFormatException ignored) {
                        }
                    }
                } finally {
                    try {
                        retriever.release();
                    } catch (Throwable ignored) {
                    }
                }
            }
        } catch (Throwable failure) {
            return bitmap;
        }
        if (bitmap != null && cached == null) {
            // Never more pixels than this image's media bubble shows (center-cropped cover).
            float density = context.getResources().getDisplayMetrics().density;
            int[] box = InlinePresentation.mediaBubbleSize(bitmap.getWidth(), bitmap.getHeight(),
                    Math.round(InlinePresentation.BUBBLE_WIDTH_DP * density), density);
            float scale = box == null ? 1f
                    : InlinePresentation.coverScale(bitmap.getWidth(), bitmap.getHeight(), box[0], box[1]);
            if (scale < 1f) {
                Bitmap scaled = Bitmap.createScaledBitmap(bitmap, Math.max(1, Math.round(bitmap.getWidth() * scale)),
                        Math.max(1, Math.round(bitmap.getHeight() * scale)), true);
                if (scaled != bitmap) bitmap.recycle();
                bitmap = scaled;
            }
            THUMBNAILS.put(cacheKey, bitmap);
        }
        return bitmap;
    }

    static int sampleSize(int width, int height, int target) {
        int sample = 1;
        while (width / (sample * 2) >= target && height / (sample * 2) >= target) sample *= 2;
        return sample;
    }

    /**
     * @param afterLayout {@code true} when the row was already laid out with its native size
     *                    (the asynchronous first presentation), so a size change must keep a list
     *                    that sat at its bottom at the bottom
     */
    private static void attachOverlay(ViewGroup row, Bitmap bitmap, Shown shown, FMessageWpp message,
                                      InlineBinder.Ref ref, boolean afterLayout) {
        InlinePresentation.Host host = InlinePresentation.selectHost(new ViewNode(row), Utils.dipToPixels(72), shown.viewOnce);
        View thumb = host == null ? null : ((ViewNode) host.node).view;
        if (thumb == null) return;
        if (host.kind == InlinePresentation.HostKind.VIEW_ONCE_BODY) {
            // The view-once "1 Photo" pill becomes a media bubble showing the copy, its caption,
            // a discrete view-once indicator and the original message timestamp; a tap opens the
            // copy, never WhatsApp's view-once viewer (which would consume the message).
            if (presentAsMediaBubble(row, thumb, bitmap, shown, message, isBlurred(ref), afterLayout)) {
                redirectClick(row, thumb, ref, shown.uuid, message);
                makeBubbleOpen(row, ref, shown.uuid, message);
                shown(row, ref, shown);
            }
            return;
        }
        if (thumb.getWidth() == 0) return;
        // A tap opens the kept copy, as a tap opens a normal photo; restored on rebind.
        redirectClick(row, thumb, ref, shown.uuid, null);
        shown(row, ref, shown);
        Drawable overlay = new CopyDrawable(row.getResources(), bitmap,
                text(R.string.media_library_badge, "Library copy"));
        overlay.setBounds(0, 0, thumb.getWidth(), thumb.getHeight());
        thumb.getOverlay().add(overlay);
        XposedHelpers.setAdditionalInstanceField(row, TAG_OVERLAY, new Object[] { thumb, overlay });
        // A tap target is only added where the native container is a FrameLayout, so no native
        // layout is changed; long-press still reaches WhatsApp's own selection.
        if (thumb.getParent() instanceof FrameLayout) {
            FrameLayout parent = (FrameLayout) thumb.getParent();
            TextView chip = new TextView(row.getContext());
            chip.setTag(TAG_CHIP);
            chip.setText("▶");
            chip.setTextColor(Color.WHITE);
            chip.setGravity(Gravity.CENTER);
            chip.setContentDescription(text(R.string.media_library_open, "Open media library"));
            int size = Utils.dipToPixels(44);
            FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(size, size, Gravity.CENTER);
            chip.setOnClickListener(v -> openGalleryForRow(row, ref, shown.uuid, null));
            chip.setOnLongClickListener(v -> row.performLongClick());
            parent.addView(chip, params);
        }
    }

    private static void shown(ViewGroup row, InlineBinder.Ref ref, Shown shown) {
        XposedHelpers.setAdditionalInstanceField(row, TAG_SHOWN, shown.signature());
        if (ref != null) SHOWN.put(ref.cacheKey(), shown);
    }

    /**
     * Turns a view-once body into a media-sized bubble: the body gets a media width
     * ({@link InlinePresentation#mediaBubbleSize}), its native children are hidden, and a tagged
     * substitute container renders the rounded media, optional view-once badge, optional video
     * play indicator, preserved caption (below the media), and original message timestamp +
     * native delivery/read ticks. Everything changed is recorded in {@link BubbleState} and undone
     * by {@link #clearOverlay} on the next bind.
     */
    private static boolean presentAsMediaBubble(ViewGroup row, View body, Bitmap bitmap, Shown shown,
                                                FMessageWpp message, boolean blurred, boolean afterLayout) {
        if (!(body instanceof ViewGroup)) return false;
        ViewGroup.LayoutParams params = body.getLayoutParams();
        if (params == null) return false;
        ViewGroup group = (ViewGroup) body;
        Context context = row.getContext();
        float density = row.getResources().getDisplayMetrics().density;
        int rowWidth = row.getWidth() > 0 ? row.getWidth() : row.getResources().getDisplayMetrics().widthPixels;
        int[] size = InlinePresentation.mediaBubbleSize(bitmap.getWidth(), bitmap.getHeight(), rowWidth * 3 / 4, density);
        if (size == null) return false;

        boolean hasCaption = shown.caption != null && !shown.caption.isEmpty();
        int primaryColor = readNativePrimaryTextColor(group, row);
        int secondaryColor = readNativeDateTextColor(group, row, primaryColor);
        String timeText = formatMessageTime(context, shown.messageTimestamp, group, row);
        FMessageWpp.Key key = message.getKey();
        Drawable statusDrawable = key != null && key.isFromMe ? copyNativeStatusDrawable(group, row) : null;
        ViewOnceMetaLine meta = new ViewOnceMetaLine(context, timeText, shown.deviceKind,
                HideSeenView.receiptSent(message), statusDrawable);
        // The size above comes from the photo, so blurring never moves the list.
        if (blurred) {
            bitmap = ViewOnceBlur.blurred(shown.thumbnailKey, bitmap);
            STAGES.hit("view_once_blurred");
        }
        if (shown.viewOnceBadge) STAGES.hit("view_once_badge_shown");
        STAGES.hit(hasCaption ? "view_once_presented_with_caption" : "view_once_presented_no_caption");
        STAGES.hit(timeText.isEmpty() ? "view_once_timestamp_missing" : "view_once_timestamp_shown");

        android.widget.LinearLayout bubbleRoot = new android.widget.LinearLayout(context);
        bubbleRoot.setTag(TAG_BUBBLE_ROOT);
        bubbleRoot.setOrientation(android.widget.LinearLayout.VERTICAL);

        ViewOnceMediaView mediaView = new ViewOnceMediaView(
                context,
                bitmap,
                Utils.dipToPixels(8),
                shown.viewOnceBadge,
                shown.isVideo,
                hasCaption || meta.isEmpty() ? null : meta);
        // The hidden native footer no longer speaks for the message.
        mediaView.setContentDescription(meta.description.isEmpty() ? mediaView.kindLabel
                : mediaView.kindLabel + ", " + meta.description);
        bubbleRoot.addView(mediaView, new android.widget.LinearLayout.LayoutParams(size[0], size[1]));

        if (hasCaption) {
            TextView captionView = new TextView(context);
            captionView.setText(shown.caption);
            captionView.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 15f);
            captionView.setTextColor(primaryColor);
            captionView.setLineSpacing(Utils.dipToPixels(2), 1.0f);
            int padH = Utils.dipToPixels(8);
            captionView.setPaddingRelative(padH, Utils.dipToPixels(6), padH, Utils.dipToPixels(2));
            bubbleRoot.addView(captionView, new android.widget.LinearLayout.LayoutParams(
                    size[0], ViewGroup.LayoutParams.WRAP_CONTENT));

            if (!meta.isEmpty()) {
                MetaStripView metaStrip = new MetaStripView(context, meta, secondaryColor, captionView);
                bubbleRoot.addView(metaStrip, new android.widget.LinearLayout.LayoutParams(
                        size[0], ViewGroup.LayoutParams.WRAP_CONTENT));
            }
        }

        int appliedHeight = hasCaption ? ViewGroup.LayoutParams.WRAP_CONTENT : size[1];
        BubbleState state = new BubbleState(group, params.width, params.height, size[0], appliedHeight,
                group.getPaddingLeft(), group.getPaddingTop(), group.getPaddingRight(), group.getPaddingBottom(),
                bubbleRoot);

        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            int vis = child.getVisibility();
            if (vis == View.GONE) continue;
            child.setVisibility(View.GONE);
            state.hidden.add(child);
            state.hiddenVisibility.add(vis);
        }

        // The row grows after WhatsApp already laid out (and possibly scrolled to the bottom of)
        // the list with the pill's height; a list that sat at its bottom stays there.
        AbsListView list = afterLayout ? listOf(row) : null;
        int oldHeight = body.getHeight();
        int newHeight = size[1];
        if (hasCaption && list != null && oldHeight > 0) {
            bubbleRoot.measure(
                    View.MeasureSpec.makeMeasureSpec(size[0], View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            newHeight = Math.max(size[1], bubbleRoot.getMeasuredHeight());
        }
        if (list != null && oldHeight > 0 && newHeight > oldHeight && !list.canScrollVertically(1)) {
            int growth = newHeight - oldHeight;
            list.getViewTreeObserver().addOnGlobalLayoutListener(new android.view.ViewTreeObserver.OnGlobalLayoutListener() {
                @Override
                public void onGlobalLayout() {
                    list.getViewTreeObserver().removeOnGlobalLayoutListener(this);
                    if (list.canScrollVertically(1)) list.scrollListBy(growth);
                }
            });
        }

        group.setPadding(0, 0, 0, 0);
        params.width = size[0];
        params.height = appliedHeight;
        group.setLayoutParams(params);
        group.addView(bubbleRoot, new ViewGroup.LayoutParams(size[0], appliedHeight));
        XposedHelpers.setAdditionalInstanceField(row, TAG_BUBBLE, state);
        return true;
    }

    private static AbsListView listOf(View row) {
        for (android.view.ViewParent parent = row.getParent(); parent instanceof View; parent = parent.getParent()) {
            if (parent instanceof AbsListView) return (AbsListView) parent;
        }
        return null;
    }

    /** What {@link #presentAsMediaBubble} changed on a view-once body. */
    private static final class BubbleState {
        final ViewGroup body;
        final int width, height, appliedWidth, appliedHeight;
        final int padLeft, padTop, padRight, padBottom;
        final View bubbleRoot;
        final List<View> hidden = new ArrayList<>();
        final List<Integer> hiddenVisibility = new ArrayList<>();

        BubbleState(ViewGroup body, int width, int height, int appliedWidth, int appliedHeight,
                    int padLeft, int padTop, int padRight, int padBottom, View bubbleRoot) {
            this.body = body;
            this.width = width;
            this.height = height;
            this.appliedWidth = appliedWidth;
            this.appliedHeight = appliedHeight;
            this.padLeft = padLeft;
            this.padTop = padTop;
            this.padRight = padRight;
            this.padBottom = padBottom;
            this.bubbleRoot = bubbleRoot;
        }

        /**
         * Undo, but only what is still as this module left it: when WhatsApp's own bind has
         * already set a child's visibility or the body's size, its value wins.
         */
        void restore() {
            body.removeView(bubbleRoot);
            for (int i = 0; i < hidden.size(); i++) {
                View child = hidden.get(i);
                if (child.getVisibility() == View.GONE) child.setVisibility(hiddenVisibility.get(i));
            }
            if (body.getPaddingLeft() == 0 && body.getPaddingTop() == 0
                    && body.getPaddingRight() == 0 && body.getPaddingBottom() == 0) {
                body.setPadding(padLeft, padTop, padRight, padBottom);
            }
            ViewGroup.LayoutParams params = body.getLayoutParams();
            if (params != null && params.width == appliedWidth && params.height == appliedHeight) {
                params.width = width;
                params.height = height;
                body.setLayoutParams(params);
            }
        }
    }

    /**
     * On a row that shows a kept copy, a tap opens the copy: for normal media whose file is gone,
     * and for every view-once row with a copy (instead of WhatsApp's view-once viewer, which would
     * consume the message, or its "Photo expired" dialog). The original listener is saved and put
     * back when the row is rebound; if it cannot be read, nothing is replaced.
     */
    private static void redirectClick(ViewGroup row, View host, InlineBinder.Ref ref, String uuid,
                                      FMessageWpp viewOnce) {
        View clickable = host;
        while (clickable != null && clickable != row && !clickable.hasOnClickListeners()) {
            clickable = clickable.getParent() instanceof View ? (View) clickable.getParent() : null;
        }
        if (clickable == null || clickable == row) return;
        Object original;
        try {
            Object info = XposedHelpers.callMethod(clickable, "getListenerInfo");
            original = XposedHelpers.getObjectField(info, "mOnClickListener");
        } catch (Throwable unreadable) {
            return;
        }
        if (!(original instanceof View.OnClickListener)) return;
        View target = clickable;
        target.setOnClickListener(v -> openGalleryForRow(row, ref, uuid, viewOnce));
        XposedHelpers.setAdditionalInstanceField(row, TAG_CLICK, new Object[] { target, original });
    }

    /**
     * The substitute bubble opens the copy by itself. {@link #redirectClick} alone is not enough:
     * WhatsApp's view-once body does not always have a click listener to replace, and the bubble
     * was then dead to taps. The listener leaves with the bubble in {@link BubbleState#restore}.
     */
    private static void makeBubbleOpen(ViewGroup row, InlineBinder.Ref ref, String uuid, FMessageWpp viewOnce) {
        Object state = XposedHelpers.getAdditionalInstanceField(row, TAG_BUBBLE);
        if (!(state instanceof BubbleState)) return;
        View bubble = ((BubbleState) state).bubbleRoot;
        bubble.setOnClickListener(v -> {
            STAGES.hit("view_once_bubble_tapped");
            openGalleryForRow(row, ref, uuid, viewOnce);
        });
        // The bubble now receives the touch, so a long press is handed to WhatsApp's own selection.
        bubble.setOnLongClickListener(v -> {
            for (android.view.ViewParent up = v.getParent(); up instanceof View; up = up.getParent()) {
                if (((View) up).isLongClickable()) return ((View) up).performLongClick();
                if (up == row) break;
            }
            return row.performLongClick();
        });
    }

    /**
     * Opens the library item of a row in the chat the row's message belongs to. The chat comes
     * from the message key captured at bind time, never from the "current conversation", which on
     * tablets and after onNewIntent can name another chat.
     *
     * @param viewOnce the row's message when it is view-once, so that opening it can be reported
     */
    private static void openGalleryForRow(View row, InlineBinder.Ref ref, String uuid, FMessageWpp viewOnce) {
        if (ref == null || ref.chatJid == null || ref.chatJid.isEmpty()) return;
        Context context = row.getContext();
        while (!(context instanceof Activity) && context instanceof android.content.ContextWrapper) {
            Context base = ((android.content.ContextWrapper) context).getBaseContext();
            if (base == context) break;
            context = base;
        }
        Activity activity = context instanceof Activity ? (Activity) context : WppCore.getCurrentConversation();
        if (activity == null) return;
        WORKER.execute(() -> {
            String title = null;
            try {
                title = WppCore.getContactName(new FMessageWpp.UserJid(ref.chatJid));
            } catch (Throwable ignored) {
            }
            String alt = ref.chatAltJid != null && !ref.chatAltJid.equals(ref.chatJid) ? ref.chatAltJid : null;
            if (openGallery(activity, ref.chatJid, alt, title, uuid) && viewOnce != null) {
                SeenTick.onViewOnceCopyOpened(viewOnce);
            }
        });
    }

    private static void clearOverlay(ViewGroup row) {
        XposedHelpers.removeAdditionalInstanceField(row, TAG_SHOWN);
        Object bubble = XposedHelpers.removeAdditionalInstanceField(row, TAG_BUBBLE);
        if (bubble instanceof BubbleState) ((BubbleState) bubble).restore();
        Object click = XposedHelpers.removeAdditionalInstanceField(row, TAG_CLICK);
        if (click instanceof Object[]) {
            Object[] pair = (Object[]) click;
            ((View) pair[0]).setOnClickListener((View.OnClickListener) pair[1]);
        }
        Object state = XposedHelpers.removeAdditionalInstanceField(row, TAG_OVERLAY);
        if (state instanceof Object[]) {
            Object[] pair = (Object[]) state;
            View thumb = (View) pair[0];
            thumb.getOverlay().remove((Drawable) pair[1]);
            if (thumb.getParent() instanceof ViewGroup) {
                ViewGroup parent = (ViewGroup) thumb.getParent();
                for (int i = parent.getChildCount() - 1; i >= 0; i--) {
                    if (TAG_CHIP.equals(parent.getChildAt(i).getTag())) parent.removeViewAt(i);
                }
            }
        }
    }

    /** Adapts a live view tree to the pure selector. */
    private static final class ViewNode implements InlinePresentation.Node {
        final View view;

        ViewNode(View view) {
            this.view = view;
        }

        @Override
        public String idName() {
            int id = view.getId();
            if (id == View.NO_ID) return null;
            try {
                return view.getResources().getResourceEntryName(id);
            } catch (Throwable ignored) {
                return null;
            }
        }

        @Override
        public boolean isImageView() {
            return view instanceof ImageView;
        }

        @Override
        public boolean isVisible() {
            return view.getVisibility() == View.VISIBLE;
        }

        @Override
        public int width() {
            return view.getWidth();
        }

        @Override
        public int height() {
            return view.getHeight();
        }

        @Override
        public List<ViewNode> children() {
            if (!(view instanceof ViewGroup)) return null;
            ViewGroup group = (ViewGroup) view;
            List<ViewNode> result = new ArrayList<>(group.getChildCount());
            for (int i = 0; i < group.getChildCount(); i++) result.add(new ViewNode(group.getChildAt(i)));
            return result;
        }
    }

    /** Center-cropped copy with a small "Library copy" label, drawn inside the thumbnail bounds. */
    private static final class CopyDrawable extends BitmapDrawable {
        private final String label;
        private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pill = new Paint(Paint.ANTI_ALIAS_FLAG);

        CopyDrawable(android.content.res.Resources resources, Bitmap bitmap, String label) {
            super(resources, bitmap);
            this.label = label;
            text.setColor(Color.WHITE);
            text.setTextSize(Utils.dipToPixels(11));
            pill.setColor(0xB0000000);
        }

        @Override
        public void draw(@NonNull Canvas canvas) {
            Bitmap bitmap = getBitmap();
            android.graphics.Rect bounds = getBounds();
            if (bitmap == null || bounds.isEmpty()) return;
            float scale = Math.max(bounds.width() / (float) bitmap.getWidth(), bounds.height() / (float) bitmap.getHeight());
            float w = bitmap.getWidth() * scale;
            float h = bitmap.getHeight() * scale;
            canvas.save();
            canvas.clipRect(bounds);
            canvas.drawBitmap(bitmap, null, new RectF(bounds.centerX() - w / 2, bounds.centerY() - h / 2,
                    bounds.centerX() + w / 2, bounds.centerY() + h / 2), getPaint());
            float pad = Utils.dipToPixels(6);
            float width = text.measureText(label) + pad * 2;
            float height = text.getTextSize() + pad * 1.4f;
            RectF badge = new RectF(bounds.left + pad, bounds.bottom - pad - height, bounds.left + pad + width,
                    bounds.bottom - pad);
            canvas.drawRoundRect(badge, height / 2, height / 2, pill);
            canvas.drawText(label, badge.left + pad, badge.bottom - pad * 0.9f, text);
            canvas.restore();
        }
    }

    /**
     * Custom media view for view-once substitute bubbles (not an ImageView/TextView, so Liquid
     * Glass's view-once text/icon tinting never recolors the photo, badge or overlaid timestamp).
     * Draws center-cropped rounded media, optional top-start view-once "1" badge, a photo/video
     * label next to it (a blurred preview does not tell which one it is), optional center
     * video play indicator, and (when there is no caption) a bottom scrim + original timestamp and
     * native delivery/read ticks.
     */
    private static final class ViewOnceMediaView extends View {
        private final Bitmap bitmap;
        private final float radius;
        private final boolean showViewOnceBadge;
        private final boolean isVideo;
        private final ViewOnceMetaLine meta;
        private final Drawable viewOnceIcon;
        final String kindLabel;
        private final Drawable kindIcon;
        private final Paint kindPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint bitmapPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Paint scrimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint badgeBgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint badgeStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint glyphPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint glyphStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Matrix matrix = new android.graphics.Matrix();
        private final RectF rect = new RectF();
        private final android.graphics.Path clipPath = new android.graphics.Path();
        private final android.graphics.Path playTriangle = new android.graphics.Path();

        ViewOnceMediaView(Context context, Bitmap bitmap, float radius, boolean showViewOnceBadge,
                          boolean isVideo, ViewOnceMetaLine meta) {
            super(context);
            this.bitmap = bitmap;
            this.radius = radius;
            this.showViewOnceBadge = showViewOnceBadge;
            this.isVideo = isVideo;
            this.meta = meta;
            this.viewOnceIcon = showViewOnceBadge ? loadViewOnceIcon(context) : null;
            this.kindLabel = isVideo ? text(R.string.media_library_video, "Video")
                    : text(R.string.media_library_photo, "Photo");
            this.kindIcon = DesignUtils.getDrawable(isVideo ? R.drawable.ic_meta_video : R.drawable.ic_meta_photo);
            kindPaint.setColor(Color.WHITE);
            kindPaint.setTextSize(android.util.TypedValue.applyDimension(
                    android.util.TypedValue.COMPLEX_UNIT_SP, 12f, context.getResources().getDisplayMetrics()));
            bitmapPaint.setShader(new android.graphics.BitmapShader(bitmap, android.graphics.Shader.TileMode.CLAMP,
                    android.graphics.Shader.TileMode.CLAMP));
            badgeBgPaint.setColor(0x8A000000);
            badgeStrokePaint.setStyle(Paint.Style.STROKE);
            badgeStrokePaint.setColor(0x3DFFFFFF);
            badgeStrokePaint.setStrokeWidth(Math.max(1f, Utils.dipToPixels(1) * 0.75f));
            glyphPaint.setColor(Color.WHITE);
            glyphPaint.setTextAlign(Paint.Align.CENTER);
            glyphPaint.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            glyphPaint.setTextSize(Utils.dipToPixels(11));
            glyphStrokePaint.setStyle(Paint.Style.STROKE);
            glyphStrokePaint.setColor(Color.WHITE);
            glyphStrokePaint.setStrokeWidth(Math.max(1.5f, Utils.dipToPixels(1) * 1.35f));
            glyphStrokePaint.setStrokeCap(Paint.Cap.ROUND);
            if (meta != null) {
                meta.paint.setColor(Color.WHITE);
                meta.paint.setShadowLayer(Utils.dipToPixels(2), 0f, Utils.dipToPixels(1) * 0.5f, 0x99000000);
            }
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            if (w <= 0 || h <= 0) return;
            float scale = Math.max(w / (float) bitmap.getWidth(), h / (float) bitmap.getHeight());
            matrix.setScale(scale, scale);
            matrix.postTranslate((w - bitmap.getWidth() * scale) / 2f, (h - bitmap.getHeight() * scale) / 2f);
            bitmapPaint.getShader().setLocalMatrix(matrix);
            rect.set(0f, 0f, w, h);
            clipPath.reset();
            clipPath.addRoundRect(rect, radius, radius, android.graphics.Path.Direction.CW);
            float scrimTop = Math.max(0f, h - Utils.dipToPixels(40));
            scrimPaint.setShader(new android.graphics.LinearGradient(
                    0f, scrimTop, 0f, h, 0x00000000, 0x80000000, android.graphics.Shader.TileMode.CLAMP));
        }

        @Override
        protected void onDraw(@NonNull Canvas canvas) {
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;
            canvas.save();
            canvas.clipPath(clipPath);
            canvas.drawRoundRect(rect, radius, radius, bitmapPaint);

            if (meta != null) {
                float scrimTop = Math.max(0f, h - Utils.dipToPixels(40));
                canvas.drawRect(0f, scrimTop, w, h, scrimPaint);
            }

            if (isVideo) drawPlayButton(canvas, w / 2f, h / 2f);
            if (showViewOnceBadge) drawViewOnceBadge(canvas, w);
            drawKindLabel(canvas, w);
            if (meta != null) {
                meta.draw(canvas, w, h - Utils.dipToPixels(6), Utils.dipToPixels(8),
                        getLayoutDirection() == LAYOUT_DIRECTION_RTL);
            }
            canvas.restore();
        }

        private void drawPlayButton(Canvas canvas, float cx, float cy) {
            float r = Utils.dipToPixels(22);
            canvas.drawCircle(cx, cy, r, badgeBgPaint);
            canvas.drawCircle(cx, cy, r, badgeStrokePaint);
            float tri = Utils.dipToPixels(8);
            playTriangle.reset();
            playTriangle.moveTo(cx - tri * 0.45f, cy - tri);
            playTriangle.lineTo(cx - tri * 0.45f, cy + tri);
            playTriangle.lineTo(cx + tri * 0.95f, cy);
            playTriangle.close();
            canvas.drawPath(playTriangle, glyphPaint);
        }

        /** A pill as high as the view-once badge, right after it (or in its place without one). */
        private void drawKindLabel(Canvas canvas, int w) {
            float margin = Utils.dipToPixels(8), height = Utils.dipToPixels(24), pad = Utils.dipToPixels(8);
            float icon = kindIcon == null ? 0f : Utils.dipToPixels(14);
            float gap = kindIcon == null ? 0f : Utils.dipToPixels(4);
            float start = margin + (showViewOnceBadge ? height + Utils.dipToPixels(4) : 0f);
            float textWidth = kindPaint.measureText(kindLabel);
            boolean labelled = start + pad * 2 + icon + gap + textWidth <= w - margin;
            if (!labelled && kindIcon == null) return;
            float width = pad * 2 + icon + (labelled ? gap + textWidth : 0f);
            boolean rtl = getLayoutDirection() == LAYOUT_DIRECTION_RTL;
            float left = rtl ? w - start - width : start;
            RectF pill = new RectF(left, margin, left + width, margin + height);
            canvas.drawRoundRect(pill, height / 2f, height / 2f, badgeBgPaint);
            float inset = badgeStrokePaint.getStrokeWidth() / 2f;
            pill.inset(inset, inset);
            canvas.drawRoundRect(pill, height / 2f, height / 2f, badgeStrokePaint);
            float centre = margin + height / 2f;
            if (kindIcon != null) {
                int iconLeft = Math.round(rtl ? left + width - pad - icon : left + pad);
                int iconTop = Math.round(centre - icon / 2f);
                kindIcon.setTint(Color.WHITE);
                kindIcon.setBounds(iconLeft, iconTop, iconLeft + Math.round(icon), iconTop + Math.round(icon));
                kindIcon.draw(canvas);
            }
            if (!labelled) return;
            Paint.FontMetrics fm = kindPaint.getFontMetrics();
            canvas.drawText(kindLabel, rtl ? left + pad : left + pad + icon + gap,
                    centre - (fm.ascent + fm.descent) / 2f, kindPaint);
        }

        private void drawViewOnceBadge(Canvas canvas, int w) {
            float margin = Utils.dipToPixels(8);
            float diameter = Utils.dipToPixels(24);
            float r = diameter / 2f;
            boolean rtl = getLayoutDirection() == LAYOUT_DIRECTION_RTL;
            float cx = rtl ? w - margin - r : margin + r;
            float cy = margin + r;
            canvas.drawCircle(cx, cy, r, badgeBgPaint);
            canvas.drawCircle(cx, cy, r - badgeStrokePaint.getStrokeWidth() / 2f, badgeStrokePaint);
            if (viewOnceIcon != null) {
                int iconSize = Utils.dipToPixels(15);
                int left = Math.round(cx - iconSize / 2f);
                int top = Math.round(cy - iconSize / 2f);
                viewOnceIcon.setBounds(left, top, left + iconSize, top + iconSize);
                viewOnceIcon.draw(canvas);
                return;
            }
            // Fallback vector glyph matching WhatsApp's circular "1" (half solid + half dashed ring).
            float ringR = Utils.dipToPixels(7);
            RectF oval = new RectF(cx - ringR, cy - ringR, cx + ringR, cy + ringR);
            canvas.drawArc(oval, -90f, 180f, false, glyphStrokePaint);
            for (int deg = 105; deg <= 245; deg += 35) {
                canvas.drawArc(oval, deg, 16f, false, glyphStrokePaint);
            }
            Paint.FontMetrics fm = glyphPaint.getFontMetrics();
            float baseline = cy - (fm.ascent + fm.descent) / 2f;
            canvas.drawText("1", cx, baseline, glyphPaint);
        }
    }

    /**
     * Compact footer strip for captioned view-once bubbles (not an ImageView/TextView, so native
     * status tick tints are preserved and timestamp color tracks the caption TextView dynamically,
     * including under Liquid Glass).
     */
    private static final class MetaStripView extends View {
        private final ViewOnceMetaLine meta;
        private final int fallbackColor;
        private final TextView colorSource;

        MetaStripView(Context context, ViewOnceMetaLine meta, int fallbackColor, TextView colorSource) {
            super(context);
            this.meta = meta;
            this.fallbackColor = fallbackColor;
            this.colorSource = colorSource;
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            setMeasuredDimension(View.MeasureSpec.getSize(widthMeasureSpec),
                    resolveSize(meta.height() + Utils.dipToPixels(6), heightMeasureSpec));
        }

        @Override
        protected void onDraw(@NonNull Canvas canvas) {
            if (getWidth() <= 0 || getHeight() <= 0) return;
            meta.paint.setColor(colorSource != null
                    ? ((colorSource.getCurrentTextColor() & 0x00FFFFFF) | 0xB8000000)
                    : fallbackColor);
            meta.draw(canvas, getWidth(), getHeight() - Utils.dipToPixels(4), Utils.dipToPixels(8),
                    getLayoutDirection() == LAYOUT_DIRECTION_RTL);
        }
    }

    // ------------------------------------------------------------------ helpers

    /**
     * Reads a message's caption from FMessageWpp first, falling back to WhatsApp's read-only
     * message table by row ID when the reflective accessor returns empty/null. Never logs content.
     */
    private static String captionOf(FMessageWpp message) {
        if (message == null) return null;
        String caption = null;
        try {
            caption = message.getMessageStr();
        } catch (Throwable ignored) {
        }
        if (caption != null && !caption.isEmpty()) {
            STAGES.hit("caption_from_fmessage");
            return ImportRequest.clampCaption(caption);
        }
        try {
            long rowId = message.getRowId();
            if (rowId > 0) {
                caption = com.waenhancer.xposed.core.db.MessageStore.getInstance().getCurrentMessageByID(rowId);
                if (caption != null && !caption.isEmpty()) {
                    STAGES.hit("caption_from_db");
                    return ImportRequest.clampCaption(caption);
                }
            }
        } catch (Throwable ignored) {
        }
        STAGES.hit("caption_absent");
        return null;
    }

    private static Drawable loadViewOnceIcon(Context context) {
        try {
            int iconId = Utils.getID("ic_viewonce", "drawable");
            if (iconId <= 0) return null;
            Drawable drawable = context.getDrawable(iconId);
            if (drawable == null) return null;
            drawable = drawable.mutate();
            drawable.setTint(Color.WHITE);
            return drawable;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static String formatMessageTime(Context context, long timestampMs, ViewGroup body, ViewGroup row) {
        if (timestampMs > 0L) {
            try {
                String custom = CustomTime.formatOrNull(Utils.xprefs, timestampMs);
                if (custom != null) return custom;
                return android.text.format.DateFormat.getTimeFormat(context).format(new java.util.Date(timestampMs));
            } catch (Throwable ignored) {
            }
        }
        TextView nativeDate = findTextViewByName(body, "date");
        if (nativeDate == null) nativeDate = findTextViewByName(row, "date");
        if (nativeDate != null && nativeDate.getText() != null) {
            String text = nativeDate.getText().toString().trim();
            if (!text.isEmpty()) return text;
        }
        return "";
    }

    private static int readNativePrimaryTextColor(ViewGroup body, ViewGroup row) {
        TextView label = findTextViewByName(body, "view_once_media_type_large");
        if (label == null) label = findTextViewByName(body, "view_once_media_type_small");
        if (label == null) label = findTextViewByName(body, "view_once_media_type");
        if (label != null) return (label.getCurrentTextColor() & 0x00FFFFFF) | 0xFF000000;
        boolean night = (row.getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        return night ? 0xFFE9EDEF : 0xFF111B21;
    }

    private static int readNativeDateTextColor(ViewGroup body, ViewGroup row, int primaryFallback) {
        TextView date = findTextViewByName(body, "date");
        if (date == null) date = findTextViewByName(row, "date");
        if (date != null) return date.getCurrentTextColor();
        return (primaryFallback & 0x00FFFFFF) | 0xB8000000;
    }

    private static Drawable copyNativeStatusDrawable(ViewGroup body, ViewGroup row) {
        ImageView status = findImageViewByName(body, "status");
        if (status == null) status = findImageViewByName(row, "status");
        if (status == null || status.getVisibility() != View.VISIBLE) return null;
        Drawable src = status.getDrawable();
        if (src == null) return null;
        try {
            Drawable.ConstantState cs = src.getConstantState();
            Drawable copy = cs != null ? cs.newDrawable(status.getResources()).mutate() : src;
            if (status.getImageTintList() != null) copy.setTintList(status.getImageTintList());
            if (status.getColorFilter() != null) copy.setColorFilter(status.getColorFilter());
            return copy;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static TextView findTextViewByName(View root, String entryName) {
        View found = findViewByName(root, entryName, 0);
        return found instanceof TextView ? (TextView) found : null;
    }

    private static ImageView findImageViewByName(View root, String entryName) {
        View found = findViewByName(root, entryName, 0);
        return found instanceof ImageView ? (ImageView) found : null;
    }

    private static View findViewByName(View view, String entryName, int depth) {
        if (view == null || depth > 10) return null;
        int id = view.getId();
        if (id != View.NO_ID) {
            try {
                if (entryName.equals(view.getResources().getResourceEntryName(id))) return view;
            } catch (Throwable ignored) {
            }
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View found = findViewByName(group.getChildAt(i), entryName, depth + 1);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static Bundle identity(FMessageWpp.Key key, String own) {
        Bundle extras = new Bundle();
        extras.putString("own_jid", own);
        String primary = raw(key.remoteJid);
        extras.putString("chat_jid", primary);
        String alt = key.remoteJid == null ? null : key.remoteJid.getPhoneRawString();
        if (alt != null && !alt.equals(primary)) extras.putString("chat_alt_jid", alt);
        extras.putString("message_key", key.messageID);
        extras.putBoolean("from_me", key.isFromMe);
        return extras;
    }

    private static String raw(FMessageWpp.UserJid jid) {
        if (jid == null) return null;
        String user = jid.getUserRawString();
        return user != null ? user : jid.getPhoneRawString();
    }

    /** The phone JID of this WhatsApp installation's account; {@code null} fails closed. */
    static String ownJid() {
        try {
            FMessageWpp.UserJid me = WppCore.getMyUserJid();
            if (me == null) return null;
            String phone = me.getPhoneRawString();
            return phone != null ? phone : me.getUserRawString();
        } catch (Throwable ignored) {
            return null;
        }
    }

    static String text(int id, String fallback) {
        return FeatureLoader.getModuleString(Utils.getApplication(), id, fallback);
    }

    private static void toast(int id, String fallback) {
        Utils.showToast(text(id, fallback), Toast.LENGTH_LONG);
    }

    @NonNull
    @Override
    public String getPluginName() {
        return "Media Library";
    }
}
