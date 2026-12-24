package net.bichal.mods.stasis.tree;

import net.bichal.mods.stasis.gpu.StasisShader;
import net.bichal.mods.stasis.record.Recording;
import net.minecraft.client.gui.GuiGraphics;

/**
 * A node that draws. It does so with vanilla's {@link GuiGraphics}, like any other GUI code, but only when it is
 * dirty: every other frame repeats the result from video memory.
 *
 * <pre>{@code
 * final class Coins extends StasisWidget {
 *     Coins() {
 *         bindTrigger(Invalidator.ofInt(Wallet::coins, DirtyFlag.CONTENT));
 *     }
 *
 *     protected void bake(GuiGraphics graphics) {
 *         graphics.blitSprite(COIN, (int) x(), (int) y(), 9, 9);
 *         graphics.drawString(font, "x" + Wallet.coins(), (int) x() + 11, (int) y(), 0xFFFFFFFF);
 *     }
 * }
 * }</pre>
 */
public abstract class StasisWidget extends StasisNode {

    private final Recording recording = new Recording(getClass().getName());

    /**
     * Draws the widget at its {@link #x()} and {@link #y()}. Sprites, blits, fills, gradients, text
     * and items can be baked. Entities and scissors cannot: a widget with them works, but it is drawn every frame.
     */
    protected abstract void bake(GuiGraphics graphics);

    @Override
    final void refresh() {
        recording.record(this::bake);
    }

    @Override
    final void draw(GuiGraphics graphics) {
        if (recording.refused()) {
            StasisShader.end();
            bake(graphics);
            StasisShader.begin(graphics);
        } else {
            recording.drawBetween(graphics);
        }
    }

    @Override
    public final void close() {
        recording.close();
    }
}
