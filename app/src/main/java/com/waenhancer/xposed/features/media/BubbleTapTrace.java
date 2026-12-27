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
import com.waenhancer.xposed.utils.Utils;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

/**
 * Temporary diagnostic: logs where a tap on a view-once row goes. It only observes. It never
 * consumes or changes an event and never opens anything. Remove it once the cause of the photo
 * that does not open is known.
 *
 * <p>One line per tap, with view ids, classes and states only, never message content.</p>
 */
final class BubbleTapTrace {
    /** The bubble's click is posted on release, so the result is read a little later. */
    private static final long RESULT_MS = 400L;

    private static final class Entry {
        final boolean firstPresentation;
        final long since = SystemClock.uptimeMillis();

        Entry(boolean firstPresentation) {
            this.firstPresentation = firstPresentation;
        }
    }

    private static final class Down {
        /** {@code null} when the row is view-once but shows no bubble of this module. */
        final View bubble;
        final float x, y;
        final long time;
        float distance;
        boolean multiTouch;
        String atDown = "unread", atUp = "unread", cover, geometry;

        Down(View bubble, MotionEvent event) {
            this.bubble = bubble;
            this.x = event.getX();
            this.y = event.getY();
            this.time = event.getDownTime();
        }
    }

    // Main thread only. The entry is a tag of its bubble, so nothing here keeps a row alive.
    private static final Set<View> BUBBLES = Collections.newSetFromMap(new WeakHashMap<>());
    private static Down down;
    private static long lastClick, lastOpen;
    private static boolean failed;

    private BubbleTapTrace() {
    }

