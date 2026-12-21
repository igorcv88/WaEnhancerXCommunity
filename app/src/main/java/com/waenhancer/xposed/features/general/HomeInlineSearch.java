package com.waenhancer.xposed.features.general;

import com.waenhancer.xposed.utils.PreviewMetrics;
import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.Log;
import android.view.Gravity;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.TextView;


import com.waenhancer.xposed.core.WppCore;
import com.waenhancer.xposed.core.components.FMessageWpp;
import com.waenhancer.xposed.core.components.WaContactWpp;
import com.waenhancer.xposed.core.devkit.Unobfuscator;
import com.waenhancer.xposed.utils.Utils;

import java.lang.reflect.Method;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import com.waenhancer.xposed.features.customization.ChatListClassifier;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

/**
 * Icon-mode search on the existing home chat list. No SearchFragment is created, no native
 * RecyclerView adapter is replaced, and the existing search-bar surface keeps its glass owner.
 * Observe the verified native source. Only project the selected adapter on the UI thread.
 */
final class HomeInlineSearch {

    private static final int ANIMATION_MS = 190;
    private static final int QUERY_DEBOUNCE_MS = 90;
    private static final int SEARCH_GAP_DP = 8;
    private static final String TRACE_TAG = "WAEX/HomeInlineSearch";

    private final ClassLoader loader;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final WeakHashMap<Activity, ActivityState> activities = new WeakHashMap<>();
    private final int searchId;
    private final int innerId;
    private final int listId;
    private final int menuId;
    private final AtomicInteger traceBudget = new AtomicInteger(80);
    private final Map<Object, Boolean> fragments = Collections.synchronizedMap(new WeakHashMap<>());
    private final ExecutorService lookup = Executors.newSingleThreadExecutor();
    private Method updateRows, updateEmpty;
    private Field rowsField, adapterField, rootField;
    private ActivityState searchOwner;

    HomeInlineSearch(ClassLoader loader) {
        this.loader = loader;
        this.searchId = Utils.getID("my_search_bar", "id");
        this.innerId = Utils.getID("search_bar_inner_layout", "id");
        this.listId = Utils.getID("list", "id");
        this.menuId = Utils.getID("menuitem_search", "id");
    }

