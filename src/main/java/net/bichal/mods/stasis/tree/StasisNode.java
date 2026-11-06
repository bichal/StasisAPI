package net.bichal.mods.stasis.tree;

import net.bichal.mods.stasis.invalidate.Invalidator;

import java.util.ArrayList;
import java.util.List;

/**
 * Base of every node in a Stasis tree: a bounding rectangle, a parent link, and
 * a dirty flag that propagates upward without touching siblings.
 *
 * <p><b>Propagation rule:</b> when a node's own flag changes, it reports the
 * same flag to its parent via {@link #onChildDirty(StasisNode, DirtyFlag)}.
 * A parent only needs to remember the worst flag among its children — it does
 * not walk into clean children, and a child's own {@link #markDirty} never
 * touches its siblings. This is what gives "hierarchical propagation ...
 * without requiring full re-baking of untouched sibling elements": a renderer
 * that sees a clean subtree root can skip the whole subtree in one check.
 */
public abstract class StasisNode {

    protected float x, y, width, height;
    protected StasisNode parent;
    protected DirtyFlag dirty = DirtyFlag.LAYOUT; // everything starts dirty until first baked
    private final List<Invalidator<?>> invalidators = new ArrayList<>(0);

    public final float x() {
        return x;
    }

    public final float y() {
        return y;
    }

    public final float width() {
        return width;
    }

    public final float height() {
        return height;
    }

    public final DirtyFlag dirtyFlag() {
        return dirty;
    }

    public final boolean isDirty() {
        return dirty != DirtyFlag.NONE;
    }

    /** Moves/resizes this node; a no-op bounds write (same values) does not mark dirty. */
    public final void setBounds(float x, float y, float width, float height) {
        if (x == this.x && y == this.y && width == this.width && height == this.height) {
            return;
        }
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        markDirty(DirtyFlag.LAYOUT);
    }

    /**
     * Marks this node dirty with at least {@code flag} and propagates upward.
     * Idempotent and cheap to call every tick from an {@link Invalidator}: if
     * the node is already at least as dirty as {@code flag}, nothing happens
     * past this node, so repeated triggers on an already-dirty subtree cost one
     * enum comparison.
     */
    public void markDirty(DirtyFlag flag) {
        DirtyFlag merged = dirty.worseOf(flag);
        if (merged == dirty) {
            return;
        }
        dirty = merged;
        if (parent != null) {
            parent.onChildDirty(this, merged);
        }
    }

    /** Called by a child reporting its own dirty flag; default bubbles the same flag up. Groups override to batch. */
    protected void onChildDirty(StasisNode child, DirtyFlag flag) {
        markDirty(flag);
    }

    /**
     * Rebakes this node's own geometry into its reserved mesh range. Called by
     * the renderer only when {@link #isDirty()}; implementations must clear
     * their own flag to {@link DirtyFlag#NONE} at the end (never clear a
     * child's flag — the child clears itself when the renderer visits it).
     */
    public abstract void rebake();

    final void attachTo(StasisNode parent) {
        this.parent = parent;
    }

    /**
     * Registers a zero-boxing state trigger: {@code supplier} is polled once per
     * logical tick (not per frame) and this node is marked dirty with
     * {@code flag} only when the polled value differs from the previous one.
     * This is the "intuitive, event-driven API" sub-components use to bind to
     * custom logical triggers (health delta, movement threshold, resize) without
     * the node needing to know *why* it went dirty.
     */
    protected final <T> void bindTrigger(Invalidator<T> invalidator) {
        invalidators.add(invalidator);
    }

    /** Polls every trigger bound via {@link #bindTrigger}; called once per logical tick, never per frame. */
    public final void pollTriggers() {
        for (Invalidator<?> invalidator : invalidators) {
            invalidator.poll(this);
        }
    }
}
