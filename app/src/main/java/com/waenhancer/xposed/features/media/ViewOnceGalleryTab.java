package com.waenhancer.xposed.features.media;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Bundle;
import android.util.LruCache;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.CompoundButton;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.TextView;

import com.waenhancer.R;
import com.waenhancer.library.core.ChatJids;
import com.waenhancer.library.core.InlineBinder;
import com.waenhancer.library.core.ViewerPresentation;
import com.waenhancer.xposed.core.WppCore;
import com.waenhancer.xposed.utils.Utils;

import java.util.ArrayList;
import java.util.List;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedHelpers;

/**
 * Adds a "View once" chip to WhatsApp's per-contact media screen ("All media":
 * {@code com.whatsapp.gallery.ui.MediaGalleryActivity}, chips in {@code chip_layout}, content in
 * {@code media_hub_fragment_container}; observed on 2.26.38.74 with the Element Inspector).
 *
 * <p>The chip shows this contact's kept view-once photos and videos, separately from WhatsApp's
 * Photos/Videos lists, in a grid drawn over WhatsApp's content area. WhatsApp's own lists,
 * queries and database are not changed. Selecting any native chip hides the grid again. Every
 * step fails closed: an unidentifiable screen, contact or account leaves the screen native.</p>
 */
final class ViewOnceGalleryTab {
    private static final String ACTIVITY = "com.whatsapp.gallery.ui.MediaGalleryActivity";
    private static final String TAG_CHIP = "waex_view_once_chip";
    private static final String TAG_GRID = "waex_view_once_grid";
    private static final LruCache<String, Bitmap> THUMBS = new LruCache<String, Bitmap>(8 * 1024 * 1024) {
        @Override
        protected int sizeOf(String key, Bitmap value) {
            return value.getByteCount();
        }
    };
    /** Cached video durations (ms) keyed by thumbnail key, populated from catalog or lazy probe. */
    private static final LruCache<String, Long> DURATIONS = new LruCache<>(512);

    private ViewOnceGalleryTab() { }

