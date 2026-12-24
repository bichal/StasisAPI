package net.bichal.mods.stasis.record;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;

/**
 * An item in a recording that is drawn anew in every frame: it glints, or code of its own draws it.
 *
 * @param batch the first batch of the recording that goes over it
 * @param pose  the pose it was drawn at, in that of the recording
 * @param fake  whether it is in nobody's hands. Otherwise it is in the player's: no other entity is kept
 */
record LiveItem(int batch, Matrix4f pose, ItemStack stack, int x, int y, int seed, int guiOffset, boolean fake) {

    void draw(GuiGraphics graphics) {
        graphics.pose().pushPose();
        graphics.pose().mulPose(pose);
        if (fake) {
            graphics.renderFakeItem(stack, x, y, seed);
        } else {
            graphics.renderItem(stack, x, y, seed, guiOffset);
        }
        graphics.pose().popPose();
    }
}
