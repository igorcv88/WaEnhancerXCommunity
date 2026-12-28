package com.waenhancer.xposed.features.customization;

import android.annotation.SuppressLint;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;

import com.waenhancer.R;
import com.waenhancer.xposed.core.Feature;
import com.waenhancer.xposed.core.FeatureLoader;
import com.waenhancer.xposed.core.components.FMessageWpp;
import com.waenhancer.xposed.core.db.MessageHistory;
import com.waenhancer.xposed.features.listeners.ConversationItemListener;
import com.waenhancer.xposed.utils.Utils;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

public class HideSeenView extends Feature {

    private static final int GLYPH_ID = 0xf7ff2001;
    /** View-once play button tints, matching the open and struck-through glyph states. */
    private static final int VIEW_ONCE_SENT = 0xFF53BDEB;
    private static final int VIEW_ONCE_HELD = 0xFFF2A33A;

    private static final ExecutorService lookupExecutor = Executors.newSingleThreadExecutor();
    /** Messages without a receipt record, so ordinary rows are not queried on every bind. */
    private static final LruCache<String, Boolean> withoutRecord = new LruCache<>(2000);
    private static final Set<String> pendingLookups = ConcurrentHashMap.newKeySet();
    private static final Handler mainHandler = new Handler(Looper.getMainLooper());
    private static final AtomicBoolean refreshScheduled = new AtomicBoolean(false);
    private static volatile boolean enabled;

    public HideSeenView(ClassLoader loader, SharedPreferences preferences) {
        super(loader, preferences);
    }

    /** Safe from any thread and without a foreground activity. */
    public static void updateAllBubbleViews() {
        if (enabled) ConversationItemListener.notifyDataSetChanged();
    }

    @Override
    public void doHook() throws Throwable {
        if (!prefs.getBoolean("hide_seen_view", false)) return;
        enabled = true;

        ConversationItemListener.conversationListeners.add(new ConversationItemListener.OnConversationItemListener() {
            @Override
            public void onItemBind(FMessageWpp fMessage, ViewGroup viewGroup) {
                if (fMessage.getKey().isFromMe) return;
                updateBubbleView(fMessage, viewGroup);
            }
        });
    }

    /**
     * Cached record, or {@code null} while unknown. A miss is read from the database off the main
     * thread and rebinds the row if a record exists; the shared cache is small and batch releases
     * evict from it, so a miss alone does not mean that the message has no record.
     */
    private static MessageHistory.MessageSeenItem record(String jid, String messageId,
                                                         MessageHistory.MessageType type) {
        String key = type.ordinal() + "|" + jid + "|" + messageId;
        var cached = MessageHistory.getInstance().getHideSeenMessageOnlyCache(jid, messageId, type);
        if (cached != null) {
            withoutRecord.remove(key);
            return cached;
        }
        if (withoutRecord.get(key) != null || !pendingLookups.add(key)) return null;
        lookupExecutor.execute(() -> {
            try {
                if (MessageHistory.getInstance().getHideSeenMessage(jid, messageId, type) != null) {
                    requestRefresh();
                } else {
                    withoutRecord.put(key, Boolean.TRUE);
                }
            } catch (Throwable ignored) {
            } finally {
                pendingLookups.remove(key);
            }
        });
        return null;
    }

    private static void requestRefresh() {
        if (!refreshScheduled.compareAndSet(false, true)) return;
        mainHandler.postDelayed(() -> {
            refreshScheduled.set(false);
            updateAllBubbleViews();
        }, 100);
    }

