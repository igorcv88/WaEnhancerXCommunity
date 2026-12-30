package com.waenhancer.xposed.features.customization;

import com.waenhancer.xposed.utils.PreviewMetrics;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.content.res.ColorStateList;
import android.os.Build;
import android.os.SystemClock;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.ViewTreeObserver;
import android.widget.AbsListView;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import com.waenhancer.config.GlassSurfaceCatalog;
import com.waenhancer.config.LiquidGlassSettings.Surface;
import com.waenhancer.diagnostics.InspectorTrace;
import com.waenhancer.theme.FmxHeaderPresentation;
import com.waenhancer.theme.GlassMaterialDrawable;
import com.waenhancer.theme.GlassPane;
import com.waenhancer.theme.GlassRole;
import com.waenhancer.theme.GlassSpec;
import com.waenhancer.theme.SegmentedChromeLayout;
import com.waenhancer.theme.WallpaperUnderlay;
import com.waenhancer.theme.ComposerGeometry;
import com.waenhancer.theme.GlassTrace;
import com.waenhancer.theme.GlassProbe;
import com.waenhancer.theme.ComposerTransition;
import com.waenhancer.theme.RecorderLayout;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.WeakHashMap;
import java.util.function.Supplier;

/**
 * The conversation screen's header and composer as WaThemer builds them
 * ({@code GlassConversation.kt}, GPL-3.0, ayane-04/wathemer@d39b293).
 *
 * <p>The header holder and the footer float over the message list, and the list is padded with
 * {@code clipToPadding=false}, so messages rest clear of the chrome but scroll behind it. A
 * {@link GlassPane} under the header capsule and under the input row then transmits the list
 * moving behind them, over the wallpaper. WhatsApp's own views are never reparented: panes are
 * added beneath them and WhatsApp's opaque fills are cleared.</p>
 *
 * <p>Every change is recorded with its original value and undone when the surface is switched
 * off, so the screen returns to WhatsApp's native layout without being reopened.</p>
 */
final class ConversationGlassPanes {

    /** Inset of the header capsule from the screen edge. */
    private static final float PILL_INSET_DP = 6f;
    /** Trimmed off the Back button's band before the capsule is grown past it. */
    private static final float PILL_TRIM_DP = 4f;
    /** Deliberately more than fits: the capsule fills the header band, no slivers around it. */
    private static final float CAPSULE_GROW_DP = 8f;
    /** Resting clearance between the chrome and the first/last message. */
    private static final float CHROME_GAP_DP = 6f;
    /** Composer pill grown past input_layout so its icons are not flush. */
    private static final float COMPOSE_PAD_DP = 5f;
    /** Composer row lifted off the bottom edge so the pill reads as floating. */
    private static final float COMPOSE_LIFT_DP = 6f;
    /** Ceiling on the composer pill's corner radius: half the single-row height. */
    private static final float COMPOSE_MAX_RADIUS_DP = 24f;

    static final String FMX_CONTAINER_ID = "fixed_business_context_card_container";
    private static final String FMX_UPPER_ID = "fmx_v2_toolbar_content";
    private static final String FMX_LOWER_ID = "fmx_v2_lower_block";

    interface Host {
        boolean toolbarsEnabled();
        boolean composerEnabled();
        /** The material for an enabled surface; the panes ask on every draw. */
        GlassSpec material(View root);
        void report(String key, String message);
        /** Segmented (iOS-inspired) header and composer; off keeps the single capsules. */
        default boolean segmentedChrome() { return false; }
        /** Header glass as the background of a native strip; a no-op while it is already bound. */
        default void bindStrip(View root, View strip) { }
        default void releaseStrip(View root, View strip) { }
    }

    /** One conversation window: what was changed and what to put back. */
    private static final class Screen {
        WeakReference<ViewGroup> holder = new WeakReference<>(null);
        WeakReference<ViewGroup> headerSource = new WeakReference<>(null);
        WeakReference<ViewGroup> coordinator = new WeakReference<>(null);
        WeakReference<ViewGroup> footer = new WeakReference<>(null);
        WeakReference<ViewGroup> listHost = new WeakReference<>(null);
        WeakReference<AbsListView> list = new WeakReference<>(null);
        WeakReference<View> wallpaper = new WeakReference<>(null);

        WallpaperUnderlay band;
        GlassPane capsule, composer;
        /** Segmented chrome: the header's Back circle and actions capsule (the contact capsule
         * is {@link #capsule}), and the composer's attach/camera circles. Null when unsplit. */
        GlassPane backPane, actionsPane;
        final GlassPane[] composerButtons = new GlassPane[2];
        /** The composer text capsule while the input is split; empty uses the committed pill. */
        final Rect composerText = new Rect();
        /** Native translationX / clip bounds before the header split, restored exactly. */
        final WeakHashMap<View, Float> segmentShifts = new WeakHashMap<>();
        final WeakHashMap<View, Rect> segmentClips = new WeakHashMap<>();
        final FmxHeader fmx = new FmxHeader();
        WeakReference<View> root = new WeakReference<>(null);
        boolean suspended;
        boolean syncingFooter;
        boolean recorderWakeQueued;
        final ReplyFrameForeground replyFrames = new ReplyFrameForeground();
        final ComposerBacking inputBacking = new ComposerBacking(false), audioBacking = new ComposerBacking(true);
        final com.waenhancer.theme.ComposerRebind rebind = new com.waenhancer.theme.ComposerRebind();
        boolean backingVoice;
        boolean wallpaperRebindQueued;
        boolean probeVoice, probeIme;
        View probeQuote;
        final ComposerBackingProbe backingProbe = new ComposerBackingProbe();
        final ConversationDateProbe dateProbe = new ConversationDateProbe();
        final com.waenhancer.theme.DraftRouteGuard draftGuard = new com.waenhancer.theme.DraftRouteGuard();
        final WeakHashMap<View, Drawable> clearDrawables = new WeakHashMap<>();
        WeakReference<View> paletteQuote = new WeakReference<>(null);
        final com.waenhancer.theme.ComposerPalette palette = new com.waenhancer.theme.ComposerPalette();
        ColorStateList paletteColors = ColorStateList.valueOf(com.waenhancer.theme.ComposerPalette.CURRENT_PROFILE_ICON);
        boolean micResolved;
        WeakReference<View> stickyDate = new WeakReference<>(null);
        final com.waenhancer.theme.StickyDatePosition datePosition = new com.waenhancer.theme.StickyDatePosition();
        final java.util.Set<View> tintedWaveforms = java.util.Collections.newSetFromMap(new WeakHashMap<>());
        final WeakHashMap<View, Integer> hiddenLegacyRecorderIndicators = new WeakHashMap<>();
        final ComposerTransition transition = new ComposerTransition();
        ViewTreeObserver.OnPreDrawListener footerPreDraw;
        final Rect committedPane = new Rect();
        final Rect candidatePane = new Rect();
        int committedFooterHeight;
        int originalSystemUiVisibility;
        int originalFitInsetsTypes;
        int originalFitInsetsSides;
        boolean originalFitInsetsIgnoringVisibility;
        // Header and recorder can share clip ancestors. Snapshot the native flags once and
        // restore them only after the last owner releases the group.
        final WeakHashMap<ViewGroup, boolean[]> nativeClipFlags = new WeakHashMap<>();
        final java.util.Set<ViewGroup> headerClipOwners = java.util.Collections.newSetFromMap(new WeakHashMap<>());
        final java.util.Set<ViewGroup> recordingClipOwners = java.util.Collections.newSetFromMap(new WeakHashMap<>());
        String geometryKey;
        View.OnLayoutChangeListener holderListener, footerListener;

        // Originals, recorded once when first changed.
        Integer holderBottomMargin;
        Integer holderTopMargin;
        WeakReference<Window> window = new WeakReference<>(null);
        boolean fullscreenOwned;
        boolean statusBarWasVisible = true;
        int originalSystemBarsBehavior;
        boolean systemBarsBehaviorChanged;
        int originalCutoutMode;
        int fullscreenTopInset;
        Float holderZ;
        final WeakHashMap<View, Drawable> clearedBackgrounds = new WeakHashMap<>();
        /** The compact toolbar hidden under the glass search bar, and its own alpha. */
        WeakReference<View> searchCovered = new WeakReference<>(null);
        float searchCoveredAlpha = 1f;
        boolean searching;
        /** Native strips under the header (the pinned message), moved below the floating capsule. */
        final WeakHashMap<View, com.waenhancer.theme.StickyDatePosition> strips = new WeakHashMap<>();
        final WeakHashMap<View, Float> stripZ = new WeakHashMap<>();
        /** Native horizontal margins: left, right, and 1 when they were start/end. */
        final WeakHashMap<View, int[]> stripMargins = new WeakHashMap<>();
        /** Hairline dividers of the strips, with their native alpha. */
        final WeakHashMap<View, Float> stripLines = new WeakHashMap<>();
        /** Height the strips take below the header, their gap included. */
        int stripSpan;
        final WeakHashMap<View, Drawable> clearedForegrounds = new WeakHashMap<>();
        /** The native icon tint, restored exactly when the composer glass is disabled. */
        final WeakHashMap<ImageView, ColorStateList> originalInputIconTints = new WeakHashMap<>();
        /** Header action icons WhatsApp disables while recording, kept in the header's foreground. */
        final WeakHashMap<ImageView, ColorStateList> headerIconTints = new WeakHashMap<>();
        final WeakHashMap<ImageView, ColorStateList> headerAppliedTints = new WeakHashMap<>();
        final WeakHashMap<TextView, ColorStateList> headerCompoundTints = new WeakHashMap<>();
        final WeakHashMap<TextView, ColorStateList> headerAppliedCompound = new WeakHashMap<>();
        /** The typing/recording subtitle is a native TextEmojiLabel, outside action-icon traversal. */
        final WeakHashMap<TextView, ColorStateList> headerStatusTexts = new WeakHashMap<>();
        final WeakHashMap<TextView, ColorStateList> headerStatusApplied = new WeakHashMap<>();
        final WeakHashMap<TextView, ColorStateList> headerStatusCompounds = new WeakHashMap<>();
        final WeakHashMap<TextView, ColorStateList> headerStatusCompoundApplied = new WeakHashMap<>();
        final WeakHashMap<ImageView, ColorStateList> appliedInputIconTints = new WeakHashMap<>();
        final WeakHashMap<TextView, ColorStateList> inputTextColors = new WeakHashMap<>(), inputAppliedTextColors = new WeakHashMap<>();
        final WeakHashMap<ImageView, ColorStateList> replyAppliedTints = new WeakHashMap<>();
        final WeakHashMap<View, Drawable> voiceBackgrounds = new WeakHashMap<>();
        final WeakHashMap<View, Drawable> voiceClearDrawables = new WeakHashMap<>();
        final WeakHashMap<TextView, ColorStateList> replyTextColors = new WeakHashMap<>();
        final WeakHashMap<TextView, ColorStateList> replyAppliedColors = new WeakHashMap<>();
        final WeakHashMap<ImageView, ColorStateList> replyIconTints = new WeakHashMap<>();
        boolean voiceRecording;
        String voiceGeometryKey;
        final WeakHashMap<View, Float> duplicateReplyAlpha = new WeakHashMap<>();
        /** Native {translationX, translationY} of the red recording indicator before any change. */
        final WeakHashMap<View, float[]> recordingMicOffsets = new WeakHashMap<>();
        /** Incremented on each global layout; with the fingerprint it gates per-frame work. */
        long layoutGeneration, sampledGeneration = -1L;
        int footerFingerprint, composerOwner, sampledFrames, skippedFrames, placements, fallbacks;
        int progressSample = -1;
        final SegmentedChromeLayout.Motion composerMotion = new SegmentedChromeLayout.Motion();
        /** Decoration (native backing clear, quote, mic) still owed for the current geometry. */
        boolean decorationPending;
        int decorationAttempts;
        Object decoratedMaterial;
        String laneKey;
        int topTraces;
        String topKey;
        final int[] location = new int[2];
        Integer listHostBottomMargin;
        Integer listHostTopMargin;
        WeakReference<ViewGroup> topExtendedHost = new WeakReference<>(null);
        Integer floatedFooterHeight;
        Float footerTranslationY;
        int[] listPadding;
        Boolean listClipToPadding;

        boolean headerOn, footerOn;
    }

    private static final class FmxHeader {
        WeakReference<FrameLayout> host = new WeakReference<>(null);
        GlassPane pane;
        boolean expanded;
        String presentingGlass;
        long lastLiveFrame = -1L;
        int actionReservation;
        int actionReservationWidth;
        WeakReference<AbsListView> paddedList = new WeakReference<>(null);
        final FmxHeaderPresentation.ListReservation listReservation = new FmxHeaderPresentation.ListReservation();
        WeakReference<View> paddedUpper = new WeakReference<>(null);
        FmxHeaderPresentation.Padding nativePadding, appliedPadding;
        final Rect upperVisible = new Rect(), lowerVisible = new Rect(), searchVisible = new Rect();
        final Rect upperBounds = new Rect(), lowerBounds = new Rect(), compactBounds = new Rect();
        final FmxHeaderLayout layout = new FmxHeaderLayout();
        final Matrix projection = new Matrix();
        final RectF transformedBounds = new RectF();
        final Rect localClip = new Rect(), mappedClip = new Rect();
        WeakReference<View> upper = new WeakReference<>(null), lower = new WeakReference<>(null);
        WeakReference<View> toolbarForegroundOwner = new WeakReference<>(null);
        Drawable toolbarForeground;
        final WeakHashMap<TextView, ColorStateList> texts = new WeakHashMap<>();
        final WeakHashMap<TextView, ColorStateList> appliedTexts = new WeakHashMap<>();
        final WeakHashMap<TextView, ColorStateList> compounds = new WeakHashMap<>();
        final WeakHashMap<TextView, ColorStateList> appliedCompounds = new WeakHashMap<>();
        final WeakHashMap<ImageView, ColorStateList> icons = new WeakHashMap<>();
        final WeakHashMap<ImageView, ColorStateList> appliedIcons = new WeakHashMap<>();
        final WeakHashMap<View, Boolean> backings = new WeakHashMap<>();
        ColorStateList primary, secondary;

        boolean owns(View view) {
            View card = host.get();
            return card != null && (card == view || isAncestor(card, view));
        }
    }

    private final Host host;
    private final WeakHashMap<View, Screen> screens = new WeakHashMap<>();
    private final WeakHashMap<View, WeakReference<Window>> windows = new WeakHashMap<>();
    private final Rect rect = new Rect();

    ConversationGlassPanes(Host host) {
        this.host = host;
    }

    /** The lifecycle callback owns the activity/window identity; never infer it from a View. */
    void setActivityWindow(View root, Window window) {
        if (root == null || window == null) return;
        WeakReference<Window> reference = new WeakReference<>(window);
        windows.put(root, reference);
        Screen screen = screens.get(root);
        if (screen != null) screen.window = reference;
    }

    /**
     * Whether a pane, not a background drawable, themes this view: the holder, the footer and the
     * views whose fill was cleared for a pane. The drawable path must skip them, or it would paint
     * an opaque material over the pane. Other views inside the chrome keep the drawable path.
     */
    boolean owns(View view) {
        for (Screen screen : screens.values()) {
            if (screen.headerOn && view == screen.holder.get()) return true;
            if (screen.headerOn && screen.fmx.owns(view)) return true;
            ViewGroup footer = screen.footer.get();
            if (screen.footerOn && footer != null && (view == footer || isAncestor(footer, view))) {
                if (view == footer || ownedComposerNode(view, footer)) return true;
            }
            if (screen.replyFrames.owns(view) || screen.inputBacking.owns(view) || screen.audioBacking.owns(view)) return true;
            if (screen.clearedBackgrounds.containsKey(view)) return true;
            if (screen.voiceBackgrounds.containsKey(view)) return true;
        }
        return false;
    }

    private static boolean ownedComposerNode(View view, ViewGroup footer) {
        String name = resourceName(view);
        if ("input_layout".equals(name) || "edit_layout".equals(name)
                || "voice_note_stub".equals(name) || "voice_note_draft_layout_v2".equals(name)) return true;
        // Quote containers in this footer use its existing pane, not a nested glass drawable.
        return name.contains("quoted_message") || name.contains("reply_preview");
    }

    /** Background setters only rearm the existing reconciliation pass; never clear on the
     * native setter stack or let generic drawable discovery compete for the same slot. */
    boolean onBackgroundChanged(View view) { return onBackgroundChanged(view, null); }
    boolean onBackgroundChanged(View view, String property) {
        Screen screen = screens.get(view.getRootView());
        if (screen != null && screen.band != null && screen.wallpaper.get() != null
                && (view == screen.wallpaper.get() || isAncestor(screen.wallpaper.get(), view))
                && !screen.wallpaperRebindQueued && !screen.suspended) {
            screen.wallpaperRebindQueued = true;
            view.postOnAnimation(() -> {
                screen.wallpaperRebindQueued = false;
                if (!screen.suspended && screen.band != null) screen.band.setWallpaper(screen.wallpaper.get());
            });
        }
        if (screen != null && screen.headerOn && screen.fmx.owns(view)) return true;
        ViewGroup footer = screen == null ? null : screen.footer.get();
        if (screen == null || !screen.footerOn || footer == null
                || (view != footer && !isAncestor(footer, view))) return false;
        boolean owned = ownedComposerNode(view, footer) || view == footer
                || screen.replyFrames.owns(view) || screen.inputBacking.owns(view) || screen.audioBacking.owns(view)
                || screen.clearDrawables.containsKey(view) || screen.voiceClearDrawables.containsKey(view);
        if (!screen.syncingFooter && !screen.suspended) {
            if ("foreground".equals(property)) screen.replyFrames.nativeAssignment(view);
            screen.inputBacking.nativeAssignment(view, property);
            screen.audioBacking.nativeAssignment(view, property);
            screen.backingProbe.property(view);
        }
        // Every footer rebind can introduce a wrapper. Only resolution (next frame) may clear it.
        if (!screen.syncingFooter && !screen.suspended && screen.rebind.request()) {
            final ViewGroup currentFooter = footer;
            footer.postOnAnimation(() -> {
                if (screen.suspended || !screen.footerOn || screen.footer.get() != currentFooter
                        || !currentFooter.isAttachedToWindow() || !screen.rebind.consume()) return;
                screen.sampledGeneration = -1L;
                currentFooter.invalidate();
            });
        }
        return owned;
    }

    /**
     * The window is going away: undo everything and drop its entry. The entry's panes reach the
     * window's root through their parents, so a weak key alone would never let it be collected.
     */
    void release(View root) {
        Screen screen = root == null ? null : screens.remove(root);
        if (root != null) windows.remove(root);
        if (screen == null) return;
        try {
            if (screen.headerOn) disableHeader(screen);
            if (screen.footerOn) disableFooter(screen);
        } catch (Throwable error) {
            host.report("conv-release-error", "conversation panes release failed: " + error);
        }
    }

    void setSuspended(View root, boolean suspended) {
        Screen screen = screens.get(root);
        if (screen == null) return;
        screen.suspended = suspended;
        if (screen.band != null) screen.band.setProjectionSuspended(suspended);
        if (suspended) {
            screen.replyFrames.retain(null);
            restoreReplyContrast(screen);
            restoreIcons(screen.originalInputIconTints, screen.appliedInputIconTints);
            restoreTexts(screen.inputTextColors, screen.inputAppliedTextColors);
            screen.rebind.reset();
            screen.inputBacking.restore();
            screen.audioBacking.restore();
            for (View wave : screen.tintedWaveforms) NativeWaveformTint.remove(wave);
            screen.tintedWaveforms.clear();
        }
        if (!suspended) {
            // A resumed (re-entered) chat measures its top continuity again.
            screen.topTraces = 0;
            screen.topKey = null;
            screen.sampledGeneration = -1L;
        }
        if (suspended) finishFmx(screen, "suspended");
        if (screen.capsule != null) screen.capsule.setSuspended(suspended);
        if (screen.composer != null) screen.composer.setSuspended(suspended);
        if (suspended) {
            hideSegment(screen.backPane);
            hideSegment(screen.actionsPane);
            for (GlassPane button : screen.composerButtons) hideSegment(button);
        }
    }

    /**
     * Native recorder visibility/inflation (and its first timer text) can precede the global
     * layout that swaps input and recorder. Each genuine start/end opens one transition epoch and
     * wakes exactly one decoration frame; timer ticks within an epoch wake nothing. Decoration
     * never runs on WhatsApp's visibility/inflation stack and never consumes touch.
     */
    void onRecorderSignal(View changed) {
        if (changed == null || !host.composerEnabled()) return;
        Screen screen = screens.get(changed.getRootView());
        if (screen == null || !screen.footerOn || screen.suspended) {
            if (GlassProbe.enabled()) GlassProbe.event("RECORDER_SIGNAL_UNROUTED", changed,
                    "screen=" + (screen != null) + " footerOn=" + (screen != null && screen.footerOn));
            return;
        }
        ViewGroup footer = screen.footer.get();
        if (footer == null || !isAncestor(footer, changed)) {
            if (GlassProbe.enabled()) GlassProbe.event("RECORDER_SIGNAL_OUTSIDE_FOOTER", changed,
                    "footer=" + GlassTrace.id(footer));
            return;
        }
        View anchor = null;
        for (View node = changed; node != footer && node != null; node = parentView(node)) {
            if (isRecorderAnchor(node)) {
                anchor = node;
                break;
            }
        }
        if (anchor == null || (changed instanceof TextView
                && !isElapsedTime(((TextView) changed).getText()))) return;
        long now = SystemClock.uptimeMillis();
        View draft = findById(footer, "voice_note_draft_layout_v2");
        boolean bridgingDraft = screen.draftGuard.hold(draft, measuredDraft(draft, footer),
                draft != null && draft.isAttachedToWindow() && draft.isShown(), now);
        boolean shown = bridgingDraft || recorderShown(footer);
        boolean accepted = screen.transition.signal(shown, now);
        if (GlassProbe.enabled()) GlassProbe.event("RECORDER_SIGNAL", anchor,
                "accepted=" + accepted + " shown=" + shown
                        + " epoch=" + screen.transition.epoch()
                        + " state=" + screen.transition.state()
                        + " footer=" + GlassTrace.id(footer));
        // Physical panel swaps within an epoch still need reconciliation.
        screen.sampledGeneration = -1L;
        screen.decorationPending = true;
        screen.decorationAttempts = 0;
        if (accepted) GlassProbe.event("RECORDER_MODE_CHANGED", footer,
                "recording=" + shown + " epoch=" + screen.transition.epoch());
        if (accepted) GlassTrace.event(screen.root.get(), screen.composer, anchor,
                shown ? "RECORD_START_SIGNAL" : "RECORD_END_SIGNAL", "native-recorder-visibility",
                "epoch=" + screen.transition.epoch() + " anchor=" + resourceName(anchor)
                        + " nativeT=" + now);
        footer.postInvalidateOnAnimation();
        // The native visibility hook often fires before the recorder's layout invalidates its
        // host. Queue an immediate read on the UI loop; a touch/scroll must not be required to
        // publish the first recording frame (or to restore the input on cancel).
        if (screen.recorderWakeQueued) return;
        screen.recorderWakeQueued = true;
        final long signalEpoch = screen.transition.epoch();
        footer.post(() -> {
            screen.recorderWakeQueued = false;
            if (GlassProbe.enabled()) GlassProbe.event("RECORDER_WAKE", footer,
                    "signalEpoch=" + signalEpoch + " currentEpoch=" + screen.transition.epoch()
                            + " active=" + screen.footerOn + " suspended=" + screen.suspended);
            if (screen.footerOn && !screen.suspended && screen.footer.get() == footer) syncFooter(screen);
        });
    }

