package com.waenhancer.xposed.core.db;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.util.LruCache;

import androidx.annotation.Nullable;

import com.waenhancer.BuildConfig;
import com.waenhancer.xposed.core.components.FMessageWpp;
import com.waenhancer.xposed.utils.Utils;

import java.util.ArrayList;
import java.util.List;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;

public class MessageHistory extends SQLiteOpenHelper {
    private static MessageHistory mInstance;
    private SQLiteDatabase dbWrite;

    private static final int MESSAGE_CACHE_SIZE = 100;
    private static final int SEEN_MESSAGE_CACHE_SIZE = 200;
    private static final int SEEN_MESSAGES_LIST_CACHE_SIZE = 50;
    private final LruCache<String, ArrayList<MessageItem>> messagesCache;
    private final LruCache<String, MessageSeenItem> seenMessageCache;
    private final LruCache<String, List<MessageSeenItem>> seenMessagesListCache;

    public enum MessageType {
        MESSAGE_TYPE,
        VIEW_ONCE_TYPE,
        /**
         * View-once media the user opened; {@code viewed} means its "opened" receipt was released.
         * Stored by ordinal: only append.
         */
        VIEW_ONCE_OPENED_TYPE
    }

    public static final String DATABASE_NAME = BuildConfig.APPLICATION_ID.replace('.', '_') + "_message_history.db";

    public MessageHistory(Context context, String name) {
        super(context, name, null, 7);
        messagesCache = new LruCache<>(MESSAGE_CACHE_SIZE);
        seenMessageCache = new LruCache<>(SEEN_MESSAGE_CACHE_SIZE);
        seenMessagesListCache = new LruCache<>(SEEN_MESSAGES_LIST_CACHE_SIZE);
    }

    public MessageHistory(Context context) {
        this(context, DATABASE_NAME);
    }

    public static MessageHistory getInstance() {
        synchronized (MessageHistory.class) {
            try {
                if (mInstance == null || mInstance.dbWrite == null || !mInstance.getReadableDatabase().isOpen()) {
                    try {
                        mInstance = new MessageHistory(Utils.getApplication());
                        mInstance.dbWrite = mInstance.getWritableDatabase();
                    } catch (Throwable t) {
                        Utils.log("[WAEX] Error initializing " + DATABASE_NAME + ": " + t.getMessage() + ". Falling back to in-memory database.");
                        try {
                            mInstance = new MessageHistory(Utils.getApplication(), null);
                            mInstance.dbWrite = mInstance.getWritableDatabase();
                        } catch (Throwable t2) {
                            Utils.log("[WAEX] Failed to initialize in-memory database: " + t2.getMessage());
                        }
                    }
                }
            } catch (Throwable t) {
                Utils.log("[WAEX] Critical error checking/initializing MessageHistory instance: " + t.getMessage());
                // Try emergency in-memory setup
                try {
                    mInstance = new MessageHistory(Utils.getApplication(), null);
                    mInstance.dbWrite = mInstance.getWritableDatabase();
                } catch (Throwable t2) {
                    Utils.log("[WAEX] Failed emergency in-memory database: " + t2.getMessage());
                }
            }
        }
        return mInstance;
    }

    public final void insertMessage(String messageKey, String message, long timestamp) {
        synchronized (this) {
            if (dbWrite == null) return;
            ContentValues contentValues0 = new ContentValues();
            contentValues0.put("message_key", messageKey);
            contentValues0.put("text_data", message);
            contentValues0.put("editTimestamp", timestamp);
            dbWrite.insert("MessageHistory", null, contentValues0);

            // Invalidate cache for this message key
            messagesCache.remove(messageKey);
        }
    }

    public ArrayList<MessageItem> getMessages(String messageKey) {
        // Check cache first
        ArrayList<MessageItem> cachedMessages = messagesCache.get(messageKey);
        if (cachedMessages != null) {
            return cachedMessages;
        }

        if (dbWrite == null) {
            return null;
        }

        // If not in cache, query database
        Cursor history = dbWrite.query("MessageHistory", new String[]{"_id", "message_key", "text_data", "editTimestamp"}, "message_key=?", new String[]{messageKey}, null, null, null);
        if (!history.moveToFirst()) {
            history.close();
            return null;
        }
        ArrayList<MessageItem> messages = new ArrayList<>();
        do {
            String key = history.getString(history.getColumnIndexOrThrow("message_key"));
            long timestamp = history.getLong(history.getColumnIndexOrThrow("editTimestamp"));
            String message = history.getString(history.getColumnIndexOrThrow("text_data"));
            messages.add(new MessageItem(key, message, timestamp));
        }
        while (history.moveToNext());
        history.close();

        // Store in cache
        messagesCache.put(messageKey, messages);
        return messages;
    }

