package com.waenhancer.xposed.features.customization;

import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import com.waenhancer.theme.FmxHeaderPresentation;
import com.waenhancer.theme.FmxHeaderPresentation.Padding;

import java.lang.ref.WeakReference;
import java.lang.reflect.Method;

import static com.waenhancer.xposed.features.customization.ConversationGlassPanes.findById;

/** Owns stable layout changes to the native FMX content for one bound header. */
final class FmxHeaderLayout {
    private final PhotoSizeOwner photoSize = new PhotoSizeOwner();
    private final TitleSizeOwner titleSize = new TitleSizeOwner();
    private final PaddingOwner infoPadding = new PaddingOwner(), buttonsPadding = new PaddingOwner();
    private final PaddingOwner backPadding = new PaddingOwner(), toolbarPadding = new PaddingOwner();

    void apply(View card, View upper, View toolbar, View back, int upperStart, int endInset, float density) {
        Padding nativeBack = backPadding.bind(back);
        // ImageView centers its icon within the content box. Preserve the button's hit area.
        backPadding.apply(nativeBack.start() + Math.round(10f * density));
        Padding nativeToolbar = toolbarPadding.bind(toolbar);
        toolbarPadding.apply(new Padding(nativeToolbar.start(), nativeToolbar.top(),
                nativeToolbar.end() + endInset, nativeToolbar.bottom()));

        View photo = findById(upper, "fmx_v2_photo");
        View wrapper = findById(upper, "fmx_v2_photo_container");
        View name = findById(upper, "fmx_v2_name");
        if (name instanceof TextView title) titleSize.apply(title);
        if (photo == null || wrapper == null) return;
        photoSize.apply(photo);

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
        if (row == null || row.getWidth() <= 0 || content == null
                || row.isLayoutRequested() || content.isLayoutRequested()) return;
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
        toolbarPadding.restore();
        photoSize.restore();
        titleSize.restore();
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
            apply(new Padding(start, original.top(), original.end(), original.bottom()));
        }

        void apply(Padding next) {
            View view = owner.get();
            if (view == null) return;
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

    /**
     * WDS measures the view and the photo renderer from the same profile-size setting.
     * The enum type name varies by host. Resolve it from the public getter.
     */
    private static final class PhotoSizeOwner {
        private WeakReference<View> owner = new WeakReference<>(null);
        private Method getSize, setSize;
        private Object small, original;
        private boolean unavailable;

        void apply(View photo) {
            if (owner.get() != photo) {
                restore();
                owner = new WeakReference<>(photo);
            }
            if (unavailable) return;
            try {
                if (getSize == null) {
                    getSize = photo.getClass().getMethod("getProfilePhotoSize");
                    Class<?> type = getSize.getReturnType();
                    Object[] sizes = type.getEnumConstants();
                    if (sizes != null) {
                        for (Object size : sizes) {
                            if (((Enum<?>) size).name().equals("SMALL")) {
                                small = size;
                                break;
                            }
                        }
                    }
                    if (small == null) {
                        unavailable = true;
                        return;
                    }
                    setSize = photo.getClass().getMethod("setProfilePhotoSize", type);
                }
                Object current = getSize.invoke(photo);
                // Hosts in this range order their native presets by increasing diameter.
                if (current instanceof Enum<?> size && size.ordinal() > ((Enum<?>) small).ordinal()) {
                    original = current;
                    setSize.invoke(photo, small);
                } else if (current != small) {
                    original = null;
                }
            } catch (ReflectiveOperationException | RuntimeException exception) {
                unavailable = true;
            }
        }

        void restore() {
            View photo = owner.get();
            try {
                if (photo != null && original != null && setSize != null && getSize.invoke(photo) == small)
                    setSize.invoke(photo, original);
            } catch (ReflectiveOperationException | RuntimeException ignored) {
                // The host can replace or unload its renderer during teardown.
            }
            owner.clear();
            getSize = setSize = null;
            small = original = null;
            unavailable = false;
        }
    }

    private static final class TitleSizeOwner {
        private WeakReference<TextView> owner = new WeakReference<>(null);
        private float original, applied;

        void apply(TextView title) {
            if (owner.get() != title) {
                restore();
                owner = new WeakReference<>(title);
            }
            float current = title.getTextSize();
            if (current == applied) return;
            original = current;
            title.setTextSize(TypedValue.COMPLEX_UNIT_PX, FmxHeaderPresentation.titleSize(original));
            applied = title.getTextSize();
        }

        void restore() {
            TextView title = owner.get();
            if (title != null && original > 0 && title.getTextSize() == applied)
                title.setTextSize(TypedValue.COMPLEX_UNIT_PX, original);
            owner.clear();
            original = applied = 0f;
        }
    }
}
