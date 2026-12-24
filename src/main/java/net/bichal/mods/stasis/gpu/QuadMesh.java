package net.bichal.mods.stasis.gpu;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;

import static org.lwjgl.opengl.GL11.GL_FLOAT;
import static org.lwjgl.opengl.GL11.GL_TRIANGLES;
import static org.lwjgl.opengl.GL11.GL_UNSIGNED_BYTE;
import static org.lwjgl.opengl.GL13.GL_TEXTURE0;
import static org.lwjgl.opengl.GL15.GL_ARRAY_BUFFER;
import static org.lwjgl.opengl.GL15.GL_DYNAMIC_DRAW;

/**
 * The quads of the last bake that changed anything, in video memory. Drawing it again costs one
 * {@code glDrawElements} per batch of {@link QuadBuffer}. The indices are vanilla's own shared ones.
 *
 * <p>Created on the first upload, so a node may be built before there is an OpenGL context.
 */
public final class QuadMesh implements AutoCloseable {

    private static QuadBuffer spare = new QuadBuffer();

    private QuadBuffer quads = new QuadBuffer();
    private int vertexArray;
    private int vertexBuffer;

    /** An empty buffer to bake into, for {@link #replace}. There is one: bakes do not nest. */
    public static QuadBuffer scratch() {
        spare.clear();
        return spare;
    }

    /**
     * Takes over what was baked into {@link #scratch()}, and uploads it unless it is what the mesh already shows.
     *
     * @return whether it was uploaded
     */
    public boolean replace() {
        if (spare.sameAs(quads)) {
            return false;
        }
        QuadBuffer baked = spare;
        spare = quads;
        quads = baked;
        if (quads.quads() > 0) {
            upload();
        }
        return true;
    }

    public boolean isEmpty() {
        return quads.quads() == 0;
    }

    boolean lit() {
        return quads.lit();
    }

    public int batches() {
        return quads.batches();
    }

    /** Batches {@code from} to {@code to}, without that one. Between {@link StasisShader#begin} and {@link StasisShader#end}. */
    void draw(int from, int to) {
        GlStateManager._glBindVertexArray(vertexArray);
        RenderSystem.AutoStorageIndexBuffer indices = RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS);
        indices.bind(quads.quads() * 6);
        VertexFormat.IndexType type = indices.type();
        for (int batch = from; batch < to; batch++) {
            if (quads.quads(batch) == 0) {
                continue;
            }
            for (int i = 0; i < quads.textures(batch); i++) {
                GlStateManager._activeTexture(GL_TEXTURE0 + i);
                GlStateManager._bindTexture(quads.texture(batch, i));
            }
            boolean overlay = quads.overlay(batch);
            if (overlay) {
                RenderSystem.disableDepthTest();
                RenderSystem.depthMask(false);
            }
            GlStateManager._drawElements(GL_TRIANGLES, quads.quads(batch) * 6, type.asGLType,
                    (long) quads.firstQuad(batch) * 6 * type.bytes);
            if (overlay) {
                RenderSystem.enableDepthTest();
                RenderSystem.depthMask(true);
            }
        }
    }

    /** New storage each time, as vanilla does: the driver never waits for a frame that still reads the old one. */
    private void upload() {
        boolean created = vertexArray == 0;
        if (created) {
            vertexArray = GlStateManager._glGenVertexArrays();
            vertexBuffer = GlStateManager._glGenBuffers();
        }
        GlStateManager._glBindBuffer(GL_ARRAY_BUFFER, vertexBuffer);
        GlStateManager._glBufferData(GL_ARRAY_BUFFER, quads.bytes(), GL_DYNAMIC_DRAW);
        if (created) {
            VertexBuffer.unbind();
            GlStateManager._glBindVertexArray(vertexArray);
            int stride = QuadBuffer.VERTEX_BYTES;
            for (int attribute = 0; attribute < StasisShader.ATTRIBUTES.length; attribute++) {
                GlStateManager._enableVertexAttribArray(attribute);
            }
            GlStateManager._vertexAttribPointer(0, 3, GL_FLOAT, false, stride, 0);
            GlStateManager._vertexAttribPointer(1, 2, GL_FLOAT, false, stride, 12);
            GlStateManager._vertexAttribPointer(2, 4, GL_UNSIGNED_BYTE, true, stride, 20);
            GlStateManager._vertexAttribPointer(4, 1, GL_FLOAT, false, stride, 28);
            GlStateManager._vertexAttribIPointer(3, 2, GL_UNSIGNED_BYTE, stride, 24);
            VertexBuffer.unbind();
        }
        GlStateManager._glBindBuffer(GL_ARRAY_BUFFER, 0);
    }

    @Override
    public void close() {
        quads.close();
        if (vertexArray != 0) {
            GlStateManager._glDeleteVertexArrays(vertexArray);
            GlStateManager._glDeleteBuffers(vertexBuffer);
            vertexArray = 0;
            vertexBuffer = 0;
        }
    }
}
