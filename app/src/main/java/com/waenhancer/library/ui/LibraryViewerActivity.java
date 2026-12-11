package com.waenhancer.library.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.RectF;
import android.graphics.SurfaceTexture;
import android.graphics.Typeface;
import android.graphics.drawable.ClipDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.text.TextUtils;
import android.text.method.ScrollingMovementMethod;
import android.util.TypedValue;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.waenhancer.R;
import com.waenhancer.library.android.GalleryExportHelper;
import com.waenhancer.library.android.MediaLibraryRuntime;
import com.waenhancer.library.core.LibraryItem;
import com.waenhancer.library.core.MediaLibrary;
import com.waenhancer.library.core.ViewerPresentation;
import com.waenhancer.provider.MediaLibraryProvider;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Full-screen WhatsApp-style media viewer for private library photos and videos.
 *
 * <ul>
 *   <li>Photos: matrix-based pinch/double-tap zoom, pan while zoomed, horizontal swipe at 1x.</li>
 *   <li>Videos: full-viewport aspect-fit {@link TextureView} + {@link MediaPlayer} streaming from
 *   the module's private provider descriptor (never creating public copies), with centered
 *   play/pause/replay button, WhatsApp-green interactive scrubber, elapsed/total timestamps, and
 *   playback speed control ({@code 1.0x}).</li>
 *   <li>Controls: translucent top bar (back, sender name, original date/time, collection counter,
 *   authorized Save to gallery, overflow menu) and bottom caption/scrubber scrim that toggle
 *   together with system bars on single tap without resizing the media.</li>
 * </ul>
 */
public final class LibraryViewerActivity extends AppCompatActivity {
    public static final String EXTRA_IDS = "ids";
    public static final String EXTRA_INDEX = "index";
    public static final String EXTRA_CHAT_TITLE = "chat_title";

