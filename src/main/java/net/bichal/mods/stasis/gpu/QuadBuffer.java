package net.bichal.mods.stasis.gpu;

import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.Arrays;

/**
 * Quads in native memory, on their way to a {@link QuadMesh}. Reused from one bake to the next, so nothing is
 * allocated once it has grown to its working size. Render thread only.
 *
 * <pre>
 *  0  float x, y, z   GUI pixels, and depth as in the pose
 * 12  float u, v
 * 20  u8    r, g, b, a
 * 24  u8    texture   which of its batch's textures
 * 25  u8    kind      one of the constants below
 * 26  u8    unused, unused
 * </pre>
 *
 * Quads of different textures share a draw call: a batch only ends when it would need more than
 * {@link #BATCH_TEXTURES} of them. The order of the quads is always kept.
 */
public final class QuadBuffer implements AutoCloseable {

    /** What a quad is, which decides how the shader reads its texture. {@code OPAQUE} is textured without blending. */
    public static final int OPAQUE = 0, TEXTURED = 1, SOLID = 2, COLORED = 3, TEXT = 4, TEXT_INTENSITY = 5;

    public static final int VERTEX_BYTES = 28;
    public static final int QUAD_BYTES = 4 * VERTEX_BYTES;
    public static final int BATCH_TEXTURES = 8;

    private long address;
    private ByteBuffer bytes;
    private int size;
    private boolean lit;

    private int[] textures = new int[BATCH_TEXTURES];
    private int[] textureCounts = new int[1];
    private int[] firstQuads = new int[1];
    private int batches;

    /** Texture and kind of the next vertices, as the last four bytes of the layout. */
    private int source;

    public void clear() {
        size = 0;
        batches = 0;
        lit = false;
    }

    /** What the next quads sample. Call it between quads only. */
    public void source(int texture, int kind) {
        if (batches == 0) {
            startBatch();
        }
        lit |= kind >= TEXT;
        source = (kind == SOLID ? 0 : textureIndex(texture)) | kind << 8;
    }

    /** One corner. Four of them, counterclockwise on the screen as vanilla emits them, make a quad. */
    public void vertex(float x, float y, float z, float u, float v, int abgr) {
        if (size + VERTEX_BYTES > capacity()) {
            grow();
        }
        long at = address + size;
        MemoryUtil.memPutFloat(at, x);
        MemoryUtil.memPutFloat(at + 4, y);
        MemoryUtil.memPutFloat(at + 8, z);
        MemoryUtil.memPutFloat(at + 12, u);
        MemoryUtil.memPutFloat(at + 16, v);
        MemoryUtil.memPutInt(at + 20, abgr);
        MemoryUtil.memPutInt(at + 24, source);
        size += VERTEX_BYTES;
    }

    /** Sets the texture coordinates of the last vertex, for callers that learn them after its position. */
    public void lastUv(float u, float v) {
        if (size > 0) {
            MemoryUtil.memPutFloat(address + size - VERTEX_BYTES + 12, u);
            MemoryUtil.memPutFloat(address + size - VERTEX_BYTES + 16, v);
        }
    }

    /** Sets the color of the last vertex. */
    public void lastColor(int abgr) {
        if (size > 0) {
            MemoryUtil.memPutInt(address + size - VERTEX_BYTES + 20, abgr);
        }
    }

    /** Whether the next vertex starts a quad. */
    public boolean betweenQuads() {
        return size % QUAD_BYTES == 0;
    }

    public int quads() {
        return size / QUAD_BYTES;
    }

    /** Whether any of it is text, which the shader lights as vanilla does. */
    public boolean lit() {
        return lit;
    }

    public int batches() {
        return batches;
    }

    public int firstQuad(int batch) {
        return firstQuads[batch];
    }

    public int quads(int batch) {
        return (batch + 1 < batches ? firstQuads[batch + 1] : quads()) - firstQuads[batch];
    }

    public int textures(int batch) {
        return textureCounts[batch];
    }

    /** OpenGL name of the texture that vertices of {@code batch} call {@code index}. */
    public int texture(int batch, int index) {
        return textures[batch * BATCH_TEXTURES + index];
    }

    /** Whether both would draw the same. */
    public boolean sameAs(QuadBuffer other) {
        if (size != other.size || batches != other.batches
                || !Arrays.equals(firstQuads, 0, batches, other.firstQuads, 0, batches)
                || !Arrays.equals(textureCounts, 0, batches, other.textureCounts, 0, batches)) {
            return false;
        }
        for (int batch = 0; batch < batches; batch++) {
            int from = batch * BATCH_TEXTURES;
            int to = from + textureCounts[batch];
            if (!Arrays.equals(textures, from, to, other.textures, from, to)) {
                return false;
            }
        }
        return size == 0 || bytes().equals(other.bytes());
    }

    /** The vertices written so far. A view: it is gone when the buffer grows or closes. */
    public ByteBuffer bytes() {
        return bytes.position(0).limit(size);
    }

    @Override
    public void close() {
        if (bytes != null) {
            MemoryUtil.memFree(bytes.clear());
            bytes = null;
            address = 0;
        }
        clear();
    }

    private int textureIndex(int texture) {
        int batch = batches - 1;
        int count = textureCounts[batch];
        for (int i = 0; i < count; i++) {
            if (textures[batch * BATCH_TEXTURES + i] == texture) {
                return i;
            }
        }
        if (count == BATCH_TEXTURES) {
            startBatch();
            batch++;
            count = 0;
        }
        textures[batch * BATCH_TEXTURES + count] = texture;
        textureCounts[batch] = count + 1;
        return count;
    }

    private void startBatch() {
        if (batches == firstQuads.length) {
            firstQuads = Arrays.copyOf(firstQuads, batches * 2);
            textureCounts = Arrays.copyOf(textureCounts, batches * 2);
            textures = Arrays.copyOf(textures, textures.length * 2);
        }
        firstQuads[batches] = quads();
        textureCounts[batches] = 0;
        batches++;
    }

    private int capacity() {
        return bytes == null ? 0 : bytes.capacity();
    }

    private void grow() {
        int capacity = Math.max(16 * QUAD_BYTES, capacity() * 2);
        bytes = bytes == null ? MemoryUtil.memAlloc(capacity) : MemoryUtil.memRealloc(bytes.clear(), capacity);
        address = MemoryUtil.memAddress0(bytes);
    }
}
