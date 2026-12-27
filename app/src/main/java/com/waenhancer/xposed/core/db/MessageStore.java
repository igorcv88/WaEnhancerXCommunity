package com.waenhancer.xposed.core.db;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.waenhancer.xposed.utils.Utils;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

import de.robv.android.xposed.XposedBridge;

public class MessageStore {

    private static MessageStore mInstance;
    private static final ExecutorService writeExecutor = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "WaEnhancer-MessageStoreWrite");
        thread.setDaemon(true);
        return thread;
    });

    private SQLiteDatabase sqLiteDatabase;
    private final String databasePath;
    private final Map<Long, String> originalKeyCache = Collections.synchronizedMap(new LinkedHashMap<Long, String>(100, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, String> eldest) {
            return size() > 500;
        }
    });

    private MessageStore(File dbFile) {
        databasePath = dbFile.getAbsolutePath();
        if (!dbFile.exists()) return;
        try {
            sqLiteDatabase = SQLiteDatabase.openDatabase(dbFile.getAbsolutePath(), null,
                    SQLiteDatabase.OPEN_READWRITE | SQLiteDatabase.NO_LOCALIZED_COLLATORS);
        } catch (Exception e) {
            XposedBridge.log("Failed to open msgstore.db as read-write, falling back to read-only: " + e.getMessage());
            try {
                sqLiteDatabase = SQLiteDatabase.openDatabase(dbFile.getAbsolutePath(), null,
                        SQLiteDatabase.OPEN_READONLY | SQLiteDatabase.NO_LOCALIZED_COLLATORS);
            } catch (Exception ex) {
                XposedBridge.log("Failed to open msgstore.db even as read-only: " + ex.getMessage());
            }
        }
    }

    private static File getActiveDatabaseFile() {
        return new File(Utils.getAccountDataDir(), "databases/msgstore.db");
    }

    private void closeDatabase() {
        SQLiteDatabase db = sqLiteDatabase;
        sqLiteDatabase = null;
        if (db != null) {
            try {
                db.close();
            } catch (Exception ignored) {
            }
        }
    }

    public static synchronized MessageStore getInstance() {
        File activeDbFile = getActiveDatabaseFile();
        String activePath = activeDbFile.getAbsolutePath();
        boolean databaseUnavailable = mInstance == null
                || mInstance.sqLiteDatabase == null
                || !mInstance.sqLiteDatabase.isOpen();
        boolean accountChanged = mInstance != null && !activePath.equals(mInstance.databasePath);

        if (databaseUnavailable || accountChanged) {
            MessageStore previous = mInstance;
            mInstance = new MessageStore(activeDbFile);
            if (previous != null && previous != mInstance) {
                previous.closeDatabase();
            }
        }
        return mInstance;
    }

    public String getMessageById(long id) {
        if (sqLiteDatabase == null) return "";
        String message = "";
        Cursor cursor = null;
        try {
            String[] columns = new String[]{"c0content"};
            String selection = "docid=?";
            String[] selectionArgs = new String[]{String.valueOf(id)};

            cursor = sqLiteDatabase.query("message_ftsv2_content", columns, selection, selectionArgs,
                    null, null, null);
            if (cursor.moveToFirst()) {
                message = cursor.getString(cursor.getColumnIndexOrThrow("c0content"));
            }
        } catch (Exception e) {
            XposedBridge.log(e);
        } finally {
            if (cursor != null) cursor.close();
        }
        return message;
    }

    public String getCurrentMessageByKey(String message_key) {
        if (sqLiteDatabase == null) return "";
        String[] columns = new String[]{"text_data"};
        String selection = "key_id=?";
        String[] selectionArgs = new String[]{message_key};
        try (Cursor cursor = sqLiteDatabase.query("message", columns, selection, selectionArgs,
                null, null, null)) {
            if (cursor.moveToFirst()) {
                return cursor.getString(0);
            }
        } catch (Exception e) {
            XposedBridge.log(e);
        }
        return "";
    }

    public long getIdfromKey(String message_key) {
        if (sqLiteDatabase == null) return -1;
        String[] columns = new String[]{"_id"};
        String selection = "key_id=?";
        String[] selectionArgs = new String[]{message_key};
        try (Cursor cursor = sqLiteDatabase.query("message", columns, selection, selectionArgs,
                null, null, null)) {
            if (cursor.moveToFirst()) {
                return cursor.getLong(0);
            }
        } catch (Exception e) {
            XposedBridge.log(e);
        }
        return -1;
    }

    private static volatile boolean authorDeviceUnavailable;

    /**
     * Device that sent a message (0 = phone, greater = linked device), or -1 when unknown.
     * Fails closed for the whole process if the host schema lacks these tables or columns.
     */
    public int getAuthorDeviceId(long rowId) {
        if (sqLiteDatabase == null || rowId <= 0 || authorDeviceUnavailable) return -1;
        try (Cursor cursor = sqLiteDatabase.rawQuery(
                "SELECT j.device FROM message_details d JOIN jid j ON j._id = d.author_device_jid"
                        + " WHERE d.message_row_id = ?", new String[]{Long.toString(rowId)})) {
            return cursor.moveToFirst() && !cursor.isNull(0) ? cursor.getInt(0) : -1;
        } catch (android.database.sqlite.SQLiteException e) {
            String reason = String.valueOf(e.getMessage());
            if (reason.contains("no such")) authorDeviceUnavailable = true;
            XposedBridge.log("[WAEX] Message device lookup failed: " + e.getClass().getSimpleName()
                    + (authorDeviceUnavailable ? " (schema)" : ""));
            return -1;
        }
    }

    public String getMediaFromID(long id) {
        if (sqLiteDatabase == null) return null;
        String[] columns = new String[]{"file_path"};
        String selection = "message_row_id=?";
        String[] selectionArgs = new String[]{String.valueOf(id)};
        try (Cursor cursor = sqLiteDatabase.query("message_media", columns, selection, selectionArgs,
                null, null, null)) {
            if (cursor.moveToFirst()) {
                return cursor.getString(0);
            }
        } catch (Exception e) {
            XposedBridge.log(e);
        }
        return null;
    }

    public String getCurrentMessageByID(long row_id) {
        if (sqLiteDatabase == null) return "";
        String[] columns = new String[]{"text_data"};
        String selection = "_id=?";
        String[] selectionArgs = new String[]{String.valueOf(row_id)};
        try (Cursor cursor = sqLiteDatabase.query("message", columns, selection, selectionArgs,
                null, null, null)) {
            if (cursor.moveToFirst()) {
                return cursor.getString(0);
            }
        } catch (Exception e) {
            XposedBridge.log(e);
        }
        return "";
    }

    public String getOriginalMessageKey(long id) {
        if (sqLiteDatabase == null) return "";
        String cached = originalKeyCache.get(id);
        if (cached != null) return cached;
        String message = "";
        try (Cursor cursor = sqLiteDatabase.query("message_add_on", new String[]{"key_id"},
                "parent_message_row_id=?", new String[]{String.valueOf(id)}, null, null, null)) {
            if (cursor.moveToFirst()) {
                message = cursor.getString(0);
            }
            originalKeyCache.put(id, message);
        } catch (Exception e) {
            XposedBridge.log(e);
        }
        return message;
    }

