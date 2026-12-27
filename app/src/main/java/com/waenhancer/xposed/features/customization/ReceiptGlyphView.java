package com.waenhancer.xposed.features.customization;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.widget.TextView;

import com.waenhancer.R;
import com.waenhancer.xposed.utils.DesignUtils;
import com.waenhancer.xposed.utils.TextGlyphSpan;

/**
 * Eye glyph beside an incoming message's time: open and blue once the read receipt was released,
 * struck through in the timestamp's own colour while it is withheld.
 */
@SuppressLint("ViewConstructor")
final class ReceiptGlyphView extends View {
    private static final int SENT_ON_DARK = 0xFF53BDEB;
    private static final int SENT_ON_LIGHT = 0xFF027EB5;

    private final TextView date;
    private Drawable glyph;
    private boolean sent;

    ReceiptGlyphView(Context context, TextView date) {
        super(context);
        this.date = date;
    }

    void setSent(boolean value) {
        if (glyph != null && sent == value) return;
        sent = value;
        glyph = DesignUtils.getDrawable(value
                ? R.drawable.ic_meta_receipt_sent : R.drawable.ic_meta_receipt_held);
        requestLayout();
        invalidate();
    }

    /** The timestamp is light on dark bubbles and media, dark on light bubbles. */
    static int sentColor(int timestampColor) {
        double luma = 0.299 * Color.red(timestampColor) + 0.587 * Color.green(timestampColor)
                + 0.114 * Color.blue(timestampColor);
        return luma >= 128 ? SENT_ON_DARK : SENT_ON_LIGHT;
    }

    private int glyphHeight() {
        return Math.max(1, Math.round(date.getTextSize() * TextGlyphSpan.HEIGHT_EM));
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int height = glyphHeight();
        int width = glyph == null ? 0 : TextGlyphSpan.glyphWidth(glyph, height);
        setMeasuredDimension(resolveSize(width, widthSpec), resolveSize(height, heightSpec));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (glyph == null) return;
        int height = glyphHeight();
        int width = TextGlyphSpan.glyphWidth(glyph, height);
        // Read the colour here: glass contrast can recolour the timestamp after the row is bound.
        int color = date.getCurrentTextColor();
        glyph.setTint(sent ? sentColor(color) : color);
        glyph.setBounds(0, 0, width, height);
        int save = canvas.save();
        canvas.translate((getWidth() - width) / 2f, (getHeight() - height) / 2f);
        glyph.draw(canvas);
        canvas.restoreToCount(save);
    }
}
