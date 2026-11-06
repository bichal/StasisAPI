package net.bichal.mods.stasis.tree;

import java.util.ArrayList;
import java.util.List;

/**
 * A node with children. Groups never rebake their own geometry (they have
 * none); {@link #rebake()} only re-runs layout for children when the group
 * itself is {@link DirtyFlag#LAYOUT} dirty, and always clears its own flag —
 * the renderer still visits dirty children individually afterward, each
 * clearing its own flag on its own rebake.
 */
public abstract class StasisGroup extends StasisNode {

    private final List<StasisNode> children = new ArrayList<>();

    public final void addChild(StasisNode child) {
        children.add(child);
        child.attachTo(this);
        child.markDirty(DirtyFlag.LAYOUT);
    }

    public final List<StasisNode> children() {
        return children;
    }

    @Override
    protected void onChildDirty(StasisNode child, DirtyFlag flag) {
        // A child going dirty never forces a LAYOUT re-pass on its siblings:
        // only bubble CONTENT upward as CONTENT. A child's own LAYOUT dirty is
        // its own bounds changing, which this group must re-run layout for
        // (children may need to shift), so that alone escalates the group.
        markDirty(flag);
    }

    /** Subclasses implement their own layout algorithm (stack, grid, anchor...) here. */
    protected abstract void layoutChildren();

    @Override
    public void rebake() {
        if (dirty == DirtyFlag.LAYOUT) {
            layoutChildren();
        }
        dirty = DirtyFlag.NONE;
    }
}
