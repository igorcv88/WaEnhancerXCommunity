package com.waenhancer.xposed.features.media;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.util.TypedValue;

import com.waenhancer.R;
import com.waenhancer.xposed.features.general.DeviceSourceText;
import com.waenhancer.xposed.utils.DesignUtils;
import com.waenhancer.xposed.utils.TextGlyphSpan;
import com.waenhancer.xposed.utils.Utils;

/**
 * Footer of a view-once bubble, in the order of a normal message: time, sending device, then the
 * delivery ticks (own message) or the read-receipt eye (received message).
 */
final class ViewOnceMetaLine {
    final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    /** Spoken form of the line, for the substitute view's content description. */
    final String description;
    private final String time;
    private final Drawable[] glyphs = new Drawable[3];

    /**
     * @param receiptSent {@code null} when the message has no receipt record or the indicator is off
     */
    ViewOnceMetaLine(Context context, String time, int deviceKind, Boolean receiptSent, Drawable ticks) {
        this.time = time == null ? "" : time;
        paint.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 11f,
                context.getResources().getDisplayMetrics()));
        StringBuilder spoken = new StringBuilder(this.time);
        if (deviceKind != DeviceSourceText.UNKNOWN) {
            boolean phone = deviceKind == DeviceSourceText.PRIMARY;
            glyphs[0] = DesignUtils.getDrawable(phone ? R.drawable.ic_meta_phone : R.drawable.ic_meta_linked_device);
            append(spoken, phone
                    ? MediaLibraryHook.text(R.string.message_sent_via_phone, "This message was sent via Phone")
                    : MediaLibraryHook.text(R.string.message_sent_via_linked_device,
                            "This message was sent via a Linked Device (Desktop/Phone)"));
        }
        if (receiptSent != null) {
            glyphs[1] = DesignUtils.getDrawable(receiptSent
                    ? R.drawable.ic_meta_receipt_sent : R.drawable.ic_meta_receipt_held);
            append(spoken, receiptSent
                    ? MediaLibraryHook.text(R.string.receipt_glyph_sent, "Read receipt sent")
                    : MediaLibraryHook.text(R.string.receipt_glyph_held, "Read receipt not sent"));
        }
        glyphs[2] = ticks;
        description = spoken.toString();
    }

    private static void append(StringBuilder text, String part) {
        if (text.length() > 0) text.append(", ");
        text.append(part);
    }

    boolean isEmpty() {
        return time.isEmpty() && glyphs[0] == null && glyphs[1] == null && glyphs[2] == null;
    }

    int height() {
        Paint.FontMetrics fm = paint.getFontMetrics();
        return Math.max(Math.round(fm.descent - fm.ascent), glyphs[2] == null ? 0 : ticksSize());
    }

    private static int ticksSize() {
        return Utils.dipToPixels(15);
    }

    private int glyphHeight() {
        return Math.max(1, Math.round(paint.getTextSize() * TextGlyphSpan.HEIGHT_EM));
    }

    /** Draws the line against the end edge of a {@code width}-wide view, above {@code bottom}. */
    void draw(Canvas canvas, int width, float bottom, float padEnd, boolean rtl) {
        Paint.FontMetrics fm = paint.getFontMetrics();
        float baseline = bottom - fm.descent;
        float centre = baseline + (fm.ascent + fm.descent) / 2f;
        float gap = Utils.dipToPixels(4);
        // From the end edge inwards: ticks, eye, device, time.
        float used = padEnd;
        used = drawGlyph(canvas, glyphs[2], false, width, used, gap, centre, rtl);
        used = drawGlyph(canvas, glyphs[1], true, width, used, gap, centre, rtl);
        used = drawGlyph(canvas, glyphs[0], true, width, used, gap, centre, rtl);
        if (!time.isEmpty()) {
            float textWidth = paint.measureText(time);
            canvas.drawText(time, rtl ? used : width - used - textWidth, baseline, paint);
        }
    }

    private float drawGlyph(Canvas canvas, Drawable glyph, boolean tinted, int width, float used, float gap,
                            float centre, boolean rtl) {
        if (glyph == null) return used;
        int height = tinted ? glyphHeight() : ticksSize();
        int glyphWidth = tinted ? TextGlyphSpan.glyphWidth(glyph, height) : height;
        // WhatsApp's own ticks keep their state colour (grey or blue).
        if (tinted) glyph.setTint(paint.getColor());
        int left = Math.round(rtl ? used : width - used - glyphWidth);
        int top = Math.round(centre - height / 2f);
        glyph.setBounds(left, top, left + glyphWidth, top + height);
        glyph.draw(canvas);
        return used + glyphWidth + gap;
    }
}
