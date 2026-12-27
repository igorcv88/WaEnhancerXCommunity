package com.waenhancer.xposed.utils;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.text.style.ReplacementSpan;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * Draws a monochrome glyph inline with text. Size and tint come from the text paint on every draw,
 * so the glyph follows later colour changes of its TextView (glass contrast, revocation colour).
 */
public final class TextGlyphSpan extends ReplacementSpan {
    /** Glyph height relative to the text size; slightly taller than the digits beside it. */
    public static final float HEIGHT_EM = 1.05f;
    private static final float GAP_EM = 0.35f;

    public final int kind;
    private final Drawable glyph;

    public TextGlyphSpan(int kind, @NonNull Drawable glyph) {
        this.kind = kind;
        this.glyph = glyph;
    }

    public static int glyphWidth(Drawable glyph, int height) {
        int w = glyph.getIntrinsicWidth(), h = glyph.getIntrinsicHeight();
        return w <= 0 || h <= 0 ? height : Math.round(height * (w / (float) h));
    }

    private static int glyphHeight(Paint paint) {
        return Math.max(1, Math.round(paint.getTextSize() * HEIGHT_EM));
    }

    private static int gap(Paint paint) {
        return Math.round(paint.getTextSize() * GAP_EM);
    }

    @Override
    public int getSize(@NonNull Paint paint, CharSequence text, int start, int end,
                       @Nullable Paint.FontMetricsInt fm) {
        // Keep the line height of the plain timestamp.
        if (fm != null) paint.getFontMetricsInt(fm);
        return gap(paint) + glyphWidth(glyph, glyphHeight(paint));
    }

    @Override
    public void draw(@NonNull Canvas canvas, CharSequence text, int start, int end, float x,
                     int top, int y, int bottom, @NonNull Paint paint) {
        int height = glyphHeight(paint);
        // Centre on the digits, which rise about 0.72em above the baseline.
        float glyphTop = y - paint.getTextSize() * 0.36f - height / 2f;
        glyph.setBounds(0, 0, glyphWidth(glyph, height), height);
        glyph.setTint(paint.getColor());
        int save = canvas.save();
        canvas.translate(x + gap(paint), glyphTop);
        glyph.draw(canvas);
        canvas.restoreToCount(save);
    }
}
