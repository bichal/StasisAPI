package net.bichal.mods.stasis.text;

import net.bichal.mods.stasis.invalidate.Invalidator;
import net.bichal.mods.stasis.tree.DirtyFlag;
import net.bichal.mods.stasis.tree.StasisWidget;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.function.Supplier;

/** One line of text, laid out again only when it or its color changes. It keeps its styles and fonts. */
public final class StasisText extends StasisWidget {

    private FormattedCharSequence line = FormattedCharSequence.EMPTY;
    private int color = 0xFFFFFFFF;
    private boolean shadow = true;

    public StasisText(Supplier<Component> text) {
        bindTrigger(Invalidator.of(() -> {
            Component now = text.get();
            line = now.getVisualOrderText();
            return now;
        }, DirtyFlag.CONTENT));
        // Obfuscated text is another one each time it is drawn.
        bindTrigger(new Invalidator(DirtyFlag.CONTENT) {
            @Override
            protected boolean changed() {
                return !line.accept((index, style, character) -> !style.isObfuscated());
            }
        });
    }

    /** @param argb of the parts whose style has no color */
    public StasisText color(int argb) {
        if (argb != color) {
            color = argb;
            markDirty(DirtyFlag.CONTENT);
        }
        return this;
    }

    public StasisText shadow(boolean shadow) {
        if (shadow != this.shadow) {
            this.shadow = shadow;
            markDirty(DirtyFlag.CONTENT);
        }
        return this;
    }

    @Override
    protected void bake(GuiGraphics graphics) {
        graphics.drawString(Minecraft.getInstance().font, line, x(), y(), color, shadow);
    }
}
