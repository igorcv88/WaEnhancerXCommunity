package com.waenhancer.xposed.features.customization;

import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import com.waenhancer.theme.FmxHeaderPresentation;
import com.waenhancer.theme.FmxHeaderPresentation.Padding;

import java.lang.ref.WeakReference;

import static com.waenhancer.xposed.features.customization.ConversationGlassPanes.findById;

/** Owns stable layout changes to the native FMX content for one bound header. */
final class FmxHeaderLayout {
    private final SizeOwner photoSize = new SizeOwner(), wrapperSize = new SizeOwner();
    private final PaddingOwner infoPadding = new PaddingOwner(), buttonsPadding = new PaddingOwner();
    private final PaddingOwner backPadding = new PaddingOwner();

    void apply(View card, View upper, View toolbar, View back, int upperStart, float density) {
        Padding nativeBack = backPadding.bind(back);
        // ImageView centers its icon within the content box. Preserve the button's hit area.
        backPadding.apply(nativeBack.start() + Math.round(10f * density));

        View compactPhoto = findById(toolbar, "conversation_contact_photo");
        View compactName = findById(toolbar, "conversation_contact_name");
        View photo = findById(upper, "fmx_v2_photo");
        View wrapper = findById(upper, "fmx_v2_photo_container");
        View expandedName = findById(upper, "fmx_v2_name");
        if (photo == null || wrapper == null || compactPhoto == null || !(compactName instanceof TextView)
                || !(expandedName instanceof TextView) || photo.getWidth() <= 0 || compactPhoto.getWidth() <= 0) return;

        int nativeDiameter = photoSize.bind(photo);
        int nativeWrapperDiameter = wrapperSize.bind(wrapper);
        int diameter = FmxHeaderPresentation.avatarDiameter(
                Math.min(compactPhoto.getWidth(), compactPhoto.getHeight()),
                ((TextView) compactName).getTextSize(), ((TextView) expandedName).getTextSize(), nativeDiameter);
        photoSize.apply(diameter);
        wrapperSize.apply(Math.max(1, diameter - Math.max(0, nativeDiameter - nativeWrapperDiameter)));

        boolean rtl = upper.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
        int photoStart = leading(upper, card, rtl) + upperStart + Math.min(0, leading(photo, wrapper, rtl));
        View info = findById(card, "fmx_v2_info_container");
        View actions = findById(card, "fmx_v2_buttons_scroll");
        ViewGroup buttons = findById(card, "fmx_v2_buttons") instanceof ViewGroup row ? row : null;
        alignStart(infoPadding, info, firstInfoLine(info), card, photoStart, rtl);
        alignStart(buttonsPadding, actions, firstVisibleButton(buttons), card, photoStart, rtl);
    }

    private static View firstInfoLine(View info) {
        if (info == null) return null;
        for (String id : new String[]{"fmx_v2_info_category", "fmx_v2_social_row", "fmx_v2_third_info_row"}) {
            View line = findById(info, id);
            if (line != null && line.isShown() && line.getWidth() > 0) return line;
        }
        return null;
    }

    private static View firstVisibleButton(ViewGroup buttons) {
        if (buttons == null) return null;
        for (int i = 0; i < buttons.getChildCount(); i++) {
            View button = buttons.getChildAt(i);
            if (button.isShown() && button.getWidth() > 0) return button;
        }
        return null;
    }

    private static void alignStart(PaddingOwner owner, View row, View content, View card, int photoStart, boolean rtl) {
        if (row == null || row.getWidth() <= 0 || content == null) return;
        owner.bind(row);
        int next = FmxHeaderPresentation.alignedStart(row.getPaddingStart(), leading(content, card, rtl),
                photoStart, row.getWidth(), row.getPaddingEnd());
        owner.apply(next);
    }

    /** Follow layout coordinates. Horizontal chip scrolling and native animation transforms stay independent. */
    private static int leading(View child, View ancestor, boolean rtl) {
        int result = 0;
        for (View node = child; node != ancestor && node.getParent() instanceof View;
             node = (View) node.getParent()) {
            View parent = (View) node.getParent();
            result += rtl ? parent.getWidth() - node.getRight() : node.getLeft();
        }
        return result;
    }

    void restore() {
        backPadding.restore();
        photoSize.restore();
        wrapperSize.restore();
        infoPadding.restore();
        buttonsPadding.restore();
    }

    private static final class PaddingOwner {
        private WeakReference<View> owner = new WeakReference<>(null);
        private Padding original, applied;

        Padding bind(View view) {
            if (owner.get() != view) {
                restore();
                owner = new WeakReference<>(view);
            }
            Padding current = read(view);
            if (!current.equals(applied)) original = current;
            return original;
        }

        void apply(int start) {
            View view = owner.get();
            if (view == null) return;
            Padding next = new Padding(start, original.top(), original.end(), original.bottom());
            if (!next.equals(read(view))) set(view, next);
            applied = next;
        }

        void restore() {
            View view = owner.get();
            if (view != null && read(view).equals(applied)) set(view, original);
            owner.clear();
            original = applied = null;
        }

        private static Padding read(View view) {
            return new Padding(view.getPaddingStart(), view.getPaddingTop(), view.getPaddingEnd(), view.getPaddingBottom());
        }

        private static void set(View view, Padding value) {
            view.setPaddingRelative(value.start(), value.top(), value.end(), value.bottom());
        }
    }

    private static final class SizeOwner {
        private WeakReference<View> owner = new WeakReference<>(null);
        private int nativeWidth, nativeHeight, nativeDiameter, applied = -1;

        int bind(View view) {
            if (owner.get() != view) {
                restore();
                owner = new WeakReference<>(view);
                nativeDiameter = Math.min(view.getWidth(), view.getHeight());
            }
            ViewGroup.LayoutParams params = view.getLayoutParams();
            if (applied < 0 || params.width != applied || params.height != applied) {
                nativeWidth = params.width;
                nativeHeight = params.height;
            }
            return nativeDiameter;
        }

        void apply(int diameter) {
            View view = owner.get();
            if (view != null) resize(view, diameter, diameter);
            applied = diameter;
        }

        void restore() {
            View view = owner.get();
            if (view != null && applied >= 0) {
                ViewGroup.LayoutParams params = view.getLayoutParams();
                if (params.width == applied && params.height == applied) resize(view, nativeWidth, nativeHeight);
            }
            owner.clear();
            applied = -1;
        }

        private static void resize(View view, int width, int height) {
            ViewGroup.LayoutParams params = view.getLayoutParams();
            if (params.width == width && params.height == height) return;
            params.width = width;
            params.height = height;
            view.setLayoutParams(params);
        }
    }
}
