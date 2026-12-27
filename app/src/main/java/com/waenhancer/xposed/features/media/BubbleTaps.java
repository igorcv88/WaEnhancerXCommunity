package com.waenhancer.xposed.features.media;

import android.app.Activity;
import android.graphics.Rect;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.AbsListView;

import com.waenhancer.R;
import com.waenhancer.library.core.BubbleTapPolicy;
import com.waenhancer.xposed.utils.Utils;

import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

/**
 * Opens a view-once bubble whose tap never reached its click listener, and logs every tap on one.
 *
 * <p>The gesture is read from the activity, before any view can take it, and never consumed. When
 * the bubble under the finger did not open its copy, {@link BubbleTapPolicy} decides whether this
 * was a lost tap. The log line names view ids and classes only, never message content.</p>
 */
final class BubbleTaps {
    /** The bubble's own click is posted on release; this lets it run first. */
    private static final long OWN_CLICK_MS = 120L;

    private static final class Entry {
        final String message;
        final ViewGroup row;
        final Runnable open;

        Entry(String message, ViewGroup row, Runnable open) {
            this.message = message;
            this.row = row;
            this.open = open;
        }
    }

    /** One gesture that started on a bubble. */
    private static final class Down {
        final View bubble;
        final Entry entry;
        final float x, y;
        final long time;
        final BubbleTapPolicy.Gesture gesture = new BubbleTapPolicy.Gesture();
        boolean multiTouch;
        float distance;
        String receiver = "unknown";
        String cover = "none";

        Down(View bubble, Entry entry, MotionEvent event) {
            this.bubble = bubble;
            this.entry = entry;
            this.x = event.getX();
            this.y = event.getY();
            this.time = event.getDownTime();
        }
    }

    // Main thread only.
    /**
     * The entry is a tag of its bubble and not a map value: it refers to the row, which refers to
     * the bubble, and would keep a discarded row alive.
     */
    private static final Set<View> BUBBLES = Collections.newSetFromMap(new WeakHashMap<>());
    private static final Map<AbsListView, long[]> LISTS = new WeakHashMap<>();
    private static Down down;
    private static long lastOpen;
    private static boolean failed;

    private BubbleTaps() {
    }

