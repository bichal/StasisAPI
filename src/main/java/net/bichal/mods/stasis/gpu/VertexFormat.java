package net.bichal.mods.stasis.gpu;

import java.nio.ByteBuffer;

/**
 * Stasis's single, fixed quad-vertex layout: position, texcoord, packed RGBA color
 * and an atlas-layer index (for texture-array batching, see {@link QuadMesh}).
 *
 * <pre>
 * offset 0  float x, y        (8 bytes)
 * offset 8  float u, v        (8 bytes)
 * offset 16 int   rgba        (4 bytes, 0xAABBGGRR packed)
 * offset 20 float atlasLayer  (4 bytes)
 * </pre>
 *
 * Every Stasis widget writes this exact layout; there is deliberately only one
 * vertex format in the whole framework so a single {@link QuadMesh} can batch
 * geometry from unrelated widgets without a format switch.
 */
public final class VertexFormat {

    public static final int POSITION_OFFSET = 0;
    public static final int UV_OFFSET = 8;
    public static final int COLOR_OFFSET = 16;
    public static final int LAYER_OFFSET = 20;
    public static final int STRIDE_BYTES = 24;

    /** Vertices per quad (two triangles, no index buffer, for a single draw call per mesh). */
    public static final int VERTICES_PER_QUAD = 6;

    private VertexFormat() {
    }

    /**
     * Writes one vertex ({@code STRIDE_BYTES} bytes: position, uv, packed
     * color, atlas layer) at the buffer's current position, advancing it.
     * The one place this layout is actually serialized -- every widget that
     * writes quads, in Stasis API or any host mod, should call this rather
     * than repeating the put-call sequence.
     */
    public static void writeVertex(ByteBuffer out, float x, float y, float u, float v, int rgba, float atlasLayer) {
        out.putFloat(x).putFloat(y);
        out.putFloat(u).putFloat(v);
        out.putInt(rgba);
        out.putFloat(atlasLayer);
    }

    /** Writes one degenerate (all-zero) vertex -- a reserved-but-unused quad slot. */
    public static void writeDegenerateVertex(ByteBuffer out) {
        writeVertex(out, 0, 0, 0, 0, 0, 0);
    }
}
