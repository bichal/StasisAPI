package net.bichal.mods.stasis.tree;

import net.bichal.mods.stasis.gpu.QuadMesh;

import java.nio.ByteBuffer;

/**
 * A leaf node that owns exactly one reserved quad range inside a shared
 * {@link QuadMesh}. Subclasses implement {@link #writeQuads(ByteBuffer)} to
 * stamp their own vertex bytes into a staging buffer; this base class handles
 * acquiring/releasing that staging buffer and the mesh sub-upload so every
 * widget's {@code rebake()} is the same four steps.
 */
public abstract class StasisWidget extends StasisNode {

    protected final QuadMesh mesh;
    protected final int firstVertex;
    protected final int quadCapacity;

    protected StasisWidget(QuadMesh mesh, int firstVertex, int quadCapacity) {
        this.mesh = mesh;
        this.firstVertex = firstVertex;
        this.quadCapacity = quadCapacity;
    }

    /**
     * Writes this widget's quads (<= {@link #quadCapacity} quads) into
     * {@code staging}, per {@code net.bichal.mods.stasis.gpu.VertexFormat}.
     * Called only when this widget is dirty. Must not allocate.
     */
    protected abstract void writeQuads(ByteBuffer staging);

    @Override
    public final void rebake() {
        ByteBuffer staging = QuadMesh.stagingBuffer(quadCapacity);
        try {
            writeQuads(staging);
            staging.flip();
            mesh.updateQuads(firstVertex, staging);
        } finally {
            net.bichal.mods.stasis.memory.NativeBufferPool.INSTANCE.release(staging);
        }
        dirty = DirtyFlag.NONE;
    }
}
