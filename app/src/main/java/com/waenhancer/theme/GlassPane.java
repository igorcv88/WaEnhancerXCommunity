package com.waenhancer.theme;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.RecordingCanvas;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.ColorDrawable;
import android.os.SystemClock;
import android.util.Log;
import android.util.TypedValue;
import android.view.animation.AnimationUtils;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.ViewParent;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;

/**
 * A pane of glass placed beneath an existing surface, transmitting what lies behind its own rect.
 *
 * <p>Ported from WaThemer (GPL-3.0, ayane-04/wathemer@d39b293) {@code GlassView}/{@code BackdropCapture}. The surface being themed is
 * never touched: this view is inserted under it, the way a sheet of glass is laid under a label.
 * Each pre-draw it records only the region behind itself, from a named {@link #setSource source}
 * subtree (usually the message list) drawn over its {@link #setUnderlay underlay} (the wallpaper),
 * all on the GPU. {@link LiquidLens} then refracts that sharp recording and blurs it in one pass.</p>
 *
 * <p>The recording references the source's live display lists, so it must never reach this pane:
 * {@link GlassPaneGraph} refuses a source that contains the pane, directly or through another
 * pane. A pane requiring live content waits for a safe source instead of publishing wallpaper as
 * recovered content. Without that guard HWUI recurses on the
 * RenderThread and the host process dies natively.</p>
 *
 * <p>If a safe live recording is not ready, the pane remains transparent. Static replacement
 * fills flash on navigation and are never used, including on old or power-saving devices.</p>
 */
public final class GlassPane extends FrameLayout {

    private static final String TAG = "WaEnhancerX/GlassPane";

    /** Recapture every frame for this long after motion; scrolling is what the glass is for. */
    static final long ACTIVE_WINDOW_MS = CaptureScheduler.ACTIVE_WINDOW_MS;
    /** Legacy: at rest, slow down, never stop, so late changes show. */
    static final long IDLE_INTERVAL_MS = CaptureScheduler.IDLE_INTERVAL_MS;

    private static final List<GlassPane> LIVE = new ArrayList<>();
    private static final GlassPaneGraph.Tree<View> TREE = view -> {
        ViewParent parent = view.getParent();
        return parent instanceof View ? (View) parent : null;
    };

    private final LiveBackdrop backdrop = new LiveBackdrop(true);
    private final int[] hostLocation = new int[2];
    private final int[] otherLocation = new int[2];
    private final ViewTreeObserver.OnPreDrawListener preDraw =
            () -> preparedFrame() || onPreDrawCapture();
    private final CaptureScheduler scheduler = new CaptureScheduler();
    private final ViewTreeObserver.OnScrollChangedListener scrolled =
            () -> scheduler.activity(SystemClock.uptimeMillis());
    private final Matrix paneMatrix = new Matrix();
    private final Matrix inverse = new Matrix();
    private final Matrix other = new Matrix();
    private final List<GlassPaneGraph.Pane<View>> graph = new ArrayList<>();

    private View source;
    private Supplier<View> sourceResolver;
    private boolean requiresLiveContent;
    private CaptureContent captureContent = CaptureContent.SOURCE_UNAVAILABLE;
    private Boolean presentedLive;
    private List<View> underlay = Collections.emptyList();
    private Supplier<GlassSpec> spec = () -> null;
    private float cornerRadiusPx;
    private final int themeBackground;


    private int lastScreenX = Integer.MIN_VALUE, lastScreenY = Integer.MIN_VALUE;
    private View refusedFor;
    private final SurfaceRecovery recovery = new SurfaceRecovery();
    private boolean suspended;
    private boolean observing;
    private boolean captureVisible;
    private final Rect visibleRect = new Rect();
    private int captureWidth, captureHeight;
    private boolean lastSourceReady, lastUnderlayReady;
    private long opticsRevision = -1;
    private GlassSpec captureMaterial;
    private String budgetStatus = "unassigned";
    /** A geometry/material/source epoch released the recording in this pre-draw: recapture now. */
    private boolean captureNow;
    private boolean decorationOnly;

    /** Composer decoration must never determine its native WRAP_CONTENT host's size. */
    public void setDecorationOnly(boolean value) { decorationOnly = value; }

