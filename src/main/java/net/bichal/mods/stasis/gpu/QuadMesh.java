package net.bichal.mods.stasis.gpu;

import com.mojang.blaze3d.platform.GlStateManager;
import net.bichal.mods.stasis.memory.NativeBufferPool;

import java.nio.ByteBuffer;

import static org.lwjgl.opengl.GL11.GL_SHORT;
import static org.lwjgl.opengl.GL11.GL_TRIANGLES;
import static org.lwjgl.opengl.GL11.GL_UNSIGNED_SHORT;
import static org.lwjgl.opengl.GL11.glDrawArrays;
import static org.lwjgl.opengl.GL15.GL_ARRAY_BUFFER;
import static org.lwjgl.opengl.GL15.GL_DYNAMIC_DRAW;
import static org.lwjgl.opengl.GL15.GL_STATIC_DRAW;
import static org.lwjgl.opengl.GL20.GL_UNSIGNED_BYTE;

/**
 * A persistent batch of quads sharing one texture/atlas: one VAO, one VBO, one
 * draw call. Widgets do not own GL objects themselves — they reserve a fixed
 * {@code [firstVertex, firstVertex + quadCount * 6)} range inside a shared
 * QuadMesh and only rewrite that range's bytes when their own content goes
 * dirty, via {@link #updateQuads(int, ByteBuffer)}.
 *
 * <p>Allocation strategy: {@code DYNAMIC_DRAW} because Stasis meshes are "mostly
 * static, occasionally patched" rather than truly immutable — matches the spec's
 * "clean elements reduce to minimal binding + batch draw calls" while still
 * allowing the sub-range patches dirty-flag invalidation relies on. A mesh whose
 * owner guarantees it is write-once (e.g. a baked static background panel) may
 * pass {@link #STATIC} instead.
 *
 * <p>A mesh binds exactly one texture, via the {@code bindTexture} callback
 * passed at construction (e.g. the vanilla GUI sprite atlas, or a font
 * texture) — Stasis API itself has no opinion on which texture that is, only
 * that each mesh has exactly one.
 */
public final class QuadMesh implements AutoCloseable {

    public static final int DYNAMIC = GL_DYNAMIC_DRAW;
    public static final int STATIC = GL_STATIC_DRAW;

    private final GpuBuffer vbo;
    private final int vao;
    private final Runnable bindTexture;
    private int vertexCapacity;
    private int vertexCount;

    public QuadMesh(int usage, Runnable bindTexture) {
        this.vbo = new GpuBuffer(GL_ARRAY_BUFFER, usage);
        this.vao = GlStateManager._glGenVertexArrays();
        this.bindTexture = bindTexture;
        bindLayout();
    }

    private void bindLayout() {
        GlStateManager._glBindVertexArray(vao);
        vbo.bind();
        int stride = VertexFormat.STRIDE_BYTES;
        GlStateManager._enableVertexAttribArray(0);
        GlStateManager._vertexAttribPointer(0, 2, GL_SHORT, false, stride, VertexFormat.POSITION_OFFSET);
        GlStateManager._enableVertexAttribArray(1);
        GlStateManager._vertexAttribPointer(1, 2, GL_UNSIGNED_SHORT, true, stride, VertexFormat.UV_OFFSET);
        GlStateManager._enableVertexAttribArray(2);
        GlStateManager._vertexAttribPointer(2, 4, GL_UNSIGNED_BYTE, true, stride, VertexFormat.COLOR_OFFSET);
        GlStateManager._glBindVertexArray(0);
    }

    /**
     * Grows the mesh to hold at least {@code quadCount} quads, in-place where
     * possible. Growing re-allocates the VBO (see {@link GpuBuffer#ensureCapacity}),
     * which invalidates all previously written vertex data — callers that grow a
     * mesh with existing live content must re-stamp every reserved range
     * afterward. Shrinking never happens automatically; callers compact meshes
     * explicitly during idle frames if fragmentation becomes an issue.
     */
    public boolean ensureQuadCapacity(int quadCount) {
        int neededVertices = quadCount * VertexFormat.VERTICES_PER_QUAD;
        boolean grew = vbo.ensureCapacity(neededVertices * VertexFormat.STRIDE_BYTES);
        if (grew) {
            vertexCapacity = vbo.capacityBytes() / VertexFormat.STRIDE_BYTES;
        }
        return grew;
    }

    /**
     * Writes {@code vertexData} (already laid out per {@link VertexFormat}) at
     * vertex offset {@code firstVertex}. Only the touched byte range is
     * uploaded — this is the operation dirty-flag invalidation calls once per
     * dirty widget per frame, never for clean siblings.
     */
    public void updateQuads(int firstVertex, ByteBuffer vertexData) {
        int byteOffset = firstVertex * VertexFormat.STRIDE_BYTES;
        vbo.uploadSubData(byteOffset, vertexData);
        vertexCount = Math.max(vertexCount, firstVertex + vertexData.remaining() / VertexFormat.STRIDE_BYTES);
    }

    /**
     * Binds this mesh's texture, its VAO, and issues one {@code glDrawArrays}
     * for every live vertex. Zero-cost for an unchanged mesh beyond the
     * texture/VAO bind.
     *
     * <p>Raw LWJGL call, not {@code GlStateManager} -- confirmed via a real
     * build that this version's blaze3d only wraps {@code _drawElements},
     * not {@code _drawArrays}. Stasis draws unindexed triangle pairs (see
     * {@link VertexFormat#VERTICES_PER_QUAD}), so {@code glDrawArrays} is
     * called directly rather than adding an index buffer purely to match
     * GlStateManager's wrapped surface.
     */
    public void draw() {
        if (vertexCount == 0) {
            return;
        }
        bindTexture.run();
        GlStateManager._glBindVertexArray(vao);
        glDrawArrays(GL_TRIANGLES, 0, vertexCount);
    }

    /** Acquires a pooled, direct staging buffer sized for {@code quadCount} quads, ready to write into. */
    public static ByteBuffer stagingBuffer(int quadCount) {
        return NativeBufferPool.INSTANCE.acquire(quadCount * VertexFormat.VERTICES_PER_QUAD * VertexFormat.STRIDE_BYTES);
    }

    public int vertexCapacity() {
        return vertexCapacity;
    }

    @Override
    public void close() {
        vbo.close();
        if (vao != 0) {
            GlStateManager._glDeleteVertexArrays(vao);
        }
    }
}
