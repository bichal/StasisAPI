package net.bichal.mods.stasis.text;

import net.bichal.mods.stasis.gpu.QuadMesh;
import net.bichal.mods.stasis.gpu.VertexFormat;
import net.bichal.mods.stasis.tree.StasisWidget;

import java.nio.ByteBuffer;
import java.util.List;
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

    public void setColor(int colorRgba) {
        if (colorRgba == this.colorRgba) {
            return;
        }
        this.colorRgba = colorRgba;
        markDirty(net.bichal.mods.stasis.tree.DirtyFlag.CONTENT);
    }

    @Override
    protected void writeQuads(ByteBuffer staging) {
        List<GlyphQuad> quads = baker.bakeString(cached, x(), y(), colorRgba);
        int written = 0;
        int max = quadCapacity;
        for (int i = 0; i < quads.size() && written < max; i++) {
            writeQuad(staging, quads.get(i));
            written++;
        }
        for (; written < max; written++) {
            writeDegenerate(staging);
        }
    }

    private void writeQuad(ByteBuffer out, GlyphQuad g) {
        VertexFormat.writeVertex(out, g.x0(), g.y0(), g.u0(), g.v0(), colorRgba);
        VertexFormat.writeVertex(out, g.x1(), g.y0(), g.u1(), g.v0(), colorRgba);
        VertexFormat.writeVertex(out, g.x0(), g.y1(), g.u0(), g.v1(), colorRgba);
        VertexFormat.writeVertex(out, g.x1(), g.y0(), g.u1(), g.v0(), colorRgba);
        VertexFormat.writeVertex(out, g.x1(), g.y1(), g.u1(), g.v1(), colorRgba);
        VertexFormat.writeVertex(out, g.x0(), g.y1(), g.u0(), g.v1(), colorRgba);
    }

    private void writeDegenerate(ByteBuffer out) {
        for (int v = 0; v < VertexFormat.VERTICES_PER_QUAD; v++) {
            VertexFormat.writeDegenerateVertex(out);
        }
    }
}