    /** One notification per capture epoch, posted after the compositor publishes live pixels. */
    private Runnable onLiveRecordingReady;
    private boolean liveReadyNotified;
    /** Choreographer frame of the last completed capture; dedupes a same-frame second call. */
    private long capturedFrame = Long.MIN_VALUE;
    private long ownerPreparedFrame = Long.MIN_VALUE;
    /** Optional debug-only markers, never consulted by the compositor's decisions. */
    private String probeWaitReason;
    private long probeCaptureId;
    private boolean probeDrawAfterCapture;
    private final Runnable retryFrame = () -> { if (!suspended && isAttachedToWindow()) invalidate(); };

    public GlassPane(Context context) {
        super(context);
        TypedValue color = new TypedValue();
        themeBackground = context.getTheme().resolveAttribute(android.R.attr.colorBackground, color, true)
                && color.type >= TypedValue.TYPE_FIRST_COLOR_INT && color.type <= TypedValue.TYPE_LAST_COLOR_INT
                && Color.alpha(color.data) == 255 ? color.data : Color.TRANSPARENT;
        setWillNotDraw(false);
        setClipToOutline(true);
        setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radius());
            }
        });
    }

    /** The compact header's calibrated top wash (12% at the top edge, 3% at the bottom). */
    public static final float HEADER_TOP_WASH = 0.12f;

    /** Header-only neutral veil inside the *live* lens; never used as an unavailable fallback. */
    private float topWashStrength;
    /** Which material layer this pane renders with; null keeps the baseline material. */
    private GlassRole materialRole;
    private long materialRevision = -1;

    public void setMaterialRole(GlassRole role) {
        if (materialRole == role) return;
        materialRole = role;
        revalidate("material-role-changed");
        invalidate();
    }

    public GlassRole materialRole() { return materialRole; }

    /** The owner's wash, unless the role's material sets its own (0-22%). */
    private float effectiveTopWash() {
        if (topWashStrength <= 0f) return 0f;
        return Math.max(0f, Math.min(0.22f, KyantLens.topWash(materialRole, topWashStrength)));
    }
    private final Paint topWashPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int topWashHeight = -1, topWashColor;
    private float topWashApplied = -1f;

    public void setTopWashStrength(float strength) {
        float next = Math.max(0f, Math.min(0.22f, strength));
        if (topWashStrength == next) return;
        topWashStrength = next;
        topWashHeight = -1;
        invalidate();
    }

    private void drawTopWash(Canvas canvas, GlassSpec material) {
        float strength = effectiveTopWash();
        if (strength <= 0f || getHeight() <= 0) return;
        int rgb = SemanticTheme.relativeLuminance(material.contentColor) > 0.5d
                ? Color.BLACK : Color.WHITE;
        if (topWashHeight != getHeight() || topWashColor != rgb || topWashApplied != strength) {
            topWashHeight = getHeight();
            topWashColor = rgb;
            topWashApplied = strength;
            int top = (Math.round(255f * strength) << 24) | (rgb & 0xFFFFFF);
            int bottom = (Math.round(255f * strength * 0.25f) << 24) | (rgb & 0xFFFFFF);
            topWashPaint.setShader(new LinearGradient(0f, 0f, 0f, getHeight(),
                    top, bottom, Shader.TileMode.CLAMP));
        }
        if (backdrop.ownsPaneMask()) {
            float radius = radius();
            canvas.drawRoundRect(0, 0, getWidth(), getHeight(), radius, radius, topWashPaint);
        } else {
            canvas.drawRect(0, 0, getWidth(), getHeight(), topWashPaint);
        }
    }

    /** Whether a complete live recording for the current geometry is ready to present. */
    private boolean coalesceAnimatedGeometry;
    private static final long ANIMATED_CAPTURE_INTERVAL_MS = 32L;
    private long lastCaptureAt = -1L;
    private float capturedGeometryRadius;

    /** An animated decoration can reuse its own recording across size and scroll updates. */
    public void setCoalesceAnimatedGeometry(boolean enabled) {
        coalesceAnimatedGeometry = enabled;
    }

    public boolean hasLiveRecording() {
        return !suspended && backdrop.hasRecording() && (captureWidth == getWidth()
                && captureHeight == getHeight() || coalesceAnimatedGeometry);
    }

    /** Reconcile this frame before an owner replaces an opaque native backing. */
    public boolean prepareCurrentFrame() {
        if (!preparedFrame()) onPreDrawCapture();
        ownerPreparedFrame = frameToken();
        return hasLiveRecording();
    }

    private boolean preparedFrame() {
        return ownerPreparedFrame == frameToken();
    }

    /** Optional owner callback; never invoked from the middle of a native view traversal. */
    public void setOnLiveRecordingReady(Runnable callback) {
        onLiveRecordingReady = callback;
    }

    /** Reapply draw bounds reset by native layout without capturing an obsolete frame. */
    public void restoreDecorationBounds(int left, int top, int right, int bottom, float radius) {
        if (!decorationOnly) return;
        setCornerRadius(radius);
        if (getLeft() != left || getTop() != top || getRight() != right || getBottom() != bottom)
            layout(left, top, right, bottom);
    }

    /**
     * Places this pane in its {@link FrameLayout} parent within the current pre-draw: the layout
     * params are updated for later parent layouts, the pane is measured and laid out directly
     * (no {@code requestLayout}, so a native size animation does not get one extra traversal
     * per frame), and the backdrop is recaptured for the new size in the same frame so the
     * resize cannot present a transparent frame. Returns false if the parent cannot host it.
     */
    public boolean placeNow(int left, int top, int right, int bottom, float radius) {
        if (!(getLayoutParams() instanceof FrameLayout.LayoutParams)) return false;
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) getLayoutParams();
        int w = Math.max(0, right - left), h = Math.max(0, bottom - top);
        boolean radiusChanged = cornerRadiusPx != radius;
        setCornerRadius(radius);
        boolean paramsChanged = lp.width != (decorationOnly ? 0 : w)
                || lp.height != (decorationOnly ? 0 : h) || lp.leftMargin != (decorationOnly ? 0 : left)
                || lp.topMargin != (decorationOnly ? 0 : top)
                || lp.gravity != (android.view.Gravity.TOP | android.view.Gravity.START);
        lp.width = decorationOnly ? 0 : w;
        lp.height = decorationOnly ? 0 : h;
        lp.leftMargin = decorationOnly ? 0 : left;
        lp.topMargin = decorationOnly ? 0 : top;
        lp.gravity = android.view.Gravity.TOP | android.view.Gravity.START;
        View parent = getParent() instanceof View ? (View) getParent() : null;
        if (parent == null || !isAttachedToWindow() || !parent.isLaidOut()) {
            if (paramsChanged) setLayoutParams(lp);
            return true;
        }
        boolean frameChanged = getLeft() != left || getTop() != top || getWidth() != w || getHeight() != h;
        if (GlassProbe.enabled() && (frameChanged || radiusChanged || paramsChanged)) {
            GlassProbe.event("PANE_PLACE", this,
                    "new=" + left + "," + top + "," + w + "," + h
                            + " radiusChanged=" + radiusChanged
                            + " layoutChanged=" + frameChanged + " paramsChanged=" + paramsChanged
                            + " previousCapture=" + captureWidth + "x" + captureHeight);
        }
        if (frameChanged) {
            if (!decorationOnly) measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY));
            layout(left, top, left + w, top + h);
        }
        // A new size or radius released the recording; recapture before this frame draws.
        if ((frameChanged || radiusChanged) && !coalesceAnimatedGeometry && !suspended && observing)
            onPreDrawCapture();
        return true;
    }

    /**
     * Choreographer locks the animation clock to the vsync frame time for the duration of a
     * frame (including the traversal that dispatches pre-draw), so equal values identify the same
     * frame. Outside a frame it is uptime, which only dedupes calls in the same millisecond.
     */
    private static long frameToken() {
        return AnimationUtils.currentAnimationTimeMillis();
    }

    /** Main thread only: whether any live glass is recording right now. Guards hold back touch feedback. */
    public static boolean isCapturing() {
        return LiveBackdrop.isCapturing();
    }

    /**
     * Main thread only: {@code canvas} is a live capture's own recording. A view re-recording its
     * own RenderNode while a capture runs (View.updateDisplayListIfDirty inside src.draw) uses a
     * different canvas and is not part of the capture.
     */
    public static boolean isCaptureCanvas(android.graphics.Canvas canvas) {
        return LiveBackdrop.isCaptureCanvas(canvas);
    }

    /** Panes currently attached; read by {@link BehindRecorder} to avoid recording a loop. */
    static List<GlassPane> live() {
        return LIVE;
    }

    /** Disable unsafe recording; panes then present no glass pixels. */
    public static void disableCapture() {
        LiveBackdrop.disableCapture();
    }

    /** The subtree transmitted through this pane, or null for an underlay-only pane. */
    public void setSource(View view) {
        if (source == view) return;
        source = view;
        revalidate("source-changed");
        refusedFor = null;
        scheduler.activity(SystemClock.uptimeMillis());
        invalidate();
    }

    public View source() {
        return source;
    }

    /** Resolve a late/replaced source only on a permitted capture attempt, including backoff retries. */
    public void setSourceResolver(Supplier<View> resolver) { sourceResolver = resolver; }

    public void setRequiresLiveContent(boolean required) {
        if (requiresLiveContent == required) return;
        requiresLiveContent = required;
        revalidate("content-requirement-changed");
        invalidate();
    }

    /** Views drawn beneath the source at their own screen positions: the wallpaper. */
    public void setUnderlay(List<View> views) {
        List<View> next = views == null ? Collections.emptyList() : views;
        if (underlay.equals(next)) return;
        underlay = new ArrayList<>(next);
        revalidate("underlay-changed");
        scheduler.activity(SystemClock.uptimeMillis());
        invalidate();
    }

    /** Where the material comes from, asked again on every draw so settings and night mode apply. */
    public void setSpec(Supplier<GlassSpec> value) {
        spec = value == null ? () -> null : value;
        invalidate();
    }

    public void setCornerRadius(float px) {
        if (cornerRadiusPx == px) return;
        cornerRadiusPx = px;
        if (!coalesceAnimatedGeometry) revalidate("radius-changed");
        invalidateOutline();
        invalidate();
    }

    private float radius() {
        return Math.min(cornerRadiusPx, Math.min(getWidth(), getHeight()) / 2f);
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (!LIVE.contains(this)) LIVE.add(this);
        observe(!suspended);
        scheduler.activity(SystemClock.uptimeMillis());
    }

    @Override protected void onDetachedFromWindow() {
        LiveBudget.forWindow(getRootView()).releasePane(this);
        observe(false);
        removeCallbacks(retryFrame);
        LIVE.remove(this);
        backdrop.release();
        recovery.revalidate();
        super.onDetachedFromWindow();
    }

    private void observe(boolean enable) {
        if (observing == enable) return;
        ViewTreeObserver observer = getViewTreeObserver();
        if (!observer.isAlive()) { if (!enable) observing = false; return; }
        if (enable) {
            observer.addOnPreDrawListener(preDraw);
            observer.addOnScrollChangedListener(scrolled);
        } else {
            observer.removeOnPreDrawListener(preDraw);
            observer.removeOnScrollChangedListener(scrolled);
        }
        observing = enable;
    }

    public void setSuspended(boolean value) {
        if (suspended == value) return;
        SurfaceRecovery.State before = recovery.state();
        suspended = value;
        if (value) {
            recovery.suspend();
            if (isAttachedToWindow()) LiveBudget.forWindow(getRootView()).releasePane(this);
            observe(false);
            removeCallbacks(retryFrame);
            backdrop.release();
        } else {
            revalidate("resume");
            if (isAttachedToWindow()) observe(true);
            scheduler.activity(SystemClock.uptimeMillis());
            invalidate();
        }
        trace(before, value ? "stop" : "resume");
    }

    private void revalidate(String reason) {
        SurfaceRecovery.State before = recovery.state();
        backdrop.release();
        ownerPreparedFrame = Long.MIN_VALUE;
        liveReadyNotified = false;
        // The released pixels cannot be presented: the next permitted pre-draw recaptures
        // instead of waiting for the rest gap, which would otherwise draw a transparent frame.
        captureNow = true;
        if (!suspended) recovery.revalidate();
        trace(before, reason);
    }

    private void trace(SurfaceRecovery.State before, String reason) {
        if (before == recovery.state()) return;
        GlassTrace.transition(getRootView(), this, source, before, recovery, reason,
                "paneId=" + GlassTrace.id(this) + " specKey=" + GlassOptics.current().key() + ":"
                + (captureMaterial == null ? "none" : Integer.toHexString(captureMaterial.hashCode()))
                + " budgetStatus=" + budgetStatus + " captureContent=" + captureContent + " " + backdrop.status());
    }

    private void scheduleFrame(long delay) {
        removeCallbacks(retryFrame);
        if (!suspended) postDelayed(retryFrame, Math.max(1L, delay));
    }

    private void failed(long now, boolean fatal, String reason) {
        SurfaceRecovery.State before = recovery.state();
        recovery.failed(now, fatal);
        backdrop.release(RecordingState.TEMPORARILY_UNAVAILABLE);
        trace(before, reason);
        long delay = recovery.retryDelay(now);
        if (delay > 0) scheduleFrame(delay);
    }

    /**
     * Capture in pre-draw, before this frame's draw. Legacy: the invalidate keeps moving glass
     * live and a heartbeat keeps it fresh. Temporal group: only frames the window draws anyway are
     * captured; see {@link CaptureScheduler}.
     */
    private boolean onPreDrawCapture() {
        // Guarded whole: capture draws WhatsApp's own views, and an escape here would crash the UI
        // thread on every frame.
        try {
            if (suspended || !isAttachedToWindow() || isCapturing()) return true;
            long frame = frameToken();
            if (frame != Long.MIN_VALUE && frame == capturedFrame && backdrop.hasRecording()
                    && captureWidth == getWidth() && captureHeight == getHeight()) return true;
            boolean visible = isShown() && getWidth() > 0 && getHeight() > 0 && getGlobalVisibleRect(visibleRect);
            if (!visible) {
                probeWait("not-visible");
                if (captureVisible || backdrop.hasRecording()) backdrop.release();
                captureVisible = false;
                LiveBudget.forWindow(getRootView()).releasePane(this);
                removeCallbacks(retryFrame);
                return true;
            }
            GlassSpec material = spec.get();
            if (material == null || !LiveBackdrop.wantsLive(material)) {
                probeWait("no-live-material");
                backdrop.release();
                LiveBudget.forWindow(getRootView()).releasePane(this);
                removeCallbacks(retryFrame);
                return true;
            }
            long now = SystemClock.uptimeMillis();
            if (!captureVisible) {
                captureVisible = true;
                revalidate("visible");
                scheduler.activity(now);
            }
            boolean sourceReady = source != null && source.isAttachedToWindow() && source.isLaidOut();
            boolean underlayReady = false;
            for (View view : underlay) if (view != null && view.isAttachedToWindow() && view.isLaidOut()) {
                underlayReady = true; break;
            }
            if (sourceReady != lastSourceReady || underlayReady != lastUnderlayReady) {
                lastSourceReady = sourceReady; lastUnderlayReady = underlayReady;
                revalidate("source-readiness-changed");
            }
            if (opticsRevision != GlassOptics.revision() || !material.equals(captureMaterial)
                    || materialRevision != KyantLens.materialRevision()) {
                opticsRevision = GlassOptics.revision(); captureMaterial = material;
                materialRevision = KyantLens.materialRevision();
                topWashHeight = -1;
                revalidate("material-changed");
            }
            boolean geometryChanged = captureWidth != getWidth() || captureHeight != getHeight()
                    || coalesceAnimatedGeometry && Float.compare(capturedGeometryRadius, radius()) != 0;
            if (geometryChanged) {
                long remaining = lastCaptureAt + ANIMATED_CAPTURE_INTERVAL_MS - now;
                if (coalesceAnimatedGeometry && backdrop.hasRecording() && remaining > 0L) {
                    scheduleFrame(remaining);
                    return true;
                }
                captureWidth = getWidth();
                captureHeight = getHeight();
                capturedGeometryRadius = radius();
                revalidate("geometry-changed");
            }
            if (!recovery.mayCapture(now)) { probeWait("recovery-backoff"); return true; }
            if (!backdrop.available()) {
                probeWait("capability-unavailable");
                failed(now, true, "capability-unavailable"); return true;
            }
            getLocationOnScreen(hostLocation);
            if (hostLocation[0] != lastScreenX || hostLocation[1] != lastScreenY) {
                lastScreenX = hostLocation[0];
                lastScreenY = hostLocation[1];
                scheduler.activity(now);
            }
            GlassOptics optics = GlassOptics.current();
            // The OneMate material shares the persistent per-window ledger with drawables;
            // otherwise navigation/scroll changes could alternate live and unavailable panes.
            boolean damageDriven = (optics.corrected && optics.temporal) || optics.oneMate;
            // Only unexpected loss is urgent. Initial/released/refused pixels follow normal
            // scheduling; transient failures have their own retry deadline.
            View src = safeSource();
            if (src == null && sourceResolver != null) {
                View resolved = sourceResolver.get();
                if (resolved != source) setSource(resolved);
                src = safeSource();
                lastSourceReady = source != null && source.isAttachedToWindow() && source.isLaidOut();
            }
            boolean safeWallpaper = false;
            for (View view : underlay) {
                if (view != null && view.isAttachedToWindow() && view.isLaidOut()
                        && view.isShown() && view.getWidth() > 0 && view.getHeight() > 0 && safeUnderlay(view)) {
                    safeWallpaper = true; break;
                }
            }
            captureContent = CaptureContent.classify(src != null, safeWallpaper);
            if (!captureContent.completesRecovery(requiresLiveContent)) {
                probeWait("required-source-unavailable");
                failed(now, false, "required-source-unavailable");
                return true;
            }
            boolean sourceDamage = src != null && src.isDirty();
            for (View view : underlay) if (view != null && view.isDirty()) sourceDamage = true;
            // Content invalidation is damage, not a 350ms motion burst. In particular a
            // bubble publishing its texture must not keep every chrome pane active.
            if (damageDriven && !sourceDamage && !captureNow && !scheduler.moving(now)
                    && backdrop.hasRecording() && !recovery.retryDue(now)
                    && !scheduler.hasPendingCapture()) {
                probeWait("unchanged-live-frame"); return true;
            }
            long remaining = lastCaptureAt + ANIMATED_CAPTURE_INTERVAL_MS - now;
            if (coalesceAnimatedGeometry && backdrop.hasRecording() && remaining > 0L) {
                scheduleFrame(remaining);
                return true;
            }
            int decision;
            if (captureNow) {
                // One capture for the new epoch; no motion burst and no heartbeat follow it.
                captureNow = false;
                decision = CaptureScheduler.CAPTURE;
            } else {
                decision = scheduler.decide(now, damageDriven,
                        backdrop.recordingState().requestsImmediateRecovery(recovery.mayCapture(now)), recovery.retryDue(now));
            }
            if ((decision & CaptureScheduler.CAPTURE) == 0) {
                probeWait("scheduler-wait");
                if ((decision & CaptureScheduler.INVALIDATE_LATER) != 0) scheduleFrame(scheduler.delayMs());
                return true;
            }
            float density = getResources().getDisplayMetrics().density;
            if (damageDriven) {
                // One budget per window (LG-12): a pane is admitted like any other live surface.
                LiveBudget budget = LiveBudget.forWindow(getRootView());
                boolean admitted = budget.admitPane(this, LiveBudget.cost(getWidth(), getHeight(), material,
                        density, optics, materialRole));
                String status = admitted ? "admitted" : "refused";
                if (!status.equals(budgetStatus)) {
                    budgetStatus = status;
                    GlassTrace.event(getRootView(), this, source, "BUDGET", status,
                            "budgetStatus=" + status + " capacity=" + budget.capacity());
                }
                if (!admitted) {
                    probeWait("budget-refused");
                    boolean hadRecording = backdrop.hasRecording();
                    backdrop.release(RecordingState.BUDGET_REFUSED);
                    if (hadRecording) invalidate();
                    return true;
                }
            }
            boolean exact = optics.exactLiveCapture();
            View captureSource = src;
            int substrate = optics.oneMate ? captureSubstrate(material) : Color.TRANSPARENT;
            if (GlassProbe.enabled()) {
                probeWaitReason = null;
                probeCaptureId++;
                GlassProbe.event("CAPTURE_ATTEMPT", this,
                        "captureId=" + probeCaptureId + " content=" + captureContent
                                + " source=" + GlassTrace.id(src) + " underlayReady=" + underlayReady
                                + " damage=" + sourceDamage + " budget=" + budgetStatus
                                + " size=" + getWidth() + "x" + getHeight()
                                + " recovery=" + recovery.state());
            }
            boolean captured = backdrop.capture(getWidth(), getHeight(), radius(), density, material,
                    (canvas, padding) -> exact ? paintExact(canvas, captureSource, substrate)
                            : paint(canvas, captureSource), materialRole);
            boolean outlineClip = !backdrop.ownsPaneMask();
            if (getClipToOutline() != outlineClip) setClipToOutline(outlineClip);
            if (GlassProbe.enabled()) {
                probeDrawAfterCapture = captured;
                GlassProbe.event("CAPTURE_RESULT", this,
                        "captureId=" + probeCaptureId + " success=" + captured
                                + " live=" + hasLiveRecording() + " content=" + captureContent
                                + " paneBoundsPx=" + getLeft() + "," + getTop()
                            + "," + getRight() + "," + getBottom()
                            + " outlineClip=" + outlineClip + " status=" + backdrop.status());
            }
            if (captured) {
                lastCaptureAt = now;
                capturedFrame = frame;
                SurfaceRecovery.State before = recovery.state();
                recovery.ready();
                if (captureContent == CaptureContent.CAPTURE_LIVE_CONTENT) GlassTrace.captured(getRootView(), this, src);
                // A recorder's native backing cannot be removed until live glass exists.
                // Notify its footer when capture actually succeeds, including after the
                // footer exhausted its bounded render retries without another layout event.
                if (!liveReadyNotified && captureContent == CaptureContent.CAPTURE_LIVE_CONTENT
                        && hasLiveRecording() && onLiveRecordingReady != null) {
                    liveReadyNotified = true;
                    post(onLiveRecordingReady);
                }
                trace(before, "capture-published");
                if ((decision & CaptureScheduler.INVALIDATE_NOW) != 0) invalidate();
                else if ((decision & CaptureScheduler.INVALIDATE_LATER) != 0) scheduleFrame(scheduler.delayMs());
            } else {
                failed(now, !backdrop.available(), "capture-not-ready");
            }
        } catch (Throwable error) {
            probeWait("capture-exception-" + error.getClass().getSimpleName());
            failed(SystemClock.uptimeMillis(), error instanceof LinkageError, "capture-exception");
            if (recovery.failures() == 1) Log.w(TAG, "pre-draw capture failed; bounded recovery", error);
        }
        return true; // never cancel the host's frame
    }

    /** Report only changes to the blocked/waiting reason, never every idle pre-draw. */
    private void probeWait(String reason) {
        if (!GlassProbe.enabled() || reason.equals(probeWaitReason)) return;
        probeWaitReason = reason;
        GlassProbe.event("CAPTURE_WAIT", this,
                "reason=" + reason + " live=" + hasLiveRecording()
                        + " content=" + captureContent + " recovery=" + recovery.state());
    }

    private View safeSource() {
        graph.clear();
        for (GlassPane pane : LIVE) graph.add(new GlassPaneGraph.Pane<>(pane, pane.source));
        View src = source;
        if (src == null || !src.isAttachedToWindow() || !src.isLaidOut()) return null;
        String reason = GlassPaneGraph.refusal(TREE, this, src, graph);
        if (reason == null) {
            refusedFor = null;
            return src;
        }
        if (refusedFor != src) {
            refusedFor = src;
            Log.w(TAG, "source " + src.getClass().getName() + " refused: " + reason + "; awaiting safe source");
        }
        return null;
    }

    private boolean safeUnderlay(View view) {
        return GlassPaneGraph.refusal(TREE, this, view, graph) == null;
    }

    /** The underlay, then the source, each at its own screen position relative to this pane. */
    private boolean paint(RecordingCanvas canvas, View src) {
        // A scaled ancestor shrinks the pane on screen; the span behind it shrinks with it.
        float sx = 1f, sy = 1f;
        for (View v = this; v != null; v = v.getParent() instanceof View ? (View) v.getParent() : null) {
            sx *= v.getScaleX();
            sy *= v.getScaleY();
        }
        if (sx < 0.01f || sy < 0.01f) return false;
        canvas.scale(1f / sx, 1f / sy);
        boolean drew = false;
        for (View u : underlay) {
            if (u == null || u.getWidth() <= 0 || u.getHeight() <= 0
                    || u.getVisibility() != View.VISIBLE || !u.isAttachedToWindow()) continue;
            if (!safeUnderlay(u)) continue;
            if (src != null && GlassPaneGraph.isAncestor(TREE, src, u)) continue; // drawn by the source
            u.getLocationOnScreen(otherLocation);
            int save = u.getAlpha() < 1f
                    ? canvas.saveLayerAlpha(0f, 0f, getWidth() * sx, getHeight() * sy,
                            Math.round(Math.max(0f, Math.min(1f, u.getAlpha())) * 255))
                    : canvas.save();
            canvas.translate(otherLocation[0] - hostLocation[0], otherLocation[1] - hostLocation[1]);
            u.draw(canvas);
            canvas.restoreToCount(save);
            drew = true;
        }
        if (src != null) {
            src.getLocationOnScreen(otherLocation);
            canvas.translate(otherLocation[0] - hostLocation[0], otherLocation[1] - hostLocation[1]);
            src.draw(canvas);
            drew = true;
        }
        return drew;
    }

    private int captureSubstrate(GlassSpec material) {
        if (getRootView().getBackground() instanceof ColorDrawable background
                && Color.alpha(background.getColor()) == 255) {
            return background.getColor();
        }
        if (themeBackground != Color.TRANSPARENT) return themeBackground;
        return SemanticTheme.relativeLuminance(material.contentColor) > 0.5d ? Color.BLACK : Color.WHITE;
    }

    /**
     * The underlay, then the source, each placed by its exact transform into this pane:
     * {@code inverse(G_pane) · G_view}, with {@code G} from {@link View#transformMatrixToGlobal}.
     * Rotation, scale and translation of either side, and the source's own scroll, are all
     * honoured; the legacy path handles translation and ancestor scale only (LG-08).
     */
    private boolean paintExact(RecordingCanvas canvas, View src, int substrate) {
        paneMatrix.reset();
        transformMatrixToGlobal(paneMatrix);
        if (!paneMatrix.invert(inverse)) return false;
        // Establish the backing under this safe live replay before the wallpaper, rows or
        // Gaussian. The capture rectangle can extend beyond the wallpaper view's bounds.
        // Filling it here prevents transparent texels without placing a tint over the lens.
        if (substrate != Color.TRANSPARENT) canvas.drawColor(substrate);
        boolean drew = false;
        for (View u : underlay) {
            if (u == null || u.getWidth() <= 0 || u.getHeight() <= 0
                    || u.getVisibility() != View.VISIBLE || !u.isAttachedToWindow()) continue;
            if (!safeUnderlay(u)) continue;
            if (src != null && GlassPaneGraph.isAncestor(TREE, src, u)) continue; // drawn by the source
            drew |= drawPlaced(canvas, u);
        }
        if (src != null) drew |= drawPlaced(canvas, src);
        return drew;
    }

    private boolean drawPlaced(RecordingCanvas canvas, View view) {
        other.reset();
        view.transformMatrixToGlobal(other);
        other.postConcat(inverse);
        float alpha = Math.max(0f, Math.min(1f, view.getAlpha()));
        int save = alpha < 1f
                ? canvas.saveLayerAlpha(null, Math.round(alpha * 255))
                : canvas.save();
        canvas.concat(other);
        // View.draw() draws its own scrolled subtree. The global matrix already positions
        // its origin after ancestor scrolling; subtracting this view's scroll again displaced
        // the captured background and clipped scrolled children (review #73).
        view.draw(canvas);
        canvas.restoreToCount(save);
        return true;
    }

    private boolean drawRecording(Canvas canvas) {
        if (!coalesceAnimatedGeometry || captureWidth == getWidth() && captureHeight == getHeight())
            return backdrop.draw(canvas, getWidth(), getHeight());
        if (captureWidth <= 0 || captureHeight <= 0) return false;
        int save = canvas.save();
        try {
            canvas.scale(getWidth() / (float) captureWidth, getHeight() / (float) captureHeight);
            return backdrop.draw(canvas, captureWidth, captureHeight);
        } finally {
            canvas.restoreToCount(save);
        }
    }

    @Override protected void onDraw(Canvas canvas) {
        GlassSpec material = spec.get();
        if (material == null) return;
        // Drawn inside another surface's recording too: what this pane records is behind it, so
        // nothing that records this pane can be inside its own recording.
        boolean live = !suspended && LiveBackdrop.wantsLive(material) && drawRecording(canvas);
        if (!isCapturing() && GlassProbe.enabled() &&
                (probeDrawAfterCapture || presentedLive == null || presentedLive != live)) {
            probeDrawAfterCapture = false;
            GlassProbe.event("PANE_DRAW", this,
                    "captureId=" + probeCaptureId + " drawnLive=" + live
                            + " content=" + captureContent + " size=" + getWidth() + "x" + getHeight()
                            + " source=" + GlassTrace.id(source));
        }
        if (!isCapturing() && !suspended) {
            GlassTrace.presented(getRootView(), this, source, live && captureContent == CaptureContent.CAPTURE_LIVE_CONTENT);
            if (presentedLive == null || presentedLive != live) {
                presentedLive = live;
                GlassTrace.event(getRootView(), this, source, live ? "PRESENTING_LIVE" : "PRESENTING_TRANSPARENT",
                        "draw-result", "captureContent=" + captureContent + " " + backdrop.status());
            }
        }
        if (live) {
            if (!backdrop.inspectingPaneInput()) drawTopWash(canvas, material);
            return;
        }
        if (!suspended && recovery.state() == SurfaceRecovery.State.LIVE && backdrop.wasDropped()) {
            failed(SystemClock.uptimeMillis(), false, "display-list-lost");
        }
        // A new activity, source, or geometry must be recaptured before presentation. Drawing
        // nothing is safer than retaining unrelated chat pixels or flashing a static slab.
    }
}
