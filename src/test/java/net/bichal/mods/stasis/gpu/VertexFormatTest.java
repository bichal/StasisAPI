package net.bichal.mods.stasis.gpu;

import org.junit.jupiter.api.Test;

import java.nio.ByteBuffer;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Byte-level round-trip tests for the compact 12-byte vertex layout. These
 * never touch the GPU (no GL context in a unit test) -- they verify that what
 * {@link VertexFormat#writeVertex} puts into the buffer decodes back to the
 * value a vertex shader would actually read, which is the one thing that
 * genuinely needs checking now that position/UV are packed into integers
 * instead of plain floats.
 */
class VertexFormatTest {

    private static ByteBuffer buffer() {
        return ByteBuffer.allocate(VertexFormat.STRIDE_BYTES);
    }

    @Test
    void oneVertexIsExactlyStrideBytes() {
        ByteBuffer out = ByteBuffer.allocate(64);
        VertexFormat.writeVertex(out, 1, 2, 0.5f, 0.5f, 0xFFFFFFFF);
        assertEquals(VertexFormat.STRIDE_BYTES, out.position());
    }

    @Test
    void positionRoundsToNearestShort() {
        ByteBuffer out = buffer();
        VertexFormat.writeVertex(out, 100.6f, -3.4f, 0f, 0f, 0);
        out.flip();
        assertEquals(101, out.getShort(VertexFormat.POSITION_OFFSET));
        assertEquals(-3, out.getShort(VertexFormat.POSITION_OFFSET + 2));
    }

    @Test
    void uvZeroAndOneMapToTheRawShortExtremes() {
        ByteBuffer out = buffer();
        VertexFormat.writeVertex(out, 0, 0, 0f, 1f, 0);
        out.flip();
        int rawU = out.getShort(VertexFormat.UV_OFFSET) & 0xFFFF;
        int rawV = out.getShort(VertexFormat.UV_OFFSET + 2) & 0xFFFF;
        assertEquals(0, rawU);
        assertEquals(65535, rawV);
    }

    @Test
    void uvRoundTripsWithinOneUlpOfNormalizedPrecision() {
        ByteBuffer out = buffer();
        VertexFormat.writeVertex(out, 0, 0, 0.25f, 0.75f, 0);
        out.flip();
        float decodedU = (out.getShort(VertexFormat.UV_OFFSET) & 0xFFFF) / 65535f;
        float decodedV = (out.getShort(VertexFormat.UV_OFFSET + 2) & 0xFFFF) / 65535f;
        assertEquals(0.25f, decodedU, 1f / 65535f);
        assertEquals(0.75f, decodedV, 1f / 65535f);
    }

    @Test
    void uvOutsideZeroOneIsClamped() {
        ByteBuffer out = buffer();
        VertexFormat.writeVertex(out, 0, 0, -0.5f, 1.5f, 0);
        out.flip();
        assertEquals(0, out.getShort(VertexFormat.UV_OFFSET) & 0xFFFF);
        assertEquals(65535, out.getShort(VertexFormat.UV_OFFSET + 2) & 0xFFFF);
    }

    @Test
    void colorIsWrittenVerbatim() {
        ByteBuffer out = buffer();
        VertexFormat.writeVertex(out, 0, 0, 0, 0, 0xAABBCCDD);
        out.flip();
        assertEquals(0xAABBCCDD, out.getInt(VertexFormat.COLOR_OFFSET));
    }

    @Test
    void degenerateVertexIsAllZero() {
        ByteBuffer out = buffer();
        VertexFormat.writeDegenerateVertex(out);
        out.flip();
        assertEquals(0, out.getShort(VertexFormat.POSITION_OFFSET));
        assertEquals(0, out.getShort(VertexFormat.POSITION_OFFSET + 2));
        assertEquals(0, out.getShort(VertexFormat.UV_OFFSET) & 0xFFFF);
        assertEquals(0, out.getShort(VertexFormat.UV_OFFSET + 2) & 0xFFFF);
        assertEquals(0, out.getInt(VertexFormat.COLOR_OFFSET));
    }
}
