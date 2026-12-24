package net.bichal.mods.stasis.invalidate;

import net.bichal.mods.stasis.tree.DirtyFlag;
import net.bichal.mods.stasis.tree.TestLeaf;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InvalidatorTest {

    private final TestLeaf leaf = TestLeaf.clean();

    /** Whether polling marks the leaf, which is clean before and after. */
    private boolean marks(Invalidator trigger) {
        trigger.poll(leaf);
        boolean marked = leaf.isDirty();
        leaf.bake();
        return marked;
    }

    @Test
    void nothingIsReadBeforeTheFirstPollWhichMarks() {
        int[] reads = {0};
        Invalidator trigger = Invalidator.ofInt(() -> {
            reads[0]++;
            return 0;
        }, DirtyFlag.CONTENT);
        assertEquals(0, reads[0]);
        assertTrue(marks(trigger), "even when the value is the default of its type");
        assertFalse(marks(trigger));
    }

    @Test
    void ofIntMarksOncePerChange() {
        int[] value = {5};
        Invalidator trigger = Invalidator.ofInt(() -> value[0], DirtyFlag.CONTENT);
        marks(trigger);
        value[0] = 6;
        assertTrue(marks(trigger));
        assertFalse(marks(trigger));
    }

    @Test
    void ofFloatMeasuresFromTheLastChangeThatCounted() {
        float[] value = {0.5f};
        Invalidator trigger = Invalidator.ofFloat(() -> value[0], 0.1f, DirtyFlag.CONTENT);
        marks(trigger);
        value[0] = 0.55f;
        assertFalse(marks(trigger));
        value[0] = 0.62f;
        assertTrue(marks(trigger), "small steps add up");
        value[0] = Float.NaN;
        assertTrue(marks(trigger));
        assertFalse(marks(trigger));
    }

    @Test
    void ofComparesWithEquals() {
        String[] value = {"idle"};
        Invalidator trigger = Invalidator.of(() -> value[0], DirtyFlag.CONTENT);
        marks(trigger);
        value[0] = new String("idle");
        assertFalse(marks(trigger));
        value[0] = "running";
        assertTrue(marks(trigger));
        value[0] = null;
        assertTrue(marks(trigger));
    }

    @Test
    void marksWithItsFlag() {
        Invalidator.ofInt(() -> 1, DirtyFlag.LAYOUT).poll(leaf);
        assertEquals(DirtyFlag.LAYOUT, leaf.dirtyFlag());
    }
}
