package net.bichal.mods.stasis.record;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;

/**
 * An item in a recording that is drawn anew in every frame: it glints, or code of its own draws it.
 *
 * @param batch the first batch of the recording that goes over it
 * @param pose  the pose it was drawn at, in that of the recording
 * @param tint  the shader color it was drawn with, on top of that of the recording
 * @param fake  whether it is in nobody's hands. Otherwise it is in the player's: no other entity is kept
 */
record LiveItem(int batch, Matrix4f pose, float[] tint, ItemStack stack, int x, int y, int seed, int guiOffset, boolean fake) {

    void draw(GuiGraphics graphics) {
        float[] color = RenderSystem.getShaderColor();
        float red = color[0], green = color[1], blue = color[2], alpha = color[3];
        RenderSystem.setShaderColor(red * tint[0], green * tint[1], blue * tint[2], alpha * tint[3]);
        graphics.pose().pushPose();
        graphics.pose().mulPose(pose);
        if (fake) {
            graphics.renderFakeItem(stack, x, y, seed);
        } else {
            graphics.renderItem(stack, x, y, seed, guiOffset);
        }
        graphics.pose().popPose();
        RenderSystem.setShaderColor(red, green, blue, alpha);
    }
}
