package net.bichal.mods.stasis.invalidate;

import net.bichal.mods.stasis.tree.DirtyFlag;
import net.bichal.mods.stasis.tree.StasisNode;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InvalidatorTest {

    static final class TestLeaf extends StasisNode {
        @Override
        public void rebake() {
            dirty = DirtyFlag.NONE;
        }
    }

    @Test
    void ofIntDoesNotTriggerWhenValueIsUnchanged() {
        int[] value = {5};
        Invalidator<Integer> invalidator = Invalidator.ofInt(() -> value[0], DirtyFlag.CONTENT);
        TestLeaf leaf = new TestLeaf();
        leaf.rebake(); // clean

        invalidator.poll(leaf); // same value as at construction time

        assertFalse(leaf.isDirty());
    }

    @Test
    void ofIntTriggersExactlyOnceAfterAChange() {
        int[] value = {5};
        Invalidator<Integer> invalidator = Invalidator.ofInt(() -> value[0], DirtyFlag.CONTENT);
        TestLeaf leaf = new TestLeaf();
        leaf.rebake();

        value[0] = 6;
        invalidator.poll(leaf);
        assertTrue(leaf.isDirty());

        leaf.rebake(); // clean again
        invalidator.poll(leaf); // value hasn't changed since the last poll
        assertFalse(leaf.isDirty(), "a second poll with no further change must not re-trigger");
    }

    @Test
    void ofFloatRespectsEpsilon() {
        float[] value = {0.5f};
        Invalidator<Float> invalidator = Invalidator.ofFloat(() -> value[0], 0.1f, DirtyFlag.CONTENT);
        TestLeaf leaf = new TestLeaf();
        leaf.rebake();

        value[0] = 0.55f; // within epsilon
        invalidator.poll(leaf);
        assertFalse(leaf.isDirty(), "a change smaller than epsilon must not trigger");

        value[0] = 0.7f; // now outside epsilon of the ORIGINAL 0.5
        invalidator.poll(leaf);
        assertTrue(leaf.isDirty());
    }

    @Test
    void genericOfUsesEqualsNotIdentity() {
        String[] value = {"idle"};
        Invalidator<String> invalidator = Invalidator.of(() -> value[0], DirtyFlag.CONTENT);
        TestLeaf leaf = new TestLeaf();
        leaf.rebake();

        value[0] = new String("idle"); // equals() true, but a different instance
        invalidator.poll(leaf);
        assertFalse(leaf.isDirty(), "equals()-equal values must not trigger even if not the same instance");

        value[0] = "running";
        invalidator.poll(leaf);
        assertTrue(leaf.isDirty());
    }

    @Test
    void pollUsesTheFlagPassedAtConstruction() {
        int[] value = {0};
        Invalidator<Integer> invalidator = Invalidator.ofInt(() -> value[0], DirtyFlag.LAYOUT);
        TestLeaf leaf = new TestLeaf();
        leaf.rebake();

        value[0] = 1;
        invalidator.poll(leaf);

        assertEquals(DirtyFlag.LAYOUT, leaf.dirtyFlag());
    }
}