    public final void insertHideSeenMessage(String jid, String message_id, MessageType type, boolean viewed) {
        synchronized (this) {
            if (dbWrite == null) return;
            // A delayed hiding callback may arrive after explicit release. Only the explicit
            // updateViewedMessage rollback path may revoke that authorization.
            MessageSeenItem previous = getHideSeenMessage(jid, message_id, type);
            if (!viewed && previous != null && previous.viewed) return;
            if (updateViewedMessage(jid, message_id, type, viewed)) {
                return;
            }
            ContentValues content = new ContentValues();
            content.put("jid", jid);
            content.put("message_id", message_id);
            content.put("type", type.ordinal());
            content.put("viewed", viewed ? 1 : 0);
            dbWrite.insert("hide_seen_messages", null, content);

            // Store in cache directly
            String cacheKey = createSeenMessageCacheKey(jid, message_id, type);
            seenMessageCache.put(cacheKey, new MessageSeenItem(jid, message_id, viewed));
            invalidateSeenMessagesListCache(jid, type);
        }
    }

    public synchronized boolean updateViewedMessage(String jid, String message_id, MessageType type, boolean viewed) {
        if (dbWrite == null) return false;
        try (Cursor cursor = dbWrite.query("hide_seen_messages", new String[]{"_id"}, "jid=? AND message_id=? AND type =?", new String[]{jid, message_id, String.valueOf(type.ordinal())}, null, null, null)) {
            if (!cursor.moveToFirst()) return false;
            ContentValues content = new ContentValues();
            content.put("viewed", viewed ? 1 : 0);
            if (dbWrite.update("hide_seen_messages", content, "_id=?",
                    new String[]{cursor.getString(cursor.getColumnIndexOrThrow("_id"))}) != 1) return false;

            // Update cache directly
            String cacheKey = createSeenMessageCacheKey(jid, message_id, type);
            seenMessageCache.put(cacheKey, new MessageSeenItem(jid, message_id, viewed));
            invalidateSeenMessagesListCache(jid, type);
        }
        return true;
    }

    /**
     * Updates existing rows in one transaction (Dev4Mod d2c71a5). Missing rows are not inserted:
     * this only changes the release state of receipts that were actually hidden.
     *
     * @return number of updated rows
     */
    public synchronized int updateViewedMessagesBatch(String jid, java.util.List<String> messageIds, MessageType type, boolean viewed) {
        if (dbWrite == null || jid == null || messageIds == null || messageIds.isEmpty()) return 0;
        int updated = 0;
        ContentValues content = new ContentValues();
        content.put("viewed", viewed ? 1 : 0);
        dbWrite.beginTransaction();
        try {
            for (String messageId : messageIds) {
                updated += dbWrite.update("hide_seen_messages", content, "jid=? AND message_id=? AND type=?",
                        new String[]{jid, messageId, String.valueOf(type.ordinal())});
            }
            dbWrite.setTransactionSuccessful();
        } finally {
            dbWrite.endTransaction();
        }
        for (String messageId : messageIds) {
            seenMessageCache.remove(createSeenMessageCacheKey(jid, messageId, type));
        }
        invalidateSeenMessagesListCache(jid, type);
        return updated;
    }

    public synchronized MessageSeenItem getHideSeenMessage(String jid, String message_id, MessageType type) {
        // Check cache first
        String cacheKey = createSeenMessageCacheKey(jid, message_id, type);
        MessageSeenItem cachedItem = seenMessageCache.get(cacheKey);
        if (cachedItem != null) {
            return cachedItem;
        }

        if (dbWrite == null) {
            return null;
        }

        // If not in cache, query database
        Cursor cursor = dbWrite.query("hide_seen_messages", new String[]{"viewed"}, "jid=? AND message_id=? AND type=?", new String[]{jid, message_id, String.valueOf(type.ordinal())}, null, null, null);
        if (!cursor.moveToFirst()) {
            cursor.close();
            return null;
        }
        var viewed = cursor.getInt(cursor.getColumnIndexOrThrow("viewed")) == 1;
        var message = new MessageSeenItem(jid, message_id, viewed);
        cursor.close();

        // Store in cache
        seenMessageCache.put(cacheKey, message);
        return message;
    }

    public synchronized MessageSeenItem getHideSeenMessageOnlyCache(String jid, String message_id, MessageType type) {
        String cacheKey = createSeenMessageCacheKey(jid, message_id, type);
        return seenMessageCache.get(cacheKey);
    }

    public synchronized List<MessageSeenItem> getHideSeenMessages(String jid, MessageType type, boolean viewed) {
        // Check cache first
        String cacheKey = createSeenMessagesListCacheKey(jid, type, viewed);
        List<MessageSeenItem> cachedList = seenMessagesListCache.get(cacheKey);
        if (cachedList != null) {
            return cachedList;
        }

        if (dbWrite == null) {
            return null;
        }

        // If not in cache, query database
        // Oldest first (Dev4Mod d2c71a5) so callers can bound releases to the newest rows.
        Cursor cursor = dbWrite.query("hide_seen_messages", new String[]{"jid", "message_id", "viewed"}, "jid=? AND type=? AND viewed=?", new String[]{jid, String.valueOf(type.ordinal()), viewed ? "1" : "0"}, null, null, "_id ASC");
        if (!cursor.moveToFirst()) {
            cursor.close();
            return null;
        }
        ArrayList<MessageSeenItem> messages = new ArrayList<>();
        do {
            var message_id = cursor.getString(cursor.getColumnIndexOrThrow("message_id"));
            var message = new MessageSeenItem(jid, message_id, viewed);
            messages.add(message);

            // Also cache individual messages
            String msgCacheKey = createSeenMessageCacheKey(jid, message_id, type);
            seenMessageCache.put(msgCacheKey, message);
        } while (cursor.moveToNext());
        cursor.close();

        // Store in cache
        seenMessagesListCache.put(cacheKey, messages);
        return messages;
    }

