package net.bichal.mods.stasis.record;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import it.unimi.dsi.fastutil.objects.Object2ObjectSortedMaps;
import net.bichal.mods.stasis.gpu.QuadBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * A {@link GuiGraphics} that writes quads into a {@link QuadBuffer} instead of drawing. Sprites, blits, fills,
 * gradients, text and most items all work, with any font, style and pose. An item that cannot be replayed, because it
 * glints or is drawn by code of its own, becomes a {@link LiveItem}. Entities and scissors do not work: they
 * {@link #refuse} the recording, and whoever asked for it draws in the ordinary way.
 */
final class GuiRecorder extends GuiGraphics {

    private final Consumers consumers;
    private final Vector3f corner = new Vector3f();
    private QuadBuffer out;
    private List<LiveItem> live;
    private int recording;
    private String refusal;
    private ResourceLocation lastTexture;
    private int lastTextureId;

    GuiRecorder() {
        this(new Consumers());
    }

    private GuiRecorder(Consumers consumers) {
        super(Minecraft.getInstance(), consumers);
        this.consumers = consumers;
        consumers.recorder = this;
    }

    void begin(QuadBuffer into, List<LiveItem> live) {
        out = into;
        this.live = live;
        refusal = null;
        recording++;
        lastTexture = null;
        consumers.begin();
        while (!pose().clear()) {
            pose().popPose();
        }
        pose().setIdentity();
    }

    /** Lets go of what it recorded into. */
    void end() {
        live = null;
    }

    /** Where every other {@code renderItem} and {@code renderFakeItem} ends. */
    @Override
    public void renderItem(@Nullable LivingEntity entity, @Nullable Level level, ItemStack stack, int x, int y, int seed, int guiOffset) {
        if (stack.isEmpty() || refusal != null) {
            return;
        }
        checkBetweenQuads();
        Minecraft mc = Minecraft.getInstance();
        if (!stack.hasFoil() && !mc.getItemRenderer().getModel(stack, level, entity, seed).isCustomRenderer()) {
            int before = out.quads();
            super.renderItem(entity, level, stack, x, y, seed, guiOffset);
            if (refusal() == null) {
                return;
            }
            refusal = null;
            consumers.current = null;
            out.truncate(before);
        }
        if (entity != null && entity != mc.player) {
            refuse("it draws an item in the hands of " + entity);
            return;
        }
        live.add(new LiveItem(out.cut(), new Matrix4f(pose().last().pose()), RenderSystem.getShaderColor().clone(), stack, x, y, seed, guiOffset, entity == null));
        // As any other item leaves it.
        RenderSystem.disableBlend();
        RenderSystem.enableDepthTest();
    }

    /** Says that what is being drawn cannot be replayed. Only the first reason counts. */
    void refuse(String reason) {
        if (refusal == null) {
            refusal = reason;
        }
    }

    /** Why the recording is of no use, or null if it is. */
    String refusal() {
        checkBetweenQuads();
        return refusal;
    }

    @Override
    public void innerBlit(ResourceLocation texture, int x1, int x2, int y1, int y2, int z, float u1, float u2, float v1, float v2) {
        blit(texture, GlStateManager.BLEND.mode.enabled ? QuadBuffer.TEXTURED : QuadBuffer.OPAQUE, x1, x2, y1, y2, z, u1, u2, v1, v2, tinted(1, 1, 1, 1));
    }

    @Override
    public void innerBlit(ResourceLocation texture, int x1, int x2, int y1, int y2, int z, float u1, float u2, float v1, float v2,
                          float red, float green, float blue, float alpha) {
        blit(texture, QuadBuffer.COLORED, x1, x2, y1, y2, z, u1, u2, v1, v2, tinted(red, green, blue, alpha));
        RenderSystem.disableBlend();
    }

    private void blit(ResourceLocation texture, int kind, int x1, int x2, int y1, int y2, int z, float u1, float u2, float v1, float v2, int color) {
        // Most of what is blitted in a row is on the same atlas.
        if (!texture.equals(lastTexture)) {
            lastTexture = texture;
            lastTextureId = Minecraft.getInstance().getTextureManager().getTexture(texture).getId();
        }
        checkBetweenQuads();
        // Some mods turn the depth test off to draw over an item.
        out.source(lastTextureId, kind, !GlStateManager.DEPTH.mode.enabled);
        corner(x1, y1, z, u1, v1, color);
        corner(x1, y2, z, u1, v2, color);
        corner(x2, y2, z, u2, v2, color);
        corner(x2, y1, z, u2, v1, color);
    }

    private void checkBetweenQuads() {
        if (!out.betweenQuads()) {
            refuse("it leaves a quad unfinished");
        }
    }

    /**
     * Nothing is held back. But drawing text and fills turns blending off, which shows in the next blit, and the depth
     * test is on after it, whatever it was.
     */
    @Override
    public void flush() {
        if (consumers.current != null) {
            consumers.follow(null);
            RenderSystem.disableBlend();
        }
        RenderSystem.enableDepthTest();
    }

    private void corner(float x, float y, float z, float u, float v, int color) {
        Matrix4f pose = pose().last().pose();
        pose.transformPosition(x, y, z, corner);
        out.vertex(corner.x, corner.y, corner.z, u, v, color);
    }

    @Override
    public void enableScissor(int minX, int minY, int maxX, int maxY) {
        refuse("it uses a scissor");
    }

    @Override
    public void disableScissor() {
    }

    /** {@code setShaderColor} takes effect when something is drawn, so it has to be in the vertices. */
    private static int tinted(float red, float green, float blue, float alpha) {
        float[] tint = RenderSystem.getShaderColor();
        return abgr(red * tint[0], green * tint[1], blue * tint[2], alpha * tint[3]);
    }

    private static int abgr(float red, float green, float blue, float alpha) {
        return channel(alpha) << 24 | channel(blue) << 16 | channel(green) << 8 | channel(red);
    }

    private static int channel(float value) {
        return Math.round(Math.clamp(value, 0f, 1f) * 255f);
    }

    /** What {@link GuiGraphics} gets its vertex consumers from. */
    private static final class Consumers extends MultiBufferSource.BufferSource {

        private final Map<RenderType, Consumer> byType = new IdentityHashMap<>();
        private GuiRecorder recorder;
        private Consumer current;
        /** The first quad it wrote. */
        private int first;

        /** Types that some mod makes anew each time must not pile up. */
        private void begin() {
            if (byType.size() > 64) {
                byType.clear();
            }
            current = null;
        }

        /** {@code next} writes from here on. Those of the one before it are complete. */
        private void follow(@Nullable Consumer next) {
            if (next == current) {
                return;
            }
            if (current != null && current.type.sortOnUpload()) {
                recorder.out.sortByDepth(first);
            }
            current = next;
            first = recorder.out.quads();
        }

        private Consumers() {
            super(null, Object2ObjectSortedMaps.emptyMap());
        }

        @Override
        public VertexConsumer getBuffer(RenderType type) {
            Consumer consumer = byType.get(type);
            if (consumer == null) {
                consumer = new Consumer(recorder, type);
                byType.put(type, consumer);
            }
            consumer.resolve();
            return consumer;
        }

        @Override
        public void endLastBatch() {
        }

        @Override
        public void endBatch() {
        }

        @Override
        public void endBatch(RenderType type) {
        }
    }

    /** Turns the vertices of one render type into quads of its texture. */
    private static final class Consumer implements VertexConsumer {

        private static final int FULL_LIGHT = 15 << 4;

        private final GuiRecorder recorder;
        private final RenderType type;
        private int resolvedIn;
        private int texture;
        private int kind;
        private boolean overlay;

        private Consumer(GuiRecorder recorder, RenderType type) {
            this.recorder = recorder;
            this.type = type;
            overlay = type == RenderType.guiOverlay();
        }

        /** Finds out what the type draws with by letting it set that up. The textures may differ in each recording. */
        private void resolve() {
            if (resolvedIn == recorder.recording) {
                return;
            }
            resolvedIn = recorder.recording;
            boolean depthTest = GlStateManager.DEPTH.mode.enabled;
            // A type without a shader would leave the one before.
            RenderSystem.setShader(() -> null);
            type.setupRenderState();
            ShaderInstance shader = RenderSystem.getShader();
            texture = RenderSystem.getShaderTexture(0);
            type.clearRenderState();
            if (depthTest) {
                RenderSystem.enableDepthTest();
            } else {
                RenderSystem.disableDepthTest();
            }
            if (shader == GameRenderer.getRendertypeTextShader()) {
                kind = QuadBuffer.TEXT;
            } else if (shader == GameRenderer.getRendertypeTextIntensityShader()) {
                kind = QuadBuffer.TEXT_INTENSITY;
            } else if (shader == GameRenderer.getRendertypeGuiShader() || overlay) {
                kind = QuadBuffer.SOLID;
            } else if (shader == GameRenderer.getRendertypeEntityTranslucentCullShader()) {
                // Read as text is: only the light on each side of the item is added.
                kind = QuadBuffer.TEXT;
            } else if (shader == GameRenderer.getRendertypeEntityCutoutShader()) {
                kind = QuadBuffer.CUTOUT;
            } else {
                kind = -1;
            }
            if (shader == null || type.mode() != VertexFormat.Mode.QUADS) {
                kind = -1;
            }
        }

        /** As the default, without a new vector for each vertex. */
        @Override
        public VertexConsumer addVertex(Matrix4f pose, float x, float y, float z) {
            Vector3f corner = pose.transformPosition(x, y, z, recorder.corner);
            return addVertex(corner.x, corner.y, corner.z);
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            if (kind < 0) {
                recorder.refuse("it draws " + type);
                return this;
            }
            if (recorder.out.betweenQuads()) {
                recorder.consumers.follow(this);
                recorder.out.source(texture, kind, overlay);
            } else if (recorder.consumers.current != this) {
                recorder.refuse("it writes two quads at once");
            }
            recorder.out.vertex(x, y, z, 0, 0, -1);
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            if (kind >= 0) {
                float[] tint = RenderSystem.getShaderColor();
                boolean plain = tint[0] == 1 && tint[1] == 1 && tint[2] == 1 && tint[3] == 1;
                recorder.out.lastColor(plain ? alpha << 24 | blue << 16 | green << 8 | red
                        : tinted(red / 255f, green / 255f, blue / 255f, alpha / 255f));
            }
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            if (kind >= 0) {
                recorder.out.lastUv(u, v);
            }
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            if (u != FULL_LIGHT || v != FULL_LIGHT) {
                recorder.refuse("it lights its text");
            }
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            if (kind < 0) {
                return this;
            }
            // Only items have normals. This is minecraft_mix_light, with the normal rounded as in a vertex buffer.
            Vector3f normal = recorder.corner.set(rounded(x), rounded(y), rounded(z));
            float light = Math.max(0, RenderSystem.shaderLightDirections[0].dot(normal))
                    + Math.max(0, RenderSystem.shaderLightDirections[1].dot(normal));
            recorder.out.lastLight(Math.min(1, light * 0.6f + 0.4f));
            return this;
        }

        private static float rounded(float normal) {
            return (byte) (int) (Math.clamp(normal, -1f, 1f) * 127f) / 127f;
        }
    }
}