    private static final String STATE_POSITION_MS = "position_ms";
    private static final String STATE_SPEED = "speed";
    private static final int WHATSAPP_GREEN = 0xFF25D366;
    private static final long AUTO_HIDE_DELAY_MS = 3_000L;
    private static final long CHROME_ANIM_MS = 200L;
    private static final long PROGRESS_TICK_MS = 100L;

    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());

    private MediaLibrary library;
    private ArrayList<String> ids;
    private int index;
    @Nullable private String chatTitle;
    @Nullable private LibraryItem currentItem;

    private FrameLayout root;
    private FrameLayout stage;
    private LinearLayout topBar;
    private TextView senderTitleView;
    private TextView metaSubtitleView;
    private ImageButton saveButton;
    private ImageButton moreButton;
    private ImageButton centerPlayButton;
    private LinearLayout bottomOverlay;
    private TextView captionView;
    private LinearLayout videoBar;
    private TextView elapsedTimeView;
    private SeekBar seekBar;
    private TextView totalTimeView;
    private TextView speedButton;

    private boolean chromeVisible = true;
    private boolean exiting;
    private int topBarBasePadTop;
    private int bottomBasePadBottom;

    // Video player state
    @Nullable private AspectFitTextureView videoSurfaceView;
    @Nullable private MediaPlayer mediaPlayer;
    @Nullable private Surface videoSurface;
    @Nullable private AudioManager audioManager;
    @Nullable private AudioFocusRequest audioFocusRequest;
    private boolean hasAudioFocus;
    private boolean playerPrepared;
    private boolean videoCompleted;
    private boolean userSeeking;
    private int videoDurationMs;
    private int pendingSeekMs;
    private float playbackSpeed = 1.0f;
    private long playGeneration;

    private final AudioManager.OnAudioFocusChangeListener audioFocusListener = this::onAudioFocusChanged;

    private void onAudioFocusChanged(int focusChange) {
        MediaPlayer mp = mediaPlayer;
        if (mp == null || !playerPrepared) return;
        try {
            switch (focusChange) {
                case AudioManager.AUDIOFOCUS_LOSS:
                case AudioManager.AUDIOFOCUS_LOSS_TRANSIENT:
                    if (mp.isPlaying()) {
                        mp.pause();
                        main.removeCallbacks(progressTicker);
                        main.removeCallbacks(autoHideControls);
                        updatePlayButtonIcon();
                        setChromeVisible(true, true);
                    }
                    if (focusChange == AudioManager.AUDIOFOCUS_LOSS) {
                        abandonAudioFocus();
                    }
                    break;
                case AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK:
                    mp.setVolume(0.2f, 0.2f);
                    break;
                case AudioManager.AUDIOFOCUS_GAIN:
                    mp.setVolume(1.0f, 1.0f);
                    break;
                default:
                    break;
            }
        } catch (IllegalStateException ignored) {
        }
    }

    private final Runnable progressTicker = new Runnable() {
        @Override
        public void run() {
            MediaPlayer mp = mediaPlayer;
            if (mp == null || !playerPrepared) return;
            try {
                if (!userSeeking && mp.isPlaying()) {
                    int pos = Math.max(0, mp.getCurrentPosition());
                    if (videoDurationMs > 0) {
                        seekBar.setProgress(Math.min(pos, videoDurationMs));
                    }
                    elapsedTimeView.setText(ViewerPresentation.formatPlayerTime(pos));
                }
                if (mp.isPlaying()) {
                    main.postDelayed(this, PROGRESS_TICK_MS);
                }
            } catch (IllegalStateException ignored) {
            }
        }
    };

    private final Runnable autoHideControls = () -> {
        if (chromeVisible && !userSeeking && isVideoPlaying()) {
            setChromeVisible(false, true);
        }
    };

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);

        ids = getIntent().getStringArrayListExtra(EXTRA_IDS);
        chatTitle = getIntent().getStringExtra(EXTRA_CHAT_TITLE);
        if (savedInstanceState != null) {
            index = savedInstanceState.getInt(EXTRA_INDEX, 0);
            pendingSeekMs = savedInstanceState.getInt(STATE_POSITION_MS, 0);
            playbackSpeed = savedInstanceState.getFloat(STATE_SPEED, 1.0f);
        } else {
            index = getIntent().getIntExtra(EXTRA_INDEX, 0);
        }

        try {
            library = MediaLibraryRuntime.get(this);
        } catch (Exception failure) {
            finish();
            return;
        }
        if (ids == null || ids.isEmpty()) {
            finish();
            return;
        }
        index = Math.max(0, Math.min(index, ids.size() - 1));

        buildUi();
        setContentView(root);
        applyWindowInsets();
        show();
        runEnterAnimation();
    }

    private void buildUi() {
        float density = getResources().getDisplayMetrics().density;
        int dp4 = Math.round(4 * density);
        int dp8 = Math.round(8 * density);
        int dp12 = Math.round(12 * density);
        int dp16 = Math.round(16 * density);
        int dp48 = Math.round(48 * density);
        int dp64 = Math.round(64 * density);

        root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);

        stage = new FrameLayout(this);
        stage.setBackgroundColor(Color.BLACK);
        root.addView(stage, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Centered play/pause/replay button for videos
        centerPlayButton = new ImageButton(this);
        GradientDrawable playCircle = new GradientDrawable();
        playCircle.setShape(GradientDrawable.OVAL);
        playCircle.setColor(0x7A000000);
        centerPlayButton.setBackground(playCircle);
        centerPlayButton.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        centerPlayButton.setPadding(dp16, dp16, dp16, dp16);
        centerPlayButton.setImageResource(R.drawable.ic_viewer_play);
        centerPlayButton.setContentDescription(getString(R.string.media_library_play));
        centerPlayButton.setVisibility(View.GONE);
        centerPlayButton.setOnClickListener(v -> togglePlayPause());
        root.addView(centerPlayButton, new FrameLayout.LayoutParams(dp64, dp64, Gravity.CENTER));

        // Top translucent bar
        topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable topScrim = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM, new int[] { 0xCC0B141A, 0x990B141A, 0x00000000 });
        topBar.setBackground(topScrim);
        topBarBasePadTop = dp8;
        topBar.setPadding(dp4, topBarBasePadTop, dp4, dp12);

        ImageButton backButton = makeIconButton(R.drawable.ic_viewer_back, getString(android.R.string.cancel));
        backButton.setOnClickListener(v -> finishWithTransition());
        topBar.addView(backButton, new LinearLayout.LayoutParams(dp48, dp48));

        LinearLayout titleBox = new LinearLayout(this);
        titleBox.setOrientation(LinearLayout.VERTICAL);
        titleBox.setPadding(dp4, 0, dp8, 0);

        senderTitleView = new TextView(this);
        senderTitleView.setTextColor(Color.WHITE);
        senderTitleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        senderTitleView.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        senderTitleView.setSingleLine(true);
        senderTitleView.setEllipsize(TextUtils.TruncateAt.END);
        titleBox.addView(senderTitleView);

        metaSubtitleView = new TextView(this);
        metaSubtitleView.setTextColor(0xFFB8C5CC);
        metaSubtitleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        metaSubtitleView.setSingleLine(true);
        metaSubtitleView.setEllipsize(TextUtils.TruncateAt.END);
        titleBox.addView(metaSubtitleView);

        topBar.addView(titleBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        saveButton = makeIconButton(R.drawable.ic_viewer_save, getString(R.string.media_library_save_to_gallery));
        saveButton.setOnClickListener(v -> exportCurrentItem());
        topBar.addView(saveButton, new LinearLayout.LayoutParams(dp48, dp48));

        moreButton = makeIconButton(R.drawable.ic_viewer_more, getString(R.string.media_library_more_options));
        moreButton.setOnClickListener(this::showOverflowMenu);
        topBar.addView(moreButton, new LinearLayout.LayoutParams(dp48, dp48));

        root.addView(topBar, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP));

        // Bottom overlay (caption + video scrubber)
        bottomOverlay = new LinearLayout(this);
        bottomOverlay.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bottomScrim = new GradientDrawable(
                GradientDrawable.Orientation.BOTTOM_TOP, new int[] { 0xCC000000, 0x88000000, 0x00000000 });
        bottomOverlay.setBackground(bottomScrim);
        bottomBasePadBottom = dp12;
        bottomOverlay.setPadding(0, dp16, 0, bottomBasePadBottom);

        captionView = new TextView(this);
        captionView.setTextColor(Color.WHITE);
        captionView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        captionView.setLineSpacing(Math.round(2 * density), 1.0f);
        captionView.setMaxLines(6);
        captionView.setVerticalScrollBarEnabled(true);
        captionView.setMovementMethod(new ScrollingMovementMethod());
        captionView.setPadding(dp16, dp4, dp16, dp8);
        captionView.setVisibility(View.GONE);
        bottomOverlay.addView(captionView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        videoBar = new LinearLayout(this);
        videoBar.setOrientation(LinearLayout.HORIZONTAL);
        videoBar.setGravity(Gravity.CENTER_VERTICAL);
        videoBar.setPadding(dp12, dp4, dp12, dp4);
        videoBar.setVisibility(View.GONE);

        elapsedTimeView = makeTimeLabel(density);
        elapsedTimeView.setText(ViewerPresentation.formatPlayerTime(0L));
        videoBar.addView(elapsedTimeView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        seekBar = buildScrubber(density);
        LinearLayout.LayoutParams seekParams = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        seekParams.setMarginStart(dp8);
        seekParams.setMarginEnd(dp8);
        videoBar.addView(seekBar, seekParams);

        totalTimeView = makeTimeLabel(density);
        totalTimeView.setText(ViewerPresentation.formatPlayerTime(0L));
        videoBar.addView(totalTimeView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        speedButton = new TextView(this);
        speedButton.setTextColor(Color.WHITE);
        speedButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        speedButton.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        speedButton.setGravity(Gravity.CENTER);
        speedButton.setMinWidth(Math.round(46 * density));
        speedButton.setMinimumHeight(Math.round(36 * density));
        speedButton.setPadding(dp8, dp4, dp4, dp4);
        speedButton.setContentDescription(getString(R.string.media_library_playback_speed));
        speedButton.setText(ViewerPresentation.formatSpeed(playbackSpeed));
        speedButton.setOnClickListener(v -> cyclePlaybackSpeed());
        LinearLayout.LayoutParams speedParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        speedParams.setMarginStart(dp8);
        videoBar.addView(speedButton, speedParams);

        bottomOverlay.addView(videoBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        root.addView(bottomOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM));
    }

    private ImageButton makeIconButton(int drawableRes, String contentDescription) {
        ImageButton button = new ImageButton(this);
        TypedValue ripple = new TypedValue();
        if (getTheme().resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, ripple, true)) {
            button.setBackgroundResource(ripple.resourceId);
        } else {
            button.setBackgroundColor(Color.TRANSPARENT);
        }
        button.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        button.setImageResource(drawableRes);
        button.setContentDescription(contentDescription);
        return button;
    }

    private TextView makeTimeLabel(float density) {
        TextView tv = new TextView(this);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        tv.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.NORMAL));
        tv.setFontFeatureSettings("tnum");
        tv.setMinWidth(Math.round(38 * density));
        tv.setGravity(Gravity.CENTER);
        return tv;
    }

    private SeekBar buildScrubber(float density) {
        SeekBar bar = new SeekBar(this);
        bar.setMax(1000);
        bar.setProgress(0);
        bar.setSplitTrack(false);

        int trackH = Math.max(1, Math.round(2 * density));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0x80FFFFFF);
        bg.setCornerRadius(trackH / 2f);
        bg.setSize(-1, trackH);

        GradientDrawable fill = new GradientDrawable();
        fill.setColor(WHATSAPP_GREEN);
        fill.setCornerRadius(trackH / 2f);
        fill.setSize(-1, trackH);

        LayerDrawable progressDrawable = new LayerDrawable(new Drawable[] {
                bg,
                new ClipDrawable(fill, Gravity.START, ClipDrawable.HORIZONTAL)
        });
        progressDrawable.setId(0, android.R.id.background);
        progressDrawable.setId(1, android.R.id.progress);
        // Intrinsic size alone does not limit the bounds assigned by SeekBar.
        for (int layer = 0; layer < progressDrawable.getNumberOfLayers(); layer++) {
            progressDrawable.setLayerHeight(layer, trackH);
            progressDrawable.setLayerGravity(layer, Gravity.FILL_HORIZONTAL | Gravity.CENTER_VERTICAL);
        }
        bar.setProgressDrawable(progressDrawable);

        int thumbSize = Math.round(9 * density);
        GradientDrawable thumb = new GradientDrawable();
        thumb.setShape(GradientDrawable.OVAL);
        thumb.setColor(WHATSAPP_GREEN);
        thumb.setSize(thumbSize, thumbSize);
        bar.setThumb(thumb);
        bar.setThumbOffset(thumbSize / 2);

        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                if (fromUser) {
                    elapsedTimeView.setText(ViewerPresentation.formatPlayerTime(progress));
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar sb) {
                userSeeking = true;
                main.removeCallbacks(autoHideControls);
            }

            @Override
            public void onStopTrackingTouch(SeekBar sb) {
                userSeeking = false;
                int targetMs = sb.getProgress();
                MediaPlayer mp = mediaPlayer;
                if (mp != null && playerPrepared) {
                    try {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            mp.seekTo(targetMs, MediaPlayer.SEEK_CLOSEST);
                        } else {
                            mp.seekTo(targetMs);
                        }
                        if (videoCompleted && targetMs < videoDurationMs) {
                            videoCompleted = false;
                            updatePlayButtonIcon();
                        }
                    } catch (IllegalStateException ignored) {
                    }
                }
                scheduleAutoHideIfPlaying();
            }
        });
        return bar;
    }

    private void applyWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            topBar.setPadding(
                    topBar.getPaddingLeft(),
                    topBarBasePadTop + bars.top,
                    topBar.getPaddingRight(),
                    topBar.getPaddingBottom());
            bottomOverlay.setPadding(
                    bars.left,
                    bottomOverlay.getPaddingTop(),
                    bars.right,
                    bottomBasePadBottom + bars.bottom);
            return insets;
        });
    }

    private void runEnterAnimation() {
        if (!ValueAnimator.areAnimatorsEnabled()) return;
        root.setAlpha(0f);
        stage.setScaleX(0.94f);
        stage.setScaleY(0.94f);
        root.animate().alpha(1f).setDuration(180L).setInterpolator(new DecelerateInterpolator()).start();
        stage.animate().scaleX(1f).scaleY(1f).setDuration(180L).setInterpolator(new DecelerateInterpolator()).start();
    }

    private void finishWithTransition() {
        if (exiting) return;
        exiting = true;
        releasePlayer();
        if (!ValueAnimator.areAnimatorsEnabled()) {
            finish();
            overridePendingTransition(0, 0);
            return;
        }
        root.animate().alpha(0f).setDuration(140L).start();
        stage.animate().scaleX(0.94f).scaleY(0.94f).setDuration(140L).withEndAction(() -> {
            finish();
            overridePendingTransition(0, 0);
        }).start();
    }

    @Override
    public void onBackPressed() {
        finishWithTransition();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(EXTRA_INDEX, index);
        outState.putFloat(STATE_SPEED, playbackSpeed);
        MediaPlayer mp = mediaPlayer;
        if (mp != null && playerPrepared) {
            try {
                outState.putInt(STATE_POSITION_MS, Math.max(0, mp.getCurrentPosition()));
            } catch (IllegalStateException ignored) {
            }
        }
    }

    private void step(int delta) {
        int next = index + delta;
        if (next < 0 || next >= ids.size()) return;
        index = next;
        pendingSeekMs = 0;
        playbackSpeed = 1.0f;
        speedButton.setText(ViewerPresentation.formatSpeed(playbackSpeed));
        show();
    }

    private void show() {
        releasePlayer();
        stage.removeAllViews();
        videoSurfaceView = null;
        currentItem = library.get(ids.get(index));

        if (currentItem == null || !currentItem.isAvailable()) {
            senderTitleView.setText(R.string.media_library_title);
            metaSubtitleView.setText(R.string.media_library_item_unavailable);
            saveButton.setVisibility(View.GONE);
            moreButton.setVisibility(View.GONE);
            centerPlayButton.setVisibility(View.GONE);
            videoBar.setVisibility(View.GONE);
            captionView.setVisibility(View.GONE);
            updateBottomOverlayVisibility();
            return;
        }

        // Top bar metadata
        String sender = ViewerPresentation.senderLabel(
                currentItem.fromMe, chatTitle, currentItem.senderJid,
                currentItem.chatJid, currentItem.chatAltJid, getString(R.string.media_library_you));
        senderTitleView.setText(sender.isEmpty() ? getString(R.string.media_library_title) : sender);

        StringBuilder subtitle = new StringBuilder();
        if (currentItem.messageTimestamp > 0L) {
            subtitle.append(DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                    .format(new Date(normalizeMillis(currentItem.messageTimestamp))));
        }
        if (ids.size() > 1) {
            if (subtitle.length() > 0) subtitle.append(" · ");
            subtitle.append(index + 1).append('/').append(ids.size());
        }
        metaSubtitleView.setText(subtitle);
        metaSubtitleView.setVisibility(subtitle.length() > 0 ? View.VISIBLE : View.GONE);

        saveButton.setVisibility(GalleryExportHelper.canExport(currentItem) ? View.VISIBLE : View.GONE);
        moreButton.setVisibility(View.VISIBLE);

        // Caption
        if (currentItem.caption != null && !currentItem.caption.isEmpty()) {
            captionView.setText(currentItem.caption);
            captionView.scrollTo(0, 0);
            captionView.setVisibility(View.VISIBLE);
        } else {
            captionView.setText("");
            captionView.setVisibility(View.GONE);
        }

        if (currentItem.isVideo()) {
            showVideo(currentItem);
        } else {
            showPhoto(currentItem);
        }
        updateBottomOverlayVisibility();
        setChromeVisible(true, false);
    }

    private void showPhoto(LibraryItem item) {
        stage.setOnTouchListener(null);
        centerPlayButton.setVisibility(View.GONE);
        videoBar.setVisibility(View.GONE);

        ZoomImageView image = new ZoomImageView(this);
        stage.addView(image, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        try {
            Glide.with(this).load(library.fileOf(item)).diskCacheStrategy(DiskCacheStrategy.NONE)
                    .into(new com.bumptech.glide.request.target.CustomViewTarget<ImageView, Drawable>(image) {
                        @Override
                        public void onResourceReady(@NonNull Drawable resource,
                                                    @Nullable com.bumptech.glide.request.transition.Transition<? super Drawable> transition) {
                            ((ZoomImageView) view).setDrawable(resource);
                        }

                        @Override
                        protected void onResourceCleared(@Nullable Drawable placeholder) {
                            view.setImageDrawable(null);
                        }

                        @Override
                        public void onLoadFailed(@Nullable Drawable errorDrawable) {
                            metaSubtitleView.setText(R.string.media_library_item_unavailable);
                        }
                    });
        } catch (java.io.IOException invalid) {
            metaSubtitleView.setText(R.string.media_library_item_unavailable);
        }
    }

    private void showVideo(LibraryItem item) {
        videoCompleted = false;
        playerPrepared = false;
        videoDurationMs = (int) Math.min(Integer.MAX_VALUE, Math.max(0L, item.durationMs));
        seekBar.setMax(Math.max(1, videoDurationMs));
        seekBar.setProgress(0);
        elapsedTimeView.setText(ViewerPresentation.formatPlayerTime(0L));
        totalTimeView.setText(ViewerPresentation.formatPlayerTime(videoDurationMs));
        speedButton.setText(ViewerPresentation.formatSpeed(playbackSpeed));
        videoBar.setVisibility(View.VISIBLE);
        centerPlayButton.setVisibility(View.VISIBLE);
        updatePlayButtonIcon();

        AspectFitTextureView textureView = new AspectFitTextureView(this);
        videoSurfaceView = textureView;
        stage.addView(textureView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER));
        attachVideoGestures(stage);

        long gen = ++playGeneration;
        textureView.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
            @Override
            public void onSurfaceTextureAvailable(@NonNull SurfaceTexture surfaceTexture, int width, int height) {
                if (gen != playGeneration) return;
                startMediaPlayer(item, new Surface(surfaceTexture), gen);
            }

            @Override
            public void onSurfaceTextureSizeChanged(@NonNull SurfaceTexture surface, int width, int height) {
            }

            @Override
            public boolean onSurfaceTextureDestroyed(@NonNull SurfaceTexture surface) {
                if (gen == playGeneration) releasePlayer();
                return true;
            }

            @Override
            public void onSurfaceTextureUpdated(@NonNull SurfaceTexture surface) {
            }
        });
    }

    private void startMediaPlayer(LibraryItem item, Surface surface, long gen) {
        releasePlayer();
        videoSurface = surface;
        MediaPlayer mp = new MediaPlayer();
        mediaPlayer = mp;
        mp.setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                .build());
        mp.setSurface(surface);

        mp.setOnVideoSizeChangedListener((player, width, height) -> {
            if (gen != playGeneration || videoSurfaceView == null) return;
            videoSurfaceView.setVideoSize(width, height);
        });

        mp.setOnPreparedListener(player -> {
            if (gen != playGeneration || mediaPlayer != player) return;
            playerPrepared = true;
            videoDurationMs = Math.max(0, player.getDuration());
            seekBar.setMax(Math.max(1, videoDurationMs));
            totalTimeView.setText(ViewerPresentation.formatPlayerTime(videoDurationMs));
            if (item.durationMs <= 0L && videoDurationMs > 0) {
                long dur = videoDurationMs;
                String sha = item.sha256;
                worker.execute(() -> {
                    try {
                        library.updateBlobDuration(sha, dur);
                    } catch (Exception ignored) {
                    }
                });
            }
            applySpeedToPlayer(player, playbackSpeed);
            if (pendingSeekMs > 0 && pendingSeekMs < videoDurationMs) {
                player.seekTo(pendingSeekMs);
                seekBar.setProgress(pendingSeekMs);
                elapsedTimeView.setText(ViewerPresentation.formatPlayerTime(pendingSeekMs));
                pendingSeekMs = 0;
            }
            if (requestAudioFocus()) {
                player.setVolume(1.0f, 1.0f);
                player.start();
                main.removeCallbacks(progressTicker);
                main.post(progressTicker);
                scheduleAutoHideIfPlaying();
            }
            updatePlayButtonIcon();
        });

        mp.setOnCompletionListener(player -> {
            if (gen != playGeneration || mediaPlayer != player) return;
            videoCompleted = true;
            main.removeCallbacks(progressTicker);
            main.removeCallbacks(autoHideControls);
            abandonAudioFocus();
            if (videoDurationMs > 0) {
                seekBar.setProgress(videoDurationMs);
                elapsedTimeView.setText(ViewerPresentation.formatPlayerTime(videoDurationMs));
            }
            updatePlayButtonIcon();
            setChromeVisible(true, true);
        });

        mp.setOnErrorListener((player, what, extra) -> {
            if (gen != playGeneration) return true;
            Toast.makeText(this, R.string.media_library_cannot_play, Toast.LENGTH_LONG).show();
            releasePlayer();
            return true;
        });

        try (ParcelFileDescriptor pfd = getContentResolver().openFileDescriptor(
                MediaLibraryProvider.itemUri(item.uuid), "r")) {
            if (pfd == null) throw new java.io.IOException("Descriptor unavailable");
            mp.setDataSource(pfd.getFileDescriptor());
            mp.prepareAsync();
        } catch (Exception failure) {
            Toast.makeText(this, R.string.media_library_cannot_play, Toast.LENGTH_LONG).show();
            releasePlayer();
        }
    }

    private void applySpeedToPlayer(MediaPlayer mp, float speed) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                mp.setPlaybackParams(mp.getPlaybackParams().setSpeed(speed));
            }
        } catch (Exception ignored) {
        }
    }

    private void cyclePlaybackSpeed() {
        playbackSpeed = ViewerPresentation.nextPlaybackSpeed(playbackSpeed);
        speedButton.setText(ViewerPresentation.formatSpeed(playbackSpeed));
        MediaPlayer mp = mediaPlayer;
        if (mp != null && playerPrepared) {
            boolean wasPlaying = isVideoPlaying();
            applySpeedToPlayer(mp, playbackSpeed);
            if (!wasPlaying && isVideoPlaying()) {
                try {
                    mp.pause();
                } catch (IllegalStateException ignored) {
                }
            }
        }
        scheduleAutoHideIfPlaying();
    }

    private void togglePlayPause() {
        MediaPlayer mp = mediaPlayer;
        if (mp == null || !playerPrepared) return;
        try {
            if (videoCompleted) {
                videoCompleted = false;
                mp.seekTo(0);
                seekBar.setProgress(0);
                elapsedTimeView.setText(ViewerPresentation.formatPlayerTime(0L));
                applySpeedToPlayer(mp, playbackSpeed);
                if (requestAudioFocus()) {
                    mp.setVolume(1.0f, 1.0f);
                    mp.start();
                    main.removeCallbacks(progressTicker);
                    main.post(progressTicker);
                    scheduleAutoHideIfPlaying();
                }
            } else if (mp.isPlaying()) {
                mp.pause();
                main.removeCallbacks(progressTicker);
                main.removeCallbacks(autoHideControls);
                abandonAudioFocus();
            } else {
                applySpeedToPlayer(mp, playbackSpeed);
                if (requestAudioFocus()) {
                    mp.setVolume(1.0f, 1.0f);
                    mp.start();
                    main.removeCallbacks(progressTicker);
                    main.post(progressTicker);
                    scheduleAutoHideIfPlaying();
                }
            }
            updatePlayButtonIcon();
        } catch (IllegalStateException ignored) {
        }
    }

    private boolean requestAudioFocus() {
        if (hasAudioFocus) return true;
        AudioManager am = audioManager != null ? audioManager
                : (audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE));
        if (am == null) return true;
        int result;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            AudioAttributes attrs = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                    .build();
            audioFocusRequest = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(attrs)
                    .setOnAudioFocusChangeListener(audioFocusListener, main)
                    .build();
            result = am.requestAudioFocus(audioFocusRequest);
        } else {
            //noinspection deprecation
            result = am.requestAudioFocus(audioFocusListener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);
        }
        hasAudioFocus = result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
        return hasAudioFocus;
    }

    private void abandonAudioFocus() {
        if (!hasAudioFocus) return;
        hasAudioFocus = false;
        AudioManager am = audioManager;
        if (am == null) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (audioFocusRequest != null) {
                am.abandonAudioFocusRequest(audioFocusRequest);
                audioFocusRequest = null;
            }
        } else {
            //noinspection deprecation
            am.abandonAudioFocus(audioFocusListener);
        }
    }

    private boolean isVideoPlaying() {
        MediaPlayer mp = mediaPlayer;
        if (mp == null || !playerPrepared) return false;
        try {
            return mp.isPlaying();
        } catch (IllegalStateException ignored) {
            return false;
        }
    }

    private void updatePlayButtonIcon() {
        if (videoCompleted) {
            centerPlayButton.setImageResource(R.drawable.ic_viewer_replay);
            centerPlayButton.setContentDescription(getString(R.string.media_library_replay));
        } else if (isVideoPlaying()) {
            centerPlayButton.setImageResource(R.drawable.ic_viewer_pause);
            centerPlayButton.setContentDescription(getString(R.string.media_library_pause));
        } else {
            centerPlayButton.setImageResource(R.drawable.ic_viewer_play);
            centerPlayButton.setContentDescription(getString(R.string.media_library_play));
        }
    }

    private void releasePlayer() {
        main.removeCallbacks(progressTicker);
        main.removeCallbacks(autoHideControls);
        abandonAudioFocus();
        playerPrepared = false;
        MediaPlayer mp = mediaPlayer;
        mediaPlayer = null;
        if (mp != null) {
            try {
                if (mp.isPlaying()) mp.stop();
            } catch (IllegalStateException ignored) {
            }
            try {
                mp.release();
            } catch (Exception ignored) {
            }
        }
        Surface s = videoSurface;
        videoSurface = null;
        if (s != null) {
            try {
                s.release();
            } catch (Exception ignored) {
            }
        }
    }

    private void attachVideoGestures(View target) {
        GestureDetector detector = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onSingleTapConfirmed(@NonNull MotionEvent e) {
                toggleChrome();
                return true;
            }

            @Override
            public boolean onFling(@Nullable MotionEvent e1, @NonNull MotionEvent e2, float vx, float vy) {
                if (Math.abs(vx) > Math.abs(vy) * 1.5f && Math.abs(vx) > 800) {
                    step(vx < 0 ? 1 : -1);
                    return true;
                }
                return false;
            }
        });
        target.setOnTouchListener((v, event) -> {
            if (event.getActionMasked() == MotionEvent.ACTION_UP) v.performClick();
            detector.onTouchEvent(event);
            return true;
        });
    }

    private void toggleChrome() {
        setChromeVisible(!chromeVisible, true);
    }

    private void scheduleAutoHideIfPlaying() {
        main.removeCallbacks(autoHideControls);
        if (chromeVisible && !userSeeking && isVideoPlaying()) {
            main.postDelayed(autoHideControls, AUTO_HIDE_DELAY_MS);
        }
    }

    private void updateBottomOverlayVisibility() {
        boolean hasBottomContent = captionView.getVisibility() == View.VISIBLE || videoBar.getVisibility() == View.VISIBLE;
        bottomOverlay.setVisibility(hasBottomContent && chromeVisible ? View.VISIBLE : View.GONE);
    }

    private void setChromeVisible(boolean visible, boolean animate) {
        chromeVisible = visible;
        main.removeCallbacks(autoHideControls);

        WindowInsetsControllerCompat insets = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        insets.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        if (visible) {
            insets.show(WindowInsetsCompat.Type.systemBars());
        } else {
            insets.hide(WindowInsetsCompat.Type.systemBars());
        }

        boolean isVideo = currentItem != null && currentItem.isVideo();
        boolean hasBottom = captionView.getVisibility() == View.VISIBLE || videoBar.getVisibility() == View.VISIBLE;
        long duration = animate && ValueAnimator.areAnimatorsEnabled() ? CHROME_ANIM_MS : 0L;

        animateChromeView(topBar, visible, duration, -Math.round(8 * getResources().getDisplayMetrics().density));
        if (hasBottom) {
            animateChromeView(bottomOverlay, visible, duration, Math.round(8 * getResources().getDisplayMetrics().density));
        } else {
            bottomOverlay.setVisibility(View.GONE);
        }
        if (isVideo) {
            animateChromeView(centerPlayButton, visible, duration, 0);
        } else {
            centerPlayButton.setVisibility(View.GONE);
        }

        if (visible) scheduleAutoHideIfPlaying();
    }

    private static void animateChromeView(View view, boolean show, long durationMs, float hiddenTranslationY) {
        view.animate().cancel();
        if (durationMs <= 0L) {
            view.setAlpha(show ? 1f : 0f);
            view.setTranslationY(show ? 0f : hiddenTranslationY);
            view.setVisibility(show ? View.VISIBLE : View.GONE);
            return;
        }
        if (show) {
            if (view.getVisibility() != View.VISIBLE) {
                view.setAlpha(0f);
                view.setTranslationY(hiddenTranslationY);
                view.setVisibility(View.VISIBLE);
            }
            view.animate().alpha(1f).translationY(0f).setDuration(durationMs).withEndAction(null).start();
        } else if (view.getVisibility() == View.VISIBLE) {
            view.animate().alpha(0f).translationY(hiddenTranslationY).setDuration(durationMs)
                    .withEndAction(() -> view.setVisibility(View.GONE)).start();
        }
    }

    private void exportCurrentItem() {
        LibraryItem item = currentItem;
        if (!GalleryExportHelper.canExport(item)) return;
        worker.execute(() -> {
            String album = null;
            try {
                album = GalleryExportHelper.export(this, library, item);
            } catch (Exception ignored) {
            }
            String savedAlbum = album;
            main.post(() -> {
                if (isFinishing()) return;
                Toast.makeText(this, savedAlbum != null
                        ? getString(R.string.media_library_saved_to_gallery, savedAlbum)
                        : getString(R.string.media_library_action_failed), Toast.LENGTH_LONG).show();
            });
        });
    }

    private void showOverflowMenu(View anchor) {
        LibraryItem item = currentItem;
        if (item == null) return;
        PopupMenu popup = new PopupMenu(this, anchor, Gravity.END);
        if (!item.isTrashed()) {
            popup.getMenu().add(0, 1, 0, R.string.media_library_move_to_trash);
        } else {
            popup.getMenu().add(0, 2, 0, R.string.media_library_restore);
        }
        popup.setOnMenuItemClickListener(menuItem -> {
            int id = menuItem.getItemId();
            if (id == 1) {
                worker.execute(() -> {
                    boolean ok;
                    try {
                        ok = library.trash(item.uuid);
                    } catch (Exception failure) {
                        ok = false;
                    }
                    boolean done = ok;
                    main.post(() -> {
                        Toast.makeText(this, done ? R.string.media_library_moved_to_trash
                                : R.string.media_library_action_failed, Toast.LENGTH_SHORT).show();
                        if (done) finishWithTransition();
                    });
                });
                return true;
            } else if (id == 2) {
                worker.execute(() -> {
                    boolean ok;
                    try {
                        ok = library.restoreFromTrash(item.uuid);
                    } catch (Exception failure) {
                        ok = false;
                    }
                    boolean done = ok;
                    main.post(() -> {
                        Toast.makeText(this, done ? R.string.media_library_restored
                                : R.string.media_library_action_failed, Toast.LENGTH_SHORT).show();
                        if (done) show();
                    });
                });
                return true;
            }
            return false;
        });
        popup.show();
    }

    /** WhatsApp stores message times in milliseconds; older rows may be seconds. */
    static long normalizeMillis(long timestamp) {
        return timestamp < 100_000_000_000L ? timestamp * 1000L : timestamp;
    }

    @Override
    protected void onPause() {
        MediaPlayer mp = mediaPlayer;
        if (mp != null && playerPrepared) {
            try {
                if (mp.isPlaying()) {
                    pendingSeekMs = Math.max(0, mp.getCurrentPosition());
                    mp.pause();
                    updatePlayButtonIcon();
                }
            } catch (IllegalStateException ignored) {
            }
        }
        main.removeCallbacks(progressTicker);
        main.removeCallbacks(autoHideControls);
        abandonAudioFocus();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        releasePlayer();
        worker.shutdown();
        super.onDestroy();
    }

    /**
     * Full-viewport aspect-fit {@link TextureView}: scales both low-resolution and high-resolution
     * videos proportionally to fill the available screen without cropping or distortion.
     */
    private static final class AspectFitTextureView extends TextureView {
        private int videoWidth;
        private int videoHeight;

        AspectFitTextureView(Context context) {
            super(context);
        }

        void setVideoSize(int width, int height) {
            if (width <= 0 || height <= 0) return;
            if (width == videoWidth && height == videoHeight) return;
            videoWidth = width;
            videoHeight = height;
            requestLayout();
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int viewW = MeasureSpec.getSize(widthMeasureSpec);
            int viewH = MeasureSpec.getSize(heightMeasureSpec);
            int[] fitted = ViewerPresentation.fitSize(videoWidth, videoHeight, viewW, viewH);
            if (fitted != null) {
                setMeasuredDimension(fitted[0], fitted[1]);
            } else {
                setMeasuredDimension(viewW, viewH);
            }
        }
    }

    /** Matrix-based zoom: single-tap immersive toggle, pinch, double tap, pan while zoomed, fling at 1x. */
    private final class ZoomImageView extends ImageView {
        private final Matrix matrix = new Matrix();
        private float baseScale = 1f;
        private float zoom = 1f;
        private final ScaleGestureDetector scaler;
        private final GestureDetector gestures;

        ZoomImageView(Context context) {
            super(context);
            setScaleType(ScaleType.MATRIX);
            scaler = new ScaleGestureDetector(context, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                @Override
                public boolean onScale(@NonNull ScaleGestureDetector detector) {
                    float factor = detector.getScaleFactor();
                    float next = Math.max(1f, Math.min(6f, zoom * factor));
                    factor = next / zoom;
                    zoom = next;
                    matrix.postScale(factor, factor, detector.getFocusX(), detector.getFocusY());
                    clamp();
                    return true;
                }
            });
            gestures = new GestureDetector(context, new GestureDetector.SimpleOnGestureListener() {
                @Override
                public boolean onSingleTapConfirmed(@NonNull MotionEvent e) {
                    toggleChrome();
                    return true;
                }

                @Override
                public boolean onDoubleTap(@NonNull MotionEvent e) {
                    if (zoom > 1.01f) {
                        fit();
                    } else {
                        zoom = 2.5f;
                        matrix.postScale(2.5f, 2.5f, e.getX(), e.getY());
                        clamp();
                    }
                    return true;
                }

                @Override
                public boolean onScroll(@Nullable MotionEvent e1, @NonNull MotionEvent e2, float dx, float dy) {
                    if (zoom <= 1.01f) return false;
                    matrix.postTranslate(-dx, -dy);
                    clamp();
                    return true;
                }

                @Override
                public boolean onFling(@Nullable MotionEvent e1, @NonNull MotionEvent e2, float vx, float vy) {
                    if (zoom <= 1.01f && Math.abs(vx) > Math.abs(vy) * 1.5f && Math.abs(vx) > 800) {
                        step(vx < 0 ? 1 : -1);
                        return true;
                    }
                    return false;
                }
            });
        }

        void setDrawable(Drawable drawable) {
            setImageDrawable(drawable);
            post(this::fit);
        }

        private void fit() {
            Drawable d = getDrawable();
            if (d == null || getWidth() == 0 || d.getIntrinsicWidth() <= 0) return;
            baseScale = Math.min(getWidth() / (float) d.getIntrinsicWidth(), getHeight() / (float) d.getIntrinsicHeight());
            zoom = 1f;
            matrix.reset();
            matrix.postScale(baseScale, baseScale);
            matrix.postTranslate((getWidth() - d.getIntrinsicWidth() * baseScale) / 2f,
                    (getHeight() - d.getIntrinsicHeight() * baseScale) / 2f);
            setImageMatrix(matrix);
        }

        private void clamp() {
            Drawable d = getDrawable();
            if (d == null) return;
            RectF bounds = new RectF(0, 0, d.getIntrinsicWidth(), d.getIntrinsicHeight());
            matrix.mapRect(bounds);
            float dx = 0;
            float dy = 0;
            if (bounds.width() <= getWidth()) dx = (getWidth() - bounds.width()) / 2f - bounds.left;
            else if (bounds.left > 0) dx = -bounds.left;
            else if (bounds.right < getWidth()) dx = getWidth() - bounds.right;
            if (bounds.height() <= getHeight()) dy = (getHeight() - bounds.height()) / 2f - bounds.top;
            else if (bounds.top > 0) dy = -bounds.top;
            else if (bounds.bottom < getHeight()) dy = getHeight() - bounds.bottom;
            matrix.postTranslate(dx, dy);
            setImageMatrix(matrix);
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            fit();
        }

        @Override
        public boolean performClick() {
            return super.performClick();
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            boolean handled = scaler.onTouchEvent(event);
            handled |= gestures.onTouchEvent(event);
            return handled || super.onTouchEvent(event) || true;
        }
    }
}