    private static boolean isRecorderAnchor(View view) {
        int id = view.getId();
        return id != View.NO_ID && id != 0
                && (id == idOf(view, "voice_note_stub") || id == idOf(view, "voice_note_draft_layout_v2"));
    }

    private static boolean recorderShown(ViewGroup footer) {
        return activeVoicePanel(footer, findById(footer, "input_layout")) != null;
    }

    /** Called on every global layout of a window; cheap when nothing changed. */
    void sync(View root) {
        if (root == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return;
        try {
            Screen screen = screens.get(root);
            if (screen == null && !host.toolbarsEnabled() && !host.composerEnabled()) return;
            if (screen != null) screen.layoutGeneration++;
            ViewGroup holder = find(root, "search_fragment_and_toolbar_holder");
            ViewGroup footer = find(root, "footer");
            if (footer != null && findById(footer, "input_layout") == null
                    && !(screen != null && screen.footer.get() == footer)
                    && findVoicePanel(footer, null) == null) footer = null;
            if (screen == null) {
                if (holder == null && footer == null) return;
                screen = new Screen();
                screen.root = new WeakReference<>(root);
                WeakReference<Window> window = windows.get(root);
                if (window != null) screen.window = window;
                screens.put(root, screen);
            }
            screen.coordinator = new WeakReference<>(find(root, "coordinator"));
            View wallpaper = findById(root, "conversation_background");
            screen.wallpaper = new WeakReference<>(wallpaper);

            ViewGroup listHost = footer != null && footer.getParent() instanceof ViewGroup
                    ? listHost((ViewGroup) footer.getParent()) : null;

            screen.headerSource = new WeakReference<>(listHost);
            if (screen.listHost.get() == null && listHost != null) {
                screen.listHost = new WeakReference<>(listHost);
                screen.list = new WeakReference<>(firstList(listHost));
            }
            // A restored chat can replace its list after the first discovery. Padding a detached
            // list leaves the live one clipped below the header until the chat is re-entered.
            AbsListView paddedList = screen.list.get();
            ViewGroup knownHost = screen.listHost.get();
            if (knownHost != null && (paddedList == null || !paddedList.isAttachedToWindow())) {
                AbsListView live = firstList(knownHost);
                if (live != null && live != paddedList) {
                    restoreListPadding(screen);
                    screen.list = new WeakReference<>(live);
                    host.report("conv-list-rebound", "conversation list replaced; padding moved to live list");
                }
            }

            boolean wantHeader = host.toolbarsEnabled() && holder instanceof FrameLayout
                    && screen.coordinator.get() != null;
            boolean wantFooter = host.composerEnabled() && footer instanceof FrameLayout
                    && listHost != null;
            if (holder != null && !(holder instanceof FrameLayout)) {
                host.report("conv-holder-type", "conversation header is " + holder.getClass().getName()
                        + ", not a FrameLayout; header panes skipped");
            }
            if (footer != null && !(footer instanceof FrameLayout)) {
                host.report("conv-footer-type", "conversation footer is " + footer.getClass().getName()
                        + ", not a FrameLayout; composer pane skipped");
            }

            if (wantHeader) enableHeader(screen, holder); else if (screen.headerOn) disableHeader(screen);
            if (wantFooter) enableFooter(screen, footer, listHost); else if (screen.footerOn) disableFooter(screen);
            positionStrips(screen, root);
            syncListPadding(screen);
            View date = screen.headerOn ? findById(root, "date_divider_header") : null;
            if (date != screen.stickyDate.get()) {
                restoreStickyDate(screen);
                screen.stickyDate = new WeakReference<>(date);
            }
            positionStickyDate(screen, root);
            if (!screen.headerOn && !screen.footerOn) screens.remove(root);
        } catch (Throwable error) {
            host.report("conv-sync-error", "conversation panes skipped: " + error);
        }
    }

    /** Samples native animation properties before the window's frame is drawn. */
    void onFrame(View root) {
        Screen screen = screens.get(root);
        if (screen == null || screen.suspended || !screen.headerOn) return;
        syncFmx(screen);
        ViewGroup holder = screen.holder.get();
        if (holder != null) {
            // WhatsApp can close the bar or put its fill back without a layout.
            View searchBar = searchBarOf(holder);
            boolean searching = searchBar != null;
            if (searching != screen.searching) {
                screen.searching = searching;
                syncHeader(screen);
            }
            if (!searching) uncoverToolbar(screen);
            else if (screen.capsule != null && screen.capsule.getParent() == holder)
                clearSearchFills(screen, holder, searchBar);
        }
        positionStrips(screen, root);
        positionStickyDate(screen, root);
    }

    private static void positionStickyDate(Screen screen, View root) {
        if (screen.suspended || !screen.headerOn) return;
        View date = screen.stickyDate.get(), holder = screen.holder.get();
        if (date == null || holder == null || !date.isAttachedToWindow()) return;
        float current = date.getTranslationY();
        float baseTop = screenTop(date) - current;
        float gap = 4f * date.getResources().getDisplayMetrics().density;
        float applied = screen.datePosition.place(current, baseTop,
                screenTop(holder) + holder.getHeight() + screen.stripSpan,
                screenTop(root) + screen.fullscreenTopInset, gap);
        if (Float.compare(current, applied) != 0) date.setTranslationY(applied);
    }
    /**
     * WhatsApp stacks full-width strips, such as the pinned message, right below its header. The
     * header floats here, so the content starts behind it and a strip would show between the
     * capsules. Each strip becomes a glass capsule of its own under the header, as wide as
     * the whole row above it: from the Back circle to the end of the actions. The native content, animations and clicks stay.
     */
    private void positionStrips(Screen screen, View root) {
        // The expanded business card owns the space under the header while it is open.
        if (screen.suspended || screen.fmx.expanded) return;
        ViewGroup holder = screen.holder.get();
        View list = screen.list.get();
        if (!screen.headerOn || holder == null || list == null || !holder.isLaidOut()) {
            restoreStrips(screen, Collections.emptyList());
            return;
        }
        float d = root.getResources().getDisplayMetrics().density;
        int headerBottom = screenTop(holder) + holder.getHeight();
        List<View> found = new ArrayList<>(2);
        // Siblings of the list and of its containers, up to the container shared with the header.
        for (View node = list; node != null && node != root; node = parentView(node)) {
            if (!(node.getParent() instanceof ViewGroup)) break;
            ViewGroup parent = (ViewGroup) node.getParent();
            for (int i = 0; i < parent.getChildCount(); i++) {
                View child = parent.getChildAt(i);
                if (child != node && isHeaderStrip(screen, root, holder, child, headerBottom, 96f * d))
                    found.add(child);
            }
            if (isAncestor(parent, holder)) break;
        }
        restoreStrips(screen, found);
        if (found.isEmpty()) return;
        float top = Float.MAX_VALUE, bottom = 0f;
        for (View strip : found) {
            float base = screenTop(strip) - strip.getTranslationY();
            top = Math.min(top, base);
            bottom = Math.max(bottom, base + strip.getHeight());
        }
        // The same spacing as between the header's own segments, measured from the capsule.
        float gap = CHROME_GAP_DP * d;
        float edge = headerBottom;
        FrameLayout.LayoutParams capsule = screen.capsule != null && screen.capsule.getParent() == holder
                ? (FrameLayout.LayoutParams) screen.capsule.getLayoutParams() : null;
        if (capsule != null && capsule.height > 0)
            edge = Math.min(edge, screenTop(holder) + capsule.topMargin + capsule.height);
        for (View strip : found) {
            com.waenhancer.theme.StickyDatePosition position = screen.strips.get(strip);
            if (position == null) {
                screen.strips.put(strip, position = new com.waenhancer.theme.StickyDatePosition());
                screen.stripZ.put(strip, strip.getTranslationZ());
                // Rows scroll behind the header, so they must pass behind the strip as well.
                if (strip.getTranslationZ() < .5f) strip.setTranslationZ(.5f);
            }
            float current = strip.getTranslationY();
            // One offset for the whole stack keeps WhatsApp's order and spacing.
            float applied = position.place(current, top, edge, 0f, gap);
            if (Float.compare(current, applied) != 0) strip.setTranslationY(applied);
            if (capsule != null && capsule.width > 0) dressStrip(screen, root, holder, strip, d);
        }
        int span = Math.max(0, Math.round(Math.max(top, edge + gap) + bottom - top - headerBottom));
        if (span != screen.stripSpan) {
            screen.stripSpan = span;
            list.requestLayout(); // the list padding follows on the next layout pass
        }
    }

    private void dressStrip(Screen screen, View root, ViewGroup holder, View strip, float d) {
        if (strip.getHeight() <= 2f * d) {
            hideStripLine(screen, strip);
            return;
        }
        // Loading bars and the like are moved, not turned into a capsule.
        if (strip.getHeight() < 24f * d) return;
        alignStrip(screen, holder, strip, Math.round(PILL_INSET_DP * d));
        host.bindStrip(root, strip);
        if (strip instanceof ViewGroup) clearStripFills(screen, strip, (ViewGroup) strip, d, 0);
    }

    /** Horizontal margins only, so the native content is laid out inside the capsule. */
    private static void alignStrip(Screen screen, ViewGroup holder, View strip, int inset) {
        if (!(strip.getLayoutParams() instanceof ViewGroup.MarginLayoutParams)
                || !(strip.getParent() instanceof ViewGroup)) return;
        ViewGroup parent = (ViewGroup) strip.getParent();
        int[] at = new int[2];
        holder.getLocationOnScreen(at);
        int left = at[0] + inset, right = at[0] + holder.getWidth() - inset;
        parent.getLocationOnScreen(at);
        int marginLeft = left - at[0] - parent.getPaddingLeft();
        int marginRight = at[0] + parent.getWidth() - parent.getPaddingRight() - right;
        if (marginLeft < 0 || marginRight < 0) return;
        ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) strip.getLayoutParams();
        if (!screen.stripMargins.containsKey(strip)) {
            screen.stripMargins.put(strip, lp.isMarginRelative()
                    ? new int[]{lp.getMarginStart(), lp.getMarginEnd(), 1}
                    : new int[]{lp.leftMargin, lp.rightMargin, 0});
        }
        boolean rtl = parent.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
        int start = rtl ? marginRight : marginLeft, end = rtl ? marginLeft : marginRight;
        if (lp.isMarginRelative() && lp.getMarginStart() == start && lp.getMarginEnd() == end) return;
        lp.setMarginStart(start);
        lp.setMarginEnd(end);
        strip.setLayoutParams(lp);
    }

