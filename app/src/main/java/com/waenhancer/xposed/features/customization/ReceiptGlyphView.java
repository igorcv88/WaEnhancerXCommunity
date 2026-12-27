package com.waenhancer.xposed.features.customization;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.widget.TextView;

import com.waenhancer.R;
import com.waenhancer.xposed.utils.DesignUtils;
import com.waenhancer.xposed.utils.TextGlyphSpan;

/**
 * Eye glyph beside an incoming message's time: open once the read receipt was released,
 * struck through while it is withheld. Both use the timestamp's own colour.
 */
@SuppressLint("ViewConstructor")
final class ReceiptGlyphView extends View {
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
        glyph.setTint(date.getCurrentTextColor());
        glyph.setBounds(0, 0, width, height);
        int save = canvas.save();
        canvas.translate((getWidth() - width) / 2f, (getHeight() - height) / 2f);
        glyph.draw(canvas);
        canvas.restoreToCount(save);
    }
}