    static void install() {
        XposedHelpers.findAndHookMethod(Activity.class, "onPostResume", new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                Activity activity = (Activity) param.thisObject;
                if (!ACTIVITY.equals(activity.getClass().getName())) return;
                View decor = activity.getWindow().getDecorView();
                STAGES.hit("activity_resumed");
                decor.post(() -> attach(activity, 0));
            }
        });
    }

    static final com.waenhancer.xposed.core.StageCounter STAGES =
            com.waenhancer.xposed.core.StageCounter.xposed("ViewOnceGalleryTab");

    private static void attach(Activity activity, int attempt) {
        try {
            if (activity.isFinishing()) return;
            View root = activity.getWindow().getDecorView();
            ViewGroup chips = find(root, "chip_layout");
            ViewGroup content = find(root, "media_hub_fragment_container");
            if (chips == null || content == null || chips.getChildCount() == 0) {
                // The media hub fills its chip row after the first frame: retry for a while
                // instead of leaving the screen without the tab after a single early look.
                if (GalleryAttach.retry(attempt)) {
                    root.postDelayed(() -> attach(activity, attempt + 1), GalleryAttach.RETRY_MS);
                } else {
                    STAGES.hit(chips == null ? "chips_missing" : content == null ? "content_missing" : "chips_empty");
                }
                return;
            }
            if (chips.findViewWithTag(TAG_CHIP) != null) return;
            String[] chat = chatJids(activity);
            String own = MediaLibraryHook.ownJid();
            if (chat == null) {
                STAGES.hit("chat_unknown");
                return;
            }
            if (own == null) {
                STAGES.hit("account_unknown");
                return;
            }
            Context context = activity;
            MediaLibraryHook.WORKER.execute(() -> {
                List<Entry> entries = load(context, own, chat[0], chat[1]);
                if (entries == null) {
                    STAGES.hit("list_failed");
                    return;
                }
                if (entries.isEmpty()) {
                    STAGES.hit("list_empty"); // no tab without items
                    return;
                }
                MediaLibraryHook.MAIN.post(() -> {
                    addChip(activity, chips, content, own, chat[0], chat[1], entries);
                    STAGES.hit("chip_added");
                });
            });
        } catch (Throwable failure) {
            STAGES.hit("attach_failed_" + failure.getClass().getSimpleName());
        }
    }

    /**
     * The contact of this media screen as {primary, alternative or null}: a JID in the intent,
     * else the open conversation. Both forms (LID and phone JID) of the same chat are passed, so
     * items kept under either form are listed.
     */
    private static String[] chatJids(Activity activity) {
        String user = null;
        String phone = null;
        try {
            var current = WppCore.getCurrentUserJid();
            if (current != null && !current.isNull()) {
                user = current.getUserRawString();
                phone = current.getPhoneRawString();
            }
        } catch (Throwable ignored) {
        }
        String fromIntent = null;
        try {
            Bundle extras = activity.getIntent() == null ? null : activity.getIntent().getExtras();
            if (extras != null) {
                List<Object> values = new ArrayList<>();
                for (String key : extras.keySet()) values.add(extras.get(key));
                fromIntent = ChatJids.first(values);
            }
        } catch (Throwable ignored) {
        }
        return GalleryAttach.pair(fromIntent, user, phone);
    }

    private static final class Entry {
        final InlineBinder.Ref ref;
        final InlineBinder.Answer answer;
        final boolean video;
        final long durationMs;

        Entry(InlineBinder.Ref ref, InlineBinder.Answer answer, boolean video, long durationMs) {
            this.ref = ref;
            this.answer = answer;
            this.video = video;
            this.durationMs = Math.max(0L, durationMs);
        }
    }

    private static List<Entry> load(Context context, String own, String chat, String alt) {
        Bundle extras = new Bundle();
        extras.putString("own_jid", own);
        extras.putString("chat_jid", chat);
        if (alt != null) extras.putString("chat_alt_jid", alt);
        extras.putBoolean("view_once", true);
        Bundle result;
        try {
            result = context.getContentResolver().call(MediaLibraryHook.PROVIDER, "list_chat", null, extras);
        } catch (Throwable failure) {
            return null;
        }
        if (result == null) return null;
        ArrayList<String> uuids = result.getStringArrayList("uuids");
        ArrayList<String> hashes = result.getStringArrayList("sha256");
        ArrayList<String> kinds = result.getStringArrayList("kinds");
        long[] durations = result.getLongArray("durations");
        if (uuids == null || hashes == null || kinds == null || uuids.size() != hashes.size()) return null;
        List<Entry> entries = new ArrayList<>();
        InlineBinder.Ref ref = new InlineBinder.Ref(context.getPackageName(), own, chat, alt, "tab", false);
        for (int i = 0; i < uuids.size(); i++) {
            long durationMs = durations != null && i < durations.length ? durations[i] : 0L;
            entries.add(new Entry(ref, new InlineBinder.Answer(uuids.get(i), hashes.get(i)),
                    "video".equals(kinds.get(i)), durationMs));
        }
        return entries;
    }

    private static void addChip(Activity activity, ViewGroup chips, ViewGroup content, String own, String chat,
                                String alt, List<Entry> entries) {
        if (activity.isFinishing() || chips.findViewWithTag(TAG_CHIP) != null) return;
        // Read the look from an unchecked native chip, and the selected look from a checked one.
        View template = null;
        View checkedTemplate = null;
        for (int i = chips.getChildCount() - 1; i >= 0; i--) {
            View child = chips.getChildAt(i);
            boolean isChecked = child instanceof CompoundButton && ((CompoundButton) child).isChecked();
            if (isChecked && checkedTemplate == null) checkedTemplate = child;
            if (!isChecked && template == null) template = child;
        }
        if (template == null) template = chips.getChildAt(chips.getChildCount() - 1);
        TextView chip = styledChip(activity, template, checkedTemplate);
        ViewGroup.LayoutParams params = template.getLayoutParams() instanceof ViewGroup.MarginLayoutParams
                ? new ViewGroup.MarginLayoutParams((ViewGroup.MarginLayoutParams) template.getLayoutParams())
                : new ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, template.getHeight());
        params.width = ViewGroup.LayoutParams.WRAP_CONTENT;
        if (template.getHeight() > 0) params.height = template.getHeight();

        GridView grid = new GridView(activity);
        grid.setTag(TAG_GRID);
        grid.setNumColumns(4);
        int gap = (int) (2 * activity.getResources().getDisplayMetrics().density);
        grid.setHorizontalSpacing(gap);
        grid.setVerticalSpacing(gap);
        grid.setBackgroundColor(resolveBackground(content));
        grid.setVisibility(View.GONE);
        grid.setAdapter(new Adapter(activity, entries));
        grid.setOnItemClickListener((parent, view, position, id) -> MediaLibraryHook.WORKER.execute(() -> {
            String title = null;
            try {
                title = WppCore.getContactName(new com.waenhancer.xposed.core.components.FMessageWpp.UserJid(chat));
            } catch (Throwable ignored) {
            }
            MediaLibraryHook.openGallery(activity, chat, alt, title, entries.get(position).answer.uuid);
        }));
        content.addView(grid, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        // A plain view, not a Chip: WDSChipGroup's checked-state logic never sees it, and its
        // own tap is consumed here.
        chip.setOnClickListener(v -> {
            boolean show = grid.getVisibility() != View.VISIBLE;
            grid.setVisibility(show ? View.VISIBLE : View.GONE);
            chip.setSelected(show);
        });
        // Any native chip hides our grid; the native chip still handles its own tap.
        for (int i = 0; i < chips.getChildCount(); i++) {
            chips.getChildAt(i).setOnTouchListener((v, event) -> {
                if (event.getActionMasked() == MotionEvent.ACTION_UP) {
                    grid.setVisibility(View.GONE);
                    chip.setSelected(false);
                }
                return false;
            });
        }
        chips.addView(chip, params);
    }

    /**
     * A chip that looks like WhatsApp's WDS chips. The native chips are Material {@code Chip}s: a
     * 48dp touch target with a smaller pill drawn inset by a {@code ChipDrawable} whose fill,
     * outline and text colours the view's text attributes do not report (copying them gave a
     * grey, oversized pill). One unchecked and, when present, one checked native chip are drawn
     * into bitmaps and read by {@link ChipLook}: pill box, fill, outline and its width, content
     * colour and content padding. The view keeps the native height and the pill is inset like the
     * native one. If a chip cannot be read, a neutral fallback (32dp pill) is used.
     */
    private static TextView styledChip(Activity activity, View normalTemplate, View checkedTemplate) {
        float density = activity.getResources().getDisplayMetrics().density;
        TextView chip = new TextView(activity);
        chip.setTag(TAG_CHIP);
        chip.setText(MediaLibraryHook.text(R.string.media_library_tab_view_once, "View once"));
        chip.setGravity(Gravity.CENTER_VERTICAL);
        chip.setSingleLine(true);
        chip.setIncludeFontPadding(false);
        if (normalTemplate instanceof TextView) {
            TextView native0 = (TextView) normalTemplate;
            chip.setTextSize(TypedValue.COMPLEX_UNIT_PX, native0.getTextSize());
            chip.setTypeface(Typeface.create(native0.getTypeface(), Typeface.BOLD));
        } else {
            chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            chip.setTypeface(Typeface.DEFAULT_BOLD);
        }
        int viewWidth = normalTemplate.getWidth();
        int viewHeight = normalTemplate.getHeight() > 0 ? normalTemplate.getHeight() : Math.round(48 * density);
        int minPill = Math.round(20 * density);
        ChipLook normal = look(normalTemplate, minPill);
        ChipLook checked = checkedTemplate == null ? null : look(checkedTemplate, minPill);

        int insetLeft, insetTop, insetRight, insetBottom, pillHeight;
        int fill, stroke, strokeWidth, content, padStart, padEnd;
        if (normal != null) {
            insetLeft = normal.left;
            insetTop = normal.top;
            insetRight = viewWidth - normal.right;
            insetBottom = viewHeight - normal.bottom;
            pillHeight = normal.height();
            fill = normal.fill;
            stroke = normal.stroke;
            strokeWidth = normal.strokeWidth;
            content = normal.content;
            padStart = normal.left + normal.contentStart;
            padEnd = insetRight + normal.contentEnd;
        } else {
            pillHeight = Math.min(viewHeight, Math.round(32 * density));
            insetLeft = insetRight = 0;
            insetTop = (viewHeight - pillHeight) / 2;
            insetBottom = viewHeight - pillHeight - insetTop;
            content = normalTemplate instanceof TextView
                    ? ((TextView) normalTemplate).getCurrentTextColor() | 0xFF000000 : Color.GRAY;
            fill = Color.TRANSPARENT;
            stroke = (content & 0x00FFFFFF) | 0x61000000;
            strokeWidth = Math.max(1, Math.round(density));
            padStart = padEnd = Math.round(12 * density);
        }
        int checkedFill = checked != null ? checked.fill : (content & 0x00FFFFFF) | 0x26000000;
        int checkedStroke = checked != null ? checked.stroke : stroke;
        int checkedStrokeWidth = checked != null ? checked.strokeWidth : strokeWidth;
        int checkedContent = checked != null ? checked.content : content;

        chip.setMinHeight(viewHeight);
        chip.setMinimumHeight(viewHeight);
        StateListDrawable pills = new StateListDrawable();
        pills.addState(new int[] { android.R.attr.state_selected },
                pill(checkedFill, checkedStroke, checkedStrokeWidth, pillHeight));
        pills.addState(new int[0], pill(fill, stroke, strokeWidth, pillHeight));
        chip.setBackground(new InsetDrawable(pills, insetLeft, insetTop, insetRight, insetBottom));
        ColorStateList colors = new ColorStateList(
                new int[][] { { android.R.attr.state_selected }, {} }, new int[] { checkedContent, content });
        chip.setTextColor(colors);

        int icon = Utils.getID("ic_viewonce", "drawable");
        int iconInset = 0;
        if (icon > 0) {
            try {
                Drawable drawable = activity.getDrawable(icon);
                if (drawable != null) {
                    drawable = drawable.mutate();
                    int size = Math.round(18 * density); // Material chip icon size
                    drawable.setBounds(0, 0, size, size);
                    iconInset = leadingInset(drawable, size);
                    chip.setCompoundDrawablesRelative(drawable, null, null, null);
                    chip.setCompoundDrawableTintList(colors);
                    chip.setCompoundDrawablePadding(Math.round(8 * density));
                }
            } catch (Throwable ignored) {
                // No icon on this build; the text chip still works.
            }
        }
        // The native first content pixel is the icon's visible edge; ours has its own margin.
        chip.setPaddingRelative(Math.max(0, padStart - iconInset), 0, Math.max(0, padEnd), 0);
        return chip;
    }

    private static ChipLook look(View template, int minPill) {
        if (template.getWidth() <= 0 || template.getHeight() <= 0) return null;
        try {
            Bitmap bitmap = Bitmap.createBitmap(template.getWidth(), template.getHeight(), Bitmap.Config.ARGB_8888);
            template.draw(new Canvas(bitmap));
            int[] pixels = new int[bitmap.getWidth() * bitmap.getHeight()];
            bitmap.getPixels(pixels, 0, bitmap.getWidth(), 0, 0, bitmap.getWidth(), bitmap.getHeight());
            bitmap.recycle();
            return ChipLook.read(pixels, template.getWidth(), template.getHeight(), minPill);
        } catch (Throwable failure) {
            return null;
        }
    }

    /** Transparent columns before the first visible pixel of an icon drawn at {@code size}. */
    private static int leadingInset(Drawable drawable, int size) {
        try {
            Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            drawable.draw(new Canvas(bitmap));
            for (int x = 0; x < size; x++) {
                for (int y = 0; y < size; y++) {
                    if (ChipLook.alpha(bitmap.getPixel(x, y)) > 16) {
                        bitmap.recycle();
                        return x;
                    }
                }
            }
            bitmap.recycle();
        } catch (Throwable ignored) {
        }
        return 0;
    }

    private static GradientDrawable pill(int fill, int stroke, int strokeWidth, int height) {
        GradientDrawable pill = new GradientDrawable();
        pill.setShape(GradientDrawable.RECTANGLE);
        pill.setCornerRadius(height / 2f);
        pill.setColor(fill);
        if (strokeWidth > 0) pill.setStroke(strokeWidth, stroke);
        return pill;
    }

    private static int resolveBackground(View content) {
        View probe = content;
        while (probe != null) {
            Drawable drawable = probe.getBackground();
            if (drawable instanceof android.graphics.drawable.ColorDrawable) {
                return ((android.graphics.drawable.ColorDrawable) drawable).getColor();
            }
            probe = probe.getParent() instanceof View ? (View) probe.getParent() : null;
        }
        return Color.BLACK;
    }

    private static ViewGroup find(View root, String idName) {
        int id = root.getResources().getIdentifier(idName, "id", root.getContext().getPackageName());
        if (id == 0) return null;
        View view = root.findViewById(id);
        return view instanceof ViewGroup ? (ViewGroup) view : null;
    }

    private static final class Adapter extends BaseAdapter {
        private final Activity activity;
        private final List<Entry> entries;

        Adapter(Activity activity, List<Entry> entries) {
            this.activity = activity;
            this.entries = entries;
        }

        @Override
        public int getCount() {
            return entries.size();
        }

        @Override
        public Object getItem(int position) {
            return entries.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            FrameLayout cell = convertView instanceof FrameLayout ? (FrameLayout) convertView : newCell(parent);
            ImageView image = (ImageView) cell.getChildAt(0);
            VideoMetaOverlay badge = (VideoMetaOverlay) cell.getChildAt(1);
            Entry entry = entries.get(position);
            String key = InlineBinder.thumbnailKey(entry.ref, entry.answer);
            cell.setTag(key);

            long knownDuration = entry.durationMs;
            if (entry.video && knownDuration <= 0L) {
                Long cachedDur = DURATIONS.get(key);
                if (cachedDur != null) knownDuration = cachedDur;
            }
            if (entry.video) {
                badge.setVisibility(View.VISIBLE);
                badge.setDuration(knownDuration);
            } else {
                badge.setVisibility(View.GONE);
                badge.setDuration(0L);
            }

            Bitmap cached = THUMBS.get(key);
            image.setImageBitmap(cached);
            boolean needDuration = entry.video && knownDuration <= 0L;
            if (cached == null || needDuration) {
                MediaLibraryHook.WORKER.execute(() -> {
                    long[] outDur = needDuration ? new long[1] : null;
                    Bitmap bitmap = MediaLibraryHook.thumbnail(activity, entry.ref, entry.answer, outDur);
                    if (bitmap != null) THUMBS.put(key, bitmap);
                    long probedDuration = outDur != null ? outDur[0] : 0L;
                    if (probedDuration > 0L) DURATIONS.put(key, probedDuration);
                    MediaLibraryHook.MAIN.post(() -> {
                        if (!key.equals(cell.getTag())) return; // recycled cells skip
                        if (bitmap != null) image.setImageBitmap(bitmap);
                        if (probedDuration > 0L) badge.setDuration(probedDuration);
                    });
                });
            }
            return cell;
        }

        private FrameLayout newCell(ViewGroup parent) {
            FrameLayout cell = new FrameLayout(parent.getContext()) {
                @Override
                protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                    super.onMeasure(widthMeasureSpec, widthMeasureSpec);
                }
            };
            ImageView image = new ImageView(parent.getContext());
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            image.setBackgroundColor(0xFF202020);
            cell.addView(image, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));
            VideoMetaOverlay badge = new VideoMetaOverlay(parent.getContext());
            int barHeight = Math.round(28 * parent.getResources().getDisplayMetrics().density);
            cell.addView(badge, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    barHeight, Gravity.BOTTOM));
            return cell;
        }
    }

    /**
     * WhatsApp-native video thumbnail footer: bottom gradient scrim + crisp white vector video
     * camera glyph + formatted duration ({@code 0:05}, {@code 1:32}, {@code 1:02:15}).
     */
    private static final class VideoMetaOverlay extends View {
        private final float density;
        private final android.graphics.Paint scrimPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Paint iconPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Paint textPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.RectF cameraBody = new android.graphics.RectF();
        private final android.graphics.Path cameraLens = new android.graphics.Path();
        private String durationText = "";

        VideoMetaOverlay(Context context) {
            super(context);
            density = context.getResources().getDisplayMetrics().density;
            iconPaint.setColor(Color.WHITE);
            iconPaint.setStyle(android.graphics.Paint.Style.FILL);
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
                scrimPaint.setShader(new android.graphics.LinearGradient(
                        0f, 0f, 0f, h, 0x00000000, 0x8A000000, android.graphics.Shader.TileMode.CLAMP));
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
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

            // Rounded camera body
            cameraBody.set(padStart, cy - bodyH / 2f, padStart + bodyW, cy + bodyH / 2f);
            canvas.drawRoundRect(cameraBody, 1.8f * density, 1.8f * density, iconPaint);
            // Trapezoid lens on the right of the body
            float lx = padStart + bodyW + 0.6f * density;
            cameraLens.reset();
            cameraLens.moveTo(lx, cy - bodyH * 0.22f);
            cameraLens.lineTo(lx + lensW, cy - bodyH * 0.44f);
            cameraLens.lineTo(lx + lensW, cy + bodyH * 0.44f);
            cameraLens.lineTo(lx, cy + bodyH * 0.22f);
            cameraLens.close();
            canvas.drawPath(cameraLens, iconPaint);

            if (!durationText.isEmpty()) {
                android.graphics.Paint.FontMetrics fm = textPaint.getFontMetrics();
                float baseline = cy - (fm.ascent + fm.descent) / 2f;
                float textX = lx + lensW + 5f * density;
                canvas.drawText(durationText, textX, baseline, textPaint);
            }
        }
    }
}
