package net.bichal.mods.stasis.text;

import net.bichal.mods.stasis.gpu.QuadMesh;
import net.bichal.mods.stasis.gpu.VertexFormat;
import net.bichal.mods.stasis.tree.StasisWidget;

import java.nio.ByteBuffer;
import java.util.function.Supplier;

/**
 * Bakes a string into persistent quads via a host-supplied {@link GlyphBaker},
 * and only re-bakes when the string, color or style actually changes — "bakes
 * text quads into persistent static VRAM meshes until string values or style
 * states change", directly. A clean {@link StasisText} costs nothing at
 * render time beyond the {@code isDirty()} check every {@link StasisWidget}
 * already pays.
 */
public final class StasisText extends StasisWidget {

    private final GlyphBaker baker;
    private final Supplier<String> content;
    private String cached = "";
    private boolean italic;
    private boolean bold;
    private int colorRgba = 0xFFFFFFFF;

    public StasisText(QuadMesh mesh, int firstVertex, int maxChars, GlyphBaker baker, Supplier<String> content) {
        super(mesh, firstVertex, maxChars);
        this.baker = baker;
        this.content = content;
    }

    /** Call once per logical tick (host wires this via a bound Invalidator, or directly) — compares by value. */
    public void refreshFromSource() {
        String current = content.get();
        if (!current.equals(cached)) {
            cached = current;
            markDirty(net.bichal.mods.stasis.tree.DirtyFlag.CONTENT);
        }
    }

    public void setStyle(boolean italic, boolean bold, int colorRgba) {
        if (italic == this.italic && bold == this.bold && colorRgba == this.colorRgba) {
            return;
        }
        this.italic = italic;
        this.bold = bold;
        this.colorRgba = colorRgba;
        markDirty(net.bichal.mods.stasis.tree.DirtyFlag.CONTENT);
    }

    @Override
    protected void writeQuads(ByteBuffer staging) {
        float penX = x();
        float penY = y();
        int written = 0;
        int max = quadCapacity;
        for (int i = 0; i < cached.length() && written < max; i++) {
            int codePoint = cached.codePointAt(i);
            GlyphQuad glyph = baker.bake(codePoint, penX, penY, italic, bold, colorRgba);
            if (glyph != null) {
                writeQuad(staging, glyph);
                written++;
                penX += glyph.advance();
            } else {
                penX += baker.advanceOf(codePoint, bold);
            }
        }
        // Degenerate (zero-area) fill for any reserved-but-unused quad slots so
        // the mesh's vertex range stays fully defined after a shorter string.
        for (; written < max; written++) {
            writeDegenerate(staging);
        }
    }

    private void writeQuad(ByteBuffer out, GlyphQuad g) {
        putVertex(out, g.x0(), g.y0(), g.u0(), g.v0(), colorRgba, g.atlasLayer());
        putVertex(out, g.x1(), g.y0(), g.u1(), g.v0(), colorRgba, g.atlasLayer());
        putVertex(out, g.x0(), g.y1(), g.u0(), g.v1(), colorRgba, g.atlasLayer());
        putVertex(out, g.x1(), g.y0(), g.u1(), g.v0(), colorRgba, g.atlasLayer());
        putVertex(out, g.x1(), g.y1(), g.u1(), g.v1(), colorRgba, g.atlasLayer());
        putVertex(out, g.x0(), g.y1(), g.u0(), g.v1(), colorRgba, g.atlasLayer());
    }

    private void writeDegenerate(ByteBuffer out) {
        for (int v = 0; v < VertexFormat.VERTICES_PER_QUAD; v++) {
            putVertex(out, 0, 0, 0, 0, 0, 0);
        }
    }

    private void putVertex(ByteBuffer out, float px, float py, float u, float v, int rgba, int layer) {
        out.putFloat(px).putFloat(py);
        out.putFloat(u).putFloat(v);
        out.putInt(rgba);
        out.putFloat(layer);
    }
}
