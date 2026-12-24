package net.bichal.mods.stasis.tree;

import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** A node that places others. They are drawn in the order they were added, each over the ones before. */
public abstract class StasisGroup extends StasisNode {

    private final List<StasisNode> children = new ArrayList<>();
    private final List<StasisNode> view = Collections.unmodifiableList(children);

    /** Gives each child its bounds. Called when those of the group or of a child change, or there is another child. */
    protected abstract void layoutChildren();

    /** Adds {@code child}, which the group owns from here on, and returns it. */
    public final <T extends StasisNode> T addChild(T child) {
        if (child.parent != null) {
            throw new IllegalArgumentException("Stasis: the node is already in a group");
        }
        for (StasisNode above = this; above != null; above = above.parent) {
            if (above == child) {
                throw new IllegalArgumentException("Stasis: a group cannot be inside itself");
            }
        }
        children.add(child);
        child.parent = this;
        // All of it: it may have been in another group, which closed it.
        child.invalidate();
        // A new child is dirty from birth, and then marking it does not reach the group.
        markDirty(DirtyFlag.LAYOUT);
        return child;
    }

    /** Removes and closes {@code child}, if it is one. */
    public final void removeChild(StasisNode child) {
        if (children.remove(child)) {
            child.parent = null;
            child.close();
            markDirty(DirtyFlag.LAYOUT);
        }
    }

    public final List<StasisNode> children() {
        return view;
    }

    @Override
    final void tick() {
        super.tick();
        for (int i = 0; i < children.size(); i++) {
            children.get(i).tick();
        }
    }

    @Override
    final void layout() {
        layoutChildren();
    }

    @Override
    final void refresh() {
        for (int i = 0; i < children.size(); i++) {
            children.get(i).update();
        }
    }

    @Override
    final void invalidate() {
        super.invalidate();
        for (int i = 0; i < children.size(); i++) {
            children.get(i).invalidate();
        }
    }

    @Override
    final void draw(GuiGraphics graphics) {
        for (int i = 0; i < children.size(); i++) {
            children.get(i).draw(graphics);
        }
    }

    @Override
    public final void close() {
        for (int i = 0; i < children.size(); i++) {
            children.get(i).close();
        }
    }
}
