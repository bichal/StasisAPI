package net.bichal.mods.stasis.api;

import net.bichal.mods.stasis.gpu.QuadMesh;

/**
 * Convenience for third-party extensions (and hosts): hands out
 * {@code (mesh, firstVertex)} pairs without the caller doing vertex-offset
 * arithmetic or capacity planning by hand. Wraps exactly one {@link QuadMesh}
 * -- an extension that needs its own texture still creates its own
 * {@code QuadMesh} and its own allocator around it (see
 * {@link StasisExtensionPoint}'s note on mesh isolation); this class only
 * removes the bookkeeping on top of that.
 *
 * <pre>{@code
 * QuadMesh mesh = new QuadMesh(QuadMesh.DYNAMIC, this::bindMyTexture);
 * SimpleQuadAllocator allocator = new SimpleQuadAllocator(mesh);
 * MyWidget widget = new MyWidget(mesh, allocator.reserve(10)); // 10 quads
 * }</pre>
 */
public final class SimpleQuadAllocator {

    private final QuadMesh mesh;
    private int nextVertex;

    public SimpleQuadAllocator(QuadMesh mesh) {
        this.mesh = mesh;
    }

    /**
     * Reserves {@code quadCount} quads' worth of vertices, growing the
     * backing mesh if needed, and returns the first vertex offset to
     * construct a widget with. Reservations are permanent for the mesh's
     * lifetime (no free/release) -- meshes are expected to be built once per
     * HUD/screen construction, not churned at runtime.
     */
    public int reserve(int quadCount) {
        int firstVertex = nextVertex;
        nextVertex += quadCount * net.bichal.mods.stasis.gpu.VertexFormat.VERTICES_PER_QUAD;
        mesh.ensureQuadCapacity(nextVertex / net.bichal.mods.stasis.gpu.VertexFormat.VERTICES_PER_QUAD);
        return firstVertex;
    }

    public QuadMesh mesh() {
        return mesh;
    }
}
