package net.bichal.mods.stasis.tree;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class StasisNodeTest {

    @Test
    void newNodeIsDirtyUntilItsFirstUpdate() {
        TestLeaf leaf = new TestLeaf();
        assertEquals(DirtyFlag.LAYOUT, leaf.dirtyFlag());
        leaf.update();
        assertFalse(leaf.isDirty());
        leaf.update();
        assertEquals(1, leaf.bakes, "a clean node is not baked again");
    }

    @Test
    void markDirtyNeverDowngrades() {
        TestLeaf leaf = TestLeaf.clean();
        leaf.markDirty(DirtyFlag.LAYOUT);
        leaf.markDirty(DirtyFlag.CONTENT);
        assertEquals(DirtyFlag.LAYOUT, leaf.dirtyFlag());
    }

    @Test
    void sameBoundsDoNotMarkDirty() {
        TestLeaf leaf = TestLeaf.clean();
        leaf.setBounds(0, 0, 0, 0);
        assertFalse(leaf.isDirty());
    }

    @Test
    void newBoundsMarkLayoutDirty() {
        TestLeaf leaf = TestLeaf.clean();
        leaf.setBounds(10, 20, 30, 40);
        assertEquals(DirtyFlag.LAYOUT, leaf.dirtyFlag());
        assertEquals(10, leaf.x());
        assertEquals(20, leaf.y());
        assertEquals(30, leaf.width());
        assertEquals(40, leaf.height());
    }

    @Test
    void worstFlagWins() {
        assertEquals(DirtyFlag.LAYOUT, DirtyFlag.CONTENT.worseOf(DirtyFlag.LAYOUT));
        assertEquals(DirtyFlag.LAYOUT, DirtyFlag.LAYOUT.worseOf(DirtyFlag.CONTENT));
        assertEquals(DirtyFlag.CONTENT, DirtyFlag.NONE.worseOf(DirtyFlag.CONTENT));
    }
}