    private static void updateBubbleView(FMessageWpp fmessage, ViewGroup viewGroup) {
        var userJid = fmessage.getKey().remoteJid;
        var messageId = fmessage.getKey().messageID;
        // A LID without a phone mapping has no key in the receipt records.
        var jid = userJid == null || userJid.isNull() ? null : userJid.getPhoneRawString();
        boolean known = jid != null && messageId != null;
        boolean isViewOnce = fmessage.isViewOnce();

        ImageView view = viewGroup.findViewById(Utils.getID("view_once_control_icon", "id"));
        if (view != null) {
            var viewOnce = known ? record(jid, messageId, MessageHistory.MessageType.VIEW_ONCE_TYPE) : null;
            if (viewOnce != null) {
                view.setColorFilter(viewOnce.viewed ? VIEW_ONCE_SENT : VIEW_ONCE_HELD);
            } else {
                view.setColorFilter(null);
            }
        }
        int wrapperId = Utils.getID("date_wrapper", "id");
        var receipt = known ? readReceipt(jid, messageId, isViewOnce) : null;
        if (isViewOnce) {
            // A view-once row has one date_wrapper in each of its large and small bodies.
            bindAll(viewGroup, wrapperId, receipt);
        } else if (viewGroup.findViewById(wrapperId) instanceof ViewGroup dateWrapper) {
            bindGlyph(dateWrapper, receipt);
        }
    }

    private static void bindAll(ViewGroup parent, int wrapperId, MessageHistory.MessageSeenItem receipt) {
        for (int i = 0; i < parent.getChildCount(); i++) {
            if (!(parent.getChildAt(i) instanceof ViewGroup child)) continue;
            if (child.getId() == wrapperId) bindGlyph(child, receipt);
            else bindAll(child, wrapperId, receipt);
        }
    }

    /**
     * The receipt gates in HideSeen consult the view-once record for a view-once message, so that
     * record decides here too. The ordinary one only stands in when no view-once record exists.
     */
    private static MessageHistory.MessageSeenItem readReceipt(String jid, String messageId, boolean viewOnce) {
        if (viewOnce) {
            var item = record(jid, messageId, MessageHistory.MessageType.VIEW_ONCE_TYPE);
            if (item != null) return item;
        }
        return record(jid, messageId, MessageHistory.MessageType.MESSAGE_TYPE);
    }

    /**
     * Receipt state for a substitute bubble that hides the native footer: {@code null} for an own
     * message, without a record, or with the indicator off. A record still being read arrives with
     * the rebind that {@link #record} requests.
     */
    public static Boolean receiptSent(FMessageWpp message) {
        if (!enabled || message == null) return null;
        var key = message.getKey();
        if (key == null || key.isFromMe || key.messageID == null || key.remoteJid == null
                || key.remoteJid.isNull()) return null;
        var jid = key.remoteJid.getPhoneRawString();
        var receipt = jid == null ? null : readReceipt(jid, key.messageID, message.isViewOnce());
        return receipt == null ? null : receipt.viewed;
    }

    @SuppressLint("ResourceType")
    private static void bindGlyph(ViewGroup dateWrapper, MessageHistory.MessageSeenItem message) {
        ReceiptGlyphView glyph = dateWrapper.findViewById(GLYPH_ID);
        if (message == null) {
            if (glyph != null) glyph.setVisibility(View.GONE);
            return;
        }
        if (glyph == null) {
            TextView date = dateWrapper.findViewById(Utils.getID("date", "id"));
            if (date == null) return;
            glyph = new ReceiptGlyphView(dateWrapper.getContext(), date);
            glyph.setId(GLYPH_ID);
            dateWrapper.addView(glyph, ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            var params = glyph.getLayoutParams();
            if (params instanceof ViewGroup.MarginLayoutParams margins) {
                margins.setMarginStart(Utils.dipToPixels(4));
            }
            if (params instanceof LinearLayout.LayoutParams linear) {
                linear.gravity = Gravity.CENTER_VERTICAL;
            }
            glyph.setLayoutParams(params);
        }
        boolean sent = message.viewed;
        String label = sent
                ? FeatureLoader.getModuleString(R.string.receipt_glyph_sent, "Read receipt sent")
                : FeatureLoader.getModuleString(R.string.receipt_glyph_held, "Read receipt not sent");
        glyph.setSent(sent);
        glyph.setContentDescription(label);
        glyph.setOnClickListener(v -> Utils.showToast(label, Toast.LENGTH_SHORT));
        glyph.setVisibility(View.VISIBLE);
    }

    @NonNull
    @Override
    public String getPluginName() {
        return "Hide Seen View";
    }
}