    /** Solid fills that span the strip would cover its glass; smaller and pressed states stay. */
    private static void clearStripFills(Screen screen, View strip, ViewGroup group, float d, int depth) {
        if (depth > 3) return;
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            if (child.getVisibility() != View.VISIBLE || child.getWidth() < strip.getWidth() * .9f) continue;
            if (child.getHeight() > 0 && child.getHeight() <= 2f * d) {
                hideStripLine(screen, child);
                continue;
            }
            Drawable fill = child.getBackground();
            if (child.getHeight() >= strip.getHeight() * .9f && (fill instanceof ColorDrawable
                    || fill instanceof android.graphics.drawable.GradientDrawable)) clearBackground(screen, child);
            if (child instanceof ViewGroup) clearStripFills(screen, strip, (ViewGroup) child, d, depth + 1);
        }
    }

    private static void hideStripLine(Screen screen, View line) {
        if (!screen.stripLines.containsKey(line)) screen.stripLines.put(line, line.getAlpha());
        if (line.getAlpha() != 0f) line.setAlpha(0f);
    }

    private void undressStrip(Screen screen, View strip) {
        View root = screen.root.get();
        if (root != null) host.releaseStrip(root, strip);
        restoreUnder(screen, strip);
        for (View line : new ArrayList<>(screen.stripLines.keySet())) {
            if (line != null && (line == strip || isAncestor(strip, line)))
                line.setAlpha(screen.stripLines.remove(line));
        }
        int[] margins = screen.stripMargins.remove(strip);
        if (margins == null || !(strip.getLayoutParams() instanceof ViewGroup.MarginLayoutParams)) return;
        ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) strip.getLayoutParams();
        if (margins[2] == 1) {
            lp.setMarginStart(margins[0]);
            lp.setMarginEnd(margins[1]);
        } else {
            // Integer.MIN_VALUE is the platform's "start/end not set".
            lp.setMarginStart(Integer.MIN_VALUE);
            lp.setMarginEnd(Integer.MIN_VALUE);
            lp.leftMargin = margins[0];
            lp.rightMargin = margins[1];
        }
        strip.setLayoutParams(lp);
    }

    private static boolean isHeaderStrip(Screen screen, View root, ViewGroup holder, View view,
                                         int headerBottom, float maxHeight) {
        if (view.getVisibility() != View.VISIBLE || view.getHeight() <= 0 || view.getHeight() > maxHeight
                || (view.getWidth() < root.getWidth() * .9f && !screen.strips.containsKey(view))
                || view instanceof GlassPane || view instanceof WallpaperUnderlay) return false;
        View date = screen.stickyDate.get(), footer = screen.footer.get(), card = screen.fmx.host.get();
        for (View owned : new View[]{holder, date, footer, card}) {
            if (owned != null && (view == owned || isAncestor(view, owned) || isAncestor(owned, view))) return false;
        }
        return screenTop(view) - view.getTranslationY() < headerBottom;
    }

    /** Puts back every strip that is not in {@code keep}. */
    private void restoreStrips(Screen screen, List<View> keep) {
        for (View strip : new ArrayList<>(screen.strips.keySet())) {
            if (strip == null || keep.contains(strip)) continue;
            strip.setTranslationY(screen.strips.remove(strip).restore(strip.getTranslationY()));
            Float z = screen.stripZ.remove(strip);
            if (z != null) strip.setTranslationZ(z);
            undressStrip(screen, strip);
        }
        if (keep.isEmpty()) screen.stripSpan = 0;
    }

    private static void restoreStickyDate(Screen screen) {
        View date = screen.stickyDate.get();
        if (date != null) date.setTranslationY(screen.datePosition.restore(date.getTranslationY()));
        else screen.datePosition.restore(0f);
        screen.stickyDate.clear();
    }

    // ── Header ────────────────────────────────────────────────────────────────────

    private void enableHeader(Screen screen, ViewGroup holder) {
        if (screen.holder.get() != holder) {
            // WhatsApp replaced the header: what was recorded belongs to a view that is gone.
            if (screen.headerOn) disableHeader(screen);
            screen.holder = new WeakReference<>(holder);
        }
        screen.headerOn = true;
        View root = screen.root.get();
        View card = root == null ? null : findById(root, FMX_CONTAINER_ID);
        FrameLayout fmxHost = card instanceof FrameLayout && !isAncestor(holder, card)
                && !isAncestor(card, holder) && backdropOutside(card, screen.list.get())
                && findById(card, FMX_UPPER_ID) != null && findById(card, FMX_LOWER_ID) != null
                ? (FrameLayout) card : null;
        if (screen.fmx.host.get() != fmxHost) {
            finishFmx(screen, "rebind");
            restoreFmxSpacing(screen.fmx);
            removePane(screen.fmx.pane);
            screen.fmx.pane = null;
            screen.fmx.host = new WeakReference<>(fmxHost);
            screen.fmx.paddedList.clear();
            screen.fmx.listReservation.reset();
        }
        enableConversationFullscreen(screen, holder);
        if (screen.holderListener == null) {
            screen.holderListener = (v, l, t, r, b, ol, ot, or, ob) -> {
                if (screen.headerOn) syncHeader(screen);
            };
            holder.addOnLayoutChangeListener(screen.holderListener);
        }
        syncHeader(screen);
        if (!screen.suspended && fmxHost != null) syncFmxSpacing(screen.fmx, holder, fmxHost);
    }

    /** Hide only the status bar in a glass-header conversation. WhatsApp's navigation bar,
     * keyboard and other activities are not modified. Restore window flags on exit. */
    private void enableConversationFullscreen(Screen screen, ViewGroup holder) {
        View root = screen.root.get();
        Window window = screen.window.get();
        if (window == null || root == null) return;
        if (!screen.fullscreenOwned) {
            WindowManager.LayoutParams original = window.getAttributes();
            screen.originalSystemUiVisibility = window.getDecorView().getSystemUiVisibility();
            screen.originalFitInsetsTypes = original.getFitInsetsTypes();
            screen.originalFitInsetsSides = original.getFitInsetsSides();
            screen.originalFitInsetsIgnoringVisibility = original.isFitInsetsIgnoringVisibility();
            // Explicit top-only edge-to-edge policy. Keeping navigation/IME fitting native
            // avoids replacing WhatsApp's inset listener or breaking adjustResize.
            original.setFitInsetsTypes(screen.originalFitInsetsTypes
                    & ~WindowInsets.Type.statusBars() & ~WindowInsets.Type.displayCutout());
            // LAYOUT_STABLE is deliberately not set: with it, legacy fitsSystemWindows views are
            // given the *hidden* status-bar height as system-window insets (stable insets), so a
            // WhatsApp root that fits system windows keeps a top padding with nothing drawn in
            // it: the black strip above the floating header.
            window.getDecorView().setSystemUiVisibility((screen.originalSystemUiVisibility
                    & ~View.SYSTEM_UI_FLAG_LAYOUT_STABLE) | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
            screen.originalCutoutMode = original.layoutInDisplayCutoutMode;
            WindowInsets insets = root.getRootWindowInsets();
            if (insets != null) {
                screen.statusBarWasVisible = insets.isVisible(WindowInsets.Type.statusBars());
                screen.fullscreenTopInset = insets.getInsetsIgnoringVisibility(
                        WindowInsets.Type.statusBars()).top;
                if (insets.getDisplayCutout() != null) {
                    screen.fullscreenTopInset = Math.max(screen.fullscreenTopInset,
                            insets.getDisplayCutout().getSafeInsetTop());
                }
            }
            original.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            window.setAttributes(original);
            // FLAG_FULLSCREEN ignores SOFT_INPUT_ADJUST_RESIZE on Android. The chat composer
            // needs native IME resizing, so hide the status bar via insets only.
            WindowInsetsController controller = window.getInsetsController();
            if (controller != null) {
                screen.originalSystemBarsBehavior = controller.getSystemBarsBehavior();
                screen.systemBarsBehaviorChanged = true;
                controller.setSystemBarsBehavior(
                        WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                controller.hide(WindowInsets.Type.statusBars());
            }
            screen.fullscreenOwned = true;
            host.report("conversation-fullscreen", "conversation status bar hidden; navigation and IME preserved");
        }
        WindowInsets currentInsets = root.getRootWindowInsets();
        if (currentInsets != null) {
            // The header stays below the line the status bar/cutout would occupy, whether or not
            // WhatsApp's own root still pads for it. With a padded parent (the accepted build)
            // this is the same screen position as before; with a parent at y=0 the name does
            // not move up into the camera area.
            int cutout = currentInsets.getDisplayCutout() == null ? 0
                    : currentInsets.getDisplayCutout().getSafeInsetTop();
            int statusLine = currentInsets.getInsetsIgnoringVisibility(
                    WindowInsets.Type.statusBars()).top;
            screen.fullscreenTopInset = Math.max(cutout, statusLine);
        }
        if (holder.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) holder.getLayoutParams();
            if (screen.holderTopMargin == null) screen.holderTopMargin = lp.topMargin;
            int spacing = Math.round(1f * holder.getResources().getDisplayMetrics().density);
            int parentTop = holder.getParent() instanceof View ? screenTop((View) holder.getParent()) : 0;
            int target = screen.holderTopMargin + Math.max(0, screen.fullscreenTopInset - parentTop) + spacing;
            if (lp.topMargin != target) {
                lp.topMargin = target;
                holder.setLayoutParams(lp);
            }
        }
    }

    private void restoreConversationFullscreen(Screen screen) {
        if (!screen.fullscreenOwned) return;
        Window window = screen.window.get();
        if (window != null) {
            WindowInsetsController controller = window.getInsetsController();
            if (controller != null) {
                if (screen.statusBarWasVisible) controller.show(WindowInsets.Type.statusBars());
                if (screen.systemBarsBehaviorChanged) {
                    controller.setSystemBarsBehavior(screen.originalSystemBarsBehavior);
                }
            }
            WindowManager.LayoutParams attrs = window.getAttributes();
            attrs.layoutInDisplayCutoutMode = screen.originalCutoutMode;
            attrs.setFitInsetsTypes(screen.originalFitInsetsTypes);
            attrs.setFitInsetsSides(screen.originalFitInsetsSides);
            attrs.setFitInsetsIgnoringVisibility(screen.originalFitInsetsIgnoringVisibility);
            window.getDecorView().setSystemUiVisibility(screen.originalSystemUiVisibility);
            window.setAttributes(attrs);
        }
        screen.systemBarsBehaviorChanged = false;
        screen.fullscreenOwned = false;
    }

    /** Negative bottom margin grows the coordinator up under the header; Z keeps rows beneath it. */
    private void floatHeader(Screen screen, ViewGroup holder) {
        int h = holder.getHeight();
        if (h <= 0 || !(holder.getLayoutParams() instanceof ViewGroup.MarginLayoutParams)) return;
        ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) holder.getLayoutParams();
        if (screen.holderBottomMargin == null) {
            screen.holderBottomMargin = lp.bottomMargin;
            screen.holderZ = holder.getTranslationZ();
        }
        if (lp.bottomMargin == -h - lp.topMargin) return;
        // Offset the complete header reservation, including its safe-area margin. The list
        // then starts at the parent's origin and gets one coordinate-derived resting pad.
        lp.bottomMargin = -h - lp.topMargin;
        holder.setLayoutParams(lp);
        if (holder.getTranslationZ() < 1f) holder.setTranslationZ(1f);
        host.report("conv-header-float", "conversation header floated (h=" + h + ")");
    }

    private void syncHeader(Screen screen) {
        ViewGroup holder = screen.holder.get();
        if (holder == null || holder.getWidth() <= 0 || holder.getHeight() <= 0) return;
        float d = holder.getResources().getDisplayMetrics().density;

        // Resolve every required view and the capsule geometry first: a WhatsApp build that
        // renamed the toolbar or Back button must leave the header untouched, not half-floated.
        View searchBar = searchBarOf(holder);
        ViewGroup toolbar = null;
        int inset = Math.round(PILL_INSET_DP * d);
        int l = inset, r = holder.getWidth() - inset, t, b;
        if (searchBar != null) {
            t = 0;
            b = holder.getHeight();
        } else {
            uncoverToolbar(screen);
            toolbar = toolbarOf(holder);
            if (toolbar == null || !toolbar.isShown()) return;
            // The band comes from the Back button, not the bar: the elements do not share a height.
            View back = findById(toolbar, "whatsapp_toolbar_home");
            if (back == null || back.getWidth() <= 0 || !rectIn(holder, back)) {
                host.report("conv-header-geometry", "conversation Back button not found; header left native");
                return;
            }
            int trim = Math.round(PILL_TRIM_DP * d), grow = Math.round(CAPSULE_GROW_DP * d);
            t = Math.max(0, rect.top + trim / 2 - grow);
            b = Math.min(holder.getHeight(), rect.bottom - trim / 2 + grow);
        }
        if (r <= l || b <= t) return;

        extendListToWindowTop(screen);
        floatHeader(screen, holder);
        clearBackground(screen, holder);
        if (searchBar != null) {
            clearSearchFills(screen, holder, searchBar);
            coverToolbar(screen, holder, searchBar);
        } else if (!screen.fmx.expanded) {
            clearBackground(screen, toolbar);
            if (toolbar.getForeground() != null) {
                if (!screen.clearedForegrounds.containsKey(toolbar)) {
                    screen.clearedForegrounds.put(toolbar, toolbar.getForeground());
                }
                toolbar.setForeground(null);
            }
        }
        // The continuity layer is behind the entire conversation, never inside the header
        // in front of scrolling messages. It draws the current native wallpaper, not a tint.
        View content = screen.root.get() == null ? null : screen.root.get().findViewById(android.R.id.content);
        if (content instanceof FrameLayout && screen.wallpaper.get() != null) {
            FrameLayout backgroundHost = (FrameLayout) content;
            // A view inside android.R.id.content can never paint above content's top. When the
            // window still lays content out below y=0 (a native top inset), the continuity layer
            // is hosted by the decor instead, beneath the whole content tree.
            View decor = screen.root.get();
            if (decor instanceof FrameLayout && decor != content
                    && ((screen.fullscreenOwned && screenTop(content) > 0)
                        || (screen.band != null && screen.band.getParent() == decor))) {
                // Sticky for this screen: re-hosting on every inset change would churn views.
                backgroundHost = (FrameLayout) decor;
            }
            if (screen.band == null || screen.band.getParent() != backgroundHost) {
                removePane(screen.band);
                screen.band = new WallpaperUnderlay(backgroundHost.getContext());
                screen.band.setFillViewport(true);
                backgroundHost.addView(screen.band, 0, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            }
            screen.band.setWallpaper(screen.wallpaper.get());
        }
        View source = screen.headerSource.get();
        if (screen.capsule == null || screen.capsule.getParent() != holder) {
            screen.capsule = newPane(screen, holder, source, wallpaperOf(screen));
            screen.capsule.setMaterialRole(GlassRole.CONVERSATION_HEADER);
            screen.capsule.setTopWashStrength(GlassPane.HEADER_TOP_WASH);
            screen.capsule.setSuspended(screen.suspended || screen.fmx.expanded);
            if (screen.fmx.expanded) screen.capsule.setVisibility(View.INVISIBLE);
            screen.capsule.setSourceResolver(() -> {
                View root = screen.root.get();
                ViewGroup footer = root == null ? null : find(root, "footer");
                return footer != null && footer.getParent() instanceof ViewGroup
                        ? listHost((ViewGroup) footer.getParent()) : null;
            });
            holder.addView(screen.capsule, 0, new FrameLayout.LayoutParams(0, 0));
        }
        screen.capsule.setSource(source);
        screen.capsule.setUnderlay(wallpaperOf(screen));
        if (!(toolbar != null && segmentHeader(screen, holder, toolbar, source, inset, t, b, d))) {
            restoreHeaderSegments(screen);
            place(screen.capsule, l, t, r, b, (b - t) / 2f);
        }
        if (toolbar != null) syncHeaderActions(screen, toolbar);
        traceTopContinuity(screen, holder, content);
    }

    // ── Segmented chrome (iOS-inspired, opt-in) ──────────────────────────────────

    /** Original clip bounds that were null; restored as null. */
    private static final Rect NO_CLIP = new Rect();

    /**
     * Splits the compact header into a Back circle, the contact capsule ({@link Screen#capsule})
     * and an actions capsule. WhatsApp's views keep their layout, IDs, listeners and touch areas:
     * only the Back arrow and the avatar/title content get a translationX, and the title a clip
     * at its capsule's end, all recorded and restored by {@link #restoreHeaderSegments}. Anything
     * not recognised keeps the single capsule: the option off, search, FMX business headers, a
     * missing Back arrow or title, or too little room.
     */
    private boolean segmentHeader(Screen screen, ViewGroup holder, ViewGroup toolbar, View source,
                                  int inset, int t, int b, float d) {
        if (!host.segmentedChrome() || screen.fmx.expanded || screen.fmx.host.get() != null) return false;
        View arrow = findById(toolbar, "whatsapp_toolbar_home");
        View title = findById(toolbar, "conversation_contact_name");
        if (arrow == null || !arrow.isShown() || title == null || !title.isShown()) return false;
        View photo = findById(toolbar, "conversation_contact_photo");
        View avatar = photo != null && photo.isShown() ? avatarGroup(photo, arrow, d) : null;
        View text = textGroup(toolbar, arrow, photo, title);
        if (text == null || (avatar != null && (avatar == text || isAncestor(avatar, text) || isAncestor(text, avatar))))
            return false;
        int[] arrowRect = untranslated(screen, holder, arrow);
        int[] avatarRect = avatar == null ? null : untranslated(screen, holder, avatar);
        int[] titleRect = untranslated(screen, holder, title);
        int[] textRect = untranslated(screen, holder, text);
        if (arrowRect == null || titleRect == null || textRect == null) return false;
        boolean rtl = holder.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
        SegmentedChromeLayout.Header split = SegmentedChromeLayout.header(holder.getWidth(), t, b, inset,
                Math.round(CHROME_GAP_DP * d), d, arrowRect, avatarRect, titleRect,
                actionUnion(screen, holder, toolbar), rtl);
        if (split == null) return false;

        shift(screen, arrow, split.arrowShift);
        if (avatar != null) shift(screen, avatar, split.contentShift);
        shift(screen, text, split.contentShift);
        clipTextEnd(screen, text, textRect, split.contentShift, split.textEdge, rtl);

        screen.backPane = headerSegment(screen, holder, screen.backPane, source);
        place(screen.backPane, split.back[0], split.back[1], split.back[2], split.back[3],
                (split.back[3] - split.back[1]) / 2f);
        place(screen.capsule, split.identity[0], split.identity[1], split.identity[2], split.identity[3],
                (split.identity[3] - split.identity[1]) / 2f);
        if (split.actions != null) {
            screen.actionsPane = headerSegment(screen, holder, screen.actionsPane, source);
            place(screen.actionsPane, split.actions[0], split.actions[1], split.actions[2], split.actions[3],
                    (split.actions[3] - split.actions[1]) / 2f);
        } else {
            hideSegment(screen.actionsPane);
        }
        host.report("conv-header-segmented", "conversation header split into "
                + (split.actions != null ? 3 : 2) + " surfaces");
        return true;
    }

    private GlassPane headerSegment(Screen screen, ViewGroup holder, GlassPane pane, View source) {
        if (pane == null || pane.getParent() != holder) {
            removePane(pane);
            pane = newPane(screen, holder, source, wallpaperOf(screen));
            pane.setMaterialRole(GlassRole.CONVERSATION_HEADER);
            pane.setTopWashStrength(GlassPane.HEADER_TOP_WASH);
            holder.addView(pane, 0, new FrameLayout.LayoutParams(0, 0));
        }
        pane.setSource(source);
        pane.setUnderlay(wallpaperOf(screen));
        pane.setVisibility(View.VISIBLE);
        pane.setSuspended(screen.suspended);
        return pane;
    }

    /** Puts back every translation and clip the split applied and hides the extra panes. */
    private static void restoreHeaderSegments(Screen screen) {
        hideSegment(screen.backPane);
        hideSegment(screen.actionsPane);
        if (!screen.segmentShifts.isEmpty()) {
            for (java.util.Map.Entry<View, Float> entry : new ArrayList<>(screen.segmentShifts.entrySet()))
                if (entry.getKey() != null) entry.getKey().setTranslationX(entry.getValue());
            screen.segmentShifts.clear();
        }
        if (!screen.segmentClips.isEmpty()) {
            for (java.util.Map.Entry<View, Rect> entry : new ArrayList<>(screen.segmentClips.entrySet()))
                if (entry.getKey() != null)
                    entry.getKey().setClipBounds(entry.getValue() == NO_CLIP ? null : entry.getValue());
            screen.segmentClips.clear();
        }
    }

    private static void hideSegment(GlassPane pane) {
        if (pane == null) return;
        if (pane.getVisibility() != View.INVISIBLE) pane.setVisibility(View.INVISIBLE);
        pane.setSuspended(true);
    }

    /** The photo's own small frame (it also holds status rings/badges) when there is one. */
    private static View avatarGroup(View photo, View arrow, float d) {
        View parent = parentView(photo);
        if (parent instanceof FrameLayout && parent.getWidth() <= Math.round(72f * d)
                && parent != arrow && !isAncestor(parent, arrow)) return parent;
        return photo;
    }

    /** The smallest view that carries the contact name and status but neither Back nor photo. */
    private static View textGroup(ViewGroup toolbar, View arrow, View photo, View title) {
        View contact = findById(toolbar, "conversation_contact");
        if (contact != null && isAncestor(contact, title) && !isAncestor(contact, arrow)
                && (photo == null || !isAncestor(contact, photo))) return contact;
        View parent = parentView(title);
        if (parent != null && parent != toolbar && !isAncestor(parent, arrow)
                && (photo == null || !isAncestor(parent, photo))) return parent;
        return title;
    }

    /** {@code view}'s rectangle in {@code base} without the translations this split applied. */
    private int[] untranslated(Screen screen, ViewGroup base, View view) {
        if (view.getWidth() <= 0 || !rectIn(base, view)) return null;
        float applied = 0f;
        for (View v = view; v != null && v != base; v = parentView(v)) {
            Float original = screen.segmentShifts.get(v);
            if (original != null) applied += v.getTranslationX() - original;
        }
        int dx = Math.round(applied);
        return new int[]{rect.left - dx, rect.top, rect.right - dx, rect.bottom};
    }

    /** Union of the visible toolbar action icons, or null when the toolbar has none. */
    private int[] actionUnion(Screen screen, ViewGroup holder, ViewGroup toolbar) {
        ViewGroup menu = findByClass(toolbar, "ActionMenuView", 0);
        if (menu == null || !menu.isShown()) return null;
        int[] union = null;
        for (int i = 0; i < menu.getChildCount(); i++) {
            View child = menu.getChildAt(i);
            if (!child.isShown() || child.getWidth() <= 0) continue;
            int[] r = untranslated(screen, holder, child);
            if (r == null) continue;
            union = union == null ? r : new int[]{Math.min(union[0], r[0]), Math.min(union[1], r[1]),
                    Math.max(union[2], r[2]), Math.max(union[3], r[3])};
        }
        return union;
    }

    private static ViewGroup findByClass(View view, String simpleName, int depth) {
        if (!(view instanceof ViewGroup) || depth > 4) return null;
        if (view.getClass().getSimpleName().contains(simpleName)) return (ViewGroup) view;
        ViewGroup group = (ViewGroup) view;
        for (int i = 0; i < group.getChildCount(); i++) {
            ViewGroup found = findByClass(group.getChildAt(i), simpleName, depth + 1);
            if (found != null) return found;
        }
        return null;
    }

    private static void shift(Screen screen, View view, int dx) {
        Float original = screen.segmentShifts.get(view);
        if (original == null) {
            original = view.getTranslationX();
            screen.segmentShifts.put(view, original);
        }
        float target = original + dx;
        if (view.getTranslationX() != target) view.setTranslationX(target);
    }

    /** Keeps a shifted (possibly long) contact name inside its capsule. Draw-time clip only. */
    private static void clipTextEnd(Screen screen, View text, int[] untranslated, int dx, int edge, boolean rtl) {
        if (!screen.segmentClips.containsKey(text)) {
            Rect original = text.getClipBounds();
            screen.segmentClips.put(text, original == null ? NO_CLIP : original);
        }
        int left = untranslated[0] + dx;
        int w = text.getWidth(), h = text.getHeight();
        Rect clip = rtl ? new Rect(Math.max(0, Math.min(w, edge - left)), 0, w, h)
                : new Rect(0, 0, Math.max(0, Math.min(w, edge - left)), h);
        if (!clip.equals(text.getClipBounds())) text.setClipBounds(clip);
    }

    /**
     * The typing composer as a text capsule plus circles around WhatsApp's own attach and camera
     * buttons, which stay where WhatsApp laid them out. Only in the plain input state (no
     * recorder, no reply preview); every other state, and any layout this does not recognise,
     * keeps the committed single pill. ComposerGeometry/ComposerTransition still decide the
     * committed pill; this only narrows its drawing.
     */
    private void syncComposerSegments(Screen screen, ViewGroup footer, View input, View quote, float d, int diameter) {
        GlassPane pane = screen.composer;
        if (pane == null) return;
        SegmentedChromeLayout.Composer split = null;
        float cameraAlpha = 1f, attachAlpha = 1f;
        if (host.segmentedChrome() && !screen.transition.recording() && pane.getVisibility() == View.VISIBLE
                && !screen.committedPane.isEmpty() && (quote == null || quote.getAlpha() <= 0f)) {
            View attach = findById(input, "input_attach_button");
            View camera = findById(input, "camera_btn");
            int[][] buttons = {shownRect(footer, attach), shownRect(footer, camera)};
            Rect p = screen.committedPane;
            boolean rtl = footer.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
            float progress = 0f;
            int owner = 31 * (31 * System.identityHashCode(attach) + System.identityHashCode(parentView(input)))
                    + footer.getWidth() + (rtl ? 1 : 0);
            if (screen.composerOwner != owner) {
                screen.composerOwner = owner;
                screen.composerMotion.reset();
            }
            View editor = findById(input, "entry");
            if (!(editor instanceof android.widget.EditText)) editor = input.findFocus();
            boolean typing = editor instanceof android.widget.EditText && ((android.widget.EditText) editor).length() > 0;
            if (buttons[0] != null) attachAlpha = relativeAlpha(attach, footer);
            if (buttons[1] != null) cameraAlpha = relativeAlpha(camera, footer);
            if (buttons[0] != null && buttons[1] != null) {
                // Screen coordinates include property translation. Solve the resting slots
                // first, then apply the motion once to both the edge and the decoration.
                int dx = composerTranslation(attach, input);
                int cameraDx = composerTranslation(camera, input);
                buttons[0][0] -= dx;
                buttons[0][2] -= dx;
                buttons[1][0] -= cameraDx;
                buttons[1][2] -= cameraDx;
                int distance = (buttons[1][0] + buttons[1][2] - buttons[0][0] - buttons[0][2]) / 2;
                if (distance != 0 && dx != 0) {
                    progress = screen.composerMotion.nativePosition((float) dx / distance);
                } else {
                    progress = legacyComposerProgress(screen.composerMotion, attach, camera, input, typing, 1f - cameraAlpha);
                }
                cameraAlpha = Math.min(cameraAlpha, 1f - progress);
            } else {
                progress = screen.composerMotion.nativePosition(typing && buttons[1] == null ? 1f : 0f);
            }
            boolean multiline = editor instanceof android.widget.EditText field && field.getLineCount() > 0
                    ? field.getLineCount() > 1 : p.height() > diameter + Math.round(16f * d);
            split = SegmentedChromeLayout.composer(footer.getWidth(), new int[]{p.left, p.top, p.right, p.bottom},
                    buttons, Math.round(CHROME_GAP_DP * d), d, rtl, diameter, multiline);
            if (split != null) {
                SegmentedChromeLayout.animateComposer(split, progress, rtl);
                attachAlpha *= 1f - progress;
                if (PreviewMetrics.ENABLED && screen.progressSample != Math.round(progress * 1000)) {
                    screen.progressSample = Math.round(progress * 1000);
                    PreviewMetrics.emit(PreviewMetrics.Event.C02, screen.progressSample, diameter,
                            split.text[3] - split.text[1], rtl ? 1 : 0);
                    if (screen.progressSample == 0 || screen.progressSample == 1000)
                        PreviewMetrics.emit(PreviewMetrics.Event.C03, screen.sampledFrames, screen.skippedFrames,
                                screen.placements, screen.fallbacks);
                }
                if (GlassProbe.enabled()) GlassProbe.event("COMPOSER_FRAME", footer,
                        "progress=" + progress + " diameter=" + diameter + " height=" + (split.text[3] - split.text[1])
                        + " sampled=" + screen.sampledFrames + " skipped=" + screen.skippedFrames);
            }
        }
        if (split == null) {
            unsplitComposer(screen, d);
            return;
        }
        float radius = Math.min((split.text[3] - split.text[1]) / 2f, COMPOSE_MAX_RADIUS_DP * d);
        if (!(screen.composerText.left == split.text[0] && screen.composerText.top == split.text[1]
                && screen.composerText.right == split.text[2] && screen.composerText.bottom == split.text[3])) {
            screen.composerText.set(split.text[0], split.text[1], split.text[2], split.text[3]);
            screen.placements++;
            pane.placeNow(split.text[0], split.text[1], split.text[2], split.text[3], radius);
        }
        for (int i = 0; i < screen.composerButtons.length; i++) {
            int[] circle = split.circles[i];
            if (circle == null) {
                hideSegment(screen.composerButtons[i]);
                continue;
            }
            GlassPane button = screen.composerButtons[i];
            if (button == null || button.getParent() != footer) {
                removePane(button);
                button = newPane(screen, footer, screen.listHost.get(), wallpaperOf(screen));
                button.setMaterialRole(GlassRole.COMPOSER);
                button.setDecorationOnly(true);
                footer.addView(button, 0, new FrameLayout.LayoutParams(0, 0));
                screen.composerButtons[i] = button;
            }
            button.setAlpha(i == 0 ? attachAlpha : cameraAlpha);
            button.setSource(screen.listHost.get());
            button.setUnderlay(wallpaperOf(screen));
            button.setVisibility(View.VISIBLE);
            button.setSuspended(screen.suspended);
            if (button.getLeft() != circle[0] || button.getTop() != circle[1]
                    || button.getRight() != circle[2] || button.getBottom() != circle[3]) {
                screen.placements++;
                button.placeNow(circle[0], circle[1], circle[2], circle[3], (circle[2] - circle[0]) / 2f);
            }
        }
        host.report("conv-composer-segmented", "composer split around native attach/camera buttons");
    }

    /** Back to the committed single pill (recorder, reply, option off, unrecognised layout). */
    private static void unsplitComposer(Screen screen, float d) {
        screen.composerMotion.reset();
        for (GlassPane button : screen.composerButtons) hideSegment(button);
        if (screen.composerText.isEmpty()) return;
        screen.fallbacks++;
        screen.progressSample = -1;
        screen.composerText.setEmpty();
        Rect p = screen.committedPane;
        if (screen.composer != null && !p.isEmpty()) {
            screen.composer.placeNow(p.left, p.top, p.right, p.bottom,
                    Math.min(p.height() / 2f, COMPOSE_MAX_RADIUS_DP * d));
        }
    }

    private static int composerTranslation(View child, View input) {
        float dx = 0f;
        for (View v = child; v != null && v != input; v = parentView(v)) dx += v.getTranslationX();
        return Math.round(dx);
    }

    // Draw-time View animations do not change getLocationOnScreen(). Read their clock
    // without calling getTransformation(), which could dispatch listeners or end them.
    private static float legacyComposerProgress(SegmentedChromeLayout.Motion clock, View attach, View camera,
                                                View input, boolean typing, float fallback) {
        android.view.animation.Animation motion = composerAnimation(attach, input);
        if (motion == null) motion = composerAnimation(camera, input);
        if (motion == null || motion.getDuration() <= 0) return clock.nativePosition(fallback);
        long start = motion.getStartTime();
        long elapsed = android.view.animation.AnimationUtils.currentAnimationTimeMillis()
                - start - motion.getStartOffset();
        float t = start < 0 ? 0f : Math.min(1f, Math.max(0f, (float) elapsed / motion.getDuration()));
        if (motion.getInterpolator() != null) t = motion.getInterpolator().getInterpolation(t);
        t = Math.min(1f, Math.max(0f, t));
        return clock.sample(((long) System.identityHashCode(motion) << 32) ^ Math.max(0L, start), typing, t);
    }

    private static android.view.animation.Animation composerAnimation(View child, View input) {
        for (View v = child; v != null && v != input; v = parentView(v)) {
            android.view.animation.Animation a = v.getAnimation();
            if (a != null && !a.hasEnded()) return a;
        }
        return null;
    }

    private static int[] shownRect(View base, View view) {
        if (view == null || !view.isShown() || view.getWidth() <= 0 || view.getHeight() <= 0
                || view.getAlpha() <= 0f) return null;
        return rectOf(base, view);
    }

    private void syncFmx(Screen screen) {
        FmxHeader fmx = screen.fmx;
        FrameLayout card = fmx.host.get();
        if (card == null || !screen.headerOn || screen.suspended) return;
        ViewGroup holder = screen.holder.get();
        View search = holder == null ? null : searchBarOf(holder);
        View upper = findById(card, FMX_UPPER_ID);
        View lower = findById(card, FMX_LOWER_ID);
        ViewGroup toolbar = holder == null ? null : toolbarOf(holder);
        View divider = findById(card, "fmx_v2_card_bottom_divider");
        boolean searching = visibleAlpha(search, fmx.searchVisible) > 0f;
        float upperAlpha = fmxBlockAlpha(upper, card, fmx, fmx.upperVisible, fmx.upperBounds);
        float lowerAlpha = fmxBlockAlpha(lower, card, fmx, fmx.lowerVisible, fmx.lowerBounds);
        if (searching) {
            finishFmx(screen, "search");
            return;
        }
        if (!FmxHeaderPresentation.isExpanded(false, upperAlpha, lowerAlpha,
                fmx.upperVisible.top, fmx.upperVisible.bottom, fmx.lowerVisible.top,
                fmx.lowerVisible.bottom, Math.min(fmx.upperVisible.right, fmx.lowerVisible.right)
                        - Math.max(fmx.upperVisible.left, fmx.lowerVisible.left))) {
            showCompactHeader(screen, "native-hidden");
            boolean residual = upperAlpha > 0f || lowerAlpha > 0f
                    || visibleAlpha(divider, fmx.searchVisible) > 0f;
            if (residual && retainFmxBacking(fmx, screen.capsule != null
                    && screen.capsule.prepareCurrentFrame())) {
                clearFmxBackings(screen, card, upper, lower, divider, toolbar);
            } else {
                restoreFmxDecoration(screen);
                fmx.lastLiveFrame = -1L;
                if (toolbar != null && screen.capsule != null && screen.capsule.hasLiveRecording()) {
                    // The last native animation callback can also reassign the compact fill.
                    if (toolbar.getBackground() instanceof ColorDrawable) clearBackground(screen, toolbar);
                    if (toolbar.getForeground() instanceof ColorDrawable) {
                        screen.clearedForegrounds.put(toolbar, toolbar.getForeground());
                        toolbar.setForeground(null);
                    }
                }
            }
            return;
        }
        View list = screen.list.get();
        View wallpaper = screen.wallpaper.get();
        if (!backdropOutside(card, list) || !backdropOutside(card, wallpaper)) {
            finishFmx(screen, "unsafe-backdrop");
            return;
        }

        if (upper != fmx.upper.get() || lower != fmx.lower.get()) {
            restoreFmxDecoration(screen);
            fmx.upper = new WeakReference<>(upper);
            fmx.lower = new WeakReference<>(lower);
        }
        if (!fmx.expanded) {
            fmx.expanded = true;
            if (screen.capsule != null) {
                retainFmxBacking(fmx, screen.capsule.hasLiveRecording());
                screen.capsule.setVisibility(View.INVISIBLE);
                screen.capsule.setSuspended(true);
            }
            restoreHeaderSegments(screen);
            InspectorTrace.glassEvent("FMX_HEADER_EXPANDED",
                    "size=" + card.getWidth() + "x" + card.getHeight());
        }
        if (fmx.pane == null || fmx.pane.getParent() != card) {
            removePane(fmx.pane);
            fmx.pane = newPane(screen, card, list, wallpaperOf(screen));
            fmx.pane.setMaterialRole(GlassRole.CONVERSATION_HEADER);
            fmx.pane.setDecorationOnly(true);
            fmx.pane.setCoalesceAnimatedGeometry(true);
            card.addView(fmx.pane, 0, new FrameLayout.LayoutParams(0, 0));
        }
        fmx.pane.setSource(list);
        fmx.pane.setUnderlay(wallpaperOf(screen));
        fmx.pane.setVisibility(View.VISIBLE);
        fmx.pane.setSuspended(false);
        // The lower row's fade controls its reveal, never the whole surface's opacity.
        fmx.pane.setAlpha(relativeAlpha(upper, card));
        fmx.upperBounds.union(fmx.lowerBounds);
        Rect bounds = fmx.upperBounds;
        GlassSpec material = host.material(screen.root.get());
        float density = card.getResources().getDisplayMetrics().density;
        int inset = FmxHeaderPresentation.sideInset(bounds.width(), Math.round(PILL_INSET_DP * density));
        float radius = GlassSurfaceCatalog.radiusDp(Surface.CONVERSATION_HEADER) * density;
        int top = bounds.top, bottom = bounds.bottom;
        GlassPane compact = screen.capsule;
        if (compact != null && compact.getHeight() > 0) {
            fmx.transformedBounds.set(0, 0, compact.getWidth(), compact.getHeight());
            mapFmxRect(compact, card, fmx, fmx.compactBounds);
            float reveal = FmxHeaderPresentation.reveal(fmx.lowerBounds.height(), lower.getHeight(),
                    relativeAlpha(lower, card));
            top = FmxHeaderPresentation.interpolate(fmx.compactBounds.top, top, reveal);
            // The native clip already moves the endpoint. Interpolate from compact only
            // while the upper/lower union would otherwise jump by more than the revealed strip.
            bottom = Math.max(fmx.compactBounds.bottom, Math.min(bottom,
                    fmx.compactBounds.bottom + Math.round(lower.getHeight() * reveal)
                            + Math.round(Math.max(0, fmx.lowerBounds.top - fmx.compactBounds.bottom) * reveal)));
            radius = fmx.compactBounds.height() / 2f + (radius - fmx.compactBounds.height() / 2f) * reveal;
        }
        boolean placed = fmx.pane.placeNow(bounds.left + inset, top, bounds.right - inset, bottom, radius);
        boolean live = placed && material != null && fmx.pane.prepareCurrentFrame();
        boolean ownsBacking = placed && material != null && retainFmxBacking(fmx, live);
        if (ownsBacking) {
            clearFmxBackings(screen, card, upper, lower, divider, toolbar);
            applyFmxContrast(fmx, upper, lower, material.contentColor);
        } else {
            restoreFmxDecoration(screen);
        }
        reportFmxPresentation(fmx, live ? "live" : ownsBacking ? "handoff" : "native");
    }

    private static boolean retainFmxBacking(FmxHeader fmx, boolean live) {
        long now = SystemClock.uptimeMillis();
        if (live) fmx.lastLiveFrame = now;
        return FmxHeaderPresentation.holdBacking(live, fmx.lastLiveFrame, now);
    }

    private static void clearFmxBackings(Screen screen, View card, View upper, View lower, View divider,
                                          ViewGroup toolbar) {
        FmxHeader fmx = screen.fmx;
        clearFmxBacking(screen, card);
        clearFmxBranch(screen, upper, card);
        clearFmxBranch(screen, lower, card);
        clearFmxBacking(screen, divider);
        clearFmxBacking(screen, toolbar);
        if (toolbar != null && toolbar.getForeground() instanceof ColorDrawable) {
            restoreFmxToolbarForeground(fmx);
            fmx.toolbarForegroundOwner = new WeakReference<>(toolbar);
            fmx.toolbarForeground = toolbar.getForeground();
            toolbar.setForeground(null);
        }
    }

    private static void syncFmxSpacing(FmxHeader fmx, ViewGroup holder, View card) {
        View upper = findById(card, FMX_UPPER_ID);
        if (upper != fmx.paddedUpper.get()) restoreFmxSpacing(fmx);
        ViewGroup toolbar = toolbarOf(holder);
        View back = toolbar == null ? null : findById(toolbar, "whatsapp_toolbar_home");
        if (upper == null || back == null || back.getWidth() <= 0 || card.getWidth() <= 0) return;

        int actionsWidth = 0;
        for (int i = 0; i < toolbar.getChildCount(); i++) {
            View child = toolbar.getChildAt(i);
            if (child.getClass().getName().endsWith("ActionMenuView")) actionsWidth = child.getWidth();
        }
        FmxHeaderPresentation.Padding current = readFmxPadding(upper);
        if (!current.equals(fmx.appliedPadding)) {
            fmx.nativePadding = current;
            fmx.paddedUpper = new WeakReference<>(upper);
        }
        float density = upper.getResources().getDisplayMetrics().density;
        int gap = Math.round(8f * density); // Includes the photo's overscan beyond its container.
        int endInset = Math.round(6f * density);
        if (actionsWidth > 0 && (fmx.actionReservation == 0 || fmx.actionReservationWidth != card.getWidth())) {
            fmx.actionReservation = actionsWidth + endInset;
            fmx.actionReservationWidth = card.getWidth();
        }
        FmxHeaderPresentation.Padding next = fmx.nativePadding.reserve(back.getWidth(),
                fmx.actionReservation, gap, card.getWidth());
        View lower = findById(card, FMX_LOWER_ID);
        int bottomGap = lower == null ? 0 : lower.getPaddingBottom();
        int top = FmxHeaderPresentation.topPadding(next.top(), bottomGap, Math.round(16f * density));
        next = new FmxHeaderPresentation.Padding(next.start(), top, next.end(), next.bottom());
        if (!current.equals(next)) upper.setPaddingRelative(next.start(), next.top(), next.end(), next.bottom());
        fmx.appliedPadding = next;
        fmx.layout.apply(card, upper, toolbar, back, next.start(), endInset, density);
    }

    private static FmxHeaderPresentation.Padding readFmxPadding(View upper) {
        return new FmxHeaderPresentation.Padding(upper.getPaddingStart(), upper.getPaddingTop(),
                upper.getPaddingEnd(), upper.getPaddingBottom());
    }

    private static void restoreFmxSpacing(FmxHeader fmx) {
        fmx.layout.restore();
        View upper = fmx.paddedUpper.get();
        FmxHeaderPresentation.Padding original = fmx.nativePadding;
        if (upper != null && original != null && readFmxPadding(upper).equals(fmx.appliedPadding))
            upper.setPaddingRelative(original.start(), original.top(), original.end(), original.bottom());
        fmx.paddedUpper.clear();
        fmx.nativePadding = null;
        fmx.appliedPadding = null;
        fmx.actionReservation = 0;
        fmx.actionReservationWidth = 0;
    }

    private static void reportFmxPresentation(FmxHeader fmx, String state) {
        if (state.equals(fmx.presentingGlass)) return;
        fmx.presentingGlass = state;
        InspectorTrace.glassEvent("FMX_HEADER_GLASS", "state=" + state);
    }

    private static float fmxBlockAlpha(View block, View card, FmxHeader fmx, Rect visible, Rect bounds) {
        float alpha = visibleAlpha(block, visible);
        if (alpha <= 0f) return 0f;

        fmx.transformedBounds.set(0, 0, block.getWidth(), block.getHeight());
        mapFmxRect(block, card, fmx, bounds);
        // Both host morph helpers animate clipBounds. Clips between the block and the
        // fixed host also constrain the pane, which is mounted outside those wrappers.
        for (View view = block; view != null && view != card; view = parentView(view)) {
            if (!view.getClipBounds(fmx.localClip)) continue;
            if (fmx.localClip.isEmpty()) return 0f;
            fmx.transformedBounds.set(fmx.localClip);
            mapFmxRect(view, card, fmx, fmx.mappedClip);
            if (!bounds.intersect(fmx.mappedClip)) return 0f;
        }
        fmx.transformedBounds.set(bounds);
        mapFmxRect(card, card.getRootView(), fmx, fmx.mappedClip);
        return visible.intersect(fmx.mappedClip) ? alpha : 0f;
    }

    private static void mapFmxRect(View source, View target, FmxHeader fmx, Rect out) {
        fmx.projection.reset();
        source.transformMatrixToGlobal(fmx.projection);
        target.transformMatrixToLocal(fmx.projection);
        fmx.projection.mapRect(fmx.transformedBounds);
        fmx.transformedBounds.roundOut(out);
    }

    private static boolean backdropOutside(View card, View source) {
        return source == null || (source != card && !isAncestor(source, card) && !isAncestor(card, source));
    }

    private static float visibleAlpha(View view, Rect visible) {
        visible.setEmpty();
        if (view == null || !view.isAttachedToWindow() || !view.isShown()
                || view.getWindowVisibility() != View.VISIBLE || !view.getGlobalVisibleRect(visible)) return 0f;
        return relativeAlpha(view, null);
    }

    private static float relativeAlpha(View view, View stop) {
        float alpha = 1f;
        for (View node = view; node != null && node != stop; node = parentView(node))
            alpha *= node.getAlpha();
        return alpha;
    }

    private static void clearFmxBranch(Screen screen, View branch, View card) {
        for (View view = branch; view != null && view != card; view = parentView(view))
            clearFmxBacking(screen, view);
    }

    private static void clearFmxBacking(Screen screen, View view) {
        if (view == null || !(view.getBackground() instanceof ColorDrawable)
                || screen.clearDrawables.get(view) == view.getBackground()) return;
        // An existing compact-header backing keeps its owner when WhatsApp replaces the fill.
        if (!screen.clearedBackgrounds.containsKey(view)) screen.fmx.backings.put(view, Boolean.TRUE);
        clearBackground(screen, view);
    }

    private static void applyFmxContrast(FmxHeader fmx, View upper, View lower, int color) {
        if (fmx.primary == null || fmx.primary.getDefaultColor() != color) {
            fmx.primary = ColorStateList.valueOf(color);
            fmx.secondary = ColorStateList.valueOf((Math.round(Color.alpha(color) * 0.86f) << 24)
                    | (color & 0xFFFFFF));
        }
        View name = findById(upper, "fmx_v2_name");
        if (name instanceof TextView) tintFmxText(fmx, (TextView) name, fmx.primary);
        tintFmxDetails(fmx, findById(upper, "fmx_v2_subtitle_row"));
        tintFmxDetails(fmx, findById(lower, "fmx_v2_info_container"));
    }

    private static void tintFmxDetails(FmxHeader fmx, View view) {
        if (view == null || resourceName(view).contains("badge")) return;
        if (view instanceof TextView && view.getBackground() == null) {
            tintFmxText(fmx, (TextView) view, fmx.secondary);
        } else if (view instanceof ImageView && view.getBackground() == null) {
            ImageView icon = (ImageView) view;
            ColorStateList current = icon.getImageTintList();
            if (current == null) return;
            if (current != fmx.appliedIcons.get(icon)) fmx.icons.put(icon, current);
            if (current != fmx.secondary) icon.setImageTintList(fmx.secondary);
            fmx.appliedIcons.put(icon, icon.getImageTintList());
        } else if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) tintFmxDetails(fmx, group.getChildAt(i));
        }
    }

    private static void tintFmxText(FmxHeader fmx, TextView view, ColorStateList tint) {
        ColorStateList text = view.getTextColors();
        if (text != fmx.appliedTexts.get(view)) fmx.texts.put(view, text);
        if (text != tint) view.setTextColor(tint);
        fmx.appliedTexts.put(view, view.getTextColors());
        ColorStateList compound = view.getCompoundDrawableTintList();
        if (compound != null) {
            if (compound != fmx.appliedCompounds.get(view)) fmx.compounds.put(view, compound);
            if (compound != tint) view.setCompoundDrawableTintList(tint);
            fmx.appliedCompounds.put(view, view.getCompoundDrawableTintList());
        }
    }

    private static void restoreFmxToolbarForeground(FmxHeader fmx) {
        View toolbar = fmx.toolbarForegroundOwner.get();
        if (toolbar != null && toolbar.getForeground() == null) toolbar.setForeground(fmx.toolbarForeground);
        fmx.toolbarForegroundOwner.clear();
        fmx.toolbarForeground = null;
    }

    private static void restoreFmxDecoration(Screen screen) {
        FmxHeader fmx = screen.fmx;
        if (fmx.toolbarForeground == null && fmx.backings.isEmpty() && fmx.texts.isEmpty()
                && fmx.icons.isEmpty() && fmx.compounds.isEmpty()) return;
        restoreFmxToolbarForeground(fmx);
        for (View view : new ArrayList<>(fmx.backings.keySet())) {
            Drawable original = screen.clearedBackgrounds.remove(view);
            Drawable applied = screen.clearDrawables.remove(view);
            if (applied != null && view.getBackground() == applied) setBackgroundPreservingPadding(view, original);
        }
        fmx.backings.clear();
        restoreTexts(fmx.texts, fmx.appliedTexts);
        restoreIcons(fmx.icons, fmx.appliedIcons);
        for (TextView view : fmx.compounds.keySet()) {
            if (view != null && view.getCompoundDrawableTintList() == fmx.appliedCompounds.get(view))
                view.setCompoundDrawableTintList(fmx.compounds.get(view));
        }
        fmx.compounds.clear();
        fmx.appliedCompounds.clear();
    }

    private static void finishFmx(Screen screen, String reason) {
        showCompactHeader(screen, reason);
        restoreFmxDecoration(screen);
        screen.fmx.lastLiveFrame = -1L;
    }

    private static void showCompactHeader(Screen screen, String reason) {
        FmxHeader fmx = screen.fmx;
        if (!fmx.expanded) return;
        fmx.expanded = false;
        fmx.presentingGlass = null;
        fmx.upper.clear();
        fmx.lower.clear();
        if (fmx.pane != null) {
            fmx.pane.setVisibility(View.INVISIBLE);
            fmx.pane.setSuspended(true);
        }
        if (screen.capsule != null) {
            screen.capsule.setVisibility(View.VISIBLE);
            if (screen.headerOn && !screen.suspended) {
                screen.capsule.setSuspended(false);
                screen.capsule.prepareCurrentFrame();
            }
        }
        InspectorTrace.glassEvent("FMX_HEADER_COLLAPSED", "reason=" + reason);
    }

    /**
     * WhatsApp disables the call, video and overflow actions while a voice note records; their
     * disabled tint turned them grey on the glass header. While an action is disabled, draw it
     * with the header's own foreground (the contact name's current text colour) through a
     * state-independent tint; restore the native tint as soon as it is enabled again or the
     * header is switched off. Enabled state, clicks and the native views are unchanged.
     */
    private void syncHeaderActions(Screen screen, ViewGroup toolbar) {
        TextView title = findTitle(toolbar);
        if (title == null) return;
        ColorStateList foreground = ColorStateList.valueOf(title.getCurrentTextColor());
        syncHeaderActionTree(screen, toolbar, foreground, 0);
        View status = findById(toolbar, "conversation_contact_status");
        if (status instanceof TextView) toneHeaderStatus(screen, (TextView) status, title);
    }

    /** Reassert the status tint during its own draw when WhatsApp changes typing/audio state. */
    void toneConversationStatusAtDraw(View view) {
        if (!(view instanceof TextView)) return;
        Screen screen = screens.get(view.getRootView());
        if (screen == null || !screen.headerOn || screen.suspended) return;
        View holder = screen.holder.get();
        if (holder == null || !isAncestor(holder, view)) return;
        View title = findById(holder, "conversation_contact_name");
        if (title instanceof TextView) toneHeaderStatus(screen, (TextView) view, (TextView) title);
    }

    private static void toneHeaderStatus(Screen screen, TextView status, TextView title) {
        if (!status.isShown()) return;
        int foreground = title.getCurrentTextColor();
        int color = (foreground & 0x00FFFFFF) | (Math.min(255, Math.round(
                android.graphics.Color.alpha(foreground) * 0.84f)) << 24);
        ColorStateList original = status.getTextColors();
        ColorStateList applied = screen.headerStatusApplied.get(status);
        if (original != applied || applied == null || applied.getDefaultColor() != color) {
            if (original != applied) screen.headerStatusTexts.put(status, original);
            ColorStateList tint = ColorStateList.valueOf(color);
            status.setTextColor(tint);
            screen.headerStatusApplied.put(status, tint);
        }
        // Some WhatsApp builds attach the typing/recording glyph as a compound drawable.
        ColorStateList compound = status.getCompoundDrawableTintList();
        ColorStateList current = screen.headerStatusCompoundApplied.get(status);
        if (compound != current || current == null || current.getDefaultColor() != color) {
            if (compound != current) screen.headerStatusCompounds.put(status, compound);
            ColorStateList tint = ColorStateList.valueOf(color);
            status.setCompoundDrawableTintList(tint);
            screen.headerStatusCompoundApplied.put(status, tint);
        }
    }

    private static TextView findTitle(ViewGroup toolbar) {
        View named = findById(toolbar, "conversation_contact_name");
        if (named instanceof TextView && named.isShown()) return (TextView) named;
        return firstShownText(toolbar, 0);
    }

    private static TextView firstShownText(View view, int depth) {
        if (view == null || depth > 6 || !view.isShown()) return null;
        if (view instanceof TextView && !view.getClass().getSimpleName().contains("ActionMenuItemView")
                && ((TextView) view).length() > 0) return (TextView) view;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                TextView found = firstShownText(group.getChildAt(i), depth + 1);
                if (found != null) return found;
            }
        }
        return null;
    }

    private void syncHeaderActionTree(Screen screen, View view, ColorStateList foreground, int depth) {
        if (view == null || depth > 7) return;
        String name = resourceName(view);
        // Never touch Back, the avatar or the contact title block.
        if (name != null && (name.equals("whatsapp_toolbar_home") || name.contains("photo")
                || name.contains("avatar") || name.contains("picture") || name.contains("contact"))) return;
        boolean disabled = !view.isEnabled()
                || (view.getParent() instanceof View && !((View) view.getParent()).isEnabled());
        if (view instanceof ImageView && (view.isClickable() || view.getParent() instanceof View
                && ((View) view.getParent()).isClickable())) {
            ImageView icon = (ImageView) view;
            ColorStateList current = icon.getImageTintList();
            if (disabled) {
                if (!screen.headerIconTints.containsKey(icon) || current != screen.headerAppliedTints.get(icon))
                    screen.headerIconTints.put(icon, current);
                if (!sameFlatTint(current, foreground)) icon.setImageTintList(foreground);
                screen.headerAppliedTints.put(icon, icon.getImageTintList());
                if (icon.getAlpha() < 1f) host.report("header-action-disabled-alpha",
                        "disabled header action also lowers view alpha; tint alone cannot restore it");
            } else if (screen.headerIconTints.containsKey(icon)) {
                if (current == screen.headerAppliedTints.get(icon)) icon.setImageTintList(screen.headerIconTints.get(icon));
                screen.headerIconTints.remove(icon);
                screen.headerAppliedTints.remove(icon);
            }
        } else if (view instanceof TextView && view.getClass().getSimpleName().contains("ActionMenuItemView")) {
            TextView item = (TextView) view;
            ColorStateList current = item.getCompoundDrawableTintList();
            if (disabled) {
                if (!screen.headerCompoundTints.containsKey(item) || current != screen.headerAppliedCompound.get(item))
                    screen.headerCompoundTints.put(item, current);
                if (!sameFlatTint(current, foreground)) item.setCompoundDrawableTintList(foreground);
                screen.headerAppliedCompound.put(item, item.getCompoundDrawableTintList());
            } else if (screen.headerCompoundTints.containsKey(item)) {
                if (current == screen.headerAppliedCompound.get(item)) item.setCompoundDrawableTintList(screen.headerCompoundTints.get(item));
                screen.headerCompoundTints.remove(item);
                screen.headerAppliedCompound.remove(item);
            }
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) syncHeaderActionTree(screen, group.getChildAt(i), foreground, depth + 1);
        }
    }

    /** Avoids re-setting an equivalent tint on every header sync (each set invalidates the view). */
    private static boolean sameFlatTint(ColorStateList current, ColorStateList wanted) {
        return current != null && !current.isStateful() && current.getDefaultColor() == wanted.getDefaultColor();
    }

    private static void restoreHeaderActions(Screen screen) {
        restoreIcons(screen.headerIconTints, screen.headerAppliedTints);
        for (TextView item : new ArrayList<>(screen.headerCompoundTints.keySet()))
            if (item != null && item.getCompoundDrawableTintList() == screen.headerAppliedCompound.get(item))
                item.setCompoundDrawableTintList(screen.headerCompoundTints.get(item));
        screen.headerCompoundTints.clear();
        screen.headerAppliedCompound.clear();
        for (TextView status : new ArrayList<>(screen.headerStatusTexts.keySet())) {
            if (status != null && status.getTextColors() == screen.headerStatusApplied.get(status))
                status.setTextColor(screen.headerStatusTexts.get(status));
        }
        for (TextView status : new ArrayList<>(screen.headerStatusCompounds.keySet())) {
            if (status != null && status.getCompoundDrawableTintList() == screen.headerStatusCompoundApplied.get(status))
                status.setCompoundDrawableTintList(screen.headerStatusCompounds.get(status));
        }
        screen.headerStatusTexts.clear();
        screen.headerStatusApplied.clear();
        screen.headerStatusCompounds.clear();
        screen.headerStatusCompoundApplied.clear();
    }

    /**
     * Geometry-only evidence for the status/cutout region, on first entry and after each
     * re-entry (at most three distinct measurements per epoch): where decor, content, wallpaper,
     * continuity layer, list and header actually are, the top insets, and which ancestors of the
     * list clip. No content, names or pixels.
     */
    private void traceTopContinuity(Screen screen, ViewGroup holder, View content) {
        if (screen.topTraces >= 3) return;
        View root = screen.root.get();
        AbsListView list = screen.list.get();
        if (root == null || list == null || !list.isLaidOut()) return;
        StringBuilder clips = new StringBuilder();
        for (View node = list; node != null && node != root; node = parentView(node)) {
            if (node instanceof ViewGroup) {
                ViewGroup group = (ViewGroup) node;
                clips.append(group.getClipChildren() ? 'C' : 'c').append(group.getClipToPadding() ? 'P' : 'p');
                if (node.getPaddingTop() > 0) clips.append('^').append(node.getPaddingTop());
                clips.append('/');
            }
        }
        WindowInsets insets = root.getRootWindowInsets();
        int status = insets == null ? -1 : insets.getInsets(WindowInsets.Type.statusBars()).top;
        int stable = insets == null ? -1 : insets.getInsetsIgnoringVisibility(WindowInsets.Type.statusBars()).top;
        int cutout = insets == null || insets.getDisplayCutout() == null ? 0 : insets.getDisplayCutout().getSafeInsetTop();
        View wallpaper = screen.wallpaper.get();
        View band = screen.band;
        String key = "decor=" + screenTop(root) + " content=" + (content == null ? -1 : screenTop(content))
                + "+" + (content == null ? 0 : content.getPaddingTop())
                + " wallpaper=" + (wallpaper == null ? -1 : screenTop(wallpaper))
                + " band=" + (band == null ? -1 : screenTop(band)) + "/" + (band == null ? 0 : band.getHeight())
                + " bandHost=" + (band == null || band.getParent() == null ? "none"
                        : band.getParent() == root ? "decor" : "content")
                + " list=" + screenTop(list) + "+" + list.getPaddingTop() + " clipToPadding=" + list.getClipToPadding()
                + " header=" + screenTop(holder) + "/" + holder.getHeight()
                + " insets(status=" + status + " stable=" + stable + " cutout=" + cutout + ")"
                + " anchor=" + screen.fullscreenTopInset + " ancestors=" + clips;
        if (key.equals(screen.topKey)) return;
        screen.topKey = key;
        screen.topTraces++;
        GlassTrace.event(root, screen.capsule, list, "TOP_CONTINUITY", "measured", key);
    }

    /** Grow only the message-list host into the visual inset; touch chrome stays safe. */
    private static void extendListToWindowTop(Screen screen) {
        ViewGroup listHost = screen.listHost.get();
        View root = screen.root.get();
        if (listHost == null || root == null || !listHost.isLaidOut()
                || !(listHost.getLayoutParams() instanceof ViewGroup.MarginLayoutParams)) return;
        if (screen.topExtendedHost.get() != listHost) {
            restoreListTop(screen);
            screen.topExtendedHost = new WeakReference<>(listHost);
        }
        ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) listHost.getLayoutParams();
        if (screen.listHostTopMargin == null) screen.listHostTopMargin = lp.topMargin;
        int listTop = screen.fmx.host.get() == null ? screenTop(listHost) - screenTop(root) : layoutTop(listHost, root);
        int overlap = Math.max(0, listTop - (lp.topMargin - screen.listHostTopMargin));
        // Only consume the known system-safe strip, never an arbitrary application offset.
        overlap = Math.min(overlap, screen.fullscreenTopInset);
        int target = screen.listHostTopMargin - overlap;
        if (lp.topMargin != target) { lp.topMargin = target; listHost.setLayoutParams(lp); }
        for (View node = parentView(listHost); node != null && node != root; node = parentView(node)) {
            if (!(node instanceof ViewGroup)) continue;
            ViewGroup group = (ViewGroup) node;
            ownClipFlags(screen, group, true);
        }
    }

    private static void restoreListTop(Screen screen) {
        ViewGroup listHost = screen.topExtendedHost.get();
        if (listHost != null && screen.listHostTopMargin != null
                && listHost.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) listHost.getLayoutParams();
            lp.topMargin = screen.listHostTopMargin;
            listHost.setLayoutParams(lp);
        }
        screen.listHostTopMargin = null;
        screen.topExtendedHost = new WeakReference<>(null);
        releaseClipFlags(screen, true);
    }

    private void disableHeader(Screen screen) {
        screen.headerOn = false;
        finishFmx(screen, "disabled");
        restoreFmxSpacing(screen.fmx);
        removePane(screen.fmx.pane);
        screen.fmx.pane = null;
        screen.fmx.host.clear();
        restoreStickyDate(screen);
        restoreStrips(screen, Collections.emptyList());
        uncoverToolbar(screen);
        screen.searching = false;
        restoreHeaderActions(screen);
        ViewGroup holder = screen.holder.get();
        removePane(screen.band);
        restoreHeaderSegments(screen);
        removePane(screen.backPane);
        removePane(screen.actionsPane);
        screen.backPane = null;
        screen.actionsPane = null;
        removePane(screen.capsule);
        screen.band = null;
        screen.capsule = null;
        if (holder != null) {
            if (screen.holderListener != null) holder.removeOnLayoutChangeListener(screen.holderListener);
            if (screen.holderBottomMargin != null
                    && holder.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
                ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) holder.getLayoutParams();
                lp.bottomMargin = screen.holderBottomMargin;
                holder.setLayoutParams(lp);
            }
            if (screen.holderTopMargin != null
                    && holder.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
                ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) holder.getLayoutParams();
                lp.topMargin = screen.holderTopMargin;
                holder.setLayoutParams(lp);
            }
            if (screen.holderZ != null) holder.setTranslationZ(screen.holderZ);
        }
        restoreListTop(screen);
        restoreConversationFullscreen(screen);
        screen.holderListener = null;
        screen.holderTopMargin = null;
        screen.holderBottomMargin = null;
        screen.holderZ = null;
        restoreUnder(screen, holder);
    }

    // ── Footer ────────────────────────────────────────────────────────────────────

    private void enableFooter(Screen screen, ViewGroup footer, ViewGroup listHost) {
        if (screen.footer.get() != footer || screen.listHost.get() != listHost) {
            // WhatsApp replaced the footer or its list: restore the old views with their own
            // recorded values before recording the new ones.
            if (screen.footerOn) disableFooter(screen);
            AbsListView list = firstList(listHost);
            if (screen.list.get() != list) restoreListPadding(screen);
            screen.footer = new WeakReference<>(footer);
            screen.listHost = new WeakReference<>(listHost);
            screen.list = new WeakReference<>(list);
        }
        screen.footerOn = true;
        if (screen.footerListener == null) {
            screen.footerListener = (v, l, t, r, b, ol, ot, or, ob) -> {
                if (screen.footerOn && !screen.syncingFooter) footer.postInvalidateOnAnimation();
            };
            screen.footerPreDraw = () -> {
                if (screen.footerOn && !screen.suspended) syncFooter(screen);
                return true;
            };
            footer.getViewTreeObserver().addOnPreDrawListener(screen.footerPreDraw);
            footer.addOnLayoutChangeListener(screen.footerListener);
        }
        // The pre-draw observer samples all native controls in the same layout epoch.
    }

    /** The list host grows under the footer; the footer rides up off the bottom edge. */
    private void floatFooter(Screen screen, ViewGroup footer) {
        ViewGroup listHost = screen.listHost.get();
        int h = footer.getHeight();
        if (listHost == null || h <= 0
                || !(listHost.getLayoutParams() instanceof ViewGroup.MarginLayoutParams)) return;
        if (screen.listHostBottomMargin != null) {
            // A quoted reply or locked voice recording increases the footer's height. The
            // message-list host must extend behind the *new* height, including the strip next
            // to the action disc. Only adjust on a measured height transition: reacting to a
            // stale top/margin on every layout caused oscillation in the old home chrome.
            if (screen.floatedFooterHeight != null && screen.floatedFooterHeight == h) return;
            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) listHost.getLayoutParams();
            lp.bottomMargin = -h;
            screen.floatedFooterHeight = h;
            listHost.setLayoutParams(lp);
            return;
        }
        AbsListView list = screen.list.get();
        boolean atEnd = screen.fmx.host.get() == null && list != null && restsAtEnd(list);
        ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) listHost.getLayoutParams();
        screen.listHostBottomMargin = lp.bottomMargin;
        screen.floatedFooterHeight = h;
        screen.footerTranslationY = footer.getTranslationY();
        lp.bottomMargin = -h;
        listHost.setLayoutParams(lp);
        footer.setTranslationY(-COMPOSE_LIFT_DP * footer.getResources().getDisplayMetrics().density);
        if (atEnd) keepAtEnd(screen, list);
        host.report("conv-footer-float", "conversation footer floated (h=" + h + ")");
    }

    private void syncFooter(Screen screen) {
        if (screen.syncingFooter || screen.suspended || !screen.footerOn) return;
        screen.syncingFooter = true;
        try {
            syncFooterFrame(screen);
        } catch (Throwable error) {
            // Only decoration is rolled back; native recording and its gestures are untouched.
            disableFooter(screen);
            host.report("voice-decoration-failed", "native composer retained: " + error);
        } finally {
            screen.syncingFooter = false;
        }
    }

    /** Bounded next-frame retries for decoration owed while the replacement glass is not live. */
    private static final int DECORATION_RETRIES = 8;

    private void syncFooterFrame(Screen screen) {
        ViewGroup footer = screen.footer.get();
        if (footer == null || footer.getWidth() <= 0 || footer.getHeight() <= 0) {
            if (GlassProbe.enabled()) GlassProbe.event("FOOTER_UNMEASURED", footer,
                    "epoch=" + screen.transition.epoch());
            return;
        }
        View input = findById(footer, "input_layout");
        // This observer runs on every frame the window draws (including list scrolling). Without
        // a layout, a native translation or a pending transition nothing here can change, so the
        // tree walks, string keys and diagnostics below are skipped.
        Object material = host.material(screen.root.get());
        int fingerprint = footerFingerprint(screen, footer, input, material);
        if (fingerprint == screen.footerFingerprint && screen.sampledGeneration == screen.layoutGeneration
                && !screen.transition.pending() && !screen.decorationPending && !screen.draftGuard.pending()) {
            if (PreviewMetrics.ENABLED && (screen.skippedFrames & 127) == 0)
                PreviewMetrics.emit(PreviewMetrics.Event.C01, screen.sampledFrames, screen.skippedFrames);
            screen.skippedFrames++;
            return;
        }
        screen.sampledFrames++;
        if (GlassProbe.enabled()) GlassProbe.event("FOOTER_SAMPLE", footer,
                "epoch=" + screen.transition.epoch() + " state=" + screen.transition.state()
                        + " fingerprintChanged=" + (fingerprint != screen.footerFingerprint)
                        + " layoutChanged=" + (screen.sampledGeneration != screen.layoutGeneration)
                        + " pending=" + screen.transition.pending()
                        + " decorationPending=" + screen.decorationPending
                        + " input=" + GlassProbe.describe(input));
        screen.footerFingerprint = fingerprint;
        screen.sampledGeneration = screen.layoutGeneration;
        if (screen.composer != null && !screen.committedPane.isEmpty()) {
            Rect placed = screen.composerText.isEmpty() ? screen.committedPane : screen.composerText;
            screen.composer.restoreDecorationBounds(placed.left, placed.top, placed.right, placed.bottom,
                    Math.min(placed.height() / 2f, COMPOSE_MAX_RADIUS_DP
                            * footer.getResources().getDisplayMetrics().density));
        }
        long now = SystemClock.uptimeMillis();
        float d = footer.getResources().getDisplayMetrics().density;
        View draft = findById(footer, "voice_note_draft_layout_v2");
        if (screen.draftGuard.hold(draft, measuredDraft(draft, footer),
                draft != null && draft.isAttachedToWindow() && draft.isShown(), now)) {
            // Keep the one committed draft mask; do not union a temporary normal-input quote.
            footer.postInvalidateOnAnimation();
            return;
        }
        ViewGroup voice = activeVoicePanel(footer, input);
        if (GlassProbe.enabled()) {
            View quote = findReplyPreview(footer);
            WindowInsets insets = footer.getRootWindowInsets();
            boolean ime = insets != null && insets.isVisible(WindowInsets.Type.ime());
            if ((screen.probeVoice && voice == null) || (screen.probeQuote != null && quote == null)
                    || (!screen.probeIme && ime)) screen.backingProbe.arm();
            screen.probeVoice = voice != null;
            screen.probeQuote = quote;
            screen.probeIme = ime;
            screen.backingProbe.snapshot(footer, voice == null ? "INPUT" : "VOICE");
        }
        if (screen.transition.signal(voice != null, now)) {
            GlassProbe.event("RECORDER_MODE_CHANGED", footer, "recording=" + (voice != null)
                    + " epoch=" + screen.transition.epoch());
            GlassTrace.event(screen.root.get(), screen.composer, footer,
                    voice != null ? "RECORD_START_SIGNAL" : "RECORD_END_SIGNAL",
                    "native-layout-reconciled", "epoch=" + screen.transition.epoch());
        }
        if (voice != null && rectIn(footer, voice)) {
            if (GlassProbe.enabled()) GlassProbe.event("ROUTE_VOICE", voice,
                    "epoch=" + screen.transition.epoch() + " quote="
                            + GlassProbe.describe(findReplyPreview(footer)));
            syncVoiceFrame(screen, footer, voice, now, d);
            return;
        }
        boolean inputUsable = voice == null && input != null && input.isShown()
                && !goneAbove(input, footer) && input.getWidth() > 0 && rectIn(footer, input);
        if (inputUsable && syncInputFrame(screen, footer, input, material, now, d)) return;
        if (GlassProbe.enabled()) GlassProbe.event("ROUTE_UNRESOLVED", footer,
                "epoch=" + screen.transition.epoch() + " voice=" + GlassProbe.describe(voice)
                        + " inputUsable=" + inputUsable + " input=" + GlassProbe.describe(input));
        // Neither route is measurable in this frame: WhatsApp is swapping input and recorder, or
        // this build's recorder cannot be identified. Keep the persistent pane at its last valid
        // geometry; never blank it on a transient frame (the "floating icons" after cancel).
        int flags = screen.transition.sample(ComposerTransition.Route.UNRESOLVED, null, now);
        if ((flags & ComposerTransition.HIDE) != 0) {
            host.report("voice-panel-route-missing",
                    "composer route not resolved; " + describeFooter(footer));
            restoreVoiceDecoration(screen);
            if (screen.composer != null) screen.composer.setVisibility(View.INVISIBLE);
            for (GlassPane button : screen.composerButtons) hideSegment(button);
            GlassTrace.event(screen.root.get(), screen.composer, footer, "COMPOSER_HIDDEN",
                    "route-unresolved", "epoch=" + screen.transition.epoch()
                            + " bridgeMaxMs=" + ComposerTransition.BRIDGE_MAX_MS);
        } else if ((flags & ComposerTransition.HOLD) != 0) {
            footer.postInvalidateOnAnimation();
        }
    }

    /** The persistent composer pane follows the native recorder; its controls stay native. */
    private void syncVoiceFrame(Screen screen, ViewGroup footer, ViewGroup voice, long now, float d) {
        // The native input holder remains visible behind the voice draft on this WhatsApp build.
        // Restoring its opaque fill on route entry painted a black bar over the glass (PR #116).
        // Keep the normal-input ownership until the composer is disabled or the input rebinds.
        screen.backingVoice = true;
        unsplitComposer(screen, d);
        if (GlassProbe.enabled()) screen.backingProbe.voiceSnapshot(footer, voice,
                findById(footer, "input_layout"), screen.transition.epoch());
        int pad = Math.round(COMPOSE_PAD_DP * d);
        // Measured native screen-space bounds mapped into the footer, never a guessed panel.
        int[] voiceRect = rectOf(footer, voice);
        suppressDuplicateReply(screen, footer);
        View quote = findReplyPreview(footer);
        if ("voice_note_draft_layout_v2".equals(resourceName(voice))
                && quote != null && !isAncestor(voice, quote)) quote = null;
        int[] quoteRect = quote != null && quote.getWidth() > 0 && quote.getHeight() > 0
                ? rectOf(footer, quote) : null;
        int[] envelope = RecorderLayout.union(voiceRect, quoteRect);
        if (envelope == null) return;
        int l = pad, t = Math.min(pad, envelope[1]);
        int r = footer.getWidth() - pad;
        int b = envelope[3] + pad;
        // The recorder draft can be taller than the footer's first measurement; clamp only to
        // the footer's parent, the extent this pane can safely draw into.
        View parent = parentView(footer);
        if (parent != null) {
            int[] extent = rectOf(footer, parent);
            t = Math.max(t, extent[1]);
            b = Math.min(b, extent[3]);
        }
        View action = findById(footer, "conversation_entry_action_button");
        int[] actionRect = null;
        if (action != null && action.isShown()
                && action.getWidth() <= 72f * d && action.getHeight() <= 72f * d
                && rectIn(footer, action)) {
            actionRect = new int[]{rect.left, rect.top, rect.right, rect.bottom};
            int[] edges = ComposerGeometry.separate(l, r, t, b,
                    rect.left, rect.right, rect.top, rect.bottom,
                    Math.max(1, Math.round(2f * d)));
            l = edges[0]; r = edges[1];
        }
        if (r <= l || b <= t) return;
        String geometry = l + ":" + t + ":" + r + ":" + b;
        int flags = screen.transition.sample(ComposerTransition.Route.VOICE,
                footer.getWidth() + ":" + footer.getHeight() + ":" + geometry, now);
        if (GlassProbe.enabled()) GlassProbe.event("VOICE_GEOMETRY", voice,
                "epoch=" + screen.transition.epoch() + " flags=" + flags
                        + " envelope=" + RecorderLayout.describe(envelope)
                        + " quote=" + RecorderLayout.describe(quoteRect)
                        + " action=" + RecorderLayout.describe(actionRect)
                        + " target=" + geometry + " previous=" + screen.committedPane.toShortString());
        ensureComposer(screen, footer);
        screen.composer.setVisibility(View.VISIBLE);
        screen.composer.setSource(screen.listHost.get());
        screen.composer.setUnderlay(wallpaperOf(screen));
        if ((flags & ComposerTransition.PRESENT) != 0) {
            if (t < 0 || b > footer.getHeight()) allowRecordingGlassOverflow(screen, footer);
            presentComposer(screen, l, t, r, b, d);
            screen.decorationPending = true;
            screen.decorationAttempts = 0;
        }
        // Quote slots and the mic can change without changing the recorder envelope. This runs
        // on every sampled frame (already gated by layout generation and footer fingerprint),
        // not only while the backdrop publication below is pending.
        suppressDuplicateReply(screen, footer);
        layoutRecordingMic(screen, footer, voice, quoteRect, actionRect, d);
        if (screen.decorationPending) {
            if (GlassProbe.enabled()) GlassProbe.event("VOICE_BACKING_GATE", voice,
                    "epoch=" + screen.transition.epoch() + " paneLive=" + screen.composer.hasLiveRecording()
                            + " attempts=" + screen.decorationAttempts
                            + " nativeCleared=" + screen.audioBacking.size());
            // Clear WhatsApp's opaque recorder backing only once replacement glass is live for
            // this geometry; until then the native backing stays (no transparent hole, no slab).
            if (screen.composer.hasLiveRecording()) {
                clearVoiceBackgrounds(screen, voice);
                screen.decorationPending = false;
            } else if (++screen.decorationAttempts > DECORATION_RETRIES) {
                screen.decorationPending = false;
                host.report("voice-glass-not-live", "voice glass not live after "
                        + DECORATION_RETRIES + " frames; native recorder backing kept");
            }
        }
        // Recycled native recorder holders can restore their opaque background while retaining
        // the same geometry. A sampled native background replacement must be cleared again.
        if (screen.composer.hasLiveRecording()) {
            // The normal input's *content* is INVISIBLE during voice recording, but its outer
            // input_layout remains SHOWN and retains a native 3Xk/GradientDrawable backing.
            // Clear that structural fill only after replacement glass is live; keep its views,
            // children and native recording controls intact.
            View inactiveInput = findById(footer, "input_layout");
            if (inactiveInput != null && inactiveInput != voice
                    && !isAncestor(inactiveInput, voice) && inactiveInput.isShown()) {
                screen.inputBacking.clear(inactiveInput, true);
            }
            clearVoiceBackgrounds(screen, voice);
            if (quote != null) clearReplyBacking(screen, footer, quote);
            clearPlayerBacking(screen, footer, voice);
            syncComposerIcons(screen, footer);
            syncReplyContrast(screen, footer);
            tintWaveform(screen, footer, voice);
        } else {
            screen.audioBacking.restore();
        }
        if ((flags & ComposerTransition.RESERVE) != 0) reserveFooter(screen, footer);
        if (screen.transition.pending() || screen.decorationPending) footer.postInvalidateOnAnimation();
        if ((flags & ComposerTransition.PRESENT) != 0
                && (!screen.voiceRecording || !geometry.equals(screen.voiceGeometryKey))) {
            screen.voiceGeometryKey = geometry;
            screen.voiceRecording = true;
            host.report("voice-glass-bound", "voice panel glass follows native recording UI; "
                    + "panel=" + resourceName(voice) + " geometry=" + geometry);
            GlassTrace.event(screen.root.get(), screen.composer, voice, "VOICE_RECORDING",
                    "panel-present", "geometry=" + geometry + " footer=" + footer.getWidth() + "x"
                            + footer.getHeight() + " quote=" + RecorderLayout.describe(quoteRect)
                            + " state=" + screen.transition.state() + " epoch=" + screen.transition.epoch()
                            + " startToMeasuredMs=" + screen.transition.startToMeasuredMs()
                            + " live=" + screen.composer.hasLiveRecording());
        }
    }

    /** Normal input row; returns false when it is not measurable yet (an unresolved frame). */
    private boolean syncInputFrame(Screen screen, ViewGroup footer, View input, Object material,
                                   long now, float d) {
        boolean wasRecording = screen.backingVoice || screen.voiceRecording || !screen.voiceClearDrawables.isEmpty()
                || !screen.recordingMicOffsets.isEmpty() || !screen.duplicateReplyAlpha.isEmpty();
        if (wasRecording && !screen.transition.recording()) restoreVoiceDecoration(screen);
        Rect inputRect = new Rect(rect);
        View inputQuote = findReplyPreview(footer);
        if (inputQuote != null && inputQuote.getAlpha() > 0f) {
            int[] q = rectOf(footer, inputQuote);
            inputRect.union(q[0], q[1], q[2], q[3]);
        }
        int pad = Math.round(COMPOSE_PAD_DP * d);
        // The send disc's own screen margin; the pill's left edge mirrors it or the corner clips.
        int sideFloor = 0;
        Rect actionRect = null;
        View send = findById(footer, "conversation_entry_action_button");
        if (send == null || !send.isShown() || send.getWidth() <= 0 || send.getHeight() <= 0) {
            return false;
        }
        if (rectIn(footer, send)) {
            actionRect = new Rect(rect);
            sideFloor = Math.max(0, Math.min(rect.left, footer.getWidth() - rect.right));
        }
        int l = Math.max(sideFloor, inputRect.left - pad);
        int t = Math.max(0, inputRect.top - pad);
        int r = Math.min(footer.getWidth(), inputRect.right + pad);
        int b = Math.min(footer.getHeight(), inputRect.bottom + pad);
        if (actionRect != null) {
            int[] edges = ComposerGeometry.separate(l, r, t, b, actionRect.left, actionRect.right,
                    actionRect.top, actionRect.bottom, Math.max(1, Math.round(2f * d)));
            l = edges[0]; r = edges[1];
        }
        if (r <= l || b <= t || !new Rect(0, 0, footer.getWidth(), footer.getHeight()).contains(inputRect)
                || actionRect == null || Rect.intersects(new Rect(l, t, r, b), actionRect)) return false;
        String geometryKey = l + ":" + t + ":" + r + ":" + b + ":" + actionRect;
        int flags = screen.transition.sample(ComposerTransition.Route.INPUT,
                footer.getWidth() + ":" + footer.getHeight() + ":" + geometryKey, now);
        if (GlassProbe.enabled()) GlassProbe.event("INPUT_GEOMETRY", input,
                "epoch=" + screen.transition.epoch() + " flags=" + flags
                        + " wasRecording=" + wasRecording + " reply="
                        + GlassProbe.describe(findReplyPreview(footer))
                        + " target=" + l + "," + t + "," + r + "," + b
                        + " previous=" + screen.committedPane.toShortString()
                        + " action=" + actionRect);
        if ((flags & ComposerTransition.PRESENT) != 0) {
            ensureComposer(screen, footer);
            screen.composer.setSource(screen.listHost.get());
            screen.composer.setUnderlay(wallpaperOf(screen));
            presentComposer(screen, l, t, r, b, d);
            if (wasRecording) {
                GlassTrace.event(screen.root.get(), screen.composer, input, "NORMAL_RESTORED",
                        "input-measured", "epoch=" + screen.transition.epoch()
                                + " endToNormalMs=" + screen.transition.endToNormalMs()
                                + " live=" + screen.composer.hasLiveRecording());
            }
        }
        // An in-place WhatsApp background/quote rebind is independent of size. Re-clear after
        // the new pane is live; never expose an empty hole while capture is still pending.
        boolean mayClearInput = screen.composer != null && !screen.transition.recording()
                && screen.composer.hasLiveRecording()
                && screen.committedPane.left == l && screen.committedPane.top == t
                && screen.committedPane.right == r && screen.committedPane.bottom == b;
        if (GlassProbe.enabled()) ComposerBackingProbe.gate(input,
                "epoch=" + screen.transition.epoch() + " mayClear=" + mayClearInput
                        + " recorderState=" + screen.transition.recording()
                        + " paneLive=" + (screen.composer != null && screen.composer.hasLiveRecording())
                        + " cleared=" + screen.inputBacking.owns(input));
        if (mayClearInput) {
            clearBackground(screen, footer);
            clearBackground(screen, input);
            View preview = findReplyPreview(footer);
            if (preview != null) clearReplyBacking(screen, footer, preview);
            clearBackingChain(screen, footer, input);
            View edit = findById(input, "edit_layout");
            if (edit != null) clearBackingChain(screen, footer, edit);
            clearInputWrappers(screen, footer, input);
            syncComposerIcons(screen, footer);
            syncReplyContrast(screen, footer);
        } else if (screen.composer == null || screen.composer.getVisibility() != View.VISIBLE) {
            // A temporary size/capture revalidation is not a native-route transition. Keep
            // the previously cleared input fill owned while its existing pane is visible.
            screen.inputBacking.restore();
        }
        if ((flags & ComposerTransition.PRESENT) != 0 || wasRecording
                || !java.util.Objects.equals(material, screen.decoratedMaterial)) {
            // Retain the committed decoration identity; palette updates also follow native rebinds.
            screen.decoratedMaterial = material;
        }
        if ((flags & ComposerTransition.RESERVE) != 0) reserveFooter(screen, footer);
        // A recorder signal whose recorder never became measurable owes no voice decoration;
        // left set, it would disable the per-frame fast path for the rest of the chat.
        if (!screen.transition.recording()) screen.decorationPending = false;
        if (screen.transition.pending()) footer.postInvalidateOnAnimation();
        if (!geometryKey.equals(screen.geometryKey) && (flags & ComposerTransition.PRESENT) != 0) {
            screen.geometryKey = geometryKey;
            GlassTrace.event(screen.root.get(), screen.composer, screen.listHost.get(), "GEOMETRY",
                    "composer-action-gap", "capsule=" + l + "," + t + "," + r + "," + b
                    + " action=" + actionRect + " state=" + screen.transition.state());
        }
        syncComposerSegments(screen, footer, input, findReplyPreview(footer), d,
                Math.min(actionRect.width(), actionRect.height()));
        return true;
    }

    private void ensureComposer(Screen screen, ViewGroup footer) {
        if (screen.composer == null || screen.composer.getParent() != footer) {
            screen.composer = newPane(screen, footer, screen.listHost.get(), wallpaperOf(screen));
            screen.composer.setMaterialRole(GlassRole.COMPOSER);
            screen.composer.setDecorationOnly(true);
            final GlassPane pane = screen.composer;
            pane.setOnLiveRecordingReady(() -> {
                if (!screen.footerOn || screen.suspended || screen.footer.get() != footer
                        || screen.composer != pane || !pane.hasLiveRecording()) return;
                // Recapture may finish after the 8-frame native-backing retry budget. Wake the
                // footer exactly once for this capture epoch to apply pending decoration.
                screen.sampledGeneration = -1L;
                if (screen.transition.recording()) {
                    screen.decorationPending = true;
                    screen.decorationAttempts = 0;
                }
                footer.postInvalidateOnAnimation();
            });
            // Index 0: WhatsApp's icons, waveform and text field keep painting on top.
            footer.addView(screen.composer, 0, new FrameLayout.LayoutParams(0, 0));
        }
    }

    /** Same pane identity, new mask: placed in this pre-draw and recaptured for its new size. */
    private static void presentComposer(Screen screen, int l, int t, int r, int b, float density) {
        GlassPane pane = screen.composer;
        if (GlassProbe.enabled()) GlassProbe.event("PANE_COMMIT_BEFORE", pane,
                "epoch=" + screen.transition.epoch()
                        + " previous=" + screen.committedPane.toShortString()
                        + " target=" + l + "," + t + "," + r + "," + b);
        pane.setVisibility(View.VISIBLE);
        pane.setTranslationY(0f);
        float radius = Math.min((b - t) / 2f, COMPOSE_MAX_RADIUS_DP * density);
        pane.placeNow(l, t, r, b, radius);
        screen.committedPane.set(l, t, r, b);
        // A new committed pill: the segmented composer (if any) re-splits it this frame.
        screen.composerText.setEmpty();
        if (GlassProbe.enabled()) GlassProbe.event("PANE_COMMIT_AFTER", pane,
                "epoch=" + screen.transition.epoch() + " live=" + pane.hasLiveRecording()
                        + " committed=" + screen.committedPane.toShortString());
    }

    /** List margin/padding follow only a settled footer: one layout transaction per geometry. */
    private void reserveFooter(Screen screen, ViewGroup footer) {
        screen.committedFooterHeight = footer.getHeight();
        floatFooter(screen, footer);
        syncListPadding(screen);
    }

    private void restoreVoiceDecoration(Screen screen) {
        if (GlassProbe.enabled()) GlassProbe.event("VOICE_RESTORE_BEFORE", screen.footer.get(),
                "epoch=" + screen.transition.epoch()
                        + " backgrounds=" + screen.audioBacking.size()
                        + " quoteAlphas=" + screen.duplicateReplyAlpha.size()
                        + " micOffsets=" + screen.recordingMicOffsets.size());
        screen.audioBacking.restore();
        screen.backingVoice = false;
        restoreVoiceBackgrounds(screen);
        restoreRecordingGlassClip(screen);
        restoreDuplicateReply(screen);
        restoreRecordingMic(screen);
        restoreLegacyRecorderIndicators(screen);
        for (View wave : screen.tintedWaveforms) NativeWaveformTint.remove(wave);
        screen.tintedWaveforms.clear();
        screen.decorationPending = false;
        screen.laneKey = null;
        if (GlassProbe.enabled()) GlassProbe.event("VOICE_RESTORE_AFTER", screen.footer.get(),
                "epoch=" + screen.transition.epoch()
                        + " backgrounds=" + screen.audioBacking.size()
                        + " quoteAlphas=" + screen.duplicateReplyAlpha.size()
                        + " micOffsets=" + screen.recordingMicOffsets.size());
    }

    /** Allocation-free summary of the native footer state that decoration depends on. */
    private static int footerFingerprint(Screen screen, ViewGroup footer, View input, Object material) {
        int hash = 17;
        ImageView mic = firstImage(findById(footer, "conversation_entry_action_button"), 0);
        if (mic != null) {
            Drawable current = mic.getDrawable() == null ? null : mic.getDrawable().getCurrent();
            hash = 31 * hash + System.identityHashCode(mic.getImageTintList());
            hash = 31 * hash + System.identityHashCode(mic.getColorFilter());
            hash = 31 * hash + System.identityHashCode(mic.getDrawable());
            hash = 31 * hash + java.util.Arrays.hashCode(mic.getDrawableState());
            if (current != null) hash = 31 * hash + System.identityHashCode(current.getColorFilter());
        }
        hash = 31 * hash + footer.getWidth();
        hash = 31 * hash + footer.getHeight();
        hash = 31 * hash + footer.getChildCount();
        hash = 31 * hash + (material == null ? 0 : material.hashCode());
        hash = mix(hash, screen, footer);
        hash = mix(hash, screen, input);
        if (input != null) {
            View attach = findById(input, "input_attach_button");
            View camera = findById(input, "camera_btn");
            hash = composerHash(hash, screen, attach, input);
            hash = composerHash(hash, screen, camera, input);
            View editor = findById(input, "entry");
            if (!(editor instanceof android.widget.EditText)) editor = input.findFocus();
            if (editor instanceof android.widget.EditText) {
                hash = 31 * hash + (((android.widget.EditText) editor).length() == 0 ? 0 : 1);
            }
            // Legacy View animations may leave layout and property translation unchanged.
            // Advance the sample only while an observed host animation is active.
            if (composerAnimation(attach, input) != null || composerAnimation(camera, input) != null) {
                long frame = android.view.animation.AnimationUtils.currentAnimationTimeMillis();
                hash = 31 * hash + (int) (frame ^ (frame >>> 32));
            }
        }
        hash = mix(hash, screen, findById(footer, "conversation_entry_action_button"));
        hash = mix(hash, screen, findById(footer, "voice_note_stub"));
        hash = mix(hash, screen, findById(footer, "voice_note_draft_layout_v2"));
        hash = mix(hash, screen, findById(footer, "composer_quoted_message_frame"));
        hash = mix(hash, screen, findById(footer, "voice_note_draft_quoted_message_frame"));
        hash = mix(hash, screen, findById(footer, "quoted_message_preview_container_v2"));
        hash = mix(hash, screen, findById(footer, "quoted_message_preview_container"));
        hash = mix(hash, screen, findById(footer, "voice_note_draft_audio_visualizer"));
        return hash;
    }

    private static int composerHash(int hash, Screen screen, View child, View input) {
        hash = mix(hash, screen, child);
        for (View v = child; v != null && v != input; v = parentView(v)) {
            hash = 31 * hash + System.identityHashCode(v);
            hash = 31 * hash + Float.floatToIntBits(v.getAlpha());
            hash = 31 * hash + Float.floatToIntBits(v.getScaleX());
            hash = 31 * hash + Float.floatToIntBits(v.getScaleY());
            hash = 31 * hash + Float.floatToIntBits(v.getTranslationX());
        }
        return hash;
    }

    private static int mix(int hash, Screen screen, View view) {
        if (view == null) return 31 * hash;
        boolean shown = view.isShown();
        hash = 31 * hash + (shown ? 1 : 2);
        hash = 31 * hash + System.identityHashCode(view);
        hash = 31 * hash + System.identityHashCode(view.getBackground());
        hash = 31 * hash + System.identityHashCode(view.getForeground());
        hash = 31 * hash + System.identityHashCode(view.getBackgroundTintList());
        if (!shown) return hash;
        view.getLocationOnScreen(screen.location);
        hash = 31 * hash + view.getWidth();
        hash = 31 * hash + view.getHeight();
        hash = 31 * hash + screen.location[0];
        hash = 31 * hash + screen.location[1];
        return 31 * hash + Float.floatToIntBits(view.getAlpha());
    }

    /** {@code view}'s bounds in {@code base}'s coordinates, through screen space. */
    private static int[] rectOf(View base, View view) {
        int[] baseLocation = new int[2], location = new int[2];
        base.getLocationOnScreen(baseLocation);
        view.getLocationOnScreen(location);
        int left = location[0] - baseLocation[0], top = location[1] - baseLocation[1];
        return new int[]{left, top, left + view.getWidth(), top + view.getHeight()};
    }

    private void disableFooter(Screen screen) {
        screen.footerOn = false;
        screen.replyFrames.retain(null);
        screen.rebind.reset();
        screen.inputBacking.restore();
        screen.audioBacking.restore();
        screen.backingVoice = false;
        screen.draftGuard.reset();
        screen.transition.detach();
        screen.committedFooterHeight = 0;
        ViewGroup footer = screen.footer.get();
        if (screen.composer != null) screen.composer.setOnLiveRecordingReady(null);
        removePane(screen.composer);
        screen.composer = null;
        for (int i = 0; i < screen.composerButtons.length; i++) {
            removePane(screen.composerButtons[i]);
            screen.composerButtons[i] = null;
        }
        screen.composerText.setEmpty();
        ViewGroup listHost = screen.listHost.get();
        if (listHost != null && screen.listHostBottomMargin != null
                && listHost.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) listHost.getLayoutParams();
            lp.bottomMargin = screen.listHostBottomMargin;
            listHost.setLayoutParams(lp);
        }
        if (footer != null) {
            if (screen.footerListener != null) footer.removeOnLayoutChangeListener(screen.footerListener);
            if (screen.footerPreDraw != null && footer.getViewTreeObserver().isAlive()) {
                footer.getViewTreeObserver().removeOnPreDrawListener(screen.footerPreDraw);
            }
            if (screen.footerTranslationY != null) footer.setTranslationY(screen.footerTranslationY);
        }
        screen.footerListener = null;
        screen.footerPreDraw = null;
        screen.listHostBottomMargin = null;
        screen.floatedFooterHeight = null;
        screen.footerTranslationY = null;
        screen.audioBacking.restore();
        screen.backingVoice = false;
        restoreVoiceBackgrounds(screen);
        restoreRecordingGlassClip(screen);
        restoreDuplicateReply(screen);
        restoreRecordingMic(screen);
        restoreLegacyRecorderIndicators(screen);
        for (View wave : screen.tintedWaveforms) NativeWaveformTint.remove(wave);
        screen.tintedWaveforms.clear();
        restoreReplyContrast(screen);
        restoreIcons(screen.originalInputIconTints, screen.appliedInputIconTints);
        restoreTexts(screen.inputTextColors, screen.inputAppliedTextColors);
        screen.micResolved = false;
        restoreUnder(screen, footer);
        syncListPadding(screen);
    }

    // ── List ──────────────────────────────────────────────────────────────────────

    /**
     * Attachment and camera are WhatsApp-owned ImageViews, not part of the glass shader. Their
     * original grey tint can lose contrast when the opaque input background is removed. Follow
     * the native microphone's effective glyph colour, including the explicit current-profile style.
     * Restrict discovery to semantic resource names inside the composer: never recolour message
     * thumbnails, message emoji, the reference microphone or arbitrary neighbouring controls.
     */
    private void syncComposerIcons(Screen screen, ViewGroup footer) {
        // Device review 2026-11-01: the reference is the action button's disc (white in the
        // current profile), not the microphone glyph drawn on it (black). Public APIs only.
        View action = findById(footer, "conversation_entry_action_button");
        if (action != null) {
            java.util.List<View> candidates = new java.util.ArrayList<>(4);
            collectDiscCandidates(action, candidates, 0);
            // Read every sync: a native fill can be recoloured in place without changing the
            // drawable, tint or state identity (Codex review on #128). At most six views;
            // ComposerPalette.update() is a no-op for an unchanged colour.
            java.util.List<Integer> colors = new java.util.ArrayList<>(candidates.size() * 2);
            for (View v : candidates) {
                int[] state = v.getDrawableState();
                ColorStateList tint = v.getBackgroundTintList();
                if (tint != null && v.getBackground() != null)
                    colors.add(tint.getColorForState(state, tint.getDefaultColor()));
                colors.add(drawableFillColor(v.getBackground(), state, 0));
            }
            Integer color = com.waenhancer.theme.MicColorSource.selectDisc(colors);
            if (color == null && !screen.micResolved) {
                // ComposerPalette.update(null) keeps the last reference (initially CURRENT_PROFILE_ICON).
                host.report("composer-mic-disc-fallback", "action button disc colour not exposed through public APIs; keeping last reference (initially current profile's white)");
            }
            if (color != null) screen.micResolved = true;
            if (screen.palette.update(color)) screen.paletteColors = ColorStateList.valueOf(screen.palette.color());
        } // A temporarily absent action button keeps the last resolved reference.
        tintComposerIcons(screen, footer, screen.palette.color(), 0);
    }

    /** The action button and its first descendants: the disc may be either one's background. */
    private static void collectDiscCandidates(View view, java.util.List<View> out, int depth) {
        if (view == null || depth > 2 || out.size() >= 6) return;
        out.add(view);
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) collectDiscCandidates(group.getChildAt(i), out, depth + 1);
        }
    }

    /** Fill colour of common native disc drawables, unwrapping selectors, layers and insets. */
    private static Integer drawableFillColor(Drawable drawable, int[] state, int depth) {
        if (drawable == null || depth > 4) return null;
        Drawable current = drawable.getCurrent();
        if (current != null && current != drawable) return drawableFillColor(current, state, depth + 1);
        if (drawable instanceof ColorDrawable) return ((ColorDrawable) drawable).getColor();
        if (drawable instanceof android.graphics.drawable.GradientDrawable) {
            ColorStateList fill = ((android.graphics.drawable.GradientDrawable) drawable).getColor();
            return fill == null ? null : fill.getColorForState(state, fill.getDefaultColor());
        }
        if (drawable instanceof android.graphics.drawable.ShapeDrawable)
            return ((android.graphics.drawable.ShapeDrawable) drawable).getPaint().getColor();
        if (drawable instanceof android.graphics.drawable.LayerDrawable) {
            android.graphics.drawable.LayerDrawable layers = (android.graphics.drawable.LayerDrawable) drawable;
            for (int i = 0; i < layers.getNumberOfLayers(); i++) {
                if (layers.getId(i) == android.R.id.mask) continue; // ripple mask is never painted
                Integer color = drawableFillColor(layers.getDrawable(i), state, depth + 1);
                // A transparent/translucent layer is not the disc; keep looking (Codex review on #128).
                if (color != null && com.waenhancer.theme.MicColorSource.isDiscOpaque(color)) return color;
            }
            return null;
        }
        if (drawable instanceof android.graphics.drawable.InsetDrawable)
            return drawableFillColor(((android.graphics.drawable.InsetDrawable) drawable).getDrawable(), state, depth + 1);
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M
                && drawable instanceof android.graphics.drawable.DrawableWrapper)
            return drawableFillColor(((android.graphics.drawable.DrawableWrapper) drawable).getDrawable(), state, depth + 1);
        return null;
    }

    void onComposerVisualChanged(View view) {
        Screen screen = screens.get(view.getRootView());
        if (screen == null || screen.syncingFooter || screen.suspended || !screen.footerOn) return;
        ViewGroup footer = screen.footer.get();
        if (footer != null && isAncestor(footer, view)) onBackgroundChanged(view);
    }

    private static void applyIcon(Screen screen, ImageView icon, boolean reply) {
        WeakHashMap<ImageView, ColorStateList> originals = reply ? screen.replyIconTints : screen.originalInputIconTints;
        WeakHashMap<ImageView, ColorStateList> applied = reply ? screen.replyAppliedTints : screen.appliedInputIconTints;
        ColorStateList current = icon.getImageTintList();
        if (!originals.containsKey(icon) || current != applied.get(icon)) originals.put(icon, current);
        if (current != screen.paletteColors) icon.setImageTintList(screen.paletteColors);
        applied.put(icon, screen.paletteColors);
    }

    private static ImageView firstImage(View view, int depth) {
        if (view instanceof ImageView) return (ImageView) view;
        if (!(view instanceof ViewGroup) || depth > 5) return null;
        ViewGroup group = (ViewGroup) view;
        for (int i = 0; i < group.getChildCount(); i++) {
            ImageView icon = firstImage(group.getChildAt(i), depth + 1);
            if (icon != null) return icon;
        }
        return null;
    }

    private static int tintComposerIcons(Screen screen, View view, int color, int depth) {
        if (view == null || depth > 9) return 0;
        String name = null;
        if (view.getId() != View.NO_ID) {
            try { name = view.getResources().getResourceEntryName(view.getId()); }
            catch (android.content.res.Resources.NotFoundException ignored) { }
        }
        if (name != null && (name.contains("quoted") || name.contains("reply_preview"))) return 0;
        boolean emoji = "emoji_picker_btn".equals(name) || "emoji_picker_button".equals(name)
                || "emoji_button".equals(name) || "emoji_btn".equals(name)
                || "emoji_picker".equals(name) || "emoji_toggle".equals(name);
        boolean audioControl = name != null && name.startsWith("voice_note_")
                && (name.endsWith("_btn") || name.endsWith("_btn_v2") || name.endsWith("_button"))
                && (name.contains("play") || name.contains("pause") || name.contains("stop")
                    || name.contains("resume") || name.contains("delete") || name.contains("send"));
        boolean namedIcon = name != null && (name.contains("attach") || name.contains("camera") || emoji || audioControl);
        if (namedIcon) {
            if (audioControl && view instanceof TextView) applyText(screen, (TextView) view, false);
            ImageView image = firstImage(view, 0);
            if (image != null) {
                applyIcon(screen, image, false);
                return (name.contains("attach") ? 1 : 0) | (name.contains("camera") ? 2 : 0) | (emoji ? 4 : 0);
            }
            return 0;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            int resolved = 0;
            for (int i = 0; i < group.getChildCount(); i++) {
                resolved |= tintComposerIcons(screen, group.getChildAt(i), color, depth + 1);
            }
            return resolved;
        }
        return 0;
    }

    /**
     * The voice recorder replaces the input row with a wide native panel. Match a visible
     * elapsed-time label under a sibling of input_layout, rather than any obfuscated class pin
     * or the microphone's expanding action button. No message text is logged or retained.
     * A missing match leaves the native recording UI alone and never manufactures a fallback.
     */
    private ViewGroup findVoicePanel(ViewGroup footer, View input) {
        return activeVoicePanel(footer, input);
    }

    /** A retained stub is not recording state. A usable native editor wins over it. */
    private static ViewGroup activeVoicePanel(ViewGroup footer, View input) {
        View draft = findById(footer, "voice_note_draft_layout_v2");
        View stub = findById(footer, "voice_note_stub");
        com.waenhancer.theme.ComposerRoute.Panel panel = com.waenhancer.theme.ComposerRoute.resolve(
                measuredDraft(draft, footer), hasVisibleEditor(input, 0), measuredPanel(stub, footer, input));
        return panel == com.waenhancer.theme.ComposerRoute.Panel.DRAFT ? (ViewGroup) draft
                : panel == com.waenhancer.theme.ComposerRoute.Panel.STUB ? (ViewGroup) stub : null;
    }

    private static boolean measuredDraft(View draft, ViewGroup footer) {
        // Temporary input descendants and alpha animations are not a native recorder exit.
        return draft instanceof ViewGroup && isAncestor(footer, draft) && visuallyShown(draft)
                && draft.getWidth() > 0 && draft.getHeight() > 0;
    }

    private static boolean measuredPanel(View view, ViewGroup footer, View input) {
        return footer.getWidth() > 0 && view instanceof ViewGroup && visuallyShown(view)
                && view.getWidth() >= footer.getWidth() * 0.65f && view.getHeight() > 0
                && (input == null || !isAncestor(view, input));
    }

    private static boolean hasVisibleEditor(View view, int depth) {
        if (view == null || !view.isShown() || view.getAlpha() <= 0f || depth > 8) return false;
        if (view instanceof android.widget.EditText) return view.isEnabled()
                && view.getWidth() > 0 && view.getHeight() > 0;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++)
                if (hasVisibleEditor(group.getChildAt(i), depth + 1)) return true;
        }
        return false;
    }

    /** WhatsApp may render composer and voice-draft quotes under different version-specific
     * IDs. Identify two distinct visible quote subtrees by semantics and position, rather than
     * assuming the older voice_note_draft_quoted_message_frame resource still exists. */
    private void suppressDuplicateReply(Screen screen, ViewGroup footer) {
        // In builds exposing the two known slots, the voice draft's quoted frame is the
        // recording owner. Prefer this exact structural match to visual guesses: hide the composer only
        // while the normal composer quote is also visible, and restore on recording exit.
        View composerQuote = findById(footer, "composer_quoted_message_frame");
        View voiceQuote = findById(footer, "voice_note_draft_quoted_message_frame");
        if (composerQuote != null && voiceQuote != null && composerQuote != voiceQuote
                && composerQuote.isShown()
                && composerQuote.getHeight() > 0 && voiceQuote.isShown() && voiceQuote.getHeight() > 0
                && !isAncestor(composerQuote, voiceQuote)
                && !isAncestor(voiceQuote, composerQuote)) {
            if (!screen.duplicateReplyAlpha.containsKey(composerQuote)) {
                screen.duplicateReplyAlpha.put(composerQuote, composerQuote.getAlpha());
            }
            if (composerQuote.getAlpha() != 0f) composerQuote.setAlpha(0f);
            host.report("double-voice-reply-exact", "inactive composer quote suppressed while native draft owns reply");
            return;
        }
        View draft = findById(footer, "voice_note_draft_layout_v2");
        ArrayList<View> previews = new ArrayList<>();
        collectReplyPreviews(footer, previews, 0);
        View owned = null;
        for (View preview : previews) {
            if (draft != null && visuallyShown(draft) && isAncestor(draft, preview)) {
                owned = preview;
                break;
            }
        }
        if (owned != null) {
            for (View preview : previews) {
                if (preview == owned || isAncestor(preview, owned) || isAncestor(owned, preview)) continue;
                if (!screen.duplicateReplyAlpha.containsKey(preview))
                    screen.duplicateReplyAlpha.put(preview, preview.getAlpha());
                if (preview.getAlpha() != 0f) preview.setAlpha(0f);
            }
            return;
        }
        restoreDuplicateReply(screen);
    }

    private static void collectReplyPreviews(View node, List<View> out, int depth) {
        if (node == null || !node.isShown() || depth > 9) return;
        String name = resourceName(node);
        boolean semantic = name != null && (name.contains("quoted_message")
                || name.contains("reply_preview") || name.contains("quoted_preview"));
        ViewGroup footer = null;
        for (View current = node; current != null; current = parentView(current)) {
            if ("footer".equals(resourceName(current)) && current instanceof ViewGroup) {
                footer = (ViewGroup) current;
                break;
            }
        }
        float d = node.getResources().getDisplayMetrics().density;
        if (semantic && node instanceof ViewGroup && node.getHeight() >= 22f * d
                && node.getHeight() <= 180f * d
                && footer != null && node.getWidth() >= footer.getWidth() * 0.4f) {
            // Keep the outermost named preview. A nested frame is the same native quote,
            // not a second copy. Some voice-note previews have only one TextView and an
            // ImageView, so counting text nodes was incorrectly rejecting them.
            out.add(node);
            return;
        }
        if (node instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) node;
            for (int i = 0; i < group.getChildCount(); i++) {
                collectReplyPreviews(group.getChildAt(i), out, depth + 1);
            }
        }
    }

    /** Bounded geometry-only reply dump when the build has different semantic IDs. */
    private static String describeReplyNodes(View node, int depth) {
        if (node == null || depth > 6) return "";
        String name = resourceName(node);
        StringBuilder text = new StringBuilder();
        if (name.contains("quote") || name.contains("reply") || name.contains("draft")) {
            text.append('[').append(name).append(' ').append(node.getWidth()).append('x')
                    .append(node.getHeight()).append(" top=").append(screenTop(node)).append(']');
        }
        if (node instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) node;
            for (int i = 0; i < group.getChildCount() && i < 16; i++) {
                text.append(describeReplyNodes(group.getChildAt(i), depth + 1));
            }
        }
        return text.toString();
    }

    private static int screenTop(View view) {
        int[] location = new int[2];
        view.getLocationOnScreen(location);
        return location[1];
    }

    private static void restoreDuplicateReply(Screen screen) {
        for (java.util.Map.Entry<View, Float> entry :
                new ArrayList<>(screen.duplicateReplyAlpha.entrySet())) {
            View view = entry.getKey();
            if (view != null && view.getAlpha() == 0f) view.setAlpha(entry.getValue());
        }
        screen.duplicateReplyAlpha.clear();
    }

    /**
     * Places the small red recording indicator on the start side of the native waveform,
     * vertically centred on the recording row and clear of the timer, trash, pause/send, action
     * disc and quote (see {@link RecorderLayout#micOffset}). Offsets are recomputed from the
     * indicator's native translation every time, so repeated layouts never accumulate. Only that
     * indicator moves; when no placement satisfies the constraints it is restored to native.
     */
    private void layoutRecordingMic(Screen screen, ViewGroup footer, ViewGroup voice,
                                    int[] quoteRect, int[] actionRect, float d) {
        // The device's red blink is a legacy pulse in a footer sibling, not the hidden
        // voice_note_flashing_recording_view inside the v2 recorder. Its paired grey
        // voice_note_info is a duplicate of the desired white voice_note_info_v2.
        // Hide just these two inert leaves, retaining their layout slots and native
        // animation/timer owners; restore on route exit or module disable.
        if (hideLegacyRecorderIndicators(screen, footer, voice)) return;
        TextView timer = findElapsedLabel(voice, 0);
        View mic = findRecordingMic(voice, timer, 0);
        if (mic == null || mic.getWidth() <= 0 || mic.getHeight() <= 0) {
            if (GlassProbe.enabled()) GlassProbe.event("VOICE_MIC_UNRESOLVED", voice,
                    "epoch=" + screen.transition.epoch() + " timerFound=" + (timer != null));
            host.report("voice-mic-route-missing", "voice mic not located; "
                    + (timer == null ? "timer=none" : describeRecordingIcons(footer, timer, 0)));
            return;
        }
        if (mic.isClickable() || mic.isFocusable()) {
            if (GlassProbe.enabled()) GlassProbe.event("VOICE_MIC_INTERACTIVE", mic,
                    "epoch=" + screen.transition.epoch());
            return;
        }
        // A draw-only transparent filter survives native alpha blinking without changing
        // geometry, animator state, timer, controls or the Android system privacy indicator.
        boolean filtered = NativeWaveformTint.apply(mic, Color.TRANSPARENT);
        if (filtered) screen.tintedWaveforms.add(mic);
        if (GlassProbe.enabled()) GlassProbe.event("VOICE_MIC_FILTER", mic,
                "epoch=" + screen.transition.epoch() + " applied=" + filtered);
    }

    private static boolean hideLegacyRecorderIndicators(Screen screen, ViewGroup footer,
                                                         ViewGroup voice) {
        View pulse = findById(footer, "voice_note_pulse");
        View greyTimer = findById(footer, "voice_note_info");
        View desiredTimer = findById(voice, "voice_note_info_v2");
        if (!(pulse instanceof ImageView) || !(greyTimer instanceof TextView)
                || !(desiredTimer instanceof TextView)
                || pulse.getParent() == null || pulse.getParent() != greyTimer.getParent()
                || !isAncestor(footer, pulse) || !isAncestor(footer, greyTimer)
                || isAncestor(voice, pulse) || isAncestor(voice, greyTimer)
                || pulse.isClickable() || pulse.isFocusable()
                || greyTimer.isClickable() || greyTimer.isFocusable()) return false;
        float density = footer.getResources().getDisplayMetrics().density;
        if (pulse.getWidth() <= 0 || pulse.getWidth() > 72f * density
                || greyTimer.getWidth() <= 0 || greyTimer.getWidth() > 160f * density
                || Math.abs(screenTop(pulse) - screenTop(greyTimer)) > 16f * density)
            return false;
        hideLegacyRecorderIndicator(screen, pulse);
        hideLegacyRecorderIndicator(screen, greyTimer);
        return true;
    }

    private static void hideLegacyRecorderIndicator(Screen screen, View view) {
        if (view.getVisibility() != View.VISIBLE) return;
        screen.hiddenLegacyRecorderIndicators.putIfAbsent(view, View.VISIBLE);
        view.setVisibility(View.INVISIBLE); // GONE would shift the native recorder geometry.
        if (GlassProbe.enabled()) GlassProbe.event("VOICE_LEGACY_INDICATOR_HIDDEN", view,
                "epoch=" + screen.transition.epoch());
    }

    private static void restoreLegacyRecorderIndicators(Screen screen) {
        for (java.util.Map.Entry<View, Integer> entry :
                new ArrayList<>(screen.hiddenLegacyRecorderIndicators.entrySet())) {
            View view = entry.getKey();
            if (view != null && view.getVisibility() == View.INVISIBLE)
                view.setVisibility(entry.getValue());
        }
        screen.hiddenLegacyRecorderIndicators.clear();
    }

    /**
     * Visible measured leaf controls of the recorder that the indicator must not cover. Large
     * leaves (backing images) and zero-size stubs are not controls; the waveform is the target
     * row, not an obstacle. Resource names are kept for diagnostics only.
     */
    private static void collectObstacles(ViewGroup footer, View node, View mic, View wave, int[] voiceRect,
                                         List<int[]> out, List<String> names, int depth) {
        if (node == null || !node.isShown() || depth > 8 || out.size() >= 24) return;
        if (node == mic || node == wave || node instanceof GlassPane) return;
        if (isAncestor(node, mic) || (wave != null && isAncestor(node, wave))) {
            ViewGroup group = (ViewGroup) node;
            for (int i = 0; i < group.getChildCount(); i++) {
                collectObstacles(footer, group.getChildAt(i), mic, wave, voiceRect, out, names, depth + 1);
            }
            return;
        }
        boolean leaf = !(node instanceof ViewGroup) || ((ViewGroup) node).getChildCount() == 0
                || node.isClickable();
        if (!leaf) {
            ViewGroup group = (ViewGroup) node;
            for (int i = 0; i < group.getChildCount(); i++) {
                collectObstacles(footer, group.getChildAt(i), mic, wave, voiceRect, out, names, depth + 1);
            }
            return;
        }
        if (node.getWidth() <= 0 || node.getHeight() <= 0) return;
        long area = (long) node.getWidth() * node.getHeight();
        long voiceArea = (long) Math.max(1, voiceRect[2] - voiceRect[0]) * Math.max(1, voiceRect[3] - voiceRect[1]);
        if (area * 2 > voiceArea) return;
        out.add(rectOf(footer, node));
        names.add(resourceName(node));
    }

    private static TextView findElapsedLabel(View node, int depth) {
        if (node == null || !node.isShown() || depth > 8) return null;
        if (node instanceof TextView && isElapsedTime(((TextView) node).getText())) return (TextView) node;
        if (node instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) node;
            for (int i = 0; i < group.getChildCount(); i++) {
                TextView result = findElapsedLabel(group.getChildAt(i), depth + 1);
                if (result != null) return result;
            }
        }
        return null;
    }

    private static View findRecordingMic(View node, TextView timer, int depth) {
        if (node == null || !node.isShown() || depth > 8) return null;
        String name = resourceName(node);
        float density = node.getResources().getDisplayMetrics().density;
        if (node instanceof ImageView && node.getWidth() > 0 && node.getHeight() > 0
                && node.getWidth() < 48f * density && node.getHeight() < 48f * density
                && (name.contains("mic") || name.contains("recording_indicator"))
                && !name.contains("action") && !name.contains("button")) {
            return node;
        }
        if (node instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) node;
            for (int i = 0; i < group.getChildCount(); i++) {
                View result = findRecordingMic(group.getChildAt(i), timer, depth + 1);
                if (result != null) return result;
            }
        }
        return null;
    }

    private static String describeRecordingIcons(View node, TextView timer, int depth) {
        if (node == null || depth > 5) return "";
        StringBuilder out = new StringBuilder();
        if (node instanceof ImageView && node.isShown()) {
            int[] pos = new int[2];
            node.getLocationOnScreen(pos);
            out.append('[').append(resourceName(node)).append(' ')
                    .append(node.getWidth()).append('x').append(node.getHeight())
                    .append(" y=").append(pos[1] - screenTop(timer)).append(']');
        }
        if (node instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) node;
            for (int i = 0; i < group.getChildCount() && i < 12; i++) {
                out.append(describeRecordingIcons(group.getChildAt(i), timer, depth + 1));
            }
        }
        return out.toString();
    }

    private static void restoreRecordingMic(Screen screen) {
        for (java.util.Map.Entry<View, float[]> entry :
                new ArrayList<>(screen.recordingMicOffsets.entrySet())) {
            View view = entry.getKey();
            if (view == null) continue;
            view.setTranslationX(entry.getValue()[0]);
            view.setTranslationY(entry.getValue()[1]);
        }
        screen.recordingMicOffsets.clear();

    }

    /** One or two hours/minutes/seconds separators; reject free text and message timestamps. */
    private static boolean isElapsedTime(CharSequence value) {
        if (value == null || value.length() < 4 || value.length() > 8) return false;
        int separators = 0, digits = 0, sinceSeparator = 0;
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            if (ch == ':') {
                if (sinceSeparator < 1 || sinceSeparator > 2 || ++separators > 2) return false;
                sinceSeparator = 0;
            } else if (ch >= '0' && ch <= '9') {
                digits++;
                sinceSeparator++;
                if (sinceSeparator > 2) return false;
            } else return false;
        }
        return separators >= 1 && sinceSeparator == 2 && digits >= 3;
    }

    /** Diagnostic IDs and dimensions only: never include a TextView's content or message data. */
    private static String describeFooter(ViewGroup footer) {
        StringBuilder out = new StringBuilder("footer=").append(resourceName(footer))
                .append('(').append(footer.getWidth()).append('x')
                .append(footer.getHeight()).append(") children=");
        for (int i = 0; i < footer.getChildCount() && i < 12; i++) {
            View child = footer.getChildAt(i);
            out.append('[').append(resourceName(child)).append(' ')
                    .append(child.getClass().getSimpleName()).append(' ')
                    .append(child.getWidth()).append('x').append(child.getHeight())
                    .append(" visibility=").append(child.getVisibility()).append(']');
        }
        return out.toString();
    }

    /**
     * Remove only the recorder's own backing fill and an optional full-bleed immediate wrapper.
     * Waveform, timer, buttons, images and hit targets keep their native views and backgrounds.
     */
    private static void clearVoiceBackgrounds(Screen screen, ViewGroup recorder) {
        clearVoiceBackground(screen, recorder);
        // The compact paused-draft preview has its own rounded native fill inside the much
        // taller draft layout. A full-bleed-only walk misses it and leaves a dark player strip.
        // Clear its backing, not the preview view (timer/waveform/buttons must keep working).
        View preview = findById(recorder, "voice_note_draft_preview_v2");
        if (preview != null && visuallyShown(preview)) screen.audioBacking.clear(preview, true);
        ViewGroup footer = screen.footer.get();
        // WhatsApp may put the opaque fill on edit_layout / emoji_popup_anchor rather than on
        // voice_note_stub itself. Clear only the full-area chain leading to this known recorder;
        // unrelated action discs, waveform children and message content remain untouched.
        if (footer != null) {
            for (View ancestor = parentView(recorder); ancestor != null && ancestor != footer;
                    ancestor = parentView(ancestor)) {
                if (ancestor.getWidth() >= footer.getWidth() * 0.8f
                        && ancestor.getHeight() >= footer.getHeight() * 0.8f) {
                    clearVoiceBackground(screen, ancestor);
                }
            }
            if (footer != recorder) clearVoiceBackground(screen, footer);
        }
        for (int i = 0; i < recorder.getChildCount(); i++) {
            View child = recorder.getChildAt(i);
            if (child instanceof ViewGroup && child.getWidth() >= recorder.getWidth() * 0.9f
                    && child.getHeight() >= recorder.getHeight() * 0.9f) {
                clearVoiceBackground(screen, child);
            }
        }
    }

    /** Clear only the compact backing that groups the known visualizer and native timer.
     * Never clear the waveform/progress drawable, buttons, or the whole footer as a guess. */
    private static View resolveWaveform(ViewGroup footer, ViewGroup recorder) {
        ArrayList<View> candidates = new ArrayList<>();
        collectWaveforms(footer, candidates, 0);
        View selected = null;
        for (View candidate : candidates) {
            View owner = candidate;
            while (owner != null && owner != footer
                    && !"voice_note_stub".equals(resourceName(owner))
                    && !"voice_note_draft_layout_v2".equals(resourceName(owner))) owner = parentView(owner);
            if (owner == null || owner == footer || !visuallyShown(owner)) continue;
            // A footer may briefly retain both trees. Never recolour an ambiguous native player.
            if (selected != null) return null;
            selected = candidate;
        }
        return selected;
    }

    private static void collectWaveforms(View node, ArrayList<View> out, int depth) {
        if (depth > 8 || !visuallyShown(node) || out.size() > 1) return;
        String id = resourceName(node);
        String type = node.getClass().getSimpleName();
        if ("voice_note_draft_audio_visualizer".equals(id)
                || (id.startsWith("voice_note_") && (id.contains("waveform") || id.contains("audio_visualizer")))
                || ((type.contains("Waveform") || type.contains("AudioVisualizer")) && id.startsWith("voice_note_"))) {
            out.add(node); return;
        }
        if (node instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) node).getChildCount(); i++)
            collectWaveforms(((ViewGroup) node).getChildAt(i), out, depth + 1);
    }

    private static void clearPlayerBacking(Screen screen, ViewGroup footer, ViewGroup recorder) {
        View wave = resolveWaveform(footer, recorder);
        if (wave != null) {
            for (View node = parentView(wave); node != null && node != footer; node = parentView(node)) {
                if (!(node instanceof ViewGroup) || !visuallyShown(node)) continue;
                int[] bounds = rectOf(footer, node);
                boolean contained = screen.committedPane.contains(bounds[0], bounds[1], bounds[2], bounds[3]);
                if (com.waenhancer.theme.VoiceBackingPolicy.player(true, true,
                        findElapsedLabel(node, 0) != null, hasPlaybackAction(node, 0),
                        hasOtherAudioAction(node, 0), contained)) {
                    screen.audioBacking.clear(node, true);
                    break;
                }
            }
        }
        View resume = findById(footer, "voice_note_draft_stop_btn_v2");
        if (resume != null && visuallyShown(resume)) {
            int[] bounds = rectOf(footer, resume);
            if (screen.committedPane.contains(bounds[0], bounds[1], bounds[2], bounds[3]))
                screen.audioBacking.clear(resume, false); // cloned ripple, never a null background
        }
    }

    private static boolean hasPlaybackAction(View node, int depth) {
        if (depth > 6 || !node.isShown()) return false;
        String id = resourceName(node);
        if ((node instanceof ImageView || node.isClickable()) && (id.contains("play") || id.contains("pause"))) return true;
        if (node instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) node).getChildCount(); i++)
            if (hasPlaybackAction(((ViewGroup) node).getChildAt(i), depth + 1)) return true;
        return false;
    }

    private static boolean hasOtherAudioAction(View node, int depth) {
        if (depth > 6 || !node.isShown()) return false;
        String id = resourceName(node);
        if (id.equals("voice_note_draft_stop_btn_v2") || id.contains("send")
                || id.contains("delete") || id.contains("trash")) return true;
        if (node instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) node).getChildCount(); i++)
            if (hasOtherAudioAction(((ViewGroup) node).getChildAt(i), depth + 1)) return true;
        return false;
    }

    private void tintWaveform(Screen screen, ViewGroup footer, ViewGroup recorder) {
        View wave = resolveWaveform(footer, recorder);
        if (wave == null) return;
        if (NativeWaveformTint.apply(wave, screen.palette.color())) screen.tintedWaveforms.add(wave);
    }

    private static void clearVoiceBackground(Screen screen, View view) {
        screen.audioBacking.clear(view, true);
    }

    private static void restoreVoiceBackgrounds(Screen screen) {
        for (View view : new ArrayList<>(screen.voiceClearDrawables.keySet())) {
            if (view != null && view.getBackground() == screen.voiceClearDrawables.get(view)) {
                setBackgroundPreservingPadding(view, screen.voiceBackgrounds.get(view));
                if (GlassProbe.enabled()) GlassProbe.event("VOICE_BG_RESTORED", view,
                        "expected=" + GlassProbe.drawable(screen.voiceBackgrounds.get(view)));
            }
        }
        screen.voiceBackgrounds.clear();
        screen.voiceClearDrawables.clear();
        screen.voiceRecording = false;
        screen.voiceGeometryKey = null;
    }

    /** ViewGroups clip children by default even when a short recorder stub draws its larger
     * animation outside the footer. Change only the small ancestor chain and restore on exit. */
    private static void allowRecordingGlassOverflow(Screen screen, ViewGroup footer) {
        ViewGroup listHost = screen.listHost.get();
        View node = footer;
        for (int depth = 0; depth < 4 && node instanceof ViewGroup && node != listHost;
                depth++, node = parentView(node)) {
            ViewGroup group = (ViewGroup) node;
            ownClipFlags(screen, group, false);
        }
    }

    private static void restoreRecordingGlassClip(Screen screen) {
        releaseClipFlags(screen, false);
    }

    /** Keep native clip flags until neither the header nor the recording needs overflow. */
    private static void ownClipFlags(Screen screen, ViewGroup group, boolean header) {
        java.util.Set<ViewGroup> owners = header ? screen.headerClipOwners : screen.recordingClipOwners;
        if (owners.add(group) && !screen.nativeClipFlags.containsKey(group)) {
            screen.nativeClipFlags.put(group,
                    new boolean[]{group.getClipChildren(), group.getClipToPadding()});
        }
        if (group.getClipChildren()) group.setClipChildren(false);
        if (group.getClipToPadding()) group.setClipToPadding(false);
    }

    private static void releaseClipFlags(Screen screen, boolean header) {
        java.util.Set<ViewGroup> owners = header ? screen.headerClipOwners : screen.recordingClipOwners;
        java.util.Set<ViewGroup> other = header ? screen.recordingClipOwners : screen.headerClipOwners;
        for (ViewGroup group : new ArrayList<>(owners)) {
            owners.remove(group);
            if (other.contains(group)) continue;
            boolean[] nativeFlags = screen.nativeClipFlags.remove(group);
            if (nativeFlags == null) continue;
            group.setClipChildren(nativeFlags[0]);
            group.setClipToPadding(nativeFlags[1]);
        }
    }

    /** Keep quoted reply text readable over the translucent composer without losing hierarchy. */
    private void syncReplyContrast(Screen screen, ViewGroup footer) {
        View preview = findReplyPreview(footer);
        java.util.Set<View> activeFrames = new java.util.HashSet<>();
        if (preview != null && screen.composer != null && screen.composer.hasLiveRecording()) {
            for (String name : new String[]{"voice_note_draft_quoted_message_frame", "composer_quoted_message_frame"}) {
                View frame = findById(footer, name);
                if (frame == null || !visuallyShown(frame)) continue;
                int[] bounds = rectOf(footer, frame);
                if (!Rect.intersects(screen.committedPane, new Rect(bounds[0], bounds[1], bounds[2], bounds[3]))
                        || !(frame == preview || isAncestor(frame, preview) || isAncestor(preview, frame))) continue;
                activeFrames.add(frame);
                screen.replyFrames.clear(frame, name);
            }
        }
        screen.replyFrames.retain(activeFrames);
        if (screen.paletteQuote.get() != preview) {
            restoreReplyContrast(screen);
            screen.paletteQuote = new WeakReference<>(preview);
        }
        if (preview != null && screen.composer != null && screen.composer.hasLiveRecording())
            tintReplyChildren(screen, preview, 0);
    }

    private static boolean visuallyShown(View view) {
        if (!view.isShown()) return false;
        for (View node = view; node != null; node = parentView(node))
            if (node.getAlpha() <= 0f) return false;
        return true;
    }

    private static View findReplyPreview(ViewGroup footer) {
        View draft = findById(footer, "voice_note_draft_layout_v2");
        if (draft != null && visuallyShown(draft)) {
            ArrayList<View> previews = new ArrayList<>();
            collectReplyPreviews(draft, previews, 0);
            for (View preview : previews) if (visuallyShown(preview)) return preview;
        }
        String[] names = {"voice_note_draft_quoted_message_frame", "quoted_message_preview_container_v2", "quoted_message_preview_container",
                "composer_quoted_message_frame", "quoted_message_frame"};
        for (String name : names) {
            View candidate = findById(footer, name);
            if (candidate != null && visuallyShown(candidate)) return candidate;
        }
        return findSemanticReply(footer, 0);
    }

    private static View findSemanticReply(View view, int depth) {
        if (!(view instanceof ViewGroup) || depth > 7) return null;
        ViewGroup group = (ViewGroup) view;
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            if (!visuallyShown(child)) continue;
            String name = resourceName(child);
            if (name != null && (name.contains("quoted") || name.contains("reply_preview"))
                    && child instanceof ViewGroup && replyTextCount(child, 0) >= 2) return child;
            View nested = findSemanticReply(child, depth + 1);
            if (nested != null) return nested;
        }
        return null;
    }

    private static String resourceName(View view) {
        if (view == null || view.getId() == View.NO_ID) return "no-id";
        try { return view.getResources().getResourceEntryName(view.getId()); }
        catch (android.content.res.Resources.NotFoundException ignored) { return "unknown-id"; }
    }

    private static int replyTextCount(View view, int depth) {
        if (view instanceof TextView) return 1;
        if (!(view instanceof ViewGroup) || depth > 5) return 0;
        ViewGroup group = (ViewGroup) view;
        int count = 0;
        for (int i = 0; i < group.getChildCount(); i++) {
            count += replyTextCount(group.getChildAt(i), depth + 1);
            if (count >= 2) return count;
        }
        return count;
    }

    private static void tintReplyChildren(Screen screen, View view, int depth) {
        if (!view.isShown() || depth > 7 || "quoted_color".equals(resourceName(view))) return;
        if (view instanceof TextView) {
            TextView text = (TextView) view;
            applyText(screen, text, true);
            return;
        }
        if (view instanceof ImageView) {
            String id = resourceName(view);
            if (id.contains("close") || id.contains("dismiss") || id.contains("cancel"))
                applyIcon(screen, (ImageView) view, true);
            return; // Media/stickers/thumbnails retain native colour.
        }
        if (view instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) view).getChildCount(); i++)
            tintReplyChildren(screen, ((ViewGroup) view).getChildAt(i), depth + 1);
    }

    private static void applyText(Screen screen, TextView text, boolean reply) {
        WeakHashMap<TextView, ColorStateList> originals = reply ? screen.replyTextColors : screen.inputTextColors;
        WeakHashMap<TextView, ColorStateList> applied = reply ? screen.replyAppliedColors : screen.inputAppliedTextColors;
        ColorStateList current = text.getTextColors();
        if (!originals.containsKey(text) || current != applied.get(text)) originals.put(text, current);
        if (current != screen.paletteColors) text.setTextColor(screen.paletteColors);
        applied.put(text, screen.paletteColors);
    }
    private static void restoreTexts(WeakHashMap<TextView, ColorStateList> originals,
                                     WeakHashMap<TextView, ColorStateList> applied) {
        for (TextView view : new ArrayList<>(originals.keySet()))
            if (view != null && view.getTextColors() == applied.get(view)) view.setTextColor(originals.get(view));
        originals.clear(); applied.clear();
    }
    private static void restoreIcons(WeakHashMap<ImageView, ColorStateList> originals,
                                     WeakHashMap<ImageView, ColorStateList> applied) {
        for (ImageView icon : new ArrayList<>(originals.keySet()))
            if (icon != null && icon.getImageTintList() == applied.get(icon)) icon.setImageTintList(originals.get(icon));
        originals.clear(); applied.clear();
    }
    private static void restoreReplyContrast(Screen screen) {
        restoreTexts(screen.replyTextColors, screen.replyAppliedColors);
        restoreIcons(screen.replyIconTints, screen.replyAppliedTints);
    }

    /** Padding parks messages clear of the chrome; clipToPadding=false lets them scroll behind it. */
    private void syncListPadding(Screen screen) {
        AbsListView list = screen.list.get();
        if (list == null) return;
        boolean header = screen.headerOn && screen.holderBottomMargin != null;
        boolean footer = screen.footerOn && screen.listHostBottomMargin != null;
        if (!header && !footer) {
            restoreListPadding(screen);
            return;
        }
        if (screen.listPadding == null) {
            screen.listPadding = new int[]{list.getPaddingLeft(), list.getPaddingTop(),
                    list.getPaddingRight(), list.getPaddingBottom()};
            screen.listClipToPadding = list.getClipToPadding();
        }
        int gap = Math.round(CHROME_GAP_DP * list.getResources().getDisplayMetrics().density);
        ViewGroup holder = screen.holder.get();
        ViewGroup footerView = screen.footer.get();
        boolean fmx = screen.fmx.host.get() != null;
        int top = header && holder != null ? headerListPadding(screen, holder, list, gap, fmx) + screen.stripSpan
                : screen.listPadding[1];
        int bottom = footer && footerView != null
                ? (screen.floatedFooterHeight == null ? footerView.getHeight() : screen.floatedFooterHeight)
                        + Math.round(-footerView.getTranslationY()) + gap
                : screen.listPadding[3];
        if (list.getClipToPadding()) list.setClipToPadding(false);
        if (list.getPaddingTop() != top || list.getPaddingBottom() != bottom) {
            // The native FMX morph owns the viewport and edge detection.
            boolean pin = !fmx && restsAtEnd(list);
            list.setPadding(list.getPaddingLeft(), top, list.getPaddingRight(), bottom);
            if (pin) keepAtEnd(screen, list);
        }
        // The sticky date chip may be pinned at the list's edge-to-edge origin instead
        // of below the floating contact header. Record its actual owner before moving it.
        if (header && holder != null && GlassProbe.enabled())
            screen.dateProbe.snapshot(screen.root.get(), holder, screen.listHost.get(),
                    list, screen.fullscreenTopInset);
    }

    private static int headerListPadding(Screen screen, ViewGroup holder, AbsListView list, int gap, boolean fmx) {
        if (!fmx || searchBarOf(holder) != null)
            return Math.max(0, screenTop(holder) + holder.getHeight() - screenTop(list)) + gap;

        FmxHeader state = screen.fmx;
        if (state.paddedList.get() != list) {
            state.paddedList = new WeakReference<>(list);
            state.listReservation.reset();
        }
        View root = screen.root.get();
        int measured = Math.max(0, layoutTop(holder, root) + holder.getHeight() - layoutTop(list, root)) + gap;
        boolean laidOut = list.getWidth() > 0 && !list.isLayoutRequested() && !holder.isLayoutRequested();
        return state.listReservation.resolve(list.getWidth(), holder.getHeight(), screen.fullscreenTopInset,
                laidOut, measured, list.getPaddingTop());
    }

    private static int layoutTop(View view, View stop) {
        int top = 0;
        for (View node = view; node != null && node != stop; node = parentView(node))
            top += node.getTop();
        return top;
    }

    /** Puts the recorded padding back on the list it was recorded from and forgets the baseline. */
    private static void restoreListPadding(Screen screen) {
        AbsListView list = screen.list.get();
        if (list != null && screen.listPadding != null) {
            int[] p = screen.listPadding;
            list.setPadding(p[0], p[1], p[2], p[3]);
            if (screen.listClipToPadding != null) list.setClipToPadding(screen.listClipToPadding);
        }
        screen.listPadding = null;
        screen.listClipToPadding = null;
    }

    /** The last row is on screen and ends inside the content edge; an empty list never rests. */
    private static boolean restsAtEnd(AbsListView list) {
        int count = list.getCount();
        View last = list.getChildCount() > 0 ? list.getChildAt(list.getChildCount() - 1) : null;
        return count > 0 && last != null && list.getLastVisiblePosition() == count - 1
                && last.getBottom() <= list.getHeight() - list.getPaddingBottom() + 1;
    }

    /** One pre-draw after a padding change: pin the end again if nothing else moved the list. */
    private static void keepAtEnd(Screen screen, AbsListView list) {
        int first = list.getFirstVisiblePosition(), count = list.getCount();
        ViewTreeObserver observer = list.getViewTreeObserver();
        observer.addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            @Override public boolean onPreDraw() {
                ViewTreeObserver live = observer.isAlive() ? observer : list.getViewTreeObserver();
                live.removeOnPreDrawListener(this);
                if (screen.fmx.host.get() != null || !list.isAttachedToWindow() || list.getCount() != count
                        || list.getFirstVisiblePosition() != first || !list.canScrollVertically(1)) return true;
                list.setSelection(list.getCount() - 1);
                return false; // the frame with the last row under the pill is never shown
            }
        });
    }

    // ── Helpers ───────────────────────────────────────────────────────────────────

    private GlassPane newPane(Screen screen, ViewGroup parent, View source, List<View> underlay) {
        GlassPane pane = new GlassPane(parent.getContext());
        pane.setRequiresLiveContent(true);
        pane.setSource(source);
        pane.setUnderlay(underlay);
        Supplier<GlassSpec> material = () -> host.material(screen.root.get());
        pane.setSpec(material);
        pane.setSuspended(screen.suspended);
        // Decoration only; TalkBack must keep reading WhatsApp's own controls.
        pane.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return pane;
    }

    private static void place(GlassPane pane, int l, int t, int r, int b, float radius) {
        if (!(pane.getLayoutParams() instanceof FrameLayout.LayoutParams)) return;
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) pane.getLayoutParams();
        int w = Math.max(0, r - l), h = Math.max(0, b - t);
        pane.setCornerRadius(radius);
        if (lp.width == w && lp.height == h && lp.leftMargin == l && lp.topMargin == t) return;
        lp.width = w;
        lp.height = h;
        lp.leftMargin = l;
        lp.topMargin = t;
        lp.gravity = Gravity.TOP | Gravity.START;
        pane.setLayoutParams(lp);
    }

    private static void removePane(View pane) {
        if (pane instanceof WallpaperUnderlay) ((WallpaperUnderlay) pane).releaseProjection();
        if (pane != null && pane.getParent() instanceof ViewGroup) ((ViewGroup) pane.getParent()).removeView(pane);
    }

    /** WhatsApp's opaque fill would cover the pane; recorded so switching off restores it. */
    private static void clearBackground(Screen screen, View view) {
        ViewGroup footer = screen.footer.get();
        if (screen.footerOn && footer != null && (view == footer || isAncestor(footer, view))) {
            (screen.backingVoice ? screen.audioBacking : screen.inputBacking).clear(view, true);
            return;
        }
        Drawable current = view.getBackground();
        if (screen.clearDrawables.containsKey(view) && current == screen.clearDrawables.get(view)) return;
        if (current == null) return;
        Drawable original = current instanceof GlassMaterialDrawable
                ? ((GlassMaterialDrawable) current).original() : current;
        screen.clearedBackgrounds.put(view, original);
        ColorDrawable cleared = new ColorDrawable(Color.TRANSPARENT);
        screen.clearDrawables.put(view, cleared);
        setBackgroundPreservingPadding(view, cleared);
        if (GlassProbe.enabled()) GlassProbe.event("INPUT_BG_CLEARED", view,
                "saved=" + GlassProbe.drawable(screen.clearedBackgrounds.get(view)));
    }

    private static void setBackgroundPreservingPadding(View view, Drawable drawable) {
        int left = view.getPaddingLeft(), top = view.getPaddingTop();
        int right = view.getPaddingRight(), bottom = view.getPaddingBottom();
        view.setBackground(drawable);
        if (view.getPaddingLeft() != left || view.getPaddingTop() != top
                || view.getPaddingRight() != right || view.getPaddingBottom() != bottom)
            view.setPadding(left, top, right, bottom);
    }

    private static void clearBackingChain(Screen screen, ViewGroup footer, View node) {
        for (View view = node; view != null && view != footer; view = parentView(view)) {
            clearBackground(screen, view);
        }
    }

    /** Clear structural quote containers, preserving media, text and action backgrounds. */
    private static void clearReplyBacking(Screen screen, ViewGroup footer, View quote) {
        clearBackingChain(screen, footer, quote);
        clearQuoteContainers(screen, quote, 0);
    }

    /** Resolve only the immediate input branch and coincident empty structural siblings. */
    private static void clearInputWrappers(Screen screen, ViewGroup footer, View input) {
        for (View branch = input; branch != null && branch != footer; branch = parentView(branch)) {
            View parent = parentView(branch);
            if (!(parent instanceof ViewGroup)) break;
            ViewGroup group = (ViewGroup) parent;
            for (int i = 0; i < group.getChildCount(); i++) {
                View sibling = group.getChildAt(i);
                if (sibling == branch || sibling instanceof GlassPane || !visuallyShown(sibling)
                        || sibling.isClickable() || sibling.isFocusable()
                        || sibling instanceof TextView || sibling instanceof ImageView
                        || (sibling instanceof ViewGroup && ((ViewGroup) sibling).getChildCount() != 0)) continue;
                int[] a = rectOf(footer, input), b = rectOf(footer, sibling);
                if (java.util.Arrays.equals(a, b)) screen.inputBacking.clear(sibling, false);
            }
        }
    }

    private static void clearQuoteContainers(Screen screen, View node, int depth) {
        if (!(node instanceof ViewGroup) || depth > 8) return;
        String name = resourceName(node);
        View footer = screen.footer.get();
        View draft = footer == null ? null : findById(footer, "voice_note_draft_layout_v2");
        boolean voiceTextWrapper = draft != null && isAncestor(draft, node) && !node.isClickable()
                && replyTextCount(node, 0) >= 2
                && (node.getBackground() instanceof ColorDrawable
                    || node.getBackground() instanceof android.graphics.drawable.GradientDrawable);
        if (name.contains("quoted") || name.contains("reply_preview") || voiceTextWrapper)
            clearBackground(screen, node);
        ViewGroup group = (ViewGroup) node;
        for (int i = 0; i < group.getChildCount(); i++) clearQuoteContainers(screen, group.getChildAt(i), depth + 1);
    }

    /** Puts back fills and foregrounds cleared under {@code root}. */
    private static void restoreUnder(Screen screen, View root) {
        if (root == null) return;
        for (View view : new ArrayList<>(screen.clearedBackgrounds.keySet())) {
            if (view != null && (view == root || isAncestor(root, view))) {
                Drawable original = screen.clearedBackgrounds.remove(view);
                Drawable owned = screen.clearDrawables.remove(view);
                if (view.getBackground() == owned) setBackgroundPreservingPadding(view, original);
                if (GlassProbe.enabled()) GlassProbe.event("INPUT_BG_RESTORED", view,
                        "owner=" + GlassTrace.id(root));
            }
        }
        for (View view : new ArrayList<>(screen.clearedForegrounds.keySet())) {
            if (view != null && (view == root || isAncestor(root, view))) {
                view.setForeground(screen.clearedForegrounds.remove(view));
            }
        }
    }

    /**
     * What the panes record behind the chat rows: the same wallpaper the screen shows.
     *
     * <p>The floated header (and the lifted composer) extend past WhatsApp's own
     * {@code conversation_background} view, which only paints inside its bounds. On screen the
     * continuity layer ({@link Screen#band}, full window, same cover projection) fills the rest.
     * Recording only the native view left those areas to the opaque window substrate, black in
     * the dark theme, so the glass refracted black: a dark veil even at 0% tint. Record the
     * continuity layer whenever it is laid out; otherwise the native view, as before.</p>
     */
    private static List<View> wallpaperOf(Screen screen) {
        WallpaperUnderlay band = screen.band;
        View wallpaper = screen.wallpaper.get();
        if (band != null && wallpaper != null && band.isAttachedToWindow()
                && band.getWidth() > 0 && band.getHeight() > 0) {
            return Collections.singletonList(band);
        }
        return wallpaper == null ? Collections.emptyList() : Collections.singletonList(wallpaper);
    }

    /** {@link #rect} = {@code child}'s bounds in {@code parent}'s coordinates. */
    private boolean rectIn(ViewGroup parent, View child) {
        if (child != parent && !isAncestor(parent, child)) return false;
        int[] parentLocation = new int[2], childLocation = new int[2];
        parent.getLocationOnScreen(parentLocation);
        child.getLocationOnScreen(childLocation);
        rect.set(childLocation[0] - parentLocation[0], childLocation[1] - parentLocation[1],
                childLocation[0] - parentLocation[0] + child.getWidth(),
                childLocation[1] - parentLocation[1] + child.getHeight());
        return true;
    }

    /** GONE between a view and the footer is the composer removed; INVISIBLE is its animation. */
    private static boolean goneAbove(View view, View stop) {
        int hops = 0;
        for (View v = view; v != null && hops < 8; v = parentView(v), hops++) {
            if (v.getVisibility() == View.GONE) return true;
            if (v == stop) return false;
        }
        return false;
    }

    /**
     * The visible in-chat search bar: WhatsApp's named one, or the header child that holds a
     * visible text field on builds that renamed it. Null while the chat is not being searched.
     */
    private static View searchBarOf(ViewGroup holder) {
        View named = findById(holder, "search_view_toolbar");
        if (named != null && named.isShown() && named.getWidth() > 0) return named;
        View node = shownField(holder, 0);
        while (node != null && node.getParent() != holder) node = parentView(node);
        return node;
    }

    private static View shownField(View view, int depth) {
        if (depth > 8 || view instanceof GlassPane || view.getVisibility() != View.VISIBLE) return null;
        if (view instanceof android.widget.EditText)
            return view.isShown() && view.getWidth() > 0 && view.getHeight() > 0 ? view : null;
        if (!(view instanceof ViewGroup)) return null;
        ViewGroup group = (ViewGroup) view;
        for (int i = 0; i < group.getChildCount(); i++) {
            View found = shownField(group.getChildAt(i), depth + 1);
            if (found != null) return found;
        }
        return null;
    }

    /** Only the bar and the branch down to its text field; siblings keep their own fills. */
    private static void clearSearchFills(Screen screen, ViewGroup holder, View searchBar) {
        clearBackground(screen, searchBar);
        for (View view = shownField(searchBar, 0); view != null && view != holder; view = parentView(view))
            clearBackground(screen, view);
    }

    /** WhatsApp's opaque search bar may cover a toolbar it leaves visible; glass would show it. */
    private static void coverToolbar(Screen screen, ViewGroup holder, View searchBar) {
        View toolbar = toolbarOf(holder);
        if (toolbar == searchBar || toolbar == screen.searchCovered.get()) return;
        uncoverToolbar(screen);
        if (toolbar == null || !toolbar.isShown()) return;
        screen.searchCovered = new WeakReference<>(toolbar);
        screen.searchCoveredAlpha = toolbar.getAlpha();
        toolbar.setAlpha(0f);
    }

    private static void uncoverToolbar(Screen screen) {
        View toolbar = screen.searchCovered.get();
        if (toolbar == null) return;
        screen.searchCovered = new WeakReference<>(null);
        // A value WhatsApp has set since then wins.
        if (toolbar.getAlpha() == 0f) toolbar.setAlpha(screen.searchCoveredAlpha);
    }

    private static ViewGroup toolbarOf(ViewGroup holder) {
        for (int i = 0; i < holder.getChildCount(); i++) {
            View child = holder.getChildAt(i);
            if (child instanceof ViewGroup && !(child instanceof GlassPane)
                    && child.getClass().getName().contains("Toolbar")) return (ViewGroup) child;
        }
        return null;
    }

    /** The footer's sibling holding the message list; child 0 is a zero-height clipper. */
    private static ViewGroup listHost(ViewGroup parent) {
        for (int i = 0; i < parent.getChildCount(); i++) {
            View child = parent.getChildAt(i);
            if (child instanceof ViewGroup && child.getHeight() > 0 && containsList(child, 0)) {
                return (ViewGroup) child;
            }
        }
        return null;
    }

    private static boolean containsList(View view, int depth) {
        if (view instanceof AbsListView || view.getClass().getName().contains("ConversationListView")) return true;
        if (depth >= 3 || !(view instanceof ViewGroup)) return false;
        ViewGroup group = (ViewGroup) view;
        for (int i = 0; i < group.getChildCount(); i++) {
            if (containsList(group.getChildAt(i), depth + 1)) return true;
        }
        return false;
    }

    private static AbsListView firstList(ViewGroup root) {
        if (root instanceof AbsListView) return (AbsListView) root;
        for (int i = 0; i < root.getChildCount(); i++) {
            View child = root.getChildAt(i);
            if (child instanceof AbsListView) return (AbsListView) child;
            if (child instanceof ViewGroup) {
                AbsListView found = firstList((ViewGroup) child);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static ViewGroup find(View root, String name) {
        View view = findById(root, name);
        return view instanceof ViewGroup ? (ViewGroup) view : null;
    }

    /** Resolved once per name: this runs on every global layout of every window. */
    private static final java.util.Map<String, Integer> IDS = new java.util.HashMap<>();

    static View findById(View root, String name) {
        int id = idOf(root, name);
        return id == 0 ? null : root.findViewById(id);
    }

    private static int idOf(View root, String name) {
        Integer id = IDS.get(name);
        if (id == null) {
            id = root.getResources().getIdentifier(name, "id", root.getContext().getPackageName());
            IDS.put(name, id);
        }
        return id;
    }

    private static View parentView(View view) {
        ViewParent parent = view.getParent();
        return parent instanceof View ? (View) parent : null;
    }

    private static boolean isAncestor(View ancestor, View view) {
        for (View v = parentView(view); v != null; v = parentView(v)) if (v == ancestor) return true;
        return false;
    }
}
