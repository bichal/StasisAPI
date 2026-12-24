package net.bichal.mods.stasis.tree;

import net.bichal.mods.stasis.invalidate.Invalidator;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StasisGroupTest {

    /** Puts its children side by side, ten wide. */
    private static final class Row extends StasisGroup {
        int layouts;

        @Override
        protected void layoutChildren() {
            layouts++;
            for (int i = 0; i < children().size(); i++) {
                children().get(i).setBounds(x() + i * 10, y(), 10, height());
            }
        }
    }

    private final Row row = new Row();
    private final TestLeaf first = row.addChild(new TestLeaf());
    private final TestLeaf second = row.addChild(new TestLeaf());

    @Test
    void updateLaysOutBeforeItBakes() {
        row.update();
        assertEquals(1, row.layouts);
        assertEquals(10, second.x());
        assertEquals(1, second.bakes, "placed first, so baked once and not twice");
        assertFalse(row.isDirty());
        assertFalse(second.isDirty());
    }

    @Test
    void onlyWhatChangedIsBakedAgain() {
        row.update();
        first.markDirty(DirtyFlag.CONTENT);
        assertEquals(DirtyFlag.CONTENT, row.dirtyFlag());
        assertFalse(second.isDirty());
        row.update();
        assertEquals(2, first.bakes);
        assertEquals(1, second.bakes);
        assertEquals(1, row.layouts, "other content is no reason to place anything");
    }

    @Test
    void childThatMovesHasTheGroupPlaceItAgain() {
        row.update();
        first.setBounds(1, 2, 3, 4);
        assertEquals(DirtyFlag.LAYOUT, row.dirtyFlag());
        row.update();
        assertEquals(2, row.layouts);
        assertEquals(0, first.x());
        assertFalse(row.isDirty(), "placing a child is not a change of its own");
    }

    @Test
    void newChildReachesACleanGroup() {
        row.update();
        TestLeaf third = row.addChild(new TestLeaf());
        assertEquals(DirtyFlag.LAYOUT, row.dirtyFlag());
        row.update();
        assertEquals(1, third.bakes);
        assertEquals(20, third.x());
    }

    @Test
    void changeInANestedGroupReachesTheRoot() {
        Row inner = row.addChild(new Row());
        TestLeaf deep = inner.addChild(new TestLeaf());
        row.update();
        deep.markDirty(DirtyFlag.CONTENT);
        assertTrue(row.isDirty());
        row.update();
        assertEquals(2, deep.bakes);
        assertEquals(1, first.bakes);
    }

    @Test
    void invalidateBakesEverythingAgain() {
        row.update();
        row.invalidate();
        row.update();
        assertEquals(2, first.bakes);
        assertEquals(2, second.bakes);
    }

    @Test
    void removedChildIsClosedAndMayNotMarkTheGroup() {
        row.update();
        row.removeChild(first);
        assertEquals(1, first.closes);
        row.update();
        assertEquals(0, second.x(), "the other one takes its place");
        first.markDirty(DirtyFlag.LAYOUT);
        assertFalse(row.isDirty());
        row.removeChild(first);
        assertEquals(1, first.closes);
    }

    @Test
    void groupThatIsAddedAgainIsBakedAgain() {
        Row inner = row.addChild(new Row());
        TestLeaf deep = inner.addChild(new TestLeaf());
        row.update();
        row.removeChild(inner);
        row.addChild(inner);
        row.update();
        assertEquals(2, deep.bakes);
    }

    @Test
    void closingClosesTheChildren() {
        row.close();
        assertEquals(1, first.closes);
        assertEquals(1, second.closes);
    }

    @Test
    void nodeHasOnePlaceInOneTree() {
        assertThrows(IllegalArgumentException.class, () -> new Row().addChild(first));
        Row inner = row.addChild(new Row());
        assertThrows(IllegalArgumentException.class, () -> inner.addChild(row));
        assertThrows(UnsupportedOperationException.class, () -> row.children().clear());
    }

    @Test
    void tickPollsTheTriggersOfTheTree() {
        int[] value = {1};
        TestLeaf watching = row.addChild(new TestLeaf().with(Invalidator.ofInt(() -> value[0], DirtyFlag.CONTENT)));
        row.tick();
        row.update();
        row.tick();
        assertFalse(row.isDirty());
        value[0] = 2;
        row.tick();
        row.update();
        assertEquals(2, watching.bakes);
    }
}
