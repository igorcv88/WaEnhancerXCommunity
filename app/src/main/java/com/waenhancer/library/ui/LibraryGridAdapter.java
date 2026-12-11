package com.waenhancer.library.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.media.MediaMetadataRetriever;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.waenhancer.R;
import com.waenhancer.library.core.LibraryItem;
import com.waenhancer.library.core.MediaLibrary;
import com.waenhancer.library.core.ViewerPresentation;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Square thumbnail grid. Thumbnails are decoded from private files and never disk-cached.
 * Video cells show WhatsApp's bottom-left vector camera glyph and duration, with lazy cached
 * backfill for pre-existing videos that were imported before schema 5.
 */
public final class LibraryGridAdapter extends RecyclerView.Adapter<LibraryGridAdapter.Holder> {

    public interface Listener {
        void onOpen(int position);

        void onLongPress(int position);
    }

    private static final ExecutorService DURATION_WORKER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "waex-video-duration");
        t.setDaemon(true);
        return t;
    });
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final ConcurrentHashMap<String, Long> DURATION_CACHE = new ConcurrentHashMap<>();

    private final MediaLibrary library;
    private final Listener listener;
    private final List<LibraryItem> items = new ArrayList<>();

    public LibraryGridAdapter(MediaLibrary library, Listener listener) {
        this.library = library;
        this.listener = listener;
    }

    public void submit(List<LibraryItem> next) {
        items.clear();
        items.addAll(next);
        notifyDataSetChanged();
    }

    public List<LibraryItem> items() {
        return items;
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        FrameLayout cell = new FrameLayout(parent.getContext()) {
            @Override
            protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                super.onMeasure(widthMeasureSpec, widthMeasureSpec); // square cells
            }
        };
        cell.setLayoutParams(new RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        float density = parent.getResources().getDisplayMetrics().density;
        int pad = Math.max(1, Math.round(1 * density));
        cell.setPadding(pad, pad, pad, pad);
        ImageView image = new ImageView(parent.getContext());
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        image.setBackgroundColor(0xFF202020);
        cell.addView(image, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        VideoThumbFooter videoFooter = new VideoThumbFooter(parent.getContext());
        cell.addView(videoFooter, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                Math.round(28 * density), Gravity.BOTTOM));

        TextView state = new TextView(parent.getContext());
        state.setTextColor(Color.WHITE);
        state.setTextSize(11);
        state.setBackgroundColor(0xAA000000);
        state.setPadding(pad * 4, pad * 2, pad * 4, pad * 2);
        cell.addView(state, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.START));
        return new Holder(cell, image, videoFooter, state);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        LibraryItem item = items.get(position);
        holder.boundSha = item.sha256;
        if (item.isVideo() && item.isAvailable()) {
            holder.videoFooter.setVisibility(View.VISIBLE);
            long durationMs = item.durationMs > 0L ? item.durationMs
                    : DURATION_CACHE.getOrDefault(item.sha256, 0L);
            holder.videoFooter.setDuration(durationMs);
            if (durationMs <= 0L) {
                String sha = item.sha256;
                DURATION_WORKER.execute(() -> {
                    long probed = probeDuration(item);
                    if (probed <= 0L) return;
                    DURATION_CACHE.put(sha, probed);
                    try {
                        library.updateBlobDuration(sha, probed);
                    } catch (Exception ignored) {
                    }
                    MAIN.post(() -> {
                        if (sha.equals(holder.boundSha)) holder.videoFooter.setDuration(probed);
                    });
                });
            }
        } else {
            holder.videoFooter.setVisibility(View.GONE);
            holder.videoFooter.setDuration(0L);
        }

        if (!item.isAvailable()) {
            holder.state.setVisibility(View.VISIBLE);
            holder.state.setText(holder.itemView.getContext().getString(R.string.media_library_item_unavailable));
            Glide.with(holder.image).clear(holder.image);
            holder.image.setImageDrawable(null);
        } else {
            holder.state.setVisibility(View.GONE);
            try {
                File file = library.fileOf(item);
                Glide.with(holder.image).load(file)
                        .diskCacheStrategy(DiskCacheStrategy.NONE) // no decoded copies in the cache dir
                        .centerCrop()
                        .into(holder.image);
            } catch (java.io.IOException invalid) {
                holder.image.setImageDrawable(null);
            }
        }
        holder.itemView.setContentDescription(holder.itemView.getContext().getString(
                item.isVideo() ? R.string.media_library_video : R.string.media_library_photo));
        holder.itemView.setOnClickListener(v -> {
            int at = holder.getBindingAdapterPosition();
            if (at != RecyclerView.NO_POSITION) listener.onOpen(at);
        });
        holder.itemView.setOnLongClickListener(v -> {
            int at = holder.getBindingAdapterPosition();
            if (at != RecyclerView.NO_POSITION) listener.onLongPress(at);
            return true;
        });
    }

    private long probeDuration(LibraryItem item) {
        MediaMetadataRetriever retriever = new MediaMetadataRetriever();
        try {
            retriever.setDataSource(library.fileOf(item).getPath());
            String value = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
            return value != null ? Math.max(0L, Long.parseLong(value)) : 0L;
        } catch (Exception ignored) {
            return 0L;
        } finally {
            try {
                retriever.release();
            } catch (Exception ignored) {
            }
        }
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final ImageView image;
        final VideoThumbFooter videoFooter;
        final TextView state;
        String boundSha;

        Holder(View itemView, ImageView image, VideoThumbFooter videoFooter, TextView state) {
            super(itemView);
            this.image = image;
            this.videoFooter = videoFooter;
            this.state = state;
        }
    }

    /** Matches WhatsApp's native video thumbnail footer (gradient scrim + vector camera + duration). */
    private static final class VideoThumbFooter extends View {
        private final float density;
        private final Paint scrimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint iconPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF cameraBody = new RectF();
        private final Path cameraLens = new Path();
        private String durationText = "";

        VideoThumbFooter(Context context) {
            super(context);
            density = context.getResources().getDisplayMetrics().density;
            iconPaint.setColor(Color.WHITE);
            iconPaint.setStyle(Paint.Style.FILL);
            textPaint.setColor(Color.WHITE);
            textPaint.setTextSize(TypedValue.applyDimension(
                    TypedValue.COMPLEX_UNIT_SP, 11.5f, context.getResources().getDisplayMetrics()));
            textPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.NORMAL));
            textPaint.setShadowLayer(2f * density, 0f, 0.5f * density, 0x80000000);
        }

        void setDuration(long durationMs) {
            String next = ViewerPresentation.formatThumbDuration(durationMs);
            if (!next.equals(durationText)) {
                durationText = next;
                invalidate();
            }
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            if (h > 0) {
                scrimPaint.setShader(new LinearGradient(
                        0f, 0f, 0f, h, 0x00000000, 0x8A000000, Shader.TileMode.CLAMP));
            }
        }

        @Override
        protected void onDraw(@NonNull Canvas canvas) {
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;
            canvas.drawRect(0f, 0f, w, h, scrimPaint);

            float padStart = 6f * density;
            float padBottom = 5f * density;
            float bodyW = 10.5f * density;
            float bodyH = 8.5f * density;
            float lensW = 4f * density;
            float cy = h - padBottom - bodyH / 2f;

            cameraBody.set(padStart, cy - bodyH / 2f, padStart + bodyW, cy + bodyH / 2f);
            canvas.drawRoundRect(cameraBody, 1.8f * density, 1.8f * density, iconPaint);

            float lx = padStart + bodyW + 0.6f * density;
            cameraLens.reset();
            cameraLens.moveTo(lx, cy - bodyH * 0.22f);
            cameraLens.lineTo(lx + lensW, cy - bodyH * 0.44f);
            cameraLens.lineTo(lx + lensW, cy + bodyH * 0.44f);
            cameraLens.lineTo(lx, cy + bodyH * 0.22f);
            cameraLens.close();
            canvas.drawPath(cameraLens, iconPaint);

            if (!durationText.isEmpty()) {
                Paint.FontMetrics fm = textPaint.getFontMetrics();
                float baseline = cy - (fm.ascent + fm.descent) / 2f;
                canvas.drawText(durationText, lx + lensW + 5f * density, baseline, textPaint);
            }
        }
    }
}