    @Override
    public void onCreate(SQLiteDatabase sqLiteDatabase) {
        sqLiteDatabase.execSQL("create table MessageHistory(_id INTEGER PRIMARY KEY AUTOINCREMENT, message_key TEXT NOT NULL, text_data TEXT NOT NULL, editTimestamp BIGINT DEFAULT 0 );");
        sqLiteDatabase.execSQL("create table hide_seen_messages(_id INTEGER PRIMARY KEY AUTOINCREMENT, jid TEXT NOT NULL, message_id TEXT NOT NULL,type INT NOT NULL, viewed INT DEFAULT 0);");
        
        // Proper indexing
        sqLiteDatabase.execSQL("CREATE INDEX idx_message_history_key ON MessageHistory(message_key);");
        sqLiteDatabase.execSQL("CREATE UNIQUE INDEX idx_hide_seen_unique ON hide_seen_messages(jid, message_id, type);");
        sqLiteDatabase.execSQL("CREATE INDEX idx_hide_seen_query ON hide_seen_messages(jid, type, viewed);");
    }

    @Override
    public void onUpgrade(SQLiteDatabase sqLiteDatabase, int oldVersion, int newVersion) {
        if (oldVersion < 4) {
            // These schemas used host row IDs instead of stable message keys. Without a
            // validated account-specific mapping, abort rather than erase or misattribute them.
            throw new android.database.sqlite.SQLiteException(
                    "Legacy MessageHistory requires row-ID migration; source database preserved");
        }
        if (oldVersion < 7) {
            // SQLiteOpenHelper runs onUpgrade inside a transaction. The archive stays in the
            // same DB; duplicate bookkeeping rows merge with authorization preserved by MAX.
            for (String sql : MessageHistoryMigration.TO_V7) sqLiteDatabase.execSQL(sql);
            try (Cursor expected = sqLiteDatabase.rawQuery(MessageHistoryMigration.EXPECTED_COUNT, null);
                 Cursor actual = sqLiteDatabase.rawQuery(MessageHistoryMigration.ACTUAL_COUNT, null)) {
                if (!expected.moveToFirst() || !actual.moveToFirst()
                        || expected.getLong(0) != actual.getLong(0)) {
                    throw new android.database.sqlite.SQLiteException("Receipt migration validation failed");
                }
            }
        }
    }

    @Override
    public void onDowngrade(SQLiteDatabase sqLiteDatabase, int oldVersion, int newVersion) {
        // SQLiteOpenHelper rejects unknown newer schemas while retaining the source file.
        super.onDowngrade(sqLiteDatabase, oldVersion, newVersion);
    }

    private String createSeenMessageCacheKey(String jid, String message_id, MessageType type) {
        return jid + "_" + message_id + "_" + type.ordinal();
    }

    private String createSeenMessagesListCacheKey(String jid, MessageType type, boolean viewed) {
        return jid + "_" + type.ordinal() + "_" + (viewed ? "1" : "0");
    }

    private void invalidateSeenMessagesListCache(String jid, MessageType type) {
        seenMessagesListCache.remove(createSeenMessagesListCacheKey(jid, type, true));
        seenMessagesListCache.remove(createSeenMessagesListCacheKey(jid, type, false));
    }

    public synchronized void clearCaches() {
        messagesCache.evictAll();
        seenMessageCache.evictAll();
        seenMessagesListCache.evictAll();
    }

    public static class MessageItem {
        public String messageKey;
        public String message;
        public long timestamp;

        public MessageItem(String messageKey, String message, long timestamp) {
            this.messageKey = messageKey;
            this.message = message;
            this.timestamp = timestamp;
        }

        private MessageItem() {}
    }

    public static class MessageSeenItem {
        public final String jid;
        public final String message;
        public final boolean viewed;
        private FMessageWpp fMessageWpp;

        public MessageSeenItem(String jid, String message, boolean viewed) {
            this.jid = jid;
            this.message = message;
            this.viewed = viewed;
        }

        private MessageSeenItem() {
            this.jid = null;
            this.message = null;
            this.viewed = false;
        }

        @Nullable
        public FMessageWpp getFMessage() {
            if (fMessageWpp == null) {
                try {
                    var userJid = new FMessageWpp.UserJid(jid);
                    if (userJid.isNull()) return null;
                    fMessageWpp = new FMessageWpp.Key(message, userJid, false).getFMessage();
                } catch (Exception ignored) {
                }
            }
            return fMessageWpp;
        }
    }
}