    static void install() {
        XposedHelpers.findAndHookMethod(Activity.class, "dispatchTouchEvent", MotionEvent.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (BUBBLES.isEmpty() && down == null) return;
                guarded(() -> before((Activity) param.thisObject, (MotionEvent) param.args[0]));
            }

            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                if (down == null) return;
                guarded(() -> after((Activity) param.thisObject, (MotionEvent) param.args[0]));
            }
        });
    }

    /** @param message stable identity of the bubble's message, so a rebind during a tap is harmless */
    static void register(View bubble, ViewGroup row, String message, Runnable open) {
        bubble.setTag(R.id.wae_library_tap_tag, new Entry(message, row, open));
        BUBBLES.add(bubble);
        bubble.post(() -> guarded(() -> watch(listOf(bubble))));
    }

    static void unregister(View bubble) {
        BUBBLES.remove(bubble);
    }

    private static Entry entryOf(View bubble) {
        return (Entry) bubble.getTag(R.id.wae_library_tap_tag);
    }

    /** @return {@code false} when the same tap already opened a copy */
    static boolean claimOpen() {
        long now = SystemClock.uptimeMillis();
        if (now - lastOpen < 300L) return false;
        lastOpen = now;
        return true;
    }

    /** Touch handling of the host must survive any failure here. */
    private static void guarded(Runnable work) {
        try {
            work.run();
        } catch (Throwable failure) {
            down = null;
            if (failed) return;
            failed = true;
            XposedBridge.log("[WAEX] MediaLibraryTap failed: " + failure.getClass().getSimpleName());
        }
    }

    private static void before(Activity activity, MotionEvent event) {
        if (event.getActionMasked() != MotionEvent.ACTION_DOWN) return;
        down = null;
        View root = activity.getWindow().getDecorView();
        View bubble = bubbleAt(root, event.getX(), event.getY());
        if (bubble == null) return;
        Down next = new Down(bubble, entryOf(bubble), event);
        AbsListView list = listOf(bubble);
        long[] motion = list == null ? null : LISTS.get(list);
        if (motion != null && motion[1] > 0) next.gesture.stillForMs = next.time - motion[1];
        next.gesture.selecting = isSelecting(root);
        next.gesture.bubbleArea = (long) bubble.getWidth() * bubble.getHeight();
        View cover = cover(bubble, root, Math.round(next.x), Math.round(next.y));
        if (cover != null) {
            next.cover = nameOf(cover);
            next.gesture.coverArea = Math.max(1L, (long) cover.getWidth() * cover.getHeight());
            next.gesture.coveredOutsideList = list != null && !isInside(cover, list);
        }
        down = next;
    }

    private static void after(Activity activity, MotionEvent event) {
        Down current = down;
        current.distance = Math.max(current.distance,
                (float) Math.hypot(event.getX() - current.x, event.getY() - current.y));
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                readReceiver(current, activity.getWindow().getDecorView());
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
                current.multiTouch = true;
                break;
            case MotionEvent.ACTION_CANCEL:
            case MotionEvent.ACTION_UP:
                down = null;
                finish(activity, current, event);
                break;
            default:
                break;
        }
    }

    private static void finish(Activity activity, Down tap, MotionEvent event) {
        View root = activity.getWindow().getDecorView();
        View bubble = bubbleAt(root, event.getX(), event.getY());
        Entry entry = bubble == null ? null : entryOf(bubble);
        long duration = event.getEventTime() - tap.time;
        tap.gesture.tap = BubbleTapPolicy.isTap(entry != null && entry.message.equals(tap.entry.message),
                event.getActionMasked() == MotionEvent.ACTION_CANCEL, tap.multiTouch, tap.distance,
                ViewConfiguration.get(activity).getScaledTouchSlop(), duration, ViewConfiguration.getLongPressTimeout());
        if (!tap.gesture.tap) return; // scrolling over a bubble is not worth a line
        boolean rebound = bubble != tap.bubble;
        MediaLibraryHook.MAIN.postDelayed(() -> guarded(() -> {
            tap.gesture.opened = lastOpen >= tap.time;
            tap.gesture.windowFocused = activity.hasWindowFocus() && !activity.isFinishing();
            BubbleTapPolicy.Verdict verdict = BubbleTapPolicy.decide(tap.gesture);
            XposedBridge.log("[WAEX] MediaLibraryTap result=" + verdict.name().toLowerCase(Locale.ROOT)
                    + " receiver=" + tap.receiver + " cover=" + tap.cover + " rebound=" + rebound
                    + " attached=" + bubble.isAttachedToWindow() + " enabled=" + bubble.isEnabled()
                    + " ms=" + duration + " still=" + Math.min(tap.gesture.stillForMs, 9999L));
            if (verdict == BubbleTapPolicy.Verdict.OPEN) entry.open.run();
        }), OWN_CLICK_MS);
    }

    private static View bubbleAt(View root, float x, float y) {
        Rect visible = new Rect();
        for (View bubble : BUBBLES) {
            if (bubble != null && bubble.isShown() && bubble.getRootView() == root
                    && bubble.getGlobalVisibleRect(visible) && visible.contains(Math.round(x), Math.round(y))) {
                return bubble;
            }
        }
        return null;
    }

    /** The view the framework gave the touch to, or "unknown" when that cannot be read. */
    private static void readReceiver(Down tap, View root) {
        View view = root;
        boolean list = false, inBubble = false;
        AbsListView expected = listOf(tap.bubble);
        try {
            while (view instanceof ViewGroup) {
                Object target = XposedHelpers.getObjectField(view, "mFirstTouchTarget");
                Object child = target == null ? null : XposedHelpers.getObjectField(target, "child");
                if (!(child instanceof View)) break;
                view = (View) child;
                list |= view == expected;
                inBubble |= view == tap.bubble;
            }
        } catch (Throwable unreadable) {
            return;
        }
        tap.receiver = inBubble ? "bubble" : view == tap.entry.row ? "row" : view == expected ? "list" : nameOf(view);
        if (expected != null) tap.gesture.reachedList = list;
    }

    /**
     * The first clickable view drawn over the bubble at a point, at any depth and up to the
     * window, so that something laid over the whole conversation is found too.
     */
    private static View cover(View bubble, View root, int x, int y) {
        View inner = bubble;
        while (inner != root && inner.getParent() instanceof ViewGroup) {
            ViewGroup parent = (ViewGroup) inner.getParent();
            int own = parent.indexOfChild(inner);
            for (int i = parent.getChildCount() - 1; i >= 0; i--) {
                View other = parent.getChildAt(i);
                if (other == inner || other.getZ() < inner.getZ() || other.getZ() == inner.getZ() && i < own) continue;
                View found = clickableAt(other, x, y);
                if (found != null) return found;
            }
            inner = parent;
        }
        return null;
    }

    private static View clickableAt(View view, int x, int y) {
        if (view.getVisibility() != View.VISIBLE) return null;
        Rect visible = new Rect();
        if (!view.getGlobalVisibleRect(visible) || !visible.contains(x, y)) return null;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = group.getChildCount() - 1; i >= 0; i--) {
                View found = clickableAt(group.getChildAt(i), x, y);
                if (found != null) return found;
            }
        }
        return view.isClickable() || view.isLongClickable() ? view : null;
    }

    private static boolean isSelecting(View root) {
        int id = Utils.getID("action_mode_bar", "id");
        View bar = id <= 0 ? null : root.findViewById(id);
        return bar != null && bar.isShown() && bar.getHeight() > 0;
    }

    /** Remembers when the list last moved: a touch on a moving list stops it and is not a tap. */
    private static void watch(AbsListView list) {
        if (list == null || LISTS.containsKey(list)) return;
        long[] motion = { position(list), 0L };
        LISTS.put(list, motion);
        java.lang.ref.WeakReference<AbsListView> reference = new java.lang.ref.WeakReference<>(list);
        list.getViewTreeObserver().addOnScrollChangedListener(() -> {
            AbsListView current = reference.get();
            if (current == null) return;
            long now = position(current);
            if (now == motion[0]) return;
            motion[0] = now;
            motion[1] = SystemClock.uptimeMillis();
        });
    }

    private static long position(AbsListView list) {
        View first = list.getChildAt(0);
        return list.getFirstVisiblePosition() * 1_000_000L + (first == null ? 0 : first.getTop());
    }

    static AbsListView listOf(View view) {
        for (android.view.ViewParent up = view.getParent(); up instanceof View; up = up.getParent()) {
            if (up instanceof AbsListView) return (AbsListView) up;
        }
        return null;
    }

    private static boolean isInside(View view, View ancestor) {
        for (Object up = view; up instanceof View; up = ((View) up).getParent()) if (up == ancestor) return true;
        return false;
    }

    private static String nameOf(View view) {
        try {
            if (view.getId() != View.NO_ID) return view.getResources().getResourceEntryName(view.getId());
        } catch (Throwable ignored) {
            // A generated id has no name.
        }
        return view.getClass().getSimpleName();
    }
}
