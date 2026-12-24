package net.bichal.mods.stasis.tree;

import net.bichal.mods.stasis.invalidate.Invalidator;
import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.List;

/**
 * A rectangle in a tree of them, which knows whether it is out of date. Extend {@link StasisWidget} for one that
 * draws and {@link StasisGroup} for one that places others.
 *
 * <p>Marking a node dirty marks the ones above it and nothing else, so an update only visits what changed.
 * Everything here is for the render thread.
 */
public abstract class StasisNode implements AutoCloseable {

    private final List<Invalidator> triggers = new ArrayList<>(0);
    private float x, y, width, height;
    private DirtyFlag dirty = DirtyFlag.LAYOUT;
    StasisGroup parent;

    StasisNode() {
    }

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

    /** Moves or resizes it. The same bounds again cost nothing. */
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

    public final DirtyFlag dirtyFlag() {
        return dirty;
    }

    public final boolean isDirty() {
        return dirty != DirtyFlag.NONE;
    }

    /** Has it drawn anew before the next frame. For what no trigger watches; cheap to repeat. */
    public final void markDirty(DirtyFlag flag) {
        DirtyFlag worst = dirty.worseOf(flag);
        if (worst == dirty) {
            return;
        }
        dirty = worst;
        if (parent != null) {
            parent.markDirty(worst);
        }
    }

    /** Has {@code trigger} mark this node, polled once per client tick. */
    protected final void bindTrigger(Invalidator trigger) {
        triggers.add(trigger);
    }

    /** Polls the triggers of the tree. */
    void tick() {
        for (int i = 0; i < triggers.size(); i++) {
            triggers.get(i).poll(this);
        }
    }

    /** Puts right whatever is dirty in the tree. */
    final void update() {
        if (dirty == DirtyFlag.NONE) {
            return;
        }
        if (dirty == DirtyFlag.LAYOUT) {
            layout();
        }
        // Between the two: children that were just placed marked this node, and what a bake marks must stay marked.
        dirty = DirtyFlag.NONE;
        refresh();
    }

    /** Places what is inside, before any of it is refreshed. */
    void layout() {
    }

    /** Bakes the node, or updates what is inside. */
    abstract void refresh();

    /** Marks the whole tree, for when the textures it was baked with are gone. */
    void invalidate() {
        markDirty(DirtyFlag.LAYOUT);
    }

    /** Draws the tree as it was last updated. */
    abstract void draw(GuiGraphics graphics);

    /** Frees the video memory of the tree. {@link StasisGroup#removeChild} and {@link StasisLayer#close} call it. */
    @Override
    public abstract void close();
}