    boolean install() {
        if (searchId <= 0 || innerId <= 0 || menuId <= 0) return false;
        try {
            Method source = Unobfuscator.loadTabFragmentMethod(loader);
            Class<?> fragment = source.getDeclaringClass();
            if (!fragment.getName().equals("com.whatsapp.conversationslist.ConversationsFragmentKt")
                    || !source.getName().equals("A31")) return false;
            rowsField = XposedHelpers.findField(fragment, "A0b");
            adapterField = XposedHelpers.findField(fragment, "A0G");
            rootField = XposedHelpers.findField(loader.loadClass("androidx.fragment.app.Fragment"), "A0B");
            if (!List.class.isAssignableFrom(rowsField.getType())
                    || !View.class.isAssignableFrom(rootField.getType())) return false;
            // SeparateGroup is the only A31 classifier. A2T creates the bound page. The
            // producer commits its classified rows to A0b, sometimes via an ArrayList copy.
            updateRows = fragment.getDeclaredMethod("A0y", fragment);
            updateEmpty = fragment.getDeclaredMethod("A0V", fragment);
            updateRows.setAccessible(true);
            updateEmpty.setAccessible(true);
            Method createPage = null;
            for (Method m : fragment.getDeclaredMethods()) {
                if (m.getName().equals("A2T") && View.class.isAssignableFrom(m.getReturnType())
                        && !Modifier.isStatic(m.getModifiers())) createPage = m;
            }
            if (createPage == null) return false;
            XposedBridge.hookMethod(createPage, new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam param) {
                    if (!param.hasThrowable()) fragments.put(param.thisObject, Boolean.TRUE);
                }
            });
            // A32 calls A0y after assigning A0b and before notifying. Never change A31
            // globally. Our own A0y dispatch is a no-op here because the list is owned.
            XposedBridge.hookMethod(updateRows, new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam param) {
                    if (Looper.myLooper() != Looper.getMainLooper()) return;
                    ActivityState state = searchOwner;
                    if (state != null && state.active != null && state.active.fragment == param.args[0])
                        state.active.observe(true);
                }
            });
            Class<?> home = WppCore.getHomeActivityClass(loader);
            XposedHelpers.findAndHookMethod(home, "onCreate", android.os.Bundle.class, new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam param) {
                    if (param.thisObject instanceof Activity) attach((Activity) param.thisObject);
                }
            });
            Method resume = nearest(home, "onResume");
            if (resume != null) {
                XposedBridge.hookMethod(resume, com.waenhancer.xposed.core.HostHooks.scopedTo(home, resume, new XC_MethodHook() {
                    @Override protected void afterHookedMethod(MethodHookParam param) {
                        if (param.thisObject instanceof Activity) attach((Activity) param.thisObject);
                    }
                }));
            }
            Method pause = nearest(home, "onPause");
            if (pause != null) {
                XposedBridge.hookMethod(pause, com.waenhancer.xposed.core.HostHooks.scopedTo(home, pause, new XC_MethodHook() {
                    @Override protected void beforeHookedMethod(MethodHookParam param) {
                        ActivityState state = activities.get(param.thisObject);
                        if (state != null) {
                            state.retry++;
                            collapse(state, false);
                        }
                    }
                }));
            }
            Method destroy = nearest(home, "onDestroy");
            if (destroy != null) {
                XposedBridge.hookMethod(destroy, com.waenhancer.xposed.core.HostHooks.scopedTo(home, destroy, new XC_MethodHook() {
                    @Override protected void beforeHookedMethod(MethodHookParam param) {
                        if (param.thisObject instanceof Activity) detach((Activity) param.thisObject);
                    }
                }));
            }
            com.waenhancer.xposed.core.HostHooks.hookNearest(home, "onPrepareOptionsMenu", Menu.class, new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam param) {
                    if (!(param.thisObject instanceof Activity)) return;
                    MenuItem item = ((Menu) param.args[0]).findItem(menuId);
                    if (item == null) return;
                    item.setVisible(true);
                    Activity activity = (Activity) param.thisObject;
                    item.setOnMenuItemClickListener(clicked -> toggle(activity));
                }
            });
            Method selected = nearest(home, "onOptionsItemSelected", MenuItem.class);
            if (selected != null) {
                XposedBridge.hookMethod(selected, com.waenhancer.xposed.core.HostHooks.scopedTo(home, selected, new XC_MethodHook() {
                    @Override protected void beforeHookedMethod(MethodHookParam param) {
                        if (!(param.thisObject instanceof Activity) || !(param.args[0] instanceof MenuItem)) return;
                        if (((MenuItem) param.args[0]).getItemId() == menuId
                                && toggle((Activity) param.thisObject)) param.setResult(true);
                    }
                }));
            }
            keepSearchMenuAvailable();
            return true;
        } catch (Throwable t) {
            XposedBridge.log("[WAEX/HomeInlineSearch] compatibility unavailable; native search retained: " + t);
            return false;
        }
    }

    private void trace(String event, String metadata) {
        if (traceBudget.getAndDecrement() > 0) {
            // Counts, class names and UI state only. Never log queries, names or JIDs.
            Log.i(TRACE_TAG, event + " " + metadata);
        }
    }

    /** Nearest declaration in Home's hierarchy (2.26.46.82 moved most callbacks to HomeActivityKt). */
    private static Method nearest(Class<?> owner, String name, Class<?>... parameters) {
        try { return com.waenhancer.xposed.core.HostHooks.nearestDeclared(owner, name, parameters); }
        catch (NoSuchMethodException ignored) { return null; }
    }

    /** WhatsApp creates the search action only for certain page IDs on some builds. */
    private void keepSearchMenuAvailable() {
        try {
            Method prepare = Unobfuscator.loadAddOptionSearchBarMethod(loader);
            Field page = Unobfuscator.loadGetCurrentPageInHomeField(loader);
            if (page.getType() != int.class) return;
            page.setAccessible(true);
            XposedBridge.hookMethod(prepare, new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    Object owner = Modifier.isStatic(param.method.getModifiers())
                            ? (param.args.length > 0 ? param.args[0] : null) : param.thisObject;
                    if (owner == null) return;
                    int original = page.getInt(owner);
                    param.setObjectExtra("inline-page-owner", owner);
                    param.setObjectExtra("inline-page-original", original);
                    page.setInt(owner, 1);
                }

                @Override protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    Object owner = param.getObjectExtra("inline-page-owner");
                    Object original = param.getObjectExtra("inline-page-original");
                    if (owner != null && original instanceof Integer) {
                        page.setInt(owner, (Integer) original);
                    }
                }
            });
        } catch (Throwable ignored) {
            // Some builds already include the icon. Leave their menu lifecycle unchanged.
        }
    }

    private void attach(Activity activity) {
        ActivityState state = activities.get(activity);
        if (state != null) {
            scheduleScan(state);
            return;
        }
        View root = activity.getWindow() == null ? null : activity.getWindow().getDecorView();
        if (root == null) return;
        state = new ActivityState(activity, root);
        activities.put(activity, state);
        final ActivityState installed = state;
        state.scan = () -> scan(installed);
        state.layoutListener = () -> scheduleScan(installed);
        root.getViewTreeObserver().addOnGlobalLayoutListener(state.layoutListener);
        root.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            @Override public boolean onPreDraw() {
                if (root.getViewTreeObserver().isAlive()) {
                    root.getViewTreeObserver().removeOnPreDrawListener(this);
                }
                scan(installed);
                // A newly collapsed native bar needs another layout before presentation.
                return installed.rows.isEmpty();
            }
        });
        scheduleScan(state);
    }

    private void detach(Activity activity) {
        ActivityState state = activities.remove(activity);
        if (state == null) return;
        if (state.layoutListener != null && state.root.getViewTreeObserver().isAlive()) {
            state.root.getViewTreeObserver().removeOnGlobalLayoutListener(state.layoutListener);
        }
        main.removeCallbacks(state.scan);
        collapse(state, false);
        for (SearchRow row : state.rows.values()) row.restore();
        state.rows.clear();
    }

    private void scheduleScan(ActivityState state) {
        if (state.scheduled) return;
        state.scheduled = true;
        main.postDelayed(state.scan, 32);
    }

    private void scan(ActivityState state) {
        state.scheduled = false;
        if (!state.root.isAttachedToWindow() || state.activity.isFinishing()) return;
        if (activities.get(state.activity) != state) return;
        if (state.active != null && !state.active.attached()) collapse(state, false);
        state.rows.entrySet().removeIf(item -> {
            if (item.getKey().isAttachedToWindow()) return false;
            item.getValue().restore();
            return true;
        });
        View pager = state.root.findViewById(Utils.getID("pager_holder", "id"));
        if (pager == null) return;
        List<View> found = new ArrayList<>();
        collect(pager, found, 0);
        for (View nativeRow : found) {
            if (state.rows.containsKey(nativeRow) || !(nativeRow instanceof FrameLayout)) continue;
            View inner = nativeRow.findViewById(innerId);
            if (inner == null || !inner.isAttachedToWindow()) continue;
            SearchRow row = new SearchRow(state, (FrameLayout) nativeRow, inner);
            state.rows.put(nativeRow, row);
            row.configure();
            trace("pill-bound", "nativeTextCount=" + row.countNativeText());
        }
        if (state.active != null) {
            state.active.positionEditor();
            state.active.hideNativePlaceholders();
        }
    }

    private void collect(View view, List<View> found, int depth) {
        if (depth > 13 || found.size() >= 6) return;
        if (view.getId() == searchId) {
            found.add(view);
            return;
        }
        if (!(view instanceof ViewGroup)) return;
        ViewGroup group = (ViewGroup) view;
        for (int i = 0; i < group.getChildCount(); i++) collect(group.getChildAt(i), found, depth + 1);
    }

    /** Returns false if native search must handle the click because no supported pill is present. */
    private boolean toggle(Activity activity) {
        ActivityState state = activities.get(activity);
        if (state == null) {
            attach(activity);
            state = activities.get(activity);
        }
        if (state == null || state.fallback) return false;
        scan(state);
        long now = SystemClock.uptimeMillis();
        // A single action can traverse both MenuItemClickListener and onOptionsItemSelected.
        // Consume that second dispatch without reversing the first toggle.
        if (HomeSearchActionPolicy.isDuplicate(now, state.lastActionAt)) return true;
        if (state.active != null) {
            state.lastActionAt = now;
            trace("icon-toggle", "state=close");
            collapse(state, true);
            return true;
        }
        SearchRow target = visibleRow(state);
        if (target == null) {
            if (!state.mounting) return false;
            ActivityState waiting = state;
            long ticket = ++waiting.retry;
            waiting.lastActionAt = now;
            waiting.root.postOnAnimation(() -> {
                if (activities.get(activity) != waiting || ticket != waiting.retry || waiting.active != null) return;
                scan(waiting);
                SearchRow ready = visibleRow(waiting);
                if (ready != null) open(waiting, ready);
                else {
                    waiting.lastActionAt = -1;
                    waiting.fallback = true;
                    try { activity.getWindow().performPanelIdentifierAction(android.view.Window.FEATURE_OPTIONS_PANEL, menuId, 0); }
                    finally { waiting.fallback = false; }
                }
            });
            return true;
        }
        state.lastActionAt = now;
        open(state, target);
        return true;
    }

    private void open(ActivityState state, SearchRow target) {
        Activity activity = state.activity;
        state.retry++;
        if (searchOwner != null && searchOwner != state) collapse(searchOwner, false);
        trace("icon-toggle", "state=open");
        state.active = target;
        searchOwner = state;
        target.row.animate().cancel();
        target.row.setVisibility(View.VISIBLE);
        target.positionEditor();
        target.row.post(() -> { if (target.owner.active == target) target.positionEditor(); });
        target.row.setAlpha(0f);
        target.row.setTranslationY(-dp(activity, 7));
        target.row.animate().alpha(1f).translationY(0).setDuration(ANIMATION_MS).start();
        target.startPlaceholderGuard();
        target.editor.setVisibility(View.VISIBLE);
        if (PreviewMetrics.ENABLED) PreviewMetrics.emit(PreviewMetrics.Event.S01, 1, target.page.getWidth(), target.page.getHeight());
        focus(target);
        registerBack(state);
    }


    private SearchRow visibleRow(ActivityState state) {
        // Bind by fragment root and native adapter, independent of the module RecyclerView loader.
        state.mounting = false;
        Object[] candidates;
        synchronized (fragments) { candidates = fragments.keySet().toArray(); }
        for (Object fragment : candidates) {
            if (fragment == null) continue;
            try {
                View root = (View) rootField.get(fragment);
                Object adapter = adapterField.get(fragment);
                if (root == null || adapter == null || !currentPage(root, state)) continue;
                if (nativeSearch(adapter)) continue;
                state.mounting = true;
                View list = listId > 0 ? root.findViewById(listId) : null;
                if (!bound(list, adapter) && !containsAdapter(root, adapter, 0)) continue;
                SearchRow row = state.rows.get(root.findViewById(searchId));
                if (row == null || !(rowsField.get(fragment) instanceof List<?> rows)) continue;
                row.page = root;
                row.fragment = fragment;
                row.adapter = adapter;
                row.projection = new InlineProjection(rows);
                return row;
            } catch (Throwable ignored) { /* A different page can coexist in the pager. */ }
        }
        return null;
    }

    private static boolean nativeSearch(Object adapter) {
        Object filter = XposedHelpers.callMethod(adapter, "AwO");
        if (filter == null) return false;
        Object constraint = XposedHelpers.getObjectField(filter, "A01");
        return constraint instanceof CharSequence text && text.length() != 0;
    }

    private static boolean bound(View view, Object adapter) {
        if (view == null) return false;
        try { return XposedHelpers.callMethod(view, "getAdapter") == adapter; }
        catch (Throwable ignored) { return false; }
    }

    private static boolean containsAdapter(View view, Object adapter, int depth) {
        if (!(view instanceof ViewGroup group) || depth > 14) return false;
        if (bound(view, adapter)) return true;
        for (int i = 0; i < group.getChildCount(); i++) {
            if (containsAdapter(group.getChildAt(i), adapter, depth + 1)) return true;
        }
        return false;
    }

    private static boolean currentPage(View root, ActivityState state) {
        if (!root.isShown() || root.getRootView() != state.root.getRootView()) return false;
        Rect visible = state.visible;
        return root.getGlobalVisibleRect(visible) && visible.width() * 2 > root.getWidth();
    }

    private void focus(SearchRow target) {
        target.editor.requestFocus();
        target.editor.post(() -> {
            if (target.owner.active != target || !target.editor.isAttachedToWindow()) return;
            EditText editor = target.editor;
            InputMethodManager keyboard = (InputMethodManager) editor.getContext()
                    .getSystemService(Context.INPUT_METHOD_SERVICE);
            if (keyboard != null) keyboard.showSoftInput(editor, InputMethodManager.SHOW_IMPLICIT);
        });
    }

    private void collapse(ActivityState state, boolean animate) {
        SearchRow target = state.active;
        if (target == null) return;
        state.active = null;
        // Inactive editors must not write global search state, including when cleared below.
        if (searchOwner == state) {
            searchOwner = null;
        }
        if (PreviewMetrics.ENABLED) PreviewMetrics.emit(PreviewMetrics.Event.S01, 0, 0, 0);
        target.release();
        unregisterBack(state);
        InputMethodManager keyboard = (InputMethodManager) state.activity
                .getSystemService(Context.INPUT_METHOD_SERVICE);
        if (keyboard != null) keyboard.hideSoftInputFromWindow(target.editor.getWindowToken(), 0);
        target.editor.clearFocus();
        target.editor.setText("");
        target.editor.setVisibility(View.GONE);
        target.stopPlaceholderGuard();
        target.restoreNativePlaceholders();
        if (animate) {
            target.row.animate().cancel();
            target.row.animate().alpha(0f).translationY(-dp(state.activity, 7))
                    .setDuration(ANIMATION_MS).withEndAction(() -> {
                        if (state.active != target) target.row.setVisibility(View.GONE);
                    }).start();
        } else {
            target.row.animate().cancel();
            target.row.setVisibility(View.GONE);
            target.row.setAlpha(1f);
            target.row.setTranslationY(0f);
        }
    }

    private static boolean matches(Object jid, String requested, Map<String, String> titles) {
        try {
            Object raw = XposedHelpers.callMethod(jid, "getRawString");
            if (!(raw instanceof String)) return false;
            String rawJid = (String) raw;
            String title = titles.get(rawJid);
            if (title == null) {
                FMessageWpp.UserJid user = new FMessageWpp.UserJid(jid);
                if (rawJid.endsWith("@g.us") || rawJid.endsWith("@broadcast")) {
                    WaContactWpp chat = WaContactWpp.getWaContactFromJid(user);
                    if (chat != null) title = chat.getDisplayName();
                }
                if (title == null || title.isEmpty()) title = WppCore.getContactName(user);
                if (title.isEmpty() || "Whatsapp Contact".equals(title)) {
                    WaContactWpp contact = WaContactWpp.getWaContactFromJid(user);
                    if (contact != null && contact.getDisplayName() != null) title = contact.getDisplayName();
                }
                if (title != null && !title.isEmpty() && !"Whatsapp Contact".equals(title)) titles.put(rawJid, title);
            }
            return HomeInlineSearchMatcher.matches(requested, title, rawJid, rawJid);
        } catch (Throwable ignored) {
            return false; // Leave the native source intact for clear and retry.
        }
    }

    private static int dp(Context context, int value) {
        return (int) (value * context.getResources().getDisplayMetrics().density + .5f);
    }

    private static final class ActivityState {
        final Rect visible = new Rect();
        final Activity activity;
        final View root;
        Runnable scan;
        final WeakHashMap<View, SearchRow> rows = new WeakHashMap<>();
        ViewTreeObserver.OnGlobalLayoutListener layoutListener;
        SearchRow active;
        boolean scheduled, mounting, fallback;
        long retry;
        long lastActionAt = -1;
        android.window.OnBackInvokedCallback back;

        ActivityState(Activity activity, View root) {
            this.activity = activity;
            this.root = root;
        }
    }

    private final class SearchRow {

        Object fragment, adapter;
        View page;
        InlineProjection projection;
        Runnable pending;
        String query = "";
        Map<String, String> titles = new HashMap<>();

        void updateQuery(String value) {
            if (projection == null) return;
            query = value;
            long ticket = projection.edit();
            if (pending != null) main.removeCallbacks(pending);
            if (PreviewMetrics.ENABLED) PreviewMetrics.emit(PreviewMetrics.Event.S02, ticket, value.length(), projection.source().size());
            pending = () -> publish(ticket);
            main.postDelayed(pending, value.isEmpty() ? 0 : QUERY_DEBOUNCE_MS);
        }

        boolean attached() {
            try {
                return page != null && currentPage(page, owner) && row.isAttachedToWindow()
                        && rootField.get(fragment) == page && adapterField.get(fragment) == adapter;
            } catch (Throwable ignored) { return false; }
        }

        void observe() { observe(false); }

        void observe(boolean producerWillNotify) {
            if (!attached()) { collapse(owner, false); return; }
            try {
                if (rowsField.get(fragment) instanceof List<?> rows && !projection.owns(rows)) {
                    if (nativeSearch(adapter)) { collapse(owner, false); return; }
                    if (producerWillNotify && !query.isEmpty()) {
                        List<?> interim = projection.rebase(rows);
                        if (interim != null && interim != rows) rowsField.set(fragment, interim);
                    } else {
                        projection.replace(rows);
                    }
                    titles = new HashMap<>();
                    if (!query.isEmpty()) {
                        if (pending != null) main.removeCallbacks(pending);
                        publish(projection.edit());
                    }
                }
            } catch (Throwable failure) { collapse(owner, false); }
        }

        void publish(long ticket) {
            InlineProjection session = projection;
            if (owner.active != this || session == null || !session.current(ticket)) return;
            String requested = query;
            if (requested.isEmpty()) {
                commit(session, ticket, null);
                return;
            }
            List<?> snapshot = session.source();
            Map<String, String> index = titles; // confined to the single lookup worker
            lookup.execute(() -> {
                IdentityHashMap<Object, Boolean> hits = new IdentityHashMap<>();
                for (Object item : snapshot) {
                    if (!session.current(ticket)) return;
                    Object jid = ChatListClassifier.jidOf(item);
                    if (jid != null && matches(jid, requested, index)) hits.put(item, Boolean.TRUE);
                }
                main.post(() -> commit(session, ticket, hits));
            });
        }

        void notifyRows() {
            try { updateRows.invoke(null, fragment); }
            catch (Throwable error) { trace("row-state", error.getClass().getSimpleName()); }
            XposedHelpers.callMethod(adapter, "notifyDataSetChanged");
            try { updateEmpty.invoke(null, fragment); }
            catch (Throwable error) { trace("empty-state", error.getClass().getSimpleName()); }
        }

        void commit(InlineProjection session, long ticket, IdentityHashMap<Object, Boolean> hits) {
            if (session != projection) return;
            if (owner.active != this || projection == null || !projection.current(ticket)) return;
            if (!attached()) { collapse(owner, false); return; }
            try {
                List<?> rows = (List<?>) rowsField.get(fragment);
                if (rows == null) return;
                if (!projection.owns(rows)) { observe(); return; }
                String requested = query;
                if (nativeSearch(adapter)) { collapse(owner, false); return; }
                List<?> result = projection.project(ticket, rows, hits == null ? null : hits::containsKey);
                if (result == null || rowsField.get(fragment) != rows || !projection.current(ticket)) return;
                if (result != rows) {
                    rowsField.set(fragment, result);
                    try { notifyRows(); }
                    catch (Throwable error) {
                        if (rowsField.get(fragment) == result) rowsField.set(fragment, projection.restore(result));
                        throw error;
                    }
                }
                if (PreviewMetrics.ENABLED) PreviewMetrics.emit(PreviewMetrics.Event.S03, ticket, requested.length(), result.size());
                trace("projection", "queryLength=" + requested.length() + " rows=" + result.size()
                        + " generation=" + ticket);
            } catch (Throwable failure) {
                trace("projection-failed", failure.getClass().getSimpleName());
                collapse(owner, false);
            }
        }

        void release() {
            if (pending != null) main.removeCallbacks(pending);
            pending = null;
            try {
                if (projection != null && fragment != null && rowsField.get(fragment) instanceof List<?> rows) {
                    List<?> restored = projection.restore(rows);
                    if (restored != rows) {
                        rowsField.set(fragment, restored);
                        if (adapterField.get(fragment) == adapter && page.isAttachedToWindow()) notifyRows();
                    }
                }
            } catch (Throwable failure) { trace("restore-failed", failure.getClass().getSimpleName()); }
            fragment = adapter = null;
            page = null;
            projection = null;
            titles = new HashMap<>();
            query = "";
        }

        final ActivityState owner;
        final FrameLayout row;
        final View inner;
        final View touchGuard;
        final EditText editor;
        final android.widget.ImageButton clear;
        final int nativeMargin, nativeVisibility;
        final WeakHashMap<TextView, NativeTextState> nativeText = new WeakHashMap<>();
        ViewTreeObserver.OnPreDrawListener placeholderGuard;

        SearchRow(ActivityState owner, FrameLayout row, View inner) {
            this.owner = owner;
            this.row = row;
            this.inner = inner;
            this.touchGuard = new View(row.getContext());
            this.editor = new EditText(row.getContext());
            this.clear = new android.widget.ImageButton(row.getContext());
            this.nativeVisibility = row.getVisibility();
            this.nativeMargin = row.getLayoutParams() instanceof ViewGroup.MarginLayoutParams
                    ? ((ViewGroup.MarginLayoutParams) row.getLayoutParams()).topMargin : 0;
        }

        void configure() {
            editor.setSingleLine(true);
            editor.setTextSize(16);
            editor.setTextColor(Color.WHITE);
            editor.setHintTextColor(0xff8696a0);
            editor.setHint("Search conversations");
            editor.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
            editor.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
            editor.setBackground(new ColorDrawable(Color.TRANSPARENT));
            editor.setPadding(0, 0, 0, 0);
            editor.setVisibility(View.GONE);
            touchGuard.setClickable(true);
            touchGuard.setContentDescription("Search conversations");
            touchGuard.setOnClickListener(v -> focus(this));
            // This layer sits above WhatsApp's native search click targets, preventing the
            // SearchFragment transition while leaving the native glass pill underneath.
            row.addView(touchGuard, new FrameLayout.LayoutParams(1, 1, Gravity.TOP | Gravity.START));
            row.addView(editor, new FrameLayout.LayoutParams(1, 1, Gravity.TOP | Gravity.START));
            clear.setImageResource(android.R.drawable.ic_menu_close_clear_cancel);
            clear.setBackgroundColor(Color.TRANSPARENT);
            clear.setContentDescription("Clear search");
            clear.setVisibility(View.GONE);
            clear.setOnClickListener(v -> {
                if (owner.active != this) return;
                editor.setText("");
                focus(this);
            });
            row.addView(clear, new FrameLayout.LayoutParams(1, 1, Gravity.TOP | Gravity.START));
            editor.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                    clear.setVisibility(s.length() > 0 ? View.VISIBLE : View.GONE);
                    if (searchOwner == owner && owner.active == SearchRow.this) updateQuery(s.toString());
                }
                @Override public void afterTextChanged(Editable s) { }
            });

            if (row.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
                ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) row.getLayoutParams();
                lp.topMargin = nativeMargin + dp(row.getContext(), SEARCH_GAP_DP);
                row.setLayoutParams(lp);
            }
            row.setVisibility(View.GONE);
        }

        void reserveIcons(View view, int origin, int[] span) {
            if (view.getVisibility() != View.VISIBLE || view == editor || view == touchGuard) return;
            if (view instanceof ViewGroup group) {
                for (int i = 0; i < group.getChildCount(); i++) reserveIcons(group.getChildAt(i), origin, span);
            } else if (view instanceof android.widget.ImageView && view.getWidth() > 0) {
                int[] location = new int[2];
                view.getLocationInWindow(location);
                int x = location[0] - origin;
                int gap = dp(row.getContext(), 6);
                if (2 * x + view.getWidth() < inner.getWidth()) span[0] = Math.max(span[0], x + view.getWidth() + gap);
                else span[1] = Math.min(span[1], x - gap);
            }
        }

        void positionEditor() {
            if (inner.getWidth() == 0 || inner.getHeight() == 0) return;
            int[] origin = new int[2];
            int[] innerPosition = new int[2];
            row.getLocationInWindow(origin);
            inner.getLocationInWindow(innerPosition);
            int inset = dp(row.getContext(), 12);
            int[] span = {Math.max(inset, inner.getPaddingLeft()),
                    inner.getWidth() - Math.max(inset, inner.getPaddingRight())};
            reserveIcons(inner, innerPosition[0], span);
            boolean rtl = row.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
            int clearSize = Math.min(dp(row.getContext(), 48), inner.getHeight());
            if (rtl) span[0] = Math.max(span[0], clearSize);
            else span[1] = Math.min(span[1], inner.getWidth() - clearSize);
            int available = span[1] - span[0];
            if (available <= 0) return;
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) editor.getLayoutParams();
            int offset = innerPosition[0] - origin[0];
            int guardStart = (rtl ? row.getWidth() - offset - inner.getWidth() : offset) - row.getPaddingStart();
            int left = guardStart + (rtl ? inner.getWidth() - span[1] : span[0]);
            int top = innerPosition[1] - origin[1] - row.getPaddingTop();
            if (lp.width != available || lp.height != inner.getHeight()
                    || lp.getMarginStart() != left || lp.topMargin != top) {
                lp.width = available;
                lp.height = inner.getHeight();
                lp.setMarginStart(left);
                lp.topMargin = top;
                editor.setLayoutParams(lp);
            }
            FrameLayout.LayoutParams guard = (FrameLayout.LayoutParams) touchGuard.getLayoutParams();
            FrameLayout.LayoutParams clearLp = (FrameLayout.LayoutParams) clear.getLayoutParams();
            int clearStart = guardStart + inner.getWidth() - clearSize;
            if (clearLp.width != clearSize || clearLp.height != inner.getHeight()
                    || clearLp.getMarginStart() != clearStart || clearLp.topMargin != top) {
                clearLp.width = clearSize;
                clearLp.height = inner.getHeight();
                clearLp.setMarginStart(clearStart);
                clearLp.topMargin = top;
                clear.setLayoutParams(clearLp);
            }
            int guardLeft = guardStart;
            if (guard.width != inner.getWidth() || guard.height != inner.getHeight()
                    || guard.getMarginStart() != guardLeft || guard.topMargin != top) {
                guard.width = inner.getWidth();
                guard.height = inner.getHeight();
                guard.setMarginStart(guardLeft);
                guard.topMargin = top;
                touchGuard.setLayoutParams(guard);
            }
        }

        void startPlaceholderGuard() {
            hideNativePlaceholders();
            if (placeholderGuard != null) return;
            placeholderGuard = () -> {
                if (owner.active == this) observe();
                if (owner.active == this && row.getVisibility() == View.VISIBLE) hideNativePlaceholders();
                return true;
            };
            row.getViewTreeObserver().addOnPreDrawListener(placeholderGuard);
        }

        void stopPlaceholderGuard() {
            if (placeholderGuard == null) return;
            if (row.getViewTreeObserver().isAlive()) {
                row.getViewTreeObserver().removeOnPreDrawListener(placeholderGuard);
            }
            placeholderGuard = null;
        }

        void hideNativePlaceholders() {
            List<TextView> labels = new ArrayList<>();
            findNativeText(inner, labels, 0);
            for (TextView label : labels) {
                if (label == editor || label.getVisibility() == View.GONE) continue;
                if (!nativeText.containsKey(label)) {
                    if (label.getVisibility() != View.VISIBLE) continue;
                    nativeText.put(label, new NativeTextState(label));
                }
                if (label.getVisibility() != View.INVISIBLE) label.setVisibility(View.INVISIBLE);
                if (label.getAlpha() != 0f) label.setAlpha(0f);
            }
        }

        int countNativeText() {
            List<TextView> labels = new ArrayList<>();
            findNativeText(inner, labels, 0);
            return labels.size();
        }

        void restoreNativePlaceholders() {
            for (Map.Entry<TextView, NativeTextState> entry : new ArrayList<>(nativeText.entrySet())) {
                TextView label = entry.getKey();
                if (label == null) continue;
                NativeTextState old = entry.getValue();
                // A native removal must win; never resurrect a WhatsApp-hidden label.
                if (label.getVisibility() != View.GONE) label.setVisibility(old.visibility);
                label.setAlpha(old.alpha);
            }
            nativeText.clear();
        }

        private void findNativeText(View node, List<TextView> labels, int depth) {
            if (depth > 6) return;
            if (node instanceof TextView) labels.add((TextView) node);
            if (!(node instanceof ViewGroup)) return;
            ViewGroup group = (ViewGroup) node;
            for (int i = 0; i < group.getChildCount(); i++) {
                findNativeText(group.getChildAt(i), labels, depth + 1);
            }
        }

        void restore() {
            row.animate().cancel();
            stopPlaceholderGuard();
            restoreNativePlaceholders();
            row.setVisibility(nativeVisibility);
            row.removeView(clear);
            row.removeView(editor);
            row.removeView(touchGuard);
            if (row.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
                ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) row.getLayoutParams();
                lp.topMargin = nativeMargin;
                row.setLayoutParams(lp);
            }
        }
    }

    private static final class NativeTextState {
        final int visibility;
        final float alpha;

        NativeTextState(TextView view) {
            visibility = view.getVisibility();
            alpha = view.getAlpha();
        }
    }

    private void registerBack(ActivityState state) {
        if (Build.VERSION.SDK_INT < 33 || state.back != null) return;
        try {
            state.back = () -> {
                SearchRow active = state.active;
                android.view.WindowInsets insets = active == null ? null : active.editor.getRootWindowInsets();
                if (active != null && insets != null
                        && insets.isVisible(android.view.WindowInsets.Type.ime())) {
                    InputMethodManager keyboard = (InputMethodManager) state.activity
                            .getSystemService(Context.INPUT_METHOD_SERVICE);
                    if (keyboard != null) keyboard.hideSoftInputFromWindow(active.editor.getWindowToken(), 0);
                    else collapse(state, true);
                } else {
                    collapse(state, true);
                }
            };
            state.activity.getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, state.back);
        } catch (Throwable ignored) { state.back = null; }
    }

    private void unregisterBack(ActivityState state) {
        if (Build.VERSION.SDK_INT < 33 || state.back == null) return;
        try { state.activity.getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(state.back); }
        catch (Throwable ignored) { }
        state.back = null;
    }
}
