package net.bichal.mods.stasis.gpu;

import com.mojang.blaze3d.platform.GlStateManager;
import org.lwjgl.opengl.GL15;

import java.nio.ByteBuffer;

/**
 * A single persistent OpenGL buffer object (VBO), sized once to a power-of-two
 * capacity and reused for its whole lifetime. Growth re-allocates storage (rare,
 * logged); steady-state writes never touch {@code glBufferData} again, only
 * {@code glBufferSubData} against the already-sized store — this is what lets
 * {@link QuadMesh} update one dirty widget's quads without re-uploading the rest
 * of the mesh.
 *
 * <p>Uses blaze3d's {@link GlStateManager} low-level (underscore-prefixed) entry
 * points rather than raw LWJGL GL calls, so buffer/VAO bindings stay consistent
 * with vanilla's own GL state cache instead of desyncing it.
 */
public final class GpuBuffer implements AutoCloseable {

    private final int target;
    private final int usage;
    private int handle;
    private int capacityBytes;

    public GpuBuffer(int target, int usage) {
        this.target = target;
        this.usage = usage;
        this.handle = GlStateManager._glGenBuffers();
    }

    public int handle() {
        return handle;
    }

    public int capacityBytes() {
        return capacityBytes;
    }

    /** Binds this buffer to its target. */
    public void bind() {
        GlStateManager._glBindBuffer(target, handle);
    }

    /**
     * Ensures capacity >= {@code minBytes}. If growth is required, re-allocates
     * GPU storage (orphaning the old store) — any previously written sub-ranges
     * are lost and the caller must re-upload the whole mesh after this returns
     * true.
     *
     * @return true if the buffer was (re)allocated.
     */
    public boolean ensureCapacity(int minBytes) {
        if (minBytes <= capacityBytes) {
            return false;
        }
        int newCapacity = Math.max(256, Integer.highestOneBit(minBytes - 1) << 1);
        bind();
        GlStateManager._glBufferData(target, newCapacity, usage);
        capacityBytes = newCapacity;
        return true;
    }

    /**
     * Uploads {@code data} (from its position to its limit) at byte {@code offset}. Does not resize.
     *
     * <p>Raw LWJGL call, not {@code GlStateManager} -- confirmed via a real
     * build (see the {@code ci-debug-log} branch's GlStateManager dump) that
     * this NeoForge/MC version's blaze3d does not wrap {@code glBufferSubData}
     * at all. Safe to call raw here: it doesn't touch cached binding/toggle
     * state, only uploads bytes to whatever is already bound by {@link #bind()}.
     */
    public void uploadSubData(int offset, ByteBuffer data) {
        bind();
        GL15.glBufferSubData(target, offset, data);
    }

    @Override
    public void close() {
        if (handle != 0) {
            GlStateManager._glDeleteBuffers(handle);
            handle = 0;
            capacityBytes = 0;
        }
    }
}
