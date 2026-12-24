package net.bichal.mods.stasis.tree;

/** How out of date a node is, from the cheapest to the dearest to put right. The order matters: the worst one wins. */
public enum DirtyFlag {
    /** Up to date. */
    NONE,
    /** It looks different, in the same place. */
    CONTENT,
    /** Its bounds changed, so what surrounds it may have to move. */
    LAYOUT;

    DirtyFlag worseOf(DirtyFlag other) {
        return compareTo(other) >= 0 ? this : other;
    }
}
