package net.bichal.mods.stasis.tree;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StasisGroupTest {

    static final class TestLeaf extends StasisNode {
        int rebakeCount;

        @Override
        public void rebake() {
            rebakeCount++;
            dirty = DirtyFlag.NONE;
        }
    }

    static final class TestGroup extends StasisGroup {
        int layoutCount;

        @Override
        protected void layoutChildren() {
            layoutCount++;
        }
    }

    @Test
    void addChildAttachesAndMarksLayoutDirty() {
        TestGroup group = new TestGroup();
        TestLeaf leaf = new TestLeaf();
        leaf.rebake(); // start clean so the assertion below is meaningful
        group.addChild(leaf);
        assertTrue(leaf.isDirty());
        assertEquals(DirtyFlag.LAYOUT, leaf.dirtyFlag());
        assertTrue(group.children().contains(leaf));
    }

    @Test
    void childContentDirtyBubblesAsContentNotLayout() {
        TestGroup group = new TestGroup();
        TestLeaf leaf = new TestLeaf();
        group.addChild(leaf);
        group.rebake(); // clean the group (addChild left it LAYOUT-dirty)
        leaf.rebake();  // clean the leaf too

        leaf.markDirty(DirtyFlag.CONTENT);

        assertEquals(DirtyFlag.CONTENT, group.dirtyFlag(), "a child's CONTENT dirty must not escalate the group to LAYOUT");
    }

    @Test
    void childLayoutDirtyBubblesAsLayout() {
        TestGroup group = new TestGroup();
        TestLeaf leaf = new TestLeaf();
        group.addChild(leaf);
        group.rebake();
        leaf.rebake();

        leaf.setBounds(1, 2, 3, 4); // a child's own bounds change is LAYOUT-dirty

        assertEquals(DirtyFlag.LAYOUT, group.dirtyFlag());
    }

    @Test
    void rebakeOnlyRunsLayoutWhenLayoutDirty() {
        TestGroup group = new TestGroup();
        group.rebake(); // fresh group starts LAYOUT-dirty (see StasisNodeTest)
        assertEquals(1, group.layoutCount);
        assertFalse(group.isDirty());

        group.markDirty(DirtyFlag.CONTENT);
        group.rebake();
        assertEquals(1, group.layoutCount, "a CONTENT-only dirty must not trigger a layout pass");
    }

    @Test
    void markingOneChildDirtyNeverTouchesACleanSibling() {
        // This is the actual architectural claim: a renderer walking the tree
        // can skip a clean subtree without visiting a single child inside it.
        TestGroup group = new TestGroup();
        TestLeaf dirtied = new TestLeaf();
        TestLeaf sibling = new TestLeaf();
        group.addChild(dirtied);
        group.addChild(sibling);
        group.rebake();
        dirtied.rebake();
        sibling.rebake();

        dirtied.markDirty(DirtyFlag.CONTENT);

        assertTrue(dirtied.isDirty());
        assertFalse(sibling.isDirty(), "marking one child dirty must never mark its sibling dirty");
    }
}
