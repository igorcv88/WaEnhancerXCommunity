package com.waenhancer.theme;

import java.util.EnumMap;
import java.util.Map;

/**
 * The global layer plus one optional override layer per {@link GlassRole}, as read from settings.
 * Immutable; {@link #effective} answers what a surface actually uses (its own layer over the
 * global one, limited to what that role supports).
 */
public final class GlassMaterialSet {

    public static final GlassMaterialSet BASELINE =
            new GlassMaterialSet(GlassMaterial.INHERIT, new EnumMap<>(GlassRole.class));

    private final GlassMaterial global;
    private final EnumMap<GlassRole, GlassMaterial> roles;
    private final EnumMap<GlassRole, GlassMaterial> effective = new EnumMap<>(GlassRole.class);

    public GlassMaterialSet(GlassMaterial global, Map<GlassRole, GlassMaterial> roles) {
        this.global = global == null ? GlassMaterial.INHERIT : global;
        this.roles = new EnumMap<>(GlassRole.class);
        if (roles != null) for (Map.Entry<GlassRole, GlassMaterial> entry : roles.entrySet())
            if (entry.getKey() != null && entry.getValue() != null) this.roles.put(entry.getKey(), entry.getValue());
        for (GlassRole role : GlassRole.values()) {
            GlassMaterial own = this.roles.getOrDefault(role, GlassMaterial.INHERIT);
            effective.put(role, own.over(this.global).restrictedTo(role));
        }
    }

    public GlassMaterial global() {
        return global;
    }

    /** The role's own layer (what the user customised for it), never null. */
    public GlassMaterial own(GlassRole role) {
        return roles.getOrDefault(role, GlassMaterial.INHERIT);
    }

    /** What the surface renders with; INHERIT for a null role (unclassified surfaces). */
    public GlassMaterial effective(GlassRole role) {
        return role == null ? GlassMaterial.INHERIT : effective.get(role);
    }

    @Override public boolean equals(Object other) {
        if (!(other instanceof GlassMaterialSet)) return false;
        GlassMaterialSet that = (GlassMaterialSet) other;
        return global.equals(that.global) && effective.equals(that.effective) && roles.equals(that.roles);
    }

    @Override public int hashCode() {
        return 31 * global.hashCode() + roles.hashCode();
    }
}
