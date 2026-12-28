package com.waenhancer.xposed.features.privacy;

import android.content.SharedPreferences;
import android.os.Message;
import android.text.TextUtils;
import android.util.Pair;

import androidx.annotation.NonNull;

import com.waenhancer.xposed.core.Feature;
import com.waenhancer.xposed.core.WppCore;
import com.waenhancer.xposed.core.components.FMessageWpp;
import com.waenhancer.xposed.core.components.ProtocolTreeNodeWpp;
import com.waenhancer.xposed.core.db.MessageDeviceSourceStore;
import com.waenhancer.xposed.core.db.MessageHistory;
import com.waenhancer.xposed.core.devkit.Beta10Resolvers;
import com.waenhancer.xposed.core.devkit.Unobfuscator;
import com.waenhancer.xposed.features.customization.HideSeenView;
import com.waenhancer.xposed.features.general.Others;
import com.waenhancer.xposed.utils.ReflectionUtils;
import com.waenhancer.xposed.utils.Utils;

import org.json.JSONObject;
import org.luckypray.dexkit.query.enums.StringMatchType;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

public class HideSeen extends Feature {

    private static final int MEDIA_TYPE_VOICE_NOTE = 2;

    private boolean ghostMode;
    private boolean hideRead;
    private boolean hideAudioSeen;
    private boolean hideOnceSeen;
    private boolean hideReadGroup;
    private boolean hideStatusView;
    private boolean hideReceipt;
    private boolean blueOnReply;
    private static volatile HideSeen instance;

    public HideSeen(ClassLoader loader, SharedPreferences preferences) {
        super(loader, preferences);
    }

    protected static FMessageWpp.Key getKeyMessage(XC_MethodHook.MethodHookParam param, Object userJidObject,
                                                   List<Pair<Integer, Class<? extends String>>> strings) {
        Object keyObject = ReflectionUtils.getArg(param.args, FMessageWpp.Key.TYPE, 0);
        if (keyObject == null) {
            if (strings.size() < 2) return null;
            String idMessage = (String) param.args[strings.get(0).first];
            FMessageWpp.UserJid userJid = new FMessageWpp.UserJid(userJidObject);
            return new FMessageWpp.Key(idMessage, userJid, false);
        }
        return new FMessageWpp.Key(keyObject);
    }

    @Override
    public void doHook() throws Exception {
        loadPreferences();
        instance = this;
        hookSendReadReceiptJob();
        hookReceiptMethod();
        hookSenderPlayed();
        hookSenderPlayedBusiness();
        hookEnforceHiding();
    }

