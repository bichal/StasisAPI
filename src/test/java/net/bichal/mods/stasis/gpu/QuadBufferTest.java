package net.bichal.mods.stasis.gpu;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.nio.ByteBuffer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QuadBufferTest {

    private final QuadBuffer quads = new QuadBuffer();
    private final QuadBuffer other = new QuadBuffer();

    @AfterEach
    void free() {
        quads.close();
        other.close();
    }

    private static void quad(QuadBuffer into, int texture, int kind, float x) {
        into.source(texture, kind);
        for (int corner = 0; corner < 4; corner++) {
            into.vertex(x + corner, 2.5f, 0, 0.25f, 0.75f, 0x11223344);
        }
    }

    @Test
    void vertexLayoutIsTheOneTheShaderReads() {
        quads.source(7, QuadBuffer.TEXTURED);
        quads.source(9, QuadBuffer.TEXT_INTENSITY);
        quads.vertex(1.125f, -3.5f, 50.03f, 0.25f, 0.75f, 0xDDCCBBAA);

        ByteBuffer bytes = quads.bytes();
        assertEquals(QuadBuffer.VERTEX_BYTES, bytes.remaining());
        assertEquals(1.125f, bytes.getFloat(0));
        assertEquals(-3.5f, bytes.getFloat(4));
        assertEquals(0.25f, bytes.getFloat(12));
        assertEquals(0.75f, bytes.getFloat(16));
        assertEquals(50.03f, bytes.getFloat(8));
        assertEquals((byte) 0xAA, bytes.get(20), "red comes first");
        assertEquals((byte) 0xDD, bytes.get(23), "alpha comes last");
        assertEquals(1, bytes.get(24), "the second texture of the batch");
        assertEquals(QuadBuffer.TEXT_INTENSITY, bytes.get(25));
    }

    @Test
    void lateColorAndUvGoToTheLastVertex() {
        quads.source(1, QuadBuffer.TEXT);
        quads.vertex(0, 0, 0, 0, 0, -1);
        quads.vertex(5, 0, 0, 0, 0, -1);
        quads.lastColor(0x01020304);
        quads.lastUv(0.5f, 1);

        ByteBuffer bytes = quads.bytes();
        assertEquals(-1, bytes.getInt(20));
        assertEquals(0x01020304, bytes.getInt(QuadBuffer.VERTEX_BYTES + 20));
        assertEquals(0.5f, bytes.getFloat(QuadBuffer.VERTEX_BYTES + 12));
        assertEquals(1f, bytes.getFloat(QuadBuffer.VERTEX_BYTES + 16));
    }

    @Test
    void growingKeepsWhatWasWritten() {
        for (int i = 0; i < 1000; i++) {
            quad(quads, 1, QuadBuffer.TEXTURED, i);
        }
        assertEquals(1000, quads.quads());
        ByteBuffer bytes = quads.bytes();
        for (int i = 0; i < 1000; i++) {
            assertEquals(i, bytes.getFloat(i * QuadBuffer.QUAD_BYTES));
        }
    }

    @Test
    void texturesShareABatchUntilThereAreTooMany() {
        for (int texture = 0; texture <= QuadBuffer.BATCH_TEXTURES; texture++) {
            quad(quads, 100 + texture, QuadBuffer.TEXTURED, 0);
            quad(quads, 100 + texture, QuadBuffer.TEXTURED, 0);
        }
        assertEquals(2, quads.batches());
        assertEquals(QuadBuffer.BATCH_TEXTURES, quads.textures(0));
        assertEquals(2 * QuadBuffer.BATCH_TEXTURES, quads.quads(0));
        assertEquals(1, quads.textures(1));
        assertEquals(2, quads.quads(1));
        assertEquals(100 + QuadBuffer.BATCH_TEXTURES, quads.texture(1, 0));
        assertEquals(2 * QuadBuffer.BATCH_TEXTURES, quads.firstQuad(1));
    }

    @Test
    void manyBatchesKeepTheirTextures() {
        int textures = 10 * QuadBuffer.BATCH_TEXTURES;
        for (int texture = 0; texture < textures; texture++) {
            quad(quads, texture + 1, QuadBuffer.TEXTURED, 0);
        }
        assertEquals(10, quads.batches());
        for (int texture = 0; texture < textures; texture++) {
            assertEquals(texture + 1, quads.texture(texture / QuadBuffer.BATCH_TEXTURES, texture % QuadBuffer.BATCH_TEXTURES));
        }
    }

    @Test
    void solidQuadsNeedNoTexture() {
        quad(quads, 0, QuadBuffer.SOLID, 0);
        assertEquals(1, quads.batches());
        assertEquals(0, quads.textures(0));
    }

    @Test
    void overlaysAndCutsStartABatch() {
        quad(quads, 1, QuadBuffer.TEXTURED, 0);
        quads.source(0, QuadBuffer.SOLID, true);
        for (int corner = 0; corner < 4; corner++) {
            quads.vertex(0, 0, 0, 0, 0, 0);
        }
        quad(quads, 1, QuadBuffer.TEXTURED, 0);
        assertEquals(3, quads.batches());
        assertFalse(quads.overlay(0));
        assertTrue(quads.overlay(1));
        assertFalse(quads.overlay(2));

        assertEquals(3, quads.cut());
        assertEquals(3, quads.batches(), "nothing yet to put in another");
        quad(quads, 1, QuadBuffer.TEXTURED, 0);
        assertEquals(4, quads.batches());
        assertEquals(3, quads.firstQuad(3));
    }

    @Test
    void truncatedQuadsLeaveNoTrace() {
        quad(quads, 1, QuadBuffer.TEXTURED, 0);
        quad(quads, 1, QuadBuffer.TEXTURED, 1);
        int before = quads.quads();
        for (int texture = 2; texture < 20; texture++) {
            quad(quads, texture, QuadBuffer.TEXTURED, 0);
        }
        quads.truncate(before);
        assertEquals(2, quads.quads());
        assertEquals(1, quads.batches());
        assertEquals(2, quads.quads(0));
        quad(quads, 30, QuadBuffer.TEXTURED, 5);
        int last = quads.batches() - 1;
        assertEquals(1, quads.quads(last));
        assertEquals(30, quads.texture(last, quads.bytes().get(2 * QuadBuffer.QUAD_BYTES + 24)));
    }

    @Test
    void lightIsFullUnlessSaidOtherwise() {
        quad(quads, 1, QuadBuffer.CUTOUT, 0);
        quads.lastLight(0.4f);
        assertEquals(1f, quads.bytes().getFloat(28));
        assertEquals(0.4f, quads.bytes().getFloat(3 * QuadBuffer.VERTEX_BYTES + 28));
    }

    @Test
    void sortingByDepthMovesWholeQuadsAndKeepsTies() {
        float[] depths = {9, 5, 1, 5, 3};
        quads.source(1, QuadBuffer.TEXTURED);
        for (int i = 0; i < depths.length; i++) {
            for (int corner = 0; corner < 4; corner++) {
                quads.vertex(i, corner, depths[i], 0, 0, 0);
            }
        }
        quads.sortByDepth(1);
        ByteBuffer bytes = quads.bytes();
        int[] expected = {0, 2, 4, 1, 3};
        for (int i = 0; i < expected.length; i++) {
            for (int corner = 0; corner < 4; corner++) {
                int at = i * QuadBuffer.QUAD_BYTES + corner * QuadBuffer.VERTEX_BYTES;
                assertEquals(expected[i], bytes.getFloat(at));
                assertEquals(corner, bytes.getFloat(at + 4));
            }
        }
    }

    @Test
    void sameAsComparesEverythingThatIsDrawn() {
        quad(quads, 1, QuadBuffer.TEXTURED, 0);
        quad(other, 1, QuadBuffer.TEXTURED, 0);
        assertTrue(quads.sameAs(other));

        quad(other, 1, QuadBuffer.TEXTURED, 0);
        assertFalse(quads.sameAs(other), "another number of quads");

        other.clear();
        quad(other, 1, QuadBuffer.TEXTURED, 1);
        assertFalse(quads.sameAs(other), "another position");

        other.clear();
        quad(other, 2, QuadBuffer.TEXTURED, 0);
        assertFalse(quads.sameAs(other), "another texture, although the vertices are the same");
    }

    @Test
    void clearedBufferIsAsGoodAsNew() {
        quad(quads, 1, QuadBuffer.TEXTURED, 0);
        quads.clear();
        assertTrue(quads.sameAs(other));
        quad(quads, 5, QuadBuffer.TEXTURED, 0);
        assertEquals(1, quads.batches());
        assertEquals(5, quads.texture(0, 0));
    }

    @Test
    void colorOrUvWithoutAVertexIsIgnored() {
        quads.lastColor(1);
        quads.lastUv(1, 1);
        quad(quads, 1, QuadBuffer.TEXTURED, 0);
        quads.clear();
        quads.lastColor(1);
        quads.lastUv(1, 1);
        assertEquals(0, quads.quads());
    }

    @Test
    void onlyTextIsLit() {
        quad(quads, 1, QuadBuffer.COLORED, 0);
        assertFalse(quads.lit());
        quad(quads, 1, QuadBuffer.TEXT, 0);
        assertTrue(quads.lit());
        quads.clear();
        assertFalse(quads.lit());
    }
}
