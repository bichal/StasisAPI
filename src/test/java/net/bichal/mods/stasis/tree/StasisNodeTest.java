package net.bichal.mods.stasis.tree;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StasisNodeTest {

    /** Minimal concrete leaf for testing the base class in isolation. */
    static final class TestLeaf extends StasisNode {
        int rebakeCount;

        @Override
        public void rebake() {
            rebakeCount++;
            dirty = DirtyFlag.NONE;
        }
    }

    @Test
    void newNodeStartsDirtyUntilFirstBake() {
        TestLeaf leaf = new TestLeaf();
        assertTrue(leaf.isDirty());
        assertEquals(DirtyFlag.LAYOUT, leaf.dirtyFlag());
    }

    @Test
    void rebakeClearsOwnFlag() {
        TestLeaf leaf = new TestLeaf();
        leaf.rebake();
        assertFalse(leaf.isDirty());
        assertEquals(DirtyFlag.NONE, leaf.dirtyFlag());
    }

    @Test
    void markDirtyNeverDowngradesAnExistingFlag() {
        TestLeaf leaf = new TestLeaf();
        leaf.rebake(); // clean
        leaf.markDirty(DirtyFlag.LAYOUT);
        leaf.markDirty(DirtyFlag.CONTENT); // weaker flag must not downgrade LAYOUT
        assertEquals(DirtyFlag.LAYOUT, leaf.dirtyFlag());
    }

    @Test
    void setBoundsToIdenticalValuesDoesNotMarkDirty() {
        TestLeaf leaf = new TestLeaf();
        leaf.rebake(); // clean
        leaf.setBounds(0, 0, 0, 0); // same as the (default) current bounds
        assertFalse(leaf.isDirty());
    }

    @Test
    void setBoundsToNewValuesMarksLayoutDirty() {
        TestLeaf leaf = new TestLeaf();
        leaf.rebake(); // clean
        leaf.setBounds(10, 20, 30, 40);
        assertEquals(DirtyFlag.LAYOUT, leaf.dirtyFlag());
        assertEquals(10, leaf.x());
        assertEquals(20, leaf.y());
        assertEquals(30, leaf.width());
        assertEquals(40, leaf.height());
    }
}