    /**
     * Port of upstream's direct incoming-receipt enforcement, for Hide Delivered only. The host
     * method sends the delivery receipt of every incoming message; Hide Read is enforced by the
     * SendReadReceiptJob and ProtocolTree hooks, which act on read receipts specifically.
     *
     * <p>Fail-open by design: if the host no longer exposes the method, HideSeen keeps working
     * through the other hooks instead of aborting {@link #doHook()}.</p>
     */
    private void hookEnforceHiding() {
        Method readReceiptMethod;
        try {
            readReceiptMethod = Unobfuscator.loadReadReceiptMethod(classLoader);
        } catch (Throwable t) {
            XposedBridge.log("WaEnhancer: HideSeen direct read-receipt lookup failed: " + t.getMessage());
            return;
        }

        XposedBridge.hookMethod(readReceiptMethod, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                try {
                    if (FMessageWpp.TYPE == null) return;
                    Object rawMessage = ReflectionUtils.getArg(param.args, FMessageWpp.TYPE, 0);
                    if (rawMessage == null) return;

                    FMessageWpp fMessage = new FMessageWpp(rawMessage);
                    FMessageWpp.Key key = fMessage.getKey();
                    if (key == null || key.isFromMe || key.remoteJid == null
                            || key.remoteJid.isNull() || key.remoteJid.isStatus()) {
                        return;
                    }
                    recordDeviceSource(fMessage, key.messageID);
                    // This method carries the delivery receipt; Hide Read alone must not cancel it.
                    boolean hideDelivered = checkPrivacyAndHideReceipt(key);
                    if (!hideDelivered) return;
                    MessageHistory.MessageType receiptType = MessageHistory.MessageType.MESSAGE_TYPE;
                    try {
                        if (fMessage.isViewOnce()) receiptType = MessageHistory.MessageType.VIEW_ONCE_TYPE;
                    } catch (Throwable ignored) {
                        // A classification failure must not release a private receipt.
                    }
                    MessageHistory.MessageSeenItem previous = MessageHistory.getInstance().getHideSeenMessage(
                            key.remoteJid.getPhoneRawString(), key.messageID, receiptType);
                    if (!ReceiptPolicy.suppressIncomingReceipt(hideDelivered,
                            previous != null && previous.viewed)) return;

                    // Authorization has been checked; preserve hiding for ordinary receipts.
                    param.setResult(null);
                    if (key.messageID == null) return;

                    MessageHistory.getInstance().insertHideSeenMessage(
                            key.remoteJid.getPhoneRawString(),
                            key.messageID,
                            receiptType,
                            false);
                } catch (Throwable t) {
                    // Privacy enforcement must never destabilize WhatsApp.
                    XposedBridge.log("WaEnhancer: HideSeen direct read-receipt guard failed open: " + t);
                }
            }
        });
    }

    /** The device is only on the live message, so keep it on arrival, before any chat is open. */
    private void recordDeviceSource(FMessageWpp message, String messageId) {
        if (!prefs.getBoolean("message_device_source", true)) return;
        try {
            int deviceId = message.getDeviceId();
            if (deviceId < 0) return;
            Utils.getExecutor().execute(() -> {
                try {
                    MessageDeviceSourceStore.getInstance().upsertDeviceId(messageId, deviceId);
                } catch (Throwable ignored) {
                }
            });
        } catch (Throwable ignored) {
            // The indicator must never affect receipt handling.
        }
    }

    private void loadPreferences() {
        ghostMode = prefs.getBoolean("ghostmode_actual", false);
        hideRead = prefs.getBoolean("hideread", false);
        hideAudioSeen = prefs.getBoolean("hideaudioseen", false);
        hideOnceSeen = prefs.getBoolean("hideonceseen", false);
        hideReadGroup = prefs.getBoolean("hideread_group", false);
        hideStatusView = prefs.getBoolean("hidestatusview", false);
        hideReceipt = prefs.getBoolean("hidereceipt", false);
        blueOnReply = prefs.getBoolean("blueonreply", false);
    }

    private void hookSendReadReceiptJob() throws Exception {
        Method sendReadReceiptJobMethod = Unobfuscator.loadHideViewSendReadJob(classLoader);
        Class<?> sendJobClass = Unobfuscator.findFirstClassUsingName(classLoader, StringMatchType.EndsWith, "SendReadReceiptJob");

        XposedBridge.hookMethod(sendReadReceiptJobMethod, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                diagnosticTriggered();
                if (!sendJobClass.isInstance(param.thisObject)) return;

                Object sendReadReceiptJob = sendJobClass.cast(param.thisObject);
                if (hasBlueOnReplyFlag(sendReadReceiptJob)) return;

                String lid = (String) XposedHelpers.getObjectField(sendReadReceiptJob, "jid");
                if (isInvalidJid(lid)) return;

                FMessageWpp.UserJid userJid = new FMessageWpp.UserJid(lid);
                if (userJid.isNull()) return;

                JSONObject privacy = CustomPrivacy.getJSON(userJid.getPhoneNumber());
                boolean isHide = processReadReceiptByType(param, sendReadReceiptJob, userJid, privacy);

                if (isHide) {
                    recordHiddenMessages(sendReadReceiptJob, userJid);
                    diagnosticActed(userJid.isGroup() ? "group-read-suppressed" : "direct-read-suppressed");
                }
            }
        });
    }

    private boolean hasBlueOnReplyFlag(Object sendReadReceiptJob) {
        return XposedHelpers.getAdditionalInstanceField(sendReadReceiptJob, "blue_on_reply") != null;
    }

    private boolean isInvalidJid(String lid) {
        return TextUtils.isEmpty(lid) || lid.contains("lid_me") || lid.contains("status_me");
    }

    private boolean processReadReceiptByType(XC_MethodHook.MethodHookParam param, Object job,
                                             FMessageWpp.UserJid userJid, JSONObject privacy) {
        if (userJid.isGroup()) {
            return processGroupReadReceipt(param, privacy, hideDeliveredFor(privacy));
        }
        if (userJid.isStatus()) {
            processStatusReadReceipt(param, job);
            return false;
        }
        return processDirectReadReceipt(param, privacy, hideDeliveredFor(privacy));
    }

    private boolean hideDeliveredFor(JSONObject privacy) {
        return privacy.optBoolean("HideReceipt", hideReceipt);
    }

    private boolean processGroupReadReceipt(XC_MethodHook.MethodHookParam param, JSONObject privacy,
                                            boolean hideDelivered) {
        if (ReceiptPolicy.suppressReadJob(privacy.optBoolean("HideSeen", hideReadGroup), hideDelivered, ghostMode)) {
            param.setResult(null);
            return true;
        }
        return false;
    }

    private void processStatusReadReceipt(XC_MethodHook.MethodHookParam param, Object job) {
        String participant = (String) XposedHelpers.getObjectField(job, "participant");
        boolean customHideStatusView = CustomPrivacy.getJSON(WppCore.stripJID(participant))
                .optBoolean("HideViewStatus", hideStatusView);

        if (customHideStatusView || ghostMode) {
            param.setResult(null);
        }
    }

    private boolean processDirectReadReceipt(XC_MethodHook.MethodHookParam param, JSONObject privacy,
                                             boolean hideDelivered) {
        boolean customHideRead = privacy.optBoolean("HideSeen", hideRead);
        if (ReceiptPolicy.suppressReadJob(customHideRead, hideDelivered, ghostMode)) {
            param.setResult(null);
            return true;
        }
        return false;
    }

    private void recordHiddenMessages(Object sendReadReceiptJob, FMessageWpp.UserJid userJid) {
        String[] messageIds = (String[]) XposedHelpers.getObjectField(sendReadReceiptJob, "messageIds");
        for (String messageId : messageIds) {
            FMessageWpp fMessage = new FMessageWpp.Key(messageId, userJid, false).getFMessage();
            MessageHistory.MessageType type = (fMessage != null && fMessage.isViewOnce())
                    ? MessageHistory.MessageType.VIEW_ONCE_TYPE
                    : MessageHistory.MessageType.MESSAGE_TYPE;
            MessageHistory.getInstance().insertHideSeenMessage(userJid.getPhoneRawString(), messageId, type, false);
        }
        HideSeenView.updateAllBubbleViews();
    }

    private void hookReceiptMethod() throws Exception {
        Method receiptMethod = Unobfuscator.loadReceiptMethod(classLoader);

        Method[] modernDispatchMethods = null;
        Class<?> modernMessageInfoClass = null;
        try {
            modernDispatchMethods = Beta10Resolvers.loadOnDispatchMessage(classLoader);
            modernMessageInfoClass = Unobfuscator.loadReceiptMessageInfoClass(classLoader);
        } catch (Throwable t) {
            XposedBridge.log("WaEnhancer: HideSeen modern dispatch lookup failed: " + t.getMessage());
        }

        List<Method> usableModernDispatchMethods = new ArrayList<>();
        if (modernDispatchMethods != null) {
            for (Method method : modernDispatchMethods) {
                if (hasAndroidMessageParameter(method)) {
                    usableModernDispatchMethods.add(method);
                }
            }
        }

        final ThreadLocal<Boolean> inManualReceiptCheck = new ThreadLocal<>();

        // The receipt-path choice below is enforced through AB flag 19148. Install the override
        // hook here instead of assuming another feature did. Without it, keep installing the
        // other receipt hooks (they still protect) and report the install as degraded.
        hostPropsOrDegraded();
        if (modernMessageInfoClass != null && !usableModernDispatchMethods.isEmpty()) {
            Others.propsBoolean.put(19148, false);
            final Class<?> finalInfoClass = modernMessageInfoClass;

            XC_MethodHook modernHook = new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    diagnosticTriggered();
                    Message message = ReflectionUtils.getArg(param.args, Message.class, 0);
                    // Dev4Mod 015d446: never rewrite the read-job dispatch (89); see ReceiptPolicy.
                    if (message == null || !ReceiptPolicy.rewritableDispatch(message.arg1)) return;
                    Object obj = message.obj;
                    if (obj == null || !finalInfoClass.isInstance(obj)) return;

                    FMessageWpp.UserJid userJid = null;
                    String[] messageIds = null;

                    for (java.lang.reflect.Field f : obj.getClass().getDeclaredFields()) {
                        f.setAccessible(true);
                        Object val = f.get(obj);
                        if (val != null) {
                            if (val.getClass().getName().endsWith("jid.DeviceJid") || val.getClass().getName().endsWith("jid.UserJid") || val.getClass().getName().endsWith("jid.Jid") || val.getClass().getName().endsWith("jid.PhoneUserJid")) {
                                userJid = new FMessageWpp.UserJid(val);
                            } else if (val instanceof String[]) {
                                messageIds = (String[]) val;
                            } else if (val instanceof java.util.List) {
                                java.util.List<?> list = (java.util.List<?>) val;
                                if (!list.isEmpty() && list.get(0) instanceof String) {
                                    messageIds = list.toArray(new String[0]);
                                }
                            }
                        }
                    }

                    if (messageIds == null || messageIds.length == 0 || userJid == null || userJid.isNull()) return;

                    boolean anySuppressed = false;
                    boolean insertedHiddenMessage = false;
                    for (String messageId : messageIds) {
                        FMessageWpp.Key fmessageKey = new FMessageWpp.Key(messageId, userJid, false);
                        FMessageWpp fMessage = fmessageKey.getFMessage();
                        MessageHistory.MessageType dbType = (fMessage != null && fMessage.isViewOnce()) ? MessageHistory.MessageType.VIEW_ONCE_TYPE : MessageHistory.MessageType.MESSAGE_TYPE;

                        MessageHistory.MessageSeenItem hideSeenItem = MessageHistory.getInstance().getHideSeenMessage(
                                fmessageKey.remoteJid.getPhoneRawString(),
                                fmessageKey.messageID,
                                dbType
                        );

                        // These dispatch codes alone do not establish a read-receipt kind.
                        // Hide Read is enforced at the read job/direct/protocol gates instead.
                        if (ReceiptPolicy.suppressDispatch(checkPrivacyAndHideReceipt(fmessageKey),
                                hideSeenItem != null && hideSeenItem.viewed)) {
                            MessageHistory.getInstance().insertHideSeenMessage(
                                    fmessageKey.remoteJid.getPhoneRawString(),
                                    fmessageKey.messageID,
                                    dbType,
                                    false
                            );
                            insertedHiddenMessage = true;
                            anySuppressed = true;
                        }
                    }

                    if (insertedHiddenMessage) {
                        HideSeenView.updateAllBubbleViews();
                    }
                    if (anySuppressed) {
                        message.arg1 = -1;
                    }
                }
            };

            for (Method method : usableModernDispatchMethods) {
                XposedBridge.hookMethod(method, modernHook);
            }
        } else {
            Others.propsBoolean.put(19148, true);
            Method receiptMainCallerMethod = null;
            try {
                receiptMainCallerMethod = Unobfuscator.loadReceiptMainCallerMethod(classLoader);
            } catch (Throwable t) {
                XposedBridge.log("WaEnhancer: HideSeen receiptMainCallerMethod lookup failed: " + t.getMessage());
            }

            Method[] receiptCallerMethods = null;
            try {
                receiptCallerMethods = Unobfuscator.loadReceiptCallersMethod(classLoader);
            } catch (Throwable t) {
                XposedBridge.log("WaEnhancer: HideSeen receiptCallerMethods lookup failed: " + t.getMessage());
            }

            if (receiptCallerMethods != null && receiptMainCallerMethod != null) {
                final Method finalMainCallerMethod = receiptMainCallerMethod;
                XC_MethodHook hookCallerMethod = new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                        diagnosticTriggered();
                        Message firstArg = ReflectionUtils.getArg(param.args, Message.class, 0);
                        if (firstArg == null || (firstArg.arg1 != 419 && firstArg.arg1 != 89)) return;
                        Object obj = firstArg.obj;
                        inManualReceiptCheck.set(true);
                        Object checkResult;
                        try {
                            checkResult = finalMainCallerMethod.invoke(null, obj);
                        } finally {
                            inManualReceiptCheck.set(false);
                        }

                        if (checkResult == null) {
                            param.setResult(null);
                        }
                    }
                };

                for (Method m : receiptCallerMethods) {
                    if (m != null) {
                        XposedBridge.hookMethod(m, hookCallerMethod);
                    }
                }
            }
        }

        XposedBridge.hookMethod(receiptMethod, new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                diagnosticTriggered();
                if (param.getResult() == null) return;
                ProtocolTreeNodeWpp protocolTreeNodeWpp = new ProtocolTreeNodeWpp(param.getResult());

                ProtocolTreeNodeWpp.KeyValueWpp typeKV = null;
                for (ProtocolTreeNodeWpp.KeyValueWpp kv : protocolTreeNodeWpp.getAttributes()) {
                    if ("type".equals(kv.getKey())) {
                        typeKV = kv;
                        break;
                    }
                }

                FMessageWpp.Key fmessageKey = generateFMessageKey(protocolTreeNodeWpp);
                if (fmessageKey == null) return;
                // Status receipts are handled by processStatusReadReceipt/HideStatusView.
                if (fmessageKey.remoteJid.isStatus()) return;

                MessageHistory.MessageType dbType = MessageHistory.MessageType.MESSAGE_TYPE;
                FMessageWpp fMessage = fmessageKey.getFMessage();
                if (fMessage != null && fMessage.isViewOnce()) {
                    dbType = MessageHistory.MessageType.VIEW_ONCE_TYPE;
                }

                MessageHistory.MessageSeenItem hideSeenItem = MessageHistory.getInstance().getHideSeenMessage(
                        fmessageKey.remoteJid.getPhoneRawString(),
                        fmessageKey.messageID,
                        dbType
                );

                // Explicit receipt authorization overrides privacy for this message. An old
                // unviewed row is bookkeeping, not permission to cancel all receipt kinds.
                if (hideSeenItem != null && hideSeenItem.viewed) return;

                boolean hideSeen = checkPrivacyAndHideSeen(fmessageKey);
                boolean hideReceipt = checkPrivacyAndHideReceipt(fmessageKey);

                String receiptType = typeKV == null ? null : typeKV.getValue();
                if (hideReceipt) {
                    if (typeKV == null) {
                        protocolTreeNodeWpp.addKeyValue("type", "inactive");
                    } else {
                        typeKV.setValue("inactive");
                    }
                    protocolTreeNodeWpp.removeAllKeyValuesByKey("sts");
                } else if (hideSeen && typeKV != null && "read".equals(typeKV.getValue())) {
                    protocolTreeNodeWpp.removeAllKeyValuesByKey("sts");
                    protocolTreeNodeWpp.removeAllKeyValuesByKey("type");
                }

                Boolean isManual = inManualReceiptCheck.get();
                if (isManual != null && isManual) return;

                if (ReceiptPolicy.recordHidden(hideSeen, hideReceipt, receiptType)) {
                    MessageHistory.getInstance().insertHideSeenMessage(
                            fmessageKey.remoteJid.getPhoneRawString(),
                            fmessageKey.messageID,
                            dbType,
                            false
                    );
                    HideSeenView.updateAllBubbleViews();
                }
            }
        });
    }

    private static boolean hasAndroidMessageParameter(Method method) {
        if (method == null) return false;
        for (Class<?> parameterType : method.getParameterTypes()) {
            if (parameterType == Message.class) return true;
        }
        return false;
    }

    private static FMessageWpp.Key generateFMessageKey(ProtocolTreeNodeWpp node) {
        try {
            ProtocolTreeNodeWpp.KeyValueWpp toKV = null;
            for (ProtocolTreeNodeWpp.KeyValueWpp kv : node.getAttributes()) {
                if ("to".equals(kv.getKey())) {
                    toKV = kv;
                    break;
                }
            }
            if (toKV == null) return null;
            FMessageWpp.UserJid userJid = toKV.getUserJid();
            if (userJid == null || userJid.isNull()) return null;

            ProtocolTreeNodeWpp.KeyValueWpp idKV = null;
            for (ProtocolTreeNodeWpp.KeyValueWpp kv : node.getAttributes()) {
                if ("id".equals(kv.getKey())) {
                    idKV = kv;
                    break;
                }
            }
            if (idKV == null) return null;
            return new FMessageWpp.Key(idKV.getValue(), userJid, false);
        } catch (Exception e) {
            return null;
        }
    }

    private boolean checkPrivacyAndHideReceipt(FMessageWpp.Key fmessageKey) {
        JSONObject privacy = CustomPrivacy.getJSON(fmessageKey.remoteJid.getPhoneNumber());
        boolean customHideReceipt = privacy.optBoolean("HideReceipt", hideReceipt);
        return customHideReceipt || ghostMode;
    }

    private boolean checkPrivacyAndHideSeen(FMessageWpp.Key fmessageKey) {
        JSONObject privacy = CustomPrivacy.getJSON(fmessageKey.remoteJid.getPhoneNumber());
        boolean hideKey = fmessageKey.remoteJid.isGroup() ? hideReadGroup : hideRead;
        return privacy.optBoolean("HideSeen", hideKey) || ghostMode;
    }

    private void hookSenderPlayed() throws Exception {
        Method loadSenderPlayed = Unobfuscator.loadSenderPlayedMethod(classLoader);

        XposedBridge.hookMethod(loadSenderPlayed, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                diagnosticTriggered();
                FMessageWpp fMessage = new FMessageWpp(param.args[0]);
                processSenderPlayed(param, fMessage);
            }
        });
    }

    private void hookSenderPlayedBusiness() throws Exception {
        Method loadSenderPlayedBusiness = Unobfuscator.loadSenderPlayedBusiness(classLoader);

        XposedBridge.hookMethod(loadSenderPlayedBusiness, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                diagnosticTriggered();
                Set<?> set = (Set<?>) param.args[0];
                if (set == null || set.isEmpty()) return;

                FMessageWpp fMessage = new FMessageWpp(set.iterator().next());
                processSenderPlayed(param, fMessage);
            }
        });
    }

    private void processSenderPlayed(XC_MethodHook.MethodHookParam param, FMessageWpp fMessage) {
        int mediaType = fMessage.getMediaType();
        boolean unknown = ReceiptPolicy.suppressUnknownPlayed(mediaType, hideAudioSeen, hideOnceSeen, ghostMode);
        // On demand, "opened" follows the message's read receipt instead of being always hidden.
        boolean onDemand = blueOnReply && fMessage.isViewOnce();
        boolean hide = unknown || shouldHideVoiceNote(mediaType)
                || (onDemand ? !openedAllowed(fMessage) : shouldHideViewOnce(fMessage));
        if (hide) param.setResult(null);

        // A missing identity or a failed local write must not undo suppression.
        try {
            FMessageWpp.Key key = fMessage.getKey();
            if (key == null || key.remoteJid == null || TextUtils.isEmpty(key.messageID)) return;
            String phoneRaw = key.remoteJid.getPhoneRawString();
            if (TextUtils.isEmpty(phoneRaw)) return;
            if (onDemand) {
                MessageHistory.getInstance().insertHideSeenMessage(phoneRaw, key.messageID,
                        MessageHistory.MessageType.VIEW_ONCE_OPENED_TYPE, !hide);
            } else if (hide) {
                MessageHistory.getInstance().insertHideSeenMessage(
                        phoneRaw, key.messageID, MessageHistory.MessageType.MESSAGE_TYPE, false);
            } else if (!hideOnceSeen && !ghostMode && fMessage.isViewOnce()) {
                MessageHistory.getInstance().updateViewedMessage(
                        phoneRaw, key.messageID, MessageHistory.MessageType.VIEW_ONCE_TYPE, true);
                MessageHistory.getInstance().updateViewedMessage(
                        phoneRaw, key.messageID, MessageHistory.MessageType.MESSAGE_TYPE, true);
            }
            HideSeenView.updateAllBubbleViews();
        } catch (RuntimeException failure) {
            diagnosticDegraded();
        }
    }

    /**
     * Whether a received view-once message may report "opened" now. Anything that cannot be
     * established keeps the receipt held.
     */
    public static boolean openedAllowed(FMessageWpp message) {
        HideSeen feature = instance;
        if (feature == null) return false;
        try {
            FMessageWpp.Key key = message.getKey();
            String phoneRaw = key.remoteJid.getPhoneRawString();
            if (TextUtils.isEmpty(phoneRaw) || TextUtils.isEmpty(key.messageID)) return false;
            MessageHistory.MessageSeenItem read = MessageHistory.getInstance().getHideSeenMessage(
                    phoneRaw, key.messageID, MessageHistory.MessageType.VIEW_ONCE_TYPE);
            return ReceiptPolicy.allowOpened(read == null ? null : read.viewed,
                    feature.checkPrivacyAndHideSeen(key) || feature.checkPrivacyAndHideReceipt(key));
        } catch (RuntimeException failure) {
            return false;
        }
    }

    private boolean shouldHideViewOnce(FMessageWpp fMessage) {
        return (hideOnceSeen || ghostMode) && fMessage.isViewOnce();
    }

    private boolean shouldHideVoiceNote(int mediaType) {
        return (hideAudioSeen || ghostMode) && mediaType == MEDIA_TYPE_VOICE_NOTE;
    }

    @NonNull
    @Override
    public String getPluginName() {
        return "Hide Seen";
    }
}
