package net.bichal.mods.stasis.tree;

import net.bichal.mods.stasis.invalidate.Invalidator;
import net.minecraft.client.gui.GuiGraphics;

/** A leaf that needs no OpenGL: it only counts. */
public final class TestLeaf extends StasisNode {

    int bakes;
    int closes;

    /** As new, but already baked. */
    public static TestLeaf clean() {
        TestLeaf leaf = new TestLeaf();
        leaf.update();
        leaf.bakes = 0;
        return leaf;
    }

    public void bake() {
        update();
    }

    TestLeaf with(Invalidator trigger) {
        bindTrigger(trigger);
        return this;
    }

    @Override
    void refresh() {
        bakes++;
    }

    @Override
    void draw(GuiGraphics graphics) {
    }

    @Override
    public void close() {
        closes++;
    }
}