    static void install() {
        XposedHelpers.findAndHookMethod(Activity.class, "dispatchTouchEvent", MotionEvent.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                MotionEvent event = (MotionEvent) param.args[0];
                int action = event.getActionMasked();
                if (action == MotionEvent.ACTION_DOWN) {
                    guarded(() -> begin((Activity) param.thisObject, event));
                } else if (action == MotionEvent.ACTION_UP && down != null) {
                    // Read before the dispatch, which clears the touch targets.
                    guarded(() -> down.atUp = receiver(root(param.thisObject), down.bubble));
                }
            }

            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                if (down != null) guarded(() -> after((Activity) param.thisObject, (MotionEvent) param.args[0]));
            }
        });
    }

    /** @param firstPresentation shown after the lookup, not again during a bind of the row */
    static void register(View bubble, boolean firstPresentation) {
        bubble.setTag(R.id.wae_library_tap_tag, new Entry(firstPresentation));
        BUBBLES.add(bubble);
    }

    static void unregister(View bubble) {
        BUBBLES.remove(bubble);
    }

    static void clicked() {
        lastClick = SystemClock.uptimeMillis();
    }

    static void opened() {
        lastOpen = SystemClock.uptimeMillis();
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

    private static View root(Object activity) {
        return ((Activity) activity).getWindow().getDecorView();
    }

    private static void begin(Activity activity, MotionEvent event) {
        down = null;
        if (BUBBLES.isEmpty()) return;
        View root = root(activity);
        View bubble = bubbleAt(root, event.getX(), event.getY());
        if (bubble == null && !onViewOnceRow(root, event.getX(), event.getY())) return;
        Down next = new Down(bubble, event);
        if (bubble != null) {
            View cover = cover(bubble, root, Math.round(next.x), Math.round(next.y));
            next.cover = cover == null ? "none" : nameOf(cover) + (isInside(cover, listOf(bubble)) ? "" : "(outside list)");
            next.geometry = outOfBounds(bubble, root, Math.round(next.x), Math.round(next.y));
        }
        down = next;
    }

    private static void after(Activity activity, MotionEvent event) {
        Down tap = down;
        tap.distance = Math.max(tap.distance, (float) Math.hypot(event.getX() - tap.x, event.getY() - tap.y));
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                tap.atDown = receiver(root(activity), tap.bubble);
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
                tap.multiTouch = true;
                break;
            case MotionEvent.ACTION_CANCEL:
                down = null;
                break;
            case MotionEvent.ACTION_UP:
                down = null;
                finish(activity, tap, event);
                break;
            default:
                break;
        }
    }

    private static void finish(Activity activity, Down tap, MotionEvent event) {
        long duration = event.getEventTime() - tap.time;
        if (tap.multiTouch || tap.distance > ViewConfiguration.get(activity).getScaledTouchSlop()
                || duration >= ViewConfiguration.getLongPressTimeout()) return; // a scroll or a long press
        View bubble = tap.bubble;
        boolean replaced = bubble != null && bubbleAt(root(activity), tap.x, tap.y) != bubble;
        MediaLibraryHook.MAIN.postDelayed(() -> guarded(() -> {
            StringBuilder line = new StringBuilder("[WAEX] MediaLibraryTap bubble=").append(bubble != null)
                    .append(" clicked=").append(lastClick >= tap.time)
                    .append(" opened=").append(lastOpen >= tap.time)
                    .append(" focus=").append(activity.hasWindowFocus())
                    .append(" ms=").append(duration)
                    .append(" down=").append(tap.atDown)
                    .append(" up=").append(tap.atUp);
            if (bubble != null) {
                Entry entry = (Entry) bubble.getTag(R.id.wae_library_tap_tag);
                line.append(" cover=").append(tap.cover)
                        .append(" outOfBounds=").append(tap.geometry)
                        .append(" shown=").append(entry.firstPresentation ? "first" : "rebind")
                        .append(" age=").append(tap.time - entry.since)
                        .append(" replaced=").append(replaced)
                        .append(" attached=").append(bubble.isAttachedToWindow())
                        .append(" enabled=").append(bubble.isEnabled())
                        .append(" clickable=").append(bubble.isClickable())
                        .append(" listener=").append(bubble.hasOnClickListeners());
            }
            XposedBridge.log(line.toString());
        }), RESULT_MS);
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

    private static boolean onViewOnceRow(View root, float x, float y) {
        AbsListView list = null;
        for (View bubble : BUBBLES) {
            if (bubble != null && bubble.getRootView() == root && (list = listOf(bubble)) != null) break;
        }
        if (list == null) return false;
        Rect visible = new Rect();
        for (int i = 0; i < list.getChildCount(); i++) {
            View row = list.getChildAt(i);
            if (!row.getGlobalVisibleRect(visible) || !visible.contains(Math.round(x), Math.round(y))) continue;
            for (String name : new String[] { "view_once_media_container_large", "view_once_media_container_small" }) {
                int id = Utils.getID(name, "id");
                View body = id <= 0 ? null : row.findViewById(id);
                if (body != null && body.isShown()) return true;
            }
        }
        return false;
    }

    /** The view that holds the touch, and the next view towards the bubble that did not get it. */
    private static String receiver(View root, View bubble) {
        View view = root;
        try {
            while (view instanceof ViewGroup) {
                Object target = XposedHelpers.getObjectField(view, "mFirstTouchTarget");
                Object child = target == null ? null : XposedHelpers.getObjectField(target, "child");
                if (!(child instanceof View)) break;
                view = (View) child;
                if (view == bubble) return "bubble";
            }
        } catch (Throwable unreadable) {
            return "unreadable";
        }
        if (bubble == null) return nameOf(view);
        View missed = bubble;
        while (missed != null && missed.getParent() != view) {
            missed = missed.getParent() instanceof View ? (View) missed.getParent() : null;
        }
        return nameOf(view) + (missed == null ? "(not above the bubble)" : ">" + nameOf(missed));
    }

    /** The ancestors whose own bounds do not contain the point: they never pass a touch down. */
    private static String outOfBounds(View bubble, View root, int x, int y) {
        StringBuilder names = new StringBuilder();
        int[] at = new int[2];
        for (View view = bubble; view != null && view != root;
                view = view.getParent() instanceof View ? (View) view.getParent() : null) {
            view.getLocationInWindow(at);
            if (x >= at[0] && x < at[0] + view.getWidth() && y >= at[1] && y < at[1] + view.getHeight()) continue;
            names.append(names.length() == 0 ? "" : ",").append(nameOf(view));
        }
        return names.length() == 0 ? "none" : names.toString();
    }

    /** The first clickable view drawn over the bubble at a point, at any depth, up to the window. */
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
