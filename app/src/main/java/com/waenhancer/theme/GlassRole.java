package com.waenhancer.theme;

/**
 * The surface a material override belongs to. Every role inherits the global layer, and the
 * global layer inherits the renderer's calibrated baseline for that surface.
 *
 * <p>Header/composer sub-surfaces (back button, contact capsule, actions, attach, camera) use
 * the role of their logical parent; the expanded FMX header inherits {@link #CONVERSATION_HEADER}.
 * The floating bottom bar and its selected bubble keep their own controls and are not a role.</p>
 */
public enum GlassRole {
    CONVERSATION_HEADER("conversation_header", "Contact header"),
    COMPOSER("composer", "Message input"),
    TOOLBARS("toolbars", "Main header and toolbars"),
    SEARCH("search", "Search fields"),
    FAB("fab", "Floating buttons"),
    QUOTES("quotes", "Replies and drafts"),
    BUBBLES_OUTGOING("bubbles_outgoing", "My message bubbles"),
    BUBBLES_INCOMING("bubbles_incoming", "Received message bubbles"),
    CARDS("cards", "Cards"),
    PANELS("panels", "Menus and sheets");

    public final String key;
    public final String title;

    GlassRole(String key, String title) {
        this.key = key;
        this.title = title;
    }

    public boolean bubble() {
        return this == BUBBLES_OUTGOING || this == BUBBLES_INCOMING;
    }

    /**
     * Bubbles read one shared, pre-blurred wallpaper texture: a per-bubble blur slider could only
     * change the shader, not the producer, so their blur is not adjustable here (and the global
     * blur does not apply to them). Only the conversation header has a top wash.
     */
    public boolean supports(GlassMaterial.Param param) {
        if (param == GlassMaterial.Param.BLUR) return !bubble();
        if (param == GlassMaterial.Param.TOP_WASH) return this == CONVERSATION_HEADER;
        return true;
    }

    /** The calibrated value the renderer uses when nothing is set, or NaN when it is derived. */
    public float baseline(GlassMaterial.Param param) {
        switch (param) {
            case BLUR: return bubble() ? Float.NaN : KyantLens.APP_BLUR_DP;
            case EDGE_BAND: return bubble() ? NativeBubbleGlass.BUBBLE_REFRACT_HEIGHT_DP : KyantLens.REFRACTION_DP;
            case EDGE_STRENGTH: return 1f;
            case CORE: case BODY_LIGHT: case DISPERSION: return 0f;
            case RIM: case DYNAMIC_LIGHT: case BEVEL_LIGHT: return 1f;
            case RIM_WIDTH: return bubble() ? NativeBubbleGlass.BUBBLE_STROKE_DP : KyantLens.APP_STROKE_DP;
            case TOP_WASH: return this == CONVERSATION_HEADER ? GlassPane.HEADER_TOP_WASH : 0f;
            case TINT: default: return Float.NaN; // The historical opacity slider decides.
        }
    }
}
