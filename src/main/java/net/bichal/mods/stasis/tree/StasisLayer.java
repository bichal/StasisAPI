package net.bichal.mods.stasis.tree;

import net.bichal.mods.stasis.Stasis;
import net.bichal.mods.stasis.gpu.StasisShader;
import net.bichal.mods.stasis.record.Recording;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;

import java.util.function.Supplier;

/**
 * A tree as a layer of the HUD, or of anything else that has a {@link GuiGraphics} each frame. It gives the root the
 * bounds of the GUI, polls the triggers once per tick, and bakes again after a resource reload, all by itself:
 *
 * <pre>{@code
 * modBus.addListener(RegisterGuiLayersEvent.class,
 *         event -> event.registerAbove(VanillaGuiLayers.HOTBAR, id, new StasisLayer(Coins::new)));
 * }</pre>
 */
public final class StasisLayer implements LayeredDraw.Layer, AutoCloseable {

    private final Supplier<? extends StasisNode> factory;
    private StasisNode root;
    private int tick;
    private int reload;

    /** @param root makes the root of the tree, the first time it is drawn */
    public StasisLayer(Supplier<? extends StasisNode> root) {
        factory = root;
    }

    @Override
    public void render(GuiGraphics graphics, DeltaTracker delta) {
        if (Recording.refuse("it is a Stasis layer, which repeats itself")) {
            return;
        }
        if (root == null) {
            root = factory.get();
            tick = Stasis.ticks() - 1;
            reload = Stasis.reloads();
        }
        if (reload != Stasis.reloads()) {
            reload = Stasis.reloads();
            root.invalidate();
        }
        if (tick != Stasis.ticks()) {
            tick = Stasis.ticks();
            root.tick();
        }
        root.setBounds(0, 0, graphics.guiWidth(), graphics.guiHeight());
        root.update();
        StasisShader.begin(graphics);
        try {
            root.draw(graphics);
        } finally {
            StasisShader.end();
        }
    }

    /** Frees its video memory. Drawing it again starts over with a new tree. */
    @Override
    public void close() {
        if (root != null) {
            root.close();
            root = null;
        }
    }
}
