package net.bichal.mods.stasis.tree;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class DirtyFlagTest {

    @Test
    void noneIsWorseThanNothing() {
        assertSame(DirtyFlag.CONTENT, DirtyFlag.NONE.worseOf(DirtyFlag.CONTENT));
        assertSame(DirtyFlag.NONE, DirtyFlag.NONE.worseOf(DirtyFlag.NONE));
    }

    @Test
    void layoutOutranksContent() {
        assertSame(DirtyFlag.LAYOUT, DirtyFlag.CONTENT.worseOf(DirtyFlag.LAYOUT));
        assertSame(DirtyFlag.LAYOUT, DirtyFlag.LAYOUT.worseOf(DirtyFlag.CONTENT));
    }

    @Test
    void worseOfIsIdempotentForEqualFlags() {
        assertSame(DirtyFlag.CONTENT, DirtyFlag.CONTENT.worseOf(DirtyFlag.CONTENT));
    }

    @Test
    void totalOrderMatchesOrdinal() {
        // The whole propagation contract (StasisNode.markDirty) relies on this
        // ordering never changing without every caller being revisited.
        assertEquals(0, DirtyFlag.NONE.ordinal());
        assertEquals(1, DirtyFlag.CONTENT.ordinal());
        assertEquals(2, DirtyFlag.LAYOUT.ordinal());
    }
}
