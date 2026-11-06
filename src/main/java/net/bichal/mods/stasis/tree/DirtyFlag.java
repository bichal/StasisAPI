package net.bichal.mods.stasis.tree;

/**
 * What kind of invalidation a node needs, in ascending cost order. A parent
 * only needs to know the *worst* flag any dirty descendant is carrying — see
 * {@link StasisNode#markDirty(DirtyFlag)} — so flags form a total order rather
 * than an independent bitset.
 */
public enum DirtyFlag {
    /** Nothing to do. */
    NONE,
    /** Content changed (text, color, value) but bounds are unchanged — rewrite quads in place. */
    CONTENT,
    /** Bounds changed (resize, reflow) — rewrite quads and re-evaluate this node's layout contribution. */
    LAYOUT;

    DirtyFlag worseOf(DirtyFlag other) {
        return this.ordinal() >= other.ordinal() ? this : other;
    }
}
