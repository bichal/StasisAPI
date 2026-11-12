package net.bichal.mods.stasis.gpu;

import java.nio.ByteBuffer;

/**
 * Stasis's single, fixed quad-vertex layout: position, texcoord, packed RGBA
 * color. 12 bytes/vertex, half the naive all-float layout:
 *
 * <pre>
 * offset 0  short x, y                  (4 bytes, raw pixel coords -- GL_SHORT,
 *                                        non-normalized, cast straight to float
 *                                        by the GPU, no shader-side scaling)
 * offset 4  u16 u, v                    (4 bytes, GL_UNSIGNED_SHORT normalized,
 *                                        i.e. value/65535 -- plenty of precision
 *                                        for atlas UVs, half the bytes of float)
 * offset 8  int rgba                    (4 bytes, 0xAABBGGRR packed)
 * </pre>
 *
 * There is no atlas-layer field: every mesh in this codebase samples a single
 * 2D texture (the vanilla GUI sprite atlas, or one font texture), never a
 * texture array, so the field earlier versions carried for that case was
 * always written as a constant zero -- pure wasted bandwidth. A future mesh
 * that genuinely needs array-texture batching can carry its own layer index
 * out-of-band (one int per mesh, not per vertex) rather than reintroducing
 * this globally.
 *
 * <p>Every Stasis widget writes this exact layout; there is deliberately only
 * one vertex format in the whole framework so a single {@link QuadMesh} can
 * batch geometry from unrelated widgets without a format switch.
 */
public final class VertexFormat {

    public static final int POSITION_OFFSET = 0;
    public static final int UV_OFFSET = 4;
    public static final int COLOR_OFFSET = 8;
    public static final int STRIDE_BYTES = 12;

    /** Vertices per quad (two triangles, no index buffer, for a single draw call per mesh). */
    public static final int VERTICES_PER_QUAD = 6;

    private VertexFormat() {
    }

    /**
     * Writes one vertex ({@code STRIDE_BYTES} bytes: position, uv, packed
     * color) at the buffer's current position, advancing it. The one place
     * this layout is actually serialized -- every widget that writes quads,
     * in Stasis API or any host mod, should call this rather than repeating
     * the put-call sequence.
     *
     * @param x,y   raw pixel coordinates; rounded to the nearest short (HUD
     *              geometry is always pixel-aligned in practice, so this
     *              loses no real precision).
     * @param u,v   atlas UVs in 0..1; packed as normalized unsigned shorts.
     */
    public static void writeVertex(ByteBuffer out, float x, float y, float u, float v, int rgba) {
        out.putShort((short) Math.round(x));
        out.putShort((short) Math.round(y));
        out.putShort((short) clampNormalized(u));
        out.putShort((short) clampNormalized(v));
        out.putInt(rgba);
    }

    private static int clampNormalized(float value) {
        int v = Math.round(Math.max(0f, Math.min(1f, value)) * 65535f);
        return v & 0xFFFF;
    }

    /** Writes one degenerate (all-zero) vertex -- a reserved-but-unused quad slot. */
    public static void writeDegenerateVertex(ByteBuffer out) {
        writeVertex(out, 0, 0, 0, 0, 0);
    }
}