//    public String getMessageKeyByID(long id) {
//        if (sqLiteDatabase == null) return "";
//        String message = "";
//        try (Cursor cursor = sqLiteDatabase.rawQuery("SELECT _id, key_id FROM message WHERE _id=\"" + id + "\"", null)) {
//            if (cursor.moveToFirst()) {
//                message = cursor.getString(1);
//            }
//        } catch (Exception e) {
//            XposedBridge.log(e);
//        } finally {
//            sqLiteDatabase.close();
//        }
//        return message;
//    }

    public List<String> getAudioListByMessageList(List<String> messageList) {
        if (sqLiteDatabase == null || messageList == null || messageList.isEmpty()) {
            return new ArrayList<>();
        }

        var list = new ArrayList<String>();
        var placeholders = messageList.stream().map(m -> "?").collect(Collectors.joining(","));
        var sql = "SELECT message_type FROM message WHERE key_id IN (" + placeholders + ")";
        try (Cursor cursor = sqLiteDatabase.rawQuery(sql, messageList.toArray(new String[0]))) {
            if (cursor.moveToFirst()) {
                do {
                    if (cursor.getInt(0) == 2) {
                        list.add(cursor.getString(0));
                    }
                } while (cursor.moveToNext());
            }
        } catch (Exception e) {
            XposedBridge.log(e);
        }

        return list;
    }

    public synchronized void executeSQL(String sql) {
        try {
            if (sqLiteDatabase == null) return;
            if (sqLiteDatabase.isReadOnly()) {
                return;
            }
            sqLiteDatabase.execSQL(sql);
        } catch (Exception e) {
            XposedBridge.log(e);
        }
    }

    public void executeWritableSQL(String sql, Object[] bindArgs, int maxRetries, long retryDelayMs) {
        final int attempts = Math.max(1, maxRetries);
        final long baseDelayMs = Math.max(0L, retryDelayMs);
        writeExecutor.execute(() -> {
            File dbFile = getActiveDatabaseFile();
            if (!dbFile.exists()) return;

            for (int attempt = 1; attempt <= attempts; attempt++) {
                SQLiteDatabase writeDb = null;
                try {
                    writeDb = SQLiteDatabase.openDatabase(
                            dbFile.getAbsolutePath(),
                            null,
                            SQLiteDatabase.OPEN_READWRITE | SQLiteDatabase.NO_LOCALIZED_COLLATORS
                    );
                    try {
                        writeDb.execSQL("PRAGMA busy_timeout = 3000;");
                    } catch (Exception ignored) {
                    }

                    if (bindArgs == null || bindArgs.length == 0) {
                        writeDb.execSQL(sql);
                    } else {
                        writeDb.execSQL(sql, bindArgs);
                    }
                    return;
                } catch (Exception e) {
                    boolean locked = e instanceof android.database.sqlite.SQLiteDatabaseLockedException
                            || e instanceof android.database.sqlite.SQLiteTableLockedException;
                    if (!locked || attempt >= attempts) {
                        XposedBridge.log(e);
                        return;
                    }

                    try {
                        Thread.sleep(baseDelayMs * attempt);
                    } catch (InterruptedException interrupted) {
                        Thread.currentThread().interrupt();
                        return;
                    }
                } finally {
                    if (writeDb != null) {
                        try {
                            writeDb.close();
                        } catch (Exception ignored) {
                        }
                    }
                }
            }
        });
    }

    public void executeWritableSQL(String sql, Object[] bindArgs) {
        executeWritableSQL(sql, bindArgs, 3, 500L);
    }

    public void executeWritableSQL(String sql, int maxRetries, long retryDelayMs) {
        executeWritableSQL(sql, null, maxRetries, retryDelayMs);
    }

    public void executeWritableSQL(String sql) {
        executeWritableSQL(sql, null, 3, 500L);
    }

    public void storeMessageRead(String messageId) {
        if (messageId == null || messageId.isEmpty()) return;
        executeWritableSQL(
                "UPDATE message SET status = 1 WHERE key_id = ?",
                new Object[]{messageId}
        );
    }

    public boolean isReadMessageStatus(String messageId) {
        if (sqLiteDatabase == null) return false;
        boolean result = false;
        Cursor cursor = null;
        try {
            String[] columns = new String[]{"status"};
            String selection = "key_id=?";
            String[] selectionArgs = new String[]{messageId};

            cursor = sqLiteDatabase.query("message", columns, selection, selectionArgs,
                    null, null, null);
            if (cursor.moveToFirst()) {
                result = cursor.getInt(cursor.getColumnIndexOrThrow("status")) == 1;
            }
        } catch (Exception e) {
            XposedBridge.log(e);
        } finally {
            if (cursor != null) cursor.close();
        }
        return result;
    }

    public SQLiteDatabase getDatabase() {
        return sqLiteDatabase;
    }

    public static class MessageInfo {
        public final long rowId;
        public final long sortId;
        public final long chatRowId;

        public MessageInfo(long rowId, long sortId, long chatRowId) {
            this.rowId = rowId;
            this.sortId = sortId;
            this.chatRowId = chatRowId;
        }
    }

    public synchronized MessageInfo getFirstMessageInfoByChatRawJid(String rawJid) {
        SQLiteDatabase db = getDatabase();
        if (db == null || android.text.TextUtils.isEmpty(rawJid)) {
            return null;
        }

        List<Long> chatRowIds = new ArrayList<>();
        String resolveSql =
                "WITH resolved(jid_row_id) AS (\n" +
                "    SELECT _id FROM jid WHERE raw_string=?\n" +
                "    UNION\n" +
                "    SELECT jm.jid_row_id FROM jid_map jm\n" +
                "    INNER JOIN jid j ON j._id = jm.lid_row_id\n" +
                "    WHERE j.raw_string=?\n" +
                "    UNION\n" +
                "    SELECT jm.lid_row_id FROM jid_map jm\n" +
                "    INNER JOIN jid j ON j._id = jm.jid_row_id\n" +
                "    WHERE j.raw_string=?\n" +
                ")\n" +
                "SELECT _id FROM chat WHERE jid_row_id IN (SELECT jid_row_id FROM resolved)";

        try (Cursor cursor = db.rawQuery(resolveSql, new String[]{rawJid, rawJid, rawJid})) {
            if (cursor != null) {
                while (cursor.moveToNext()) {
                    chatRowIds.add(cursor.getLong(0));
                }
            }
        } catch (Exception e) {
            XposedBridge.log(e);
        }

        if (chatRowIds.isEmpty()) {
            return null;
        }

        MessageInfo firstMsg = null;
        for (long chatRowId : chatRowIds) {
            String msgSql = "SELECT _id, sort_id, chat_row_id FROM message WHERE chat_row_id = ? ORDER BY sort_id ASC, _id ASC LIMIT 1";
            try (Cursor cursor = db.rawQuery(msgSql, new String[]{String.valueOf(chatRowId)})) {
                if (cursor != null && cursor.moveToFirst()) {
                    long rowId = cursor.getLong(0);
                    long sortId = cursor.getLong(1);
                    MessageInfo info = new MessageInfo(rowId, sortId, chatRowId);
                    if (firstMsg == null || sortId < firstMsg.sortId
                            || (sortId == firstMsg.sortId && rowId < firstMsg.rowId)) {
                        firstMsg = info;
                    }
                }
            } catch (Exception e) {
                XposedBridge.log(e);
            }
        }
        return firstMsg;
    }
}
